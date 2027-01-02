package com.xyp.gtneverreset.client.wireless;

import java.util.Arrays;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

import net.minecraft.client.Minecraft;
import net.minecraft.util.StatCollector;

import org.lwjgl.input.Keyboard;

import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.utils.BooleanConsumer;
import com.cleanroommc.modularui.value.BoolValue;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.xyp.gtneverreset.config.ConfigRegistry;
import com.xyp.gtneverreset.config.ScreenThemeConfig;
import com.xyp.gtneverreset.config.WirelessPowerCardConfig;
import com.xyp.gtnrlib.gui.theme.AE2Theme;
import com.xyp.gtnrlib.gui.theme.AE2Theme.Icon;
import com.xyp.gtnrlib.gui.theme.AE2Theme.Variant;
import com.xyp.gtnrlib.gui.theme.ScreenTheme;
import com.xyp.gtnrlib.gui.theme.ae2.IconSource;
import com.xyp.gtnrlib.gui.widget.AE2Button;
import com.xyp.gtnrlib.gui.widget.AECheckbox;
import com.xyp.gtnrlib.gui.widget.IconButton;
import com.xyp.gtnrlib.gui.widget.StepSlider;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
final class WirelessCardSettings {

    static final int MIN_RATIO = 36, MAX_RATIO = 52;
    private static final int WIDTH = 270, HEIGHT = 210, INNER = WIDTH - 20;
    private static final String PREFIX = "gtnr.power.settings.";
    private static final String CONFIG = "gtneverreset.gui.config.general.wireless_power_card.";
    private static final ScreenTheme[] THEMES = { ScreenTheme.AE2_LIGHT, ScreenTheme.AE2_DARK,
        ScreenTheme.AE2_DARK_PURPLE };
    private static final String[] STATUS_KEYS = { "connected", "offline", "no_power", "paused", "unauthorized" };

    private final Runnable onChanged;
    private final int[] hues = new int[STATUS_KEYS.length];
    private ScreenTheme currentTheme;
    private int ratio, density;
    private boolean left, coords, input, source, follow;

    WirelessCardSettings(Runnable onChanged) {
        this.onChanged = onChanged;
        readConfig();
    }

    ModularPanel panel() {
        return new SettingsPanel();
    }

    ScreenTheme theme() {
        return currentTheme;
    }

    Variant variant() {
        return AE2Theme.variant(currentTheme.themeId);
    }

    int ratio() {
        return ratio;
    }

    int rowHeight() {
        return 20 + density * 4;
    }

    boolean left() {
        return left;
    }

    boolean coords() {
        return coords;
    }

    boolean input() {
        return input;
    }

    boolean source() {
        return source;
    }

    boolean follow() {
        return follow;
    }

    void setRatio(int percent) {
        int next = clampRatio(percent);
        if (next != ratio) {
            ratio = next;
            onChanged.run();
        }
    }

    private static int clampRatio(int value) {
        return Math.max(MIN_RATIO, Math.min(MAX_RATIO, value));
    }

    int color(int state, boolean highlighted) {
        int hue = state > 0 && state <= hues.length ? hues[state - 1] : 0;
        return colorOption(state, hue, highlighted);
    }

    private int colorOption(int state, int hue, boolean highlighted) {
        Variant skin = variant();
        boolean light = skin == null || skin == Variant.LIGHT || highlighted && skin != Variant.DARK_PURPLE;
        var colors = (light ? Variant.LIGHT : skin).colors;
        return switch (hue) {
            case 1 -> colors.good();
            case 2 -> colors.warning();
            case 3 -> colors.bad();
            case 4 -> colors.info();
            case 5 -> light ? 0xFF633F86 : 0xFFD7A6FF;
            case 6 -> light ? 0xFF055A63 : 0xFF6EDBD6;
            case 7 -> light ? 0xFF41485A : 0xFFBDC4D4;
            default -> switch (state) {
                    case 1 -> colors.good();
                    case 2, 6 -> colors.warning();
                    case 3, 4, 5 -> colors.bad();
                    default -> colors.text();
                };
        };
    }

    void save() {
        WirelessPowerCardConfig.ratio = ratio;
        WirelessPowerCardConfig.left = left;
        WirelessPowerCardConfig.density = density;
        WirelessPowerCardConfig.coords = coords;
        WirelessPowerCardConfig.input = input;
        WirelessPowerCardConfig.source = source;
        WirelessPowerCardConfig.follow = follow;
        WirelessPowerCardConfig.hues = hues.clone();
        ScreenThemeConfig.wirelessPowerCard = currentTheme;
        ConfigRegistry.save(WirelessPowerCardConfig.class, ScreenThemeConfig.class);
    }

