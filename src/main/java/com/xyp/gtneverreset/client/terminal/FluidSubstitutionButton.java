package com.xyp.gtneverreset.client.terminal;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.util.StatCollector;

import org.lwjgl.opengl.GL11;

import com.xyp.gtneverreset.api.mixinHelper.FluidSubstitutionToggle;

import appeng.client.gui.widgets.ITooltip;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class FluidSubstitutionButton extends GuiButton implements ITooltip {

    private final FluidSubstitutionToggle settings;

    public FluidSubstitutionButton(FluidSubstitutionToggle settings) {
        super(0, 0, 0, 8, 8, "");
        this.settings = settings;
    }

    public boolean getState() {
        return settings.gtnr$substitutesFluids();
    }

    public void toggle() {
        settings.gtnr$setSubstituteFluids(!getState());
    }

    @Override
    public void drawButton(Minecraft mc, int mouseX, int mouseY) {
        if (!visible) return;
        field_146123_n = mousePressed(mc, mouseX, mouseY);
        int x = xPosition;
        int y = yPosition;
        boolean active = getState();
        int fill = active ? 0xFF1474CF : 0xFF6D7072;
        drawRect(x, y, x + 8, y + 8, 0xFF373737);
        drawRect(x + 1, y + 1, x + 7, y + 7, field_146123_n ? 0xFFFFFFFF : 0xFFD8D8D8);
        drawRect(x + 3, y + 1, x + 5, y + 7, fill);
        drawRect(x + 2, y + 3, x + 6, y + 6, fill);
        drawRect(x + 3, y + 3, x + 4, y + 5, active ? 0xFFB5FFFF : 0xFFB0B0B0);
        if (!active) {
            for (int i = 1; i < 7; i++) drawRect(x + i, y + 7 - i, x + i + 1, y + 8 - i, 0xFFBA3024);
        }
        GL11.glColor4f(1, 1, 1, 1);
    }

    @Override
    public String getMessage() {
        if (getState()) {
            // #tr gtnr.terminal.fluid_substitution.on
            // # Fluid substitution enabled: use fluid from ME instead of filled containers
            // # zh_CN 流体替代已开启：使用 ME 网络中的流体代替装满流体的容器
            return StatCollector.translateToLocal("gtnr.terminal.fluid_substitution.on");
        }
        // #tr gtnr.terminal.fluid_substitution.off
        // # Fluid substitution disabled: request filled containers
        // # zh_CN 流体替代已关闭：从 ME 网络请求装有流体的容器
        return StatCollector.translateToLocal("gtnr.terminal.fluid_substitution.off");
    }

    @Override
    public int xPos() {
        return xPosition;
    }

    @Override
    public int yPos() {
        return yPosition;
    }

    @Override
    public int getWidth() {
        return width;
    }

    @Override
    public int getHeight() {
        return height;
    }

    @Override
    public boolean isVisible() {
        return visible;
    }
}
