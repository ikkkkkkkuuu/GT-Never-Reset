package com.xyp.gtneverreset.compat.bloodmagic;

import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;

import com.xyp.gtneverreset.api.mixinHelper.BloodAlchemyAccess;
import com.xyp.gtneverreset.api.packaged.PackagedCoreRegistry;
import com.xyp.gtneverreset.api.packaged.PackagedTarget;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityPackagedProvider;
import com.xyp.gtneverreset.utils.enums.AltarStatus;

import WayofTime.alchemicalWizardry.ModItems;
import WayofTime.alchemicalWizardry.api.alchemy.AlchemyRecipeRegistry;
import WayofTime.alchemicalWizardry.api.items.interfaces.IBloodOrb;
import WayofTime.alchemicalWizardry.api.soulNetwork.SoulNetworkHandler;
import WayofTime.alchemicalWizardry.common.tileEntity.TEWritingTable;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEItemStack;
import appeng.util.inv.MEInventoryCrafting;
import appeng.util.inv.WrapperInventoryRange;

/** The installed orb supplies LP. Blood Magic owns progress, acceleration and item consumption. */
public final class BloodAlchemyAdapter implements PackagedCoreRegistry.Adapter {

    private static final int ORB = 0;
    private static final int INPUTS = 5;
    private static final int OUTPUT = 6;

    @Override
    public boolean accepts(TileEntity target) {
        return target instanceof TEWritingTable && target instanceof BloodAlchemyAccess;
    }

    @Override
    public ItemStack dispatch(TileEntityPackagedProvider provider, PackagedTarget target,
        ICraftingPatternDetails pattern, InventoryCrafting ingredients) {
        var world = provider.getWorldObj();
        if (world == null || world.isRemote) return null;
        provider.setAltarStatus(AltarStatus.Unloaded);
        if (!(target.resolve(world) instanceof TEWritingTable table) || !(table instanceof BloodAlchemyAccess access))
            return null;
        provider.setAltarStatus(AltarStatus.Owner);
        if (!provider.canEdit(provider.getCraftingPlayer(), target.x, target.y, target.z)) return null;
        provider.setAltarStatus(AltarStatus.AlchemyOccupied);
        if (!isEmpty(table)) return null;
        provider.setAltarStatus(AltarStatus.AlchemyOrb);
        ItemStack orb = table.getStackInSlot(ORB);
        if (orb == null || !(orb.getItem() instanceof IBloodOrb)
            || !orb.hasTagCompound()
            || SoulNetworkHandler.getOwnerName(orb)
                .isEmpty())
            return null;

        provider.setAltarStatus(AltarStatus.AlchemyRecipe);
        if (pattern.isCraftable()) return null;
        ItemStack[] inputs = new ItemStack[INPUTS];
        int count = fillInputs(ingredients, inputs);
        if (count <= 0) return null;
        var recipe = AlchemyRecipeRegistry.findRecipe(inputs, orb);
        if (recipe == null) return null;
        // The native matcher accepts extra items and consumes just one unit from each matched slot.
        int required = 0;
        for (var ingredient : recipe.getRecipe()) if (ingredient != null) required++;
        if (count != required) return null;
        ItemStack result = recipe.getResult();
        var outputs = pattern.getCondensedAEOutputs();
        if (result == null || result.stackSize <= 0
            || result.stackSize > table.getInventoryStackLimit()
            || result.stackSize > result.getMaxStackSize()
            || outputs == null
            || outputs.length != 1
            || !(outputs[0] instanceof IAEItemStack output)
            || output.getStackSize() != result.stackSize
            || !TileEntityPackagedProvider.sameItem(result, output.getItemStack())) return null;

        var job = new NBTTagCompound();
        job.setString("Provider", provider.essentiaIdentity());
        for (int i = 0; i < count; i++) table.setInventorySlotContents(i + 1, inputs[i]);
        access.gtnr$setAlchemyJob(job);
        return result;
    }

