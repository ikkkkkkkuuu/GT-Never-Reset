package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.xyp.gtneverreset.common.machine.multiblock.RoadOfHeaven;
import com.xyp.gtneverreset.common.machine.tooltip.StructureSummary;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipReader;
import com.xyp.gtneverreset.common.projector.ProjectorOrientation;
import com.xyp.gtneverreset.common.projector.ProjectorPlan;
import com.xyp.gtneverreset.common.projector.ProjectorSimulation;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.TierEU;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchOutput;
import gregtech.api.util.AssemblyLineUtils;
import gtnhintergalactic.tile.TileEntitySpaceElevatorCable;
import gtnhintergalactic.tile.TileEntitySpaceElevatorCable.ClimberAnimation;
import gtnhintergalactic.tile.multi.elevatormodules.TileEntityModuleAssembler;
import gtnhintergalactic.tile.multi.elevatormodules.TileEntityModuleBase;
import gtnhintergalactic.tile.multi.elevatormodules.TileEntityModuleMiner;
import gtnhintergalactic.tile.multi.elevatormodules.TileEntityModulePump;
import tectech.mechanics.dataTransport.QuantumDataPacket;
import tectech.recipe.TecTechRecipeMaps;
import tectech.thing.CustomItemList;
import tectech.thing.metaTileEntity.hatch.MTEHatchDataInput;

