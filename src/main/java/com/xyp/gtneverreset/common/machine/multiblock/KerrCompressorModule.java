package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlock;
import static com.xyp.gtneverreset.utils.structure.BTSStructures.noOverwrite;
import static gregtech.api.enums.HatchElement.Energy;
import static gregtech.api.enums.HatchElement.ExoticEnergy;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.InputHatch;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.enums.HatchElement.OutputHatch;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static net.minecraft.util.StatCollector.translateToLocal;

import java.util.Arrays;
import java.util.Collection;
import java.util.Map;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;

import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.api.machine.MultiblockTooltipSource;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.BlockSLCasing2;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.SLBlocks;
import com.xyp.gtneverreset.common.gui.modularui.BTSText;
import com.xyp.gtneverreset.common.machine.kerr.KerrSlot;
import com.xyp.gtneverreset.common.machine.multiMachineBase.KerrModuleBase;
import com.xyp.gtneverreset.common.recipe.KerrRecipeMaps;
import com.xyp.gtneverreset.common.recipe.gtneverreset.QuasarDensityRecipes;
import com.xyp.gtneverreset.utils.structure.BTSShapes;

import gregtech.api.casing.Casings;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.SimpleCheckRecipeResult;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.MultiblockTooltipBuilder;
import gregtech.api.util.tooltip.MarkdownTooltipLoader;

/**
 * KERR REDESIGN: the Kerr Compressor Module, MTE base+17 (28117). A separate machine standing in
 * the KEE's south arc (docs/kerr-redesign.md). It searches GT's compressor and
 * neutronium-compressor maps (the Black Hole Compressor's) and {@link KerrRecipeMaps#DENSITY}
 * together, so it has no machine modes: the inputs pick the map. A DENSITY recipe needs the linked
 * KEE at Kerr T2 with at least 128 SM.
 * <p>
 * Its controller is the arc's outer shell cell below the T2 reinforcement band (the old core cell
 * above it is an I/O socket now, see the exporter). Sockets ({@code c}) take GT's standard input /
 * output buses and hatches and its own energy; at least 1 in, 1 out and 1 energy.
 */
public class KerrCompressorModule extends KerrModuleBase<KerrCompressorModule> implements MultiblockTooltipSource {

    private static final IIconContainer[] OVERLAYS = {
        Textures.BlockIcons.custom("gtneverreset:beyond_the_stars/iconsets/OVERLAY_FRONT_KERR_COMPRESSOR"),
        Textures.BlockIcons.custom("gtneverreset:beyond_the_stars/iconsets/OVERLAY_FRONT_KERR_COMPRESSOR_GLOW"),
        Textures.BlockIcons.custom("gtneverreset:beyond_the_stars/iconsets/OVERLAY_FRONT_KERR_COMPRESSOR_ACTIVE"),
        Textures.BlockIcons
            .custom("gtneverreset:beyond_the_stars/iconsets/OVERLAY_FRONT_KERR_COMPRESSOR_ACTIVE_GLOW") };

    /** Built once, lazily; NEI's multiblock preview reads it from a background thread. */
    private static volatile IStructureDefinition<KerrCompressorModule> STRUCTURE_DEFINITION;

    public KerrCompressorModule(int aID, String aName, String aNameRegional) {
        super(aID, aName, aNameRegional);
    }

    public KerrCompressorModule(String aName) {
        super(aName);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity aTileEntity) {
        return new KerrCompressorModule(this.mName);
    }

    @Override
    public KerrSlot slot() {
        return KerrSlot.COMPRESSOR;
    }

