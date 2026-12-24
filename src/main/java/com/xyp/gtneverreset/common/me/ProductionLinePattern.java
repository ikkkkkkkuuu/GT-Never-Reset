package com.xyp.gtneverreset.common.me;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import com.glodblock.github.loader.ItemAndBlockHolder;
import com.glodblock.github.util.FluidPatternDetails;
import com.google.common.hash.Hashing;
import com.xyp.gtneverreset.common.crafting.line.LineMaterial;
import com.xyp.gtneverreset.common.crafting.line.LinePlan;
import com.xyp.gtneverreset.compat.ae2fc.FluidDropCompat;

import appeng.api.AEApi;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;

public final class ProductionLinePattern {

    public static final int MAX_FILTER_LENGTH = 2048;
    private static final String LINE_TAG = "gtnrFilteredLine";
    private static final Map<LinePlan, String> IDENTITIES = Collections.synchronizedMap(new WeakHashMap<>());

    private ProductionLinePattern() {}

    public static boolean isPattern(ItemStack stack) {
        if (stack == null || stack.stackSize <= 0) return false;
        var definitions = AEApi.instance()
            .definitions();
        return definitions.materials()
            .blankPattern()
            .isSameAs(stack)
            || definitions.items()
                .encodedPattern()
                .isSameAs(stack)
            || stack.getItem() == ItemAndBlockHolder.PATTERN;
    }

    public static boolean write(EntityPlayer player, LinePlan plan) {
        var inventory = player.inventory;
        var blank = AEApi.instance()
            .definitions()
            .materials()
            .blankPattern();
        for (int i = 0; i < inventory.mainInventory.length; i++) {
            ItemStack stack = inventory.mainInventory[i];
            if (stack == null || stack.stackSize <= 0 || !blank.isSameAs(stack)) continue;
            int slot = stack.stackSize == 1 ? i : inventory.getFirstEmptyStack();
            if (slot < 0) return false;
            ItemStack pattern = encode(plan, "", "", player.getDisplayName());
            if (pattern == null) return false;
            inventory.decrStackSize(i, 1);
            inventory.setInventorySlotContents(slot, pattern);
            inventory.markDirty();
            return true;
        }
        return false;
    }

    public static ItemStack encode(LinePlan plan) {
        return encode(plan, "", "", "");
    }

    public static ItemStack encode(LinePlan plan, String items, String fluids, String author) {
        var outputs = selectedOutputs(plan, items, fluids);
        if (outputs.isEmpty()) return null;
        ItemStack encoded;
        if (plan.inputs.keySet()
            .stream()
            .anyMatch(LineMaterial::fluid)
            || outputs.keySet()
                .stream()
                .anyMatch(LineMaterial::fluid)) {
            FluidPatternDetails details = new FluidPatternDetails(new ItemStack(ItemAndBlockHolder.PATTERN));
            if (!details.setInputs(stacks(plan.inputs)) || !details.setOutputs(stacks(outputs))) return null;
            details.setCanBeSubstitute(0);
            encoded = details.writeToStack();
        } else {
            encoded = AEApi.instance()
                .definitions()
                .items()
                .encodedPattern()
                .maybeStack(1)
                .get();
            NBTTagCompound tag = new NBTTagCompound();
            tag.setTag("in", items(plan.inputs));
            tag.setTag("out", items(outputs));
            tag.setBoolean("crafting", false);
            tag.setBoolean("substitute", false);
            tag.setBoolean("beSubstitute", false);
            encoded.setTagCompound(tag);
        }
        var tag = encoded.getTagCompound();
        if (author != null && !author.isEmpty()) tag.setString("author", author);
        if (outputs.size() < plan.outputs.size()) tag.setString(LINE_TAG, identity(plan));
        return encoded;
    }

    // Partial outputs alone cannot distinguish two lines with the same inputs and primary product.
    private static String identity(LinePlan plan) {
        return IDENTITIES.computeIfAbsent(
            plan,
            p -> Hashing.sha256()
                .hashString(p.exportCode(), StandardCharsets.UTF_8)
                .toString());
    }

