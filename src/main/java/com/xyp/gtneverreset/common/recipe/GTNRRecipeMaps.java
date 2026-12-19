package com.xyp.gtneverreset.common.recipe;

import java.util.Collections;
import java.util.Comparator;

import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.widgets.ProgressWidget;
import com.gtnewhorizons.modularui.common.widget.ProgressBar;
import com.xyp.gtneverreset.common.gui.recipe.FragmentWorldCollectionFrontend;
import com.xyp.gtneverreset.common.gui.recipe.OrbitalLineRecipeFrontend;
import com.xyp.gtneverreset.common.gui.recipe.PlatinumGateRecipeFrontend;
import com.xyp.gtneverreset.common.recipe.gtneverreset.CrossRecipeElementReplicatorRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.FragmentWorldCollectionBackend;
import com.xyp.gtneverreset.common.recipe.gtneverreset.FragmentWorldCollectorRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.WoodChemicalPlantBackend;
import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalLineCategories;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import gregtech.api.enums.GTValues;
import gregtech.api.gui.modularui.GTUITextures;
import gregtech.api.modularui2.GTGuiTextures;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMapBackend;
import gregtech.api.recipe.RecipeMapBuilder;
import gregtech.api.recipe.maps.LargeNEIFrontend;

public final class GTNRRecipeMaps {

    public static final int MODERN_CENTRIFUGE_ITEM_OUTPUTS = 9;

    public static final RecipeMap<RecipeMapBackend> LightHunterRockBreakingRecipes = RecipeMapBuilder
        // #tr gtnr.recipe.satellite_rock_breaking
        // # Satellite Rock Breaking
        // # zh_CN 卫星岩石粉碎
        .of("gtnr.recipe.satellite_rock_breaking")
        .maxIO(2, 1, 2, 0)
        .neiHandlerInfo(b -> b.setDisplayStack(GTNRItemList.MineralProcessingSatelliteMkI.get(1)))
        .build();
    public static final RecipeMap<RecipeMapBackend> LightningProcessorRecipes = RecipeMapBuilder
        // #tr gtnr.recipe.satellite_lightning
        // # Lightning Processing
        // # zh_CN 闪电处理
        .of("gtnr.recipe.satellite_lightning")
        .maxIO(6, 1, 6, 1)
        .minInputs(0, 1)
        .neiHandlerInfo(b -> b.setDisplayStack(GTNRItemList.AssemblySatelliteMkI.get(1)))
        .build();

    public static final RecipeMap<RecipeMapBackend> PLATINUM_PROCESSING = RecipeMapBuilder
        // #tr gtnr.recipe.platinum_processing
        // # Platinum Gate Processing
        // # zh_CN 铂德之门整线处理
        .of("gtnr.recipe.platinum_processing")
        .maxIO(16, 27, 16, 3)
        .progressBar(GTUITextures.PROGRESSBAR_ARROW_MULTIPLE)
        .progressBarMUI2(GTGuiTextures.PROGRESSBAR_ARROW_MULTIPLE)
        .frontend(PlatinumGateRecipeFrontend::new)
        .neiSpecialInfoFormatter(PlatinumGateRecipeFrontend::formatRequirements)
        .neiHandlerInfo(
            builder -> builder.setDisplayStack(GTNRItemList.PlatinumProcessingPlant.get(1))
                .setHeight(216)
                .setMaxRecipesPerPage(1))
        .build();

    public static final RecipeMap<RecipeMapBackend> ORBITAL_LINES = RecipeMapBuilder
        // #tr gtnr.recipe.orbital_lines
        // # Orbital Ring Production Lines
        // # zh_CN 星环阵列预设产线
        .of("gtnr.recipe.orbital_lines")
        .maxIO(9, 9, 9, 9)
        .unificateOutputNEI(false)
        .progressBar(GTUITextures.PROGRESSBAR_ARROW_MULTIPLE)
        .progressBarMUI2(GTGuiTextures.PROGRESSBAR_ARROW_MULTIPLE)
        .progressBarPos(78, 51)
        .logoPos(80, 22)
        .frontend(OrbitalLineRecipeFrontend::new)
        // Keep native tier filtering and preserve registration order for equal-power variants.
        .neiRecipeComparator(Comparator.comparingInt(recipe -> recipe.mEUt))
        .neiSpecialInfoFormatter(OrbitalLineRecipeFrontend::formatRequirements)
        .neiHandlerInfo(
            builder -> builder.setDisplayStack(GTNRItemList.OrbitalRing.get(1))
                .setHeight(216)
                .setMaxRecipesPerPage(1))
        .build();

