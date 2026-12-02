package com.xyp.gtneverreset.common.machine.multiblock;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import net.minecraft.util.StatCollector;

import com.xyp.gtneverreset.common.machine.hatch.BeyondDirectiveHatch;
import com.xyp.gtneverreset.common.machine.hatch.BeyondStellarFieldSensorHatch;
import com.xyp.gtneverreset.common.machine.hatch.MTEHatchBurstControl;

import gregtech.api.interfaces.IHatchElement;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gregtech.api.util.IGTHatchAdder;

/**
 * P4: the Quasar Engine's PRIVATE sockets (quasar-p4.md §1.5, §7; singularity-ladder-build.md P4 "Chars → elements").
 * <p>
 * <b>Trap 3 (plant-wide hatch lists).</b> None of these registers into a GT list during the walk: the quasar runs no
 * recipes, and each socket kind has its own list on the controller, so the gas feed can never be mistaken for a trim
 * and an ME stocking hatch can never sit in a trim socket.
 */
public enum QuasarHatchElement implements IHatchElement<MTEQuasarEngine> {

    /** {@code h} x24, the Rim Gas Injectors: any input hatch, ME stocking included (buffered feed). At least 1. */
    // #tr gtneverreset.beyond_the_stars.hatch.quasar.gas
    // # Gas Feed Hatch (any input hatch)
    // # zh_CN 进气仓（任意流体输入仓）
    Gas("gtneverreset.beyond_the_stars.hatch.quasar.gas", MTEQuasarEngine::addGasHatch, MTEHatchInput.class) {

        @Override
        public long count(MTEQuasarEngine t) {
            return t.gasHatchCount();
        }
    },
    /** {@code t} x4, the wall-tank trim outputs: a PLAIN input hatch only (no ME stocking: D-49's trim rule). */
    // #tr gtneverreset.beyond_the_stars.hatch.quasar.trim
    // # Trim Hatch (a plain input hatch)
    // # zh_CN 调节仓（普通流体输入仓）
    Trim("gtneverreset.beyond_the_stars.hatch.quasar.trim", MTEQuasarEngine::addTrimHatch, MTEHatchInput.class) {

        @Override
        public long count(MTEQuasarEngine t) {
            return t.trimHatchCount();
        }
    },
    /** {@code c} x4, the cap rims: Burst Control Hatch (purge on a rising edge, or b mode). */
    // #tr gtneverreset.beyond_the_stars.hatch.quasar.burstcontrol
    // # Burst Control Hatch
    // # zh_CN 伽马暴控制仓
    BurstControl("gtneverreset.beyond_the_stars.hatch.quasar.burstcontrol", MTEQuasarEngine::addBurstControlHatch,
        MTEHatchBurstControl.class) {

        @Override
        public long count(MTEQuasarEngine t) {
            return t.burstControlCount();
        }
    },
    /** {@code n} x2, the control box: Stellar Field Sensor Hatch on the quasar's channels. */
    // #tr gtneverreset.beyond_the_stars.hatch.quasar.sensor
    // # Stellar Field Sensor Hatch
    // # zh_CN 恒星场传感仓
    Sensor("gtneverreset.beyond_the_stars.hatch.quasar.sensor", MTEQuasarEngine::addSensorHatch,
        BeyondStellarFieldSensorHatch.class) {

        @Override
        public long count(MTEQuasarEngine t) {
            return t.sensorHatchCount();
        }
    },
    /** {@code d} x2, the control box: Directive Hatch, the Disc set. */
    // #tr gtneverreset.beyond_the_stars.hatch.quasar.directive
    // # Directive Hatch
    // # zh_CN 指令仓
    Directive("gtneverreset.beyond_the_stars.hatch.quasar.directive", MTEQuasarEngine::addDirectiveHatch,
        BeyondDirectiveHatch.class) {

        @Override
        public long count(MTEQuasarEngine t) {
            return t.directiveHatchCount();
        }
    };

    private final String descriptionKey;
    private final List<Class<? extends IMetaTileEntity>> mteClasses;
    private final IGTHatchAdder<MTEQuasarEngine> adder;

    @SafeVarargs
    QuasarHatchElement(String descriptionKey, IGTHatchAdder<MTEQuasarEngine> adder,
        Class<? extends IMetaTileEntity>... mteClasses) {
        this.descriptionKey = descriptionKey;
        this.mteClasses = Collections.unmodifiableList(Arrays.asList(mteClasses));
        this.adder = adder;
    }

    /**
     * B-249: the name GT's structure errors and the NEI hatch list print. GT's default key {@code hatch_type_<name>}
     * has no translation, so a generic error read "hatch_type_trim".
     */
    @Override
    public String getDescriptionLangKey() {
        return descriptionKey;
    }

    @Override
    public String getDisplayName() {
        return StatCollector.translateToLocal(getDescriptionLangKey());
    }

    @Override
    public List<? extends Class<? extends IMetaTileEntity>> mteClasses() {
        return mteClasses;
    }

    @Override
    public IGTHatchAdder<? super MTEQuasarEngine> adder() {
        return adder;
    }
}
