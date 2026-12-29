package com.xyp.gtneverreset.common.machine.multiblock;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import com.cleanroommc.modularui.utils.item.IItemHandlerModifiable;
import com.cleanroommc.modularui.utils.item.RangedWrapper;
import com.gtnewhorizon.cropsnh.api.IMachineGrowthRequirement;
import com.gtnewhorizon.cropsnh.api.ISeedData;
import com.gtnewhorizon.cropsnh.farming.requirements.SubSoilRequirement;
import com.gtnewhorizon.cropsnh.tileentity.multi.MTEIndustrialFarm;
import com.gtnewhorizon.cropsnh.utility.CropsNHUtils;
import com.gtnewhorizon.cropsnh.utility.IFDropTable;
import com.gtnewhorizon.cropsnh.utility.WorldUtils;
import com.xyp.gtneverreset.api.machine.MultiblockTooltipSource;
import com.xyp.gtneverreset.common.gui.modularui.multiblock.MixedIndustrialFarmGui;
import com.xyp.gtneverreset.common.machine.multiblock.crop.MixedFarmInventory;
import com.xyp.gtneverreset.common.machine.multiblock.crop.MixedFarmInventory.Entry;
import com.xyp.gtneverreset.common.machine.tooltip.AutoMultiblockTooltipBuilder;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;

import gregtech.api.enums.HatchElement;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.MultiblockTooltipBuilder;
import gregtech.common.gui.modularui.multiblock.base.MTEMultiBlockBaseGui;

@IMetaTileEntity.SkipGenerateName
public class MixedIndustrialFarmController extends MTEIndustrialFarm implements MultiblockTooltipSource {

    private static final String META_NAME = "gtneverreset.mixed_industrial_farm";
    private static final int TRANSFER_TICKS = 5;
    private static final ItemStack[] NO_CATALYSTS = new ItemStack[0];

    private final MixedFarmInventory farmInventory = new MixedFarmInventory();
    // Hide the original single-crop slots from automation while keeping the environmental modules accessible.
    private final IItemHandlerModifiable exposedInventory = new RangedWrapper(
        super.getInventoryHandler(),
        SLOT_ENV_CARD_START,
        super.getInventoryHandler().getSlots());
    private List<ISeedData> additionalCrops;

    public MixedIndustrialFarmController(int id) {
        super(id);
    }

    public MixedIndustrialFarmController(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new MixedIndustrialFarmController(META_NAME);
    }

    @Override
    public String getMetaName() {
        return META_NAME;
    }

    @Override
    public void onBlockDestroyed() {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        World world = tile.getWorld();
        if (!world.isRemote && !world.captureBlockSnapshots && !world.restoringBlockSnapshots) {
            for (Entry entry : farmInventory.entries()) {
                dropStoredStack(tile, entry.seed());
                dropStoredStack(tile, entry.subSoil());
            }
            farmInventory.clear();
        }
        super.onBlockDestroyed();
    }

    private static void dropStoredStack(IGregTechTileEntity tile, ItemStack stack) {
        if (stack == null) return;
        int limit = Math.max(1, stack.getMaxStackSize());
        for (int left = stack.stackSize; left > 0; left -= limit) {
            WorldUtils.dropItem(
                tile.getWorld(),
                tile.getXCoord(),
                tile.getYCoord(),
                tile.getZCoord(),
                CropsNHUtils.copyStackWithSize(stack, Math.min(left, limit)));
        }
    }

    @Override
    public void collectTooltipStructureRequirements(List<StructureError> errors) {
        // The farm's structure accepts multi-amp hatches but never laser targets.
        StructureTooltipHooks
            .onCheckHatches(this, 1, Integer.MAX_VALUE, HatchElement.Energy, HatchElement.MultiAmpEnergy);
        checkHatchMax(errors, HatchElement.MultiAmpEnergy, MAX_MULTIAMP_EHATCH_AMOUNT);
        checkHasMaintenanceHatch(errors);
        checkHasInputHatch(errors);
        checkHasOutputBus(errors);
    }

    @Override
    public CheckRecipeResult checkProcessing() {
        if (machineMode == MODE_FARM) return growCrops();
        outputTracker.clear();
        CheckRecipeResult result = switch (machineMode) {
            case MODE_INPUT -> loadCrops();
            case MODE_OUTPUT -> farmInventory.eject(this);
            default -> CheckRecipeResultRegistry.NO_RECIPE;
        };
        if (result.wasSuccessful()) {
            if (machineMode == MODE_INPUT) updateSlots();
            mMaxProgresstime = TRANSFER_TICKS;
            lEUt = 0;
            mEfficiency = 10000 - (getIdealStatus() - getRepairStatus()) * 1000;
            mEfficiencyIncrease = 10000;
            markDirty();
        }
        return result;
    }

