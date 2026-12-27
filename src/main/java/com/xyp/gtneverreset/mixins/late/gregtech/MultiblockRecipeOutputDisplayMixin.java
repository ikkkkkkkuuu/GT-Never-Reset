package com.xyp.gtneverreset.mixins.late.gregtech;

import java.util.Map;
import java.util.Set;

import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fluids.FluidStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.cleanroommc.modularui.value.sync.DynamicSyncHandler;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.SyncHandler;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.xyp.gtneverreset.common.gui.modularui.multiblock.GTNRMultiBlockBaseGui;
import com.xyp.gtneverreset.common.gui.modularui.multiblock.RecipeThreadOutputSync;

import gregtech.api.metatileentity.implementations.gui.ItemDisplayKey;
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

    @ModifyExpressionValue(
        method = "createItemRecipeInfo",
        at = @At(value = "INVOKE", target = "Ljava/util/Map;entrySet()Ljava/util/Set;"))
    private Set<Map.Entry<ItemDisplayKey, Long>> gtnr$threadItems(Set<Map.Entry<ItemDisplayKey, Long>> vanilla) {
        if ((Object) this instanceof GTNRMultiBlockBaseGui<?>gui && gui.threadOutputs() != null)
            return gui.threadOutputs()
                .items();
        return vanilla;
    }

    @ModifyExpressionValue(
        method = "createFluidRecipeInfo",
        at = @At(value = "INVOKE", target = "Ljava/util/Map;entrySet()Ljava/util/Set;"))
    private Set<Map.Entry<FluidStack, Long>> gtnr$threadFluids(Set<Map.Entry<FluidStack, Long>> vanilla) {
        if ((Object) this instanceof GTNRMultiBlockBaseGui<?>gui && gui.threadOutputs() != null)
            return gui.threadOutputs()
                .fluids();
        return vanilla;
    }

    @ModifyExpressionValue(
        method = "createHoverableTextForItem",
        at = @At(
            value = "INVOKE",
            target = "Lcom/cleanroommc/modularui/value/sync/PanelSyncManager;getSyncHandlerFromMapKey(Ljava/lang/String;)Lcom/cleanroommc/modularui/value/sync/SyncHandler;"))
    private SyncHandler<?> gtnr$itemTime(SyncHandler<?> original, ItemDisplayKey item, long amount,
        PanelSyncManager sync) {
        if ((Object) this instanceof GTNRMultiBlockBaseGui<?>gui && gui.threadOutputs() != null)
            return gui.threadOutputs()
                .clock(item);
        return original;
    }

    @ModifyExpressionValue(
        method = "createHoverableTextForFluid",
        at = @At(
            value = "INVOKE",
            target = "Lcom/cleanroommc/modularui/value/sync/PanelSyncManager;getSyncHandlerFromMapKey(Ljava/lang/String;)Lcom/cleanroommc/modularui/value/sync/SyncHandler;"))
    private SyncHandler<?> gtnr$fluidTime(SyncHandler<?> original, FluidStack fluid, long amount,
        PanelSyncManager sync) {
        if ((Object) this instanceof GTNRMultiBlockBaseGui<?>gui && gui.threadOutputs() != null)
            return gui.threadOutputs()
                .clock(fluid);
        return original;
    }

    @ModifyExpressionValue(
        method = { "getItemAmountTextLine", "getFluidAmountTextLine" },
        at = @At(value = "INVOKE", target = "Lgregtech/api/util/GTUtility;formatShortenedLong(J)Ljava/lang/String;"))
    private String gtnr$largeCounts(String original, long amount, IntSyncValue time) {
        return RecipeThreadOutputSync.amountText(original, time);
    }

    @ModifyExpressionValue(
        method = { "getItemAmountTextLine", "getFluidAmountTextLine", "lambda$createHoverableTextForItem$2",
            "lambda$createHoverableTextForFluid$2" },
        at = @At(
            value = "INVOKE",
            target = "Lgregtech/api/util/GTUtility;appendRate(ZLjava/lang/Long;ZI)Ljava/lang/String;"))
    private String gtnr$threadRate(String original, @Local(argsOnly = true) IntSyncValue time) {
        return RecipeThreadOutputSync.rateText(original, time);
    }
}
