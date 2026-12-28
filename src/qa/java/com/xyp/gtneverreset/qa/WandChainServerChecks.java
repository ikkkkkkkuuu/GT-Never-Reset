package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.WorldEvent;

import com.mojang.authlib.GameProfile;
import com.xyp.gtneverreset.common.item.items.ItemUniversalWand;
import com.xyp.gtneverreset.common.wand.UniversalWandMiningHandler;
import com.xyp.gtneverreset.loader.ItemLoader;
import com.xyp.gtneverreset.loader.UniversalWandLoader;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** Isolated dedicated-server fixture. The normal controller, harvest hooks and tick handlers remain registered. */
@Mod(
    modid = "wandchainserverqa",
    name = "Wand chain server QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class WandChainServerChecks {

    private static final int PLAYERS = 6, VEIN = 96;
    private final UniversalWandMiningHandler handler = new UniversalWandMiningHandler();
    private final EntityPlayerMP[] miners = new EntityPlayerMP[PLAYERS];
    private final int[] counts = new int[PLAYERS];
    private final StringBuilder report = new StringBuilder("PASS\n");
    private int stage, age, ticks;
    private int vetoX = -1, vetoY, vetoZ;
    private boolean vetoed;
    private WorldServer world;
    private EntityPlayerMP player;

    @Mod.EventHandler
    public void initialize(FMLServerStartedEvent event) {
        world = MinecraftServer.getServer()
            .worldServerForDimension(0);
        FMLCommonHandler.instance()
            .bus()
            .register(this);
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void protect(BlockEvent.BreakEvent event) {
        if (event.world == world && event.x == vetoX && event.y == vetoY && event.z == vetoZ) {
            vetoed = true;
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END || ++ticks < 20) return;
        require(ticks < 500, "timed out in stage " + stage);
        age++;
        switch (stage) {
            case 0 -> {
                for (int chunk = 0; chunk < 5; chunk++) world.theChunkProviderServer.loadChunk(chunk, 0);
                instant();
                next();
            }
            case 1 -> {
                startMiners();
                verifyProgress(true);
                next();
            }
            case 2 -> {
                if (verifyProgress(false)) {
                    report.append("six concurrent 96-block chains completed in ")
                        .append(age)
                        .append(" subsequent ticks, <=32 attempts/player and <=128 total successful extras per tick\n");
                    next();
                }
            }
            case 3 -> {
                startMiners();
                verifyProgress(true);
                miners[0].inventory.setInventorySlotContents(
                    0,
                    miners[0].getHeldItem()
                        .copy());
                ItemUniversalWand.setProtectionMode(miners[1], miners[1].getHeldItem(), true);
                miners[2].isDead = true;
                handler.onPlayerLoggedOut(new PlayerEvent.PlayerLoggedOutEvent(miners[3]));
                handler.onPlayerChangedDimension(new PlayerEvent.PlayerChangedDimensionEvent(miners[4], 0, -1));
                handler.onPlayerRespawn(new PlayerEvent.PlayerRespawnEvent(miners[5]));
                next();
            }
            case 4 -> {
                if (age < 8) return;
                verifyStopped();
                report.append(
                    "switched stack, protection, death, logout, dimension and respawn callbacks stopped work\n");
                player = miner("VeinBackfill", VEIN);
                ItemUniversalWand.setOreBackfillEnabled(player, player.getHeldItem(), true);
                vein(160, Blocks.gold_ore);
                veto(10, 162, 7);
                mine(player, 3, 160, 4);
                world.setBlock(3, 160, 4, Blocks.glass);
                next();
            }
            case 5 -> {
                if (count(player, Blocks.gold_ore) < VEIN - 1) return;
                require(vetoed && count(player, Blocks.gold_ore) == VEIN - 1, "protected target or drops");
                for (int x = 3; x <= 10; x++) for (int y = 160; y < 163; y++) for (int z = 4; z <= 7; z++) {
                    Block expected = x == 3 && y == 160 && z == 4 ? Blocks.glass
                        : x == vetoX && y == vetoY && z == vetoZ ? Blocks.gold_ore : Blocks.stone;
                    require(world.getBlock(x, y, z) == expected, "unexpected ore backfill " + x + "," + y + "," + z);
                }
                report.append("95 silk drops, 94 stone backfills, vetoed ore and replacement glass preserved\n");
                player = miner("GapMine", 3);
                ItemUniversalWand.setEnhancedChain(player, player.getHeldItem(), true);
                ItemUniversalWand.setEnhancedChainRadius(player, player.getHeldItem(), 32);
                for (int x : new int[] { 3, 36, 69 }) world.setBlock(x, 192, 4, Blocks.gold_block);
                mine(player, 3, 192, 4);
                require(count(player, Blocks.gold_block) == 1, "long gap did not yield");
                UniversalWandMiningHandler.setKeyHeld(player, false);
                next();
            }
            case 6 -> {
                int count = count(player, Blocks.gold_block);
                if (count < 3) return;
                require(count == 3 && world.isAirBlock(69, 192, 4), "gap did not reset across ticks");
                report.append("gap=32, targets 33 and 66 reached after ")
                    .append(age)
                    .append(" ticks\n");
                startMiners();
                verifyProgress(true);
                handler.onWorldUnload(new WorldEvent.Unload(world));
                next();
            }
            case 7 -> {
                if (age < 8) return;
                verifyStopped();
                startMiners();
                verifyProgress(true);
                new UniversalWandLoader().serverStopping();
                next();
            }
            case 8 -> {
                if (age < 8) return;
                verifyStopped();
                report.append("world unload and serverStopping cancelled queued work with settled drops\n");
                MinecraftForge.EVENT_BUS.unregister(this);
                FMLCommonHandler.instance()
                    .bus()
                    .unregister(this);
                Files.writeString(Path.of(System.getProperty("gtnr.bench.output"), "result.txt"), report);
                MinecraftServer.getServer()
                    .initiateShutdown();
            }
            default -> throw new AssertionError(stage);
        }
    }

    private void next() {
        age = 0;
        stage++;
    }

    private void instant() {
        player = miner("ShortMine", 23);
        for (int i = 0; i < 25; i++) world.setBlock(3 + i % 5, 72, 3 + i / 5, Blocks.gold_block);
        veto(3, 72, 3);
        UniversalWandMiningHandler.setKeyHeld(player, true);
        require(!player.theItemInWorldManager.tryHarvestBlock(3, 72, 3) && vetoed, "origin veto ignored");
        require(count(player, Blocks.gold_block) == 0, "drops from vetoed origin");
        vetoX = -1;
        mine(player, 3, 72, 3);
        require(count(player, Blocks.gold_block) == 23, "23-block chain was not immediate");
        ItemUniversalWand.setEnhancedChain(player, player.getHeldItem(), true);
        ItemUniversalWand.setEnhancedChainRadius(player, player.getHeldItem(), 2);
        for (int x : new int[] { 3, 5, 6 }) world.setBlock(x, 78, 3, Blocks.gold_block);
        mine(player, 3, 78, 3);
        require(count(player, Blocks.gold_block) == 26, "small gap not immediate");
        report.append("origin veto, immediate 23 blocks and 3 through a short gap\n");
    }

    private void startMiners() {
        for (int i = 0; i < PLAYERS; i++) {
            miners[i] = miner("Miner" + i, VEIN);
            int height = 90 + 10 * i;
            vein(height, Blocks.gold_block);
            mine(miners[i], 3, height, 4);
        }
    }

    private boolean verifyProgress(boolean first) {
        boolean complete = true;
        int total = 0;
        for (int i = 0; i < PLAYERS; i++) {
            int count = count(miners[i], Blocks.gold_block);
            int delta = count - (first ? 1 : counts[i]);
            require(delta >= 0 && delta <= 32, "invalid slice " + i + " delta " + delta);
            require(count <= VEIN && count + remaining(90 + 10 * i) == VEIN, "drops lost or duplicated " + i);
            if (!first && age >= PLAYERS) require(count > 1, "player starved " + i);
            complete &= count == VEIN;
            total += delta;
            counts[i] = count;
        }
        require(total <= 128, "global extra-block budget exceeded");
        return complete;
    }

    private void verifyStopped() {
        for (int i = 0; i < PLAYERS; i++) {
            require(
                count(miners[i], Blocks.gold_block) == counts[i] && remaining(90 + 10 * i) == VEIN - counts[i],
                "stale work or lost drops " + i);
        }
    }

    private void veto(int x, int y, int z) {
        vetoX = x;
        vetoY = y;
        vetoZ = z;
        vetoed = false;
    }

    private void vein(int height, Block block) {
        for (int x = 3; x <= 10; x++)
            for (int y = height; y < height + 3; y++) for (int z = 4; z <= 7; z++) world.setBlock(x, y, z, block);
    }

    private int remaining(int height) {
        int left = 0;
        for (int x = 3; x <= 10; x++) for (int y = height; y < height + 3; y++)
            for (int z = 4; z <= 7; z++) if (world.getBlock(x, y, z) == Blocks.gold_block) left++;
        return left;
    }

    private EntityPlayerMP miner(String name, int limit) {
        MinecraftServer server = MinecraftServer.getServer();
        var miner = new EntityPlayerMP(
            server,
            world,
            new GameProfile(UUID.randomUUID(), name),
            new ItemInWorldManager(world));
        new NetHandlerPlayServer(server, new NetworkManager(false), miner) {

            @Override
            public void sendPacket(Packet packet) {}
        };
        miner.theItemInWorldManager.setGameType(WorldSettings.GameType.SURVIVAL);
        miner.setPosition(3, 80, 4);
        ItemStack wand = new ItemStack(ItemLoader.universalWand);
        miner.inventory.setInventorySlotContents(0, wand);
        ItemUniversalWand.setProtectionMode(miner, wand, false);
        ItemUniversalWand.setInventoryCollection(miner, wand, true);
        ItemUniversalWand.setEnhancedChain(miner, wand, false);
        ItemUniversalWand.setMaxMiningCount(miner, wand, limit);
        ItemUniversalWand.setEnchantMode(miner, wand, ItemUniversalWand.EnchantMode.SILK);
        return miner;
    }

    private static void mine(EntityPlayerMP miner, int x, int y, int z) {
        UniversalWandMiningHandler.setKeyHeld(miner, true);
        require(miner.theItemInWorldManager.tryHarvestBlock(x, y, z), "origin failed");
    }

    private static int count(EntityPlayerMP miner, Block block) {
        int count = 0;
        for (ItemStack stack : miner.inventory.mainInventory)
            if (stack != null && stack.getItem() == Item.getItemFromBlock(block)) count += stack.stackSize;
        return count;
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
