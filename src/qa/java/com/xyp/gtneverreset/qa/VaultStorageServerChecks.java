package com.xyp.gtneverreset.qa;

import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.storage.AnvilChunkLoader;
import net.minecraft.world.chunk.storage.RegionFileCache;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.Constants.NBT;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.sun.management.ThreadMXBean;
import com.xyp.gtneverreset.common.machine.hatch.VaultPortHatch;
import com.xyp.gtneverreset.common.machine.multiblock.SingularityDataHub;
import com.xyp.gtneverreset.common.me.storage.MachineStorageTransfer;
import com.xyp.gtneverreset.loader.BlockLoader;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import appeng.api.config.Actionable;
import appeng.api.storage.StorageChannel;
import appeng.api.storage.data.IAEStack;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.BaseMetaTileEntity;

@Mod(
    modid = "gtnrvaultstorageserverqa",
    name = "Vault storage dedicated server QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class VaultStorageServerChecks {

    private static final int Y = 12;
    private static final long ITEM_COUNT = 3_000_000_000L;
    private static final long FLUID_AMOUNT = 4_000_000_000L;

    private MinecraftServer server;
    private WorldServer world;
    private EntityPlayerMP player;
    private MachineStorageTransfer transfer;
    private int x, z;
    private long checkpointDrain, deadline;
    private boolean denyPlacement, denied, checking, drained;

    @Mod.EventHandler
    public void ready(FMLServerStartedEvent event) throws Exception {
        server = MinecraftServer.getServer();
        try {
            world = server.worldServerForDimension(0);
            player = FakePlayerFactory.getMinecraft(world);
            new NetHandlerPlayServer(server, new NetworkManager(false), player) {

                @Override
                public void sendPacket(Packet packet) {}
            };
            player.capabilities.allowEdit = true;
            var spawn = world.getSpawnPoint();
            x = spawn.posX + 4;
            z = spawn.posZ + 4;
            world.setBlock(x, Y - 1, z, Blocks.stone);
            require(world.isAirBlock(x, Y, z), "vault fixture requires an empty placement cell");
            player.setPosition(x + 0.5, Y, z + 3.5);

            String token = UUID.randomUUID()
                .toString();
            transfer = new MachineStorageTransfer(
                DimensionManager.getCurrentSaveRootDirectory(),
                token,
                MachineStorageTransfer.VAULT);
            transfer.writePayload(payload());
            ItemStack item = GTNRItemList.SingularityDataHub.get(1);
            NBTTagCompound itemTag = new NBTTagCompound();
            itemTag.setString(MachineStorageTransfer.VAULT.tokenKey(), token);
            item.setTagCompound(itemTag);
            ItemStack original = item.copy();
            player.inventory.setInventorySlotContents(player.inventory.currentItem, item);

            MinecraftForge.EVENT_BUS.register(this);
            denyPlacement = true;
            place(item);
            require(denied && world.isAirBlock(x, Y, z), "Forge did not cancel and roll back the provisional vault");
            require(
                ItemStack.areItemStacksEqual(original, player.inventory.getCurrentItem()),
                "cancelled vault placement changed the selected item or its storage reference");
            require(transfer.readPayload() != null, "cancelled vault placement consumed its only storage copy");

            denyPlacement = false;
            require(place(item), "valid vault placement was rejected");
            require(vault() != null && item.stackSize == 0, "vault was not placed by the normal item path");
            checkpointDrain = world.getTotalWorldTime() + 120;
            deadline = world.getTotalWorldTime() + 600;
            checking = true;
            FMLCommonHandler.instance()
                .bus()
                .register(this);
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    @SubscribeEvent
    public void placeEvent(BlockEvent.PlaceEvent event) {
        if (denyPlacement && event.world == world
            && event.player == player
            && event.x == x
            && event.y == Y
            && event.z == z) {
            denied = true;
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (!checking || event.phase != TickEvent.Phase.END) return;
        try {
            long now = world.getTotalWorldTime();
            require(now < deadline, "vault recovery did not reach its committed checkpoint");
            if (!drained && now >= checkpointDrain && transfer.readPayload() != null) {
                // The test starts in a fresh world. Drain queued Anvil writes without waiting for spawn saves.
                world.theChunkProviderServer.currentChunkLoader.saveExtraData();
                drained = true;
            }
            if (transfer.readPayload() != null) return;
            SingularityDataHub vault = vault();
            require(vault != null, "placed vault disappeared before recovery");
            var item = vault.getStoredItem(new ItemStack(Items.diamond));
            var fluid = vault.getStoredFluid(new FluidStack(FluidRegistry.WATER, 1));
            require(
                item != null && item.getStackSize() == ITEM_COUNT,
                "vault did not restore the exact long item count");
            require(
                fluid != null && fluid.getStackSize() == FLUID_AMOUNT,
                "vault did not restore the exact long fluid amount");
            require(vault.itemsCount() == 1 && vault.fluidsCount() == 1, "portable recovery missed type counts");
            verifyRegionContents();
            verifyVaultPort(vault);
        } catch (Throwable failure) {
            finish(failure);
            return;
        }
        finish(null);
    }

    private void verifyRegionContents() throws Exception {
        var loader = (AnvilChunkLoader) world.theChunkProviderServer.currentChunkLoader;
        loader.saveChunk(world, world.getChunkFromBlockCoords(x, z));
        loader.saveExtraData();
        try (var input = RegionFileCache.getChunkInputStream(loader.chunkSaveLocation, x >> 4, z >> 4)) {
            require(input != null, "the vault chunk did not reach disk");
            NBTTagList tiles = CompressedStreamTools.read(input)
                .getCompoundTag("Level")
                .getTagList("TileEntities", NBT.TAG_COMPOUND);
            for (int i = 0; i < tiles.tagCount(); i++) {
                NBTTagCompound tile = tiles.getCompoundTagAt(i);
                if (tile.getInteger("x") != x || tile.getInteger("y") != Y || tile.getInteger("z") != z) continue;
                NBTTagList items = tile.getTagList("STORE_ITEM", NBT.TAG_COMPOUND);
                NBTTagList fluids = tile.getTagList("STORE_FLUID", NBT.TAG_COMPOUND);
                require(
                    !tile.hasKey(MachineStorageTransfer.VAULT.tokenKey()),
                    "completed vault kept its pending portable reference");
                require(items.tagCount() == 1 && fluids.tagCount() == 1, "vault contents were not saved to the chunk");
                var item = AEItemStack.loadItemStackFromNBT(items.getCompoundTagAt(0));
                var fluid = AEFluidStack.loadFluidStackFromNBT(fluids.getCompoundTagAt(0));
                require(
                    item != null && item.getItem() == Items.diamond && item.getStackSize() == ITEM_COUNT,
                    "disk item quantity differed from recovered stock");
                require(
                    fluid != null && fluid.getFluid() == FluidRegistry.WATER && fluid.getStackSize() == FLUID_AMOUNT,
                    "disk fluid amount differed from recovered stock");
                return;
            }
        }
        throw new AssertionError("vault tile NBT was not in the region file");
    }

    private void verifyVaultPort(SingularityDataHub vault) {
        var tile = vault.getBaseMetaTileEntity();
        tile.setFrontFacing(ForgeDirection.NORTH);
        vault.construct(new ItemStack(Items.stick), false);
        world.setBlock(x, Y + 1, z, GregTechAPI.sBlockMachines, 0, 3);
        var portTile = (BaseMetaTileEntity) world.getTileEntity(x, Y + 1, z);
        portTile.setInitialValuesAsNBT(
            null,
            (short) GTNRItemList.VaultPortHatch.get(1)
                .getItemDamage());
        var port = new RecordingPort(portTile);
        require(vault.checkStructure(true, tile) && port.controller == vault, "vault failed to bind the port");
        require(port.updates == 2, "initial binding did not publish both stored types");
        require(vault.checkStructure(true, tile) && port.controller == vault, "vault lost its unchanged port");
        require(port.updates == 2, "unchanged structure repeated inventory updates: " + port.updates);

        world.setBlockToAir(x + 1, Y + 1, z);
        require(
            !vault.checkStructure(true, tile) && port.controller == null && port.updates == 4,
            "invalid structure must withdraw both stored types once");
        world.setBlock(x + 1, Y + 1, z, BlockLoader.eddingtonWallCasing);
        require(
            vault.checkStructure(true, tile) && port.controller == vault && port.updates == 6,
            "repaired vault did not rebind exactly once");
        var replacement = new RecordingPort(portTile);
        require(
            vault.checkStructure(true, tile) && port.controller == null
                && port.updates == 8
                && replacement.controller == vault
                && replacement.updates == 2,
            "port replacement did not move the stock");
        verifyPortAcceptance(vault, replacement);
        verifyTypeCounts(replacement);
    }

    private void verifyTypeCounts(RecordingPort port) {
        var vault = new SingularityDataHub("vault_count_qa");
        var tile = new BaseMetaTileEntity();
        tile.setWorldObj(world);
        tile.setMetaTileEntity(vault);
        vault.setBaseMetaTileEntity(tile);
        vault.loadNBTData(payload());
        vault.locked = false;
        var emerald = new ItemStack(Items.emerald, 3);
        var lava = new FluidStack(FluidRegistry.LAVA, 3);
        vault.injectItems(emerald, false);
        vault.injectFluids(lava, false);
        require(vault.itemsCount() == 1 && vault.fluidsCount() == 1, "simulation changed type counts");
        vault.injectItems(emerald, true);
        vault.injectFluids(
            AEFluidStack.create(lava)
                .setCraftable(true)
                .setCountRequestable(7),
            true);
        var item = AEItemStack.create(emerald)
            .setStackSize(2);
        var fluid = AEFluidStack.create(lava)
            .setStackSize(2);
        vault.injectItems(item, true);
        vault.injectFluids(fluid, true);
        require(vault.itemsCount() == 2 && vault.fluidsCount() == 2, "stack merge added types");
        vault.extractItems(item, true);
        vault.extractFluids(fluid, true);
        var saved = new NBTTagCompound();
        vault.saveNBTData(saved);
        vault.loadNBTData(saved);
        vault.locked = false;
        require(vault.itemsCount() == 2 && vault.fluidsCount() == 2, "reload missed types");
        port.batches = 0;
        port.itemDelta = port.fluidDelta = 0;
        port.bind(vault);
        require(
            port.batches == 2 && port.itemDelta == ITEM_COUNT + 3 && port.fluidDelta == FLUID_AMOUNT + 3,
            "rebind did not publish both channels exactly once");
        port.unbind();
        require(port.batches == 4 && port.itemDelta == 0 && port.fluidDelta == 0, "signed withdrawal mismatch");
        item.setStackSize(3);
        fluid.setStackSize(3);
        require(
            vault.extractItems(item, true) == 3 && vault.extractFluids(fluid, true) == 3,
            "withdrawal modified live stacks");
        require(vault.itemsCount() == 1 && vault.fluidsCount() == 1, "last-unit removal missed");
        vault.injectItems(item, true);
        vault.injectFluids(fluid, true);
        require(vault.itemsCount() == 2 && vault.fluidsCount() == 2, "restoring depleted types missed");
    }

    private void verifyPortAcceptance(SingularityDataHub vault, RecordingPort port) {
        var other = new SingularityDataHub("vault_qa") {

            @Override
            public long itemsCount() {
                throw new AssertionError("AE scanned all stored item types");
            }

            @Override
            public long fluidsCount() {
                throw new AssertionError("AE scanned all stored fluid types");
            }
        };
        var base = new BaseMetaTileEntity();
        base.setWorldObj(world);
        base.setMetaTileEntity(other);
        other.setBaseMetaTileEntity(base);
        other.mMachine = true;
        other.portHatch = port;
        port.bind(other);
        require(
            !vault.checkStructure(true, vault.getBaseMetaTileEntity()) && port.controller == other,
            "vault took another controller's port");

        var item = AEItemStack.create(new ItemStack(Items.diamond));
        var fluid = AEFluidStack.create(new FluidStack(FluidRegistry.WATER, 1));
        require(
            !port.itemHandler.canAccept(item) && !port.fluidHandler.canAccept(fluid),
            "locked vault accepted stock");
        other.locked = false;
        var itemProbe = item.copy()
            .setStackSize(0);
        var fluidProbe = fluid.copy()
            .setStackSize(0);
        require(
            port.itemHandler.canAccept(itemProbe) && port.fluidHandler.canAccept(fluidProbe)
                && itemProbe.getStackSize() == 0
                && fluidProbe.getStackSize() == 0
                && other.getUsedStorageBytes() == 0,
            "AE insertion probes must be read-only");
        checkRepeatedTransfers(other, port);
        for (int i = 0; i < 8; i++) {
            var bulk = AEItemStack.create(new ItemStack(Items.dye, 1, i))
                .setStackSize(Long.MAX_VALUE);
            require(other.injectItems(bulk, true) > 0, "could not fill the vault");
        }
        require(
            other.getUsedStorageBytes() == Long.MAX_VALUE && !port.itemHandler.canAccept(item)
                && !port.fluidHandler.canAccept(fluid),
            "shared capacity did not limit both channels");
        other.setDoVoidExcess(true);
        require(
            port.itemHandler.canAccept(item) && port.fluidHandler.canAccept(fluid),
            "voiding did not accept overflow");
        other.onUnload();
        require(port.controller == null, "unloaded vault retained its port");
    }

    private static void checkRepeatedTransfers(SingularityDataHub vault, RecordingPort port) {
        var tagged = new ItemStack(Items.diamond);
        var data = new NBTTagCompound();
        data.setInteger("variant", 42);
        tagged.setTagCompound(data);
        var item = AEItemStack.create(tagged);
        var fluid = AEFluidStack.create(new FluidStack(FluidRegistry.WATER, 1));
        require(
            vault.injectItems(
                item.copy()
                    .setStackSize(8),
                true) == 8,
            "item byte boundary");
        require(
            vault.injectFluids(
                fluid.copy()
                    .setStackSize(2048),
                true) == 2048,
            "fluid byte boundary");
        require(vault.getUsedStorageBytes() == 18, "two types with one byte each");
        require(!vault.containsItems(new ItemStack(Items.diamond)), "item identity includes the tag");
        var snapshot = vault.getStoredItem(tagged);
        snapshot.setStackSize(0);
        require(
            vault.getStoredItem(tagged)
                .getStackSize() == 8,
            "independent stored stack");

        int initialUpdates = port.updates;
        ThreadMXBean bean = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
        long[] times = new long[15];
        long[] allocations = new long[times.length];
        int warmups = 5;
        int cycles = 2048;
        for (int round = -warmups; round < times.length; round++) {
            long before = bean.getCurrentThreadAllocatedBytes();
            long start = System.nanoTime();
            for (int i = 0; i < cycles; i++) {
                require(port.itemHandler.canAccept(item) && port.fluidHandler.canAccept(fluid), "probe");
                require(
                    port.itemHandler.injectItems(item, Actionable.SIMULATE, null) == null
                        && port.fluidHandler.injectItems(fluid, Actionable.SIMULATE, null) == null,
                    "simulate");
                require(vault.getUsedStorageBytes() == 18, "simulation changed byte cost");
                require(
                    port.itemHandler.injectItems(item, Actionable.MODULATE, null) == null
                        && port.fluidHandler.injectItems(fluid, Actionable.MODULATE, null) == null,
                    "insert");
                require(vault.getUsedStorageBytes() == 20, "one extra byte per channel");
                require(
                    port.itemHandler.extractItems(item, Actionable.MODULATE, null)
                        .getStackSize() == 1
                        && port.fluidHandler.extractItems(fluid, Actionable.MODULATE, null)
                            .getStackSize() == 1,
                    "extract");
            }
            if (round >= 0) {
                times[round] = System.nanoTime() - start;
                allocations[round] = bean.getCurrentThreadAllocatedBytes() - before;
            }
        }
        require(port.updates - initialUpdates == 4 * cycles * (warmups + times.length), "port notifications");
        require(item.getStackSize() == 1 && fluid.getStackSize() == 1, "request sizes changed");
        require(
            vault.extractItems(
                item.copy()
                    .setStackSize(10),
                true) == 8
                && vault.extractFluids(
                    fluid.copy()
                        .setStackSize(3000),
                    true) == 2048,
            "exact remainder");
        require(
            vault.getUsedStorageBytes() == 0 && !vault.containsItems(tagged)
                && !vault.containsFluids(new FluidStack(FluidRegistry.WATER, 1)),
            "empty vault after final withdrawal");
        require(vault.injectItems(new ItemStack(Items.diamond), true) == 1, "seed untagged diamond");
        for (int i = 0; i < 32; i++) {
            data.setInteger("variant", i);
            var changed = AEItemStack.create(tagged);
            changed.setTagCompound(new NBTTagCompound());
            require(changed.getTagCompound() == null, "empty NBT must normalize to untagged");
            require(vault.extractItems(changed, false) == 1, "stale AE hash missed an untagged item");
            require(vault.injectItems(changed, true) == 1, "retagged insertion failed");
        }
        require(vault.getUsedStorageBytes() == 13, "retagged insertions created a duplicate type");
        require(
            vault.extractItems(AEItemStack.create(new ItemStack(Items.diamond, 64)), true) == 33
                && vault.getUsedStorageBytes() == 0,
            "retagged stack did not merge with original type");
        Arrays.sort(times);
        Arrays.sort(allocations);
        System.out.printf(
            Locale.ROOT,
            "[vault-qa] cycles=%d p50=%.3f ms allocated=%d B%n",
            cycles,
            times[times.length / 2] / 1e6,
            allocations[allocations.length / 2]);
    }

    private boolean place(ItemStack item) {
        return ForgeHooks
            .onPlaceItemIntoWorld(item, player, world, x, Y - 1, z, ForgeDirection.UP.ordinal(), .5F, 1F, .5F);
    }

    private SingularityDataHub vault() {
        return world.getTileEntity(x, Y, z) instanceof IGregTechTileEntity tile
            && tile.getMetaTileEntity() instanceof SingularityDataHub vault ? vault : null;
    }

    private static NBTTagCompound payload() {
        NBTTagList items = new NBTTagList();
        NBTTagCompound item = new NBTTagCompound();
        AEItemStack.create(new ItemStack(Items.diamond))
            .setStackSize(ITEM_COUNT)
            .writeToNBT(item);
        items.appendTag(item);
        NBTTagList fluids = new NBTTagList();
        NBTTagCompound fluid = new NBTTagCompound();
        AEFluidStack.create(new FluidStack(FluidRegistry.WATER, 1))
            .setStackSize(FLUID_AMOUNT)
            .writeToNBT(fluid);
        fluids.appendTag(fluid);
        NBTTagCompound payload = new NBTTagCompound();
        payload.setTag("STORE_ITEM", items);
        payload.setTag("STORE_FLUID", fluids);
        return payload;
    }

    private void finish(Throwable failure) throws Exception {
        checking = false;
        try {
            Files.writeString(
                Path.of(System.getProperty("gtnr.projector.server.result")),
                failure == null ? "PASS\n" : "FAIL " + failure + "\n");
            if (failure != null) throw new AssertionError("vault storage dedicated-server regression", failure);
        } finally {
            server.initiateShutdown();
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class RecordingPort extends VaultPortHatch {

        private int updates;
        private int batches;
        private long itemDelta;
        private long fluidDelta;

        private RecordingPort(BaseMetaTileEntity tile) {
            super("vault_port_qa", 3, new String[0], null);
            tile.setMetaTileEntity(this);
            setBaseMetaTileEntity(tile);
        }

        @Override
        protected void postInventoryChanges(StorageChannel channel, List<IAEStack<?>> changes) {
            batches++;
            updates += changes.size();
            for (var stack : changes) {
                require(!stack.isCraftable() && stack.getCountRequestable() == 0, "non-storage flags in delta");
                if (channel == StorageChannel.ITEMS) itemDelta += stack.getStackSize();
                else if (channel == StorageChannel.FLUIDS) fluidDelta += stack.getStackSize();
                else throw new AssertionError("unexpected storage channel");
            }
        }

        @Override
        public void postUpdateItem(ItemStack stack, long amount) {
            updates++;
        }

        @Override
        public void postUpdateFluid(FluidStack stack, long amount) {
            updates++;
        }
    }
}
