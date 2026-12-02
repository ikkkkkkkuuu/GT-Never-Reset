package com.xyp.gtneverreset.common.machine.hatch;

import java.util.Collections;
import java.util.List;
import java.util.function.ToLongFunction;

import net.minecraft.util.StatCollector;

import com.xyp.gtneverreset.common.machine.multiblock.NuclearPlantController;

import gregtech.api.interfaces.IHatchElement;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.util.IGTHatchAdder;

/** Dedicated sockets for the Spiral chamber's injectors and cycle sensor. */
public enum SpiralHatchElement implements IHatchElement<NuclearPlantController> {

    Injector(NuclearPlantController::addInjectorToMachineList, MTEHatchPrecisionInjector.class,
        NuclearPlantController::getSpiralInjectorCount,
        // #tr gtneverreset.beyond_the_stars.hatch.injector
        // # Precision Injector
        // # zh_CN 精密喷注器
        "gtneverreset.beyond_the_stars.hatch.injector"),
    Sensor(NuclearPlantController::addSensorToMachineList, MTEHatchSpineSensor.class,
        NuclearPlantController::getSpineSensorCount,
        // #tr gtneverreset.beyond_the_stars.hatch.sensor
        // # Spiral Cycle Sensor
        // # zh_CN 螺旋循环传感器
        "gtneverreset.beyond_the_stars.hatch.sensor");

    private final IGTHatchAdder<NuclearPlantController> adder;
    private final List<Class<? extends IMetaTileEntity>> mteClasses;
    private final ToLongFunction<NuclearPlantController> counter;
    private final String descriptionLangKey;

    SpiralHatchElement(IGTHatchAdder<NuclearPlantController> adder, Class<? extends IMetaTileEntity> mteClass,
        ToLongFunction<NuclearPlantController> counter, String descriptionLangKey) {
        this.adder = adder;
        this.mteClasses = Collections.singletonList(mteClass);
        this.counter = counter;
        this.descriptionLangKey = descriptionLangKey;
    }

    @Override
    public List<? extends Class<? extends IMetaTileEntity>> mteClasses() {
        return mteClasses;
    }

    @Override
    public IGTHatchAdder<? super NuclearPlantController> adder() {
        return adder;
    }

    @Override
    public long count(NuclearPlantController controller) {
        return counter.applyAsLong(controller);
    }

    @Override
    public String getDescriptionLangKey() {
        return descriptionLangKey;
    }

    @Override
    public String getDisplayName() {
        return StatCollector.translateToLocal(getDescriptionLangKey());
    }
}
