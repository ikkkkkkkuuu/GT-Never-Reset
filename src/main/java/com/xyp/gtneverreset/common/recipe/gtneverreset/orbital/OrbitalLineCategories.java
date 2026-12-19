package com.xyp.gtneverreset.common.recipe.gtneverreset.orbital;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

import net.minecraft.item.ItemStack;

import goodgenerator.items.GGMaterial;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.recipe.RecipeCategory;
import gregtech.api.recipe.RecipeCategorySetting;
import gregtech.api.recipe.RecipeMap;
import gtPlusPlus.xmod.gregtech.api.enums.GregtechItemList;
import gtnhlanth.common.register.WerkstoffMaterialPool;

/** Display categories share a single executable recipe map. Stage translation keys are stable across languages. */
public final class OrbitalLineCategories {

    private final RecipeMap<?> map;
    private final Map<String, RecipeCategory> byTitle = new HashMap<>();
    private final Map<String, Integer> tabOrder = new HashMap<>();

    public OrbitalLineCategories(RecipeMap<?> map) {
        this.map = map;
        // #tr gtnr.recipe.orbital_lines.purified_water
        // # Orbital · Purified Water
        // # zh_CN 星环 · 纯水
        add(
            "gtnr.recipe.orbital_lines.purified_water",
            () -> Materials.Grade8PurifiedWater.getCells(1),
            "gtnr.orbital.preset.purified_water_1",
            "gtnr.orbital.preset.purified_water_2",
            "gtnr.orbital.preset.purified_water_3",
            "gtnr.orbital.preset.purified_water_4",
            "gtnr.orbital.preset.purified_water_5",
            "gtnr.orbital.preset.purified_water_6",
            "gtnr.orbital.preset.purified_water_7",
            "gtnr.orbital.preset.purified_water_8");
        // #tr gtnr.recipe.orbital_lines.platinum
        // # Orbital · Platinum Group
        // # zh_CN 星环 · 铂族金属
        add(
            "gtnr.recipe.orbital_lines.platinum",
            () -> Materials.Platinum.getDust(1),
            "gtnr.orbital.line.platinum",
            "gtnr.orbital.preset.platinum_metallic_powder",
            "gtnr.orbital.preset.palladium_metallic_powder",
            "gtnr.orbital.preset.platinum_residue",
            "gtnr.orbital.preset.crude_rhodium_metal",
            "gtnr.orbital.preset.leach_residue",
            "gtnr.orbital.preset.rarest_metal_residue",
            "gtnr.orbital.preset.iridium_metal_residue");
        // #tr gtnr.recipe.orbital_lines.indium
        // # Orbital · Indium
        // # zh_CN 星环 · 铟处理
        add(
            "gtnr.recipe.orbital_lines.indium",
            () -> Materials.Indium.getDust(1),
            "gtnr.orbital.line.indium",
            "gtnr.orbital.preset.indium");
        // #tr gtnr.recipe.orbital_lines.rare_earth
        // # Orbital · Rare Earths
        // # zh_CN 星环 · 稀土处理
        add(
            "gtnr.recipe.orbital_lines.rare_earth",
            () -> Materials.RareEarth.getDust(1),
            "gtnr.orbital.line.rare_earth");
        // #tr gtnr.recipe.orbital_lines.monazite
        // # Orbital · Monazite
        // # zh_CN 星环 · 独居石
        add(
            "gtnr.recipe.orbital_lines.monazite",
            () -> Materials.Monazite.getDust(1),
            "gtnr.orbital.line.monazite",
            "gtnr.orbital.preset.monazite");
        // #tr gtnr.recipe.orbital_lines.bastnasite
        // # Orbital · Bastnasite
        // # zh_CN 星环 · 氟碳铈矿
        add(
            "gtnr.recipe.orbital_lines.bastnasite",
            () -> Materials.Bastnasite.getDust(1),
            "gtnr.orbital.preset.bastnasite");
        // #tr gtnr.recipe.orbital_lines.nano_extraction
        // # Orbital · Nano Extraction
        // # zh_CN 星环 · 纳米萃取
        add(
            "gtnr.recipe.orbital_lines.nano_extraction",
            () -> Materials.Lanthanum.getDust(1),
            "gtnr.orbital.preset.nano_extraction");

        // #tr gtnr.recipe.orbital_lines.cerium
        // # Orbital · Cerium
        // # zh_CN 星环 · 铈分离
        add("gtnr.recipe.orbital_lines.cerium", () -> Materials.Cerium.getDust(1), "gtnr.orbital.preset.cerium");
        // #tr gtnr.recipe.orbital_lines.samarium
        // # Orbital · Samarium
        // # zh_CN 星环 · 钐分离
        add("gtnr.recipe.orbital_lines.samarium", () -> Materials.Samarium.getDust(1), "gtnr.orbital.preset.samarium");
        // #tr gtnr.recipe.orbital_lines.titanium
        // # Orbital · Titanium
        // # zh_CN 星环 · 钛冶炼
        add(
            "gtnr.recipe.orbital_lines.titanium",
            () -> Materials.Titanium.getIngots(1),
            "gtnr.orbital.preset.titanium");
        // #tr gtnr.recipe.orbital_lines.tungsten
        // # Orbital · Tungsten
        // # zh_CN 星环 · 钨矿处理
        add("gtnr.recipe.orbital_lines.tungsten", () -> Materials.Tungsten.getDust(1), "gtnr.orbital.preset.tungsten");
        // #tr gtnr.recipe.orbital_lines.isamill
        // # Orbital · IsaMill
        // # zh_CN 星环 · 艾萨研磨
        add(
            "gtnr.recipe.orbital_lines.isamill",
            () -> GregtechItemList.Controller_IsaMill.get(1),
            "gtnr.orbital.preset.isamill");
        // #tr gtnr.recipe.orbital_lines.honeycomb
        // # Orbital · Comb Processing
        // # zh_CN 星环 · 蜂巢增产
        add("gtnr.recipe.orbital_lines.honeycomb", () -> Materials.Honey.getCells(1), "gtnr.orbital.preset.honeycomb");
        // #tr gtnr.recipe.orbital_lines.netherite
        // # Orbital · Netherite
        // # zh_CN 星环 · 下界合金
        add(
            "gtnr.recipe.orbital_lines.netherite",
            () -> ItemList.Intensely_Bonded_Netherite_Nanoparticles.get(1),
            "gtnr.orbital.line.netherite",
            "gtnr.orbital.preset.ancient_debris");

        // #tr gtnr.recipe.orbital_lines.oil
        // # Orbital · Oil Refining
        // # zh_CN 星环 · 原油精炼
        add("gtnr.recipe.orbital_lines.oil", () -> Materials.Oil.getCells(1), "gtnr.orbital.preset.petroleum_refining");
        // #tr gtnr.recipe.orbital_lines.cracking
        // # Orbital · Oil Cracking
        // # zh_CN 星环 · 石油裂解
        add(
            "gtnr.recipe.orbital_lines.cracking",
            () -> Materials.Naphtha.getCells(1),
            "gtnr.orbital.preset.petroleum_cracking");
        // #tr gtnr.recipe.orbital_lines.diesel
        // # Orbital · Diesel
        // # zh_CN 星环 · 柴油调和
        add(
            "gtnr.recipe.orbital_lines.diesel",
            () -> Materials.Diesel.getCells(1),
            "gtnr.orbital.preset.diesel_blending");
        // #tr gtnr.recipe.orbital_lines.gasoline
        // # Orbital · Gasoline
        // # zh_CN 星环 · 汽油调和
        add(
            "gtnr.recipe.orbital_lines.gasoline",
            () -> Materials.GasolinePremium.getCells(1),
            "gtnr.orbital.preset.gasoline_blending",
            "gtnr.orbital.preset.ethanol_gasoline_blending");
        // #tr gtnr.recipe.orbital_lines.wood
        // # Orbital · Wood Chemistry
        // # zh_CN 星环 · 木材化工
        add(
            "gtnr.recipe.orbital_lines.wood",
            () -> Materials.Charcoal.getGems(1),
            "gtnr.orbital.preset.wood_distillation",
            "gtnr.orbital.preset.wood_oxygenates");
        // #tr gtnr.recipe.orbital_lines.kevlar
        // # Orbital · Kevlar
        // # zh_CN 星环 · 凯夫拉
        add("gtnr.recipe.orbital_lines.kevlar", () -> Materials.Kevlar.getPlates(1), "gtnr.orbital.preset.kevlar");
        // #tr gtnr.recipe.orbital_lines.radox
        // # Orbital · Radox
        // # zh_CN 星环 · 拉多
        add(
            "gtnr.recipe.orbital_lines.radox",
            () -> Materials.RadoxPolymer.getPlates(1),
            "gtnr.orbital.preset.super_heavy_radox",
            "gtnr.orbital.preset.heavy_radox",
            "gtnr.orbital.preset.light_radox",
            "gtnr.orbital.preset.super_light_radox",
            "gtnr.orbital.preset.xenoxene");

        // #tr gtnr.recipe.orbital_lines.prismatic_acid
        // # Orbital · Prismatic Acid
        // # zh_CN 星环 · 海晶酸
        add(
            "gtnr.recipe.orbital_lines.prismatic_acid",
            () -> Materials.PrismaticAcid.getCells(1),
            "gtnr.orbital.line.prismatic_acid",
            "gtnr.orbital.preset.prismatic_acid");
        // #tr gtnr.recipe.orbital_lines.pbi
        // # Orbital · Polybenzimidazole
        // # zh_CN 星环 · 聚苯并咪唑
        add("gtnr.recipe.orbital_lines.pbi", () -> Materials.Polybenzimidazole.getPlates(1), "gtnr.orbital.line.pbi");
        // #tr gtnr.recipe.orbital_lines.biological
        // # Orbital · Bioprocessing
        // # zh_CN 星环 · 生物工程
        add(
            "gtnr.recipe.orbital_lines.biological",
            () -> ItemList.Circuit_Chip_Biocell.get(1),
            "gtnr.orbital.preset.growth_medium_sterilized",
            "gtnr.orbital.preset.stem_cells",
            "gtnr.orbital.preset.seaweed_broth",
            "gtnr.orbital.preset.tau_ceti_e_seaweed_extract",
            "gtnr.orbital.preset.bio_medium_sterilized",
            "gtnr.orbital.preset.bio_cells");
        // #tr gtnr.recipe.orbital_lines.naquadah
        // # Orbital · Naquadah
        // # zh_CN 星环 · 硅岩处理
        add(
            "gtnr.recipe.orbital_lines.naquadah",
            () -> Materials.Naquadria.getDust(1),
            "gtnr.orbital.preset.naquadah",
            "gtnr.orbital.preset.enriched_naquadah",
            "gtnr.orbital.preset.naquadria");
        // #tr gtnr.recipe.orbital_lines.naquadah_preparation
        // # Orbital · Fuel Precursors
        // # zh_CN 星环 · 硅岩燃料预处理
        add(
            "gtnr.recipe.orbital_lines.naquadah_preparation",
            () -> GGMaterial.extremelyUnstableNaquadah.get(OrePrefixes.dust, 1),
            "gtnr.orbital.preset.naquadah_fuel_preparation");
        // #tr gtnr.recipe.orbital_lines.naquadah_fuel
        // # Orbital · Naquadah Fuel
        // # zh_CN 星环 · 硅岩燃料
        add(
            "gtnr.recipe.orbital_lines.naquadah_fuel",
            () -> ItemList.NaquadahFuelRefinery.get(1),
            "gtnr.orbital.preset.naquadah_fuel_3",
            "gtnr.orbital.preset.naquadah_fuel_4",
            "gtnr.orbital.preset.naquadah_fuel_5",
            "gtnr.orbital.preset.naquadah_fuel_6");
        // #tr gtnr.recipe.orbital_lines.fusion
        // # Orbital · Fusion
        // # zh_CN 星环 · 核聚变
        add("gtnr.recipe.orbital_lines.fusion", () -> ItemList.FusionComputer_LuV.get(1), "gtnr.orbital.preset.fusion");

        // #tr gtnr.recipe.orbital_lines.crystal_cycle
        // # Orbital · Crystal Cycle
        // # zh_CN 星环 · 晶体循环
        add(
            "gtnr.recipe.orbital_lines.crystal_cycle",
            () -> ItemList.Circuit_Parts_RawCrystalChip.get(1),
            "gtnr.orbital.preset.crystal_cycle");
        // #tr gtnr.recipe.orbital_lines.cerium_lutetium_garnet
        // # Orbital · Cerium LuAG
        // # zh_CN 星环 · 铈掺杂镥铝石榴石
        add(
            "gtnr.recipe.orbital_lines.cerium_lutetium_garnet",
            () -> WerkstoffMaterialPool.CeriumDopedLutetiumAluminiumGarnet.get(OrePrefixes.gemExquisite, 1),
            "gtnr.orbital.preset.cerium_lutetium_garnet");
        // #tr gtnr.recipe.orbital_lines.tesseract
        // # Orbital · Tesseract
        // # zh_CN 星环 · 超立方体
        add("gtnr.recipe.orbital_lines.tesseract", () -> ItemList.Tesseract.get(1), "gtnr.orbital.preset.tesseract");
        // #tr gtnr.recipe.orbital_lines.eternity
        // # Orbital · Eternity
        // # zh_CN 星环 · 永恒
        add("gtnr.recipe.orbital_lines.eternity", () -> Materials.Eternity.getDust(1), "gtnr.orbital.preset.eternity");
        // #tr gtnr.recipe.orbital_lines.phonon_medium
        // # Orbital · Phonon Medium
        // # zh_CN 星环 · 声子介质
        add(
            "gtnr.recipe.orbital_lines.phonon_medium",
            () -> ItemList.Phononic_Seed_Crystal.get(1),
            "gtnr.orbital.preset.phonon_medium");
        // #tr gtnr.recipe.orbital_lines.magmatter
        // # Orbital · Magmatter
        // # zh_CN 星环 · 磁物质
        add(
            "gtnr.recipe.orbital_lines.magmatter",
            () -> Materials.MagMatter.getDust(1),
            "gtnr.orbital.preset.magmatter");
        // #tr gtnr.recipe.orbital_lines.quark_gluon_plasma
        // # Orbital · Quark-Gluon Plasma
        // # zh_CN 星环 · 夸克胶子等离子体
        add(
            "gtnr.recipe.orbital_lines.quark_gluon_plasma",
            () -> Materials.QuarkGluonPlasma.getCells(1),
            "gtnr.orbital.preset.quark_gluon_plasma");
    }

    private void add(String name, Supplier<ItemStack> icon, String... titles) {
        tabOrder.put(name, tabOrder.size());
        var category = new RecipeCategory(name, map, RecipeCategorySetting::getDefault, builder -> {
            var base = map.getDefaultRecipeCategory().handlerInfoCreator.apply(builder);
            ItemStack stack = icon.get();
            return stack == null ? base : base.setDisplayStack(stack);
        });
        for (String title : titles) {
            if (byTitle.putIfAbsent(title, category) != null)
                throw new IllegalStateException("Duplicate orbital category for " + title);
        }
    }

    public RecipeCategory forLine(String title) {
        return byTitle.getOrDefault(title, map.getDefaultRecipeCategory());
    }

    public int orderOf(String category) {
        return tabOrder.getOrDefault(category, Integer.MAX_VALUE);
    }
}
