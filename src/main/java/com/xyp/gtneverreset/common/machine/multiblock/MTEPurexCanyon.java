package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.isAir;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlock;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.onElementPass;
import static com.xyp.gtneverreset.utils.structure.BTSStructures.noOverwrite;
import static gregtech.api.enums.HatchElement.Energy;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.InputHatch;
import static gregtech.api.enums.HatchElement.Maintenance;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.enums.HatchElement.OutputHatch;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_CUTTING_CHAMBER;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_CUTTING_CHAMBER_ACTIVE;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_CUTTING_CHAMBER_ACTIVE_GLOW;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_CUTTING_CHAMBER_GLOW;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;

import java.util.List;

import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.IStructureElement;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.common.gui.modularui.BTSText;
import com.xyp.gtneverreset.common.machine.multiMachineBase.MTEProductionHallBase;
import com.xyp.gtneverreset.common.recipe.NuclearFuelRecipeMaps;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import gregtech.api.GregTechAPI;
import gregtech.api.casing.Casings;
import gregtech.api.enums.HatchElement;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.structure.error.StructureError;

public class MTEPurexCanyon extends MTEProductionHallBase<MTEPurexCanyon> {

    private static final int HORIZONTAL_OFFSET = 4;
    private static final int VERTICAL_OFFSET = 3;
    private static final int MIN_CASINGS = 220;
    private static final int PARALLEL = 8;

    private static IStructureDefinition<MTEPurexCanyon> structureDefinition;

    public MTEPurexCanyon(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private MTEPurexCanyon(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity baseTile) {
        return new MTEPurexCanyon(mName);
    }

    @Override
    public void checkMachine(IGregTechTileEntity baseTile, ItemStack stack, List<StructureError> errors) {
        mCasing = 0;
        if (!checkPiece(mName, HORIZONTAL_OFFSET, VERTICAL_OFFSET, 0, errors)) return;
        collectTooltipStructureRequirements(errors);
    }

    @Override
    public void collectTooltipStructureRequirements(List<StructureError> errors) {
        checkCasingMin(errors, mCasing, MIN_CASINGS);
        checkHasEnergyHatch(errors);
        checkHasMaintenanceHatch(errors);
        checkHasInputBus(errors);
        checkHasInputHatch(errors);
        checkHasOutputBus(errors);
        checkHasOutputHatch(errors);
    }

    @Override
    public void construct(ItemStack stackSize, boolean hintsOnly) {
        buildPiece(mName, stackSize, hintsOnly, HORIZONTAL_OFFSET, VERTICAL_OFFSET, 0);
    }

    @Override
    public int survivalConstruct(ItemStack stackSize, int elementBudget, ISurvivalBuildEnvironment env) {
        if (mMachine) return -1;
        return survivalBuildPiece(
            mName,
            stackSize,
            HORIZONTAL_OFFSET,
            VERTICAL_OFFSET,
            0,
            elementBudget,
            env,
            false,
            true);
    }

    @Override
    public IStructureDefinition<MTEPurexCanyon> getStructureDefinition() {
        if (structureDefinition == null) {
            IStructureElement<MTEPurexCanyon> wall = noOverwrite(
                onElementPass(hall -> ++hall.mCasing, Casings.RadiationProofMachineCasing.asElement()));
            structureDefinition = StructureDefinition.<MTEPurexCanyon>builder()
                .addShape(mName, MultiblockStructureLoader.load("nuclear_purex"))
                .addElement('R', wall)
                .addElement('O', noOverwrite(ofBlock(GregTechAPI.sBlockConcretes, 8)))
                .addElement('A', noOverwrite(isAir()))
                .addElement('m', socket(Maintenance, 1, wall))
                .addElement('e', socket(Energy, 2, wall))
                .addElement('b', socket(InputBus, 3, wall))
                .addElement('i', socket(InputHatch, 4, wall))
                .addElement('o', socket(OutputBus, 5, wall))
                .addElement('u', socket(OutputHatch, 6, wall))
                .build();
        }
        return structureDefinition;
    }

    @Override
    public RecipeMap<?> getRecipeMap() {
        return NuclearFuelRecipeMaps.PUREX;
    }

    @Override
    protected Casings faceCasing() {
        return Casings.RadiationProofMachineCasing;
    }

    @Override
    protected ITexture[] frontOverlay(boolean active) {
        return active ? overlayPair(OVERLAY_FRONT_CUTTING_CHAMBER_ACTIVE, OVERLAY_FRONT_CUTTING_CHAMBER_ACTIVE_GLOW)
            : overlayPair(OVERLAY_FRONT_CUTTING_CHAMBER, OVERLAY_FRONT_CUTTING_CHAMBER_GLOW);
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtneverreset.beyond_the_stars.tooltip.purex.type
        // # Fuel Reprocessor
        // # zh_CN 燃料后处理机
        return StatCollector.translateToLocal("gtneverreset.beyond_the_stars.tooltip.purex.type");
    }

    @Override
    public String getTooltipPath() {
        return "purex-canyon";
    }

    @Override
    public String parallelSource(int detail) {
        // #tr gtneverreset.beyond_the_stars.gui.hall.purex.fixed
        // # fixed
        // # zh_CN 固定
        return BTSText.lang("gtneverreset.beyond_the_stars.gui.hall.purex.fixed");
    }

    @Override
    public int getMaxParallelRecipes() {
        return PARALLEL;
    }

    private static IStructureElement<MTEPurexCanyon> socket(HatchElement hatch, int hint,
        IStructureElement<MTEPurexCanyon> wall) {
        return buildHatchAdder(MTEPurexCanyon.class).atLeast(hatch)
            .casingIndex(Casings.RadiationProofMachineCasing.textureId)
            .hint(hint)
            .buildAndChain(wall);
    }
}
