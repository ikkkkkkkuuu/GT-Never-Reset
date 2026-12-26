package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings.GameType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.world.BlockEvent;

import com.gtnewhorizon.gtnhlib.util.CoordinatePacker;
import com.gtnewhorizon.structurelib.StructureEvent.StructureElementVisitedEvent;
import com.gtnewhorizon.structurelib.StructureLibAPI;
import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.gtnewhorizon.structurelib.structure.StructureUtility;
import com.xyp.gtneverreset.common.command.ProjectorSimulationCommand;
import com.xyp.gtneverreset.common.packet.ProjectorBuildActionPacket;
import com.xyp.gtneverreset.common.packet.ProjectorBuildActionPacket.Action;
import com.xyp.gtneverreset.common.projector.ProjectorBlockRemoval;
import com.xyp.gtneverreset.common.projector.ProjectorBuildLedger;
import com.xyp.gtneverreset.common.projector.ProjectorBuilder;
import com.xyp.gtneverreset.common.projector.ProjectorMachines;
import com.xyp.gtneverreset.common.projector.ProjectorPlan;
import com.xyp.gtneverreset.common.projector.ProjectorSimulation;
import com.xyp.gtneverreset.common.projector.ProjectorStructure;
import com.xyp.gtneverreset.config.ProjectorConfig;
import com.xyp.gtnrlib.animation.StructureDeploymentStyle;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.enums.ItemList;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.common.tileentities.machines.multi.MTEElectricBlastFurnace;
import io.netty.buffer.Unpooled;

