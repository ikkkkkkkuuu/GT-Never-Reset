package com.xyp.gtneverreset.qa;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.cleanroommc.modularui.screen.ModularScreen;
import com.gtnewhorizon.structurelib.structure.IItemSource;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.mojang.authlib.GameProfile;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.HomogenyBlocks;
import com.xyp.gtneverreset.common.fluid.beyondthestars.HomogenyFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLQuasarFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLRealityFluids;
import com.xyp.gtneverreset.common.item.items.beyondthestars.HomogenyItems;
import com.xyp.gtneverreset.common.machine.multiblock.HomogenyController;
import com.xyp.gtneverreset.common.recipe.HomogenyRecipeMaps;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;
import com.xyp.gtneverreset.utils.structure.BTSShapes;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.TierEU;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gregtech.api.metatileentity.implementations.MTEHatchOutput;
import gregtech.api.recipe.check.SimpleCheckRecipeResult;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeConstants;
import gregtech.common.tileentities.machines.RecipeCheckReason;
import tectech.recipe.TecTechRecipeMaps;
import tectech.thing.CustomItemList;
import tectech.thing.metaTileEntity.hatch.MTEHatchEnergyMulti;

@Mod(modid = "homogenyqa", name = "Homogeny Gameplay QA", version = "1", dependencies = "after:gtneverreset")
public final class HomogenyChecks {

    private static final String MARKER = "gtnr.homogeny.qa";
    private static final String GUI_FILE = "homogeny-t3-gui.png";
    private static final int Y = 100;
    private static final int MILESTONE = 100_000;
    private static final int RECIPE_OUTPUT = 1_000;
    private static final int INSTALL_TICKS = 12_000;
    private static final String[] PIECES = { "homog_t1", "homog_t2", "homog_t3" };
    private static final String[] MILESTONE_NBT = { "btsHomEspm", "btsHomDegenerate" };
    private static final String INSTALL_TICKS_NBT = "btsHomInstallTicks";
    private static final int[][] OFFSETS = { { 24, 35, 2 }, { 48, 8, 22 }, { 69, 30, 31 } };

