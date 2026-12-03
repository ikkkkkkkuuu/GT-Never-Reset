package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import net.minecraft.entity.item.EntityItem;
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
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.S2FPacketSetSlot;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings.GameType;
import net.minecraft.world.chunk.storage.AnvilChunkLoader;
import net.minecraft.world.chunk.storage.RegionFileCache;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.util.Constants.NBT;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.crafting.quantum.ae2.QuantumCraftingCpuCluster;
import com.xyp.gtneverreset.common.machine.multiblock.QuantumComputer;
import com.xyp.gtneverreset.common.me.storage.MachineStorageTransfer;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import appeng.api.config.Actionable;
import appeng.api.storage.data.IAEStack;
import appeng.api.util.WorldCoord;
import appeng.crafting.MECraftingInventory;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.enums.Materials;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.common.items.IDMetaTool01;
import gregtech.common.items.MetaGeneratedTool01;
import io.netty.buffer.Unpooled;

@Mod(
    modid = "gtnrquantumstorageserverqa",
    name = "Quantum CPU storage dedicated server QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class QuantumStorageServerChecks {

    private static final int Y = 12;
    private static final int ITEM_TYPES = 96;
    private static final int TAG_BYTES = 512;
    private static final long FLUID_AMOUNT = 4_000_000_000L;
    private static final String RECOVERY_TAG = "cpuRecovery";
    private static final String INVENTORY_TAG = "inventory";

    private final List<IAEStack<?>> expected = new ArrayList<>();
    private MinecraftServer server;
    private WorldServer world;
    private EntityPlayerMP player;
    private int sourceX, destinationX, z;
    private Path sidecar;
    private long started;
    private boolean checking, flushedPendingSave;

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
            player.theItemInWorldManager.setGameType(GameType.SURVIVAL);
            player.capabilities.allowEdit = true;
            var spawn = world.getSpawnPoint();
            sourceX = spawn.posX + 4;
            destinationX = sourceX + 2;
            z = spawn.posZ + 4;
            player.setPosition(sourceX + 0.5, Y, z + 3.5);
            world.setBlock(sourceX, Y - 1, z, Blocks.stone);
            world.setBlock(destinationX, Y - 1, z, Blocks.stone);

            ItemStack fresh = GTNRItemList.QuantumComputer.get(1);
            player.inventory.setInventorySlotContents(player.inventory.currentItem, fresh);
            require(
                place(fresh, sourceX) && fresh.stackSize == 0,
                "normal placement did not create a quantum computer");
            started = world.getTotalWorldTime();
            checking = true;
            FMLCommonHandler.instance()
                .bus()
                .register(this);
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (!checking || event.phase != TickEvent.Phase.END) return;
        try {
            long elapsed = world.getTotalWorldTime() - started;
            if (sidecar == null) {
                if (elapsed >= 5) relocateComputer();
                return;
            }
            require(elapsed < 480, "quantum CPU storage recovery never reached disk");
            if (Files.exists(sidecar)) {
                if (elapsed >= 80 && !flushedPendingSave) {
                    // Flush the checkpoint from the native queue if this fresh world's spawn writes are still ahead of
                    // it.
                    chunkLoader().saveExtraData();
                    flushedPendingSave = true;
                }
                return;
            }
            QuantumComputer recovered = computer(destinationX);
            require(
                recovered != null && recovered.cpus.size() == 1,
                "CPU recovery did not restore the expected inventory");
            verifyInventory(
                recovered.cpus.get(0)
                    .getInventory());
            verifyRegionContents();
        } catch (Throwable failure) {
            finish(failure);
            return;
        }
        finish(null);
    }

    private void relocateComputer() throws Exception {
        QuantumComputer source = computer(sourceX);
        require(source != null && !source.isActive(), "fixture requires a real unformed quantum computer");
        seed(source, sourceX);

        ItemStack recovered = harvestAndPickup(GTNRItemList.QuantumComputer.get(1), sourceX);
        NBTTagCompound tag = recovered.getTagCompound();
        var format = MachineStorageTransfer.QUANTUM_CPU;
        require(
            tag != null && tag.hasKey(format.tokenKey(), NBT.TAG_STRING),
            "controller drop has no CPU storage reference");
        require(!tag.hasKey(RECOVERY_TAG, NBT.TAG_LIST), "regular CPU pickup copied its inventory into item NBT");
        String token = UUID.fromString(tag.getString(format.tokenKey()))
            .toString();
        sidecar = DimensionManager.getCurrentSaveRootDirectory()
            .toPath()
            .resolve("data")
            .resolve(format.filePrefix() + token + ".dat");
        require(Files.isRegularFile(sidecar), "quantum controller was picked up without its stored CPU payload");

        ItemStack received = roundTripSlot(recovered);
        player.inventory.setInventorySlotContents(player.inventory.currentItem, received);
        require(place(received, destinationX), "controller with a round-tripped CPU reference could not be placed");
        require(
            computer(destinationX) != null && received.stackSize == 0,
            "replacement did not consume the controller");
        started = world.getTotalWorldTime();
    }

    private void seed(QuantumComputer computer, int x) throws Exception {
        var position = new WorldCoord(x, Y, z);
        var cpu = new QuantumCraftingCpuCluster(position, position);
        cpu.setVirtualCPUOwner(computer);
        computer.cpus.add(cpu);
        var random = new Random(42);
        for (int index = 0; index < ITEM_TYPES; index++) {
            ItemStack item = new ItemStack(Items.diamond);
            byte[] bytes = new byte[TAG_BYTES];
            random.nextBytes(bytes);
            NBTTagCompound tag = new NBTTagCompound();
            tag.setByteArray("gtnr_fixture", bytes);
            item.setTagCompound(tag);
            expected.add(
                AEItemStack.create(item)
                    .setStackSize(index + 1L));
        }
        expected.add(
            AEFluidStack.create(new FluidStack(FluidRegistry.WATER, 1))
                .setStackSize(FLUID_AMOUNT));
        for (var stack : expected) cpu.getInventory()
            .injectItems(stack.copy(), Actionable.MODULATE);
        verifyInventory(cpu.getInventory());

        var cpuTag = new NBTTagCompound();
        cpuTag.setTag(
            INVENTORY_TAG,
            cpu.getInventory()
                .writeInventory());
        var inline = new NBTTagList();
        inline.appendTag(cpuTag);
        var itemTag = new NBTTagCompound();
        itemTag.setTag(RECOVERY_TAG, inline);
        require(
            CompressedStreamTools.compress(itemTag).length > Short.MAX_VALUE,
            "fixture inventory fits in the slot packet");
    }

    private ItemStack harvestAndPickup(ItemStack controller, int x) {
        ItemStack wrench = MetaGeneratedTool01.INSTANCE
            .getToolWithStats(IDMetaTool01.WRENCH.ID, 1, Materials.TungstenSteel, Materials.Steel, null);
        player.inventory.setInventorySlotContents(player.inventory.currentItem, wrench);
        require(
            world.getBlock(x, Y, z)
                .canHarvestBlock(player, world.getBlockMetadata(x, Y, z)),
            "the fixture wrench cannot harvest the placed controller");
        require(player.theItemInWorldManager.tryHarvestBlock(x, Y, z), "survival harvest rejected the controller");
        require(world.isAirBlock(x, Y, z), "survival harvest did not remove the controller");
        player.inventory.setInventorySlotContents(player.inventory.currentItem, null);

        EntityItem found = null;
        var area = AxisAlignedBB.getBoundingBox(x - 1, Y - 1, z - 1, x + 2, Y + 2, z + 2);
        for (Object entry : world.getEntitiesWithinAABB(EntityItem.class, area)) {
            EntityItem entity = (EntityItem) entry;
            if (!entity.getEntityItem()
                .isItemEqual(controller)) continue;
            require(found == null, "harvest dropped more than one controller");
            found = entity;
        }
        require(found != null, "harvest did not drop the quantum controller");
        found.delayBeforeCanPickup = 0;
        found.onCollideWithPlayer(player);
        ItemStack held = player.inventory.getCurrentItem();
        require(
            found.isDead && held != null && held.isItemEqual(controller) && held.stackSize == 1,
            "pickup lost its controller");
        return held;
    }

    private static ItemStack roundTripSlot(ItemStack recovered) throws Exception {
        var buffer = new PacketBuffer(Unpooled.buffer());
        try {
            new S2FPacketSetSlot(0, 36, recovered).writePacketData(buffer);
            var decoded = new S2FPacketSetSlot();
            decoded.readPacketData(buffer);
            // The packet getter is client-only; the actual decoded field is present on both sides.
            var stackField = S2FPacketSetSlot.class.getDeclaredField("field_149178_c");
            stackField.setAccessible(true);
            ItemStack restored = (ItemStack) stackField.get(decoded);
            require(
                ItemStack.areItemStacksEqual(recovered, restored) && !buffer.isReadable(),
                "slot sync changed the drop");
            return restored;
        } finally {
            buffer.release();
        }
    }

    private void verifyRegionContents() throws Exception {
        var loader = chunkLoader();
        loader.saveChunk(world, world.getChunkFromBlockCoords(destinationX, z));
        loader.saveExtraData();
        try (var input = RegionFileCache.getChunkInputStream(loader.chunkSaveLocation, destinationX >> 4, z >> 4)) {
            require(input != null, "the quantum chunk did not reach disk");
            NBTTagList tiles = CompressedStreamTools.read(input)
                .getCompoundTag("Level")
                .getTagList("TileEntities", NBT.TAG_COMPOUND);
            for (int index = 0; index < tiles.tagCount(); index++) {
                NBTTagCompound tile = tiles.getCompoundTagAt(index);
                if (tile.getInteger("x") != destinationX || tile.getInteger("y") != Y || tile.getInteger("z") != z)
                    continue;
                require(
                    !tile.hasKey(MachineStorageTransfer.QUANTUM_CPU.tokenKey()),
                    "the saved CPU kept a pending reference");
                NBTTagList clusters = tile.getTagList("clusters", NBT.TAG_COMPOUND);
                require(clusters.tagCount() == 1, "the chunk did not persist the recovered CPU cluster");
                var inv = new MECraftingInventory();
                inv.readInventory(
                    clusters.getCompoundTagAt(0)
                        .getTagList(INVENTORY_TAG, NBT.TAG_COMPOUND));
                verifyInventory(inv);
                return;
            }
        }
        throw new AssertionError("quantum computer not found in the saved region");
    }

    private AnvilChunkLoader chunkLoader() {
        return (AnvilChunkLoader) world.theChunkProviderServer.currentChunkLoader;
    }

    private void verifyInventory(MECraftingInventory inventory) {
        int types = 0;
        for (var channel : inventory.getInventoryMap()
            .values()) {
            for (var stack : channel) if (stack.getStackSize() > 0) types++;
        }
        require(types == expected.size(), "CPU inventory holds an unexpected number of stack identities");
        for (var stack : expected) {
            var actual = inventory.getAvailableItem(stack);
            require(
                actual != null && actual.getStackSize() == stack.getStackSize(),
                "CPU recovery changed a tagged item count or the fluid amount");
        }
    }

    private boolean place(ItemStack item, int x) {
        return ForgeHooks
            .onPlaceItemIntoWorld(item, player, world, x, Y - 1, z, ForgeDirection.UP.ordinal(), .5F, 1F, .5F);
    }

    private QuantumComputer computer(int x) {
        return world.getTileEntity(x, Y, z) instanceof IGregTechTileEntity tile
            && tile.getMetaTileEntity() instanceof QuantumComputer computer ? computer : null;
    }

    private void finish(Throwable failure) throws Exception {
        checking = false;
        try {
            Files.writeString(
                Path.of(System.getProperty("gtnr.projector.server.result")),
                failure == null ? "PASS\n" : "FAIL " + failure + "\n");
            if (failure != null) throw new AssertionError("quantum CPU storage dedicated-server regression", failure);
        } finally {
            server.initiateShutdown();
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
