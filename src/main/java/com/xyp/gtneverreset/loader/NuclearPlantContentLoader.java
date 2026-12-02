package com.xyp.gtneverreset.loader;

import net.minecraft.util.StatCollector;

import com.gtnewhorizon.gtnhlib.util.AnimatedTooltipHandler;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.nuclear.BTSBlocks;
import com.xyp.gtneverreset.common.machine.hatch.MTEHatchPrecisionInjector;
import com.xyp.gtneverreset.common.machine.hatch.MTEHatchSpineSensor;
import com.xyp.gtneverreset.common.machine.hatch.MTESiloControlBlock;
import com.xyp.gtneverreset.common.machine.hatch.MTETurbineControlBlock;
import com.xyp.gtneverreset.common.machine.multiblock.NuclearPlantController;
import com.xyp.gtneverreset.common.recipe.gtneverreset.NuclearPlantDisplayRecipes;
import com.xyp.gtneverreset.config.ConfigRegistry;
import com.xyp.gtneverreset.config.NuclearPlantConfig;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;
import com.xyp.gtneverreset.utils.text.AnimatedText;

import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;

public final class NuclearPlantContentLoader implements IContentLoader {

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        if (!BeyondTheStarsContentLoader.isEnabled()) return;
        ConfigRegistry.register(NuclearPlantConfig.class);
        BTSBlocks.register();
    }

    @Override
    public void postInit() {
        if (BeyondTheStarsContentLoader.isEnabled()) NuclearPlantDisplayRecipes.register();
    }

    public static void registerMultiblocks() {
        if (!BeyondTheStarsContentLoader.isEnabled()) return;

        // #tr gt.blockmachines.multimachine.gtneverreset.beyond_nuclear_plant.name
        // # Nuclear Plant Foundation
        // # zh_CN 核电站基座
        String name = StatCollector
            .translateToLocal("gt.blockmachines.multimachine.gtneverreset.beyond_nuclear_plant.name");
        register(
            GTNRItemList.BeyondNuclearPlant,
            new NuclearPlantController(
                GTNRMachineID.BeyondNuclearPlant.id,
                "multimachine.gtneverreset.beyond_nuclear_plant",
                name));
    }

    public static void registerHatches() {
        if (!BeyondTheStarsContentLoader.isEnabled()) return;

        // #tr gt.blockmachines.hatch.gtneverreset.beyond_precision_injector.name
        // # Precision Injector
        // # zh_CN 精密喷注器
        String injector = StatCollector
            .translateToLocal("gt.blockmachines.hatch.gtneverreset.beyond_precision_injector.name");
        register(
            GTNRItemList.BeyondPrecisionInjector,
            new MTEHatchPrecisionInjector(
                GTNRMachineID.BeyondPrecisionInjector.id,
                "hatch.gtneverreset.beyond_precision_injector",
                injector));

        // #tr gt.blockmachines.hatch.gtneverreset.beyond_spiral_cycle_sensor.name
        // # Spiral Cycle Sensor
        // # zh_CN 螺旋循环传感器
        String sensor = StatCollector
            .translateToLocal("gt.blockmachines.hatch.gtneverreset.beyond_spiral_cycle_sensor.name");
        register(
            GTNRItemList.BeyondSpineSensor,
            new MTEHatchSpineSensor(
                GTNRMachineID.BeyondSpineSensor.id,
                "hatch.gtneverreset.beyond_spiral_cycle_sensor",
                sensor));

        // #tr gt.blockmachines.hatch.gtneverreset.beyond_silo_control.name
        // # Silo Control Block
        // # zh_CN 反应堆控制块
        String silo = StatCollector.translateToLocal("gt.blockmachines.hatch.gtneverreset.beyond_silo_control.name");
        register(
            GTNRItemList.BeyondSiloControl,
            new MTESiloControlBlock(
                GTNRMachineID.BeyondSiloControl.id,
                "hatch.gtneverreset.beyond_silo_control",
                silo));

        // #tr gt.blockmachines.hatch.gtneverreset.beyond_turbine_control.name
        // # Turbine Control Block
        // # zh_CN 汽轮机控制块
        String turbine = StatCollector
            .translateToLocal("gt.blockmachines.hatch.gtneverreset.beyond_turbine_control.name");
        register(
            GTNRItemList.BeyondTurbineControl,
            new MTETurbineControlBlock(
                GTNRMachineID.BeyondTurbineControl.id,
                "hatch.gtneverreset.beyond_turbine_control",
                turbine));
    }

    private static void register(GTNRItemList item, IMetaTileEntity machine) {
        item.set(machine);
        AnimatedTooltipHandler.addItemTooltip(item.get(1), AnimatedText.BEYOND_THE_STARS);
    }
}
