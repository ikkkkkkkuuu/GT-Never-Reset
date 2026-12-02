package com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear;

import net.minecraft.item.Item;

/** Propellant additive powders and cartridges. */
public final class BTSItemsPropellant {

    public static Item ultrafineAluminium;
    public static Item ultrafineAdamantium;
    public static Item ultrafineInfinity;
    public static Item propellantCartridge1;
    public static Item propellantCartridge2;
    public static Item propellantCartridge3;
    public static Item propellantCartridge4;
    public static Item propellantCartridge5;
    public static Item propellantCartridge6;

    private BTSItemsPropellant() {}

    static void register() {
        // #tr item.gtneverreset.beyond_the_stars.ultrafineAluminium.name
        // # Ultrafine Aluminium Powder
        // # zh_CN 超细铝粉
        ultrafineAluminium = BTSItems.define("ultrafineAluminium");

        // #tr item.gtneverreset.beyond_the_stars.ultrafineAdamantium.name
        // # Ultrafine Adamantium Powder
        // # zh_CN 超细精金粉
        ultrafineAdamantium = BTSItems.define("ultrafineAdamantium");

        // #tr item.gtneverreset.beyond_the_stars.ultrafineInfinity.name
        // # Ultrafine Infinity Powder
        // # zh_CN 超细无尽粉
        ultrafineInfinity = BTSItems.define("ultrafineInfinity");

        // #tr item.gtneverreset.beyond_the_stars.propellantCartridge1.name
        // # Propellant Cartridge Grade 1
        // # zh_CN 1 级推进剂罐
        propellantCartridge1 = BTSItems.define("propellantCartridge1");

        // #tr item.gtneverreset.beyond_the_stars.propellantCartridge2.name
        // # Propellant Cartridge Grade 2
        // # zh_CN 2 级推进剂罐
        propellantCartridge2 = BTSItems.define("propellantCartridge2");

        // #tr item.gtneverreset.beyond_the_stars.propellantCartridge3.name
        // # Propellant Cartridge Grade 3
        // # zh_CN 3 级推进剂罐
        propellantCartridge3 = BTSItems.define("propellantCartridge3");

        // #tr item.gtneverreset.beyond_the_stars.propellantCartridge4.name
        // # Propellant Cartridge Grade 4
        // # zh_CN 4 级推进剂罐
        propellantCartridge4 = BTSItems.define("propellantCartridge4");

        // #tr item.gtneverreset.beyond_the_stars.propellantCartridge5.name
        // # Propellant Cartridge Grade 5
        // # zh_CN 5 级推进剂罐
        propellantCartridge5 = BTSItems.define("propellantCartridge5");

        // #tr item.gtneverreset.beyond_the_stars.propellantCartridge6.name
        // # Propellant Cartridge Grade 6
        // # zh_CN 6 级推进剂罐
        propellantCartridge6 = BTSItems.define("propellantCartridge6");
    }
}
