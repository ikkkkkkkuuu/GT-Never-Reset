package com.xyp.gtnrlib.qa;

import java.util.Arrays;

import net.minecraft.client.Minecraft;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

import lain.mods.cos.CosmeticArmorReworked;

final class AnimationCosmeticArmorChecks {

    private static final int CHEST = 2;

    static void verify(AnimationClientChecks qa, Minecraft mc, Runnable hand, String pose, ItemStack real, int[] skin,
        int[] equipped) throws Exception {
        var client = CosmeticArmorReworked.getClient();
        var cosmetics = client.getCosArmorInventoryClient(mc.thePlayer.getUniqueID());
        var armor = mc.thePlayer.inventory.armorInventory;
        qa.require(
            client.isRenderActive() && !cosmetics.isSkinArmor(CHEST) && cosmetics.getStackInSlot(CHEST) == null,
            pose + " starts with an empty cosmetic chest slot");
        var leather = new ItemStack(Items.leather_chestplate);
        Items.leather_chestplate.func_82813_b(leather, 0xE02030);
        try {
            armor[CHEST] = leather;
            int[] reference = qa.draw(mc, "leather-" + pose, .5f, hand);
            qa.require(
                !Arrays.equals(reference, equipped) && !Arrays.equals(reference, skin),
                pose + " dyed leather sleeve is distinguishable");
            armor[CHEST] = real;
            cosmetics.setInventorySlotContents(CHEST, leather);
            qa.require(
                Arrays.equals(reference, qa.draw(mc, "cosmetic-" + pose, .5f, hand)) && armor[CHEST] == real,
                pose + " cosmetic sleeve replaces the real sleeve without changing equipment");
            armor[CHEST] = null;
            qa.require(
                Arrays.equals(reference, qa.draw(mc, "cosmetic-only-" + pose, .5f, hand)) && armor[CHEST] == null,
                pose + " cosmetic sleeve also works with no real chestplate");
            armor[CHEST] = real;
            cosmetics.setSkinArmor(CHEST, true);
            qa.require(
                Arrays.equals(skin, qa.draw(mc, "hidden-" + pose, .5f, hand)),
                pose + " skin setting hides both sleeves");
            client.toggleRenderer();
            qa.require(
                Arrays.equals(equipped, qa.draw(mc, "cosmetic-disabled-" + pose, .5f, hand)),
                pose + " disabling cosmetic rendering reveals the real sleeve");
            client.toggleRenderer();
            cosmetics.setInventorySlotContents(CHEST, null);
            qa.require(
                Arrays.equals(skin, qa.draw(mc, "hidden-real-" + pose, .5f, hand)),
                pose + " skin setting also hides the real sleeve alone");
            cosmetics.setSkinArmor(CHEST, false);
            qa.require(
                Arrays.equals(equipped, qa.draw(mc, "cosmetic-cleared-" + pose, .5f, hand)),
                pose + " clearing cosmetic settings restores the real sleeve");
        } finally {
            if (!client.isRenderActive()) client.toggleRenderer();
            cosmetics.setSkinArmor(CHEST, false);
            cosmetics.setInventorySlotContents(CHEST, null);
            armor[CHEST] = null;
        }
    }
}
