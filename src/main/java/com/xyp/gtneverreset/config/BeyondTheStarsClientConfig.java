package com.xyp.gtneverreset.config;

import com.gtnewhorizon.gtnhlib.config.Config;

// #tr gtneverreset.gui.config.beyond_the_stars
// # Beyond the Stars
// # zh_CN 超越群星
@Config(
    modid = "gtneverreset",
    category = "beyond_the_stars",
    configSubDirectory = ConfigRegistry.DIRECTORY,
    filename = ConfigRegistry.CLIENT_FILE,
    categoryCulling = false)
@Config.LangKey("gtneverreset.gui.config.beyond_the_stars")
public final class BeyondTheStarsClientConfig {

    @Config.DefaultBoolean(true)
    // #tr gtneverreset.gui.config.beyond_the_stars.eye_render_centre
    // # Render the Eye of Harmony's centre
    // # zh_CN 渲染和谐之眼的天体
    @Config.LangKey("gtneverreset.gui.config.beyond_the_stars.eye_render_centre")
    public static boolean eyeRenderCentre = true;

    @Config.DefaultString("high")
    @Config.Pattern("(?i)high|medium|low")
    // #tr gtneverreset.gui.config.beyond_the_stars.render_quality
    // # Celestial render quality
    // # zh_CN 天体渲染质量
    @Config.LangKey("gtneverreset.gui.config.beyond_the_stars.render_quality")
    public static String renderQuality = "high";

    @Config.DefaultFloat(1f)
    @Config.RangeFloat(min = 0.25f, max = 4f)
    // #tr gtneverreset.gui.config.beyond_the_stars.render_lod_scale
    // # Celestial render detail scale
    // # zh_CN 天体渲染细节比例
    @Config.LangKey("gtneverreset.gui.config.beyond_the_stars.render_lod_scale")
    public static float renderLodScale = 1f;

    @Config.DefaultInt(2)
    @Config.RangeInt(min = 0, max = 16)
    // #tr gtneverreset.gui.config.beyond_the_stars.render_max_high_objects
    // # Maximum celestial renders at highest detail
    // # zh_CN 最高细节天体渲染数量上限
    @Config.LangKey("gtneverreset.gui.config.beyond_the_stars.render_max_high_objects")
    public static int renderMaxHighObjects = 2;

    @Config.DefaultBoolean(true)
    // #tr gtneverreset.gui.config.beyond_the_stars.render_background_lensing
    // # Render black hole lensing against the world
    // # zh_CN 渲染黑洞对世界背景的引力透镜效应
    @Config.LangKey("gtneverreset.gui.config.beyond_the_stars.render_background_lensing")
    public static boolean renderBackgroundLensing = true;

    @Config.DefaultBoolean(true)
    // #tr gtneverreset.gui.config.beyond_the_stars.render_particles
    // # Render additional celestial particles
    // # zh_CN 渲染额外的天体粒子
    @Config.LangKey("gtneverreset.gui.config.beyond_the_stars.render_particles")
    public static boolean renderParticles = true;

    // #tr gtneverreset.gui.config.beyond_the_stars.renderQuasar
    // # Render the black hole, accretion disc and jets
    // # zh_CN 渲染黑洞、吸积盘和喷流
    @Config.Comment("Draw the Quasar Engine's black hole, accretion disc and jets.")
    @Config.DefaultBoolean(true)
    @Config.LangKey("gtneverreset.gui.config.beyond_the_stars.renderQuasar")
    public static boolean renderQuasar = true;

    // #tr gtneverreset.gui.config.beyond_the_stars.renderConduit
    // # Render wormholes, burst streams and crown glow
    // # zh_CN 渲染虫洞、伽马射线暴流和热化冠辉光
    @Config.Comment("Draw wormhole portals, burst streams and the Burst Thermaliser Crown's glow.")
    @Config.DefaultBoolean(true)
    @Config.LangKey("gtneverreset.gui.config.beyond_the_stars.renderConduit")
    public static boolean renderConduit = true;

    // #tr gtneverreset.gui.config.beyond_the_stars.renderHomogeny
    // # Render the Homogeny's vortex, helix and feed streams
    // # zh_CN 渲染恒星均质机的涡流、剪切螺旋和供料流
    @Config.Comment("Draw the Homogeny's vortex, helix and feed streams.")
    @Config.DefaultBoolean(true)
    @Config.LangKey("gtneverreset.gui.config.beyond_the_stars.renderHomogeny")
    public static boolean renderHomogeny = true;

    private BeyondTheStarsClientConfig() {}
}
