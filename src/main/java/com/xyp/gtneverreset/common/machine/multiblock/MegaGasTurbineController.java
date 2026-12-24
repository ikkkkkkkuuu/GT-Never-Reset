package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.transpose;
import static gregtech.api.enums.HatchElement.Dynamo;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.InputHatch;
import static gregtech.api.enums.HatchElement.Maintenance;
import static gregtech.api.enums.HatchElement.Muffler;
import static gregtech.api.enums.HatchElement.OutputHatch;
import static gregtech.api.util.GTStructureUtility.activeCoils;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTStructureUtility.chainAllGlasses;
import static gregtech.api.util.GTStructureUtility.ofCoil;
import static gregtech.api.util.GTStructureUtility.ofFrame;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;

import com.gtnewhorizon.structurelib.alignment.IAlignmentLimits;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.IStructureElement;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.api.machine.MultiblockTooltipSource;
import com.xyp.gtneverreset.common.gui.modularui.multiblock.MegaGasTurbineGui;
import com.xyp.gtneverreset.common.machine.tooltip.AutoMultiblockTooltipBuilder;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import gregtech.GTMod;
import gregtech.api.casing.Casings;
import gregtech.api.enums.HatchElement;
import gregtech.api.enums.HeatingCoilLevel;
import gregtech.api.enums.Materials;
import gregtech.api.enums.MetaTileEntityIDs;
import gregtech.api.enums.Textures;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.ICasingTextureProvider;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.items.MetaGeneratedTool;
import gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.metatileentity.implementations.MTEHatchDynamo;
import gregtech.api.metatileentity.implementations.MTEHatchInputBus;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.recipe.check.SimpleCheckRecipeResult;
import gregtech.api.render.TextureFactory;
import gregtech.api.structure.error.ErrorType;
import gregtech.api.structure.error.StructureError;
import gregtech.api.structure.error.StructureErrors;
import gregtech.api.util.GTStructureUtility.ProxyStructureElement;
import gregtech.api.util.GTUtility;
import gregtech.api.util.MultiblockTooltipBuilder;
import gregtech.api.util.TurbineStatCalculator;
import gregtech.api.util.shutdown.ShutDownReason;
import gregtech.api.util.shutdown.ShutDownReasonRegistry;
import gregtech.common.gui.modularui.multiblock.base.MTEMultiBlockBaseGui;
import gregtech.common.misc.GTStructureChannels;
import gregtech.common.misc.WirelessNetworkManager;
import gregtech.common.tileentities.machines.IDualInputHatch;
import gregtech.common.tileentities.machines.MTEHatchInputBusME;
import gregtech.common.tileentities.machines.multi.xlturbines.MTEXLTurbineBase;
import gtPlusPlus.xmod.gregtech.api.enums.GregtechItemList;
import gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.MTEHatchTurbine;
import tectech.thing.metaTileEntity.hatch.MTEHatchDynamoMulti;

