package com.xyp.gtneverreset.client.gui.radialmenu;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.resources.I18n;

import com.xyp.gtneverreset.client.radialmenu.ActionField;
import com.xyp.gtneverreset.client.radialmenu.ActionSpec;
import com.xyp.gtneverreset.client.radialmenu.ActionType;
import com.xyp.gtneverreset.client.radialmenu.ActionTypes;
import com.xyp.gtneverreset.client.radialmenu.Placeholders;
import com.xyp.gtneverreset.client.radialmenu.profile.ProfileManager;
import com.xyp.gtneverreset.client.radialmenu.profile.ProfileStorage;
import com.xyp.gtneverreset.config.ClientConfig;
import com.xyp.gtnrlib.gui.wheel.StyleResolver;
import com.xyp.gtnrlib.gui.wheel.WheelColors;
import com.xyp.gtnrlib.gui.widget.RadialUi;
import com.xyp.gtnrlib.utils.Colors;

import cpw.mods.fml.client.config.GuiSlider;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
final class RadialFieldControls {

    static final int CLEAR_WIDTH = 20;

    static boolean hasClear(ActionField field) {
        return field.kind == ActionField.Kind.Color;
    }

    static boolean isRelevant(ActionField field, ActionSpec spec) {
        if (!ActionTypes.PARAM_SLOT_COUNT.equals(field.key) || spec == null) {
            return true;
        }
        return !"dynamic".equalsIgnoreCase(spec.getString(ActionTypes.PARAM_SLOT_MODE, ""));
    }

    static boolean standsApart(ActionField field) {
        return field.kind == ActionField.Kind.Accent;
    }

    /** Whether the field is shown as a button rather than something typed into. */
    static boolean isButton(ActionField field) {
        switch (field.kind) {
            case KeybindRef:
            case MultilineString:
            case Code:
            case Enum:
            case ProfileRef:
            case Color:
            case Accent:
                return true;
            default:
                return false;
        }
    }

    static int stepAfter(ActionField field, ActionField next) {
        boolean grouped = next != null && field.kind == ActionField.Kind.Boolean
            && next.kind == ActionField.Kind.Boolean;
        return grouped ? RadialUi.GROUP_STEP : RadialUi.STEP;
    }

    static boolean pickerHasAlpha(ActionField field) {
        return field.kind != ActionField.Kind.Accent;
    }

    /** Fills in what a descriptor cannot carry: a default that depends on the client rather than on the type. */
    static void applyClientDefaults(ActionSpec spec) {
        ActionType type = ActionTypes.get(spec == null ? null : spec.type);
        if (type == null) {
            return;
        }
        for (ActionField field : type.fields) {
            if (field.kind == ActionField.Kind.ProfileRef && isBlank(spec.getString(field.key, ""))) {
                spec.set(field.key, ProfileManager.activeName());
            }
        }
    }

    static List<String> profileOptions() {
        List<String> options = new ArrayList<>(ProfileStorage.listProfileNames());
        options.add("");
        return options;
    }

    static String buttonLabel(ActionField field, String current) {
        switch (field.kind) {
            case KeybindRef:
                return current == null || current.isEmpty() ? I18n.format("gtnrlib.gui.keybind.pick")
                    : I18n.format(current);
            case ProfileRef:
                // #tr gtnr.radialmenu.action.profile_switch.next
                // # Next profile
                // # zh_CN 下一个配置
                return isBlank(current) ? I18n.format("gtnr.radialmenu.action.profile_switch.next") : current;
            case MultilineString:
                // #tr gtnr.radialmenu.editor.edit_lines
                // # Edit lines (%d)
                // # zh_CN 编辑行 (%d)
                return I18n.format("gtnr.radialmenu.editor.edit_lines", Placeholders.splitLines(current).length);
            case Code:
                return I18n
                    // #tr gtnr.radialmenu.editor.edit_script
                    // # Edit script (%d lines)
                    // # zh_CN 编辑脚本（%d 行）
                    .format(
                        "gtnr.radialmenu.editor.edit_script",
                        current == null ? 0 : current.split("\r?\n", -1).length);
            case Color:
                // #tr gtnr.radialmenu.editor.inherit
                // # Inherit
                // # zh_CN 继承
                return isBlank(current) ? I18n.format("gtnr.radialmenu.editor.inherit") : current;
            case Accent:
                // Nothing is stored, so there is no value to show - only the offer.
                // #tr gtnr.radialmenu.editor.pick_accent
                // # Fill in from a color...
                // # zh_CN 从颜色填充...
                return I18n.format("gtnr.radialmenu.editor.pick_accent");
            case Enum:
                return localizedValue(field, current);
            default:
                return current == null ? "" : current;
        }
    }

