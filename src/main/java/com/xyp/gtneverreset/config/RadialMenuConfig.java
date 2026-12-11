package com.xyp.gtneverreset.config;

import com.gtnewhorizon.gtnhlib.config.Config;
import com.gtnewhorizon.gtnhlib.config.Config.Comment;
import com.xyp.gtneverreset.utils.enums.SlotPlate;
import com.xyp.gtnrlib.gui.wheel.AccentCoefficients;
import com.xyp.gtnrlib.gui.wheel.RevealAnimation;
import com.xyp.gtnrlib.gui.wheel.WheelColors;
import com.xyp.gtnrlib.utils.Colors;

@Comment("仅影响本客户端的轮盘菜单")
public class RadialMenuConfig {

    // #tr gtneverreset.config.radialmenu.wheel
    // # Wheel Appearance
    // # zh_CN 轮盘外观
    @Config.LangKey("gtneverreset.config.radialmenu.wheel")
    @Comment("轮盘外观")
    public final Wheel wheel = new Wheel();
    // #tr gtneverreset.config.radialmenu.colors
    // # Wheel Colors
    // # zh_CN 轮盘颜色
    @Config.LangKey("gtneverreset.config.radialmenu.colors")
    @Comment("轮盘颜色")
    public final RadialColors colors = new RadialColors();
    // #tr gtneverreset.config.radialmenu.accent
    // # Accent Parameters
    // # zh_CN 主题色参数
    @Config.LangKey("gtneverreset.config.radialmenu.accent")
    @Comment("主题色参数")
    public final Accent accent = new Accent();
    // #tr gtneverreset.config.radialmenu.animation
    // # Wheel Animation
    // # zh_CN 轮盘动画
    @Config.LangKey("gtneverreset.config.radialmenu.animation")
    @Comment("轮盘动画")
    public final Animation animation = new Animation();

    // #tr gtneverreset.config.radialmenu.release_to_select
    // # Release Key To Select
    // # zh_CN 松开轮盘键直接执行
    @Config.LangKey("gtneverreset.config.radialmenu.release_to_select")
    @Config.Comment("松开轮盘键时执行选中动作；关闭后需点击执行。")
    @Config.DefaultBoolean(true)
    @Config.Order(1)
    public boolean releaseToSelect = true;

    // #tr gtneverreset.config.radialmenu.scroll_to_select
    // # Scroll Wheel To Select
    // # zh_CN 滚轮切换选中项
    @Config.LangKey("gtneverreset.config.radialmenu.scroll_to_select")
    @Config.Comment("使用鼠标滚轮选择项目，此模式下子菜单会替换当前轮盘。")
    @Config.DefaultBoolean(false)
    @Config.Order(2)
    public boolean scrollToSelect = false;

    // #tr gtneverreset.config.radialmenu.right_click_to_edit
    // # Right-Click To Edit
    // # zh_CN 右键直接编辑槽位
    @Config.LangKey("gtneverreset.config.radialmenu.right_click_to_edit")
    @Config.Comment("右键打开编辑器；关闭后使用 Shift 加左键编辑。")
    @Config.DefaultBoolean(false)
    @Config.Order(3)
    public boolean rightClickToEdit = false;

    // #tr gtneverreset.config.radialmenu.inline_hover_delay_ms
    // # Submenu Hover Delay (ms)
    // # zh_CN 子菜单悬停展开延迟（毫秒）
    @Config.LangKey("gtneverreset.config.radialmenu.inline_hover_delay_ms")
    @Config.Comment("悬停多久后展开外环子菜单，单位毫秒；0 表示立即展开。")
    @Config.DefaultInt(150)
    @Config.RangeInt(min = 0, max = 2000)
    @Config.Order(4)
    public int inlineHoverDelayMs = 150;

    // #tr gtneverreset.config.radialmenu.allow_input_while_open
    // # Allow Movement While Open
    // # zh_CN 打开轮盘时允许移动
    @Config.LangKey("gtneverreset.config.radialmenu.allow_input_while_open")
    @Config.Comment("打开轮盘时继续响应移动等游戏按键。")
    @Config.DefaultBoolean(true)
    @Config.Order(5)
    public boolean allowInputWhileOpen = true;

    // #tr gtneverreset.config.radialmenu.center_cursor_on_open
    // # Center Cursor On Open
    // # zh_CN 打开时鼠标居中
    @Config.LangKey("gtneverreset.config.radialmenu.center_cursor_on_open")
    @Config.Comment("打开轮盘时自动将鼠标移到屏幕中心。")
    @Config.DefaultBoolean(true)
    @Config.Order(6)
    public boolean centerCursorOnOpen = true;

