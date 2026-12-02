package com.xyp.gtneverreset.common.machine.hatch;

import java.util.Collections;
import java.util.List;
import java.util.function.ToLongFunction;

import net.minecraft.util.StatCollector;

import com.xyp.gtneverreset.common.machine.multiblock.NuclearPlantController;

import gregtech.api.interfaces.IHatchElement;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gregtech.api.metatileentity.implementations.MTEHatchInputBus;
import gregtech.api.metatileentity.implementations.MTEHatchOutputBus;
import gregtech.api.util.IGTHatchAdder;

/** Module-only sockets keep the Derrick and Annex inventories separate from the reactor's hatches. */
public enum ModuleHatchElement implements IHatchElement<NuclearPlantController> {

    DerrickBus(NuclearPlantController::addDerrickBusToMachineList, MTEHatchOutputBus.class,
        NuclearPlantController::getDerrickBusCount,
        // #tr gtneverreset.beyond_the_stars.hatch.derrickbus
        // # Extraction Derrick Output Bus
        // # zh_CN 开采井架输出总线
        "gtneverreset.beyond_the_stars.hatch.derrickbus"),
    AnnexFeed(NuclearPlantController::addAnnexFeedBusToMachineList, MTEHatchInputBus.class,
        NuclearPlantController::getAnnexFeedBusCount,
        // #tr gtneverreset.beyond_the_stars.hatch.annexfeed
        // # Enrichment Annex Uraninite Input Bus
        // # zh_CN 浓缩车间沥青铀矿输入总线
        "gtneverreset.beyond_the_stars.hatch.annexfeed"),
    AnnexAcid(NuclearPlantController::addAnnexAcidHatchToMachineList, MTEHatchInput.class,
        NuclearPlantController::getAnnexAcidHatchCount,
        // #tr gtneverreset.beyond_the_stars.hatch.annexacid
        // # Enrichment Annex Acid Input Hatch
        // # zh_CN 浓缩车间酸液输入仓
        "gtneverreset.beyond_the_stars.hatch.annexacid"),
    AnnexProduct(NuclearPlantController::addAnnexProductBusToMachineList, MTEHatchOutputBus.class,
        NuclearPlantController::getAnnexProductBusCount,
        // #tr gtneverreset.beyond_the_stars.hatch.annexproduct
        // # Enrichment Annex Output Bus
        // # zh_CN 浓缩车间输出总线
        "gtneverreset.beyond_the_stars.hatch.annexproduct");

    private final IGTHatchAdder<NuclearPlantController> adder;
    private final List<Class<? extends IMetaTileEntity>> mteClasses;
    private final ToLongFunction<NuclearPlantController> counter;
    private final String descriptionLangKey;

    ModuleHatchElement(IGTHatchAdder<NuclearPlantController> adder, Class<? extends IMetaTileEntity> mteClass,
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
