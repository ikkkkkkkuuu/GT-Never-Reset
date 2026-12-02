package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlock;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofChain;
import static com.xyp.gtneverreset.utils.structure.BTSStructures.noOverwrite;
import static com.xyp.gtneverreset.utils.structure.BTSStructures.optionalHatch;
import static gregtech.api.enums.HatchElement.Energy;
import static gregtech.api.enums.HatchElement.ExoticEnergy;
import static gregtech.api.enums.HatchElement.InputHatch;
import static gregtech.api.enums.HatchElement.OutputHatch;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.annotation.Nonnull;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;

import org.jetbrains.annotations.NotNull;

import com.google.common.io.ByteArrayDataInput;
import com.gtnewhorizon.structurelib.alignment.IAlignmentLimits;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.alignment.enumerable.Flip;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.IStructureElement;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.api.machine.MultiblockTooltipSource;
import com.xyp.gtneverreset.client.render.beyondthestars.homogeny.HomogenyRenderer;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.BlockSLCasing;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.BlockSLCasing2;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.BlockSLCasing3;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.HomogenyBlocks;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.SLBlocks;
import com.xyp.gtneverreset.common.fluid.beyondthestars.HomogenyFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLFluids;
import com.xyp.gtneverreset.common.gui.modularui.BTSChecklist;
import com.xyp.gtneverreset.common.gui.modularui.BTSFormat;
import com.xyp.gtneverreset.common.gui.modularui.BTSText;
import com.xyp.gtneverreset.common.gui.modularui.multiblock.HomogenyGui;
import com.xyp.gtneverreset.common.item.items.beyondthestars.HomogenyItems;
import com.xyp.gtneverreset.common.machine.hatch.MTEHatchGRBReceptor;
import com.xyp.gtneverreset.common.machine.hatch.ReceptorHatchElement;
import com.xyp.gtneverreset.common.machine.multiMachineBase.OwnerGate;
import com.xyp.gtneverreset.common.machine.tooltip.AutoMultiblockTooltipBuilder;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;
import com.xyp.gtneverreset.common.quasar.burst.BurstHost;
import com.xyp.gtneverreset.common.quasar.engine.BurstLink;
import com.xyp.gtneverreset.common.recipe.HomogenyRecipeMaps;
import com.xyp.gtneverreset.utils.structure.BTSShapes;
import com.xyp.gtneverreset.utils.structure.BTSStructures;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.casing.Casings;
import gregtech.api.enums.Textures;
import gregtech.api.enums.TierEU;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.logic.ProcessingLogic;
import gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.SimpleCheckRecipeResult;
import gregtech.api.render.TextureFactory;
import gregtech.api.structure.error.StructureError;
import gregtech.api.structure.error.StructureErrors;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gregtech.api.util.MultiblockTooltipBuilder;
import gregtech.api.util.OverclockCalculator;
import gregtech.api.util.shutdown.ShutDownReason;
import gregtech.api.util.shutdown.ShutDownReasonRegistry;
import gregtech.common.gui.modularui.multiblock.base.MTEMultiBlockBaseGui;
import gregtech.common.render.IMTERenderer;
import io.netty.buffer.ByteBuf;