    // #tr gtneverreset.config.radialmenu.lend_key_code_to_unbound
    // # Emulate F15 For Unbound Keys
    // # zh_CN 未绑定按键借用 F15 兼容
    @Config.LangKey("gtneverreset.config.radialmenu.lend_key_code_to_unbound")
    @Config.Comment("触发未绑定快捷键的动作时，临时模拟 F15 按键，以兼容不支持空键位的模组。")
    @Config.DefaultBoolean(true)
    @Config.Order(7)
    public boolean lendKeyCodeToUnbound = true;

    // #tr gtneverreset.config.radialmenu.enable_scripts
    // # Enable Lua Scripts
    // # zh_CN 允许运行 Lua 脚本
    @Config.LangKey("gtneverreset.config.radialmenu.enable_scripts")
    @Config.Comment("允许执行配置中的 Lua 脚本；脚本可以发送聊天和命令。")
    @Config.DefaultBoolean(true)
    @Config.Order(8)
    public boolean enableScripts = true;

    // #tr gtneverreset.config.radialmenu.log_key_state
    // # Log Simulated Key State
    // # zh_CN 记录模拟按键日志（调试）
    @Config.LangKey("gtneverreset.config.radialmenu.log_key_state")
    @Config.Comment("在日志中记录轮盘模拟按键和潜行状态，仅排查模组冲突时开启。")
    @Config.DefaultBoolean(false)
    @Config.Order(9)
    public boolean logKeyState = false;

    public static class Wheel {

        // #tr gtneverreset.config.radialmenu.wheel.outer_radius
        // # Outer Radius
        // # zh_CN 轮盘外半径
        @Config.LangKey("gtneverreset.config.radialmenu.wheel.outer_radius")
        @Config.Comment("轮盘外半径，单位为 GUI 像素。")
        @Config.DefaultInt(80)
        @Config.RangeInt(min = 32, max = 240)
        @Config.Order(1)
        public int outerRadius = 80;

        // #tr gtneverreset.config.radialmenu.wheel.inner_radius
        // # Inner Radius
        // # zh_CN 轮盘内半径
        @Config.LangKey("gtneverreset.config.radialmenu.wheel.inner_radius")
        @Config.Comment("轮盘内半径；中心圆区域不选中任何项目。")
        @Config.DefaultInt(32)
        @Config.RangeInt(min = 8, max = 200)
        @Config.Order(2)
        public int innerRadius = 32;

        // #tr gtneverreset.config.radialmenu.wheel.sector_gap
        // # Sector Gap
        // # zh_CN 扇区间距
        @Config.LangKey("gtneverreset.config.radialmenu.wheel.sector_gap")
        @Config.Comment("扇区之间的视觉间距，单位为 GUI 像素；不影响实际点击判定。")
        @Config.DefaultFloat(4.5f)
        @Config.RangeFloat(min = 0f, max = 12f)
        @Config.Order(3)
        public float sectorGap = 4.5f;

        // #tr gtneverreset.config.radialmenu.wheel.inline_ring_spacing
        // # Submenu Ring Spacing
        // # zh_CN 外环子菜单间距
        @Config.LangKey("gtneverreset.config.radialmenu.wheel.inline_ring_spacing")
        @Config.Comment("外环子菜单与主轮盘之间的间距，单位为 GUI 像素。")
        @Config.DefaultInt(2)
        @Config.RangeInt(min = 0, max = 32)
        @Config.Order(6)
        public int inlineRingSpacing = 2;

        // #tr gtneverreset.config.radialmenu.wheel.border_width
        // # Outline Width
        // # zh_CN 边线宽度
        @Config.LangKey("gtneverreset.config.radialmenu.wheel.border_width")
        @Config.Comment("轮盘边线宽度，单位为 GUI 像素。")
        @Config.DefaultInt(1)
        @Config.RangeInt(min = 1, max = 6)
        @Config.Order(4)
        public int borderWidth = 1;

        // #tr gtneverreset.config.radialmenu.wheel.draw_outline
        // # Draw Outline
        // # zh_CN 绘制外框与分隔线
        @Config.LangKey("gtneverreset.config.radialmenu.wheel.draw_outline")
        @Config.Comment("绘制轮盘边缘和扇区分隔线。")
        @Config.DefaultBoolean(true)
        @Config.Order(5)
        public boolean drawOutline = true;