    @Override
    public IStructureDefinition<KerrCompressorModule> getStructureDefinition() {
        IStructureDefinition<KerrCompressorModule> def = STRUCTURE_DEFINITION;
        if (def == null) {
            synchronized (KerrCompressorModule.class) {
                def = STRUCTURE_DEFINITION;
                if (def == null) {
                    def = StructureDefinition.<KerrCompressorModule>builder()
                        .addShape(
                            KerrErgosphereEngineController.PIECE_COMPRESSOR,
                            BTSShapes.load(KerrErgosphereEngineController.PIECE_COMPRESSOR))
                        .addElement('G', noOverwrite(Casings.ParticleBeamGuidancePipeCasing.asElement()))
                        .addElement('I', noOverwrite(Casings.BackgroundRadiationAbsorbentCasing.asElement()))
                        .addElement('J', noOverwrite(ofBlock(SLBlocks.slCasing2, BlockSLCasing2.LINING)))
                        .addElement('K', noOverwrite(Casings.HawkingRadiationRealignmentFocus.asElement()))
                        .addElement(
                            'c',
                            buildHatchAdder(KerrCompressorModule.class)
                                .atLeast(InputBus, InputHatch, OutputBus, OutputHatch, Energy.or(ExoticEnergy))
                                .casingIndex(Casings.BackgroundRadiationAbsorbentCasing.textureId)
                                .hint(1)
                                .buildAndChain(noOverwrite(Casings.BackgroundRadiationAbsorbentCasing.asElement())))
                        .build();
                    STRUCTURE_DEFINITION = def;
                }
            }
        }
        return def;
    }

    // ============================================================================ recipes

    @Override
    public RecipeMap<?> getRecipeMap() {
        return RecipeMaps.compressorRecipes;
    }

    /**
     * Searched together, in this order; NEI's catalyst index reads it too. DENSITY goes FIRST: its
     * recipe (SL-K05) takes molten SpaceTime, and the coremod's neutronium-compressor recipe turns 72 L
     * of molten SpaceTime alone into an Eternal Singularity, so with DENSITY searched last a T2 module
     * fed for SL-K05 made Eternal Singularities instead (dev-server test, B-56). A DENSITY match also
     * hides GT's maps ({@link #shadowsLaterMaps}) on a Kerr T2: while the gate is shut (under 128 SM) the module
     * waits with "density" and keeps the SL-K05 inputs, and SL-K05 starts once the gate opens. On a T1 nothing is
     * hidden (S-09).
     */
    @Nonnull
    @Override
    public Collection<RecipeMap<?>> getAvailableRecipeMaps() {
        return Arrays.<RecipeMap<?>>asList(
            KerrRecipeMaps.DENSITY,
            RecipeMaps.compressorRecipes,
            RecipeMaps.neutroniumCompressorRecipes);
    }

    /**
     * SL-K05 inputs wait for the DENSITY gate; they never fall through to GT's maps. Only once the linked KEE has its
     * Density Upgrade (S-09): on a Kerr T1 the gate can never open, so a DENSITY match hid GT's compressor maps for
     * good and the module idled on inputs GT's maps would take.
     */
    @Override
    protected boolean shadowsLaterMaps(@Nonnull RecipeMap<?> map) {
        if (map != KerrRecipeMaps.DENSITY) return false;
        final KerrErgosphereEngineController kee = kee();
        return kee != null && kee.densityInstalled();
    }

    /**
     * P4: the running recipe needs the KEE's quasar link (SL-Q23, the Superdense refinery). Set when the recipe is
     * validated, saved with the run, so a restart mid-run keeps the condition.
     */
    private boolean runNeedsLink;

    /**
     * DENSITY needs the linked KEE at Kerr T2 holding at least 128 SM (SL-K05). P4's Quasar Seed (SL-Q09) and
     * Superdense refinery (SL-Q23) need 256 SM, and the refinery also a quasar link on the KEE at σ ≥ 1 (60 s mean,
     * quasar-p4.md §3.1, R.3).
     */
    @Nullable
    @Override
    protected CheckRecipeResult gateRecipe(@Nonnull GTRecipe recipe) {
        if (!KerrRecipeMaps.DENSITY.getAllRecipes()
            .contains(recipe)) {
            runNeedsLink = false;
            return null;
        }
        densityAsked = true;
        if (!recipeGateOpen())
            return SimpleCheckRecipeResult.ofFailure("gtneverreset.beyond_the_stars.kerr.module.density");
        final KerrErgosphereEngineController kee = kee();
        final double minMass = QuasarDensityRecipes.densityMinMass(recipe);
        if (minMass > 0 && (kee == null || kee.mass() < minMass)) {
            return SimpleCheckRecipeResult.ofFailure("gtneverreset.beyond_the_stars.kerr.module.density256");
        }
        final boolean needsLink = QuasarDensityRecipes.densityNeedsLink(recipe);
        if (needsLink && !linkHolds(kee)) {
            return SimpleCheckRecipeResult.ofFailure("gtneverreset.beyond_the_stars.kerr.module.quasarlink");
        }
        runNeedsLink = needsLink;
        return null;
    }

