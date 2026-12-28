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
import net.minecraftforge.oredict.OreDictionary;

import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.utils.item.ItemStackHandler;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.xyp.gtneverreset.common.gui.modularui.hatch.SuperAdvancedMEInputBusGui;
import com.xyp.gtneverreset.common.me.stockio.StockingRefresh;

import appeng.api.config.Actionable;
import appeng.api.networking.energy.IEnergyGrid;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.MachineSource;
import appeng.api.networking.storage.IStackWatcher;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEItemStack;
import appeng.me.GridAccessException;
import appeng.util.Platform;
import appeng.util.item.AEItemStack;
import gregtech.api.enums.GTValues;
import gregtech.api.interfaces.INonConsumedItemDisplay;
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
import gregtech.common.tileentities.machines.MTEHatchInputBusME;
import gregtech.common.tileentities.machines.RecipeCheckReason;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

/**
 * Expanded native stocking bus with per-item reserves and fixed availability limits.
 * Recipe checks share simulated stacks with the controller and commit their consumed difference.
 * All marked items stay in ME until a recipe commits; marks never contain real items.
 */
@IMetaTileEntity.SkipGenerateDescription
public class SuperAdvancedMEInputBus extends MTEHatchInputBusME {

    public static final int SLOT_COUNT = 900;
    public static final int MAX_FILTER_LENGTH = 512;
    private static final String DATA_IDENTIFIER = "superAdvancedStockingBus";
    private static final String INDEPENDENT_POLICIES_TAG = "independentItemPolicies";
    private static final String CATALYSTS_TAG = "inputCatalysts";
    protected final Slot[] slots;
    private final ItemPolicy[] policies;
    private final BitSet configuredSlots = new BitSet();
    private boolean autoPull;
    private int refreshTime = 100;
    private String oreFilter = "";
    private Pattern orePattern;
    private boolean validOreFilter = true;
    private final Map<Integer, Boolean> oreMatches = new HashMap<>();
    private IStackWatcher watcher;
    private final MEInputCatalystInventory catalystInventory = new MEInputCatalystInventory(this::catalystsChanged);

    public SuperAdvancedMEInputBus(int id, String name, String regionalName) {
        this(id, name, regionalName, SLOT_COUNT);
    }

    protected SuperAdvancedMEInputBus(int id, String name, String regionalName, int slotCount) {
        super(id, true, name, regionalName);
        slots = new Slot[slotCount];
        policies = new ItemPolicy[slotCount];
    }

    public SuperAdvancedMEInputBus(String name, int tier, String[] description, ITexture[][][] textures) {
        this(name, tier, description, textures, SLOT_COUNT);
    }

    protected SuperAdvancedMEInputBus(String name, int tier, String[] description, ITexture[][][] textures,
        int slotCount) {
        super(name, true, tier, description, textures);
        slots = new Slot[slotCount];
        policies = new ItemPolicy[slotCount];
    }

