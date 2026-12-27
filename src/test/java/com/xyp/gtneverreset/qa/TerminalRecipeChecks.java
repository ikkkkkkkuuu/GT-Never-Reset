package com.xyp.gtneverreset.qa;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;

import com.xyp.gtneverreset.client.gui.QuickEncodingTerminalGui;
import com.xyp.gtneverreset.common.gui.container.QuickEncodingTerminalContainer;
import com.xyp.gtneverreset.common.machine.hatch.CrossRecipeMEPatternBuffer;
import com.xyp.gtneverreset.common.machine.multiMachineBase.CrossRecipeProcessingLogic;
import com.xyp.gtneverreset.common.machine.multiblock.UniversalJointFactory;
import com.xyp.gtneverreset.common.me.CircuitPatternCodec;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.me.PatternRecipeOutputs;
import com.xyp.gtneverreset.common.me.routing.RoutingItems;
import com.xyp.gtneverreset.common.me.routing.recipe.PatternContents;
import com.xyp.gtneverreset.common.packet.RecipeIngredientReplacement;
import com.xyp.gtneverreset.common.packet.RecipeTransferPayload;
import com.xyp.gtneverreset.common.terminal.DualTerminalGuiObject;
import com.xyp.gtneverreset.compat.nei.QuickTerminalRecipeTransferHandler;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;

import appeng.api.AEApi;
import appeng.api.features.IWirelessTermHandler;
import appeng.api.implementations.tiles.IWirelessAccessPoint;
import appeng.api.storage.StorageName;
import appeng.api.storage.data.IAEStack;
import appeng.client.gui.implementations.GuiInterfaceTerminal;
import appeng.client.gui.implementations.GuiPatternTerm;
import appeng.client.gui.slots.VirtualMESlot;
import appeng.container.implementations.ContainerInterfaceTerminal;
import appeng.core.sync.packets.PacketInterfaceTerminalUpdate;
import appeng.helpers.WirelessTerminalGuiObject;
import appeng.tile.networking.TileCreativeEnergyCell;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTModHandler;
import gregtech.api.util.GTRecipe;
import gregtech.nei.GTNEIDefaultHandler;

@Mod(
    modid = "terminalrecipeqa",
    name = "Terminal Recipe Regression QA",
    version = "1",
    dependencies = "after:gtneverreset")
public final class TerminalRecipeChecks {

