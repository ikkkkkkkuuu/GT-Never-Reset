package com.xyp.gtneverreset.config;

import com.gtnewhorizon.gtnhlib.config.Config;
import com.gtnewhorizon.gtnhlib.config.Config.Comment;
import com.gtnewhorizon.gtnhlib.config.Config.DefaultBoolean;
import com.gtnewhorizon.gtnhlib.config.Config.DefaultInt;
import com.gtnewhorizon.gtnhlib.config.Config.RangeInt;
import com.gtnewhorizon.gtnhlib.config.Config.RequiresMcRestart;
import com.gtnewhorizon.gtnhlib.config.Config.Sync;

// #tr gtneverreset.gui.config.general.gregtech
// # GregTech
// # zh_CN GregTech
@Config(
    modid = "gtneverreset",
    category = "gregtech",
    configSubDirectory = ConfigRegistry.DIRECTORY,
    filename = ConfigRegistry.MACHINE_FILE,
    categoryCulling = false)
@Config.LangKeyPattern(pattern = "gtneverreset.gui.config.general.%cat.%field", fullyQualified = true)
public final class GregTechConfig {

    @Config.Ignore
    public static final int MAX_MODERN_FLUID_TANK_MULTIPLIER = 200;

    // #tr gtneverreset.gui.config.general.gregtech.recipeThreadFillBudgetMicros
    // # Shared multiblock recipe launch budget per server tick (microseconds)
    // # zh_CN 多方块共用的每服务端刻配方启动预算（微秒）
    @Sync
    @Comment("所有维度的 GTNR 配方线程机器每服务端刻共用的启动时间，单位为微秒（1000 微秒 = 1 毫秒）。根据近期交付产物时的任务推进与交付耗时最多预留三分之一，余量按请求轮转分配。已开始的配方检查和扣料会完整执行。")
    @DefaultInt(1000)
    @RangeInt(min = 1, max = 50000)
    public static int recipeThreadFillBudgetMicros = 1000;

    @Sync
    @RequiresMcRestart
    @Comment("开启后，砖高炉控制器各面支持自动输入原料和输出产物；关闭恢复原版手动上下料")
    @DefaultBoolean(true)
    public static boolean enableBrickedBlastFurnaceAutomation = true;

    // #tr gtneverreset.gui.config.general.gregtech.enableModernFluidTankBoost
    // # Increase GTM fluid tank capacity
    // # zh_CN 扩大 GTM 小机器流体槽容量
    @Sync
    @Comment("开启后，GTM 小机器每个流体输入槽和输出槽应用配置中的容量倍率。关闭后恢复基础容量，已存入的流体仍可取出。")
    @DefaultBoolean(true)
    public static boolean enableModernFluidTankBoost = true;

    // #tr gtneverreset.gui.config.general.gregtech.modernFluidTankMultiplier
    // # GTM fluid tank capacity multiplier
    // # zh_CN GTM 小机器流体槽容量倍率
    @Sync
    @Comment("扩大流体槽容量时，每个输入槽和输出槽的基础容量乘以此值。可设为 1～" + MAX_MODERN_FLUID_TANK_MULTIPLIER + "，1 表示基础容量。")
    @DefaultInt(100)
    @RangeInt(min = 1, max = MAX_MODERN_FLUID_TANK_MULTIPLIER)
    public static int modernFluidTankMultiplier = 100;

    // #tr gtneverreset.gui.config.general.gregtech.requireCleanroom
    // # Require a cleanroom
    // # zh_CN 要求超净间
    @Sync
    @Comment("默认免除 GT 配方的超净间要求和洁净度不足导致的产物损失。开启后使用 GT 原有的超净间判定。")
    @DefaultBoolean(false)
    public static boolean requireCleanroom = false;

    // #tr gtneverreset.gui.config.general.gregtech.patternMEOutputFastFlush
    // # Fast ME output during crafting jobs
    // # zh_CN 合成期间 ME 输出实时回网
    @Sync
    @Comment("当 ME 网络存在玩家发起的合成任务时，使用本模组样板总成或大容量 ME 输出仓的机器在运行期间每刻立即将产物送回网络（自动补货不触发；其余情况沿用原版间隔）。")
    @DefaultBoolean(true)
    public static boolean patternMEOutputFastFlush = true;

    // #tr gtneverreset.gui.config.general.gregtech.patternMEOutputFastFlushHoldTicks
    // # Post-run fast ME output hold time (ticks)
    // # zh_CN 停机后继续实时回网时长（刻）
    @Sync
    @Comment("机器停机后继续实时回网的时长（仍需 ME 网络存在玩家合成任务）。100 刻 = 5 秒；0 表示仅在运行期间立即输出。")
    @DefaultInt(100)
    @RangeInt(min = 0, max = 24000)
    public static int patternMEOutputFastFlushHoldTicks = 100;

    public static int getModernFluidTankMultiplier() {
        return Math.max(1, Math.min(modernFluidTankMultiplier, MAX_MODERN_FLUID_TANK_MULTIPLIER));
    }
}