    /**
     * QA-A12: the last recipe check met a DENSITY recipe (its inputs are in the module), so the Densification line
     * concerns the player. Without it a T1 compressor showed an amber "needs Kerr T2" all the time, which read as
     * "this module needs T2" although GT's compressor recipes run at T1. Server state.
     */
    private boolean densityAsked;

    private static boolean linkHolds(@Nullable KerrErgosphereEngineController kee) {
        return kee != null && kee.burstSigma() >= QuasarDensityRecipes.SUPERDENSE_MIN_SIGMA;
    }

    @Override
    @Nonnull
    public CheckRecipeResult checkProcessing() {
        runNeedsLink = false;
        densityAsked = false;
        final CheckRecipeResult r = super.checkProcessing();
        if (!r.wasSuccessful()) runNeedsLink = false;
        return r;
    }

    /** A Superdense run pauses (kept, never voided) while the KEE's link is below σ 1. */
    @Override
    protected boolean runConditionHolds() {
        return !runNeedsLink || linkHolds(kee());
    }

    /** Bit 0 the DENSITY gate (T2, 128 SM), bit 1 256 SM, bit 2 the quasar link at σ ≥ 1. */
    @Override
    protected int gateState() {
        final KerrErgosphereEngineController kee = kee();
        int bits = recipeGateOpen() ? 1 : 0;
        if (bits != 0 && kee.mass() >= QuasarDensityRecipes.DENSITY_P4_MIN_MASS) bits |= 2;
        if (linkHolds(kee)) bits |= 4;
        return bits;
    }

    @Override
    public void saveNBTData(NBTTagCompound aNBT) {
        super.saveNBTData(aNBT);
        if (runNeedsLink) aNBT.setBoolean("btsKerrRunLink", true);
    }

    @Override
    public void loadNBTData(NBTTagCompound aNBT) {
        super.loadNBTData(aNBT);
        runNeedsLink = aNBT.getBoolean("btsKerrRunLink");
    }

    /** The DENSITY gate: a linked open hole at Kerr T2 with at least 128 SM. */
    @Override
    public boolean recipeGateOpen() {
        final KerrErgosphereEngineController kee = kee();
        return kee != null && kee.isHoleOpen()
            && kee.densityInstalled()
            && kee.mass() >= KerrErgosphereEngineController.DENSIFY_MIN_MASS;
    }