        // #tr gtneverreset.config.radialmenu.wheel.draw_highlight_outline
        // # Draw Highlight Outline
        // # zh_CN 绘制高亮外框
        @Config.LangKey("gtneverreset.config.radialmenu.wheel.draw_highlight_outline")
        @Config.Comment("绘制选中扇区的边线。")
        @Config.DefaultBoolean(true)
        @Config.Order(7)
        public boolean drawHighlightOutline = true;

        // #tr gtneverreset.config.radialmenu.wheel.smooth_edges
        // # Smooth Edges
        // # zh_CN 平滑轮盘边缘
        @Config.LangKey("gtneverreset.config.radialmenu.wheel.smooth_edges")
        @Config.Comment("使用 1 像素渐变抗锯齿，让轮盘边缘更平滑。")
        @Config.DefaultBoolean(false)
        @Config.Order(8)
        public boolean smoothEdges = false;

        // #tr gtneverreset.config.radialmenu.wheel.icon_size
        // # Icon Size
        // # zh_CN 图标大小
        @Config.LangKey("gtneverreset.config.radialmenu.wheel.icon_size")
        @Config.Comment("轮盘图标尺寸，单位为 GUI 像素；背景槽位同步缩放。")
        @Config.DefaultInt(16)
        @Config.RangeInt(min = 8, max = 48)
        @Config.Order(9)
        public int iconSize = 16;

        // #tr gtneverreset.config.radialmenu.wheel.slot_plate
        // # Icon Slot Frame
        // # zh_CN 图标背景槽框
        @Config.LangKey("gtneverreset.config.radialmenu.wheel.slot_plate")
        @Config.Comment("图标背景：NONE 无，SLOT 槽位，HOTBAR 选中高亮，SELECTED 全部高亮。")
        @Config.DefaultEnum("NONE")
        @Config.Order(10)
        public SlotPlate slotPlate = SlotPlate.NONE;

        // #tr gtneverreset.config.radialmenu.wheel.dim_background
        // # Dim Background
        // # zh_CN 背景压暗遮罩
        @Config.LangKey("gtneverreset.config.radialmenu.wheel.dim_background")
        @Config.Comment("打开轮盘时在画面后方绘制半透明暗色遮罩。")
        @Config.DefaultBoolean(false)
        @Config.Order(11)
        public boolean dimBackground = false;

        public int effectiveInnerRadius() {
            return Math.min(innerRadius, outerRadius - 8);
        }

        public int effectiveIconSize() {
            return Math.max(4, iconSize);
        }
    }

    public static class RadialColors {

        // #tr gtneverreset.config.radialmenu.colors.ring_color
        // # Ring Fill Color
        // # zh_CN 轮盘填充颜色
        @Config.LangKey("gtneverreset.config.radialmenu.colors.ring_color")
        @Config.Comment("轮盘填充颜色，格式 0xAARRGGBB。")
        @Config.DefaultString("0xBF11151E")
        @Config.Order(1)
        public String ringColor = "0xBF11151E";

        // #tr gtneverreset.config.radialmenu.colors.border_color
        // # Outline Color
        // # zh_CN 轮盘边线颜色
        @Config.LangKey("gtneverreset.config.radialmenu.colors.border_color")
        @Config.Comment("轮盘边线颜色，格式 0xAARRGGBB；透明时隐藏。")
        @Config.DefaultString("0x60FFFFFF")
        @Config.Order(2)
        public String borderColor = "0x60FFFFFF";

        // #tr gtneverreset.config.radialmenu.colors.highlight_color
        // # Highlight Fill Color
        // # zh_CN 选中扇区填充颜色
        @Config.LangKey("gtneverreset.config.radialmenu.colors.highlight_color")
        @Config.Comment("选中扇区的填充颜色，格式 0xAARRGGBB。")
        @Config.DefaultString("0xCCF472B6")
        @Config.Order(3)
        public String highlightColor = "0xCCF472B6";

        // #tr gtneverreset.config.radialmenu.colors.highlight_border_color
        // # Highlight Outline Color
        // # zh_CN 选中扇区边线颜色
        @Config.LangKey("gtneverreset.config.radialmenu.colors.highlight_border_color")
        @Config.Comment("选中扇区的边线颜色，格式 0xAARRGGBB。")
        @Config.DefaultString("0xCCFFFFFF")
        @Config.Order(4)
        public String highlightBorderColor = "0xCCFFFFFF";

