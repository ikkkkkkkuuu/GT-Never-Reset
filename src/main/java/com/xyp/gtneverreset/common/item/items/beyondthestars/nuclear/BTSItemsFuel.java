package com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.util.GTOreDictUnificator;

/** Fuel fabrication and spent fuel processing intermediates. */
public final class BTSItemsFuel {

    public static Item milledUraninite;
    public static Item gangueDust;
    public static Item frothCell;
    public static Item uraniniteConcentrate;
    public static Item flotationTailings;
    public static Item leachResidue;
    public static Item ionExchangeResin;
    public static Item ammoniumDiuranate;
    public static Item yellowcake;
    public static Item depletedUraniumIngot;
    public static Item ceramicUO2Powder;
    public static Item greenPellet;
    public static Item sinteredPellet;
    public static Item grinderSludge;
    public static Item claddingTube;
    public static Item rodHardwareSet;
    public static Item gridSpacer;
    public static Item depletedUO2Powder;
    public static Item plutoniumDioxide;
    public static Item moxPowder;
    public static Item thoriumDioxidePowder;
    public static Item thoriumUraniumOxidePowder;
    public static Item greenPelletMox;
    public static Item greenPelletThorium;
    public static Item sinteredPelletMox;
    public static Item sinteredPelletThorium;
    public static Item thoriumBondedPellet;
    public static Item naqBondedPellet;
    public static Item cooledAssemblyUranium;
    public static Item cooledAssemblyMox;
    public static Item cooledAssemblyThoriumBonded;
    public static Item cooledAssemblyNaqBonded;
    public static Item cooledRodUranium;
    public static Item cooledRodMox;
    public static Item cooledRodThoriumBonded;
    public static Item cooledRodNaqBonded;
    public static Item claddingHull;

    private BTSItemsFuel() {}

