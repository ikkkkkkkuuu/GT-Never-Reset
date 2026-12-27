package com.xyp.gtneverreset.common.projector;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;

import com.github.bsideup.jabel.Desugar;
import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.xyp.gtneverreset.common.projector.ProjectorStructure.Choice;
import com.xyp.gtnrlib.animation.StructureDeploymentStyle;

public class ProjectorPlan {

    public static final String TAG = "Plan";
    public static final int MAX_MASTER = 64, MAX_CHANNELS = 32, MAX_CHANNEL_NAME = 64, MAX_CHANNEL_VALUE = 1024,
        MAX_OVERRIDES = 1024, MAX_HATCH_TIER = 14, DEFAULT_HATCH_TIER = 1, MAX_OFFSET = 64, MAX_CHOICES = 256,
        MAX_CHOICE_KEY = 256;
    public static final int REACH = 128;
    public static final int CASING = 0;
    public static final String AIR = "air";

    public enum State {
        IDLE,
        FOLLOW,
        LOCKED,
        ANCHORED
    }

    public enum Grid {

        FREE,
        FACE,
        MIDDLE,
        CROSSING;

        public int apply(int origin, int low, int high) {
            if (this == FREE) return origin;
            if (this == FACE) {
                int first = shiftToGrid(origin + low);
                int last = shiftToGrid(origin + high + 1);
                return origin + (Math.abs(first) <= Math.abs(last) ? first : last);
            }
            int center = origin + Math.floorDiv(low + high + 1, 2);
            return origin + shiftToGrid(center - (this == MIDDLE ? 8 : 0));
        }

        private static int shiftToGrid(int value) {
            return 8 - Math.floorMod(value + 8, 16);
        }

        public Grid next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    public enum Display {
        BOX,
        DIFFERENCE,
        BLOCKS
    }

    @Desugar
    public record Settings(int machine, int master, Map<String, Integer> channels, Map<Long, Integer> overrides,
        Map<String, String> choices, Map<Long, String> cellChoices) {}

    public boolean batchProjection;
    public final ProjectorBatch batch = new ProjectorBatch();
    public int machine;
    public int master = 1;
    public final TreeMap<String, Integer> channels = new TreeMap<>();
    public int hatchTier = DEFAULT_HATCH_TIER;
    public final TreeMap<Long, Integer> overrides = new TreeMap<>();
    public final TreeMap<Long, Integer> batchOverrides = new TreeMap<>();
    public final TreeMap<String, String> choices = new TreeMap<>();
    public final TreeMap<Long, String> cellChoices = new TreeMap<>();
    public ExtendedFacing facing = ExtendedFacing.DEFAULT;
    public State state = State.IDLE;
    public int dimension, x, y, z;
    public boolean groundSnap = true, centerPivot;
    public int verticalOffset, eastOffset, southOffset;
    public final Grid[] grid = { Grid.FREE, Grid.FREE, Grid.FREE };
    public Display display = Display.DIFFERENCE;
    public StructureDeploymentStyle buildStyle = StructureDeploymentStyle.SUMMON;
    private Settings settings;
    private Settings batchSettings, batchBaseSettings;
    private boolean batchSettingsCopyHatches;
    private Map<Long, Integer> batchSettingsOverrides = Collections.emptyMap();

    public boolean hasMachine() {
        return machine > 0;
    }

    public boolean isPlaced() {
        return state == State.LOCKED || state == State.ANCHORED;
    }

    public boolean isBatch() {
        return batchProjection && batch.machines() > 1;
    }

    public Settings settings() {
        Settings last = settings;
        if (last != null && last.machine() == machine
            && last.master() == master
            && last.channels()
                .equals(channels)
            && last.overrides()
                .equals(overrides)
            && last.choices()
                .equals(choices)
            && last.cellChoices()
                .equals(cellChoices))
            return last;
        return settings = new Settings(
            machine,
            master,
            Collections.unmodifiableMap(new TreeMap<>(channels)),
            Collections.unmodifiableMap(new TreeMap<>(overrides)),
            Collections.unmodifiableMap(new TreeMap<>(choices)),
            Collections.unmodifiableMap(new TreeMap<>(cellChoices)));
    }

    public Settings batchSettings() {
        Settings base = settings();
        boolean copyHatches = batch.copyHatches;
        if (batch.machines() == 1 || (copyHatches ? batchOverrides.isEmpty()
            : base.overrides()
                .isEmpty()))
            return base;
        if (batchBaseSettings == base && batchSettingsCopyHatches == copyHatches
            && (!copyHatches || batchSettingsOverrides.equals(batchOverrides))) return batchSettings;
        Map<Long, Integer> templateOverrides = Collections.emptyMap();
        if (copyHatches) {
            batchSettingsOverrides = new TreeMap<>(batchOverrides);
            Map<Long, Integer> merged = new TreeMap<>(base.overrides());
            // The layout keeps the origin at local coordinates, and simulation only applies valid hatch slots.
            merged.putAll(batchSettingsOverrides);
            templateOverrides = Collections.unmodifiableMap(merged);
        } else {
            batchSettingsOverrides = Collections.emptyMap();
        }
        batchBaseSettings = base;
        batchSettingsCopyHatches = copyHatches;
        return batchSettings = new Settings(
            base.machine(),
            base.master(),
            base.channels(),
            templateOverrides,
            base.choices(),
            base.cellChoices());
    }