    private final StringBuilder report = new StringBuilder();
    private final List<MTEHatchInput> feeds = new ArrayList<>();
    private final List<MTEHatchOutput> outputs = new ArrayList<>();
    private final List<BaseMetaTileEntity> energy = new ArrayList<>();
    private final GTRecipe[] mixes = new GTRecipe[3];
    private BaseMetaTileEntity tile;
    private HomogenyController machine;
    private FakePlayer actor;
    private Stage stage = Stage.BUILD;
    private int upgradeFrom = 1;
    private long installEnergyBefore;
    private int stageTicks;
    private int menuTicks;
    private int guiFrames;
    private boolean launched;
    private boolean finished;
    private volatile boolean screenshotReady;
    private volatile Throwable failure;
    private Object cofhLoginListener;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (Boolean.getBoolean(MARKER)) FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void serverTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || failure != null
            || screenshotReady
            || !GregTechAPI.sFullLoadFinished) {
            return;
        }
        var server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager() == null) return;
        var players = server.getConfigurationManager().playerEntityList;
        if (players.isEmpty()) return;
        var player = (EntityPlayerMP) players.get(0);
        var world = (WorldServer) player.worldObj;
        try {
            if (++stageTicks > 500) throw new AssertionError("Homogeny stalled in " + stage + " at T" + upgradeFrom);
            var previous = stage;
            switch (stage) {
                case BUILD -> build(world, player);
                case PREPARE_MIX -> {
                    if (machine.mStartUpCheck >= 0) return;
                    prepareMix();
                }
                case WAIT_FOR_MIX -> shortenRunningMix();
                case WAIT_FOR_OUTPUT -> startInstall(world);
                case WAIT_FOR_INSTALL -> verifyInstall(world, player);
            }
            if (stage != previous) stageTicks = 0;
        } catch (Throwable error) {
            failure = error;
        }
    }

    private void build(WorldServer world, EntityPlayerMP player) {
        if (cofhLoginListener != null) FMLCommonHandler.instance()
            .bus()
            .register(cofhLoginListener);
        verifyRegistration();
        verifyRecipes();
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 8; z++) world.getChunkFromChunkCoords(x, z);
        }
        player.capabilities.isFlying = true;
        player.sendPlayerAbilities();
        player.playerNetServerHandler.setPlayerLocation(0.5, Y + 0.5, -3, 0, 0);
        world.setWorldTime(6000);
        actor = FakePlayerFactory
            .get(world, new GameProfile(UUID.fromString("cd7235bf-0fde-4f3b-b923-381838cc4539"), "HomogenyQA"));
        actor.setPosition(0.5, Y + 0.5, -3);
        require(!actor.capabilities.isCreativeMode, "Escrow actor uses a survival inventory");
        tile = placeMachine(world, new int[] { 0, Y, 0 }, GTNRItemList.BeyondHomogeny.get(1), ForgeDirection.NORTH);
        tile.disableWorking();
        tile.setOwnerName(actor.getCommandSenderName());
        tile.setOwnerUuid(actor.getUniqueID());
        machine = (HomogenyController) tile.getMetaTileEntity();
        require(machine.getRecipeMap() == HomogenyRecipeMaps.HOMOGENY, "Controller selects the Homogeny recipe map");
        var supply = ISurvivalBuildEnvironment.create(new BuildingSupply(), actor);
        require(
            machine.survivalConstruct(GTNRItemList.BeyondHomogeny.get(1), 1, supply) > 0,
            "Survival projector placed T1 blocks through StructureLib");
        project(world, 1);
        require(machine.tier() == 1 && machine.maxParallel() == 1, "Fresh T1 machine forms with one parallel");

        Item wrongCore = HomogenyItems.homogenyTier3Core;
        hold(new ItemStack(wrongCore));
        require(
            machine.onRightclick(tile, actor) && machine.escrow() == null
                && actor.getHeldItem() != null
                && actor.getHeldItem()
                    .getItem() == wrongCore,
            "T1 rejects the T3 upgrade core without consuming it");
        escrowCore(HomogenyItems.homogenyTier2Core);
        machine.beginInstall();
        require(!machine.isInstalling(), "T2 cannot install before its structure and milestone");
        stage = Stage.PREPARE_MIX;
    }

    private void verifyRegistration() {
        var stack = GTNRItemList.BeyondHomogeny.get(1);
        require(
            stack.getItemDamage() == GTNRMachineID.BeyondHomogeny.id
                && GregTechAPI.METATILEENTITIES[stack.getItemDamage()] instanceof HomogenyController,
            "Registered Homogeny controller ID and item agree");
        require(
            CustomItemList.Machine_Multi_EyeOfHarmony.get(1)
                .getItemDamage() != stack.getItemDamage(),
            "TecTech Eye of Harmony retains its own controller");
        require(
            HomogenyBlocks.slCasing3 != null
                && GameRegistry.findBlock("gtneverreset", "bts_slCasing3") == HomogenyBlocks.slCasing3,
            "Homogeny casing is registered");
        for (var fluid : List.of(
            HomogenyFluids.degenerateStellarMixture,
            HomogenyFluids.entanglementMedium,
            HomogenyFluids.entangledDegenerate,
            SLRealityFluids.darkMatter,
            SLRealityFluids.entangledDarkMatter)) {
            require(FluidRegistry.getFluid(fluid.getName()) == fluid, "Registered fluid " + fluid.getName());
        }
        for (String resource : List.of(
            "textures/items/beyond_the_stars/homogenyTier2Core.png",
            "textures/items/beyond_the_stars/homogenyTier3Core.png",
            "textures/blocks/iconsets/OVERLAY_FRONT_HOMOGENY_ACTIVE_GLOW.png",
            "lang/en_US/tooltip/homogeny.md",
            "lang/zh_CN/tooltip/homogeny.md")) {
            require(getClass().getResource("/assets/gtneverreset/" + resource) != null, "Packaged asset " + resource);
        }
        int[] blocks = { 17_783, 10_815, 13_002 };
        for (int i = 0; i < PIECES.length; i++) {
            String piece = PIECES[i];
            int occupied = 0;
            for (var layer : BTSShapes.load(piece)) {
                for (var row : layer) {
                    for (int x = 0; x < row.length(); x++) {
                        if (row.charAt(x) != ' ') occupied++;
                    }
                }
            }
            require(
                occupied == blocks[i] && Arrays.equals(BTSShapes.offset(piece), OFFSETS[i]),
                piece + " loads with the original block count and offset");
        }
    }

    private void verifyRecipes() {
        var recipes = HomogenyRecipeMaps.HOMOGENY.getAllRecipes();
        require(recipes.size() == 3, "Homogeny publishes all three mixing recipes");
        for (var recipe : recipes) {
            require(
                recipe.mSpecialValue >= 1 && recipe.mSpecialValue <= 3 && mixes[recipe.mSpecialValue - 1] == null,
                "Distinct recipe for T" + recipe.mSpecialValue);
            mixes[recipe.mSpecialValue - 1] = recipe;
        }
        verifyMix(1, 4_800, SLFluids.excitedStellarPlasma, Materials.RawStarMatter.getFluid(100_000));
        verifyMix(
            2,
            1_200,
            HomogenyFluids.degenerateStellarMixture,
            Materials.WhiteDwarfMatter.getMolten(72),
            Materials.BlackDwarfMatter.getMolten(72),
            new FluidStack(SLFluids.excitedStellarPlasma, 1_000));
        verifyMix(
            3,
            2_400,
            HomogenyFluids.entanglementMedium,
            new FluidStack(SLRealityFluids.darkMatter, 144),
            new FluidStack(SLQuasarFluids.superdenseErgomatter, 500),
            new FluidStack(HomogenyFluids.degenerateStellarMixture, 1_000));
        var assemblerRecipes = TecTechRecipeMaps.condensateAssemblingRecipes.getAllRecipes();
        require(
            assemblerRecipes.stream()
                .anyMatch(recipe -> produces(recipe, HomogenyItems.homogenyTier2Core)),
            "The condensate assembler produces the T2 core");
        require(
            assemblerRecipes.stream()
                .anyMatch(
                    recipe -> produces(recipe, HomogenyItems.homogenyTier3Core) && contains(
                        recipe.getMetadata(GTRecipeConstants.CONDENSATE_INPUT),
                        new FluidStack(SLRealityFluids.entangledDarkMatter, 64 * 144))),
            "The condensate assembler produces the T3 core with 64 ingots of Entangled Attractor Dark Matter");
    }

    private void verifyMix(int tier, int duration, Fluid expectedOutput, FluidStack... inputs) {
        var recipe = mixes[tier - 1];
        require(
            recipe != null && recipe.mDuration == duration
                && recipe.mEUt == TierEU.RECIPE_UMV
                && recipe.mFluidInputs.length == inputs.length
                && recipe.mFluidOutputs.length == 1
                && contains(recipe.mFluidOutputs, new FluidStack(expectedOutput, RECIPE_OUTPUT))
                && Arrays.stream(inputs)
                    .allMatch(input -> contains(recipe.mFluidInputs, input)),
            "T" + tier + " mixing recipe retains its fluid amounts, EU/t and duration");
    }

    private static boolean produces(GTRecipe recipe, Item item) {
        return Arrays.stream(recipe.mOutputs)
            .anyMatch(stack -> stack != null && stack.getItem() == item);
    }

    private static boolean contains(FluidStack[] stacks, FluidStack expected) {
        return Arrays.stream(stacks)
            .anyMatch(stack -> stack != null && stack.isFluidStackIdentical(expected));
    }

    private void project(WorldServer world, int tier) {
        machine.construct(GTNRItemList.BeyondHomogeny.get(tier), false);
        var piece = PIECES[tier - 1];
        for (int[] rel : BTSShapes.socketRels(piece, 'h')) {
            feeds.add((MTEHatchInput) fit(world, rel, ItemList.Hatch_Input_MAX.get(1)).getMetaTileEntity());
        }
        for (int[] rel : BTSShapes.socketRels(piece, 'o')) {
            outputs.add((MTEHatchOutput) fit(world, rel, ItemList.Hatch_Output_MAX.get(1)).getMetaTileEntity());
        }
        for (int[] rel : BTSShapes.socketRels(piece, 'e')) {
            energy.add(fit(world, rel, CustomItemList.eM_energyMulti64_UXV.get(1)));
        }
        for (int[] rel : BTSShapes.socketRels(piece, 'g')) fit(world, rel, GTNRItemList.GRBReceptorPort.get(1));
        machine.checkStructure(true, tile);
        require(machine.mMachine && machine.structureTier() == tier, "T" + tier + " forms using the original sockets");
        require(machine.receptorCount() == (tier == 1 ? 0 : 3), "Expected receptor count at structural T" + tier);
    }

    private BaseMetaTileEntity fit(WorldServer world, int[] rel, ItemStack stack) {
        int[] target = position(rel);
        int[] centre = position(new int[] { 3, 0, 34 });
        ForgeDirection facing = ForgeDirection.NORTH;
        int best = Integer.MIN_VALUE;
        for (var side : ForgeDirection.VALID_DIRECTIONS) {
            if (!world.isAirBlock(target[0] + side.offsetX, target[1] + side.offsetY, target[2] + side.offsetZ))
                continue;
            int dot = side.offsetX * (target[0] - centre[0]) + side.offsetY * (target[1] - centre[1])
                + side.offsetZ * (target[2] - centre[2]);
            if (dot > best) {
                best = dot;
                facing = side;
            }
        }
        world.setBlockToAir(target[0], target[1], target[2]);
        return placeMachine(world, target, stack, facing);
    }

    private int[] position(int[] rel) {
        int[] xyz = new int[3];
        machine.getExtendedFacing()
            .getWorldOffset(rel, xyz);
        xyz[1] += Y;
        return xyz;
    }

    private static BaseMetaTileEntity placeMachine(WorldServer world, int[] pos, ItemStack stack,
        ForgeDirection facing) {
        world.setBlock(pos[0], pos[1], pos[2], GregTechAPI.sBlockMachines, 0, 3);
        var placed = (BaseMetaTileEntity) world.getTileEntity(pos[0], pos[1], pos[2]);
        placed.setInitialValuesAsNBT(null, (short) stack.getItemDamage());
        placed.setFrontFacing(facing);
        return placed;
    }

    private void prepareMix() {
        GTRecipe recipe = mixes[upgradeFrom - 1];
        NBTTagCompound checkpoint = saveMachine();
        checkpoint.setLong(MILESTONE_NBT[upgradeFrom - 1], MILESTONE - RECIPE_OUTPUT);
        machine.loadNBTData(checkpoint);
        require(!machine.milestoneMet(), "T" + upgradeFrom + " checkpoint starts one mix below the milestone");
        for (int i = 0; i < recipe.mFluidInputs.length; i++) {
            feeds.get(i)
                .setFillableStack(recipe.mFluidInputs[i].copy());
        }
        charge();
        tile.enableWorking();
        machine.scheduleRecipeCheck(RecipeCheckReason.IMMEDIATE);
        stage = Stage.WAIT_FOR_MIX;
    }

    private void shortenRunningMix() {
        if (machine.mMaxProgresstime <= 0) return;
        var recipe = mixes[upgradeFrom - 1];
        require(
            machine.mMaxProgresstime == recipe.mDuration && Math.abs(machine.lEUt) == recipe.mEUt
                && contains(machine.mOutputFluids, recipe.mFluidOutputs[0])
                && !machine.milestoneMet(),
            "T" + upgradeFrom + " starts with matching inputs, no overclock and no early milestone credit");
        // Advance only elapsed time. A real server tick drains power, places the output, and credits the milestone.
        machine.mProgresstime = machine.mMaxProgresstime - 1;
        stage = Stage.WAIT_FOR_OUTPUT;
    }

    private void startInstall(WorldServer world) {
        if (!machine.milestoneMet()) return;
        var output = mixes[upgradeFrom - 1].mFluidOutputs[0];
        var outputHatch = outputs.stream()
            .filter(hatch -> {
                FluidStack stored = hatch.getFluid();
                return stored != null && stored.isFluidStackIdentical(output);
            })
            .findFirst();
        require(
            machine.milestoneProgress() == MILESTONE && outputHatch.isPresent(),
            "T" + upgradeFrom + " produces its fluid and credits exactly 1,000 L");
        outputHatch.orElseThrow()
            .drain(output.amount, true);
        int target = upgradeFrom + 1;
        project(world, target);
        require(
            machine.tier() == upgradeFrom,
            "Building the T" + target + " ring alone does not upgrade the controller");
        if (target == 3) escrowCore(HomogenyItems.homogenyTier3Core);
        machine.beginInstall();
        require(
            machine.isInstalling() && machine.installTicksLeft() == INSTALL_TICKS,
            "T" + target + " installation begins at 12,000 ticks");
        var offline = SimpleCheckRecipeResult.ofFailure("gtneverreset.beyond_the_stars.homogeny.installing");
        require(
            machine.checkProcessing()
                .equals(offline) && machine.mMaxProgresstime == 0,
            "Mixing is blocked during the T" + target + " installation");
        var roundTrip = restoreTile(world);
        require(
            roundTrip.isInstalling() && roundTrip.installTicksLeft() == INSTALL_TICKS
                && roundTrip.escrow()
                    .getItem()
                    == machine.escrow()
                        .getItem()
                && roundTrip.milestoneProgress() == MILESTONE
                && roundTrip.installedTier() == upgradeFrom,
            "T" + target + " escrow, milestone and in-progress install survive tile NBT");
        var checkpoint = saveMachine();
        checkpoint.setInteger(INSTALL_TICKS_NBT, INSTALL_TICKS - 1);
        machine.loadNBTData(checkpoint);
        charge();
        installEnergyBefore = storedEnergy();
        require(
            installEnergyBefore > TierEU.RECIPE_MAX,
            "Fixture supplied enough buffered EU for the final install tick");
        stage = Stage.WAIT_FOR_INSTALL;
    }

    private void verifyInstall(WorldServer world, EntityPlayerMP player) {
        if (machine.isInstalling()) return;
        int target = upgradeFrom + 1;
        require(
            machine.installedTier() == target && machine.tier() == target
                && machine.escrow() == null
                && machine.maxParallel() == (target == 2 ? 4 : 16),
            "Paid final tick installs T" + target + ", consumes the core and enables the original parallel limit");
        long expectedCost = target == 2 ? TierEU.RECIPE_UXV : TierEU.RECIPE_MAX;
        require(
            installEnergyBefore - storedEnergy() == expectedCost,
            "T" + target + " drains its original install EU/t");
        NBTTagCompound item = new NBTTagCompound();
        machine.setItemNBT(item);
        var restored = restoreTile(world);
        require(
            item.getInteger("btsHomTier") == target && restored.installedTier() == target
                && restored.escrow() == null
                && !restored.isInstalling(),
            "T" + target + " is permanent in both controller item and tile NBT");
        if (target == 2) {
            upgradeFrom = 2;
            stage = Stage.PREPARE_MIX;
        } else {
            verifyQuasarGate();
            require(machine.onRightclick(tile, player), "Native Homogeny GUI opens from the controller");
            screenshotReady = true;
        }
    }

    private void verifyQuasarGate() {
        tile.disableWorking();
        for (int i = 0; i < mixes[2].mFluidInputs.length; i++) {
            feeds.get(i)
                .setFillableStack(mixes[2].mFluidInputs[i].copy());
        }
        var blocked = SimpleCheckRecipeResult.ofFailure("gtneverreset.beyond_the_stars.homogeny.stability");
        require(
            machine.quasarSigma() == 0 && machine.checkProcessing()
                .equals(blocked),
            "T3 cannot mix Entanglement Medium without steady Quasar stability");
        for (int i = 0; i < mixes[2].mFluidInputs.length; i++) {
            require(
                feeds.get(i)
                    .getFillableStack()
                    .isFluidStackIdentical(mixes[2].mFluidInputs[i]),
                "Rejected T3 mix preserves fluid input " + i);
        }
        tile.enableWorking();
    }

    private void escrowCore(Item core) {
        hold(new ItemStack(core));
        require(
            machine.onRightclick(tile, actor) && actor.getHeldItem() == null
                && machine.escrow() != null
                && machine.escrow()
                    .getItem() == core
                && machine.escrow().stackSize == 1,
            "Right-click transfers exactly one " + core.getUnlocalizedName() + " to escrow");
    }

    private void hold(ItemStack stack) {
        actor.inventory.setInventorySlotContents(actor.inventory.currentItem, stack);
    }

    private void charge() {
        for (var source : energy) {
            source.setStoredEU(((MTEHatchEnergyMulti) source.getMetaTileEntity()).maxEUStore());
        }
    }

    private long storedEnergy() {
        return energy.stream()
            .mapToLong(BaseMetaTileEntity::getStoredEU)
            .sum();
    }

    private NBTTagCompound saveMachine() {
        var nbt = new NBTTagCompound();
        machine.saveNBTData(nbt);
        return nbt;
    }

    private HomogenyController restoreTile(WorldServer world) {
        NBTTagCompound nbt = new NBTTagCompound();
        tile.writeToNBT(nbt);
        var restored = new BaseMetaTileEntity();
        restored.setWorldObj(world);
        restored.readFromNBT(nbt);
        return (HomogenyController) restored.getMetaTileEntity();
    }

    @SubscribeEvent
    public void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished) return;
        if (failure != null) {
            finish(failure);
            return;
        }
        var mc = Minecraft.getMinecraft();
        if (launched || mc.theWorld != null || mc.currentScreen == null || ++menuTicks <= 60) return;
        launched = true;
        try {
            if (Loader.isModLoaded("CoFHCore")) {
                cofhLoginListener = Class.forName("cofh.core.util.FMLEventHandler")
                    .getField("instance")
                    .get(null);
                FMLCommonHandler.instance()
                    .bus()
                    .unregister(cofhLoginListener);
            }
            mc.launchIntegratedServer(
                "homogeny-qa-" + System.currentTimeMillis(),
                "Homogeny QA",
                new WorldSettings(42, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
        } catch (Throwable error) {
            finish(error);
        }
    }

    @SubscribeEvent
    public void renderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !screenshotReady || finished) return;
        try {
            if (++guiFrames > 2_400) throw new AssertionError("The Homogeny GUI did not open on the client");
            if (guiFrames < 24 || ModularScreen.getCurrent() == null) return;
            var mc = Minecraft.getMinecraft();
            ScreenShotHelper
                .saveScreenshot(new File("."), GUI_FILE, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
            require(Files.size(Path.of("screenshots", GUI_FILE)) > 10_000, "Captured the native T3 Homogeny GUI");
            finish(null);
        } catch (Throwable error) {
            finish(error);
        }
    }

    private void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        report.append(message)
            .append('\n');
    }

    private void finish(Throwable error) {
        finished = true;
        try {
            if (error != null) {
                error.printStackTrace();
                report.append(error)
                    .append('\n');
            }
            Files.writeString(Path.of("report.txt"), report);
            Files.writeString(Path.of("result.txt"), error == null ? "PASS\n" : "FAIL\n");
        } catch (Exception writeFailure) {
            writeFailure.printStackTrace();
        }
        Minecraft.getMinecraft()
            .shutdown();
    }

    private enum Stage {
        BUILD,
        PREPARE_MIX,
        WAIT_FOR_MIX,
        WAIT_FOR_OUTPUT,
        WAIT_FOR_INSTALL
    }

    private static final class BuildingSupply implements IItemSource {

        @Override
        public Map<ItemStack, Integer> take(Predicate<ItemStack> predicate, boolean simulate, int count) {
            return Map.of();
        }

        @Override
        public boolean takeOne(ItemStack stack, boolean simulate) {
            return stack != null && stack.getItem() != null;
        }

        @Override
        public boolean takeAll(ItemStack stack, boolean simulate) {
            return takeOne(stack, simulate);
        }
    }
}
