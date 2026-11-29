package com.xyp.gtneverreset.common.me.routing.machine;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import gregtech.api.logic.ProcessingLogic;
import gregtech.api.util.GTRecipe;

/**
 * GT validation can consume inputs or change the world. Only the overrides checked against the project's GT build
 * may run against existing logic. Other machines still receive recipe-map, setup and public power checks.
 */
final class ReadOnlyRecipeCheck {

    private static final Set<String> READ_ONLY = Set.of(
        "goodgenerator.blocks.tileEntity.MTEComponentAssemblyLine$1",
        "goodgenerator.blocks.tileEntity.MTEPreciseAssembler$1",
        "gregtech.common.tileentities.machines.multi.MTEElectricBlastFurnace$1",
        "gregtech.common.tileentities.machines.multi.MTEIndustrialCentrifuge$1",
        "gregtech.common.tileentities.machines.multi.MTEIndustrialLaserEngraver$1",
        "gregtech.common.tileentities.machines.multi.MTENaquadahFuelRefinery$1",
        "gregtech.common.tileentities.machines.multi.compressor.MTEIndustrialCompressor$1",
        "gregtech.common.tileentities.machines.multi.compressor.MTENeutroniumCompressor$1");

    /** Per logic class: may its validateRecipe be called. */
    private static final Map<Class<?>, Boolean> CACHE = new ConcurrentHashMap<>();

    private ReadOnlyRecipeCheck() {}

    /**
     * True if every validateRecipe the call can reach, from the logic's own class up to {@link ProcessingLogic}, is a
     * checked one. False also when nothing overrides it: GT's own just says yes, so asking tells nothing.
     */
    static boolean mayAsk(ProcessingLogic logic) {
        return CACHE.computeIfAbsent(logic.getClass(), ReadOnlyRecipeCheck::decide);
    }

    private static boolean decide(Class<?> type) {
        boolean overridden = false;
        for (Class<?> c = type; c != null && c != ProcessingLogic.class; c = c.getSuperclass()) {
            if (!declaresValidate(c)) continue;
            if (!READ_ONLY.contains(c.getName())) return false;
            overridden = true;
        }
        return overridden;
    }

    private static boolean declaresValidate(Class<?> c) {
        try {
            c.getDeclaredMethod("validateRecipe", GTRecipe.class);
            return true;
        } catch (NoSuchMethodException e) {
            return false;
        } catch (Throwable t) {
            // Can't tell what it declares: treat it as an unknown override.
            return true;
        }
    }
}