    private static CrossRecipeMEPatternBuffer provider;
    private boolean launched, checked, finished;
    private int ticks, frames, networkTicks;
    private volatile PacketInterfaceTerminalUpdate preview;
    private volatile Throwable failure;
    private volatile int transportStage;
    private int transportTicks;
    private ItemStack manualInput;
    private int manualStep;
    private int gravelStep;
    private int gravelPreviewTicks;
    private boolean chanceTooltipPending;
    private volatile boolean gravelProcessingPending;
    private DualTerminalGuiObject transportTerminal;
    private QuickEncodingTerminalContainer transportContainer;
    private QuickEncodingTerminalGui transportGui;
    private RecipeTransferPayload transportRecipe;
    private IAEStack<?> transportWater, transportLubricant;
    private GTRecipe transportCuttingRecipe;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void server(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || checked || !GregTechAPI.sFullLoadFinished) return;
        var players = MinecraftServer.getServer()
            .getConfigurationManager().playerEntityList;
        if (players.isEmpty()) return;
        try {
            EntityPlayerMP player = (EntityPlayerMP) players.get(0);
            if (provider == null) {
                provider = createProvider(player);
                return;
            }
            if (!provider.getProxy()
                .isActive()) {
                if (++networkTicks > 200) throw new AssertionError("ME network did not become active");
                return;
            }
            if (transportStage == 0) {
                verifyEncoding(player);
                verifyHiddenCircuit(player);
                verifyChanceAmounts();
                verifyCuttingEncoding(player, ItemList.Circuit_Silicon_Ingot.get(1));
                verifyCuttingEncoding(player, ItemList.Circuit_Wafer_NOR.get(1));
                preview = verifyInterfaceDiscovery(player);
                prepareTransportCheck(player);
            } else if (transportStage == 2) {
                player.openContainer = transportContainer;
                transportContainer.addCraftingToCrafters(player);
                transportContainer.detectAndSendChanges();
                transportStage = 3;
            } else if (transportStage == 3 && gravelProcessingPending && encoded(transportTerminal) != null) {
                verifyGravelProcessing(encoded(transportTerminal));
                gravelProcessingPending = false;
            } else if (transportStage == 4 && transportTerminal.getRecipeMapName() != null) {
                require(
                    RecipeMaps.cutterRecipes.unlocalizedName.equals(transportTerminal.getRecipeMapName()),
                    "real C2S NEI transfer establishes cutter recipe map");
                transportStage = 5;
            } else if (transportStage == 6 && encoded(transportTerminal) != null) {
                require(
                    RecipeMaps.cutterRecipes.unlocalizedName.equals(PatternRecipeMap.name(encoded(transportTerminal))),
                    "real C2S coolant cycle and byproduct removal preserve encoded recipe map");
                provider.onPatternChange(0, encoded(transportTerminal).copy());
                var factory = new UniversalJointFactory("qa.cutter.transport");
                factory.setMachineMode(18);
                var logic = new CrossRecipeProcessingLogic(factory);
                logic.setMachine(factory)
                    .setRecipeMapSupplier(factory::getRecipeMap)
                    .setAvailableVoltage(512)
                    .setAvailableAmperage(1)
                    .setMaxParallel(1)
                    .setVoidProtection(false, false);
                require(
                    logic.tryCachePossibleRecipesFromPattern(
                        provider.inventories()
                            .next()),
                    "network-encoded pattern enters cross-recipe assembly");
                ItemStack material = transportCuttingRecipe.mInputs[0].copy();
                FluidStack coolant = transportCuttingRecipe.mFluidInputs[0].copy();
                logic.setInputItems(material)
                    .setInputFluids(coolant);
                require(
                    logic.process()
                        .wasSuccessful() && material.stackSize == 0
                        && coolant.amount == 0,
                    "network-encoded NOR pattern cuts and consumes exact inputs in extractor mode");
                require(
                    logic.getOutputItems()[0].isItemEqual(transportCuttingRecipe.mOutputs[0])
                        && logic.getOutputItems()[0].stackSize == transportCuttingRecipe.mOutputs[0].stackSize,
                    "network-encoded NOR pattern produces expected chips");
                checked = true;
                transportStage = 7;
            }
        } catch (Throwable error) {
            checked = true;
            failure = error;
        }
    }

    private static DualTerminalGuiObject terminal(EntityPlayer player) throws Exception {
        ItemStack stack = GTNRItemList.WirelessDualInterfaceTerminal.get(1);
        stack.setTagCompound(new NBTTagCompound());
        player.inventory.setInventorySlotContents(0, stack);
        var terminal = new DualTerminalGuiObject(
            (IWirelessTermHandler) stack.getItem(),
            stack,
            player,
            player.worldObj,
            0);
        terminal.setInventorySize(256, 256);
        terminal.readInventory();
        terminal.setCraftingRecipe(false);
        if (!player.worldObj.isRemote) {
            // Supply the real ME node without requiring wireless security pairing in this isolated fixture.
            var accessPoint = Proxy.newProxyInstance(
                IWirelessAccessPoint.class.getClassLoader(),
                new Class<?>[] { IWirelessAccessPoint.class },
                (proxy, method, args) -> provider.getProxy()
                    .getNode());
            field(WirelessTerminalGuiObject.class, "myWap").set(terminal, accessPoint);
        }
        terminal.getInventoryByName("pattern")
            .setInventorySlotContents(
                0,
                AEApi.instance()
                    .definitions()
                    .materials()
                    .blankPattern()
                    .maybeStack(64)
                    .get());
        return terminal;
    }

    private void prepareTransportCheck(EntityPlayerMP player) throws Exception {
        transportTerminal = terminal(player);
        var grid = provider.getProxy()
            .getNode()
            .getGrid();
        field(WirelessTerminalGuiObject.class, "targetGrid").set(transportTerminal, grid);
        field(WirelessTerminalGuiObject.class, "infinityRange").setBoolean(transportTerminal, true);
        var accessPoint = Proxy.newProxyInstance(
            IWirelessAccessPoint.class.getClassLoader(),
            new Class<?>[] { IWirelessAccessPoint.class },
            (proxy, method, args) -> method.getName()
                .equals("getGrid") ? grid
                    : provider.getProxy()
                        .getNode());
        field(WirelessTerminalGuiObject.class, "myWap").set(transportTerminal, accessPoint);
        transportContainer = new QuickEncodingTerminalContainer(player.inventory, transportTerminal);
        transportContainer.windowId = 71;
        transportContainer.setPowerSource(
            provider.getProxy()
                .getEnergy());
        ItemStack wafer = ItemList.Circuit_Wafer_NOR.get(1);
        transportCuttingRecipe = RecipeMaps.cutterRecipes.findRecipeQuery()
            .items(wafer)
            .fluids(Materials.Lubricant.getFluid(1000))
            .find();
        GTRecipe waterRecipe = RecipeMaps.cutterRecipes.findRecipeQuery()
            .items(wafer)
            .fluids(Materials.Water.getFluid(10000))
            .find();
        require(transportCuttingRecipe != null && waterRecipe != null, "native NOR coolant variants exist");
        transportWater = AEFluidStack.create(waterRecipe.mFluidInputs[0]);
        transportLubricant = AEFluidStack.create(transportCuttingRecipe.mFluidInputs[0]);
        transportRecipe = new RecipeTransferPayload(
            false,
            false,
            4,
            false,
            new IAEStack<?>[] { AEItemStack.create(wafer), transportWater },
            java.util.Arrays.stream(waterRecipe.mOutputs)
                .map(AEItemStack::create)
                .toArray(IAEStack<?>[]::new),
            null,
            PatternRecipeMap.nameForImport(RecipeMaps.cutterFakeRecipes));
        transportStage = 1;
    }

    private boolean checkClientTransport(Minecraft mc) throws Exception {
        if (transportStage == 0) return true;
        if (transportStage == 8) return false;
        if (transportStage == 1) {
            transportGui = new QuickEncodingTerminalGui(mc.thePlayer.inventory, terminal(mc.thePlayer));
            mc.displayGuiScreen(transportGui);
            transportGui.inventorySlots.windowId = 71;
            mc.thePlayer.openContainer = transportGui.inventorySlots;
            transportStage = 2;
        } else if (transportStage == 3 && ++transportTicks >= 10) {
            if (manualStep == 0 && manualInput == null && !verifyGravelRecipes(mc)) return true;
            if (!verifyManualInput(mc)) return true;
            transportGui.transferRecipe(transportRecipe, null);
            require(outputChance(0) == null, "ordinary transfer clears the previous chance overlay");
            transportStage = 4;
        } else if (transportStage == 5) {
            var container = (QuickEncodingTerminalContainer) transportGui.inventorySlots;
            if (container.inputsSync.get()
                .getAEStackInSlot(1) == null) return true;
            // Same public entry point as Shift + mouse wheel, using the real AE2 C2S transport and sync flush.
            transportGui.replaceRecipeIngredient(transportWater, transportLubricant);
            for (int i = 1; i < DualTerminalGuiObject.PATTERN_SLOT_COUNT; i++) {
                container.updateVirtualSlot(StorageName.CRAFTING_OUTPUT, i, null);
            }
            container.quickEncodeAction.send();
            transportStage = 6;
        } else if (transportStage == 7) {
            var terminal = (DualTerminalGuiObject) ((QuickEncodingTerminalContainer) transportGui.inventorySlots)
                .getTarget();
            ItemStack received = encoded(terminal);
            if (received == null) return true;
            require(
                RecipeMaps.cutterRecipes.unlocalizedName.equals(PatternRecipeMap.name(received)),
                "client receives encoded cutter recipe map over S2C");
            require(
                received.getTooltip(mc.thePlayer, false)
                    .stream()
                    .anyMatch(line -> ((String) line).contains("配方池")),
                "client encoded-pattern tooltip displays recipe map");
            ScreenShotHelper.saveScreenshot(
                new File("."),
                "terminal-cutter-network-encoding.png",
                mc.displayWidth,
                mc.displayHeight,
                mc.getFramebuffer());
            transportStage = 8;
            mc.displayGuiScreen(null);
            return false;
        }
        return true;
    }

    private boolean verifyManualInput(Minecraft mc) throws Exception {
        var container = (QuickEncodingTerminalContainer) transportGui.inventorySlots;
        var encoded = container.getEncodedPatternOutput();
        if (manualStep == 2) return encoded == null;
        var map = RecipeMaps.assemblerRecipes;
        boolean pollen = manualStep == 0;
        String name = pollen ? "pollen" : "fence";
        int amount = pollen ? 1 : 2;
        if (manualInput == null) {
            if (encoded != null) return false;
            ItemStack output = pollen ? GTModHandler.getModItem("Forestry", "alveary", 1, 7)
                : GTModHandler.getModItem("Forestry", "apiculture", 1, 0);
            var handler = new GTNEIDefaultHandler(map.getDefaultRecipeCategory());
            handler.loadCraftingRecipes(output);
            require(handler.numRecipes() > 0, "live Forestry assembler recipe for " + name);
            QuickTerminalRecipeTransferHandler.INSTANCE.overlayRecipe(transportGui, handler, 0, false);
            for (var input : handler.getIngredientStacks(0)) {
                if (input.item == null || input.item.stackSize != amount || input.items.length < 2) continue;
                if (pollen ? input.item.getItem() != GTModHandler.getModItem("Forestry", "pollenFertile", 1, 0)
                    .getItem()
                    : java.util.Arrays.stream(OreDictionary.getOreIDs(input.item))
                        .noneMatch(id -> id == OreDictionary.getOreID("fenceWood")))
                    continue;
                for (var slot : transportGui.getCraftingSlots()) {
                    var current = slot.getAEStack();
                    if (current == null || current.getStackSize() != amount) continue;
                    ItemStack original = current.getItemStackForNEI();
                    if (java.util.Arrays.stream(input.items)
                        .noneMatch(s -> RoutingItems.sameItem(s, original))) continue;
                    for (ItemStack alternative : input.items) {
                        if (alternative == null || RoutingItems.sameItem(alternative, original)) continue;
                        manualInput = alternative.copy();
                        manualInput.stackSize = pollen ? 8 : 1;
                        var click = QuickEncodingTerminalGui.class.getDeclaredMethod(
                            pollen ? "handleVirtualSlotClick" : "handleDragVirtualSlot",
                            VirtualMESlot.class,
                            int.class);
                        click.setAccessible(true);
                        mc.thePlayer.inventory.setItemStack(manualInput);
                        try {
                            click.invoke(transportGui, slot, 0);
                            var edited = slot.getAEStack();
                            require(
                                edited.getStackSize() == amount
                                    && RoutingItems.sameItem(manualInput, edited.getItemStackForNEI())
                                    && manualInput.stackSize == (pollen ? 8 : 1),
                                "manual placement preserves slot and cursor quantities for " + name);
                        } finally {
                            mc.thePlayer.inventory.setItemStack(null);
                        }
                        container.quickEncodeAction.send();
                        return false;
                    }
                }
            }
            throw new AssertionError("missing Forestry alternatives for " + name);
        }
        if (encoded == null) return false;
        var contents = PatternContents.of(encoded, mc.theWorld);
        require(contents.explicitMap() == map, "manual " + name + " preserves the assembler map");
        require(
            java.util.Arrays.stream(
                CircuitPatternCodec.decode(encoded, mc.theWorld)
                    .getCondensedAEInputs())
                .anyMatch(
                    s -> s.getStackSize() == amount && RoutingItems.sameItem(manualInput, s.getItemStackForNEI())),
            "server encodes the selected " + name + " variant at the recipe quantity");
        require(
            contents.withVirtualSetup()
                .recipeIn(map, List.of()) != null,
            "manual " + name + " matches assembler route");
        ScreenShotHelper.saveScreenshot(
            new File("."),
            "terminal-manual-" + name + ".png",
            mc.displayWidth,
            mc.displayHeight,
            mc.getFramebuffer());
        manualStep++;
        manualInput = null;
        container.requestRecipeTransfer(new RecipeTransferPayload(false, false, 4, false, null, null));
        container.requestTakeEncodedPattern(true);
        return false;
    }

    private static RecipeTransferPayload recipe(String map, boolean encode) {
        return new RecipeTransferPayload(
            false,
            encode,
            4,
            false,
            new IAEStack<?>[] { AEItemStack.create(new ItemStack(Items.iron_ingot)) },
            new IAEStack<?>[] { AEItemStack.create(new ItemStack(Items.stick)),
                AEItemStack.create(new ItemStack(Items.redstone)),
                AEFluidStack.create(new FluidStack(FluidRegistry.WATER, 100)) },
            null,
            map);
    }

    private static void transfer(QuickEncodingTerminalContainer container, RecipeTransferPayload recipe)
        throws Exception {
        Method method = QuickEncodingTerminalContainer.class
            .getDeclaredMethod("applyRecipeTransfer", RecipeTransferPayload.class);
        method.setAccessible(true);
        method.invoke(container, recipe);
    }

    private static ItemStack encoded(DualTerminalGuiObject terminal) {
        return terminal.getInventoryByName("pattern")
            .getStackInSlot(1);
    }

    private static void encode(DualTerminalGuiObject terminal, EntityPlayer player, String map, String check) {
        require(terminal.encode(null, null, null, "QA", player.worldObj), check + " encodes");
        require(java.util.Objects.equals(map, PatternRecipeMap.name(encoded(terminal))), check + " recipe type");
    }

    private static void verifyEncoding(EntityPlayerMP player) throws Exception {
        var terminal = terminal(player);
        var container = new QuickEncodingTerminalContainer(player.inventory, terminal);
        String lathe = RecipeMaps.latheRecipes.unlocalizedName;
        transfer(container, recipe(lathe, true));
        require(lathe.equals(PatternRecipeMap.name(encoded(terminal))), "NEI automatic encoding writes recipe type");

        var outputs = terminal.getAEInventoryByName(StorageName.CRAFTING_OUTPUT);
        outputs.putAEStackInSlot(1, null);
        encode(terminal, player, lathe, "remove item byproduct and overwrite");
        terminal.getInventoryByName("pattern")
            .setInventorySlotContents(1, null);
        require(lathe.equals(terminal.getRecipeMapName()), "taking encoded pattern preserves draft");
        for (int slot = 0; slot < outputs.getSizeInventory(); slot++) {
            IAEStack<?> output = outputs.getAEStackInSlot(slot);
            if (output != null && output.isFluid()) outputs.putAEStackInSlot(slot, null);
        }
        encode(terminal, player, lathe, "remove fluid byproduct and encode again");
        require(
            CircuitPatternCodec.decode(encoded(terminal), player.worldObj)
                .getCondensedAEOutputs().length == 1,
            "removed byproducts stay absent from encoded pattern");
        ItemStack reducedPattern = encoded(terminal).copy();

        terminal.getInventoryByName("pattern")
            .setInventorySlotContents(1, null);
        outputs.putAEStackInSlot(0, AEItemStack.create(new ItemStack(Items.stick, 4)));
        terminal.getAEInventoryByName(StorageName.CRAFTING_INPUT)
            .putAEStackInSlot(0, AEItemStack.create(new ItemStack(Items.iron_ingot, 4)));
        terminal.writeInventory();
        terminal.readInventory();
        container = new QuickEncodingTerminalContainer(player.inventory, terminal);
        outputs = terminal.getAEInventoryByName(StorageName.CRAFTING_OUTPUT);
        encode(terminal, player, lathe, "quantity edits and terminal reload");

        outputs.putAEStackInSlot(1, AEItemStack.create(new ItemStack(Items.diamond)));
        encode(terminal, player, null, "unrelated output rejects stale recipe type");
        outputs.putAEStackInSlot(1, null);
        terminal.getAEInventoryByName(StorageName.CRAFTING_INPUT)
            .putAEStackInSlot(0, AEItemStack.create(new ItemStack(Items.gold_ingot)));
        encode(terminal, player, null, "changed input rejects stale recipe type");

        transfer(container, recipe(lathe, false));
        outputs.putAEStackInSlot(1, AEItemStack.create(new ItemStack(Items.stick)));
        require(terminal.getRecipeMapName() == null, "extra duplicate output is not a removed byproduct");
        transfer(container, recipe(lathe, false));
        outputs.putAEStackInSlot(0, null);
        outputs.putAEStackInSlot(1, null);
        outputs.putAEStackInSlot(2, null);
        require(terminal.getRecipeMapName() == null, "empty output has no recipe type");

        transfer(container, recipe(lathe, false));
        container.clear();
        terminal.getAEInventoryByName(StorageName.CRAFTING_INPUT)
            .putAEStackInSlot(0, AEItemStack.create(new ItemStack(Items.iron_ingot)));
        outputs.putAEStackInSlot(0, AEItemStack.create(new ItemStack(Items.stick)));
        require(terminal.getRecipeMapName() == null, "clear removes metadata even after rebuilding the same recipe");

        transfer(container, recipe(RecipeMaps.assemblerRecipes.unlocalizedName, true));
        require(
            RecipeMaps.assemblerRecipes.unlocalizedName.equals(PatternRecipeMap.name(encoded(terminal))),
            "next NEI transfer replaces recipe type");
        transfer(container, recipe(null, true));
        require(PatternRecipeMap.name(encoded(terminal)) == null, "untyped transfer clears recipe type");

        terminal.getInventoryByName("pattern")
            .setInventorySlotContents(1, reducedPattern.copy());
        encode(terminal, player, lathe, "reopening annotated pattern restores recipe type");
        ItemStack untyped = reducedPattern.copy();
        PatternRecipeMap.write(untyped, null);
        terminal.getInventoryByName("pattern")
            .setInventorySlotContents(1, untyped);
        encode(terminal, player, null, "reopening untyped pattern clears recipe type");
        container.onContainerClosed(player);
    }

    private static void verifyHiddenCircuit(EntityPlayerMP player) throws Exception {
        var terminal = terminal(player);
        terminal.setKeepNonConsumables(false);
        var container = new QuickEncodingTerminalContainer(player.inventory, terminal);
        var assembler = RecipeMaps.assemblerRecipes.unlocalizedName;
        var inputs = new IAEStack<?>[] { AEItemStack.create(new ItemStack(Blocks.log, 8, 0)),
            AEFluidStack.create(Materials.SeedOil.getFluid(250)) };
        var outputs = new IAEStack<?>[] { AEItemStack.create(ItemList.FR_Casing_Impregnated.get(1L)) };
        transfer(container, new RecipeTransferPayload(false, false, 4, false, inputs, outputs, null, assembler));
        var replacement = AEItemStack.create(new ItemStack(Blocks.log, 8, 1));
        container.updateVirtualSlot(StorageName.CRAFTING_INPUT, 0, replacement);
        encode(terminal, player, assembler, "manual log edit with circuit 8 omitted");
        require(
            CircuitPatternCodec.decode(encoded(terminal), player.worldObj)
                .getCondensedAEInputs().length == 2,
            "lookup-only circuit stays out of the encoded pattern");
        container.updateVirtualSlot(StorageName.CRAFTING_INPUT, 0, AEItemStack.create(new ItemStack(Items.stick, 8)));
        require(terminal.getRecipeMapName() == null, "unrelated material cannot borrow an omitted circuit");
        container.onContainerClosed(player);
    }

    private static void verifyChanceAmounts() {
        var recipe = RecipeMaps.sifterRecipes.findRecipeQuery()
            .items(new ItemStack(Blocks.gravel))
            .find()
            .copy();
        recipe.mOutputs = new ItemStack[] { new ItemStack(Items.flint), new ItemStack(Items.flint, 3) };
        recipe.mFluidOutputs = new FluidStack[] { Materials.Water.getFluid(100), Materials.Water.getFluid(50) };
        recipe.setOutputChances(10000, 5000);
        recipe.setFluidOutputChances(10000, 5000);
        var pattern = new PatternRecipeOutputs();
        pattern.add(new ItemStack(Items.flint), 2);
        pattern.add(Materials.Water.getFluid(100), 200);
        require(pattern.matches(recipe, k -> k == 2), "two batches can omit both matching chance slots");
        require(!pattern.matches(recipe, k -> k == 1), "chance deletion cannot change the input multiplier");
        pattern.add(Materials.Water.getFluid(100), 150);
        require(!pattern.matches(recipe, k -> true), "item and fluid batches must agree");
        pattern.add(new ItemStack(Items.flint), 4);
        require(pattern.matches(recipe, k -> k == 1), "legacy full-output pattern still fits");
        pattern.add(new ItemStack(Items.flint), 3);
        require(!pattern.matches(recipe, k -> true), "a chance slot cannot be partially retained");
    }

    private String outputChance(int index) throws Exception {
        var slots = (VirtualMESlot[]) field(GuiPatternTerm.class, "outputSlots").get(transportGui);
        var get = QuickEncodingTerminalGui.class.getDeclaredMethod("validateOutputChance", VirtualMESlot.class);
        get.setAccessible(true);
        var chance = get.invoke(transportGui, slots[index]);
        return chance == null ? null : (String) field(chance.getClass(), "label").get(chance);
    }

    @SubscribeEvent
    public void drawChanceTooltip(GuiScreenEvent.DrawScreenEvent.Pre event) {
        if (!chanceTooltipPending || event.gui != transportGui) return;
        chanceTooltipPending = false;
        event.setCanceled(true);
        try {
            var slots = (VirtualMESlot[]) field(GuiPatternTerm.class, "outputSlots").get(transportGui);
            verifyChanceTooltip(Minecraft.getMinecraft(), slots[1]);
        } catch (Throwable error) {
            finish(error);
        }
    }

    private void verifyChanceTooltip(Minecraft mc, VirtualMESlot slot) throws Exception {
        var panel = field(QuickEncodingTerminalGui.class, "patternPanel").get(transportGui);
        Method screenX = panel.getClass()
            .getDeclaredMethod("screenX", int.class);
        Method screenY = panel.getClass()
            .getDeclaredMethod("screenY", int.class);
        screenX.setAccessible(true);
        screenY.setAccessible(true);
        int x = (int) screenX.invoke(panel, transportGui.getGuiLeft() + slot.getX() + 8);
        int y = (int) screenY.invoke(panel, transportGui.getGuiTop() + slot.getY() + 8);
        transportGui.drawScreen(x, y, 0);
        require(transportGui.getVirtualMESlotUnderMouse() == slot, "hover selects the second flint");
        List<String> tooltip = transportGui
            .handleItemTooltip(new ItemStack(Items.flint), x, y, new java.util.ArrayList<>());
        require(
            tooltip.stream()
                .anyMatch(line -> line.contains("产出概率 90%")),
            "hover shows the chance for this flint");
        ScreenShotHelper.saveScreenshot(
            new File("."),
            "terminal-sifting-chance-tooltip.png",
            mc.displayWidth,
            mc.displayHeight,
            mc.getFramebuffer());
    }

    private boolean verifyGravelRecipes(Minecraft mc) throws Exception {
        var container = (QuickEncodingTerminalContainer) transportGui.inventorySlots;
        ItemStack encoded = container.getEncodedPatternOutput();
        boolean sifting = gravelStep >= 2;
        var map = sifting ? RecipeMaps.sifterRecipes : RecipeMaps.maceratorRecipes;
        int slots = sifting ? 6 : 2;
        int retained = sifting ? 3 : 1;
        ItemStack primary = sifting ? new ItemStack(Items.flint) : Materials.Stone.getDust(1);
        if (chanceTooltipPending) return false;
        if (gravelPreviewTicks > 0) {
            if (--gravelPreviewTicks > 1) return false;
            if (gravelPreviewTicks == 1) {
                ScreenShotHelper.saveScreenshot(
                    new File("."),
                    sifting ? "terminal-sifting-chances.png" : "terminal-macerator-chances.png",
                    mc.displayWidth,
                    mc.displayHeight,
                    mc.getFramebuffer());
                chanceTooltipPending = sifting;
                return false;
            }
            var outputSlots = (VirtualMESlot[]) field(GuiPatternTerm.class, "outputSlots").get(transportGui);
            if (sifting) {
                var scroll = QuickEncodingTerminalGui.class.getDeclaredMethod("setPatternScroll", int.class, int.class);
                scroll.setAccessible(true);
                scroll.invoke(transportGui, 1, 1);
                require(
                    outputChance(0) == null && "33%".equals(outputChance(4)),
                    "chance follows logical slot on scroll");
                scroll.invoke(transportGui, 1, 0);
            }
            Method click = QuickEncodingTerminalGui.class
                .getDeclaredMethod("handleVirtualSlotClick", VirtualMESlot.class, int.class);
            click.setAccessible(true);
            for (int i : sifting ? new int[] { 1, 2, 4 } : new int[] { 1 }) {
                click.invoke(transportGui, outputSlots[i], 0);
                if (sifting && i == 1) {
                    mc.thePlayer.inventory.setItemStack(new ItemStack(Items.flint));
                    try {
                        click.invoke(transportGui, outputSlots[i], 0);
                        require(
                            outputSlots[i].getAEStack() != null && outputChance(i) == null,
                            "placing flint back does not revive the old chance");
                    } finally {
                        mc.thePlayer.inventory.setItemStack(null);
                    }
                    click.invoke(transportGui, outputSlots[i], 0);
                }
                require(outputChance(i) == null, "deleted output drops its chance");
            }
            if (sifting) require(
                "60%".equals(outputChance(3)) && "25%".equals(outputChance(5)),
                "retained flint slots keep their individual chances");
            gravelProcessingPending = true;
            container.quickEncodeAction.send();
            gravelStep++;
            return false;
        }
        if (gravelStep == 0 || gravelStep == 2) {
            if (encoded != null) return false;
            container.requestCombine(true);
            require(transportGui.shouldCombine(), "gravel check has combine enabled");
            var handler = new GTNEIDefaultHandler(map.getDefaultRecipeCategory());
            handler.loadUsageRecipes(new ItemStack(Blocks.gravel));
            int index = 0;
            while (index < handler.numRecipes() && handler.getResultStacks(index)
                .size() != slots) index++;
            require(index < handler.numRecipes(), "live gravel recipe in " + map.unlocalizedName);
            QuickTerminalRecipeTransferHandler.INSTANCE.overlayRecipe(transportGui, handler, index, false);
            var outputs = container.outputsSync.get();
            var expected = sifting ? List.of("100%", "90%", "80%", "60%", "33%", "25%") : List.of("100%", "10%");
            for (int i = 0; i < slots; i++) {
                require(
                    expected.get(i)
                        .equals(outputChance(i)),
                    "chance in slot " + i + " is " + expected.get(i));
                var stack = outputs.getAEStackInSlot(i);
                require(
                    stack != null && stack.getStackSize() == 1
                        && (i == 0 ? primary : new ItemStack(Items.flint)).isItemEqual(stack.getItemStackForNEI()),
                    "combine keeps gravel output slot " + i + " separate in " + map.unlocalizedName);
            }
            require(outputs.getAEStackInSlot(slots) == null, "no extra gravel outputs");
            gravelPreviewTicks = 5;
            return false;
        }
        if (gravelStep == 4) return encoded == null;
        if (encoded == null || gravelProcessingPending) return false;
        var contents = PatternContents.of(encoded, mc.theWorld);
        var outputs = CircuitPatternCodec.decode(encoded, mc.theWorld)
            .getCondensedAEOutputs();
        require(
            contents.explicitMap() == map && contents.hasItemInput(new ItemStack(Blocks.gravel))
                && outputs.length == 1
                && outputs[0].getStackSize() == retained
                && primary.isItemEqual(outputs[0].getItemStackForNEI()),
            "server encoded exactly the retained gravel outputs in " + map.unlocalizedName);
        require(contents.recipeIn(map, List.of()) != null, "edited gravel pattern matches " + map.unlocalizedName);
        ScreenShotHelper.saveScreenshot(
            new File("."),
            sifting ? "terminal-gravel-sifting.png" : "terminal-gravel-maceration.png",
            mc.displayWidth,
            mc.displayHeight,
            mc.getFramebuffer());
        // Clear the draft before taking the result so the cutter check cannot observe the previous recipe map.
        container.requestRecipeTransfer(new RecipeTransferPayload(false, false, 4, false, null, null));
        container.requestTakeEncodedPattern(true);
        gravelStep++;
        return false;
    }

    private static void verifyGravelProcessing(ItemStack pattern) {
        String map = PatternRecipeMap.name(pattern);
        provider.onPatternChange(0, pattern.copy());
        var factory = new UniversalJointFactory("qa.gravel.transport");
        factory.setMachineMode(UniversalJointFactory.RECIPE_MAPS.indexOf(RecipeMaps.extractorRecipes));
        var logic = new CrossRecipeProcessingLogic(factory);
        logic.setMachine(factory)
            .setRecipeMapSupplier(factory::getRecipeMap)
            .setAvailableVoltage(512)
            .setAvailableAmperage(1)
            .setMaxParallel(1)
            .setVoidProtection(false, false);
        require(
            logic.tryCachePossibleRecipesFromPattern(
                provider.inventories()
                    .next()),
            "edited gravel pattern enters cross-recipe assembly for " + map);
        var gravel = new ItemStack(Blocks.gravel);
        logic.setInputItems(gravel)
            .setInputFluids();
        require(
            logic.process()
                .wasSuccessful() && gravel.stackSize == 0,
            "edited gravel pattern runs and consumes one gravel in " + map);
    }

    private static void verifyCuttingEncoding(EntityPlayerMP player, ItemStack input) throws Exception {
        var terminal = terminal(player);
        var container = new QuickEncodingTerminalContainer(player.inventory, terminal);
        var recipe = RecipeMaps.cutterRecipes.findRecipeQuery()
            .items(input)
            .fluids(Materials.Lubricant.getFluid(1000))
            .find();
        require(recipe != null, "native lubricant cutting recipe exists for " + input.getDisplayName());
        IAEStack<?>[] outputs = java.util.Arrays.stream(recipe.mOutputs)
            .map(AEItemStack::create)
            .toArray(IAEStack<?>[]::new);
        IAEStack<?> water = AEFluidStack.create(Materials.Water.getFluid(28));
        IAEStack<?> lubricant = AEFluidStack.create(recipe.mFluidInputs[0]);
        String map = PatternRecipeMap.nameForImport(RecipeMaps.cutterFakeRecipes);
        transfer(
            container,
            new RecipeTransferPayload(
                false,
                false,
                4,
                false,
                new IAEStack<?>[] { AEItemStack.create(input), water },
                outputs,
                null,
                map));
        Method replace = QuickEncodingTerminalContainer.class
            .getDeclaredMethod("applyRecipeIngredient", RecipeIngredientReplacement.class);
        replace.setAccessible(true);
        replace.invoke(container, new RecipeIngredientReplacement(water, lubricant));
        require(map.equals(terminal.getRecipeMapName()), "NEI coolant alternative preserves cutting recipe map");
        require(
            terminal.getAEInventoryByName(StorageName.CRAFTING_INPUT)
                .getAEStackInSlot(1)
                .getStackSize() == lubricant.getStackSize(),
            "coolant alternative uses its own amount");
        var outputInventory = terminal.getAEInventoryByName(StorageName.CRAFTING_OUTPUT);
        for (int i = 1; i < outputInventory.getSizeInventory(); i++) outputInventory.putAEStackInSlot(i, null);
        encode(terminal, player, map, "coolant cycle and byproduct removal");
        ItemStack pattern = ItemStack.loadItemStackFromNBT(encoded(terminal).writeToNBT(new NBTTagCompound()));
        provider.onPatternChange(0, pattern);
        var factory = new UniversalJointFactory("qa.cutter.encoding");
        factory.setMachineMode(18);
        var logic = new CrossRecipeProcessingLogic(factory);
        logic.setMachine(factory)
            .setRecipeMapSupplier(factory::getRecipeMap)
            .setAvailableVoltage(512)
            .setAvailableAmperage(1)
            .setMaxParallel(1)
            .setVoidProtection(false, false);
        require(
            logic.tryCachePossibleRecipesFromPattern(
                provider.inventories()
                    .next()),
            "encoded coolant variant routes through cross-recipe assembly");
        ItemStack material = input.copy();
        FluidStack coolant = recipe.mFluidInputs[0].copy();
        logic.setInputItems(material)
            .setInputFluids(coolant);
        require(
            logic.process()
                .wasSuccessful(),
            "encoded cutting recipe runs with extractor selected");
        require(material.stackSize == 0 && coolant.amount == 0, "cutting consumes material and selected coolant");
        require(
            logic.getOutputItems()[0].isItemEqual(recipe.mOutputs[0])
                && logic.getOutputItems()[0].stackSize == recipe.mOutputs[0].stackSize,
            "cutting produces the expected wafers");
        require(factory.getMachineMode() == 18, "cross-recipe cutting preserves controller mode");
        terminal.getAEInventoryByName(StorageName.CRAFTING_INPUT)
            .putAEStackInSlot(0, AEItemStack.create(new ItemStack(Items.gold_ingot)));
        replace.invoke(container, new RecipeIngredientReplacement(lubricant, water));
        require(terminal.getRecipeMapName() == null, "NEI cycling cannot restore metadata after unrelated input edit");
        container.onContainerClosed(player);
    }

    private static CrossRecipeMEPatternBuffer createProvider(EntityPlayerMP player) throws Exception {
        var tile = new BaseMetaTileEntity();
        tile.setWorldObj(player.worldObj);
        tile.xCoord = (int) player.posX;
        tile.yCoord = 100;
        tile.zCoord = (int) player.posZ;
        tile.setInitialValuesAsNBT(null, (short) GTNRMachineID.CrossRecipeMEPatternBuffer.id);
        var hatch = (CrossRecipeMEPatternBuffer) tile.getMetaTileEntity();
        require(!hatch.hasCustomName(), "cross-recipe hatch uses its default name");
        if (!hatch.shouldDisplay()) hatch.toggleTerminalVisibility();
        hatch.getProxy()
            .onReady();
        var power = new TileCreativeEnergyCell();
        power.setWorldObj(player.worldObj);
        power.xCoord = tile.xCoord + 1;
        power.yCoord = tile.yCoord;
        power.zCoord = tile.zCoord;
        power.getProxy()
            .onReady();
        AEApi.instance()
            .createGridConnection(
                hatch.getProxy()
                    .getNode(),
                power.getProxy()
                    .getNode());
        return hatch;
    }

    private static PacketInterfaceTerminalUpdate verifyInterfaceDiscovery(EntityPlayerMP player) throws Exception {
        var hatch = provider;
        var host = terminal(player);
        var container = new ContainerInterfaceTerminal(player.inventory, host);
        Method update = ContainerInterfaceTerminal.class.getDeclaredMethod("updateList");
        update.setAccessible(true);
        var packet = (PacketInterfaceTerminalUpdate) field(ContainerInterfaceTerminal.class, "dirty").get(container);
        Map<?, ?> tracked = (Map<?, ?>) field(ContainerInterfaceTerminal.class, "tracked").get(container);
        require(tracked.containsKey(hatch), "native interface terminal discovers cross-recipe hatch");
        Object entry = tracked.get(hatch);
        require(field(entry.getClass(), "online").getBoolean(entry), "discovered hatch is online");
        require(field(entry.getClass(), "shouldDisplay").getBoolean(entry), "display toggle is honored");
        hatch.toggleTerminalVisibility();
        update.invoke(container);
        require(!field(entry.getClass(), "shouldDisplay").getBoolean(entry), "hide toggle is honored");
        hatch.toggleTerminalVisibility();
        return packet;
    }

    private static Field field(Class<?> type, String name) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static void require(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
        System.out.println("[terminal-recipe-qa] PASS " + message);
    }

    @SubscribeEvent
    public void client(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished) return;
        Minecraft mc = Minecraft.getMinecraft();
        try {
            if (!launched && mc.currentScreen != null
                && (mc.currentScreen instanceof GuiMainMenu || mc.currentScreen.getClass()
                    .getName()
                    .equals("galaxyspace.core.gui.GSGuiMainMenu"))) {
                launched = true;
                mc.launchIntegratedServer(
                    "terminal-" + System.currentTimeMillis(),
                    "Terminal Recipe QA",
                    new WorldSettings(42, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
            }
            if (failure != null) throw new AssertionError("Server checks failed", failure);
            if (mc.thePlayer == null) return;
            if (++ticks > 1800) throw new AssertionError("QA timeout");
            if (checkClientTransport(mc)) return;
            if (preview == null) return;
            if (!(mc.currentScreen instanceof GuiInterfaceTerminal)) {
                var gui = new GuiInterfaceTerminal(mc.thePlayer.inventory, terminal(mc.thePlayer));
                mc.displayGuiScreen(gui);
                @SuppressWarnings("unchecked")
                var entries = (List<PacketInterfaceTerminalUpdate.PacketEntry>) field(
                    PacketInterfaceTerminalUpdate.class,
                    "commands").get(preview);
                gui.postUpdate(entries, 0);
            }
            if (++frames < 16) return;
            Object masterList = field(GuiInterfaceTerminal.class, "masterList").get(mc.currentScreen);
            Map<?, ?> displayed = (Map<?, ?>) field(masterList.getClass(), "list").get(masterList);
            require(displayed.size() == 1, "client receives the cross-recipe hatch entry");
            Object entry = displayed.values()
                .iterator()
                .next();
            String name = (String) field(entry.getClass(), "dispName").get(entry);
            require(name.contains("跨配方类型"), "client displays default Chinese cross-recipe name: " + name);
            List<?> sections = (List<?>) field(masterList.getClass(), "visibleSections").get(masterList);
            require(!sections.isEmpty(), "cross-recipe interface name is visible in the terminal");
            ScreenShotHelper.saveScreenshot(
                new File("."),
                "terminal-cross-recipe-default-name.png",
                mc.displayWidth,
                mc.displayHeight,
                mc.getFramebuffer());
            finish(null);
        } catch (Throwable error) {
            finish(error);
        }
    }

    private void finish(Throwable error) {
        finished = true;
        if (error != null) error.printStackTrace();
        try {
            Files.writeString(Path.of("result.txt"), error == null ? "PASS" : "FAIL " + error);
        } catch (Exception io) {
            io.printStackTrace();
        }
        Thread exit = new Thread(() -> {
            try {
                Thread.sleep(5000);
            } catch (InterruptedException ignored) {
                Thread.currentThread()
                    .interrupt();
            }
            FMLCommonHandler.instance()
                .exitJava(error == null ? 0 : 1, true);
        }, "terminal-recipe-qa-exit");
        exit.setDaemon(true);
        exit.start();
        Minecraft.getMinecraft()
            .shutdown();
    }
}