    public static final OrbitalLineCategories ORBITAL_LINE_CATEGORIES = new OrbitalLineCategories(ORBITAL_LINES);

    public static final RecipeMap<RecipeMapBackend> PETROCHEMICAL_PLANT = RecipeMapBuilder
        // #tr gtnr.recipe.petrochemical_plant
        // # Integrated Petrochemistry
        // # zh_CN 石化工厂
        .of("gtnr.recipe.petrochemical_plant")
        .maxIO(1, 1, 2, 11)
        .minInputs(0, 1)
        .progressBar(GTUITextures.PROGRESSBAR_ARROW_MULTIPLE)
        .progressBarMUI2(GTGuiTextures.PROGRESSBAR_ARROW_MULTIPLE)
        .frontend(LargeNEIFrontend::new)
        .neiHandlerInfo(builder -> builder.setDisplayStack(GTNRItemList.PetrochemicalPlant.get(1)))
        .build();

    public static final RecipeMap<WoodChemicalPlantBackend> WOOD_CHEMICAL_PLANT_RECIPES = RecipeMapBuilder
        // #tr gtnr.recipe.wood_chemical_plant
        // # Wood Chemical Plant
        // # zh_CN 木化工厂
        .of("gtnr.recipe.wood_chemical_plant", WoodChemicalPlantBackend::new)
        .maxIO(2, 2, 1, 16)
        .progressBar(GTUITextures.PROGRESSBAR_ARROW_MULTIPLE)
        .progressBarMUI2(GTGuiTextures.PROGRESSBAR_ARROW_MULTIPLE)
        .frontend(LargeNEIFrontend::new)
        .neiHandlerInfo(
            builder -> builder.setDisplayStack(GTNRItemList.WoodChemicalPlant.get(1))
                .setHeight(166)
                .setMaxRecipesPerPage(1))
        .build();

    public static final RecipeMap<RecipeMapBackend> DISASSEMBLER_RECIPES = RecipeMapBuilder
        // #tr gtnr.recipe.disassembler
        // # Disassembler
        // # zh_CN 拆解机
        .of("gtnr.recipe.disassembler")
        .maxIO(1, 9, 0, 0)
        .minInputs(1, 0)
        .useCustomFilterForNEI()
        .neiSpecialInfoFormatter(
            info -> Collections.singletonList(
                StatCollector.translateToLocalFormatted(
                    // #tr gtnr.recipe.disassembler.tier
                    // # Minimum disassembler tier: %s
                    // # zh_CN 最低拆解机等级：%s
                    "gtnr.recipe.disassembler.tier",
                    GTValues.VN[info.recipe.mSpecialValue])))
        .build();

    public static final RecipeMap<RecipeMapBackend> MODERN_MIXER_RECIPES = RecipeMapBuilder
        // #tr gtnr.recipe.modern_mixer
        // # Small Mixer (Direct Fluids)
        // # zh_CN 小型搅拌机（直接流体）
        .of("gtnr.recipe.modern_mixer")
        .maxIO(6, 1, 2, 1)
        .progressBar(GTUITextures.PROGRESSBAR_MIXER, ProgressBar.Direction.CIRCULAR_CW)
        .progressBarMUI2(GTGuiTextures.PROGRESSBAR_MIXER, ProgressWidget.Direction.CIRCULAR_CW)
        .frontend(LargeNEIFrontend::new)
        .build();

    public static final RecipeMap<RecipeMapBackend> MODERN_ELECTROLYZER_RECIPES = RecipeMapBuilder
        // #tr gtnr.recipe.modern_electrolyzer
        // # Small Electrolyzer (Direct Fluids)
        // # zh_CN 小型电解机（直接流体）
        .of("gtnr.recipe.modern_electrolyzer")
        .maxIO(2, 6, 1, 6)
        .progressBar(GTUITextures.PROGRESSBAR_EXTRACT)
        .progressBarMUI2(GTGuiTextures.PROGRESSBAR_EXTRACT)
        .frontend(LargeNEIFrontend::new)
        .build();