    static void register() {
        // #tr item.gtneverreset.beyond_the_stars.milledUraninite.name
        // # Milled Uraninite
        // # zh_CN 磨碎的晶质铀矿
        milledUraninite = BTSItems.define("milledUraninite");

        // #tr item.gtneverreset.beyond_the_stars.gangueDust.name
        // # Gangue Dust
        // # zh_CN 脉石粉
        gangueDust = BTSItems.define("gangueDust");

        // #tr item.gtneverreset.beyond_the_stars.frothCell.name
        // # Uraninite Flotation Froth Cell
        // # zh_CN 晶质铀矿浮选泡沫单元
        frothCell = BTSItems.define("frothCell");

        // #tr item.gtneverreset.beyond_the_stars.uraniniteConcentrate.name
        // # Uraninite Concentrate
        // # zh_CN 晶质铀矿精矿
        uraniniteConcentrate = BTSItems.define("uraniniteConcentrate");

        // #tr item.gtneverreset.beyond_the_stars.flotationTailings.name
        // # Flotation Tailings
        // # zh_CN 浮选尾矿
        flotationTailings = BTSItems.define("flotationTailings");

        // #tr item.gtneverreset.beyond_the_stars.leachResidue.name
        // # Leach Residue
        // # zh_CN 浸出残渣
        leachResidue = BTSItems.define("leachResidue");

        // #tr item.gtneverreset.beyond_the_stars.ionExchangeResin.name
        // # Ion Exchange Resin
        // # zh_CN 离子交换树脂
        ionExchangeResin = BTSItems.define("ionExchangeResin");

        // #tr item.gtneverreset.beyond_the_stars.ammoniumDiuranate.name
        // # Ammonium Diuranate
        // # zh_CN 重铀酸铵
        ammoniumDiuranate = BTSItems.define("ammoniumDiuranate");

        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.yellowcake.name
        // # Yellowcake
        // # zh_CN 黄饼
        // #tr item.gtneverreset.beyond_the_stars.yellowcake.tooltip
        // # U₃O₈, the uranium concentrate.\nFrom a §fYellowcake Mill§7, the Annex or the ore line's\n§fChemical Dehydrator§7.\nNext: §fChemical Plant§7, into Uranium Tetrafluoride.
        // # zh_CN U₃O₈，铀精矿。\n由§f黄饼厂§7、浓缩附属设施，或矿石产线上的§f化学脱水机§7产出。\n下一步在§f化工厂§7加工成四氟化铀。
        // @formatter:on
        yellowcake = BTSItems.define("yellowcake");

        // #tr item.gtneverreset.beyond_the_stars.depletedUraniumIngot.name
        // # Depleted Uranium Ingot
        // # zh_CN 贫铀锭
        depletedUraniumIngot = BTSItems.define("depletedUraniumIngot");

        // #tr item.gtneverreset.beyond_the_stars.ceramicUO2Powder.name
        // # Ceramic-Grade UO2 Powder
        // # zh_CN 陶瓷级二氧化铀粉
        ceramicUO2Powder = BTSItems.define("ceramicUO2Powder");

        // #tr item.gtneverreset.beyond_the_stars.greenPellet.name
        // # Green Pellet (Uranium)
        // # zh_CN 生坯芯块（铀）
        greenPellet = BTSItems.define("greenPellet");

        // #tr item.gtneverreset.beyond_the_stars.sinteredPellet.name
        // # Sintered UO2 Pellet
        // # zh_CN 烧结二氧化铀芯块
        sinteredPellet = BTSItems.define("sinteredPellet");

        // #tr item.gtneverreset.beyond_the_stars.grinderSludge.name
        // # UO2 Grinder Sludge
        // # zh_CN 二氧化铀研磨泥
        grinderSludge = BTSItems.define("grinderSludge");

        // #tr item.gtneverreset.beyond_the_stars.claddingTube.name
        // # Zircaloy-4 Cladding Tube
        // # zh_CN 锆合金-4 包壳管
        claddingTube = BTSItems.define("claddingTube");

        // #tr item.gtneverreset.beyond_the_stars.rodHardwareSet.name
        // # Rod Hardware Set
        // # zh_CN 燃料棒五金套件
        rodHardwareSet = BTSItems.define("rodHardwareSet");

        // #tr item.gtneverreset.beyond_the_stars.gridSpacer.name
        // # Grid Spacer
        // # zh_CN 定位格架
        gridSpacer = BTSItems.define("gridSpacer");

        // #tr item.gtneverreset.beyond_the_stars.depletedUO2Powder.name
        // # Depleted UO2 Powder
        // # zh_CN 贫化二氧化铀粉
        depletedUO2Powder = BTSItems.define("depletedUO2Powder");

        // #tr item.gtneverreset.beyond_the_stars.plutoniumDioxide.name
        // # Plutonium Dioxide
        // # zh_CN 二氧化钚
        // #tr item.gtneverreset.beyond_the_stars.plutoniumDioxide.tooltip
        // # PuO₂
        // # zh_CN PuO₂
        // # zh_CN PuO₂
        plutoniumDioxide = BTSItems.define("plutoniumDioxide");

        // #tr item.gtneverreset.beyond_the_stars.moxPowder.name
        // # MOX Powder
        // # zh_CN 混合氧化物粉（MOX）
        moxPowder = BTSItems.define("moxPowder");

        // #tr item.gtneverreset.beyond_the_stars.thoriumDioxidePowder.name
        // # Thorium Dioxide Powder
        // # zh_CN 二氧化钍粉
        // #tr item.gtneverreset.beyond_the_stars.thoriumDioxidePowder.tooltip
        // # ThO₂
        // # zh_CN ThO₂
        // # zh_CN ThO₂
        thoriumDioxidePowder = BTSItems.define("thoriumDioxidePowder");

        // #tr item.gtneverreset.beyond_the_stars.thoriumUraniumOxidePowder.name
        // # Thorium-Uranium Oxide Powder
        // # zh_CN 钍铀混合氧化物粉
        thoriumUraniumOxidePowder = BTSItems.define("thoriumUraniumOxidePowder");

        // #tr item.gtneverreset.beyond_the_stars.greenPelletMox.name
        // # Green Pellet (MOX)
        // # zh_CN 生坯芯块（MOX）
        greenPelletMox = BTSItems.define("greenPelletMox");

        // #tr item.gtneverreset.beyond_the_stars.greenPelletThorium.name
        // # Green Pellet (Thorium)
        // # zh_CN 生坯芯块（钍）
        greenPelletThorium = BTSItems.define("greenPelletThorium");

        // #tr item.gtneverreset.beyond_the_stars.sinteredPelletMox.name
        // # Sintered MOX Pellet
        // # zh_CN 烧结 MOX 芯块
        sinteredPelletMox = BTSItems.define("sinteredPelletMox");

        // #tr item.gtneverreset.beyond_the_stars.sinteredPelletThorium.name
        // # Sintered Thoria Pellet
        // # zh_CN 烧结二氧化钍芯块
        sinteredPelletThorium = BTSItems.define("sinteredPelletThorium");

        // #tr item.gtneverreset.beyond_the_stars.thoriumBondedPellet.name
        // # Thorium-Bonded Pellet
        // # zh_CN 钍键合芯块
        thoriumBondedPellet = BTSItems.define("thoriumBondedPellet");

        // #tr item.gtneverreset.beyond_the_stars.naqBondedPellet.name
        // # Naquadah-Bonded Pellet
        // # zh_CN 硅岩键合芯块
        naqBondedPellet = BTSItems.define("naqBondedPellet");

        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.cooledAssemblyUranium.name
        // # Cooled Depleted Fuel Assembly (Uranium)
        // # zh_CN 冷却的乏燃料组件（铀）
        // #tr item.gtneverreset.beyond_the_stars.cooledAssemblyUranium.tooltip
        // # Cooled spent fuel for the §fPUREX Canyon§7.\nCircuit §f1§7 dissolves it; circuit §f3§7 then\npartitions out plutonium for MOX.
        // # zh_CN 供 §fPUREX 后处理峡谷§7使用的冷却乏燃料。\n用 §f1§7 号电路溶解，再用 §f3§7 号电路分离供 MOX 使用的钚。
        // @formatter:on
        cooledAssemblyUranium = BTSItems.define("cooledAssemblyUranium");

        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.cooledAssemblyMox.name
        // # Cooled Depleted Fuel Assembly (MOX)
        // # zh_CN 冷却的乏燃料组件（MOX）
        // #tr item.gtneverreset.beyond_the_stars.cooledAssemblyMox.tooltip
        // # Cooled spent fuel for the §fPUREX Canyon§7.\nCircuit §f1§7 dissolves it; circuit §f3§7 then\npartitions out plutonium for MOX.
        // # zh_CN 供 §fPUREX 后处理峡谷§7使用的冷却乏燃料。\n用 §f1§7 号电路溶解，再用 §f3§7 号电路分离供 MOX 使用的钚。
        // @formatter:on
        cooledAssemblyMox = BTSItems.define("cooledAssemblyMox");

        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.cooledAssemblyThoriumBonded.name
        // # Cooled Depleted Thorium-Bonded Fuel Assembly
        // # zh_CN 冷却的乏钍键合燃料组件
        // #tr item.gtneverreset.beyond_the_stars.cooledAssemblyThoriumBonded.tooltip
        // # Cooled spent fuel for the §fPUREX Canyon§7.\nCircuit §f1§7 dissolves it; circuit §f3§7 then\npartitions out plutonium for MOX.
        // # zh_CN 供 §fPUREX 后处理峡谷§7使用的冷却乏燃料。\n用 §f1§7 号电路溶解，再用 §f3§7 号电路分离供 MOX 使用的钚。
        // @formatter:on
        cooledAssemblyThoriumBonded = BTSItems.define("cooledAssemblyThoriumBonded");

        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.cooledAssemblyNaqBonded.name
        // # Cooled Depleted Naquadah-Bonded Fuel Assembly
        // # zh_CN 冷却的乏硅岩键合燃料组件
        // #tr item.gtneverreset.beyond_the_stars.cooledAssemblyNaqBonded.tooltip
        // # Cooled spent fuel for the §fPUREX Canyon§7.\nCircuit §f1§7 dissolves it; circuit §f3§7 then\npartitions out plutonium for MOX.
        // # zh_CN 供 §fPUREX 后处理峡谷§7使用的冷却乏燃料。\n用 §f1§7 号电路溶解，再用 §f3§7 号电路分离供 MOX 使用的钚。
        // @formatter:on
        cooledAssemblyNaqBonded = BTSItems.define("cooledAssemblyNaqBonded");

        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.cooledRodUranium.name
        // # Cooled Depleted Fuel Rod (Uranium)
        // # zh_CN 冷却的乏燃料棒（铀）
        // #tr item.gtneverreset.beyond_the_stars.cooledRodUranium.tooltip
        // # Cooled spent fuel for the §fPUREX Canyon§7.\nCircuit §f1§7 dissolves it; circuit §f3§7 then\npartitions out plutonium for MOX.
        // # zh_CN 供 §fPUREX 后处理峡谷§7使用的冷却乏燃料。\n用 §f1§7 号电路溶解，再用 §f3§7 号电路分离供 MOX 使用的钚。
        // @formatter:on
        cooledRodUranium = BTSItems.define("cooledRodUranium");

        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.cooledRodMox.name
        // # Cooled Depleted Fuel Rod (MOX)
        // # zh_CN 冷却的乏燃料棒（MOX）
        // #tr item.gtneverreset.beyond_the_stars.cooledRodMox.tooltip
        // # Cooled spent fuel for the §fPUREX Canyon§7.\nCircuit §f1§7 dissolves it; circuit §f3§7 then\npartitions out plutonium for MOX.
        // # zh_CN 供 §fPUREX 后处理峡谷§7使用的冷却乏燃料。\n用 §f1§7 号电路溶解，再用 §f3§7 号电路分离供 MOX 使用的钚。
        // @formatter:on
        cooledRodMox = BTSItems.define("cooledRodMox");

        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.cooledRodThoriumBonded.name
        // # Cooled Depleted Thorium-Bonded Fuel Rod
        // # zh_CN 冷却的乏钍键合燃料棒
        // #tr item.gtneverreset.beyond_the_stars.cooledRodThoriumBonded.tooltip
        // # Cooled spent fuel for the §fPUREX Canyon§7.\nCircuit §f1§7 dissolves it; circuit §f3§7 then\npartitions out plutonium for MOX.
        // # zh_CN 供 §fPUREX 后处理峡谷§7使用的冷却乏燃料。\n用 §f1§7 号电路溶解，再用 §f3§7 号电路分离供 MOX 使用的钚。
        // @formatter:on
        cooledRodThoriumBonded = BTSItems.define("cooledRodThoriumBonded");

        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.cooledRodNaqBonded.name
        // # Cooled Depleted Naquadah-Bonded Fuel Rod
        // # zh_CN 冷却的乏硅岩键合燃料棒
        // #tr item.gtneverreset.beyond_the_stars.cooledRodNaqBonded.tooltip
        // # Cooled spent fuel for the §fPUREX Canyon§7.\nCircuit §f1§7 dissolves it; circuit §f3§7 then\npartitions out plutonium for MOX.
        // # zh_CN 供 §fPUREX 后处理峡谷§7使用的冷却乏燃料。\n用 §f1§7 号电路溶解，再用 §f3§7 号电路分离供 MOX 使用的钚。
        // @formatter:on
        cooledRodNaqBonded = BTSItems.define("cooledRodNaqBonded");

        // #tr item.gtneverreset.beyond_the_stars.claddingHull.name
        // # Cladding Hull
        // # zh_CN 包壳残片
        claddingHull = BTSItems.define("claddingHull");
    }

    public static void registerOreDictNames() {
        GTOreDictUnificator.registerOre(OrePrefixes.milled, Materials.Uraninite, new ItemStack(milledUraninite, 1));
    }
}
