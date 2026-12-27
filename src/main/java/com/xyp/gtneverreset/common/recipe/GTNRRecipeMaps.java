package com.xyp.gtneverreset.common.recipe;

import java.util.Collections;

import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.widgets.ProgressWidget;
import com.gtnewhorizons.modularui.common.widget.ProgressBar;
import com.xyp.gtneverreset.common.gui.recipe.ColliderCondensateFrontend;
import com.xyp.gtneverreset.common.gui.recipe.FragmentWorldCollectionFrontend;
import com.xyp.gtneverreset.common.gui.recipe.MineralLiberationFlotationFrontend;
import com.xyp.gtneverreset.common.gui.recipe.PlatinumGateRecipeFrontend;
import com.xyp.gtneverreset.common.recipe.gtneverreset.ColliderRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.CrossRecipeElementReplicatorRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.FragmentWorldCollectionBackend;
import com.xyp.gtneverreset.common.recipe.gtneverreset.FragmentWorldCollectorRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.WoodChemicalPlantBackend;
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

    public static final RecipeMap<ColliderRecipes.AccelerationBackend> colliderAccelerationRecipes = RecipeMapBuilder
        // #tr gtnr.recipe.collider.acceleration
        // # Particle Acceleration (Ring 1)
        // # zh_CN 粒子加速（第一环）
        .of("gtnr.recipe.collider.acceleration", ColliderRecipes.AccelerationBackend::new)
        .maxIO(9, 9, 1, 1)
        .minInputs(0, 0)
        .frontend(LargeNEIFrontend::new)
        .neiHandlerInfo(b -> b.setDisplayStack(GTNRItemList.ThreeRingCollider.get(1)))
        .build();

    public static final RecipeMap<RecipeMapBackend> colliderTargetRecipes = RecipeMapBuilder
        // #tr gtnr.recipe.collider.target
        // # Target Irradiation (Ring 1)
        // # zh_CN 靶室照射（第一环）
        .of("gtnr.recipe.collider.target")
        .maxIO(3, 1, 0, 0)
        .minInputs(1, 0)
        .neiHandlerInfo(b -> b.setDisplayStack(GTNRItemList.ThreeRingCollider.get(1)))
        .build();

    public static final RecipeMap<RecipeMapBackend> colliderBeamRecipes = RecipeMapBuilder
        // #tr gtnr.recipe.collider.beam
        // # Beam Crafting (Ring 2)
        // # zh_CN 束流合成（第二环）
        .of("gtnr.recipe.collider.beam")
        .maxIO(4, 2, 2, 2)
        .minInputs(0, 0)
        .frontend(LargeNEIFrontend::new)
        .neiHandlerInfo(b -> b.setDisplayStack(GTNRItemList.ThreeRingCollider.get(1)))
        .build();

    public static final RecipeMap<RecipeMapBackend> colliderCondensateRecipes = RecipeMapBuilder
        // #tr gtnr.recipe.collider.condensate
        // # BEC Assembly (Ring 3)
        // # zh_CN BEC 装配（第三环）
        .of("gtnr.recipe.collider.condensate")
        .maxIO(16, 1, 4, 0)
        .minInputs(1, 0)
        .logoPos(151, 63)
        .neiRecipeBackgroundSize(170, 90)
        .neiTransferRect(88, 8, 18, 72)
        .neiTransferRect(124, 8, 18, 72)
        .neiTransferRect(142, 26, 18, 18)
        .frontend(ColliderCondensateFrontend::new)
        .neiHandlerInfo(
            b -> b.setDisplayStack(GTNRItemList.ThreeRingCollider.get(1))
                .setHeight(220)
                .setMaxRecipesPerPage(1))
        .build();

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

    public static final RecipeMap<RecipeMapBackend> microbialDominatorRecipes = RecipeMapBuilder
        // #tr gtnr.recipe.microbial_dominator
        // # Microbial Dominator
        // # zh_CN 微生物支配者
        .of("gtnr.recipe.microbial_dominator")
        .maxIO(9, 1, 3, 1)
        .minInputs(1, 1)
        .frontend(LargeNEIFrontend::new)
        .neiHandlerInfo(
            builder -> builder.setDisplayStack(GTNRItemList.MicrobialDominator.get(1))
                .setMaxRecipesPerPage(1))
        .build();

    public static final RecipeMap<RecipeMapBackend> mineralLiberationFlotationRecipes = RecipeMapBuilder
        // #tr gtnr.recipe.mineral_liberation_flotation
        // # Mineral Liberation and Flotation
        // # zh_CN 澄渊研浮联合处理
        .of("gtnr.recipe.mineral_liberation_flotation")
        .maxIO(2, 0, 1, 1)
        .minInputs(1, 1)
        .frontend(MineralLiberationFlotationFrontend::new)
        .neiHandlerInfo(builder -> builder.setDisplayStack(GTNRItemList.MineralLiberationFlotationComplex.get(1)))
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

    public static final RecipeMap<RecipeMapBackend> ORBITAL_MOLTEN = RecipeMapBuilder
        // #tr gtnr.recipe.orbital_molten
        // # Orbital Ring Melting
        // # zh_CN 星环阵列熔炼
        .of("gtnr.recipe.orbital_molten")
        .maxIO(6, 6, 1, 9)
        .minInputs(1, 0)
        .frontend(LargeNEIFrontend::new)
        .neiSpecialInfoFormatter(
            info -> Collections.singletonList(
                StatCollector.translateToLocalFormatted(
                    "GT5U.nei.heat_capacity",
                    String.format("%,d", info.recipe.mSpecialValue))))
        .neiHandlerInfo(builder -> builder.setDisplayStack(GTNRItemList.OrbitalRing.get(1)))
        .build();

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
