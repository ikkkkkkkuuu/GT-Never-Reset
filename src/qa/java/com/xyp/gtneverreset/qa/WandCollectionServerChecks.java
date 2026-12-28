package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;

import com.mojang.authlib.GameProfile;
import com.xyp.gtneverreset.common.item.items.ItemUniversalWand;
import com.xyp.gtneverreset.common.wand.UniversalWandMiningHandler;
import com.xyp.gtneverreset.loader.ItemLoader;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.definitions.ITileDefinition;
import appeng.api.networking.security.PlayerSource;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEItemStack;
import appeng.tile.networking.TileWireless;
import appeng.tile.storage.TileDrive;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

// Run with run-machine-stress.init.gradle and
// -PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/WandCollectionServerChecks.java
@Mod(
    modid = "wandcollectionqa",
    name = "Wand collection QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class WandCollectionServerChecks {

    private TileWireless access, second;
    private EntityPlayerMP miner;
    private int stage, inventoryDrops, worldDrops;
    private long firstDrops, secondDrops;
    private int ticks;
    private IMEMonitor<IAEItemStack> storage;
    private PlayerSource source;

    @Mod.EventHandler
    public void start(FMLServerStartedEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END) return;
        var server = MinecraftServer.getServer();
        var world = server.worldServerForDimension(0);
        if (access == null) {
            access = network(world, 4);
            second = network(world, 10);
            return;
        }
        require(++ticks < 320, "ME network or chain timeout in stage " + stage);
        if (ticks < 40 || !access.isActive()
            || access.getLocatableSerial() == 0
            || !second.isActive()
            || second.getLocatableSerial() == 0) return;
        if (miner == null) {
            require(access.getGrid() != second.getGrid(), "expected independent ME grids");
            miner = newPlayer();
            storage = access.getGrid()
                .<IStorageGrid>getCache(IStorageGrid.class)
                .getItemInventory();
            source = new PlayerSource(miner, access);
            startChain(world);
            return;
        }
        if (!continueChain()) return;
        FMLCommonHandler.instance()
            .bus()
            .unregister(this);
        MinecraftForge.EVENT_BUS.unregister(this);
        UniversalWandMiningHandler.setKeyHeld(miner, false);
        storage.extractItems(gold(1_000_000), Actionable.MODULATE, source);
        var player = newPlayer();
        source = new PlayerSource(player, access);
        checkCollection(player);
        Files.writeString(
            Path.of(System.getProperty("gtnr.bench.output"), "result.txt"),
            "PASS\n" + "same-wand chain A="
                + firstDrops
                + " B="
                + secondDrops
                + " unbound="
                + inventoryDrops
                + " disabled="
                + worldDrops
                + " total=192\n");
        server.initiateShutdown();
    }

    private static TileWireless network(World world, int x) {
        var definitions = AEApi.instance()
            .definitions();
        var blocks = definitions.blocks();
        place(world, x + 1, blocks.energyCellCreative());
        place(world, x, blocks.wireless());
        TileWireless point = (TileWireless) world.getTileEntity(x, 100, 8);
        point.setOrientation(ForgeDirection.WEST, ForgeDirection.UP);
        place(world, x + 2, blocks.drive());
        ((TileDrive) world.getTileEntity(x + 2, 100, 8)).getInternalInventory()
            .setInventorySlotContents(
                0,
                definitions.items()
                    .cell1k()
                    .maybeStack(1)
                    .get());
        return point;
    }

    private static EntityPlayerMP newPlayer() {
        var server = MinecraftServer.getServer();
        var world = server.worldServerForDimension(0);
        var player = new EntityPlayerMP(
            server,
            world,
            new GameProfile(UUID.randomUUID(), "WandCollector"),
            new ItemInWorldManager(world));
        new NetHandlerPlayServer(server, new NetworkManager(false), player) {

            @Override
            public void sendPacket(Packet packet) {}
        };
        player.theItemInWorldManager.setGameType(WorldSettings.GameType.SURVIVAL);
        return player;
    }

    private void startChain(World world) {
        miner.setPosition(3.5, 115, 4.5);
        var wand = new ItemStack(ItemLoader.universalWand);
        miner.inventory.setInventorySlotContents(0, wand);
        ItemUniversalWand.setProtectionMode(miner, wand, false);
        ItemUniversalWand.setEnhancedChain(miner, wand, false);
        ItemUniversalWand.setMaxMiningCount(miner, wand, 192);
        ItemUniversalWand.setInventoryCollection(miner, wand, true);
        ItemUniversalWand.setAePriority(miner, wand, true);
        bind(access);
        for (int x = 2; x < 10; x++)
            for (int z = 4; z < 12; z++) for (int y = 110; y < 113; y++) world.setBlock(x, y, z, Blocks.gold_block);
        UniversalWandMiningHandler.setKeyHeld(miner, true);
        require(miner.theItemInWorldManager.tryHarvestBlock(2, 110, 4), "chain origin");
        firstDrops = stored();
        require(firstDrops > 0 && firstDrops <= 33 && carried(miner) == 0, "first slice did not enter A");
        bind(second);
        stage = 1;
    }

    private void bind(TileWireless point) {
        var binding = new NBTTagCompound();
        binding.setInteger("dimension", 0);
        binding.setInteger("x", point.xCoord);
        binding.setInteger("y", point.yCoord);
        binding.setInteger("z", point.zCoord);
        binding.setLong("serial", point.getLocatableSerial());
        require(ItemUniversalWand.setAeBinding(miner, miner.getHeldItem(), binding), "rebind ME");
    }

    private boolean continueChain() {
        require(stored() == firstDrops, "a later slice wrote to the old A binding");
        var secondStorage = second.getGrid()
            .<IStorageGrid>getCache(IStorageGrid.class)
            .getItemInventory();
        var stack = secondStorage.extractItems(gold(1_000_000), Actionable.SIMULATE, new PlayerSource(miner, second));
        long amount = stack == null ? 0 : stack.getStackSize();
        if (stage == 1) {
            if (amount == 0) return false;
            secondDrops = amount;
            require(carried(miner) == 0, "bound B diverted drops");
            require(ItemUniversalWand.setAeBinding(miner, miner.getHeldItem(), null), "unbind ME");
            stage = 2;
            return false;
        }
        require(amount == secondDrops, "unbound B kept collecting");
        if (stage == 2) {
            inventoryDrops = carried(miner);
            if (inventoryDrops == 0) return false;
            bind(access);
            require(ItemUniversalWand.setInventoryCollection(miner, miner.getHeldItem(), false), "disable collection");
            stage = 3;
            return false;
        }
        require(carried(miner) == inventoryDrops, "disabled collection kept using inventory");
        long total = firstDrops + secondDrops + inventoryDrops + worldDrops;
        require(total <= 192, "duplicate drops");
        return total == 192 && worldDrops > 0;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void worldDrop(EntityJoinWorldEvent event) {
        if (stage == 3 && event.entity instanceof EntityItem item
            && Block.getBlockFromItem(
                item.getEntityItem()
                    .getItem())
                == Blocks.gold_block)
            worldDrops += item.getEntityItem().stackSize;
    }

    private static void place(World world, int x, ITileDefinition definition) {
        var stack = definition.maybeStack(1)
            .get();
        world.setBlock(x, 100, 8, Block.getBlockFromItem(stack.getItem()), stack.getItemDamage(), 3);
    }

    private void checkCollection(EntityPlayerMP player) {
        ItemStack wand = new ItemStack(ItemLoader.universalWand);
        player.inventory.setInventorySlotContents(player.inventory.currentItem, wand);
        require(ItemUniversalWand.setTimeAccelerationEnabled(player, wand, true), "enable time acceleration");
        toggleBinding(player, wand);
        require(
            ItemUniversalWand.getAeBinding(wand)
                .getLong("serial") == access.getLocatableSerial(),
            "sneak use with acceleration enabled did not bind the access point");
        require(!ItemUniversalWand.setAePriority(player, wand, true), "AE accepted without collection");
        require(
            !ItemUniversalWand.isInventoryCollection(wand) && !ItemUniversalWand.isAePriority(wand),
            "AE bypassed the collection prerequisite");
        require(ItemUniversalWand.setInventoryCollection(player, wand, true), "enable collection");
        mine(player);
        require(stored() == 0 && carried(player) == 1, "collection alone must use inventory");
        require(ItemUniversalWand.setAePriority(player, wand, true), "enable AE");
        mine(player);
        require(stored() == 1 && carried(player) == 1, "AE did not receive the mined block first");

        // Measure the actual cell capacity, then make room for exactly two more blocks.
        require(storage.injectItems(gold(1_000_000), Actionable.MODULATE, source) != null, "cell did not fill");
        long full = stored();
        require(full > 2, "cell capacity too small");
        storage.extractItems(gold(2), Actionable.MODULATE, source);
        require(stored() == full - 2, "could not free two items");
        var drops = new ArrayList<ItemStack>();
        drops.add(new ItemStack(Blocks.gold_block, 5));
        try (var scope = UniversalWandMiningHandler.beginHarvest(player, 3, 100, 8)) {
            ForgeEventFactory
                .fireBlockHarvesting(drops, player.worldObj, Blocks.gold_block, 3, 100, 8, 0, 0, 1F, false, player);
            scope.complete(true);
        }
        require(
            drops.isEmpty() && stored() == full && carried(player) == 4,
            "partial insert must leave three in inventory");
        mine(player);
        require(stored() == full && carried(player) == 5, "full cell must fall back to inventory");
        require(ItemUniversalWand.setInventoryCollection(player, wand, false), "disable collection");
        require(!ItemUniversalWand.isAePriority(wand), "AE stayed active after collection was disabled");
        storage.extractItems(gold(2), Actionable.MODULATE, source);
        mine(player);
        require(stored() == full - 2 && carried(player) == 5, "disabled collection routed drops");

        require(ItemUniversalWand.setInventoryCollection(player, wand, true), "re-enable collection");
        require(!ItemUniversalWand.isAePriority(wand), "turning collection back on also enabled AE");
        require(ItemUniversalWand.setAePriority(player, wand, true), "re-enable AE");
        mine(player);
        require(stored() == full - 1 && carried(player) == 5, "collection toggle lost the binding");
        toggleBinding(player, wand);
        require(
            ItemUniversalWand.getAeBinding(wand)
                .hasNoTags(),
            "second sneak use did not unbind");
        mine(player);
        require(stored() == full - 1 && carried(player) == 6, "unbound wand did not use inventory");
    }

    private static void toggleBinding(EntityPlayerMP player, ItemStack wand) {
        player.setSneaking(true);
        player.setPositionAndRotation(1.5, 100.5 - player.getEyeHeight(), 8.5, -90, 0);
        require(
            player.theItemInWorldManager
                .activateBlockOrUseItem(player, player.worldObj, wand, 4, 100, 8, 4, 0.3125F, 0.5F, 0.5F),
            "access point interaction was not handled");
        player.setSneaking(false);
    }

    private static void mine(EntityPlayerMP player) {
        player.worldObj.setBlock(3, 100, 8, Blocks.gold_block);
        require(player.theItemInWorldManager.tryHarvestBlock(3, 100, 8), "gold block harvest failed");
    }

    private static IAEItemStack gold(long count) {
        return AEItemStack.create(new ItemStack(Blocks.gold_block))
            .setStackSize(count);
    }

    private long stored() {
        var stack = storage.extractItems(gold(1_000_000), Actionable.SIMULATE, source);
        return stack == null ? 0 : stack.getStackSize();
    }

    private static int carried(EntityPlayerMP player) {
        int total = 0;
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack != null && Block.getBlockFromItem(stack.getItem()) == Blocks.gold_block) total += stack.stackSize;
        }
        return total;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
