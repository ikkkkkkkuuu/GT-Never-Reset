package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.onElementPass;
import static gregtech.api.enums.HatchElement.Energy;
import static gregtech.api.enums.HatchElement.Maintenance;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_HEAT_EXCHANGER;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_HEAT_EXCHANGER_ACTIVE;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_HEAT_EXCHANGER_ACTIVE_GLOW;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_HEAT_EXCHANGER_GLOW;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTStructureUtility.ofFrame;

import java.util.ArrayList;
import java.util.Arrays;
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
import gregtech.api.render.TextureFactory;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.MultiblockTooltipBuilder;

public class MTEExtractionPlatform extends MTEExtendedPowerMultiBlockBase<MTEExtractionPlatform>
    implements ISurvivalConstructable, MultiblockTooltipSource {

    private static final int OFFSET_X = 2;
    private static final int OFFSET_Y = 6;
    private static final int OFFSET_Z = 0;
    private static final Casings CASING = Casings.SolidSteelMachineCasing;
    private static final int MIN_CASINGS = 60;
    private static final int CYCLE_TICKS = 200;
    private static final int URANINITE_PER_CYCLE = 6;
    private static final int THORIUM_PER_CYCLE = 1;
    private static final int TANTALUM_PER_BONUS = 1;
    private static final int BONUS_CYCLE_INTERVAL = 4;

    private static IStructureDefinition<MTEExtractionPlatform> structureDefinition;

    private int cycleCounter;

    private int casings;

    public MTEExtractionPlatform(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    public MTEExtractionPlatform(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new MTEExtractionPlatform(mName);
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
    public IStructureDefinition<MTEExtractionPlatform> getStructureDefinition() {
        if (structureDefinition == null) {
            structureDefinition = StructureDefinition.<MTEExtractionPlatform>builder()
                .addShape(mName, MultiblockStructureLoader.load("extraction_platform"))
                .addElement('G', ofFrame(Materials.Steel))
                .addElement('P', Casings.SteelPipeCasing.asElement())
                .addElement(
                    'S',
                    buildHatchAdder(MTEExtractionPlatform.class).atLeast(Energy, OutputBus, Maintenance)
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
        boolean bonusCycle = (cycleCounter + 1) % BONUS_CYCLE_INTERVAL == 0;
        ItemStack uraninite = GTOreDictUnificator.get(OrePrefixes.dust, Materials.Uraninite, URANINITE_PER_CYCLE);
        ItemStack thorium = GTOreDictUnificator.get(OrePrefixes.dust, Materials.Thorium, THORIUM_PER_CYCLE);
        ItemStack[] outputs = bonusCycle
            ? new ItemStack[] { uraninite, thorium,
                GTOreDictUnificator.get(OrePrefixes.dust, Materials.Tantalum, TANTALUM_PER_BONUS) }
            : new ItemStack[] { uraninite, thorium };
        if (!canOutputAll(outputs)) return CheckRecipeResultRegistry.ITEM_OUTPUT_FULL;

        cycleCounter++;
        mOutputItems = outputs;
        mMaxProgresstime = CYCLE_TICKS;
        lEUt = -TierEU.RECIPE_EV;
        mEfficiency = 10_000 - (getIdealStatus() - getRepairStatus()) * 1000;
        mEfficiencyIncrease = 10_000;
        return CheckRecipeResultRegistry.SUCCESSFUL;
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
    public String[] getInfoData() {
        List<String> info = new ArrayList<>(Arrays.asList(super.getInfoData()));
        // #tr gtneverreset.beyond_the_stars.extraction_platform.cycles
        // # Extraction cycles completed: %s
        // # zh_CN 已完成的开采周期：%s
        info.add(
            StatCollector
                .translateToLocalFormatted("gtneverreset.beyond_the_stars.extraction_platform.cycles", cycleCounter));
        return info.toArray(String[]::new);
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtneverreset.beyond_the_stars.extraction_platform.type
        // # Ore Drill
        // # zh_CN 矿石钻机
        return StatCollector.translateToLocal("gtneverreset.beyond_the_stars.extraction_platform.type");
    }

    @Override
    public String getTooltipPath() {
        return "extraction-platform";
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        return Map.of(
            "seconds",
            CYCLE_TICKS / 20,
            "uraninite",
            URANINITE_PER_CYCLE,
            "thorium",
            THORIUM_PER_CYCLE,
            "tantalum",
            TANTALUM_PER_BONUS,
            "bonusInterval",
            BONUS_CYCLE_INTERVAL,
            "euPerTick",
            BTSTip.fmt(TierEU.RECIPE_EV),
            "voltageTier",
            BTSTip.tier(VoltageIndex.EV));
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
        nbt.setInteger("btsCycleCounter", cycleCounter);
        nbt.setBoolean(BTSVoidProtection.NBT_KEY, true);
    }

    @Override
    public void loadNBTData(NBTTagCompound nbt) {
        super.loadNBTData(nbt);
        cycleCounter = nbt.getInteger("btsCycleCounter");
        BTSVoidProtection.migrate(this, nbt);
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
