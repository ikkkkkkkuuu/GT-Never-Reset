package com.xyp.gtneverreset.common.machine.orbital;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import com.xyp.gtneverreset.api.machine.MultiblockTooltipSource.TooltipStats;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadTask;
import com.xyp.gtneverreset.common.machine.multiblock.MegaElectricBlastFurnace;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.common.recipe.gtneverreset.PlatinumProcessingRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.PlatinumProcessingRecipes.Stage;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;

import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeConstants;
import gregtech.api.util.GTUtility;

public final class OrbitalMachineRack {

    private static final String HEATS = "orbitalFurnaceHeats";

    // Visual slots are sparse. Keep insertion order so filling a hole cannot move a running reservation.
    private final Map<Integer, Installed> machines = new LinkedHashMap<>();
    private int slotExtent;
    private ItemStack inspected;
    private MachinePackage candidate;
    private final List<Station> stations = new ArrayList<>();
    private final Map<Integer, Integer> starts = new LinkedHashMap<>();
    private long suppliedVoltage = -1;
    private int maxParallels;
    private final Map<RecipeMap<?>, List<Integer>> providers = new LinkedHashMap<>();
    private List<RecipeMap<?>> maps;

    public int size() {
        return machines.size();
    }

    public int stationCount() {
        return stations.size();
    }

    public int slotExtent() {
        return slotExtent;
    }

    public int firstFreeSlot() {
        int slot = 0;
        while (machines.containsKey(slot)) slot++;
        return slot;
    }

    public ItemStack get(int index) {
        Installed installed = machines.get(index);
        return installed == null ? null
            : installed.stack()
                .copy();
    }

    public List<RecipeMap<?>> maps() {
        if (maps == null) rebuild();
        return maps;
    }

    public boolean accepts(int slot, ItemStack stack) {
        if (slot < 0 || machines.containsKey(slot) || !MachinePackage.sealed(stack) || stack.stackSize != 1)
            return false;
        // MUI may query each empty slot for the same dragged module.
        if (!ItemStack.areItemStacksEqual(stack, inspected)) {
            inspected = stack.copy();
            candidate = MachinePackage.inspect(stack, 1);
            if (candidate != null && !candidate.complete(stack)) candidate = null;
        }
        return candidate != null;
    }

    public boolean install(int slot, ItemStack stack) {
        if (!accepts(slot, stack)) return false;
        machines.put(slot, new Installed(stack.copy(), candidate));
        rebuild();
        return true;
    }

    public ItemStack remove(int slot, List<RecipeThreadTask> tasks) {
        if (!tasks.isEmpty()) return null;
        Installed removed = machines.remove(slot);
        if (removed == null) return null;
        rebuild();
        return removed.stack();
    }

    private void rebuild() {
        providers.clear();
        stations.clear();
        starts.clear();
        suppliedVoltage = -1;
        maxParallels = 0;
        providers.put(GTNRRecipeMaps.ORBITAL_LINES, List.of());
        slotExtent = 0;
        for (var entry : machines.entrySet()) {
            slotExtent = Math.max(slotExtent, entry.getKey() + 1);
            Installed installed = entry.getValue();
            MachinePackage machine = installed.machine();
            if (machine == null) continue;
            starts.put(entry.getKey(), stations.size());
            int quantity = MachinePackage.quantity(installed.stack());
            boolean furnace = machine.machineId() == GTNRMachineID.MegaElectricBlastFurnace.id;
            int[] heats = null;
            if (furnace) {
                var tag = installed.stack()
                    .getTagCompound();
                heats = tag.getIntArray(HEATS);
                if (heats.length != quantity) {
                    heats = new int[quantity];
                    tag.setIntArray(HEATS, heats);
                }
            }
            for (int i = 0; i < quantity; i++) {
                int index = stations.size();
                stations.add(new Station(machine, heats, i));
                for (var map : machine.maps()) {
                    if (map != GTNRRecipeMaps.ORBITAL_LINES)
                        providers.computeIfAbsent(map, ignored -> new ArrayList<>())
                            .add(index);
                }
            }
        }
        maps = List.copyOf(providers.keySet());
    }

    public int capacity(long voltage) {
        if (voltage != suppliedVoltage) {
            suppliedVoltage = voltage;
            maxParallels = 0;
            for (Station station : stations) {
                station.refresh(voltage);
                maxParallels = Math.max(maxParallels, station.parallels());
            }
        }
        return maxParallels;
    }