@IMetaTileEntity.SkipGenerateDescription
public final class MegaGasTurbineController extends MTEExtendedPowerMultiBlockBase<MegaGasTurbineController>
    implements ISurvivalConstructable, ICasingTextureProvider, MultiblockTooltipSource {

    public static final int ROTOR_COUNT = 12;
    public static final int MAX_ROTOR_SPEED = 7_000;
    public static final int MIN_OUTPUT_LIMIT_PERCENT = 10;
    public static final int MAX_OUTPUT_LIMIT_PERCENT = 100;
    private static final int BASE_ACCELERATION = 5;
    private static final int LARGE_TURBINES = 16;
    private static final int OUTPUT_MULTIPLIER = 100;
    private static final int UPGRADE_MULTIPLIER = 3;
    private static final int UPGRADE_EFFICIENCY = 130;
    public static final int HIGH_SPEED_OUTPUT = 3;
    public static final int HIGH_SPEED_WEAR = 10;
    private static final int HIGH_SPEED_MAINTENANCE = 8;
    private static final int CYCLE_TICKS = 20;
    private static final int DYNAMOS_PER_PIECE = 4;
    private static final String MAIN = "main";
    private static final String UPGRADE = "upgrade";
    private static final int MAIN_X = 5, MAIN_Y = 5, MAIN_Z = 0;
    private static final int UPGRADE_X = 6, UPGRADE_Y = 5, UPGRADE_Z = 1;
    private static final Casings CASING = Casings.StainlessSteelTurbineCasing;
    private static final String ROTOR_KEY = "GT5U.MBTT.RotorAssembly";

    private static IStructureDefinition<MegaGasTurbineController> createStructure() {
        int texture = CASING.getTextureId();
        return StructureDefinition.<MegaGasTurbineController>builder()
            .addShape(MAIN, transpose(MultiblockStructureLoader.load("mega_gas_turbine")))
            .addShape(UPGRADE, transpose(MultiblockStructureLoader.load("mega_gas_turbine_upgrade")))
            .addElement('A', Casings.CleanStainlessSteelMachineCasing.asElement())
            .addElement('B', CASING.asElement())
            .addElement(
                'C',
                buildHatchAdder(MegaGasTurbineController.class).atLeast(Maintenance, InputHatch)
                    .casingIndex(texture)
                    .hint(1)
                    .buildAndChain(
                        buildHatchAdder(MegaGasTurbineController.class)
                            .anyOf(
                                InputBus,
                                OutputHatch,
                                Dynamo.withAdder(MegaGasTurbineController::addDynamo)
                                    .withCount(MegaGasTurbineController::dynamoCount))
                            .shouldReject(machine -> true)
                            .casingIndex(texture)
                            .hint(1)
                            .build(),
                        CASING.asElement()))
            .addElement('E', Casings.SteelGearBoxCasing.asElement())
            .addElement('F', Muffler.newAny(texture, 2, ForgeDirection.UP))
            .addElement(
                'G',
                GTStructureChannels.HEATING_COIL
                    .use(activeCoils(ofCoil((machine, level) -> { machine.coil = level; }, machine -> machine.coil))))
            .addElement(
                'H',
                chainAllGlasses(-1, (machine, tier) -> machine.glassTier = tier, machine -> machine.glassTier))
            .addElement('I', rotorElement(false))
            .addElement('J', rotorElement(true))
            .addElement('a', Casings.StableTitaniumMachineCasing.asElement())
            .addElement('b', Casings.TitaniumTurbineCasing.asElement())
            .addElement(
                'c',
                buildHatchAdder(MegaGasTurbineController.class).anyOf(Dynamo)
                    .adder(MegaGasTurbineController::collectRearDynamo)
                    .shouldReject(machine -> true)
                    .casingIndex(texture)
                    .hint(5)
                    .buildAndChain(CASING.asElement()))
            .addElement('d', Casings.TitaniumPipeCasing.asElement())
            .addElement('e', Casings.EngineIntakeCasing.asElement())
            .addElement('f', ofFrame(Materials.Titanium))
            .addElement('g', ofFrame(Materials.BlackSteel))
            .addElement('h', Casings.FilterMachineCasing.asElement())
            .addElement('i', Casings.ReinforcedGlass.asElement())
            .addElement('j', Casings.TitaniumGearBoxCasing.asElement())
            .build();
    }

    private static IStructureElement<MegaGasTurbineController> rotorElement(boolean front) {
        var element = StructureTooltipHooks.describeAsHatch(
            buildHatchAdder(MegaGasTurbineController.class).hatchId(MetaTileEntityIDs.Hatch_Turbine_Rotor.ID)
                .adder((machine, tile, texture) -> machine.addRotor(tile, texture, front))
                .allowOnly(front ? ForgeDirection.NORTH : ForgeDirection.SOUTH)
                .casingIndex(CASING.getTextureId())
                .exclusive()
                .hint(front ? 3 : 4),
            ROTOR_KEY);
        // Creative hatch placement lacks StructureLib's survival facing context.
        return new ProxyStructureElement<>(element) {

            @Override
            public boolean placeBlock(MegaGasTurbineController machine, World world, int x, int y, int z,
                ItemStack trigger) {
                if (!super.placeBlock(machine, world, x, y, z, trigger)) return false;
                if (world.getTileEntity(x, y, z) instanceof IGregTechTileEntity tile) {
                    tile.setFrontFacing(machine.rotorFacing(front));
                }
                return true;
            }
        };
    }

    private int rotorSpeed;
    private long fuelCredit;
    private int outputLimitPercent = MAX_OUTPUT_LIMIT_PERCENT;
    private boolean wirelessOutput;

    private final List<MTEHatchTurbine> holders = new ArrayList<>(ROTOR_COUNT);
    private final List<IGregTechTileEntity> rearDynamos = new ArrayList<>(DYNAMOS_PER_PIECE);
    private HeatingCoilLevel coil = HeatingCoilLevel.None;
    private int glassTier = -1;
    private boolean upgraded;
    private GasDraw pendingFuel = GasDraw.NONE;
    private GasDraw lastFuel = GasDraw.NONE;
    private long ratedOutput;
    private int fuelEfficiencyPercent;

    public MegaGasTurbineController(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private MegaGasTurbineController(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new MegaGasTurbineController(mName);
    }

    @Override
    public void onFirstTick(IGregTechTileEntity tile) {
        super.onFirstTick(tile);
        if (!tile.isServerSide() || !wirelessOutput) return;
        UUID owner = resolveWirelessOwner();
        if (owner != null) WirelessNetworkManager.strongCheckOrAddUser(owner);
    }

    @Override
    public void onPostTick(IGregTechTileEntity tile, long tick) {
        super.onPostTick(tile, tick);
        if (!tile.isServerSide() || mStartUpCheck >= 0) return;
        boolean running = tile.isActive() && mMachine;
        if (!running) {
            rotorSpeed = Math.max(0, rotorSpeed - BASE_ACCELERATION);
            lEUt = 0;
            lastFuel = GasDraw.NONE;
        }
        for (var holder : holders) {
            if (holder.isValid() && holder.getBaseMetaTileEntity()
                .isActive() != running) holder.setActive(running);
        }
    }

    @Override
    public void stopMachine(ShutDownReason reason) {
        super.stopMachine(reason);
        lastFuel = GasDraw.NONE;
    }

    @Override
    public void clearHatches() {
        super.clearHatches();
        for (var holder : holders) {
            if (holder.isValid()) holder.setActive(false);
        }
        holders.clear();
        rearDynamos.clear();
        upgraded = false;
        coil = HeatingCoilLevel.None;
        glassTier = -1;
    }

    @Override
    public IStructureDefinition<MegaGasTurbineController> getStructureDefinition() {
        return StructureHolder.DEFINITION;
    }

    @Override
    public void construct(ItemStack stack, boolean hintsOnly) {
        if (hintsOnly || !mMachine) buildPiece(MAIN, stack, hintsOnly, MAIN_X, MAIN_Y, MAIN_Z);
        if (stack.stackSize >= 2 && (hintsOnly || !upgraded)) {
            buildPiece(UPGRADE, stack, hintsOnly, UPGRADE_X, UPGRADE_Y, UPGRADE_Z);
        }
    }

    @Override
    public int survivalConstruct(ItemStack stack, int budget, ISurvivalBuildEnvironment environment) {
        if (!mMachine) {
            int built = survivalBuildPiece(MAIN, stack, MAIN_X, MAIN_Y, MAIN_Z, budget, environment, false, true);
            if (built >= 0) return built;
        }
        if (stack.stackSize < 2 || upgraded) return -1;
        return survivalBuildPiece(UPGRADE, stack, UPGRADE_X, UPGRADE_Y, UPGRADE_Z, budget, environment, false, true);
    }

    @Override
    public void checkMachine(IGregTechTileEntity tile, ItemStack stack, List<StructureError> errors) {
        if (!checkPiece(MAIN, MAIN_X, MAIN_Y, MAIN_Z, errors)) return;
        int frontCount = dynamoCount();
        if (frontCount > DYNAMOS_PER_PIECE) {
            errors.add(StructureErrors.hatchCount(ErrorType.TOO_MANY, Dynamo, frontCount, DYNAMOS_PER_PIECE));
            return;
        }
        // A partial upgrade must never contribute its dynamos or invalidate a working main turbine.
        upgraded = checkPiece(UPGRADE, UPGRADE_X, UPGRADE_Y, UPGRADE_Z, null);
        if (upgraded) {
            for (var dynamo : rearDynamos) addDynamo(dynamo, CASING.getTextureId());
        }
        collectTooltipStructureRequirements(errors, upgraded ? 2 : 1);
    }

    @Override
    public void collectTooltipStructureRequirements(List<StructureError> errors, int stackSize) {
        requireHatches(errors, Maintenance, mMaintenanceHatches.size(), shouldCheckMaintenance() ? 1 : 0, 1);
        requireHatches(errors, InputHatch, mInputHatches.size(), 1, 8);
        requireHatches(errors, OutputHatch, mOutputHatches.size(), 0, 2);
        requireHatches(errors, InputBus, mInputBusses.size(), 0, 1);
        requireHatches(errors, Muffler, mMufflerHatches.size(), 1, 1);
        requireHatches(errors, Dynamo, dynamoCount(), 0, DYNAMOS_PER_PIECE * (stackSize >= 2 ? 2 : 1));
        if (!StructureTooltipHooks.onCheckHatchKeys(this, ROTOR_COUNT, ROTOR_COUNT, ROTOR_KEY)
            && holders.size() != ROTOR_COUNT) {
            errors.add(
                StructureErrors.hatchCount(
                    ErrorType.NOT_MATCH,
                    GregtechItemList.Hatch_Turbine_Rotor.get(1),
                    holders.size(),
                    ROTOR_COUNT));
        }
    }

    @Override
    public boolean usesSharedCasingForAllHatches() {
        return true;
    }

    @Override
    public void collectTooltipUpgradeRequirements(int stackSize) {
        if (stackSize >= 2) StructureTooltipHooks.onCheckHatches(this, 0, DYNAMOS_PER_PIECE, Dynamo);
    }

    private void requireHatches(List<StructureError> errors, HatchElement type, int count, int min, int max) {
        if (StructureTooltipHooks.onCheckHatches(this, min, max, type)) return;
        if (count < min) errors.add(StructureErrors.hatchCount(ErrorType.TOO_FEW, type, count, min));
        if (count > max) errors.add(StructureErrors.hatchCount(ErrorType.TOO_MANY, type, count, max));
    }

    private ForgeDirection rotorFacing(boolean front) {
        ForgeDirection direction = getBaseMetaTileEntity().getFrontFacing();
        return front ? direction : direction.getOpposite();
    }

    private boolean addRotor(IGregTechTileEntity tile, int texture, boolean front) {
        if (!(tile.getMetaTileEntity() instanceof MTEHatchTurbine holder) || holder.mTier < VoltageIndex.IV
            || tile.getFrontFacing() != rotorFacing(front)
            || !hasClearance(tile)) return false;
        holder.updateTexture(texture);
        return holders.add(holder);
    }

    private static boolean hasClearance(IGregTechTileEntity tile) {
        ForgeDirection facing = tile.getFrontFacing();
        World world = tile.getWorld();
        for (int side = -2; side <= 2; side++) {
            for (int dy = -2; dy <= 2; dy++) {
                if (side == 0 && dy == 0) continue;
                int x = tile.getXCoord() + side * facing.offsetZ;
                int y = tile.getYCoord() + dy;
                int z = tile.getZCoord() + side * facing.offsetX;
                if (world.getTileEntity(x, y, z) instanceof IGregTechTileEntity other
                    && other.getMetaTileEntity() instanceof MTEHatchTurbine) return false;
                if (Math.abs(side) < 2 && Math.abs(dy) < 2
                    && !world.isAirBlock(x + facing.offsetX, y, z + facing.offsetZ)) return false;
            }
        }
        return true;
    }

    @Override
    public RecipeMap<?> getRecipeMap() {
        return RecipeMaps.gasTurbineFuels;
    }

    @Override
    public CheckRecipeResult checkProcessing() {
        pendingFuel = GasDraw.NONE;
        lEUt = 0;
        ratedOutput = 0;
        fuelEfficiencyPercent = 0;
        if (!mMachine) return CheckRecipeResultRegistry.NO_RECIPE;
        ItemStack rotor = prepareRotors();
        if (rotor == null) {
            rotorSpeed = 0;
            return CheckRecipeResultRegistry.NO_TURBINE_FOUND;
        }
        var stats = new TurbineStatCalculator((MetaGeneratedTool) rotor.getItem(), rotor);
        long power = (long) (stats.getOptimalGasEUt() * LARGE_TURBINES) * OUTPUT_MULTIPLIER;
        if (upgraded) power *= UPGRADE_MULTIPLIER;
        if (machineMode == 1) power *= HIGH_SPEED_OUTPUT;
        if (wirelessOutput) {
            UUID owner = resolveWirelessOwner();
            if (owner == null) {
                // #tr GT5U.gui.text.recipe_result.mega_gas_turbine_no_wireless_owner
                // # Missing owner for wireless grid
                // # zh_CN 缺少机主，无法接入无线电网
                return SimpleCheckRecipeResult.ofFailure("mega_gas_turbine_no_wireless_owner");
            }
            WirelessNetworkManager.strongCheckOrAddUser(owner);
            ratedOutput = power;
        } else {
            long dynamoCapacity = getDynamoCapacity();
            if (dynamoCapacity <= 0) {
                // #tr GT5U.gui.text.recipe_result.mega_gas_turbine_no_dynamo
                // # No dynamo hatch installed
                // # zh_CN 未安装动力仓
                return SimpleCheckRecipeResult.ofFailure("mega_gas_turbine_no_dynamo");
            }
            ratedOutput = Math.min(power, dynamoCapacity);
        }
        fuelEfficiencyPercent = Math.round(stats.getGasEfficiency() * (upgraded ? UPGRADE_EFFICIENCY : 100));
        if (ratedOutput <= 0 || fuelEfficiencyPercent <= 0) return CheckRecipeResultRegistry.NO_FUEL_FOUND;

        int speed = Math.min(MAX_ROTOR_SPEED, rotorSpeed + acceleration() * CYCLE_TICKS);
        long speedOutput = speed == MAX_ROTOR_SPEED ? ratedOutput
            : (long) ((double) ratedOutput * speed / MAX_ROTOR_SPEED * speed / MAX_ROTOR_SPEED);
        long target = Math.max(1, Math.min(speedOutput, ratedOutput * outputLimitPercent / 100));
        long demand = target * CYCLE_TICKS * 100 - fuelCredit;
        if (demand > 0) pendingFuel = drawFuel(demand);
        lEUt = Math.min(target, (fuelCredit + pendingFuel.credit()) / (CYCLE_TICKS * 100));
        if (lEUt <= 0) return CheckRecipeResultRegistry.NO_FUEL_FOUND;

        mEfficiency = 10_000 - 1_000 * (getIdealStatus() - getRepairStatus());
        mMaxProgresstime = CYCLE_TICKS;
        return CheckRecipeResultRegistry.GENERATING;
    }

    // Gas is bought by the litre but spent by the tick. Store hundredths of an EU to preserve fractional efficiency.
    private GasDraw drawFuel(long demand) {
        for (FluidStack fluid : getStoredFluids()) {
            if (fluid.amount <= 0) continue;
            var recipe = RecipeMaps.gasTurbineFuels.getBackend()
                .findFuel(fluid);
            if (recipe == null || recipe.mSpecialValue <= 0) continue;
            long energyPerLitre = (long) recipe.mSpecialValue * fuelEfficiencyPercent;
            // Don't debit a small last batch unless it can sustain at least 1 EU/t for this cycle.
            if (fuelCredit + energyPerLitre < CYCLE_TICKS * 100) {
                int minimum = (int) Math.ceilDiv(CYCLE_TICKS * 100 - fuelCredit, energyPerLitre);
                if (!depleteInput(new FluidStack(fluid, minimum), true)) continue;
            }
            int request = (int) Math.min(Integer.MAX_VALUE, Math.ceilDiv(demand, energyPerLitre));
            int drained = depleteInputQuantity(new FluidStack(fluid, request), false);
            if (drained > 0) return new GasDraw(
                fluid.getFluid()
                    .getName(),
                drained,
                drained * energyPerLitre);
        }
        return GasDraw.NONE;
    }

    @Override
    public void endRecipeProcessing() {
        super.endRecipeProcessing();
        // ME hatches may reject a simulated withdrawal and stop the machine during the call above.
        if (checkRecipeResult.wasSuccessful()) {
            fuelCredit += pendingFuel.credit();
            lastFuel = pendingFuel;
        } else {
            mMaxProgresstime = 0;
            lEUt = 0;
            lastFuel = GasDraw.NONE;
        }
        pendingFuel = GasDraw.NONE;
    }

    @Override
    public boolean onRunningTick(ItemStack stack) {
        if (!rotorsIntact()) {
            rotorSpeed = 0;
            stopMachine(ShutDownReasonRegistry.NO_TURBINE);
            return false;
        }
        rotorSpeed = Math.min(MAX_ROTOR_SPEED, rotorSpeed + acceleration());
        if (machineMode == 1) mRuntime += HIGH_SPEED_MAINTENANCE * (upgraded ? UPGRADE_MULTIPLIER : 1) - 1;
        long cap = wirelessOutput ? Long.MAX_VALUE : getDynamoCapacity();
        lEUt = Math.min(lEUt, Math.min(cap, fuelCredit / 100));
        fuelCredit -= lEUt * 100;
        if (lEUt > 0) emitEnergy(getCurrentOutput());
        if (mProgresstime + 1 == mMaxProgresstime) wearRotors();
        return true;
    }

    private void emitEnergy(long eu) {
        if (!wirelessOutput) {
            addEnergyOutput(eu);
            return;
        }
        UUID owner = resolveWirelessOwner();
        if (owner != null) WirelessNetworkManager.addEUToGlobalEnergyMap(owner, eu);
    }

    private UUID resolveWirelessOwner() {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (tile == null) return null;
        UUID owner = tile.getOwnerUuid();
        return owner == null || owner.equals(GTUtility.defaultUuid) ? null : owner;
    }

    private int acceleration() {
        return BASE_ACCELERATION + Math.max(0, coil.getTier());
    }

    private ItemStack prepareRotors() {
        if (holders.size() != ROTOR_COUNT) return null;
        ItemStack reference = null;
        for (var holder : holders) {
            if (!holder.isValid()) return null;
            ItemStack rotor = holder.getStackInSlot(0);
            if (rotor == null) continue;
            if (!matchesRotor(rotor, reference)) return null;
            reference = rotor;
        }
        for (var holder : holders) {
            if (holder.getStackInSlot(0) != null) continue;
            ItemStack rotor = takeSpareRotor(reference);
            if (rotor == null) return null;
            holder.setInventorySlotContents(0, rotor);
            holder.markDirty();
            reference = rotor;
        }
        return reference;
    }

    private ItemStack takeSpareRotor(ItemStack reference) {
        for (var bus : mInputBusses) {
            if (!bus.isValid()) continue;
            for (int slot = 0; slot < bus.getSizeInventory(); slot++) {
                if (!bus.isValidSlot(slot) || !matchesRotor(bus.getStackInSlot(slot), reference)) continue;
                ItemStack spare = bus.decrStackSize(slot, 1);
                if (spare == null) continue;
                bus.markDirty();
                return spare;
            }
        }
        return null;
    }

    private boolean rotorsIntact() {
        if (holders.size() != ROTOR_COUNT) return false;
        ItemStack reference = null;
        for (var holder : holders) {
            if (!holder.isValid()) return false;
            ItemStack rotor = holder.getStackInSlot(0);
            if (!matchesRotor(rotor, reference)) return false;
            reference = rotor;
        }
        return true;
    }

    private static boolean matchesRotor(ItemStack stack, ItemStack reference) {
        return MTEXLTurbineBase.isValidTurbine(stack) && (reference == null || (stack.isItemEqual(reference)
            && MetaGeneratedTool.getPrimaryMaterial(stack) == MetaGeneratedTool.getPrimaryMaterial(reference)));
    }

    private void wearRotors() {
        long wear = (upgraded ? UPGRADE_MULTIPLIER : 1) * (machineMode == 1 ? HIGH_SPEED_WEAR : 1);
        for (var holder : holders) {
            ItemStack rotor = holder.getStackInSlot(0);
            ((MetaGeneratedTool) rotor.getItem()).doDamage(rotor, wear);
            if (rotor.stackSize <= 0) holder.setInventorySlotContents(0, null);
            holder.markDirty();
        }
    }

    @Override
    public boolean addInputHatchToMachineList(IGregTechTileEntity tile, int texture) {
        return !(tile.getMetaTileEntity() instanceof IDualInputHatch)
            && super.addInputHatchToMachineList(tile, texture);
    }

    @Override
    public boolean addInputBusToMachineList(IGregTechTileEntity tile, int texture) {
        if (!(tile.getMetaTileEntity() instanceof MTEHatchInputBus bus) || bus instanceof MTEHatchInputBusME
            || bus instanceof IDualInputHatch
            || !super.addInputBusToMachineList(tile, texture)) return false;
        // The gas recipe map contains no item inputs and would reject every spare rotor.
        bus.mRecipeMap = null;
        return true;
    }

    private boolean addDynamo(IGregTechTileEntity tile, int texture) {
        return addDynamoToMachineList(tile, texture) || addExoticDynamoToMachineList(tile, texture);
    }

    private boolean collectRearDynamo(IGregTechTileEntity tile, int texture) {
        return rearDynamos.size() < DYNAMOS_PER_PIECE && tile.getMetaTileEntity() instanceof MTEHatchDynamo dynamo
            && (dynamo.maxAmperesOut() <= 4 || dynamo instanceof MTEHatchDynamoMulti)
            && rearDynamos.add(tile);
    }

    private int dynamoCount() {
        return mDynamoHatches.size() + mExoticDynamoHatches.size();
    }

    public long getDynamoCapacity() {
        long capacity = 0;
        for (var hatch : mDynamoHatches) capacity += capacityOf(hatch);
        for (var hatch : mExoticDynamoHatches) capacity += capacityOf(hatch);
        return Math.min(capacity, Integer.MAX_VALUE);
    }

    private static long capacityOf(MTEHatch hatch) {
        return hatch.isValid() ? hatch.maxEUOutput() * hatch.maxAmperesOut() : 0;
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int color,
        boolean active, boolean redstone) {
        if (side != facing) return new ITexture[] { getCasingTexture() };
        return new ITexture[] { getCasingTexture(), TextureFactory.builder()
            .addIcon(active ? Textures.BlockIcons.LARGETURBINE_NEW_ACTIVE5 : Textures.BlockIcons.LARGETURBINE_NEW5)
            .extFacing()
            .build() };
    }

    @Override
    public ITexture getCasingTexture() {
        return CASING.getCasingTexture();
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.mega_gas_turbine.name";
    }

    @Override
    public MultiblockTooltipBuilder createTooltip() {
        return new AutoMultiblockTooltipBuilder().addAutoTooltipWithIntro(this)
            .toolTipFinisher();
    }

    @Override
    public String getTooltipMachineType() {
        return StatCollector.translateToLocal(getLocalNameKey());
    }

    @Override
    public String getTooltipPath() {
        return "mega-gas-turbine";
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        return Map.of(
            "equivalent",
            LARGE_TURBINES * OUTPUT_MULTIPLIER,
            "upgrade",
            UPGRADE_MULTIPLIER,
            "efficiencyBonus",
            UPGRADE_EFFICIENCY - 100,
            "acceleration",
            100 / BASE_ACCELERATION,
            "speed",
            HIGH_SPEED_OUTPUT,
            "wear",
            HIGH_SPEED_WEAR,
            "maintenance",
            HIGH_SPEED_MAINTENANCE,
            "dynamos",
            DYNAMOS_PER_PIECE);
    }

    @Override
    protected MTEMultiBlockBaseGui<MegaGasTurbineController> getGui() {
        return new MegaGasTurbineGui(this);
    }

    @Override
    public boolean supportsMachineModeSwitch() {
        return true;
    }

    @Override
    public void setMachineMode(int mode) {
        if (mode == machineMode || (mode != 0 && mode != 1)) return;
        super.setMachineMode(mode);
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (tile == null || !tile.isServerSide()) return;
        rotorSpeed = 0;
        mProgresstime = mMaxProgresstime = 0;
        lEUt = 0;
        lastFuel = GasDraw.NONE;
        tile.markDirty();
    }

    public int getOutputLimitPercent() {
        return outputLimitPercent;
    }

    public void setOutputLimitPercent(int percent) {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (tile == null || !tile.isServerSide()) return;
        int limit = Math.clamp(percent, MIN_OUTPUT_LIMIT_PERCENT, MAX_OUTPUT_LIMIT_PERCENT);
        if (limit == outputLimitPercent) return;
        outputLimitPercent = limit;
        tile.markDirty();
    }

    public boolean isWirelessOutput() {
        return wirelessOutput;
    }

    public void setWirelessOutput(boolean wireless) {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (tile == null || !tile.isServerSide() || wireless == wirelessOutput) return;
        wirelessOutput = wireless;
        if (wireless) {
            UUID owner = resolveWirelessOwner();
            if (owner != null) WirelessNetworkManager.strongCheckOrAddUser(owner);
        }
        tile.markDirty();
    }

    @Override
    public String getMachineModeName() {
        // #tr gtnr.machine.mega_gas_turbine.mode.high
        // # High speed
        // # zh_CN 高速
        if (machineMode == 1) return StatCollector.translateToLocal("gtnr.machine.mega_gas_turbine.mode.high");
        // #tr gtnr.machine.mega_gas_turbine.mode.normal
        // # Normal
        // # zh_CN 普通
        return StatCollector.translateToLocal("gtnr.machine.mega_gas_turbine.mode.normal");
    }

    @Override
    public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        tag.setInteger("rotorSpeed", rotorSpeed);
        tag.setLong("gasFuelCredit", fuelCredit);
        tag.setInteger("outputLimitPercent", outputLimitPercent);
        tag.setBoolean("wirelessOutput", wirelessOutput);
    }

    @Override
    public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        rotorSpeed = Math.clamp(tag.getInteger("rotorSpeed"), 0, MAX_ROTOR_SPEED);
        fuelCredit = Math.max(0, tag.getLong("gasFuelCredit"));
        outputLimitPercent = tag.hasKey("outputLimitPercent")
            ? Math.clamp(tag.getInteger("outputLimitPercent"), MIN_OUTPUT_LIMIT_PERCENT, MAX_OUTPUT_LIMIT_PERCENT)
            : MAX_OUTPUT_LIMIT_PERCENT;
        wirelessOutput = tag.getBoolean("wirelessOutput");
        pendingFuel = GasDraw.NONE;
        lastFuel = GasDraw.NONE;
    }

    @Override
    public boolean supportsPowerPanel() {
        return false;
    }

    @Override
    public boolean showRecipeTextInGUI() {
        return false;
    }

    @Override
    protected boolean filtersFluid() {
        return false;
    }

    @Override
    protected IAlignmentLimits getInitialAlignmentLimits() {
        return (direction, rotation, flip) -> direction.offsetY == 0 && rotation.isNotRotated() && flip.isNotFlipped();
    }

    @Override
    public int getPollutionPerSecond(ItemStack stack) {
        return GTMod.proxy.mPollutionLargeGasTurbinePerSecond;
    }

    public boolean isUpgraded() {
        return upgraded;
    }

    public int getLoadedRotors() {
        int loaded = 0;
        for (var holder : holders) {
            if (holder.isValid() && holder.hasTurbine()) loaded++;
        }
        return loaded;
    }

    public int getWeakestRotorPercent() {
        if (holders.size() != ROTOR_COUNT) return 0;
        int weakest = 100;
        for (var holder : holders) {
            if (!holder.isValid()) return 0;
            ItemStack rotor = holder.getStackInSlot(0);
            if (!MTEXLTurbineBase.isValidTurbine(rotor)) return 0;
            long maximum = MetaGeneratedTool.getToolMaxDamage(rotor);
            long damage = MetaGeneratedTool.getToolDamage(rotor);
            if (maximum <= 0 || damage >= maximum) return 0;
            weakest = Math.min(weakest, Math.max(1, (int) ((maximum - damage) * 100D / maximum)));
        }
        return weakest;
    }

    public int getCoilTier() {
        return Math.max(0, coil.getTier() + 1);
    }

    public int getRotorSpeed() {
        return rotorSpeed;
    }

    public long getCurrentOutput() {
        return lEUt * mEfficiency / 10_000;
    }

    public long getRatedOutput() {
        return ratedOutput;
    }

    public int getFuelEfficiencyPercent() {
        return fuelEfficiencyPercent;
    }

    public int getGasLitresPerSecond() {
        return lastFuel.litres();
    }

    public String getFuelName() {
        return lastFuel.name();
    }

    private record GasDraw(String name, int litres, long credit) {

        private static final GasDraw NONE = new GasDraw("", 0, 0);
    }

    private static final class StructureHolder {

        private static final IStructureDefinition<MegaGasTurbineController> DEFINITION = createStructure();
    }
}
