package com.xyp.gtneverreset.mixins.late.appliedenergistics2;

import java.util.Collection;
import java.util.Iterator;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xyp.gtneverreset.common.crafting.CraftingFuzzySearch;

import appeng.api.config.FuzzyMode;
import appeng.api.storage.data.IAEStack;
import appeng.crafting.MECraftingInventory;
import appeng.crafting.v2.resolvers.CraftingTask;
import appeng.crafting.v2.resolvers.ExtractItemResolver.ExtractItemTask;

@Mixin(value = ExtractItemTask.class, remap = false)
public abstract class ExtractItemTaskMixin {

    @WrapOperation(
        method = "extractFuzzy",
        at = @At(
            value = "INVOKE",
            target = "Lappeng/crafting/MECraftingInventory;findFuzzy(Lappeng/api/storage/data/IAEStack;Lappeng/api/config/FuzzyMode;)Ljava/util/Collection;"),
        require = 1,
        allow = 1)
    private Collection<?> gtnr$findFuzzyForExtraction(MECraftingInventory inventory, IAEStack<?> filter, FuzzyMode mode,
        Operation<Collection<?>> original) {
        boolean wasActive = CraftingFuzzySearch.enter();
        try {
            return original.call(inventory, filter, mode);
        } finally {
            CraftingFuzzySearch.leave(wasActive);
        }
    }

    @WrapOperation(
        method = "extractFuzzy",
        at = @At(value = "INVOKE", target = "Ljava/util/Iterator;hasNext()Z"),
        require = 1,
        allow = 1)
    private boolean gtnr$needsAnotherCandidate(Iterator<?> candidates, Operation<Boolean> original) {
        return ((CraftingTask) (Object) this).request.remainingToProcess > 0 && original.call(candidates);
    }
}
