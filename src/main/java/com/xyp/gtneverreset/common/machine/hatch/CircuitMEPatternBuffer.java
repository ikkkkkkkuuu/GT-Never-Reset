package com.xyp.gtneverreset.common.machine.hatch;

import static com.xyp.gtneverreset.common.me.wildcard.WildcardPatternSlotState.KEY_ACTIVE_PATTERN;
import static com.xyp.gtneverreset.common.me.wildcard.WildcardPatternSlotState.KEY_ACTIVE_PATTERN_ID;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fluids.FluidStack;

import org.apache.commons.lang3.ArrayUtils;

import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.xyp.gtneverreset.common.gui.modularui.hatch.CircuitMEPatternBufferGui;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic.RecipeInputs;
import com.xyp.gtneverreset.common.me.CircuitPatternCodec;
import com.xyp.gtneverreset.common.me.CircuitSharedSupplies;
import com.xyp.gtneverreset.common.me.CraftingDispatchDiagnostics;
import com.xyp.gtneverreset.common.me.CraftingDispatchDiagnostics.Reason;
import com.xyp.gtneverreset.common.me.LongCircuitBuffer;
import com.xyp.gtneverreset.common.me.PatternMEOutput;
import com.xyp.gtneverreset.common.me.wildcard.WildcardPatternAlternatives;
import com.xyp.gtneverreset.common.me.wildcard.WildcardPatternCache;
import com.xyp.gtneverreset.common.me.wildcard.WildcardPatternGenerator;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.crafting.ICraftingProviderHelper;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.networking.storage.IStackWatcher;
import appeng.api.networking.storage.IStackWatcherHost;
import appeng.api.storage.StorageChannel;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.api.storage.data.IItemList;
import appeng.me.GridAccessException;
import appeng.me.helpers.AENetworkProxy;
import appeng.util.inv.MEInventoryCrafting;
import gregtech.api.enums.GTValues;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.objects.GTDualInputPattern;
import gregtech.api.util.GTUtility;

/** Per-pattern virtual circuits and molds with atomic ingredient buffers using GTNH's native dual-input API. */
@IMetaTileEntity.SkipGenerateDescription
public class CircuitMEPatternBuffer extends SuperMTEHatchCraftingInputME implements IStackWatcherHost {

    public static final int PATTERN_COUNT = 540;
    private final List<CircuitSlot> pendingRefunds = new ArrayList<>();
    private final Map<ICraftingPatternDetails, CircuitRecipe> craftingSlots = new HashMap<>();
    private final WildcardPatternAlternatives<CircuitRecipe> wildcardAlternatives = new WildcardPatternAlternatives<>();
    private final CircuitSharedSupplies sharedSupplies = new CircuitSharedSupplies(
        this::markDirty,
        this::sharedConfigurationChanged);
    private IStackWatcher supplyWatcher;
    private boolean craftingSlotsDirty = true;
    private boolean inputsChanged;
    private boolean inputsSerializedIntoDrop;

    public CircuitMEPatternBuffer(int id, String name, String regionalName) {
        super(id, name, regionalName, true, PATTERN_COUNT / 9);
    }

    protected CircuitMEPatternBuffer(String name, int tier, String[] description, ITexture[][][] textures) {
        super(name, tier, description, textures, true, PATTERN_COUNT / 9);
    }