    public void selectMachine(int id) {
        if (machine == id) return;
        machine = id;
        master = 1;
        channels.clear();
        overrides.clear();
        batchOverrides.clear();
        choices.clear();
        cellChoices.clear();
    }

    public static String blockKey(ItemStack stack) {
        if (stack == null) return AIR;
        Object name = Item.itemRegistry.getNameForObject(stack.getItem());
        return name + "@" + stack.getItemDamage();
    }

    public String chosenBlock(Choice choice) {
        return choices.getOrDefault(choice.key(), blockKey(choice.base()));
    }

    public void chooseBlock(Choice choice, String blockKey) {
        if (blockKey.equals(blockKey(choice.base()))) choices.remove(choice.key());
        else choices.put(choice.key(), blockKey);
    }

    public void setChannel(String channel, int value) {
        if (value == 0) channels.remove(channel);
        else channels.put(channel, value);
    }

    public void clear() {
        selectMachine(0);
        state = State.IDLE;
    }

    public ProjectorPlan copy() {
        ProjectorPlan copy = new ProjectorPlan();
        copy.readFromNBT(writeToNBT());
        return copy;
    }

    public static long pack(int a, int b, int c) {
        return ((long) (a & 0x1FFFFF) << 42) | ((long) (b & 0x1FFFFF) << 21) | (c & 0x1FFFFF);
    }

    public static int unpackA(long packed) {
        return (int) (packed << 1 >> 43);
    }

    public static int unpackB(long packed) {
        return (int) (packed << 22 >> 43);
    }

    public static int unpackC(long packed) {
        return (int) (packed << 43 >> 43);
    }

    public static ProjectorPlan read(ItemStack stack) {
        ProjectorPlan plan = new ProjectorPlan();
        NBTTagCompound tag = stack == null ? null : stack.getTagCompound();
        if (tag != null && tag.hasKey(TAG, Constants.NBT.TAG_COMPOUND)) plan.readFromNBT(tag.getCompoundTag(TAG));
        return plan;
    }

    public void write(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            tag = new NBTTagCompound();
            stack.setTagCompound(tag);
        }
        tag.setTag(TAG, writeToNBT());
    }

    public NBTTagCompound writeToNBT() {
        NBTTagCompound tag = new NBTTagCompound();
        batch.write(tag);
        tag.setBoolean("BatchProjection", batchProjection);
        tag.setInteger("Machine", machine);
        tag.setInteger("Master", master);
        NBTTagCompound channelTag = new NBTTagCompound();
        for (Map.Entry<String, Integer> entry : channels.entrySet())
            channelTag.setInteger(entry.getKey(), entry.getValue());
        tag.setTag("Channels", channelTag);
        tag.setInteger("HatchTier", hatchTier);
        tag.setTag("Overrides", writeOverrides(overrides));
        if (!batchOverrides.isEmpty()) tag.setTag("BatchOverrides", writeOverrides(batchOverrides));
        NBTTagList choiceList = new NBTTagList();
        for (Map.Entry<String, String> entry : choices.entrySet()) {
            if (choiceList.tagCount() >= MAX_CHOICES) break;
            NBTTagCompound choiceTag = new NBTTagCompound();
            choiceTag.setString("Group", entry.getKey());
            choiceTag.setString("Block", entry.getValue());
            choiceList.appendTag(choiceTag);
        }
        tag.setTag("Choices", choiceList);
        NBTTagList cellChoiceList = new NBTTagList();
        for (Map.Entry<Long, String> entry : cellChoices.entrySet()) {
            if (cellChoiceList.tagCount() >= MAX_OVERRIDES) break;
            NBTTagCompound cellTag = new NBTTagCompound();
            cellTag.setLong("Pos", entry.getKey());
            cellTag.setString("Block", entry.getValue());
            cellChoiceList.appendTag(cellTag);
        }
        tag.setTag("CellChoices", cellChoiceList);
        tag.setInteger("Facing", facing.getIndex());
        tag.setString("State", state.name());
        tag.setInteger("Dim", dimension);
        tag.setInteger("X", x);
        tag.setInteger("Y", y);
        tag.setInteger("Z", z);
        tag.setBoolean("Ground", groundSnap);
        tag.setBoolean("Center", centerPivot);
        tag.setInteger("Offset", verticalOffset);
        if (eastOffset != 0) tag.setInteger("OffsetEast", eastOffset);
        if (southOffset != 0) tag.setInteger("OffsetSouth", southOffset);
        for (int i = 0; i < grid.length; i++) {
            if (grid[i] != Grid.FREE) tag.setString("Grid" + i, grid[i].name());
        }
        tag.setString("Display", display.name());
        if (buildStyle != StructureDeploymentStyle.SUMMON) tag.setString("BuildStyle", buildStyle.name());
        return tag;
    }