// Run :runServer25 with -I src/qa/resources/run-machine-stress.init.gradle -PbenchOutput=build/road-of-heaven-qa
// -PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/RoadOfHeavenServerChecks.java --no-configuration-cache
@Mod(
    modid = "road_of_heaven_qa",
    name = "Road of Heaven QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class RoadOfHeavenServerChecks {

    private static final ItemList[] TYPES = { ItemList.SpaceElevatorModulePumpT1, ItemList.SpaceElevatorModulePumpT2,
        ItemList.SpaceElevatorModulePumpT3, ItemList.SpaceElevatorModuleAssemblerT1,
        ItemList.SpaceElevatorModuleAssemblerT2, ItemList.SpaceElevatorModuleAssemblerT3,
        ItemList.SpaceElevatorModuleMinerT1, ItemList.SpaceElevatorModuleMinerT2, ItemList.SpaceElevatorModuleMinerT3,
        ItemList.SpaceElevatorModuleManager, ItemList.SpaceElevatorModuleResearch };
    private static final ForgeDirection[] SIDES = { ForgeDirection.NORTH, ForgeDirection.EAST, ForgeDirection.SOUTH,
        ForgeDirection.WEST };
    private static final int Y = 50;
    private static final long COMPUTATION = 4096L;
    private final List<Pos> motorSites = new ArrayList<>();
    private final List<Port> ports = new ArrayList<>();
    private final List<Pos> hatches = new ArrayList<>();
    private final List<TileEntityModuleBase> modules = new ArrayList<>();
    private final StringBuilder report = new StringBuilder();
    private Pos origin, cablePos;
    private TileEntitySpaceElevatorCable cable;
    private RoadOfHeaven machine;
    private BaseMetaTileEntity controller, energy;
    private MTEHatchDataInput data;
    private MTEHatchOutput pumpOutput;
    private TileEntityModulePump pump;
    private ProjectorPlan plan;
    private ProjectorSimulation simulation;
    private int chunkIndex, ticks;
    private long energySpent;
    private Stage stage = Stage.BUILD;

    @Mod.EventHandler
    public void start(FMLServerStartedEvent event) {
        var spawn = MinecraftServer.getServer()
            .worldServerForDimension(0)
            .getSpawnPoint();
        origin = new Pos(spawn.posX, Y, spawn.posZ - 120);
        var shape = MultiblockStructureLoader.load("road_of_heaven");
        require(shape.length == 185 && shape[0].length == 241 && shape[0][0].length() == 241, "shape dimensions");
        for (int y = 0; y < shape.length; y++) {
            for (int z = 0; z < shape[y].length; z++) {
                String row = shape[y][z];
                for (int x = 0; x < row.length(); x++) {
                    switch (row.charAt(x)) {
                        case '~' -> require(pos(x, y, z).equals(origin), "controller offset");
                        case 'k' -> {
                            var p = pos(x, y, z);
                            ForgeDirection facing = null;
                            for (ForgeDirection side : SIDES) {
                                if (shape[y][z - side.offsetZ].charAt(x + side.offsetX) != 'x') continue;
                                require(facing == null, "multiple possible backs " + p);
                                facing = side;
                            }
                            require(facing != null, "missing module back " + p);
                            ports.add(new Port(p, facing));
                        }
                        case 'u' -> hatches.add(pos(x, y, z));
                        case 'y' -> {
                            require(cablePos == null, "multiple cables");
                            cablePos = pos(x, y, z);
                        }
                        case 'o' -> motorSites.add(pos(x, y, z));
                    }
                }
            }
        }
        require(ports.size() == 64 && hatches.size() == 25 && motorSites.size() == 2256, "port / motor counts");
        require(new Pos(origin.x, Y, origin.z + 120).equals(cablePos), "cable not centered");
        log("241 x 185 x 241, 64 sockets, 25 base ports, 2256 motors, center " + cablePos);
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    private Pos pos(int x, int y, int z) {
        return new Pos(origin.x + 120 - x, Y + 183 - y, origin.z + z);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END) return;
        var server = MinecraftServer.getServer();
        World world = server.worldServerForDimension(0);
        // Generate the 241-block footprint and a margin before the large structure touches the world.
        if (chunkIndex < 19 * 19) {
            for (int i = 0; i < 16 && chunkIndex < 19 * 19; i++, chunkIndex++) {
                world.getChunkFromChunkCoords(
                    (origin.x >> 4) + chunkIndex % 19 - 9,
                    (cablePos.z >> 4) + chunkIndex / 19 - 9);
            }
            return;
        }
        if (energy != null && simulation == null) {
            energySpent += energy.getEUCapacity() - energy.getStoredEU();
            energy.setStoredEU(energy.getEUCapacity());
            data.setContents(new QuantumDataPacket(COMPUTATION));
        }
        if (++ticks > 500) throw new AssertionError("timeout at " + stage);
        switch (stage) {
            case BUILD -> assemble(world);
            case CHARGE -> {
                if (ticks == 12) {
                    float height = cable.getClimberHeight();
                    require(height < 250 && height > 0, "descending climber");
                    require(
                        machine.checkStructure(true, controller) && cable.getClimberHeight() == height,
                        "recheck reset");
                    log("formation animation preserved through a recheck at height " + height);
                }
                if (ticks < 12 || modules.stream()
                    .anyMatch(m -> !m.mMachine || !m.isConnected() || m.getEUVar() < 1)) return;
                require(energySpent > 0, "hatch did not supply EU");
                log(
                    "all 11 variants connected, formed and charged from UXV, spent " + energySpent
                        + " EU over "
                        + ticks
                        + " ticks");
                checkSharedInputs();
                startPump();
            }
            case PUMP -> {
                if (pump.mMaxProgresstime == 0) return;
                require(pump.mMaxProgresstime == 20, "native pump duration " + pump.mMaxProgresstime);
            }
            case OUTPUT -> {
                if (pumpOutput.getFluidAmount() == 0) return;
                require(
                    Materials.Chlorobenzene.getFluid(896_000)
                        .isFluidStackIdentical(pumpOutput.getFluid()),
                    "native pump output");
                log("native pump T1 delivered 896000 L chlorobenzene in 20 ticks");
                verifyDelivery();
                controller.disableWorking();
            }
            case DISABLE -> {
                if (modules.stream()
                    .anyMatch(TileEntityModuleBase::isConnected)) return;
                log("switch off disconnected every module");
                verifyCapacity(world);
            }
            case FULL -> {
                if (modules.stream()
                    .anyMatch(m -> !m.isConnected() || !m.mMachine)) return;
                log("64/64 connected and formed");
                world.setBlock(cablePos.x, Y + 20, cablePos.z, Blocks.stone, 0, 3);
                require(!machine.checkStructure(true, controller), "cable obstruction accepted");
                require(!cable.shouldRender(), "obstruction did not disable cable");
            }
            case BLOCKED -> {
                if (modules.stream()
                    .anyMatch(TileEntityModuleBase::isConnected)) return;
                require(!cable.shouldRender(), "obstructed animation");
                log("obstructed cable invalidated structure and disconnected every module");
                world.setBlockToAir(cablePos.x, Y + 20, cablePos.z);
                require(machine.checkStructure(true, controller) && cable.shouldRender(), "unblocked reformation");
                require(cable.getAnimation() == ClimberAnimation.FORMATION_ANIMATION, "animation after recovery");
                controller.enableWorking();
                machine.mUpdate = 1;
            }
            case RESTORED -> {
                if (modules.stream()
                    .anyMatch(m -> !m.isConnected())) return;
                log("64/64 reconnected with cable animation after clearing obstruction");
                world.setBlockToAir(origin.x, origin.y, origin.z);
            }
            case REMOVED -> {
                require(
                    !cable.shouldRender() && modules.stream()
                        .noneMatch(TileEntityModuleBase::isConnected),
                    "controller removal");
                log("controller removal disabled cable rendering and disconnected all modules");
                plan = new ProjectorPlan();
                plan.selectMachine(GTNRMachineID.RoadOfHeaven.id);
                plan.master = 5;
                simulation = new ProjectorSimulation(plan.settings(), 256);
            }
            case PROJECT -> {
                if (!simulation.step(50_000_000L)) return;
                checkProjection();
                selectProjectedModules();
                simulation = new ProjectorSimulation(plan.settings(), 256);
            }
            case PROJECT_MODULES -> {
                if (!simulation.step(50_000_000L)) return;
                checkProjection();
                FMLCommonHandler.instance()
                    .bus()
                    .unregister(this);
                Files.writeString(Path.of(System.getProperty("gtnr.bench.output"), "result.txt"), "PASS\n" + report);
                server.initiateShutdown();
                return;
            }
        }
        ticks = 0;
        stage = Stage.values()[stage.ordinal() + 1];
    }

    private void checkProjection() {
        var shape = simulation.result();
        log(
            "projector " + shape.size
                + " blocks in "
                + shape.rounds
                + " rounds, limit="
                + shape.limit
                + ", failure="
                + shape.failure
                + ", errors="
                + shape.errors);
        require(shape.limit.isEmpty() && shape.failure.isEmpty() && shape.size == 394_458, "incomplete projection");
        require(shape.checked && shape.formed, "invalid projection " + shape.faults);
        require(
            shape.minA == -120 && shape.maxA == 120
                && shape.minB == -183
                && shape.maxB == 1
                && shape.minC == 0
                && shape.maxC == 240,
            "controller offset");
        int center = shape.indexOf(0, 0, 120);
        int control = shape.indexOf(0, 0, 0);
        require(control >= 0 && shape.machines[control] == GTNRMachineID.RoadOfHeaven.id, "projected controller");
        require(center >= 0 && shape.blocks[center] == GregTechAPI.sSpaceElevatorCable, "projected cable");
        int count = 0;
        for (int i = 0; i < shape.size; i++) {
            if (shape.blocks[i] != GregTechAPI.sBlockCasingsSEMotor) continue;
            require(shape.items[i] != null && shape.items[i].getItemDamage() == 4, "projected motor tier");
            count++;
        }
        require(count == motorSites.size(), "projected motors " + count);
        checkProjectedPorts();
    }

    private void checkProjectedPorts() {
        var shape = simulation.result();
        int[] expected = Arrays.stream(TYPES)
            .mapToInt(
                type -> type.get(1)
                    .getItemDamage())
            .sorted()
            .toArray();
        int[] xyz = new int[3];
        int installed = 0;
        for (var port : ports) {
            var p = port.pos;
            int a = origin.x - p.x, b = origin.y - p.y, c = p.z - origin.z;
            int cell = shape.indexOf(a, b, c);
            var slot = shape.slotAt(cell);
            require(
                slot != null && Arrays.equals(
                    expected,
                    Arrays.stream(slot.candidates())
                        .sorted()
                        .toArray()),
                "projector module choices at " + p
                    + " expected "
                    + Arrays.toString(expected)
                    + " found "
                    + (slot == null ? "no slot" : Arrays.toString(slot.candidates())));
            var front = ProjectorOrientation.changeBasis(port.facing, ExtendedFacing.DEFAULT, shape.canonical);
            require(shape.hatchFront[cell] == front.ordinal(), "projected module face at " + p);
            int id = plan.overrides.getOrDefault(ProjectorPlan.pack(a, b, c), 0);
            require(shape.machines[cell] == id, "projected module ID at " + p);
            if (id == 0) continue;
            shape.simulationPosition(a, b, c, xyz);
            require(
                shape.world.getTileEntity(xyz[0], xyz[1], xyz[2]) instanceof BaseMetaTileEntity tile
                    && tile.getMetaTileEntity() instanceof TileEntityModuleBase
                    && tile.getMetaTileID() == id
                    && tile.getFrontFacing() == front,
                "simulated module at " + p);
            installed++;
        }
        require(
            installed == plan.overrides.size() && simulation.machine instanceof RoadOfHeaven projected
                && projected.getNumberOfModules() == installed,
            "projected controller module count");
        log("64 projected sockets each offer all 11 modules with correct facing, installed " + installed);
    }

    private void selectProjectedModules() {
        // Spread all module variants across the four sides of the tower.
        for (int i = 0; i < TYPES.length; i++) {
            ForgeDirection side = SIDES[i % SIDES.length];
            var p = ports.stream()
                .filter(port -> port.facing == side)
                .skip(i / SIDES.length)
                .findFirst()
                .orElseThrow().pos;
            long key = ProjectorPlan.pack(origin.x - p.x, origin.y - p.y, p.z - origin.z);
            plan.overrides.put(
                key,
                TYPES[i].get(1)
                    .getItemDamage());
        }
        require(plan.overrides.size() == TYPES.length, "duplicate projected module positions");
    }

    private void assemble(World world) {
        ItemStack item = GTNRItemList.RoadOfHeaven.get(1);
        require(item.getItemDamage() == GTNRMachineID.RoadOfHeaven.id, "controller ID");
        require(
            TecTechRecipeMaps.researchableALRecipeList.stream()
                .anyMatch(
                    r -> item.isItemEqual(r.mOutput) && ItemList.SpaceElevatorController.get(1)
                        .isItemEqual(r.mResearchItem)),
            "missing elevator research");
        var recipe = AssemblyLineUtils.findALRecipeByOutput(item)
            .stream()
            .filter(r -> r.mEUt == TierEU.RECIPE_UXV && r.mDuration == 1700)
            .findFirst()
            .orElseThrow(() -> new AssertionError("missing UXV assembly line recipe"));
        require(recipe.mInputs.length == 16 && recipe.mFluidInputs.length == 4, "assembly line input counts");
        for (var stack : recipe.mInputs) {
            require(stack != null && stack.getItem() != null && stack.stackSize > 0, "empty assembly line input");
        }
        for (var fluid : recipe.mFluidInputs) {
            require(fluid != null && fluid.getFluid() != null && fluid.amount > 0, "empty assembly line fluid");
        }
        log(
            "registered controller ID " + item.getItemDamage()
                + " with native elevator research, 16 item inputs and 4 fluids at UXV");
        controller = place(world, origin, item, ForgeDirection.NORTH);
        machine = (RoadOfHeaven) controller.getMetaTileEntity();
        var summary = StructureTooltipReader.readStructure(machine);
        require(
            summary.size()
                .equals(new StructureSummary.Size(241, 185, 241)),
            "tooltip dimensions");
        require(
            summary.controller()
                .frontCenter()
                && summary.controller()
                    .layer() == 2,
            "tooltip controller offset");
        require(
            summary.hatches()
                .stream()
                .anyMatch(
                    h -> h.count()
                        .equals("0-64")
                        && h.nameKeys()
                            .contains("gt.blockmachines.module.name")),
            "tooltip module range");
        log(
            "structure summary " + summary.size()
                + " with "
                + summary.blocks()
                    .size()
                + " materials and 0-64 module slots");
        long started = System.nanoTime();
        machine.construct(new ItemStack(Items.stick, 5), false);
        log("construct took " + (System.nanoTime() - started) / 1_000_000 + " ms");
        require(world.getBlock(cablePos.x, Y, cablePos.z) == GregTechAPI.sSpaceElevatorCable, "cable block");
        cable = (TileEntitySpaceElevatorCable) world.getTileEntity(cablePos.x, Y, cablePos.z);
        require(cable != null && !cable.shouldRender(), "cable before formation");
        verifyMotorRequirement(world);
        energy = place(world, hatches.get(0), CustomItemList.eM_energyMulti64_UXV.get(1), ForgeDirection.NORTH);
        data = (MTEHatchDataInput) place(
            world,
            hatches.get(1),
            CustomItemList.dataIn_Hatch.get(1),
            ForgeDirection.NORTH).getMetaTileEntity();
        place(world, hatches.get(2), ItemList.Hatch_Input_UV.get(1), ForgeDirection.NORTH);
        for (ItemList type : TYPES) install(world, type);
        machine.fixAllIssues();
        energy.setStoredEU(energy.getEUCapacity());
        data.setContents(new QuantumDataPacket(COMPUTATION));
        require(machine.checkStructure(true, controller), "full structure with 11 modules");
        require(machine.getNumberOfModules() == TYPES.length && machine.getMotorTier() == 5, "module count / motor");
        require(
            machine.hasDataHatches() && machine.getElevatorInputHatches()
                .size() == 1,
            "shared data / fluid");
        require(
            cable.shouldRender() && cable.getAnimation() == ClimberAnimation.FORMATION_ANIMATION,
            "formation animation");
        machine.mStartUpCheck = -1;
        machine.mUpdate = 1;
        controller.enableWorking();
        log("native cable enabled with FORMATION_ANIMATION, controller formed at motor tier 5");
    }

    private void verifyMotorRequirement(World world) {
        // Replacing every motor with the same invalid block also catches a tier extractor returning a uniform sentinel.
        for (var p : motorSites) {
            require(
                world.getBlock(p.x, p.y, p.z) == GregTechAPI.sBlockCasingsSEMotor
                    && world.getBlockMetadata(p.x, p.y, p.z) == 4,
                "expected MK5 motor at " + p);
            require(world.setBlock(p.x, p.y, p.z, Blocks.stone, 0, 2), "motor replacement at " + p);
        }
        require(
            !machine.checkStructure(true, controller) && !cable.shouldRender(),
            "empty tower accepted stone motors");
        for (var p : motorSites) {
            require(world.setBlock(p.x, p.y, p.z, GregTechAPI.sBlockCasingsSEMotor, 4, 2), "motor restoration at " + p);
        }
        require(
            machine.checkStructure(true, controller) && machine.getMotorTier() == 5
                && machine.getNumberOfModules() == 0,
            "empty tower with restored MK5 motors");
        log("empty tower rejected stone in every motor slot and formed after restoring all MK5 motors");
    }

    private void checkSharedInputs() throws ReflectiveOperationException {
        // Only the protected native getter reports the exact computation seen by each miner.
        var availableData = TileEntityModuleMiner.class.getDeclaredMethod("getAvailableData_EM");
        availableData.setAccessible(true);
        for (var m : modules) {
            if (m instanceof TileEntityModuleMiner miner) {
                require(
                    miner.isDataInputListEmpty() && (long) availableData.invoke(miner) == COMPUTATION,
                    "miner computation");
            }
        }
        var helium = Materials.Helium.getPlasma(5000);
        var tank = machine.getElevatorInputHatches()
            .get(0);
        tank.setFillableStack(helium.copy());
        require(
            machine.getStoredFluids()
                .stream()
                .anyMatch(helium::isFluidStackIdentical),
            "plasma not shared");
        tank.setFillableStack(null);
        log(
            "three miners see parent computation " + COMPUTATION
                + " without local data inputs, shared helium plasma available");
    }

    private void startPump() {
        var nbt = new NBTTagCompound();
        // Pump parameters are batch size, planet, fluid and parallelism. Planet 2, fluid 1 is chlorobenzene.
        var legacy = new NBTTagCompound();
        legacy.setDouble("19", 1);
        legacy.setDouble("0", 2);
        legacy.setDouble("10", 1);
        legacy.setDouble("1", 1);
        nbt.setTag("eParamsInD", legacy);
        pump.loadLegacyParameters(nbt);
        pump.getBaseMetaTileEntity()
            .enableWorking();
        pump.scheduleRecipeCheckImmediate();
    }

    private void verifyDelivery() {
        int advances = 0;
        while (cable.getAnimation() != ClimberAnimation.NO_ANIMATION && advances++ < 512) cable.updateEntity();
        require(cable.getAnimation() == ClimberAnimation.NO_ANIMATION, "formation did not end");
        machine.onPostTick(controller, 2000);
        require(cable.getAnimation() == ClimberAnimation.DELIVER_ANIMATION, "tick 2000 delivery");
        float initial = cable.getClimberHeight();
        cable.updateEntity();
        require(cable.getClimberHeight() > initial, "delivery ascent");
        require(
            machine.checkStructure(true, controller) && cable.getAnimation() == ClimberAnimation.DELIVER_ANIMATION,
            "recheck canceled delivery");
        log("simulated controller tick 2000 triggered native delivery, upward movement and recheck verified");
    }

    private void verifyCapacity(World world) {
        extension(false);
        var motor = motorSites.get(0);
        world.setBlockMetadataWithNotify(motor.x, motor.y, motor.z, 0, 2);
        require(!machine.checkStructure(true, controller), "mixed motor tiers");
        checkMotor(world, 1, 16);
        checkMotor(world, 2, 32);
        setMotors(world, 5);
        require(machine.checkStructure(true, controller) && machine.getNumberOfModules() == 32, "32 standard");
        install(world, ItemList.SpaceElevatorModuleManager);
        require(!machine.checkStructure(true, controller), "33rd accepted with extension off");
        extension(true);
        require(machine.checkStructure(true, controller), "33rd rejected with extension on");
        log("MK5 admits 32 sockets by default, rejects 33, accepts 33 with extension");
        checkMotor(world, 3, 40);
        checkMotor(world, 4, 48);
        setMotors(world, 5);
        while (modules.size() < ports.size()) install(world, ItemList.SpaceElevatorModuleManager);
        require(machine.checkStructure(true, controller) && machine.getNumberOfModules() == 64, "64 modules");
        controller.enableWorking();
        machine.mUpdate = 1;
    }

    private void setMotors(World world, int tier) {
        for (var p : motorSites) world.setBlockMetadataWithNotify(p.x, p.y, p.z, tier - 1, 2);
    }

    private void checkMotor(World world, int tier, int limit) {
        setMotors(world, tier);
        while (modules.size() < limit) install(world, ItemList.SpaceElevatorModuleManager);
        require(
            machine.checkStructure(true, controller) && machine.getNumberOfModules() == limit
                && machine.getMotorTier() == tier,
            "MK" + tier + " capacity " + limit);
        if (tier == 1) {
            controller.enableWorking();
            machine.mUpdate = 1;
            machine.onPostTick(controller, 2020);
            for (var module : modules) {
                require(module.isConnected() == (module.getNeededMotorTier() <= tier), "individual motor gating");
            }
            controller.disableWorking();
            machine.onPostTick(controller, 2021);
            log("MK1 only connected modules with matching motor requirements");
        }
        if (tier != 2) {
            install(world, ItemList.SpaceElevatorModuleManager);
            require(!machine.checkStructure(true, controller), "MK" + tier + " admitted " + (limit + 1));
        }
        log("MK" + tier + " capacity " + limit + " verified");
    }

    private void extension(boolean enabled) {
        var config = machine.getCopiedData(null);
        config.setBoolean("isExtensionEnabled", enabled);
        require(machine.pasteCopiedData(null, config), "extension control");
        var nbt = new NBTTagCompound();
        machine.saveNBTData(nbt);
        require(nbt.getBoolean("isExtensionEnabled") == enabled, "extension not persisted");
    }

    private void install(World world, ItemList type) {
        var port = ports.get(modules.size());
        var p = port.pos;
        var tile = place(world, p, type.get(1), port.facing);
        var module = (TileEntityModuleBase) tile.getMetaTileEntity();
        modules.add(module);
        if (module instanceof TileEntityModuleAssembler || module instanceof TileEntityModuleMiner) {
            place(world, p.up(1), ItemList.Hatch_Input_Bus_IV.get(1), port.facing);
            place(world, p.up(-1), ItemList.Hatch_Output_Bus_IV.get(1), port.facing);
        } else if (module instanceof TileEntityModulePump installed) {
            var output = place(world, p.up(1), ItemList.Hatch_Output_UV.get(1), port.facing);
            if (type == ItemList.SpaceElevatorModulePumpT1) {
                pumpOutput = (MTEHatchOutput) output.getMetaTileEntity();
                pump = installed;
                tile.disableWorking();
            }
        }
        module.fixAllIssues();
        module.mStartUpCheck = -1;
        module.mUpdate = 1;
    }

    private static BaseMetaTileEntity place(World world, Pos p, ItemStack item, ForgeDirection facing) {
        world.setBlockToAir(p.x, p.y, p.z);
        world.setBlock(p.x, p.y, p.z, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(p.x, p.y, p.z);
        tile.setInitialValuesAsNBT(null, (short) item.getItemDamage());
        tile.setOwnerName("RoadQA");
        tile.setOwnerUuid(new UUID(1, 1));
        tile.setFrontFacing(facing);
        tile.updateEntity();
        return tile;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private void log(String s) {
        report.append(s)
            .append('\n');
        System.out.println("[ROAD-QA] " + s);
    }

    private enum Stage {
        BUILD,
        CHARGE,
        PUMP,
        OUTPUT,
        DISABLE,
        FULL,
        BLOCKED,
        RESTORED,
        REMOVED,
        PROJECT,
        PROJECT_MODULES
    }

    private record Port(Pos pos, ForgeDirection facing) {}

    private record Pos(int x, int y, int z) {

        Pos up(int delta) {
            return new Pos(x, y + delta, z);
        }
    }
}
