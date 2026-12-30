package com.xyp.gtneverreset.common.me.wildcard.model;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.me.CircuitPatternMolds;
import com.xyp.gtneverreset.common.me.wildcard.model.io.FluidIOComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.io.PrefixIOComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.io.SimpleIOComponent;

import gregtech.api.enums.OrePrefixes;
import gregtech.api.recipe.RecipeMaps;

public final class WildcardExpansion {

    /**
     * 展开全部样板。
     *
     * @param inputs  输入组件
     * @param outputs 输出组件
     * @param filters 过滤组件（AND）
     * @return 每个通过过滤且输入输出都能生成的材料对应一个 Expanded
     */
    public static List<Expanded> expand(List<IWildcardIOComponent> inputs, List<IWildcardIOComponent> outputs,
        List<IWildcardFilterComponent> filters) {
        return expand(inputs, outputs, filters, null);
    }

    public static List<Expanded> expand(List<IWildcardIOComponent> inputs, List<IWildcardIOComponent> outputs,
        List<IWildcardFilterComponent> filters, String recipeMap) {
        List<Expanded> result = new ArrayList<>();
        collect(inputs, outputs, filters, recipeMap, result);
        return result;
    }

    public static int countExpanded(List<IWildcardIOComponent> inputs, List<IWildcardIOComponent> outputs,
        List<IWildcardFilterComponent> filters) {
        return countExpanded(inputs, outputs, filters, null);
    }

    public static int countExpanded(List<IWildcardIOComponent> inputs, List<IWildcardIOComponent> outputs,
        List<IWildcardFilterComponent> filters, String recipeMap) {
        return collect(inputs, outputs, filters, recipeMap, null);
    }

    /** Preview, tooltip and AE must agree even when material forms exist without a matching recipe. */
    private static int collect(List<IWildcardIOComponent> inputs, List<IWildcardIOComponent> outputs,
        List<IWildcardFilterComponent> filters, String recipeMap, List<Expanded> result) {
        if (!hasNonEmpty(inputs) || !hasNonEmpty(outputs)) return 0;
        boolean variable = hasMaterialForm(inputs) || hasMaterialForm(outputs);
        int die = extruderDieIndex(inputs, outputs, recipeMap);
        int count = 0;
        for (String name : WildcardMaterials.expandableMaterialNames()) {
            if (!variable && !WildcardMaterials.isRealMaterial(WildcardMaterials.findByName(name))) continue;
            if (!passesFilters(name, filters)) continue;
            if (result == null && die < 0) {
                if (!canApplyAll(inputs, name) || !canApplyAll(outputs, name)) continue;
            } else {
                List<ItemStack> in = applyAll(inputs, name);
                if (in == null) continue;
                List<ItemStack> out = applyAll(outputs, name);
                if (out == null) continue;
                if (die >= 0 && !CircuitPatternMolds.matchesExtrusion(in.get(1 - die), in.get(die), out.get(0)))
                    continue;
                if (result != null) result.add(new Expanded(name, variable, in, out));
            }
            count++;
            // A fully fixed recipe is identical for every material. Keep its first eligible legacy identity.
            if (!variable) break;
        }
        return count;
    }

    /** Limit recipe validation to explicit ingot + die templates. Shared supplies may complete other patterns. */
    private static int extruderDieIndex(List<IWildcardIOComponent> inputs, List<IWildcardIOComponent> outputs,
        String recipeMap) {
        if (recipeMap == null || !recipeMap.equals(RecipeMaps.extruderRecipes.unlocalizedName)) return -1;
        // Like applyAll, ignore unfinished editor rows when locating the die in the generated stacks.
        var in = populated(inputs);
        var out = populated(outputs);
        if (in.size() != 2 || out.size() != 1 || !(out.get(0) instanceof PrefixIOComponent)) return -1;
        for (int i = 0; i < 2; i++) {
            if (in.get(i) instanceof SimpleIOComponent tool && in.get(1 - i) instanceof PrefixIOComponent feed
                && feed.getPrefix() == OrePrefixes.ingot
                && CircuitPatternMolds.isExtruderDie(tool.getStack())) return i;
        }
        return -1;
    }

    private static List<IWildcardIOComponent> populated(List<IWildcardIOComponent> components) {
        return components.stream()
            .filter(component -> component != null && !component.isEmpty())
            .toList();
    }

    /** Uses the same stack validity checks as expansion, including unavailable forms and fluids. */
    private static boolean canApplyAll(List<IWildcardIOComponent> components, String materialName) {
        for (IWildcardIOComponent component : components) {
            if (component == null || component.isEmpty()) continue;
            ItemStack stack = component.apply(materialName);
            if (stack == null || stack.getItem() == null) return false;
        }
        return true;
    }

    private static boolean passesFilters(String materialName, List<IWildcardFilterComponent> filters) {
        if (filters == null || filters.isEmpty()) return true;
        for (IWildcardFilterComponent filter : filters) {
            if (filter != null && !filter.test(materialName)) return false;
        }
        return true;
    }

    /**
     * 把所有非空组件套上材料生成 stack；任一非空组件产出 null 则返回 null（跳过材料）。
     * 空组件被忽略。
     */
    private static List<ItemStack> applyAll(List<IWildcardIOComponent> components, String materialName) {
        List<ItemStack> stacks = new ArrayList<>();
        for (IWildcardIOComponent component : components) {
            if (component == null || component.isEmpty()) continue;
            ItemStack stack = component.apply(materialName);
            if (stack == null || stack.getItem() == null) return null;
            stacks.add(stack);
        }
        return stacks;
    }

    private static boolean hasNonEmpty(List<IWildcardIOComponent> components) {
        if (components == null) return false;
        for (IWildcardIOComponent component : components) {
            if (component != null && !component.isEmpty()) return true;
        }
        return false;
    }

    private static boolean hasMaterialForm(List<IWildcardIOComponent> components) {
        for (IWildcardIOComponent component : components) {
            if (component != null && !component.isEmpty()
                && (component instanceof PrefixIOComponent || component instanceof FluidIOComponent)) return true;
        }
        return false;
    }

    /** 单个展开结果：一个材料 → 输入列表 + 输出列表。 */
    public static final class Expanded {

        public final String materialName;
        public final boolean materialBased;
        public final List<ItemStack> inputs;
        public final List<ItemStack> outputs;

        Expanded(String materialName, boolean materialBased, List<ItemStack> inputs, List<ItemStack> outputs) {
            this.materialName = materialName;
            this.materialBased = materialBased;
            this.inputs = inputs;
            this.outputs = outputs;
        }
    }
}