    private static NBTTagList writeOverrides(Map<Long, Integer> overrides) {
        NBTTagList overrideList = new NBTTagList();
        for (Map.Entry<Long, Integer> entry : overrides.entrySet()) {
            if (overrideList.tagCount() >= MAX_OVERRIDES) break;
            NBTTagCompound overrideTag = new NBTTagCompound();
            overrideTag.setLong("Pos", entry.getKey());
            overrideTag.setInteger("Id", entry.getValue());
            overrideList.appendTag(overrideTag);
        }
        return overrideList;
    }

    private static void readOverrides(NBTTagCompound tag, String name, Map<Long, Integer> overrides) {
        overrides.clear();
        NBTTagList overrideList = tag.getTagList(name, Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < overrideList.tagCount() && overrides.size() < MAX_OVERRIDES; i++) {
            NBTTagCompound overrideTag = overrideList.getCompoundTagAt(i);
            overrides.put(overrideTag.getLong("Pos"), Math.max(CASING, overrideTag.getInteger("Id")));
        }
    }

    public void readFromNBT(NBTTagCompound tag) {
        batch.read(tag);
        batchProjection = tag.hasKey("BatchProjection") ? tag.getBoolean("BatchProjection") : batch.machines() > 1;
        machine = Math.max(0, tag.getInteger("Machine"));
        master = clamp(tag.getInteger("Master"), 1, MAX_MASTER);
        channels.clear();
        NBTTagCompound channelTag = tag.getCompoundTag("Channels");
        for (Object key : channelTag.func_150296_c()) {
            String name = (String) key;
            if (channels.size() >= MAX_CHANNELS || name.isEmpty() || name.length() > MAX_CHANNEL_NAME) continue;
            channels.put(name, clamp(channelTag.getInteger(name), 0, MAX_CHANNEL_VALUE));
        }
        hatchTier = tag.hasKey("HatchTier") ? clamp(tag.getInteger("HatchTier"), 0, MAX_HATCH_TIER)
            : DEFAULT_HATCH_TIER;
        readOverrides(tag, "Overrides", overrides);
        readOverrides(tag, "BatchOverrides", batchOverrides);
        choices.clear();
        NBTTagList choiceList = tag.getTagList("Choices", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < choiceList.tagCount() && choices.size() < MAX_CHOICES; i++) {
            NBTTagCompound choiceTag = choiceList.getCompoundTagAt(i);
            String group = choiceTag.getString("Group"), block = choiceTag.getString("Block");
            if (group.isEmpty() || block.isEmpty()
                || group.length() > MAX_CHOICE_KEY
                || block.length() > MAX_CHOICE_KEY) continue;
            choices.put(group, block);
        }
        cellChoices.clear();
        NBTTagList cellChoiceList = tag.getTagList("CellChoices", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < cellChoiceList.tagCount() && cellChoices.size() < MAX_OVERRIDES; i++) {
            NBTTagCompound cellTag = cellChoiceList.getCompoundTagAt(i);
            String block = cellTag.getString("Block");
            if (block.isEmpty() || block.length() > MAX_CHOICE_KEY) continue;
            cellChoices.put(cellTag.getLong("Pos"), block);
        }
        facing = ExtendedFacing.byIndex(tag.getInteger("Facing"));
        state = parse(State.class, tag.getString("State"), State.IDLE);
        dimension = tag.getInteger("Dim");
        x = tag.getInteger("X");
        y = clamp(tag.getInteger("Y"), 0, 255);
        z = tag.getInteger("Z");
        groundSnap = !tag.hasKey("Ground") || tag.getBoolean("Ground");
        centerPivot = tag.getBoolean("Center");
        verticalOffset = clamp(tag.getInteger("Offset"), -MAX_OFFSET, MAX_OFFSET);
        eastOffset = clamp(tag.getInteger("OffsetEast"), -MAX_OFFSET, MAX_OFFSET);
        southOffset = clamp(tag.getInteger("OffsetSouth"), -MAX_OFFSET, MAX_OFFSET);
        for (int i = 0; i < grid.length; i++) grid[i] = parse(Grid.class, tag.getString("Grid" + i), Grid.FREE);
        display = parse(Display.class, tag.getString("Display"), Display.DIFFERENCE);
        buildStyle = parse(
            StructureDeploymentStyle.class,
            tag.getString("BuildStyle"),
            StructureDeploymentStyle.SUMMON);
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String name, E fallback) {
        for (E value : type.getEnumConstants()) {
            if (value.name()
                .equals(name)) return value;
        }
        return fallback;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
