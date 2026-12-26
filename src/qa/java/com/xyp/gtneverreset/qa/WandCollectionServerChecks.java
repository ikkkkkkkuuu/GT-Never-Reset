package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.ForgeEventFactory;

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

    private TileWireless access;
    private int ticks;
    private IMEMonitor<IAEItemStack> storage;
    private PlayerSource source;

    @Mod.EventHandler
    public void start(FMLServerStartedEvent event) {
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
            var definitions = AEApi.instance()
                .definitions();
            var blocks = definitions.blocks();
            place(world, 5, blocks.energyCellCreative());
            place(world, 4, blocks.wireless());
            access = (TileWireless) world.getTileEntity(4, 100, 8);
            access.setOrientation(ForgeDirection.WEST, ForgeDirection.UP);
            place(world, 6, blocks.drive());
            ((TileDrive) world.getTileEntity(6, 100, 8)).getInternalInventory()
                .setInventorySlotContents(
                    0,
                    definitions.items()
                        .cell1k()
                        .maybeStack(1)
                        .get());
            return;
        }
        require(++ticks < 240, "ME network did not activate");
        if (ticks < 40 || !access.isActive() || access.getLocatableSerial() == 0) return;
        FMLCommonHandler.instance()
            .bus()
            .unregister(this);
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
        storage = access.getGrid()
            .<IStorageGrid>getCache(IStorageGrid.class)
            .getItemInventory();
        source = new PlayerSource(player, access);
        checkCollection(player);
        Files.writeString(Path.of(System.getProperty("gtnr.bench.output"), "result.txt"), "PASS\n");
        server.initiateShutdown();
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