    private void readConfig() {
        currentTheme = ScreenThemeConfig.wirelessPowerCard;
        ratio = clampRatio(WirelessPowerCardConfig.ratio);
        density = Math.max(0, Math.min(2, WirelessPowerCardConfig.density));
        left = WirelessPowerCardConfig.left;
        coords = WirelessPowerCardConfig.coords;
        input = WirelessPowerCardConfig.input;
        source = WirelessPowerCardConfig.source;
        follow = WirelessPowerCardConfig.follow;
        int[] saved = WirelessPowerCardConfig.hues;
        for (int i = 0; i < hues.length; i++) {
            hues[i] = i < saved.length && saved[i] >= 0 && saved[i] <= 7 ? saved[i] : 0;
        }
    }

    private void reset() {
        ratio = 44;
        density = 1;
        coords = input = follow = true;
        left = source = false;
        currentTheme = ScreenTheme.AE2_LIGHT;
        Arrays.fill(hues, 0);
    }

    private static String tr(String key) {
        return StatCollector.translateToLocal(key);
    }

    private final class SettingsPanel extends ModularPanel {

        private int page;
        private boolean applied;

        private SettingsPanel() {
            super("wireless_power_settings");
            size(WIDTH, HEIGHT);
            IDrawable gear = (context, x, y, w, h, style) -> Icon.GEAR.drawIcon(context, style, variant(), x, y, true);
            child(
                gear.asWidget()
                    .pos(8, 5)
                    .size(16));
            // #tr gtnr.power.settings.title
            // # Split view settings
            // # zh_CN 分栏检修设置
            child(label(PREFIX + "title", INNER - 40).pos(28, 7));
            child(
                new IconButton(() -> Icon.CLOSE, this::closeIfOpen).name("settings-close")
                    .pos(245, 5)
                    .size(16));
            child(
                Flow.row()
                    .pos(10, 26)
                    .size(INNER, 18)
                    .childPadding(2)
                    // #tr gtnr.power.settings.layout
                    // # Layout
                    // # zh_CN 布局与显示
                    .child(pageButton(0, PREFIX + "layout"))
                    // #tr gtnr.power.settings.colors
                    // # Colors
                    // # zh_CN 主题与颜色
                    .child(pageButton(1, PREFIX + "colors")));
            child(
                layoutPage().pos(10, 49)
                    .setEnabledIf(w -> page == 0));
            child(
                colorsPage().pos(10, 49)
                    .setEnabledIf(w -> page == 1));
            child(divider().pos(10, 178));
            child(footer().pos(10, 183));
        }

        @Override
        public void onOpen(ModularScreen screen) {
            applied = false;
            page = 0;
            themeOverride(currentTheme.themeId);
            var parent = screen.getMainPanel()
                .getArea();
            int x = WirelessPowerCardPanel.narrow(parent.width, parent.height) ? (parent.width - WIDTH) / 2
                : left ? parent.width - WIDTH - 8 : 8;
            pos(Math.max(0, parent.x + x), Math.max(0, parent.y + parent.height - HEIGHT - 12));
            super.onOpen(screen);
            getContext().removeFocus();
        }

        @Override
        public void onClose() {
            if (!applied) {
                readConfig();
                ModularPanel parent = getScreen().getMainPanel();
                if (parent.isOpen() && !parent.isClosing()) onChanged.run();
            }
            super.onClose();
        }

        @Override
        public boolean disablePanelsBelow() {
            return true;
        }

        @Override
        public boolean onKeyPressed(char character, int key) {
            if (key != Keyboard.KEY_ESCAPE) return super.onKeyPressed(character, key);
            closeIfOpen();
            return true;
        }

        private AE2Button pageButton(int index, String key) {
            return new AE2Button(() -> tr(key), () -> page = index).name("settings-page-" + index)
                .selected(() -> page == index)
                .size(124, 18);
        }

