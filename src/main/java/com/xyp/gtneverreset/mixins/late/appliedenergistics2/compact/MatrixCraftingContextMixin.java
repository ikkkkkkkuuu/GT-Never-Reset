package com.xyp.gtneverreset.mixins.late.appliedenergistics2.compact;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xyp.gtneverreset.common.crafting.CraftingByproductInventory;
import com.xyp.gtneverreset.common.me.DireCraftingPatternDetails;

import appeng.crafting.MECraftingInventory;
import appeng.crafting.v2.CraftingContext;
import appeng.crafting.v2.resolvers.CraftableItemResolver.CraftFromPatternTask;
import appeng.crafting.v2.resolvers.CraftingTask;
import appeng.crafting.v2.resolvers.CraftingTask.State;
import appeng.crafting.v2.resolvers.CraftingTask.StepOutput;

@Mixin(value = CraftingContext.class, remap = false)
public abstract class MatrixCraftingContextMixin {

    @WrapOperation(
        method = "<init>",
        at = @At(value = "NEW", target = "()Lappeng/crafting/MECraftingInventory;"),
        require = 1)
    private MECraftingInventory gtnr$createByproductInventory(Operation<MECraftingInventory> original) {
        return new CraftingByproductInventory();
    }

    /** Replenish the current recipe's queued attempt when a craft actually fulfilled part of the request. */
    @WrapOperation(
        method = "doWork",
        at = @At(
            value = "INVOKE",
            target = "Lappeng/crafting/v2/resolvers/CraftingTask;calculateOneStep(Lappeng/crafting/v2/CraftingContext;)Lappeng/crafting/v2/resolvers/CraftingTask$StepOutput;"),
        require = 1)
    private StepOutput gtnr$continueMatrixCrafting(CraftingTask task, CraftingContext context,
        Operation<StepOutput> original) {
        StepOutput output = original.call(task, context);
        if (!(task instanceof CraftFromPatternTask craft) || !craft.isComplex
            || !(craft.pattern instanceof DireCraftingPatternDetails)
            || craft.getState() != State.SUCCESS
            || craft.getTotalCraftsDone() == 0
            || craft.request.remainingToProcess <= 1) {
            return output;
        }

        List<CraftingTask> resolvers = context.getLiveRequest(craft.request).resolvers;
        if (!resolvers.isEmpty() && resolvers.get(resolvers.size() - 1) instanceof CraftFromPatternTask next
            && next.pattern == craft.pattern
            && next.priority == craft.priority
            && next.allowSimulation == craft.allowSimulation) {
            // Keep the same priority and simulation phase. If the recipe stops making progress,
            // AE will exhaust these attempts and proceed to its usual alternative resolvers.
            resolvers.add(
                new CraftFromPatternTask(craft.request, craft.pattern, craft.priority, craft.allowSimulation, true));
        }
        return output;
    }
}
