package com.xyp.gtneverreset.qa;

import static com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps.mineralLiberationFlotationRecipes;
import static gtPlusPlus.core.fluids.GTPPFluids.ChalcopyriteFlotationFroth;
import static gtPlusPlus.core.fluids.GTPPFluids.NetherrackFlotationFroth;
import static gtPlusPlus.core.fluids.GTPPFluids.PineOil;
import static gtPlusPlus.core.fluids.GTPPFluids.SphaleriteFlotationFroth;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputME;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadTask;
import com.xyp.gtneverreset.common.machine.multiblock.MineralLiberationFlotationComplex;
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
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gregtech.api.metatileentity.implementations.MTEHatchInputBus;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.AssemblyLineUtils;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipe.GTRecipe_WithAlt;
import gtPlusPlus.xmod.gregtech.api.enums.GregtechItemList;
import tectech.thing.CustomItemList;

// Run :runServer25 with -I src/qa/resources/run-machine-stress.init.gradle -PbenchOutput=build/mineral-qa
// '-PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/MineralLiberationFlotationChecks.java' --no-configuration-cache
@Mod(
    modid = "mineralflotationqa",
    name = "Mineral Liberation Flotation Complex QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class MineralLiberationFlotationChecks {

    private static final int Y = 128;
    private final List<ChunkCoordinates> ports = new ArrayList<>();
    private int originX;
    private int chunkRow = -2;
    private int ticks;
    private BaseMetaTileEntity controller, power, bus;
    private MTEHatchInput tank;
    private SuperMTEHatchCraftingInputME patternHatch;
    private MineralLiberationFlotationComplex machine;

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
            if (chunkRow == -2) {
                while (!world.isAirBlock(originX, Y, 0)) originX += 96;
            }
            if (chunkRow <= 5) {
                for (int x = -3; x <= 3; x++) world.getChunkFromChunkCoords((originX >> 4) + x, chunkRow);
                chunkRow++;
                return;
            }
            if (controller == null) {
                construct(world);
                return;
            }
            if (!patternHatch.isActive() && ++ticks < 200) return;
            require(patternHatch.isActive(), "ME grid did not become active");
            controller.enableWorking();
            verifyProcessing();
            verifyCapacity(world);
            Files.writeString(
                result,
                "PASS\nUHV assembly line, 65 x 37 x 85, 61991 blocks, 184 ports, missing casing and repair\n"
                    + mineralLiberationFlotationRecipes.getAllRecipes()
                        .size()
                    + " combined recipes covering all native flotation outputs and displayed ore variants, "
                    + mineralLiberationFlotationRecipes.getAllRecipes()
                        .stream()
                        .filter(r -> !r.mHidden)
                        .count()
                    + " visible recipes\n"
                    + "Concurrent ME sphalerite, chalcopyrite and netherrack, NBT round trip and exact froth delivery\n"
                    + "ZPM perfect overclocks, missing reagent rejection, 32 x 2048 at one tick, surplus preserved\n");
        } catch (Throwable failure) {
            Files.writeString(result, "FAIL " + failure + "\n");
            failure.printStackTrace();
        }
        FMLCommonHandler.instance()
            .bus()
            .unregister(this);
        server.initiateShutdown();
    }

    private void construct(World world) throws Exception {
        var item = GTNRItemList.MineralLiberationFlotationComplex.get(1);
        var lines = AssemblyLineUtils.findALRecipeByOutput(item);
        require(lines.size() == 1, "expected one controller recipe");
        require(
            RecipeMaps.assemblerRecipes.getAllRecipes()
                .stream()
                .anyMatch(
                    r -> Arrays.stream(r.mOutputs)
                        .anyMatch(s -> ItemStack.areItemStacksEqual(s, GTNRItemList.PikyoniumCasing.get(2)))),
            "missing Pikyonium casing recipe");
        var line = lines.iterator()
            .next();
        require(
            line.mEUt == TierEU.RECIPE_UHV && Arrays.stream(line.mInputs)
                .anyMatch(s -> ItemStack.areItemStacksEqual(s, GregtechItemList.Controller_IsaMill.get(4)))
                && Arrays.stream(line.mInputs)
                    .anyMatch(s -> ItemStack.areItemStacksEqual(s, ItemList.FlotationCell.get(4))),
            "missing UHV recipe or four of each predecessor");

        var shape = MultiblockStructureLoader.load("mineral_liberation_flotation_complex");
        require(shape.length == 37 && shape[18][7].charAt(32) == '~', "height and controller offset");
        ChunkCoordinates casing = null;
        int blocks = 0;
        for (int row = 0; row < shape.length; row++) {
            require(shape[row].length == 85, "depth");
            for (int z = 0; z < shape[row].length; z++) {
                String slice = shape[row][z];
                require(slice.length() == 65, "width");
                for (int x = 0; x < slice.length(); x++) {
                    char symbol = slice.charAt(x);
                    if (symbol == ' ') continue;
                    blocks++;
                    if (symbol == 'X') ports.add(new ChunkCoordinates(originX + 32 - x, Y + 18 - row, z - 7));
                    if (symbol == 'J' && casing == null)
                        casing = new ChunkCoordinates(originX + 32 - x, Y + 18 - row, z - 7);
                }
            }
        }
        require(blocks == 61_991 && ports.size() == 184 && casing != null, "block and port counts");
        controller = place(world, new ChunkCoordinates(originX, Y, 0), item);
        controller.disableWorking();
        machine = (MineralLiberationFlotationComplex) controller.getMetaTileEntity();
        machine.construct(new ItemStack(Items.stick), false);
        power = place(world, ports.get(0), ItemList.Hatch_Energy_ZPM.get(1));
        place(world, ports.get(1), ItemList.Hatch_Maintenance.get(1));
        place(world, ports.get(2), ItemList.Hatch_Output_IV.get(1));
        var me = place(world, ports.get(3), GTNRItemList.SuperMTEHatchCraftingInputME.get(1));
        me.enableWorking();
        patternHatch = (SuperMTEHatchCraftingInputME) me.getMetaTileEntity();
        form();
        require(machine.mDualInputHatches.contains(patternHatch), "ME-only inputs");
        int x = casing.posX, y = casing.posY, z = casing.posZ;
        var block = world.getBlock(x, y, z);
        int meta = world.getBlockMetadata(x, y, z);
        require(world.setBlockToAir(x, y, z) && !machine.checkStructure(true, controller), "missing casing accepted");
        place(world, casing, ItemList.Hatch_Input_Bus_IV.get(1));
        require(!machine.checkStructure(true, controller), "hatch accepted outside a port");
        world.setBlock(x, y, z, block, meta, 3);
        bus = place(world, ports.get(4), ItemList.Hatch_Input_Bus_IV.get(1));
        tank = (MTEHatchInput) place(world, ports.get(5), ItemList.Hatch_Input_IV.get(1)).getMetaTileEntity();
        for (int i = 6; i < 8; i++) place(world, ports.get(i), ItemList.Hatch_Output_IV.get(1));
        place(world, ports.get(8), ItemList.Hatch_Output_Bus_IV.get(1));
        form();

        var cell = new TileCreativeEnergyCell();
        cell.setWorldObj(world);
        cell.xCoord = originX;
        cell.yCoord = Y;
        cell.zCoord = -2;
        cell.getProxy()
            .onReady();
        patternHatch.getProxy()
            .onReady();
        AEApi.instance()
            .createGridConnection(
                cell.getProxy()
                    .getNode(),
                patternHatch.getProxy()
                    .getNode());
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

    private void verifyProcessing() {
        var recipes = mineralLiberationFlotationRecipes.getAllRecipes();
        int checked = 0;
        for (var recipe : recipes) {
            if (recipe.mHidden || !(recipe instanceof GTRecipe_WithAlt group)
                || !(group.getAltRepresentativeInput(0) instanceof ItemStack[]choices)) continue;
            for (ItemStack choice : choices) {
                var inputs = recipe.mInputs.clone();
                inputs[0] = choice;
                var match = mineralLiberationFlotationRecipes.findRecipeQuery()
                    .items(inputs)
                    .fluids(recipe.mFluidInputs)
                    .find();
                require(
                    match != null && match.mInputs[0].stackSize == choice.stackSize
                        && match.mFluidOutputs[0].isFluidStackIdentical(recipe.mFluidOutputs[0]),
                    "unusable ore or wrong yield: " + choice);
                checked++;
            }
        }
        require(checked > 0, "no alternate ores tested");
        var source = RecipeMaps.flotationCellRecipes.getAllRecipes();
        require(source.size() >= 12, "missing native flotation recipes");
        for (var recipe : source) {
            require(
                recipes.stream()
                    .anyMatch(
                        combined -> combined.mFluidOutputs[0].isFluidStackIdentical(recipe.mFluidOutputs[0])
                            && combined.mFluidInputs[0].isFluidStackIdentical(recipe.mFluidInputs[0])
                            && combined.mEUt >= recipe.mEUt),
                "unmatched native froth " + recipe.mFluidOutputs[0].getLocalizedName());
        }
        require(
            machine.getRecipeMap() == mineralLiberationFlotationRecipes && machine.getTotalRecipeThreads() == 32
                && machine.getMaxParallelRecipes() == 2048
                && machine.getSpeedMultiplier() == 5
                && machine.getEUtMultiplier() == 0.5
                && machine.getOverclockPowerIncrease() == 4
                && machine.getOverclockTimeReduction() == 4,
            "unmodified controller parameters");
        power.setStoredEU(power.getEUCapacity());
        var copper = GTOreDictUnificator.get(OrePrefixes.rawOre, Materials.Chalcopyrite, 64);
        bus.setInventorySlotContents(0, copper);
        tank.setFillableStack(new FluidStack(PineOil, 12_000));
        require(
            !machine.checkProcessing()
                .wasSuccessful() && bus.getStackInSlot(0).stackSize == 64 && tank.mFluid.amount == 12_000,
            "missing xanthate consumed inputs");
        bus.setInventorySlotContents(1, GregtechItemList.SodiumEthylXanthate.get(32));
        tank.mFluid.amount--;
        require(
            !machine.checkProcessing()
                .wasSuccessful() && bus.getStackInSlot(0).stackSize == 64
                && bus.getStackInSlot(1).stackSize == 32
                && tank.mFluid.amount == 11_999,
            "short pine oil consumed inputs");
        tank.mFluid.amount++;
        launch(ChalcopyriteFlotationFroth, 1_000, 240);

        bus.setInventorySlotContents(0, new ItemStack(Blocks.netherrack));
        bus.getStackInSlot(0).stackSize = 2_048;
        tank.setFillableStack(Materials.NefariousOil.getFluid(8_000));
        launch(NetherrackFlotationFroth, 8_000, 600);
        require(
            bus.getStackInSlot(0) == null && bus.getStackInSlot(1) == null && tank.getFluidAmount() == 0,
            "inexact solid or fluid debit");
        pushSphalerite();
        require(
            machine.getRecipeThreadTasks()
                .size() == 3,
            "three overlapping recipes");

        var saved = new NBTTagCompound();
        machine.saveNBTData(saved);
        machine.loadNBTData(saved);
        form();
        require(
            machine.getRecipeThreadTasks()
                .size() == 3,
            "lost queued jobs after NBT reload");
        // Advance to each completion with the machine's own delivery tick.
        controller.updateEntity();
        for (int i = 0; i < 3; i++) machine.advanceRecipeThreads(Integer.MAX_VALUE, controller::updateEntity);
        require(
            machine.getRecipeThreadTasks()
                .isEmpty() && delivered(ChalcopyriteFlotationFroth) == 1_000
                && delivered(SphaleriteFlotationFroth) == 1_000
                && delivered(NetherrackFlotationFroth) == 8_000,
            "inexact concurrent froth delivery");
    }

    private void launch(Fluid product, int amount, int ticks) {
        int slot = machine.getRecipeThreadTasks()
            .size();
        var result = machine.checkProcessing();
        require(result.wasSuccessful(), product.getName() + ": " + result.getDisplayString());
        var task = machine.getRecipeThreadTasks()
            .get(slot);
        // On ZPM, IV gets two perfect overclocks and LuV gets one.
        require(
            task.getEUt() == 61_440 && task.getDuration() == ticks
                && task.getParallels() == 1
                && output(task, product) == amount,
            product.getName() + " " + task.getEUt() + " EU/t for " + task.getDuration() + " ticks");
    }

    private void pushSphalerite() {
        List<IAEStack<?>> ingredients = List.of(
            AEFluidStack.create(new FluidStack(PineOil, 14_000)),
            AEItemStack.create(GregtechItemList.SodiumEthylXanthate.get(32)),
            AEItemStack.create(GTOreDictUnificator.get(OrePrefixes.ore, Materials.Sphalerite, 64)));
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
        out.appendTag(
            AEFluidStack.create(new FluidStack(SphaleriteFlotationFroth, 1_000))
                .toNBTGeneric());
        tag.setTag("in", in);
        tag.setTag("out", out);
        pattern.setTagCompound(tag);
        patternHatch.onPatternChange(0, pattern);
        var slot = patternHatch.inventories()
            .next();
        var table = new MEInventoryCrafting(new ContainerNull(), ingredients.size(), 1);
        for (int i = 0; i < ingredients.size(); i++) table.setInventorySlotContents(i, ingredients.get(i));
        require(patternHatch.pushPattern(slot.getPatternDetails(), table), "ME rejected pattern");
        launch(SphaleriteFlotationFroth, 1_000, 960);
        require(slot.isEmpty(), "ME pattern inputs not fully consumed");
    }

    private long delivered(Fluid product) {
        var target = new FluidStack(product, 1);
        long amount = machine.mOutputHatches.stream()
            .filter(hatch -> target.isFluidEqual(hatch.mFluid))
            .mapToLong(hatch -> hatch.mFluid.amount)
            .sum();
        // The pattern hatch is itself a valid output on the isolated grid.
        var tag = new NBTTagCompound();
        patternHatch.getMEOutput()
            .save(tag);
        var cache = tag.getTagList("patternMEFluidOutput", 10);
        for (int i = 0; i < cache.tagCount(); i++) {
            var entry = cache.getCompoundTagAt(i);
            if (target.isFluidEqual(FluidStack.loadFluidStackFromNBT(entry.getCompoundTag("stack"))))
                amount += entry.getLong("amount");
        }
        return amount;
    }

    private void verifyCapacity(World world) {
        var pos = ports.get(0);
        world.setBlockToAir(pos.posX, pos.posY, pos.posZ);
        place(world, pos, CustomItemList.eM_energyTunnel7_UXV.get(1));
        form();
        ((MTEHatchInputBus) bus.getMetaTileEntity()).disableSort = true;
        for (int i = 0; i < 32; i++) {
            // Inject oversized lots directly. A spare batch must remain after every 1-tick start.
            int batches = 2_049;
            bus.setInventorySlotContents(0, GTOreDictUnificator.get(OrePrefixes.crushed, Materials.Sphalerite, 1));
            bus.getStackInSlot(0).stackSize = batches * 128;
            bus.setInventorySlotContents(1, GregtechItemList.SodiumEthylXanthate.get(1));
            bus.getStackInSlot(1).stackSize = batches * 32;
            tank.setFillableStack(new FluidStack(PineOil, batches * 14_000));
            var result = machine.checkProcessing();
            require(result.wasSuccessful(), "slot " + i + " " + result.getDisplayString());
            var task = machine.getRecipeThreadTasks()
                .get(i);
            require(
                task.getDuration() == 1 && task.getParallels() == 2_048
                    && output(task, SphaleriteFlotationFroth) == 2_048_000
                    && spareBatch(),
                "slot " + i + " ran x" + task.getParallels() + " for " + task.getDuration() + " ticks");
        }
        require(
            machine.getRecipeThreadTasks()
                .size() == 32
                && !machine.checkProcessing()
                    .wasSuccessful()
                && spareBatch(),
            "33rd start consumed inputs");
    }

    private boolean spareBatch() {
        return bus.getStackInSlot(0).stackSize == 128 && bus.getStackInSlot(1).stackSize == 32
            && tank.getFluidAmount() == 14_000;
    }

    private static long output(RecipeThreadTask task, Fluid product) {
        return task.getOutputs()
            .getFluidAmount(new FluidStack(product, 1))
            .longValueExact();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
