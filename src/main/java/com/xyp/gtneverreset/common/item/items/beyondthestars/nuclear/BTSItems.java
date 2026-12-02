package com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;

import com.xyp.gtneverreset.common.item.items.beyondthestars.BTSTooltipItem;

import cpw.mods.fml.common.registry.GameRegistry;

/** Fuel pellets, rods and assemblies and parts for the nuclear plant turbine. */
public final class BTSItems {

    // #tr itemGroup.beyondthestars
    // # Beyond the Stars
    // # zh_CN 超越群星
    public static final CreativeTabs TAB = new CreativeTabs("beyondthestars") {

        @Override
        public Item getTabIconItem() {
            return uraniumFuelPellet;
        }
    };

    public static Item uraniumFuelPellet;
    public static Item fuelRodUranium;
    public static Item fuelAssemblyUranium;
    public static Item depletedFuelAssemblyUranium;
    public static Item moxFuelPellet;
    public static Item fuelRodMox;
    public static Item fuelAssemblyMox;
    public static Item depletedFuelAssemblyMox;
    public static Item fuelAssemblyThoriumBonded;
    public static Item depletedFuelAssemblyThoriumBonded;
    public static Item fuelAssemblyNaqBonded;
    public static Item depletedFuelAssemblyNaqBonded;
    public static Item fuelRodThoriumBonded;
    public static Item fuelRodNaqBonded;
    public static Item depletedFuelRodUranium;
    public static Item depletedFuelRodMox;
    public static Item depletedFuelRodThoriumBonded;
    public static Item depletedFuelRodNaqBonded;
    public static Item turbineFanMatched;
    public static Item turbineFanTDA;
    public static Item turbineFanTDAOptimized;
    public static Item turbineRotor;

    private BTSItems() {}

