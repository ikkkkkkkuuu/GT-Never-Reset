package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.onElementPass;
import static gregtech.api.enums.HatchElement.Energy;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.InputHatch;
import static gregtech.api.enums.HatchElement.Maintenance;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_HEAT_EXCHANGER;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_HEAT_EXCHANGER_ACTIVE;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_HEAT_EXCHANGER_ACTIVE_GLOW;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_HEAT_EXCHANGER_GLOW;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;

import java.util.List;
import java.util.Map;

import javax.annotation.Nonnull;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.api.machine.MultiblockTooltipSource;
import com.xyp.gtneverreset.common.gui.modularui.BTSTip;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsFuel;
import com.xyp.gtneverreset.common.machine.multiMachineBase.BTSVoidProtection;
import com.xyp.gtneverreset.common.machine.tooltip.AutoMultiblockTooltipBuilder;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import gregtech.api.casing.Casings;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.recipe.check.SimpleCheckRecipeResult;
import gregtech.api.render.TextureFactory;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTUtility;
import gregtech.api.util.MultiblockTooltipBuilder;
import gregtech.common.tileentities.machines.IDualInputHatch;

public class MTEEnrichmentTrain extends MTEExtendedPowerMultiBlockBase<MTEEnrichmentTrain>
    implements ISurvivalConstructable, MultiblockTooltipSource {

    private static final int OFFSET_X = 1;
    private static final int OFFSET_Y = 1;
    private static final int OFFSET_Z = 0;
    private static final Casings CASING = Casings.CleanStainlessSteelMachineCasing;
    private static final int MIN_CASINGS = 65;
    private static final int CYCLE_TICKS = 600;
    private static final int INPUT_URANINITE = 8;
    private static final int ACID_MB = 2_000;
    private static final int OUTPUT_YELLOWCAKE = 2;
    private static final int OUTPUT_THORIUM = 2;

    // #tr GT5U.gui.text.recipe_result.gtneverreset.beyond_the_stars.train.uraninite
    // # {\\GRAY}Needs 8 Uraninite Dust in an input bus
    // # zh_CN {\\GRAY}输入总线需要 8 份晶质铀矿粉
    private static final CheckRecipeResult NEEDS_URANINITE = SimpleCheckRecipeResult
        .ofFailure("gtneverreset.beyond_the_stars.train.uraninite");

    // #tr GT5U.gui.text.recipe_result.gtneverreset.beyond_the_stars.train.acid
    // # {\\GRAY}Needs 2,000 L Hydrofluoric Acid in an input hatch
    // # zh_CN {\\GRAY}输入仓需要 2,000 L 氢氟酸
    private static final CheckRecipeResult NEEDS_ACID = SimpleCheckRecipeResult
        .ofFailure("gtneverreset.beyond_the_stars.train.acid");

    private static IStructureDefinition<MTEEnrichmentTrain> structureDefinition;

    private int casings;

    public MTEEnrichmentTrain(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    public MTEEnrichmentTrain(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new MTEEnrichmentTrain(mName);
    }

    @Override
    public void checkMachine(IGregTechTileEntity tile, ItemStack stack, List<StructureError> errors) {
        casings = 0;
        if (checkPiece(mName, OFFSET_X, OFFSET_Y, OFFSET_Z, errors)) collectTooltipStructureRequirements(errors);
    }

    @Override
    public void collectTooltipStructureRequirements(List<StructureError> errors) {
        checkCasingMin(errors, casings, MIN_CASINGS);
        checkHasEnergyHatch(errors);
        checkHasMaintenanceHatch(errors);
        checkHasAnyInput(errors);
        checkHasAnyOutput(errors);
    }

    @Override
    public void construct(ItemStack stack, boolean hintsOnly) {
        buildPiece(mName, stack, hintsOnly, OFFSET_X, OFFSET_Y, OFFSET_Z);
    }

    @Override
    public int survivalConstruct(ItemStack stack, int budget, ISurvivalBuildEnvironment env) {
        return mMachine ? -1 : survivalBuildPiece(mName, stack, OFFSET_X, OFFSET_Y, OFFSET_Z, budget, env, false, true);
    }

    @Override
    public IStructureDefinition<MTEEnrichmentTrain> getStructureDefinition() {
        if (structureDefinition == null) {
            structureDefinition = StructureDefinition.<MTEEnrichmentTrain>builder()
                .addShape(mName, MultiblockStructureLoader.load("yellowcake_mill"))
                .addElement('P', Casings.SteelPipeCasing.asElement())
                .addElement(
                    'S',
                    buildHatchAdder(MTEEnrichmentTrain.class)
                        .atLeast(InputBus, InputHatch, OutputBus, Energy, Maintenance)
                        .casingIndex(CASING.textureId)
                        .hint(1)
                        .buildAndChain(onElementPass(machine -> ++machine.casings, CASING.asElement())))
                .build();
        }
        return structureDefinition;
    }

    @Nonnull
    @Override
    public CheckRecipeResult checkProcessing() {
        ItemStack oneUraninite = GTOreDictUnificator.get(OrePrefixes.dust, Materials.Uraninite, 1);
        if (countMatchingInputs(oneUraninite) < INPUT_URANINITE) return NEEDS_URANINITE;
        if (!depleteInput(Materials.HydrofluoricAcid.getFluid(ACID_MB), true)) return NEEDS_ACID;

        ItemStack[] outputs = { new ItemStack(BTSItemsFuel.yellowcake, OUTPUT_YELLOWCAKE),
            GTOreDictUnificator.get(OrePrefixes.dust, Materials.Thorium, OUTPUT_THORIUM) };
        if (!canOutputAll(outputs)) return CheckRecipeResultRegistry.ITEM_OUTPUT_FULL;

        depleteInput(Materials.HydrofluoricAcid.getFluid(ACID_MB));
        for (int i = 0; i < INPUT_URANINITE; i++) {
            depleteInput(oneUraninite);
        }
        updateSlots();
        mOutputItems = outputs;
        mMaxProgresstime = CYCLE_TICKS;
        lEUt = -TierEU.RECIPE_HV;
        mEfficiency = 10_000 - (getIdealStatus() - getRepairStatus()) * 1000;
        mEfficiencyIncrease = 10_000;
        return CheckRecipeResultRegistry.SUCCESSFUL;
    }

    private int countMatchingInputs(ItemStack sample) {
        int available = 0;
        for (ItemStack stack : getStoredInputs()) {
            if (GTUtility.areStacksEqual(sample, stack)) available += stack.stackSize;
        }
        return available;
    }

    @Override
    public boolean addInputHatchToMachineList(IGregTechTileEntity tile, int casingIndex) {
        if (tile != null && tile.getMetaTileEntity() instanceof IDualInputHatch) return false;
        return super.addInputHatchToMachineList(tile, casingIndex);
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int colorIndex,
        boolean active, boolean redstoneLevel) {
        if (side != facing) return new ITexture[] { CASING.getCasingTexture() };
        return new ITexture[] { CASING.getCasingTexture(), TextureFactory.builder()
            .addIcon(active ? OVERLAY_FRONT_HEAT_EXCHANGER_ACTIVE : OVERLAY_FRONT_HEAT_EXCHANGER)
            .extFacing()
            .build(),
            TextureFactory.builder()
                .addIcon(active ? OVERLAY_FRONT_HEAT_EXCHANGER_ACTIVE_GLOW : OVERLAY_FRONT_HEAT_EXCHANGER_GLOW)
                .extFacing()
                .glow()
                .build() };
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtneverreset.beyond_the_stars.yellowcake_mill.type
        // # Yellowcake Mill
        // # zh_CN 黄饼研磨厂
        return StatCollector.translateToLocal("gtneverreset.beyond_the_stars.yellowcake_mill.type");
    }

    @Override
    public String getTooltipPath() {
        return "yellowcake-mill";
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        return Map.of(
            "seconds",
            CYCLE_TICKS / 20,
            "uraninite",
            INPUT_URANINITE,
            "acid",
            BTSTip.fmt(ACID_MB),
            "yellowcake",
            OUTPUT_YELLOWCAKE,
            "thorium",
            OUTPUT_THORIUM,
            "euPerTick",
            BTSTip.fmt(TierEU.RECIPE_HV),
            "voltageTier",
            BTSTip.tier(VoltageIndex.HV));
    }

    @Override
    public boolean usesSharedCasingForAllHatches() {
        return true;
    }

    @Override
    protected MultiblockTooltipBuilder createTooltip() {
        return new AutoMultiblockTooltipBuilder().addAutoTooltip(this)
            .toolTipFinisher();
    }

    @Override
    public void saveNBTData(NBTTagCompound nbt) {
        super.saveNBTData(nbt);
        nbt.setBoolean(BTSVoidProtection.NBT_KEY, true);
    }

    @Override
    public void loadNBTData(NBTTagCompound nbt) {
        super.loadNBTData(nbt);
        BTSVoidProtection.migrate(this, nbt);
    }

    @Override
    protected boolean filtersFluid() {
        return false;
    }

    // Manual depletion uses only the ordinary input bus and hatch lists.
    @Override
    protected boolean supportsCraftingMEBuffer() {
        return false;
    }

    @Override
    public boolean supportsVoidProtection() {
        return true;
    }

    @Override
    public boolean supportsSingleRecipeLocking() {
        return false;
    }

    @Override
    public boolean supportsPowerPanel() {
        return false;
    }
}
