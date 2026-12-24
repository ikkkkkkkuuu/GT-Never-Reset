package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlock;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.transpose;
import static gregtech.api.enums.HatchElement.Energy;
import static gregtech.api.enums.HatchElement.ExoticEnergy;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.InputHatch;
import static gregtech.api.enums.HatchElement.Maintenance;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.enums.HatchElement.OutputHatch;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTUtility.validMTEList;

import java.math.BigInteger;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;

import com.cleanroommc.modularui.utils.item.ItemStackHandler;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.common.block.blocks.BlockLineModule;
import com.xyp.gtneverreset.common.crafting.line.LineHardware;
import com.xyp.gtneverreset.common.crafting.line.LinePlan;
import com.xyp.gtneverreset.common.crafting.line.LineRecipe;
import com.xyp.gtneverreset.common.gui.modularui.multiblock.ProductionLineGui;
import com.xyp.gtneverreset.common.machine.multiMachineBase.GTNRMultiBlockBase;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadTask;
import com.xyp.gtneverreset.common.me.ProductionLinePattern;
import com.xyp.gtneverreset.loader.BlockLoader;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.enums.MachineModuleType;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import gregtech.api.GregTechAPI;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.render.TextureFactory;
import gregtech.api.structure.error.StructureError;
import gregtech.api.structure.error.StructureErrors;
import gregtech.common.misc.WirelessNetworkManager;
import tectech.thing.metaTileEntity.hatch.MTEHatchEnergyMulti;

