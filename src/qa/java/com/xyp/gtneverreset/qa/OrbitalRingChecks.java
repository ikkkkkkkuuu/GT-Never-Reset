package com.xyp.gtneverreset.qa;

import java.awt.Point;
import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.util.ForgeDirection;

import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.screen.GuiContainerWrapper;
import com.cleanroommc.modularui.value.sync.GenericListSyncHandler;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.PageButton;
import com.cleanroommc.modularui.widgets.SliderWidget;
import com.cleanroommc.modularui.widgets.slot.ItemSlot;
import com.cleanroommc.modularui.widgets.slot.ModularSlot;
import com.xyp.gtneverreset.common.gui.recipe.OrbitalPackingFrontend;
import com.xyp.gtneverreset.common.machine.hatch.CrossRecipeMEPatternBuffer;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadTask;
import com.xyp.gtneverreset.common.machine.multiblock.OrbitalRingController;
import com.xyp.gtneverreset.common.machine.multiblock.OrbitalRingController.Operation;
import com.xyp.gtneverreset.common.machine.multiblock.UniversalJointFactory;
import com.xyp.gtneverreset.common.machine.orbital.MachinePackage;
import com.xyp.gtneverreset.common.machine.orbital.OrbitalMachineRack;
import com.xyp.gtneverreset.common.machine.orbital.OrbitalPackingInventory;
import com.xyp.gtneverreset.common.machine.orbital.OrbitalPackingInventory.Result;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.common.recipe.gtneverreset.PlatinumProcessingRecipes;
import com.xyp.gtneverreset.compat.nei.OrbitalPackingHandler;
import com.xyp.gtneverreset.loader.ItemLoader;
import com.xyp.gtneverreset.mixins.late.gregtech.MultiblockProcessingAccessor;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.storage.IMEInventoryHandler;
import appeng.api.storage.StorageChannel;
import appeng.api.storage.data.IAEItemStack;
import appeng.container.ContainerNull;
import appeng.tile.networking.TileCreativeEnergyCell;
import appeng.util.inv.MEInventoryCrafting;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import codechicken.nei.NEIClientConfig;
import codechicken.nei.PositionedStack;
import codechicken.nei.recipe.GuiCraftingRecipe;
import codechicken.nei.recipe.GuiRecipe;
import codechicken.nei.recipe.GuiRecipeTab;
import codechicken.nei.recipe.GuiUsageRecipe;
import codechicken.nei.recipe.IRecipeHandler;
import codechicken.nei.recipe.Recipe.RecipeId;
import codechicken.nei.recipe.StackInfo;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gregtech.common.misc.WirelessNetworkManager;
import gregtech.nei.GTNEIDefaultHandler;
import gregtech.nei.GTNEIDefaultHandler.CachedDefaultRecipe;
import gregtech.nei.NEIScrollArea;

@Mod(
    modid = "gtnrorbitalringqa",
    name = "Orbital Ring QA",
    version = "1",
    dependencies = "required-after:gtneverreset;required-after:structurelib")
public final class OrbitalRingChecks {

