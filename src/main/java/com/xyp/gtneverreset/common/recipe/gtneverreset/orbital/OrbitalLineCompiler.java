package com.xyp.gtneverreset.common.recipe.gtneverreset.orbital;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeCatalog.Route;
import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.recipes.OrbitalRecipePool;

import gregtech.api.enums.Materials;
import gregtech.api.util.GTUtility.FluidId;

/** Resolve recipe sources once, then register a selectable net recipe for each feed and finished product. */
public final class OrbitalLineCompiler {

    private final List<Route> routes;
    private final Map<String, List<Route>> groups = new LinkedHashMap<>();
    private final Set<OrbitalLineBatch.Signature> seen = new HashSet<>();

    private OrbitalLineCompiler(List<Route> routes) {
        this.routes = routes;
        for (var route : routes) groups.computeIfAbsent(family(route.tag()), key -> new ArrayList<>())
            .add(route);
    }

    public static void register() {
        try {
            var book = new OrbitalRecipeCatalog();
            OrbitalRecipePool.registerRecipeChains(book);
            new OrbitalLineCompiler(book.compile()).registerLines();
        } catch (RuntimeException | LinkageError ex) {
            GTNeverReset.LOG.error("could not resolve orbital production lines", ex);
        }
    }

    // Do not cross unrelated material chains because they happen to share water, gases or byproducts.
    private static String family(String tag) {
        if (tag.startsWith("purified_water_")) return "water";
        if (tag.startsWith("naquadah_fuel_")) return "fuel";
        return switch (tag) {
            case "platinum_metallic_powder", "palladium_metallic_powder", "platinum_residue", "crude_rhodium_metal", "leach_residue", "rarest_metal_residue", "iridium_metal_residue" -> "platinum";
            case "monazite", "bastnasite", "cerium", "samarium" -> "lanthanide";
            case "naquadah", "enriched_naquadah", "naquadria" -> "naquadah";
            case "super_heavy_radox", "heavy_radox", "light_radox", "super_light_radox", "xenoxene" -> "radox";
            case "growth_medium_sterilized", "stem_cells", "seaweed_broth", "tau_ceti_e_seaweed_extract", "bio_medium_sterilized", "bio_cells" -> "bio";
            case "petroleum_refining", "petroleum_cracking", "diesel_blending", "gasoline_blending", "ethanol_gasoline_blending" -> "oil";
            case "wood_distillation", "wood_oxygenates" -> "wood";
            default -> tag;
        };
    }

    private void registerLines() {
        for (var entry : groups.entrySet()) {
            String group = entry.getKey();
            List<Route> members = entry.getValue();
            for (var route : members) {
                try {
                    if (group.equals("nano_extraction") && route.selector() != null) {
                        // Every supported feed can supply each element. The terminal circuit chooses the resin.
                        for (Route feed : members) {
                            if (feed.selector() != null || !feed.data().outputs.containsKey(route.root())) continue;
                            var batch = new OrbitalLineBatch(route);
                            if (batch.supply(feed, feed.targets())) publish(route, batch);
                        }
                        continue;
                    }
                    if (group.equals("oil") && !route.tag()
                        .equals("petroleum_refining")) {
                        for (var feed : members) {
                            if (!feed.tag()
                                .equals("petroleum_refining")) continue;
                            var batch = new OrbitalLineBatch(route);
                            prepareOil(batch, members, feed);
                            if (batch.supply(feed, feed.data().outputs.keySet())) publish(route, batch);
                        }
                    }
                    var batch = new OrbitalLineBatch(route);
                    switch (group) {
                        case "water", "fusion", "kevlar" -> supplyProducts(batch, members);
                        case "bio" -> supplyProducts(
                            batch,
                            members,
                            "bio_cells",
                            "bio_medium_sterilized",
                            "tau_ceti_e_seaweed_extract",
                            "seaweed_broth",
                            "stem_cells",
                            "growth_medium_sterilized");
                        case "fuel" -> {
                            supplyProducts(batch, members, "naquadah_fuel_5", "naquadah_fuel_4", "naquadah_fuel_3");
                            // Synthesize the catalyst last, after all consumers have contributed their demand.
                            for (var r : members) if (!r.recovery() && r.tag()
                                .equals("naquadah_fuel_preparation")
                                && r.targets()
                                    .size() > 1)
                                batch.supply(r, r.targets());
                            supplyProducts(batch, members, "naquadah_fuel_preparation");
                            supplyProducts(batch, groups.getOrDefault("radox", List.of()), "xenoxene");
                            if (!route.recovery()) for (Route r : members) if (r.recovery()) batch.process(r);
                        }
                        case "wood" -> {
                            if (route.tag()
                                .equals("wood_oxygenates")) supplyProducts(batch, members, "wood_distillation");
                            else finishProducts(batch, members, "wood_distillation");
                        }
                        case "titanium", "platinum", "lanthanide", "naquadah", "radox", "prismatic_acid", "ancient_debris" -> finishProducts(
                            batch,
                            members);
                        case "isamill" -> {
                            for (var r : members) if (!r.recovery() && r.targets()
                                .contains(FluidId.create(OrbitalRecipeResources.PineOil))) batch.supply(r, r.targets());
                            finishProducts(batch, members);
                        }
                        case "honeycomb" -> finishProducts(batch, groups.getOrDefault("platinum", List.of()));
                        default -> {}
                    }
                    if (group.equals("ancient_debris") || group.equals("prismatic_acid"))
                        supplyProducts(batch, groups.getOrDefault("water", List.of()));
                    publish(route, batch);
                } catch (RuntimeException ex) {
                    GTNeverReset.LOG.warn("could not assemble orbital line {} from {}", route.tag(), route.root(), ex);
                }
            }
        }
        GTNeverReset.LOG.info("registered {} orbital batches from {} source routes", seen.size(), routes.size());
    }

