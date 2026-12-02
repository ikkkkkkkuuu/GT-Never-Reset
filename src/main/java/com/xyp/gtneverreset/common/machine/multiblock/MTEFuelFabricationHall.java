package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.isAir;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlock;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofChain;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.onElementPass;
import static com.xyp.gtneverreset.utils.structure.BTSStructures.noOverwrite;
import static gregtech.api.enums.HatchElement.Energy;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.InputHatch;
import static gregtech.api.enums.HatchElement.Maintenance;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_ASSEMBLY_LINE;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_ASSEMBLY_LINE_ACTIVE;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_ASSEMBLY_LINE_ACTIVE_GLOW;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_ASSEMBLY_LINE_GLOW;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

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

public class MTEFuelFabricationHall extends MTEProductionHallBase<MTEFuelFabricationHall> {

    private static final int HORIZONTAL_OFFSET = 3;
    private static final int VERTICAL_OFFSET = 2;
    private static final int MIN_CASINGS = 250;
    private static final int PARALLEL_PER_TIER = 8;
    private static final String[] SHELL_NAMES = {
        // #tr gtneverreset.beyond_the_stars.fabrication.shell.stainless
        // # Clean Stainless Steel Machine Casing
        // # zh_CN 洁净不锈钢机械方块
        "gtneverreset.beyond_the_stars.fabrication.shell.stainless",
        // #tr gtneverreset.beyond_the_stars.fabrication.shell.iridium
        // # Iridium Reinforced Block
        // # zh_CN 铱强化方块
        "gtneverreset.beyond_the_stars.fabrication.shell.iridium",
        // #tr gtneverreset.beyond_the_stars.fabrication.shell.naquadah
        // # Radiant Naquadah Alloy Casing
        // # zh_CN 辉光硅岩合金机械方块
        "gtneverreset.beyond_the_stars.fabrication.shell.naquadah" };

    private static IStructureDefinition<MTEFuelFabricationHall> structureDefinition;

    private int shellStainless;
    private int shellIridium;
    private int shellNaquadah;

