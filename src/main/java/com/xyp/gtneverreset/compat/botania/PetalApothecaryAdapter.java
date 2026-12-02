package com.xyp.gtneverreset.compat.botania;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidRegistry;

import com.xyp.gtneverreset.api.packaged.PackagedCoreRegistry;
import com.xyp.gtneverreset.api.packaged.PackagedTarget;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityPackagedProvider;
import com.xyp.gtneverreset.compat.serverutilities.ServerUtilitiesClaims;
import com.xyp.gtneverreset.mixins.late.botania.PetalApothecaryAccessor;
import com.xyp.gtneverreset.utils.enums.AltarStatus;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEFluidStack;
import appeng.util.inv.MEInventoryCrafting;
import vazkii.botania.api.BotaniaAPI;
import vazkii.botania.api.recipe.RecipePetals;
import vazkii.botania.common.block.tile.TileAltar;

/** Completes one native petal recipe and buffers its result without spawning item entities above the altar. */
public final class PetalApothecaryAdapter implements PackagedCoreRegistry.Adapter {

    @Override
    public boolean accepts(TileEntity target) {
        return target instanceof TileAltar && target instanceof PetalApothecaryAccessor;
    }

    @Override
    public boolean supportsFluidInputs() {
        return true;
    }

    @Override
    public boolean returnsImmediately() {
        return true;
    }

    @Override
    public IInventory output(TileEntity target) {
        return null;
    }

    @Override
    public ItemStack dispatch(TileEntityPackagedProvider provider, PackagedTarget target,
        ICraftingPatternDetails pattern, InventoryCrafting ingredients) {
        var world = provider.getWorldObj();
        if (world == null || world.isRemote) return null;
        provider.setAltarStatus(AltarStatus.Unloaded);
        if (!(target.resolve(world) instanceof TileAltar altar) || !accepts(altar)) return null;

        provider.setAltarStatus(AltarStatus.Owner);
        var owner = provider.getOwnerPlayer();
        if (!(owner instanceof EntityPlayerMP player) || owner.worldObj != world
            || !world.canMineBlock(player, target.x, target.y, target.z)
            || ServerUtilitiesClaims.isBlockEditDenied(player, target.x, target.y, target.z)) return null;

        provider.setAltarStatus(AltarStatus.PetalApothecaryOccupied);
        if (!altar.isEmpty() || altar.hasLava()) return null;

        provider.setAltarStatus(AltarStatus.PetalApothecaryRecipe);
        if (pattern.isCraftable()) return null;
        Inputs inputs = readInputs(ingredients, altar.getSizeInventory() + 1);
        if (inputs == null) return null;
        if (!inputs.suppliesWater() && !altar.hasWater()) {
            provider.setAltarStatus(AltarStatus.PetalApothecaryWater);
            return null;
        }

        ItemStack result = findResult(altar, inputs.items());
        var outputs = pattern.getCondensedOutputs();
        if (result == null || result.stackSize <= 0
            || outputs == null
            || outputs.length != 1
            || outputs[0] == null
            || !outputs[0].isItem()
            || result.stackSize != outputs[0].getStackSize()
            || !TileEntityPackagedProvider.sameItem(result, outputs[0].getItemStack())) return null;

        provider.setAltarStatus(AltarStatus.PetalApothecaryReturnsFull);
        ItemStack[] planned = provider.planArcaneReturns(List.of(result));
        if (planned == null) return null;

        // AE relinquishes the supplied items and fluid when dispatch succeeds.
        if (!inputs.suppliesWater()) {
            altar.setWater(false);
            altar.markDirty();
        }
        provider.commitArcaneReturns(planned);
        provider.setAltarStatus(AltarStatus.PetalApothecaryReady);
        altar.craftingFanciness();
        return result.copy();
    }

    private static Inputs readInputs(InventoryCrafting ingredients, int capacity) {
        List<ItemStack> items = new ArrayList<>();
        int water = 0;
        for (int slot = 0; slot < ingredients.getSizeInventory(); slot++) {
            var aeStack = ingredients instanceof MEInventoryCrafting table ? table.getAEStackInSlot(slot) : null;
            if (aeStack instanceof IAEFluidStack fluid) {
                long amount = fluid.getStackSize();
                if (amount <= 0 || amount > FluidContainerRegistry.BUCKET_VOLUME - water) return null;
                var stack = fluid.getFluidStack();
                if (stack == null || stack.getFluid() != FluidRegistry.WATER || stack.tag != null) return null;
                water += (int) amount;
                continue;
            }
            if (aeStack != null && (!aeStack.isItem() || aeStack.getStackSize() <= 0
                || aeStack.getStackSize() > capacity - items.size())) return null;

            ItemStack stack = ingredients.getStackInSlot(slot);
            if (stack == null) continue;
            if (stack.getItem() == null || stack.stackSize <= 0 || stack.stackSize > capacity - items.size())
                return null;
            for (int i = 0; i < stack.stackSize; i++) {
                ItemStack unit = stack.copy();
                unit.stackSize = 1;
                items.add(unit);
            }
        }
        return water == 0 || water == FluidContainerRegistry.BUCKET_VOLUME ? new Inputs(items, water > 0) : null;
    }

    private static ItemStack findResult(TileAltar altar, List<ItemStack> items) {
        var seedPattern = PetalApothecaryAccessor.gtnr$getSeedPattern();
        for (int seedIndex = 0; seedIndex < items.size(); seedIndex++) {
            ItemStack seed = items.get(seedIndex);
            if (!seedPattern.matcher(
                seed.getItem()
                    .getUnlocalizedName(seed))
                .find()) continue;

            // Test the real component rules against an independent copy of the altar's state.
            TileAltar probe = new TileAltar();
            probe.setWorldObj(altar.getWorldObj());
            probe.xCoord = altar.xCoord;
            probe.yCoord = altar.yCoord;
            probe.zCoord = altar.zCoord;
            probe.isMossy = altar.isMossy;
            probe.hasWater = true;
            var access = (PetalApothecaryAccessor) probe;
            int slot = 0;
            for (int i = 0; i < items.size(); i++) {
                if (i == seedIndex) continue;
                ItemStack component = items.get(i)
                    .copy();
                if (!access.gtnr$canGoInAltar(component, probe)) break;
                probe.setInventorySlotContents(slot++, component);
            }
            // Botania prioritizes inserting an ingredient over using it as a seed.
            if (slot != items.size() - 1 || access.gtnr$canGoInAltar(seed.copy(), probe)) continue;
            for (RecipePetals recipe : BotaniaAPI.petalRecipes) {
                if (recipe.matches(probe)) return recipe.getOutput();
            }
        }
        return null;
    }

    private record Inputs(List<ItemStack> items, boolean suppliesWater) {}
}
