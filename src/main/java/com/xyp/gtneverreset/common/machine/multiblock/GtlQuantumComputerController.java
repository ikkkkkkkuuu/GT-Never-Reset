package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.gtnhlib.util.numberformatting.NumberFormatUtil.formatNumber;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlock;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlockAnyMeta;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofChain;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.transpose;
import static gregtech.api.enums.HatchElement.Maintenance;
import static gregtech.api.util.GTStructureUtility.activeCoils;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTStructureUtility.ofCoil;
import static gregtech.api.util.GTStructureUtility.ofFrame;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;

import com.gtnewhorizon.structurelib.alignment.IAlignmentLimits;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.IStructureElement;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.gtnewhorizon.structurelib.util.Vec3Impl;
import com.xyp.gtneverreset.api.machine.MultiblockTooltipSource;
import com.xyp.gtneverreset.common.machine.tooltip.AutoMultiblockTooltipBuilder;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import appeng.api.AEApi;
import bartworks.common.loaders.ItemRegistry;
import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.casing.Casings;
import gregtech.api.enums.HeatingCoilLevel;
import gregtech.api.enums.Materials;
import gregtech.api.enums.Mods;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechDeviceInformation;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEEnhancedMultiBlockBase;
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.recipe.check.SimpleCheckRecipeResult;
import gregtech.api.render.TextureFactory;
import gregtech.api.structure.error.StructureError;
import gregtech.api.structure.error.StructureErrors;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTUtility;
import gregtech.api.util.IGTHatchAdder;
import gregtech.api.util.MultiblockTooltipBuilder;
import gregtech.common.WirelessComputationPacket;
import gregtech.common.blocks.ItemMachines;
import gregtech.common.misc.WirelessNetworkManager;
import gtPlusPlus.core.fluids.GTPPFluids;
import tectech.mechanics.dataTransport.QuantumDataPacket;
import tectech.thing.metaTileEntity.hatch.MTEHatchDataOutput;
import tectech.thing.metaTileEntity.hatch.MTEHatchWirelessComputationOutput;
import tectech.util.CommonValues;