    public MTEFuelFabricationHall(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private MTEFuelFabricationHall(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity baseTile) {
        return new MTEFuelFabricationHall(mName);
    }

    @Override
    public void checkMachine(IGregTechTileEntity baseTile, ItemStack stack, List<StructureError> errors) {
        mCasing = 0;
        shellStainless = 0;
        shellIridium = 0;
        shellNaquadah = 0;
        casingTier = 1;
        if (!checkPiece(mName, HORIZONTAL_OFFSET, VERTICAL_OFFSET, 0, errors)) return;
        // The weakest casing present determines the tier, including casings in unused hatch sockets.
        casingTier = shellStainless > 0 ? 1 : shellIridium > 0 ? 2 : shellNaquadah > 0 ? 3 : 1;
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
    public IStructureDefinition<MTEFuelFabricationHall> getStructureDefinition() {
        if (structureDefinition == null) {
            IStructureElement<MTEFuelFabricationHall> shell = shellElement();
            structureDefinition = StructureDefinition.<MTEFuelFabricationHall>builder()
                .addShape(mName, MultiblockStructureLoader.load("nuclear_fuel_fabrication"))
                .addElement('C', shell)
                .addElement('S', noOverwrite(Casings.TungstensteelTurbineCasing.asElement()))
                .addElement('A', noOverwrite(isAir()))
                .addElement('m', socket(Maintenance, 1, shell))
                .addElement('e', socket(Energy, 2, shell))
                .addElement('b', socket(InputBus, 3, shell))
                .addElement('i', socket(InputHatch, 4, shell))
                .addElement('o', socket(OutputBus, 5, shell))
                .build();
        }
        return structureDefinition;
    }

    @Override
    public RecipeMap<?> getRecipeMap() {
        return NuclearFuelRecipeMaps.FABRICATION;
    }

    @Override
    protected Casings faceCasing() {
        return Casings.CleanStainlessSteelMachineCasing;
    }

    @Override
    protected ITexture[] frontOverlay(boolean active) {
        return active ? overlayPair(OVERLAY_FRONT_ASSEMBLY_LINE_ACTIVE, OVERLAY_FRONT_ASSEMBLY_LINE_ACTIVE_GLOW)
            : overlayPair(OVERLAY_FRONT_ASSEMBLY_LINE, OVERLAY_FRONT_ASSEMBLY_LINE_GLOW);
    }

    @Override
    public String[] getInfoData() {
        List<String> info = new ArrayList<>(Arrays.asList(super.getInfoData()));
        // #tr gtneverreset.beyond_the_stars.scanner.fabrication.shell
        // # Shell: %s (tier %d/%d). The weakest block sets the tier.
        // # zh_CN 外壳：%s（等级 %d/%d）。等级由最弱的外壳方块决定。
        info.add(
            StatCollector.translateToLocalFormatted(
                "gtneverreset.beyond_the_stars.scanner.fabrication.shell",
                StatCollector.translateToLocal(SHELL_NAMES[casingTier - 1]),
                casingTier,
                SHELL_NAMES.length));
        return info.toArray(new String[0]);
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtneverreset.beyond_the_stars.tooltip.fabrication.type
        // # Fuel Rod Assembler
        // # zh_CN 燃料棒装配机
        return StatCollector.translateToLocal("gtneverreset.beyond_the_stars.tooltip.fabrication.type");
    }

    @Override
    public String getTooltipPath() {
        return "fuel-fabrication-hall";
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        return Map.of(
            "tier5_rods",
            NuclearPlantController.columnCapOf(5),
            "stainless",
            StatCollector.translateToLocal(SHELL_NAMES[0]),
            "iridium",
            StatCollector.translateToLocal(SHELL_NAMES[1]),
            "naquadah",
            StatCollector.translateToLocal(SHELL_NAMES[2]));
    }

    @Override
    public List<TieredPart> getTooltipTieredParts() {
        return List.of(TieredPart.CASING);
    }

    @Override
    public TierRange getTooltipTierRange(TieredPart part) {
        return part == TieredPart.CASING ? new TierRange(1, SHELL_NAMES.length) : super.getTooltipTierRange(part);
    }

    @Override
    public TooltipStats getTooltipStatsAtTier(TieredPart part, int tier) {
        return part == TieredPart.CASING ? new TooltipStats(parallelAtTier(tier), Double.NaN, Double.NaN, false) : null;
    }

    @Override
    public String parallelSource(int tier) {
        int currentTier = Math.max(1, Math.min(SHELL_NAMES.length, tier));
        // #tr gtneverreset.beyond_the_stars.gui.hall.fabrication.shell
        // # shell: %s, tier %s/%s
        // # zh_CN 外壳：%s，等级 %s/%s
        return BTSText.lang(
            "gtneverreset.beyond_the_stars.gui.hall.fabrication.shell",
            BTSText.key(SHELL_NAMES[currentTier - 1]),
            currentTier,
            SHELL_NAMES.length);
    }

    @Override
    public int getMaxParallelRecipes() {
        return parallelAtTier(casingTier);
    }

    private static int parallelAtTier(int tier) {
        return PARALLEL_PER_TIER * tier;
    }

    private static IStructureElement<MTEFuelFabricationHall> shellElement() {
        // The projector hints and builds with stainless steel first. The other casings can upgrade the walls.
        return noOverwrite(ofChain(onElementPass(hall -> {
            hall.mCasing++;
            hall.shellStainless++;
        }, Casings.CleanStainlessSteelMachineCasing.asElement()), onElementPass(hall -> {
            hall.mCasing++;
            hall.shellIridium++;
        }, ofBlock(GregTechAPI.sBlockReinforced, 1)), onElementPass(hall -> {
            hall.mCasing++;
            hall.shellNaquadah++;
        }, Casings.RadiantNaquadahAlloyCasing.asElement())));
    }

    private static IStructureElement<MTEFuelFabricationHall> socket(HatchElement hatch, int hint,
        IStructureElement<MTEFuelFabricationHall> shell) {
        return buildHatchAdder(MTEFuelFabricationHall.class).atLeast(hatch)
            .casingIndex(Casings.CleanStainlessSteelMachineCasing.textureId)
            .hint(hint)
            .buildAndChain(shell);
    }
}
