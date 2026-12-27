package com.xyp.gtneverreset.qa;

import static gregtech.api.recipe.RecipeMaps.cannerRecipes;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.machine.hatch.CrossRecipeMEPatternBuffer;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadTask;
import com.xyp.gtneverreset.common.machine.multiblock.MegaCanner;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import appeng.api.AEApi;
import appeng.api.storage.data.IAEStack;
import appeng.container.ContainerNull;
import appeng.tile.networking.TileCreativeEnergyCell;
import appeng.util.inv.MEInventoryCrafting;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.MetaTileEntityIDs;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;
import gregtech.api.enums.VoidingMode;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gregtech.api.metatileentity.implementations.MTEHatchInputBus;
import gregtech.api.metatileentity.implementations.MTEHatchOutputBus;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.AssemblyLineUtils;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTUtility;
import tectech.thing.CustomItemList;

// Run :runServer25 with -I src/qa/resources/run-machine-stress.init.gradle -PbenchOutput=build/mega-canner-qa
// -PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/MegaCannerChecks.java --no-configuration-cache
@Mod(modid = "megacannerqa", name = "Mega Canner QA", version = "1", dependencies = "required-after:gtneverreset")
public final class MegaCannerChecks {

    private static final int Y = 128;
    private static final int PARALLELS = 16_384;
    private final List<ChunkCoordinates> ports = new ArrayList<>();
    private int originX;
    private int chunk = -1;
    private int ticks;
    private BaseMetaTileEntity controller, power, bus;
    private MegaCanner machine;
    private MTEHatchInput tank;
    private MTEHatchOutputBus output;
    private CrossRecipeMEPatternBuffer hatch;
    private ItemStack empty, filled, drained;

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
            if (chunk == -1) while (!world.isAirBlock(originX, Y, 0)) originX += 128;
            if (chunk <= 6) {
                for (int x = -3; x <= 4; x++) world.getChunkFromChunkCoords((originX >> 4) + x, chunk);
                chunk++;
                return;
            }
            if (controller == null) {
                var item = GTNRItemList.MegaCanner.get(1);
                verifyRecipe(item);
                construct(world, item);
                verifyOrdinaryInputs();
                connectME(world);
                return;
            }
            if (!hatch.isActive() && ++ticks < 200) return;
            require(hatch.isActive(), "ME grid did not become active");
            controller.enableWorking();
            verifyPatterns();
            verifyCapacity();
            verifyModules(world);
            Files.writeString(
                result,
                "PASS\nUV multi-canner scan, UHV assembly line and controller registration\n"
                    + "84 x 59 x 94, 43757 blocks, 24 ports, missing casing rejection and repair, normal and laser power\n"
                    + "Physical lithium and mercury batteries, dynamic IC2 cell filling and emptying\n"
                    + "Concurrent ME lithium batteries, water fill and drain, named lava cell with NBT preserved\n"
                    + "64 x 16384 dynamic fills, 1 tick, 32768 EU/t each, 2097152 EU/t total, 65th start rejected\n"
                    + "Pending outputs survive NBT reload, five parameter modules apply, duplicate module rejected\n");
        } catch (Throwable failure) {
            Files.writeString(result, "FAIL " + failure + "\n");
            failure.printStackTrace();
        }
        FMLCommonHandler.instance()
            .bus()
            .unregister(this);
        server.initiateShutdown();
    }

    private static void verifyRecipe(ItemStack item) {
        var lines = AssemblyLineUtils.findALRecipeByOutput(item);
        require(lines.size() == 1, "expected one controller recipe");
        var line = lines.iterator()
            .next();
        require(
            ItemStack.areItemStacksEqual(line.mResearchItem, ItemList.Machine_Multi_Canner.get(1))
                && line.mResearchTime == 1_200
                && line.mResearchVoltage == TierEU.RECIPE_UV,
            "multi-canner scan");
        require(
            line.mEUt == TierEU.RECIPE_UHV && line.mDuration == 3_600
                && line.mOutput.stackSize == 1
                && line.mInputs.length == 8
                && line.mFluidInputs.length == 2
                && Materials.SolderingAlloy.getMolten(36_864)
                    .isFluidStackIdentical(line.mFluidInputs[0])
                && Materials.Polytetrafluoroethylene.getMolten(9_216)
                    .isFluidStackIdentical(line.mFluidInputs[1]),
            "assembly line parameters or fluids");
        var inputs = List.of(
            ItemList.Machine_Multi_Canner.get(16),
            new ItemStack(GregTechAPI.sBlockMachines, 8, MetaTileEntityIDs.HULL_UHV.ID),
            ItemList.Electric_Pump_UHV.get(32),
            ItemList.Electric_Motor_UHV.get(16),
            ItemList.Robot_Arm_UHV.get(8),
            ItemList.Conveyor_Module_UHV.get(16),
            ItemList.Sensor_UHV.get(8));
        for (int i = 0; i < inputs.size(); i++) {
            require(ItemStack.areItemStacksEqual(inputs.get(i), line.mInputs[i]), "assembly line ingredient " + i);
        }
        require(
            line.mInputs[7].stackSize == 16
                && GTOreDictUnificator.isItemStackInstanceOf(line.mInputs[7], OrePrefixes.circuit.get(Materials.UHV)),
            "UHV circuits");
    }

    private void construct(World world, ItemStack item) {
        var shape = MultiblockStructureLoader.load("mega_canner");
        require(shape.length == 59 && shape[34][0].charAt(52) == '~', "height and controller offset");
        ChunkCoordinates casing = null;
        int[] count = new int[128];
        int blocks = 0;
        for (int row = 0; row < shape.length; row++) {
            require(shape[row].length == 94, "depth");
            for (int z = 0; z < shape[row].length; z++) {
                String slice = shape[row][z];
                require(slice.length() == 84, "width");
                for (int x = 0; x < slice.length(); x++) {
                    char symbol = slice.charAt(x);
                    if (symbol == ' ') continue;
                    blocks++;
                    count[symbol]++;
                    if (symbol == 'X') ports.add(new ChunkCoordinates(originX + 52 - x, Y + 34 - row, z));
                    if (symbol == 'F' && casing == null)
                        casing = new ChunkCoordinates(originX + 52 - x, Y + 34 - row, z);
                }
            }
        }
        require(
            blocks == 43_757 && count['~'] == 1
                && count['A'] == 6_265
                && count['B'] == 15_982
                && count['C'] == 1_765
                && count['D'] == 1_389
                && count['E'] == 4_416
                && count['F'] == 13_915
                && ports.size() == 24
                && casing != null,
            "structure legend or block count " + blocks);
        controller = place(world, new ChunkCoordinates(originX, Y, 0), item);
        controller.disableWorking();
        machine = (MegaCanner) controller.getMetaTileEntity();
        machine.construct(new ItemStack(Items.stick), false);
        require(!machine.checkStructure(true, controller), "formed without hatches");
        var energy = ports.get(0);
        place(world, energy, CustomItemList.eM_energyTunnel1_UHV.get(1));
        place(world, ports.get(1), ItemList.Hatch_Maintenance.get(1));
        bus = place(world, ports.get(2), ItemList.Hatch_Input_Bus_IV.get(1));
        output = (MTEHatchOutputBus) place(world, ports.get(3), ItemList.Hatch_Output_Bus_IV.get(1))
            .getMetaTileEntity();
        form();
        require(machine.getMaxInputEu() > 0, "laser input not detected");
        var block = world.getBlock(casing.posX, casing.posY, casing.posZ);
        int meta = world.getBlockMetadata(casing.posX, casing.posY, casing.posZ);
        world.setBlockToAir(casing.posX, casing.posY, casing.posZ);
        require(!machine.checkStructure(true, controller), "missing casing accepted");
        world.setBlock(casing.posX, casing.posY, casing.posZ, block, meta, 3);
        world.setBlockToAir(energy.posX, energy.posY, energy.posZ);
        power = place(world, energy, ItemList.Hatch_Energy_UHV.get(1));
        tank = (MTEHatchInput) place(world, ports.get(4), ItemList.Hatch_Input_IV.get(1)).getMetaTileEntity();
        place(world, ports.get(5), ItemList.Hatch_Output_IV.get(1));
        form();
        require(
            machine.getRecipeMap() == cannerRecipes && machine.getTotalRecipeThreads() == 64
                && machine.getMaxParallelRecipes() == PARALLELS
                && machine.getSpeedMultiplier() == 4
                && machine.getEUtMultiplier() == 0.5
                && machine.getOverclockPowerIncrease() == 4
                && machine.getOverclockTimeReduction() == 4
                && machine.isInputSeparationEnabled()
                && !machine.isBatchModeEnabled(),
            "unmodified controller parameters");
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
        machine.mStartUpCheck = -1;
        machine.mUpdate = 1000;
    }

    private void verifyOrdinaryInputs() {
        controller.enableWorking();
        power.setStoredEU(power.getEUCapacity());
        empty = ItemList.Cell_Universal_Fluid.get(1);
        var water = Materials.Water.getFluid(1_000);
        empty.setTagCompound(null);
        filled = GTUtility.fillFluidContainer(water, empty.copy(), false, true);
        drained = GTUtility.getContainerItem(filled, true);
        require(
            filled != null && drained != null
                && water.isFluidStackIdentical(GTUtility.getFluidForFilledItem(filled, true)),
            "IC2 universal cell");
        // The registered bucket recipes do not exercise FluidCannerBackend's NBT-sensitive fallback.
        var fill = cannerRecipes.findRecipeQuery()
            .items(empty.copy())
            .fluids(water)
            .find();
        var drain = cannerRecipes.findRecipeQuery()
            .items(filled)
            .find();
        drained = AEItemStack.create(drained)
            .getItemStack();
        require(!empty.hasTagCompound() && !drained.hasTagCompound(), "expected untagged AE cells");
        for (var recipe : List.of(fill, drain)) {
            require(
                recipe.isNBTSensitive && !recipe.mCanBeBuffered && recipe.mDuration == 16 && recipe.mEUt == 1,
                "expected dynamic 1000 mB recipe");
        }
        bus.setInventorySlotContents(0, Materials.Lithium.getDust(4));
        bus.setInventorySlotContents(1, ItemList.Battery_Hull_LV.get(2));
        startJob(2);
        bus.setInventorySlotContents(0, ItemList.Battery_Hull_LV.get(1));
        tank.setFillableStack(Materials.Mercury.getFluid(1_000));
        startJob(1);
        require(tank.getFluidAmount() == 0, "unconsumed mercury");
        bus.setInventorySlotContents(0, GTUtility.copyAmount(3, empty));
        tank.setFillableStack(Materials.Water.getFluid(3_000));
        startJob(3);
        require(tank.getFluidAmount() == 0, "unconsumed fill water");
        bus.setInventorySlotContents(0, GTUtility.copyAmount(4, filled));
        startJob(4);
        require(bus.getStackInSlot(0) == null && bus.getStackInSlot(1) == null, "unconsumed items");
        finishFourJobs();
        require(
            delivered(ItemList.Battery_RE_LV_Lithium.get(1)) == 2 && delivered(filled) == 3
                && delivered(ItemList.Battery_SU_LV_Mercury.getWithCharge(1, Integer.MAX_VALUE)) == 1
                && delivered(drained) == 4
                && Materials.Water.getFluid(4_000)
                    .isFluidStackIdentical(machine.mOutputHatches.get(0).mFluid),
            "wrong physical delivery " + Arrays.toString(output.mInventory));
        controller.disableWorking();
    }

    private int delivered(ItemStack item) {
        return Arrays.stream(output.mInventory)
            .filter(stack -> stack != null && GTUtility.areStacksEqual(stack, item))
            .mapToInt(stack -> stack.stackSize)
            .sum();
    }

    private RecipeThreadTask startJob(int parallels) {
        int index = machine.getRecipeThreadTasks()
            .size();
        var result = machine.checkProcessing();
        require(result.wasSuccessful(), "job " + index + " rejected " + result.getDisplayString());
        var task = machine.getRecipeThreadTasks()
            .get(index);
        require(
            task.getParallels() == parallels,
            "job " + index + " started " + task.getParallels() + " instead of " + parallels);
        return task;
    }

    private void finishFourJobs() {
        require(
            machine.getRecipeThreadTasks()
                .size() == 4,
            "four concurrent recipes");
        for (int tick = 0; tick < 50 && !machine.getRecipeThreadTasks()
            .isEmpty(); tick++) {
            power.setStoredEU(power.getEUCapacity());
            controller.updateEntity();
        }
        require(
            machine.getRecipeThreadTasks()
                .isEmpty(),
            "delivery stalled");
    }

    private void connectME(World world) throws Exception {
        var tile = place(world, ports.get(6), GTNRItemList.CrossRecipeMEPatternBuffer.get(1));
        tile.enableWorking();
        hatch = (CrossRecipeMEPatternBuffer) tile.getMetaTileEntity();
        form();
        require(machine.mDualInputHatches.contains(hatch), "ME input not attached");
        var cell = new TileCreativeEnergyCell();
        cell.setWorldObj(world);
        cell.xCoord = originX;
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
        power.setStoredEU(power.getEUCapacity());
        var battery = ItemList.Battery_RE_LV_Lithium.get(1);
        var water = Materials.Water.getFluid(1_000);
        push(
            0,
            List.of(
                AEItemStack.create(Materials.Lithium.getDust(2)),
                AEItemStack.create(ItemList.Battery_Hull_LV.get(1))),
            List.of(AEItemStack.create(battery)));
        push(1, List.of(AEItemStack.create(empty), AEFluidStack.create(water)), List.of(AEItemStack.create(filled)));
        push(2, List.of(AEItemStack.create(filled)), List.of(AEItemStack.create(drained), AEFluidStack.create(water)));
        ItemStack named = empty.copy()
            .setStackDisplayName("Reserved");
        FluidStack lava = new FluidStack(FluidRegistry.LAVA, 1_000);
        ItemStack lavaCell = GTUtility.fillFluidContainer(lava, named.copy(), false, true);
        require(lavaCell != null && "Reserved".equals(lavaCell.getDisplayName()), "named IC2 cell");
        push(3, List.of(AEItemStack.create(named), AEFluidStack.create(lava)), List.of(AEItemStack.create(lavaCell)));
        for (int i = 0; i < 4; i++) startJob(1);
        hatch.inventories()
            .forEachRemaining(slot -> require(slot.isEmpty(), "unconsumed ME inputs"));
        var jobs = machine.getRecipeThreadTasks();
        for (var item : List.of(battery, filled, drained, lavaCell)) {
            require(
                jobs.stream()
                    .mapToInt(
                        job -> job.getOutputs()
                            .getItemAmount(item)
                            .intValueExact())
                    .sum() == 1,
                "wrong tagged output " + item);
        }
        require(
            jobs.stream()
                .mapToInt(
                    job -> job.getOutputs()
                        .getFluidAmount(water)
                        .intValueExact())
                .sum() == 1_000,
            "wrong tagged fluid yield");
        var saved = new NBTTagCompound();
        machine.saveNBTData(saved);
        machine.loadNBTData(saved);
        form();
        finishFourJobs();
        require(
            delivered(battery) == 3 && delivered(filled) == 4
                && delivered(lavaCell) == 1
                && delivered(drained) == 5
                && Materials.Water.getFluid(5_000)
                    .isFluidStackIdentical(machine.mOutputHatches.get(0).mFluid),
            "queued ME outputs after NBT reload");
    }

    private void push(int index, List<IAEStack<?>> ingredients, List<IAEStack<?>> products) {
        var pattern = AEApi.instance()
            .definitions()
            .items()
            .encodedUltimatePattern()
            .maybeStack(1)
            .get();
        var tag = new NBTTagCompound();
        var in = new NBTTagList();
        var out = new NBTTagList();
        ingredients.forEach(input -> in.appendTag(input.toNBTGeneric()));
        products.forEach(product -> out.appendTag(product.toNBTGeneric()));
        tag.setTag("in", in);
        tag.setTag("out", out);
        pattern.setTagCompound(tag);
        PatternRecipeMap.write(pattern, cannerRecipes.unlocalizedName);
        hatch.onPatternChange(index, pattern);
        var slots = hatch.inventories();
        for (int i = 0; i < index; i++) slots.next();
        var table = new MEInventoryCrafting(new ContainerNull(), ingredients.size(), 1);
        for (int i = 0; i < ingredients.size(); i++) table.setInventorySlotContents(
            i,
            ingredients.get(i)
                .copy());
        require(
            hatch.pushPattern(
                slots.next()
                    .getPatternDetails(),
                table),
            "ME rejected pattern " + index);
    }

    private void verifyCapacity() {
        // Inject oversized lots directly to separate processing limits from physical I/O capacity.
        machine.setVoidingMode(VoidingMode.VOID_ALL);
        ((MTEHatchInputBus) bus.getMetaTileEntity()).disableSort = true;
        for (int i = 0; i < 64; i++) {
            bus.setInventorySlotContents(0, empty.copy());
            bus.getStackInSlot(0).stackSize = PARALLELS + 1;
            tank.setFillableStack(Materials.Water.getFluid((PARALLELS + 1) * 1_000));
            var task = startJob(PARALLELS);
            require(
                task.getDuration() == 1 && task.getEUt() == 32_768
                    && task.getOutputs()
                        .getItemAmount(filled)
                        .intValueExact() == PARALLELS
                    && spareBatch(),
                "job " + i
                    + " ran for "
                    + task.getDuration()
                    + " ticks at "
                    + task.getEUt()
                    + " EU/t, available "
                    + machine.getMaxInputEu());
        }
        var tasks = machine.getRecipeThreadTasks();
        require(
            tasks.size() == 64 && tasks.stream()
                .mapToLong(RecipeThreadTask::getEUt)
                .sum() == 2_097_152
                && !machine.checkProcessing()
                    .wasSuccessful()
                && spareBatch(),
            "power reservation or 65th start");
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
            ports.get(7 + i),
            modules.get(i)
                .get(1));
        form();
        require(
            machine.getParameterModules()
                .size() == modules.size() && machine.getTotalRecipeThreads() == 65
                && machine.getMaxParallelRecipes() == PARALLELS * 9
                && machine.getSpeedMultiplier() == 8
                && machine.getEUtMultiplier() == 0.5 * 0.95
                && machine.getOverclockTimeReduction() == 8,
            "parameter module effects");
        place(world, ports.get(12), GTNRItemList.ThreadControllerT1.get(1));
        require(!machine.checkStructure(true, controller), "duplicate thread module accepted");
    }

    private boolean spareBatch() {
        return ItemStack.areItemStacksEqual(bus.getStackInSlot(0), empty) && tank.getFluidAmount() == 1_000;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
