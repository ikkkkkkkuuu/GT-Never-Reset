package com.xyp.gtneverreset.common.me.wildcard;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.me.wildcard.model.IWildcardIOComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.WildcardBatchScale;
import com.xyp.gtneverreset.common.me.wildcard.model.io.FluidIOComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.io.PrefixIOComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.io.SimpleIOComponent;

import appeng.api.networking.crafting.ICraftingPatternDetails;

public final class WildcardPatternStateContracts {

    public static void main(String[] args) throws Exception {
        Item item = new Item();
        var register = Item.itemRegistry.getClass()
            .getDeclaredMethod("addObjectRaw", int.class, String.class, Object.class);
        register.setAccessible(true);
        register.invoke(Item.itemRegistry, 32001, "gtnr_contract:wildcard_pattern", item);
        checkOccupiedSlot(item);
        checkPersistence(item);
        checkBatchSelection(item);
        checkBatchLimits();
        checkBatchHistory();
        System.out.println("Wildcard pattern isolation, legacy NBT, empty-slot and batch scale contracts passed");
    }

    private static void checkBatchSelection(Item item) {
        FluidIOComponent feed = FluidIOComponent.empty();
        FluidIOComponent product = FluidIOComponent.empty();
        feed.setAmount(64);
        product.setAmount(128);
        SimpleIOComponent fixed = new SimpleIOComponent(new ItemStack(item), 1);
        PrefixIOComponent empty = PrefixIOComponent.empty();
        WildcardBatchScale batch = new WildcardBatchScale(List.of(feed, fixed, empty), List.of(product));
        batch.setLinked(fixed, false);
        require(!batch.isLinked(empty) && batch.eligibleCount() == 3, "empty rows do not participate");
        require(batch.isLinked(feed) && batch.isLinked(product) && batch.linkedCount() == 2, "linked by default");
        var preview = batch.preview(2);
        require(
            preview.equals(List.of(new WildcardBatchScale.Change(feed, 64, 128), new WildcardBatchScale.Change(product, 128, 256)))
                && feed.getAmount() == 64 && !batch.canUndo(),
            "preview is ordered, read-only and excludes unlinked rows");
        require(batch.scale(2) && batch.scale(16), "multiple scales");
        require(feed.getAmount() == 2048 && product.getAmount() == 4096 && fixed.getAmount() == 1, "fixed quantity");
        batch.toggleAll();
        require(batch.linkedCount() == 3 && !batch.canScale(-2) && !batch.scale(-2), "indivisible row blocks group");
        require(feed.getAmount() == 2048 && product.getAmount() == 4096, "no partial writes on failed division");
        require(batch.undoPreview().get(0).after() == 128 && batch.undo() && batch.undo(), "undo follows original rows");
        require(feed.getAmount() == 64 && product.getAmount() == 128 && !batch.canUndo(), "restored both quantities");
        require(batch.scale(4) && fixed.getAmount() == 4 && batch.undo(), "a fixed item may opt in");
        batch.toggleAll();
        require(batch.linkedCount() == 0 && !batch.canScale(2) && !batch.scale(2), "no linked rows");
    }

    private static void checkBatchLimits() {
        FluidIOComponent first = FluidIOComponent.empty();
        FluidIOComponent last = FluidIOComponent.empty();
        WildcardBatchScale batch = new WildcardBatchScale(List.of(first), List.of(last));
        last.setAmount(Integer.MAX_VALUE / 2);
        require(batch.scale(2) && last.getAmount() == Integer.MAX_VALUE - 1L, "largest double");
        require(!batch.canScale(2) && !batch.scale(2) && first.getAmount() == 288, "overflow blocks all writes");
        require(!batch.preview(2).get(1).valid() && batch.undo(), "failure identifies the row without consuming undo");
        last.setAmount(Long.MAX_VALUE);
        require(!batch.scale(16) && last.getAmount() == Long.MAX_VALUE, "oversized legacy amount cannot wrap");
        last.setAmount(8);
        require(batch.scale(-4) && batch.scale(-2) && last.getAmount() == 1, "exact divisions");
        require(!batch.scale(0) && !batch.scale(3) && !batch.scale(Integer.MIN_VALUE), "only configured factors");
    }

    private static void checkBatchHistory() {
        FluidIOComponent feed = FluidIOComponent.empty();
        FluidIOComponent product = FluidIOComponent.empty();
        List<IWildcardIOComponent> outputs = new ArrayList<>(List.of(product));
        WildcardBatchScale batch = new WildcardBatchScale(List.of(feed), outputs);
        for (int i = 0; i < 33; i++) require(batch.scale(2) && batch.scale(-2), "repeated scaling");
        for (int i = 0; i < 64; i++) require(batch.undo(), "undo capacity");
        require(!batch.undo(), "old history is bounded");
        batch.scale(2);
        batch.setLinked(feed, false);
        batch.scale(4);
        feed.setAmount(11);
        batch.amountEdited(feed);
        require(batch.undo() && !batch.canUndo() && !batch.isLinked(feed), "edits keep newer independent changes");
        require(product.getAmount() == 288 && feed.getAmount() == 11, "undo preserves manual edits");
        batch.scale(2);
        outputs.clear();
        require(!batch.undo() && product.getAmount() == 576, "detached rows cannot be changed by undo");
        batch.forget(product);
        batch.reset();
        require(batch.isLinked(feed) && !batch.canUndo(), "import resets selections and history");
    }