    private static void prepareOil(OrbitalLineBatch batch, List<Route> members, Route feed) {
        supplyProducts(batch, members, "gasoline_blending");
        Set<Object> external = new HashSet<>(feed.data().outputs.keySet());
        external.add(FluidId.create(Materials.Hydrogen.getGas(1)));
        external.add(FluidId.create(Materials.Water.getFluid(1)));
        external.add(FluidId.create(Materials.Steam.getGas(1)));
        for (var r : members) {
            if (!r.tag()
                .equals("petroleum_cracking") || !external.contains(r.root())) continue;
            var products = new HashSet<>(r.data().outputs.keySet());
            products.removeAll(external);
            batch.supply(r, products);
        }
    }

    private static void supplyProducts(OrbitalLineBatch batch, List<Route> sources, String... priorities) {
        var order = priorities.length == 0 ? List.of("") : List.of(priorities);
        for (String tag : order) {
            boolean more;
            do {
                more = false;
                for (Route r : sources) {
                    if (r.recovery() || !tag.isEmpty() && !tag.equals(r.tag())) continue;
                    more |= batch.supply(r, r.targets());
                }
            } while (more);
        }
    }

    private static void finishProducts(OrbitalLineBatch batch, List<Route> members, String... allowed) {
        // Keep an entry material as the feed, even if a later recovery step returns a fraction of it.
        Set<Object> processed = new HashSet<>();
        boolean more;
        do {
            more = false;
            for (Route r : members) {
                if (allowed.length != 0 && !List.of(allowed)
                    .contains(r.tag()) || processed.contains(r.root())) continue;
                if (batch.process(r)) {
                    more = true;
                    processed.add(r.root());
                }
            }
        } while (more);
    }

    private void publish(Route route, OrbitalLineBatch batch) {
        var signature = batch.signature();
        if (seen.contains(signature)) return;
        batch.register(title(route.tag()));
        seen.add(signature);
    }

