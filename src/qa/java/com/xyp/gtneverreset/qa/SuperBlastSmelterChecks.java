package com.xyp.gtneverreset.qa;

import static gregtech.api.recipe.RecipeMaps.alloyBlastSmelterRecipes;
import static gregtech.api.recipe.RecipeMaps.alloySmelterRecipes;
import static gregtech.api.recipe.RecipeMaps.blastFurnaceRecipes;
import static gregtech.api.util.GTRecipeConstants.COIL_HEAT;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.machine.multiblock.SuperBlastSmelter;
import com.xyp.gtneverreset.common.machine.tooltip.MultiblockPerformanceReader;
import com.xyp.gtneverreset.common.machine.tooltip.StructureSummary;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipReader;
import com.xyp.gtneverreset.common.me.routing.machine.MachineLimits;
import com.xyp.gtneverreset.common.projector.ProjectorPlan;
import com.xyp.gtneverreset.common.projector.ProjectorSimulation;
import com.xyp.gtneverreset.loader.MaterialLoader;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.HeatingCoilLevel;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.TierEU;
import gregtech.api.enums.VoidingMode;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchOutputBus;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.AssemblyLineUtils;
import gregtech.common.blocks.BlockCasings5;
import gtPlusPlus.core.fluids.GTPPFluids;
import tectech.recipe.TecTechRecipeMaps;
import tectech.thing.CustomItemList;