    public static final RecipeMap<RecipeMapBackend> MODERN_CHEMICAL_RECIPES = RecipeMapBuilder
        // #tr gtnr.recipe.modern_chemical_reactor
        // # Small Chemical Reactor (Direct Fluids)
        // # zh_CN 小型化学反应釜（直接流体）
        .of("gtnr.recipe.modern_chemical_reactor")
        .maxIO(6, 6, 6, 6)
        .progressBar(GTUITextures.PROGRESSBAR_ARROW_MULTIPLE)
        .progressBarMUI2(GTGuiTextures.PROGRESSBAR_ARROW_MULTIPLE)
        .frontend(LargeNEIFrontend::new)
        .build();

    public static final RecipeMap<RecipeMapBackend> MODERN_CENTRIFUGE_RECIPES = RecipeMapBuilder
        // #tr gtnr.recipe.modern_centrifuge
        // # Small Centrifuge (Direct Fluids)
        // # zh_CN 小型离心机（直接流体）
        .of("gtnr.recipe.modern_centrifuge")
        .maxIO(2, MODERN_CENTRIFUGE_ITEM_OUTPUTS, 1, 6)
        .progressBar(GTUITextures.PROGRESSBAR_EXTRACT)
        .progressBarMUI2(GTGuiTextures.PROGRESSBAR_EXTRACT)
        .frontend(LargeNEIFrontend::new)
        .build();

    public static final RecipeMap<FragmentWorldCollectionBackend> FRAGMENT_WORLD_COLLECTION_RECIPES = RecipeMapBuilder
        // #tr recipe.gtneverreset.fragment_world_collection
        // # Fragment World Collection
        // # zh_CN 碎片世界采集
        .of("recipe.gtneverreset.fragment_world_collection", FragmentWorldCollectionBackend::new)
        .maxIO(4, FragmentWorldCollectorRecipes.MAX_ITEM_OUTPUTS, 1, 1)
        .minInputs(1, 0)
        .progressBar(GTUITextures.PROGRESSBAR_MACERATE)
        .progressBarPos(56, 35)
        .logoPos(56, 80)
        .neiRecipeBackgroundSize(170, 126)
        .frontend(FragmentWorldCollectionFrontend::new)
        .neiHandlerInfo(
            builder -> builder.setDisplayStack(GTNRItemList.FragmentWorldCollector.get(1))
                .setHeight(178)
                .setMaxRecipesPerPage(1))
        .build();

    public static final RecipeMap<CrossRecipeElementReplicatorRecipes.Backend> CROSS_RECIPE_ELEMENT_REPLICATOR_RECIPES = RecipeMapBuilder
        // #tr gtnr.recipe.cross_recipe_element_replicator
        // # Element Replication
        // # zh_CN 元素复制
        .of("gtnr.recipe.cross_recipe_element_replicator", CrossRecipeElementReplicatorRecipes.Backend::new)
        .maxIO(1, 1, 2, 1)
        .minInputs(0, 1)
        .neiHandlerInfo(builder -> builder.setDisplayStack(GTNRItemList.CrossRecipeElementReplicator.get(1)))
        .neiSpecialInfoFormatter(
            info -> info.recipe.mFluidInputs.length < 2 ? Collections.emptyList()
                : Collections.singletonList(
                    StatCollector.translateToLocal(
                        // #tr gtnr.recipe.cross_recipe_element_replicator.fluid_sample
                        // # Requires 1 mB of the element as a reusable sample.
                        // # zh_CN 需要 1 mB 元素作为可重复使用的样本。
                        "gtnr.recipe.cross_recipe_element_replicator.fluid_sample")))
        .build();

    public static final RecipeMap<RecipeMapBackend> ORE_PROCESSING_RECIPES = RecipeMapBuilder
        // #tr recipe.gtneverreset.ore_processing
        // # Ore Processing
        // # zh_CN 矿石处理
        .of("recipe.gtneverreset.ore_processing")
        .maxIO(1, 18, 0, 0)
        .minInputs(1, 0)
        .progressBar(GTUITextures.PROGRESSBAR_ARROW_MULTIPLE)
        .frontend(LargeNEIFrontend::new)
        .neiHandlerInfo(
            builder -> builder.setDisplayStack(GTNRItemList.LargeOreProcessor.get(1))
                .setHeight(160)
                .setMaxRecipesPerPage(1))
        .build();
}