    private static void checkOccupiedSlot(Item item) {
        List<ItemStack> items = new ArrayList<>(List.of(new ItemStack(item, 64)));
        WildcardPatternSlotState state = state(items);
        ICraftingPatternDetails iron = details(pattern(item, "iron"));
        ICraftingPatternDetails copper = details(pattern(item, "copper"));
        ICraftingPatternDetails unmarked = details(new ItemStack(item));
        state.setActivePatternDetails(iron);
        require(state.canAcceptPattern(iron), "the active recipe accepts another batch");
        require(!state.canAcceptPattern(copper), "occupied slots reject a different generated recipe");
        require(!state.canAcceptPattern(unmarked), "occupied slots require a generated identity");
        require(state.getPatternDetails(unmarked) == iron, "occupied slots retain the active recipe");
        items.clear();
        require(state.canAcceptPattern(copper), "empty slots may change recipes");
        require(state.getPatternDetails(unmarked) == unmarked, "empty slots restore the base pattern");
        require(
            state.getActiveGeneratedPatternId()
                .isEmpty(),
            "empty slots release their active identity");
    }

    private static void checkPersistence(Item item) {
        List<ItemStack> items = new ArrayList<>(List.of(new ItemStack(item, 128)));
        ItemStack pattern = pattern(item, "iron");
        ICraftingPatternDetails iron = details(pattern);
        WildcardPatternSlotState state = state(items);
        state.setActivePatternDetails(iron);
        pattern.getTagCompound()
            .setString(WildcardPatternGenerator.KEY_GENERATED_PATTERN_ID, "changed");
        NBTTagCompound saved = new NBTTagCompound();
        saved.setString("hostInventory", "retained");
        require(state.writeToNBT(saved, true) == saved, "state augments the host compound");
        require("retained".equals(saved.getString("hostInventory")), "host inventory tags survive");
        require("iron".equals(saved.getString("WildcardActivePatternId")), "legacy identity key is preserved");
        ItemStack persistedPattern = ItemStack.loadItemStackFromNBT(saved.getCompoundTag("WildcardActivePattern"));
        require(
            "iron".equals(WildcardPatternGenerator.getGeneratedPatternId(persistedPattern)),
            "saved pattern owns a snapshot independent of the caller");
        ICraftingPatternDetails restoredIron = details(persistedPattern);
        WildcardPatternSlotState restored = state(items);
        restored.restoreActivePatternDetails(saved, List.of(restoredIron));
        require(restored.getPatternDetails(null) == restoredIron, "full legacy save restores its selected expansion");
        NBTTagCompound idOnly = new NBTTagCompound();
        idOnly.setString("WildcardActivePatternId", "iron");
        WildcardPatternSlotState legacy = state(items);
        legacy.restoreActivePatternDetails(idOnly, List.of(restoredIron));
        require(legacy.getPatternDetails(null) == restoredIron, "identity-only legacy saves still restore");
        WildcardPatternSlotState second = state(items);
        require(
            second.getActiveGeneratedPatternId()
                .isEmpty(),
            "each slot owns independent active state");
        items.clear();
        restored.writeToNBT(saved, false);
        require(
            !saved.hasKey("WildcardActivePattern") && !saved.hasKey("WildcardActivePatternId"),
            "empty saves remove stale active-pattern tags");
        require("retained".equals(saved.getString("hostInventory")), "clearing state preserves host tags");
        second.restoreActivePatternDetails(idOnly, List.of(restoredIron));
        require(
            second.getActiveGeneratedPatternId()
                .isEmpty(),
            "an empty slot does not revive an old recipe");
    }

    private static WildcardPatternSlotState state(List<ItemStack> items) {
        List<FluidStack> fluids = new ArrayList<>();
        return new WildcardPatternSlotState(null, () -> null, items, fluids, () -> items.isEmpty() && fluids.isEmpty());
    }

    private static ItemStack pattern(Item item, String id) {
        ItemStack stack = new ItemStack(item);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString(WildcardPatternGenerator.KEY_GENERATED_PATTERN_ID, id);
        stack.setTagCompound(tag);
        return stack;
    }

    private static ICraftingPatternDetails details(ItemStack pattern) {
        return (ICraftingPatternDetails) Proxy.newProxyInstance(
            WildcardPatternStateContracts.class.getClassLoader(),
            new Class<?>[] { ICraftingPatternDetails.class },
            (proxy, method, arguments) -> {
                if (method.getName()
                    .equals("getPattern")) return pattern;
                throw new UnsupportedOperationException(method.getName());
            });
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
