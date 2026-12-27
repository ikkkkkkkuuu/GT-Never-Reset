package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlock;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.transpose;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.common.block.blocks.BlockMaterialCasings;
import com.xyp.gtneverreset.common.machine.multiMachineBase.UhvFactoryBase;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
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
public final class CrystallineInfinity extends UhvFactoryBase<CrystallineInfinity> {

    public static final int CASING_TEXTURE_ID = (126 << 7) | 122;
    private static final String STRUCTURE_PIECE = "main";
    private static final int HORIZONTAL_OFFSET = 75, VERTICAL_OFFSET = 75, DEPTH_OFFSET = 24;
    private static final List<RecipeMap<?>> RECIPE_MAPS = List
        .of(RecipeMaps.autoclaveRecipes, RecipeMaps.chemicalBathRecipes, RecipeMaps.oreWasherRecipes);
    private static final int BASE_PARALLELS = 196_608;

    private static IStructureDefinition<CrystallineInfinity> createStructure() {
        Block casing = GTNRItemList.ExtremeStrengthTritaniumCasing.getBlock();
        int meta = BlockMaterialCasings.EXTREME_STRENGTH_TRITANIUM_META;
        return StructureDefinition.<CrystallineInfinity>builder()
            .addShape(STRUCTURE_PIECE, transpose(MultiblockStructureLoader.load("crystalline_infinity")))
            .addElement('A', Casings.QuantumGlass.asElement())
            .addElement('B', ofBlock(casing, meta))
            .addElement('D', ofBlock(casing, meta))
            .addElement('E', Casings.HollowCasing.asElement())
            .addElement('F', Casings.MolecularCoil.asElement())
            .addElement('X', factoryPort(CrystallineInfinity.class, CASING_TEXTURE_ID, ofBlock(casing, meta)))
            .build();
    }

    public CrystallineInfinity(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private CrystallineInfinity(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new CrystallineInfinity(mName);
    }

    @Override
    public IStructureDefinition<CrystallineInfinity> getStructureDefinition() {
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
    public ITexture getCasingTexture() {
        return Textures.BlockIcons.getCasingTextureForId(CASING_TEXTURE_ID);
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int color,
        boolean active, boolean redstone) {
        return Textures.BlockIcons.createTextureWithCasing(
            this,
            side,
            facing,
            active,
            Textures.BlockIcons.OVERLAY_FRONT_MULTI_AUTOCLAVE,
            Textures.BlockIcons.OVERLAY_FRONT_MULTI_AUTOCLAVE_GLOW,
            Textures.BlockIcons.OVERLAY_FRONT_MULTI_AUTOCLAVE_ACTIVE,
            Textures.BlockIcons.OVERLAY_FRONT_MULTI_AUTOCLAVE_ACTIVE_GLOW);
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.crystalline_infinity.name";
    }

    @Override
    public String getTooltipPath() {
        return "crystalline-infinity";
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtnr.machine.crystalline_infinity.recipe_type
        // # Autoclaving / Chemical Bathing / Ore Washing
        // # zh_CN 高压釜 / 化学浸洗 / 洗矿
        return StatCollector.translateToLocal("gtnr.machine.crystalline_infinity.recipe_type");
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

        private static final IStructureDefinition<CrystallineInfinity> DEFINITION = createStructure();
    }
}
