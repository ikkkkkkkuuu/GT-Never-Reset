package com.xyp.gtneverreset.common.machine.multiblock;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import net.minecraft.util.StatCollector;

import com.xyp.gtneverreset.common.machine.hatch.MTEHatchBurstControl;

import gregtech.api.interfaces.IHatchElement;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gregtech.api.util.IGTHatchAdder;

/**
 * P4: the conduit elements' PRIVATE sockets (quasar-p4.md §7; singularity-ladder-build.md P4 "Conduit" chars). Trap 3:
 * nothing here joins a GT plant-wide list (the elements run no recipes), so a fuel hatch is only ever read for throat
 * upkeep and a Burst Control Hatch only for the Junction's split.
 */
public enum ConduitHatchElement implements IHatchElement<MTEConduitElement<?>> {

    /** {@code u}: the throat fuel (Molten SpaceTime or Ergomatter): any input hatch, ME stocking included. */
    // #tr gtneverreset.beyond_the_stars.hatch.conduit.fuel
    // # Throat Fuel Hatch (any input hatch)
    // # zh_CN 导管喉口燃料仓（任意流体输入仓）
    Fuel("gtneverreset.beyond_the_stars.hatch.conduit.fuel", MTEConduitElement::addFuelHatch, MTEHatchInput.class) {

        @Override
        public long count(MTEConduitElement<?> t) {
            return t.fuelHatchCount();
        }
    },
    /** {@code c} (Junction only, 2 cells): the split's analog level s; the second is spare. */
    // #tr gtneverreset.beyond_the_stars.hatch.conduit.burstcontrol
    // # Burst Control Hatch
    // # zh_CN 伽马暴控制仓
    BurstControl("gtneverreset.beyond_the_stars.hatch.conduit.burstcontrol", MTEConduitElement::addBurstControlHatch,
        MTEHatchBurstControl.class) {

        @Override
        public long count(MTEConduitElement<?> t) {
            return t.burstControlCount();
        }
    };

    private final String descriptionKey;
    private final List<Class<? extends IMetaTileEntity>> mteClasses;
    private final IGTHatchAdder<MTEConduitElement<?>> adder;

    @SafeVarargs
    ConduitHatchElement(String descriptionKey, IGTHatchAdder<MTEConduitElement<?>> adder,
        Class<? extends IMetaTileEntity>... mteClasses) {
        this.descriptionKey = descriptionKey;
        this.mteClasses = Collections.unmodifiableList(Arrays.asList(mteClasses));
        this.adder = adder;
    }

    /**
     * B-249: the name GT's structure errors and the NEI hatch list print. GT's default key {@code hatch_type_<name>}
     * has no translation, so a generic error read "hatch_type_fuel".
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
    public IGTHatchAdder<? super MTEConduitElement<?>> adder() {
        return adder;
    }
}