    public static void register() {
        // #tr item.gtneverreset.beyond_the_stars.uraniumFuelPellet.name
        // # Fuel Pellet (Uranium)
        // # zh_CN 燃料芯块（铀）
        uraniumFuelPellet = define("uraniumFuelPellet");

        // #tr item.gtneverreset.beyond_the_stars.fuelRodUranium.name
        // # Fuel Rod (Uranium)
        // # zh_CN 燃料棒（铀）
        // #tr item.gtneverreset.beyond_the_stars.fuelRodUranium.tooltip
        // # Fuel for the §fReactor Silo§7: steam §fx1§7 per pillar.\nLoad it into the silo's §fRod Input Bus§7.
        // # zh_CN 供§f反应堆筒仓§7使用，每根燃料柱的蒸汽产量为 §f×1§7。\n将其放入筒仓的§f燃料棒输入总线§7。
        fuelRodUranium = define("fuelRodUranium");

        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.fuelAssemblyUranium.name
        // # Fuel Assembly (Uranium)
        // # zh_CN 燃料组件（铀）
        // #tr item.gtneverreset.beyond_the_stars.fuelAssemblyUranium.tooltip
        // # Fuel for the §fReactor Silo§7: steam §fx1§7 per pillar.\nBurns at half rate; rods do better.\nLoad it into the silo's §fRod Input Bus§7.
        // # zh_CN 供§f反应堆筒仓§7使用，每根燃料柱的蒸汽产量为 §f×1§7。\n燃耗速率减半，燃料棒的表现更好。\n将其放入筒仓的§f燃料棒输入总线§7。
        // @formatter:on
        fuelAssemblyUranium = define("fuelAssemblyUranium");

        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.depletedFuelAssemblyUranium.name
        // # Depleted Fuel Assembly (Uranium)
        // # zh_CN 乏燃料组件（铀）
        // #tr item.gtneverreset.beyond_the_stars.depletedFuelAssemblyUranium.tooltip
        // # Spent fuel. Cool it in a §fDecay Warehouse§7 first:\nonly cooled fuel yields plutonium in the §fPUREX Canyon§7.
        // # zh_CN 乏燃料。先送入§f衰变仓库§7冷却。\n仅冷却后的燃料能在 §fPUREX 后处理峡谷§7中产出钚。
        // @formatter:on
        depletedFuelAssemblyUranium = define("depletedFuelAssemblyUranium");

        // #tr item.gtneverreset.beyond_the_stars.moxFuelPellet.name
        // # Fuel Pellet (MOX)
        // # zh_CN 燃料芯块（MOX）
        moxFuelPellet = define("moxFuelPellet");

        // #tr item.gtneverreset.beyond_the_stars.fuelRodMox.name
        // # Fuel Rod (MOX)
        // # zh_CN 燃料棒（MOX）
        // #tr item.gtneverreset.beyond_the_stars.fuelRodMox.tooltip
        // # Fuel for the §fReactor Silo§7: steam §fx2§7 per pillar.\nLoad it into the silo's §fRod Input Bus§7.
        // # zh_CN 供§f反应堆筒仓§7使用，每根燃料柱的蒸汽产量为 §f×2§7。\n将其放入筒仓的§f燃料棒输入总线§7。
        fuelRodMox = define("fuelRodMox");

        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.fuelAssemblyMox.name
        // # Fuel Assembly (MOX)
        // # zh_CN 燃料组件（MOX）
        // #tr item.gtneverreset.beyond_the_stars.fuelAssemblyMox.tooltip
        // # Fuel for the §fReactor Silo§7: steam §fx2§7 per pillar.\nBurns at half rate; rods do better.\nLoad it into the silo's §fRod Input Bus§7.
        // # zh_CN 供§f反应堆筒仓§7使用，每根燃料柱的蒸汽产量为 §f×2§7。\n燃耗速率减半，燃料棒的表现更好。\n将其放入筒仓的§f燃料棒输入总线§7。
        // @formatter:on
        fuelAssemblyMox = define("fuelAssemblyMox");

        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.depletedFuelAssemblyMox.name
        // # Depleted Fuel Assembly (MOX)
        // # zh_CN 乏燃料组件（MOX）
        // #tr item.gtneverreset.beyond_the_stars.depletedFuelAssemblyMox.tooltip
        // # Spent fuel. Cool it in a §fDecay Warehouse§7 first:\nonly cooled fuel yields plutonium in the §fPUREX Canyon§7.
        // # zh_CN 乏燃料。先送入§f衰变仓库§7冷却。\n仅冷却后的燃料能在 §fPUREX 后处理峡谷§7中产出钚。
        // @formatter:on
        depletedFuelAssemblyMox = define("depletedFuelAssemblyMox");

        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.fuelAssemblyThoriumBonded.name
        // # Thorium-Bonded Fuel Assembly
        // # zh_CN 钍键合燃料组件
        // #tr item.gtneverreset.beyond_the_stars.fuelAssemblyThoriumBonded.tooltip
        // # Fuel for the §fReactor Silo§7: steam §fx5§7 per pillar.\nBurns at half rate; rods do better.\nLoad it into the silo's §fRod Input Bus§7.
        // # zh_CN 供§f反应堆筒仓§7使用，每根燃料柱的蒸汽产量为 §f×5§7。\n燃耗速率减半，燃料棒的表现更好。\n将其放入筒仓的§f燃料棒输入总线§7。
        // @formatter:on
        fuelAssemblyThoriumBonded = define("fuelAssemblyThoriumBonded");

        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.depletedFuelAssemblyThoriumBonded.name
        // # Depleted Thorium-Bonded Fuel Assembly
        // # zh_CN 乏钍键合燃料组件
        // #tr item.gtneverreset.beyond_the_stars.depletedFuelAssemblyThoriumBonded.tooltip
        // # Spent fuel. Cool it in a §fDecay Warehouse§7 first:\nonly cooled fuel yields plutonium in the §fPUREX Canyon§7.
        // # zh_CN 乏燃料。先送入§f衰变仓库§7冷却。\n仅冷却后的燃料能在 §fPUREX 后处理峡谷§7中产出钚。
        // @formatter:on
        depletedFuelAssemblyThoriumBonded = define("depletedFuelAssemblyThoriumBonded");

        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.fuelAssemblyNaqBonded.name
        // # Naquadah-Bonded Fuel Assembly
        // # zh_CN 硅岩键合燃料组件
        // #tr item.gtneverreset.beyond_the_stars.fuelAssemblyNaqBonded.tooltip
        // # Fuel for the §fReactor Silo§7: steam §fx9§7 per pillar.\nBurns at half rate; rods do better.\nLoad it into the silo's §fRod Input Bus§7.
        // # zh_CN 供§f反应堆筒仓§7使用，每根燃料柱的蒸汽产量为 §f×9§7。\n燃耗速率减半，燃料棒的表现更好。\n将其放入筒仓的§f燃料棒输入总线§7。
        // @formatter:on
        fuelAssemblyNaqBonded = define("fuelAssemblyNaqBonded");

        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.depletedFuelAssemblyNaqBonded.name
        // # Depleted Naquadah-Bonded Fuel Assembly
        // # zh_CN 乏硅岩键合燃料组件
        // #tr item.gtneverreset.beyond_the_stars.depletedFuelAssemblyNaqBonded.tooltip
        // # Spent fuel. Cool it in a §fDecay Warehouse§7 first:\nonly cooled fuel yields plutonium in the §fPUREX Canyon§7.
        // # zh_CN 乏燃料。先送入§f衰变仓库§7冷却。\n仅冷却后的燃料能在 §fPUREX 后处理峡谷§7中产出钚。
        // @formatter:on
        depletedFuelAssemblyNaqBonded = define("depletedFuelAssemblyNaqBonded");

        // #tr item.gtneverreset.beyond_the_stars.fuelRodThoriumBonded.name
        // # Thorium-Bonded Fuel Rod
        // # zh_CN 钍键合燃料棒
        // #tr item.gtneverreset.beyond_the_stars.fuelRodThoriumBonded.tooltip
        // # Fuel for the §fReactor Silo§7: steam §fx5§7 per pillar.\nLoad it into the silo's §fRod Input Bus§7.
        // # zh_CN 供§f反应堆筒仓§7使用，每根燃料柱的蒸汽产量为 §f×5§7。\n将其放入筒仓的§f燃料棒输入总线§7。
        fuelRodThoriumBonded = define("fuelRodThoriumBonded");

        // #tr item.gtneverreset.beyond_the_stars.fuelRodNaqBonded.name
        // # Naquadah-Bonded Fuel Rod
        // # zh_CN 硅岩键合燃料棒
        // #tr item.gtneverreset.beyond_the_stars.fuelRodNaqBonded.tooltip
        // # Fuel for the §fReactor Silo§7: steam §fx9§7 per pillar.\nLoad it into the silo's §fRod Input Bus§7.
        // # zh_CN 供§f反应堆筒仓§7使用，每根燃料柱的蒸汽产量为 §f×9§7。\n将其放入筒仓的§f燃料棒输入总线§7。
        fuelRodNaqBonded = define("fuelRodNaqBonded");

        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.depletedFuelRodUranium.name
        // # Depleted Fuel Rod (Uranium)
        // # zh_CN 乏燃料棒（铀）
        // #tr item.gtneverreset.beyond_the_stars.depletedFuelRodUranium.tooltip
        // # Spent fuel. Cool it in a §fDecay Warehouse§7 first:\nonly cooled fuel yields plutonium in the §fPUREX Canyon§7.
        // # zh_CN 乏燃料。先送入§f衰变仓库§7冷却。\n仅冷却后的燃料能在 §fPUREX 后处理峡谷§7中产出钚。
        // @formatter:on
        depletedFuelRodUranium = define("depletedFuelRodUranium");

        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.depletedFuelRodMox.name
        // # Depleted Fuel Rod (MOX)
        // # zh_CN 乏燃料棒（MOX）
        // #tr item.gtneverreset.beyond_the_stars.depletedFuelRodMox.tooltip
        // # Spent fuel. Cool it in a §fDecay Warehouse§7 first:\nonly cooled fuel yields plutonium in the §fPUREX Canyon§7.
        // # zh_CN 乏燃料。先送入§f衰变仓库§7冷却。\n仅冷却后的燃料能在 §fPUREX 后处理峡谷§7中产出钚。
        // @formatter:on
        depletedFuelRodMox = define("depletedFuelRodMox");

        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.depletedFuelRodThoriumBonded.name
        // # Depleted Thorium-Bonded Fuel Rod
        // # zh_CN 乏钍键合燃料棒
        // #tr item.gtneverreset.beyond_the_stars.depletedFuelRodThoriumBonded.tooltip
        // # Spent fuel. Cool it in a §fDecay Warehouse§7 first:\nonly cooled fuel yields plutonium in the §fPUREX Canyon§7.
        // # zh_CN 乏燃料。先送入§f衰变仓库§7冷却。\n仅冷却后的燃料能在 §fPUREX 后处理峡谷§7中产出钚。
        // @formatter:on
        depletedFuelRodThoriumBonded = define("depletedFuelRodThoriumBonded");

        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.depletedFuelRodNaqBonded.name
        // # Depleted Naquadah-Bonded Fuel Rod
        // # zh_CN 乏硅岩键合燃料棒
        // #tr item.gtneverreset.beyond_the_stars.depletedFuelRodNaqBonded.tooltip
        // # Spent fuel. Cool it in a §fDecay Warehouse§7 first:\nonly cooled fuel yields plutonium in the §fPUREX Canyon§7.
        // # zh_CN 乏燃料。先送入§f衰变仓库§7冷却。\n仅冷却后的燃料能在 §fPUREX 后处理峡谷§7中产出钚。
        // @formatter:on
        depletedFuelRodNaqBonded = define("depletedFuelRodNaqBonded");

        // #tr item.gtneverreset.beyond_the_stars.turbineFanMatched.name
        // # Matched Turbine Fan
        // # zh_CN 匹配型涡轮叶轮
        // #tr item.gtneverreset.beyond_the_stars.turbineFanMatched.tooltip
        // # §8Legacy part: only the retired Turbine Hall used it.
        // # zh_CN §8旧式部件，仅用于已停用的涡轮大厅。
        turbineFanMatched = define("turbineFanMatched").setMaxStackSize(1);

        // #tr item.gtneverreset.beyond_the_stars.turbineFanTDA.name
        // # TDA-Bonded Turbine Fan
        // # zh_CN TDA 键合涡轮叶轮
        // #tr item.gtneverreset.beyond_the_stars.turbineFanTDA.tooltip
        // # §8Legacy part: only the retired Turbine Hall used it.
        // # zh_CN §8旧式部件，仅用于已停用的涡轮大厅。
        turbineFanTDA = define("turbineFanTDA").setMaxStackSize(1);

        // #tr item.gtneverreset.beyond_the_stars.turbineFanTDAOptimized.name
        // # Optimized TDA-Bonded Turbine Fan
        // # zh_CN 优化型 TDA 键合涡轮叶轮
        // #tr item.gtneverreset.beyond_the_stars.turbineFanTDAOptimized.tooltip
        // # §8Legacy part: only the retired Turbine Hall used it.
        // # zh_CN §8旧式部件，仅用于已停用的涡轮大厅。
        turbineFanTDAOptimized = define("turbineFanTDAOptimized").setMaxStackSize(1);

        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.turbineRotor.name
        // # Turbine Rotor
        // # zh_CN 涡轮转子
        // #tr item.gtneverreset.beyond_the_stars.turbineRotor.tooltip
        // # Converts steam in a gallery §fTurbine Housing§7.\n§f8§7 per plant. Wear §f0-9§7: §c-5%§7 output per point.\n§cShatters at wear 10.§7
        // # zh_CN 安装在发电机组的§f涡轮机壳§7中，用于利用蒸汽发电。\n每座电站需要 §f8§7 个。磨损度为 §f0–9§7，每点降低 §c5%§7 输出。\n§c磨损度达到 10 时碎裂。§7
        // @formatter:on
        turbineRotor = define("turbineRotor").setMaxStackSize(1)
            .setMaxDamage(10)
            .setNoRepair();

        BTSItemsFuel.register();
        BTSItemsPropellant.register();
    }

    static Item define(String name) {
        final Item item = new BTSTooltipItem().setUnlocalizedName("gtneverreset.beyond_the_stars." + name)
            .setTextureName("gtneverreset:beyond_the_stars/" + name)
            .setCreativeTab(TAB);
        GameRegistry.registerItem(item, "bts_" + name);
        return item;
    }
}
