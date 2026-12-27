package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.transpose;

import java.util.List;
import java.util.stream.Stream;

import javax.annotation.Nullable;

import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.common.block.blocks.BlockLightHunterCasing.Variant;
import com.xyp.gtneverreset.common.machine.multiMachineBase.UhvFactoryBase;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import gregtech.api.casing.Casings;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.GTRecipe;
import gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.MTEHatchExtrusion;
import gtPlusPlus.xmod.gregtech.common.blocks.textures.TexturesGtBlock;

@IMetaTileEntity.SkipGenerateDescription
public final class FieldExtruderFactory extends UhvFactoryBase<FieldExtruderFactory> {

    private static final String STRUCTURE_PIECE = "main";
    private static final int HORIZONTAL_OFFSET = 16, VERTICAL_OFFSET = 32, DEPTH_OFFSET = 9;
    private static final List<RecipeMap<?>> RECIPE_MAPS = List
        .of(RecipeMaps.extruderRecipes, RecipeMaps.compressorRecipes);
    private static final int BASE_PARALLELS = 262_144;

    private static IStructureDefinition<FieldExtruderFactory> createStructure() {
        return StructureDefinition.<FieldExtruderFactory>builder()
            .addShape(STRUCTURE_PIECE, transpose(MultiblockStructureLoader.load("field_extruder_factory")))
            .addElement('A', Casings.ChemicalGradeGlass.asElement())
            .addElement('B', LightHunterStructure.element(Variant.HYPER_MECHANICAL.stack(1)))
            .addElement('C', CASING.asElement())
            .addElement('D', Casings.MolecularCasing.asElement())
            .addElement('E', Casings.ContainmentFieldGenerator.asElement())
            .addElement('F', Casings.HollowCasing.asElement())
            .addElement('X', factoryPort(FieldExtruderFactory.class))
            .build();
    }

    public FieldExtruderFactory(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private FieldExtruderFactory(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new FieldExtruderFactory(mName);
    }

    @Override
    public IStructureDefinition<FieldExtruderFactory> getStructureDefinition() {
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
    protected RecipeThreadProcessingLogic createRecipeThreadProcessingLogic() {
        return new FactoryProcessingLogic(this) {

            @Override
            protected Stream<GTRecipe> queryRecipes(RecipeMap<?> map, @Nullable ICraftingPatternDetails pattern) {
                Stream<GTRecipe> matches = super.queryRecipes(map, pattern);
                if (pattern != null || map != RecipeMaps.compressorRecipes) return matches;
                // A blocked extrusion must not turn its feedstock into blocks. Other materials can still compress.
                return matches.filter(recipe -> !hasMatchingDie(recipe));
            }

            private boolean hasMatchingDie(GTRecipe compression) {
                if (inputItems == null || compression.mInputs.length == 0) return false;
                for (ItemStack input : inputItems) {
                    if (MTEHatchExtrusion.findMatchingShape(input) == null) continue;
                    if (RecipeMaps.extruderRecipes.findRecipeQuery()
                        .items(compression.mInputs[0], input)
                        .dontCheckStackSizes(true)
                        .find() != null) return true;
                }
                return false;
            }
        };
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int color,
        boolean active, boolean redstone) {
        return Textures.BlockIcons.createTextureWithCasing(
            this,
            side,
            facing,
            active,
            TexturesGtBlock.oMCDIndustrialExtruder,
            TexturesGtBlock.oMCDIndustrialExtruderGlow,
            TexturesGtBlock.oMCDIndustrialExtruderActive,
            TexturesGtBlock.oMCDIndustrialExtruderActiveGlow);
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.field_extruder_factory.name";
    }

    @Override
    public String getTooltipPath() {
        return "field-extruder-factory";
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtnr.machine.field_extruder_factory.recipe_type
        // # Extrusion / Compression
        // # zh_CN 压模 / 压缩
        return StatCollector.translateToLocal("gtnr.machine.field_extruder_factory.recipe_type");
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
    protected int getBaseParallelRecipes() {
        return BASE_PARALLELS << voltageUpgrades();
    }

    private static final class StructureHolder {

        private static final IStructureDefinition<FieldExtruderFactory> DEFINITION = createStructure();
    }
}
