package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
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

import com.xyp.gtneverreset.common.machine.multiblock.SingularityDataHub;
import com.xyp.gtneverreset.common.me.storage.MachineStorageTransfer;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;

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
            verifyRegionContents();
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
}