/** A stellar mixer whose active tier is the lower of its installed upgrade and its completed structure. */
public final class HomogenyController extends MTEExtendedPowerMultiBlockBase<HomogenyController>
    implements ISurvivalConstructable, IMTERenderer, MultiblockTooltipSource {

    public static final String PIECE_T1 = "homog_t1";
    public static final String PIECE_T2 = "homog_t2";
    public static final String PIECE_T3 = "homog_t3";
    /** Pieces in tier order; the trigger stack (1..3) projects the first N. */
    private static final String[] PIECES = { PIECE_T1, PIECE_T2, PIECE_T3 };
    private static final String[] PIECE_NAMES = { "column + volute", "stirring ring", "outer ring + tail" };
    public static final int MAX_TIER = PIECES.length;
    public static final int[] PARALLELS = { 0, 1, 4, 16 };
    /** The milestone per upgrade: litres of the current tier's product mixed over the machine's life. */
    public static final long MILESTONE_LITRES = 100_000L;
    /** The install run, 10 minutes. */
    public static final int INSTALL_TICKS = 12_000;
    /**
     * Install progress marks the chunk for saving this often: nothing else touches a chunk whose only change is our
     * counter, so without it a restart reloaded the install as it was when it started.
     */
    private static final int SAVE_EVERY_TICKS = 20;
    private static final double MAX_LINK_SPEED_BONUS = 0.5;
    public static final long[] INSTALL_EUT = { 0, 0, TierEU.RECIPE_UXV, TierEU.RECIPE_MAX };

    private static final IIconContainer OVERLAY = Textures.BlockIcons
        .custom("gtneverreset:iconsets/OVERLAY_FRONT_HOMOGENY");
    private static final IIconContainer OVERLAY_GLOW = Textures.BlockIcons
        .custom("gtneverreset:iconsets/OVERLAY_FRONT_HOMOGENY_GLOW");
    private static final IIconContainer OVERLAY_ACTIVE = Textures.BlockIcons
        .custom("gtneverreset:iconsets/OVERLAY_FRONT_HOMOGENY_ACTIVE");
    private static final IIconContainer OVERLAY_ACTIVE_GLOW = Textures.BlockIcons
        .custom("gtneverreset:iconsets/OVERLAY_FRONT_HOMOGENY_ACTIVE_GLOW");

    /** Built once, lazily; NEI's multiblock preview reads it from a background thread. */
    private static volatile IStructureDefinition<HomogenyController> STRUCTURE_DEFINITION;

    /** Feed colours 0..2 and the product colour 3 (RGB) by tier: Raw Star Matter, ESPM, cyan; the product's. */
    private static final int[][] RENDER_PALETTE = { { 0xFF8A2A, 0xE040C0, 0x40C8FF, 0xE04ACF },
        { 0xFF8A2A, 0xE040C0, 0x40C8FF, 0xE04ACF }, { 0xE04ACF, 0xFFB040, 0x6A4AFF, 0x8FA8FF },
        { 0xFF7A2A, 0xE040C0, 0x6A4AFF, 0x40E0FF } };
    /** Client: the tier the vortex shows (0: not formed, draw nothing) and its four colours, as last sent. */

    private int installedTier = 1;
    private long mixedEspm;
    private long mixedDegenerate;
    private ItemStack escrow;
    private boolean installing;
    private int installTicks;

    private long pendingEspm;
    private long pendingDegenerate;
    private String lastNote = "";
    /** Why the install did not advance this tick ("" when it did). Server, not persisted. */
    private String installStall = "";

    private final BurstHost burstHost = new BurstHost();
    /** The running mix needs σ ≥ 1 (Entanglement Medium); restored from the run's outputs after a load. */
    private boolean runNeedsLink;

    /** P4: GRB Receptor Ports in the stirring ring's {@code g} cells (only while the ring counts). */
    private final ArrayList<MTEHatchGRBReceptor> receptors = new ArrayList<>();
    private final boolean[] pieceBuilt = new boolean[PIECES.length];
    private final String[] pieceFault = { "", "", "" };

    private int renderTier;
    private final int[] renderColours = RENDER_PALETTE[1].clone();
    /** Server: the last product colour (kept while idle). */
    private int lastProductColour = -1;

    public HomogenyController(int aID, String aName, String aNameRegional) {
        super(aID, aName, aNameRegional);
    }

    public HomogenyController(String aName) {
        super(aName);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity aTileEntity) {
        return new HomogenyController(this.mName);
    }

    @Override
    public void onPostTick(IGregTechTileEntity aBaseMetaTileEntity, long aTick) {
        super.onPostTick(aBaseMetaTileEntity, aTick);
        if (aBaseMetaTileEntity.isClientSide()) return;
        if (aTick % 20 == 0) {
            if (mMachine) burstSecond(aBaseMetaTileEntity);
            if (aTick % 40 == 0) sendRenderDataToClient(this);
            // Install progress, milestones, the pending mix totals and the burst counters change without an
            // inventory change, and GT marks a chunk for saving only on those: once a second, as the KEE and the
            // P4 machines do (B-112, P4-85).
            aBaseMetaTileEntity.markDirty();
        }
        if (!installing && mMaxProgresstime > 0 && !runConditionHolds()) {
            aBaseMetaTileEntity.setActive(false);
        }
        if (!installing) return;
        if (mStartUpCheck >= 0) return; // not walked yet after a load
        final boolean advanced = installTick();
        if (mMaxProgresstime == 0) aBaseMetaTileEntity.setActive(advanced); // a finishing mix keeps its own lamp
    }

    @Override
    public IStructureDefinition<HomogenyController> getStructureDefinition() {
        IStructureDefinition<HomogenyController> def = STRUCTURE_DEFINITION;
        if (def == null) {
            synchronized (HomogenyController.class) {
                def = STRUCTURE_DEFINITION;
                if (def == null) {
                    def = buildDefinition();
                    STRUCTURE_DEFINITION = def;
                }
            }
        }
        return def;
    }

    private static int hatchIndex() {
        return Casings.ReinforcedTemporalStructureCasing.getTextureId();
    }

    private static IStructureDefinition<HomogenyController> buildDefinition() {
        final Block c3 = HomogenyBlocks.slCasing3;
        final int index = hatchIndex();
        return StructureDefinition.<HomogenyController>builder()
            .addShape(PIECE_T1, BTSShapes.load(PIECE_T1))
            .addShape(PIECE_T2, BTSShapes.load(PIECE_T2))
            .addShape(PIECE_T3, BTSShapes.load(PIECE_T3))
            // ---- our casings (slCasing3) and the reused SL blocks
            .addElement('A', block(c3, BlockSLCasing3.STIRRING_BAND))
            .addElement('B', block(c3, BlockSLCasing3.SHEAR_HELIX))
            .addElement('C', block(c3, BlockSLCasing3.FEED_VESSEL))
            .addElement('D', block(c3, BlockSLCasing3.VORTEX_INLET))
            .addElement('E', crystalOrLens())
            .addElement('F', block(c3, BlockSLCasing3.ETERNITY_SHELL))
            .addElement('G', block(SLBlocks.slCasing, BlockSLCasing.GALACTIC_SHELL))
            .addElement('J', block(SLBlocks.slCasing2, BlockSLCasing2.LINING))
            .addElement('O', block(SLBlocks.slCasing, BlockSLCasing.BASTION))
            .addElement('P', block(SLBlocks.slCasing, BlockSLCasing.CASIMIR))
            // ---- pack blocks
            .addElement('K', casing(Casings.QuantumGlass))
            .addElement('Z', casing(Casings.QuantumGlass))
            .addElement('M', casing(Casings.ReinforcedTemporalStructureCasing))
            // Preview a plain shell unless the projector requests optional hatches.
            .addElement(
                'g',
                optionalHatch(
                    buildHatchAdder(HomogenyController.class).atLeast(
                        ReceptorHatchElement
                            .<HomogenyController>of(HomogenyController::addReceptor, HomogenyController::receptorCount))
                        .casingIndex(index)
                        .hint(4),
                    block(SLBlocks.slCasing, BlockSLCasing.GALACTIC_SHELL)))
            // ---- sockets: the hatch first, then the casing it falls back to
            .addElement(
                'h',
                buildHatchAdder(HomogenyController.class).atLeast(InputHatch)
                    .casingIndex(index)
                    .hint(1)
                    .buildAndChain(block(c3, BlockSLCasing3.FEED_VESSEL)))
            .addElement(
                'o',
                buildHatchAdder(HomogenyController.class).atLeast(OutputHatch)
                    .casingIndex(index)
                    .hint(2)
                    .buildAndChain(block(c3, BlockSLCasing3.STIRRING_BAND)))
            .addElement(
                'e',
                buildHatchAdder(HomogenyController.class).atLeast(Energy.or(ExoticEnergy))
                    .casingIndex(index)
                    .hint(3)
                    .buildAndChain(casing(Casings.ReinforcedTemporalStructureCasing)))
            .build();
    }

    private static IStructureElement<HomogenyController> casing(Casings casing) {
        return noOverwrite(casing.asElement());
    }

    private static IStructureElement<HomogenyController> block(Block block, int meta) {
        return noOverwrite(ofBlock(block, meta));
    }

    /** The lens glass keeps the T1 throat buildable before Ergomatter is available. */
    private static IStructureElement<HomogenyController> crystalOrLens() {
        return noOverwrite(
            ofChain(
                ofBlock(HomogenyBlocks.slCasing3, BlockSLCasing3.REGION_CRYSTAL),
                Casings.SpatiallyTranscendentGravitationalLens.asElement()));
    }

    /** Horizontal facings only: the Homogeny stands on its column. */
    @Override
    protected IAlignmentLimits getInitialAlignmentLimits() {
        return (d, r, f) -> d.offsetY == 0 && r.isNotRotated() && f == Flip.NONE;
    }

    private void resetWalk() {
        receptors.clear();
        Arrays.fill(pieceBuilt, false);
        Arrays.fill(pieceFault, "");
    }

    @Override
    public void checkMachine(IGregTechTileEntity aBaseMetaTileEntity, ItemStack aStack, List<StructureError> errors) {
        resetWalk();
        final int[] o = BTSShapes.offset(PIECE_T1);
        if (!checkPiece(PIECE_T1, o[0], o[1], o[2], errors)) return;
        pieceBuilt[0] = true;
        // The optional rings, each with its own error list so nothing they report un-forms T1. Cumulative: a ring
        // counts only while every ring below it counts; a ring that does not count drops its feed hatches.
        final List<StructureError> ring = new ArrayList<>();
        boolean below = true;
        for (int i = 1; i < PIECES.length; i++) {
            ring.clear();
            final int mark = mInputHatches.size();
            final int rMark = receptors.size();
            final int[] at = BTSShapes.offset(PIECES[i]);
            pieceBuilt[i] = checkPiece(PIECES[i], at[0], at[1], at[2], ring);
            pieceFault[i] = pieceBuilt[i] || ring.isEmpty() ? ""
                : String.valueOf(
                    BTSStructures.oneLine(
                        ring.get(0)
                            .getDisplayString()));
            below = below && pieceBuilt[i];
            if (!below) {
                while (mInputHatches.size() > mark) mInputHatches.remove(mInputHatches.size() - 1);
                while (receptors.size() > rMark) receptors.remove(receptors.size() - 1);
            }
        }
        collectTooltipStructureRequirements(errors);
    }

    @Override
    public void collectTooltipStructureRequirements(List<StructureError> errors) {
        if (!StructureTooltipHooks.onCheckHatches(this, 1, StructureTooltipHooks.UNLIMITED, InputHatch)
            && mInputHatches.isEmpty()) {
            // #tr gtneverreset.beyond_the_stars.structure.homogeny.feed
            // # The Homogeny needs at least one Input Hatch on a Feed Vessel top
            // # zh_CN 恒星均质机至少需要在供料罐顶安装一个液体输入仓
            errors.add(StructureErrors.of("gtneverreset.beyond_the_stars.structure.homogeny.feed"));
        }
        if (!StructureTooltipHooks.onCheckHatches(this, 1, StructureTooltipHooks.UNLIMITED, OutputHatch)
            && mOutputHatches.isEmpty()) {
            // #tr gtneverreset.beyond_the_stars.structure.homogeny.output
            // # The Homogeny needs at least one Output Hatch on the discharge throat
            // # zh_CN 恒星均质机至少需要在排料口安装一个液体输出仓
            errors.add(StructureErrors.of("gtneverreset.beyond_the_stars.structure.homogeny.output"));
        }
        if (!StructureTooltipHooks.onCheckHatches(this, 1, StructureTooltipHooks.UNLIMITED, Energy, ExoticEnergy)
            && getExoticAndNormalEnergyHatchList().isEmpty()) {
            // #tr gtneverreset.beyond_the_stars.structure.homogeny.energy
            // # The Homogeny needs at least one Energy or Laser Hatch on the bottom cap rim
            // # zh_CN 恒星均质机至少需要在底盖边缘安装一个能源仓或激光仓
            errors.add(StructureErrors.of("gtneverreset.beyond_the_stars.structure.homogeny.energy"));
        }
        StructureTooltipHooks.onCheckHatches(
            this,
            0,
            StructureTooltipHooks.UNLIMITED,
            ReceptorHatchElement
                .<HomogenyController>of(HomogenyController::addReceptor, HomogenyController::receptorCount));
    }

    public boolean addReceptor(IGregTechTileEntity te, int casingIndex) {
        if (te == null) return false;
        final IMetaTileEntity mte = te.getMetaTileEntity();
        if (mte instanceof MTEHatchGRBReceptor) {
            ((MTEHatchGRBReceptor) mte).updateTexture(casingIndex);
            receptors.add((MTEHatchGRBReceptor) mte);
            return true;
        }
        return false;
    }

    public int receptorCount() {
        int n = 0;
        for (MTEHatchGRBReceptor r : receptors) if (r != null && r.isValid()) n++;
        return n;
    }

    /** The stirring ring's receptor ports (server state, read-only). */
    public List<MTEHatchGRBReceptor> receptors() {
        return Collections.unmodifiableList(receptors);
    }

    public boolean pieceStands(int index) {
        return mMachine && index >= 0 && index < PIECES.length && pieceBuilt[index];
    }

    private static int tiersFor(ItemStack stack) {
        final int size = stack == null ? 1 : stack.stackSize;
        return Math.max(1, Math.min(MAX_TIER, size));
    }

    /** The projector stack size selects how many pieces to build. */
    @Override
    public void construct(ItemStack stackSize, boolean hintsOnly) {
        final int n = tiersFor(stackSize);
        for (int i = 0; i < n; i++) {
            final int[] o = BTSShapes.offset(PIECES[i]);
            buildPiece(PIECES[i], stackSize, hintsOnly, o[0], o[1], o[2]);
        }
    }

    /** Survival auto-place in tier order; a ring starts once every piece before it is complete. -1 when done. */
    @Override
    public int survivalConstruct(ItemStack stackSize, int elementBudget, ISurvivalBuildEnvironment env) {
        final int n = tiersFor(stackSize);
        if (mMachine && structureTier() >= n) return -1;
        final int budget = BTSStructures.survivalBudget(elementBudget);
        for (int i = 0; i < n; i++) {
            final int[] o = BTSShapes.offset(PIECES[i]);
            if (BTSStructures.autoPlacePaused(this, PIECES[i], o[0], o[1], o[2], env)) return 0;
            final int built = survivalBuildPiece(PIECES[i], stackSize, o[0], o[1], o[2], budget, env, false, true);
            if (built >= 0) return built;
        }
        return -1;
    }

    @Override
    public RecipeMap<?> getRecipeMap() {
        return HomogenyRecipeMaps.HOMOGENY;
    }

    @Override
    protected ProcessingLogic createProcessingLogic() {
        return new ProcessingLogic() {

            @Nonnull
            @Override
            protected CheckRecipeResult validateRecipe(@Nonnull GTRecipe recipe) {
                if (recipe.mSpecialValue > tier()) {
                    // #tr GT5U.gui.text.recipe_result.gtneverreset.beyond_the_stars.homogeny.tier
                    // # Needs a higher Homogeny tier: build the next ring and install its core
                    // # zh_CN 需要更高等级的恒星均质机：建造下一层搅拌环并安装核心
                    return SimpleCheckRecipeResult.ofFailure("gtneverreset.beyond_the_stars.homogeny.tier");
                }
                if (quasarSigma() < minSigma(recipe)) {
                    // #tr GT5U.gui.text.recipe_result.gtneverreset.beyond_the_stars.homogeny.stability
                    // # Needs a Quasar link: GRB Receptor Ports on the stirring ring
                    // # zh_CN 需要类星体连接：在搅拌环安装伽马射线暴接收仓
                    return SimpleCheckRecipeResult.ofFailure("gtneverreset.beyond_the_stars.homogeny.stability");
                }
                return super.validateRecipe(recipe);
            }

            @Nonnull
            @Override
            protected OverclockCalculator createOverclockCalculator(@Nonnull GTRecipe recipe) {
                return super.createOverclockCalculator(recipe).setNoOverclock(true);
            }
        }.setMaxParallelSupplier(this::maxParallel)
            .setSpeedBonusSupplier(() -> 1.0 / speedFactor());
    }

    /** The installed and formed tier determines burst demand. */
    public double burstDemand() {
        final int t = tier();
        return t >= 3 ? BurstLink.HOMOGENY_T3 : t == 2 ? BurstLink.HOMOGENY_T2 : 0;
    }

    /**
     * Mean σ over 60 seconds, suppressed while its quasar is frozen or unloaded.
     */
    public double quasarSigma() {
        return receptorCount() == 0 || burstDemand() <= 0 ? 0 : burstHost.sigmaInForce();
    }

    /**
     * The speed factor σ gives at T2 / T3: 1 + 0.5·min(σ, 1), so the vortex runs at up to 6x (T2, 4 parallels) or 24x
     * (T3, 16 parallels) the T1 rate. 1 at T1 or with no link. Fixed when a mix starts.
     */
    public double speedFactor() {
        return tier() >= 2 ? 1.0 + MAX_LINK_SPEED_BONUS * Math.min(1.0, Math.max(0, quasarSigma())) : 1.0;
    }

    /**
     * The sigma a recipe needs: Entanglement Medium (SL-H21) needs 1. Degenerate Stellar Mixture never does (Eye T6
     * needs it before any quasar exists), nor does anything else.
     */
    static double minSigma(GTRecipe recipe) {
        if (recipe == null || recipe.mFluidOutputs == null) return 0;
        for (FluidStack out : recipe.mFluidOutputs) {
            if (out != null && out.getFluid() != null && out.getFluid() == HomogenyFluids.entanglementMedium) return 1;
        }
        return 0;
    }

    /** True while the running mix may progress: a mix that needs σ ≥ 1 pauses below it (kept, never voided). */
    private boolean runConditionHolds() {
        return !runNeedsLink || quasarSigma() >= 1.0;
    }

    /** Once a second: read the ring's ports (they learn their host) and report to the feeding quasars. */
    private void burstSecond(IGregTechTileEntity base) {
        if (receptors.isEmpty() || base.getWorld() == null) return;
        final String key = "homogeny@" + base.getWorld().provider.dimensionId
            + ":"
            + base.getXCoord()
            + ","
            + base.getYCoord()
            + ","
            + base.getZCoord();
        burstHost.second(receptors, key, "Homogeny", Math.max(BurstLink.HOMOGENY_T2, burstDemand()), 0);
    }

    public BurstHost burstHost() {
        return burstHost;
    }

    /** Encoded GUI text describing the measured Quasar link. */
    public String burstLine() {
        if (receptorCount() == 0) return "";
        if (burstDemand() <= 0) {
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.link.upgrade
            // # Quasar link: it speeds the Homogeny up from installed T2 (%s)
            // # zh_CN 类星体连接：恒星均质机安装 T2 核心后可获得加速（%s）
            return BTSText.lang("gtneverreset.beyond_the_stars.gui.homogeny.link.upgrade", burstHost.linkLine());
        }
        if (burstHost.paused()) {
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.link.paused
            // # %s (link paused: speed x1, Entanglement Medium paused)
            // # zh_CN %s（连接暂停：速度 ×1，纠缠介质混合暂停）
            return BTSText.lang("gtneverreset.beyond_the_stars.gui.homogeny.link.paused", burstHost.linkLine());
        }
        // #tr gtneverreset.beyond_the_stars.gui.homogeny.link.active
        // # Quasar link σ %s (demand %s): speed x%s
        // # zh_CN 类星体连接 σ %s（需求 %s）：速度 ×%s
        final String active = BTSText.lang(
            "gtneverreset.beyond_the_stars.gui.homogeny.link.active",
            BTSFormat.f2(quasarSigma()),
            BTSFormat.buEuShort(burstDemand()),
            BTSFormat.f2(speedFactor()));
        // #tr gtneverreset.beyond_the_stars.gui.homogeny.link.medium
        // # , Entanglement Medium open
        // # zh_CN ，可混合纠缠介质
        return BTSText.cat(
            active,
            quasarSigma() >= 1 ? BTSText.lang("gtneverreset.beyond_the_stars.gui.homogeny.link.medium") : "",
            BTSText.lit(" | " + burstHost.linkLine()));
    }

    /** Keep in-flight mixes when a block is missing or a footprint chunk is unavailable. */
    @Override
    public void stopMachine(@Nonnull ShutDownReason reason) {
        if (ShutDownReasonRegistry.STRUCTURE_INCOMPLETE.getID()
            .equals(reason.getID())) return;
        super.stopMachine(reason);
    }

    /** "the run is kept and resumes when the structure is whole again" while a run waits on a broken structure. */
    public String structurePauseNote() {
        return !mMachine && mMaxProgresstime > 0
            ? "PAUSED: the structure is incomplete; the run is kept and resumes when it is whole again"
            : "";
    }

    /** Pauses Entanglement Medium production while the rolling link σ is below 1. */
    @Override
    protected void runMachine(IGregTechTileEntity aBaseMetaTileEntity, long aTick) {
        if (mMaxProgresstime > 0 && !runConditionHolds()) return;
        super.runMachine(aBaseMetaTileEntity, aTick);
    }

    @Override
    @Nonnull
    public CheckRecipeResult checkProcessing() {
        pendingEspm = 0;
        pendingDegenerate = 0;
        runNeedsLink = false;
        if (installing) {
            // #tr GT5U.gui.text.recipe_result.gtneverreset.beyond_the_stars.homogeny.installing
            // # Installing an upgrade core: the Homogeny is offline until the install run ends
            // # zh_CN 正在安装升级核心。安装完成前恒星均质机将暂停混合
            return SimpleCheckRecipeResult.ofFailure("gtneverreset.beyond_the_stars.homogeny.installing");
        }
        final CheckRecipeResult result = super.checkProcessing();
        if (result.wasSuccessful() && mOutputFluids != null) {
            for (FluidStack out : mOutputFluids) {
                if (out == null) continue;
                final Fluid f = out.getFluid();
                if (f == SLFluids.excitedStellarPlasma) pendingEspm += out.amount;
                else if (f == HomogenyFluids.degenerateStellarMixture) pendingDegenerate += out.amount;
                else if (f == HomogenyFluids.entanglementMedium) runNeedsLink = true;
            }
        }
        return result;
    }

    /** The milestones count what was actually mixed (a run stopped part-way counts nothing). */
    @Override
    protected void outputAfterRecipe() {
        super.outputAfterRecipe();
        mixedEspm += pendingEspm;
        mixedDegenerate += pendingDegenerate;
        pendingEspm = 0;
        pendingDegenerate = 0;
        markDirtyBase();
    }

    /** The core that takes the Homogeny from {@code tier - 1} to {@code tier}, or null. */
    public static Item coreFor(int tier) {
        return tier == 2 ? HomogenyItems.homogenyTier2Core : tier == 3 ? HomogenyItems.homogenyTier3Core : null;
    }

    /** Litres of the current tier's product mixed so far (the milestone toward the next tier). */
    public long milestoneProgress() {
        return installedTier == 1 ? mixedEspm : installedTier == 2 ? mixedDegenerate : 0;
    }

    public boolean milestoneMet() {
        return installedTier < MAX_TIER && milestoneProgress() >= MILESTONE_LITRES;
    }

    public ItemStack escrow() {
        return escrow;
    }

    public boolean isInstalling() {
        return installing;
    }

    public double installFraction() {
        return installing ? Math.min(1.0, installTicks / (double) INSTALL_TICKS) : -1;
    }

    /** Why the install cannot start now, or "" if it can. Server state. */
    public String installBlocker() {
        if (installing) {
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.blocker.installing
            // # an install is already running
            // # zh_CN 安装正在进行中
            return text("blocker.installing");
        }
        if (installedTier >= MAX_TIER) {
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.blocker.max
            // # the Homogeny is at T%s
            // # zh_CN 恒星均质机已达 T%s
            return text("blocker.max", MAX_TIER);
        }
        if (!mMachine) {
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.blocker.structure
            // # the structure is not formed
            // # zh_CN 结构尚未成型
            return text("blocker.structure");
        }
        final int next = installedTier + 1;
        if (structureTier() < next) {
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.blocker.ring
            // # build the %s (T%s) first
            // # zh_CN 先建成%s（T%s）
            return text("blocker.ring", ringName(next - 1), next);
        }
        if (!milestoneMet()) {
            final Fluid fluid = installedTier == 1 ? SLFluids.excitedStellarPlasma
                : HomogenyFluids.degenerateStellarMixture;
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.blocker.milestone
            // # mix %s L of %s first (%s L so far)
            // # zh_CN 先混合 %s L %s（已混合 %s L）
            return text("blocker.milestone", fmt(MILESTONE_LITRES), BTSText.fluid(fluid), fmt(milestoneProgress()));
        }
        if (!nextCoreInEscrow()) {
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.blocker.core
            // # right-click the Homogeny Tier %s Core onto the controller
            // # zh_CN 手持恒星均质机 %s 级核心右键控制器
            return text("blocker.core", next == 2 ? "II" : "III");
        }
        return "";
    }

    /** Begins the paid install after the currently running mix finishes. Server side. */
    public String beginInstall() {
        final String blocker = installBlocker();
        if (!blocker.isEmpty()) {
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.install.refused
            // # Cannot install: %s.
            // # zh_CN 无法安装：%s。
            return BTSText.resolve(text("install.refused", BTSText.resolve(blocker)));
        }
        installing = true;
        installTicks = 0;
        // #tr gtneverreset.beyond_the_stars.gui.homogeny.install.started
        // # Install T%s started
        // # zh_CN 已开始安装 T%s 核心
        lastNote = text("install.started", installedTier + 1);
        markDirtyBase();
        scheduleRecipeCheckImmediate();
        // #tr gtneverreset.beyond_the_stars.gui.homogeny.install.started.chat
        // # Install run started: %s s offline at %s EU/t.
        // # zh_CN 安装已开始：停机 %s 秒，消耗 %s EU/t。
        return BTSText.resolve(text("install.started.chat", INSTALL_TICKS / 20, fmt(INSTALL_EUT[installedTier + 1])));
    }

    /** The paid run consumes the escrowed core and permanently unlocks the next tier. */
    private void completeInstall() {
        installedTier = Math.min(MAX_TIER, installedTier + 1);
        escrow = null;
        installing = false;
        installTicks = 0;
        // #tr gtneverreset.beyond_the_stars.gui.homogeny.install.finished
        // # Installed T%s
        // # zh_CN 已安装 T%s 核心
        lastNote = text("install.finished", installedTier);
        markDirtyBase();
        // Recheck now because the input hatches may already be full.
        scheduleRecipeCheckImmediate();
    }

    /**
     * One install tick: pays the EU/t and advances; completes at the end. True if it advanced. An Install pressed while
     * a mix runs waits for that mix (no new one starts while installing), so a Homogeny fed without a gap (ME stocking)
     * needs no stopping first.
     */
    private boolean installTick() {
        final IGregTechTileEntity base = getBaseMetaTileEntity();
        if (mMaxProgresstime > 0) {
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.stall.mix
            // # waiting for the running mix to finish
            // # zh_CN 等待当前混合结束
            installStall = text("stall.mix");
            return false;
        }
        if (!mMachine) {
            installStall = text("blocker.structure");
            return false;
        }
        if (base == null || !base.isAllowedToWork()) {
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.stall.disabled
            // # the controller is disabled
            // # zh_CN 控制器已停用
            installStall = text("stall.disabled");
            return false;
        }
        final long eut = INSTALL_EUT[Math.min(MAX_TIER, installedTier + 1)];
        if (!drainEnergyInput(eut)) {
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.stall.power
            // # not enough power (%s EU/t)
            // # zh_CN 供电不足（需要 %s EU/t）
            installStall = text("stall.power", fmt(eut));
            return false;
        }
        installStall = "";
        installTicks++;
        if (installTicks >= INSTALL_TICKS) completeInstall();
        else if (installTicks % SAVE_EVERY_TICKS == 0) markDirtyBase(); // else a restart reloads the last save
        return true;
    }

    /** Right-click holding a Homogeny core: puts the next tier's core into escrow (one item). */
    @Override
    public boolean onRightclick(IGregTechTileEntity aBaseMetaTileEntity, EntityPlayer aPlayer) {
        final ItemStack held = aPlayer.getHeldItem();
        if (held != null && (held.getItem() == HomogenyItems.homogenyTier2Core
            || held.getItem() == HomogenyItems.homogenyTier3Core)) {
            if (aBaseMetaTileEntity.isServerSide()) {
                final String line;
                boolean taken = false;
                final Item wanted = coreFor(installedTier + 1);
                if (escrow != null) {
                    // #tr gtneverreset.beyond_the_stars.gui.homogeny.escrow.occupied
                    // # The escrow already holds %s (sneak-punch to take it back).
                    // # zh_CN 已存入 %s。空手潜行左击可取回。
                    line = text("escrow.occupied", escrow.getDisplayName());
                } else if (wanted == null) {
                    // #tr gtneverreset.beyond_the_stars.gui.homogeny.escrow.max
                    // # The Homogeny is at T%s and needs no core.
                    // # zh_CN 恒星均质机已达 T%s，无需存入核心。
                    line = text("escrow.max", MAX_TIER);
                } else if (held.getItem() != wanted) {
                    // #tr gtneverreset.beyond_the_stars.gui.homogeny.escrow.wrong
                    // # This Homogeny is T%s and takes %s next.
                    // # zh_CN 此恒星均质机为 T%s，下一级需要 %s。
                    line = text("escrow.wrong", installedTier, new ItemStack(wanted).getDisplayName());
                } else {
                    escrow = GTUtility.copyAmount(1, held);
                    taken = true;
                    if (!aPlayer.capabilities.isCreativeMode) {
                        held.stackSize--;
                        if (held.stackSize <= 0) {
                            aPlayer.inventory.setInventorySlotContents(aPlayer.inventory.currentItem, null);
                        }
                    }
                    markDirtyBase();
                    final String blocker = installBlocker();
                    if (blocker.isEmpty()) {
                        // #tr gtneverreset.beyond_the_stars.gui.homogeny.escrow.ready
                        // # %s in escrow. Press Install in the GUI (or use a screwdriver).
                        // # zh_CN 已存入 %s，请在界面按「安装」或使用螺丝刀。
                        line = text("escrow.ready", escrow.getDisplayName());
                    } else {
                        // #tr gtneverreset.beyond_the_stars.gui.homogeny.escrow.wait
                        // # %s in escrow. Before Install: %s.
                        // # zh_CN 已存入 %s。安装之前：%s。
                        line = text("escrow.wait", escrow.getDisplayName(), BTSText.resolve(blocker));
                    }
                }
                GTUtility.sendChatToPlayer(
                    aPlayer,
                    (taken ? EnumChatFormatting.AQUA : EnumChatFormatting.YELLOW) + BTSText.resolve(line));
            }
            return true;
        }
        return super.onRightclick(aBaseMetaTileEntity, aPlayer);
    }

    /** Sneak-punch with an empty hand returns the escrowed core, cancelling an install in progress. */
    @Override
    public void onLeftclick(IGregTechTileEntity aBaseMetaTileEntity, EntityPlayer aPlayer) {
        super.onLeftclick(aBaseMetaTileEntity, aPlayer);
        if (!aBaseMetaTileEntity.isServerSide() || aPlayer == null
            || !aPlayer.isSneaking()
            || aPlayer.getHeldItem() != null
            || escrow == null) return;
        // QA-B15: only the owner (or the owner's team) takes the escrowed core and cancels an install
        // #tr gtnr.bts.chat.homogeny.take_core
        // # take the escrowed core
        // # zh_CN 取回托管中的升级核心
        if (!OwnerGate
            .check(aBaseMetaTileEntity, aPlayer, new ChatComponentTranslation("gtnr.bts.chat.homogeny.take_core")))
            return;
        final ItemStack core = escrow;
        final boolean cancelled = installing;
        escrow = null;
        installing = false;
        installTicks = 0;
        markDirtyBase();
        if (cancelled) scheduleRecipeCheckImmediate(); // mixing resumes without waiting for a hatch event
        if (!aPlayer.inventory.addItemStackToInventory(core)) aPlayer.dropPlayerItemWithRandomChoice(core, false);
        // #tr gtneverreset.beyond_the_stars.gui.homogeny.escrow.returned
        // # Escrow returned: %s.
        // # zh_CN 已取回 %s。
        // #tr gtneverreset.beyond_the_stars.gui.homogeny.escrow.cancelled
        // # Escrow returned: %s. The install run was cancelled.
        // # zh_CN 已取回 %s，安装已取消。
        GTUtility.sendChatToPlayer(
            aPlayer,
            BTSText.resolve(text(cancelled ? "escrow.cancelled" : "escrow.returned", core.getDisplayName())));
    }

    /** Screwdriver: starts the install run (the GUI's Install button), or says what is missing. */
    @Override
    public void onScrewdriverRightClick(ForgeDirection side, EntityPlayer aPlayer, float aX, float aY, float aZ,
        ItemStack aTool) {
        final IGregTechTileEntity base = getBaseMetaTileEntity();
        if (base != null && base.isServerSide()) GTUtility.sendChatToPlayer(aPlayer, beginInstall());
    }

    private void markDirtyBase() {
        final IGregTechTileEntity base = getBaseMetaTileEntity();
        if (base != null) base.markDirty();
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity aBaseMetaTileEntity, ForgeDirection side, ForgeDirection aFacing,
        int colorIndex, boolean aActive, boolean redstoneLevel) {
        final ITexture base = Casings.ReinforcedTemporalStructureCasing.getCasingTexture();
        if (side != aFacing) return new ITexture[] { base };
        return new ITexture[] { base, TextureFactory.builder()
            .addIcon(aActive ? OVERLAY_ACTIVE : OVERLAY)
            .extFacing()
            .build(),
            TextureFactory.builder()
                .addIcon(aActive ? OVERLAY_ACTIVE_GLOW : OVERLAY_GLOW)
                .extFacing()
                .glow()
                .build() };
    }

    @Override
    protected MultiblockTooltipBuilder createTooltip() {
        return new AutoMultiblockTooltipBuilder().addAutoTooltipWithIntro(this)
            .toolTipFinisher(EnumChatFormatting.AQUA, 1);
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtneverreset.beyond_the_stars.tooltip.homogeny.type
        // # Mixer, Homogeny
        // # zh_CN 搅拌机、恒星均质机
        return StatCollector.translateToLocal("gtneverreset.beyond_the_stars.tooltip.homogeny.type");
    }

    @Override
    public String getTooltipPath() {
        return "homogeny";
    }

    @Override
    public TooltipStats getTooltipStats() {
        return new TooltipStats(PARALLELS[1], Double.NaN, Double.NaN, false);
    }

    @Override
    public List<TieredPart> getTooltipTieredParts() {
        return List.of();
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        return Map.of(
            "parallelT2",
            PARALLELS[2],
            "parallelT3",
            PARALLELS[3],
            "milestone",
            fmt(MILESTONE_LITRES),
            "minutes",
            INSTALL_TICKS / 20 / 60,
            "powerT2",
            fmt(INSTALL_EUT[2]),
            "powerT3",
            fmt(INSTALL_EUT[3]),
            "demandT2",
            BurstLink.HOMOGENY_T2,
            "demandT3",
            BurstLink.HOMOGENY_T3,
            "fullLinkSpeed",
            1.0 + MAX_LINK_SPEED_BONUS);
    }

    @Override
    public List<String> getTooltipStructureNotes() {
        // @formatter:off
        // #tr gtnr.bts.tooltip.homogeny.projector
        // # Use 1 controller in the projector to preview the column, 2 for the stirring ring, and 3 for the outer ring. The rings must form in order.
        // # zh_CN 投影仪内放入 1 个控制器可预览混合柱，2 个加入搅拌环，3 个加入外环。各环须按顺序成型。
        final String projector = StatCollector.translateToLocal("gtnr.bts.tooltip.homogeny.projector");
        // #tr gtnr.bts.tooltip.homogeny.receptors
        // # Optional slots use casing unless projector channel %s is set. Building will preserve existing hatches and other tile entities.
        // # zh_CN 投影仪设置 %s 通道后才会提示可选仓室，默认提示外壳。搭建时会保留已放置的仓室及其他方块实体。
        // #tr gtnr.bts.tooltip.homogeny.controller
        // # The controller sits at the tip of the discharge throat.
        // # zh_CN 控制器位于排料口末端。
        final String controller = StatCollector.translateToLocal("gtnr.bts.tooltip.homogeny.controller");
        // #tr gtnr.bts.tooltip.homogeny.reservoirs
        // # Input hatches go on top of the feed vessels. Output hatches go on either face of the discharge throat.
        // # zh_CN 液体输入仓装在供料罐顶部，液体输出仓可装在排料口的任一侧。
        final String reservoirs = StatCollector.translateToLocal("gtnr.bts.tooltip.homogeny.reservoirs");
        // #tr gtnr.bts.tooltip.homogeny.power
        // # Energy or laser hatches go on the bottom cap rim. GRB Receptor Ports go on the outside of the stirring ring.
        // # zh_CN 能源仓或激光仓装在底盖边缘，伽马射线暴接收仓装在搅拌环外侧。
        final String power = StatCollector.translateToLocal("gtnr.bts.tooltip.homogeny.power");
        // @formatter:on
        return List.of(
            controller,
            reservoirs,
            power,
            projector,
            StatCollector.translateToLocalFormatted(
                "gtnr.bts.tooltip.homogeny.receptors",
                BTSStructures.OPTIONAL_HATCH_CHANNEL));
    }

    /** "T2 (installed T2, structure T3), 4 parallels". Server state. */
    public String headLine() {
        if (!mMachine) return "Not formed (installed T" + installedTier
            + ")"
            + (structurePauseNote().isEmpty() ? "" : ": " + structurePauseNote());
        return "Homogeny T" + tier()
            + " (installed T"
            + installedTier
            + ", structure T"
            + structureTier()
            + "), "
            + maxParallel()
            + (maxParallel() == 1 ? " parallel" : " parallels");
    }

    /** "stirring ring FORMED, outer ring + tail absent (...)". Server state. */
    public String ringLine() {
        final StringBuilder sb = new StringBuilder("Rings: ");
        for (int i = 1; i < PIECES.length; i++) {
            if (i > 1) sb.append(", ");
            sb.append(PIECE_NAMES[i])
                .append(' ')
                .append(
                    pieceBuilt[i] ? "FORMED" : pieceFault[i].isEmpty() ? "absent" : "absent (" + pieceFault[i] + ")");
        }
        return sb.toString();
    }

    /** The upgrade line: milestone, escrow, install state. "" at T3. Server state. */
    public String upgradeLine() {
        if (installedTier >= MAX_TIER && !installing) return "";
        final int next = installedTier + 1;
        final StringBuilder sb = new StringBuilder("Upgrade to T").append(next)
            .append(": milestone ")
            .append(fmt(Math.min(MILESTONE_LITRES, milestoneProgress())))
            .append(" / ")
            .append(fmt(MILESTONE_LITRES))
            .append(" L ")
            .append(installedTier == 1 ? "ESPM" : "Degenerate")
            .append(", core ")
            .append(escrow == null ? "not in escrow" : "in escrow")
            .append(", ring ")
            .append(structureTier() >= next ? "built" : "missing");
        return sb.toString();
    }

    /** The install line while one runs, else what Install would say. Server state. */
    public String installLine() {
        if (installing) {
            return "Installing T" + (installedTier + 1)
                + ": "
                + String.format(Locale.ROOT, "%.1f%%", installFraction() * 100)
                + " ("
                + fmt((INSTALL_TICKS - installTicks) / 20)
                + " s left)"
                + (installStall.isEmpty() ? "" : ", paused: " + BTSText.resolve(installStall));
        }
        if (installedTier >= MAX_TIER) return "";
        final String blocker = installBlocker();
        return blocker.isEmpty() ? "Ready to install: press Install" : "Install: " + BTSText.resolve(blocker);
    }

    public String lastNote() {
        return lastNote;
    }

    /** The status lines the scanner and the creative build print. Server state. */
    public List<String> statusLines() {
        final List<String> out = new ArrayList<>();
        out.add(headLine());
        out.add(ringLine());
        out.add(
            "Sockets: feed " + mInputHatches.size()
                + ", output "
                + mOutputHatches.size()
                + ", energy "
                + getExoticAndNormalEnergyHatchList().size());
        out.add(
            "Mixed so far: " + fmt(mixedEspm)
                + " L Excited Stellar Plasma Mixture, "
                + fmt(mixedDegenerate)
                + " L Degenerate Stellar Mixture");
        final String up = upgradeLine();
        if (!up.isEmpty()) out.add(up);
        final String burst = burstLine();
        if (!burst.isEmpty()) out.add(BTSText.resolve(burst));
        if (mMaxProgresstime > 0 && !runConditionHolds()) {
            out.add("Entanglement Medium PAUSED: the quasar link is below σ 1 (the mix is kept)");
        }
        final String inst = installLine();
        if (!inst.isEmpty()) out.add(inst);
        if (!lastNote.isEmpty()) out.add("Last: " + BTSText.resolve(lastNote));
        return out;
    }

    @Override
    public String[] getInfoData() {
        final List<String> info = new ArrayList<>(Arrays.asList(super.getInfoData()));
        info.addAll(statusLines());
        return info.toArray(new String[0]);
    }

    /** The next tier's three upgrade requirements and their server-side status. */
    public BTSChecklist upgradeChecklist() {
        final BTSChecklist c = new BTSChecklist();
        if (installedTier >= MAX_TIER) return c;
        final int next = installedTier + 1;
        final String g = "gtneverreset.beyond_the_stars.gui.homogeny.";
        final long have = milestoneProgress();
        final Fluid product = installedTier == 1 ? SLFluids.excitedStellarPlasma
            : HomogenyFluids.degenerateStellarMixture;
        c.add(
            milestoneMet(),
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.chk.mixed
            // # Mixed
            // # zh_CN 累计混合量
            BTSText.lang(g + "chk.mixed"),
            BTSText.lit(BTSFormat.haveNeed(Math.min(have, MILESTONE_LITRES), MILESTONE_LITRES) + " L"),
            BTSChecklist.frac(have, MILESTONE_LITRES),
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.chk.mixed.tip
            // # %s mixed at this tier: %s / %s L (the milestone)
            // # zh_CN 本级累计混合 %s：%s / %s L（升级里程碑）
            BTSText.lang(
                g + "chk.mixed.tip",
                BTSText.fluid(product),
                fmt(Math.min(have, MILESTONE_LITRES)),
                fmt(MILESTONE_LITRES)));
        final boolean core = nextCoreInEscrow();
        c.add(
            core,
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.chk.core
            // # Tier %s Core
            // # zh_CN %s 级核心
            BTSText.lang(g + "chk.core", next == 2 ? "II" : "III"),
            BTSText.lang(
                core ? "gtneverreset.beyond_the_stars.gui.eye.chk.escrow.in"
                    : "gtneverreset.beyond_the_stars.gui.eye.chk.escrow.out"),
            -1,
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.chk.core.tip
            // # Right-click it onto the controller; sneak-punch with an empty hand returns it
            // # zh_CN 手持核心右键控制器存入核心。空手潜行左击可取回。
            BTSText.lang(g + "chk.core.tip"));
        final boolean ring = structureTier() >= next;
        c.add(
            ring,
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.chk.ring
            // # %s built
            // # zh_CN 建成%s
            BTSText.lang(g + "chk.ring", BTSText.key(g + (next == 2 ? "ring.stir" : "ring.outer"))),
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.chk.ring.built
            // # built
            // # zh_CN 已建成
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.chk.ring.absent
            // # absent
            // # zh_CN 缺失
            BTSText.lang(g + (ring ? "chk.ring.built" : "chk.ring.absent")),
            -1,
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.chk.ring.tip
            // # The hologram projector at stack size %s builds it
            // # zh_CN 使用 %s 个全息投影仪可投影此结构
            pieceFault[next - 1].isEmpty() ? BTSText.lang(g + "chk.ring.tip", next)
                : BTSText.lit(pieceFault[next - 1]));
        return c;
    }

    @Override
    protected boolean useMui2() {
        return true;
    }

    @Override
    protected @NotNull MTEMultiBlockBaseGui<?> getGui() {
        return new HomogenyGui(this);
    }

    public boolean isFormedForGui() {
        return mMachine;
    }

    @Override
    public boolean hasRunningText() {
        return false;
    }

    /** Preserve upgrade milestones and escrow both in the tile and when the controller is wrenched. */
    private void writeState(NBTTagCompound nbt) {
        nbt.setInteger("btsHomTier", installedTier);
        nbt.setLong("btsHomEspm", mixedEspm);
        nbt.setLong("btsHomDegenerate", mixedDegenerate);
        if (escrow != null) nbt.setTag("btsHomEscrow", escrow.writeToNBT(new NBTTagCompound()));
        else nbt.removeTag("btsHomEscrow");
        nbt.setBoolean("btsHomInstalling", installing);
        nbt.setInteger("btsHomInstallTicks", installTicks);
    }

    @Override
    public void saveNBTData(NBTTagCompound aNBT) {
        super.saveNBTData(aNBT);
        writeState(aNBT);
        aNBT.setLong("btsHomPendEspm", pendingEspm);
        aNBT.setLong("btsHomPendDeg", pendingDegenerate);
        aNBT.setString("btsHomNote", lastNote);
        burstHost.save(aNBT, "btsHomLink");
    }

    @Override
    public void setItemNBT(NBTTagCompound aNBT) {
        super.setItemNBT(aNBT);
        writeState(aNBT);
    }

    @Override
    public void loadNBTData(NBTTagCompound aNBT) {
        super.loadNBTData(aNBT);
        installedTier = aNBT.hasKey("btsHomTier") ? Math.max(1, Math.min(MAX_TIER, aNBT.getInteger("btsHomTier"))) : 1;
        mixedEspm = aNBT.getLong("btsHomEspm");
        mixedDegenerate = aNBT.getLong("btsHomDegenerate");
        escrow = aNBT.hasKey("btsHomEscrow") ? ItemStack.loadItemStackFromNBT(aNBT.getCompoundTag("btsHomEscrow"))
            : null;
        installing = aNBT.getBoolean("btsHomInstalling");
        installTicks = aNBT.getInteger("btsHomInstallTicks");
        pendingEspm = aNBT.getLong("btsHomPendEspm");
        burstHost.load(aNBT, "btsHomLink");
        pendingDegenerate = aNBT.getLong("btsHomPendDeg");
        runNeedsLink = false;
        if (mOutputFluids != null) {
            for (FluidStack out : mOutputFluids) {
                if (out != null && out.getFluid() != null && out.getFluid() == HomogenyFluids.entanglementMedium) {
                    runNeedsLink = true;
                }
            }
        }
        lastNote = aNBT.getString("btsHomNote");
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void renderTESR(double x, double y, double z, float partialTicks) {
        HomogenyRenderer.render(this, x, y, z, partialTicks);
    }

    /** The whole machine (its centre stands 34 blocks from the controller, the T3 ring 70 from the centre). */
    @Override
    public AxisAlignedBB getRenderBoundingBox(int x, int y, int z) {
        return AxisAlignedBB.getBoundingBox(x - 110, y - 40, z - 110, x + 111, y + 41, z + 111);
    }

    @Override
    public double getMaxRenderDistanceSquared() {
        return 256.0 * 256.0;
    }

    /** Server: the tier (0 unformed) and the feed and product colours, every 2 s (render-only, never saved). */
    @Override
    public void encodeRenderData(ByteBuf buf) {
        final int t = mMachine ? Math.max(1, tier()) : 0;
        buf.writeByte(t);
        final int[] pal = RENDER_PALETTE[Math.max(1, Math.min(MAX_TIER, t))];
        final int[] c = pal.clone();
        int n = 0;
        final ArrayList<FluidStack> stored = mMachine ? getStoredFluids() : null;
        if (stored != null) {
            for (FluidStack fs : stored) {
                if (n >= 3 || fs == null || fs.getFluid() == null || fs.amount <= 0) continue;
                final int rgb = fs.getFluid()
                    .getColor(fs) & 0xFFFFFF;
                if (rgb == 0xFFFFFF || rgb == 0) continue;
                boolean dup = false;
                for (int i = 0; i < n; i++) dup |= c[i] == rgb;
                if (!dup) c[n++] = rgb;
            }
        }
        if (mOutputFluids != null && mMaxProgresstime > 0) {
            for (FluidStack out : mOutputFluids) {
                if (out == null || out.getFluid() == null) continue;
                final int rgb = out.getFluid()
                    .getColor(out) & 0xFFFFFF;
                if (rgb != 0xFFFFFF && rgb != 0) lastProductColour = rgb;
                break;
            }
        }
        if (lastProductColour >= 0) c[3] = lastProductColour;
        for (int v : c) buf.writeInt(v);
    }

    /** Client. */
    @Override
    public void decodeRenderData(ByteArrayDataInput in) {
        renderTier = in.readByte();
        for (int i = 0; i < 4; i++) renderColours[i] = in.readInt();
    }

    /** Client: the tier the vortex shows (0: draw nothing). */
    public int renderTier() {
        return renderTier;
    }

    /** Client: feed colour 0..2 or the product colour 3, RGB. */
    public int renderColour(int i) {
        return renderColours[i];
    }

    @Override
    public boolean supportsVoidProtection() {
        return true;
    }

    @Override
    public boolean supportsBatchMode() {
        return true;
    }

    @Override
    public boolean supportsInputSeparation() {
        return false;
    }

    @Override
    public boolean supportsSingleRecipeLocking() {
        return true;
    }

    @Override
    public boolean getDefaultHasMaintenanceChecks() {
        return false;
    }

    @Override
    public boolean shouldCheckMaintenance() {
        return false;
    }

    /** Structural tier: T1 piece = 1, + stirring ring = 2, + outer ring = 3 (cumulative). 0 if unformed. Server. */
    public int structureTier() {
        if (!mMachine) return 0;
        int tier = 1;
        while (tier < PIECES.length && pieceBuilt[tier]) tier++;
        return tier;
    }

    /** The tier the Homogeny runs at: {@code min(installed, structure)}. 0 if unformed. Server state. */
    public int tier() {
        return Math.min(installedTier, structureTier());
    }

    public int installedTier() {
        return installedTier;
    }

    public int maxParallel() {
        return PARALLELS[Math.max(0, Math.min(MAX_TIER, tier()))];
    }

    /** Why ring {@code index} failed its last walk (its first structure error, one line), or "". Server state. */
    public String pieceFault(int index) {
        return index >= 0 && index < PIECES.length ? pieceFault[index] : "";
    }

    /** True while the escrow holds the core of the next tier. Server state. */
    public boolean nextCoreInEscrow() {
        return escrow != null && installedTier < MAX_TIER && escrow.getItem() == coreFor(installedTier + 1);
    }

    /** Why a started install run is not advancing ("" while it advances). Server state. */
    public String installStall() {
        return installStall;
    }

    /** Ticks left in the install run (0 when none runs). Server state. */
    public int installTicksLeft() {
        return installing ? Math.max(0, INSTALL_TICKS - installTicks) : 0;
    }

    private static String text(String key, Object... args) {
        return BTSText.lang("gtneverreset.beyond_the_stars.gui.homogeny." + key, args);
    }

    private static String ringName(int index) {
        return BTSText.key("gtneverreset.beyond_the_stars.gui.homogeny." + (index == 1 ? "ring.stir" : "ring.outer"));
    }

    private static String fmt(long amount) {
        return BTSFormat.exact(amount);
    }
}