        private Flow layoutPage() {
            Flow page = Flow.column()
                .size(INNER, 125)
                .childPadding(3);
            // #tr gtnr.power.settings.side
            // # Details
            // # zh_CN 详情位置
            page.child(
                options(
                    "side",
                    PREFIX + "side",
                    () -> left ? 1 : 0,
                    i -> left = i == 1,
                    // #tr gtnr.power.settings.right
                    // # Right
                    // # zh_CN 右侧
                    PREFIX + "right",
                    // #tr gtnr.power.settings.left
                    // # Left
                    // # zh_CN 左侧
                    PREFIX + "left"));
            page.child(
                Flow.row()
                    .size(INNER, 18)
                    .childPadding(2)
                    .child(label(CONFIG + "ratio", 66))
                    .child(
                        new StepSlider().name("ratio")
                            .range(MIN_RATIO, MAX_RATIO, MAX_RATIO - MIN_RATIO)
                            .value(() -> ratio, v -> setRatio((int) Math.round(v)))
                            .format(value -> "")
                            .tagWidth(6)
                            .milestones(0)
                            .wheel(true)
                            .size(146, 16))
                    .child(
                        IKey.dynamic(() -> ratio + "%")
                            .asWidget()
                            .textAlign(Alignment.CenterRight)
                            .size(31, 12)));
            page.child(
                options(
                    "density",
                    CONFIG + "density",
                    () -> density,
                    i -> density = i,
                    // #tr gtnr.power.settings.dense
                    // # Dense
                    // # zh_CN 紧凑
                    PREFIX + "dense",
                    // #tr gtnr.power.settings.normal
                    // # Normal
                    // # zh_CN 标准
                    PREFIX + "normal",
                    // #tr gtnr.power.settings.roomy
                    // # Roomy
                    // # zh_CN 宽松
                    PREFIX + "roomy"));
            page.child(divider());
            page.child(
                Flow.row()
                    .size(INNER, 17)
                    .child(checkbox("coords", "coords", () -> coords, v -> coords = v))
                    .child(checkbox("input", "input", () -> input, v -> input = v)));
            page.child(
                Flow.row()
                    .size(INNER, 17)
                    .child(checkbox("src", "source", () -> source, v -> source = v))
                    .child(checkbox("follow", "follow", () -> follow, v -> follow = v)));
            page.child(IKey.dynamic(() -> {
                // #tr gtnr.power.settings.narrow
                // # Width applies on larger screens
                // # zh_CN 小屏点设备查看详情，栏宽在大屏生效
                if (isValid() && WirelessPowerCardPanel.narrow(
                    getScreen().getMainPanel()
                        .getArea().width,
                    getScreen().getMainPanel()
                        .getArea().height))
                    return tr(PREFIX + "narrow");
                // #tr gtnr.power.settings.divider
                // # Drag the divider to resize
                // # zh_CN 也可以直接拖动两栏间的分隔线
                return tr(PREFIX + "divider");
            })
                .asWidget()
                .textAlign(Alignment.Center)
                .size(INNER, 15));
            return page;
        }

        private AECheckbox checkbox(String id, String key, BooleanSupplier read, BooleanConsumer write) {
            return new AECheckbox(() -> tr(CONFIG + key), new BoolValue.Dynamic(read, value -> {
                write.accept(value);
                onChanged.run();
            })).size(122, 12)
                .name("pref-" + id);
        }

        private Flow options(String id, String title, IntSupplier selected, IntConsumer update, String... options) {
            Flow row = Flow.row()
                .size(INNER, 18)
                .childPadding(2)
                .child(label(title, 66));
            for (int i = 0; i < options.length; i++) {
                int index = i;
                row.child(new AE2Button(() -> tr(options[index]), () -> {
                    update.accept(index);
                    onChanged.run();
                }).name(id + "-" + index)
                    .selected(() -> selected.getAsInt() == index)
                    .size(184 / options.length - 2, 18));
            }
            return row;
        }

        private Flow colorsPage() {
            Flow colors = Flow.column()
                .size(INNER, 125)
                .childPadding(2);
            // #tr gtnr.power.settings.theme
            // # Theme
            // # zh_CN 主题
            colors.child(
                options(
                    "skin",
                    PREFIX + "theme",
                    () -> Arrays.asList(THEMES)
                        .indexOf(currentTheme),
                    i -> {
                        currentTheme = THEMES[i];
                        themeOverride(currentTheme.themeId);
                    },
                    // #tr gtnr.power.settings.light
                    // # Light
                    // # zh_CN 浅色
                    PREFIX + "light",
                    // #tr gtnr.power.settings.dark
                    // # Dark
                    // # zh_CN 深色
                    PREFIX + "dark",
                    // #tr gtnr.power.settings.purple
                    // # Purple
                    // # zh_CN 暗紫
                    PREFIX + "purple"));
            for (int state = 1; state <= hues.length; state++) {
                colors.child(colorRow(state));
            }
            // #tr gtnr.power.settings.hint
            // # The first column follows the theme
            // # zh_CN 首列跟随主题，其他列指定状态颜色
            colors.child(
                IKey.lang(PREFIX + "hint")
                    .asWidget()
                    .textAlign(Alignment.Center)
                    .size(INNER, 15));
            return colors;
        }

