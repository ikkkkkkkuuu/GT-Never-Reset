package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlock;
import static com.xyp.gtneverreset.common.gui.modularui.BTSTip.hint;
import static com.xyp.gtneverreset.common.gui.modularui.BTSTip.num;
import static com.xyp.gtneverreset.common.gui.modularui.BTSTip.parallel;
import static com.xyp.gtneverreset.common.gui.modularui.BTSTip.speed;
import static com.xyp.gtneverreset.common.gui.modularui.BTSTip.term;
import static com.xyp.gtneverreset.utils.structure.BTSStructures.noOverwrite;
import static gregtech.api.enums.HatchElement.Energy;
import static gregtech.api.enums.HatchElement.ExoticEnergy;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.InputHatch;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.enums.HatchElement.OutputHatch;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;

import java.util.Arrays;
import java.util.Collection;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import net.minecraft.nbt.NBTTagCompound;

import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.BlockSLCasing2;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.SLBlocks;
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
public class KerrCompressorModule extends KerrModuleBase<KerrCompressorModule> {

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
        // QA-A12: only once Densification inputs are in, or while its gate is open
        if (!densityAsked && !recipeGateOpen()) return "";
        final KerrErgosphereEngineController kee = kee();
        if (kee == null || !kee.isHoleOpen()) {
            return "§8Densification: needs a linked Kerr T2 hole of 128 SM";
        }
        if (!kee.densityInstalled()) {
            return "§7Densification: needs Kerr T2 (Density Upgrade in the KEE)";
        }
        if (kee.mass() < KerrErgosphereEngineController.DENSIFY_MIN_MASS) {
            return "§7Densification: needs 128 SM (hole " + KerrErgosphereEngineController.fmt(kee.mass()) + " SM)";
        }
        final String p4;
        if (mMaxProgresstime > 0 && !runConditionHolds()) {
            p4 = "§e; Superdense refining PAUSED: the KEE's quasar link is below σ 1";
        } else if (kee.mass() < QuasarDensityRecipes.DENSITY_P4_MIN_MASS) {
            p4 = "§7; Quasar Seed and Superdense need 256 SM";
        } else {
            p4 = linkHolds(kee)
                ? "§b; Superdense: quasar link σ " + KerrErgosphereEngineController.fmt(kee.burstSigma())
                : "§7; Superdense needs a quasar link on the KEE at σ ≥ 1";
        }
        return "§bDensification: available (Kerr T2, " + KerrErgosphereEngineController.fmt(kee.mass()) + " SM)" + p4;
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
        final String p = KerrErgosphereEngineController.PIECE_COMPRESSOR;
        final int[] size = BTSShapes.size(p);
        final MultiblockTooltipBuilder tt = new MultiblockTooltipBuilder();
        tt.addMachineType("Compressor, Neutronium Compressor, Kerr Densification")
            .addInfo("Compresses with the black hole of a " + term("Kerr Ergosphere Engine") + ".")
            .addInfo("Its own machine, built in the Kerr's south arc.")
            .addInfo("Runs only while the Kerr's hole is open; pauses, never voids.")
            .addSeparator()
            .addInfo("Runs GT's Compressor and Neutronium Compressor recipes.")
            .addInfo(
                term("Kerr Densification") + ": Kerr T2 and a hole of "
                    + num((int) KerrErgosphereEngineController.DENSIFY_MIN_MASS + " SM")
                    + " or more.")
            .addInfo(
                "Quasar Seed, Superdense Ergomatter: " + num((int) QuasarDensityRecipes.DENSITY_P4_MIN_MASS + " SM")
                    + " or more.")
            .addSeparator()
            .addInfo("The hole sets the bonus when a recipe starts:")
            .addInfo(
                parallel(KerrErgosphereEngineController.PARALLEL_PER_TIER + " x tier x floor(sqrt(M))") + " parallels,")
            .addInfo(
                "and " + speed("x1 to x" + (int) KerrErgosphereEngineController.MAX_SPEED)
                    + " speed; a smaller hole runs faster.")
            .addInfo("The tier is that of this module's total input (V x A).")
            .addInfo("A module costs the hole nothing.")
            .addInfo(hint("Place it on hint dot 7 of the Kerr's hologram, facing out."))
            .beginStructureBlock(size[0], size[1], size[2], false)
            .addController("South arc, outer face, below the Kerr T2 band")
            .addCasingInfoExactly("Background Radiation Absorbent Casing", bom(p, 'I'), false)
            .addCasingInfoExactly("Harmonic Lining", bom(p, 'J'), false)
            .addCasingInfoExactly("Hawking Radiation Realignment Focus", bom(p, 'K'), false)
            .addCasingInfoExactly("Particle Beam Guidance Pipe Casing", bom(p, 'G'), false)
            .addInputBus("1+", "Any arc socket (bus or hatch, at least 1)", 1)
            .addInputHatch("0+", "Any arc socket", 1)
            .addOutputBus("1+", "Any arc socket (bus or hatch, at least 1)", 1)
            .addOutputHatch("0+", "Any arc socket", 1)
            .addEnergyHatch("1-2", "Any arc socket (1 laser or up to 2 energy hatches)", 1)
            .addStructureInfo("No maintenance hatch.")
            .toolTipFinisher("Beyond-the-Stars");
        return tt;
    }

    static int bom(String piece, char c) {
        try {
            return BTSShapes.count(piece, c);
        } catch (RuntimeException missing) {
            return 0;
        }
    }
}