        // #tr gtneverreset.config.radialmenu.colors.background_color
        // # Background Tint Color
        // # zh_CN 背景遮罩颜色
        @Config.LangKey("gtneverreset.config.radialmenu.colors.background_color")
        @Config.Comment("轮盘背景遮罩颜色，格式 0xAARRGGBB；需启用背景压暗遮罩。")
        @Config.DefaultString("0x80101010")
        @Config.Order(5)
        public String backgroundColor = "0x80101010";

        // #tr gtneverreset.config.radialmenu.colors.icon_color
        // # Default Icon Tint
        // # zh_CN 默认图标染色
        @Config.LangKey("gtneverreset.config.radialmenu.colors.icon_color")
        @Config.Comment("图标默认染色，格式 #RRGGBB；不改变物品图标。")
        @Config.DefaultString("#FFFFFF")
        @Config.Order(6)
        public String iconColor = "#FFFFFF";

        public WheelColors defaultColors() {
            return new WheelColors(
                Colors.parseArgb(ringColor, 0xBF11151E),
                Colors.parseArgb(highlightColor, 0xCCF472B6),
                Colors.parseArgb(borderColor, 0x60FFFFFF),
                Colors.parseArgb(highlightBorderColor, 0xCCFFFFFF),
                Colors.parseArgb(backgroundColor, 0x80101010),
                Colors.parseArgb(iconColor, 0xFFFFFFFF));
        }
    }

    public static class Accent {

        // #tr gtneverreset.config.radialmenu.accent.ring_alpha
        // # Ring Opacity
        // # zh_CN 轮盘不透明度
        @Config.LangKey("gtneverreset.config.radialmenu.accent.ring_alpha")
        @Config.Comment("主题色生成的轮盘不透明度，范围 0 至 255。")
        @Config.DefaultInt(153)
        @Config.RangeInt(min = 0, max = 255)
        @Config.Order(1)
        public int ringAlpha = 153;

        // #tr gtneverreset.config.radialmenu.accent.ring_brightness
        // # Ring Brightness
        // # zh_CN 轮盘亮度
        @Config.LangKey("gtneverreset.config.radialmenu.accent.ring_brightness")
        @Config.Comment("主题色生成的轮盘亮度，单位为主题色亮度百分比。")
        @Config.DefaultInt(18)
        @Config.RangeInt(min = 0, max = 200)
        @Config.Order(2)
        public int ringBrightness = 18;

        // #tr gtneverreset.config.radialmenu.accent.border_alpha
        // # Outline Opacity
        // # zh_CN 边线不透明度
        @Config.LangKey("gtneverreset.config.radialmenu.accent.border_alpha")
        @Config.Comment("主题色生成的边线不透明度，范围 0 至 255。")
        @Config.DefaultInt(96)
        @Config.RangeInt(min = 0, max = 255)
        @Config.Order(3)
        public int borderAlpha = 96;

        // #tr gtneverreset.config.radialmenu.accent.border_brightness
        // # Outline Brightness
        // # zh_CN 边线亮度
        @Config.LangKey("gtneverreset.config.radialmenu.accent.border_brightness")
        @Config.Comment("主题色生成的边线亮度，单位为主题色亮度百分比。")
        @Config.DefaultInt(140)
        @Config.RangeInt(min = 0, max = 200)
        @Config.Order(4)
        public int borderBrightness = 140;

        // #tr gtneverreset.config.radialmenu.accent.highlight_alpha
        // # Highlight Opacity
        // # zh_CN 高亮不透明度
        @Config.LangKey("gtneverreset.config.radialmenu.accent.highlight_alpha")
        @Config.Comment("主题色生成的高亮不透明度，范围 0 至 255。")
        @Config.DefaultInt(204)
        @Config.RangeInt(min = 0, max = 255)
        @Config.Order(5)
        public int highlightAlpha = 204;

        // #tr gtneverreset.config.radialmenu.accent.highlight_brightness
        // # Highlight Brightness
        // # zh_CN 高亮亮度
        @Config.LangKey("gtneverreset.config.radialmenu.accent.highlight_brightness")
        @Config.Comment("主题色生成的高亮亮度，单位为主题色亮度百分比。")
        @Config.DefaultInt(100)
        @Config.RangeInt(min = 0, max = 200)
        @Config.Order(6)
        public int highlightBrightness = 100;

