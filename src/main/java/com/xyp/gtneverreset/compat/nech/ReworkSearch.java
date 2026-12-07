package com.xyp.gtneverreset.compat.nech;

import java.lang.reflect.Method;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtnrlib.mod.ModList;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class ReworkSearch {

    private Object api;
    private Method contains;

    public ReworkSearch() {
        // NEI Guess bundles Rework as the same Forge mod.
        if (!ModList.NeverEnoughCharactersRework.isModLoaded()) return;
        try {
            Class<?> type = Class.forName("com.asdflj.nech.API");
            api = type.getField("INSTANCE")
                .get(null);
            contains = type.getMethod("contains", String.class, String.class);
        } catch (ReflectiveOperationException | LinkageError failure) {
            GTNeverReset.LOG.warn("Cannot initialize optional Rework search", failure);
        }
    }

    public boolean contains(String text, String query) {
        if (contains == null) return false;
        try {
            return (boolean) contains.invoke(api, text, query);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            contains = null;
            GTNeverReset.LOG.warn("Rework search failed; using literal matching", failure);
            return false;
        }
    }
}
