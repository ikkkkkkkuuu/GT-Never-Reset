package com.xyp.gtneverreset.common.me.wildcard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;

import com.xyp.gtneverreset.common.item.items.WildcardPatternItem;
import com.xyp.gtneverreset.common.me.CircuitPatternCodec;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.me.wildcard.model.IWildcardFilterComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.IWildcardIOComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.WildcardExpansion;
import com.xyp.gtneverreset.common.me.wildcard.model.WildcardMigration;
import com.xyp.gtneverreset.common.me.wildcard.model.WildcardModelState;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEItemStack;

public final class WildcardPatternGenerator {

    private static final String KEY_WILDCARD = "WildcardPattern";
    private static final String KEY_SELECTED_MATERIAL = "WildcardSelectedMaterial";
    public static final String KEY_GENERATED_PATTERN_ID = "WildcardGeneratedPatternId";

    /** Client tooltip results retain no live stacks and are capped even before weak keys are collected. */
    private static final Map<ItemStack, WildcardPatternCache<Integer>> COUNT_CACHE = new WeakHashMap<>();

    public static boolean isWildcardPattern(ItemStack stack) {
        return stack != null
            && (stack.getItem() instanceof WildcardPatternItem || stack.hasTagCompound() && stack.getTagCompound()
                .getBoolean(KEY_WILDCARD));
    }

    /** 标记为通配样板并确保新模型 NBT 已初始化（含旧存档迁移）。 */
    public static void markAsWildcard(ItemStack stack) {
        if (stack == null) return;
        NBTTagCompound tag = getOrCreateTag(stack);
        tag.setBoolean(KEY_WILDCARD, true);
        WildcardMigration.migrateIfNeeded(stack);
        WildcardModelState.ensureInitialized(stack);
    }

    public static ICraftingPatternDetails getDetailsForItem(ItemStack stack, World world) {
        if (!isWildcardPattern(stack)) {
            return null;
        }
        markAsWildcard(stack);
        if (isGeneratedPattern(stack)) {
            return createDetailForCurrentStack(stack, world);
        }
        return getDisplayDetails(stack);
    }

    /**
     * 展开全部具体样板 - AE2 mixin 调用此方法拿到多个配方。
     */
    public static List<ICraftingPatternDetails> generateAllDetails(ItemStack stack, World world) {
        if (!isWildcardPattern(stack)) {
            return Collections.emptyList();
        }
        markAsWildcard(stack);

        List<IWildcardIOComponent> inputs = WildcardModelState.getInputs(stack);
        List<IWildcardIOComponent> outputs = WildcardModelState.getOutputs(stack);
        List<IWildcardFilterComponent> filters = WildcardModelState.getFilters(stack);

        List<ICraftingPatternDetails> result = new ArrayList<>();
        for (WildcardExpansion.Expanded expanded : WildcardExpansion
            .expand(inputs, outputs, filters, PatternRecipeMap.name(stack))) {
            ItemStack generated = createPatternStack(stack, expanded.materialName, expanded.inputs, expanded.outputs);
            if (generated == null) {
                continue;
            }
            ICraftingPatternDetails detail = createDetailForCurrentStack(generated, world);
            if (detail != null) {
                result.add(detail);
            }
        }
        result.sort(Comparator.comparing(details -> getPatternIdentity(details == null ? null : details.getPattern())));
        WildcardModelState.setExpandedCount(stack, result.size());
        return result;
    }

    /** 统计展开数量（tooltip 用）。 */
    public static int countActualPatternsAfterExclude(ItemStack stack) {
        if (!isWildcardPattern(stack)) {
            return 0;
        }
        markAsWildcard(stack);
        WildcardPatternCache<Integer> cache = COUNT_CACHE.get(stack);
        if (cache == null) {
            if (COUNT_CACHE.size() >= 128) COUNT_CACHE.clear();
            cache = new WildcardPatternCache<>();
            COUNT_CACHE.put(stack, cache);
        }
        return cache.get(
            stack,
            null,
            () -> WildcardExpansion.countExpanded(
                WildcardModelState.getInputs(stack),
                WildcardModelState.getOutputs(stack),
                WildcardModelState.getFilters(stack),
                PatternRecipeMap.name(stack)));
    }