        // #tr gtneverreset.config.radialmenu.accent.highlight_border_alpha
        // # Highlight Outline Opacity
        // # zh_CN 高亮边线不透明度
        @Config.LangKey("gtneverreset.config.radialmenu.accent.highlight_border_alpha")
        @Config.Comment("主题色生成的高亮边线不透明度，范围 0 至 255。")
        @Config.DefaultInt(204)
        @Config.RangeInt(min = 0, max = 255)
        @Config.Order(7)
        public int highlightBorderAlpha = 204;

        // #tr gtneverreset.config.radialmenu.accent.highlight_border_brightness
        // # Highlight Outline Brightness
        // # zh_CN 高亮边线亮度
        @Config.LangKey("gtneverreset.config.radialmenu.accent.highlight_border_brightness")
        @Config.Comment("主题色生成的高亮边线亮度，单位为主题色亮度百分比。")
        @Config.DefaultInt(160)
        @Config.RangeInt(min = 0, max = 200)
        @Config.Order(8)
        public int highlightBorderBrightness = 160;

        // #tr gtneverreset.config.radialmenu.accent.background_alpha
        // # Background Opacity
        // # zh_CN 背景不透明度
        @Config.LangKey("gtneverreset.config.radialmenu.accent.background_alpha")
        @Config.Comment("主题色生成的背景不透明度，范围 0 至 255。")
        @Config.DefaultInt(128)
        @Config.RangeInt(min = 0, max = 255)
        @Config.Order(9)
        public int backgroundAlpha = 128;

        // #tr gtneverreset.config.radialmenu.accent.background_brightness
        // # Background Brightness
        // # zh_CN 背景亮度
        @Config.LangKey("gtneverreset.config.radialmenu.accent.background_brightness")
        @Config.Comment("主题色生成的背景亮度，单位为主题色亮度百分比。")
        @Config.DefaultInt(8)
        @Config.RangeInt(min = 0, max = 200)
        @Config.Order(10)
        public int backgroundBrightness = 8;

        public AccentCoefficients coefficients() {
            return new AccentCoefficients(
                new AccentCoefficients.Tone(ringAlpha, ringBrightness),
                new AccentCoefficients.Tone(highlightAlpha, highlightBrightness),
                new AccentCoefficients.Tone(borderAlpha, borderBrightness),
                new AccentCoefficients.Tone(highlightBorderAlpha, highlightBorderBrightness),
                new AccentCoefficients.Tone(backgroundAlpha, backgroundBrightness));
        }
    }

    public static class Animation {

        // #tr gtneverreset.config.radialmenu.animation.reveal
        // # Reveal Animation
        // # zh_CN 展开动画
        @Config.LangKey("gtneverreset.config.radialmenu.animation.reveal")
        @Config.Comment("展开动画：NONE 无、FADE 淡入、ZOOM 缩放、STAGGER_CW 顺时针依次、STAGGER_CCW 逆时针依次、STAGGER_BOTH 双向依次。")
        @Config.DefaultEnum("ZOOM")
        @Config.Order(1)
        public RevealAnimation revealAnimation = RevealAnimation.ZOOM;

        // #tr gtneverreset.config.radialmenu.animation.reveal_duration_ms
        // # Reveal Duration (ms)
        // # zh_CN 展开动画时长（毫秒）
        @Config.LangKey("gtneverreset.config.radialmenu.animation.reveal_duration_ms")
        @Config.Comment("展开动画总时长，单位毫秒；0 表示立即完成。")
        @Config.DefaultInt(180)
        @Config.RangeInt(min = 0, max = 2000)
        @Config.Order(2)
        public int revealDurationMs = 180;

        // #tr gtneverreset.config.radialmenu.animation.hover_push
        // # Hover Push Distance
        // # zh_CN 选中扇区弹出距离
        @Config.LangKey("gtneverreset.config.radialmenu.animation.hover_push")
        @Config.Comment("选中扇区向外弹出的距离，单位为 GUI 像素。")
        @Config.DefaultInt(4)
        @Config.RangeInt(min = 0, max = 20)
        @Config.Order(3)
        public int hoverPush = 4;

        // #tr gtneverreset.config.radialmenu.animation.hover_duration_ms
        // # Hover Push Duration (ms)
        // # zh_CN 选中弹出动画时长（毫秒）
        @Config.LangKey("gtneverreset.config.radialmenu.animation.hover_duration_ms")
        @Config.Comment("选中扇区弹出动画时长，单位毫秒；0 表示立即完成。")
        @Config.DefaultInt(120)
        @Config.RangeInt(min = 0, max = 2000)
        @Config.Order(4)
        public int hoverDurationMs = 120;
    }
}