@IMetaTileEntity.SkipGenerateName
@IMetaTileEntity.SkipGenerateDescription
public final class GtlQuantumComputerController extends MTEEnhancedMultiBlockBase<GtlQuantumComputerController>
    implements ISurvivalConstructable, MultiblockTooltipSource {

    private static final String PIECE = "main";
    private static final int OFFSET_X = 74, OFFSET_Y = 67, OFFSET_Z = 68;
    private static final String DATA_OUTPUT_KEY = "gt.blockmachines.hatch.dataout.tier.07.name";
    private static final String WIRELESS_OUTPUT_KEY = "gt.blockmachines.hatch.dataout.wireless.tier.12.name";
    private static final String COOLANT_INPUT_KEY = "GT5U.MBTT.InputHatch";
    private static final int DATA_PERIOD = 20;
    private static final int PUBLISH_PHASE = (CommonValues.MOVE_AT + DATA_PERIOD - 1) % DATA_PERIOD;
    private static final Casings CASING = Casings.HighPowerCasing;
    private static final IIconContainer FRONT = Textures.BlockIcons
        .custom(Mods.GregTech.resourceDomain, "iconsets/EM_COMPUTER");
    private static final IIconContainer FRONT_ACTIVE = Textures.BlockIcons
        .custom(Mods.GregTech.resourceDomain, "iconsets/EM_COMPUTER_ACTIVE");
    private static final CheckRecipeResult COMPUTING = SimpleCheckRecipeResult.ofSuccess("computing");
    // #tr GT5U.gui.text.recipe_result.gtnr_quantum_invalid_circuit
    // # Insert a programmable circuit set to number 1–8.
    // # zh_CN 请放入编程电路，并将编程电路号设为 1–8。
    private static final CheckRecipeResult INVALID_CIRCUIT = SimpleCheckRecipeResult
        .ofFailure("gtnr_quantum_invalid_circuit");
    // #tr GT5U.gui.text.recipe_result.gtnr_quantum_no_coolant
    // # Insufficient Gelid Cryotheum
    // # zh_CN 极寒之凛冰不足
    private static final CheckRecipeResult NO_COOLANT = SimpleCheckRecipeResult.ofFailure("gtnr_quantum_no_coolant");
    // #tr GT5U.gui.text.recipe_result.gtnr_quantum_no_wireless_eu
    // # Insufficient energy in the machine owner's wireless network
    // # zh_CN 机器所有者的无线电网电量不足
    private static final CheckRecipeResult NO_WIRELESS_EU = SimpleCheckRecipeResult
        .ofFailure("gtnr_quantum_no_wireless_eu");
    // #tr GT5U.gui.text.recipe_result.gtnr_quantum_no_output_owner
    // # Place the wireless computation output hatch with a player to bind its team.
    // # zh_CN 请由玩家放置无线算力输出仓，以绑定所属队伍。
    private static final CheckRecipeResult NO_OUTPUT_OWNER = SimpleCheckRecipeResult
        .ofFailure("gtnr_quantum_no_output_owner");

    private static IStructureDefinition<GtlQuantumComputerController> createStructure() {
        ItemStack netherStarBlock = GTOreDictUnificator.get(OrePrefixes.block, Materials.NetherStar, 1);
        Block chain = etFuturumBlock("chain");
        Block netherite = etFuturumBlock("netherite_block");
        Block beacon = etFuturumBlock("beacon");
        return StructureDefinition.<GtlQuantumComputerController>builder()
            .addShape(PIECE, transpose(MultiblockStructureLoader.load("gtl_quantum_computer")))
            .addElement(
                'A',
                ofChain(
                    hatch(
                        MTEHatchDataOutput.class,
                        GtlQuantumComputerController::addDataOutput,
                        machine -> machine.dataOutput != null,
                        DATA_OUTPUT_KEY),
                    hatch(
                        MTEHatchWirelessComputationOutput.class,
                        GtlQuantumComputerController::addDataOutput,
                        machine -> machine.dataOutput != null,
                        WIRELESS_OUTPUT_KEY),
                    hatch(
                        MTEHatchInput.class,
                        GtlQuantumComputerController::addCoolantInput,
                        machine -> machine.coolantInput != null,
                        COOLANT_INPUT_KEY),
                    buildHatchAdder(GtlQuantumComputerController.class).atLeast(Maintenance)
                        .casingIndex(CASING.getTextureId())
                        .hint(1)
                        .build(),
                    CASING.asElement()))
            .addElement('B', ofBlock(ItemRegistry.bw_realglas, 4))
            .addElement('C', Casings.ComputerHeatVent.asElement())
            .addElement('D', Casings.TungstenSteelReinforcedBlock.asElement())
            .addElement('E', Casings.AdvancedIridiumPlatedMachineCasing.asElement())
            .addElement('F', Casings.LaserContainmentCasing.asElement())
            .addElement('G', netherite == null ? Casings.NeutroniumCasing.asElement() : ofBlock(netherite, 0))
            .addElement('I', Casings.MolecularCasing.asElement())
            .addElement(
                'J',
                beacon == null ? ofBlock(Blocks.beacon, 0) : ofChain(ofBlock(beacon, 0), ofBlock(Blocks.beacon, 0)))
            .addElement(
                'K',
                ofBlock(
                    AEApi.instance()
                        .definitions()
                        .blocks()
                        .quartzVibrantGlass()
                        .maybeBlock()
                        .get(),
                    0))
            .addElement('L', ofBlock(Blocks.glowstone, 0))
            .addElement(
                'M',
                activeCoils(ofCoil((machine, level) -> { machine.coil = level; }, machine -> machine.coil)))
            .addElement('N', Casings.EVMachineCasing.asElement())
            .addElement('O', Casings.AdvancedCryogenicCasing.asElement())
            .addElement('P', Casings.QuantumGlass.asElement())
            .addElement('Q', chain == null ? ofBlock(Blocks.iron_bars, 0) : ofBlockAnyMeta(chain))
            .addElement('R', ofFrame(Materials.Tritanium))
            .addElement(
                'S',
                netherStarBlock == null ? ofBlock(Blocks.quartz_block, 0)
                    : ofBlock(Block.getBlockFromItem(netherStarBlock.getItem()), netherStarBlock.getItemDamage()))
            .addElement('T', Casings.CleanStainlessSteelMachineCasing.asElement())
            .addElement('U', Casings.AdvancedAirFilterVentCasing.asElement())
            .addElement('V', Casings.FusionCoilBlock.asElement())
            .addElement('W', Casings.AdvancedComputerCasing.asElement())
            .build();
    }

    private static Block etFuturumBlock(String name) {
        return Mods.EtFuturumRequiem.isModLoaded() ? GameRegistry.findBlock(Mods.EtFuturumRequiem.ID, name) : null;
    }

    private static IStructureElement<GtlQuantumComputerController> hatch(Class<? extends IMetaTileEntity> type,
        IGTHatchAdder<GtlQuantumComputerController> adder, Predicate<GtlQuantumComputerController> installed,
        String nameKey) {
        return StructureTooltipHooks.describeAsHatch(
            buildHatchAdder(GtlQuantumComputerController.class).hatchClass(type)
                .hatchItemFilter(machine -> stack -> matchesHatch(ItemMachines.getMetaTileEntity(stack), type))
                .shouldSkip((machine, tile) -> matchesHatch(tile.getMetaTileEntity(), type))
                .shouldReject(installed)
                .adder(adder)
                .casingIndex(CASING.getTextureId())
                .hint(1),
            nameKey);
    }

    private static boolean matchesHatch(IMetaTileEntity hatch, Class<? extends IMetaTileEntity> type) {
        return hatch != null && hatch.getClass() == type;
    }

    private int coolantCredit;

    private HeatingCoilLevel coil = HeatingCoilLevel.None;
    private MTEHatchInput coolantInput;
    private MTEHatchDataOutput dataOutput;
    private QuantumResearchOperatingPoint operatingPoint;
    private int configuredCircuit;
    private int coilTemperature;
    private long computationThisPeriod;

    public GtlQuantumComputerController(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private GtlQuantumComputerController(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new GtlQuantumComputerController(mName);
    }

    @Override
    public void onDisableWorking() {
        super.onDisableWorking();
        setRunning(false);
    }

    @Override
    public void onUnload() {
        super.onUnload();
        computationThisPeriod = 0;
    }

    @Override
    protected IAlignmentLimits getInitialAlignmentLimits() {
        return (direction, rotation, flip) -> direction.offsetY == 0 && rotation.isNotRotated() && flip.isNotFlipped();
    }

    @Override
    public IStructureDefinition<GtlQuantumComputerController> getStructureDefinition() {
        return StructureHolder.DEFINITION;
    }

    @Override
    public void construct(ItemStack stack, boolean hintsOnly) {
        buildPiece(PIECE, stack, hintsOnly, OFFSET_X, OFFSET_Y, OFFSET_Z);
    }

    @Override
    public int survivalConstruct(ItemStack stack, int budget, ISurvivalBuildEnvironment env) {
        return mMachine ? -1 : survivalBuildPiece(PIECE, stack, OFFSET_X, OFFSET_Y, OFFSET_Z, budget, env, false, true);
    }

    @Override
    public void checkMachine(IGregTechTileEntity tile, ItemStack stack, List<StructureError> errors) {
        if (checkPiece(PIECE, OFFSET_X, OFFSET_Y, OFFSET_Z, errors)) collectTooltipStructureRequirements(errors);
    }

    @Override
    public void collectTooltipStructureRequirements(List<StructureError> errors) {
        checkHatchExact(errors, Maintenance, 1);
        StructureTooltipHooks.onCheckHatchKeys(this, 0, 1, COOLANT_INPUT_KEY);
        if (!StructureTooltipHooks.onCheckHatchKeys(this, 1, 1, DATA_OUTPUT_KEY, WIRELESS_OUTPUT_KEY)
            && dataOutput == null) {
            errors.add(StructureErrors.of("GT5U.gui.text.structure_error.missing_data_output_hatch"));
        }
    }

    @Override
    public boolean usesSharedCasingForAllHatches() {
        return true;
    }

    @Override
    public void clearHatches() {
        super.clearHatches();
        coolantInput = null;
        dataOutput = null;
        coil = HeatingCoilLevel.None;
    }

    @Override
    protected void onStructureCheckFinished(IGregTechTileEntity tile) {
        super.onStructureCheckFinished(tile);
        if (mMachine) return;
        operatingPoint = null;
        coilTemperature = 0;
        computationThisPeriod = 0;
        setRunning(false);
    }

    @Override
    protected void runMachine(IGregTechTileEntity tile, long tick) {
        if (dataOutput == null || !dataOutput.isValid()) {
            setCheckRecipeResult(CheckRecipeResultRegistry.NO_RECIPE);
            setRunning(false);
            computationThisPeriod = 0;
            return;
        }

        updateOperatingPoint();
        IGregTechTileEntity wirelessOutput = dataOutput instanceof MTEHatchWirelessComputationOutput
            ? dataOutput.getBaseMetaTileEntity()
            : null;
        CheckRecipeResult result = checkAndPayForTick(tile, wirelessOutput);
        setCheckRecipeResult(result);
        boolean running = result.wasSuccessful();
        setRunning(running);

        int serverTick = MinecraftServer.getServer()
            .getTickCounter();
        int phase = serverTick % DATA_PERIOD;
        if (running) {
            doRandomMaintenanceDamage();
            mProgresstime = (phase + DATA_PERIOD - PUBLISH_PHASE - 1) % DATA_PERIOD;
        }

        if (wirelessOutput != null) {
            computationThisPeriod = 0;
            if (running) {
                // The native output hatch repeats queued packets until its next transfer. Upload each paid tick once.
                WirelessComputationPacket.enableWirelessNetWork(wirelessOutput);
                WirelessComputationPacket
                    .uploadData(wirelessOutput.getOwnerUuid(), operatingPoint.computationPerTick(), serverTick);
            }
        } else {
            publishWiredOutput(tile, phase, running);
        }
    }

    private void publishWiredOutput(IGregTechTileEntity tile, int phase, boolean running) {
        if (running) computationThisPeriod += operatingPoint.computationPerTick();
        if (phase != PUBLISH_PHASE || computationThisPeriod == 0) return;

        // A TecTech packet supplies a per-tick rate for a whole period. Publish only paid computation,
        // even if the last successful tick was before the end of the period.
        long computation = computationThisPeriod / DATA_PERIOD;
        computationThisPeriod = 0;
        dataOutput.providePacket(
            new QuantumDataPacket(computation)
                .unifyTraceWith(new Vec3Impl(tile.getXCoord(), tile.getYCoord(), tile.getZCoord())));
    }

    private void updateOperatingPoint() {
        ItemStack stack = getControllerSlot();
        int circuit = GTUtility.isAnyIntegratedCircuit(stack) ? stack.getItemDamage() : 0;
        int temperature = (int) coil.getHeat();
        if (configuredCircuit == circuit && coilTemperature == temperature) return;
        configuredCircuit = circuit;
        coilTemperature = temperature;
        operatingPoint = circuit >= QuantumResearchOperatingPoint.MIN_CIRCUIT
            && circuit <= QuantumResearchOperatingPoint.MAX_CIRCUIT
                ? QuantumResearchOperatingPoint.fromSettings(temperature, circuit)
                : null;
    }

    private CheckRecipeResult checkAndPayForTick(IGregTechTileEntity tile, IGregTechTileEntity wirelessOutput) {
        if (!tile.isAllowedToWork()) return CheckRecipeResultRegistry.NO_RECIPE;
        if (operatingPoint == null) return INVALID_CIRCUIT;
        if (wirelessOutput != null) {
            UUID outputOwner = wirelessOutput.getOwnerUuid();
            if (outputOwner == null || outputOwner.equals(GTUtility.defaultUuid)) return NO_OUTPUT_OWNER;
        }
        if (coolantInput == null || !coolantInput.isValid()) return NO_COOLANT;
        int liters = operatingPoint.coolantToDrain(coolantCredit);
        FluidStack available = coolantInput.getFluid();
        if (liters > 0
            && (available == null || available.getFluid() != GTPPFluids.Cryotheum || available.amount < liters)) {
            return NO_COOLANT;
        }
        UUID owner = tile.getOwnerUuid();
        BigInteger energy = operatingPoint.energyPerTick();
        if (owner == null || !WirelessNetworkManager.addEUToGlobalEnergyMap(owner, energy.negate())) {
            return NO_WIRELESS_EU;
        }
        if (liters > 0) coolantInput.drain(liters, true);
        coolantCredit = operatingPoint.coolantCreditAfter(coolantCredit, liters);
        markDirty();
        return COMPUTING;
    }

    private void setRunning(boolean running) {
        mEfficiency = running ? 10_000 : 0;
        mMaxProgresstime = running ? DATA_PERIOD : 0;
        if (!running) mProgresstime = 0;
    }

    private boolean addCoolantInput(IGregTechTileEntity tile, int texture) {
        if (coolantInput != null || !matchesHatch(tile.getMetaTileEntity(), MTEHatchInput.class)) return false;
        coolantInput = (MTEHatchInput) tile.getMetaTileEntity();
        coolantInput.updateTexture(texture);
        return true;
    }

    private boolean addDataOutput(IGregTechTileEntity tile, int texture) {
        IMetaTileEntity hatch = tile.getMetaTileEntity();
        boolean wireless = matchesHatch(hatch, MTEHatchWirelessComputationOutput.class);
        if (dataOutput != null || (!wireless && !matchesHatch(hatch, MTEHatchDataOutput.class))) return false;
        dataOutput = (MTEHatchDataOutput) hatch;
        dataOutput.updateTexture(texture);
        if (wireless) dataOutput.providePacket(null);
        return true;
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int color,
        boolean active, boolean redstone) {
        ITexture casing = Textures.BlockIcons.getCasingTextureForId(CASING.getTextureId());
        if (side != facing) return new ITexture[] { casing };
        return new ITexture[] { casing, TextureFactory.of(active ? FRONT_ACTIVE : FRONT) };
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.gtl_quantum_computer.name";
    }

    @Override
    public String getLocalName() {
        return StatCollector.translateToLocal(getLocalNameKey());
    }

    @Override
    public String[] getInfoData() {
        QuantumResearchOperatingPoint point = operatingPoint;
        if (!mMachine || point == null) return super.getInfoData();
        long output = mMaxProgresstime > 0 ? point.computationPerTick() : 0;
        return new String[] {
            // #tr gtnr.machine.gtl_quantum_computer.scan_settings
            // # Coil temperature %s K · Circuit number %s
            // # zh_CN 线圈温度 %s K · 编程电路号 %s
            IGregTechDeviceInformation.encode(
                "gtnr.machine.gtl_quantum_computer.scan_settings",
                formatNumber(coilTemperature),
                configuredCircuit),
            // #tr gtnr.machine.gtl_quantum_computer.scan_computation
            // # Output %s computation/t (%s CW/t configured)
            // # zh_CN 当前产出 %s 算力/t（设定 %s CW/t）
            IGregTechDeviceInformation.encode(
                "gtnr.machine.gtl_quantum_computer.scan_computation",
                formatNumber(output),
                formatNumber(point.cwPerTick())),
            // #tr gtnr.machine.gtl_quantum_computer.scan_energy
            // # Required wireless power %s EU/t
            // # zh_CN 所需无线供电 %s EU/t
            IGregTechDeviceInformation
                .encode("gtnr.machine.gtl_quantum_computer.scan_energy", formatNumber(point.energyPerTick())) };
    }

    @Override
    protected MultiblockTooltipBuilder createTooltip() {
        return new AutoMultiblockTooltipBuilder().addAutoTooltip(this)
            .toolTipFinisher();
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtnr.machine.gtl_quantum_computer.recipe_type
        // # TecTech Computation
        // # zh_CN TecTech 算力供应
        return StatCollector.translateToLocal("gtnr.machine.gtl_quantum_computer.recipe_type");
    }

    @Override
    public String getTooltipPath() {
        return "gtl-quantum-computer";
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        int minTemperature = (int) HeatingCoilLevel.LV.getHeat();
        var lowestSetting = QuantumResearchOperatingPoint
            .fromSettings(minTemperature, QuantumResearchOperatingPoint.MIN_CIRCUIT);
        return Map.ofEntries(
            Map.entry("minTemperature", formatNumber(minTemperature)),
            Map.entry("maxTemperature", formatNumber(QuantumResearchOperatingPoint.MAX_TEMPERATURE)),
            Map.entry("minCircuit", QuantumResearchOperatingPoint.MIN_CIRCUIT),
            Map.entry("maxCircuit", QuantumResearchOperatingPoint.MAX_CIRCUIT),
            Map.entry("computationPerCw", QuantumResearchOperatingPoint.COMPUTATION_PER_CW),
            Map.entry("cwPerLiter", formatNumber(QuantumResearchOperatingPoint.CW_PER_LITER)),
            Map.entry("minCw", formatNumber(QuantumResearchOperatingPoint.MIN_CW)),
            Map.entry("maxCw", formatNumber(QuantumResearchOperatingPoint.MAX_CW)),
            Map.entry("minEnergy", formatNumber(QuantumResearchOperatingPoint.MIN_ENERGY)),
            Map.entry("maxEnergy", String.format(Locale.ROOT, "%,d", QuantumResearchOperatingPoint.MAX_ENERGY)),
            Map.entry(
                "energyCoefficient",
                BigDecimal.valueOf(QuantumResearchOperatingPoint.ENERGY_COEFFICIENT)
                    .round(new MathContext(10))
                    .toString()
                    .replace("E", " × 10^")),
            Map.entry(
                "energyIntercept",
                String.format(Locale.ROOT, "%.9f", QuantumResearchOperatingPoint.ENERGY_INTERCEPT)),
            Map.entry("lowestSettingCw", formatNumber(lowestSetting.cwPerTick())),
            Map.entry("lowestSettingEnergy", formatNumber(lowestSetting.energyPerTick())));
    }

    @Override
    public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        tag.setInteger("coolantCredit", coolantCredit);
    }

    @Override
    public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        coolantCredit = Math
            .max(0, Math.min(QuantumResearchOperatingPoint.CW_PER_LITER - 1, tag.getInteger("coolantCredit")));
        mEfficiency = 0;
        mMaxProgresstime = 0;
        mProgresstime = 0;
    }

    @Override
    public boolean supportsPowerPanel() {
        return false;
    }

    private static final class StructureHolder {

        private static final IStructureDefinition<GtlQuantumComputerController> DEFINITION = createStructure();
    }
}
