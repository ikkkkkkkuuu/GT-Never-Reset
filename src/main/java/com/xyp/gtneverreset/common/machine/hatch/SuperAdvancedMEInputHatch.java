package com.xyp.gtneverreset.common.machine.hatch;

import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTankInfo;

import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.utils.item.ItemStackHandler;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.xyp.gtneverreset.common.gui.modularui.hatch.SuperAdvancedMEInputHatchGui;
import com.xyp.gtneverreset.common.me.MERecipeFluidStack;
import com.xyp.gtneverreset.common.me.stockio.StockingRefresh;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.energy.IEnergyGrid;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.MachineSource;
import appeng.api.networking.storage.IStackWatcher;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEFluidStack;
import appeng.me.GridAccessException;
import appeng.util.Platform;
import appeng.util.item.AEFluidStack;
import gregtech.api.enums.GTValues;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.recipe.check.SimpleCheckRecipeResult;
import gregtech.api.util.GTDataUtils;
import gregtech.api.util.GTUtility;
import gregtech.api.util.shutdown.ShutDownReasonRegistry;
import gregtech.common.config.MachineStats;
import gregtech.common.tileentities.machines.MTEHatchInputME;
import gregtech.common.tileentities.machines.RecipeCheckReason;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

/**
 * Expanded native stocking hatch with per-fluid reserves and fixed availability limits.
 * Recipe checks share simulated stacks with the controller and commit their consumed difference.
 * All fluid stays in ME until a recipe commits; GUI marks never contain real fluid.
 */
@IMetaTileEntity.SkipGenerateDescription
public class SuperAdvancedMEInputHatch extends MTEHatchInputME {

    public static final int SLOT_COUNT = 900;
    public static final int MAX_FILTER_LENGTH = 512;
    private static final String DATA_IDENTIFIER = "superAdvancedStockingHatch";
    private static final String CATALYSTS_TAG = "inputCatalysts";
    protected final Slot[] slots;
    private final BitSet configuredSlots = new BitSet();
    private final FluidPolicy[] policies;
    private final long[] recipeAvailableAmounts;
    private boolean autoPull;
    private int refreshTime = 100;
    private String fluidFilter = "";
    private Pattern fluidPattern;
    private boolean validFluidFilter = true;
    private final Map<String, Boolean> fluidMatches = new HashMap<>();
    private IStackWatcher watcher;
    private MEInputCatalystInventory catalystInventory;

    public SuperAdvancedMEInputHatch(int id, String name, String regionalName) {
        this(id, name, regionalName, SLOT_COUNT);
    }

    protected SuperAdvancedMEInputHatch(int id, String name, String regionalName, int slotCount) {
        super(id, true, name, regionalName);
        slots = new Slot[slotCount];
        policies = new FluidPolicy[slotCount];
        recipeAvailableAmounts = new long[slotCount];
    }

    public SuperAdvancedMEInputHatch(String name, int tier, String[] description, ITexture[][][] textures) {
        this(name, tier, description, textures, SLOT_COUNT);
    }

    protected SuperAdvancedMEInputHatch(String name, int tier, String[] description, ITexture[][][] textures,
        int slotCount) {
        super(name, true, tier, description, textures);
        slots = new Slot[slotCount];
        policies = new FluidPolicy[slotCount];
        recipeAvailableAmounts = new long[slotCount];
    }