// Run :runServer25 with -I src/qa/resources/run-machine-stress.init.gradle -PbenchOutput=build/super-blast-qa
// -PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/SuperBlastSmelterChecks.java --no-configuration-cache
@Mod(
    modid = "superblastqa",
    name = "Super Blast Smelter QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class SuperBlastSmelterChecks {

    private static final int Y = 128;
    private static final int PANEL_PORTS = 10 * 14 - 1;
    private static final UUID OWNER = UUID.fromString("ba4cf0ee-8e09-4dc3-9245-9aae87b20d2f");
    private final List<ChunkCoordinates> ports = new ArrayList<>();
    private final List<ChunkCoordinates> coils = new ArrayList<>();
    private int chunkRow = -2;
    private BaseMetaTileEntity controller, power, input;
    private MTEHatchOutputBus output;
    private SuperBlastSmelter machine;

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
        var result = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            if (chunkRow <= 8) {
                for (int x = -7; x <= 3; x++) world.getChunkFromChunkCoords(x, chunkRow);
                chunkRow++;
                return;
            }
            var item = GTNRItemList.SuperBlastSmelter.get(1);
            verifyAssemblyLine(item);
            construct(world, item);
            verifyProjection();
            verifyTooltip();
            verifyCoils(world);
            registerTestRecipes();
            verifyProcessing();
            verifyAlloyBlastRecipe(3_466, 133);
            for (var pos : coils) placeCoil(world, pos, HeatingCoilLevel.UHV);
            form();
            verifyAlloyBlastRecipe(2_503, 100);
            for (var pos : coils) placeCoil(world, pos, HeatingCoilLevel.ZPM);
            verifyCapacity(world);
            verifyModules(world);
            Files.writeString(
                result,
                "PASS\nUHV assembly line and research, 136 x 93 x 121, 133618 blocks and 468 coils\n"
                    + "Original 24 ports, expanded 139-port panel and projection, four and six mufflers rejected\n"
                    + "All eight coil grades, missing, mixed and low coil rejection and repair\n"
                    + "Three simultaneous recipe maps with item and fluid delivery, insufficient heat rejection\n"
                    + "EV and naquadah: EBF 1024 EU/t for 20 ticks, both alloy maps 925 EU/t for 10 ticks\n"
                    + "Nitrobenzene Nitrogen: 576 L with EV, naquadah 3466 EU/t x 133 t, trinium 2503 EU/t x 100 t\n"
                    + "Terminal voltage and heat checks, five mufflers, no excess overclock past one tick\n"
                    + "64 x 4096 parallel operations, 65th start refused without consumption, all five modules\n");
        } catch (Throwable failure) {
            Files.writeString(result, "FAIL " + failure + "\n");
            failure.printStackTrace();
        }
        FMLCommonHandler.instance()
            .bus()
            .unregister(this);
        server.initiateShutdown();
    }

    private static void verifyAssemblyLine(ItemStack item) {
        var recipes = AssemblyLineUtils.findALRecipeByOutput(item);
        require(recipes.size() == 1, "expected a single controller recipe");
        var recipe = recipes.iterator()
            .next();
        require(
            recipe.mEUt == TierEU.RECIPE_UHV && recipe.mDuration == 1_200
                && recipe.mInputs.length == 16
                && Arrays.stream(recipe.mInputs)
                    .allMatch(stack -> stack != null && stack.getItem() != null && stack.stackSize > 0)
                && recipe.mFluidInputs.length == 4
                && Arrays.stream(recipe.mFluidInputs)
                    .allMatch(stack -> stack != null && stack.getFluid() != null && stack.amount == 5_760),
            "controller ingredients, duration or voltage");
        require(
            TecTechRecipeMaps.researchableALRecipeList.stream()
                .anyMatch(
                    r -> item.isItemEqual(r.mOutput) && ItemList.Machine_Multi_Furnace.get(1)
                        .isItemEqual(r.mResearchItem)
                        && r.mEUt == TierEU.RECIPE_UHV
                        && r.mComputation == 1_024_000
                        && r.mComputationRequiredPerSec == 256
                        && r.mAmperage == 1),
            "controller research");
    }

    private void construct(World world, ItemStack item) {
        var shape = MultiblockStructureLoader.load("super_blast_smelter");
        require(shape.length == 93 && shape[73][3].charAt(47) == '~', "controller origin");
        int blocks = 0, panelPorts = 0;
        for (int row = 0; row < shape.length; row++) {
            require(shape[row].length == 121, "depth");
            for (int z = 0; z < shape[row].length; z++) {
                String line = shape[row][z];
                require(line.length() == 136, "width");
                for (int x = 0; x < line.length(); x++) {
                    char symbol = line.charAt(x);
                    if (symbol == ' ') continue;
                    blocks++;
                    if (symbol == '#') {
                        require(z == 3 && x >= 43 && x <= 52 && row >= 67 && row <= 80, "port outside iridium frame");
                        panelPorts++;
                        var port = new ChunkCoordinates(47 - x, Y + 73 - row, z - 3);
                        world.setBlockToAir(port.posX, port.posY, port.posZ);
                        // Start with the original 5 x 5 layout before moving hatches to the new corners.
                        if (Math.abs(port.posX) <= 2 && Math.abs(port.posY - Y) <= 2) ports.add(port);
                    }
                    if (symbol == 'G') coils.add(new ChunkCoordinates(47 - x, Y + 73 - row, z - 3));
                }
            }
        }
        require(blocks == 133_618 && coils.size() == 468, "block or coil count");
        require(ports.size() == 24 && panelPorts == PANEL_PORTS, "original or expanded hatch panel");
        for (var coil : coils) world.setBlockToAir(coil.posX, coil.posY, coil.posZ);
        world.setBlockToAir(0, Y, 0);
        controller = place(world, new ChunkCoordinates(0, Y, 0), item);
        controller.disableWorking();
        machine = (SuperBlastSmelter) controller.getMetaTileEntity();
        machine.construct(new ItemStack(Items.stick), false);
        input = place(world, ports.get(1), ItemList.Hatch_Input_Bus_IV.get(1));
        output = (MTEHatchOutputBus) place(world, ports.get(2), ItemList.Hatch_Output_Bus_IV.get(1))
            .getMetaTileEntity();
        place(world, ports.get(3), ItemList.Hatch_Input_IV.get(1));
        place(world, ports.get(4), ItemList.Hatch_Output_IV.get(1));
        place(world, ports.get(11), ItemList.Hatch_Input_IV.get(1));
        place(world, ports.get(12), ItemList.Hatch_Maintenance.get(1));
        for (int i = 13; i < 18; i++) place(world, ports.get(i), ItemList.Hatch_Muffler_LV.get(1));
        require(!machine.checkStructure(true, controller), "formed without power");
        power = place(world, ports.get(0), ItemList.Hatch_Energy_EV.get(1));
        form();
        restoreCasing(world, ports.get(17));
        require(!machine.checkStructure(true, controller), "formed with only four mufflers");
        place(world, new ChunkCoordinates(4, Y + 6, 0), ItemList.Hatch_Muffler_LV.get(1));
        form();
        var lowerCorner = new ChunkCoordinates(-5, Y - 7, 0);
        place(world, lowerCorner, ItemList.Hatch_Muffler_LV.get(1));
        require(!machine.checkStructure(true, controller), "formed with six mufflers");
        restoreCasing(world, ports.get(1));
        world.setBlockToAir(lowerCorner.posX, lowerCorner.posY, lowerCorner.posZ);
        input = place(world, lowerCorner, ItemList.Hatch_Input_Bus_IV.get(1));
        var outside = new ChunkCoordinates(6, Y, 0);
        place(world, outside, ItemList.Hatch_Input_IV.get(1));
        require(!machine.checkStructure(true, controller), "accepted a hatch outside the iridium frame");
        restoreCasing(world, outside);
        form();
        require(machine.getHeatingCapacity() == 7_401, "default construction must use naquadah coils");
    }

    private static void restoreCasing(World world, ChunkCoordinates pos) {
        world.setBlockToAir(pos.posX, pos.posY, pos.posZ);
        world.setBlock(pos.posX, pos.posY, pos.posZ, GregTechAPI.sBlockCasings1, 11, 3);
    }

    private static void verifyProjection() {
        var plan = new ProjectorPlan();
        plan.selectMachine(GTNRMachineID.SuperBlastSmelter.id);
        var shape = ProjectorSimulation.run(plan.settings());
        require(shape.failure.isEmpty() && shape.limit.isEmpty(), "incomplete projection " + shape.failure);
        int slots = 0;
        for (int i = 0; i < shape.size; i++) {
            if (shape.slotAt(i) != null) slots++;
        }
        require(slots == PANEL_PORTS, "projected hatch slots " + slots);
    }

    private static BaseMetaTileEntity place(World world, ChunkCoordinates pos, ItemStack stack) {
        world.setBlock(pos.posX, pos.posY, pos.posZ, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(pos.posX, pos.posY, pos.posZ);
        tile.setInitialValuesAsNBT(null, (short) stack.getItemDamage());
        tile.setOwnerName("SmelterQA");
        tile.setOwnerUuid(OWNER);
        tile.setFrontFacing(ForgeDirection.NORTH);
        tile.updateEntity();
        return tile;
    }

    private void form() {
        if (!machine.checkStructure(true, controller)) {
            var errors = new ArrayList<StructureError>();
            machine.clearHatches();
            machine.checkMachine(controller, null, errors);
            throw new AssertionError(
                "formation " + errors.stream()
                    .map(StructureError::getDisplayString)
                    .toList());
        }
        machine.fixAllIssues();
        machine.setBatchMode(false);
        machine.mStartUpCheck = -1;
        machine.mUpdate = 1000;
    }

    private void verifyTooltip() {
        var structure = StructureTooltipReader.readStructure(machine);
        require(
            structure.size()
                .equals(new StructureSummary.Size(136, 93, 121))
                && structure.hatches()
                    .stream()
                    .anyMatch(
                        h -> h.count()
                            .equals("5")
                            && h.nameKeys()
                                .contains("GT5U.MBTT.MufflerHatch")),
            "tooltip dimensions or muffler requirement " + structure);
        var summary = MultiblockPerformanceReader.readPerformance(machine, structure);
        var heat = summary.heat();
        require(
            summary.stats()
                .parallels() == 4_096
                && summary.stats()
                    .recipeThreads() == 64
                && summary.tierBonuses()
                    .size() == 2
                && heat != null
                && heat.usesRecipeHeat()
                && heat.discount()
                && heat.overclock()
                && heat.heatPerVoltageTier() == 100,
            "tooltip " + summary);
    }

    private void verifyCoils(World world) {
        var first = coils.get(0);
        require(
            world.setBlockToAir(first.posX, first.posY, first.posZ) && !machine.checkStructure(true, controller),
            "formed with a missing coil");
        placeCoil(world, first, HeatingCoilLevel.UV);
        require(!machine.checkStructure(true, controller), "formed with mixed coils");
        for (var pos : coils) placeCoil(world, pos, HeatingCoilLevel.LuV);
        require(!machine.checkStructure(true, controller), "accepted a complete set of LuV coils");
        for (int n = 7; n >= 0; n--) {
            var level = HeatingCoilLevel.getFromTier((byte) (HeatingCoilLevel.ZPM.getTier() + n));
            for (var pos : coils) placeCoil(world, pos, level);
            form();
            if (level == HeatingCoilLevel.MAX) {
                var highVoltage = alloyBlastSmelterRecipes.getAllRecipes()
                    .iterator()
                    .next()
                    .copy();
                highVoltage.mEUt = 30_720;
                var reason = MachineLimits.whyNot(List.of(machine), alloyBlastSmelterRecipes, highVoltage);
                require(
                    reason != null && reason.wire.startsWith("gt:insufficient_voltage|"),
                    "heat discount must not bypass the original recipe voltage");
            }
            require(
                machine.getHeatingCapacity() == 7_401 + 900 * n && machine.getTotalRecipeThreads() == 64
                    && machine.getMaxParallelRecipes() == (4_096 << (n / 2))
                    && machine.getSpeedMultiplier() == 3 + 0.5 * n
                    && Math.abs(machine.getEUtMultiplier() - (50 - 5 * n) / 100D) < 1e-9
                    && machine.getOverclockPowerIncrease() == 4
                    && machine.getOverclockTimeReduction() == 2,
                "unexpected parameters at " + level);
        }
    }

    private static void placeCoil(World world, ChunkCoordinates pos, HeatingCoilLevel level) {
        int meta = BlockCasings5.getMetaFromCoilHeat(level);
        world.setBlock(pos.posX, pos.posY, pos.posZ, GregTechAPI.sBlockCasings5, meta, 3);
    }

    private static void registerTestRecipes() {
        // Distinct vanilla ingredients isolate the three maps without requiring a particular set of optional add-ons.
        GTValues.RA.stdBuilder()
            .itemInputs(new ItemStack(Items.firework_charge))
            .itemOutputs(new ItemStack(Items.diamond))
            .duration(120)
            .eut(512)
            .metadata(COIL_HEAT, 7_201)
            .addTo(blastFurnaceRecipes);
        GTValues.RA.stdBuilder()
            .itemInputs(new ItemStack(Items.magma_cream))
            .fluidInputs(Materials.Water.getFluid(144))
            .fluidOutputs(Materials.Gold.getMolten(144))
            .duration(120)
            .eut(512)
            .addTo(alloyBlastSmelterRecipes);
        GTValues.RA.stdBuilder()
            .itemInputs(new ItemStack(Items.spider_eye), new ItemStack(Items.fermented_spider_eye))
            .itemOutputs(new ItemStack(Items.emerald))
            .duration(120)
            .eut(512)
            .addTo(alloySmelterRecipes);
        // One kelvin too hot for EV. Keep this recipe above one tick even with the test's high-amperage hatch.
        GTValues.RA.stdBuilder()
            .itemInputs(new ItemStack(Items.ender_eye))
            .itemOutputs(new ItemStack(Items.flint))
            .duration(3_072)
            .eut(512)
            .metadata(COIL_HEAT, 7_402)
            .addTo(blastFurnaceRecipes);
    }

    private void verifyProcessing() {
        require(
            machine.searchesAllRecipeMaps() && !machine.supportsMachineModeSwitch()
                && machine.getAvailableRecipeMaps()
                    .size() == 3
                && machine.getAvailableRecipeMaps()
                    .containsAll(List.of(blastFurnaceRecipes, alloyBlastSmelterRecipes, alloySmelterRecipes)),
            "automatic recipe selection");
        controller.enableWorking();
        power.setStoredEU(power.getEUCapacity());
        loadBatch(1);
        var tooHot = blastFurnaceRecipes.findRecipeQuery()
            .items(input.getStackInSlot(0))
            .findAll()
            .filter(r -> r.mSpecialValue == 7_402)
            .findFirst()
            .orElseThrow();
        require(
            MachineLimits.whyNot(List.of(machine), blastFurnaceRecipes, tooHot) != null,
            "terminal accepted cold furnace");
        var failure = machine.checkProcessing();
        require(
            "insufficient_heat".equals(failure.getID()) && machine.getRecipeThreadTasks()
                .isEmpty() && ItemStack.areItemStacksEqual(input.getStackInSlot(0), new ItemStack(Items.ender_eye)),
            "insufficient heat accepted or consumed: " + failure.getDisplayString());
        input.setInventorySlotContents(0, new ItemStack(Items.firework_charge));
        input.setInventorySlotContents(1, new ItemStack(Items.magma_cream));
        input.setInventorySlotContents(2, new ItemStack(Items.spider_eye));
        input.setInventorySlotContents(3, new ItemStack(Items.fermented_spider_eye));
        var water = machine.mInputHatches.get(0);
        water.setFillableStack(Materials.Water.getFluid(144));
        for (int i = 0; i < 3; i++) {
            var result = machine.checkProcessing();
            require(result.wasSuccessful(), "recipe " + i + " " + result.getDisplayString());
        }
        var tasks = machine.getRecipeThreadTasks();
        require(
            tasks.size() == 3 && tasks.stream()
                .allMatch(task -> task.getParallels() == 1),
            "expected three simultaneous single runs");
        // EV allows one overclock. Only the alloy maps have at least 1800 K surplus here.
        for (var task : tasks) {
            boolean blast = task.getOutputs()
                .hasItemOutput(new ItemStack(Items.diamond));
            require(
                task.getEUt() == (blast ? 1_024 : 925) && task.getDuration() == (blast ? 20 : 10),
                "heat bonus for " + (blast ? "EBF" : "alloy")
                    + " at "
                    + task.getEUt()
                    + " EU/t for "
                    + task.getDuration()
                    + " ticks");
        }
        for (int slot = 0; slot < 4; slot++) require(input.getStackInSlot(slot) == null, "unconsumed slot " + slot);
        require(water.mFluid == null || water.mFluid.amount == 0, "unconsumed water");
        for (int i = 0; i < 100 && !machine.getRecipeThreadTasks()
            .isEmpty(); i++) {
            power.setStoredEU(power.getEUCapacity());
            controller.updateEntity();
        }
        require(
            machine.getRecipeThreadTasks()
                .isEmpty()
                && Arrays.stream(output.mInventory)
                    .anyMatch(item -> ItemStack.areItemStacksEqual(item, new ItemStack(Items.diamond)))
                && Arrays.stream(output.mInventory)
                    .anyMatch(item -> ItemStack.areItemStacksEqual(item, new ItemStack(Items.emerald)))
                && Materials.Gold.getMolten(144)
                    .isFluidStackIdentical(machine.mOutputHatches.get(0).mFluid),
            "three-map output delivery");
    }

    private void verifyAlloyBlastRecipe(long expectedPower, int expectedTicks) {
        var carbon = Materials.Carbon.getDust(4);
        var nitrobenzene = new FluidStack(GTPPFluids.Nitrobenzene, 500);
        var nitrogen = Materials.Nitrogen.getGas(1_000);
        var product = MaterialLoader.nitrobenzeneNitrogen()
            .getMolten(576);
        var recipe = alloyBlastSmelterRecipes.findRecipeQuery()
            .items(carbon)
            .fluids(nitrobenzene, nitrogen)
            .findAll()
            .filter(r -> r.mFluidOutputs.length > 0 && product.isFluidEqual(r.mFluidOutputs[0]))
            .findFirst()
            .orElseThrow();
        require(
            MachineLimits.whyNot(List.of(machine), alloyBlastSmelterRecipes, recipe) == null,
            "terminal rejected a discounted alloy recipe");
        input.setInventorySlotContents(0, carbon);
        machine.mInputHatches.get(0)
            .setFillableStack(nitrobenzene);
        machine.mInputHatches.get(1)
            .setFillableStack(nitrogen);
        machine.mOutputHatches.get(0)
            .setFillableStack(null);
        var result = machine.checkProcessing();
        require(result.wasSuccessful(), "alloy blast recipe " + result.getDisplayString());
        var task = machine.getRecipeThreadTasks()
            .get(0);
        require(
            task.getEUt() == expectedPower && task.getDuration() == expectedTicks,
            "alloy blast recipe " + task.getEUt() + " EU/t for " + task.getDuration() + " ticks");
        for (int i = 0; i < 150 && !machine.getRecipeThreadTasks()
            .isEmpty(); i++) {
            power.setStoredEU(power.getEUCapacity());
            controller.updateEntity();
        }
        require(
            machine.getRecipeThreadTasks()
                .isEmpty() && product.isFluidStackIdentical(machine.mOutputHatches.get(0).mFluid),
            "alloy blast delivery");
    }

    private void verifyCapacity(World world) {
        machine.setVoidingMode(VoidingMode.VOID_ALL);
        var pos = ports.get(0);
        world.setBlockToAir(pos.posX, pos.posY, pos.posZ);
        power = place(world, pos, ItemList.Hatch_Energy_UEV.get(1));
        form();
        require(machine.getHeatingCapacity() == 8_001, "new voltage did not update heat");
        input.setInventorySlotContents(0, new ItemStack(Items.spider_eye));
        input.setInventorySlotContents(1, new ItemStack(Items.fermented_spider_eye));
        require(
            machine.checkProcessing()
                .wasSuccessful(),
            "one-tick alloy start");
        var shortTask = machine.getRecipeThreadTasks()
            .get(0);
        require(
            shortTask.getDuration() == 1 && shortTask.getEUt() == 59_147,
            "unproductive overclocks " + shortTask.getEUt() + " EU/t for " + shortTask.getDuration() + " ticks");
        power.setStoredEU(power.getEUCapacity());
        controller.updateEntity();
        require(
            machine.getRecipeThreadTasks()
                .isEmpty(),
            "one-tick alloy completion");
        loadBatch(4_097);
        var first = machine.checkProcessing();
        require(first.wasSuccessful(), "large batch " + first.getDisplayString());
        require(
            machine.getRecipeThreadTasks()
                .get(0)
                .getParallels() == 4_096 && input.getStackInSlot(0).stackSize == 1,
            "4097th input not left in the bus");
        place(world, ports.get(10), CustomItemList.eM_energyTunnel7_UIV.get(1));
        form();
        for (int slot = 1; slot < 64; slot++) {
            loadBatch(4_096);
            var start = machine.checkProcessing();
            require(start.wasSuccessful(), "slot " + slot + " " + start.getDisplayString());
        }
        loadBatch(1);
        var tasks = machine.getRecipeThreadTasks();
        require(
            tasks.size() == 64 && tasks.stream()
                .allMatch(task -> task.getParallels() == 4_096)
                && !machine.checkProcessing()
                    .wasSuccessful()
                && input.getStackInSlot(0).stackSize == 1,
            "64-thread capacity or input accounting");
    }

    private void loadBatch(int batches) {
        input.setInventorySlotContents(0, new ItemStack(Items.ender_eye));
        input.getStackInSlot(0).stackSize = batches;
    }

    private void verifyModules(World world) {
        var modules = List.of(
            GTNRItemList.StaticParallelControllerT1,
            GTNRItemList.StaticSpeedControllerT1,
            GTNRItemList.PowerConsumptionControllerT1,
            GTNRItemList.PerfectOverclockController,
            GTNRItemList.ThreadControllerT1);
        for (int i = 0; i < modules.size(); i++) place(
            world,
            ports.get(5 + i),
            modules.get(i)
                .get(1));
        form();
        require(
            machine.getParameterModules()
                .size() == modules.size() && machine.getTotalRecipeThreads() == 65
                && machine.getMaxParallelRecipes() == 4_096 * 9
                && machine.getSpeedMultiplier() == 6
                && machine.getEUtMultiplier() == 0.5 * 0.95
                && machine.getOverclockTimeReduction() == 8,
            "parameter modules did not apply");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
