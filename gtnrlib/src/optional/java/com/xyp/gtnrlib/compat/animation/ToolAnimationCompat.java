package com.xyp.gtnrlib.compat.animation;

import net.minecraft.item.ItemStack;
import net.minecraftforge.client.IItemRenderer;

import com.xyp.gtnrlib.client.animation.ProjectorMotion;
import com.xyp.gtnrlib.client.animation.ToolGrip;
import com.xyp.gtnrlib.compat.gregtech.GregTechScrewdriverAnimation;
import com.xyp.gtnrlib.compat.gregtech.GregTechToolGrips;
import com.xyp.gtnrlib.compat.gregtech.GregTechToolboxAnimation;
import com.xyp.gtnrlib.compat.gregtech.GregTechWireCutterAnimation;
import com.xyp.gtnrlib.compat.gregtech.GregTechWrenchAnimation;
import com.xyp.gtnrlib.compat.ic2.IndustrialCraftToolGrips;
import com.xyp.gtnrlib.compat.tconstruct.TinkersCrossbowAnimation;
import com.xyp.gtnrlib.compat.tconstruct.TinkersToolGrips;
import com.xyp.gtnrlib.compat.thaumcraft.ThaumcraftWandGrip;
import com.xyp.gtnrlib.mod.ModList;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import tconstruct.client.FlexibleToolRenderer;
import tconstruct.items.tools.BattleSign;
import tconstruct.items.tools.Battleaxe;
import tconstruct.items.tools.Dagger;
import tconstruct.items.tools.Hammer;
import tconstruct.items.tools.Hatchet;
import tconstruct.items.tools.LumberAxe;
import tconstruct.items.tools.Pickaxe;

public final class ToolAnimationCompat {

    private ToolAnimationCompat() {}

    /** Only the known flat sword renderers share the normal hilt mount. */
    @SideOnly(Side.CLIENT)
    public static boolean usesSwordSprite(ItemStack stack, IItemRenderer renderer) {
        return ModList.TinkersConstruct.isModLoaded() && renderer.getClass() == FlexibleToolRenderer.class
            && !(stack.getItem() instanceof BattleSign);
    }

    @SideOnly(Side.CLIENT)
    public static String equipGroup(ItemStack stack, IItemRenderer renderer, ToolGrip grip) {
        var item = stack.getItem();
        if (!usesSwordSprite(stack, renderer)) return null;
        if (item instanceof Dagger) return "#knife";
        if (item instanceof Hammer) return "#hammer";
        if (item instanceof Pickaxe) return "#pickaxe";
        if (item instanceof Hatchet || item instanceof LumberAxe || item instanceof Battleaxe) return "#axe";
        return grip == ToolGrip.SWORD ? "#sword" : null;
    }

    /** An installed older GTNR can already own this exact hook or adapter. Avoid registering it twice. */
    public static boolean legacyClass(String path) {
        return ToolAnimationCompat.class.getClassLoader()
            .getResource("com/xyp/gtneverreset/" + path + ".class") != null;
    }

    @SideOnly(Side.CLIENT)
    public static void register() {
        if (ModList.GTNeverReset.isModLoaded()) ProjectorMotion.register();
        if (ModList.GregTech.isModLoaded()) {
            if (!legacyClass("compat/gregtech/GregTechToolGrips")) GregTechToolGrips.register();
            if (!legacyClass("compat/gregtech/GregTechWrenchAnimation")) GregTechWrenchAnimation.register();
            if (!legacyClass("compat/gregtech/GregTechWireCutterAnimation")) GregTechWireCutterAnimation.register();
            GregTechScrewdriverAnimation.register();
            GregTechToolboxAnimation.register();
        }
        if (Loader.isModLoaded("IC2") && !legacyClass("compat/ic2/IndustrialCraftToolGrips"))
            IndustrialCraftToolGrips.register();
        if (ModList.TinkersConstruct.isModLoaded()) {
            if (!legacyClass("compat/tconstruct/TinkersToolGrips")) TinkersToolGrips.register();
            TinkersCrossbowAnimation.register();
        }
        if (ModList.Thaumcraft.isModLoaded()) ThaumcraftWandGrip.register();
    }
}
