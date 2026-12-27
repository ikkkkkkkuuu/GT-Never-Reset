package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.common.machine.hatch.CrossRecipeMEPatternBuffer;
import com.xyp.gtneverreset.common.machine.multiblock.FieldExtruderFactory;
import com.xyp.gtneverreset.common.machine.tooltip.MultiblockPerformanceReader;
import com.xyp.gtneverreset.common.machine.tooltip.StructureSummary;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipReader;
import com.xyp.gtneverreset.common.me.CircuitPatternCodec;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import appeng.api.AEApi;
import appeng.container.ContainerNull;
import appeng.tile.networking.TileCreativeEnergyCell;
import appeng.util.inv.MEInventoryCrafting;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;
import gregtech.api.enums.VoidingMode;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchInputBus;
import gregtech.api.metatileentity.implementations.MTEHatchOutputBus;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.AssemblyLineUtils;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTUtility;
import tectech.recipe.TecTechRecipeMaps;
import tectech.thing.CustomItemList;

// Run :runServer25 with -I src/qa/resources/run-machine-stress.init.gradle -PbenchOutput=build/field-extruder-qa
// -PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/FieldExtruderFactoryChecks.java --no-configuration-cache
@Mod(
    modid = "fieldextruderqa",
    name = "Field Extruder Factory QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class FieldExtruderFactoryChecks {

    private static final int Y = 128;
    private final List<ChunkCoordinates> ports = new ArrayList<>();
    private int chunkRow = -1;
    private int waitingTicks;
    private BaseMetaTileEntity controller, power;
    private MTEHatchInputBus input;
    private MTEHatchOutputBus output;
    private FieldExtruderFactory machine;
    private CrossRecipeMEPatternBuffer hatch;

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
            if (chunkRow <= 6) {
                for (int x = -4; x <= 1; x++) world.getChunkFromChunkCoords(x, chunkRow);
                chunkRow++;
                return;
            }
            if (controller == null) {
                var item = GTNRItemList.FieldExtruderFactory.get(1);
                verifyRegistration(item);
                construct(world, item);
                verifyTiers(world);
                verifyBuses();
                connectME(world);
                return;
            }
            if (++waitingTicks > 200) throw new AssertionError("ME hatch did not activate");
            if (!hatch.isActive()) return;
            verifyPatterns();
            verifyCapacity(world);
            verifyModules(world);
            Files.writeString(
                result,
                "PASS\nUEV controller research and assembly, 75 x 59 x 107 structure, 24 ports and 990 generators\n"
                    + "Missing generator rejected, structure repaired, UHV to MAX scaling and five parameter modules\n"
                    + "Concurrent iron rods and sandstone via ordinary bus and ME, both dies preserved\n"
                    + "Short extrusion input protected against accidental compression\n"
                    + "256 x 262144 at UHV, 1048576 EU/t per test thread for one tick, excess inputs preserved\n");
        } catch (Throwable failure) {
            Files.writeString(result, "FAIL " + failure + "\n");
            failure.printStackTrace();
        }
        FMLCommonHandler.instance()
            .bus()
            .unregister(this);
        server.initiateShutdown();
    }

    private static void verifyRegistration(ItemStack item) {
        var recipes = AssemblyLineUtils.findALRecipeByOutput(item);
        require(item.getItemDamage() == 29_455 && recipes.size() == 1, "controller ID or recipe count");
        var recipe = recipes.iterator()
            .next();
        require(
            recipe.mEUt == TierEU.RECIPE_UEV && recipe.mDuration == 800
                && recipe.mInputs.length == 9
                && recipe.mFluidInputs.length == 4
                && ItemStack.areItemStacksEqual(recipe.mInputs[0], GTNRItemList.UniversalJointFactory.get(16))
                && ItemStack.areItemStacksEqual(recipe.mInputs[1], ItemList.ExtruderUHV.get(4))
                && ItemStack.areItemStacksEqual(recipe.mInputs[2], ItemList.CompressorUHV.get(4))
                && Arrays.stream(recipe.mInputs)
                    .allMatch(s -> s != null && s.getItem() != null && s.stackSize > 0)
                && Arrays.stream(recipe.mFluidInputs)
                    .allMatch(s -> s != null && s.getFluid() != null && s.amount > 0),
            "controller assembly line");
        require(
            TecTechRecipeMaps.researchableALRecipeList.stream()
                .anyMatch(
                    r -> item.isItemEqual(r.mOutput) && ItemList.IndustrialExtruder.get(1)
                        .isItemEqual(r.mResearchItem)
                        && r.mComputation == 1_024_000
                        && r.mComputationRequiredPerSec == 256
                        && r.mEUt == TierEU.RECIPE_UEV
                        && r.mAmperage == 1),
            "industrial extruder research");
    }

    private void construct(World world, ItemStack item) {
        var shape = MultiblockStructureLoader.load("field_extruder_factory");
        require(shape.length == 59 && shape[32][9].charAt(16) == '~', "controller offset");
        var counts = new HashMap<Character, Integer>();
        ChunkCoordinates field = null;
        for (int row = 0; row < shape.length; row++) {
            require(shape[row].length == 107, "depth");
            for (int z = 0; z < shape[row].length; z++) {
                var line = shape[row][z];
                require(line.length() == 75, "width");
                for (int x = 0; x < line.length(); x++) {
                    char symbol = line.charAt(x);
                    if (symbol == ' ') continue;
                    counts.merge(symbol, 1, Integer::sum);
                    if (symbol == 'X') ports.add(new ChunkCoordinates(16 - x, Y + 32 - row, z - 9));
                    if (symbol == 'E' && field == null) field = new ChunkCoordinates(16 - x, Y + 32 - row, z - 9);
                }
            }
        }
        require(
            counts.equals(
                Map.of('A', 6_410, 'B', 15_556, 'C', 18_615, 'D', 7_884, 'E', 990, 'F', 2_443, 'X', 24, '~', 1)),
            "structure counts " + counts);
        for (var pos : ports) world.setBlockToAir(pos.posX, pos.posY, pos.posZ);
        controller = place(world, new ChunkCoordinates(0, Y, 0), item);
        controller.disableWorking();
        machine = (FieldExtruderFactory) controller.getMetaTileEntity();
        machine.construct(new ItemStack(Items.stick), false);
        place(world, ports.get(1), ItemList.Hatch_Maintenance.get(1));
        input = (MTEHatchInputBus) place(world, ports.get(2), ItemList.Hatch_Input_Bus_IV.get(1)).getMetaTileEntity();
        output = (MTEHatchOutputBus) place(world, ports.get(3), ItemList.Hatch_Output_Bus_IV.get(1))
            .getMetaTileEntity();
        require(!machine.checkStructure(true, controller), "formed without power");
        place(world, ports.get(0), ItemList.Hatch_Energy_UHV.get(1));
        form();
        int x = field.posX, y = field.posY, z = field.posZ;
        var block = world.getBlock(x, y, z);
        int meta = world.getBlockMetadata(x, y, z);
        require(world.setBlockToAir(x, y, z) && !machine.checkStructure(true, controller), "missing field generator");
        world.setBlock(x, y, z, block, meta, 3);
        form();
    }

    private static BaseMetaTileEntity place(World world, ChunkCoordinates pos, ItemStack stack) {
        world.setBlockToAir(pos.posX, pos.posY, pos.posZ);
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
                .equals(new StructureSummary.Size(75, 59, 107))
                && MultiblockPerformanceReader.readPerformance(machine, summary)
                    .tierBonuses()
                    .size() == 4,
            "structure size or tier bonuses");
        for (int tier = VoltageIndex.MAX; tier >= VoltageIndex.UHV; tier--) {
            var energy = tier == VoltageIndex.MAX ? ItemList.Wireless_Hatch_Energy_MAX : ItemList.HATCHES_ENERGY[tier];
            power = place(world, ports.get(0), energy.get(1));
            form();
            int upgrades = tier - VoltageIndex.UHV;
            var stats = machine.getTooltipStats();
            require(
                stats.recipeThreads() == 256 + 32 * upgrades && stats.parallels() == (262_144 << upgrades)
                    && stats.speed() == 8 + 2 * upgrades
                    && Math.abs(stats.energyUsage() - 0.25 * Math.pow(0.9, upgrades)) < 1e-9
                    && stats.perfectOverclock()
                    && machine.getOverclockTimeReduction() == 4
                    && machine.getOverclockPowerIncrease() == 4,
                "tier " + tier + " " + stats);
        }
    }

    private void verifyBuses() {
        require(
            machine.searchesAllRecipeMaps() && !machine.supportsMachineModeSwitch()
                && machine.getAvailableRecipeMaps()
                    .equals(List.of(RecipeMaps.extruderRecipes, RecipeMaps.compressorRecipes)),
            "automatic extrusion and compression");
        controller.enableWorking();
        power.setStoredEU(power.getEUCapacity());
        input.setInventorySlotContents(0, Materials.Iron.getIngots(1));
        require(
            !machine.checkProcessing()
                .wasSuccessful() && ItemStack.areItemStacksEqual(input.getStackInSlot(0), Materials.Iron.getIngots(1)),
            "iron consumed without a die");
        input.setInventorySlotContents(1, ItemList.Shape_Extruder_Rod.get(1));
        input.setInventorySlotContents(2, new ItemStack(Blocks.sand, 4));
        runBoth();
        require(
            Arrays.stream(input.mInventory)
                .filter(stack -> stack != null && stack.stackSize > 0)
                .count() == 1 && Arrays.stream(input.mInventory)
                    .anyMatch(s -> ItemStack.areItemStacksEqual(s, ItemList.Shape_Extruder_Rod.get(1))),
            "ordinary inputs or die retention");
        controller.disableWorking();
    }

    private void connectME(World world) throws Exception {
        // Replace the sole input bus so the ME order cannot accidentally use the previous physical die.
        var tile = place(world, ports.get(2), GTNRItemList.CrossRecipeMEPatternBuffer.get(1));
        tile.enableWorking();
        tile.updateEntity();
        hatch = (CrossRecipeMEPatternBuffer) tile.getMetaTileEntity();
        form();
        require(machine.mDualInputHatches.contains(hatch), "ME pattern buffer was not attached");
        var cell = new TileCreativeEnergyCell();
        cell.setWorldObj(world);
        cell.yCoord = Y;
        cell.zCoord = -2;
        cell.getProxy()
            .onReady();
        hatch.getProxy()
            .onReady();
        AEApi.instance()
            .createGridConnection(
                cell.getProxy()
                    .getNode(),
                hatch.getProxy()
                    .getNode());
    }

    private void verifyPatterns() {
        submit(0, RecipeMaps.extruderRecipes, Materials.Iron.getIngots(1), rods());
        submit(1, RecipeMaps.compressorRecipes, new ItemStack(Blocks.sand, 4), new ItemStack(Blocks.sandstone));
        controller.enableWorking();
        power.setStoredEU(power.getEUCapacity());
        runBoth();
        require(
            !hatch.activeInventories(false)
                .hasNext(),
            "unconsumed ME ingredients");
        var patterns = hatch.inventories();
        var molds = CircuitPatternCodec.molds(
            patterns.next()
                .getPatternDetails());
        require(
            molds.length == 1 && ItemStack.areItemStacksEqual(molds[0], ItemList.Shape_Extruder_Rod.get(0))
                && CircuitPatternCodec.molds(
                    patterns.next()
                        .getPatternDetails()).length
                    == 0,
            "virtual die must remain local to the extrusion pattern");
    }

    private void submit(int slot, RecipeMap<?> map, ItemStack material, ItemStack product) {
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
            AEItemStack.create(material)
                .toNBTGeneric());
        outputs.appendTag(
            AEItemStack.create(product)
                .toNBTGeneric());
        tag.setTag("in", inputs);
        tag.setTag("out", outputs);
        if (map == RecipeMaps.extruderRecipes) {
            var molds = new NBTTagList();
            molds.appendTag(
                ItemList.Shape_Extruder_Rod.get(0)
                    .writeToNBT(new NBTTagCompound()));
            tag.setTag(CircuitPatternCodec.MOLDS, molds);
        }
        encoded.setTagCompound(tag);
        PatternRecipeMap.write(encoded, map.unlocalizedName);
        hatch.onPatternChange(slot, encoded);
        var table = new MEInventoryCrafting(new ContainerNull(), 1, 1);
        table.setInventorySlotContents(0, AEItemStack.create(material));
        var pattern = hatch.inventoriesReversed()
            .next();
        require(hatch.pushPattern(pattern.getPatternDetails(), table), "ME rejected " + map.unlocalizedName);
    }

    private static ItemStack rods() {
        return GTOreDictUnificator.get(OrePrefixes.stick, Materials.Iron, 2);
    }

    private void runBoth() {
        var rods = rods();
        var sandstone = new ItemStack(Blocks.sandstone);
        long initialRods = delivered(rods), initialStone = delivered(sandstone);
        for (int i = 0; i < 2; i++) {
            var result = machine.checkProcessing();
            require(
                result.wasSuccessful(),
                (hatch == null ? "bus" : "ME") + " start " + i + " " + result.getDisplayString());
        }
        var tasks = machine.getRecipeThreadTasks();
        require(
            tasks.size() == 2 && tasks.stream()
                .allMatch(t -> t.getParallels() == 1 && t.getEUt() > 0)
                && tasks.stream()
                    .anyMatch(
                        t -> t.getOutputs()
                            .hasItemOutput(rods))
                && tasks.stream()
                    .anyMatch(
                        t -> t.getOutputs()
                            .hasItemOutput(sandstone)),
            "expected simultaneous iron rods and sandstone");
        long before = power.getStoredEU();
        for (int tick = 0; tick < 20 && !machine.getRecipeThreadTasks()
            .isEmpty(); tick++) controller.updateEntity();
        require(
            machine.getRecipeThreadTasks()
                .isEmpty() && power.getStoredEU() < before
                && delivered(rods) == initialRods + 2
                && delivered(sandstone) == initialStone + 1,
            "power or output delivery " + delivered(rods) + " rods, " + delivered(sandstone) + " sandstone");
    }

    private long delivered(ItemStack expected) {
        // A pattern hatch can precede the physical output bus in the controller's list of output views.
        long count = Arrays.stream(output.mInventory)
            .filter(item -> GTUtility.areStacksEqual(expected, item))
            .mapToLong(item -> item.stackSize)
            .sum();
        if (hatch == null) return count;
        // The isolated grid supplies power but has no storage, so AE output can remain buffered.
        var tag = new NBTTagCompound();
        hatch.getMEOutput()
            .save(tag);
        var cache = tag.getTagList("patternMEItemOutput", 10);
        for (int i = 0; i < cache.tagCount(); i++) {
            var entry = cache.getCompoundTagAt(i);
            if (GTUtility.areStacksEqual(expected, GTUtility.loadItem(entry.getCompoundTag("stack"))))
                count += entry.getLong("amount");
        }
        return count;
    }

    private void verifyCapacity(World world) {
        // Eight ticks at base speed should take one tick without any additional overclocks.
        GTRecipeBuilder.builder()
            .itemInputs(new ItemStack(Blocks.command_block))
            .itemOutputs(new ItemStack(Items.stick))
            .duration(8)
            .eut(16)
            .addTo(RecipeMaps.compressorRecipes);
        require(
            !GTRecipeBuilder.builder()
                .itemInputs(new ItemStack(Blocks.command_block, 2), ItemList.Shape_Extruder_Rod.get(0))
                .itemOutputs(new ItemStack(Items.diamond))
                .duration(8)
                .eut(16)
                .addTo(RecipeMaps.extruderRecipes)
                .isEmpty(),
            "overlapping test recipe registration");
        input = (MTEHatchInputBus) place(world, ports.get(4), ItemList.Hatch_Input_Bus_IV.get(1)).getMetaTileEntity();
        place(world, ports.get(5), CustomItemList.eM_energyTunnel5_UHV.get(1));
        form();
        machine.setVoidingMode(VoidingMode.VOID_ALL);
        // The die selects extrusion, which needs two blocks. Compression must leave the single block untouched.
        var material = new ItemStack(Blocks.command_block);
        input.setInventorySlotContents(0, material.copy());
        input.setInventorySlotContents(1, ItemList.Shape_Extruder_Rod.get(1));
        require(
            !machine.checkProcessing()
                .wasSuccessful() && ItemStack.areItemStacksEqual(input.getStackInSlot(0), material),
            "compression stole a short extrusion batch");
        input.setInventorySlotContents(1, null);
        for (int slot = 0; slot < 256; slot++) {
            input.setInventorySlotContents(0, new ItemStack(Blocks.command_block));
            input.getStackInSlot(0).stackSize = 262_145;
            var start = machine.checkProcessing();
            require(start.wasSuccessful(), "slot " + slot + " " + start.getDisplayString());
            require(
                input.getStackInSlot(0) != null && input.getStackInSlot(0).stackSize == 1,
                "unexpected consumption at slot " + slot);
        }
        var tasks = machine.getRecipeThreadTasks();
        require(
            tasks.size() == 256 && tasks.stream()
                .allMatch(t -> t.getParallels() == 262_144 && t.getDuration() == 1 && t.getEUt() == 1_048_576)
                && !machine.checkProcessing()
                    .wasSuccessful()
                && input.getStackInSlot(0).stackSize == 1,
            "thread limit or power accounting");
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
            ports.get(6 + i),
            modules.get(i)
                .get(1));
        form();
        require(
            machine.getParameterModules()
                .size() == modules.size() && machine.getTotalRecipeThreads() == 257
                && machine.getMaxParallelRecipes() == 262_144 * 9
                && machine.getSpeedMultiplier() == 16
                && machine.getEUtMultiplier() == 0.25 * 0.95
                && machine.getOverclockTimeReduction() == 8,
            "parameter module effects");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