@Mod(
    modid = "gtnrprojectorconstructionqa",
    name = "Projector construction action QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class ProjectorConstructionActionChecks {

    private static final String LEDGER_NAME = "GTNR_ProjectorBuilds";
    private static final int Y = 12;
    private MinecraftServer server;
    private WorldServer world;
    private EntityPlayerMP player;
    private ProjectorPlan plan;
    private List<Cell> casings;
    private final List<Long> placementOrder = new ArrayList<>(), removalOrder = new ArrayList<>();
    private Phase phase;
    private long started;
    private boolean deniedBreak;
    private ProjectorStructure assembled;
    private Set<Long> liveFootprint;
    private Cell decoy, actualOnly, alternateTier, unrelated;
    private Cell hiddenCell, visibleCell;
    private int restoredBreaks;
    private boolean deniedTurn;

    @Mod.EventHandler
    public void ready(FMLServerStartedEvent event) throws Exception {
        server = MinecraftServer.getServer();
        try {
            world = server.worldServerForDimension(0);
            ProjectorConfig.partialBuild = false;
            ProjectorConfig.placeLimit = 8;
            ProjectorConfig.removalLimit = 8;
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
            var spawn = world.getSpawnPoint();
            plan = new ProjectorPlan();
            plan.selectMachine(ProjectorMachines.idOf(ItemList.Machine_Multi_BlastFurnace.get(1)));
            plan.state = ProjectorPlan.State.LOCKED;
            plan.dimension = 0;
            plan.x = spawn.posX;
            plan.y = Y;
            plan.z = spawn.posZ;
            plan.facing = ExtendedFacing.of(ForgeDirection.NORTH);
            plan.buildStyle = StructureDeploymentStyle.NONE;
            player.setPosition(plan.x + 0.5, Y, plan.z - 4);
            ItemStack projector = new ItemStack(GameRegistry.findItem("gtneverreset", "multiblock_projector"));
            plan.write(projector);
            player.inventory.setInventorySlotContents(player.inventory.currentItem, projector);
            casings = casingPositions();
            place(casings.get(0));
            Cell obstructed = casings.get(1);
            world.setBlock(obstructed.x, obstructed.y, obstructed.z, Blocks.noteblock, 0, 3);
            require(
                world.getTileEntity(obstructed.x, obstructed.y, obstructed.z) != null
                    && !ProjectorBlockRemoval.canClear(world, obstructed.x, obstructed.y, obstructed.z),
                "non-inventory tile was considered a removable obstacle");
            world.setBlock(obstructed.x, obstructed.y, obstructed.z, Blocks.dirt, 0, 3);
            FMLCommonHandler.instance()
                .bus()
                .register(this);
            MinecraftForge.EVENT_BUS.register(this);
            setMode(GameType.SURVIVAL);
            ProjectorBuilder.request(player, 0, false);
            transition(Phase.MATERIAL_CHECK);
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END || phase == null) return;
        try {
            long elapsed = world.getTotalWorldTime() - started;
            require(elapsed < 480, "projector did not complete phase " + phase);
            Cell obstruction = casings.get(1);
            switch (phase) {
                case MATERIAL_CHECK -> {
                    if (elapsed < 42) return;
                    require(controllerIsAir(), "materials shortage placed the controller");
                    require(blockAt(obstruction) == Blocks.dirt, "materials shortage cleared an obstruction");
                    setMode(GameType.CREATIVE);
                    ProjectorBuilder.request(player, 0, false);
                    action(Action.CANCEL);
                    transition(Phase.CANCELLED);
                }
                case CANCELLED -> {
                    if (elapsed < 42) return;
                    require(controllerIsAir(), "cancelled build placed the controller");
                    require(blockAt(obstruction) == Blocks.dirt, "cancelled build cleared an obstruction");
                    ProjectorBuilder.request(player, 0, false);
                    transition(Phase.BUILDING);
                }
                case BUILDING -> {
                    if (!(world.getTileEntity(plan.x, Y, plan.z) instanceof IGregTechTileEntity controller)) return;
                    require(controller.getMetaTileID() == plan.machine, "wrong controller was placed");
                    require(matches(casings.get(0)), "pre-existing casing was changed");
                    require(matches(obstruction), "ordinary obstruction was not cleared and built over");
                    Cell changed = casings.get(2);
                    require(matches(changed), "expected casing was not placed");
                    world.setBlock(changed.x, changed.y, changed.z, Blocks.gold_block, 0, 3);
                    reloadLedger();
                    action(Action.UNDO);
                    transition(Phase.UNDOING);
                }
                case UNDOING -> {
                    if (elapsed < 41) return;
                    require(controllerIsAir(), "undo did not remove the recorded controller");
                    require(blockAt(obstruction) == Blocks.air, "undo did not remove the recorded casing");
                    require(matches(casings.get(0)), "undo removed a hand-placed casing");
                    require(blockAt(casings.get(2)) == Blocks.gold_block, "undo removed a changed block");
                    requireTopDownOrder(Set.of(pack(casings.get(2))));
                    place(casings.get(3));
                    setMode(GameType.SURVIVAL);
                    transition(Phase.DISMANTLING);
                    action(Action.DISMANTLE);
                }
                case DISMANTLING -> {
                    if (!deniedBreak || blockAt(casings.get(0)) != Blocks.air || elapsed < 4) return;
                    require(matches(casings.get(3)), "dismantle ignored Forge break protection");
                    require(blockAt(casings.get(2)) == Blocks.gold_block, "dismantle removed an unrelated block");
                    Item recovered = Item.getItemFromBlock(casings.get(0).block);
                    boolean received = false;
                    for (ItemStack stack : player.inventory.mainInventory)
                        if (stack != null && stack.getItem() == recovered) received = true;
                    require(received, "dismantle did not return the recovered casing");
                    startFormedCheck();
                }
                case FORMING -> {
                    if (elapsed < 42) return;
                    require(
                        world.getTileEntity(plan.x, Y, plan.z) instanceof IGregTechTileEntity,
                        "projector did not assemble the live machine");
                    var controller = (IGregTechTileEntity) world.getTileEntity(plan.x, Y, plan.z);
                    var machine = (MTEMultiBlockBase) controller.getMetaTileEntity();
                    require(machine.checkStructure(true, controller), "fixture machine did not form");
                    ExtendedFacing actualFacing = plan.facing;
                    plan.facing = ExtendedFacing.of(ForgeDirection.EAST);
                    pickMismatchedShape(actualFacing);
                    place(decoy);
                    require(machine.checkStructure(true, controller), "the decoy interfered with the live machine");
                    plan.write(player.getCurrentEquippedItem());
                    action(Action.DISMANTLE);
                    transition(Phase.FORMED_DISMANTLING);
                }
                case FORMED_DISMANTLING -> {
                    if (elapsed < 42) return;
                    require(controllerIsAir(), "formed dismantle did not remove the real controller");
                    require(
                        blockAt(actualOnly) == Blocks.air,
                        "formed dismantle missed a block outside the projection");
                    require(matches(decoy), "formed dismantle removed a matching block only in the stale projection");
                    for (long packed : liveFootprint) {
                        int x = CoordinatePacker.unpackX(packed), y = CoordinatePacker.unpackY(packed);
                        int z = CoordinatePacker.unpackZ(packed);
                        require(world.isAirBlock(x, y, z), "formed dismantle left a real machine block");
                    }
                    requireTopDownOrder(Set.of());
                    startFallbackCheck();
                }
                case INCOMPLETE_DISMANTLING -> {
                    if (elapsed < 42) return;
                    require(
                        blockAt(alternateTier) == Blocks.air,
                        "incomplete dismantle missed an accepted channel tier");
                    require(matches(unrelated), "incomplete dismantle removed a block the slot does not accept");
                    plan.x += 16;
                    setMode(GameType.CREATIVE);
                    plan.write(player.getCurrentEquippedItem());
                    casings = casingPositions();
                    hiddenCell = casings.get(0);
                    visibleCell = casings.get(1);
                    ProjectorBuilder.request(player, 0, false);
                    transition(Phase.VIRTUAL_CONTROLLER);
                }
                case VIRTUAL_CONTROLLER -> {
                    if (elapsed < 60) return;
                    var controller = (IGregTechTileEntity) world.getTileEntity(plan.x, Y, plan.z);
                    require(controller != null && matches(hiddenCell), "virtual controller setup failed");
                    controller.setFrontFacing(ForgeDirection.SOUTH);
                    transition(Phase.TURN_GUARD);
                    ProjectorBuilder.request(player, 0, false);
                }
                case TURN_GUARD -> {
                    if (elapsed < 60) return;
                    var controller = (IGregTechTileEntity) world.getTileEntity(plan.x, Y, plan.z);
                    require(
                        deniedTurn && controller.getFrontFacing() == ForgeDirection.SOUTH,
                        "a protected controller turned without permission");
                    controller.setFrontFacing(ForgeDirection.NORTH);
                    world.setBlockToAir(hiddenCell.x, hiddenCell.y, hiddenCell.z);
                    var renderer = new RenderingController(
                        controller.getMetaTileEntity()
                            .getMetaName());
                    renderer.setBaseMetaTileEntity(controller);
                    renderer.mMachine = true;
                    transition(Phase.RECHECK_VIRTUAL);
                    ProjectorBuilder.request(player, 0, false);
                }
                case RECHECK_VIRTUAL -> {
                    if (elapsed < 60) return;
                    require(blockAt(hiddenCell) == Blocks.air, "builder replaced a controller-owned empty cell");
                    transition(Phase.RELEASE_VIRTUAL);
                    action(Action.DISMANTLE);
                }
                case RELEASE_VIRTUAL -> {
                    if (elapsed < 60) return;
                    require(
                        controllerIsAir() && blockAt(visibleCell) == Blocks.air && blockAt(hiddenCell) == Blocks.air,
                        "dismantle left part of a rendering controller");
                    require(restoredBreaks == 1, "a controller's restored casing was not removed exactly once");
                    finish(null);
                }
            }
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    @SubscribeEvent
    public void observePlacement(BlockEvent.PlaceEvent event) {
        if (event.player == player && (phase == Phase.BUILDING || phase == Phase.FORMING))
            placementOrder.add(CoordinatePacker.pack(event.x, event.y, event.z));
    }

    @SubscribeEvent
    public void observeRemoval(BlockEvent.BreakEvent event) {
        if (event.getPlayer() != player) return;
        if (phase == Phase.TURN_GUARD && event.x == plan.x && event.y == Y && event.z == plan.z) {
            deniedTurn = true;
            event.setCanceled(true);
        }
        if (phase == Phase.RELEASE_VIRTUAL && CoordinatePacker.pack(event.x, event.y, event.z) == pack(hiddenCell))
            restoredBreaks++;
        if (phase == Phase.UNDOING || phase == Phase.FORMED_DISMANTLING)
            removalOrder.add(CoordinatePacker.pack(event.x, event.y, event.z));
        if (phase != Phase.DISMANTLING) return;
        Cell denied = casings.get(3);
        if (event.x == denied.x && event.y == denied.y && event.z == denied.z) {
            deniedBreak = true;
            event.setCanceled(true);
        }
    }

    private void startFormedCheck() {
        placementOrder.clear();
        removalOrder.clear();
        plan.x += 16;
        plan.overrides.clear();
        plan.facing = ExtendedFacing.of(ForgeDirection.NORTH);
        ProjectorStructure template = ProjectorSimulation.run(plan.settings());
        for (ItemList kind : new ItemList[] { ItemList.Hatch_Energy_MV, ItemList.Hatch_Maintenance,
            ItemList.Hatch_Input_Bus_LV, ItemList.Hatch_Output_Bus_LV }) {
            int id = ProjectorMachines.idOf(kind.get(1));
            boolean selected = false;
            for (int i = 0; i < template.size; i++) {
                var slot = template.slotAt(i);
                long position = ProjectorPlan.pack(template.a[i], template.b[i], template.c[i]);
                if (slot == null || template.machines[i] != 0
                    || plan.overrides.containsKey(position)
                    || !Arrays.stream(slot.candidates())
                        .anyMatch(candidate -> candidate == id))
                    continue;
                plan.overrides.put(position, id);
                selected = true;
                break;
            }
            require(selected, "no fixture slot for hatch " + kind);
        }
        assembled = ProjectorSimulation.run(plan.settings());
        new ProjectorSimulationCommand().processCommand(player, new String[] { "tiers", String.valueOf(plan.machine) });
        setMode(GameType.CREATIVE);
        plan.write(player.getCurrentEquippedItem());
        ProjectorBuilder.request(player, 0, false);
        transition(Phase.FORMING);
    }

    private void pickMismatchedShape(ExtendedFacing actualFacing) {
        liveFootprint = new HashSet<>();
        Set<Long> liveCells = new HashSet<>(), projectedCells = new HashSet<>();
        for (int i = 0; i < assembled.size; i++) {
            Cell live = siteCell(assembled, i, actualFacing);
            liveCells.add(pack(live));
            if (assembled.blocks[i] != Blocks.air) liveFootprint.add(pack(live));
            projectedCells.add(pack(siteCell(assembled, i, plan.facing)));
        }
        for (long packed : assembled.emptyCells) {
            liveCells.add(
                pack(
                    siteCell(
                        ProjectorPlan.unpackA(packed),
                        ProjectorPlan.unpackB(packed),
                        ProjectorPlan.unpackC(packed),
                        actualFacing,
                        Blocks.air,
                        0)));
        }
        for (int i = 0; i < assembled.size; i++) {
            if (assembled.blocks[i] == Blocks.air || assembled.machines[i] != 0
                || assembled.metas[i] == ProjectorStructure.ANY_META) continue;
            Cell live = siteCell(assembled, i, actualFacing);
            Cell projected = siteCell(assembled, i, plan.facing);
            if (actualOnly == null && !projectedCells.contains(pack(live))) actualOnly = live;
            if (decoy == null && !liveCells.contains(pack(projected)) && blockAt(projected) == Blocks.air)
                decoy = projected;
        }
        require(actualOnly != null && matches(actualOnly) && decoy != null, "rotated projection does not differ");
    }

    private void startFallbackCheck() {
        plan.x += 16;
        plan.facing = ExtendedFacing.of(ForgeDirection.NORTH);
        plan.overrides.clear();
        ProjectorStructure template = ProjectorSimulation.run(plan.settings());
        for (int i = 0; i < template.size; i++) {
            var choice = template.choiceAt(i);
            ItemStack expected = template.items[i];
            if (choice == null || choice.channel() == null
                || template.metas[i] == ProjectorStructure.ANY_META
                || expected == null) continue;
            Cell position = siteCell(template, i, plan.facing);
            if (alternateTier == null) {
                for (ItemStack alternative : choice.blocks()) {
                    if (expected.isItemEqual(alternative) || !(alternative.getItem() instanceof ItemBlock item))
                        continue;
                    Block block = Block.getBlockFromItem(item);
                    int meta = item.getMetadata(alternative.getItemDamage());
                    if (block == position.block && meta == position.meta) continue;
                    alternateTier = new Cell(position.x, position.y, position.z, block, meta);
                    break;
                }
            } else {
                unrelated = new Cell(position.x, position.y, position.z, Blocks.gold_block, 0);
                break;
            }
        }
        require(alternateTier != null && unrelated != null, "could not select two channel cells for fallback");
        place(alternateTier);
        place(unrelated);
        require(controllerIsAir(), "fallback fixture unexpectedly has a controller");
        plan.write(player.getCurrentEquippedItem());
        action(Action.DISMANTLE);
        transition(Phase.INCOMPLETE_DISMANTLING);
    }

    private Cell siteCell(ProjectorStructure shape, int i, ExtendedFacing facing) {
        return siteCell(shape.a[i], shape.b[i], shape.c[i], facing, shape.blocks[i], shape.metas[i]);
    }

    private Cell siteCell(int a, int b, int c, ExtendedFacing facing, Block block, int meta) {
        int[] offset = new int[3];
        facing.getWorldOffset(new int[] { a, b, c }, offset);
        return new Cell(plan.x + offset[0], plan.y + offset[1], plan.z + offset[2], block, meta);
    }

    private static long pack(Cell cell) {
        return CoordinatePacker.pack(cell.x, cell.y, cell.z);
    }

    private List<Cell> casingPositions() {
        ProjectorStructure shape = ProjectorSimulation.run(plan.settings());
        int[] offset = new int[3];
        List<Cell> found = new ArrayList<>();
        for (int i = 0; i < shape.size && found.size() < 4; i++) {
            var block = shape.blocks[i];
            int meta = shape.metas[i];
            if (shape.machines[i] != 0 || meta == ProjectorStructure.ANY_META
                || block == Blocks.air
                || block.hasTileEntity(meta)
                || Item.getItemFromBlock(block) == null) continue;
            plan.facing.getWorldOffset(new int[] { shape.a[i], shape.b[i], shape.c[i] }, offset);
            int x = plan.x + offset[0], y = Y + offset[1], z = plan.z + offset[2];
            if (world.isAirBlock(x, y, z)) found.add(new Cell(x, y, z, block, meta));
        }
        require(found.size() == 4, "test blueprint did not contain four unobstructed casing positions");
        return found;
    }

    private void reloadLedger() {
        var stored = (ProjectorBuildLedger) world.mapStorage.loadData(ProjectorBuildLedger.class, LEDGER_NAME);
        require(stored != null, "construction did not create a saved ledger");
        NBTTagCompound nbt = new NBTTagCompound();
        stored.writeToNBT(nbt);
        ProjectorBuildLedger reloaded = new ProjectorBuildLedger(LEDGER_NAME);
        reloaded.readFromNBT(nbt);
        world.mapStorage.setData(LEDGER_NAME, reloaded);
    }

    private void requireTopDownOrder(Set<Long> changed) {
        List<Long> expected = new ArrayList<>(placementOrder);
        expected.removeIf(changed::contains);
        expected.sort(
            Comparator.<Long>comparingInt(CoordinatePacker::unpackY)
                .thenComparingInt(CoordinatePacker::unpackZ)
                .thenComparingInt(CoordinatePacker::unpackX)
                .reversed());
        require(
            !expected.isEmpty() && removalOrder.equals(expected),
            phase + " did not remove recorded solids from top to bottom");
    }

    private void action(Action action) {
        var bytes = Unpooled.buffer();
        try {
            new ProjectorBuildActionPacket(0, action, false).toBytes(bytes);
            var received = new ProjectorBuildActionPacket();
            received.fromBytes(bytes);
            require(!received.isInvalid() && !bytes.isReadable(), "invalid construction action packet");
            received.handleServer(player);
        } finally {
            bytes.release();
        }
    }

    private void transition(Phase nextPhase) {
        phase = nextPhase;
        started = world.getTotalWorldTime();
    }

    private void setMode(GameType mode) {
        player.theItemInWorldManager.setGameType(mode);
        player.capabilities.allowEdit = true;
    }

    private boolean controllerIsAir() {
        return world.isAirBlock(plan.x, Y, plan.z);
    }

    private Block blockAt(Cell cell) {
        return world.getBlock(cell.x, cell.y, cell.z);
    }

    private boolean matches(Cell cell) {
        return blockAt(cell) == cell.block && world.getBlockMetadata(cell.x, cell.y, cell.z) == cell.meta;
    }

    private void place(Cell cell) {
        world.setBlock(cell.x, cell.y, cell.z, cell.block, cell.meta, 3);
    }

    private void finish(Throwable failure) throws Exception {
        phase = null;
        try {
            Files.writeString(
                Path.of(System.getProperty("gtnr.projector.server.result")),
                failure == null ? "PASS\n" : "FAIL " + failure + "\n");
            if (failure != null) throw new AssertionError("projector construction action regression", failure);
        } finally {
            server.initiateShutdown();
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private enum Phase {
        MATERIAL_CHECK,
        CANCELLED,
        BUILDING,
        UNDOING,
        DISMANTLING,
        FORMING,
        FORMED_DISMANTLING,
        INCOMPLETE_DISMANTLING,
        VIRTUAL_CONTROLLER,
        TURN_GUARD,
        RECHECK_VIRTUAL,
        RELEASE_VIRTUAL
    }

    // Emulate a controller that replaces a casing with a render effect until the controller leaves the world.
    private final class RenderingController extends MTEElectricBlastFurnace {

        private RenderingController(String name) {
            super(name);
        }

        @Override
        public boolean checkStructure(boolean force, IGregTechTileEntity base) {
            if (StructureLibAPI.isInstrumentEnabled()) {
                StructureElementVisitedEvent
                    .fireEvent(world, hiddenCell.x, hiddenCell.y, hiddenCell.z, 0, 0, 0, StructureUtility.isAir());
                StructureElementVisitedEvent.fireEvent(
                    world,
                    visibleCell.x,
                    visibleCell.y,
                    visibleCell.z,
                    0,
                    0,
                    0,
                    StructureUtility.ofBlock(visibleCell.block, visibleCell.meta));
            }
            mMachine = matches(visibleCell) && blockAt(hiddenCell) == Blocks.air;
            return mMachine;
        }

        @Override
        public void onRemoval() {
            place(hiddenCell);
            super.onRemoval();
        }
    }

    private static final class Cell {

        private final int x, y, z;
        private final Block block;
        private final int meta;

        private Cell(int x, int y, int z, Block block, int meta) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.block = block;
            this.meta = meta;
        }
    }
}
