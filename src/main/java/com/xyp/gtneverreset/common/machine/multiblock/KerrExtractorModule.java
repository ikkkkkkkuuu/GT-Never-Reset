package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlock;
import static com.xyp.gtneverreset.common.gui.modularui.BTSTip.hint;
import static com.xyp.gtneverreset.common.gui.modularui.BTSTip.parallel;
import static com.xyp.gtneverreset.common.gui.modularui.BTSTip.speed;
import static com.xyp.gtneverreset.common.gui.modularui.BTSTip.term;
import static com.xyp.gtneverreset.utils.structure.BTSStructures.noOverwrite;
import static gregtech.api.enums.HatchElement.Energy;
import static gregtech.api.enums.HatchElement.ExoticEnergy;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;

import java.util.Collection;
import java.util.Collections;

import javax.annotation.Nonnull;

import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.BlockSLCasing;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.BlockSLCasing2;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.SLBlocks;
import com.xyp.gtneverreset.common.machine.kerr.KerrSlot;
import com.xyp.gtneverreset.common.machine.multiMachineBase.KerrModuleBase;
import com.xyp.gtneverreset.utils.structure.BTSShapes;

import gregtech.api.casing.Casings;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.render.TextureFactory;
import gregtech.api.util.MultiblockTooltipBuilder;

/**
 * KERR REDESIGN: the Kerr Extractor Module, MTE base+18 (28118). A separate machine standing in the
 * KEE's east arc (docs/kerr-redesign.md). It runs GT's ITEM extractor recipes
 * ({@code extractorRecipes}) and nothing else (my ruling, Q-9/Q-22), so its sockets take item
 * buses only (plus its own energy).
 * <p>
 * Its controller is the outermost arc cell on the 340 degree ray, on the outer face (the old core
 * cell faced the hole and is an I/O socket now, with two more sockets beside the controller).
 */
public class KerrExtractorModule extends KerrModuleBase<KerrExtractorModule> {

    private static final IIconContainer[] OVERLAYS = {
        Textures.BlockIcons.custom("gtneverreset:beyond_the_stars/iconsets/OVERLAY_FRONT_KERR_EXTRACTOR"),
        Textures.BlockIcons.custom("gtneverreset:beyond_the_stars/iconsets/OVERLAY_FRONT_KERR_EXTRACTOR_GLOW"),
        Textures.BlockIcons.custom("gtneverreset:beyond_the_stars/iconsets/OVERLAY_FRONT_KERR_EXTRACTOR_ACTIVE"),
        Textures.BlockIcons.custom("gtneverreset:beyond_the_stars/iconsets/OVERLAY_FRONT_KERR_EXTRACTOR_ACTIVE_GLOW") };

    private static volatile IStructureDefinition<KerrExtractorModule> STRUCTURE_DEFINITION;

    public KerrExtractorModule(int aID, String aName, String aNameRegional) {
        super(aID, aName, aNameRegional);
    }

    public KerrExtractorModule(String aName) {
        super(aName);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity aTileEntity) {
        return new KerrExtractorModule(this.mName);
    }

    @Override
    public KerrSlot slot() {
        return KerrSlot.EXTRACTOR;
    }

    @Override
    public IStructureDefinition<KerrExtractorModule> getStructureDefinition() {
        IStructureDefinition<KerrExtractorModule> def = STRUCTURE_DEFINITION;
        if (def == null) {
            synchronized (KerrExtractorModule.class) {
                def = STRUCTURE_DEFINITION;
                if (def == null) {
                    def = StructureDefinition.<KerrExtractorModule>builder()
                        .addShape(
                            KerrErgosphereEngineController.PIECE_EXTRACTOR,
                            BTSShapes.load(KerrErgosphereEngineController.PIECE_EXTRACTOR))
                        .addElement('J', noOverwrite(ofBlock(SLBlocks.slCasing2, BlockSLCasing2.LINING)))
                        .addElement('K', noOverwrite(Casings.HawkingRadiationRealignmentFocus.asElement()))
                        .addElement('N', noOverwrite(ofBlock(SLBlocks.slCasing, BlockSLCasing.EXTRACTION)))
                        .addElement(
                            'x',
                            buildHatchAdder(KerrExtractorModule.class)
                                .atLeast(InputBus, OutputBus, Energy.or(ExoticEnergy))
                                .casingIndex(Casings.ExtremeDensitySpaceBendingCasing.textureId)
                                .hint(1)
                                .buildAndChain(noOverwrite(ofBlock(SLBlocks.slCasing, BlockSLCasing.EXTRACTION))))
                        .build();
                    STRUCTURE_DEFINITION = def;
                }
            }
        }
        return def;
    }

    @Override
    public RecipeMap<?> getRecipeMap() {
        return RecipeMaps.extractorRecipes;
    }

    /** GT's item extractor map only (Q-9/Q-22). */
    @Nonnull
    @Override
    public Collection<RecipeMap<?>> getAvailableRecipeMaps() {
        return Collections.singletonList(RecipeMaps.extractorRecipes);
    }

    @Override
    protected ITexture casingTexture() {
        return TextureFactory.of(SLBlocks.slCasing, BlockSLCasing.EXTRACTION);
    }

    @Override
    protected IIconContainer[] overlays() {
        return OVERLAYS;
    }

    @Override
    protected MultiblockTooltipBuilder createTooltip() {
        final String p = KerrErgosphereEngineController.PIECE_EXTRACTOR;
        final int[] size = BTSShapes.size(p);
        final MultiblockTooltipBuilder tt = new MultiblockTooltipBuilder();
        tt.addMachineType("Extractor")
            .addInfo("Extracts with the black hole of a " + term("Kerr Ergosphere Engine") + ".")
            .addInfo("Its own machine, built in the Kerr's east arc.")
            .addInfo("Runs only while the Kerr's hole is open; pauses, never voids.")
            .addSeparator()
            .addInfo("Runs GT's Extractor recipes (items only).")
            .addSeparator()
            .addInfo("The hole sets the bonus when a recipe starts:")
            .addInfo(
                parallel(KerrErgosphereEngineController.PARALLEL_PER_TIER + " x tier x floor(sqrt(M))") + " parallels,")
            .addInfo(
                "and " + speed("x1 to x" + (int) KerrErgosphereEngineController.MAX_SPEED)
                    + " speed; a smaller hole runs faster.")
            .addInfo("The tier is that of this module's total input (V x A).")
            .addInfo("A module costs the hole nothing.")
            .addInfo(hint("Place it on hint dot 8 of the Kerr's hologram, facing out."))
            .beginStructureBlock(size[0], size[1], size[2], false)
            .addController("East arc, outer face")
            .addCasingInfoExactly("Ergosphere Extraction Casing", KerrCompressorModule.bom(p, 'N'), false)
            .addCasingInfoExactly("Harmonic Lining", KerrCompressorModule.bom(p, 'J'), false)
            .addCasingInfoExactly("Hawking Radiation Realignment Focus", KerrCompressorModule.bom(p, 'K'), false)
            .addInputBus("1+", "Any arc socket", 1)
            .addOutputBus("1+", "Any arc socket", 1)
            .addEnergyHatch("1-2", "Any arc socket (1 laser or up to 2 energy hatches)", 1)
            .addStructureInfo("No maintenance hatch. Item buses only.")
            .toolTipFinisher("Beyond-the-Stars");
        return tt;
    }
}
