package com.xyp.gtnrlib.compat.gtneverreset;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import com.cleanroommc.modularui.screen.ModularScreen;
import com.xyp.gtnrlib.GTNRLib;
import com.xyp.gtnrlib.client.render.animation.ProjectorMiniature;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Reads the optional host's existing, client-budgeted structure cache without linking the library back to its host. */
@SideOnly(Side.CLIENT)
public final class ProjectorSelection {

    private static final int SAMPLE_LIMIT = 65_536;
    private static final Map<Key, ProjectorMiniature> READY = new LinkedHashMap<>(8, .75f, true) {

        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, ProjectorMiniature> eldest) {
            return size() > 4;
        }
    };
    private static Bindings api;
    private NBTTagCompound previousTag;
    private Object previousPlan;
    private Key selected;
    private ProjectorMiniature ready;

    public static void register() {
        try {
            api = new Bindings();
        } catch (ReflectiveOperationException | LinkageError failure) {
            GTNRLib.LOG.warn("wrist preview unavailable with this projector version", failure);
        }
    }

    public static void clear() {
        READY.clear();
    }

    public ProjectorMiniature update(ItemStack stack, boolean local, boolean open) {
        if (api == null) return null;
        try {
            Object plan = plan(stack, open);
            if (plan == null || api.machine.getInt(plan) <= 0) {
                selected = null;
                ready = null;
                return null;
            }
            Object settings = api.settings.invoke(plan);
            Object facing = api.facing.get(plan);
            if (selected == null || selected.facing != facing || !selected.settings.equals(settings)) {
                selected = new Key(settings, facing);
                ready = null;
            }
            if (ready == null) ready = READY.get(selected);
            // Nearby players can share a ready model but must never fill the local simulation queue.
            if (ready != null || !local) return ready;
            Object shape = api.get.invoke(null, settings);
            if (shape == null || api.size.getInt(shape) == 0) return null;
            int[] axes = new int[3];
            // StructureLib transforms each axis by a signed permutation. Resolve it once for the whole shape.
            api.offset.invoke(facing, new int[] { 1, 2, 3 }, axes);
            int[] bounds = (int[]) api.bounds.invoke(shape, facing);
            ready = outline(shape, api.machine.getInt(plan), bounds, axes);
            READY.put(selected, ready);
            return ready;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            api = null;
            selected = null;
            ready = null;
            GTNRLib.LOG.warn("disabled incompatible wrist preview", failure);
            return null;
        }
    }

    private Object plan(ItemStack stack, boolean open) throws ReflectiveOperationException {
        if (open) {
            var screen = ModularScreen.getCurrent();
            var panel = screen == null ? null : screen.getMainPanel();
            if (api.working.getDeclaringClass()
                .isInstance(panel)) return api.working.get(panel);
        }
        var root = stack.getTagCompound();
        var tag = root == null ? null : root.getTag("Plan");
        if (!(tag instanceof NBTTagCompound data)) return null;
        if (data != previousTag) {
            previousPlan = api.read.invoke(null, stack);
            previousTag = data;
        }
        return previousPlan;
    }

    private static ProjectorMiniature outline(Object shape, int machine, int[] bounds, int[] axes)
        throws IllegalAccessException {
        int[] a = (int[]) api.a.get(shape), b = (int[]) api.b.get(shape), c = (int[]) api.c.get(shape);
        Block[] blocks = (Block[]) api.blocks.get(shape);
        int size = api.size.getInt(shape);
        var model = new ProjectorMiniature(machine, size, bounds, axes);
        // Limit work even on million-cell shapes. Vary the sample within each interval to avoid skipping whole layers.
        int samples = Math.min(size, SAMPLE_LIMIT);
        int begin = 0;
        for (int i = 0; i < samples; i++) {
            int end = size == samples ? i + 1 : (int) ((i + 1L) * size / samples);
            int cell = begin + ((i * 0x9e3779b9) >>> 16) % (end - begin);
            if (blocks[cell] != null && blocks[cell] != Blocks.air) model.put(a[cell], b[cell], c[cell]);
            begin = end;
        }
        return model;
    }

    private record Key(Object settings, Object facing) {}

    private static final class Bindings {

        private final Field working, machine, facing, size, a, b, c, blocks;
        private final Method read, settings, get, bounds, offset;

        private Bindings() throws ReflectiveOperationException {
            String client = "com.xyp.gtneverreset.client.projector.";
            working = Class.forName(client + "ProjectorGui", false, ProjectorSelection.class.getClassLoader())
                .getField("working");
            Class<?> plan = working.getType();
            machine = plan.getField("machine");
            facing = plan.getField("facing");
            read = plan.getMethod("read", ItemStack.class);
            settings = plan.getMethod("settings");
            get = Class.forName(client + "ProjectorStructures")
                .getMethod("get", settings.getReturnType());
            Class<?> shape = get.getReturnType();
            size = shape.getField("size");
            a = shape.getField("a");
            b = shape.getField("b");
            c = shape.getField("c");
            blocks = shape.getField("blocks");
            bounds = shape.getMethod("worldBounds", facing.getType());
            offset = facing.getType()
                .getMethod("getWorldOffset", int[].class, int[].class);
        }
    }
}
