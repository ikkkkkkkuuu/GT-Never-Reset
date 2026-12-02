package com.xyp.gtneverreset.common.machine.hatch;

import java.util.Collections;
import java.util.List;
import java.util.function.ToLongFunction;

import net.minecraft.util.StatCollector;

import com.xyp.gtneverreset.common.machine.multiblock.NuclearPlantController;

import gregtech.api.interfaces.IHatchElement;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gregtech.api.util.IGTHatchAdder;

/** Separate fluid sockets keep the reactor's feedwater, chamber coolant and propellant draws independent. */
public enum FluidHatchElement implements IHatchElement<NuclearPlantController> {

    Feedwater(NuclearPlantController::addFeedwaterHatchToMachineList, MTEHatchInput.class,
        NuclearPlantController::getFeedwaterHatchCount,
        // #tr gtneverreset.beyond_the_stars.hatch.feedwater
        // # Feedwater Input Hatch
        // # zh_CN 给水输入仓
        "gtneverreset.beyond_the_stars.hatch.feedwater"),
    Coolant(NuclearPlantController::addChamberCoolantHatchToMachineList, MTEHatchInput.class,
        NuclearPlantController::getChamberCoolantHatchCount,
        // #tr gtneverreset.beyond_the_stars.hatch.coolant
        // # Coolant Input Hatch
        // # zh_CN 冷却剂输入仓
        "gtneverreset.beyond_the_stars.hatch.coolant"),
    Propellant(NuclearPlantController::addPropellantHatchToMachineList, MTEHatchInput.class,
        NuclearPlantController::getPropellantHatchCount,
        // #tr gtneverreset.beyond_the_stars.hatch.propellant
        // # Propellant Input Hatch
        // # zh_CN 推进剂输入仓
        "gtneverreset.beyond_the_stars.hatch.propellant");

    private final IGTHatchAdder<NuclearPlantController> adder;
    private final List<Class<? extends IMetaTileEntity>> mteClasses;
    private final ToLongFunction<NuclearPlantController> counter;
    private final String descriptionLangKey;

    FluidHatchElement(IGTHatchAdder<NuclearPlantController> adder, Class<? extends IMetaTileEntity> mteClass,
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
