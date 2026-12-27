package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlock;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.transpose;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.InputHatch;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.enums.HatchElement.OutputHatch;
import static gregtech.api.util.GTRecipeBuilder.INGOTS;
import static gregtech.api.util.GTRecipeConstants.CLEANROOM;
import static gregtech.api.util.GTRecipeConstants.COIL_HEAT;
import static gregtech.api.util.GTRecipeConstants.LOW_GRAVITY;
import static gregtech.api.util.GTStructureUtility.activeCoils;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTStructureUtility.ofSheetMetal;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import javax.annotation.Nonnull;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.StatCollector;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.gtnhlib.blockpos.BlockPos;
import com.gtnewhorizon.structurelib.alignment.IAlignmentLimits;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.api.machine.MultiblockTooltipSource;
import com.xyp.gtneverreset.client.render.OrbitalRingRenderer;
import com.xyp.gtneverreset.common.block.blocks.BlockMaterialCasings;
import com.xyp.gtneverreset.common.gui.modularui.multiblock.OrbitalRingGui;
import com.xyp.gtneverreset.common.machine.multiMachineBase.CrossRecipeMultiblockBase;
import com.xyp.gtneverreset.common.machine.multiMachineBase.CrossRecipeProcessingLogic;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadTask;
import com.xyp.gtneverreset.common.machine.multiblock.OrbitalRingMilestones.Upgrade;
import com.xyp.gtneverreset.common.machine.tooltip.AutoMultiblockTooltipBuilder;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.enums.MachineModuleType;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;
import com.xyp.gtnrlib.world.IBlockStateListener;
import com.xyp.gtnrlib.world.WorldListener;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.GTMod;
import gregtech.api.GregTechAPI;
import gregtech.api.casing.Casings;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.HatchElement;
import gregtech.api.enums.HeatingCoilLevel;
import gregtech.api.enums.Materials;
import gregtech.api.enums.Mods;
import gregtech.api.enums.Textures;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEBasicMachine;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.recipe.check.SimpleCheckRecipeResult;
import gregtech.api.render.TextureFactory;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gregtech.api.util.MultiblockTooltipBuilder;
import gregtech.api.util.OverclockCalculator;
import gregtech.common.blocks.BlockCasings5;
import gregtech.common.misc.WirelessNetworkManager;
import gregtech.common.tileentities.machines.multi.MTEElectricBlastFurnace;

