package com.xyp.gtneverreset.loader;

import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeCandidateCache;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadFillBudget;
import com.xyp.gtneverreset.common.machine.multiblock.bee.BeeBreedingTiers;
import com.xyp.gtneverreset.common.recipe.CraftingTableRecipes;
import com.xyp.gtneverreset.common.recipe.FurnaceRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.AlloyBlastSmelterRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.AssemblerRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.BenderRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.BlastFurnaceRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.ChemicalPlantRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.ExtruderRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.FluidExtractionRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.LargeChemicalReactorRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.MixerRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.VacuumFreezerRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.ColliderRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.CrossRecipeElementReplicatorRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.DisassemblerRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.FragmentWorldCollectorRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.LightningProcessorRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.MicrobialDominatorRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.MineralLiberationFlotationRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.ModernNonCellRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.OrbitalMoltenRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.OreProcessingRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.PetrochemicalPlantRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.PlatinumProcessingRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.SatelliteRockBreakingRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.WoodChemicalPlantRecipes;
import com.xyp.gtneverreset.compat.etfuturum.EtFuturumCompat;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.Mods;

public final class RecipeLoader implements IContentLoader {

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        if (Mods.EtFuturumRequiem.isModLoaded()) {
            // All mods finish preInit before this hook runs, ahead of GT's machine recipes.
            GregTechAPI.sBeforeGTLoad.add(EtFuturumCompat::registerBlastFurnaceOre);
        }
    }

    @Override
    public void postInit() {
        registerRecipes();
    }

    @Override
    public void loadComplete() {
        registerLateRecipes();
        if (GTNRItemList.LargeBeeBreeder.hasBeenSet()) BeeBreedingTiers.initialize();
    }

    @Override
    public void serverStarting(FMLServerStartingEvent event) {
        RecipeCandidateCache.start();
        FMLCommonHandler.instance()
            .bus()
            .register(RecipeThreadFillBudget.INSTANCE);
    }

    @Override
    public void serverStopping() {
        FMLCommonHandler.instance()
            .bus()
            .unregister(RecipeThreadFillBudget.INSTANCE);
        RecipeThreadFillBudget.INSTANCE.clear();
        RecipeCandidateCache.stop();
    }

    public static void registerRecipes() {
        SatelliteRockBreakingRecipes.register();
        LightningProcessorRecipes.loadRecipes();
        CraftingTableRecipes.register();
        AssemblerRecipes.register();
        com.xyp.gtneverreset.common.recipe.gregtech.AssemblyLineRecipes.register();
        LargeChemicalReactorRecipes.register();
        ChemicalPlantRecipes.register();
        FluidExtractionRecipes.register();
        BenderRecipes.register();
        MixerRecipes.register();
        BlastFurnaceRecipes.register();
        VacuumFreezerRecipes.register();
        AlloyBlastSmelterRecipes.register();
        FurnaceRecipes.register();
    }

    public static void registerLateRecipes() {
        if (GTNRItemList.ThreeRingCollider.hasBeenSet()) {
            // GT adds the Godforge shielding recipe immediately before invoking its completion callbacks.
            if (GregTechAPI.sFullLoadFinished) ColliderRecipes.register();
            else GregTechAPI.sGTCompleteLoad.add(ColliderRecipes::register);
        }
        if (GTNRItemList.CrossRecipeElementReplicator.hasBeenSet()) CrossRecipeElementReplicatorRecipes.register();
        BenderRecipes.registerImplosionRecipes();
        ExtruderRecipes.register();
        FluidExtractionRecipes.registerIceOres();
        OreProcessingRecipes.register();
        ModernNonCellRecipes.registerLateRecipes();
        MicrobialDominatorRecipes.register();
        MineralLiberationFlotationRecipes.register();
        PlatinumProcessingRecipes.register();
        OrbitalMoltenRecipes.register();
        PetrochemicalPlantRecipes.register();
        WoodChemicalPlantRecipes.register();
        FragmentWorldCollectorRecipes.loadRecipes();
        DisassemblerRecipes.register();
    }
}