    @Override
    public MetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new SuperAdvancedMEInputBus(mName, mTier, mDescriptionArray, mTextures);
    }

    @Override
    public void onBlockDestroyed() {
        super.onBlockDestroyed();
        catalystInventory.drop(getBaseMetaTileEntity());
    }

    public ItemStackHandler getCatalystInventory() {
        return catalystInventory;
    }

    public Slot[] getStorageSlots() {
        return slots;
    }

    public final int getStorageSlotCount() {
        return slots.length;
    }

    /** Next marked ME storage slot at or after the index, or -1 when no marks remain. */
    public final int nextConfiguredStorageSlot(int fromIndex) {
        return configuredSlots.nextSetBit(fromIndex);
    }

    public ItemPolicy getPolicy(int index) {
        if (index < 0 || index >= slots.length) throw new IndexOutOfBoundsException();
        if (policies[index] == null) policies[index] = new ItemPolicy();
        return policies[index];
    }

    public String getOreFilter() {
        return oreFilter;
    }

    public boolean isOreFilterValid() {
        return validOreFilter;
    }

    public void setOreFilter(String expression) {
        if (getBaseMetaTileEntity() == null || !getBaseMetaTileEntity().isServerSide() || processingRecipe) return;
        String value = expression == null ? "" : expression.trim();
        if (value.equals(oreFilter)) return;
        compileOreFilter(value);
        if (autoPull) {
            // Stale marks must not remain usable while the network is offline or work is disabled.
            if (isAllowedToWork()) refreshItemList();
            else clearSlotConfigs();
        }
        policyChanged();
    }

    private void compileOreFilter(String expression) {
        oreFilter = expression;
        oreMatches.clear();
        orePattern = null;
        validOreFilter = expression.length() <= MAX_FILTER_LENGTH;
        if (!validOreFilter || expression.isEmpty()) return;
        try {
            orePattern = Pattern.compile(expression);
        } catch (PatternSyntaxException ignored) {
            validOreFilter = false;
        }
    }

    public boolean matchesOreFilter(ItemStack stack) {
        if (!validOreFilter || stack == null) return false;
        if (orePattern == null) return true;
        for (int oreId : OreDictionary.getOreIDs(stack)) {
            if (oreMatches.computeIfAbsent(
                oreId,
                id -> orePattern.matcher(OreDictionary.getOreName(id))
                    .find()))
                return true;
        }
        return false;
    }

    public void policyChanged() {
        if (getBaseMetaTileEntity() != null && getBaseMetaTileEntity().isServerSide()) {
            getBaseMetaTileEntity().markDirty();
            scheduleRecipeCheck(RecipeCheckReason.THROTTLED);
        }
    }

    private void catalystsChanged() {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (tile != null && tile.isServerSide() && tile.getWorld() != null) tile.enableTicking();
        policyChanged();
    }

    public void setItemReserve(int index, long reserve) {
        if (getBaseMetaTileEntity() == null || !getBaseMetaTileEntity().isServerSide()
            || processingRecipe
            || index < 0
            || index >= slots.length
            || slots[index] == null) return;
        getPolicy(index).reserve = Math.max(0, reserve);
        policyChanged();
    }

    public void setItemBatch(int index, int batch) {
        if (getBaseMetaTileEntity() == null || !getBaseMetaTileEntity().isServerSide()
            || processingRecipe
            || index < 0
            || index >= slots.length
            || slots[index] == null) return;
        getPolicy(index).batch = Math.max(0, batch);
        policyChanged();
    }

    @Override
    public void onPostTick(IGregTechTileEntity tile, long timer) {
        // Native automatic selection has a fixed 16-slot loop. Its flag stays disabled.
        super.onPostTick(tile, timer);
        if (tile.isServerSide() && !processingRecipe && shouldRefreshStorage(tile, timer)) {
            if (autoPull) {
                refreshItemList();
                if (!isAllowedToWork()) clearExtractedStacks();
            } else {
                updateAllInformationSlots();
            }
        }
    }

    protected boolean shouldRefreshStorage(IGregTechTileEntity tile, long timer) {
        return StockingRefresh.isDue(timer, refreshTime, tile.getXCoord(), tile.getYCoord(), tile.getZCoord());
    }

    protected void refreshItemList() {
        if (!isAllowedToWork()) return;
        try {
            Slot[] refreshed = slots;
            ItemPolicy[] refreshedPolicies = policies;
            Map<GTUtility.ItemId, Integer> previousSlots = null;
            int index = 0;
            boolean newItems = false;
            for (IAEItemStack stack : getProxy().getStorage()
                .getItemInventory()
                .getStorageList()) {
                if (stack.getStackSize() < minAutoPullStackSize) continue;
                ItemStack config = stack.getItemStack();
                config.stackSize = 1;
                if (!matchesOreFilter(config)) continue;
                GTUtility.ItemId id = GTUtility.ItemId.createNoCopy(config);
                Slot slot = slots[index];
                ItemPolicy policy = policies[index];
                if (slot == null || !id.matches(slot.config)) {
                    // Preserve the old ordering only when a mark moves, so its policy follows the resource.
                    if (previousSlots == null) {
                        refreshed = slots.clone();
                        refreshedPolicies = policies.clone();
                        previousSlots = new HashMap<>();
                        for (int old = configuredSlots.nextSetBit(0); old
                            >= 0; old = configuredSlots.nextSetBit(old + 1)) {
                            previousSlots.put(GTUtility.ItemId.createNoCopy(slots[old].config), old);
                        }
                    }
                    Integer old = previousSlots.get(id);
                    slot = old == null ? new Slot(config) : slots[old];
                    policy = old == null ? null : policies[old];
                }
                if (policy == null) policy = new ItemPolicy();
                int amount = policy.offered(stack.getStackSize());
                if (amount > slot.extractedAmount) newItems = true;
                slot.extracted = amount == 0 ? null : GTUtility.copyAmountUnsafe(amount, slot.config);
                slot.extractedAmount = amount;
                refreshed[index] = slot;
                refreshedPolicies[index] = policy;
                if (++index == slots.length) break;
            }
            boolean changed = refreshed != slots || configuredSlots.cardinality() != index;
            if (refreshed != slots) {
                System.arraycopy(refreshed, 0, slots, 0, index);
                System.arraycopy(refreshedPolicies, 0, policies, 0, index);
            }
            Arrays.fill(slots, index, slots.length, null);
            Arrays.fill(policies, index, policies.length, null);
            if (changed) {
                configuredSlots.clear();
                configuredSlots.set(0, index);
                configureWatchers();
                policyChanged();
            }
            if (newItems) scheduleRecipeCheck(RecipeCheckReason.IMMEDIATE);
        } catch (GridAccessException ignored) {
            clearExtractedStacks();
        }
    }

    @Override
    public boolean isAutoPullItemList() {
        return autoPull;
    }

    @Override
    public void setAutoPullItemList(boolean enabled) {
        if (processingRecipe || autoPull == enabled) return;
        if (getBaseMetaTileEntity() == null || !getBaseMetaTileEntity().isServerSide()) return;
        autoPull = enabled;
        clearSlotConfigs();
        if (enabled) refreshItemList();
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
        if (getBaseMetaTileEntity() == null || !getBaseMetaTileEntity().isServerSide() || processingRecipe) return;
        refreshTime = Math.max(1, ticks);
        policyChanged();
    }

    @Override
    public void setMinAutoPullStackSize(int amount) {
        if (getBaseMetaTileEntity() == null || !getBaseMetaTileEntity().isServerSide() || processingRecipe) return;
        minAutoPullStackSize = Math.max(1, amount);
        policyChanged();
    }

    @Override
    public void setSlotConfig(int index, ItemStack config) {
        if (index < 0 || index >= slots.length || processingRecipe) return;
        if (!assignSlotConfig(index, config)) return;
        configureWatchers();
        policyChanged();
    }

    private boolean assignSlotConfig(int index, ItemStack config) {
        if (config != null) {
            for (int i = configuredSlots.nextSetBit(0); i >= 0; i = configuredSlots.nextSetBit(i + 1)) {
                if (i != index && matchesMark(slots[i].config, config)) return false;
            }
        }
        if (slots[index] == null ? config == null : matchesMark(slots[index].config, config)) return false;
        slots[index] = config == null ? null : new Slot(GTUtility.copyAmount(1, config));
        policies[index] = null;
        configuredSlots.set(index, config != null);
        return true;
    }

    protected boolean matchesMark(ItemStack current, ItemStack config) {
        return GTUtility.areStacksEqual(current, config);
    }

    @Override
    protected void clearSlotConfigs() {
        if (processingRecipe) return;
        Arrays.fill(slots, null);
        Arrays.fill(policies, null);
        configuredSlots.clear();
        configureWatchers();
        policyChanged();
    }

    private BaseActionSource actionSource() {
        if (requestSource == null) requestSource = new MachineSource((IActionHost) getBaseMetaTileEntity());
        return requestSource;
    }

    private int availableAmount(IMEMonitor<IAEItemStack> inventory, Slot slot, ItemPolicy policy, int limit) {
        long reserve = Math.max(0, policy.reserve);
        int required = policy.batch > 0 ? policy.batch : limit;
        long threshold = reserve > Long.MAX_VALUE - required ? Long.MAX_VALUE : reserve + required;
        IAEItemStack request = createRequest(slot, threshold);
        IAEItemStack result = inventory.extractItems(request, Actionable.SIMULATE, actionSource());
        return result == null ? 0 : policy.offered(result.getStackSize());
    }

    private static IAEItemStack createRequest(Slot slot, long amount) {
        IAEItemStack request = slot.createAEStack(amount);
        // Integration code can change the exposed mark in place. Use the live identity in that case.
        return request.isSameType(slot.config) ? request
            : AEItemStack.create(slot.config)
                .setStackSize(amount);
    }

    @Override
    public void updateInformationSlot(int index) throws GridAccessException {
        if (index < 0 || index >= slots.length || slots[index] == null) return;
        Slot slot = slots[index];
        if (!isAllowedToWork()) {
            slot.resetExtracted();
            return;
        }
        refreshSlot(
            index,
            getProxy().getStorage()
                .getItemInventory());
    }

    private void refreshSlot(int index, IMEMonitor<IAEItemStack> inventory) {
        Slot slot = slots[index];
        if (autoPull && !matchesOreFilter(slot.config)) {
            slot.resetExtracted();
            return;
        }
        int amount = availableAmount(inventory, slot, getPolicy(index), Integer.MAX_VALUE);
        slot.extracted = amount == 0 ? null : GTUtility.copyAmountUnsafe(amount, slot.config);
        slot.extractedAmount = amount;
    }

    @Override
    public int getSizeInventory() {
        return slots.length + 1 + MEInputCatalystInventory.SLOT_COUNT;
    }

    @Override
    public ItemStack getStackInSlot(int index) {
        if (index < 0 || index >= getSizeInventory()) return null;
        int offset = processingRecipe ? slots.length : 0;
        if (index == getCircuitSlot() + offset) return mInventory[getCircuitSlot()];
        if (!processingRecipe) return null;
        if (index > slots.length) return catalystInventory.recipeStack(index - slots.length - 1);
        if (index >= slots.length || !isAllowedToWork()) return null;
        return slots[index] == null ? null : slots[index].extracted;
    }

    /** Recipe helpers may consume through inventory APIs instead of mutating the shared snapshot. */
    @Override
    public ItemStack decrStackSize(int index, int amount) {
        if (amount <= 0 || index > slots.length) return null;
        if (!processingRecipe) return index == getCircuitSlot() ? super.decrStackSize(index, amount) : null;
        if (index == slots.length + getCircuitSlot()) {
            ItemStack stack = mInventory[getCircuitSlot()];
            if (stack == null) return null;
            ItemStack taken = stack.splitStack(Math.min(amount, stack.stackSize));
            if (stack.stackSize == 0) mInventory[getCircuitSlot()] = null;
            return taken;
        }
        ItemStack stack = getStackInSlot(index);
        if (stack == null || stack.stackSize <= 0) return null;
        int taken = Math.min(amount, stack.stackSize);
        stack.stackSize -= taken;
        return GTUtility.copyAmountUnsafe(taken, stack);
    }

    @Override
    public boolean isValidSlot(int index) {
        return false;
    }

    @Override
    public boolean allowPutStack(IGregTechTileEntity tile, int index, ForgeDirection side, ItemStack stack) {
        return false;
    }

    @Override
    public boolean allowPullStack(IGregTechTileEntity tile, int index, ForgeDirection side, ItemStack stack) {
        return false;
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
            IMEMonitor<IAEItemStack> inventory = null;
            IEnergyGrid energy = null;
            for (int i = configuredSlots.nextSetBit(0); i >= 0; i = configuredSlots.nextSetBit(i + 1)) {
                Slot slot = slots[i];
                if (slot.extracted == null) continue;
                int consumed = slot.extractedAmount - slot.extracted.stackSize;
                slot.extractedAmount = slot.extracted.stackSize;
                if (consumed <= 0) continue;
                if (inventory == null) {
                    var proxy = getProxy();
                    inventory = proxy.getStorage()
                        .getItemInventory();
                    energy = proxy.getEnergy();
                }
                // Another hatch may have consumed stock since the simulation. Recheck the reserve at commit.
                if (availableAmount(inventory, slot, getPolicy(i), consumed) < consumed)
                    return extractionFailed(controller);
                IAEItemStack request = createRequest(slot, consumed);
                IAEItemStack extracted = Platform.poweredExtraction(energy, inventory, request, actionSource());
                if (extracted == null || extracted.getStackSize() != consumed) return extractionFailed(controller);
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
        return SimpleCheckRecipeResult.ofFailurePersistOnShutdown("stocking_bus_fail_extraction");
    }

    private void writeConfiguration(NBTTagCompound configuration) {
        NBTTagList list = new NBTTagList();
        boolean reserveEnabled = false;
        boolean allFixed = !configuredSlots.isEmpty();
        for (int i = configuredSlots.nextSetBit(0); i >= 0; i = configuredSlots.nextSetBit(i + 1)) {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("index", i);
            tag.setTag("item", slots[i].config.writeToNBT(new NBTTagCompound()));
            ItemPolicy policy = getPolicy(i);
            policy.write(tag);
            list.appendTag(tag);
            reserveEnabled |= policy.reserve > 0;
            allFixed &= policy.batch > 0;
        }
        configuration.setTag("superStorageSlots", list);
        configuration.setBoolean(INDEPENDENT_POLICIES_TAG, true);
        configuration.setBoolean("limitedMode", reserveEnabled);
        // Legacy readers have a global fixed-mode switch. An absent flag preserves independent amounts in new readers.
        if (allFixed) configuration.setBoolean("fixedMode", true);
        else configuration.removeTag("fixedMode");
    }

    private void readConfiguration(NBTTagCompound configuration) {
        Arrays.fill(slots, null);
        Arrays.fill(policies, null);
        configuredSlots.clear();
        NBTTagList list = configuration.getTagList("superStorageSlots", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound tag = list.getCompoundTagAt(i);
            int index = tag.getInteger("index");
            if (index < 0 || index >= slots.length) continue;
            ItemStack item = ItemStack.loadItemStackFromNBT(tag.getCompoundTag("item"));
            if (item == null) continue;
            if (!assignSlotConfig(index, item) && (slots[index] == null || !matchesMark(slots[index].config, item)))
                continue;
            getPolicy(index).read(tag, configuration);
        }
        configureWatchers();
    }

    @Override
    public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        writeConfiguration(tag);
        tag.setBoolean("superAutoPull", autoPull);
        tag.setInteger("superRefreshTime", refreshTime);
        tag.setString("oreFilter", oreFilter);
        tag.setTag(CATALYSTS_TAG, catalystInventory.serializeNBT());
    }

    @Override
    public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        autoPullItemList = false;
        autoPull = tag.getBoolean("superAutoPull");
        minAutoPullStackSize = Math.max(1, minAutoPullStackSize);
        refreshTime = tag.hasKey("superRefreshTime") ? Math.max(1, tag.getInteger("superRefreshTime")) : 100;
        compileOreFilter(tag.getString("oreFilter"));
        readConfiguration(tag);
        catalystInventory.load(tag.getCompoundTag(CATALYSTS_TAG));
        if (!tag.hasKey(CATALYSTS_TAG, 10) && mInventory[getManualSlot()] != null) {
            catalystInventory.setStackInSlot(0, mInventory[getManualSlot()]);
        }
        mInventory[getManualSlot()] = null;
    }

    @Override
    public String getCopiedDataIdentifier(EntityPlayer player) {
        return DATA_IDENTIFIER;
    }

    @Override
    public NBTTagCompound getCopiedData(EntityPlayer player) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("type", DATA_IDENTIFIER);
        writeConfiguration(tag);
        tag.setBoolean("superAutoPull", autoPull);
        tag.setInteger("minAmount", minAutoPullStackSize);
        tag.setString("oreFilter", oreFilter);
        tag.setInteger("superRefreshTime", refreshTime);
        tag.setBoolean("additionalConnection", connectsToAllSides());
        tag.setByte("color", getColor());
        tag.setTag("circuit", GTUtility.saveItem(mInventory[getCircuitSlot()]));
        return tag;
    }

    @Override
    public boolean pasteCopiedData(EntityPlayer player, NBTTagCompound tag) {
        if (getBaseMetaTileEntity() == null || !getBaseMetaTileEntity().isServerSide()) return false;
        if (processingRecipe || tag == null || !DATA_IDENTIFIER.equals(tag.getString("type"))) return false;
        readConfiguration(tag);
        autoPull = tag.getBoolean("superAutoPull");
        compileOreFilter(tag.getString("oreFilter"));
        setMinAutoPullStackSize(tag.getInteger("minAmount"));
        setAutoPullRefreshTime(tag.getInteger("superRefreshTime"));
        setConnectsToAllSides(tag.getBoolean("additionalConnection"));
        getBaseMetaTileEntity().setColorization(tag.getByte("color"));
        mInventory[getCircuitSlot()] = GTUtility.loadItem(tag.getCompoundTag("circuit"));
        policyChanged();
        return true;
    }

    @Override
    public void onScrewdriverRightClick(ForgeDirection side, EntityPlayer player, float x, float y, float z,
        ItemStack tool) {
        setAutoPullItemList(!autoPull);
        player.addChatMessage(
            new ChatComponentTranslation(
                "GT5U.machines.stocking_bus.auto_pull_toggle." + (autoPull ? "enabled" : "disabled")));
    }

    @Override
    public void getWailaNBTData(EntityPlayerMP player, TileEntity tile, NBTTagCompound tag, World world, int x, int y,
        int z) {
        super.getWailaNBTData(player, tile, tag, world, x, y, z);
        tag.setBoolean("autoPull", autoPull);
    }

    @Override
    public ModularPanel buildUI(PosGuiData data, PanelSyncManager sync, UISettings settings) {
        return new SuperAdvancedMEInputBusGui(this, slots).build(data, sync, settings);
    }

    @Override
    public String[] getDescription() {
        return new String[] { getMachineTypeDescription(), getRoleDescription(), getTierDescription(),
            getStockingDescription(), getPolicyDescription(), getAutoPullDescription(), getCatalystDescription(),
            getScrewdriverDescription(), getWireCutterDescription(), getDataStickDescription() };
    }

    protected String getMachineTypeDescription() {
        // #tr gtnr.super_storage_bus.machine_type
        // # Machine Type: {\\YELLOW}Super Stocking Input Bus{\\RESET}
        // # zh_CN 机器类型：{\\YELLOW}超级存储输入总线{\\RESET}
        return StatCollector.translateToLocal("gtnr.super_storage_bus.machine_type");
    }

    protected String getRoleDescription() {
        // #tr gtnr.super_storage_bus.role
        // # Advanced item input for Multiblocks
        // # zh_CN 多方块机器的进阶物品输入端
        return StatCollector.translateToLocal("gtnr.super_storage_bus.role");
    }

    protected String getTierDescription() {
        int tier = Math.max(0, Math.min(mTier, GTValues.VN.length - 1));
        // #tr gtnr.super_storage_bus.tier
        // # Hatch Tier: %s
        // # zh_CN 仓室等级：%s
        return StatCollector
            .translateToLocalFormatted("gtnr.super_storage_bus.tier", GTValues.TIER_COLORS[tier] + GTValues.VN[tier]);
    }

    protected String getStockingDescription() {
        // #tr gtnr.super_storage_bus.stocking
        // # Retrieves directly from ME; keeps up to {\\AQUA}%s{\\RESET} item types in stock (1 ME channel)
        // # zh_CN 可直接从ME网络中抽取物品；可标记{\\AQUA}%s{\\RESET}种物品（消耗1个ME频道）
        return StatCollector.translateToLocalFormatted("gtnr.super_storage_bus.stocking", getStorageSlotCount());
    }

    protected String getPolicyDescription() {
        // #tr gtnr.super_storage_bus.policy
        // # Right-click a mark to set {\\GOLD}reserve & fixed supply{\\RESET} (items; 0 = off); no local storage
        // # zh_CN 右键标记可设置{\\GOLD}保留量与固定供给量{\\RESET}（单位：个，填0关闭）；本地不存物品，按消耗从ME扣除
        return StatCollector.translateToLocal("gtnr.super_storage_bus.policy");
    }

    protected String getAutoPullDescription() {
        // #tr gtnr.super_storage_bus.autopull
        // # Auto-Pull supports {\\AQUA}ore dictionary regex{\\RESET} (empty = all); toggling or pickup clears marks
        // # zh_CN 自动拉取支持{\\AQUA}矿词正则过滤{\\RESET}（留空匹配全部）；开关自动拉取或拆下将清除标记与设置
        return StatCollector.translateToLocal("gtnr.super_storage_bus.autopull");
    }

    protected String getCatalystDescription() {
        // #tr gtnr.super_storage_bus.catalysts
        // # Includes a {\\AQUA}programmed circuit slot & 9 catalyst slots{\\RESET} for non-consumed items
        // # zh_CN 内置{\\AQUA}编程电路槽与9格催化剂槽{\\RESET}，用于放入不消耗的配方催化物品
        return StatCollector.translateToLocal("gtnr.super_storage_bus.catalysts");
    }

    protected String getScrewdriverDescription() {
        // #tr gtnr.super_storage_bus.screwdriver
        // # Toggle Auto-Pull by right-clicking with screwdriver, or use the GUI.
        // # zh_CN 使用螺丝刀右键或在GUI中开关自动拉取。
        return StatCollector.translateToLocal("gtnr.super_storage_bus.screwdriver");
    }

    protected String getWireCutterDescription() {
        // #tr gtnr.super_storage_bus.wire_cutter
        // # Change ME connection behavior by right-clicking with wire cutter.
        // # zh_CN 使用剪线钳右键以更改仓室与ME网络的连接模式。
        return StatCollector.translateToLocal("gtnr.super_storage_bus.wire_cutter");
    }

    protected String getDataStickDescription() {
        // #tr gtnr.super_storage_bus.data_stick
        // # Configuration data can be copy/pasted using a data stick.
        // # zh_CN 配置数据可使用闪存复制/粘贴。
        return StatCollector.translateToLocal("gtnr.super_storage_bus.data_stick");
    }

    protected void updateAllInformationSlots() {
        if (configuredSlots.isEmpty()) return;
        if (!isAllowedToWork()) {
            clearExtractedStacks();
            return;
        }
        try {
            IMEMonitor<IAEItemStack> inventory = getProxy().getStorage()
                .getItemInventory();
            for (int index = configuredSlots.nextSetBit(0); index >= 0; index = configuredSlots.nextSetBit(index + 1)) {
                refreshSlot(index, inventory);
            }
        } catch (GridAccessException ignored) {
            clearExtractedStacks();
        }
    }

    public ItemStack getSlotConfig(int index) {
        Slot slot = GTDataUtils.getIndexSafe(slots, index);

        return slot == null || slot.config == null ? null : slot.config.copy();
    }

    public boolean setSlotConfigAndUpdate(int index, ItemStack config) {
        if (index < 0 || index >= slots.length || processingRecipe) return false;

        setSlotConfig(index, config);
        if (!matchesMark(getSlotConfig(index), config)) return false;

        try {
            updateInformationSlot(index);
        } catch (GridAccessException ignored) {}

        return true;
    }

    protected void clearExtractedStacks() {
        for (int i = configuredSlots.nextSetBit(0); i >= 0; i = configuredSlots.nextSetBit(i + 1)) {
            slots[i].resetExtracted();
        }
    }

    protected Slot getMatchingSlot(ItemStack itemStack, boolean requireExtracted) {
        if (itemStack == null) return null;
        if (!isAllowedToWork()) return null;

        for (int i = 0; i < slots.length; i++) {
            Slot slot = slots[i];

            if (slot == null) continue;

            if (requireExtracted && (slot.extracted == null || slot.extractedAmount == 0)) continue;

            if (!matchesMark(slot.config, itemStack)) continue;

            return slot;
        }

        return null;
    }

    public ItemStack getFirstValidStack() {
        return getFirstValidStack(false);
    }

    public ItemStack getFirstValidStack(boolean slotsMustMatch) {
        if (slotsMustMatch) {
            ItemStack firstValid = null;

            for (Slot slot : slots) {
                if (slot == null || slot.extracted == null) continue;

                if (firstValid == null) {
                    firstValid = slot.extracted;
                } else {
                    if (!GTUtility.areStacksEqual(firstValid, slot.extracted)) {
                        return null;
                    }
                }
            }

            return firstValid;
        } else {
            for (Slot slot : slots) {
                if (slot == null || slot.extracted == null) continue;

                return slot.extracted;
            }

            return null;
        }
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
            watcher.add(createRequest(slots[i], 1));
        }
    }

    @Override
    public List<Integer> getPhysicalCircuitNumbers() {
        List<Integer> result = new ObjectArrayList<>();
        for (Slot slot : slots) {
            if (slot != null && GTUtility.isAnyIntegratedCircuit(slot.config)) result.add(slot.config.getItemDamage());
        }
        return result;
    }

    @Override
    public List<ItemStack> getNonConsumedInputDisplayItems() {
        List<ItemStack> result = new ObjectArrayList<>();
        for (Slot slot : slots) {
            if (slot != null && INonConsumedItemDisplay.isDisplayableItem(mRecipeMap, slot.config))
                result.add(slot.config);
        }
        return result;
    }

    @Override
    public List<ItemStack> getItemsForHoloGlasses() {
        List<ItemStack> result = new ObjectArrayList<>();
        for (Slot slot : slots) {
            if (slot != null && slot.extracted != null) result.add(slot.extracted);
        }
        return result;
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

    /** Reserve uses long ME quantities; Minecraft recipe stacks remain bounded to an int. */
    public static final class ItemPolicy {

        public long reserve;
        public int batch;

        public int offered(long stored) {
            long usable = Math.max(0, Math.max(0, stored) - Math.max(0, reserve));
            if (batch > 0) return usable >= batch ? batch : 0;
            return (int) Math.min(Integer.MAX_VALUE, usable);
        }

        private void write(NBTTagCompound tag) {
            tag.setLong("reserve", Math.max(0, reserve));
            tag.setInteger("batch", Math.max(0, batch));
        }

        private void read(NBTTagCompound tag, NBTTagCompound configuration) {
            reserve = Math.max(0, tag.getLong("reserve"));
            batch = Math.max(0, tag.getInteger("batch"));
            if (configuration.getBoolean(INDEPENDENT_POLICIES_TAG)) return;
            if (configuration.hasKey("limitedMode") && !configuration.getBoolean("limitedMode")) reserve = 0;
            if (configuration.hasKey("fixedMode")) {
                if (!configuration.getBoolean("fixedMode")) batch = 0;
                else batch = tag.hasKey("batch") ? Math.max(1, batch) : 64;
            }
        }
    }

}