@IMetaTileEntity.SkipGenerateDescription
public final class ProductionLineController extends GTNRMultiBlockBase<ProductionLineController>
    implements ISurvivalConstructable {

    public static final int SLOTS = 4;
    public static final int CORE = BlockLineModule.MODULE_COUNT;
    public static final int POWER = CORE + 1;
    private static final int CASING = 16;
    private static final String PIECE = "main";
    private static final int X = 6, Y = 6, Z = 0;

    private final LinePlan[] plans = new LinePlan[SLOTS];
    private final NBTTagList[] unresolved = new NBTTagList[SLOTS];
    private int locks;
    private int cursor;
    private int revision;
    private final Sockets sockets = new Sockets();
    private LineHardware hardware = LineHardware.OFFLINE;
    private IStructureDefinition<ProductionLineController> structure;
    private boolean processingInputs;
    private WirelessDebit pendingDebit;
    private ItemStack patternToWrite;

    public ProductionLineController(int id, String name, String regionalName) {
        super(id, name, regionalName);
        Arrays.fill(plans, LinePlan.EMPTY);
    }

    public ProductionLineController(String name) {
        super(name);
        Arrays.fill(plans, LinePlan.EMPTY);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new ProductionLineController(mName);
    }

    @Override
    public void onRemoval() {
        var tile = getBaseMetaTileEntity();
        if (tile != null && tile.isServerSide()) {
            var world = tile.getWorld();
            for (int slot = 0; slot < sockets.getSlots(); slot++) {
                ItemStack stack = sockets.getStackInSlot(slot);
                if (stack == null) continue;
                sockets.setStackInSlot(slot, null);
                world.spawnEntityInWorld(
                    new EntityItem(
                        world,
                        tile.getXCoord() + 0.5,
                        tile.getYCoord() + 0.5,
                        tile.getZCoord() + 0.5,
                        stack));
            }
        }
        super.onRemoval();
    }

    @Override
    public IStructureDefinition<ProductionLineController> getStructureDefinition() {
        if (structure == null) {
            var builder = StructureDefinition.<ProductionLineController>builder()
                .addShape(PIECE, transpose(MultiblockStructureLoader.load("production_line")))
                .addElement(
                    'X',
                    buildHatchAdder(ProductionLineController.class)
                        .atLeast(InputBus, InputHatch, OutputBus, OutputHatch, Energy.or(ExoticEnergy), Maintenance)
                        .casingIndex(CASING)
                        .hint(1)
                        .buildAndChain(ofBlock(GregTechAPI.sBlockCasings2, 0)))
                .addElement('A', ofBlock(GregTechAPI.sBlockCasings2, 0))
                .addElement('B', ofBlock(GregTechAPI.sBlockCasings2, 3))
                .addElement('D', ofBlock(GregTechAPI.sBlockCasings2, 13))
                .addElement(
                    'T',
                    ofBlock(
                        GTNRItemList.TitaniumLithiumPraseodymiumCasing.getBlock(),
                        GTNRItemList.TitaniumLithiumPraseodymiumCasing.get(1)
                            .getItemDamage()))
                .addElement(
                    'N',
                    ofBlock(
                        GTNRItemList.NitrobenzeneNitrogenCasing.getBlock(),
                        GTNRItemList.NitrobenzeneNitrogenCasing.get(1)
                            .getItemDamage()))
                .addElement('G', ofBlock(net.minecraft.init.Blocks.glowstone, 0))
                .addElement('I', ofBlock(net.minecraft.init.Blocks.glass, 0));
            structure = builder.build();
        }
        return structure;
    }

    @Override
    public void construct(ItemStack stack, boolean hintsOnly) {
        buildPiece(PIECE, stack, hintsOnly, X, Y, Z);
    }

    @Override
    public int survivalConstruct(ItemStack stack, int budget, ISurvivalBuildEnvironment env) {
        return mMachine ? -1 : survivalBuildPiece(PIECE, stack, X, Y, Z, budget, env, false, true);
    }

    @Override
    protected void checkMachineStructure(IGregTechTileEntity tile, ItemStack stack, List<StructureError> errors) {
        checkPiece(PIECE, X, Y, Z, errors);
    }

    @Override
    protected void checkMachineHatches(List<StructureError> errors) {
        checkHatchMin(errors, InputBus.or(InputHatch), 1);
        checkHatchMin(errors, OutputBus.or(OutputHatch), 1);
        if (!hardware.wireless()) checkHatchMin(errors, Energy.or(ExoticEnergy), 1);
        checkHatchRange(errors, Maintenance, 1, 1);
        if (hardware.level(LineHardware.POWER) == 0) {
            for (MTEHatch hatch : validMTEList(getExoticAndNormalEnergyHatchList())) {
                if (hardware.core() < 2 && hatch instanceof MTEHatchEnergyMulti) {
                    // #tr gtnr.structure.line.multi_amp
                    // # Multi-amp energy hatches require Core II or III.
                    // # zh_CN 高电流能源仓需要核心 II 或 III。
                    errors.add(StructureErrors.of("gtnr.structure.line.multi_amp"));
                    break;
                }
                if (hatch.getConnectionType() != MTEHatch.ConnectionType.LASER) continue;
                // #tr gtnr.structure.line.laser_power
                // # Laser energy hatches require Core III and Power Module I or II.
                // # zh_CN 激光能源仓需要核心 III 和供电模块 I 或 II。
                errors.add(StructureErrors.of("gtnr.structure.line.laser_power"));
                break;
            }
        }
    }

    public ItemStackHandler sockets() {
        return sockets;
    }

    public boolean canChangeModules() {
        return getRecipeThreadTasks().isEmpty();
    }

    @Override
    protected RecipeThreadProcessingLogic createRecipeThreadProcessingLogic() {
        return new ProductionLineProcessingLogic(this);
    }

    @Override
    protected boolean usesInstantThreadFill() {
        // The line scheduler shares power between supplied plans and respects their individual thread limits.
        return true;
    }

    public LineRecipe detect() {
        return mMachine ? LineRecipe.detect(
            getStoredInputs(),
            getStoredFluids(),
            hardware.core(),
            mInputBusses,
            getBaseMetaTileEntity().getWorld()) : null;
    }

    public LineHardware hardware() {
        return mMachine ? hardware : LineHardware.OFFLINE;
    }

    public int revision() {
        return revision;
    }

    public LinePlan plan(int slot) {
        return plans[slot];
    }

    public boolean locked(int slot) {
        return (locks & (1 << slot)) != 0;
    }

    public boolean replace(int slot, LinePlan plan) {
        if (locked(slot) || plan == null) return false;
        if (plan != LinePlan.EMPTY && (plan.steps.size() > hardware().stepLimit() || plan.runs > hardware().runLimit())
            && (plans[slot] == null || plan.runs >= plans[slot].runs)) return false;
        plans[slot] = plan;
        unresolved[slot] = null;
        revision++;
        markDirty();
        return true;
    }

    public boolean toggleLock(int slot) {
        if (!locked(slot)) {
            LinePlan plan = plans[slot];
            if (!hardware().accepts(plan)) return false;
            LinePlan verified = LinePlan.load(plan.save());
            if (verified == null || hardware().rate(verified, verified.peak) == null) return false;
            plans[slot] = verified;
        }
        locks ^= 1 << slot;
        revision++;
        markDirty();
        return true;
    }

    int nextSlot() {
        return cursor;
    }

    public boolean writePattern(EntityPlayer player, int slot, String items, String fluids) {
        var tile = getBaseMetaTileEntity();
        if (tile == null || !tile.isServerSide()
            || !tile.isUseableByPlayer(player)
            || slot < 0
            || slot >= SLOTS
            || !locked(slot)
            || !hardware().accepts(plans[slot])
            || processingInputs
            || !getRecipeThreadTasks().isEmpty()) return false;
        LinePlan plan = plans[slot];
        if (plan.steps.stream()
            .anyMatch(
                step -> !step.recipe()
                    .current()))
            return false;
        patternToWrite = ProductionLinePattern.encode(plan, items, fluids, player.getDisplayName());
        if (patternToWrite == null) return false;
        try {
            // Run the same preflight, ME extraction and output buffering as a processing batch.
            return checkRecipe();
        } finally {
            patternToWrite = null;
        }
    }

    @Override
    protected CheckRecipeResult doCheckRecipe() {
        if (patternToWrite == null) return super.doCheckRecipe();
        return processingLogic.setInputItems(getStoredInputs())
            .setInputFluids(new FluidStack[0])
            .process();
    }

    ItemStack patternToWrite() {
        return patternToWrite;
    }

    @Override
    public void startRecipeProcessing() {
        super.startRecipeProcessing();
        processingInputs = true;
    }

    @Override
    protected CheckRecipeResult commitThreadInputs(RecipeThreadProcessingLogic logic, RecipeThreadTask task) {
        int slot = task.getStation();
        if (slot < 0) return super.commitThreadInputs(logic, task);
        WirelessDebit debit = null;
        if (task.getEUt() == 0) {
            if (!hardware.wireless()) return CheckRecipeResultRegistry.NO_RECIPE;
            UUID owner = getBaseMetaTileEntity().getOwnerUuid();
            BigInteger cost = hardware.wirelessCost(plans[slot]);
            if (owner == null || !WirelessNetworkManager.addEUToGlobalEnergyMap(owner, cost.negate()))
                return CheckRecipeResultRegistry.insufficientStartupPower(cost);
            debit = new WirelessDebit(owner, cost, task);
        }
        boolean committed = false;
        try {
            CheckRecipeResult result = super.commitThreadInputs(logic, task);
            committed = result.wasSuccessful();
            if (committed) {
                if (debit != null && processingInputs) pendingDebit = debit;
                else cursor = (slot + 1) % SLOTS;
            }
            return result;
        } finally {
            if (!committed && debit != null) debit.refund();
        }
    }

    @Override
    public void endRecipeProcessing() {
        try {
            super.endRecipeProcessing();
        } finally {
            processingInputs = false;
            // A stocking hatch can reject extraction or stop the machine during its final commit.
            WirelessDebit debit = pendingDebit;
            pendingDebit = null;
            if (debit != null) {
                if (getRecipeThreadTasks().contains(debit.task)) cursor = (debit.task.getStation() + 1) % SLOTS;
                else debit.refund();
            }
        }
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int color,
        boolean active, boolean redstone) {
        ITexture casing = Textures.BlockIcons.getCasingTextureForId(CASING);
        if (side != facing) return new ITexture[] { casing };
        return new ITexture[] { casing, TextureFactory.builder()
            .addIcon(
                active ? Textures.BlockIcons.OVERLAY_FRONT_ASSEMBLY_LINE_ACTIVE
                    : Textures.BlockIcons.OVERLAY_FRONT_ASSEMBLY_LINE)
            .extFacing()
            .build() };
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.production_line.name";
    }

    @Override
    public String getTooltipPath() {
        return "production-line";
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtnr.line.recipe_type
        // # Production line encapsulation
        // # zh_CN 产线封装
        return StatCollector.translateToLocal("gtnr.line.recipe_type");
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        var values = new java.util.LinkedHashMap<String, Object>();
        for (int i = 1; i <= BlockLineModule.CORE_COUNT; i++) {
            var tier = new LineHardware(i, 0);
            values.put("steps" + i, tier.stepLimit());
            values.put("runs" + i, tier.runLimit());
            values.put("threads" + i, tier.threads());
            values.put("totalThreads" + i, SLOTS * tier.threads());
        }
        for (int i = 1; i <= 2; i++) {
            var expanded = LineHardware.withCapacity(i);
            values.put("capacitySteps" + i, expanded.stepLimit());
            values.put("capacityRuns" + i, expanded.runLimit());
        }
        values.put("plans", SLOTS);
        return values;
    }

    @Override
    protected ProductionLineGui getGui() {
        return new ProductionLineGui(this);
    }

    @Override
    public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        tag.setTag("lineModules", sockets.serializeNBT());
        tag.setInteger("lineLocks", locks);
        for (int i = 0; i < SLOTS; i++)
            tag.setTag("linePlan" + i, unresolved[i] != null ? unresolved[i] : plans[i].save());
    }

    @Override
    public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        var inventory = tag.getCompoundTag("lineModules");
        inventory.setInteger("Size", sockets.getSlots());
        sockets.deserializeNBT(inventory);
        locks = tag.getInteger("lineLocks") & ((1 << SLOTS) - 1);
        for (int i = 0; i < SLOTS; i++) {
            NBTTagList list = tag.getTagList("linePlan" + i, 10);
            plans[i] = LinePlan.load(list);
            unresolved[i] = plans[i] == null ? list : null;
            if (plans[i] == null || !plans[i].executable()) locks &= ~(1 << i);
        }
        revision++;
    }

    @Override
    protected int getMinimumRecipeCapacity() {
        return 0;
    }

    @Override
    public int getMaxRecipeThreads() {
        return SLOTS * capabilities().threads();
    }

    @Override
    public long getMachineVoltageLimit() {
        return capabilities().voltage();
    }

    @Override
    protected boolean hasPerfectOverclock() {
        return capabilities().core() == 3;
    }

    private LineHardware capabilities() {
        return isTooltipProbeActive() ? new LineHardware(Math.min(3, Math.max(1, mCasingTier + 1)), 0) : hardware;
    }

    @Override
    public int getParameterModuleLimit(MachineModuleType type) {
        return 0;
    }

    @Override
    public boolean supportsSingleRecipeLocking() {
        return false;
    }

    @Override
    public boolean supportsBatchMode() {
        return false;
    }

    @Override
    public boolean getDefaultBatchMode() {
        return false;
    }

    @Override
    public boolean getDefaultInputSeparationMode() {
        return false;
    }

    @Override
    protected boolean canUseControllerSlotForRecipe() {
        return false;
    }

    private record WirelessDebit(UUID owner, BigInteger cost, RecipeThreadTask task) {

        private void refund() {
            WirelessNetworkManager.addEUToGlobalEnergyMap(owner, cost);
        }
    }

    private final class Sockets extends ItemStackHandler {

        private Sockets() {
            super(POWER + 1);
        }

        @Override
        public int getSlotLimit(int index) {
            return 1;
        }

        @Override
        public boolean isItemValid(int index, ItemStack stack) {
            if (stack == null || stack.getItem() != Item.getItemFromBlock(BlockLoader.lineModule)) return false;
            int meta = stack.getItemDamage();
            if (index == CORE) return meta >= 0 && meta < BlockLineModule.CORE_COUNT;
            int module = index == POWER ? LineHardware.POWER : index;
            return meta == BlockLineModule.moduleMeta(module, 1) || meta == BlockLineModule.moduleMeta(module, 2);
        }

        @Override
        protected void onContentsChanged(int slot) {
            int previousPower = hardware.level(LineHardware.POWER);
            onLoad();
            if (getBaseMetaTileEntity() != null && getBaseMetaTileEntity().isServerSide()) {
                if (slot == CORE || previousPower != hardware.level(LineHardware.POWER)) {
                    onStructureChange();
                    setStructureUpdateTime(1);
                }
                revision++;
                markDirty();
            }
        }

        @Override
        protected void onLoad() {
            int core = 0, modules = 0;
            for (int i = 0; i < getSlots(); i++) {
                ItemStack item = getStackInSlot(i);
                if (!isItemValid(i, item) || item.stackSize != 1) continue;
                int meta = item.getItemDamage();
                if (i == CORE) core = meta + 1;
                else modules |= BlockLineModule.moduleLevel(meta) << (2 * BlockLineModule.moduleIndex(meta));
            }
            hardware = new LineHardware(core, modules);
        }
    }
}
