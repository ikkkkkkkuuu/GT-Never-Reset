package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.common.machine.multiblock.HolySeparator;
import com.xyp.gtneverreset.common.machine.tooltip.MultiblockPerformanceReader;
import com.xyp.gtneverreset.common.machine.tooltip.StructureSummary;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipReader;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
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
import gregtech.api.enums.VoidingMode;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.AssemblyLineUtils;
import gregtech.api.util.GTRecipeBuilder;
import tectech.recipe.TecTechRecipeMaps;
import tectech.thing.CustomItemList;

// Run :runServer25 with -I src/qa/resources/run-machine-stress.init.gradle -PbenchOutput=build/holy-server-qa
// -PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/HolySeparatorChecks.java --no-configuration-cache
@Mod(
    modid = "holyseparatorserverqa",
    name = "Holy Separator QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class HolySeparatorChecks {

    private static final int Y = 128;
    private final List<ChunkCoordinates> ports = new ArrayList<>();
    private int chunkRow = -1;
    private BaseMetaTileEntity controller, power, input;
    private HolySeparator machine;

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
            if (chunkRow <= 2) {
                for (int x = -4; x <= 3; x++) world.getChunkFromChunkCoords(x, chunkRow);
                chunkRow++;
                return;
            }
            var item = GTNRItemList.HolySeparator.get(1);
            verifyAssemblyLine(item);
            construct(world, item);
            verifyTiers(world);
            verifyProcessing();
            verifyCapacity(world);
            verifyModules(world);
            Files.writeString(
                result,
                "PASS\nUEV research and assembly, 12 item and 4 fluid inputs\n"
                    + "113 x 105 x 53, 27054 occupied positions, 24 ports, missing field generator rejection and repair\n"
                    + "UHV to MAX scaling, distinct casing labels, four automatic tier bonuses and five modules\n"
                    + "Normal input and powered output, 256 x 131072 at UHV, excess inputs preserved\n");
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
            recipe.mEUt == TierEU.RECIPE_UEV && recipe.mDuration == 1000
                && recipe.mInputs.length == 12
                && recipe.mFluidInputs.length == 4
                && Arrays.stream(recipe.mInputs)
                    .allMatch(s -> s != null && s.getItem() != null && s.stackSize > 0)
                && Arrays.stream(recipe.mFluidInputs)
                    .allMatch(s -> s != null && s.getFluid() != null && s.amount > 0)
                && ItemStack.areItemStacksEqual(recipe.mInputs[0], GTNRItemList.UniversalJointFactory.get(16)),
            "controller ingredients, duration or voltage");
        require(
            TecTechRecipeMaps.researchableALRecipeList.stream()
                .anyMatch(
                    r -> item.isItemEqual(r.mOutput) && ItemList.IndustrialCuttingMachine.get(1)
                        .isItemEqual(r.mResearchItem)
                        && r.mComputation == 1_024_000
                        && r.mComputationRequiredPerSec == 256
                        && r.mEUt == TierEU.RECIPE_UEV
                        && r.mAmperage == 1),
            "missing industrial cutting machine research");
    }

    private void construct(World world, ItemStack item) {
        var shape = MultiblockStructureLoader.load("holy_separator");
        require(shape.length == 105 && shape[82][13].charAt(56) == '~', "controller origin");
        ChunkCoordinates fieldGenerator = null;
        int blocks = 0;
        for (int row = 0; row < shape.length; row++) {
            require(shape[row].length == 53, "depth");
            for (int z = 0; z < shape[row].length; z++) {
                String line = shape[row][z];
                require(line.length() == 113, "width");
                for (int x = 0; x < line.length(); x++) {
                    char symbol = line.charAt(x);
                    if (symbol == ' ') continue;
                    blocks++;
                    if (symbol == 'X') ports.add(new ChunkCoordinates(56 - x, Y + 82 - row, z - 13));
                    if (symbol == 'F' && fieldGenerator == null)
                        fieldGenerator = new ChunkCoordinates(56 - x, Y + 82 - row, z - 13);
                }
            }
        }
        require(blocks == 27_054 && ports.size() == 24 && fieldGenerator != null, "block and port counts");
        for (var port : ports) world.setBlockToAir(port.posX, port.posY, port.posZ);
        controller = place(world, new ChunkCoordinates(0, Y, 0), item);
        controller.disableWorking();
        machine = (HolySeparator) controller.getMetaTileEntity();
        machine.construct(new ItemStack(Items.stick), false);
        power = place(world, ports.get(0), ItemList.Hatch_Energy_UHV.get(1));
        place(world, ports.get(1), ItemList.Hatch_Maintenance.get(1));
        input = place(world, ports.get(2), ItemList.Hatch_Input_Bus_IV.get(1));
        place(world, ports.get(3), ItemList.Hatch_Output_Bus_IV.get(1));

        form();
        int x = fieldGenerator.posX, y = fieldGenerator.posY, z = fieldGenerator.posZ;
        var block = world.getBlock(x, y, z);
        int meta = world.getBlockMetadata(x, y, z);
        require(
            world.setBlockToAir(x, y, z) && !machine.checkStructure(true, controller),
            "formed with missing containment field generator");
        world.setBlock(x, y, z, block, meta, 3);
        form();
    }

    private static BaseMetaTileEntity place(World world, ChunkCoordinates pos, ItemStack stack) {
        world.setBlock(pos.posX, pos.posY, pos.posZ, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(pos.posX, pos.posY, pos.posZ);
        tile.setInitialValuesAsNBT(null, (short) stack.getItemDamage());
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

    private void verifyTiers(World world) {
        var summary = StructureTooltipReader.readStructure(machine);
        require(
            summary.size()
                .equals(new StructureSummary.Size(113, 105, 53)),
            "structure tooltip dimensions");
        for (String label : List.of("TecTech", "GTNR")) require(
            summary.blocks()
                .stream()
                .flatMap(
                    line -> line.names()
                        .stream())
                .anyMatch(name -> name.contains(label)),
            "casing label " + summary.blocks());
        var performance = MultiblockPerformanceReader.readPerformance(machine, summary);
        require(
            performance.tierBonuses()
                .size() == 4,
            "tier bonuses " + performance);
        for (int tier = VoltageIndex.MAX; tier >= VoltageIndex.UHV; tier--) {
            var pos = ports.get(0);
            world.setBlockToAir(pos.posX, pos.posY, pos.posZ);
            power = place(
                world,
                pos,
                (tier == VoltageIndex.MAX ? ItemList.Wireless_Hatch_Energy_MAX : ItemList.HATCHES_ENERGY[tier]).get(1));
            form();
            int upgrades = tier - VoltageIndex.UHV;
            var stats = machine.getTooltipStats();
            require(
                stats.recipeThreads() == 256 + 32 * upgrades && stats.parallels() == (131_072 << upgrades)
                    && stats.speed() == 8 + 2 * upgrades
                    && Math.abs(stats.energyUsage() - 0.25 * Math.pow(0.9, upgrades)) < 1e-9
                    && stats.perfectOverclock()
                    && machine.getOverclockTimeReduction() == 4
                    && machine.getOverclockPowerIncrease() == 4,
                "tier " + tier + " " + stats);
        }
    }

    private void verifyProcessing() {
        require(
            machine.getAvailableRecipeMaps()
                .equals(
                    List.of(
                        RecipeMaps.cutterRecipes,
                        RecipeMaps.latheRecipes,
                        RecipeMaps.maceratorRecipes,
                        RecipeMaps.centrifugeNonCellRecipes)),
            "recipe map order");
        machine.setMachineMode(2);
        controller.enableWorking();
        power.setStoredEU(power.getEUCapacity());
        input.setInventorySlotContents(0, Materials.Iron.getIngots(1));
        var first = machine.checkProcessing();
        require(first.wasSuccessful(), "native iron maceration " + first.getDisplayString());
        long before = power.getStoredEU();
        for (int tick = 0; tick < 20 && !machine.getRecipeThreadTasks()
            .isEmpty(); tick++) controller.updateEntity();
        var bus = machine.mOutputBusses.get(0);
        require(
            machine.getRecipeThreadTasks()
                .isEmpty() && power.getStoredEU() < before
                && Arrays.stream(bus.mInventory)
                    .anyMatch(Materials.Iron.getDust(1)::isItemEqual),
            "iron dust delivery");
    }

    private void verifyCapacity(World world) {
        // One tick at 8x speed. Extra voltage must not be converted into unbounded sub-tick parallels.
        GTRecipeBuilder.builder()
            .itemInputs(new ItemStack(Blocks.command_block))
            .itemOutputs(new ItemStack(Items.stick))
            .duration(8)
            .eut(16)
            .addTo(RecipeMaps.maceratorRecipes);
        place(world, ports.get(4), CustomItemList.eM_energyTunnel5_UHV.get(1));
        form();
        machine.setVoidingMode(VoidingMode.VOID_ALL);
        for (int slot = 0; slot < 256; slot++) {
            input.setInventorySlotContents(0, new ItemStack(Blocks.command_block));
            input.getStackInSlot(0).stackSize = 131_073;
            var start = machine.checkProcessing();
            require(start.wasSuccessful(), "slot " + slot + " " + start.getDisplayString());
            require(
                input.getStackInSlot(0) != null && input.getStackInSlot(0).stackSize == 1,
                "unexpected consumption at slot " + slot
                    + ", parallels "
                    + machine.getRecipeThreadTasks()
                        .get(slot)
                        .getParallels());
        }
        var tasks = machine.getRecipeThreadTasks();
        require(
            tasks.size() == 256 && tasks.stream()
                .allMatch(t -> t.getParallels() == 131_072 && t.getDuration() == 1 && t.getEUt() == 524_288)
                && !machine.checkProcessing()
                    .wasSuccessful()
                && input.getStackInSlot(0).stackSize == 1,
            "thread limit or EU/t " + tasks.get(0)
                .getEUt()
                + " EU/t for "
                + tasks.get(0)
                    .getDuration());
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
            ports.get(9 + i),
            modules.get(i)
                .get(1));
        form();
        require(
            machine.getParameterModules()
                .size() == modules.size() && machine.getTotalRecipeThreads() == 257
                && machine.getMaxParallelRecipes() == 131_072 * 9
                && machine.getSpeedMultiplier() == 16
                && machine.getEUtMultiplier() == 0.25 * 0.95
                && machine.getOverclockTimeReduction() == 8,
            "parameter modules did not apply");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