    public static Map<LineMaterial, Long> selectedOutputs(LinePlan plan, String items, String fluids) {
        if (plan == null || !plan.executable()
            || plan.inputs.isEmpty()
            || plan.outputs.isEmpty()
            || items == null
            || fluids == null
            || items.length() > MAX_FILTER_LENGTH
            || fluids.length() > MAX_FILTER_LENGTH) return Map.of();
        if (items.isBlank() && fluids.isBlank()) return plan.outputs;
        List<LineMaterial> solids = new ArrayList<>(), liquids = new ArrayList<>();
        for (var material : plan.outputs.keySet()) (material.fluid() ? liquids : solids).add(material);
        Map<LineMaterial, Long> selected = new LinkedHashMap<>();
        if (!select(items.trim(), solids, plan, selected) || !select(fluids.trim(), liquids, plan, selected))
            return Map.of();
        return selected;
    }

    private static boolean select(String filter, List<LineMaterial> keys, LinePlan plan,
        Map<LineMaterial, Long> selected) {
        if (filter.isEmpty()) {
            for (var key : keys) selected.put(key, plan.outputs.get(key));
            return true;
        }
        if (filter.equals("0")) return true;
        for (String token : filter.split(",", -1)) {
            String range = token.trim();
            int dash = range.indexOf('-');
            int first = index(
                dash < 0 ? range
                    : range.substring(0, dash)
                        .trim(),
                keys.size());
            int last = dash < 0 ? first
                : index(
                    range.substring(dash + 1)
                        .trim(),
                    keys.size());
            if (first < 1 || last < first) return false;
            for (int i = first - 1; i < last; i++) {
                var key = keys.get(i);
                if (selected.put(key, plan.outputs.get(key)) != null) return false;
            }
        }
        return true;
    }

    private static int index(String text, int limit) {
        if (text.isEmpty() || text.charAt(0) == '0') return -1;
        int n = 0;
        for (int i = 0; i < text.length(); i++) {
            int digit = text.charAt(i) - '0';
            if (digit < 0 || digit > 9 || n > (Integer.MAX_VALUE - digit) / 10) return -1;
            n = n * 10 + digit;
            if (n > limit) return -1;
        }
        return n;
    }

    private static NBTTagList items(Map<LineMaterial, Long> materials) {
        NBTTagList result = new NBTTagList();
        for (var stack : stacks(materials)) {
            NBTTagCompound tag = new NBTTagCompound();
            stack.writeToNBT(tag);
            result.appendTag(tag);
        }
        return result;
    }

    private static IAEStack<?>[] stacks(Map<LineMaterial, Long> materials) {
        IAEStack<?>[] stacks = new IAEStack<?>[materials.size()];
        int i = 0;
        for (var entry : materials.entrySet()) {
            LineMaterial material = entry.getKey();
            IAEStack<?> stack = material.fluid() ? AEFluidStack.create(material.fluidStack())
                : AEItemStack.create(material.itemStack());
            stack.setStackSize(entry.getValue());
            stacks[i++] = stack;
        }
        return stacks;
    }

    public static boolean matches(ICraftingPatternDetails pattern, LinePlan plan) {
        if (pattern == null) return true;
        if (plan == null || plan.inputs.isEmpty()
            || pattern.isCraftable()
            || !matches(pattern.getCondensedAEInputs(), plan.inputs, false)) return false;
        ItemStack stack = pattern.getPattern();
        NBTTagCompound tag = stack == null ? null : stack.getTagCompound();
        boolean filtered = tag != null && tag.hasKey(LINE_TAG);
        if (filtered && !identity(plan).equals(tag.getString(LINE_TAG))) return false;
        return matches(pattern.getCondensedAEOutputs(), plan.outputs, filtered);
    }

    private static boolean matches(IAEStack<?>[] stacks, Map<LineMaterial, Long> materials, boolean filtered) {
        if (stacks == null || stacks.length == 0
            || stacks.length > materials.size()
            || !filtered && stacks.length != materials.size()) return false;
        Map<LineMaterial, Long> remaining = new HashMap<>(materials);
        for (var stack : stacks) {
            if (stack == null) return false;
            LineMaterial material;
            if (stack instanceof IAEFluidStack fluid) material = LineMaterial.of(fluid.getFluidStack());
            else if (stack instanceof IAEItemStack item) {
                ItemStack stored = item.getItemStack();
                if (FluidDropCompat.isFluidDrop(stored)) {
                    var fluid = FluidDropCompat.getFluidStack(stored);
                    if (fluid == null) return false;
                    material = LineMaterial.of(fluid);
                } else material = LineMaterial.of(stored);
            } else return false;
            if (material == null || !remaining.remove(material, stack.getStackSize())) return false;
        }
        return filtered || remaining.isEmpty();
    }
}
