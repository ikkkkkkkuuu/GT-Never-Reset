package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlock;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofChain;
import static gregtech.api.enums.HatchElement.Energy;
import static gregtech.api.enums.HatchElement.ExoticEnergy;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.InputHatch;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.enums.HatchElement.OutputHatch;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTStructureUtility.ofHatchAdder;
import static gregtech.api.util.GTUtility.validMTEList;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import javax.annotation.Nonnull;

import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.StatCollector;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.structurelib.StructureLibAPI;
import com.gtnewhorizon.structurelib.alignment.IAlignmentLimits;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.alignment.enumerable.Flip;
import com.gtnewhorizon.structurelib.alignment.enumerable.Rotation;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.common.machine.hatch.ParameterModuleHatch;
import com.xyp.gtneverreset.common.machine.multiMachineBase.CrossRecipeMultiblockBase;
import com.xyp.gtneverreset.common.machine.multiMachineBase.CrossRecipeProcessingLogic;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import gregtech.api.casing.Casings;
import gregtech.api.enums.NaniteTier;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchNanite;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.recipe.check.SimpleCheckRecipeResult;
import gregtech.api.render.TextureFactory;
import gregtech.api.structure.error.StructureError;
import gregtech.api.structure.error.StructureErrors;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeConstants;
import gregtech.api.util.OverclockCalculator;
import gregtech.api.util.shutdown.ShutDownReason;
import gregtech.api.util.shutdown.ShutDownReasonRegistry;
import gtPlusPlus.core.item.chemistry.IonParticles;