    private static final int Y = 10;
    private static final int COMPRESSOR = 241, EXTRACTOR = 271, REACTOR = 1169, ELECTROLYZER = 15514;
    private volatile ItemStack sealedForNEI;
    private int neiStep;
    private int catalogueSize;
    private boolean launched;
    private volatile boolean done, ready;
    private volatile boolean restorePackingInputs;
    private int channelStep;
    private int ticks, stage, frames, serverTicks;
    private final StringBuilder report = new StringBuilder();
    private OrbitalRingController machine;
    private BaseMetaTileEntity tile, output;
    private int powerPause = -1;
    private int progressBeforePause;
    private CrossRecipeMEPatternBuffer hatch;
    private TileCreativeEnergyCell aePower;
    private GTRecipe indium;
    private boolean pushed, restored, second, line;
    private volatile boolean captured, inserted, unlocked;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void server(TickEvent.ServerTickEvent event) {
        if (done || sealedForNEI != null || event.phase != TickEvent.Phase.END) return;
        var server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager().playerEntityList.isEmpty()) return;
        var player = (EntityPlayerMP) server.getConfigurationManager().playerEntityList.get(0);
        try {
            if (tile == null) {
                prepare(player);
                return;
            }
            serverTicks++;
            if (serverTicks > 1500) throw new AssertionError(
                "timeout " + serverTicks
                    + " "
                    + pushed
                    + " "
                    + restored
                    + " "
                    + second
                    + " "
                    + line
                    + " "
                    + hatch.isActive()
                    + " "
                    + machine.getCheckRecipeResult()
                        .getID()
                    + " tasks "
                    + machine.getRecipeThreadTasks()
                        .size());
            if (!hatch.isActive() || serverTicks < 140) return;
            if (!pushed) {
                setBalance(0);
                push();
                tile.enableWorking();
                pushed = true;
                return;
            }
            var tasks = machine.getRecipeThreadTasks();
            if (serverTicks < 170) {
                if (!tasks.isEmpty()) throw new AssertionError("order started on an empty grid");
                return;
            }
            if (serverTicks == 170) {
                require(tasks.isEmpty(), "empty network leaves orders queued");
                setBalance(1_000_000_000L);
                return;
            }
            if (powerPause >= 0) {
                RecipeThreadTask job = tasks.get(0);
                if (powerPause++ < 6) {
                    require(job.getProgress() == progressBeforePause, "no progress without wireless power");
                    return;
                }
                if (powerPause == 7) {
                    setBalance(1_000_000_000L);
                    return;
                }
                require(
                    job.getProgress() == progressBeforePause + 1
                        && WirelessNetworkManager.getUserEU(tile.getOwnerUuid())
                            .equals(BigInteger.valueOf(1_000_000_000L - job.getEUt())),
                    "resumed the same job and charged one actual tick");
                powerPause = -1;
            }
            if (!restored && !tasks.isEmpty()) {
                require(tasks.size() == 1, "only installed compressor started");
                require(machine.extractModule(0) == null, "busy rack is protected");
                NBTTagCompound nbt = new NBTTagCompound();
                machine.saveNBTData(nbt);
                var saved = RecipeThreadTask.load(
                    tasks.get(0)
                        .save());
                var reserved = new ArrayList<Integer>();
                saved.forEachReservedStation(reserved::add);
                require(reserved.equals(List.of(0)), "machine reservation survives NBT");
                var copy = (OrbitalRingController) place(
                    player.worldObj,
                    new int[] { 10, 135, -7 },
                    GTNRMachineID.OrbitalRing.id).getMetaTileEntity();
                copy.loadNBTData(nbt);
                require(
                    copy.installedCount() == 1 && copy.getRecipeThreadTasks()
                        .size() == 1
                        && copy.getAvailableRecipeMaps()
                            .contains(RecipeMaps.compressorRecipes),
                    "machine set and tasks restored");
                restored = true;
                progressBeforePause = tasks.get(0)
                    .getProgress();
                setBalance(0);
                powerPause = 0;
                return;
            }
            if (restored && !second && serverTicks > 160) {
                install(EXTRACTOR);
                second = true;
            }
            if (second && !line && tasks.size() == 2) {
                require(
                    tasks.stream()
                        .allMatch(t -> t.getEUt() <= 32),
                    "two LV machines run on independent threads, voltage capped");
                install(REACTOR);
                install(ELECTROLYZER);
                line = true;
                return;
            }
            if (line && !ready && tasks.size() >= 3) {
                var reserved = new HashSet<Integer>();
                for (var t : tasks) t.forEachReservedStation(
                    id -> { if (!reserved.add(id)) throw new AssertionError("double reservation"); });
                require(reserved.size() == 4, "indium line and individual patterns reserve four distinct machines");
                report.append(
                    "task lengths " + tasks.stream()
                        .map(t -> t.getDuration())
                        .toList() + "\n");
                machine.bench()
                    .setStackInSlot(OrbitalPackingInventory.MACHINE, stack(32026));
                require(machine.onRightclick(tile, player), "opened controller UI");
                ready = true;
            }
            if (restorePackingInputs) {
                clearBench();
                loadInputs(REACTOR, 2);
                restorePackingInputs = false;
            }
            if (inserted && !unlocked && tasks.isEmpty()) {
                require(
                    machine.installedCount() == 5 && MachinePackage.quantity(machine.installed(17)) == 2
                        && machine.getMaxRecipeThreads() == 6
                        && machine.bench()
                            .getStackInSlot(OrbitalPackingInventory.OUTPUT) == null,
                    "panel moved one two-machine module into slot 18");
                unlocked = true;
            }
            if (ready && captured
                && machine.getRecipeThreadTasks()
                    .isEmpty()) {
                require(
                    machine.mMachine && machine.installed(1) == null
                        && machine.installed(2) != null
                        && machine.installed(17) != null
                        && machine.installedCount() == 4
                        && MachinePackage.controller(machine.getControllerSlot())
                            .getItemDamage() == EXTRACTOR,
                    "direct extraction leaves a hole and returns the original sealed module");
                var savedRack = new NBTTagCompound();
                machine.saveNBTData(savedRack);
                var rack = new com.xyp.gtneverreset.common.machine.orbital.OrbitalMachineRack();
                rack.load(savedRack);
                require(
                    rack.size() == 4 && rack.get(1) == null && rack.get(17) != null && rack.firstFreeSlot() == 1,
                    "sparse module positions survive NBT");
                var legacy = savedRack.getTagList("orbitalMachines", 10);
                for (int i = 0; i < legacy.tagCount(); i++) legacy.getCompoundTagAt(i)
                    .removeTag("moduleSlot");
                rack.load(savedRack);
                require(
                    rack.size() == 4 && rack.get(3) != null && rack.stationCount() == 5,
                    "legacy modules restore in order");
                int paper = 0, emerald = 0, indiumDust = 0;
                for (int i = 0; i < output.getSizeInventory(); i++) {
                    var product = output.getStackInSlot(i);
                    if (product == null) continue;
                    if (product.getItem() == Items.paper) paper += product.stackSize;
                    if (product.getItem() == Items.emerald) emerald += product.stackSize;
                    if (product.isItemEqual(Materials.Indium.getDust(1))) indiumDust += product.stackSize;
                }
                int expected = Arrays.stream(indium.mOutputs)
                    .filter(i -> i != null && i.isItemEqual(Materials.Indium.getDust(1)))
                    .mapToInt(i -> i.stackSize)
                    .sum();
                require(
                    paper == 1 && emerald == 1 && indiumDust == expected && expected > 0,
                    "exact output counts: paper " + paper + ", emerald " + emerald + ", indium " + indiumDust);
                checkLargeOrder();
                sealedForNEI = machine.installed(17);
            }
        } catch (Throwable t) {
            finish(t);
        }
    }

    private void setBalance(long balance) {
        var owner = tile.getOwnerUuid();
        if (!WirelessNetworkManager.addEUToGlobalEnergyMap(
            owner,
            BigInteger.valueOf(balance)
                .subtract(WirelessNetworkManager.getUserEU(owner))))
            throw new AssertionError("cannot set isolated grid");
    }

    private void prepare(EntityPlayerMP player) throws Exception {
        var world = player.worldObj;
        player.capabilities.allowFlying = player.capabilities.isFlying = true;
        player.sendPlayerAbilities();
        player.playerNetServerHandler.setPlayerLocation(0.5, Y, -3.5, 0, 0);
        for (int x = -6; x <= 6; x++) for (int z = -3; z <= 5; z++) world.getChunkFromChunkCoords(x, z);
        tile = place(world, new int[] { 0, 0, 0 }, GTNRMachineID.OrbitalRing.id);
        tile.setOwnerName(player.getCommandSenderName());
        tile.setOwnerUuid(player.getUniqueID());
        tile.disableWorking();
        machine = (OrbitalRingController) tile.getMetaTileEntity();
        machine.construct(new ItemStack(Items.stick), false);
        require(machine.checkStructure(true, tile), "forms without ports");
        var ports = structurePorts();
        var pos = ports.get(0);
        var casing = world.getBlock(pos[0], Y + pos[1], pos[2]);
        int meta = world.getBlockMetadata(pos[0], Y + pos[1], pos[2]);
        place(
            world,
            pos,
            ItemList.Hatch_Energy_UV.get(1)
                .getItemDamage());
        require(!machine.checkStructure(true, tile), "the wireless array rejects energy hatches");
        world.setBlock(pos[0], Y + pos[1], pos[2], casing, meta, 3);
        WirelessNetworkManager.strongCheckOrAddUser(tile.getOwnerUuid());
        setBalance(511);
        require(machine.getMaxInputVoltage() == 128, "511 EU does not grant HV");
        setBalance(512);
        require(machine.getMaxInputVoltage() == 512, "exactly 512 EU grants HV");
        setBalance(1_048_576L);
        require(machine.getMaxInputVoltage() == GTValues.V[VoltageIndex.UV], "tier follows wireless balance");
        output = place(
            world,
            ports.get(1),
            ItemList.Hatch_Output_Bus_UV.get(1)
                .getItemDamage());
        place(
            world,
            ports.get(2),
            ItemList.Hatch_Output_UEV.get(1)
                .getItemDamage());
        var hatchTile = place(world, ports.get(3), GTNRMachineID.CrossRecipeMEPatternBuffer.id);
        hatch = (CrossRecipeMEPatternBuffer) hatchTile.getMetaTileEntity();
        hatchTile.enableWorking();
        require(
            machine.checkStructure(true, tile) && machine.mDualInputHatches.contains(hatch),
            "physical cross-recipe buffer recognized");
        int supported = 0;
        List<String> machines = new ArrayList<>();
        for (var candidate : GregTechAPI.METATILEENTITIES) {
            if (candidate == null) continue;
            MachinePackage inspected = MachinePackage.inspect(candidate.getStackForm(1), 1);
            if (inspected == null) continue;
            supported++;
            machines.add(
                inspected.machineId() + " "
                    + candidate.getClass()
                        .getSimpleName()
                    + " "
                    + inspected.maps()
                        .stream()
                        .map(m -> m.unlocalizedName)
                        .toList());
        }
        Files.write(Path.of("stations.txt"), machines);
        List<String> stages = new ArrayList<>();
        List<String> batches = new ArrayList<>();
        var titles = new HashSet<String>();
        int validInputs = 0;
        for (var recipe : GTNRRecipeMaps.ORBITAL_LINES.getAllRecipes()) {
            var line = recipe.getMetadata(PlatinumProcessingRecipes.STAGES);
            titles.add(line.title());
            batches.add(
                line.title() + " | "
                    + line.entries()
                        .size()
                    + " | "
                    + Arrays.stream(recipe.mInputs)
                        .map(i -> i.getDisplayName() + "=" + i.stackSize)
                        .toList()
                    + " | "
                    + Arrays.stream(recipe.mFluidInputs)
                        .map(
                            i -> i.getFluid()
                                .getName() + "="
                                + i.amount)
                        .toList()
                    + " | "
                    + Arrays.stream(recipe.mOutputs)
                        .map(i -> i.getDisplayName() + "=" + i.stackSize)
                        .toList()
                    + " | "
                    + Arrays.stream(recipe.mFluidOutputs)
                        .map(
                            i -> i.getFluid()
                                .getName() + "="
                                + i.amount)
                        .toList());
            var inputs = Arrays.stream(recipe.mInputs)
                .map(i -> {
                    var copy = i.copy();
                    copy.stackSize = Math.max(1, i.stackSize);
                    return copy;
                })
                .toArray(ItemStack[]::new);
            if (GTNRRecipeMaps.ORBITAL_LINES.findRecipeQuery()
                .items(inputs)
                .fluids(recipe.mFluidInputs)
                .findAll()
                .anyMatch(match -> match == recipe)) validInputs++;
            else report.append("Missing input match for ")
                .append(batches.get(batches.size() - 1))
                .append("\n");
            for (var step : line.entries()) {
                stages.add(
                    line.title() + " "
                        + step.map().unlocalizedName
                        + " "
                        + step.recipe().mEUt
                        + " "
                        + step.recipe().mDuration
                        + " "
                        + step.recipe().mSpecialValue);
            }
        }
        Files.write(Path.of("stages.txt"), stages);
        Files.write(Path.of("production-lines.txt"), batches);
        report.append("Registered route titles ")
            .append(titles.size())
            .append(" input matches ")
            .append(validInputs)
            .append("/")
            .append(batches.size())
            .append("\n");
        for (int grade = 1; grade <= 8; grade++) {
            String title = "gtnr.orbital.preset.purified_water_" + grade;
            int expected = grade;
            require(
                GTNRRecipeMaps.ORBITAL_LINES.getAllRecipes()
                    .stream()
                    .anyMatch(recipe -> {
                        var line = recipe.getMetadata(PlatinumProcessingRecipes.STAGES);
                        return title.equals(line.title()) && line.entries()
                            .size() >= expected
                            && Arrays.stream(recipe.mFluidInputs)
                                .anyMatch(f -> f.isFluidEqual(Materials.Water.getFluid(1)))
                            && Arrays.stream(recipe.mFluidInputs)
                                .noneMatch(
                                    f -> f.getFluid()
                                        .getName()
                                        .contains("purifiedwater"))
                            && Arrays.stream(recipe.mFluidOutputs)
                                .anyMatch(
                                    f -> f.getFluid()
                                        .getName()
                                        .equals("grade" + expected + "purifiedwater"));
                    }),
                "direct water to grade " + grade);
        }
        OrbitalLineStationChecks.verify();
        require(validInputs == batches.size(), "all preset recipes match their full net inputs");
        require(
            titles.contains("gtnr.orbital.preset.kevlar") && titles.contains("gtnr.orbital.preset.xenoxene")
                && titles.contains("gtnr.orbital.preset.naquadah_fuel_6")
                && titles.contains("gtnr.orbital.preset.magmatter"),
            "terminal routes are available");
        catalogueSize = supported;
        report.append("Detected machine IDs at setting 1: " + supported + "\n");
        require(
            MachinePackage.inspect(stack(1110), 1) == null && MachinePackage.inspect(stack(15533), 1) == null
                && MachinePackage.inspect(stack(15535), 1) == null
                && MachinePackage.inspect(stack(15537), 1) == null,
            "generator and engine maps excluded");
        require(MachinePackage.inspect(stack(GTNRMachineID.OrbitalRing.id), 1) == null, "reject nested orbital ring");
        require(
            MachinePackage.inspect(stack(GTNRMachineID.UniversalJointFactory.id), 1)
                .maps()
                .size() >= 20,
            "multi-map machine discovered");
        var furnace = MachinePackage.inspect(stack(GTNRMachineID.MegaElectricBlastFurnace.id), 1);
        var upgraded = MachinePackage.inspect(stack(GTNRMachineID.MegaElectricBlastFurnace.id), 4);
        require(furnace.heat() > 0 && upgraded.heat() > furnace.heat(), "heating coils from actual structure setting");
        checkStructureParameters();
        OrbitalRestrictionChecks.verify();
        require(
            RecipeMaps.assemblerRecipes.getAllRecipes()
                .stream()
                .anyMatch(
                    recipe -> Arrays.stream(recipe.mOutputs)
                        .anyMatch(item -> MachinePackage.module(item) && !MachinePackage.sealed(item))),
            "blank module assembler recipe");
        loadInputs(REACTOR, 2);
        var bench = machine.bench();
        ItemStack first = bench.getStackInSlot(OrbitalPackingInventory.MATERIAL);
        first.stackSize--;
        require(
            !perform(Operation.PACK) && MachinePackage.module(machine.getControllerSlot())
                && bench.getStackInSlot(OrbitalPackingInventory.MATERIAL) == first,
            "incomplete batch leaves all inputs intact");
        first.stackSize++;
        require(
            perform(Operation.PACK)
                && MachinePackage.quantity(bench.getStackInSlot(OrbitalPackingInventory.OUTPUT)) == 2,
            "one module packages two reactors");
        require(
            perform(Operation.INSTALL) && machine.getMaxRecipeThreads() == 2,
            "two physical stations from one module");
        require(
            !machine.canInsertModule(1, new ItemStack(ItemLoader.sealedMachine))
                && !machine.canInsertModule(1, new ItemStack(Items.paper))
                && !machine.canInsertModule(0, machine.installed(0)),
            "reject blanks, ordinary items and occupied slots");
        machine.setInventorySlotContents(machine.getControllerSlotIndex(), machine.extractModule(0));
        require(perform(Operation.UNPACK), "remove and unpack module");
        require(
            bench.getStackInSlot(OrbitalPackingInventory.MACHINE).stackSize == 2
                && ItemStack.areItemStacksEqual(first, bench.getStackInSlot(OrbitalPackingInventory.MATERIAL))
                && MachinePackage.module(bench.getStackInSlot(OrbitalPackingInventory.OUTPUT))
                && !MachinePackage.sealed(bench.getStackInSlot(OrbitalPackingInventory.OUTPUT)),
            "released controllers, loose parts and reusable blank");
        clearBench();
        testBulkPacking();
        require(
            machine.getTotalRecipeThreads() == 0 && machine.getMaxParallelRecipes() == 0,
            "empty array exposes no stations");
        install(COMPRESSOR);
        machine.setInventorySlotContents(machine.getControllerSlotIndex(), machine.extractModule(0));
        require(
            MachinePackage.sealed(machine.getControllerSlot()) && !machine.getAvailableRecipeMaps()
                .contains(RecipeMaps.compressorRecipes),
            "removal updates map set");
        require(perform(Operation.INSTALL), "reinstalled package");
        machine.setBatchMode(false);
        var map = GTNRRecipeMaps.ORBITAL_LINES;
        report.append(
            "presets " + map.getAllRecipes()
                .size() + "\n");
        require(
            map.getAllRecipes()
                .stream()
                .allMatch(r -> r.getMetadata(PlatinumProcessingRecipes.STAGES) != null),
            "every preset declares all source steps");
        var acid = map.getAllRecipes()
            .stream()
            .filter(
                r -> "gtnr.orbital.line.prismatic_acid".equals(
                    r.getMetadata(PlatinumProcessingRecipes.STAGES)
                        .title()))
            .findFirst()
            .orElseThrow();
        require(
            acid.getMetadata(PlatinumProcessingRecipes.STAGES)
                .entries()
                .stream()
                .anyMatch(stage -> stage.map() == RecipeMaps.laserEngraverRecipes)
                && Arrays.stream(acid.mInputs)
                    .anyMatch(
                        stack -> stack != null && stack.stackSize == 0 && !GTUtility.isAnyIntegratedCircuit(stack)),
            "prismatic acid retains its laser engraver and reusable tool");
        indium = map.getAllRecipes()
            .stream()
            .filter(
                r -> r.getMetadata(PlatinumProcessingRecipes.STAGES)
                    .entries()
                    .size() == 3
                    && r.getMetadata(PlatinumProcessingRecipes.STAGES)
                        .entries()
                        .get(0)
                        .map() == RecipeMaps.multiblockChemicalReactorRecipes)
            .findFirst()
            .orElseThrow();
        report.append(
            "indium cost " + indium.mEUt
                + " EU/t "
                + indium.mDuration
                + " ticks outputs "
                + indium.mOutputs.length
                + " "
                + indium.mFluidOutputs.length
                + "\n");
        require(indium.mEUt > 0 && indium.mDuration > 0, "indium net recipe carries source stages");
        var input = new ItemStack(Items.firework_charge);
        var paper = new ItemStack(Items.paper);
        var emerald = new ItemStack(Items.emerald);
        GTValues.RA.stdBuilder()
            .itemInputs(input.copy())
            .itemOutputs(paper.copy())
            .duration(400)
            .eut(30)
            .addTo(RecipeMaps.compressorRecipes);
        GTValues.RA.stdBuilder()
            .itemInputs(input.copy())
            .itemOutputs(emerald.copy())
            .duration(400)
            .eut(30)
            .addTo(RecipeMaps.extractorRecipes);
        testStationPerformance();
        hatch.onPatternChange(0, pattern(input, paper, RecipeMaps.compressorRecipes));
        hatch.onPatternChange(1, pattern(input, emerald, RecipeMaps.extractorRecipes));
        hatch.onPatternChange(2, pattern(indium, map));
        hatch.getProxy()
            .onReady();
        aePower = new TileCreativeEnergyCell();
        aePower.setWorldObj(world);
        aePower.xCoord = 50;
        aePower.yCoord = Y;
        aePower.zCoord = 0;
        aePower.getProxy()
            .onReady();
        AEApi.instance()
            .createGridConnection(
                hatch.getProxy()
                    .getNode(),
                aePower.getProxy()
                    .getNode());
    }

    private static ItemStack pattern(ItemStack ingredient, ItemStack product, RecipeMap<?> map) {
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
            AEItemStack.create(ingredient.copy())
                .toNBTGeneric());
        outputs.appendTag(
            AEItemStack.create(product.copy())
                .toNBTGeneric());
        tag.setTag("in", inputs);
        tag.setTag("out", outputs);
        encoded.setTagCompound(tag);
        PatternRecipeMap.write(encoded, map.unlocalizedName);
        return encoded;
    }

    private static ItemStack pattern(GTRecipe recipe, RecipeMap<?> map) {
        var encoded = AEApi.instance()
            .definitions()
            .items()
            .encodedUltimatePattern()
            .maybeStack(1)
            .get();
        var tag = new NBTTagCompound();
        var in = new NBTTagList();
        var out = new NBTTagList();
        for (var i : recipe.mInputs) if (i != null && i.stackSize > 0) in.appendTag(
            AEItemStack.create(i.copy())
                .toNBTGeneric());
        for (var f : recipe.mFluidInputs) if (f != null && f.amount > 0) in.appendTag(
            AEFluidStack.create(f.copy())
                .toNBTGeneric());
        for (var i : recipe.mOutputs) if (i != null && i.stackSize > 0) out.appendTag(
            AEItemStack.create(i.copy())
                .toNBTGeneric());
        for (var f : recipe.mFluidOutputs) if (f != null && f.amount > 0) out.appendTag(
            AEFluidStack.create(f.copy())
                .toNBTGeneric());
        tag.setTag("in", in);
        tag.setTag("out", out);
        encoded.setTagCompound(tag);
        PatternRecipeMap.write(encoded, map.unlocalizedName);
        return encoded;
    }

    private static ItemStack stack(int id) {
        return GregTechAPI.METATILEENTITIES[id].getStackForm(1);
    }

    private void clearBench() {
        for (int i = 0; i <= OrbitalPackingInventory.OUTPUT; i++) machine.bench()
            .setStackInSlot(i, null);
        machine.setInventorySlotContents(machine.getControllerSlotIndex(), null);
    }

    @SuppressWarnings("unchecked")
    private IMEInventoryHandler<IAEItemStack> cell(ItemStack disk) {
        return AEApi.instance()
            .registries()
            .cell()
            .getCellInventory(disk, null, StorageChannel.ITEMS);
    }

    private ItemStack module(int id, int setting, int count) {
        return module(id, setting, count, java.util.Map.of());
    }

    private ItemStack module(int id, int setting, int count, java.util.Map<String, Integer> channels) {
        var bench = new OrbitalPackingInventory(() -> {});
        var controller = stack(id);
        controller.stackSize = count;
        var plan = MachinePackage.inspect(controller, setting, channels);
        var disk = AEApi.instance()
            .definitions()
            .items()
            .cell64k()
            .maybeStack(1)
            .get();
        var storage = cell(disk);
        for (var block : plan.missing(null)) {
            var parts = AEItemStack.create(block.copy())
                .setStackSize((long) block.stackSize * count);
            if (storage.injectItems(parts, Actionable.MODULATE, new BaseActionSource()) != null)
                throw new AssertionError("disk rejected " + block);
        }
        bench.setStackInSlot(OrbitalPackingInventory.MACHINE, controller);
        bench.setStackInSlot(OrbitalPackingInventory.DISK, disk);
        require(
            bench.process(new ItemStack(ItemLoader.sealedMachine), plan, false) == Result.OK,
            "sealed performance sample " + id);
        return bench.getStackInSlot(OrbitalPackingInventory.OUTPUT);
    }

    private void checkStructureParameters() {
        var component = stack(32026);
        var base = MachinePackage.inspect(component, 1);
        report.append("Casing channels ")
            .append(base.channelNames())
            .append("\n");
        require(
            base.channelNames()
                .containsAll(List.of("glass", "component_casing")) && base.channelLimit("component_casing") == 14,
            "component assembly line reports both native channels");
        report.append("Component tiers ")
            .append(base.settingLimit())
            .append(" glass ")
            .append(base.channelLimit("glass"))
            .append(" casing ")
            .append(base.channelLimit("component_casing"))
            .append("\n");
        require(
            base.settingLimit() == 14 && base.channelLimit("glass") == gregtech.api.util.GlassTier.getMaxTierIndex(),
            "no repeated projector or decorative glass tiers");
        var selection = java.util.Map.of("glass", 6, "component_casing", 7);
        var plan = MachinePackage.inspect(component, 1, selection);
        require(
            plan != null && plan.glassTier() == VoltageIndex.UV && plan.setting() == 1,
            "UV glass independent of projector level");
        var packed = module(32026, 1, 2, selection);
        var restored = ItemStack.loadItemStackFromNBT(packed.writeToNBT(new NBTTagCompound()));
        var recovered = MachinePackage.inspect(restored, 12, java.util.Map.of("glass", 1));
        require(
            recovered != null && recovered.channelValues()
                .equals(selection)
                && recovered.complete(restored)
                && !base.complete(restored)
                && MachinePackage.quantity(restored) == 2,
            "paid channel choices survive save and override attempts");
        var rack = new OrbitalMachineRack();
        require(rack.install(0, restored), "install channel-specific module");
        var pool = goodgenerator.api.recipe.GoodGeneratorRecipeMaps.componentAssemblyLineRecipes;
        var lower = pool.getAllRecipes()
            .stream()
            .filter(recipe -> recipe.mSpecialValue == 5)
            .findFirst()
            .orElseThrow();
        var higher = pool.getAllRecipes()
            .stream()
            .filter(recipe -> recipe.mSpecialValue == 8)
            .findFirst()
            .orElseThrow();
        var task = rack.select(pool, lower, List.of(), Long.MAX_VALUE);
        require(
            task != null && task.speed() == 4 && rack.select(pool, higher, List.of(), Long.MAX_VALUE) == null,
            "component casing speed and minimum recipe tier");
        var chemical = MachinePackage.inspect(stack(998), 1, java.util.Map.of("pipe", 3, "coil", 4, "casing", 6));
        report.append("Chemical plant tiers ")
            .append(chemical.settingLimit())
            .append(" ")
            .append(
                chemical.channelNames()
                    .stream()
                    .map(k -> k + "=" + chemical.channelLimit(k))
                    .toList())
            .append("\n");
        require(
            chemical.channelLimit("pipe") == 4 && chemical.channelLimit("casing") == 8
                && chemical.channelLimit("machine_casing") == 10
                && chemical.channelLimit("coil") == 14,
            "native limits for chemical plant casings, pipes and coils");
        require(
            chemical != null && chemical.performance(512)
                .parallels() == 6
                && chemical.performance(512)
                    .speed() == 2,
            "separate chemical plant pipe and coil performance");
        var copy = MachinePackage
            .inspect(stack(GTNRMachineID.MegaElectricBlastFurnace.id), 1, java.util.Map.of("coil", 4));
        require(
            copy != null && copy.heat() == MachinePackage.inspect(stack(GTNRMachineID.MegaElectricBlastFurnace.id), 4)
                .heat(),
            "packed furnace receives selected coil heat");
        var tower = MachinePackage.inspect(stack(32013), 1);
        require(
            tower != null && tower.channelMinimum("height") == 4 && tower.channelLimit("height") == 256,
            "explicit height honors structure bounds");
        require(
            MachinePackage.inspect(stack(COMPRESSOR), 1)
                .channelNames()
                .isEmpty()
                && MachinePackage.inspect(stack(COMPRESSOR), 1)
                    .settingLimit() == 1,
            "single block shows no material parameters");
    }

    private void testStationPerformance() {
        var factory = MachinePackage.inspect(stack(GTNRMachineID.UniversalJointFactory.id), 4);
        var hv = factory.performance(512);
        var lv = factory.performance(32);
        report.append("factory glass " + factory.glassTier() + " HV " + hv + " LV " + lv + "\n");
        require(
            hv.parallels() == 256 && lv.parallels() == 64 && hv.recipeThreads() == 1,
            "joint factory uses voltage but never adds its native threads");
        int glass = Math.max(0, factory.glassTier() - 3);
        require(
            glass > 0 && Math.abs(hv.speed() - (1 + 0.2 * glass)) < 1e-6
                && Math.abs(hv.energyUsage() - Math.pow(0.9, glass)) < 1e-6,
            "joint factory glass modifiers");
        var reactor = MachinePackage.inspect(stack(REACTOR), 1)
            .performance(512);
        var electrolyzer = MachinePackage.inspect(stack(ELECTROLYZER), 1)
            .performance(512);
        report.append("reactor " + reactor + " electrolyzer " + electrolyzer + "\n");
        require(reactor.perfectOverclock() && reactor.parallels() == 1, "native chemical reactor perfect overclock");
        require(
            electrolyzer.parallels() == 12 && Math.abs(electrolyzer.speed() - 2.8) < 1e-5
                && Math.abs(electrolyzer.energyUsage() - 0.9) < 1e-5,
            "native electrolyzer at HV");
        var ore = MachinePackage.inspect(stack(GTNRMachineID.LargeOreProcessor.id), 1)
            .performance(512);
        require(
            ore.perfectOverclock() && ore.speed() == 16 && ore.energyUsage() == .7,
            "GTNR ore processor parameters");

        var logic = (RecipeThreadProcessingLogic) ((MultiblockProcessingAccessor) (Object) machine)
            .gtnr$getProcessingLogic();
        long voltage = machine.getMaxInputVoltage();
        var compressor = machine.extractModule(0);
        var module = module(GTNRMachineID.UniversalJointFactory.id, 4, 1);
        require(machine.insertModule(0, module) && machine.getTotalRecipeThreads() == 1, "one factory is one station");
        int cap = UniversalJointFactory.parallelsForTier(GTUtility.getTier(voltage));
        require(machine.getMaxParallelRecipes() == cap, "live array per-station capacity " + cap);
        require(
            machine.modulePerformance(0, voltage)
                .maxParallel() == cap,
            "module GUI and server agree on parallel limit");
        var job = trial(logic, RecipeMaps.compressorRecipes, new ItemStack(Items.firework_charge, cap + 1));
        require(job.getParallels() == cap, "actual job uses full factory parallel limit " + job.getParallels());
        var rack = new OrbitalMachineRack();
        require(rack.install(0, module), "installed multi-pool sample");
        var route = rack.select(GTNRRecipeMaps.ORBITAL_LINES, indium, List.of(), 512);
        require(
            route != null && route.stations().length == 1
                && route.parallels() == 256
                && Math.abs(route.speed() - hv.speed()) < 1e-5
                && Math.abs(route.energy() - hv.energyUsage()) < 1e-5,
            "single factory handles three-stage line once");
        machine.extractModule(0);
        require(machine.insertModule(0, compressor), "restored compressor");
        var next = trial(logic, RecipeMaps.compressorRecipes, new ItemStack(Items.firework_charge, 100));
        require(
            next.getParallels() == 1 && next.getEUt() == 30 && next.getDuration() == 400,
            "no carry-over of previous job modifiers");
        rack = new OrbitalMachineRack();
        require(
            rack.install(0, module(REACTOR, 1, 1)) && rack.install(1, module(ELECTROLYZER, 1, 1)),
            "installed specific line stations");
        var mixed = rack.select(GTNRRecipeMaps.ORBITAL_LINES, indium, List.of(), 512);
        require(
            mixed != null && mixed.parallels() == 1
                && mixed.speed() > 1
                && mixed.speed() < 2.8
                && mixed.energy() > .899
                && mixed.energy() < 1
                && !mixed.perfect(),
            "mixed line respects bottleneck and weighted modifiers " + mixed);

        var smelt = GTValues.RA.stdBuilder()
            .itemInputs(new ItemStack(Items.firework_charge))
            .itemOutputs(new ItemStack(Items.redstone))
            .duration(600)
            .eut(480)
            .specialValue(1800)
            .addTo(RecipeMaps.blastFurnaceRecipes)
            .iterator()
            .next();
        var furnaces = module(GTNRMachineID.MegaElectricBlastFurnace.id, 1, 2);
        rack = new OrbitalMachineRack();
        require(rack.install(0, furnaces), "two furnaces in one module");
        var first = rack.select(RecipeMaps.blastFurnaceRecipes, smelt, List.of(), 512);
        require(first != null && first.furnaceHeat() > 1800 && first.energy() < 1, "furnace heat discount " + first);
        var saved = job.save();
        saved.setIntArray("reservedStations", new int[] { 0 });
        var done = RecipeThreadTask.load(saved);
        done.advance(done.getDuration());
        rack.finish(done);
        var hot = rack.select(RecipeMaps.blastFurnaceRecipes, smelt, List.of(), 512);
        var cold = rack.select(RecipeMaps.blastFurnaceRecipes, smelt, List.of(done), 512);
        require(
            hot.furnaceHeat() == first.furnaceHeat() + 100 && hot.parallels() > first.parallels()
                && cold.furnaceHeat() == first.furnaceHeat(),
            "only the completing furnace gains 100 K");
        var tag = new NBTTagCompound();
        rack.save(tag);
        rack.load(tag);
        var heated = rack.remove(0, List.of());
        require(
            rack.install(1, heated) && rack.select(RecipeMaps.blastFurnaceRecipes, smelt, List.of(), 512)
                .furnaceHeat() == hot.furnaceHeat(),
            "furnace heat persists across save and reinstall");
    }

    private RecipeThreadTask trial(RecipeThreadProcessingLogic logic, RecipeMap<?> map, ItemStack input) {
        logic.clear();
        logic.setMachine(machine)
            .setRecipeMap(map)
            .setAvailableVoltage(machine.getMaxInputVoltage())
            .setAvailableAmperage(2)
            .setMaxParallel(1)
            .setBatchSize(1)
            .setVoidProtection(false, false)
            .setInputItems(input)
            .setInputFluids();
        logic.prepareRecipe(machine.getMaxInputEu());
        try {
            var result = logic.process();
            require(
                result.wasSuccessful(),
                "trial " + map.unlocalizedName
                    + " "
                    + result.getID()
                    + " x"
                    + logic.getCurrentParallels()
                    + " "
                    + logic.getDuration()
                    + "t "
                    + logic.getCalculatedEut()
                    + " EU/t");
            return logic.createThreadTask(0);
        } finally {
            logic.finishRecipe();
        }
    }

    private void testBulkPacking() {
        var bench = machine.bench();
        var controller = stack(GTNRMachineID.UniversalJointFactory.id);
        bench.setStackInSlot(OrbitalPackingInventory.MACHINE, controller);
        var bill = machine.requiredMaterials(1);
        int total = bill.stream()
            .mapToInt(i -> i.stackSize)
            .sum();
        var disk = AEApi.instance()
            .definitions()
            .items()
            .cell64k()
            .maybeStack(1)
            .get();
        var storage = cell(disk);
        for (var block : bill) {
            require(
                storage.injectItems(AEItemStack.create(block.copy()), Actionable.MODULATE, new BaseActionSource())
                    == null,
                "fill cell " + block);
        }
        bench.setStackInSlot(OrbitalPackingInventory.DISK, disk);
        require(!perform(Operation.PACK), "requires blank carrier");
        machine.setInventorySlotContents(machine.getControllerSlotIndex(), new ItemStack(ItemLoader.sealedMachine));
        require(perform(Operation.PACK), "pack large structure from disk");
        ItemStack filled = bench.getStackInSlot(OrbitalPackingInventory.OUTPUT);
        require(
            MachinePackage.paidCount(filled) == total && cell(bench.getStackInSlot(OrbitalPackingInventory.DISK))
                .getAvailableItems(
                    AEApi.instance()
                        .storage()
                        .createItemList())
                .isEmpty(),
            "disk debited exactly " + total);
        var saved = new NBTTagCompound();
        machine.saveNBTData(saved);
        var restored = new OrbitalPackingInventory(() -> {});
        restored.load(saved);
        require(
            ItemStack.areItemStacksEqual(filled, restored.getStackInSlot(OrbitalPackingInventory.OUTPUT)),
            "persisted workbench result");
        var empty = bench.getStackInSlot(OrbitalPackingInventory.DISK);
        bench.setStackInSlot(OrbitalPackingInventory.OUTPUT, null);
        machine.setInventorySlotContents(machine.getControllerSlotIndex(), filled);
        bench.setStackInSlot(
            OrbitalPackingInventory.DISK,
            AEApi.instance()
                .definitions()
                .items()
                .cell1k()
                .maybeStack(1)
                .get());
        require(
            !perform(Operation.UNPACK) && ItemStack.areItemStacksEqual(filled, machine.getControllerSlot())
                && cell(bench.getStackInSlot(OrbitalPackingInventory.DISK)).getAvailableItems(
                    AEApi.instance()
                        .storage()
                        .createItemList())
                    .isEmpty(),
            "undersized cell leaves carrier and disk untouched");
        bench.setStackInSlot(OrbitalPackingInventory.DISK, empty);
        require(perform(Operation.UNPACK), "unload to original cell");
        var returned = cell(bench.getStackInSlot(OrbitalPackingInventory.DISK)).getAvailableItems(
            AEApi.instance()
                .storage()
                .createItemList());
        require(
            bill.stream()
                .allMatch(
                    block -> returned.findPrecise(AEItemStack.create(block))
                        .getStackSize() == block.stackSize),
            "all disk materials refunded");
        clearBench();
    }

    private boolean perform(Operation operation) {
        var result = machine.manageMachine(operation, 1);
        report.append(operation + " " + result + "\n");
        return result == Result.OK;
    }

    private void loadInputs(int id, int amount) {
        var machineStack = stack(id);
        machineStack.stackSize = amount;
        machine.setInventorySlotContents(machine.getControllerSlotIndex(), new ItemStack(ItemLoader.sealedMachine));
        machine.bench()
            .setStackInSlot(OrbitalPackingInventory.MACHINE, machineStack);
        int slot = OrbitalPackingInventory.MATERIAL;
        for (var part : machine.requiredMaterials(1)) {
            var stack = part.copy();
            stack.stackSize *= amount;
            while (stack.stackSize > 0) {
                if (slot >= OrbitalPackingInventory.OUTPUT) throw new AssertionError("too many loose materials");
                machine.bench()
                    .setStackInSlot(slot++, stack.splitStack(Math.min(stack.stackSize, stack.getMaxStackSize())));
            }
        }
    }

    private void install(int id) {
        loadInputs(id, 1);
        require(perform(Operation.PACK) && perform(Operation.INSTALL), "paid and installed " + id);
    }

    private void checkLargeOrder() {
        var map = GTNRRecipeMaps.ORBITAL_LINES;
        var qgp = map.getAllRecipes()
            .stream()
            .filter(
                recipe -> recipe.getMetadata(PlatinumProcessingRecipes.STAGES)
                    .title()
                    .endsWith(".quark_gluon_plasma"))
            .findFirst()
            .orElseThrow();
        var encoded = pattern(qgp, map);
        hatch.onPatternChange(3, encoded);
        var slots = hatch.inventories();
        while (slots.hasNext()) {
            var slot = slots.next();
            var details = slot.getPatternDetails();
            if (details == null || !ItemStack.areItemStackTagsEqual(details.getPattern(), encoded)) continue;
            var input = details.getAEInputs();
            int expected = (int) Arrays.stream(qgp.mInputs)
                .filter(i -> i.stackSize > 0)
                .count() + qgp.mFluidInputs.length;
            require(input.length == expected && expected > 64, "one QGP pattern contains all " + expected + " inputs");
            var delivery = new MEInventoryCrafting(new ContainerNull(), input.length, 1);
            for (int i = 0; i < input.length; i++) delivery.setInventorySlotContents(i, input[i].copy());
            require(hatch.pushPattern(details, delivery), "accepted one complete QGP order");
            var items = slot.getItemInputs();
            var fluids = slot.getFluidInputs();
            require(
                map.findRecipeQuery()
                    .items(items)
                    .fluids(fluids)
                    .findAll()
                    .anyMatch(recipe -> recipe == qgp),
                "complete QGP order resolves against the registered recipe");
            require(
                map.findRecipeQuery()
                    .items(Arrays.copyOf(items, items.length - 1))
                    .fluids(fluids)
                    .findAll()
                    .noneMatch(recipe -> recipe == qgp),
                "missing one QGP material prevents processing");
            return;
        }
        throw new AssertionError("missing large pattern on cross-recipe hatch");
    }

    private void push() {
        var patterns = hatch.inventories();
        int count = 0;
        while (patterns.hasNext()) {
            var details = patterns.next()
                .getPatternDetails();
            var input = details.getAEInputs();
            var delivery = new MEInventoryCrafting(new ContainerNull(), input.length, 1);
            for (int i = 0; i < input.length; i++)
                if (input[i] != null) delivery.setInventorySlotContents(i, input[i].copy());
            require(
                hatch.pushPattern(details, delivery),
                "AE accepted order " + PatternRecipeMap.name(details.getPattern()));
            count++;
        }
        require(count == 3, "all three orders delivered");
    }

    private List<int[]> structurePorts() {
        String[][] shape = MultiblockStructureLoader.load("orbital_ring");
        var ports = new ArrayList<int[]>();
        for (int depth = 0; depth < shape[0].length; depth++) {
            for (int row = shape.length - 1; row >= 0; row--) {
                String line = shape[row][depth];
                for (int col = 0; col < line.length(); col++) {
                    char symbol = line.charAt(col);
                    if (symbol != 'H') continue;
                    var pos = new int[3];
                    machine.getExtendedFacing()
                        .getWorldOffset(new int[] { col - 76, row - 86, depth - 27 }, pos);
                    ports.add(pos);
                }
            }
        }
        require(ports.size() == 32, "structure has enough physical ports");
        return ports;
    }

    private static BaseMetaTileEntity place(World world, int[] position, int id) {
        int x = position[0], y = Y + position[1], z = position[2];
        world.setBlock(x, y, z, GregTechAPI.sBlockMachines, 0, 3);
        var block = (BaseMetaTileEntity) world.getTileEntity(x, y, z);
        block.setInitialValuesAsNBT(null, (short) id);
        block.setFrontFacing(ForgeDirection.NORTH);
        return block;
    }

    @SubscribeEvent
    public void render(TickEvent.RenderTickEvent event) {
        if (!ready || done || event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getMinecraft();
        if (captured) {
            if (sealedForNEI != null && NEIClientConfig.isLoaded() && ++frames >= 28) {
                frames = 0;
                try {
                    checkNEI(mc);
                } catch (Throwable failure) {
                    finish(failure);
                }
            }
            return;
        }
        if (!(mc.currentScreen instanceof GuiContainerWrapper gui) || ++frames < 35) return;
        frames = 0;
        try {
            var main = gui.getScreen()
                .getMainPanel();
            if (stage == 4 && !checkChannelControls(mc, gui)) return;
            var names = new String[] { "overview", "modules", "pools", "lines", "materials", "packed" };
            if (stage < names.length) capture(mc, names[stage]);
            if (stage == 1) {
                var slot = slot(main, "orbitalModule0");
                require(
                    MachinePackage.sealed(slot.getStack()) && !slot.canTakeStack(mc.thePlayer),
                    "running module shown and locked");
            }
            if (stage < 3) {
                var tab = (PageButton) find(main, "orbitalTab" + (stage + 1));
                require(tab != null, "right-hand tab " + (stage + 1));
                tab.onMousePressed(0);
                require(tab.isActive(), "tab activation " + (stage + 1));
            } else if (stage == 3) {
                var button = (ButtonWidget<?>) find(main, "orbitalChannels");
                require(button.isEnabled(), "component assembly line exposes the structure parameters");
                button.onMousePressed(0);
                require(
                    ((PageButton) find(main, "orbitalTab4")).isActive(),
                    "parameter button opens the live material list");
            } else if (stage == 4) {
                var packButton = (ButtonWidget<?>) find(main, "gtnr.orbital.pack");
                require(packButton != null, "pack action visible in main panel");
                packButton.onMousePressed(0);
            } else if (stage == 5) {
                ((PageButton) find(main, "orbitalTab1")).onMousePressed(0);
            } else if (stage == 6) {
                var output = slot(main, "orbitalOutput");
                require(
                    MachinePackage.quantity(output.getStack()) == 2,
                    "result slot holds two reactors in one module");
                click(mc, output);
            } else if (stage == 7) {
                var target = slot(main, "orbitalModule17");
                require(
                    target.isItemValid(mc.thePlayer.inventory.getItemStack()) && target.getSlotStackLimit() == 1,
                    "empty real module slot accepts the carrier and limits it to one item");
                click(mc, target);
            } else if (stage == 8) {
                require(
                    mc.thePlayer.inventory.getItemStack() == null
                        && MachinePackage.quantity(slot(main, "orbitalModule17").getStack()) == 2,
                    "real slot displays packed batch");
                inserted = true;
                capture(mc, "rack");
                ((ButtonWidget<?>) find(main, "orbitalModuleNext")).onMousePressed(0);
            } else if (stage == 9) {
                require(
                    !slot(main, "orbitalModule0").getHasStack() && !slot(main, "orbitalModule17").getHasStack(),
                    "next module page has free slots");
                ((ButtonWidget<?>) find(main, "orbitalModulePrev")).onMousePressed(0);
            } else if (stage == 10) {
                var target = slot(main, "orbitalModule1");
                if (!unlocked || !target.canTakeStack(mc.thePlayer)) return;
                require(
                    MachinePackage.quantity(slot(main, "orbitalModule17").getStack()) == 2,
                    "page return restores visible modules");
                click(mc, target);
            } else if (stage == 11) {
                require(
                    MachinePackage.sealed(mc.thePlayer.inventory.getItemStack())
                        && !slot(main, "orbitalModule1").getHasStack(),
                    "module picked up by player");
                click(mc, slot(main, "orbitalCarrier"));
            } else {
                capture(mc, "removed");
                captured = true;
            }
            stage++;
        } catch (Throwable t) {
            finish(t);
        }
    }

    private boolean checkChannelControls(Minecraft mc, GuiContainerWrapper gui) {
        var main = gui.getScreen()
            .getMainPanel();
        if (channelStep >= 4) {
            if (restorePackingInputs) return false;
            var raw = slot(main, "orbitalMachine").getStack();
            return raw != null && raw.getItemDamage() == REACTOR;
        }
        var controller = stack(32026);
        var plan = MachinePackage.inspect(controller, 1);
        int glass = plan.channelNames()
            .indexOf("glass");
        int casing = plan.channelNames()
            .indexOf("component_casing");
        var glassSlider = (SliderWidget) find(main, "orbitalChannelSlider" + glass);
        var casingSlider = (SliderWidget) find(main, "orbitalChannelSlider" + casing);
        switch (channelStep++) {
            case 0 -> {
                require(
                    glassSlider != null && casingSlider != null && glassSlider.isEnabled() && casingSlider.isEnabled(),
                    "independent glass and component casing controls visible");
                glassSlider.setValue(3, true);
            }
            case 1 -> {
                require(
                    glassSlider.getSliderValue() == 3 && casingSlider.getSliderValue() == 0,
                    "glass control leaves component casing unset");
                var plus = (ButtonWidget<?>) find(main, "orbitalChannelPlus" + casing);
                plus.onMousePressed(0);
                plus.onMousePressed(0);
            }
            case 2 -> {
                require(
                    glassSlider.getSliderValue() == 3 && casingSlider.getSliderValue() == 2,
                    "casing control preserves selected glass");
                var expected = MachinePackage.inspect(
                    controller,
                    1,
                    java.util.Map.of(
                        "glass",
                        plan.channelMinimum("glass") + 2,
                        "component_casing",
                        plan.channelMinimum("component_casing") + 1));
                var bill = (GenericListSyncHandler<?>) gui.getScreen()
                    .getSyncManager()
                    .getMainPSM()
                    .findSyncHandlerNullable("orbitalBill", 0);
                var parts = expected.missing(null);
                require(
                    parts.size() == bill.getValue()
                        .size() && parts.stream()
                            .allMatch(
                                part -> bill.getValue()
                                    .stream()
                                    .anyMatch(item -> ItemStack.areItemStacksEqual(part, (ItemStack) item))),
                    "live client bill matches both selected parameters");
                capture(mc, "channels");
                ((ButtonWidget<?>) find(main, "orbitalChannelReset")).onMousePressed(0);
            }
            case 3 -> {
                require(
                    glassSlider.getSliderValue() == 0 && casingSlider.getSliderValue() == 0,
                    "reset restores both projector defaults");
                restorePackingInputs = true;
            }
        }
        return false;
    }

    private void checkNEI(Minecraft mc) {
        switch (neiStep++) {
            case 0 -> {
                long start = System.nanoTime();
                var handler = openPacking(
                    mc,
                    new ItemStack(ItemLoader.sealedMachine),
                    false,
                    GTNRMachineID.UniversalJointFactory.id);
                report.append(
                    "client catalogue " + handler.numRecipes()
                        + " in "
                        + (System.nanoTime() - start) / 1000000
                        + " ms\n");
                require(
                    handler.numRecipes() == catalogueSize,
                    "NEI catalogue matches machine inspection: " + catalogueSize);
                require(
                    handler.arecipes.stream()
                        .noneMatch(
                            c -> MachinePackage.controller(c.getResult().item)
                                .getItemDamage() == 15533),
                    "no combustion engine in NEI packing catalogue");
                require(
                    GuiRecipeTab.getHandlerInfo(handler)
                        .getHandlerName()
                        .equals(OrbitalPackingHandler.ID),
                    "registered NEI tab and layout");
            }
            case 1 -> {
                capture(mc, "nei-catalogue");
                SliderEvent.search(stack(GTNRMachineID.UniversalJointFactory.id).getDisplayName());
            }
            case 2 -> {
                var filtered = (GuiRecipe<?>) mc.currentScreen;
                var packing = (OrbitalPackingHandler) filtered.getHandler();
                int row = filtered.getRecipeIndices()
                    .get(0);
                require(
                    filtered.getFilteredRecipes()
                        .size() < catalogueSize
                        && MachinePackage.controller(packing.getResultStack(row).item)
                            .getItemDamage() == GTNRMachineID.UniversalJointFactory.id,
                    "NEI search selects factory");
                var control = new SliderEvent(filtered, OrbitalPackingFrontend.COUNT_Y);
                require(
                    packing.mouseScrolled(control, 1, row)
                        && MachinePackage.quantity(packing.getResultStack(row).item) == 2
                        && filtered.getFilteredRecipes()
                            .size() < catalogueSize
                        && filtered.getRecipeIndices()
                            .contains(row),
                    "count update preserves NEI search and selection");
            }
            case 3 -> {
                capture(mc, "nei-filtered");
                var handler = openPacking(
                    mc,
                    stack(GTNRMachineID.MegaElectricBlastFurnace.id),
                    false,
                    GTNRMachineID.MegaElectricBlastFurnace.id);
                require(handler.numRecipes() == 1, "controller U opens its own structure");
                require(MachinePackage.displayOnly(handler.getResultStack(0).item), "NEI output is preview only");
                var gui = (GuiRecipe<?>) mc.currentScreen;
                var event = new SliderEvent(gui, OrbitalPackingFrontend.STRUCTURE_Y);
                for (int i = 0; i < 3; i++)
                    require(handler.mouseScrolled(event, 1, 0), "structure parameter scroll " + i);
                require(
                    handler.mouseScrolled(new SliderEvent(gui, OrbitalPackingFrontend.COUNT_Y), 1, 0),
                    "batch scroll");
                var preview = handler.getResultStack(0).item;
                require(
                    MachinePackage.size(preview) == 4 && MachinePackage.quantity(preview) == 2,
                    "preview records setting 4 and two machines");
                var design = MachinePackage.inspect(stack(GTNRMachineID.MegaElectricBlastFurnace.id), 4);
                require(!design.complete(preview), "preview cannot be installed");
                var emptyBench = new OrbitalPackingInventory(() -> {});
                require(
                    emptyBench.process(preview, null, true) != Result.OK
                        && emptyBench.getStackInSlot(OrbitalPackingInventory.MACHINE) == null,
                    "cannot recover a controller from preview");
                var parts = handler.getIngredientStacks(0);
                require(
                    parts.get(1).item.stackSize == 2 && design.missing(null)
                        .stream()
                        .allMatch(
                            expected -> parts.stream()
                                .skip(2)
                                .anyMatch(
                                    slot -> slot.item.isItemEqual(expected)
                                        && slot.item.stackSize == expected.stackSize * 2)),
                    "every scaled ingredient matches the packing bench");
            }
            case 4 -> {
                capture(mc, "nei-setting");
                var handler = openPacking(mc, sealedForNEI, true, REACTOR);
                require(
                    !handler.mouseScrolled(
                        new SliderEvent((GuiRecipe<?>) mc.currentScreen, OrbitalPackingFrontend.COUNT_Y),
                        1,
                        0),
                    "a paid module's original batch is read-only");
                require(
                    ItemStack.areItemStacksEqual(handler.getResultStack(0).item, sealedForNEI),
                    "R on filled module preserves original batch NBT");
                require(
                    handler.getIngredientStacks(0)
                        .stream()
                        .skip(2)
                        .mapToInt(slot -> slot.item.stackSize)
                        .sum() == MachinePackage.paidCount(sealedForNEI) * 2,
                    "R shows original exact paid bill");
            }
            case 5 -> {
                capture(mc, "nei-original");
                var handler = openPacking(mc, sealedForNEI, false, REACTOR);
                require(
                    !MachinePackage.sealed(handler.getResultStack(0).item) && handler.getOtherStacks(0)
                        .get(0).item.stackSize == 2,
                    "U on filled module shows unloading return");
            }
            case 6 -> {
                capture(mc, "nei-unpack");
                var handler = openPacking(mc, stack(GTNRMachineID.OrbitalRing.id), false, COMPRESSOR);
                require(handler.numRecipes() == catalogueSize, "Orbital Ring catalyst opens all modules");
                checkLineTabs((GuiRecipe<?>) mc.currentScreen, "controller U");
            }
            case 7 -> {
                capture(mc, "nei-single");
                int assembly = gregtech.api.enums.MetaTileEntityIDs.ComponentAssemblyLine.ID;
                openPacking(mc, stack(assembly), false, assembly);
            }
            case 8 -> {
                capture(mc, "nei-assembly-default");
                checkAssemblyChannels((GuiRecipe<?>) mc.currentScreen);
            }
            case 9 -> {
                capture(mc, "nei-assembly-channels");
                var gui = (GuiRecipe<?>) mc.currentScreen;
                var handler = (OrbitalPackingHandler) gui.getHandler();
                var configured = MachinePackage.inspect(handler.getResultStack(0).item, 1);
                require(
                    handler.mouseClicked(channelControl(gui, configured, "glass"), 1, 0)
                        && MachinePackage.channelValues(handler.getResultStack(0).item)
                            .equals(
                                java.util.Map.of(
                                    "component_casing",
                                    configured.channelValues()
                                        .get("component_casing"))),
                    "right-click resets only glass");
                require(
                    GuiCraftingRecipe.openRecipeGui(GTNRRecipeMaps.ORBITAL_LINES.unlocalizedName),
                    "NEI opened orbital production lines");
                var lines = (GuiRecipe<?>) mc.currentScreen;
                checkLineTabs(lines, "map lookup");
                var water = lineTab(lines, "purified_water");
                require(water.numRecipes() == 8, "all eight water grades share one tab");
                for (int grade = 1; grade <= 8; grade++) {
                    var recipe = ((CachedDefaultRecipe) water.arecipes.get(grade - 1)).mRecipe;
                    require(
                        recipe.getMetadata(PlatinumProcessingRecipes.STAGES)
                            .title()
                            .equals("gtnr.orbital.preset.purified_water_" + grade),
                        "water grades in order " + grade);
                }
                openLine(lines, water, 7);
            }
            case 10 -> {
                capture(mc, "nei-lines-water");
                var gui = (GuiRecipe<?>) mc.currentScreen;
                openLine(gui, lineTab(gui, "naquadah_fuel"), 0);
            }
            case 11 -> {
                capture(mc, "nei-lines-fuel");
                selectLine((GuiRecipe<?>) mc.currentScreen, false);
            }
            case 12 -> {
                capture(mc, "nei-lines-large");
                scrollLine((GuiRecipe<?>) mc.currentScreen);
            }
            case 13 -> {
                capture(mc, "nei-lines-scrolled");
                selectLine((GuiRecipe<?>) mc.currentScreen, true);
            }
            case 14 -> {
                capture(mc, "nei-lines-fluid");
                require(
                    GuiCraftingRecipe.openRecipeGui("item", Materials.Kevlar.getPlates(1)),
                    "NEI opened Kevlar output");
                var gui = (GuiRecipe<?>) mc.currentScreen;
                var kevlar = lineTab(gui, "kevlar");
                require(lineTabs(gui).size() == 1 && kevlar.numRecipes() > 0, "R opens only the matching orbital line");
                openLine(gui, kevlar, 0);
            }
            default -> {
                capture(mc, "nei-lines-kevlar");
                finish(null);
            }
        }
    }

    private SliderEvent channelControl(GuiRecipe<?> gui, MachinePackage plan, String name) {
        int index = plan.channelNames()
            .indexOf(name);
        require(index >= 0, "NEI exposes " + name);
        return new SliderEvent(
            gui,
            OrbitalPackingFrontend.CHANNEL_Y
                + index * (OrbitalPackingFrontend.COUNT_Y - OrbitalPackingFrontend.STRUCTURE_Y));
    }

    private void checkAssemblyChannels(GuiRecipe<?> gui) {
        var handler = (OrbitalPackingHandler) gui.getHandler();
        var original = MachinePackage.inspect(handler.getResultStack(0).item, 1);
        require(
            original.channelValues()
                .isEmpty(),
            "assembly channels start unset");
        require(handler.mouseClicked(channelControl(gui, original, "glass"), 0, 0), "adjust glass by slider");
        var glass = MachinePackage.inspect(handler.getResultStack(0).item, 1);
        require(
            glass.channelValues()
                .keySet()
                .equals(java.util.Set.of("glass")) && glass.glassTier() > original.glassTier()
                && assemblyPart(original, 43).isItemEqual(assemblyPart(glass, 43)),
            "glass tier changes without altering the 43 component casings");
        var casing = channelControl(gui, glass, "component_casing");
        require(
            handler.mouseScrolled(casing, 1, 0) && handler.mouseScrolled(casing, 1, 0),
            "independent casing wheel control");
        var preview = handler.getResultStack(0).item;
        var selected = MachinePackage.inspect(preview, 1);
        require(
            MachinePackage.displayOnly(preview) && MachinePackage.size(preview) == 1
                && MachinePackage.channelValues(preview)
                    .equals(
                        java.util.Map.of(
                            "glass",
                            glass.channelValues()
                                .get("glass"),
                            "component_casing",
                            glass.channelMinimum("component_casing") + 1)),
            "preview NBT persists both overrides on the default structure");
        require(
            assemblyPart(selected, 280).isItemEqual(assemblyPart(glass, 280))
                && !assemblyPart(selected, 43).isItemEqual(assemblyPart(glass, 43)),
            "new component casings preserve all 280 selected glass blocks");
        var bill = handler.getIngredientStacks(0);
        require(
            bill.size() == selected.missing(null)
                .size() + 2 && selected.missing(null)
                    .stream()
                    .allMatch(
                        expected -> bill.stream()
                            .skip(2)
                            .anyMatch(part -> ItemStack.areItemStacksEqual(part.item, expected))),
            "NEI displays the exact bill from preview NBT");
    }

    private static ItemStack assemblyPart(MachinePackage plan, int count) {
        return plan.missing(null)
            .stream()
            .filter(stack -> stack.stackSize == count)
            .findFirst()
            .orElseThrow(() -> new AssertionError("missing assembly material count " + count));
    }

    private static List<GTNEIDefaultHandler> lineTabs(GuiRecipe<?> gui) {
        return gui.currenthandlers.stream()
            .filter(GTNEIDefaultHandler.class::isInstance)
            .map(GTNEIDefaultHandler.class::cast)
            .filter(handler -> handler.getRecipeMap() == GTNRRecipeMaps.ORBITAL_LINES)
            .toList();
    }

    private static GTNEIDefaultHandler lineTab(GuiRecipe<?> gui, String page) {
        return lineTabs(gui).stream()
            .filter(
                h -> h.getOverlayIdentifier()
                    .equals("gtnr.recipe.orbital_lines." + page))
            .findFirst()
            .orElseThrow(() -> new AssertionError("missing orbital page " + page));
    }

    private void checkLineTabs(GuiRecipe<?> gui, String source) {
        var map = GTNRRecipeMaps.ORBITAL_LINES;
        var seen = Collections.newSetFromMap(new IdentityHashMap<GTRecipe, Boolean>());
        var names = new HashSet<String>();
        int last = -1;
        for (var page : lineTabs(gui)) {
            String id = page.getOverlayIdentifier();
            int position = GTNRRecipeMaps.ORBITAL_LINE_CATEGORIES.orderOf(id);
            if (position <= last) throw new AssertionError("unexpected tab order at " + id);
            last = position;
            var info = GuiRecipeTab.getHandlerInfo(page);
            var icon = info.getItemStack();
            report.append(
                source + " "
                    + id
                    + " ("
                    + page.getRecipeTabName()
                    + ") x"
                    + page.numRecipes()
                    + " icon "
                    + (icon == null ? "none" : icon.getDisplayName())
                    + "\n");
            require(
                page.numRecipes() > 0 && names.add(id)
                    && !id.equals(map.unlocalizedName)
                    && !page.getRecipeTabName()
                        .equals(id)
                    && icon != null
                    && PatternRecipeMap.nameForImport(page.getRecipeMap())
                        .equals(map.unlocalizedName),
                source + " exposes " + id);
            for (int i = 0; i < page.numRecipes(); i++) {
                var recipe = ((CachedDefaultRecipe) page.arecipes.get(i)).mRecipe;
                if (!seen.add(recipe) || !id.equals(recipe.getRecipeCategory().unlocalizedName))
                    throw new AssertionError("duplicate or wrong tab " + id);
                checkLineTransfer(page, i);
            }
        }
        require(
            seen.size() == map.getAllRecipes()
                .size() && seen.containsAll(map.getAllRecipes()),
            source + " includes all " + seen.size() + " variants exactly once across " + names.size() + " tabs");
    }

    private void openLine(GuiRecipe<?> gui, GTNEIDefaultHandler handler, int target) {
        gui.openTargetRecipe(RecipeId.of(handler, target));
        require(
            gui.getHandler() == handler && gui.getRecipeIndices()
                .contains(target),
            "switched to " + handler.getOverlayIdentifier());
        checkLineTransfer(handler, target);
    }

    private void selectLine(GuiRecipe<?> gui, boolean fluidOnly) {
        GTNEIDefaultHandler selected = null;
        int target = -1, largest = -1;
        for (var handler : lineTabs(gui)) {
            for (int i = 0; i < handler.numRecipes(); i++) {
                var cached = (CachedDefaultRecipe) handler.arecipes.get(i);
                var recipe = cached.mRecipe;
                if (fluidOnly) {
                    if (recipe.mInputs.length != 0 || recipe.mOutputs.length != 0
                        || recipe.mFluidInputs.length == 0
                        || recipe.mFluidOutputs.length == 0) continue;
                } else {
                    if (cached.getScrollAreas()
                        .isEmpty()) continue;
                }
                int size = cached.mInputs.size() + cached.mOutputs.size();
                if (size > largest) {
                    largest = size;
                    target = i;
                    selected = handler;
                }
            }
        }
        String type = fluidOnly ? "fluid-only" : "scrollable";
        require(target >= 0, "found a " + type + " production line");
        openLine(gui, selected, target);
        report.append("Largest " + type + " recipe has " + largest + " stacks\n");
    }

    private static void checkLineTransfer(GTNEIDefaultHandler handler, int index) {
        var recipe = ((CachedDefaultRecipe) handler.arecipes.get(index)).mRecipe;
        var in = handler.getIngredientStacks(index);
        var out = handler.getResultStacks(index);
        if (in.size() != recipe.mInputs.length + recipe.mFluidInputs.length
            || out.size() != recipe.mOutputs.length + recipe.mFluidOutputs.length)
            throw new AssertionError("incomplete NEI transfer for orbital line " + index);
        for (var stack : recipe.mOutputs) {
            if (out.stream()
                .noneMatch(p -> ItemStack.areItemStacksEqual(stack, p.item)))
                throw new AssertionError("wrong NEI item yield for orbital line " + index + " " + stack);
        }
        for (var stack : recipe.mFluidOutputs) {
            if (out.stream()
                .map(p -> StackInfo.getFluid(p.item))
                .noneMatch(fluid -> fluid != null && stack.isFluidEqual(fluid) && stack.amount == fluid.amount))
                throw new AssertionError("wrong NEI fluid yield for orbital line " + index + " " + stack);
        }
    }

    private void scrollLine(GuiRecipe<?> gui) {
        var handler = (GTNEIDefaultHandler) gui.getHandler();
        int index = gui.getRecipeIndices()
            .get(0);
        var cached = (CachedDefaultRecipe) handler.arecipes.get(index);
        var stacks = new ArrayList<PositionedStack>(handler.getIngredientStacks(index));
        stacks.addAll(handler.getResultStacks(index));
        var hidden = stacks.stream()
            .filter(p -> !NEIScrollArea.isShown(p))
            .toList();
        require(!hidden.isEmpty(), "off-screen stacks retained in the same NEI recipe");
        for (var area : cached.getScrollAreas()) {
            require(
                stacks.stream()
                    .anyMatch(p -> area.onMouseWheel(-1, p.relx, p.rely)),
                "GT scroll area accepted mouse wheel input");
        }
        require(
            hidden.stream()
                .anyMatch(NEIScrollArea::isShown),
            "scroll exposes hidden stacks");
        checkLineTransfer(handler, index);
        require(
            stacks.size() == handler.getIngredientStacks(index)
                .size()
                + handler.getResultStacks(index)
                    .size(),
            "scrolling preserves the entire one-pattern transfer");
    }

    private OrbitalPackingHandler openPacking(Minecraft mc, ItemStack stack, boolean recipe, int id) {
        require(
            recipe ? GuiCraftingRecipe.openRecipeGui("item", stack) : GuiUsageRecipe.openRecipeGui("item", stack),
            "NEI opened " + (recipe ? "R" : "U") + " query");
        var gui = (GuiRecipe<?>) mc.currentScreen;
        var handler = gui.currenthandlers.stream()
            .filter(OrbitalPackingHandler.class::isInstance)
            .map(OrbitalPackingHandler.class::cast)
            .findFirst()
            .orElseThrow(() -> new AssertionError("missing orbital tab for " + stack));
        int target = 0;
        if (handler.numRecipes() > 1) {
            while (target < handler.numRecipes() && MachinePackage.controller(handler.getResultStack(target).item)
                .getItemDamage() != id) target++;
            require(target < handler.numRecipes(), "found machine in NEI " + id);
        }
        gui.openTargetRecipe(RecipeId.of(handler, target));
        require(
            gui.getHandler() == handler && gui.getRecipeIndices()
                .contains(target),
            "selected NEI orbital tab " + id);
        return handler;
    }

    private static final class SliderEvent extends GuiRecipe<IRecipeHandler> {

        private final GuiRecipe<?> gui;
        private final int row;

        SliderEvent(GuiRecipe<?> gui, int row) {
            super(gui);
            this.gui = gui;
            this.row = row;
        }

        static void search(String name) {
            searchField.setVisible(true);
            searchField.setText(name);
        }

        @Override
        public List<Integer> getFilteredRecipes() {
            return gui.getFilteredRecipes();
        }

        @Override
        public Point getRecipeMousePosition(int recipe) {
            return new Point(100, row + 5);
        }

        @Override
        public ArrayList<IRecipeHandler> getCurrentRecipeHandlers() {
            return new ArrayList<>(gui.currenthandlers);
        }

        @Override
        public void forceRefreshPage() {
            gui.forceRefreshPage();
        }
    }

    private static void capture(Minecraft mc, String name) {
        ScreenShotHelper.saveScreenshot(
            new File("."),
            "orbital-" + name + ".png",
            mc.displayWidth,
            mc.displayHeight,
            mc.getFramebuffer());
    }

    private static ModularSlot slot(IWidget root, String name) {
        return ((ItemSlot) find(root, name)).getSlot();
    }

    private static void click(Minecraft mc, ModularSlot slot) {
        mc.playerController.windowClick(mc.thePlayer.openContainer.windowId, slot.slotNumber, 0, 0, mc.thePlayer);
    }

    private void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
        System.out.println("[orbital] " + message);
        report.append("PASS " + message + "\n");
    }

    private static IWidget find(IWidget widget, String name) {
        if (name.equals(widget.getName())) return widget;
        for (IWidget child : widget.getChildren()) {
            var found = find(child, name);
            if (found != null) return found;
        }
        return null;
    }

    @SubscribeEvent
    public void client(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getMinecraft();
        if (done) {
            mc.shutdown();
            return;
        }
        try {
            if (!launched && mc.currentScreen != null
                && (mc.currentScreen instanceof GuiMainMenu || mc.currentScreen.getClass()
                    .getSimpleName()
                    .equals("GSGuiMainMenu"))) {
                launched = true;
                mc.gameSettings.fovSetting = 46;
                mc.gameSettings.renderDistanceChunks = 8;
                mc.gameSettings.clouds = false;

                report.append("starting isolated flat test, " + mc.displayWidth + "x" + mc.displayHeight + "\n");
                mc.launchIntegratedServer(
                    "orbital-qa-" + System.currentTimeMillis(),
                    "Orbital QA",
                    new WorldSettings(4L, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT)
                        .func_82750_a("2;7,2x1,159:15;1;"));
            }
            if (!launched) return;

            if (++ticks > 7200) throw new AssertionError("timeout");
        } catch (Throwable t) {
            finish(t);
        }
    }

    private synchronized void finish(Throwable error) {
        if (done) return;
        try {
            var trace = new StringWriter();
            if (error != null) error.printStackTrace(new PrintWriter(trace));
            Files.writeString(Path.of("verification-report.txt"), report + trace.toString());
            Files.writeString(Path.of("result.txt"), error == null ? "PASS" : trace.toString());
        } catch (Exception failure) {
            throw new RuntimeException(failure);
        }
        done = true;
    }
}