    public ModulePerformance describe(int slot, long voltage) {
        capacity(voltage);
        Integer start = starts.get(slot);
        if (start == null) return ModulePerformance.EMPTY;
        Station first = stations.get(start);
        if (first.stats == null) return ModulePerformance.EMPTY;
        int minParallel = first.parallels(), maxParallel = minParallel;
        int minHeat = first.heat(), maxHeat = minHeat;
        if (first.furnace()) {
            for (int i = 1; i < first.heats.length; i++) {
                var unit = stations.get(start + i);
                minParallel = Math.min(minParallel, unit.parallels());
                maxParallel = Math.max(maxParallel, unit.parallels());
                minHeat = Math.min(minHeat, unit.heat());
                maxHeat = Math.max(maxHeat, unit.heat());
            }
        }
        return new ModulePerformance(
            minParallel,
            maxParallel,
            first.stats.speed(),
            first.stats.energyUsage(),
            first.stats.perfectOverclock(),
            minHeat,
            maxHeat,
            first.furnace());
    }

    public void finish(RecipeThreadTask task) {
        task.forEachReservedStation(index -> {
            if (index < 0 || index >= stations.size()) return;
            Station station = stations.get(index);
            if (station.furnace()) {
                station.heats[station.unit] = MegaElectricBlastFurnace.completedHeat(station.heat());
                station.refresh(suppliedVoltage);
                maxParallels = Math.max(maxParallels, station.parallels());
            }
        });
    }

    /** Selection is speculative. Only a committed recipe thread owns the returned stations. */
    public Assignment select(RecipeMap<?> map, GTRecipe recipe, List<RecipeThreadTask> running, long voltage) {
        if (capacity(voltage) <= 0) return null;
        Set<Integer> occupied = new LinkedHashSet<>();
        for (var task : running) task.forEachReservedStation(occupied::add);
        Set<Integer> selected = new LinkedHashSet<>();
        if (map != GTNRRecipeMaps.ORBITAL_LINES) {
            int index = selectStation(map, recipe, occupied, selected);
            if (index < 0) return null;
            Station station = stations.get(index);
            var stats = station.stats;
            return new Assignment(
                new int[] { index },
                station.machine.voltage(),
                stats.parallels(),
                stats.speed(),
                station.energy(recipe),
                stats.perfectOverclock(),
                station.furnace() ? station.heat() : 0);
        }

        var line = recipe.getMetadata(PlatinumProcessingRecipes.STAGES);
        if (line == null || line.entries()
            .isEmpty()) return null;
        // Net lines run sequential stages. Weight their time and EU/t by the original work at line power.
        double work = 0, duration = 0, energy = 0;
        int parallels = Integer.MAX_VALUE;
        long limit = Long.MAX_VALUE;
        boolean perfect = true;
        for (Stage stage : line.entries()) {
            int index = selectStation(stage.map(), stage.recipe(), occupied, selected);
            if (index < 0) return null;
            selected.add(index);
            Station station = stations.get(index);
            limit = Math.min(limit, station.machine.voltage());
            parallels = Math.min(parallels, station.parallels());
            perfect &= station.stats.perfectOverclock();
            double time = stage.work() / station.stats.speed();
            work += stage.work();
            duration += time;
            energy += time * station.energy(stage.recipe());
        }
        if (!(duration > 0 && energy > 0) || !Double.isFinite(energy)) return null;
        return new Assignment(
            selected.stream()
                .mapToInt(Integer::intValue)
                .toArray(),
            limit,
            parallels,
            work / duration,
            energy / duration,
            perfect,
            0);
    }

    private int selectStation(RecipeMap<?> map, GTRecipe recipe, Set<Integer> occupied, Set<Integer> selected) {
        int best = -1;
        for (int index : providers.getOrDefault(map, List.of())) {
            if (occupied.contains(index)) continue;
            Station station = stations.get(index);
            if (!canProcess(station, map, recipe)) continue;
            if (selected.contains(index)) return index;
            if (best < 0 || station.preferredTo(stations.get(best))) best = index;
        }
        return best;
    }

