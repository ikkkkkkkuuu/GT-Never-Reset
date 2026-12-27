package com.xyp.gtneverreset.qa;

import static gregtech.api.recipe.RecipeMaps.distillationTowerRecipes;
import static gregtech.api.recipe.RecipeMaps.distilleryRecipes;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.machine.hatch.CrossRecipeMEPatternBuffer;
import com.xyp.gtneverreset.common.machine.multiblock.MegaDistillery;
import com.xyp.gtneverreset.common.machine.tooltip.MultiblockPerformanceReader;
import com.xyp.gtneverreset.common.machine.tooltip.StructureSummary;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipReader;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import appeng.api.AEApi;
import appeng.container.ContainerNull;
import appeng.util.inv.MEInventoryCrafting;
import appeng.util.item.AEFluidStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.HeatingCoilLevel;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.TierEU;
import gregtech.api.enums.VoidingMode;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.AssemblyLineUtils;
import gregtech.api.util.GTModHandler;
import gregtech.common.blocks.BlockCasings5;
import gtPlusPlus.xmod.gregtech.api.enums.GregtechItemList;
import tectech.recipe.TecTechRecipeMaps;
import tectech.thing.CustomItemList;

// Run :runServer25 with -I src/qa/resources/run-machine-stress.init.gradle -PbenchOutput=build/distillery-qa
// -PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/MegaDistilleryChecks.java --no-configuration-cache
@Mod(
    modid = "megadistilleryqa",
    name = "Mega Distillery QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class MegaDistilleryChecks {

    private static final int Y = 80;
    private static final UUID OWNER = UUID.fromString("ba4cf0ee-8e09-4dc3-9245-9aae87b20d2f");
    private final List<ChunkCoordinates> ports = new ArrayList<>();
    private final List<ChunkCoordinates> coils = new ArrayList<>();
    private int chunkRow = -2;
    private BaseMetaTileEntity controller, power, input;
    private MegaDistillery machine;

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
            if (chunkRow <= 4) {
                for (int x = -4; x <= 3; x++) world.getChunkFromChunkCoords(x, chunkRow);
                chunkRow++;
                return;
            }
            var item = GTNRItemList.MegaDistillery.get(1);
            verifyAssemblyLine(item);
            construct(world, item);
            verifyTooltip();
            verifyCoils(world);
            verifyProcessing();
            verifyPatterns(world);
            verifyCapacity(world);
            verifyModules(world);
            Files.writeString(
                result,
                "PASS\nUHV assembly line and research, 87 x 140 x 62, 74798 blocks, 24 ports and 970 coils\n"
                    + "All eight coil grades, missing, mixed and low coil rejection and repair\n"
                    + "Simultaneous creosote and MTBE distillation, fluid outputs and perfect overclock\n"
                    + "ME orders with identical water inputs tagged for the two native maps\n"
                    + "64 x 8192 parallel operations, 65th start refused without consumption, all five modules\n");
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
            recipe.mEUt == TierEU.RECIPE_UHV && recipe.mDuration == 800
                && recipe.mInputs.length == 8
                && Arrays.stream(recipe.mInputs)
                    .allMatch(stack -> stack != null && stack.getItem() != null && stack.stackSize > 0)
                && Arrays.equals(
                    Arrays.stream(recipe.mInputs)
                        .mapToInt(stack -> stack.stackSize)
                        .toArray(),
                    new int[] { 16, 16, 8, 16, 4, 4, 32, 32 })
                && ItemList.Electric_Pump_UHV.get(1)
                    .isItemEqual(recipe.mInputs[3])
                && ItemList.Sensor_UHV.get(1)
                    .isItemEqual(recipe.mInputs[4])
                && Arrays.equals(
                    Arrays.stream(recipe.mFluidInputs)
                        .mapToInt(stack -> stack.amount)
                        .toArray(),
                    new int[] { 1152, 1152, 2304, 2880 }),
            "controller ingredients, duration or voltage");
        var sample = GregtechItemList.Machine_Adv_DistillationTower.get(1);
        var research = TecTechRecipeMaps.researchableALRecipeList.stream()
            .filter(r -> sample.isItemEqual(r.mResearchItem))
            .toList();
        require(research.size() == 1, "ambiguous controller research " + research.size());
        var study = research.get(0);
        require(
            item.isItemEqual(study.mOutput) && study.mEUt == TierEU.RECIPE_UHV
                && study.mComputation == 2_400_000
                && study.mComputationRequiredPerSec == 600
                && study.mAmperage == 1,
            "controller research");
    }

    private void construct(World world, ItemStack item) {
        var shape = MultiblockStructureLoader.load("mega_distillery");
        require(shape.length == 140 && shape[124][4].charAt(43) == '~', "controller origin");
        int blocks = 0;
        for (int row = 0; row < shape.length; row++) {
            require(shape[row].length == 62, "depth");
            for (int z = 0; z < shape[row].length; z++) {
                String line = shape[row][z];
                require(line.length() == 87, "width");
                for (int x = 0; x < line.length(); x++) {
                    char symbol = line.charAt(x);
                    if (symbol == ' ') continue;
                    blocks++;
                    if (symbol == '#') ports.add(new ChunkCoordinates(43 - x, Y + 124 - row, z - 4));
                    if (symbol == 'B') coils.add(new ChunkCoordinates(43 - x, Y + 124 - row, z - 4));
                }
            }
        }
        require(blocks == 74_798 && ports.size() == 24 && coils.size() == 970, "block, port or coil count");
        for (var port : ports) world.setBlockToAir(port.posX, port.posY, port.posZ);
        for (var coil : coils) world.setBlockToAir(coil.posX, coil.posY, coil.posZ);
        world.setBlockToAir(0, Y, 0);
        controller = place(world, new ChunkCoordinates(0, Y, 0), item);
        controller.disableWorking();
        machine = (MegaDistillery) controller.getMetaTileEntity();
        machine.construct(new ItemStack(Items.stick), false);
        input = place(world, ports.get(4), ItemList.Hatch_Input_Bus_IV.get(1));
        place(world, ports.get(2), ItemList.Hatch_Output_Bus_IV.get(1));
        for (int i = 10; i < 13; i++) place(world, ports.get(i), ItemList.Hatch_Input_IV.get(1));
        for (int i = 13; i < 21; i++) place(world, ports.get(i), ItemList.Hatch_Output_IV.get(1));
        place(world, ports.get(21), ItemList.Hatch_Maintenance.get(1));
        require(!machine.checkStructure(true, controller), "formed without power");
        power = place(world, ports.get(0), ItemList.Hatch_Energy_EV.get(1));
        form();
        require(
            machine.getMaxParallelRecipes() == 8_192 && machine.getSpeedMultiplier() == 4,
            "default construction must use naquadah coils");
    }

    private static BaseMetaTileEntity place(World world, ChunkCoordinates pos, ItemStack stack) {
        world.setBlock(pos.posX, pos.posY, pos.posZ, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(pos.posX, pos.posY, pos.posZ);
        tile.setInitialValuesAsNBT(null, (short) stack.getItemDamage());
        tile.setOwnerName("DistilleryQA");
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
                .equals(new StructureSummary.Size(87, 140, 62)),
            "tooltip dimensions");
        var summary = MultiblockPerformanceReader.readPerformance(machine, structure);
        var stats = summary.stats();
        require(
            stats.parallels() == 8_192 && stats.recipeThreads() == 64
                && stats.speed() == 4
                && stats.energyUsage() == 0.5
                && stats.perfectOverclock()
                && summary.tierBonuses()
                    .size() == 2,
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
            int upgrades = Math.min(n, 6);
            require(
                machine.getTotalRecipeThreads() == 64 && machine.getMaxParallelRecipes() == (8_192 << (upgrades / 2))
                    && machine.getSpeedMultiplier() == 4 + 0.5 * upgrades
                    && Math.abs(machine.getEUtMultiplier() - (50 - 5 * upgrades) / 100D) < 1e-9
                    && machine.getOverclockPowerIncrease() == 4
                    && machine.getOverclockTimeReduction() == 4,
                "unexpected parameters at " + level);
        }
    }

    private static void placeCoil(World world, ChunkCoordinates pos, HeatingCoilLevel level) {
        int meta = BlockCasings5.getMetaFromCoilHeat(level);
        world.setBlock(pos.posX, pos.posY, pos.posZ, GregTechAPI.sBlockCasings5, meta, 3);
    }

    private void verifyProcessing() {
        require(
            machine.searchesAllRecipeMaps() && !machine.supportsMachineModeSwitch()
                && machine.getAvailableRecipeMaps()
                    .equals(List.of(distilleryRecipes, distillationTowerRecipes)),
            "automatic recipe selection");
        controller.enableWorking();
        power.setStoredEU(power.getEUCapacity());
        input.setInventorySlotContents(0, ItemList.Circuit_Integrated.getWithDamage(1, 24));
        machine.mInputHatches.get(0)
            .setFillableStack(Materials.Creosote.getFluid(25));
        machine.mInputHatches.get(1)
            .setFillableStack(Materials.MTBEMixture.getGas(900));
        for (int i = 0; i < 2; i++) {
            var result = machine.checkProcessing();
            require(result.wasSuccessful(), "recipe " + i + " " + result.getDisplayString());
        }
        var tasks = machine.getRecipeThreadTasks();
        require(
            tasks.size() == 2 && tasks.stream()
                .allMatch(task -> task.getParallels() == 1)
                && machine.mInputHatches.stream()
                    .allMatch(h -> h.mFluid == null || h.mFluid.amount == 0),
            "two simultaneous single runs");
        var lubricant = tasks.stream()
            .filter(
                t -> t.getOutputs()
                    .hasFluidOutput(Materials.Lubricant.getFluid(1)))
            .findFirst()
            .orElseThrow();
        require(
            lubricant.getEUt() == 240 && lubricant.getDuration() == 1,
            "EV lubricant " + lubricant.getEUt() + " EU/t, " + lubricant.getDuration() + "t");
        finish();
        for (var expected : List.of(
            Materials.Lubricant.getFluid(8),
            Materials.AntiKnock.getFluid(400),
            Materials.Methanol.getFluid(500),
            Materials.Butene.getGas(400))) {
            checkOutput(expected);
        }
        require(input.getStackInSlot(0) != null, "consumed circuit");
        input.setInventorySlotContents(0, null);
    }

    private void checkOutput(FluidStack expected) {
        require(
            machine.mOutputHatches.stream()
                .anyMatch(h -> expected.isFluidStackIdentical(h.mFluid)),
            "missing " + expected.getLocalizedName() + " " + expected.amount);
    }

    private void finish() {
        for (int i = 0; i < 120 && !machine.getRecipeThreadTasks()
            .isEmpty(); i++) {
            power.setStoredEU(power.getEUCapacity());
            controller.updateEntity();
        }
        require(
            machine.getRecipeThreadTasks()
                .isEmpty(),
            "unfinished tasks");
    }

    private void verifyPatterns(World world) {
        var hatch = (CrossRecipeMEPatternBuffer) place(
            world,
            ports.get(22),
            GTNRItemList.CrossRecipeMEPatternBuffer.get(1)).getMetaTileEntity();
        form();
        require(machine.mDualInputHatches.contains(hatch), "ME buffer not connected");
        // The same volume of water requires 1 tower craft or 100 distillery crafts.
        var water = Materials.Water.getFluid(1_000);
        var distilled = GTModHandler.getDistilledWater(1_000);
        deliver(hatch, distillationTowerRecipes, water, distilled);
        deliver(hatch, distilleryRecipes, water, distilled);
        var tasks = machine.getRecipeThreadTasks();
        require(
            tasks.size() == 2 && tasks.get(0)
                .getParallels() == 1
                && tasks.get(1)
                    .getParallels() == 100,
            "tagged water pattern quantities");
        finish();
        checkOutput(GTModHandler.getDistilledWater(2_000));
    }

    private void deliver(CrossRecipeMEPatternBuffer hatch, RecipeMap<?> map, FluidStack feed, FluidStack product) {
        var encoded = AEApi.instance()
            .definitions()
            .items()
            .encodedUltimatePattern()
            .maybeStack(1)
            .get();
        var tag = new NBTTagCompound();
        var inputs = new NBTTagList();
        var outputs = new NBTTagList();
        inputs.appendTag(
            AEFluidStack.create(feed)
                .toNBTGeneric());
        outputs.appendTag(
            AEFluidStack.create(product)
                .toNBTGeneric());
        tag.setTag("in", inputs);
        tag.setTag("out", outputs);
        encoded.setTagCompound(tag);
        PatternRecipeMap.write(encoded, map.unlocalizedName);
        hatch.onPatternChange(0, encoded);
        var slot = hatch.inventories()
            .next();
        var delivery = new MEInventoryCrafting(new ContainerNull(), 1, 1);
        delivery.setInventorySlotContents(0, AEFluidStack.create(feed));
        require(slot.insertItemsAndFluids(delivery), "ME delivery " + map.unlocalizedName);
        var start = machine.checkProcessing();
        require(
            start.wasSuccessful() && slot.isEmpty(),
            "ME start " + map.unlocalizedName + " " + start.getDisplayString());
    }

    private void verifyCapacity(World world) {
        machine.setVoidingMode(VoidingMode.VOID_ALL);
        place(world, ports.get(3), CustomItemList.eM_energyTunnel7_UIV.get(1));
        form();
        var feed = machine.mInputHatches.get(0);
        for (int slot = 0; slot < 64; slot++) {
            feed.setFillableStack(Materials.Water.getFluid(81_930));
            var start = machine.checkProcessing();
            require(start.wasSuccessful(), "slot " + slot + " " + start.getDisplayString());
            require(feed.mFluid != null && feed.mFluid.amount == 10, "8193rd input not left in hatch at " + slot);
        }
        var tasks = machine.getRecipeThreadTasks();
        require(
            tasks.size() == 64 && tasks.stream()
                .allMatch(task -> task.getParallels() == 8_192 && task.getDuration() == 1)
                && !machine.checkProcessing()
                    .wasSuccessful()
                && feed.mFluid.amount == 10,
            "64-thread capacity or input accounting");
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
                && machine.getMaxParallelRecipes() == 8_192 * 9
                && machine.getSpeedMultiplier() == 8
                && machine.getEUtMultiplier() == 0.5 * 0.95
                && machine.getOverclockTimeReduction() == 8,
            "parameter modules did not apply");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
