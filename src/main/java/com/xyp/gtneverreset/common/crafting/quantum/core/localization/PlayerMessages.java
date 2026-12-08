package com.xyp.gtneverreset.common.crafting.quantum.core.localization;

public enum PlayerMessages {

    CraftingNoPlan,
    CraftingNoNetOutput,
    CraftingTooLong,
    CraftingMissingIngredient,
    CraftingAmountOverflow,
    CraftingPlanUnbalanced,
    CraftingReplayLimit,
    CraftingRecipeStalled,
    CraftingShortageResolutionLimit;

    public String getTranslationKey() {
        switch (this) {
            case CraftingNoNetOutput:
                // #tr gtnr.quantum_crafting.message.crafting_no_net_output
                // # Patterns cannot yield a net output. Check cycles and missing external inputs.
                // # zh_CN 样板无法净产出请求物品，请检查循环样板及缺少的外部输入。
                return "gtnr.quantum_crafting.message.crafting_no_net_output";
            case CraftingTooLong:
                // #tr gtnr.quantum_crafting.message.crafting_too_long
                // # Calculation timed out. Request fewer items or raise the server calculation limit.
                // # zh_CN 合成计算超时，请减少请求数量或调高服务器计算时限。
                return "gtnr.quantum_crafting.message.crafting_too_long";
            case CraftingMissingIngredient:
                // #tr gtnr.quantum_crafting.message.crafting_missing_ingredient
                // # An ingredient of the quantum crafting plan could not be crafted or found.
                // # zh_CN 量子合成计划中有原料既无法合成也无法找到。
                return "gtnr.quantum_crafting.message.crafting_missing_ingredient";
            case CraftingAmountOverflow:
                // #tr gtnr.quantum_crafting.message.crafting_amount_overflow
                // # Required item count exceeds the game's counting limit. Request a smaller amount.
                // # zh_CN 某项原料所需数量超出了游戏计数上限，请减少合成数量。
                return "gtnr.quantum_crafting.message.crafting_amount_overflow";
            case CraftingPlanUnbalanced:
                // #tr gtnr.quantum_crafting.message.crafting_plan_unbalanced
                // # Recursive patterns cannot produce more than they consume. Check your loop patterns.
                // # zh_CN 循环配方无法净产出：样板产出小于自身消耗，请检查循环样板。
                return "gtnr.quantum_crafting.message.crafting_plan_unbalanced";
            case CraftingReplayLimit:
                // #tr gtnr.quantum_crafting.message.crafting_replay_limit
                // # Too many crafting steps to verify this request. Request a smaller amount.
                // # zh_CN 合成步骤过于复杂，超出校验上限，请减少下单数量。
                return "gtnr.quantum_crafting.message.crafting_replay_limit";
            case CraftingRecipeStalled:
                // #tr gtnr.quantum_crafting.message.crafting_recipe_stalled
                // # Crafting deadlock detected: a step waits on an ingredient that can never be made. Check circular
                // dependencies.
                // # zh_CN 检测到合成死锁：某个步骤会一直等待无法产出的原料，请检查循环依赖。
                return "gtnr.quantum_crafting.message.crafting_recipe_stalled";
            case CraftingShortageResolutionLimit:
                // #tr gtnr.quantum_crafting.message.crafting_shortage_resolution_limit
                // # Missing-ingredient chain is too complex to list completely. Request a smaller amount.
                // # zh_CN 缺料链路过于复杂，无法列出全部缺口，请减少下单数量。
                return "gtnr.quantum_crafting.message.crafting_shortage_resolution_limit";
            default:
                // #tr gtnr.quantum_crafting.message.crafting_no_plan
                // # Quantum crafting could not produce a plan.
                // # zh_CN 量子合成计算未能生成计划。
                return "gtnr.quantum_crafting.message.crafting_no_plan";
        }
    }
}