@IMetaTileEntity.SkipGenerateDescription
public final class ThreeRingCollider extends CrossRecipeMultiblockBase<ThreeRingCollider>
    implements ISurvivalConstructable {

    private static final Casings HOUSING = Casings.StableTitaniumMachineCasing;
    private static final int TEXTURE = HOUSING.getTextureId();

    private static IStructureDefinition<ThreeRingCollider> definition() {
        var builder = StructureDefinition.<ThreeRingCollider>builder();
        for (RingPiece part : RingPiece.values()) {
            builder.addShape(part.id, MultiblockStructureLoader.load("three_ring_collider_" + part.id));
        }
        return builder
            .addElement(
                'H',
                ofChain(
                    StructureTooltipHooks.describeAsHatch(
                        ofHatchAdder(ThreeRingCollider::addParameterModuleToMachineList, TEXTURE, 1),
                        ParameterModuleHatch.NAME_KEY),
                    StructureTooltipHooks.describeAsHatch(
                        ofHatchAdder(ThreeRingCollider::addNaniteBus, TEXTURE, 1),
                        "GT5U.MBTT.NaniteContainmentBus"),
                    buildHatchAdder(ThreeRingCollider.class)
                        .atLeast(InputBus, InputHatch, OutputBus, OutputHatch, Energy.or(ExoticEnergy))
                        .casingIndex(TEXTURE)
                        .hint(1)
                        .buildAndChain(HOUSING.asElement())))
            .addElement('A', HOUSING.asElement())
            .addElement('B', Casings.GrateMachineCasing.asElement())
            .addElement('C', Casings.IVSolenoidSuperconductorCoil.asElement())
            .addElement('D', Casings.TitaniumPipeCasing.asElement())
            .addElement('E', Casings.ChemicalGradeGlass.asElement())
            .addElement('F', Casings.RadiationProofMachineCasing.asElement())
            .addElement('G', ofBlock(Blocks.glowstone, 0))
            .addElement('I', Casings.FusionMachineCasing.asElement())
            .addElement('J', Casings.RobustTungstenSteelMachineCasing.asElement())
            .addElement('K', Casings.UVSolenoidSuperconductorCoil.asElement())
            .addElement('L', Casings.TungstensteelPipeCasing.asElement())
            .addElement('M', Casings.ElectronPermeableNeutroniumCoatedGlass.asElement())
            .addElement('N', Casings.ShieldedAcceleratorCasing.asElement())
            .addElement('O', ofBlock(Blocks.glowstone, 0))
            .addElement('P', Casings.ElectromagneticallyIsolatedCasing.asElement())
            .addElement('Q', Casings.PeaceEnforcementCasing.asElement())
            .addElement('R', Casings.UEVSolenoidSuperconductorCoil.asElement())
            .addElement('S', Casings.CoherencePreservingPlasmaConduit.asElement())
            .addElement('T', Casings.ElectronPermeableNeutroniumCoatedGlass.asElement())
            .addElement('U', Casings.ConflictInducementCasing.asElement())
            .addElement('V', ofBlock(Blocks.glowstone, 0))
            .addElement('W', Casings.FineStructureConstantManipulator.asElement())
            .build();
    }

    private final List<MTEHatchNanite> naniteBuses = new ArrayList<>();
    private ColliderRingScan scan;
    private int ringCount;
    private int assignedRings, assignedThreads;
    private boolean overflow;

    public ThreeRingCollider(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private ThreeRingCollider(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new ThreeRingCollider(mName);
    }

    @Override
    public void onPreTick(IGregTechTileEntity tile, long tick) {
        super.onPreTick(tile, tick);
        if (scan == null || !tile.isServerSide()) return;
        boolean aligned = scan.matches(tile, getExtendedFacing());
        boolean checking = scan.checkingFirstRing();
        if (aligned) scan.tick();
        if (!aligned || scan.rings() != ringCount || checking != scan.checkingFirstRing()) checkStructure(true, tile);
        if (mMachine && assignedThreads != getTotalRecipeThreads()) updateSlotsForRings();
    }

    @Override
    protected void onStructureCheckFinished(IGregTechTileEntity tile) {
        super.onStructureCheckFinished(tile);
        if (mMachine && (assignedRings != ringCount || assignedThreads != getTotalRecipeThreads()))
            updateSlotsForRings();
    }

    private void updateSlotsForRings() {
        assignedRings = ringCount;
        assignedThreads = getTotalRecipeThreads();
        overflow = arrangeRecipeThreads(station -> station <= ringCount);
    }

    @Override
    public void stopMachine(@Nonnull ShutDownReason reason) {
        // A saved thread must survive the first few ticks while its ring is being verified.
        if (reason == ShutDownReasonRegistry.STRUCTURE_INCOMPLETE && scan != null && scan.checkingFirstRing()) return;
        super.stopMachine(reason);
    }

    @Override
    public void onRemoval() {
        detachScan();
        super.onRemoval();
    }

    @Override
    public void onUnload() {
        detachScan();
        super.onUnload();
    }

    private void detachScan() {
        if (scan != null) scan.close();
        scan = null;
        ringCount = 0;
    }

    @Override
    public IStructureDefinition<ThreeRingCollider> getStructureDefinition() {
        return StructureHolder.DEFINITION;
    }

    @Override
    public void construct(ItemStack stack, boolean hintsOnly) {
        for (var part : RingPiece.values()) {
            if (part.ordinal() > Math.max(1, stack.stackSize)) break;
            if (!hintsOnly && mMachine && part.ordinal() <= ringCount) continue;
            buildPiece(part.id, stack, hintsOnly, part.horizontal, part.vertical, part.depth);
        }
    }

    @Override
    public int survivalConstruct(ItemStack stack, int budget, ISurvivalBuildEnvironment environment) {
        for (var part : RingPiece.values()) {
            if (part.ordinal() > Math.max(1, stack.stackSize)) break;
            if (mMachine && part.ordinal() <= ringCount) continue;
            int placed = survivalBuildPiece(
                part.id,
                stack,
                part.horizontal,
                part.vertical,
                part.depth,
                budget,
                environment,
                false,
                true);
            if (placed >= 0) return placed;
            if (part != RingPiece.ENTRY && scan != null && !scan.loaded(part)) {
                // #tr gtnr.collider.unloaded
                // # Load the ring's chunks or use the advanced projector to continue construction.
                // # zh_CN 请加载环体所在区块，或使用高级投影仪继续建造。
                environment.getActor()
                    .addChatMessage(new ChatComponentTranslation("gtnr.collider.unloaded"));
                return 0;
            }
        }
        return -1;
    }

    @Override
    protected void checkMachineStructure(IGregTechTileEntity tile, ItemStack stack, List<StructureError> errors) {
        RingPiece entry = RingPiece.ENTRY;
        if (!checkPiece(entry.id, entry.horizontal, entry.vertical, entry.depth, errors)) {
            detachScan();
            return;
        }
        if (tile.getWorld() instanceof WorldServer world) {
            if (scan == null || !scan.matches(tile, getExtendedFacing())) {
                detachScan();
                scan = new ColliderRingScan(this, tile, world);
            }
            ringCount = scan.rings();
            // The projector captures real StructureLib visits when dismantling a formed machine.
            if (StructureLibAPI.isInstrumentEnabled()) {
                for (RingPiece piece : RingPiece.values()) {
                    if (piece != entry && piece.ordinal() <= ringCount)
                        checkPiece(piece.id, piece.horizontal, piece.vertical, piece.depth, errors);
                }
            }
            if (ringCount == 0) {
                // #tr gtnr.collider.checking
                // # Checking the injection ring
                // # zh_CN 正在校验注入环
                // #tr gtnr.collider.incomplete
                // # The injection ring is incomplete
                // # zh_CN 注入环结构不完整
                errors.add(
                    StructureErrors
                        .of(scan.checkingFirstRing() ? "gtnr.collider.checking" : "gtnr.collider.incomplete"));
            }
        } else {
            ringCount = 0;
            for (RingPiece piece : RingPiece.values()) {
                if (piece == entry) continue;
                if (!checkPiece(
                    piece.id,
                    piece.horizontal,
                    piece.vertical,
                    piece.depth,
                    ringCount == 0 ? errors : null)) break;
                ringCount++;
            }
        }
    }

    @Override
    protected void checkMachineHatches(List<StructureError> errors) {
        checkHatchMin(errors, InputBus.or(InputHatch), 1);
        checkHatchMin(errors, OutputBus.or(OutputHatch), 1);
        checkHatchMin(errors, Energy.or(ExoticEnergy), 1);
    }

    @Override
    protected RecipeThreadProcessingLogic createRecipeThreadProcessingLogic() {
        return new ColliderProcessingLogic();
    }

    @Override
    protected void onRecipeSlotsFreed() {
        if (overflow) updateSlotsForRings();
    }

    @Override
    public List<RecipeMap<?>> getAvailableRecipeMaps() {
        return RecipeHolder.MAPS;
    }

    private static int requiredRing(RecipeMap<?> map) {
        if (map == GTNRRecipeMaps.colliderCondensateRecipes) return 3;
        if (map == GTNRRecipeMaps.colliderBeamRecipes) return 2;
        return 1;
    }

    /** Shared by the live recipe check and the pattern terminal's read-only preflight. */
    public CheckRecipeResult checkRingRequirements(RecipeMap<?> map, GTRecipe recipe) {
        if (map == null || !getAvailableRecipeMaps().contains(map)) return CheckRecipeResultRegistry.NO_RECIPE;
        int required = requiredRing(map);
        if (ringCount < required) {
            // #tr GT5U.gui.text.recipe_result.gtnr.collider.beam
            // # Requires the second ring
            // # zh_CN 需要第二环
            // #tr GT5U.gui.text.recipe_result.gtnr.collider.condensate
            // # Requires the third ring
            // # zh_CN 需要第三环
            return required == 1 ? CheckRecipeResultRegistry.NO_RECIPE
                : SimpleCheckRecipeResult.ofFailure(required == 2 ? "gtnr.collider.beam" : "gtnr.collider.condensate");
        }
        if (required == 3 && !hasNanites(recipe.getMetadata(GTRecipeConstants.NANITE_TIERS))) {
            // #tr GT5U.gui.text.recipe_result.gtnr.collider.nanites
            // # Install a nanite of each required tier in containment buses
            // # zh_CN 请在纳米蜂群收容总线中装入所需的各档纳米蜂
            return SimpleCheckRecipeResult.ofFailure("gtnr.collider.nanites");
        }
        return CheckRecipeResultRegistry.SUCCESSFUL;
    }

    private boolean addNaniteBus(IGregTechTileEntity tile, int texture) {
        if (tile == null || !(tile.getMetaTileEntity() instanceof MTEHatchNanite bus)) return false;
        bus.updateTexture(texture);
        bus.updateCraftingIcon(getMachineCraftingIcon(), getBaseMetaTileEntity());
        addIfSmartInput(bus);
        naniteBuses.add(bus);
        return true;
    }

    @Override
    public void clearHatches() {
        super.clearHatches();
        naniteBuses.clear();
    }

    private boolean hasNanites(NaniteTier[] required) {
        if (required == null) return false;
        int installed = 0;
        for (var bus : validMTEList(naniteBuses)) {
            if (bus.getItemCount() < 1) continue;
            NaniteTier tier = NaniteTier.fromStack(bus.getItemStack());
            if (tier != null) installed |= 1 << tier.getTier();
        }
        for (NaniteTier tier : required) {
            if (tier == null || (installed & 1 << tier.getTier()) == 0) return false;
        }
        return true;
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection front, int color,
        boolean active, boolean redstone) {
        ITexture casing = Textures.BlockIcons.getCasingTextureForId(TEXTURE);
        if (side != front) return new ITexture[] { casing };
        if (!active) return new ITexture[] { casing, TextureFactory.builder()
            .addIcon(Textures.BlockIcons.OVERLAY_FRONT_LHC)
            .extFacing()
            .build() };
        return new ITexture[] { casing, TextureFactory.builder()
            .addIcon(
                ringCount < 2 ? Textures.BlockIcons.OVERLAY_FRONT_LHC_ACCELERATOR
                    : Textures.BlockIcons.OVERLAY_FRONT_LHC_COLLIDER)
            .extFacing()
            .build(),
            TextureFactory.builder()
                .addIcon(
                    ringCount < 2 ? Textures.BlockIcons.OVERLAY_FRONT_LHC_ACCELERATOR_GLOW
                        : Textures.BlockIcons.OVERLAY_FRONT_LHC_COLLIDER_GLOW)
                .extFacing()
                .glow()
                .build() };
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.three_ring_collider.name";
    }

    @Override
    public String getTooltipPath() {
        return "three-ring-collider";
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtnr.collider.type
        // # Particle fabrication and condensate assembly
        // # zh_CN 粒子加工与凝聚态装配
        return StatCollector.translateToLocal("gtnr.collider.type");
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        return Map.of(
            "middleThreads",
            RingPiece.MEDIUM.threads,
            "middleParallel",
            RingPiece.MEDIUM.parallel,
            "middleSpeed",
            RingPiece.MEDIUM.speed,
            "outerThreads",
            RingPiece.LARGE.threads,
            "outerParallel",
            RingPiece.LARGE.parallel,
            "outerSpeed",
            RingPiece.LARGE.speed);
    }

    @Override
    public String[] getInfoData() {
        List<String> lines = new ArrayList<>(List.of(super.getInfoData()));
        // #tr gtnr.collider.status
        // # Complete rings: %s / 3
        // # zh_CN 完整环数：%s / 3
        lines.add(StatCollector.translateToLocalFormatted("gtnr.collider.status", ringCount));
        return lines.toArray(String[]::new);
    }

    @Override
    public byte getUpdateData() {
        return (byte) ringCount;
    }

    @Override
    public void onValueUpdate(byte value) {
        ringCount = Math.clamp(value, 0, 3);
    }

    public int getRingCount() {
        return ringCount;
    }

    @Override
    protected IAlignmentLimits getInitialAlignmentLimits() {
        return (direction, rotation, flip) -> direction != ForgeDirection.UNKNOWN && direction.offsetY == 0
            && rotation == Rotation.NORMAL
            && flip == Flip.NONE;
    }

    @Override
    public boolean supportsMachineModeSwitch() {
        return false;
    }

    @Override
    public boolean searchesAllRecipeMaps() {
        return true;
    }

    @Override
    public String getMachineModeKey() {
        return getLocalNameKey();
    }

    @Override
    public boolean getDefaultHasMaintenanceChecks() {
        return false;
    }

    @Override
    public boolean shouldCheckMaintenance() {
        return false;
    }

    @Override
    protected boolean hasPerfectOverclock() {
        return true;
    }

    @Override
    protected boolean supportsRunningThreadOverclock() {
        return true;
    }

    @Override
    public int getMaxRecipeThreads() {
        return stage().threads;
    }

    @Override
    protected int getBaseParallelRecipes() {
        return stage().parallel;
    }

    @Override
    protected double getBaseSpeedMultiplier() {
        return stage().speed;
    }

    private RingPiece stage() {
        return switch (ringCount) {
            case 3 -> RingPiece.LARGE;
            case 2 -> RingPiece.MEDIUM;
            default -> RingPiece.SMALL;
        };
    }

    public enum RingPiece {

        ENTRY(5, 4, 0, 0, 0, 0),
        SMALL(-6, 4, 4, 16, 256, 10),
        MEDIUM(103, 4, -27, 32, 1024, 50),
        LARGE(142, 4, 39, 64, 4096, 100);

        final String id = name().toLowerCase(Locale.ROOT);
        public final int horizontal, vertical, depth;
        final int threads, parallel, speed;

        RingPiece(int horizontal, int vertical, int depth, int threads, int parallel, int speed) {
            this.horizontal = horizontal;
            this.vertical = vertical;
            this.depth = depth;
            this.threads = threads;
            this.parallel = parallel;
            this.speed = speed;
        }
    }

    private static final class StructureHolder {

        static final IStructureDefinition<ThreeRingCollider> DEFINITION = definition();
    }

    private static final class RecipeHolder {

        static final List<RecipeMap<?>> MAPS = List.of(
            GTNRRecipeMaps.colliderAccelerationRecipes,
            GTNRRecipeMaps.colliderTargetRecipes,
            GTNRRecipeMaps.colliderBeamRecipes,
            GTNRRecipeMaps.colliderCondensateRecipes);
    }

    private final class ColliderProcessingLogic extends CrossRecipeProcessingLogic {

        private int requiredRing;

        ColliderProcessingLogic() {
            super(ThreeRingCollider.this);
        }

        @Override
        @Nonnull
        protected CheckRecipeResult validateRecipe(@Nonnull GTRecipe recipe) {
            CheckRecipeResult result = super.validateRecipe(recipe);
            if (!result.wasSuccessful()) return result;
            RecipeMap<?> map = ThreeRingCollider.this.getRecipeMap();
            CheckRecipeResult requirements = checkRingRequirements(map, recipe);
            if (!requirements.wasSuccessful()) return requirements;
            requiredRing = requiredRing(map);
            return result;
        }

        @Override
        protected int getThreadStation() {
            return requiredRing;
        }

        @Override
        @Nonnull
        protected OverclockCalculator createOverclockCalculator(@Nonnull GTRecipe recipe) {
            // GT uses this duration both for the overclock and for possible sub-tick parallel expansion.
            return super.createOverclockCalculator(recipe)
                .setDurationUnderOneTickSupplier(() -> Math.max(1D, recipe.mDuration * speedBoost));
        }

        @Override
        @Nonnull
        protected CheckRecipeResult processRecipe() {
            CheckRecipeResult result = super.processRecipe();
            if (result.wasSuccessful() && getOutputItems() != null) {
                for (ItemStack stack : getOutputItems()) {
                    if (stack != null && stack.getItem() instanceof IonParticles
                        && IonParticles.getChargeState(stack) == 0) {
                        IonParticles.setChargeState(stack, randomCharge());
                    }
                }
            }
            return result;
        }

        private static int randomCharge() {
            // Native cyclotron weights for -5 .. -1 and +1 .. +6.
            int roll = ThreadLocalRandom.current()
                .nextInt(66);
            if (roll < 2) return -5;
            if (roll < 5) return -4;
            if (roll < 10) return -3;
            if (roll < 17) return -2;
            if (roll < 25) return -1;
            if (roll < 39) return 1;
            if (roll < 50) return 2;
            if (roll < 57) return 3;
            if (roll < 61) return 4;
            return roll < 64 ? 5 : 6;
        }
    }
}