    @Override
    public MetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new CircuitMEPatternBuffer(mName, mTier, mDescriptionArray, mTextures);
    }

    @Override
    protected PatternSlot<SuperMTEHatchCraftingInputME> createPatternSlot(ItemStack pattern, NBTTagCompound saved) {
        return new CircuitSlot(pattern, saved, this);
    }

    @Override
    protected boolean usesDefaultPatternRefunds() {
        return false;
    }

    @Override
    public void provideCrafting(ICraftingProviderHelper tracker) {
        if (!isActive()) return;
        rebuildCraftingSlots();
        for (ICraftingPatternDetails details : craftingSlots.keySet()) tracker.addCraftingOption(this, details);
    }

    @Override
    public boolean pushPattern(ICraftingPatternDetails details, InventoryCrafting table) {
        if (!isActive()) return CraftingDispatchDiagnostics.reject(this, Reason.PROVIDER_OFFLINE);
        if (!getBaseMetaTileEntity().isAllowedToWork())
            return CraftingDispatchDiagnostics.reject(this, Reason.PROVIDER_DISABLED);
        if (!(table instanceof MEInventoryCrafting meTable))
            return CraftingDispatchDiagnostics.reject(this, Reason.UNSUPPORTED_INPUT);
        if (craftingSlotsDirty) rebuildCraftingSlots();
        CircuitRecipe recipe = craftingSlots.get(details);
        if (recipe == null) return CraftingDispatchDiagnostics.reject(this, Reason.PATTERN_UNAVAILABLE);
        recipe = wildcardAlternatives.select(
            details,
            recipe,
            candidate -> candidate.slot.isEmpty(),
            candidate -> candidate.slot.canAccept(candidate));
        if (recipe == null) return CraftingDispatchDiagnostics.reject(this, Reason.PATTERN_SLOT_OCCUPIED);
        if (!recipe.slot.insert(recipe, meTable)) return false;
        inputsChanged = true;
        return true;
    }

    public CircuitSharedSupplies getSharedSupplies() {
        return sharedSupplies;
    }

    public long getSupplyDisplayAmount(int slot) {
        return getBaseMetaTileEntity().isServerSide()
            ? sharedSupplies.displayAmount(slot, getProxy(), getMEOutputActionSource())
            : -1;
    }

    @Override
    public ModularPanel buildUI(PosGuiData data, PanelSyncManager syncManager, UISettings uiSettings) {
        return new CircuitMEPatternBufferGui(this).build(data, syncManager, uiSettings);
    }

    /** Physical manual slots remain reusable catalysts. */
    @Override
    public ItemStack[] getSharedItems() {
        List<ItemStack> items = null;
        for (int i = getManualSlotStart(); i < getMoldSlot(); i++) {
            ItemStack stack = mInventory[i];
            if (stack == null || stack.stackSize <= 0) continue;
            if (items == null) items = new ArrayList<>();
            items.add(GTUtility.copyAmount(0, stack));
        }
        return items == null ? GTValues.emptyItemStackArray : items.toArray(new ItemStack[0]);
    }

    @Override
    public boolean allowSelectCircuit() {
        return false;
    }

    @Override
    public boolean hasVirtualMoldSlot() {
        return false;
    }

    /**
     * Retains rejected long refunds after a pattern is removed; they cannot enter another pattern's recipe inventory.
     */
    @Override
    public void onPatternChange(int index, ItemStack replacement) {
        PatternSlot<SuperMTEHatchCraftingInputME> previous = getPatternSlot(index);
        super.onPatternChange(index, replacement);
        craftingSlotsDirty = true;
        if (previous instanceof CircuitSlot slot && previous != getPatternSlot(index) && !slot.isEmpty()) {
            pendingRefunds.add(slot);
            markDirty();
        }
    }

    @Override
    public void onPostTick(IGregTechTileEntity tile, long timer) {
        super.onPostTick(tile, timer);
        if (tile.isServerSide()) sharedSupplies.settleStock();
        if (tile.isServerSide() && inputsChanged) {
            notifyWatchers();
            for (SuperMTEHatchCraftingInputSlave mirror : getProxyHatches()) mirror.onParentInvChange();
            inputsChanged = false;
        }
        if (tile.isServerSide() && timer % 20 == 0 && !pendingRefunds.isEmpty() && isActive()) retryRefunds(4);
    }

    private void sharedConfigurationChanged() {
        if (supplyWatcher != null) sharedSupplies.watchNetworkInputs(supplyWatcher);
        patternInputsChanged();
        inputsChanged = true;
    }

    @Override
    public void updateWatcher(IStackWatcher watcher) {
        supplyWatcher = watcher;
        sharedConfigurationChanged();
    }

    @Override
    public void onStackChange(IItemList list, IAEStack fullStack, IAEStack diffStack, BaseActionSource source,
        StorageChannel channel) {
        if (diffStack.getStackSize() > 0) {
            patternInputsChanged();
            inputsChanged = true;
        }
    }

    private boolean canUseNetworkInputs() {
        return sharedSupplies.isCheckingNetwork() && getBaseMetaTileEntity().isAllowedToWork() && isActive();
    }

    @Override
    public void refundAll(boolean shouldDrop) {
        if (shouldDrop && inputsSerializedIntoDrop) {
            for (PatternSlot<SuperMTEHatchCraftingInputME> slot : iterableSlots())
                if (slot instanceof CircuitSlot circuitSlot) circuitSlot.buffer.clear();
            pendingRefunds.clear();
            sharedSupplies.clearStock();
            return;
        }
        super.refundAll(false);
        try {
            sharedSupplies.refund(getProxy(), getMEOutputActionSource());
        } catch (GridAccessException ignored) {}
        retryRefunds(pendingRefunds.size());
    }

    @Override
    public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        writeRefunds(tag, false);
        sharedSupplies.write(tag);
    }

    @Override
    public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        sharedSupplies.read(tag);
        mInventory[getCircuitSlot()] = null;
        mInventory[getMoldSlot()] = null;
        pendingRefunds.clear();
        inputsSerializedIntoDrop = false;
        NBTTagList list = tag.getTagList("circuitBufferRefunds", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound saved = list.getCompoundTagAt(i);
            ItemStack pattern = ItemStack.loadItemStackFromNBT(saved.getCompoundTag("pattern"));
            if (CircuitPatternCodec.decode(pattern, getBaseMetaTileEntity().getWorld()) != null) {
                CircuitSlot slot = (CircuitSlot) createPatternSlot(pattern, saved);
                if (!slot.isEmpty()) pendingRefunds.add(slot);
            }
        }
        for (PatternSlot<SuperMTEHatchCraftingInputME> slot : iterableSlots()) {
            if (!(slot instanceof CircuitSlot circuitSlot) || !circuitSlot.needsRecoveryRefund()) continue;
            pendingRefunds.add(circuitSlot.takeRecoveryRefund());
        }
        craftingSlots.clear();
        wildcardAlternatives.clear();
        craftingSlotsDirty = true;
        inputsChanged = iterableSlots().stream()
            .anyMatch(slot -> !slot.isEmpty());
    }

    /**
     * Stores rejected input refunds on the actual dropped hatch; its physical patterns are dropped separately by GT.
     */
    @Override
    public void setItemNBT(NBTTagCompound tag) {
        super.setItemNBT(tag);
        writeRefunds(tag, true);
        sharedSupplies.write(tag);
        inputsSerializedIntoDrop = true;
    }

    @Override
    public String[] getInfoData() {
        String[] lines = super.getInfoData();
        if (pendingRefunds.isEmpty()) return lines;
        // #tr gtnr.tooltip.gtneverreset.circuit_buffer.refunds
        // # Pending input returns: %s buffers; reconnect ME to return them
        // # zh_CN 待退还原料：%s 份缓存；接回 ME 网络后自动退还
        return ArrayUtils.add(
            lines,
            StatCollector
                .translateToLocalFormatted("gtnr.tooltip.gtneverreset.circuit_buffer.refunds", pendingRefunds.size()));
    }

    @Override
    public String[] getDescription() {
        // #tr gtnr.tooltip.gtneverreset.circuit_buffer.virtual
        // # Provides per-pattern {\\AQUA}circuits & molds{\\RESET} without ME stock; manual slots hold catalysts
        // # zh_CN 自动提供每张样板内置的{\\AQUA}编程电路与不消耗模具{\\RESET}，无需占用ME库存；手动槽作为共享催化剂
        String circuit = StatCollector.translateToLocal("gtnr.tooltip.gtneverreset.circuit_buffer.virtual");
        // #tr gtnr.tooltip.gtneverreset.circuit_buffer.shared_supply
        // # Shared supply marks up to {\\AQUA}16 items + 16 fluids{\\RESET} and pulls them from ME on demand
        // # zh_CN 共享供料槽可标记{\\AQUA}16物品 + 16流体{\\RESET}，配方运行时直接按需从ME扣除
        String sharedSupply = StatCollector.translateToLocal("gtnr.tooltip.gtneverreset.circuit_buffer.shared_supply");
        // #tr gtnr.tooltip.gtneverreset.circuit_buffer.capacity
        // # Per-pattern buffer: {\\GOLD}64 items + 64 fluids{\\RESET} (2^63-1 cap, 2^31-1/check); wildcards
        // # zh_CN 单样板槽独立缓存{\\GOLD}64物品 + 64流体{\\RESET}（上限 2^63 - 1，单次检查供给上限 2^31 - 1）；支持通配样板
        String capacity = StatCollector.translateToLocal("gtnr.tooltip.gtneverreset.circuit_buffer.capacity");
        // #tr gtnr.tooltip.circuit_buffer.mirror
        // # Link with Circuit Pattern Input Mirror (ME) using a data stick (left-click master, right-click mirror).
        // # zh_CN 可使用闪存连接电路样板输入镜像 (ME)（左键主仓，再右键镜像）。
        String mirror = StatCollector.translateToLocal("gtnr.tooltip.circuit_buffer.mirror");
        return new String[] { getMachineTypeDescription(), getRoleDescription(), getTierDescription(),
            getCapacityDescription(), circuit, sharedSupply, capacity, PatternMEOutput.getDescriptionLine(),
            getWireCutterDescription(), mirror };
    }

    private void rebuildCraftingSlots() {
        craftingSlots.clear();
        wildcardAlternatives.clear();
        for (PatternSlot<SuperMTEHatchCraftingInputME> slot : iterableSlots()) {
            if (!(slot instanceof CircuitSlot circuitSlot)) continue;
            for (CircuitRecipe recipe : circuitSlot.recipes()) {
                if (circuitSlot.wildcard) wildcardAlternatives.register(craftingSlots, recipe.details, recipe);
                else craftingSlots.put(recipe.details, recipe);
            }
        }
        craftingSlotsDirty = false;
    }

    private void retryRefunds(int limit) {
        int attempts = Math.min(limit, pendingRefunds.size());
        while (attempts-- > 0) {
            CircuitSlot slot = pendingRefunds.remove(0);
            try {
                slot.refund(getProxy(), getMEOutputActionSource(), false);
            } catch (GridAccessException ignored) {}
            if (slot.isEmpty()) markDirty();
            else pendingRefunds.add(slot);
        }
    }

    private List<PatternSlot<SuperMTEHatchCraftingInputME>> iterableSlots() {
        List<PatternSlot<SuperMTEHatchCraftingInputME>> slots = new ArrayList<>();
        inventories().forEachRemaining(slots::add);
        return slots;
    }

    private void writeRefunds(NBTTagCompound tag, boolean includeActive) {
        NBTTagList list = new NBTTagList();
        List<PatternSlot<SuperMTEHatchCraftingInputME>> slots = new ArrayList<>(pendingRefunds);
        if (includeActive) slots.addAll(iterableSlots());
        for (PatternSlot<SuperMTEHatchCraftingInputME> slot : slots)
            if (!slot.isEmpty()) list.appendTag(slot.writeToNBT(new NBTTagCompound()));
        if (list.tagCount() == 0) tag.removeTag("circuitBufferRefunds");
        else tag.setTag("circuitBufferRefunds", list);
    }

    /** Live stacks are debited by GT; phantom tools never make an empty buffer runnable. */
    public static class CircuitSlot extends PatternSlot<SuperMTEHatchCraftingInputME> {

        private final LongCircuitBuffer buffer;
        private final boolean wildcard;
        private final boolean legacyInventory;
        private final WildcardPatternCache<List<CircuitRecipe>> expansionCache = new WildcardPatternCache<>();
        private CircuitRecipe activeRecipe;

        protected CircuitSlot(ItemStack pattern, NBTTagCompound saved, CircuitMEPatternBuffer parent) {
            super(pattern, null, parent, null);
            buffer = new LongCircuitBuffer(saved, parent::markDirty, itemInventory, fluidInventory);
            wildcard = WildcardPatternGenerator.isWildcardPattern(pattern)
                && !WildcardPatternGenerator.isGeneratedPattern(pattern);
            legacyInventory = saved != null && !saved.hasKey("longItems") && !saved.hasKey("longFluids");
            if (!wildcard) activeRecipe = decodeRecipe(pattern);
            else if (saved != null && !isEmpty()) {
                String savedId = saved.getString(KEY_ACTIVE_PATTERN_ID);
                ItemStack active = ItemStack.loadItemStackFromNBT(saved.getCompoundTag(KEY_ACTIVE_PATTERN));
                for (CircuitRecipe recipe : recipes()) {
                    if (active != null ? WildcardPatternGenerator.samePattern(active, recipe.original)
                        : !savedId.isEmpty()
                            && savedId.equals(WildcardPatternGenerator.getGeneratedPatternId(recipe.original))) {
                        activeRecipe = recipe;
                        break;
                    }
                }
                if (activeRecipe == null && WildcardPatternGenerator.isGeneratedPattern(active))
                    activeRecipe = decodeRecipe(active);
            }
        }

        private CircuitRecipe decodeRecipe(ItemStack encoded) {
            World world = parentMTE.getBaseMetaTileEntity()
                .getWorld();
            ICraftingPatternDetails original = CircuitPatternCodec.decode(encoded, world);
            ItemStack[] molds = CircuitPatternCodec.molds(original);
            ICraftingPatternDetails details = CircuitPatternCodec.runtime(encoded, world, original, molds);
            return details == null ? null
                : new CircuitRecipe(this, encoded, details, CircuitPatternCodec.circuit(original), molds);
        }

        private List<CircuitRecipe> recipes() {
            if (!wildcard)
                return activeRecipe == null ? Collections.emptyList() : Collections.singletonList(activeRecipe);
            World world = parentMTE.getBaseMetaTileEntity()
                .getWorld();
            return expansionCache.get(pattern, world, () -> {
                List<CircuitRecipe> result = new ArrayList<>();
                for (ICraftingPatternDetails details : WildcardPatternGenerator.generateAllDetails(pattern, world)) {
                    CircuitRecipe recipe = decodeRecipe(details.getPattern());
                    if (recipe != null) result.add(recipe);
                }
                return result;
            });
        }

        private boolean needsRecoveryRefund() {
            if (!wildcard || isEmpty()) return false;
            if (activeRecipe == null) return true;
            if (!legacyInventory) return false;
            for (IAEItemStack item : buffer.storedItems())
                if (CircuitPatternCodec.isCircuit(item) || CircuitPatternCodec.isMold(item, activeRecipe.molds))
                    return true;
            return false;
        }

        private CircuitSlot takeRecoveryRefund() {
            CircuitSlot refund = new CircuitSlot(
                pattern,
                writeToNBT(new NBTTagCompound()),
                (CircuitMEPatternBuffer) parentMTE);
            buffer.clear();
            return refund;
        }

        private boolean canAccept(CircuitRecipe recipe) {
            return activeRecipe == recipe || isEmpty()
                || activeRecipe != null && Objects.equals(activeRecipe.details, recipe.details);
        }

        private boolean insert(CircuitRecipe recipe, MEInventoryCrafting table) {
            if (!buffer.insert(table, recipe.molds))
                return CraftingDispatchDiagnostics.reject(parentMTE, Reason.INPUT_BUFFER_REJECTED);
            activeRecipe = recipe;
            inputsInserted();
            return true;
        }

        @Override
        public ICraftingPatternDetails getPatternDetails() {
            return activeRecipe == null ? null : activeRecipe.details;
        }

        @Override
        public boolean hasChanged(ItemStack replacement, World world) {
            return !ItemStack.areItemStacksEqual(pattern, replacement);
        }

        @Override
        public void updateSlotItems() {
            buffer.itemViews();
        }

        @Override
        public void updateSlotFluids() {
            buffer.fluidViews();
        }

        @Override
        public List<IAEItemStack> getStoredItems() {
            return buffer.storedItems();
        }

        @Override
        public List<IAEFluidStack> getStoredFluids() {
            return buffer.storedFluids();
        }

        @Override
        public NBTTagCompound writeToNBT(NBTTagCompound tag) {
            tag.setTag("pattern", pattern.writeToNBT(new NBTTagCompound()));
            buffer.write(tag);
            if (wildcard && activeRecipe != null && !isEmpty()) {
                tag.setTag(KEY_ACTIVE_PATTERN, activeRecipe.original.writeToNBT(new NBTTagCompound()));
                tag.setString(
                    KEY_ACTIVE_PATTERN_ID,
                    WildcardPatternGenerator.getGeneratedPatternId(activeRecipe.original));
            } else {
                tag.removeTag(KEY_ACTIVE_PATTERN);
                tag.removeTag(KEY_ACTIVE_PATTERN_ID);
            }
            return tag;
        }

        @Override
        public void refund(AENetworkProxy proxy, BaseActionSource source, boolean shouldDrop)
            throws GridAccessException {
            buffer.refund(proxy, source);
        }

        private ItemStack[] recipeTools() {
            if (activeRecipe == null) return GTValues.emptyItemStackArray;
            ItemStack[] tools = new ItemStack[activeRecipe.molds.length + (activeRecipe.circuit >= 0 ? 1 : 0)];
            addRecipeTools(tools, 0);
            return tools;
        }

        private void addRecipeTools(ItemStack[] inputs, int index) {
            if (activeRecipe == null) return;
            if (activeRecipe.circuit >= 0) inputs[index++] = GTUtility.getIntegratedCircuit(activeRecipe.circuit);
            for (ItemStack mold : activeRecipe.molds) inputs[index++] = mold.copy();
        }

        /** Read both live channels together for the built-in scheduler, retaining normal ME transaction staging. */
        public final RecipeInputs recipeInputs() {
            var hatch = (CircuitMEPatternBuffer) parentMTE;
            if (hatch.sharedSupplies.isCheckingNetwork()) return new RecipeInputs(getItemInputs(), getFluidInputs());
            var items = buffer.itemViews();
            var fluids = buffer.fluidViews();
            if (items.isEmpty() && fluids.isEmpty())
                return new RecipeInputs(GTValues.emptyItemStackArray, GTValues.emptyFluidStackArray);
            return new RecipeInputs(recipeItems(items), recipeFluids(fluids));
        }

        @Override
        public ItemStack[] getItemInputs() {
            List<ItemStack> items = buffer.itemViews();
            if (items.isEmpty() && buffer.fluidViews()
                .isEmpty()) return GTValues.emptyItemStackArray;
            return recipeItems(items);
        }

        private ItemStack[] recipeItems(List<ItemStack> items) {
            var hatch = (CircuitMEPatternBuffer) parentMTE;
            var supplies = hatch.sharedSupplies;
            var shared = supplies.itemInputs();
            var network = hatch.canUseNetworkInputs()
                ? supplies.networkItemInputs(hatch.getProxy(), hatch.getMEOutputActionSource())
                : Collections.<ItemStack>emptyList();
            int toolCount = activeRecipe == null ? 0 : activeRecipe.molds.length + (activeRecipe.circuit >= 0 ? 1 : 0);
            if (items.isEmpty() && shared.isEmpty() && network.isEmpty() && toolCount == 0)
                return GTValues.emptyItemStackArray;
            ItemStack[] inputs = new ItemStack[items.size() + shared.size() + network.size() + toolCount];
            int index = items.size();
            for (int i = 0; i < index; i++) inputs[i] = supplies.localInput(items.get(i));
            for (ItemStack stack : shared) if (!ordered(stack, items)) inputs[index++] = supplies.localInput(stack);
            for (ItemStack stack : network) if (!ordered(stack, items)) inputs[index++] = stack;
            addRecipeTools(inputs, index);
            return index + toolCount == inputs.length ? inputs : Arrays.copyOf(inputs, index + toolCount);
        }

        /** Bulk processors may pass unknown items straight through. Only the delivery belongs on that path. */
        public ItemStack[] deliveredItems() {
            var supplies = ((CircuitMEPatternBuffer) parentMTE).sharedSupplies;
            var items = buffer.itemViews();
            ItemStack[] result = new ItemStack[items.size()];
            for (int i = 0; i < result.length; i++) result[i] = supplies.localInput(items.get(i));
            return result;
        }

        // Shared filters serve every slot, but must never increase the batch of an ingredient ordered by AE.
        private boolean ordered(ItemStack candidate, List<ItemStack> delivered) {
            for (ItemStack item : delivered) if (GTUtility.areUnificationsEqual(item, candidate)) return true;
            if (activeRecipe != null) for (var input : activeRecipe.details.getCondensedAEInputs()) {
                if (input instanceof IAEItemStack item
                    && GTUtility.areUnificationsEqual(item.getItemStack(), candidate)) return true;
            }
            return false;
        }

        @Override
        public FluidStack[] getFluidInputs() {
            List<FluidStack> fluids = buffer.fluidViews();
            if (fluids.isEmpty() && buffer.itemViews()
                .isEmpty()) return GTValues.emptyFluidStackArray;
            return recipeFluids(fluids);
        }

        private FluidStack[] recipeFluids(List<FluidStack> fluids) {
            var hatch = (CircuitMEPatternBuffer) parentMTE;
            var supplies = hatch.sharedSupplies;
            var shared = supplies.fluidInputs();
            var network = hatch.canUseNetworkInputs()
                ? supplies.networkFluidInputs(hatch.getProxy(), hatch.getMEOutputActionSource())
                : Collections.<FluidStack>emptyList();
            if (fluids.isEmpty() && shared.isEmpty() && network.isEmpty()) return GTValues.emptyFluidStackArray;
            FluidStack[] inputs = new FluidStack[fluids.size() + shared.size() + network.size()];
            int index = fluids.size();
            for (int i = 0; i < index; i++) inputs[i] = supplies.localInput(fluids.get(i));
            for (FluidStack fluid : shared) if (!ordered(fluid, fluids)) inputs[index++] = supplies.localInput(fluid);
            for (FluidStack fluid : network) if (!ordered(fluid, fluids)) inputs[index++] = fluid;
            return index == inputs.length ? inputs : Arrays.copyOf(inputs, index);
        }

        private boolean ordered(FluidStack candidate, List<FluidStack> delivered) {
            for (FluidStack fluid : delivered) if (candidate.isFluidEqual(fluid)) return true;
            if (activeRecipe != null) for (var input : activeRecipe.details.getCondensedAEInputs()) {
                if (input instanceof IAEFluidStack fluid && candidate.isFluidEqual(fluid.getFluidStack())) return true;
            }
            return false;
        }

        @Override
        public boolean shouldBeCached() {
            // One AE delivery can be a fraction of a GT batch. Match the accumulated inputs and current manual slots.
            return false;
        }

        @Override
        public GTDualInputPattern getPatternInputs() {
            GTDualInputPattern inputs = new GTDualInputPattern();
            List<ItemStack> items = new ArrayList<>();
            List<FluidStack> fluids = new ArrayList<>();
            Collections.addAll(items, parentMTE.getSharedItems());
            ICraftingPatternDetails details = getPatternDetails();
            if (details != null) for (IAEStack<?> input : details.getAEInputs()) {
                if (input instanceof IAEItemStack item) items.add(item.getItemStack());
                else if (input instanceof IAEFluidStack fluid) fluids.add(fluid.getFluidStack());
            }
            Collections.addAll(items, recipeTools());
            inputs.inputItems = items.toArray(new ItemStack[0]);
            inputs.inputFluid = fluids.toArray(new FluidStack[0]);
            return inputs;
        }

        @Override
        public boolean insertItemsAndFluids(MEInventoryCrafting table) {
            return activeRecipe != null && insert(activeRecipe, table);
        }
    }

    private static final class CircuitRecipe {

        private final CircuitSlot slot;
        private final ItemStack original;
        private final ICraftingPatternDetails details;
        private final int circuit;
        private final ItemStack[] molds;

        private CircuitRecipe(CircuitSlot slot, ItemStack original, ICraftingPatternDetails details, int circuit,
            ItemStack[] molds) {
            this.slot = slot;
            this.original = original;
            this.details = details;
            this.circuit = circuit;
            this.molds = molds;
        }
    }
}