        private Flow colorRow(int state) {
            String status = "gtnr.power.gui." + STATUS_KEYS[state - 1];
            Flow row = Flow.row()
                .size(INNER, 16)
                .childPadding(2);
            row.child(
                IKey.dynamic(() -> Minecraft.getMinecraft().fontRenderer.trimStringToWidth(tr(status), 76))
                    .asWidget()
                    .color(() -> color(state, false))
                    .textAlign(Alignment.CenterLeft)
                    .size(77, 12));
            for (int i = 0; i <= 7; i++) {
                int hue = i;
                Runnable select = () -> {
                    hues[state - 1] = hue;
                    onChanged.run();
                };
                BooleanSupplier chosen = () -> hues[state - 1] == hue;
                Widget<?> button;
                if (hue == 0) {
                    button = new AE2Button(() -> hueName(0), select).selected(chosen)
                        .size(27, 16);
                } else {
                    IconSource swatch = (context, style, skin, x, y, enabled) -> {
                        GuiDraw.drawRect(x + 3, y + 3, 11, 9, lineColor());
                        GuiDraw.drawRect(x + 4, y + 4, 9, 7, colorOption(state, hue, false));
                    };
                    button = new IconButton(() -> swatch, select).selected(chosen)
                        .size(18, 16);
                }
                row.child(
                    button.name("hue-" + state + "-" + hue)
                        .tooltipBuilder(tooltip -> {
                            tooltip.addLine(tr(status) + " · " + hueName(hue));
                            tooltip.addLine(
                                String.format(Locale.ROOT, "#%06X", colorOption(state, hue, false) & 0xFFFFFF));
                        })
                        .tooltipAutoUpdate(true));
            }
            return row;
        }

        private String hueName(int hue) {
            return switch (hue) {
                // #tr gtnr.power.settings.green
                // # Green
                // # zh_CN 绿色
                case 1 -> tr(PREFIX + "green");
                // #tr gtnr.power.settings.amber
                // # Amber
                // # zh_CN 琥珀色
                case 2 -> tr(PREFIX + "amber");
                // #tr gtnr.power.settings.red
                // # Red
                // # zh_CN 红色
                case 3 -> tr(PREFIX + "red");
                // #tr gtnr.power.settings.blue
                // # Blue
                // # zh_CN 蓝色
                case 4 -> tr(PREFIX + "blue");
                // #tr gtnr.power.settings.violet
                // # Purple
                // # zh_CN 紫色
                case 5 -> tr(PREFIX + "violet");
                // #tr gtnr.power.settings.teal
                // # Teal
                // # zh_CN 青色
                case 6 -> tr(PREFIX + "teal");
                // #tr gtnr.power.settings.gray
                // # Gray
                // # zh_CN 灰色
                case 7 -> tr(PREFIX + "gray");
                // #tr gtnr.power.settings.auto
                // # Auto
                // # zh_CN 默认
                default -> tr(PREFIX + "auto");
            };
        }

        private int lineColor() {
            Variant skin = variant();
            return (skin == null ? Variant.LIGHT : skin).colors.line();
        }

        private Widget<?> divider() {
            IDrawable line = (context, x, y, w, h, style) -> GuiDraw.drawRect(x, y, w, h, lineColor());
            return line.asWidget()
                .size(INNER, 1);
        }

        private Widget<?> label(String key, int width) {
            return IKey.lang(key)
                .asWidget()
                .textAlign(Alignment.CenterLeft)
                .size(width, 12);
        }

        private Flow footer() {
            Flow footer = Flow.row()
                .size(INNER, 19)
                .childPadding(4);
            // #tr gtnr.power.settings.reset
            // # Defaults
            // # zh_CN 恢复默认
            footer.child(new AE2Button(() -> tr(PREFIX + "reset"), () -> {
                WirelessCardSettings.this.reset();
                themeOverride(currentTheme.themeId);
                onChanged.run();
            }).name("settings-reset")
                .size(83, 19));
            footer.child(
                IDrawable.EMPTY.asWidget()
                    .expanded()
                    .height(1));
            footer.child(
                new AE2Button(() -> tr("gui.cancel"), this::closeIfOpen).name("settings-cancel")
                    .size(70, 19));
            // #tr gtnr.power.settings.apply
            // # Apply
            // # zh_CN 应用
            footer.child(new AE2Button(() -> tr(PREFIX + "apply"), () -> {
                save();
                applied = true;
                closeIfOpen();
            }).name("settings-save")
                .size(70, 19));
            return footer;
        }
    }
}
