package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.transpose;
import static gregtech.api.enums.HatchElement.Energy;
import static gregtech.api.enums.HatchElement.ExoticEnergy;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.InputHatch;
import static gregtech.api.enums.HatchElement.Maintenance;
import static gregtech.api.enums.HatchElement.Muffler;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.enums.HatchElement.OutputHatch;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_PYROLYSE_OVEN;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_PYROLYSE_OVEN_ACTIVE;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_PYROLYSE_OVEN_ACTIVE_GLOW;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_PYROLYSE_OVEN_GLOW;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTStructureUtility.ofFrame;

import java.util.List;
import java.util.Map;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;

import com.gtnewhorizon.structurelib.alignment.IAlignmentLimits;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.common.machine.hatch.ParameterModuleHatch;
import com.xyp.gtneverreset.common.machine.multiMachineBase.GTNRMultiBlockBase;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.common.wand.UniversalWandAccelerationHandler;
import com.xyp.gtneverreset.utils.enums.MachineModuleType;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import gregtech.GTMod;
import gregtech.api.casing.Casings;
import gregtech.api.enums.Materials;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.ICasingTextureProvider;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.structure.error.StructureError;

@IMetaTileEntity.SkipGenerateDescription
public final class WoodChemicalPlantController extends GTNRMultiBlockBase<WoodChemicalPlantController>
    implements ISurvivalConstructable, ICasingTextureProvider {

    private static final String STRUCTURE_PIECE = "main";
    private static final int HORIZONTAL_OFFSET = 14, VERTICAL_OFFSET = 27, DEPTH_OFFSET = 3;
    private static final Casings CASING = Casings.HeatProofMachineCasing;
    private static final int NITROGEN_AMOUNT = 1000;
    private static final int NITROGEN_BOOST_TICKS = 256;
    private static final int NITROGEN_SPEED_MULTIPLIER = 2;

    private static IStructureDefinition<WoodChemicalPlantController> createStructure() {
        int texture = CASING.getTextureId();
        return StructureDefinition.<WoodChemicalPlantController>builder()
            .addShape(STRUCTURE_PIECE, transpose(MultiblockStructureLoader.load("wood_chemical_plant")))
            .addElement(
                '#',
                buildHatchAdder(WoodChemicalPlantController.class)
                    .atLeast(
                        InputBus,
                        InputHatch,
                        OutputBus,
                        OutputHatch,
                        Energy.or(ExoticEnergy),
                        Maintenance,
                        Muffler)
                    .casingIndex(texture)
                    .hint(1)
                    .buildAndChain(
                        StructureTooltipHooks.describeAsHatch(
                            buildHatchAdder(WoodChemicalPlantController.class).hatchClass(ParameterModuleHatch.class)
                                .adder(WoodChemicalPlantController::addParameterModuleToMachineList)
                                .casingIndex(texture)
                                .hint(1)
                                .shouldReject(machine -> true),
                            ParameterModuleHatch.NAME_KEY),
                        CASING.asElement()))
            .addElement('A', CASING.asElement())
            .addElement('B', Casings.CleanStainlessSteelMachineCasing.asElement())
            .addElement('D', Casings.ChemicallyInertMachineCasing.asElement())
            .addElement('E', Casings.FrostProofMachineCasing.asElement())
            .addElement('F', Casings.FilterMachineCasing.asElement())
            .addElement('G', Casings.SteelPipeCasing.asElement())
            .addElement('I', Casings.SteelFireboxCasing.asElement())
            .addElement('J', Casings.AirFilterVentCasing.asElement())
            .addElement('K', Casings.HermeticCasing3.asElement())
            .addElement('L', ofFrame(Materials.StainlessSteel))
            .addElement('N', Casings.SteelGearBoxCasing.asElement())
            .addElement('O', Casings.PrimitiveWoodenCasing.asElement())
            .build();
    }

    private int nitrogenBoostTicks;
    private int nitrogenCharge;

    public WoodChemicalPlantController(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private WoodChemicalPlantController(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new WoodChemicalPlantController(mName);
    }

    @Override
    public IStructureDefinition<WoodChemicalPlantController> getStructureDefinition() {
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
    protected void checkMachineHatches(List<StructureError> errors) {
        checkHatchMin(errors, InputBus.or(InputHatch), 1);
        checkHatchMin(errors, OutputBus.or(OutputHatch), 1);
        checkHatchRange(errors, InputBus, 0, 2);
        checkHatchRange(errors, InputHatch, 0, 2);
        checkHatchRange(errors, OutputBus, 0, 2);
        checkHatchRange(errors, OutputHatch, 0, 6);
        checkHatchRange(errors, Energy.or(ExoticEnergy), 1, 2);
        checkHatchRange(errors, Maintenance, shouldCheckMaintenance() ? 1 : 0, 1);
        checkHatchMin(errors, Muffler, 2);
    }

    @Override
    public RecipeMap<?> getRecipeMap() {
        return GTNRRecipeMaps.WOOD_CHEMICAL_PLANT_RECIPES;
    }

    @Override
    protected int getRecipeThreadProgressPerTick() {
        // The wand supplies the final unit of progress without spending a nitrogen boost tick.
        if (UniversalWandAccelerationHandler.isCompletingRecipe((TileEntity) getBaseMetaTileEntity())) return 1;
        if (nitrogenBoostTicks == 0) {
            FluidStack nitrogen = Materials.Nitrogen.getGas(NITROGEN_AMOUNT - nitrogenCharge);
            if (!depleteInput(nitrogen, true)) return 1;
            nitrogenCharge += depleteInputQuantity(nitrogen, false);
            if (nitrogenCharge < NITROGEN_AMOUNT) return 1;
            nitrogenCharge = 0;
            nitrogenBoostTicks = NITROGEN_BOOST_TICKS;
        }
        nitrogenBoostTicks--;
        return NITROGEN_SPEED_MULTIPLIER;
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int color,
        boolean active, boolean redstone) {
        return Textures.BlockIcons.createTextureWithCasing(
            this,
            side,
            facing,
            active,
            OVERLAY_FRONT_PYROLYSE_OVEN,
            OVERLAY_FRONT_PYROLYSE_OVEN_GLOW,
            OVERLAY_FRONT_PYROLYSE_OVEN_ACTIVE,
            OVERLAY_FRONT_PYROLYSE_OVEN_ACTIVE_GLOW);
    }

    @Override
    public ITexture getCasingTexture() {
        return CASING.getCasingTexture();
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.wood_chemical_plant.name";
    }

    @Override
    public String getLocalName() {
        return StatCollector.translateToLocal(getLocalNameKey());
    }

    @Override
    public String getTooltipPath() {
        return "wood-chemical-plant";
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        return Map.of(
            "nitrogen_amount",
            NITROGEN_AMOUNT,
            "nitrogen_ticks",
            NITROGEN_BOOST_TICKS,
            "nitrogen_speed",
            NITROGEN_SPEED_MULTIPLIER);
    }

    @Override
    public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        tag.setInteger("nitrogenBoostTicks", nitrogenBoostTicks);
        tag.setInteger("nitrogenCharge", nitrogenCharge);
    }

    @Override
    public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        nitrogenBoostTicks = Math.max(0, Math.min(NITROGEN_BOOST_TICKS, tag.getInteger("nitrogenBoostTicks")));
        nitrogenCharge = Math.max(0, Math.min(NITROGEN_AMOUNT - 1, tag.getInteger("nitrogenCharge")));
    }

    @Override
    protected IAlignmentLimits getInitialAlignmentLimits() {
        return (direction, rotation, flip) -> direction.offsetY == 0 && rotation.isNotRotated() && flip.isNotFlipped();
    }

    @Override
    public int getPollutionPerSecond(ItemStack stack) {
        return GTMod.proxy.mPollutionPyrolyseOvenPerSecond;
    }

    @Override
    public int getParameterModuleLimit(MachineModuleType type) {
        return type == MachineModuleType.Parallel ? 1 : 0;
    }

    private static final class StructureHolder {

        private static final IStructureDefinition<WoodChemicalPlantController> DEFINITION = createStructure();
    }
}