    static String localizedValue(ActionField field, String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        String key = field.valueLabelKey(value);
        String translated = I18n.format(key);
        return translated.equals(key) ? value : translated;
    }

    static GuiSlider slider(int id, int x, int y, int width, int height, ActionField field, String current) {
        int value = parseInt(current, parseInt(field.defaultValue, field.min));
        return new GuiSlider(
            id,
            x,
            y,
            width,
            height,
            "",
            "",
            field.min,
            field.max,
            Math.max(field.min, Math.min(field.max, value)),
            false,
            true);
    }

    static void applyAccent(ActionSpec spec, ActionField field, String accent) {
        if (isBlank(accent)) {
            return;
        }
        WheelColors derived = derive(accent);
        for (String key : field.options) {
            spec.set(key, String.format("#%08X", Integer.valueOf(colorFor(key, derived))));
        }
        spec.set(field.key, "");
    }

    static WheelColors derive(String accent) {
        return ClientConfig.radialMenu.colors.defaultColors()
            .fromAccent(Colors.parseArgb(accent, 0xFFFFFF) & 0x00FFFFFF, ClientConfig.radialMenu.accent.coefficients());
    }

    static int colorFor(String key, WheelColors colors) {
        if (ActionTypes.PARAM_HIGHLIGHT_COLOR.equals(key)) {
            return colors.highlight;
        }
        if (ActionTypes.PARAM_BORDER_COLOR.equals(key)) {
            return colors.border;
        }
        if (ActionTypes.PARAM_HIGHLIGHT_BORDER_COLOR.equals(key)) {
            return colors.highlightBorder;
        }
        if (ActionTypes.PARAM_BACKGROUND_COLOR.equals(key)) {
            return colors.background;
        }
        return colors.ring;
    }

    static boolean colorEnabled(String key) {
        return switchFor(key) == null;
    }

    /** Why a colour cannot be edited: the name of the setting that switched its part of the wheel off. */
    static String colorOffTip(String key) {
        String setting = switchFor(key);
        // #tr gtnr.radialmenu.editor.color_off.tooltip
        // # %s is disabled in Wheel settings. This color is kept until it is enabled again
        // # zh_CN 轮盘设置中的 %s 已关闭；此颜色在重新启用后生效
        return setting == null ? null : I18n.format("gtnr.radialmenu.editor.color_off.tooltip", setting);
    }

    /** The setting that has to be on for this colour to be drawn, or null when it is always drawn. */
    private static String switchFor(String key) {
        if (ActionTypes.PARAM_BORDER_COLOR.equals(key)) {
            // #tr gtnr.radialmenu.editor.switch.draw_outline
            // # Draw outline
            // # zh_CN 绘制外框
            return ClientConfig.radialMenu.wheel.drawOutline ? null
                : I18n.format("gtnr.radialmenu.editor.switch.draw_outline");
        }
        if (ActionTypes.PARAM_HIGHLIGHT_BORDER_COLOR.equals(key)) {
            // #tr gtnr.radialmenu.editor.switch.draw_highlight_outline
            // # Draw highlight outline
            // # zh_CN 绘制高亮外框
            return ClientConfig.radialMenu.wheel.drawHighlightOutline ? null
                : I18n.format("gtnr.radialmenu.editor.switch.draw_highlight_outline");
        }
        if (ActionTypes.PARAM_BACKGROUND_COLOR.equals(key)) {
            // #tr gtnr.radialmenu.editor.switch.dim_background
            // # Dim background
            // # zh_CN 背景压暗
            return ClientConfig.radialMenu.wheel.dimBackground ? null
                : I18n.format("gtnr.radialmenu.editor.switch.dim_background");
        }
        return null;
    }

    /** What a colour field is actually drawn with when it is left blank: the profile's, or the mod's. */
    static int inheritedColor(String key) {
        return colorFor(
            key,
            StyleResolver.resolve(ClientConfig.radialMenu.colors.defaultColors(), ProfileManager.active().style, null));
    }

    private static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value.trim());
        } catch (RuntimeException broken) {
            return fallback;
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim()
            .isEmpty();
    }
}
