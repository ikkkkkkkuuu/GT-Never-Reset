package com.xyp.gtneverreset.qa;

import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;

import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;

import com.xyp.gtneverreset.common.machine.hatch.CrossRecipeMEPatternBuffer;
import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputME.PatternSlot;
import com.xyp.gtneverreset.common.machine.multiMachineBase.GTNRMultiBlockBase;
import com.xyp.gtneverreset.common.machine.multiblock.UniversalJointFactory;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.container.ContainerNull;
import appeng.tile.networking.TileEnergyCell;
import appeng.tile.storage.TileDrive;
import appeng.util.Platform;
import appeng.util.inv.MEInventoryCrafting;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchEnergy;
import gregtech.api.metatileentity.implementations.MTEHatchOutputBus;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;

@Mod(
    modid = "patternsupplythreadqa",
    name = "Pattern supply thread QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class PatternSupplyThreadChecks {

    private final Item input = new Item().setHasSubtypes(true);
    private final Item product = new Item();
    private CrossRecipeMEPatternBuffer hatch;
    private int ticks;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        GameRegistry.registerItem(input, "supply_input");
        GameRegistry.registerItem(product, "supply_product");
    }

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
        World world = server.worldServerForDimension(0);
        Path result = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            if (hatch == null) connectGrid(world);
            if (!hatch.isActive() && ++ticks < 200) return;
            check(hatch.isActive(), "ME grid did not become active");
            verifyOreInput(world);
            verifySharedSupply(world);
            Files.writeString(result, "PASS\nOre filtering, shared stock, low ME power, lock rollback and retry\n");
        } catch (Throwable failure) {
            Files.writeString(result, "FAIL " + failure + "\n");
            failure.printStackTrace();
        }
        FMLCommonHandler.instance()
            .bus()
            .unregister(this);
        server.initiateShutdown();
    }

    private void connectGrid(World world) throws Exception {
        hatch = (CrossRecipeMEPatternBuffer) tile(world, GTNRMachineID.CrossRecipeMEPatternBuffer.id)
            .getMetaTileEntity();
        hatch.getBaseMetaTileEntity()
            .enableWorking();
        var power = new TileEnergyCell();
        power.setWorldObj(world);
        power.xCoord = 1;
        var drive = new TileDrive();
        drive.setWorldObj(world);
        drive.xCoord = 2;
        var ae = AEApi.instance();
        drive.setInventorySlotContents(
            0,
            ae.definitions()
                .items()
                .cell1k()
                .maybeStack(1)
                .get());
        power.getProxy()
            .onReady();
        drive.getProxy()
            .onReady();
        hatch.getProxy()
            .onReady();
        ae.createGridConnection(
            hatch.getProxy()
                .getNode(),
            power.getProxy()
                .getNode());
        ae.createGridConnection(
            drive.getProxy()
                .getNode(),
            power.getProxy()
                .getNode());
        power.injectAEPower(10_000, Actionable.MODULATE);
    }

    private void verifyOreInput(World world) throws Exception {
        var machine = machine(world, GTNRMachineID.LargeOreProcessor);
        var slot = deliver(GTNRRecipeMaps.ORE_PROCESSING_RECIPES, new ItemStack(input, 1, 1));
        var apples = new ItemStack(Items.apple, 3);
        supply(apples);
        check(startRecipe(machine) && slot.isEmpty(), "ore processor skipped its delivered ore");
        var outputs = machine.getRecipeThreadTasks()
            .get(0)
            .getOutputs();
        check(
            outputs.getItemAmount(new ItemStack(product))
                .equals(BigInteger.ONE) && !outputs.hasItemOutput(apples)
                && stock(apples) == 3,
            "shared apples were processed or ejected");
    }

    private void verifySharedSupply(World world) throws Exception {
        var machine = machine(world, GTNRMachineID.UniversalJointFactory);
        var map = RecipeMaps.compressorRecipes;
        machine.setMachineMode(UniversalJointFactory.RECIPE_MAPS.indexOf(map));
        var a = new ItemStack(input, 1, 2);
        var slot = deliver(map, a);
        supply(new ItemStack(input, 15, 2));
        check(startRecipe(machine) && slot.isEmpty(), "factory skipped its delivered input");
        var original = machine.getRecipeThreadTasks();
        check(
            original.size() == 1 && original.get(0)
                .getParallels() == 1 && stock(a) == 15,
            "one delivered item incorrectly used the 15 identical shared items");

        var b = new ItemStack(input, 1, 3);
        var c = new ItemStack(input, 64, 4);
        slot = deliver(map, b.copy(), c.copy());
        supply(c);
        machine.setRecipeLocking(true);
        var energy = hatch.getProxy()
            .getEnergy();
        double stored = energy.extractAEPower(1_000_000, Actionable.SIMULATE, PowerMultiplier.CONFIG);
        energy.extractAEPower(stored - 8, Actionable.MODULATE, PowerMultiplier.CONFIG);
        var available = Platform.poweredExtraction(
            energy,
            hatch.getProxy()
                .getStorage()
                .getItemInventory(),
            AEItemStack.create(c),
            hatch.getMEOutputActionSource(),
            Actionable.SIMULATE);
        check(available != null && available.getStackSize() == 8 && stock(c) == 64, "expected 8 powered of 64 stored");
        check(!startRecipe(machine), "started with insufficient ME power");
        var local = slot.getStoredItems();
        check(
            local.size() == 1 && local.get(0)
                .getStackSize() == 1
                && local.get(0)
                    .getItemStack()
                    .isItemEqual(b)
                && stock(c) == 64,
            "failed launch consumed local B or shared C");
        check(
            machine.getRecipeThreadTasks()
                .equals(original)
                && machine.getBaseMetaTileEntity()
                    .isAllowedToWork()
                && machine.getSingleRecipeCheck() == null,
            "failed launch stopped existing work or retained the recipe lock");
        energy.injectPower(1_000, Actionable.MODULATE);
        check(startRecipe(machine) && slot.isEmpty() && stock(c) == 0, "retry failed to consume B and 64 C");
        var tasks = machine.getRecipeThreadTasks();
        check(
            tasks.size() == 2 && tasks.get(0) == original.get(0)
                && tasks.get(1)
                    .getParallels() == 1
                && machine.getSingleRecipeCheck() != null,
            "retry failed to add exactly one locked task");
    }

    private PatternSlot<?> deliver(RecipeMap<?> map, ItemStack... inputs) {
        // Only the first ingredient is encoded and delivered. The remaining inputs must come from the grid.
        var delivered = inputs[0].copy();
        var output = new ItemStack(product);
        GTValues.RA.stdBuilder()
            .itemInputs(inputs)
            .itemOutputs(output.copy())
            .duration(400)
            .eut(2)
            .addTo(map);

        var pattern = AEApi.instance()
            .definitions()
            .items()
            .encodedUltimatePattern()
            .maybeStack(1)
            .get();
        NBTTagCompound data = new NBTTagCompound();
        NBTTagList in = new NBTTagList(), out = new NBTTagList();
        in.appendTag(
            AEItemStack.create(delivered)
                .toNBTGeneric());
        out.appendTag(
            AEItemStack.create(output)
                .toNBTGeneric());
        data.setTag("in", in);
        data.setTag("out", out);
        pattern.setTagCompound(data);
        PatternRecipeMap.write(pattern, map.unlocalizedName);
        hatch.onPatternChange(0, pattern);
        var slot = hatch.inventories()
            .next();
        var delivery = new MEInventoryCrafting(new ContainerNull(), 1, 1);
        delivery.setInventorySlotContents(0, AEItemStack.create(delivered));
        check(slot.insertItemsAndFluids(delivery), "pattern delivery rejected");
        return slot;
    }

    private void supply(ItemStack stack) throws Exception {
        var items = hatch.getProxy()
            .getStorage()
            .getItemInventory();
        check(
            items.injectItems(AEItemStack.create(stack), Actionable.MODULATE, hatch.getMEOutputActionSource()) == null,
            "storage rejected shared supply");
        hatch.getSharedSupplies()
            .setTarget(0, AEItemStack.create(stack));
    }

    private long stock(ItemStack stack) throws Exception {
        var items = hatch.getProxy()
            .getStorage()
            .getItemInventory();
        var found = items.extractItems(
            AEItemStack.create(stack)
                .setStackSize(64),
            Actionable.SIMULATE,
            hatch.getMEOutputActionSource());
        return found == null ? 0 : found.getStackSize();
    }

    private GTNRMultiBlockBase<?> machine(World world, GTNRMachineID id) {
        var machine = (GTNRMultiBlockBase<?>) tile(world, id.id).getMetaTileEntity();
        machine.mMachine = true;
        machine.fixAllIssues();
        machine.getBaseMetaTileEntity()
            .enableWorking();
        machine.setBatchMode(false);
        var energy = tile(
            world,
            ItemList.Hatch_Energy_MV.get(1)
                .getItemDamage());
        energy.setStoredEU(1_000_000);
        machine.mEnergyHatches.add((MTEHatchEnergy) energy.getMetaTileEntity());
        machine.mOutputBusses.add(
            (MTEHatchOutputBus) tile(
                world,
                ItemList.Hatch_Output_Bus_HV.get(1)
                    .getItemDamage()).getMetaTileEntity());
        machine.mDualInputHatches.add(hatch);
        return machine;
    }

    private static boolean startRecipe(GTNRMultiBlockBase<?> machine) throws Exception {
        // Exercise GT's complete input transaction, including settlement after checkProcessing.
        var checkRecipe = MTEMultiBlockBase.class.getDeclaredMethod("checkRecipe");
        checkRecipe.setAccessible(true);
        return (boolean) checkRecipe.invoke(machine);
    }

    private static BaseMetaTileEntity tile(World world, int id) {
        var tile = new BaseMetaTileEntity();
        tile.setWorldObj(world);
        tile.setInitialValuesAsNBT(null, (short) id);
        return tile;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
