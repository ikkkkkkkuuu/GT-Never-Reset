package com.xyp.gtnrlib.compat.cosmeticarmorreworked;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import lain.mods.cos.CosmeticArmorReworked;

@SideOnly(Side.CLIENT)
public final class CosmeticArmorCompat {

    private CosmeticArmorCompat() {}

    public static ItemStack visibleArmor(EntityPlayer player, int slot, ItemStack equipped) {
        // The RenderHandEvent swap has already been undone when ItemRenderer draws the arms.
        var client = CosmeticArmorReworked.getClient();
        if (!client.isRenderActive()) return equipped;
        var cosmetics = client.getCosArmorInventoryClient(player.getUniqueID());
        ItemStack[] stacks = cosmetics.getInventory();
        if (stacks == null || slot >= stacks.length) return equipped;
        if (cosmetics.isSkinArmor(slot)) return null;
        return stacks[slot] != null ? stacks[slot] : equipped;
    }
}
