package com.xyp.gtneverreset.compat.tenkeitech;

import java.lang.reflect.Field;
import java.util.List;

import net.minecraft.client.gui.GuiButton;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.client.gui.QuickEncodingTerminalGui;

import appeng.client.gui.implementations.GuiPatternTerm;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class TenkeiTechTerminalCompat {

    private static final String NEE_SETTINGS_BUTTON_CLASS = "com.tenkeitech.client.UniversalWandNeeButton";

    private TenkeiTechTerminalCompat() {}

    public static void removeNeeSettingsButton(QuickEncodingTerminalGui terminal, List<GuiButton> buttons) {
        buttons.removeIf(button -> {
            if (!NEE_SETTINGS_BUTTON_CLASS.equals(
                button.getClass()
                    .getName()))
                return false;
            // TenkeiTech repositions the button and draws its tooltip through this reference.
            try {
                Field buttonField = GuiPatternTerm.class.getDeclaredField("tenkeitech$neeSettingsButton");
                buttonField.setAccessible(true);
                if (buttonField.get(terminal) == button) buttonField.set(terminal, null);
            } catch (ReflectiveOperationException exception) {
                GTNeverReset.LOG.warn("could not clear TenkeiTech's NEE settings button reference", exception);
            }
            return true;
        });
    }
}
