package com.xyp.gtneverreset.mixins.late.gregtech;

import net.minecraft.inventory.InventoryCrafting;

import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xyp.gtneverreset.common.me.CraftingDispatchDiagnostics;
import com.xyp.gtneverreset.common.me.CraftingDispatchDiagnostics.Reason;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.util.inv.MEInventoryCrafting;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.common.tileentities.machines.MTEHatchCraftingInputME;

@Mixin(value = MTEHatchCraftingInputME.class, remap = false)
public abstract class PatternAssemblyDispatchMixin {

    @WrapOperation(
        method = "pushPattern",
        at = @At(
            value = "INVOKE",
            target = "Lgregtech/common/tileentities/machines/MTEHatchCraftingInputME;isActive()Z"))
    private boolean gtnr$observeMEConnection(MTEHatchCraftingInputME hatch, Operation<Boolean> original) {
        boolean active = original.call(hatch);
        if (!active) CraftingDispatchDiagnostics.report(hatch, Reason.PROVIDER_OFFLINE);
        return active;
    }

    @WrapOperation(
        method = "pushPattern",
        at = @At(
            value = "INVOKE",
            target = "Lgregtech/api/interfaces/tileentity/IGregTechTileEntity;isAllowedToWork()Z"))
    private boolean gtnr$observeWorkPermission(IGregTechTileEntity tile, Operation<Boolean> original) {
        boolean allowed = original.call(tile);
        if (!allowed) {
            CraftingDispatchDiagnostics.report((MTEHatchCraftingInputME) (Object) this, Reason.PROVIDER_DISABLED);
        }
        return allowed;
    }

    @Inject(
        method = "pushPattern",
        at = @At(
            value = "FIELD",
            target = "Lappeng/util/ScheduledReason;UNSUPPORTED_STACK:Lappeng/util/ScheduledReason;",
            opcode = Opcodes.GETSTATIC))
    private void gtnr$observeUnsupportedInput(ICraftingPatternDetails details, InventoryCrafting table,
        CallbackInfoReturnable<Boolean> cir) {
        CraftingDispatchDiagnostics.report((MTEHatchCraftingInputME) (Object) this, Reason.UNSUPPORTED_INPUT);
    }

    @WrapOperation(
        method = "pushPattern",
        at = @At(
            value = "INVOKE",
            target = "Lgregtech/common/tileentities/machines/MTEHatchCraftingInputME$PatternSlot;insertItemsAndFluids(Lappeng/util/inv/MEInventoryCrafting;)Z"))
    private boolean gtnr$observePatternInsertion(MTEHatchCraftingInputME.PatternSlot<?> slot, MEInventoryCrafting table,
        Operation<Boolean> original) {
        boolean accepted = original.call(slot, table);
        if (!accepted) {
            CraftingDispatchDiagnostics.report((MTEHatchCraftingInputME) (Object) this, Reason.INPUT_BUFFER_REJECTED);
        }
        return accepted;
    }
}
