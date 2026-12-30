package com.xyp.gtneverreset.mixins.late.appliedenergistics2.fluid;

import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.xyp.gtneverreset.common.me.FluidSubstitution;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEStack;
import appeng.crafting.v2.CraftingRequest;
import appeng.crafting.v2.resolvers.CraftableItemResolver.CraftFromPatternTask;

@Mixin(value = CraftFromPatternTask.class, remap = false)
public abstract class FluidCraftingTaskMixin {

    @Shadow
    @Final
    public ICraftingPatternDetails pattern;

    // A complex recipe may also contain a reusable tool. Only the event simulation needs the filled container.
    @WrapOperation(
        method = "calculateOneStep",
        at = @At(
            value = "INVOKE",
            target = "Lappeng/crafting/v2/CraftingRequest;getOneResolvedType()Lappeng/api/storage/data/IAEStack;"),
        require = 1)
    private IAEStack<?> gtnr$simulateFluidIngredient(CraftingRequest request, Operation<IAEStack<?>> original,
        @Local(name = "slot") int slot) {
        if (request.stack instanceof IAEFluidStack && FluidSubstitution.hasFluids(pattern)
            && pattern.getAEInputs()[slot] instanceof IAEFluidStack expected
            && FluidSubstitution.matches(expected, request.stack)) return pattern.getInputs()[slot];
        return original.call(request);
    }

    @Inject(
        method = "isValidSubstitute(Lappeng/api/storage/data/IAEStack;Lappeng/api/storage/data/IAEStack;Lnet/minecraft/world/World;I)Z",
        at = @At("HEAD"),
        cancellable = true,
        require = 1)
    private void gtnr$validateFluidCandidate(IAEStack<?> reference, IAEStack<?> candidate, World world, int slot,
        CallbackInfoReturnable<Boolean> cir) {
        if ((reference instanceof IAEFluidStack || candidate instanceof IAEFluidStack)
            && FluidSubstitution.hasFluids(pattern)) {
            cir.setReturnValue(pattern.isValidItemForSlot(slot, candidate, world));
        }
    }
}