    public static ICraftingPatternDetails createDetailForCurrentStack(ItemStack stack, World world) {
        try {
            return new WildcardPatternDetails(stack, world);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    public static ItemStack getOutputForItem(ItemStack stack, World world) {
        if (!isWildcardPattern(stack)) {
            return null;
        }
        markAsWildcard(stack);
        if (isGeneratedPattern(stack)) {
            ItemStack generatedOutput = getFirstCondensedOutput(createDetailForCurrentStack(stack, world));
            if (generatedOutput != null) {
                return generatedOutput;
            }
        }
        return getRepresentativeOutput(stack);
    }

    public static ItemStack getRepresentativeInput(ItemStack stack) {
        return firstDisplayStack(WildcardModelState.getInputs(stack), stack);
    }

    public static ItemStack getRepresentativeOutput(ItemStack stack) {
        return firstDisplayStack(WildcardModelState.getOutputs(stack), stack);
    }

    public static boolean isGeneratedPattern(ItemStack stack) {
        return !getGeneratedPatternId(stack).isEmpty();
    }

    public static String getGeneratedPatternId(ItemStack stack) {
        NBTTagCompound tag = stack == null ? null : stack.getTagCompound();
        String id = tag == null ? "" : tag.getString(KEY_GENERATED_PATTERN_ID);
        if (id.isEmpty()) return id;
        // Identical consumables can use different tool configurations; AE must retain both crafting options.
        if (tag.hasKey(CircuitPatternCodec.CIRCUIT)) id += "|circuit=" + tag.getTag(CircuitPatternCodec.CIRCUIT);
        if (tag.hasKey(CircuitPatternCodec.MOLDS)) id += "|molds=" + tag.getTag(CircuitPatternCodec.MOLDS);
        if (tag.hasKey(PatternRecipeMap.KEY)) id += "|recipeMap=" + tag.getTag(PatternRecipeMap.KEY);
        return id;
    }

    public static String getPatternIdentity(ItemStack stack) {
        String generatedId = getGeneratedPatternId(stack);
        if (!generatedId.isEmpty()) {
            return generatedId;
        }
        return getStackFingerprint(stack);
    }

    /** The saved ID contains tag hashes. Equal IDs still need an exact comparison of the generated recipe. */
    public static boolean samePattern(ItemStack left, ItemStack right) {
        if (left == right) return true;
        if (left == null || right == null || !left.isItemEqual(right)) return false;
        String id = getGeneratedPatternId(left);
        if (id.isEmpty()) return ItemStack.areItemStackTagsEqual(left, right);
        if (!id.equals(getGeneratedPatternId(right))) return false;
        NBTTagCompound a = left.getTagCompound();
        NBTTagCompound b = right.getTagCompound();
        return Objects.equals(a.getTag("in"), b.getTag("in")) && Objects.equals(a.getTag("out"), b.getTag("out"))
            && a.getBoolean("substitute") == b.getBoolean("substitute")
            && a.getBoolean("beSubstitute") == b.getBoolean("beSubstitute");
    }

    private static ICraftingPatternDetails getDisplayDetails(ItemStack stack) {
        return new WildcardPreviewPatternDetails(stack, getRepresentativeInput(stack), getRepresentativeOutput(stack));
    }

    private static ItemStack firstDisplayStack(List<IWildcardIOComponent> components, ItemStack fallbackStack) {
        if (components != null) {
            for (IWildcardIOComponent component : components) {
                if (component == null || component.isEmpty()) {
                    continue;
                }
                ItemStack display = component.getDisplayStack();
                if (display != null) {
                    return display;
                }
            }
        }
        if (fallbackStack == null) {
            return null;
        }
        ItemStack fallback = fallbackStack.copy();
        fallback.stackSize = 1;
        return fallback;
    }

    private static ItemStack getFirstCondensedOutput(ICraftingPatternDetails details) {
        IAEItemStack[] outputs = details == null ? null : details.getCondensedOutputs();
        if (outputs == null || outputs.length == 0 || outputs[0] == null) {
            return null;
        }
        ItemStack output = outputs[0].getItemStack();
        return output == null ? null : output.copy();
    }

    /**
     * 用输入/输出 stack 列表构建具体 AE2 加工样板物品（多槽）。
     */
    private static ItemStack createPatternStack(ItemStack template, String materialName, List<ItemStack> inputs,
        List<ItemStack> outputs) {
        if ((inputs == null || inputs.isEmpty()) && (outputs == null || outputs.isEmpty())) {
            return null;
        }
        inputs = inputs == null ? Collections.emptyList() : inputs;
        outputs = outputs == null ? Collections.emptyList() : outputs;

        NBTTagList inputList = buildPatternList(inputs);
        NBTTagList outputList = buildPatternList(outputs);

        ItemStack result = template.copy();
        NBTTagCompound resultTag = getOrCreateTag(result);
        resultTag.setTag("in", inputList);
        resultTag.setTag("out", outputList);
        resultTag.setString(KEY_SELECTED_MATERIAL, materialName);
        resultTag.setString(KEY_GENERATED_PATTERN_ID, buildGeneratedPatternId(materialName, inputs, outputs));
        resultTag.setBoolean("crafting", false);
        resultTag.removeTag("InvalidPattern");
        return result;
    }

    /** 构建 AE2 样板槽位 NBT 列表。空列表补一个占位空标签。 */
    private static NBTTagList buildPatternList(List<ItemStack> stacks) {
        NBTTagList list = new NBTTagList();
        if (stacks == null || stacks.isEmpty()) {
            list.appendTag(new NBTTagCompound());
            return list;
        }
        for (ItemStack stack : stacks) {
            if (stack == null) {
                list.appendTag(new NBTTagCompound());
                continue;
            }
            NBTTagCompound slotTag = new NBTTagCompound();
            stack.writeToNBT(slotTag);
            int count = Math.max(1, stack.stackSize);
            slotTag.setInteger("Count", count);
            slotTag.setLong("Cnt", count);
            list.appendTag(slotTag);
        }
        return list;
    }

    private static String buildGeneratedPatternId(String materialName, List<ItemStack> inputs,
        List<ItemStack> outputs) {
        StringBuilder builder = new StringBuilder(sanitizeIdentityPart(materialName)).append('|');
        for (ItemStack stack : inputs) {
            builder.append(getStackFingerprint(stack))
                .append('+');
        }
        builder.append("->");
        for (ItemStack stack : outputs) {
            builder.append(getStackFingerprint(stack))
                .append('+');
        }
        return builder.toString();
    }

    private static String sanitizeIdentityPart(String value) {
        return value == null ? ""
            : value.replace("\\", "\\\\")
                .replace("|", "\\|")
                .replace("->", "-\\>");
    }

    private static String getStackFingerprint(ItemStack stack) {
        if (stack == null) {
            return "empty";
        }
        String itemName = String.valueOf(Item.itemRegistry.getNameForObject(stack.getItem()));
        if (itemName == null || itemName.isEmpty() || "null".equals(itemName)) {
            itemName = stack.getItem() == null ? "null"
                : stack.getItem()
                    .getClass()
                    .getName();
        }
        NBTTagCompound tag = stack.getTagCompound();
        return itemName + "@"
            + stack.getItemDamage()
            + "x"
            + Math.max(1, stack.stackSize)
            + "#"
            + (tag == null ? "" : Integer.toHexString(tag.hashCode()));
    }

    private static NBTTagCompound getOrCreateTag(ItemStack stack) {
        if (stack.getTagCompound() == null) {
            stack.setTagCompound(new NBTTagCompound());
        }
        return stack.getTagCompound();
    }
}
