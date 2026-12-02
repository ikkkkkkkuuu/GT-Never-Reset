package com.xyp.gtneverreset.config;

import com.gtnewhorizon.gtnhlib.config.Config;
import com.gtnewhorizon.gtnhlib.config.Config.Comment;
import com.gtnewhorizon.gtnhlib.config.Config.DefaultBoolean;
import com.gtnewhorizon.gtnhlib.config.Config.DefaultInt;
import com.gtnewhorizon.gtnhlib.config.Config.RangeInt;
import com.gtnewhorizon.gtnhlib.config.Config.Sync;

@Config(
    modid = "gtneverreset",
    category = "beyond_the_stars_nuclear_plant",
    configSubDirectory = ConfigRegistry.DIRECTORY,
    filename = ConfigRegistry.MACHINE_FILE,
    categoryCulling = false)
public final class NuclearPlantConfig {

    @Sync
    @DefaultInt(720)
    @RangeInt(min = 1, max = 20160)
    @Comment("Real-time minutes one reactor fuel campaign lasts per fuel load.")
    public static int genICampaignMinutes = 720;

    @DefaultBoolean(true)
    @Comment("A reactor meltdown produces a vertical detonation column above the core.")
    public static boolean meltdownExplosions = true;

    @DefaultBoolean(true)
    @Comment("A reactor meltdown leaves a radiation field. Full radiation hazmat protects players.")
    public static boolean radiationField = true;

    @Sync
    @DefaultBoolean(true)
    @Comment("A nuclear plant without a Switchyard has a 100,000,000 EU/t grid output limit.")
    public static boolean switchyardSoftCap = true;

    private NuclearPlantConfig() {}
}