    /** The DENSITY gate, live: what is missing, or that it is open. */
    @Override
    public String gateLine() {
        if (!densityAsked && !recipeGateOpen()) return "";
        final KerrErgosphereEngineController kee = kee();
        if (kee == null || !kee.isHoleOpen()) {
            // #tr gtnr.bts.gui.kerr_densification.needs_hole
            // # §8Densification: needs a linked Kerr T2 hole of %s SM
            // # zh_CN §8克尔增密需要连接克尔引擎 T2 和质量为 %s SM 的黑洞。
            return BTSText.lang(
                "gtnr.bts.gui.kerr_densification.needs_hole",
                (int) KerrErgosphereEngineController.DENSIFY_MIN_MASS);
        }
        if (!kee.densityInstalled()) {
            // #tr gtnr.bts.gui.kerr_densification.needs_upgrade
            // # §7Densification: needs Kerr T2 (Density Upgrade in the KEE)
            // # zh_CN §7克尔增密需要克尔 T2。请在引擎上安装密度升级。
            return BTSText.lang("gtnr.bts.gui.kerr_densification.needs_upgrade");
        }
        if (kee.mass() < KerrErgosphereEngineController.DENSIFY_MIN_MASS) {
            // #tr gtnr.bts.gui.kerr_densification.low_mass
            // # §7Densification: needs %s SM (hole %s SM)
            // # zh_CN §7克尔增密需要 %s SM，当前质量为 %s SM。
            return BTSText.lang(
                "gtnr.bts.gui.kerr_densification.low_mass",
                (int) KerrErgosphereEngineController.DENSIFY_MIN_MASS,
                KerrErgosphereEngineController.fmt(kee.mass()));
        }
        final String refining;
        if (mMaxProgresstime > 0 && !runConditionHolds()) {
            // #tr gtnr.bts.gui.kerr_densification.paused
            // # §e; Superdense refining PAUSED: the KEE's quasar link is below σ 1
            // # zh_CN §e。超致密精炼已暂停，类星体链路 σ 低于 1。
            refining = BTSText.lang("gtnr.bts.gui.kerr_densification.paused");
        } else if (kee.mass() < QuasarDensityRecipes.DENSITY_P4_MIN_MASS) {
            // #tr gtnr.bts.gui.kerr_densification.seed_mass
            // # §7; Quasar Seed and Superdense need %s SM
            // # zh_CN §7。类星体种子和超致密精炼配方需要 %s SM。
            refining = BTSText
                .lang("gtnr.bts.gui.kerr_densification.seed_mass", (int) QuasarDensityRecipes.DENSITY_P4_MIN_MASS);
        } else if (linkHolds(kee)) {
            // #tr gtnr.bts.gui.kerr_densification.link
            // # §b; Superdense: quasar link σ %s
            // # zh_CN §b。超致密精炼的类星体链路 σ 为 %s。
            refining = BTSText
                .lang("gtnr.bts.gui.kerr_densification.link", KerrErgosphereEngineController.fmt(kee.burstSigma()));
        } else {
            // #tr gtnr.bts.gui.kerr_densification.needs_link
            // # §7; Superdense needs a quasar link on the KEE at σ ≥ 1
            // # zh_CN §7。超致密精炼需要在克尔引擎建立 σ ≥ 1 的类星体链路。
            refining = BTSText.lang("gtnr.bts.gui.kerr_densification.needs_link");
        }
        // #tr gtnr.bts.gui.kerr_densification.available
        // # §bDensification: available (Kerr T2, %s SM)
        // # zh_CN §b可进行克尔增密（克尔 T2，%s SM）
        return BTSText.cat(
            BTSText.lang("gtnr.bts.gui.kerr_densification.available", KerrErgosphereEngineController.fmt(kee.mass())),
            refining);
    }

    // ============================================================================ looks

    @Override
    protected ITexture casingTexture() {
        return Casings.BackgroundRadiationAbsorbentCasing.getCasingTexture();
    }

    @Override
    protected IIconContainer[] overlays() {
        return OVERLAYS;
    }