@IMetaTileEntity.SkipGenerateDescription
public final class OrbitalRingController extends CrossRecipeMultiblockBase<OrbitalRingController>
    implements ISurvivalConstructable, MultiblockTooltipSource {

    private static final String NBT_MILESTONES = "orbitalMilestones";
    private static final HeatingCoilLevel COIL = HeatingCoilLevel.UV;
    public static final int BASE_HEAT = (int) COIL.getHeat();
    public static final int MAX_HEAT = BASE_HEAT + voltageHeat(VoltageIndex.MAX) + Upgrade.HEAT.maximum();
    private static final String PIECE = "main";
    private static final int HORIZONTAL_OFFSET = 76, VERTICAL_OFFSET = 86, DEPTH_OFFSET = 27;
    private static final int PLASCRETE_META = 2;
    // Digits distinguish rotating armor and cylinders from the same materials on stationary supports.
    private static final String ROTOR_MATERIALS = "KDSAWVOBL";
    private static final Casings CASING = Casings.ChemicallyInertMachineCasing;
    private static final HatchElement[] PORT_TYPES = { InputBus, OutputBus, InputHatch, OutputHatch };
    private static final IIconContainer FRONT = Textures.BlockIcons
        .custom(GTNeverReset.MODID, "iconsets/orbital_ring_front");
    private static final IIconContainer CORE = Textures.BlockIcons
        .custom(Mods.GregTech.resourceDomain, "iconsets/GODFORGE_CONTROLLER_GLOW");

    private static int voltageHeat(int tier) {
        return Math.max(0, tier - MTEElectricBlastFurnace.BASE_TIER_FOR_HEAT_INCREASE)
            * MTEElectricBlastFurnace.HEAT_PER_VOLTAGE_TIER;
    }

    private static long budget(BigInteger amount) {
        return amount.signum() <= 0 ? 0 : amount.bitLength() > 63 ? Long.MAX_VALUE : amount.longValue();
    }

    private static IStructureDefinition<OrbitalRingController> createStructure(List<int[]> watchedOffsets) {
        String[][] shape = MultiblockStructureLoader.load("orbital_ring");
        // Lowercase marks the floating planet and its rings, isolated from GT machine updates.
        for (int y = 0; y < shape.length; y++) {
            for (int z = 0; z < shape[y].length; z++) {
                char[] row = shape[y][z].toCharArray();
                for (int x = 0; x < row.length; x++) {
                    if (row[x] == 'H') {
                        StructureHolder.portCount++;
                    } else if (Character.isLowerCase(row[x])) {
                        watchedOffsets.add(new int[] { x - HORIZONTAL_OFFSET, y - VERTICAL_OFFSET, z - DEPTH_OFFSET });
                        row[x] = Character.toUpperCase(row[x]);
                    } else if (Character.isDigit(row[x])) {
                        row[x] = ROTOR_MATERIALS.charAt(row[x] - '0');
                    }
                }
                shape[y][z] = new String(row);
            }
        }
        return StructureDefinition.<OrbitalRingController>builder()
            .addShape(PIECE, transpose(shape))
            .addElement('K', ofSheetMetal(Materials.NickelZincFerrite))
            .addElement('D', CASING.asElement())
            .addElement(
                'H',
                buildHatchAdder(OrbitalRingController.class).anyOf(PORT_TYPES)
                    // Empty ports build as casings. Installed hatches are checked before automatic placement.
                    .shouldReject(machine -> true)
                    .casingIndex(CASING.getTextureId())
                    .hint(1)
                    .buildAndChain(CASING.asElement()))
            .addElement('S', Casings.GrateMachineCasing.asElement())
            .addElement('A', ofSheetMetal(Materials.Tin))
            .addElement('C', activeCoils(ofBlock(GregTechAPI.sBlockCasings5, BlockCasings5.getMetaFromCoilHeat(COIL))))
            .addElement('W', ofBlock(GregTechAPI.sBlockReinforced, PLASCRETE_META))
            .addElement('V', Casings.FilterMachineCasing.asElement())
            .addElement('O', ofSheetMetal(Materials.AnnealedCopper))
            .addElement('B', Casings.RobustTungstenSteelMachineCasing.asElement())
            .addElement('Z', Casings.ZPMMachineCasing.asElement())
            .addElement(
                'L',
                ofBlock(
                    GTNRItemList.MagnesiumEuropiumLeadCasing.getBlock(),
                    BlockMaterialCasings.MAGNESIUM_EUROPIUM_LEAD_META))
            .build();
    }

    private final OrbitalRingMilestones milestones = new OrbitalRingMilestones();
    private final IBlockStateListener structureChanges = pos -> onMachineBlockUpdate();
    private ExtendedFacing watchedFacing;
    private boolean clientRotating;

    public OrbitalRingController(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private OrbitalRingController(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new OrbitalRingController(mName);
    }

    @Override
    public void onUnload() {
        stopWatching();
        super.onUnload();
    }

    @Override
    public void onRemoval() {
        stopWatching();
        super.onRemoval();
    }

    private void stopWatching() {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (watchedFacing != null && tile != null) {
            WorldListener.INSTANCE.unregisterBlockStateListener(tile.getWorld(), structureChanges);
        }
        watchedFacing = null;
    }

    @Override
    protected IAlignmentLimits getInitialAlignmentLimits() {
        return (direction, rotation, flip) -> direction.offsetY == 0 && rotation.isNotRotated() && flip.isNotFlipped();
    }

    @Override
    public IStructureDefinition<OrbitalRingController> getStructureDefinition() {
        return StructureHolder.DEFINITION;
    }

    @Override
    public void construct(ItemStack stack, boolean hintsOnly) {
        buildPiece(PIECE, stack, hintsOnly, HORIZONTAL_OFFSET, VERTICAL_OFFSET, DEPTH_OFFSET);
        if (!hintsOnly) onMachineBlockUpdate();
    }

    @Override
    public int survivalConstruct(ItemStack stack, int budget, ISurvivalBuildEnvironment environment) {
        if (mMachine) return -1;
        int placed = survivalBuildPiece(
            PIECE,
            stack,
            HORIZONTAL_OFFSET,
            VERTICAL_OFFSET,
            DEPTH_OFFSET,
            budget,
            environment,
            false,
            false);
        if (placed != 0) onMachineBlockUpdate();
        return placed;
    }

    @Override
    protected void checkMachineStructure(IGregTechTileEntity tile, ItemStack stack, List<StructureError> errors) {
        ExtendedFacing facing = getExtendedFacing();
        if (watchedFacing != facing && tile.getWorld() instanceof WorldServer world) {
            List<BlockPos> positions = new ArrayList<>(StructureHolder.WATCHED_OFFSETS.size());
            int[] offset = new int[3];
            for (int[] relative : StructureHolder.WATCHED_OFFSETS) {
                facing.getWorldOffset(relative, offset);
                positions.add(
                    new BlockPos(
                        tile.getXCoord() + offset[0],
                        tile.getYCoord() + offset[1],
                        tile.getZCoord() + offset[2]));
            }
            WorldListener.INSTANCE.registerBlockStateListener(world, structureChanges, positions);
            watchedFacing = facing;
        }
        checkPiece(PIECE, HORIZONTAL_OFFSET, VERTICAL_OFFSET, DEPTH_OFFSET, errors);
    }

    @Override
    protected void checkMachineHatches(List<StructureError> errors) {
        StructureTooltipHooks.onCheckHatches(this, 0, StructureHolder.portCount, PORT_TYPES);
    }

    private UUID account() {
        var tile = getBaseMetaTileEntity();
        return tile != null && tile.isServerSide() ? tile.getOwnerUuid() : null;
    }

    private BigInteger balance() {
        UUID owner = account();
        return owner == null ? BigInteger.ZERO
            : WirelessNetworkManager.getUserEU(owner)
                .max(BigInteger.ZERO);
    }

    /** GTUtility.getTier rounds up. Never grant the next voltage tier before the grid can pay for it. */
    @Override
    public long getMaxInputVoltage() {
        if (isTooltipProbeActive()) return super.getMaxInputVoltage();
        long stored = budget(balance());
        for (int tier = VoltageIndex.MAX; tier >= VoltageIndex.ULV; tier--) {
            if (GTValues.V[tier] <= stored) return GTValues.V[tier];
        }
        return 0;
    }

    @Override
    public long getMaxInputEu() {
        return isTooltipProbeActive() ? super.getMaxInputEu() : budget(balance());
    }

    @Override
    public long getMaxInputAmps() {
        long voltage = getMaxInputVoltage();
        return voltage == 0 ? 0 : getMaxInputEu() / voltage;
    }

    @Override
    protected long remainingPower() {
        long used = usedThreadPower();
        return budget(balance().subtract(used == Long.MAX_VALUE ? activeDemand() : BigInteger.valueOf(used)));
    }

    private BigInteger activeDemand() {
        int threads = getTotalRecipeThreads();
        BigInteger total = BigInteger.ZERO;
        for (var job : getRecipeThreadTasks())
            if (job.canRun(threads)) total = total.add(BigInteger.valueOf(job.getEUt()));
        return total;
    }

    @Override
    public boolean onRunningTick(ItemStack stack) {
        UUID owner = account();
        if (owner == null || lEUt > 0) return false;
        BigInteger charge = lEUt == -Long.MAX_VALUE ? activeDemand() : BigInteger.valueOf(-lEUt);
        if (charge.signum() == 0) return true;
        if (!WirelessNetworkManager.addEUToGlobalEnergyMap(owner, charge.negate())) return false;
        milestones.recordEnergy(charge);
        return true;
    }

    @Override
    protected CheckRecipeResult doCheckRecipe() {
        // #tr GT5U.gui.text.recipe_result.gtnr.orbital.no_power
        // # Insufficient energy in owner's wireless grid
        // # zh_CN 所有者无线电网电量不足
        if (getMaxInputVoltage() == 0 || availableThreadPower() <= 0)
            return SimpleCheckRecipeResult.ofFailure("gtnr.orbital.no_power");
        return super.doCheckRecipe();
    }

    @Override
    public List<RecipeMap<?>> getAvailableRecipeMaps() {
        return List.of(GTNRRecipeMaps.ORBITAL_MOLTEN);
    }

    @Override
    protected RecipeThreadProcessingLogic createRecipeThreadProcessingLogic() {
        return new OrbitalProcessingLogic();
    }

    @Override
    protected void onRecipeThreadFinished(RecipeThreadTask task) {
        milestones.recordCompletion(task.getOutputs());
    }

    public int getWirelessHeatBonus() {
        return voltageHeat(GTUtility.getTier(getMaxInputVoltage()));
    }

    public int getHeatingCapacity() {
        return BASE_HEAT + getWirelessHeatBonus() + milestones.value(Upgrade.HEAT);
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int color,
        boolean active, boolean redstone) {
        ITexture casing = CASING.getCasingTexture();
        if (side != facing) return new ITexture[] { casing };
        return new ITexture[] { casing, TextureFactory.builder()
            .addIcon(FRONT)
            .extFacing()
            .build(),
            TextureFactory.builder()
                .addIcon(CORE)
                .extFacing()
                .glow(GTMod.proxy.mRenderGlowTextures)
                .build() };
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.orbital_ring.name";
    }

    @Override
    public MultiblockTooltipBuilder createTooltip() {
        return new AutoMultiblockTooltipBuilder().addAutoTooltipWithIntro(this)
            .toolTipFinisher();
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtnr.machine.orbital_ring.type
        // # Wireless Blast Furnace for Molten Metals
        // # zh_CN 无线熔融高炉
        return StatCollector.translateToLocal("gtnr.machine.orbital_ring.type");
    }

    @Override
    public String getTooltipPath() {
        return "orbital-ring";
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        return Map.of(
            "heat",
            String.format(Locale.US, "%,d", BASE_HEAT),
            "maxHeat",
            String.format(Locale.US, "%,d", MAX_HEAT),
            "liters",
            INGOTS,
            "maxThreads",
            String.format(Locale.US, "%,d", Upgrade.THREADS.maximum()),
            "maxParallels",
            String.format(Locale.US, "%,d", Upgrade.PARALLELS.maximum()),
            "maxSpeed",
            Upgrade.SPEED.maximum(),
            "minEnergy",
            Upgrade.EFFICIENCY.maximum(),
            "bonus",
            String.format(Locale.US, "%,d", Upgrade.HEAT.maximum()));
    }

    public OrbitalRingMilestones milestones() {
        return milestones;
    }

    public boolean isOwner(EntityPlayer player) {
        var tile = getBaseMetaTileEntity();
        return tile != null && tile.isServerSide()
            && player != null
            && player.worldObj == tile.getWorld()
            && player.getUniqueID()
                .equals(tile.getOwnerUuid());
    }

    public boolean canUpgrade(EntityPlayer player) {
        return mMachine && isOwner(player);
    }

    public boolean purchaseUpgrade(EntityPlayer player, Upgrade upgrade, int rank) {
        if (!canUpgrade(player) || !milestones.purchase(upgrade, rank)) return false;
        markDirty();
        return true;
    }

    @Override
    protected OrbitalRingGui getGui() {
        return new OrbitalRingGui(this);
    }

    @Override
    public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        tag.setTag(NBT_MILESTONES, milestones.save());
    }

    @Override
    public void setItemNBT(NBTTagCompound tag) {
        super.setItemNBT(tag);
        tag.setTag(NBT_MILESTONES, milestones.save());
    }

    @Override
    public void loadNBTData(NBTTagCompound tag) {
        milestones.load(tag.getCompoundTag(NBT_MILESTONES));
        if (tag.hasKey("orbitalMachines") || tag.hasKey("orbitalBench")) {
            // A task from the retired packaging controller has no corresponding melting recipe.
            tag = (NBTTagCompound) tag.copy();
            tag.setTag("gtnrRecipeThreads", new NBTTagList());
        }
        super.loadNBTData(tag);
        machineMode = 0;
    }

    @Override
    public byte getUpdateData() {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        return (byte) (mMachine && tile != null && tile.isAllowedToWork() ? 1 : 0);
    }

    @Override
    public void onValueUpdate(byte value) {
        clientRotating = value == 1;
        if (clientRotating) trackAnimation();
    }

    @SideOnly(Side.CLIENT)
    private void trackAnimation() {
        OrbitalRingRenderer.INSTANCE.track(this);
    }

    @SideOnly(Side.CLIENT)
    public boolean isRotating() {
        return clientRotating;
    }

    @Override
    public boolean getDefaultHasMaintenanceChecks() {
        return false;
    }

    @Override
    public boolean supportsPowerPanel() {
        return false;
    }

    @Override
    protected boolean canUseControllerSlotForRecipe() {
        return false;
    }

    @Override
    protected int getBaseParallelRecipes() {
        return milestones.value(Upgrade.PARALLELS);
    }

    @Override
    public int getMaxRecipeThreads() {
        return milestones.value(Upgrade.THREADS);
    }

    @Override
    protected double getBaseSpeedMultiplier() {
        return milestones.value(Upgrade.SPEED);
    }

    @Override
    protected double getBaseEUtMultiplier() {
        return milestones.value(Upgrade.EFFICIENCY) / 100D;
    }

    @Override
    protected int getVoltageHeatPerTier() {
        return MTEElectricBlastFurnace.HEAT_PER_VOLTAGE_TIER;
    }

    @Override
    protected int getVoltageHeatFromTier() {
        return MTEElectricBlastFurnace.BASE_TIER_FOR_HEAT_INCREASE;
    }

    @Override
    public int getParameterModuleLimit(MachineModuleType type) {
        return 0;
    }

    @Override
    public boolean supportsMachineModeSwitch() {
        return false;
    }

    @Override
    public boolean supportsSingleRecipeLocking() {
        return false;
    }

    private final class OrbitalProcessingLogic extends CrossRecipeProcessingLogic {

        private OrbitalProcessingLogic() {
            super(OrbitalRingController.this);
        }

        @Override
        @Nonnull
        protected CheckRecipeResult validateRecipe(@Nonnull GTRecipe recipe) {
            CheckRecipeResult result = super.validateRecipe(recipe);
            if (!result.wasSuccessful()) return result;
            int heat = recipe.getMetadataOrDefault(COIL_HEAT, recipe.mSpecialValue);
            if (heat > getHeatingCapacity()) return CheckRecipeResultRegistry.insufficientHeat(heat);
            if (recipe.mEUt > getMaxInputVoltage()) return CheckRecipeResultRegistry.insufficientPower(recipe.mEUt);
            if (recipe.mSpecialValue == -200 || recipe.mSpecialValue == -300
                || recipe.getMetadataOrDefault(CLEANROOM, false)) {
                var room = cleanroomReference.getCleanroom();
                if (room == null || !room.isValidCleanroom() || room.getCleanness() <= 0)
                    return SimpleCheckRecipeResult.ofFailure("cleanroom");
            }
            if (GTMod.proxy.mLowGravProcessing
                && (recipe.mSpecialValue == -100 || recipe.mSpecialValue == -300
                    || recipe.getMetadataOrDefault(LOW_GRAVITY, false))
                && !MTEBasicMachine
                    .isValidForLowGravity(recipe, getBaseMetaTileEntity().getWorld().provider.dimensionId)) {
                // #tr GT5U.gui.text.recipe_result.gtnr.orbital.gravity
                // # Requires low gravity
                // # zh_CN 需要低重力环境
                return SimpleCheckRecipeResult.ofFailure("gtnr.orbital.gravity");
            }
            return CheckRecipeResultRegistry.SUCCESSFUL;
        }

        @Override
        @Nonnull
        protected OverclockCalculator createOverclockCalculator(@Nonnull GTRecipe recipe) {
            // Do not turn sub-tick overclocks into parallels beyond the purchased limit.
            return super.createOverclockCalculator(recipe)
                .setDurationUnderOneTickSupplier(() -> Math.max(1D, recipe.mDuration * speedBoost));
        }
    }

    private static final class StructureHolder {

        private static int portCount;
        private static final List<int[]> WATCHED_OFFSETS = new ArrayList<>();
        private static final IStructureDefinition<OrbitalRingController> DEFINITION = createStructure(WATCHED_OFFSETS);
    }
}
