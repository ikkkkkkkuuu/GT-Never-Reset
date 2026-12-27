package com.xyp.gtneverreset.qa;

import static gregtech.api.util.GTRecipeConstants.COIL_HEAT;

import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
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
import com.cleanroommc.modularui.widget.ScrollWidget;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.FluidDisplayWidget;
import com.cleanroommc.modularui.widgets.PageButton;
import com.cleanroommc.modularui.widgets.TextWidget;
import com.xyp.gtneverreset.common.machine.hatch.CrossRecipeMEPatternBuffer;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.machine.multiblock.OrbitalRingController;
import com.xyp.gtneverreset.common.machine.multiblock.OrbitalRingMilestones.Milestone;
import com.xyp.gtneverreset.common.machine.multiblock.OrbitalRingMilestones.Upgrade;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.common.recipe.gtneverreset.OrbitalMoltenRecipes;
import com.xyp.gtneverreset.mixins.late.gregtech.MultiblockProcessingAccessor;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import appeng.api.AEApi;
import appeng.container.ContainerNull;
import appeng.tile.networking.TileCreativeEnergyCell;
import appeng.util.inv.MEInventoryCrafting;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import codechicken.nei.NEIClientConfig;
import codechicken.nei.recipe.GuiRecipe;
import codechicken.nei.recipe.GuiUsageRecipe;
import codechicken.nei.recipe.Recipe.RecipeId;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchOutput;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gregtech.api.util.shutdown.ShutDownReasonRegistry;
import gregtech.common.misc.WirelessNetworkManager;
import gregtech.nei.GTNEIDefaultHandler;

@Mod(
    modid = "gtnrorbitalringqa",
    name = "Orbital Ring QA",
    version = "1",
    dependencies = "required-after:gtneverreset;required-after:structurelib")
public final class OrbitalRingChecks {

    private static final int Y = 10;
    private final StringBuilder report = new StringBuilder();
    private volatile boolean opened, ready, done, purchased;
    private volatile boolean clicked;
    private boolean launched;
    private int ticks, frames, serverTicks;
    private volatile int stage;
    private int pausedAt = -1;
    private long cost;
    private int duration;
    private OrbitalRingController machine;
    private BaseMetaTileEntity tile;
    private CrossRecipeMEPatternBuffer hatch;
    private MTEHatchOutput output;
    private TileCreativeEnergyCell aePower;
    private GTRecipe order, stressOrder;
    private BaseMetaTileEntity inputBus;
    private boolean startedBaseLoad;
    private volatile boolean loaded;
    private int stressStart;
    private BigInteger balanceBeforeTick;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @Mod.EventHandler
    public void fixtures(FMLPostInitializationEvent event) {
        // The fixtures exist only on this test classpath. GTNR converts these in loadComplete.
        GTValues.RA.stdBuilder()
            .itemInputs(new ItemStack(Items.firework_charge))
            .itemOutputs(Materials.Aluminium.getIngots(2))
            .metadata(COIL_HEAT, 8201)
            .duration(128000)
            .eut(30)
            .hidden()
            .addTo(RecipeMaps.blastFurnaceRecipes);
        // Long enough that even MAX overclocking cannot finish the first job while the server is still filling threads.
        GTValues.RA.stdBuilder()
            .itemInputs(new ItemStack(Items.fireworks))
            .itemOutputs(Materials.Aluminium.getIngots(2))
            .metadata(COIL_HEAT, 8201)
            .duration(256_000_000)
            .eut(30)
            .hidden()
            .addTo(RecipeMaps.blastFurnaceRecipes);
        GTValues.RA.stdBuilder()
            .itemInputs(new ItemStack(Items.nether_star))
            .itemOutputs(Materials.Gold.getIngots(3), new ItemStack(Items.paper))
            .outputChances(7500, 1300)
            .fluidOutputs(Materials.Water.getFluid(500))
            .fluidOutputChances(3600)
            .metadata(COIL_HEAT, 8101)
            .duration(100)
            .eut(30)
            .hidden()
            .addTo(RecipeMaps.blastFurnaceRecipes);
    }

