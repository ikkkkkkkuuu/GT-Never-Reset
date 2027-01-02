package com.xyp.gtneverreset.config;

import com.gtnewhorizon.gtnhlib.config.Config;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtnrlib.gui.theme.AE2Theme;
import com.xyp.gtnrlib.gui.theme.ae2.AE2Look;

// #tr gtneverreset.gui.config.general.wildcard_pattern
// # Wildcard pattern editor
// # zh_CN 通配符样板编辑器
@Config(
    modid = GTNeverReset.MODID,
    category = "wildcard_pattern",
    configSubDirectory = ConfigRegistry.DIRECTORY,
    filename = ConfigRegistry.CLIENT_FILE,
    categoryCulling = false)
@Config.LangKeyPattern(pattern = "gtneverreset.gui.config.general.%cat.%field", fullyQualified = true)
public class WildcardPatternConfig {

    @Config.Comment("Selected material text color from the current theme.")
    @Config.DefaultEnum("INFO")
    // #tr gtneverreset.gui.config.general.wildcard_pattern.materialColor
    // # Material color
    // # zh_CN 选中材料颜色
    @Config.LangKey("gtneverreset.gui.config.general.wildcard_pattern.materialColor")
    public static MaterialColor materialColor = MaterialColor.INFO;

    @Config.Comment("Time between materials during automatic preview playback.")
    @Config.DefaultEnum("ONE_SECOND")
    // #tr gtneverreset.gui.config.general.wildcard_pattern.previewInterval
    // # Preview interval
    // # zh_CN 轮播间隔
    @Config.LangKey("gtneverreset.gui.config.general.wildcard_pattern.previewInterval")
    public static PreviewInterval previewInterval = PreviewInterval.ONE_SECOND;

    @Config.Comment("Show the material's internal name next to its translated name.")
    @Config.DefaultBoolean(true)
    // #tr gtneverreset.gui.config.general.wildcard_pattern.showInternalName
    // # Show internal material names
    // # zh_CN 显示材料内部名
    @Config.LangKey("gtneverreset.gui.config.general.wildcard_pattern.showInternalName")
    public static boolean showInternalName = true;

    @Config.Comment("Show the player inventory in the preview column.")
    @Config.DefaultBoolean(true)
    // #tr gtneverreset.gui.config.general.wildcard_pattern.showInventory
    // # Show player inventory
    // # zh_CN 显示玩家物品栏
    @Config.LangKey("gtneverreset.gui.config.general.wildcard_pattern.showInventory")
    public static boolean showInventory = true;

    @Config.Comment("Reduce vertical spacing in the editor lists.")
    @Config.DefaultBoolean(false)
    // #tr gtneverreset.gui.config.general.wildcard_pattern.compactRows
    // # Compact rows
    // # zh_CN 紧凑行距
    @Config.LangKey("gtneverreset.gui.config.general.wildcard_pattern.compactRows")
    public static boolean compactRows = false;

    @Config.Comment("Show the preview to the left of the editor.")
    @Config.DefaultBoolean(false)
    // #tr gtneverreset.gui.config.general.wildcard_pattern.swapColumns
    // # Swap columns
    // # zh_CN 左右分栏互换
    @Config.LangKey("gtneverreset.gui.config.general.wildcard_pattern.swapColumns")
    public static boolean swapColumns = false;

    public enum MaterialColor {

        INFO,
        GOOD,
        WARNING,
        BAD;

        public int color(AE2Look look) {
            AE2Theme.Variant variant = look.variant();
            AE2Theme.Colors colors = variant == null ? AE2Theme.Variant.LIGHT.colors : variant.colors;
            return switch (this) {
                case INFO -> colors.info();
                case GOOD -> colors.good();
                case WARNING -> colors.warning();
                case BAD -> colors.bad();
            };
        }
    }

    public enum PreviewInterval {

        ONE_SECOND(20),
        TWO_SECONDS(40),
        FIVE_SECONDS(100);

        public final int ticks;

        PreviewInterval(int ticks) {
            this.ticks = ticks;
        }
    }
}
