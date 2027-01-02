package com.xyp.gtneverreset.config;

import com.gtnewhorizon.gtnhlib.config.Config;
import com.xyp.gtneverreset.GTNeverReset;

// #tr gtneverreset.gui.config.general.wireless_power_card
// # Wireless power card display
// # zh_CN 无线电网卡显示
@Config.LangKey("gtneverreset.gui.config.general.wireless_power_card")
@Config(
    modid = GTNeverReset.MODID,
    category = "wireless_power_card",
    configSubDirectory = ConfigRegistry.DIRECTORY,
    filename = ConfigRegistry.CLIENT_FILE,
    categoryCulling = false)
public class WirelessPowerCardConfig {

    @Config.Comment("详情栏占两栏总宽度的百分比")
    @Config.DefaultInt(44)
    @Config.RangeInt(min = 36, max = 52)
    // #tr gtneverreset.gui.config.general.wireless_power_card.ratio
    // # Details width
    // # zh_CN 详情宽度
    @Config.LangKey("gtneverreset.gui.config.general.wireless_power_card.ratio")
    public static int ratio = 44;

    @Config.Comment("将详情栏放在设备列表左侧")
    @Config.DefaultBoolean(false)
    // #tr gtneverreset.gui.config.general.wireless_power_card.left
    // # Show details on the left
    // # zh_CN 详情栏靠左
    @Config.LangKey("gtneverreset.gui.config.general.wireless_power_card.left")
    public static boolean left;

    @Config.Comment("设备列表行距。0 紧凑，1 标准，2 宽松")
    @Config.DefaultInt(1)
    @Config.RangeInt(min = 0, max = 2)
    // #tr gtneverreset.gui.config.general.wireless_power_card.density
    // # Row spacing
    // # zh_CN 行距
    @Config.LangKey("gtneverreset.gui.config.general.wireless_power_card.density")
    public static int density = 1;

    @Config.Comment("设备列表显示维度和坐标")
    @Config.DefaultBoolean(true)
    // #tr gtneverreset.gui.config.general.wireless_power_card.coords
    // # Show coordinates
    // # zh_CN 显示坐标
    @Config.LangKey("gtneverreset.gui.config.general.wireless_power_card.coords")
    public static boolean coords = true;

    @Config.Comment("设备列表显示近一秒平均无线供电量")
    @Config.DefaultBoolean(true)
    // #tr gtneverreset.gui.config.general.wireless_power_card.input
    // # Show input rate
    // # zh_CN 显示供电量
    @Config.LangKey("gtneverreset.gui.config.general.wireless_power_card.input")
    public static boolean input = true;

    @Config.Comment("设备列表显示设备当前的供电源")
    @Config.DefaultBoolean(false)
    // #tr gtneverreset.gui.config.general.wireless_power_card.source
    // # Show source
    // # zh_CN 显示供电源
    @Config.LangKey("gtneverreset.gui.config.general.wireless_power_card.source")
    public static boolean source;

    @Config.Comment("查看多方块时优先选中供电异常的能源仓")
    @Config.DefaultBoolean(true)
    // #tr gtneverreset.gui.config.general.wireless_power_card.follow
    // # Focus faults
    // # zh_CN 优先选中异常仓
    @Config.LangKey("gtneverreset.gui.config.general.wireless_power_card.follow")
    public static boolean follow = true;

    @Config.Comment({ "依次设置已连接、区块未加载、电量不足、已暂停、未授权的颜色。", "0 主题默认，1 绿色，2 琥珀色，3 红色，4 蓝色，5 紫色，6 青色，7 灰色。" })
    @Config.DefaultIntList({ 0, 0, 0, 0, 0 })
    @Config.RangeInt(min = 0, max = 7)
    // #tr gtneverreset.gui.config.general.wireless_power_card.hues
    // # Device status colors
    // # zh_CN 设备状态颜色
    @Config.LangKey("gtneverreset.gui.config.general.wireless_power_card.hues")
    public static int[] hues = { 0, 0, 0, 0, 0 };
}
