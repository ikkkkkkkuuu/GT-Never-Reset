package com.xyp.gtneverreset.common.machine.multiblock;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

public record LifeGeneratorLineage(List<LifeGeneratorFrame> frames) {

    public static final int MAX_FRAMES = 6;
    public static final LifeGeneratorLineage EMPTY = new LifeGeneratorLineage(List.of());

    public LifeGeneratorLineage {
        if (frames.size() > MAX_FRAMES) throw new IllegalArgumentException("too many lineage frames");
        frames = List.copyOf(frames);
    }

    public LifeGeneratorFrame lastFrame() {
        return frames.isEmpty() ? LifeGeneratorFrame.EMPTY : frames.get(frames.size() - 1);
    }

    LifeGeneratorLineage append(LifeGeneratorFrame frame) {
        if (frames.isEmpty() || lastFrame().generation() != frame.generation() - 1)
            return new LifeGeneratorLineage(List.of(frame));
        int first = Math.max(0, frames.size() + 1 - MAX_FRAMES);
        List<LifeGeneratorFrame> recent = new ArrayList<>(frames.subList(first, frames.size()));
        recent.add(frame);
        return new LifeGeneratorLineage(recent);
    }

    NBTTagList write() {
        NBTTagList tag = new NBTTagList();
        for (LifeGeneratorFrame frame : frames) {
            NBTTagCompound value = new NBTTagCompound();
            value.setInteger("generation", frame.generation());
            value.setByteArray("cells", frame.cells());
            value.setByteArray("parents", frame.parents());
            value.setByteArray("oldest", frame.oldest());
            if (frame.extendedAges().length != 0) value.setIntArray("extendedAges", frame.extendedAges());
            tag.appendTag(value);
        }
        return tag;
    }

    static LifeGeneratorLineage read(NBTTagList tag) {
        LifeGeneratorLineage history = EMPTY;
        for (int i = Math.max(0, tag.tagCount() - MAX_FRAMES); i < tag.tagCount(); i++) {
            NBTTagCompound value = tag.getCompoundTagAt(i);
            int generation = value.getInteger("generation");
            byte[] cells = value.getByteArray("cells");
            byte[] parents = value.getByteArray("parents");
            byte[] oldest = value.getByteArray("oldest");
            if (generation < 0 || cells.length != LifeGeneratorFrame.AREA
                || parents.length != LifeGeneratorFrame.AREA
                || oldest.length != LifeGeneratorFrame.AREA) continue;
            history = history
                .append(new LifeGeneratorFrame(generation, cells, parents, oldest, value.getIntArray("extendedAges")));
        }
        return history;
    }
}
