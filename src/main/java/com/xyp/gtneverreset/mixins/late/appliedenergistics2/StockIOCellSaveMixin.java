package com.xyp.gtneverreset.mixins.late.appliedenergistics2;

import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagByte;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagLong;
import net.minecraft.nbt.NBTTagShort;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.xyp.gtneverreset.common.me.stockio.StockIOLogic;

import appeng.api.storage.data.IAEStack;
import appeng.me.storage.CellInventory;
import appeng.util.item.AEItemStack;

/**
 * AE2 serializes every slot after inserting a single product. Leave the entire save operation in place,
 * including per-slot counts, totals, removed slots and container callbacks. Only an existing, identical
 * six-field native item record can skip the redundant primitive writes.
 */
@Mixin(value = CellInventory.class, remap = false)
public abstract class StockIOCellSaveMixin {

    @WrapWithCondition(
        method = "saveChanges",
        at = @At(
            value = "INVOKE",
            target = "Lappeng/api/storage/data/IAEStack;writeToNBT(Lnet/minecraft/nbt/NBTTagCompound;)V",
            ordinal = 0),
        require = 0)
    private boolean gtnr$writeChangedItem(IAEStack<?> stack, NBTTagCompound tag) {
        if (!(stack instanceof AEItemStack item) || !StockIOLogic.isRecyclingMachineOutputs()
            || item.hasTagCompound()
            || item.isCraftable()
            || item.getCountRequestable() != 0
            || item.getCountRequestableCrafts() != 0
            || item.getUsedPercent() != 0
            || tag.getClass() != NBTTagCompound.class
            || tag.func_150296_c()
                .size() != 6)
            return true;
        // Compare the actual stored types too. Missing keys, numeric coercions and slot reordering must
        // all go back through the native serializer.
        return !(tag.getTag("Cnt") instanceof NBTTagLong size && size.func_150291_c() == item.getStackSize()
            && tag.getTag("Damage") instanceof NBTTagShort damage
            && damage.func_150289_e() == (short) item.getItemDamage()
            && tag.getTag("id") instanceof NBTTagShort id
            && id.func_150289_e() == (short) Item.getIdFromItem(item.getItem())
            && tag.getTag("Count") instanceof NBTTagByte count
            && count.func_150290_f() == 0
            && tag.getTag("Req") instanceof NBTTagLong requests
            && requests.func_150291_c() == 0
            && tag.getTag("Craft") instanceof NBTTagByte craft
            && craft.func_150290_f() == 0);
    }
}