    private CheckRecipeResult loadCrops() {
        if (seedCapacity <= 0) return CheckRecipeResultRegistry.NONE;
        List<ItemStack> inputs = getStoredInputs();
        ItemStack soil = super.getSubSoilStack();
        if (soil != null) inputs.add(soil);
        CheckRecipeResult result = farmInventory.insert(this, inputs);
        if (soil != null && soil.stackSize <= 0) setSubSoilStack(null);
        return result;
    }

    private CheckRecipeResult growCrops() {
        List<Entry> entries = farmInventory.entries();
        if (entries.isEmpty()) return CheckRecipeResultRegistry.NO_RECIPE;
        if (entries.get(0)
            .seed().stackSize > seedCapacity) return CHECK_RECIPE_RESULT_SEED_OVERFLOW;

        // The original farm checks the first crop, chooses fluids and applies output protection once for the batch.
        List<ISeedData> others = new ArrayList<>(entries.size() - 1);
        for (int i = 1; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            if (entry.seed().stackSize > seedCapacity) return CHECK_RECIPE_RESULT_SEED_OVERFLOW;
            ISeedData data = CropsNHUtils.getSeedData(entry.seed(), false, true);
            if (data == null) return CheckRecipeResultRegistry.NO_RECIPE;
            if (data.getCrop()
                .getMinSeedBedTier() > upgradeTier) return CHECK_RECIPE_RESULT_SEED_BED_TIER_TOO_LOW;
            ItemStack[] catalysts = entry.subSoil() == null ? NO_CATALYSTS : new ItemStack[] { entry.subSoil() };
            for (var requirement : data.getCrop()
                .getGrowthRequirements()) {
                if (requirement instanceof IMachineGrowthRequirement growth
                    && !growth.canGrow(data, getBaseMetaTileEntity(), catalysts)) {
                    return growth instanceof SubSoilRequirement ? CHECK_RECIPE_RESULT_SUB_SOIL_MISMATCH_FARM
                        : CHECK_RECIPE_RESULT_CANNOT_GROW;
                }
            }
            others.add(data);
        }

        additionalCrops = others;
        try {
            CheckRecipeResult result = super.checkProcessing();
            if (result.wasSuccessful()) updateSlots();
            return result;
        } finally {
            additionalCrops = null;
        }
    }

    @Override
    public IFDropTable getDropsPerCycle(ISeedData crop) {
        IFDropTable drops = super.getDropsPerCycle(crop);
        if (drops == null || additionalCrops == null) return drops;
        for (ISeedData other : additionalCrops) {
            IFDropTable extra = super.getDropsPerCycle(other);
            if (extra == null) return null;
            extra.addTo(drops);
        }
        return drops;
    }

    @Override
    public ItemStack getSeedStack() {
        // CropsNH multiplies the merged per-plant drops by this count. Never store the virtual plants.
        if (additionalCrops == null) return null;
        return CropsNHUtils.copyStackWithSize(
            farmInventory.entries()
                .get(0)
                .seed(),
            seedCapacity);
    }

    @Override
    public ItemStack getSubSoilStack() {
        return additionalCrops == null ? super.getSubSoilStack()
            : farmInventory.entries()
                .get(0)
                .subSoil();
    }

    public MixedFarmInventory getFarmInventory() {
        return farmInventory;
    }

    @Override
    public IItemHandlerModifiable getInventoryHandler() {
        return exposedInventory;
    }

    @Override
    public String getLocalNameKey() {
        // #tr gtnr.machine.mixed_industrial_farm.name
        // # Enhanced Mixed Industrial Farm
        // # zh_CN 混合增强工业农场
        return "gtnr.machine.mixed_industrial_farm.name";
    }

    @Override
    public MultiblockTooltipBuilder createTooltip() {
        return new AutoMultiblockTooltipBuilder().addAutoTooltip(this)
            .toolTipFinisher();
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtnr.machine.mixed_industrial_farm.recipe_type
        // # Industrial Farm
        // # zh_CN 工业农场
        return StatCollector.translateToLocal("gtnr.machine.mixed_industrial_farm.recipe_type");
    }

    @Override
    public TooltipStats getTooltipStats() {
        return new TooltipStats(0, Double.NaN, Double.NaN, false);
    }

    @Override
    public String getTooltipPath() {
        return "mixed-industrial-farm";
    }

    @Override
    protected MTEMultiBlockBaseGui<?> getGui() {
        return new MixedIndustrialFarmGui(this);
    }

    @Override
    public void saveNBTData(NBTTagCompound nbt) {
        super.saveNBTData(nbt);
        farmInventory.save(nbt);
    }

    @Override
    public void loadNBTData(NBTTagCompound nbt) {
        super.loadNBTData(nbt);
        farmInventory.load(nbt);
    }
}