    private static int fillInputs(InventoryCrafting ingredients, ItemStack[] inputs) {
        int count = 0;
        for (int slot = 0; slot < ingredients.getSizeInventory(); slot++) {
            if (ingredients instanceof MEInventoryCrafting table) {
                var ae = table.getAEStackInSlot(slot);
                if (ae != null && (!ae.isItem() || ae.getStackSize() <= 0 || ae.getStackSize() > INPUTS - count))
                    return -1;
            }
            ItemStack stack = ingredients.getStackInSlot(slot);
            if (stack == null) continue;
            // Flask brewing takes precedence over registry recipes and can have dynamic outputs.
            if (stack.getItem() == null || stack.getItem() == ModItems.alchemyFlask
                || stack.getItem() instanceof IBloodOrb
                || stack.stackSize <= 0
                || stack.stackSize > INPUTS - count) return -1;
            for (int i = 0; i < stack.stackSize; i++) {
                var unit = stack.copy();
                unit.stackSize = 1;
                inputs[count++] = unit;
            }
        }
        return count;
    }

    private static boolean isEmpty(TEWritingTable table) {
        if (table.isWorking()) return false;
        for (int slot = 1; slot <= OUTPUT; slot++) if (table.getStackInSlot(slot) != null) return false;
        return true;
    }

    /** Blood Magic replaces a consumed container in place. Ignore untouched stacks, even if inputs were moved. */
    public static void recordReturns(TEWritingTable table, NBTTagCompound job, Runnable consume) {
        ItemStack[] before = new ItemStack[INPUTS];
        for (int i = 0; i < INPUTS; i++) before[i] = table.getStackInSlot(i + 1);
        consume.run();
        for (int i = 0; i < INPUTS; i++) {
            ItemStack stack = table.getStackInSlot(i + 1);
            if (stack != null && stack != before[i]) job.setTag("Return" + i, stack.writeToNBT(new NBTTagCompound()));
        }
        job.setBoolean("Finished", true);
        table.markDirty();
    }

    @Override
    public IInventory output(TileEntity target) {
        if (!(target instanceof TEWritingTable table) || table.isWorking()) return null;
        if (table.getStackInSlot(OUTPUT) == null && !isEmpty(table)) return null;
        return new WrapperInventoryRange(table, OUTPUT, 1, false);
    }

    @Override
    public boolean collectAdditionalReturns(TileEntityPackagedProvider provider, TileEntity target) {
        if (!(target instanceof TEWritingTable table) || !(target instanceof BloodAlchemyAccess access)) return false;
        var job = access.gtnr$getAlchemyJob();
        if (job == null || !job.getBoolean("Finished")
            || !provider.essentiaIdentity()
                .equals(job.getString("Provider")))
            return false;
        if (!provider.canEdit(provider.getCraftingPlayer(), table.xCoord, table.yCoord, table.zCoord)) {
            provider.setAltarStatus(AltarStatus.Owner);
            return false;
        }
        for (int i = 0; i < INPUTS; i++) {
            String key = "Return" + i;
            if (!job.hasKey(key, 10)) continue;
            ItemStack expected = ItemStack.loadItemStackFromNBT(job.getCompoundTag(key));
            ItemStack actual = table.getStackInSlot(i + 1);
            if (actual != null && ItemStack.areItemStacksEqual(actual, expected)
                && !provider.bufferReturn(table, i + 1, actual.stackSize)) return false;
            job.removeTag(key);
            table.markDirty();
        }
        return true;
    }

    @Override
    public void collected(TileEntity target) {
        if (target instanceof BloodAlchemyAccess access) access.gtnr$setAlchemyJob(null);
    }

    @Override
    public boolean canRelease(TileEntity target, ItemStack expected) {
        return !(target instanceof TEWritingTable table) || isEmpty(table);
    }

    @Override
    public boolean interrupt(TileEntityPackagedProvider provider, TileEntity target, ItemStack expected) {
        if (!canRelease(target, expected)) return false;
        if (target instanceof BloodAlchemyAccess access) {
            var job = access.gtnr$getAlchemyJob();
            if (job != null && provider.essentiaIdentity()
                .equals(job.getString("Provider"))) collected(target);
        }
        return true;
    }
}