    @Override
    protected MultiblockTooltipBuilder createTooltip() {
        final String piece = KerrErgosphereEngineController.PIECE_COMPRESSOR;
        final int[] size = BTSShapes.size(piece);
        final MultiblockTooltipBuilder tt = new MultiblockTooltipBuilder();
        // @formatter:off
        // #tr gtnr.bts.tooltip.kerr_compressor.type
        // # Compressor, Neutronium Compressor, Kerr Densification
        // # zh_CN 压缩机、中子锭压缩机、克尔增密
        // @formatter:on
        tt.addMachineType(translateToLocal("gtnr.bts.tooltip.kerr_compressor.type"));
        MarkdownTooltipLoader.STANDARD
            .loadStandardPath(new ResourceLocation(GTNeverReset.MODID, getTooltipPath()), getTooltipVars())
            .forEach(tt::addInfo);
        tt.beginStructureBlock(size[0], size[1], size[2], false);
        // @formatter:off
        // #tr gtnr.bts.tooltip.kerr_compressor.controller
        // # South arc, outer face, below the Kerr T2 band
        // # zh_CN 南侧弧段的外侧，位于克尔 T2 环带下方
        // @formatter:on
        tt.addController(translateToLocal("gtnr.bts.tooltip.kerr_compressor.controller"));
        // @formatter:off
        // #tr gtnr.bts.tooltip.kerr_compressor.radiation_casing
        // # Background Radiation Absorbent Casing
        // # zh_CN 本底辐射吸收机械方块
        // @formatter:on
        tt.addCasingInfoExactly(
            translateToLocal("gtnr.bts.tooltip.kerr_compressor.radiation_casing"),
            bom(piece, 'I'),
            false);
        // #tr gtnr.bts.tooltip.kerr_compressor.lining
        // # Harmonic Lining
        // # zh_CN 谐振衬板
        tt.addCasingInfoExactly(translateToLocal("gtnr.bts.tooltip.kerr_compressor.lining"), bom(piece, 'J'), false);
        // @formatter:off
        // #tr gtnr.bts.tooltip.kerr_compressor.hawking_focus
        // # Hawking Radiation Realignment Focus
        // # zh_CN 霍金辐射重调焦点
        // @formatter:on
        tt.addCasingInfoExactly(
            translateToLocal("gtnr.bts.tooltip.kerr_compressor.hawking_focus"),
            bom(piece, 'K'),
            false);
        // @formatter:off
        // #tr gtnr.bts.tooltip.kerr_compressor.pipe
        // # Particle Beam Guidance Pipe Casing
        // # zh_CN 粒子束引导管道机械方块
        // @formatter:on
        tt.addCasingInfoExactly(translateToLocal("gtnr.bts.tooltip.kerr_compressor.pipe"), bom(piece, 'G'), false);
        // #tr gtnr.bts.tooltip.kerr_compressor.any_socket
        // # Any arc socket
        // # zh_CN 任一弧段仓位
        String socket = translateToLocal("gtnr.bts.tooltip.kerr_compressor.any_socket");
        // @formatter:off
        // #tr gtnr.bts.tooltip.kerr_compressor.io_socket
        // # Any arc socket (bus or hatch, at least 1)
        // # zh_CN 任一弧段仓位（总线或流体仓，至少 1 个）
        // @formatter:on
        String inputOutput = translateToLocal("gtnr.bts.tooltip.kerr_compressor.io_socket");
        tt.addInputBus("1+", inputOutput, 1);
        tt.addInputHatch("0+", socket, 1);
        tt.addOutputBus("1+", inputOutput, 1);
        tt.addOutputHatch("0+", socket, 1);
        // @formatter:off
        // #tr gtnr.bts.tooltip.kerr_compressor.energy
        // # Any arc socket (1 laser or up to 2 energy hatches)
        // # zh_CN 任一弧段仓位（1 个激光输入仓或最多 2 个能源仓）
        // @formatter:on
        tt.addEnergyHatch("1-2", translateToLocal("gtnr.bts.tooltip.kerr_compressor.energy"), 1);
        // @formatter:off
        // #tr gtnr.bts.tooltip.kerr_compressor.maintenance
        // # No maintenance hatch.
        // # zh_CN 无需维护仓。
        // @formatter:on
        tt.addStructureInfo(translateToLocal("gtnr.bts.tooltip.kerr_compressor.maintenance"));
        return tt.toolTipFinisher("Beyond-the-Stars");
    }

    @Override
    public String getTooltipPath() {
        return "kerr-compressor-module";
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        return Map.of(
            "parallelFactor",
            KerrErgosphereEngineController.PARALLEL_PER_TIER,
            "maxSpeed",
            (int) KerrErgosphereEngineController.MAX_SPEED,
            "minMass",
            (int) KerrErgosphereEngineController.DENSIFY_MIN_MASS + " SM",
            "seedMass",
            (int) QuasarDensityRecipes.DENSITY_P4_MIN_MASS + " SM");
    }

    static int bom(String piece, char c) {
        try {
            return BTSShapes.count(piece, c);
        } catch (RuntimeException missing) {
            return 0;
        }
    }
}
