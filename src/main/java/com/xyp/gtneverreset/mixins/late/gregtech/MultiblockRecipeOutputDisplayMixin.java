package com.xyp.gtneverreset.mixins.late.gregtech;

import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.cleanroommc.modularui.value.sync.DynamicSyncHandler;
import com.xyp.gtneverreset.common.gui.modularui.multiblock.GTNRMultiBlockBaseGui;

import gregtech.common.gui.modularui.multiblock.base.MTEMultiBlockBaseGui;

@Mixin(value = MTEMultiBlockBaseGui.class, remap = false)
public abstract class MultiblockRecipeOutputDisplayMixin {

    @Redirect(
        method = "createRecipeInfoWidget",
        at = @At(value = "NEW", target = "com/cleanroommc/modularui/value/sync/DynamicSyncHandler"))
    private DynamicSyncHandler gtnr$createRecipeOutputSyncHandler() {
        if ((Object) this instanceof GTNRMultiBlockBaseGui<?>gui) return gui.createRecipeOutputSyncHandler();
        return new DynamicSyncHandler();
    }

    @Redirect(
        method = "lambda$notifyRecipeHandler$0",
        at = @At(
            value = "INVOKE",
            target = "Lcom/cleanroommc/modularui/network/NetworkUtils;writeItemStack(Lnet/minecraft/network/PacketBuffer;Lnet/minecraft/item/ItemStack;)V"))
    private static void gtnr$writeRecipeOutput(PacketBuffer buffer, ItemStack stack) {
        GTNRMultiBlockBaseGui.writeRecipeOutputItem(buffer, stack);
    }

    @Redirect(
        method = "createItemRecipeInfo",
        at = @At(
            value = "INVOKE",
            target = "Lcom/cleanroommc/modularui/network/NetworkUtils;readItemStack(Lnet/minecraft/network/PacketBuffer;)Lnet/minecraft/item/ItemStack;"))
    private ItemStack gtnr$readRecipeOutput(PacketBuffer buffer) {
        return GTNRMultiBlockBaseGui.readRecipeOutputItem(buffer);
    }
}
