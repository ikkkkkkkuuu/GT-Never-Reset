package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlock;
import static com.xyp.gtneverreset.utils.structure.BTSStructures.noOverwrite;
import static gregtech.api.enums.HatchElement.Energy;
import static gregtech.api.enums.HatchElement.ExoticEnergy;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static net.minecraft.util.StatCollector.translateToLocal;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;

import javax.annotation.Nonnull;

import net.minecraft.util.ResourceLocation;

import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.api.machine.MultiblockTooltipSource;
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
import gregtech.api.util.tooltip.MarkdownTooltipLoader;

/**
 * KERR REDESIGN: the Kerr Extractor Module, MTE base+18 (28118). A separate machine standing in the
 * KEE's east arc (docs/kerr-redesign.md). It runs GT's ITEM extractor recipes
 * ({@code extractorRecipes}) and nothing else (my ruling, Q-9/Q-22), so its sockets take item
 * buses only (plus its own energy).
 * <p>
 * Its controller is the outermost arc cell on the 340 degree ray, on the outer face (the old core
 * cell faced the hole and is an I/O socket now, with two more sockets beside the controller).
 */
public class KerrExtractorModule extends KerrModuleBase<KerrExtractorModule> implements MultiblockTooltipSource {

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
        final String piece = KerrErgosphereEngineController.PIECE_EXTRACTOR;
        final int[] size = BTSShapes.size(piece);
        final MultiblockTooltipBuilder tt = new MultiblockTooltipBuilder();
        // #tr gtnr.bts.tooltip.kerr_extractor.type
        // # Extractor
        // # zh_CN 提取机
        tt.addMachineType(translateToLocal("gtnr.bts.tooltip.kerr_extractor.type"));
        MarkdownTooltipLoader.STANDARD
            .loadStandardPath(new ResourceLocation(GTNeverReset.MODID, getTooltipPath()), getTooltipVars())
            .forEach(tt::addInfo);
        tt.beginStructureBlock(size[0], size[1], size[2], false);
        // #tr gtnr.bts.tooltip.kerr_extractor.controller
        // # East arc, outer face
        // # zh_CN 东侧弧段的外侧
        tt.addController(translateToLocal("gtnr.bts.tooltip.kerr_extractor.controller"));
        // @formatter:off
        // #tr gtnr.bts.tooltip.kerr_extractor.casing
        // # Ergosphere Extraction Casing
        // # zh_CN 能层提取外壳
        // @formatter:on
        tt.addCasingInfoExactly(
            translateToLocal("gtnr.bts.tooltip.kerr_extractor.casing"),
            KerrCompressorModule.bom(piece, 'N'),
            false);
        // #tr gtnr.bts.tooltip.kerr_extractor.lining
        // # Harmonic Lining
        // # zh_CN 谐振衬板
        tt.addCasingInfoExactly(
            translateToLocal("gtnr.bts.tooltip.kerr_extractor.lining"),
            KerrCompressorModule.bom(piece, 'J'),
            false);
        // @formatter:off
        // #tr gtnr.bts.tooltip.kerr_extractor.hawking_focus
        // # Hawking Radiation Realignment Focus
        // # zh_CN 霍金辐射重调焦点
        // @formatter:on
        tt.addCasingInfoExactly(
            translateToLocal("gtnr.bts.tooltip.kerr_extractor.hawking_focus"),
            KerrCompressorModule.bom(piece, 'K'),
            false);
        // #tr gtnr.bts.tooltip.kerr_extractor.any_socket
        // # Any arc socket
        // # zh_CN 任一弧段仓位
        String socket = translateToLocal("gtnr.bts.tooltip.kerr_extractor.any_socket");
        tt.addInputBus("1+", socket, 1);
        tt.addOutputBus("1+", socket, 1);
        // @formatter:off
        // #tr gtnr.bts.tooltip.kerr_extractor.energy
        // # Any arc socket (1 laser or up to 2 energy hatches)
        // # zh_CN 任一弧段仓位（1 个激光输入仓或最多 2 个能源仓）
        // @formatter:on
        tt.addEnergyHatch("1-2", translateToLocal("gtnr.bts.tooltip.kerr_extractor.energy"), 1);
        // @formatter:off
        // #tr gtnr.bts.tooltip.kerr_extractor.maintenance
        // # No maintenance hatch. Item buses only.
        // # zh_CN 无需维护仓。输入和输出仅使用物品总线。
        // @formatter:on
        tt.addStructureInfo(translateToLocal("gtnr.bts.tooltip.kerr_extractor.maintenance"));
        return tt.toolTipFinisher("Beyond-the-Stars");
    }

    @Override
    public String getTooltipPath() {
        return "kerr-extractor-module";
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        return Map.of(
            "parallelFactor",
            KerrErgosphereEngineController.PARALLEL_PER_TIER,
            "maxSpeed",
            (int) KerrErgosphereEngineController.MAX_SPEED);
    }
}
