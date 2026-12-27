package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings.GameType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.glodblock.github.loader.ItemAndBlockHolder;
import com.gtnewhorizon.gtnhlib.util.CoordinatePacker;
import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.xyp.gtneverreset.common.packet.ProjectorBuildActionPacket.Action;
import com.xyp.gtneverreset.common.projector.ProjectorBuildActions;
import com.xyp.gtneverreset.common.projector.ProjectorBuilder;
import com.xyp.gtneverreset.common.projector.ProjectorPlan;
import com.xyp.gtneverreset.common.projector.ProjectorSimulation;
import com.xyp.gtneverreset.common.projector.ProjectorStructure;
import com.xyp.gtneverreset.config.ProjectorConfig;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;
import com.xyp.gtnrlib.animation.StructureDeploymentStyle;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.features.IWirelessTermHandler;
import appeng.api.implementations.items.IAEItemPowerStorage;
import appeng.api.networking.security.MachineSource;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEFluidStack;
import appeng.tile.networking.TileWireless;
import appeng.tile.storage.TileDrive;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.util.GTUtility;

@Mod(
    modid = "gtnrprojectorfluidqa",
    name = "Projector survival fluid generation QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class ProjectorFluidGenerationChecks {

    private static final int Y = 90;
    private static final int UNRELATED_LAVA = 377;
    private final Set<Long> structurePositions = new HashSet<>(), lavaPositions = new HashSet<>();
    private final List<Long> placementOrder = new ArrayList<>(), removalOrder = new ArrayList<>();
    private MinecraftServer server;
    private WorldServer world;
    private EntityPlayerMP player;
    private ProjectorPlan plan;
    private ProjectorStructure shape;
    private TileWireless access;
    private IMEMonitor<IAEFluidStack> fluids;
    private MachineSource source;
    private ItemStack controllerItem;
    private Phase phase;
    private long started;
    private boolean deniedDrain;
    private long wall, exposed;
    private boolean deniedWall;

    @Mod.EventHandler
    public void ready(FMLServerStartedEvent event) throws Exception {
        server = MinecraftServer.getServer();
        try {
            world = server.worldServerForDimension(0);
            ProjectorConfig.partialBuild = false;
            player = FakePlayerFactory.getMinecraft(world);
            new NetHandlerPlayServer(server, new NetworkManager(false) {

                @Override
                public boolean isChannelOpen() {
                    return true;
                }
            }, player) {

                @Override
                public void sendPacket(Packet packet) {}
            };
            player.theItemInWorldManager.setGameType(GameType.SURVIVAL);
            player.capabilities.allowEdit = true;
            var spawn = world.getSpawnPoint();
            plan = new ProjectorPlan();
            plan.selectMachine(GTNRMachineID.LargeFurnace.id);
            plan.state = ProjectorPlan.State.LOCKED;
            plan.dimension = 0;
            plan.x = spawn.posX;
            plan.y = Y;
            plan.z = spawn.posZ;
            plan.facing = ExtendedFacing.of(ForgeDirection.NORTH);
            plan.buildStyle = StructureDeploymentStyle.NONE;
            player.setPosition(plan.x + 0.5, Y, plan.z - 7);
            ItemStack projector = new ItemStack(GameRegistry.findItem("gtneverreset", "multiblock_projector"));
            plan.write(projector);
            player.inventory.currentItem = 0;
            player.inventory.setInventorySlotContents(0, projector);
            shape = ProjectorSimulation.run(plan.settings());
            captureFluidPositions();
            createNetwork();
            FMLCommonHandler.instance()
                .bus()
                .register(this);
            MinecraftForge.EVENT_BUS.register(this);
            transition(Phase.POWER);
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END || phase == null) return;
        try {
            long elapsed = world.getTotalWorldTime() - started;
            require(elapsed < 600, "projector did not complete " + phase);
            switch (phase) {
                case POWER -> {
                    if (!access.isActive() || access.getLocatableSerial() == 0) return;
                    seedNetwork();
                    require(stock() == 0, "fixture must start with no lava in ME");
                    ProjectorBuilder.request(player, 0, false);
                    transition(Phase.SHORT);
                }
                case SHORT -> {
                    if (elapsed < 80) return;
                    require(placementOrder.isEmpty(), "ordinary material shortage started placing the structure");
                    require(world.isAirBlock(plan.x, Y, plan.z), "ordinary material shortage placed the controller");
                    seedItem(controllerItem, 1);
                    ProjectorBuilder.request(player, 0, false);
                    transition(Phase.BUILD);
                }
                case BUILD -> {
                    if (placementOrder.size() < structurePositions.size()) return;
                    checkPlacementOrder();
                    checkLava();
                    require(stock() == 0, "generation changed the empty ME fluid inventory");
                    if (elapsed < 42) return;
                    checkEmission(true);
                    seedLava(UNRELATED_LAVA);
                    ProjectorBuildActions.request(player, 0, Action.UNDO, false);
                    transition(Phase.UNDO);
                }
                case UNDO -> {
                    if (elapsed < 80) return;
                    checkRemoval("undo");
                    placementOrder.clear();
                    removalOrder.clear();
                    ProjectorBuilder.request(player, 0, false);
                    transition(Phase.REBUILD);
                }
                case REBUILD -> {
                    if (placementOrder.size() < structurePositions.size()) return;
                    checkPlacementOrder();
                    checkLava();
                    require(stock() == UNRELATED_LAVA, "rebuilding spent unrelated ME lava");
                    if (elapsed < 42) return;
                    ProjectorBuildActions.request(player, 0, Action.DISMANTLE, false);
                    transition(Phase.PROTECTED_POOL);
                }
                case PROTECTED_POOL -> {
                    if (elapsed < 80) return;
                    require(deniedDrain, "protected fluid was not checked");
                    checkLava();
                    require(
                        world.getTileEntity(plan.x, Y, plan.z) instanceof IGregTechTileEntity,
                        "a protected fluid did not prevent removal of its shell");
                    for (long position : structurePositions)
                        require(blockAt(position) != Blocks.air, "shell was breached");
                    removalOrder.clear();
                    ProjectorBuildActions.request(player, 0, Action.DISMANTLE, false);
                    transition(Phase.DISMANTLE);
                }
                case DISMANTLE -> {
                    if (elapsed < 80) return;
                    checkRemoval("dismantle");
                    checkEmission(false);
                    locateWall();
                    player.theItemInWorldManager.setGameType(GameType.CREATIVE);
                    ProjectorBuilder.request(player, 0, false);
                    transition(Phase.MISSING_WALL);
                }
                case MISSING_WALL -> {
                    if (elapsed < 100) return;
                    require(deniedWall && blockAt(wall) == Blocks.air, "wall denial fixture was not active");
                    require(!isLava(blockAt(exposed)), "the projector filled a leaking pool");
                    finish(null);
                }
            }
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    @SubscribeEvent
    public void place(BlockEvent.PlaceEvent event) {
        if (phase == Phase.MISSING_WALL && event.player == player
            && CoordinatePacker.pack(event.x, event.y, event.z) == wall) {
            event.setCanceled(true);
            deniedWall = true;
            return;
        }
        if (event.player != player || phase != Phase.SHORT && phase != Phase.BUILD && phase != Phase.REBUILD) return;
        long position = CoordinatePacker.pack(event.x, event.y, event.z);
        if (lavaPositions.contains(position))
            require((event.blockSnapshot.flag & 1) == 0, "projected fluid placement notified its neighbors");
        if (structurePositions.contains(position)) placementOrder.add(position);
    }

    @SubscribeEvent
    public void remove(BlockEvent.BreakEvent event) {
        if (event.getPlayer() == player && phase == Phase.PROTECTED_POOL
            && lavaPositions.contains(CoordinatePacker.pack(event.x, event.y, event.z))) {
            deniedDrain = true;
            event.setCanceled(true);
            return;
        }
        if (event.getPlayer() != player || phase != Phase.UNDO && phase != Phase.DISMANTLE) return;
        long position = CoordinatePacker.pack(event.x, event.y, event.z);
        if (structurePositions.contains(position)) removalOrder.add(position);
    }

    private void captureFluidPositions() {
        require(shape != null && shape.failure.isEmpty() && shape.limit.isEmpty(), "Large Furnace simulation failed");
        int[] offset = new int[3];
        for (int i = 0; i < shape.size; i++) {
            Block block = shape.blocks[i];
            if (block == Blocks.air) continue;
            plan.facing.getWorldOffset(new int[] { shape.a[i], shape.b[i], shape.c[i] }, offset);
            int x = plan.x + offset[0], y = Y + offset[1], z = plan.z + offset[2];
            long position = CoordinatePacker.pack(x, y, z);
            structurePositions.add(position);
            if (isLava(block)) lavaPositions.add(position);
        }
        long expected = Arrays.stream(MultiblockStructureLoader.load("large_furnace"))
            .flatMap(Arrays::stream)
            .flatMapToInt(String::chars)
            .filter(symbol -> symbol == 'H' || symbol == 'I')
            .count();
        require(
            expected > 0 && lavaPositions.size() == expected,
            "Large Furnace simulation lost required lava sources");
        for (var material : shape.materials) {
            FluidStack fluid = GTUtility.getFluidFromDisplayStack(material.stack());
            require(fluid == null, "a fluid appeared in the material list");
        }
        int controllerIndex = shape.indexOf(0, 0, 0);
        require(controllerIndex >= 0 && shape.items[controllerIndex] != null, "fixture has no controller item");
        controllerItem = shape.items[controllerIndex];
    }

    private void createNetwork() {
        int x = plan.x + 2, z = plan.z - 7;
        var definitions = AEApi.instance()
            .definitions();
        world.setBlock(
            x,
            Y,
            z,
            definitions.blocks()
                .energyCellCreative()
                .maybeBlock()
                .get());
        world.setBlock(
            x + 1,
            Y,
            z,
            definitions.blocks()
                .drive()
                .maybeBlock()
                .get());
        world.setBlock(
            x - 1,
            Y,
            z,
            definitions.blocks()
                .wireless()
                .maybeBlock()
                .get());
        var drive = (TileDrive) world.getTileEntity(x + 1, Y, z);
        drive.setInventorySlotContents(
            0,
            definitions.items()
                .cell4k()
                .maybeStack(1)
                .get());
        drive.setInventorySlotContents(1, new ItemStack(ItemAndBlockHolder.SINGULARITY_CELL));
        access = (TileWireless) world.getTileEntity(x - 1, Y, z);
        access.setOrientation(ForgeDirection.WEST, ForgeDirection.UP);
    }

    private void seedNetwork() {
        IStorageGrid storage = access.getGrid()
            .getCache(IStorageGrid.class);
        fluids = storage.getFluidInventory();
        source = new MachineSource(access);
        for (var material : shape.materials) {
            int count = material.count() - (controllerItem.isItemEqual(material.stack()) ? 1 : 0);
            if (count > 0) seedItem(material.stack(), count);
        }
        ItemStack terminal = new ItemStack(GameRegistry.findItem("gtneverreset", "wireless_dual_interface_terminal"));
        ((IWirelessTermHandler) terminal.getItem())
            .setEncryptionKey(terminal, String.valueOf(access.getLocatableSerial()), "Projector fluid QA");
        ((IAEItemPowerStorage) terminal.getItem()).injectAEPower(terminal, 100_000);
        player.inventory.setInventorySlotContents(1, terminal);
    }

    private void seedItem(ItemStack stack, int amount) {
        var storage = access.getGrid()
            .<IStorageGrid>getCache(IStorageGrid.class)
            .getItemInventory();
        require(
            storage.injectItems(
                AEItemStack.create(stack)
                    .setStackSize(amount),
                Actionable.MODULATE,
                source) == null,
            "ME failed to seed " + stack);
    }

    private void seedLava(int amount) {
        require(
            fluids.injectItems(
                AEFluidStack.create(new FluidStack(FluidRegistry.LAVA, amount)),
                Actionable.MODULATE,
                source) == null,
            "ME failed to seed " + amount + " mB of lava");
    }

    private long stock() {
        var stack = fluids.getStorageList()
            .findPrecise(AEFluidStack.create(new FluidStack(FluidRegistry.LAVA, 1)));
        return stack == null ? 0 : stack.getStackSize();
    }

    private void checkPlacementOrder() {
        int firstFluid = placementOrder.size() - lavaPositions.size();
        require(placementOrder.size() == structurePositions.size(), "unexpected number of placement events");
        require(
            new HashSet<>(placementOrder).equals(structurePositions),
            "placement events did not cover the blueprint");
        require(
            placementOrder.get(firstFluid - 1) == CoordinatePacker.pack(plan.x, Y, plan.z),
            "projector did not place the controller before the fluid pass");
        require(
            new HashSet<>(placementOrder.subList(firstFluid, placementOrder.size())).equals(lavaPositions),
            "projector did not place every lava source after the solids");
        require(world.getTileEntity(plan.x, Y, plan.z) instanceof IGregTechTileEntity, "missing generated controller");
    }

    private void checkLava() {
        for (long position : lavaPositions) {
            require(isLavaSource(position), "real lava source missing");
        }
    }

    private void locateWall() {
        long controller = CoordinatePacker.pack(plan.x, plan.y, plan.z);
        for (long fluid : lavaPositions) {
            for (var side : ForgeDirection.VALID_DIRECTIONS) {
                if (side.offsetY != 0) continue;
                long neighbour = CoordinatePacker.pack(
                    CoordinatePacker.unpackX(fluid) + side.offsetX,
                    CoordinatePacker.unpackY(fluid),
                    CoordinatePacker.unpackZ(fluid) + side.offsetZ);
                if (neighbour != controller && structurePositions.contains(neighbour)
                    && !lavaPositions.contains(neighbour)) {
                    wall = neighbour;
                    exposed = fluid;
                    return;
                }
            }
        }
        throw new AssertionError("no external wall beside the lava");
    }

    private void checkEmission(boolean present) {
        for (long fluid : lavaPositions) {
            int x = CoordinatePacker.unpackX(fluid), y = CoordinatePacker.unpackY(fluid),
                z = CoordinatePacker.unpackZ(fluid);
            int level = world.getSavedLightValue(EnumSkyBlock.Block, x, y, z);
            require(present ? level == 15 : level < 15, "wrong block light " + level + " at " + x + "," + y + "," + z);
        }
    }

    private void checkRemoval(String action) {
        require(
            !(world.getTileEntity(plan.x, Y, plan.z) instanceof IGregTechTileEntity),
            action + " left the projected controller");
        for (long position : lavaPositions) {
            require(!isLavaSource(position), action + " left a placed lava source");
        }
        require(stock() == UNRELATED_LAVA, action + " changed the ME fluid inventory");
        require(
            removalOrder.size() == structurePositions.size() && new HashSet<>(removalOrder).equals(structurePositions),
            action + " did not remove the complete structure");
        require(
            new HashSet<>(removalOrder.subList(0, lavaPositions.size())).equals(lavaPositions),
            action + " did not clear all projected fluid before the other blocks");
    }

    private boolean isLavaSource(long position) {
        return isLava(blockAt(position)) && world.getBlockMetadata(
            CoordinatePacker.unpackX(position),
            CoordinatePacker.unpackY(position),
            CoordinatePacker.unpackZ(position)) == 0;
    }

    private static boolean isLava(Block block) {
        return block == Blocks.lava || block == Blocks.flowing_lava;
    }

    private Block blockAt(long position) {
        return world.getBlock(
            CoordinatePacker.unpackX(position),
            CoordinatePacker.unpackY(position),
            CoordinatePacker.unpackZ(position));
    }

    private void transition(Phase nextPhase) {
        phase = nextPhase;
        started = world.getTotalWorldTime();
    }

    private void finish(Throwable failure) throws Exception {
        phase = null;
        try {
            Files.writeString(
                Path.of(System.getProperty("gtnr.projector.server.result")),
                failure == null ? "PASS\n" : "FAIL " + failure + "\n");
            if (failure != null) throw new AssertionError("projector survival fluid generation regression", failure);
        } finally {
            server.initiateShutdown();
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private enum Phase {
        POWER,
        SHORT,
        BUILD,
        UNDO,
        REBUILD,
        PROTECTED_POOL,
        DISMANTLE,
        MISSING_WALL
    }
}
