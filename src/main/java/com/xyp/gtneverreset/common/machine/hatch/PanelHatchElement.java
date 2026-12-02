package com.xyp.gtneverreset.common.machine.hatch;

import java.util.Collections;
import java.util.List;
import java.util.function.ToLongFunction;

import net.minecraft.util.StatCollector;

import com.xyp.gtneverreset.common.machine.multiblock.NuclearPlantController;

import gregtech.api.interfaces.IHatchElement;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.util.IGTHatchAdder;

/** The dedicated sockets for the plant's reactor and turbine control panels. */
public enum PanelHatchElement implements IHatchElement<NuclearPlantController> {

    SiloPanel(NuclearPlantController::addSiloPanelToMachineList, MTESiloControlBlock.class,
        NuclearPlantController::getSiloPanelCount,
        // #tr gtneverreset.beyond_the_stars.hatch.silopanel
        // # Silo Control Block
        // # zh_CN 反应堆控制块
        "gtneverreset.beyond_the_stars.hatch.silopanel"),
    TurbinePanel(NuclearPlantController::addTurbinePanelToMachineList, MTETurbineControlBlock.class,
        NuclearPlantController::getTurbinePanelCount,
        // #tr gtneverreset.beyond_the_stars.hatch.turbinepanel
        // # Turbine Control Block
        // # zh_CN 汽轮机控制块
        "gtneverreset.beyond_the_stars.hatch.turbinepanel");

    private final IGTHatchAdder<NuclearPlantController> adder;
    private final List<Class<? extends IMetaTileEntity>> mteClasses;
    private final ToLongFunction<NuclearPlantController> counter;
    private final String descriptionLangKey;

    PanelHatchElement(IGTHatchAdder<NuclearPlantController> adder, Class<? extends IMetaTileEntity> mteClass,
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
