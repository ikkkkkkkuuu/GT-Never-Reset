package com.xyp.gtneverreset.mixins.late.gregtech;

import static gregtech.api.util.GTUtility.validMTEList;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.xyp.gtneverreset.common.machine.hatch.SuperAdvancedMEInputBus;
import com.xyp.gtneverreset.common.machine.hatch.SuperAdvancedMEInputHatch;

import gregtech.api.logic.ProcessingLogic;
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gregtech.api.metatileentity.implementations.MTEHatchInputBus;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.util.GTUtility.ItemId;

@Mixin(value = MTEMultiBlockBase.class, remap = false)
public abstract class MEInputCatalystsMixin {

    @Shadow
    public ArrayList<MTEHatchInput> mInputHatches;

    @Inject(method = "getStoredInputsForColor", at = @At("RETURN"))
    private void gtneverreset$appendMergedCatalysts(Optional<Byte> color,
        CallbackInfoReturnable<ArrayList<ItemStack>> cir) {
        gtneverreset$appendHatchCatalysts(cir.getReturnValue(), color);
    }

    // Input separation gathers each bus directly, including a pass for recipes without a bus.
    @WrapOperation(
        method = "doCheckRecipe",
        slice = @Slice(
            from = @At(
                value = "INVOKE",
                target = "Lgregtech/api/metatileentity/implementations/MTEMultiBlockBase;isInputSeparationEnabled()Z"),
            to = @At(
                value = "INVOKE",
                target = "Lgregtech/api/metatileentity/implementations/MTEMultiBlockBase;getStoredInputsForColor(Ljava/util/Optional;)Ljava/util/ArrayList;")),
        at = @At(
            value = "INVOKE",
            target = "Lgregtech/api/logic/ProcessingLogic;setInputItems(Ljava/util/List;)Lgregtech/api/logic/ProcessingLogic;"),
        require = 2)
    private ProcessingLogic gtneverreset$appendSeparatedCatalysts(ProcessingLogic logic, List<ItemStack> items,
        Operation<ProcessingLogic> original, @Local(index = 6) byte color) {
        gtneverreset$appendHatchCatalysts(items, Optional.of(color));
        return original.call(logic, items);
    }

    @Unique
    private void gtneverreset$appendHatchCatalysts(List<ItemStack> items, Optional<Byte> color) {
        for (MTEHatchInput input : validMTEList(mInputHatches)) {
            if (!(input instanceof SuperAdvancedMEInputHatch hatch)) continue;
            byte hatchColor = hatch.getColor();
            if (color.isEmpty() || hatchColor == -1 || hatchColor == color.get()) hatch.appendRecipeCatalysts(items);
        }
    }

    @WrapOperation(
        method = { "getStoredInputsForColor", "getAllStoredInputs", "getStoredInputsFromME" },
        at = @At(
            value = "INVOKE",
            target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object gtneverreset$keepConsumableMEStock(Map<ItemId, ItemStack> stacks, Object key, Object value,
        Operation<Object> original, @Local MTEHatchInputBus bus) {
        if (bus instanceof SuperAdvancedMEInputBus && value instanceof ItemStack stack && stack.stackSize == 0) {
            ItemStack existing = stacks.get(key);
            if (existing != null && existing.stackSize > 0) return existing;
        }
        return original.call(stacks, key, value);
    }
}
