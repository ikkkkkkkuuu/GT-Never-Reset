package com.xyp.gtneverreset.config;

import java.util.Arrays;

import com.gtnewhorizon.gtnhlib.config.Config;

@Config(
    modid = "gtneverreset",
    category = "universal_wand",
    configSubDirectory = ConfigRegistry.DIRECTORY,
    filename = ConfigRegistry.ITEM_FILE,
    categoryCulling = false)
public final class UniversalWandConfig {

    // #tr gtneverreset.config.universalwand.enableforcekill
    // # Force kill
    // # zh_CN 强制击杀
    @Config.LangKey("gtneverreset.config.universalwand.enableforcekill")
    @Config.Comment("Allow force killing.")
    @Config.DefaultBoolean(true)
    public static boolean enableForceKill = true;

    // #tr gtneverreset.config.universalwand.enablebeheading
    // # Beheading
    // # zh_CN 斩首
    @Config.LangKey("gtneverreset.config.universalwand.enablebeheading")
    @Config.Comment("Allow beheading.")
    @Config.DefaultBoolean(true)
    public static boolean enableBeheading = true;

    // #tr gtneverreset.config.universalwand.enablecapture
    // # Mob capture
    // # zh_CN 生物捕捉
    @Config.LangKey("gtneverreset.config.universalwand.enablecapture")
    @Config.Comment("Allow mob capture.")
    @Config.DefaultBoolean(true)
    public static boolean enableCapture = true;

    // #tr gtneverreset.config.universalwand.enableareaattack
    // # Area attack size
    // # zh_CN 范围攻击大小
    @Config.LangKey("gtneverreset.config.universalwand.enableareaattack")
    @Config.Comment("When disabled, lock area attacks to 1x1.")
    @Config.DefaultBoolean(true)
    public static boolean enableAreaAttack = true;

    // #tr gtneverreset.config.universalwand.enableplayerprotection
    // # Player protection
    // # zh_CN 玩家保护
    @Config.LangKey("gtneverreset.config.universalwand.enableplayerprotection")
    @Config.Comment("Allow player protection.")
    @Config.DefaultBoolean(true)
    public static boolean enablePlayerProtection = true;

    // #tr gtneverreset.config.universalwand.enablenoaggro
    // # Advanced invisibility
    // # zh_CN 高级隐身
    @Config.LangKey("gtneverreset.config.universalwand.enablenoaggro")
    @Config.Comment("Allow advanced invisibility.")
    @Config.DefaultBoolean(true)
    public static boolean enableNoAggro = true;

    // #tr gtneverreset.config.universalwand.enableteleport
    // # Teleport
    // # zh_CN 传送
    @Config.LangKey("gtneverreset.config.universalwand.enableteleport")
    @Config.Comment("Allow teleportation.")
    @Config.DefaultBoolean(true)
    public static boolean enableTeleport = true;

    // #tr gtneverreset.config.universalwand.enableacceleration
    // # Time acceleration
    // # zh_CN 时间加速
    @Config.LangKey("gtneverreset.config.universalwand.enableacceleration")
    @Config.Comment("Disabling blocks the acceleration menu and deletes all players' permanent targets in this world.")
    @Config.DefaultBoolean(true)
    public static boolean enableAcceleration = true;

    // #tr gtneverreset.config.universalwand.enablechain
    // # Chain mining
    // # zh_CN 连锁功能
    @Config.LangKey("gtneverreset.config.universalwand.enablechain")
    @Config.Comment("Disabling blocks the chain key, enhanced and small-ore chains, and locks radius and block limit.")
    @Config.DefaultBoolean(true)
    public static boolean enableChain = true;

    // #tr gtneverreset.config.universalwand.enablecrops
    // # Automatic harvesting
    // # zh_CN 全自动收菜
    @Config.LangKey("gtneverreset.config.universalwand.enablecrops")
    @Config.Comment("Disabling also blocks crop-stick support.")
    @Config.DefaultBoolean(true)
    public static boolean enableCrops = true;

    // #tr gtneverreset.config.universalwand.enablebedrock
    // # Force bedrock mining
    // # zh_CN 强制挖掘基岩
    @Config.LangKey("gtneverreset.config.universalwand.enablebedrock")
    @Config.Comment("Allow forced bedrock mining.")
    @Config.DefaultBoolean(true)
    public static boolean enableBedrock = true;

    // #tr gtneverreset.config.universalwand.enablecollection
    // # Item collection
    // # zh_CN 物品收集
    @Config.LangKey("gtneverreset.config.universalwand.enablecollection")
    @Config.Comment("Disabling also blocks AE storage priority.")
    @Config.DefaultBoolean(true)
    public static boolean enableCollection = true;

    // #tr gtneverreset.config.universalwand.enableflight
    // # Flight
    // # zh_CN 飞行
    @Config.LangKey("gtneverreset.config.universalwand.enableflight")
    @Config.Comment("Allow carried-wand flight, speed controls and reduced inertia. Disabling revokes wand-owned flight and restores the previous speed; potion effects are unaffected.")
    @Config.DefaultBoolean(true)
    public static boolean enableFlight = true;

    // #tr gtneverreset.config.universalwand.blocks_per_tick
    // # Auto-Harvest Attempts Per Tick
    // # zh_CN 自动收获每刻尝试次数
    @Config.LangKey("gtneverreset.config.universalwand.blocks_per_tick")
    @Config.Comment("每名玩家每刻尝试自动收获作物的次数。")
    @Config.DefaultInt(16)
    @Config.RangeInt(min = 1)
    public static int universalWandBlocksPerTick = 16;

