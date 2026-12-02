package com.xyp.gtneverreset.loader;

import static net.minecraft.util.StatCollector.translateToLocal;

import com.gtnewhorizon.gtnhlib.util.AnimatedTooltipHandler;
import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSFluids;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItems;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsFuel;
import com.xyp.gtneverreset.common.machine.multiblock.MTECascadeHall;
import com.xyp.gtneverreset.common.machine.multiblock.MTEEnrichmentTrain;
import com.xyp.gtneverreset.common.machine.multiblock.MTEExtractionPlatform;
import com.xyp.gtneverreset.common.machine.multiblock.MTEFuelFabricationHall;
import com.xyp.gtneverreset.common.machine.multiblock.MTEPurexCanyon;
import com.xyp.gtneverreset.common.machine.multiblock.MTESiteBatchingPlant;
import com.xyp.gtneverreset.common.recipe.gregtech.CentrifugeRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.ChemicalDehydratorRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.ChemicalPlantRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.ChemicalReactorRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.DigesterRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.DistillationTowerRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.FlotationCellRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.FluidExtractionRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.FluidSolidifierRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.FormingPressRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.IsotopeDecayRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.LatheRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.MillingRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.MixerRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.NeutronActivatorRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.PreciseAssemblerRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.QuantumForceTransformerRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.VacuumFurnaceRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.CascadeHallRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.FuelFabricationHallRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.PurexCanyonRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.SiteBatchingPlantRecipes;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;
import com.xyp.gtneverreset.utils.text.AnimatedText;

import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;

public final class NuclearFuelContentLoader implements IContentLoader {

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        if (!BeyondTheStarsContentLoader.isEnabled()) return;

        BTSItems.register();
        BTSFluids.register();
    }

    @Override
    public void postInit() {
        if (!BeyondTheStarsContentLoader.isEnabled()) return;

        BTSItemsFuel.registerOreDictNames();
        MillingRecipes.registerNuclearFuelRecipes();
        FlotationCellRecipes.registerNuclearFuelRecipes();
        MixerRecipes.registerNuclearFuelRecipes();
        DigesterRecipes.registerNuclearFuelRecipes();
        ChemicalPlantRecipes.registerNuclearFuelRecipes();
        ChemicalReactorRecipes.registerNuclearFuelRecipes();
        ChemicalDehydratorRecipes.registerNuclearFuelRecipes();
        DistillationTowerRecipes.registerNuclearFuelRecipes();
        CascadeHallRecipes.registerNuclearFuelRecipes();
        NeutronActivatorRecipes.registerNuclearFuelRecipes();
        FormingPressRecipes.registerNuclearFuelRecipes();
        VacuumFurnaceRecipes.registerNuclearFuelRecipes();
        LatheRecipes.registerNuclearFuelRecipes();
        FuelFabricationHallRecipes.registerNuclearFuelRecipes();
        PreciseAssemblerRecipes.registerNuclearFuelRecipes();
        QuantumForceTransformerRecipes.registerNuclearFuelRecipes();
        IsotopeDecayRecipes.registerNuclearFuelRecipes();
        PurexCanyonRecipes.registerNuclearFuelRecipes();
        CentrifugeRecipes.registerNuclearFuelRecipes();
        SiteBatchingPlantRecipes.registerNuclearFuelRecipes();
        FluidSolidifierRecipes.registerNuclearFuelRecipes();
        FluidExtractionRecipes.registerNuclearFuelRecipes();
    }

    public static void registerMultiblocks() {
        if (!BeyondTheStarsContentLoader.isEnabled()) return;

        // #tr gt.blockmachines.multimachine.gtneverreset.extractionplatform.name
        // # Extraction Platform
        // # zh_CN 开采平台
        String extractionName = translateToLocal("gt.blockmachines.multimachine.gtneverreset.extractionplatform.name");
        register(
            GTNRItemList.BeyondExtractionPlatform,
            new MTEExtractionPlatform(
                GTNRMachineID.BeyondExtractionPlatform.id,
                "multimachine.gtneverreset.extractionplatform",
                extractionName));

        // #tr gt.blockmachines.multimachine.gtneverreset.enrichmenttrain.name
        // # Yellowcake Mill
        // # zh_CN 黄饼研磨厂
        String millName = translateToLocal("gt.blockmachines.multimachine.gtneverreset.enrichmenttrain.name");
        register(
            GTNRItemList.BeyondYellowcakeMill,
            new MTEEnrichmentTrain(
                GTNRMachineID.BeyondYellowcakeMill.id,
                "multimachine.gtneverreset.enrichmenttrain",
                millName));

        // #tr gt.blockmachines.multimachine.gtneverreset.cascadehall.name
        // # Cascade Hall
        // # zh_CN 离心级联厂
        String cascadeName = translateToLocal("gt.blockmachines.multimachine.gtneverreset.cascadehall.name");
        register(
            GTNRItemList.BeyondCascadeHall,
            new MTECascadeHall(
                GTNRMachineID.BeyondCascadeHall.id,
                "multimachine.gtneverreset.cascadehall",
                cascadeName));

        // #tr gt.blockmachines.multimachine.gtneverreset.fuelfabricationhall.name
        // # Fuel Fabrication Hall
        // # zh_CN 燃料制造厂
        String fabricationName = translateToLocal(
            "gt.blockmachines.multimachine.gtneverreset.fuelfabricationhall.name");
        register(
            GTNRItemList.BeyondFuelFabricationHall,
            new MTEFuelFabricationHall(
                GTNRMachineID.BeyondFuelFabricationHall.id,
                "multimachine.gtneverreset.fuelfabricationhall",
                fabricationName));

        // #tr gt.blockmachines.multimachine.gtneverreset.purexcanyon.name
        // # PUREX Canyon
        // # zh_CN PUREX 峡谷
        String purexName = translateToLocal("gt.blockmachines.multimachine.gtneverreset.purexcanyon.name");
        register(
            GTNRItemList.BeyondPurexCanyon,
            new MTEPurexCanyon(GTNRMachineID.BeyondPurexCanyon.id, "multimachine.gtneverreset.purexcanyon", purexName));

        // #tr gt.blockmachines.multimachine.gtneverreset.sitebatchingplant.name
        // # Site Batching Plant
        // # zh_CN 场地配料厂
        String batchingName = translateToLocal("gt.blockmachines.multimachine.gtneverreset.sitebatchingplant.name");
        register(
            GTNRItemList.BeyondSiteBatchingPlant,
            new MTESiteBatchingPlant(
                GTNRMachineID.BeyondSiteBatchingPlant.id,
                "multimachine.gtneverreset.sitebatchingplant",
                batchingName));
    }

    private static void register(GTNRItemList item, IMetaTileEntity machine) {
        item.set(machine);
        AnimatedTooltipHandler.addItemTooltip(item.get(1), AnimatedText.BEYOND_THE_STARS);
    }
}
