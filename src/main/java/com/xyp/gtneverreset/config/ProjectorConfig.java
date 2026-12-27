package com.xyp.gtneverreset.config;

import com.gtnewhorizon.gtnhlib.config.Config;
import com.gtnewhorizon.gtnhlib.config.Config.Comment;
import com.gtnewhorizon.gtnhlib.config.Config.DefaultBoolean;
import com.gtnewhorizon.gtnhlib.config.Config.DefaultInt;
import com.gtnewhorizon.gtnhlib.config.Config.RangeInt;
import com.gtnewhorizon.gtnhlib.config.Config.Sync;

// #tr gtneverreset.gui.config.general.projector
// # Multiblock Projector
// # zh_CN 多方块投影仪
@Config(
    modid = "gtneverreset",
    category = "projector",
    configSubDirectory = ConfigRegistry.DIRECTORY,
    filename = ConfigRegistry.MACHINE_FILE,
    categoryCulling = false)
@Config.LangKeyPattern(pattern = "gtneverreset.gui.config.general.%cat.%field", fullyQualified = true)
@Sync
public class ProjectorConfig {

    @Comment("Allow players to generate structures with the multiblock projector.")
    @DefaultBoolean(true)
    // #tr gtneverreset.gui.config.general.projector.build_enabled
    // # Enable structure generation
    // # zh_CN 允许生成结构
    @Config.LangKey("gtneverreset.gui.config.general.projector.build_enabled")
    public static boolean buildEnabled = true;

    @Comment("Maximum distance from the projected controller, in blocks. Zero removes the limit.")
    @DefaultInt(64)
    @RangeInt(min = 0, max = 1024)
    // #tr gtneverreset.gui.config.general.projector.build_range
    // # Maximum generation distance
    // # zh_CN 最远生成距离
    @Config.LangKey("gtneverreset.gui.config.general.projector.build_range")
    public static int buildRange = 64;

    @Comment("Milliseconds per server tick shared by all projector generation jobs.")
    @DefaultInt(10)
    @RangeInt(min = 1, max = 40)
    // #tr gtneverreset.gui.config.general.projector.build_budget
    // # Generation budget per tick (ms)
    // # zh_CN 每刻生成预算（毫秒）
    @Config.LangKey("gtneverreset.gui.config.general.projector.build_budget")
    public static int buildBudgetMillis = 10;

    @Comment("Includes reserved air and all copies. Client preview supports up to four million cells.")
    @DefaultInt(2500000)
    @RangeInt(min = 1, max = 4_000_000)
    // #tr gtneverreset.gui.config.general.projector.max_cells
    // # Maximum cells per construction site
    // # zh_CN 单次施工格数上限
    @Config.LangKey("gtneverreset.gui.config.general.projector.max_cells")
    public static int maxBuildCells = 2500000;

    @Comment("Reduce the shared time allowance on busy ticks.")
    @DefaultBoolean(true)
    // #tr gtneverreset.gui.config.general.projector.adaptive_budget
    // # Adapt to server load
    // # zh_CN 按服务器负载调节施工预算
    @Config.LangKey("gtneverreset.gui.config.general.projector.adaptive_budget")
    public static boolean adaptiveBuildBudget = true;

    @Comment("Maximum placements per job per tick. Zero uses only the time limit.")
    @DefaultInt(0)
    @RangeInt(min = 0, max = 4_000_000)
    // #tr gtneverreset.gui.config.general.projector.place_limit
    // # Placement limit per tick
    // # zh_CN 单任务每刻放置上限
    @Config.LangKey("gtneverreset.gui.config.general.projector.place_limit")
    public static int placeLimit = 0;

    @Comment("Maximum removals per job per tick. Zero uses only the time limit.")
    @DefaultInt(0)
    @RangeInt(min = 0, max = 4_000_000)
    // #tr gtneverreset.gui.config.general.projector.removal_limit
    // # Removal limit per tick
    // # zh_CN 单任务每刻拆除上限
    @Config.LangKey("gtneverreset.gui.config.general.projector.removal_limit")
    public static int removalLimit = 0;

    @Comment("Use snapshots to plan lighting work. World changes remain on the server thread.")
    @DefaultBoolean(true)
    // #tr gtneverreset.gui.config.general.projector.async_lighting
    // # Plan light updates off-thread
    // # zh_CN 异步规划光照更新
    @Config.LangKey("gtneverreset.gui.config.general.projector.async_lighting")
    public static boolean asyncLighting = true;

    @Comment("Allow a normal build to use available materials if an order cannot supply everything. Stock and build still requires all items.")
    @DefaultBoolean(true)
    // #tr gtneverreset.gui.config.general.projector.partial_build
    // # Allow building with incomplete supplies
    // # zh_CN 允许缺料时部分施工
    @Config.LangKey("gtneverreset.gui.config.general.projector.partial_build")
    public static boolean partialBuild = true;
}