    // #tr gtneverreset.config.universalwand.mining_exhaustion
    // # Mining Exhaustion Per Block
    // # zh_CN 连锁挖掘单格饱食消耗
    @Config.LangKey("gtneverreset.config.universalwand.mining_exhaustion")
    @Config.Comment("每挖掘一个方块消耗的饱食度（疲劳值）。")
    @Config.DefaultDouble(0.025)
    @Config.RangeDouble(min = 0, max = 40)
    public static double universalWandMiningExhaustion = 0.025;

    // #tr gtneverreset.config.universalwand.drop_to_player
    // # Deliver Drops To Player
    // # zh_CN 掉落物直接送给玩家
    @Config.LangKey("gtneverreset.config.universalwand.drop_to_player")
    @Config.Comment("将收集到的掉落物直接送入玩家背包。")
    @Config.DefaultBoolean(true)
    public static boolean universalWandDropToPlayer = true;

    // #tr gtneverreset.config.universalwand.grant_on_first_join
    // # Grant Wand On First Join
    // # zh_CN 首次进入世界赠送无用之杖
    @Config.LangKey("gtneverreset.config.universalwand.grant_on_first_join")
    @Config.Comment("玩家首次进入存档时自动发放一把无用之杖。")
    @Config.DefaultBoolean(true)
    public static boolean universalWandGrantOnFirstJoin = true;

    // #tr gtneverreset.config.universalwand.search_positions_per_tick
    // # Auto-Harvest Search Limit Per Tick
    // # zh_CN 自动收获每刻搜索格数
    @Config.LangKey("gtneverreset.config.universalwand.search_positions_per_tick")
    @Config.Comment("每名玩家每刻最多搜索的作物位置数。")
    @Config.DefaultInt(4096)
    @Config.RangeInt(min = 1, max = 65536)
    public static int universalWandSearchPositionsPerTick = 4096;

    // #tr gtneverreset.config.universalwand.global_search_positions_per_tick
    // # Global Auto-Harvest Search Limit
    // # zh_CN 全局自动收获每刻搜索上限
    @Config.LangKey("gtneverreset.config.universalwand.global_search_positions_per_tick")
    @Config.Comment("所有玩家共享的每刻作物搜索总上限。")
    @Config.DefaultInt(16384)
    @Config.RangeInt(min = 1, max = 65536)
    public static int universalWandGlobalSearchPositionsPerTick = 16384;

    // #tr gtneverreset.config.universalwand.global_blocks_per_tick
    // # Global Auto-Harvest Block Limit
    // # zh_CN 全局自动收获每刻收获上限
    @Config.LangKey("gtneverreset.config.universalwand.global_blocks_per_tick")
    @Config.Comment("所有玩家共享的每刻自动收获总上限。")
    @Config.DefaultInt(128)
    @Config.RangeInt(min = 1, max = 65536)
    public static int universalWandGlobalBlocksPerTick = 128;

    // #tr gtneverreset.config.universalwand.aoe_max_targets
    // # Area Attack Max Targets
    // # zh_CN 范围攻击最大目标数
    @Config.LangKey("gtneverreset.config.universalwand.aoe_max_targets")
    @Config.Comment("单次范围攻击最多命中的生物数量。")
    @Config.DefaultInt(64)
    @Config.RangeInt(min = 1)
    public static int universalWandAoeMaxTargets = 64;

    // #tr gtneverreset.config.universalwand.acceleration_rates
    // # Selectable Acceleration Rates
    // # zh_CN 可选加速倍率列表
    @Config.LangKey("gtneverreset.config.universalwand.acceleration_rates")
    @Config.Sync
    @Config.Comment("可选的正整数加速倍率，最多生效 32 个不重复数值。")
    @Config.DefaultIntList({ 2, 4, 16, 32, 64, 128, 256, 512, 1024 })
    public static int[] universalWandAccelerationRates = { 2, 4, 16, 32, 64, 128, 256, 512, 1024 };

    // #tr gtneverreset.config.universalwand.effects
    // # Carried Potion Effects
    // # zh_CN 携带时赋予的药水效果
    @Config.LangKey("gtneverreset.config.universalwand.effects")
    @Config.Comment("携带无用之杖时赋予的药水效果；格式为“药水 ID 或名称键,等级”（等级从 1 开始）。")
    @Config.DefaultStringList({ "23,1", "10,6", "16,1", "12,1", "13,1", "11,6", "6,1", "21,1", "22,1", "5,1", "1,1",
        "botania.potion.soulCross,1", "botania.potion.allure,1", "bm.buff.whirlwind,1" })
    public static String[] universalWandEffects = { "23,1", "10,6", "16,1", "12,1", "13,1", "11,6", "6,1", "21,1",
        "22,1", "5,1", "1,1", "botania.potion.soulCross,1", "botania.potion.allure,1", "bm.buff.whirlwind,1" };

    public static int[] accelerationRates() {
        return Rates.get(universalWandAccelerationRates);
    }

    private static final class Rates {

        private static int[] source;
        private static int[] normalized;

        private static synchronized int[] get(int[] configured) {
            if (source != configured) {
                int[] rates = Arrays.stream(configured)
                    .filter(rate -> rate > 0)
                    .distinct()
                    .sorted()
                    .limit(32)
                    .toArray();
                normalized = rates.length > 0 ? rates : new int[] { 2, 4, 16, 32, 64, 128, 256, 512, 1024 };
                source = configured;
            }
            return normalized;
        }
    }
}
