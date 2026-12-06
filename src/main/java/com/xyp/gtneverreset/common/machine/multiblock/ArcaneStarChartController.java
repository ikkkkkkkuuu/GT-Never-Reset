package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.gtnhlib.util.numberformatting.NumberFormatUtil.formatNumber;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlocksTiered;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.transpose;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.withDescription;
import static com.xyp.gtneverreset.common.machine.multiblock.ArcaneStarChartMilestones.ENRICHMENT_PERCENT;
import static com.xyp.gtneverreset.common.machine.multiblock.ArcaneStarChartMilestones.FUEL_RECOVERY_PERCENT;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.InputHatch;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.enums.HatchElement.OutputHatch;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTUtility.validMTEList;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.annotation.Nonnull;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.AxisAlignedBB;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;

import org.apache.commons.lang3.tuple.Pair;

import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.client.render.ArcaneStarChartRenderer;
import com.xyp.gtneverreset.common.gui.modularui.multiblock.ArcaneStarChartGui;
import com.xyp.gtneverreset.common.machine.hatch.SuperAdvancedMEInputHatch;
import com.xyp.gtneverreset.common.machine.multiMachineBase.GTNRMultiBlockBase;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadOutputs;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadTask;
import com.xyp.gtneverreset.common.machine.multiblock.ArcaneStarChartMilestones.Ability;
import com.xyp.gtneverreset.common.machine.multiblock.ArcaneStarChartMilestones.Milestone;
import com.xyp.gtneverreset.common.machine.multiblock.ArcaneStarChartMilestones.Upgrade;
import com.xyp.gtneverreset.utils.enums.MachineModuleType;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.MachineSource;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEFluidStack;
import appeng.me.GridAccessException;
import appeng.util.item.AEFluidStack;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.casing.Casings;
import gregtech.api.enums.Materials;
import gregtech.api.enums.Mods;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechDeviceInformation;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gregtech.api.metatileentity.implementations.MTEHatchInputDebug;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.recipe.check.SimpleCheckRecipeResult;
import gregtech.api.render.TextureFactory;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.GTUtility;
import gregtech.api.util.shutdown.ShutDownReason;
import gregtech.common.misc.GTStructureChannels;
import gregtech.common.misc.WirelessNetworkManager;
import gregtech.common.render.IMTERenderer;
import gregtech.common.tileentities.machines.MTEHatchInputME;
import tectech.TecTech;
import tectech.recipe.EyeOfHarmonyRecipe;
import tectech.recipe.TecTechRecipeMaps;
import tectech.util.FluidStackLong;
import tectech.util.ItemStackLong;