    @SubscribeEvent
    public void server(TickEvent.ServerTickEvent event) {
        if (done || event.phase != TickEvent.Phase.END) return;
        var server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager().playerEntityList.isEmpty()) return;
        var player = (EntityPlayerMP) server.getConfigurationManager().playerEntityList.get(0);
        try {
            if (tile == null) {
                prepare(player);
                return;
            }
            if (++serverTicks > 1500) throw new AssertionError(
                "timeout " + stage
                    + " "
                    + hatch.isActive()
                    + " "
                    + machine.getCheckRecipeResult()
                        .getID()
                    + " "
                    + machine.getRecipeThreadTasks()
                        .size());
            if (ready) {
                if (clicked && !purchased
                    && machine.getTotalRecipeThreads() == 16
                    && machine.getMaxParallelRecipes() == 32) {
                    require(
                        !machine.purchaseUpgrade(player, Upgrade.THREADS, 1),
                        "cannot purchase the same level twice");
                    verifySavedUpgrades(player);
                    hatch.onPatternChange(0, pattern(stressOrder, GTNRRecipeMaps.ORBITAL_MOLTEN));
                    setBalance(Long.MAX_VALUE);
                    machine.setBatchMode(false);
                    push(2_000 * 6_400);
                    tile.enableWorking();
                    stressStart = serverTicks;
                    purchased = true;
                } else if (purchased && !loaded) {
                    verifyFullLoad();
                }
                return;
            }
            if (serverTicks < 140) return;
            var tasks = machine.getRecipeThreadTasks();
            if (serverTicks == 140) {
                require(hatch.isActive(), "test ME grid is online");
                setBalance(0);
                push(1);
                tile.enableWorking();
                return;
            }
            if (serverTicks < 170) {
                if (!tasks.isEmpty()) throw new AssertionError("order started on empty grid");
                return;
            }
            if (serverTicks == 170) {
                require(tasks.isEmpty(), "no EU leaves the order queued");
                setBalance(511);
                return;
            }
            if (serverTicks < 200) {
                if (!tasks.isEmpty()) throw new AssertionError("insufficient heat");
                return;
            }
            if (serverTicks == 200) {
                require(tasks.isEmpty(), "MV cannot process the 8201 K recipe");
                setBalance(100_000L);
                return;
            }
            if (startedBaseLoad) {
                if (tasks.size() < 8) return;
                require(
                    tasks.size() == 8 && tasks.stream()
                        .allMatch(job -> job.getParallels() == 16),
                    "ordinary input bus fills eight independent threads with sixteen parallels each");
                machine.stopMachine(ShutDownReasonRegistry.NONE);
                require(
                    machine.milestones()
                        .progress(Milestone.VOLUME)
                        .intValueExact() == 288,
                    "aborted threads award no molten volume");
                ready = true;
                return;
            }
            if (pausedAt < 0 && !tasks.isEmpty()) {
                var job = tasks.get(0);
                require(
                    job.getProgress() == 0 && job.getParallels() == 1 && job.getDuration() > 1 && job.getEUt() > 0,
                    "one unmodified pattern starts one thread");
                duration = job.getDuration();
                cost = job.getEUt();
                require(
                    job.getOutputs()
                        .getFluidAmount(Materials.Aluminium.getMolten(1))
                        .intValueExact() == 288,
                    "two ingots give 288 L");
                setBalance(0);
                pausedAt = serverTicks;
                return;
            }
            if (pausedAt < 0) return;
            if (serverTicks <= pausedAt + 5) {
                if (tasks.get(0)
                    .getProgress() != 0) throw new AssertionError("advanced without payment");
                if (serverTicks == pausedAt + 5) setBalance(1_000_000_000L);
                return;
            }
            if (serverTicks == pausedAt + 6) require(
                tasks.get(0)
                    .getProgress() == 1 && WirelessNetworkManager.getUserEU(tile.getOwnerUuid())
                        .equals(BigInteger.valueOf(1_000_000_000L - cost)),
                "resumes with one paid tick");
            if (!opened) {
                require(machine.onRightclick(tile, player), "opened controller during processing");
                opened = true;
            }
            if (!tasks.isEmpty()) return;
            var ledger = machine.milestones();
            require(
                output.mFluid != null && output.mFluid.isFluidEqual(Materials.Aluminium.getMolten(1))
                    && output.mFluid.amount == 288,
                "288 L in physical fluid hatch");
            require(
                ledger.progress(Milestone.VOLUME)
                    .intValueExact() == 288
                    && ledger.progress(Milestone.METALS)
                        .intValueExact() == 1,
                "milestones count actual output once");
            require(
                ledger.progress(Milestone.ENERGY)
                    .equals(BigInteger.valueOf(cost * duration)),
                "milestone accounts for exactly the EU debited");
            require(
                !machine.purchaseUpgrade(player, Upgrade.SPEED, 1)
                    && !machine.purchaseUpgrade(player, Upgrade.PARALLELS, 2),
                "branch and sequence checks");
            machine.setBatchMode(false);
            setBalance(Long.MAX_VALUE);
            inputBus.setInventorySlotContents(0, new ItemStack(Items.fireworks, 64));
            inputBus.setInventorySlotContents(1, new ItemStack(Items.fireworks, 64));
            startedBaseLoad = true;
        } catch (Throwable t) {
            finish(t);
        }
    }

    private void verifyFullLoad() {
        var tasks = machine.getRecipeThreadTasks();
        if (tasks.size() < 2_000) {
            if (serverTicks - stressStart > 600) throw new AssertionError("only " + tasks.size() + " threads started");
            return;
        }
        if (balanceBeforeTick == null) {
            require(
                tasks.size() == 2_000 && tasks.stream()
                    .allMatch(task -> task.getParallels() == 6_400),
                "2,000 threads x 6,400 parallels filled from one ME pattern in " + (serverTicks - stressStart)
                    + " ticks");
            balanceBeforeTick = WirelessNetworkManager.getUserEU(tile.getOwnerUuid());
            return;
        }
        BigInteger usage = BigInteger.ZERO;
        BigInteger liquid = BigInteger.ZERO;
        var aluminium = Materials.Aluminium.getMolten(1);
        for (var task : tasks) {
            if (task.getProgress() <= 0 || task.isFinished()) throw new AssertionError("inactive full-load thread");
            usage = usage.add(BigInteger.valueOf(task.getEUt()));
            liquid = liquid.add(
                task.getOutputs()
                    .getFluidAmount(aluminium));
        }
        require(
            usage.signum() > 0 && balanceBeforeTick.subtract(WirelessNetworkManager.getUserEU(tile.getOwnerUuid()))
                .equals(usage),
            "wireless grid debited exactly " + usage + " EU for all active threads");
        require(
            liquid.equals(BigInteger.valueOf(3_686_400_000L)),
            "3,686,400,000 L pending across 12,800,000 simultaneous crafts");
        loaded = true;
    }

    private void verifySavedUpgrades(EntityPlayerMP player) {
        var tag = new NBTTagCompound();
        machine.saveNBTData(tag);
        var copy = (OrbitalRingController) place(
            player.worldObj,
            new int[] { 10, 135, -7 },
            GTNRMachineID.OrbitalRing.id).getMetaTileEntity();
        copy.loadNBTData(tag);
        require(
            copy.getTotalRecipeThreads() == 16 && copy.getMaxParallelRecipes() == 32
                && copy.milestones()
                    .points()
                    == machine.milestones()
                        .points(),
            "unlocked capacity and points survive world NBT");
        var itemTag = new NBTTagCompound();
        machine.setItemNBT(itemTag);
        copy.loadNBTData(itemTag);
        require(
            copy.getTotalRecipeThreads() == 16 && copy.getMaxParallelRecipes() == 32,
            "upgrades travel with controller item");
        var saved = tag.getCompoundTag("orbitalMilestones");
        saved.setByteArray(
            "volume",
            BigInteger.TEN.pow(25)
                .toByteArray());
        saved.setByteArray(
            "energy",
            BigInteger.TEN.pow(26)
                .toByteArray());
        NBTTagList metals = new NBTTagList();
        for (int i = 0; i < 32; i++) metals.appendTag(new net.minecraft.nbt.NBTTagString("metal" + i));
        saved.setTag("metals", metals);
        machine.loadNBTData(tag);
        require(machine.checkStructure(true, tile), "restored test structure");
        for (Upgrade upgrade : Upgrade.values()) {
            for (int next = machine.milestones()
                .rank(upgrade) + 1; next <= upgrade.maxRank(); next++) {
                if (!machine.purchaseUpgrade(player, upgrade, next))
                    throw new AssertionError("failed to buy " + upgrade + " " + next);
            }
        }
        require(
            machine.milestones()
                .points() == 0 && machine.getMaxParallelRecipes() == 6400
                && machine.getTotalRecipeThreads() == 2000
                && machine.getSpeedMultiplier() == 48
                && machine.getEUtMultiplier() == 0.4
                && machine.getHeatingCapacity() == 9901 + machine.getWirelessHeatBonus(),
            "full tree costs exactly all rewards and gives 2000 x 6400, 48x, 40%, +1800 K");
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
        require(
            machine.getMaxInputVoltage() == 128 && machine.getHeatingCapacity() == 8101,
            "511 EU does not grant HV");
        setBalance(512);
        require(
            machine.getMaxInputVoltage() == 512 && machine.getHeatingCapacity() == 8201,
            "exactly 512 EU grants HV");
        setBalance(1_048_576L);
        require(machine.getMaxInputVoltage() == GTValues.V[VoltageIndex.UV], "tier follows wireless balance");
        place(
            world,
            ports.get(1),
            ItemList.Hatch_Output_Bus_UV.get(1)
                .getItemDamage());
        output = (MTEHatchOutput) place(
            world,
            ports.get(2),
            ItemList.Hatch_Output_UEV.get(1)
                .getItemDamage()).getMetaTileEntity();
        inputBus = place(
            world,
            ports.get(4),
            ItemList.Hatch_Input_Bus_UV.get(1)
                .getItemDamage());
        var hatchTile = place(world, ports.get(3), GTNRMachineID.CrossRecipeMEPatternBuffer.id);
        hatch = (CrossRecipeMEPatternBuffer) hatchTile.getMetaTileEntity();
        hatchTile.enableWorking();
        require(
            machine.checkStructure(true, tile) && machine.mDualInputHatches.contains(hatch),
            "physical cross-recipe buffer recognized");
        require(
            machine.getTotalRecipeThreads() == 8 && machine.getMaxParallelRecipes() == 16
                && machine.getSpeedMultiplier() == 32
                && machine.getEUtMultiplier() == 0.6,
            "starts at 8 threads x 16, 32x, 60%");
        require(!machine.purchaseUpgrade(player, Upgrade.PARALLELS, 1), "no free ranks");
        require(
            machine.getAvailableRecipeMaps()
                .equals(List.of(GTNRRecipeMaps.ORBITAL_MOLTEN)),
            "single molten map");
        verifyMap();
        hatch.onPatternChange(0, pattern(order, GTNRRecipeMaps.ORBITAL_MOLTEN));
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

    private void verifyMap() {
        var recipes = GTNRRecipeMaps.ORBITAL_MOLTEN.getAllRecipes();
        var original = RecipeMaps.blastFurnaceRecipes.getAllRecipes();
        require(
            recipes.size() > 3 && recipes.stream()
                .allMatch(
                    r -> Arrays.stream(r.mFluidOutputs)
                        .anyMatch(f -> OrbitalMoltenRecipes.isMetal(f.getFluid()))),
            "molten map " + (recipes.size() - 3)
                + " derived recipes, "
                + (original.size() - 3)
                + " source recipes outside fixtures");
        stressOrder = recipes.stream()
            .filter(r -> r.mInputs[0].getItem() == Items.fireworks && r.mDuration == 256_000_000)
            .findFirst()
            .orElseThrow();
        order = recipes.stream()
            .filter(r -> r.mInputs[0].getItem() == Items.firework_charge)
            .findFirst()
            .orElseThrow();
        require(
            order.mOutputs.length == 0 && order.mFluidOutputs[0].amount == 288
                && order.getMetadata(COIL_HEAT) == 8201
                && order.mEUt == 30
                && order.mDuration == 128000,
            "heat metadata, input power, time and output conversion");
        var byproducts = recipes.stream()
            .filter(r -> r.mInputs[0].getItem() == Items.nether_star && r.mDuration == 100)
            .findFirst()
            .orElseThrow();
        require(
            byproducts.mOutputs.length == 1 && byproducts.mOutputs[0].getItem() == Items.paper
                && byproducts.getOutputChance(0) == 1300
                && byproducts.mFluidOutputs.length == 2
                && byproducts.mFluidOutputs[0].amount == 432
                && byproducts.getFluidOutputChance(0) == 7500
                && byproducts.getFluidOutputChance(1) == 3600
                && byproducts.mFluidOutputs[1].amount == 500,
            "independent item and fluid byproduct chances");
        require(
            original.stream()
                .anyMatch(
                    r -> r.mInputs.length > 0 && r.mInputs[0].getItem() == Items.firework_charge
                        && r.mOutputs[0].stackSize == 2
                        && r.mFluidOutputs.length == 0),
            "original EBF recipe unchanged");
        var real = recipes.stream()
            .filter(
                r -> r.mInputs.length > 0 && r.mEUt > 0
                    && r.mEUt <= machine.getMaxInputVoltage()
                    && r.mSpecialValue <= machine.getHeatingCapacity()
                    && r != stressOrder
                    && r.mInputs[0].getItem() != Items.firework_charge
                    && r.mInputs[0].getItem() != Items.nether_star
                    && r.mFluidOutputs.length == 1
                    && r.mOutputs.length == 0)
            .findFirst()
            .orElseThrow();
        require(
            recipes.stream()
                .noneMatch(r -> r.mSpecialValue > OrbitalRingController.MAX_HEAT),
            "every listed recipe fits maximum temperature");
        var access = (MultiblockProcessingAccessor) (Object) machine;
        var logic = (RecipeThreadProcessingLogic) access.gtnr$getProcessingLogic();
        logic.clear();
        access.gtnr$setupProcessingLogic(logic);
        var inputs = real.copy();
        logic.setBatchSize(1)
            .setVoidProtection(false, false)
            .setInputItems(inputs.mInputs)
            .setInputFluids(inputs.mFluidInputs);
        logic.prepareRecipe(machine.getMaxInputEu());
        try {
            var result = logic.process();
            require(
                result.wasSuccessful() && logic.createThreadTask(0)
                    .getOutputs()
                    .getFluidAmount(real.mFluidOutputs[0])
                    .intValueExact() == real.mFluidOutputs[0].amount,
                "actual EBF conversion trial " + real.mFluidOutputs[0].getFluid()
                    .getName() + " " + real.mFluidOutputs[0].amount + " L " + result.getID());
        } finally {
            logic.finishRecipe();
        }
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

    private void push(int copies) {
        var patterns = hatch.inventories();
        int count = 0;
        while (patterns.hasNext()) {
            var details = patterns.next()
                .getPatternDetails();
            var input = details.getAEInputs();
            var delivery = new MEInventoryCrafting(new ContainerNull(), input.length, 1);
            for (int i = 0; i < input.length; i++) if (input[i] != null) delivery.setInventorySlotContents(
                i,
                input[i].copy()
                    .setStackSize(input[i].getStackSize() * copies));
            require(
                hatch.pushPattern(details, delivery),
                "AE accepted order " + PatternRecipeMap.name(details.getPattern()));
            count++;
        }
        require(count == 1, "one order delivered");
    }

    private List<int[]> structurePorts() {
        String[][] shape = MultiblockStructureLoader.load("orbital_ring");
        var ports = new ArrayList<int[]>();
        int[] coils = new int[2];
        int[] first = null;
        for (int depth = 0; depth < shape[0].length; depth++) {
            for (int row = shape.length - 1; row >= 0; row--) {
                String line = shape[row][depth];
                for (int col = 0; col < line.length(); col++) {
                    char symbol = line.charAt(col);
                    if (symbol != 'H' && symbol != 'C') continue;
                    var pos = new int[3];
                    machine.getExtendedFacing()
                        .getWorldOffset(new int[] { col - 76, row - 86, depth - 27 }, pos);
                    if (symbol == 'H') ports.add(pos);
                    else {
                        coils[row - 85]++;
                        int x = pos[0], y = Y + pos[1], z = pos[2];
                        if (tile.getWorld()
                            .getBlock(x, y, z) != GregTechAPI.sBlockCasings5
                            || tile.getWorld()
                                .getBlockMetadata(x, y, z) != 6)
                            throw new AssertionError("wrong coil");
                        first = pos;
                    }
                }
            }
        }
        require(ports.size() == 32, "structure has enough physical ports");
        require(coils[0] == 144 && coils[1] == 144, "288 fixed Naquadah Alloy coils");
        tile.getWorld()
            .setBlock(first[0], Y + first[1], first[2], GregTechAPI.sBlockCasings5, 7, 3);
        require(!machine.checkStructure(true, tile), "rejects another coil tier");
        tile.getWorld()
            .setBlock(first[0], Y + first[1], first[2], GregTechAPI.sBlockCasings5, 6, 3);
        require(machine.checkStructure(true, tile), "reformed with correct coils");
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
        if (!opened || done || event.phase != TickEvent.Phase.END || ++frames < 34) return;
        var mc = Minecraft.getMinecraft();
        frames = 0;
        try {
            if (stage == 11) {
                capture(mc, "nei");
                finish(null);
                return;
            }
            if (!(mc.currentScreen instanceof GuiContainerWrapper gui)) return;
            var screen = gui.getScreen();
            var panel = screen.getPanelManager()
                .getOpenPanels()
                .stream()
                .filter(candidate -> "orbitalRing".equals(candidate.getName()))
                .findFirst()
                .orElse(null);
            if (panel == null && (stage == 2 || stage == 3 || stage >= 5 && stage <= 9)) return;
            switch (stage) {
                case 0 -> {
                    verifyTerminal(gui, 288);
                    capture(mc, "status");
                }
                case 1 -> {
                    if (!ready) return;
                    press(screen.getMainPanel(), "orbitalMilestonesButton");
                }
                case 2 -> {
                    require(
                        ((PageButton) find(panel, "orbitalTabMilestones")).isActive(),
                        "milestones button opens the card view");
                    capture(mc, "milestones");
                    press(panel, "orbitalMilestoneCard_heat");
                }
                case 3 -> {
                    capture(mc, "heat");
                    press(panel, "orbitalRingClose");
                }
                case 4 -> {
                    if (panel != null) return;
                    press(screen.getMainPanel(), "orbitalUpgradesButton");
                }
                case 5 -> {
                    require(
                        ((PageButton) find(panel, "orbitalTabUpgrades")).isActive(),
                        "upgrades button opens the tree");
                    capture(mc, "tree");
                    press(panel, "orbital_THREADS_1");
                    press(panel, "orbitalNodeActionButton");
                }
                case 6 -> press(panel, "orbital_PARALLELS_1");
                case 7 -> {
                    capture(mc, "parallel");
                    press(panel, "orbitalNodeActionButton");
                    clicked = true;
                }
                case 8 -> {
                    if (!loaded || !NEIClientConfig.isLoaded()) return;
                    capture(mc, "full");
                    var tree = (ScrollWidget<?>) find(panel, "orbitalUpgradeScroll");
                    var viewport = tree.getScrollArea();
                    var scroll = viewport.getScrollY();
                    scroll.scrollTo(viewport, scroll.getScrollSize());
                    press(panel, "orbital_PARALLELS_9");
                }
                case 9 -> {
                    capture(mc, "limits");
                    press(panel, "orbitalRingClose");
                }
                case 10 -> {
                    if (panel != null) return;
                    verifyTerminal(gui, 3_686_400_000L);
                    capture(mc, "load");
                    require(
                        GuiUsageRecipe.openRecipeGui("item", GTNRItemList.OrbitalRing.get(1)),
                        "NEI U opens on the controller");
                    var recipes = (GuiRecipe<?>) mc.currentScreen;
                    var handler = recipes.currenthandlers.stream()
                        .filter(GTNEIDefaultHandler.class::isInstance)
                        .map(GTNEIDefaultHandler.class::cast)
                        .filter(h -> h.getRecipeMap() == GTNRRecipeMaps.ORBITAL_MOLTEN)
                        .findFirst()
                        .orElseThrow();
                    require(handler.numRecipes() > 2, "NEI lists derived recipes");
                    recipes.openTargetRecipe(RecipeId.of(handler, 0));
                }
            }
            stage++;
        } catch (Throwable t) {
            finish(t);
        }
    }

    private void verifyTerminal(GuiContainerWrapper gui, long liters) {
        var screen = gui.getScreen();
        var main = screen.getMainPanel();
        var sync = screen.getSyncManager()
            .getPanelSyncManager(main.getName());
        require(
            sync.findSyncHandlerNullable("orbitalRunning", 0) == null
                && sync.findSyncHandlerNullable("orbitalHeat", 0) == null
                && sync.findSyncHandlerNullable("orbitalVoltage", 0) == null,
            "the main GT terminal has no custom performance sync");
        var labels = new ArrayList<String>();
        int icons = readTerminal(main, labels);
        String display = String.join(" ", labels);
        report.append("Terminal ")
            .append(display)
            .append('\n');
        require(
            icons == 1 && display.contains(GTUtility.formatShortenedLong(liters))
                && display.contains(
                    Materials.Aluminium.getMolten(1)
                        .getLocalizedName()),
            "one native fluid row shows all " + liters + " L");
    }

    private static int readTerminal(IWidget widget, List<String> labels) {
        if (!widget.isEnabled()) return 0;
        if (widget instanceof TextWidget<?>text) labels.add(
            text.getKey()
                .get());
        int count = widget instanceof FluidDisplayWidget ? 1 : 0;
        for (var child : widget.getChildren()) count += readTerminal(child, labels);
        return count;
    }

    private void press(IWidget root, String name) {
        var button = (ButtonWidget<?>) find(root, name);
        require(button != null && button.isEnabled(), "found " + name);
        button.onMousePressed(0);
    }

    private static void capture(Minecraft mc, String name) {
        ScreenShotHelper.saveScreenshot(
            new File("."),
            "orbital-" + name + ".png",
            mc.displayWidth,
            mc.displayHeight,
            mc.getFramebuffer());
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