    private static boolean canProcess(Station station, RecipeMap<?> map, GTRecipe recipe) {
        if (station.parallels() <= 0) return false;
        MachinePackage machine = station.machine;
        if (recipe.getMetadata(GTRecipeConstants.FUEL_VALUE) != null) return false;
        if (recipe.mFakeRecipe || !recipe.mEnabled
            || recipe.mEUt <= 0
            || recipe.mDuration <= 0
            || recipe.mEUt > machine.voltage()) return false;
        int heat = recipe.getMetadataOrDefault(
            GTRecipeConstants.COIL_HEAT,
            map == RecipeMaps.blastFurnaceRecipes ? recipe.mSpecialValue : 0);
        if (heat > station.heat() || station.furnace() && recipe.mSpecialValue > station.heat()) return false;
        if (recipe.getMetadataOrDefault(GTRecipeConstants.NANO_FORGE_TIER, 0) > 0
            || recipe.getMetadataOrDefault(GTRecipeConstants.DEFC_CASING_TIER, 0) > 0
            || recipe.getMetadataOrDefault(GTRecipeConstants.QFT_FOCUS_TIER, 0) > 0
            || recipe.getMetadata(GTRecipeConstants.NANITE_TIERS) != null) return false;
        if (machine.singleBlock() && recipe.getMetadataOrDefault(GTRecipeConstants.COMPRESSION_TIER, 0) > 0)
            return false;
        if (map == GTNRRecipeMaps.PLATINUM_PROCESSING
            && (recipe.getMetadataOrDefault(PlatinumProcessingRecipes.RING_REQUIREMENT, 1) > machine.setting()
                || recipe.getMetadataOrDefault(PlatinumProcessingRecipes.DIGESTER_HEAT, 0) > 0))
            return false;
        // Do not turn a display recipe, a research gate or a machine-specific catalyst into free processing.
        return recipe.getMetadata(GTRecipeConstants.RESEARCH_ITEM) == null
            && recipe.getMetadata(GTRecipeConstants.QFT_CATALYST) == null
            && recipe.getMetadataOrDefault(GTRecipeConstants.FUSION_THRESHOLD, 0L) <= 0
            && recipe.getMetadataOrDefault(GTRecipeConstants.NFR_COIL_TIER, 0) <= 0
            && recipe.getMetadataOrDefault(GTRecipeConstants.PRECISE_ASSEMBLER_CASING_TIER, 0) <= 0;
    }

    public void save(NBTTagCompound tag) {
        NBTTagList list = new NBTTagList();
        machines.forEach((slot, installed) -> {
            NBTTagCompound entry = installed.stack()
                .writeToNBT(new NBTTagCompound());
            entry.setInteger("moduleSlot", slot);
            list.appendTag(entry);
        });
        tag.setTag("orbitalMachines", list);
    }

    public void load(NBTTagCompound tag) {
        machines.clear();
        inspected = null;
        candidate = null;
        NBTTagList list = tag.getTagList("orbitalMachines", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound entry = list.getCompoundTagAt(i);
            var stack = ItemStack.loadItemStackFromNBT(entry);
            if (!MachinePackage.sealed(stack)) continue;
            MachinePackage machine = MachinePackage.inspect(stack, 1);
            // Keep unsupported and changed machines removable, but never grant their maps.
            // Pre-slot saves store only an ordered list.
            int slot = entry.hasKey("moduleSlot", 3) ? entry.getInteger("moduleSlot") : i;
            if (slot < 0 || slot == Integer.MAX_VALUE || machines.containsKey(slot)) slot = firstFreeSlot();
            machines.put(slot, new Installed(stack, machine != null && machine.complete(stack) ? machine : null));
        }
        rebuild();
    }

    private record Installed(ItemStack stack, MachinePackage machine) {}

    public record Assignment(int[] stations, long voltage, int parallels, double speed, double energy, boolean perfect,
        int furnaceHeat) {}

    public record ModulePerformance(int minParallel, int maxParallel, double speed, double energy, boolean perfect,
        int minHeat, int maxHeat, boolean furnace) {

        public static final ModulePerformance EMPTY = new ModulePerformance(0, 0, 0, 0, false, 0, 0, false);
    }

    private static final class Station {

        private final MachinePackage machine;
        private final int[] heats;
        private final int unit;
        private TooltipStats stats;

        private Station(MachinePackage machine, int[] heats, int unit) {
            this.machine = machine;
            this.heats = heats;
            this.unit = unit;
        }

        private boolean furnace() {
            return heats != null;
        }

        private void refresh(long voltage) {
            if (voltage <= 0) {
                stats = null;
            } else if (furnace()) {
                int minimum = MegaElectricBlastFurnace.initialHeat(machine.coil(), GTUtility.getTier(voltage));
                heats[unit] = Math.max(minimum, heats[unit]);
                stats = new TooltipStats(MegaElectricBlastFurnace.parallelLimit(machine.coil(), heat()), 1, 1, false);
            } else {
                stats = machine.performance(voltage);
            }
        }

        private int parallels() {
            return stats == null ? 0 : stats.parallels();
        }

        private int heat() {
            return furnace() ? heats[unit] : machine.heat();
        }

        private double energy(GTRecipe recipe) {
            return furnace() ? MegaElectricBlastFurnace.recipeEnergyMultiplier(recipe, heat()) : stats.energyUsage();
        }

        private boolean preferredTo(Station other) {
            int modes = machine.maps()
                .size(),
                otherModes = other.machine.maps()
                    .size();
            if (modes != otherModes) return modes < otherModes;
            return parallels() * stats.speed() > other.parallels() * other.stats.speed();
        }
    }
}