    @Override
    public MetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new SuperAdvancedMEInputHatch(mName, mTier, mDescriptionArray, mTextures);
    }

    @Override
    public void onBlockDestroyed() {
        super.onBlockDestroyed();
        if (catalystInventory != null) catalystInventory.drop(getBaseMetaTileEntity());
    }

    public ItemStackHandler getCatalystInventory() {
        if (catalystInventory == null) catalystInventory = new MEInputCatalystInventory(this::policyChanged);
        return catalystInventory;
    }

    public void appendRecipeCatalysts(List<ItemStack> inputs) {
        if (!processingRecipe || catalystInventory == null) return;
        for (int slot = 0; slot < MEInputCatalystInventory.SLOT_COUNT; slot++) {
            ItemStack stack = catalystInventory.recipeStack(slot);
            if (stack != null) inputs.add(stack);
        }
    }

    public Slot[] getStorageSlots() {
        return slots;
    }

    public final int getStorageSlotCount() {
        return slots.length;
    }

    public void setSlotPreview(int index, Slot slot) {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (tile == null || !tile.isClientSide() || index < 0 || index >= slots.length) return;
        slots[index] = slot;
        configuredSlots.set(index, slot != null);
    }

    public long getRecipeAvailableAmount(int index) {
        return recipeAvailableAmounts[index];
    }

    public FluidPolicy getPolicy(int index) {
        if (index < 0 || index >= slots.length) throw new IndexOutOfBoundsException();
        if (policies[index] == null) policies[index] = new FluidPolicy();
        return policies[index];
    }

    public String getFluidFilter() {
        return fluidFilter;
    }

    public boolean isFluidFilterValid() {
        return validFluidFilter;
    }

    public void setFluidFilter(String expression) {
        if (getBaseMetaTileEntity() == null || !getBaseMetaTileEntity().isServerSide() || processingRecipe) return;
        String value = expression == null ? "" : expression.trim();
        if (value.equals(fluidFilter)) return;
        compileFluidFilter(value);
        if (autoPull) {
            // Stale marks must not remain usable while the network is offline or work is disabled.
            if (isAllowedToWork()) refreshFluidList();
            else clearSlotConfigs();
        }
        policyChanged();
    }

    private void compileFluidFilter(String expression) {
        fluidFilter = expression;
        fluidMatches.clear();
        fluidPattern = null;
        validFluidFilter = expression.length() <= MAX_FILTER_LENGTH;
        if (!validFluidFilter || expression.isEmpty()) return;
        try {
            fluidPattern = Pattern.compile(expression);
        } catch (PatternSyntaxException ignored) {
            validFluidFilter = false;
        }
    }

    public boolean matchesFluidFilter(FluidStack stack) {
        if (!validFluidFilter || stack == null || stack.getFluid() == null) return false;
        if (fluidPattern == null) return true;
        String name = stack.getFluid()
            .getName();
        return fluidMatches.computeIfAbsent(
            name,
            key -> fluidPattern.matcher(key)
                .find());
    }

    public void policyChanged() {
        if (getBaseMetaTileEntity() != null && getBaseMetaTileEntity().isServerSide()) {
            getBaseMetaTileEntity().markDirty();
            scheduleRecipeCheck(RecipeCheckReason.THROTTLED);
        }
    }

    @Override
    public void onPostTick(IGregTechTileEntity tile, long timer) {
        // Native automatic selection has a fixed 16-slot loop. Its flag stays disabled.
        super.onPostTick(tile, timer);
        if (tile.isServerSide() && !processingRecipe && shouldRefreshStorage(tile, timer)) {
            if (autoPull) {
                refreshFluidList();
                if (!isAllowedToWork()) clearExtractedStacks();
            } else {
                updateAllInformationSlots();
            }
        }
    }

    protected boolean shouldRefreshStorage(IGregTechTileEntity tile, long timer) {
        return StockingRefresh.isDue(timer, refreshTime, tile.getXCoord(), tile.getYCoord(), tile.getZCoord());
    }

    private void refreshFluidList() {
        if (!isAllowedToWork()) return;
        try {
            Slot[] refreshed = slots;
            FluidPolicy[] refreshedPolicies = policies;
            Map<GTUtility.FluidId, Integer> previousSlots = null;
            int index = 0;
            boolean newFluids = false;
            for (IAEFluidStack stack : getProxy().getStorage()
                .getFluidInventory()
                .getStorageList()) {
                if (stack.getStackSize() < minAutoPullAmount) continue;
                FluidStack config = stack.getFluidStack();
                config.amount = 1;
                if (!matchesFluidFilter(config)) continue;
                Slot slot = slots[index];
                FluidPolicy policy = policies[index];
                if (slot == null || !GTUtility.areFluidsEqual(config, slot.config)) {
                    // Preserve the old ordering only when a mark moves, so its policy follows the resource.
                    if (previousSlots == null) {
                        refreshed = slots.clone();
                        refreshedPolicies = policies.clone();
                        previousSlots = new HashMap<>();
                        for (int old = configuredSlots.nextSetBit(0); old
                            >= 0; old = configuredSlots.nextSetBit(old + 1)) {
                            previousSlots.putIfAbsent(GTUtility.FluidId.create(slots[old].config), old);
                        }
                    }
                    Integer old = previousSlots.get(GTUtility.FluidId.create(config));
                    slot = old == null ? new Slot(config) : slots[old];
                    policy = old == null ? null : policies[old];
                }
                if (policy == null) policy = new FluidPolicy();
                long offered = policy.offeredLong(stack.getStackSize());
                int amount = (int) Math.min(Integer.MAX_VALUE, offered);
                if (amount > slot.extractedAmount) newFluids = true;
                slot.extracted = amount == 0 ? null : GTUtility.copyAmount(amount, slot.config);
                slot.extractedAmount = amount;
                refreshed[index] = slot;
                refreshedPolicies[index] = policy;
                recipeAvailableAmounts[index] = offered;
                if (++index == slots.length) break;
            }
            boolean changed = refreshed != slots || configuredSlots.cardinality() != index;
            if (refreshed != slots) {
                System.arraycopy(refreshed, 0, slots, 0, index);
                System.arraycopy(refreshedPolicies, 0, policies, 0, index);
            }
            Arrays.fill(slots, index, slots.length, null);
            Arrays.fill(policies, index, policies.length, null);
            Arrays.fill(recipeAvailableAmounts, index, recipeAvailableAmounts.length, 0);
            if (changed) {
                configuredSlots.clear();
                configuredSlots.set(0, index);
                configureWatchers();
                policyChanged();
            }
            if (newFluids) scheduleRecipeCheck(RecipeCheckReason.IMMEDIATE);
        } catch (GridAccessException ignored) {
            clearExtractedStacks();
        }
    }

    @Override
    public boolean isAutoPullFluidList() {
        return autoPull;
    }

    @Override
    public void setAutoPullFluidList(boolean enabled) {
        if (processingRecipe || autoPull == enabled) return;
        if (getBaseMetaTileEntity() == null || !getBaseMetaTileEntity().isServerSide()) return;
        autoPull = enabled;
        clearSlotConfigs();
        if (enabled) refreshFluidList();
    }

    @Override
    public void onDisableWorking() {
        super.onDisableWorking();
        if (autoPull) clearSlotConfigs();
    }

    @Override
    public int getAutoPullRefreshTime() {
        return refreshTime;
    }

    @Override
    public void setAutoPullRefreshTime(int ticks) {
        refreshTime = Math.max(1, ticks);
        policyChanged();
    }

    @Override
    public void setMinAutoPullAmount(int amount) {
        minAutoPullAmount = Math.max(1, amount);
        policyChanged();
    }

    @Override
    public void setSlotConfig(int index, FluidStack config) {
        if (index < 0 || index >= slots.length || processingRecipe) return;
        if (!replaceSlotConfig(index, config)) return;
        configureWatchers();
        policyChanged();
    }

    private boolean replaceSlotConfig(int index, FluidStack config) {
        if (config != null) {
            for (int i = configuredSlots.nextSetBit(0); i >= 0; i = configuredSlots.nextSetBit(i + 1)) {
                if (i != index && GTUtility.areFluidsEqual(slots[i].config, config)) return false;
            }
        }
        if (slots[index] != null && GTUtility.areFluidsEqual(slots[index].config, config)) return false;
        slots[index] = config == null ? null : new Slot(GTUtility.copyAmount(1, config));
        configuredSlots.set(index, config != null);
        policies[index] = null;
        recipeAvailableAmounts[index] = 0;
        return true;
    }

    @Override
    protected void clearSlotConfigs() {
        if (processingRecipe) return;
        resetSlotConfiguration();
        configureWatchers();
        policyChanged();
    }

    private void resetSlotConfiguration() {
        configuredSlots.clear();
        Arrays.fill(slots, null);
        Arrays.fill(policies, null);
        Arrays.fill(recipeAvailableAmounts, 0);
    }

    private BaseActionSource actionSource() {
        if (requestSource == null) requestSource = new MachineSource((IActionHost) getBaseMetaTileEntity());
        return requestSource;
    }

    private long offered(IMEMonitor<IAEFluidStack> inventory, int index) {
        FluidPolicy policy = getPolicy(index);
        IAEFluidStack request = AEFluidStack.create(slots[index].config);
        request.setStackSize(policy.availabilityProbeLimit());
        IAEFluidStack result = inventory.extractItems(request, Actionable.SIMULATE, actionSource());
        return result == null ? 0 : policy.offeredLong(result.getStackSize());
    }

    @Override
    public void updateInformationSlot(int index) throws GridAccessException {
        if (index < 0 || index >= slots.length || !configuredSlots.get(index)) return;
        if (!isAllowedToWork()) {
            slots[index].resetExtracted();
            recipeAvailableAmounts[index] = 0;
            return;
        }
        refreshInformationSlot(
            index,
            getProxy().getStorage()
                .getFluidInventory());
    }

    private void refreshInformationSlot(int index, IMEMonitor<IAEFluidStack> inventory) throws GridAccessException {
        Slot slot = slots[index];
        if (autoPull && !matchesFluidFilter(slot.config)) {
            slot.resetExtracted();
            recipeAvailableAmounts[index] = 0;
            return;
        }
        long offered = offered(inventory, index);
        int amount = (int) Math.min(Integer.MAX_VALUE, offered);
        if (processingRecipe && offered > Integer.MAX_VALUE) {
            IGrid network = getProxy().getGrid();
            slot.extracted = new MERecipeFluidStack(
                slot.config,
                offered,
                stack -> getLiveFluidOffer(network, index, slot, stack));
        } else {
            slot.extracted = amount == 0 ? null : GTUtility.copyAmount(amount, slot.config);
        }
        slot.extractedAmount = amount;
        recipeAvailableAmounts[index] = offered;
    }

    @Override
    public FluidTankInfo[] getTankInfo(ForgeDirection side) {
        if (side != ForgeDirection.UNKNOWN || !isAllowedToWork()) return EMPTY_FLUID_TANK_INFOS;
        List<FluidTankInfo> tanks = new ObjectArrayList<>();
        try {
            IMEMonitor<IAEFluidStack> inventory = getProxy().getStorage()
                .getFluidInventory();
            for (int i = configuredSlots.nextSetBit(0); i >= 0; i = configuredSlots.nextSetBit(i + 1)) {
                Slot slot = slots[i];
                FluidStack fluid = processingRecipe ? slot.extracted
                    : GTUtility.copyAmount((int) Math.min(Integer.MAX_VALUE, offered(inventory, i)), slot.config);
                if (fluid != null && fluid.amount > 0) tanks.add(new FluidTankInfo(fluid, Integer.MAX_VALUE));
            }
        } catch (GridAccessException ignored) {}
        return tanks.toArray(EMPTY_FLUID_TANK_INFOS);
    }

    @Override
    public FluidStack drain(ForgeDirection side, FluidStack fluid, boolean doDrain) {
        return drain(side, fluid, fluid == null ? 0 : fluid.amount, doDrain);
    }

    @Override
    public FluidStack drain(ForgeDirection side, FluidStack fluid, int amount, boolean doDrain) {
        if (side != ForgeDirection.UNKNOWN || fluid == null || amount < 0) return null;
        int index = getMatchingSlotIndex(fluid, processingRecipe);
        if (index < 0) return null;
        Slot slot = slots[index];
        if (processingRecipe) {
            int drained = Math.min(amount, slot.extracted.amount);
            if (slot.extracted.amount <= 0) return null;
            FluidStack result = GTUtility.copyAmount(drained, slot.config);
            if (doDrain) slot.extracted.amount -= drained;
            return result;
        }
        try {
            IMEMonitor<IAEFluidStack> inventory = getProxy().getStorage()
                .getFluidInventory();
            long offered = offered(inventory, index);
            if (offered == 0) return null;
            int drained = (int) Math.min(amount, offered);
            IAEFluidStack request = AEFluidStack.create(fluid);
            request.setStackSize(drained);
            if (drained == 0) return GTUtility.copyAmount(0, fluid);
            IAEFluidStack result = doDrain
                ? Platform.poweredExtraction(getProxy().getEnergy(), inventory, request, actionSource())
                : inventory.extractItems(request, Actionable.SIMULATE, actionSource());
            if (doDrain) updateAllInformationSlots();
            return result == null ? null : result.getFluidStack();
        } catch (GridAccessException ignored) {
            return null;
        }
    }

    /** Withdraws directly into a controller buffer while preserving this hatch's fluid stock limits. */
    public long drainToControllerBuffer(FluidStack fluid, long amount) {
        if (processingRecipe || amount <= 0) return 0;
        int index = getMatchingSlotIndex(fluid, false);
        if (index < 0) return 0;
        try {
            IMEMonitor<IAEFluidStack> inventory = getProxy().getStorage()
                .getFluidInventory();
            long offered = offered(inventory, index);
            if (offered <= 0) return 0;
            IAEFluidStack request = AEFluidStack.create(slots[index].config)
                .setStackSize(Math.min(amount, offered));
            IAEFluidStack extracted = inventory.extractItems(request, Actionable.MODULATE, actionSource());
            return extracted == null ? 0 : extracted.getStackSize();
        } catch (GridAccessException ignored) {
            return 0;
        }
    }

    /** Applies the slot's stock rules to an inventory amount after planned withdrawals. */
    public long getControllerBufferOffer(FluidStack fluid, long stored) {
        if (processingRecipe) return 0;
        int index = getMatchingSlotIndex(fluid, false);
        return index < 0 ? 0 : getPolicy(index).offeredLong(stored);
    }

    @Override
    public void startRecipeProcessing() {
        if (processingRecipe) return;
        cachedActivity = isAllowedToWork();
        processingRecipe = true;
        updateAllInformationSlots();
    }

    @Override
    public CheckRecipeResult endRecipeProcessing(MTEMultiBlockBase controller) {
        if (!processingRecipe) return CheckRecipeResultRegistry.SUCCESSFUL;
        try {
            IMEMonitor<IAEFluidStack> inventory = null;
            IEnergyGrid energy = null;
            for (int i = configuredSlots.nextSetBit(0); i >= 0; i = configuredSlots.nextSetBit(i + 1)) {
                Slot slot = slots[i];
                if (slot.extracted == null) continue;
                MERecipeFluidStack stocked = slot.extracted instanceof MERecipeFluidStack wide ? wide : null;
                long consumed = stocked != null ? stocked.getConsumedAmount()
                    : (long) slot.extractedAmount - slot.extracted.amount;
                slot.extractedAmount = slot.extracted.amount;
                recipeAvailableAmounts[i] = MERecipeFluidStack.getAmount(slot.extracted);
                if (consumed <= 0) continue;
                if (inventory == null) {
                    var proxy = getProxy();
                    inventory = proxy.getStorage()
                        .getFluidInventory();
                    energy = proxy.getEnergy();
                }
                // Another hatch may have consumed stock since the simulation. Recheck the reserve at commit.
                long offered = stocked == null ? offered(inventory, i) : stocked.getCurrentOffer();
                if (offered < consumed
                    || extractFluid(inventory, energy, slot.config, consumed, stocked != null) != consumed)
                    return extractionFailed(controller);
            }
            return CheckRecipeResultRegistry.SUCCESSFUL;
        } catch (GridAccessException ignored) {
            return extractionFailed(controller);
        } finally {
            processingRecipe = false;
        }
    }

    private CheckRecipeResult extractionFailed(MTEMultiBlockBase controller) {
        controller.stopMachine(ShutDownReasonRegistry.CRITICAL_NONE);
        return SimpleCheckRecipeResult.ofFailurePersistOnShutdown("stocking_hatch_fail_extraction");
    }

    private long getLiveFluidOffer(IGrid network, int index, Slot slot, MERecipeFluidStack stack) {
        try {
            if (!processingRecipe || !isAllowedToWork()
                || slots[index] != slot
                || slot.extracted != stack
                || getProxy().getGrid() != network) return 0;
            var inventory = getProxy().getStorage()
                .getFluidInventory();
            return offered(inventory, index);
        } catch (GridAccessException ignored) {
            return 0;
        }
    }

    private long extractFluid(IMEMonitor<IAEFluidStack> inventory, IEnergyGrid energy, FluidStack fluid, long amount,
        boolean preflight) {
        IAEFluidStack request = AEFluidStack.create(fluid);
        if (amount > Long.MAX_VALUE - request.getAmountPerUnit()) return 0;
        request.setStackSize(amount);
        if (preflight) {
            var simulated = Platform.poweredExtraction(energy, inventory, request, actionSource(), Actionable.SIMULATE);
            if (simulated == null || simulated.getStackSize() != amount) return 0;
        }
        var extracted = Platform.poweredExtraction(energy, inventory, request, actionSource());
        return extracted == null ? 0 : extracted.getStackSize();
    }

    private NBTTagList writeConfiguration() {
        NBTTagList list = new NBTTagList();
        for (int i = configuredSlots.nextSetBit(0); i >= 0; i = configuredSlots.nextSetBit(i + 1)) {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("index", i);
            tag.setTag("fluid", slots[i].config.writeToNBT(new NBTTagCompound()));
            getPolicy(i).write(tag);
            list.appendTag(tag);
        }
        return list;
    }

    private void readConfiguration(NBTTagCompound settings) {
        NBTTagList list = settings.getTagList("superStorageSlots", 10);
        boolean useReserve = !settings.hasKey("limitedMode") || settings.getBoolean("limitedMode");
        boolean legacyFixed = settings.getBoolean("fixedMode");
        boolean useBatch = legacyFixed || !settings.hasKey("fixedMode");
        resetSlotConfiguration();
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound tag = list.getCompoundTagAt(i);
            int index = tag.getInteger("index");
            if (index < 0 || index >= slots.length) continue;
            FluidStack fluid = FluidStack.loadFluidStackFromNBT(tag.getCompoundTag("fluid"));
            if (fluid == null) continue;
            if (replaceSlotConfig(index, fluid)
                || (configuredSlots.get(index) && GTUtility.areFluidsEqual(slots[index].config, fluid))) {
                getPolicy(index).read(tag, useReserve, useBatch, legacyFixed);
            }
        }
        configureWatchers();
    }

    @Override
    public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        tag.setTag("superStorageSlots", writeConfiguration());
        tag.setBoolean("superAutoPull", autoPull);
        tag.removeTag("limitedMode");
        tag.removeTag("fixedMode");
        tag.setInteger("superRefreshTime", refreshTime);
        tag.setString("fluidFilter", fluidFilter);
        if (catalystInventory != null) tag.setTag(CATALYSTS_TAG, catalystInventory.serializeNBT());
    }

    @Override
    public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        autoPullFluidList = false;
        autoPull = tag.getBoolean("superAutoPull");
        compileFluidFilter(tag.getString("fluidFilter"));
        if (tag.hasKey(CATALYSTS_TAG, 10) || catalystInventory != null) {
            if (catalystInventory == null) catalystInventory = new MEInputCatalystInventory(this::policyChanged);
            catalystInventory.load(tag.getCompoundTag(CATALYSTS_TAG));
        }
        minAutoPullAmount = Math.max(1, minAutoPullAmount);
        refreshTime = tag.hasKey("superRefreshTime") ? Math.max(1, tag.getInteger("superRefreshTime")) : 100;
        readConfiguration(tag);
    }

    @Override
    public String getCopiedDataIdentifier(EntityPlayer player) {
        return DATA_IDENTIFIER;
    }

    @Override
    public NBTTagCompound getCopiedData(EntityPlayer player) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("type", DATA_IDENTIFIER);
        tag.setTag("superStorageSlots", writeConfiguration());
        tag.setBoolean("superAutoPull", autoPull);
        tag.setInteger("minAmount", minAutoPullAmount);
        tag.setInteger("superRefreshTime", refreshTime);
        tag.setString("fluidFilter", fluidFilter);
        tag.setBoolean("additionalConnection", connectsToAllSides());
        tag.setByte("color", getColor());
        return tag;
    }

    @Override
    public boolean pasteCopiedData(EntityPlayer player, NBTTagCompound tag) {
        if (processingRecipe || tag == null || !DATA_IDENTIFIER.equals(tag.getString("type"))) return false;
        readConfiguration(tag);
        autoPull = tag.getBoolean("superAutoPull");
        compileFluidFilter(tag.getString("fluidFilter"));
        setMinAutoPullAmount(tag.getInteger("minAmount"));
        setAutoPullRefreshTime(tag.getInteger("superRefreshTime"));
        setConnectsToAllSides(tag.getBoolean("additionalConnection"));
        getBaseMetaTileEntity().setColorization(tag.getByte("color"));
        policyChanged();
        return true;
    }

    @Override
    public void onScrewdriverRightClick(ForgeDirection side, EntityPlayer player, float x, float y, float z,
        ItemStack tool) {
        setAutoPullFluidList(!autoPull);
        player.addChatMessage(
            new ChatComponentTranslation(
                "GT5U.machines.stocking_hatch.auto_pull_toggle." + (autoPull ? "enabled" : "disabled")));
    }

    @Override
    public void getWailaNBTData(EntityPlayerMP player, TileEntity tile, NBTTagCompound tag, World world, int x, int y,
        int z) {
        super.getWailaNBTData(player, tile, tag, world, x, y, z);
        tag.setBoolean("autoPull", autoPull);
    }

    @Override
    public ModularPanel buildUI(PosGuiData data, PanelSyncManager sync, UISettings settings) {
        return new SuperAdvancedMEInputHatchGui(this, slots).build(data, sync, settings);
    }

    @Override
    public String[] getDescription() {
        return new String[] { getMachineTypeDescription(), getRoleDescription(), getTierDescription(),
            getStockingDescription(), getPolicyDescription(), getAutoPullDescription(), getCatalystDescription(),
            getScrewdriverDescription(), getWireCutterDescription(), getDataStickDescription() };
    }

    protected String getMachineTypeDescription() {
        // #tr gtnr.super_storage.machine_type
        // # Machine Type: {\\YELLOW}Super Stocking Input Hatch{\\RESET}
        // # zh_CN 机器类型：{\\YELLOW}超级存储输入仓{\\RESET}
        return StatCollector.translateToLocal("gtnr.super_storage.machine_type");
    }

    protected String getRoleDescription() {
        // #tr gtnr.super_storage.role
        // # Advanced fluid input for Multiblocks
        // # zh_CN 多方块机器的进阶流体输入端
        return StatCollector.translateToLocal("gtnr.super_storage.role");
    }

    protected String getTierDescription() {
        int tier = Math.max(0, Math.min(mTier, GTValues.VN.length - 1));
        // #tr gtnr.super_storage.tier
        // # Hatch Tier: %s
        // # zh_CN 仓室等级：%s
        return StatCollector
            .translateToLocalFormatted("gtnr.super_storage.tier", GTValues.TIER_COLORS[tier] + GTValues.VN[tier]);
    }

    protected String getStockingDescription() {
        // #tr gtnr.super_storage.stocking
        // # Retrieves directly from ME; keeps up to {\\AQUA}%s{\\RESET} fluid types in stock (1 ME channel)
        // # zh_CN 可直接从ME网络中抽取流体；可标记{\\AQUA}%s{\\RESET}种流体（消耗1个ME频道）
        return StatCollector.translateToLocalFormatted("gtnr.super_storage.stocking", getStorageSlotCount());
    }

    protected String getPolicyDescription() {
        // #tr gtnr.super_storage.policy
        // # Right-click a mark to set {\\GOLD}reserve & fixed supply{\\RESET} (mB; 0 = off); no local storage
        // # zh_CN 右键标记可设置{\\GOLD}保留量与固定供给量{\\RESET}（单位：mB，填0关闭）；本地不存流体，按消耗从ME扣除
        return StatCollector.translateToLocal("gtnr.super_storage.policy");
    }

    protected String getAutoPullDescription() {
        // #tr gtnr.super_storage.autopull
        // # {\\AQUA}Fluid registry regex{\\RESET} (blank = all). Toggle Auto-Pull or pick up to clear marks.
        // # zh_CN 自动拉取支持{\\AQUA}流体注册名正则过滤{\\RESET}（留空匹配全部）；开关自动拉取或拆下将清除标记与设置
        return StatCollector.translateToLocal("gtnr.super_storage.autopull");
    }

    protected String getCatalystDescription() {
        // #tr gtnr.super_storage.catalysts
        // # Includes {\\AQUA}9 catalyst slots{\\RESET} for non-consumed recipe items
        // # zh_CN 内置{\\AQUA}9格催化剂槽{\\RESET}，用于放入不消耗的配方催化物品
        return StatCollector.translateToLocal("gtnr.super_storage.catalysts");
    }

    protected String getScrewdriverDescription() {
        // #tr gtnr.super_storage.screwdriver
        // # Toggle Auto-Pull by right-clicking with screwdriver, or use the GUI.
        // # zh_CN 使用螺丝刀右键或在GUI中开关自动拉取。
        return StatCollector.translateToLocal("gtnr.super_storage.screwdriver");
    }

    protected String getWireCutterDescription() {
        // #tr gtnr.super_storage.wire_cutter
        // # Change ME connection behavior by right-clicking with wire cutter.
        // # zh_CN 使用剪线钳右键以更改仓室与ME网络的连接模式。
        return StatCollector.translateToLocal("gtnr.super_storage.wire_cutter");
    }

    protected String getDataStickDescription() {
        // #tr gtnr.super_storage.data_stick
        // # Configuration data can be copy/pasted using a data stick.
        // # zh_CN 配置数据可使用闪存复制/粘贴。
        return StatCollector.translateToLocal("gtnr.super_storage.data_stick");
    }

    public FluidStack[] getStoredFluids() {
        if (!isAllowedToWork()) {
            return new FluidStack[0];
        }
        List<FluidStack> fluids = new ObjectArrayList<>(configuredSlots.cardinality());
        for (int i = configuredSlots.nextSetBit(0); i >= 0; i = configuredSlots.nextSetBit(i + 1)) {
            Slot slot = slots[i];
            if (processingRecipe) {
                // The controller records consumption on the same stack.
                if (slot.extracted != null) fluids.add(slot.extracted);
            } else {
                // Outside recipe processing, this exposes only the configured fluids.
                fluids.add(GTUtility.copyAmount(1, slot.config));
            }
        }
        return fluids.toArray(GTValues.emptyFluidStackArray);
    }

    protected void updateAllInformationSlots() {
        clearExtractedStacks();
        if (configuredSlots.isEmpty() || !isAllowedToWork()) return;
        try {
            IMEMonitor<IAEFluidStack> inventory = getProxy().getStorage()
                .getFluidInventory();
            for (int i = configuredSlots.nextSetBit(0); i >= 0; i = configuredSlots.nextSetBit(i + 1)) {
                refreshInformationSlot(i, inventory);
            }
        } catch (GridAccessException e) {
            clearExtractedStacks();
        }
    }

    public FluidStack getSlotConfig(int index) {
        Slot slot = GTDataUtils.getIndexSafe(slots, index);

        return slot == null || slot.config == null ? null : slot.config.copy();
    }

    public boolean setSlotConfigAndUpdate(int index, FluidStack config) {
        if (index < 0 || index >= slots.length || processingRecipe) return false;

        setSlotConfig(index, config);
        if (!GTUtility.areFluidsEqual(getSlotConfig(index), config)) return false;

        try {
            updateInformationSlot(index);
        } catch (GridAccessException ignored) {}

        return true;
    }

    protected void clearExtractedStacks() {
        for (int i = configuredSlots.nextSetBit(0); i >= 0; i = configuredSlots.nextSetBit(i + 1)) {
            recipeAvailableAmounts[i] = 0;
            slots[i].resetExtracted();
        }
    }

    protected Slot getMatchingSlot(FluidStack fluidStack, boolean requireExtracted) {
        int index = getMatchingSlotIndex(fluidStack, requireExtracted);
        return index < 0 ? null : slots[index];
    }

    private int getMatchingSlotIndex(FluidStack fluidStack, boolean requireExtracted) {
        if (fluidStack == null || !isAllowedToWork()) return -1;
        for (int i = configuredSlots.nextSetBit(0); i >= 0; i = configuredSlots.nextSetBit(i + 1)) {
            Slot slot = slots[i];
            if (requireExtracted && (slot.extracted == null || slot.extractedAmount == 0)) continue;
            if (GTUtility.areFluidsEqual(slot.config, fluidStack)) return i;
        }
        return -1;
    }

    public FluidStack getFirstValidStack() {
        return getFirstValidStack(false);
    }

    public FluidStack getFirstValidStack(boolean slotsMustMatch) {
        FluidStack firstValid = null;
        for (int i = configuredSlots.nextSetBit(0); i >= 0; i = configuredSlots.nextSetBit(i + 1)) {
            FluidStack extracted = slots[i].extracted;
            if (extracted == null) continue;
            if (!slotsMustMatch) return extracted;
            if (firstValid == null) firstValid = extracted;
            else if (!GTUtility.areFluidsEqual(firstValid, extracted)) return null;
        }
        return firstValid;
    }

    protected void configureWatchers() {
        if (watcher != null) {
            watcher.clear();
            if (MachineStats.machines.useStackWatcher) addWatchedStacks(watcher);
            scheduleRecipeCheck(RecipeCheckReason.THROTTLED);
        }
    }

    protected void addWatchedStacks(IStackWatcher watcher) {
        for (int i = configuredSlots.nextSetBit(0); i >= 0; i = configuredSlots.nextSetBit(i + 1)) {
            watcher.add(AEFluidStack.create(slots[i].config));
        }
    }

    public void updateWatcher(IStackWatcher newWatcher) {
        watcher = newWatcher;
        configureWatchers();
    }

    private void scheduleRecipeCheck(RecipeCheckReason reason) {
        for (var multi : watchers) {
            multi.scheduleRecipeCheck(reason);
        }
    }

    /** The same reserve and batch rules apply to both legacy and long recipe inputs. */
    public static final class FluidPolicy {

        public long reserve;
        public int batch;

        public int offered(long stored) {
            return (int) Math.min(Integer.MAX_VALUE, offeredLong(stored));
        }

        private long offeredLong(long stored) {
            long reserved = Math.max(0, reserve);
            long usable = stored > reserved ? stored - reserved : 0;
            if (batch <= 0) return usable;
            return usable >= batch ? batch : 0;
        }

        private long availabilityProbeLimit() {
            if (batch <= 0) return Long.MAX_VALUE;
            long reserved = Math.max(0, reserve);
            return reserved <= Long.MAX_VALUE - batch ? reserved + batch : Long.MAX_VALUE;
        }

        private void write(NBTTagCompound tag) {
            tag.setLong("reserve", Math.max(0, reserve));
            tag.setInteger("batch", Math.max(0, batch));
        }

        private void read(NBTTagCompound tag, boolean useReserve, boolean useBatch, boolean legacyFixed) {
            reserve = useReserve ? Math.max(0, tag.getLong("reserve")) : 0;
            if (!useBatch) {
                batch = 0;
            } else if (legacyFixed) {
                batch = tag.hasKey("batch") ? Math.max(1, tag.getInteger("batch")) : 1000;
            } else {
                batch = Math.max(0, tag.getInteger("batch"));
            }
        }
    }

}