@IMetaTileEntity.SkipGenerateDescription
public final class ArcaneStarChartController extends GTNRMultiBlockBase<ArcaneStarChartController>
    implements ISurvivalConstructable, IMTERenderer {

    private static final String PIECE = "main";
    private static final int OFFSET_X = 16, OFFSET_Y = 16, OFFSET_Z = 0;
    private static final int RECIPE_THREADS = Upgrade.THREADS.value(Upgrade.THREADS.maxRank());
    private static final int MAX_CIRCUIT_OVERCLOCK = Upgrade.OVERCLOCK.value(Upgrade.OVERCLOCK.maxRank());
    private static final int BITS_PER_OVERCLOCK = 2;
    private static final int STAR_CENTER_DISTANCE = 16;
    private static final int STAR_RENDER_RADIUS = 13;
    private static final int MAX_STAR_ROCKET_TIER = 9;
    private static final String NBT_HYDROGEN = "arcaneHydrogen";
    private static final String NBT_HELIUM = "arcaneHelium";
    private static final String NBT_RECIPE_CURSOR = "arcaneRecipeCursor";
    private static final String NBT_THREAD_STAR_TIERS = "arcaneThreadStarTiers";
    private static final String NBT_MILESTONES = "arcaneMilestones";
    private static final Casings CASING = Casings.InfiniteSpacetimeEnergyBoundaryCasing;
    private static final IIconContainer FRONT = Textures.BlockIcons
        .custom(Mods.GregTech.resourceDomain, "iconsets/EM_BHG");
    private static final IIconContainer FRONT_ACTIVE = Textures.BlockIcons
        .custom(Mods.GregTech.resourceDomain, "iconsets/EM_BHG_ACTIVE");

    private static IStructureDefinition<ArcaneStarChartController> createStructure() {
        var compressionBlock = Casings.CrudeSpacetimeCompressionFieldGenerator.getBlock();
        var compressionTiers = List
            .of(
                Casings.CrudeSpacetimeCompressionFieldGenerator,
                Casings.PrimitiveSpacetimeCompressionFieldGenerator,
                Casings.StableSpacetimeCompressionFieldGenerator,
                Casings.AdvancedSpacetimeCompressionFieldGenerator,
                Casings.SuperbSpacetimeCompressionFieldGenerator,
                Casings.ExoticSpacetimeCompressionFieldGenerator,
                Casings.PerfectSpacetimeCompressionFieldGenerator,
                Casings.TiplerSpacetimeCompressionFieldGenerator,
                Casings.GallifreyanSpacetimeCompressionFieldGenerator)
            .stream()
            .map(casing -> Pair.of(casing.getBlock(), casing.getBlockMeta()))
            .toList();
        return StructureDefinition.<ArcaneStarChartController>builder()
            .addShape(PIECE, transpose(MultiblockStructureLoader.load("arcanic_astrograph")))
            .addElement('A', Casings.ReinforcedSpatialStructureCasing.asElement())
            .addElement(
                'B',
                buildHatchAdder(ArcaneStarChartController.class).atLeast(InputHatch, OutputBus, OutputHatch, InputBus)
                    .casingIndex(CASING.getTextureId())
                    .hint(1)
                    .buildAndChain(CASING.asElement()))
            .addElement('D', Casings.ReinforcedTemporalStructureCasing.asElement())
            .addElement('E', Casings.GallifreyanTimeDilationFieldGenerator.asElement())
            .addElement(
                'F',
                withDescription(
                    // #tr gtnr.arcane_star_chart.compression_field
                    // # Spacetime Compression Field Generator
                    // # zh_CN 时空压缩场发生器
                    List.of("gtnr.arcane_star_chart.compression_field"),
                    GTStructureChannels.EOH_COMPRESSION
                        .use(
                            ofBlocksTiered(
                                (block, meta) -> block == compressionBlock && meta >= 0
                                    && meta < compressionTiers.size() ? meta : null,
                                compressionTiers,
                                -1,
                                (machine, tier) -> machine.spacetimeCompressionTier = tier,
                                machine -> machine.spacetimeCompressionTier))))
            .addElement('G', Casings.GallifreyanStabilisationFieldGenerator.asElement())
            .build();
    }

    private long hydrogenStored;
    private long heliumStored;
    private int nextRecipeIndex;
    private final byte[] threadStarTiers = new byte[RECIPE_THREADS];
    private final ArcaneStarChartMilestones milestones = new ArcaneStarChartMilestones();
    private int spacetimeCompressionTier = -1;
    private byte clientStarTier;
    @SideOnly(Side.CLIENT)
    private ArcaneStarChartRenderer starRenderer;

    public ArcaneStarChartController(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private ArcaneStarChartController(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new ArcaneStarChartController(mName);
    }

    @Override
    public IStructureDefinition<ArcaneStarChartController> getStructureDefinition() {
        return StructureHolder.DEFINITION;
    }

    @Override
    public void construct(ItemStack stack, boolean hintsOnly) {
        buildPiece(PIECE, stack, hintsOnly, OFFSET_X, OFFSET_Y, OFFSET_Z);
    }

    @Override
    public int survivalConstruct(ItemStack stack, int budget, ISurvivalBuildEnvironment environment) {
        if (mMachine) return -1;
        return survivalBuildPiece(PIECE, stack, OFFSET_X, OFFSET_Y, OFFSET_Z, budget, environment, false, true);
    }

    @Override
    public void onPostTick(IGregTechTileEntity tile, long tick) {
        super.onPostTick(tile, tick);
        if (tile.isServerSide() && mMachine && milestones.recordFormation()) markDirty();
    }

    @Override
    public void stopMachine(@Nonnull ShutDownReason reason) {
        super.stopMachine(reason);
        retainPendingRecipeDimensions();
    }

    private void retainPendingRecipeDimensions() {
        int activeSlots = 0;
        for (RecipeThreadTask task : getRecipeThreadTasks()) {
            int slot = task.getThread();
            if (slot >= 0 && slot < RECIPE_THREADS) activeSlots |= 1 << slot;
        }
        milestones.retainPendingDimensions(activeSlots);
    }

    @Override
    protected void checkMachineStructure(IGregTechTileEntity tile, ItemStack stack, List<StructureError> errors) {
        spacetimeCompressionTier = -1;
        if (!checkPiece(PIECE, OFFSET_X, OFFSET_Y, OFFSET_Z, errors)) spacetimeCompressionTier = -1;
    }

    @Override
    protected void checkMachineHatches(List<StructureError> errors) {
        checkHatchMin(errors, InputHatch, 1);
        checkHatchMin(errors, OutputBus, 1);
        checkHatchMin(errors, OutputHatch, 1);
        checkHatchRange(errors, InputBus, 0, 1);
    }

    @Override
    public RecipeMap<?> getRecipeMap() {
        return TecTechRecipeMaps.eyeOfHarmonyRecipes;
    }

    @Override
    protected RecipeThreadProcessingLogic createRecipeThreadProcessingLogic() {
        return new ChartProcessingLogic();
    }

    @Override
    protected CheckRecipeResult doCheckRecipe() {
        return processingLogic.process();
    }

    @Override
    protected boolean flushRecipeThreadOutputs(RecipeThreadTask task) {
        if (!super.flushRecipeThreadOutputs(task)) return false;
        milestones.recordDelivery(task.getThread());
        return true;
    }

    private List<EyeOfHarmonyRecipe> getSelectedRecipes(List<ItemStack> inputs) {
        var recipes = TecTech.eyeOfHarmonyRecipeStorage;
        if (recipes == null) return List.of();
        var selected = new LinkedHashSet<EyeOfHarmonyRecipe>();
        ItemStack selector = getControllerSlot();
        if (selector != null && selector.stackSize > 0) selected.add(recipes.recipeLookUp(selector));
        for (ItemStack stack : inputs) {
            if (stack.stackSize > 0) selected.add(recipes.recipeLookUp(stack));
        }
        selected.remove(null);
        return List.copyOf(selected);
    }

    private List<RecipeOrder> rankSelectedRecipes(List<EyeOfHarmonyRecipe> recipes, int first) {
        if (recipes.size() < 2) return List.of();
        boolean prioritizeSurveys = milestones.hasAbility(Ability.SURVEY_PRIORITY);
        boolean distribute = milestones.hasAbility(Ability.SURVEY_DISTRIBUTION);
        if (!prioritizeSurveys && !distribute) return List.of();

        List<RecipeOrder> ordered = new ArrayList<>(recipes.size());
        for (int offset = 0; offset < recipes.size(); offset++) {
            int index = (first + offset) % recipes.size();
            String dimension = dimensionKey(recipes.get(index));
            int priority = distribute && milestones.hasPendingDimension(dimension) ? 2 : 0;
            if (prioritizeSurveys && milestones.hasSurveyedDimension(dimension)) priority++;
            ordered.add(new RecipeOrder(index, priority));
        }
        // Stable ordering preserves the round robin within each survey priority.
        ordered.sort(Comparator.comparingInt(RecipeOrder::priority));
        return ordered;
    }

    private static String dimensionKey(EyeOfHarmonyRecipe recipe) {
        return Item.itemRegistry.getNameForObject(
            recipe.getRecipeTriggerItem()
                .getItem());
    }

    private static int getCircuitOverclockLevel(List<ItemStack> inputs) {
        for (ItemStack stack : inputs) {
            if (GTUtility.isAnyIntegratedCircuit(stack)) {
                return Math.max(0, Math.min(MAX_CIRCUIT_OVERCLOCK, stack.getItemDamage()));
            }
        }
        return 0;
    }

    private FuelPlan planFuel(EyeOfHarmonyRecipe recipe, int parallels, boolean recoverHydrogen,
        boolean recoverHelium) {
        long hydrogen = fuelNeeded(recipe.getHydrogenRequirement(), parallels, recoverHydrogen);
        long helium = fuelNeeded(recipe.getHeliumRequirement(), parallels, recoverHelium);
        FuelPlan plan = new FuelPlan(parallels, hydrogen, helium);
        plan.hydrogenReady = hydrogen >= 0 && plan.reserve(Materials.Hydrogen.getGas(1), hydrogen - hydrogenStored);
        if (plan.hydrogenReady) {
            plan.heliumReady = helium >= 0 && plan.reserve(Materials.Helium.getGas(1), helium - heliumStored);
        }
        return plan;
    }

    private static long fuelNeeded(long perParallel, int parallels, boolean recovery) {
        if (perParallel < 0) return -1;
        if (perParallel <= Long.MAX_VALUE / parallels) {
            long total = perParallel * parallels;
            if (!recovery) return total;
            long recovered = total / 100 * FUEL_RECOVERY_PERCENT + total % 100 * FUEL_RECOVERY_PERCENT / 100;
            return total - recovered;
        }
        // A high parallel batch may exceed the controller buffer before applying recovery.
        BigInteger total = BigInteger.valueOf(perParallel)
            .multiply(BigInteger.valueOf(parallels));
        if (recovery) {
            total = total.subtract(
                total.multiply(BigInteger.valueOf(FUEL_RECOVERY_PERCENT))
                    .divide(BigInteger.valueOf(100)));
        }
        return total.bitLength() <= Long.SIZE - 1 ? total.longValue() : -1L;
    }

    private FuelPlan planLargestFuelBatch(EyeOfHarmonyRecipe recipe, int upperLimit) {
        boolean recoverHydrogen = milestones.hasAbility(Ability.HYDROGEN_RECOVERY);
        boolean recoverHelium = milestones.hasAbility(Ability.HELIUM_RECOVERY);
        FuelPlan plan = planFuel(recipe, upperLimit, recoverHydrogen, recoverHelium);
        if (plan.isReady() || upperLimit == 1) return plan;
        FuelPlan best = planFuel(recipe, 1, recoverHydrogen, recoverHelium);
        if (!best.isReady()) return best;
        int low = 1;
        int high = upperLimit - 1;
        while (low < high) {
            int middle = (low + high + 1) / 2;
            plan = planFuel(recipe, middle, recoverHydrogen, recoverHelium);
            if (plan.isReady()) {
                best = plan;
                low = middle;
            } else {
                high = middle - 1;
            }
        }
        return best;
    }

    private static long drainFuel(MTEHatchInput hatch, FluidStack fuel, long limit) {
        if (hatch instanceof SuperAdvancedMEInputHatch advanced) {
            return advanced.drainToControllerBuffer(fuel, limit);
        }
        if (hatch.getClass() == MTEHatchInputME.class) {
            return drainStockingHatch((MTEHatchInputME) hatch, fuel, limit);
        }
        return drainLocalFuel(hatch, fuel, limit, true);
    }

    private static long drainLocalFuel(MTEHatchInput hatch, FluidStack fuel, long limit, boolean doDrain) {
        if (hatch.getClass() == MTEHatchInputDebug.class) {
            // This creative hatch is inexhaustible. Its Forge drain only represents one int-sized request.
            FluidStack probe = hatch.drain(ForgeDirection.UNKNOWN, fuel, 1, doDrain);
            return probe != null && probe.amount == 1 && GTUtility.areFluidsEqual(probe, fuel) ? limit : 0;
        }
        FluidStack drained = hatch
            .drain(ForgeDirection.UNKNOWN, fuel, (int) Math.min(limit, Integer.MAX_VALUE), doDrain);
        return drained == null ? 0 : drained.amount;
    }

    private static boolean isStockingHatch(MTEHatchInput hatch) {
        return hatch instanceof SuperAdvancedMEInputHatch || hatch.getClass() == MTEHatchInputME.class;
    }

    private static long drainStockingHatch(MTEHatchInputME hatch, FluidStack fuel, long limit) {
        if (!(hatch.getBaseMetaTileEntity() instanceof IActionHost host) || !hasConfiguredFuel(hatch, fuel)) return 0;
        try {
            var request = AEFluidStack.create(fuel)
                .setStackSize(limit);
            // The hatch must be active and configured. Recipe startup is powered by the owner's wireless network.
            var extracted = hatch.getProxy()
                .getStorage()
                .getFluidInventory()
                .extractItems(request, Actionable.MODULATE, new MachineSource(host));
            return extracted == null ? 0 : extracted.getStackSize();
        } catch (GridAccessException ignored) {
            return 0;
        }
    }

    private static boolean hasConfiguredFuel(MTEHatchInputME hatch, FluidStack fuel) {
        for (FluidStack configured : hatch.getStoredFluids()) {
            if (GTUtility.areFluidsEqual(configured, fuel)) return true;
        }
        return false;
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int color,
        boolean active, boolean redstone) {
        ITexture casing = Textures.BlockIcons.getCasingTextureForId(CASING.getTextureId());
        if (side != facing) return new ITexture[] { casing };
        return new ITexture[] { casing, TextureFactory.builder()
            .addIcon(active ? FRONT_ACTIVE : FRONT)
            .extFacing()
            .build() };
    }

    @Override
    public AxisAlignedBB getRenderBoundingBox(int x, int y, int z) {
        ForgeDirection back = getExtendedFacing().getRelativeBackInWorld();
        int centerX = x + back.offsetX * STAR_CENTER_DISTANCE;
        int centerY = y + back.offsetY * STAR_CENTER_DISTANCE;
        int centerZ = z + back.offsetZ * STAR_CENTER_DISTANCE;
        return AxisAlignedBB.getBoundingBox(
            Math.min(x, centerX - STAR_RENDER_RADIUS),
            Math.min(y, centerY - STAR_RENDER_RADIUS),
            Math.min(z, centerZ - STAR_RENDER_RADIUS),
            Math.max(x + 1, centerX + STAR_RENDER_RADIUS + 1),
            Math.max(y + 1, centerY + STAR_RENDER_RADIUS + 1),
            Math.max(z + 1, centerZ + STAR_RENDER_RADIUS + 1));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void renderTESR(double x, double y, double z, float partialTicks) {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (clientStarTier == 0 || tile == null || !tile.isActive()) {
            starRenderer = null;
            return;
        }
        if (starRenderer == null) starRenderer = new ArcaneStarChartRenderer();
        ForgeDirection back = getExtendedFacing().getRelativeBackInWorld();
        starRenderer.render(
            tile.getWorld(),
            x + back.offsetX * STAR_CENTER_DISTANCE,
            y + back.offsetY * STAR_CENTER_DISTANCE,
            z + back.offsetZ * STAR_CENTER_DISTANCE,
            partialTicks,
            clientStarTier - 1);
    }

    @Override
    public String[] getInfoData() {
        List<String> lines = new ArrayList<>(List.of(super.getInfoData()));
        // #tr gtnr.arcane_star_chart.fuel_buffer
        // # Internal %s buffer: %s L
        // # zh_CN 内部%s储量：%s L
        lines.add(
            IGregTechDeviceInformation.encode(
                "gtnr.arcane_star_chart.fuel_buffer",
                Materials.Hydrogen.getLocalizedName(),
                formatNumber(hydrogenStored)));
        lines.add(
            IGregTechDeviceInformation.encode(
                "gtnr.arcane_star_chart.fuel_buffer",
                Materials.Helium.getLocalizedName(),
                formatNumber(heliumStored)));
        return lines.toArray(String[]::new);
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.arcane_star_chart.name";
    }

    @Override
    public String getTooltipPath() {
        return "arcane-star-chart";
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        return Map.of(
            "maxOverclocks",
            MAX_CIRCUIT_OVERCLOCK,
            "overclockFactor",
            1 << BITS_PER_OVERCLOCK,
            "maxParallels",
            Upgrade.PARALLEL.value(Upgrade.PARALLEL.maxRank()),
            "formationPoints",
            ArcaneStarChartMilestones.FORMATION_POINTS);
    }

    @Override
    public int getTooltipRecipeThreads() {
        return RECIPE_THREADS;
    }

    @Override
    protected ArcaneStarChartGui getGui() {
        return new ArcaneStarChartGui(this);
    }

    public BigInteger getMilestoneProgress(Milestone milestone) {
        return milestones.progress(milestone, recipesDone);
    }

    public int getMilestonePoints() {
        return milestones.points(recipesDone);
    }

    public boolean hasMilestoneFormationReward() {
        return milestones.hasFormationReward();
    }

    public boolean isMilestoneTreeActivated() {
        return milestones.isTreeActivated();
    }

    public boolean canActivateMilestoneTree() {
        return milestones.canActivateTree();
    }

    public boolean activateMilestoneTree(EntityPlayer player) {
        if (!canEditMilestoneTree(player) || !milestones.activateTree()) return false;
        markDirty();
        return true;
    }

    public int getMilestoneUpgradeRank(Upgrade upgrade) {
        return milestones.rank(upgrade);
    }

    public boolean canPurchaseMilestoneUpgrade(Upgrade upgrade) {
        return canPurchaseMilestoneUpgrade(upgrade, milestones.rank(upgrade) + 1);
    }

    public boolean canPurchaseMilestoneUpgrade(Upgrade upgrade, int rank) {
        return milestones.canPurchase(upgrade, rank, recipesDone);
    }

    public boolean purchaseMilestoneUpgrade(EntityPlayer player, Upgrade upgrade) {
        return purchaseMilestoneUpgrade(player, upgrade, milestones.rank(upgrade) + 1);
    }

    public boolean purchaseMilestoneUpgrade(EntityPlayer player, Upgrade upgrade, int rank) {
        if (!canEditMilestoneTree(player) || !milestones.purchase(upgrade, rank, recipesDone)) return false;
        markDirty();
        return true;
    }

    public boolean hasMilestoneAbility(Ability ability) {
        return milestones.hasAbility(ability);
    }

    public boolean canPurchaseMilestoneAbility(Ability ability) {
        return milestones.canPurchaseAbility(ability, recipesDone);
    }

    public boolean purchaseMilestoneAbility(EntityPlayer player, Ability ability) {
        if (!canEditMilestoneTree(player) || !milestones.purchaseAbility(ability, recipesDone)) return false;
        markDirty();
        return true;
    }

    private boolean canEditMilestoneTree(EntityPlayer player) {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        return tile != null && tile.isServerSide()
            && player != null
            && player.worldObj == tile.getWorld()
            && player.getUniqueID()
                .equals(tile.getOwnerUuid());
    }

    @Override
    public void setItemNBT(NBTTagCompound tag) {
        super.setItemNBT(tag);
        tag.setLong("recipesDone", recipesDone);
        tag.setTag(NBT_MILESTONES, milestones.save(false));
    }

    @Override
    public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        tag.setLong(NBT_HYDROGEN, hydrogenStored);
        tag.setLong(NBT_HELIUM, heliumStored);
        tag.setInteger(NBT_RECIPE_CURSOR, nextRecipeIndex);
        tag.setByteArray(NBT_THREAD_STAR_TIERS, threadStarTiers.clone());
        tag.setTag(NBT_MILESTONES, milestones.save(true));
    }

    @Override
    public void loadNBTData(NBTTagCompound tag) {
        boolean hasMilestones = tag.hasKey(NBT_MILESTONES, 10);
        boolean legacyChart = !hasMilestones && tag.hasKey(NBT_HYDROGEN);
        milestones.load(tag.getCompoundTag(NBT_MILESTONES));
        if (legacyChart) milestones.migrateLegacy();
        if (!hasMilestones && !legacyChart) {
            // The retired Star Core Stripper used the same controller ID but had unrelated recipes.
            tag = (NBTTagCompound) tag.copy();
            tag.setTag("gtnrRecipeThreads", new NBTTagList());
            tag.removeTag("recipesDone");
        }
        super.loadNBTData(tag);
        retainPendingRecipeDimensions();
        hydrogenStored = Math.max(0, tag.getLong(NBT_HYDROGEN));
        heliumStored = Math.max(0, tag.getLong(NBT_HELIUM));
        nextRecipeIndex = Math.max(0, tag.getInteger(NBT_RECIPE_CURSOR));
        byte[] savedStarTiers = tag.getByteArray(NBT_THREAD_STAR_TIERS);
        Arrays.fill(threadStarTiers, (byte) 0);
        System
            .arraycopy(savedStarTiers, 0, threadStarTiers, 0, Math.min(savedStarTiers.length, threadStarTiers.length));
    }

    @Override
    public byte getUpdateData() {
        RecipeThreadTask displayed = mMachine ? getDisplayedRecipeThread() : null;
        if (displayed == null) return 0;
        return (byte) Math.max(1, Math.min(MAX_STAR_ROCKET_TIER + 1, threadStarTiers[displayed.getThread()]));
    }

    @Override
    public void onValueUpdate(byte value) {
        clientStarTier = (byte) Math.max(0, Math.min(MAX_STAR_ROCKET_TIER + 1, value));
    }

    @Override
    public int getMaxRecipeThreads() {
        return getUpgradeValue(Upgrade.THREADS);
    }

    @Override
    protected int getMinimumRecipeCapacity() {
        return 0;
    }

    @Override
    protected int getBaseParallelRecipes() {
        return getUpgradeValue(Upgrade.PARALLEL);
    }

    @Override
    protected double getBaseSpeedMultiplier() {
        return 100.0 / (100 + getUpgradeValue(Upgrade.SPEED));
    }

    @Override
    protected double getBaseEUtMultiplier() {
        return (100 - getUpgradeValue(Upgrade.EFFICIENCY)) / 100.0;
    }

    private int getUpgradeValue(Upgrade upgrade) {
        return upgrade.value(milestones.rank(upgrade));
    }

    @Override
    public int getParameterModuleLimit(MachineModuleType type) {
        return 0;
    }

    @Override
    protected boolean usesRecipeInputTransactions() {
        return false;
    }

    @Override
    protected boolean canUseControllerSlotForRecipe() {
        return false;
    }

    @Override
    public boolean supportsInputSeparation() {
        return false;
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
    public boolean getDefaultHasMaintenanceChecks() {
        return false;
    }

    private final class ChartProcessingLogic extends RecipeThreadProcessingLogic {

        private EyeOfHarmonyRecipe recipe;
        private UUID owner;
        private int recipeIndex;
        private FuelPlan fuelPlan;
        private BigInteger startupCostPerParallel;

        @Override
        @Nonnull
        protected CheckRecipeResult processRecipe() {
            int parallelLimit = getBaseParallelRecipes();
            if (parallelLimit == 0) {
                // #tr GT5U.gui.text.recipe_result.arcane_star_chart_parallel_locked
                // # Unlock parallel capacity in Milestones to begin processing.
                // # zh_CN 在里程碑页面解锁并行容量后即可开始处理。
                return SimpleCheckRecipeResult.ofFailure("arcane_star_chart_parallel_locked");
            }
            List<ItemStack> inputs = getStoredInputs();
            List<EyeOfHarmonyRecipe> recipes = getSelectedRecipes(inputs);
            if (recipes.isEmpty()) return SimpleCheckRecipeResult.ofFailure("no_planet_block");
            int overclock = getCircuitOverclockLevel(inputs);
            if (overclock > getUpgradeValue(Upgrade.OVERCLOCK)) {
                // #tr GT5U.gui.text.recipe_result.arcane_star_chart_overclock_locked
                // # The programmed overclock level is locked. Select a lower circuit or upgrade Overclock.
                // # zh_CN 电路设定的超频档位尚未解锁。请降低电路档位或购买超频升级。
                return SimpleCheckRecipeResult.ofFailure("arcane_star_chart_overclock_locked");
            }
            int overclockShift = BITS_PER_OVERCLOCK * overclock;
            int efficiencyDiscount = getUpgradeValue(Upgrade.EFFICIENCY);
            int speedBonus = getUpgradeValue(Upgrade.SPEED);
            owner = getBaseMetaTileEntity().getOwnerUuid();
            BigInteger balance = null;
            CheckRecipeResult firstFailure = null;
            int first = nextRecipeIndex % recipes.size();
            List<RecipeOrder> ordered = rankSelectedRecipes(recipes, first);
            for (int offset = 0; offset < recipes.size(); offset++) {
                int index = ordered.isEmpty() ? (first + offset) % recipes.size()
                    : ordered.get(offset)
                        .index();
                EyeOfHarmonyRecipe candidate = recipes.get(index);
                int requiredTier = (int) candidate.getSpacetimeCasingTierRequired();
                if (spacetimeCompressionTier < requiredTier) {
                    if (firstFailure == null)
                        firstFailure = CheckRecipeResultRegistry.insufficientMachineTier(requiredTier);
                    continue;
                }
                if (balance == null)
                    balance = owner == null ? BigInteger.ZERO : WirelessNetworkManager.getUserEU(owner);
                BigInteger unitCost = BigInteger.valueOf(candidate.getEUStartCost())
                    .shiftLeft(overclockShift);
                if (efficiencyDiscount > 0) {
                    // Round the discounted per-parallel charge up to a whole EU.
                    unitCost = unitCost.multiply(BigInteger.valueOf(100L - efficiencyDiscount))
                        .add(BigInteger.valueOf(99))
                        .divide(BigInteger.valueOf(100));
                }
                int affordable = balance.divide(unitCost)
                    .min(BigInteger.valueOf(parallelLimit))
                    .intValueExact();
                if (affordable <= 0) {
                    if (firstFailure == null)
                        firstFailure = CheckRecipeResultRegistry.insufficientStartupPower(unitCost);
                    continue;
                }
                FuelPlan plan = planLargestFuelBatch(candidate, affordable);
                if (!plan.isReady()) {
                    if (firstFailure == null) firstFailure = plan.missingFuel();
                    continue;
                }
                recipe = candidate;
                recipeIndex = index;
                fuelPlan = plan;
                calculatedParallels = plan.parallels;
                calculatedEut = 0;
                long circuitTicks = candidate.getRecipeTimeInTicks() >> overclockShift;
                duration = Math.toIntExact(Math.max(1L, circuitTicks * 100 / (100 + speedBonus)));
                startupCostPerParallel = unitCost;
                return CheckRecipeResultRegistry.SUCCESSFUL;
            }
            return firstFailure == null ? CheckRecipeResultRegistry.NO_RECIPE : firstFailure;
        }

        @Override
        public CheckRecipeResult commitInternalInputs(RecipeThreadTask task) {
            int parallels = task.getParallels();
            String dimension = dimensionKey(recipe);
            if (!fuelPlan.withdraw()) {
                return SimpleCheckRecipeResult
                    .ofFailure(hydrogenStored < fuelPlan.hydrogen ? "no_hydrogen" : "no_helium");
            }
            BigInteger cost = startupCostPerParallel.multiply(BigInteger.valueOf(parallels));
            if (!WirelessNetworkManager.addEUToGlobalEnergyMap(owner, cost.negate())) {
                return CheckRecipeResultRegistry.insufficientStartupPower(cost);
            }
            hydrogenStored -= fuelPlan.hydrogen;
            heliumStored -= fuelPlan.helium;
            nextRecipeIndex = recipeIndex + 1;
            threadStarTiers[task.getThread()] = (byte) (Math.min(MAX_STAR_ROCKET_TIER, recipe.getRocketTier()) + 1);
            milestones.recordStart(task.getThread(), cost, dimension);
            return CheckRecipeResultRegistry.SUCCESSFUL;
        }

        @Override
        protected RecipeThreadOutputs createThreadOutputs() {
            List<ItemStackLong> items = recipe.getOutputItems();
            List<FluidStackLong> fluids = recipe.getOutputFluids();
            int itemBonus = milestones.hasAbility(Ability.ITEM_ENRICHMENT) ? ENRICHMENT_PERCENT : 0;
            int fluidBonus = milestones.hasAbility(Ability.FLUID_ENRICHMENT) ? ENRICHMENT_PERCENT : 0;
            return RecipeThreadOutputs.scaled(
                items.stream()
                    .map(item -> item.itemStack)
                    .toArray(ItemStack[]::new),
                items.stream()
                    .mapToLong(ItemStackLong::getStackSize)
                    .toArray(),
                fluids.stream()
                    .map(fluid -> fluid.fluidStack)
                    .toArray(FluidStack[]::new),
                fluids.stream()
                    .mapToLong(FluidStackLong::getFluidAmount)
                    .toArray(),
                calculatedParallels,
                itemBonus,
                fluidBonus);
        }
    }

    private final class FuelPlan {

        private final int parallels;
        private final long hydrogen;
        private final long helium;
        private final List<FuelWithdrawal> withdrawals = new ArrayList<>();
        private boolean hydrogenReady;
        private boolean heliumReady;

        private FuelPlan(int parallels, long hydrogen, long helium) {
            this.parallels = parallels;
            this.hydrogen = hydrogen;
            this.helium = helium;
        }

        private boolean isReady() {
            return hydrogenReady && heliumReady;
        }

        private CheckRecipeResult missingFuel() {
            return SimpleCheckRecipeResult.ofFailure(hydrogenReady ? "no_helium" : "no_hydrogen");
        }

        private boolean reserve(FluidStack fluid, long amount) {
            if (amount <= 0) return true;
            for (MTEHatchInput hatch : validMTEList(mInputHatches)) {
                if (isStockingHatch(hatch)) continue;
                long offered = drainLocalFuel(hatch, fluid, amount, false);
                if (offered <= 0) continue;
                withdrawals.add(new FuelWithdrawal(hatch, fluid, offered));
                amount -= offered;
                if (amount == 0) return true;
            }
            Map<IMEMonitor<IAEFluidStack>, Long> reservedStock = new IdentityHashMap<>();
            for (MTEHatchInput hatch : validMTEList(mInputHatches)) {
                if (!isStockingHatch(hatch)) continue;
                long offered = reserveStock((MTEHatchInputME) hatch, fluid, amount, reservedStock);
                if (offered <= 0) continue;
                withdrawals.add(new FuelWithdrawal(hatch, fluid, offered));
                amount -= offered;
                if (amount == 0) return true;
            }
            return false;
        }

        private long reserveStock(MTEHatchInputME hatch, FluidStack fluid, long needed,
            Map<IMEMonitor<IAEFluidStack>, Long> reservedStock) {
            if (!(hatch.getBaseMetaTileEntity() instanceof IActionHost host) || !hasConfiguredFuel(hatch, fluid))
                return 0;
            try {
                var inventory = hatch.getProxy()
                    .getStorage()
                    .getFluidInventory();
                long committedStock = reservedStock.getOrDefault(inventory, 0L);
                boolean advanced = hatch instanceof SuperAdvancedMEInputHatch;
                var request = AEFluidStack.create(fluid)
                    .setStackSize(advanced ? Long.MAX_VALUE : committedStock + needed);
                var stock = inventory.extractItems(request, Actionable.SIMULATE, new MachineSource(host));
                if (stock == null) return 0;
                long available = Math.max(0, stock.getStackSize() - committedStock);
                if (hatch instanceof SuperAdvancedMEInputHatch advancedHatch) {
                    available = advancedHatch.getControllerBufferOffer(fluid, available);
                }
                long offered = Math.min(needed, available);
                if (offered > 0) reservedStock.put(inventory, committedStock + offered);
                return offered;
            } catch (GridAccessException ignored) {
                return 0;
            }
        }

        private boolean withdraw() {
            if (withdrawals.isEmpty()) return true;
            boolean complete = true;
            for (FuelWithdrawal withdrawal : withdrawals) {
                long received = drainFuel(withdrawal.hatch(), withdrawal.fluid(), withdrawal.amount());
                if (withdrawal.fluid()
                    .getFluid() == Materials.Hydrogen.mGas) hydrogenStored += received;
                else heliumStored += received;
                if (received != withdrawal.amount()) {
                    complete = false;
                    break;
                }
            }
            // Providers can return less than the simulation. Retain every actual withdrawal for the next launch.
            updateSlots();
            markDirty();
            return complete;
        }
    }

    private record RecipeOrder(int index, int priority) {}

    private record FuelWithdrawal(MTEHatchInput hatch, FluidStack fluid, long amount) {}

    private static final class StructureHolder {

        private static final IStructureDefinition<ArcaneStarChartController> DEFINITION = createStructure();
    }
}
