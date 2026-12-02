package com.xyp.gtneverreset.config;

import com.gtnewhorizon.gtnhlib.config.Config;
import com.gtnewhorizon.gtnhlib.config.Config.Comment;
import com.gtnewhorizon.gtnhlib.config.Config.DefaultBoolean;
import com.gtnewhorizon.gtnhlib.config.Config.Sync;

@Config(
    modid = "gtneverreset",
    category = "beyond_the_stars",
    configSubDirectory = ConfigRegistry.DIRECTORY,
    filename = ConfigRegistry.MACHINE_FILE,
    categoryCulling = false)
public final class BeyondTheStarsConfig {

    @Sync
    @DefaultBoolean(true)
    @Comment("Show the celestial object inside the Eye of Harmony.")
    public static boolean eyeRenderCentre = true;

    @Sync
    @DefaultBoolean(true)
    @Comment("Show the black hole inside the Kerr Ergosphere Engine.")
    public static boolean renderKerrHole = true;

    @Sync
    @DefaultBoolean(true)
    @Comment("Show the black hole, accretion disc and jets of the Quasar Engine.")
    public static boolean renderQuasar = true;

    @Sync
    @DefaultBoolean(true)
    @Comment("Allow a tier-four Supermassive Lattice to enter the Unbound state.")
    public static boolean smbhAllowUnbound = true;

    private BeyondTheStarsConfig() {}
}
