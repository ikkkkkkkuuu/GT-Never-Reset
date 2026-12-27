package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.transpose;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.withDescription;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_CUTTING_CHAMBER;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_CUTTING_CHAMBER_ACTIVE;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_CUTTING_CHAMBER_ACTIVE_GLOW;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_CUTTING_CHAMBER_GLOW;

import java.util.List;

import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.common.block.blocks.BlockLightHunterCasing.Variant;
import com.xyp.gtneverreset.common.machine.multiMachineBase.UhvFactoryBase;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import gregtech.api.casing.Casings;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.structure.error.StructureError;

@IMetaTileEntity.SkipGenerateDescription
public final class HolySeparator extends UhvFactoryBase<HolySeparator> {

    private static final String STRUCTURE_PIECE = "main";
    private static final int HORIZONTAL_OFFSET = 56, VERTICAL_OFFSET = 82, DEPTH_OFFSET = 13;
    private static final List<RecipeMap<?>> RECIPE_MAPS = List.of(
        RecipeMaps.cutterRecipes,
        RecipeMaps.latheRecipes,
        RecipeMaps.maceratorRecipes,
        RecipeMaps.centrifugeNonCellRecipes);
    private static final int BASE_PARALLELS = 131_072;

    private static IStructureDefinition<HolySeparator> createStructure() {
        return StructureDefinition.<HolySeparator>builder()
            .addShape(STRUCTURE_PIECE, transpose(MultiblockStructureLoader.load("holy_separator")))
            .addElement('A', LightHunterStructure.element(Variant.FUSION_GLASS.stack(1)))
            // #tr gtnr.structure.holy_separator.high_power
            // # High Power Casing (TecTech)
            // # zh_CN 超能机械方块（TecTech）
            .addElement(
                'B',
                withDescription(
                    List.of("gtnr.structure.holy_separator.high_power"),
                    Casings.HighPowerCasing.asElement()))
            // #tr gtnr.structure.holy_separator.hyper_mechanical
            // # Hyper Mechanical Casing (GTNR)
            // # zh_CN 超能机械方块（GTNR）
            .addElement(
                'C',
                withDescription(
                    List.of("gtnr.structure.holy_separator.hyper_mechanical"),
                    LightHunterStructure.element(Variant.HYPER_MECHANICAL.stack(1))))
            .addElement('D', CASING.asElement())
            .addElement('E', Casings.MolecularCasing.asElement())
            .addElement('F', Casings.ContainmentFieldGenerator.asElement())
            .addElement('G', Casings.HollowCasing.asElement())
            .addElement('X', factoryPort(HolySeparator.class))
            .build();
    }

    public HolySeparator(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private HolySeparator(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new HolySeparator(mName);
    }

    @Override
    public IStructureDefinition<HolySeparator> getStructureDefinition() {
        return StructureHolder.DEFINITION;
    }

    @Override
    public void construct(ItemStack stack, boolean hintsOnly) {
        buildPiece(STRUCTURE_PIECE, stack, hintsOnly, HORIZONTAL_OFFSET, VERTICAL_OFFSET, DEPTH_OFFSET);
    }

    @Override
    public int survivalConstruct(ItemStack stack, int elementBudget, ISurvivalBuildEnvironment environment) {
        if (mMachine) return -1;
        return survivalBuildPiece(
            STRUCTURE_PIECE,
            stack,
            HORIZONTAL_OFFSET,
            VERTICAL_OFFSET,
            DEPTH_OFFSET,
            elementBudget,
            environment,
            false,
            true);
    }

    @Override
    protected void checkMachineStructure(IGregTechTileEntity tile, ItemStack stack, List<StructureError> errors) {
        checkPiece(STRUCTURE_PIECE, HORIZONTAL_OFFSET, VERTICAL_OFFSET, DEPTH_OFFSET, errors);
    }

    @Override
    public List<RecipeMap<?>> getAvailableRecipeMaps() {
        return RECIPE_MAPS;
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int color,
        boolean active, boolean redstone) {
        return Textures.BlockIcons.createTextureWithCasing(
            this,
            side,
            facing,
            active,
            OVERLAY_FRONT_CUTTING_CHAMBER,
            OVERLAY_FRONT_CUTTING_CHAMBER_GLOW,
            OVERLAY_FRONT_CUTTING_CHAMBER_ACTIVE,
            OVERLAY_FRONT_CUTTING_CHAMBER_ACTIVE_GLOW);
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.holy_separator.name";
    }

    @Override
    public String getTooltipPath() {
        return "holy-separator";
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtnr.machine.holy_separator.recipe_type
        // # Cutting / Lathing / Maceration / Cell-free Centrifuging
        // # zh_CN 切割 / 车削 / 研磨 / 无单元离心
        return StatCollector.translateToLocal("gtnr.machine.holy_separator.recipe_type");
    }

    @Override
    protected int getBaseParallelRecipes() {
        return BASE_PARALLELS << voltageUpgrades();
    }

    private static final class StructureHolder {

        private static final IStructureDefinition<HolySeparator> DEFINITION = createStructure();
    }
}