    private static String title(String tag) {
        return switch (tag) {
            // #tr gtnr.orbital.preset.wood_distillation
            // # Wood Distillation
            // # zh_CN 木材干馏
            case "wood_distillation" -> "gtnr.orbital.preset.wood_distillation";
            // #tr gtnr.orbital.preset.wood_oxygenates
            // # Wood Oxygenates
            // # zh_CN 木材含氧化合物
            case "wood_oxygenates" -> "gtnr.orbital.preset.wood_oxygenates";
            // #tr gtnr.orbital.preset.petroleum_refining
            // # Petroleum Refining
            // # zh_CN 原油精炼
            case "petroleum_refining" -> "gtnr.orbital.preset.petroleum_refining";
            // #tr gtnr.orbital.preset.petroleum_cracking
            // # Petroleum Cracking
            // # zh_CN 石油裂解
            case "petroleum_cracking" -> "gtnr.orbital.preset.petroleum_cracking";
            // #tr gtnr.orbital.preset.diesel_blending
            // # Diesel Blending
            // # zh_CN 柴油调和
            case "diesel_blending" -> "gtnr.orbital.preset.diesel_blending";
            // #tr gtnr.orbital.preset.gasoline_blending
            // # Gasoline Blending
            // # zh_CN 汽油调和
            case "gasoline_blending" -> "gtnr.orbital.preset.gasoline_blending";
            // #tr gtnr.orbital.preset.ethanol_gasoline_blending
            // # Ethanol Gasoline Blending
            // # zh_CN 乙醇汽油
            case "ethanol_gasoline_blending" -> "gtnr.orbital.preset.ethanol_gasoline_blending";
            // #tr gtnr.orbital.preset.titanium
            // # Titanium
            // # zh_CN 钛冶炼
            case "titanium" -> "gtnr.orbital.preset.titanium";
            // #tr gtnr.orbital.preset.tungsten
            // # Tungsten
            // # zh_CN 钨矿处理
            case "tungsten" -> "gtnr.orbital.preset.tungsten";
            // #tr gtnr.orbital.preset.indium
            // # Indium
            // # zh_CN 铟粉提取
            case "indium" -> "gtnr.orbital.preset.indium";
            // #tr gtnr.orbital.preset.isamill
            // # IsaMill
            // # zh_CN 艾萨研磨
            case "isamill" -> "gtnr.orbital.preset.isamill";
            // #tr gtnr.orbital.preset.purified_water_1
            // # Purified Water 1
            // # zh_CN 一级纯水
            case "purified_water_1" -> "gtnr.orbital.preset.purified_water_1";
            // #tr gtnr.orbital.preset.purified_water_2
            // # Purified Water 2
            // # zh_CN 二级纯水
            case "purified_water_2" -> "gtnr.orbital.preset.purified_water_2";
            // #tr gtnr.orbital.preset.purified_water_3
            // # Purified Water 3
            // # zh_CN 三级纯水
            case "purified_water_3" -> "gtnr.orbital.preset.purified_water_3";
            // #tr gtnr.orbital.preset.purified_water_4
            // # Purified Water 4
            // # zh_CN 四级纯水
            case "purified_water_4" -> "gtnr.orbital.preset.purified_water_4";
            // #tr gtnr.orbital.preset.purified_water_5
            // # Purified Water 5
            // # zh_CN 五级纯水
            case "purified_water_5" -> "gtnr.orbital.preset.purified_water_5";
            // #tr gtnr.orbital.preset.purified_water_6
            // # Purified Water 6
            // # zh_CN 六级纯水
            case "purified_water_6" -> "gtnr.orbital.preset.purified_water_6";
            // #tr gtnr.orbital.preset.purified_water_7
            // # Purified Water 7
            // # zh_CN 七级纯水
            case "purified_water_7" -> "gtnr.orbital.preset.purified_water_7";
            // #tr gtnr.orbital.preset.purified_water_8
            // # Purified Water 8
            // # zh_CN 八级纯水
            case "purified_water_8" -> "gtnr.orbital.preset.purified_water_8";
            // #tr gtnr.orbital.preset.platinum_metallic_powder
            // # Platinum Metallic Powder
            // # zh_CN 铂族精炼
            case "platinum_metallic_powder" -> "gtnr.orbital.preset.platinum_metallic_powder";
            // #tr gtnr.orbital.preset.palladium_metallic_powder
            // # Palladium Metallic Powder
            // # zh_CN 钯精炼
            case "palladium_metallic_powder" -> "gtnr.orbital.preset.palladium_metallic_powder";
            // #tr gtnr.orbital.preset.platinum_residue
            // # Platinum Residue
            // # zh_CN 铂族残渣
            case "platinum_residue" -> "gtnr.orbital.preset.platinum_residue";
            // #tr gtnr.orbital.preset.crude_rhodium_metal
            // # Crude Rhodium Metal
            // # zh_CN 粗铑精炼
            case "crude_rhodium_metal" -> "gtnr.orbital.preset.crude_rhodium_metal";
            // #tr gtnr.orbital.preset.leach_residue
            // # Leach Residue
            // # zh_CN 浸出残渣
            case "leach_residue" -> "gtnr.orbital.preset.leach_residue";
            // #tr gtnr.orbital.preset.rarest_metal_residue
            // # Rarest Metal Residue
            // # zh_CN 稀有金属残渣
            case "rarest_metal_residue" -> "gtnr.orbital.preset.rarest_metal_residue";
            // #tr gtnr.orbital.preset.iridium_metal_residue
            // # Iridium Metal Residue
            // # zh_CN 铱精炼
            case "iridium_metal_residue" -> "gtnr.orbital.preset.iridium_metal_residue";
            // #tr gtnr.orbital.preset.monazite
            // # Monazite
            // # zh_CN 独居石分离
            case "monazite" -> "gtnr.orbital.preset.monazite";
            // #tr gtnr.orbital.preset.bastnasite
            // # Bastnasite
            // # zh_CN 氟碳铈矿
            case "bastnasite" -> "gtnr.orbital.preset.bastnasite";
            // #tr gtnr.orbital.preset.cerium
            // # Cerium
            // # zh_CN 铈分离
            case "cerium" -> "gtnr.orbital.preset.cerium";
            // #tr gtnr.orbital.preset.samarium
            // # Samarium
            // # zh_CN 钐分离
            case "samarium" -> "gtnr.orbital.preset.samarium";
            // #tr gtnr.orbital.preset.ancient_debris
            // # Ancient Debris
            // # zh_CN 下界合金精炼
            case "ancient_debris" -> "gtnr.orbital.preset.ancient_debris";
            // #tr gtnr.orbital.preset.kevlar
            // # Kevlar
            // # zh_CN 凯夫拉
            case "kevlar" -> "gtnr.orbital.preset.kevlar";
            // #tr gtnr.orbital.preset.naquadah
            // # Naquadah
            // # zh_CN 硅岩处理
            case "naquadah" -> "gtnr.orbital.preset.naquadah";
            // #tr gtnr.orbital.preset.enriched_naquadah
            // # Enriched Naquadah
            // # zh_CN 富集硅岩处理
            case "enriched_naquadah" -> "gtnr.orbital.preset.enriched_naquadah";
            // #tr gtnr.orbital.preset.naquadria
            // # Naquadria
            // # zh_CN 硅岩金属处理
            case "naquadria" -> "gtnr.orbital.preset.naquadria";
            // #tr gtnr.orbital.preset.nano_extraction
            // # Nano Extraction
            // # zh_CN 纳米萃取
            case "nano_extraction" -> "gtnr.orbital.preset.nano_extraction";
            // #tr gtnr.orbital.preset.prismatic_acid
            // # Prismatic Acid
            // # zh_CN 海晶酸精炼
            case "prismatic_acid" -> "gtnr.orbital.preset.prismatic_acid";
            // #tr gtnr.orbital.preset.growth_medium_sterilized
            // # Growth Medium Sterilized
            // # zh_CN 无菌生长培养基
            case "growth_medium_sterilized" -> "gtnr.orbital.preset.growth_medium_sterilized";
            // #tr gtnr.orbital.preset.stem_cells
            // # Stem Cells
            // # zh_CN 干细胞
            case "stem_cells" -> "gtnr.orbital.preset.stem_cells";
            // #tr gtnr.orbital.preset.seaweed_broth
            // # Seaweed Broth
            // # zh_CN 海藻培养液
            case "seaweed_broth" -> "gtnr.orbital.preset.seaweed_broth";
            // #tr gtnr.orbital.preset.tau_ceti_e_seaweed_extract
            // # Tau Ceti E Seaweed Extract
            // # zh_CN 鲸鱼座T星E藻类提取物
            case "tau_ceti_e_seaweed_extract" -> "gtnr.orbital.preset.tau_ceti_e_seaweed_extract";
            // #tr gtnr.orbital.preset.bio_medium_sterilized
            // # Bio Medium Sterilized
            // # zh_CN 无菌生物培养基
            case "bio_medium_sterilized" -> "gtnr.orbital.preset.bio_medium_sterilized";
            // #tr gtnr.orbital.preset.bio_cells
            // # Bio Cells
            // # zh_CN 生物细胞
            case "bio_cells" -> "gtnr.orbital.preset.bio_cells";
            // #tr gtnr.orbital.preset.super_heavy_radox
            // # Super Heavy Radox
            // # zh_CN 超重拉多
            case "super_heavy_radox" -> "gtnr.orbital.preset.super_heavy_radox";
            // #tr gtnr.orbital.preset.heavy_radox
            // # Heavy Radox
            // # zh_CN 重拉多
            case "heavy_radox" -> "gtnr.orbital.preset.heavy_radox";
            // #tr gtnr.orbital.preset.light_radox
            // # Light Radox
            // # zh_CN 轻拉多
            case "light_radox" -> "gtnr.orbital.preset.light_radox";
            // #tr gtnr.orbital.preset.super_light_radox
            // # Super Light Radox
            // # zh_CN 超轻拉多
            case "super_light_radox" -> "gtnr.orbital.preset.super_light_radox";
            // #tr gtnr.orbital.preset.xenoxene
            // # Xenoxene
            // # zh_CN 拉多精炼
            case "xenoxene" -> "gtnr.orbital.preset.xenoxene";
            // #tr gtnr.orbital.preset.naquadah_fuel_preparation
            // # Naquadah Fuel Preparation
            // # zh_CN 硅岩燃料预处理
            case "naquadah_fuel_preparation" -> "gtnr.orbital.preset.naquadah_fuel_preparation";
            // #tr gtnr.orbital.preset.naquadah_fuel_3
            // # Naquadah Fuel 3
            // # zh_CN 三级硅岩燃料
            case "naquadah_fuel_3" -> "gtnr.orbital.preset.naquadah_fuel_3";
            // #tr gtnr.orbital.preset.naquadah_fuel_4
            // # Naquadah Fuel 4
            // # zh_CN 四级硅岩燃料
            case "naquadah_fuel_4" -> "gtnr.orbital.preset.naquadah_fuel_4";
            // #tr gtnr.orbital.preset.naquadah_fuel_5
            // # Naquadah Fuel 5
            // # zh_CN 五级硅岩燃料
            case "naquadah_fuel_5" -> "gtnr.orbital.preset.naquadah_fuel_5";
            // #tr gtnr.orbital.preset.naquadah_fuel_6
            // # Naquadah Fuel 6
            // # zh_CN 六级硅岩燃料
            case "naquadah_fuel_6" -> "gtnr.orbital.preset.naquadah_fuel_6";
            // #tr gtnr.orbital.preset.fusion
            // # Fusion
            // # zh_CN 核聚变
            case "fusion" -> "gtnr.orbital.preset.fusion";
            // #tr gtnr.orbital.preset.honeycomb
            // # Honeycomb
            // # zh_CN 蜂巢增产
            case "honeycomb" -> "gtnr.orbital.preset.honeycomb";
            // #tr gtnr.orbital.preset.crystal_cycle
            // # Crystal Cycle
            // # zh_CN 晶体循环
            case "crystal_cycle" -> "gtnr.orbital.preset.crystal_cycle";
            // #tr gtnr.orbital.preset.cerium_lutetium_garnet
            // # Cerium Lutetium Garnet
            // # zh_CN 铈掺杂镥铝石榴石
            case "cerium_lutetium_garnet" -> "gtnr.orbital.preset.cerium_lutetium_garnet";
            // #tr gtnr.orbital.preset.tesseract
            // # Tesseract
            // # zh_CN 超立方体
            case "tesseract" -> "gtnr.orbital.preset.tesseract";
            // #tr gtnr.orbital.preset.eternity
            // # Eternity
            // # zh_CN 永恒
            case "eternity" -> "gtnr.orbital.preset.eternity";
            // #tr gtnr.orbital.preset.phonon_medium
            // # Phonon Medium
            // # zh_CN 声子介质
            case "phonon_medium" -> "gtnr.orbital.preset.phonon_medium";
            // #tr gtnr.orbital.preset.magmatter
            // # Magmatter
            // # zh_CN 磁物质
            case "magmatter" -> "gtnr.orbital.preset.magmatter";
            // #tr gtnr.orbital.preset.quark_gluon_plasma
            // # Quark Gluon Plasma
            // # zh_CN 夸克胶子等离子体
            case "quark_gluon_plasma" -> "gtnr.orbital.preset.quark_gluon_plasma";
            default -> throw new IllegalArgumentException("unknown production line " + tag);
        };
    }
}
