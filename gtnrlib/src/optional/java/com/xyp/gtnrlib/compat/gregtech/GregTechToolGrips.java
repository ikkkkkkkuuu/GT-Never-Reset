package com.xyp.gtnrlib.compat.gregtech;

import net.minecraft.item.ItemStack;
import net.minecraftforge.client.IItemRenderer;

import org.joml.Matrix4f;
import org.joml.Matrix4fc;

import com.xyp.gtnrlib.client.animation.HmiItemBindings;
import com.xyp.gtnrlib.client.animation.ToolGrip;
import com.xyp.gtnrlib.network.GregTechToolUsePacket;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.items.MetaGeneratedTool;
import gregtech.common.items.IDMetaTool01;
import gregtech.common.items.MetaGeneratedTool01;
import gregtech.common.render.MetaGeneratedToolRenderer;
import gregtech.common.tools.ToolButcheryKnife;
import gregtech.common.tools.ToolDrillLV;
import gregtech.common.tools.ToolKnife;
import gregtech.common.tools.ToolScoop;
import gregtech.common.tools.ToolTurbine;

@SideOnly(Side.CLIENT)
public final class GregTechToolGrips {

    public static void register() {
        for (var blade : Blade.values()) HmiItemBindings.registerTool(MetaGeneratedTool01.INSTANCE, blade);
        ToolGrip.registerFamily(MetaGeneratedTool.class, stack -> {
            // The stats table includes discharged metadata. getToolStats would first update the stack's use state.
            var tool = (MetaGeneratedTool) stack.getItem();
            var stats = tool.mToolStats.get((short) stack.getItemDamage());
            if (stats == null || stats instanceof ToolTurbine) return null;
            if (stats instanceof ToolDrillLV) return ToolGrip.PICKAXE;
            if (stats.isChainsaw() || stats.isSaw()) return ToolGrip.AXE;
            if (stats instanceof ToolKnife || stats instanceof ToolButcheryKnife) return ToolGrip.SWORD;
            if (stats instanceof ToolScoop) return ToolGrip.SHOVEL;
            return ToolGrip.HANDHELD;
        });
    }

    private GregTechToolGrips() {}

    private enum Blade implements HmiItemBindings.HandheldTool {

        KNIFE(IDMetaTool01.KNIFE, 4, 4, 84),
        CLEAVER(IDMetaTool01.BUTCHERYKNIFE, 12.5f, 3.5f, 0),
        POCKET(IDMetaTool01.POCKET_KNIFE, 11, 5, 14);

        private final IDMetaTool01 id;
        private final Matrix4fc mount;

        Blade(IDMetaTool01 id, float x, float y, float degrees) {
            this.id = id;
            // Align the reversed-U 16px tool sprite with the sword's grip for the shoulder draw.
            mount = new Matrix4f().translation(12.9f / 16, 2.84f / 16, .74f / 16)
                .rotateZ((float) Math.toRadians(degrees))
                .translate(-x / 16, -y / 16, 0);
        }

        @Override
        public boolean matches(ItemStack stack, IItemRenderer renderer) {
            return renderer.getClass() == MetaGeneratedToolRenderer.class && GregTechToolUsePacket.matches(stack, id);
        }

        @Override
        public boolean supportsOffhand() {
            return true;
        }

        @Override
        public String equipGroup() {
            return "#sword";
        }

        @Override
        public Matrix4fc spriteMount() {
            return mount;
        }
    }
}
