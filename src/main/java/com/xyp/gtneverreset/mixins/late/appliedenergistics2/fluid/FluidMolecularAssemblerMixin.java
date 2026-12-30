package com.xyp.gtneverreset.mixins.late.appliedenergistics2.fluid;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.util.ForgeDirection;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xyp.gtneverreset.common.me.FluidSubstitution;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.tile.crafting.TileMolecularAssembler;
import cpw.mods.fml.common.FMLCommonHandler;

@Mixin(value = TileMolecularAssembler.class, remap = false)
public abstract class FluidMolecularAssemblerMixin {

    @Shadow
    private ICraftingPatternDetails myPlan;
    @Shadow
    private boolean forcePlan;

    @Inject(method = "pushPattern", at = @At("HEAD"), cancellable = true, require = 1)
    private void gtnr$checkFluidPayment(ICraftingPatternDetails pattern, InventoryCrafting table, ForgeDirection side,
        CallbackInfoReturnable<Boolean> cir) {
        if (!FluidSubstitution.hasFluids(pattern)) return;
        InventoryCrafting grid = FluidSubstitution.restoreContainers(pattern, table);
        if (grid == null || pattern.getOutput(grid, ((TileMolecularAssembler) (Object) this).getWorldObj()) == null) {
            cir.setReturnValue(false);
        }
    }

    // Keep fluid packets in the real inventory, including across chunk saves. Only the event sees filled containers.
    @WrapOperation(
        method = "tickingRequest",
        at = @At(
            value = "INVOKE",
            target = "Lcpw/mods/fml/common/FMLCommonHandler;firePlayerCraftingEvent(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/item/ItemStack;Lnet/minecraft/inventory/IInventory;)V"),
        require = 1)
    private void gtnr$craftWithFluidContainers(FMLCommonHandler forge, EntityPlayer player, ItemStack output,
        IInventory grid, Operation<Void> original) {
        if (!forcePlan || !FluidSubstitution.hasFluids(myPlan)) {
            original.call(forge, player, output, grid);
            return;
        }
        ICraftingPatternDetails plan = myPlan;
        for (int slot = 0; slot < grid.getSizeInventory(); slot++) {
            ItemStack container = FluidSubstitution.originalContainer(plan, slot);
            if (container != null) grid.setInventorySlotContents(slot, container);
        }
        original.call(forge, player, output, grid);
        // pushOut may clear the active plan before AE computes remainders. Remove only the simulated ingredients now.
        FluidSubstitution.clearVirtualContainers(plan, grid);
    }
}
