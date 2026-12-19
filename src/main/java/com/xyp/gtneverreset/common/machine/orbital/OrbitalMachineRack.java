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

import bartworks.API.recipe.BartWorksRecipeMaps;
import goodgenerator.api.recipe.GoodGeneratorRecipeMaps;
import goodgenerator.blocks.tileEntity.MTEComponentAssemblyLine;
import goodgenerator.blocks.tileEntity.MTEPreciseAssembler;
import goodgenerator.blocks.tileEntity.base.MTELargeFusionComputer;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.GTValues;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeConstants;
import gregtech.api.util.GTUtility;
import gregtech.common.tileentities.machines.multi.MTEFusionComputer;
import gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.production.mega.MTEMegaAlloyBlastSmelter;
import kubatech.loaders.DEFCRecipes;
import tectech.recipe.TecTechRecipeMaps;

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
            if (MachinePackage.presetOnly(map)) return null;
            int index = selectStation(map, recipe, null, occupied, selected);
            if (index < 0) return null;
            Station station = stations.get(index);
            var stats = station.stats;
            return new Assignment(
                new int[] { index },
                station.overclockVoltage(map, recipe),
                station.parallelLimit(map, recipe),
                station.speed(map, recipe),
                station.energy(recipe),
                stats.perfectOverclock(),
                station.furnace() ? station.heat() : 0);
        }

        var line = recipe.getMetadata(PlatinumProcessingRecipes.STAGES);
        if (recipe.mEUt <= 0 || line == null
            || line.entries()
                .isEmpty())
            return null;
        // Net lines run sequential stages. Weight their time and EU/t by the original work at line power.
        double work = 0, duration = 0, energy = 0;
        int parallels = Integer.MAX_VALUE;
        long limit = Long.MAX_VALUE;
        boolean perfect = true;
        for (Stage stage : line.entries()) {
            int index = selectStation(stage.map(), stage.recipe(), recipe, occupied, selected);
            if (index < 0) return null;
            selected.add(index);
            Station station = stations.get(index);
            // A low-tier machine limits the overclocks of its own operation, not another step's base EU/t.
            long factor = station.powerFactor(stage);
            if (factor < Long.MAX_VALUE / recipe.mEUt) limit = Math.min(limit, factor * recipe.mEUt);
            parallels = Math.min(parallels, station.parallelLimit(stage.map(), stage.recipe()));
            perfect &= station.stats.perfectOverclock();
            double time = stage.work() / station.speed(stage.map(), stage.recipe());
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

    private int selectStation(RecipeMap<?> map, GTRecipe recipe, GTRecipe line, Set<Integer> occupied,
        Set<Integer> selected) {
        int best = -1;
        for (int index : providers.getOrDefault(map, List.of())) {
            if (occupied.contains(index)) continue;
            Station station = stations.get(index);
            if (!canProcess(station, map, recipe, line)) continue;
            if (selected.contains(index)) return index;
            if (best < 0 || station.preferredTo(stations.get(best), map, recipe)) best = index;
        }
        return best;
    }

    private boolean canProcess(Station station, RecipeMap<?> map, GTRecipe recipe, GTRecipe line) {
        if (station.parallels() <= 0) return false;
        MachinePackage machine = station.machine;
        if (recipe.getMetadata(GTRecipeConstants.FUEL_VALUE) != null) return false;
        if ((recipe.mFakeRecipe && (line == null || map != TecTechRecipeMaps.godforgeExoticMatterRecipes))
            || !recipe.mEnabled
            || recipe.mEUt < 0
            || (recipe.mEUt == 0 && (line == null || map != GoodGeneratorRecipeMaps.neutronActivatorRecipes))
            || recipe.mDuration <= 0
            || recipe.mEUt > station.voltage(map)) return false;
        if (recipe.getMetadata(GTRecipeConstants.RESEARCH_ITEM) != null
            || recipe.getMetadataOrDefault(GTRecipeConstants.NANO_FORGE_TIER, 0) > 0
            || recipe.getMetadata(GTRecipeConstants.NANITE_TIERS) != null) return false;
        if (!OrbitalMachineLimits
            .accepts(machine, map, recipe, Math.min(suppliedVoltage, station.voltage(map)), station.heat()))
            return false;
        if (map == BartWorksRecipeMaps.bacterialVatRecipes && recipe.mSpecialItems instanceof ItemStack culture
            && !suppliesTool(line, culture)) return false;
        if (map == RecipeMaps.fusionRecipes) {
            if (line == null) return false;
            long startup = recipe.getMetadataOrDefault(GTRecipeConstants.FUSION_THRESHOLD, 0L);
            var controller = GregTechAPI.METATILEENTITIES[machine.machineId()];
            if (controller instanceof MTEFusionComputer reactor) return startup <= reactor.capableStartupCanonical();
            if (controller instanceof MTELargeFusionComputer reactor)
                return startup <= reactor.capableStartupCanonical();
            return false;
        }
        if (map == GoodGeneratorRecipeMaps.naquadahFuelRefineFactoryRecipes)
            return machine.processingTier() > 0 && machine.processingTier()
                >= recipe.getMetadataOrDefault(GTRecipeConstants.NFR_COIL_TIER, recipe.mSpecialValue);
        if (map == DEFCRecipes.fusionCraftingRecipes)
            return machine.processingTier() >= recipe.getMetadataOrDefault(GTRecipeConstants.DEFC_CASING_TIER, 1);
        if (map == RecipeMaps.chemicalPlantRecipes) return machine.processingTier()
            >= recipe.getMetadataOrDefault(GTRecipeConstants.CHEMPLANT_CASING_TIER, recipe.mSpecialValue);
        if (map == RecipeMaps.quantumForceTransformerRecipes) {
            ItemStack catalyst = recipe.getMetadata(GTRecipeConstants.QFT_CATALYST);
            return machine.processingTier() >= recipe.mSpecialValue && catalyst != null && suppliesTool(line, catalyst);
        }
        if (map == GTNRRecipeMaps.PLATINUM_PROCESSING) {
            int coil = recipe.getMetadataOrDefault(GTRecipeConstants.NFR_COIL_TIER, 0);
            if (coil > 0 && machine.processingTier() < coil) return false;
        } else if (recipe.getMetadataOrDefault(GTRecipeConstants.NFR_COIL_TIER, 0) > 0) return false;
        return recipe.getMetadataOrDefault(GTRecipeConstants.DEFC_CASING_TIER, 0) <= 0
            && recipe.getMetadataOrDefault(GTRecipeConstants.QFT_FOCUS_TIER, 0) <= 0
            && recipe.getMetadata(GTRecipeConstants.QFT_CATALYST) == null
            && recipe.getMetadataOrDefault(GTRecipeConstants.FUSION_THRESHOLD, 0L) <= 0;
    }

    private static boolean suppliesTool(GTRecipe line, ItemStack required) {
        if (line == null) return false;
        for (var input : line.mInputs) if (GTUtility.areStacksEqual(input, required)) return true;
        return false;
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

        private int parallelLimit(RecipeMap<?> map, GTRecipe recipe) {
            if (GregTechAPI.METATILEENTITIES[machine.machineId()] instanceof MTEPreciseAssembler)
                return map == GoodGeneratorRecipeMaps.preciseAssemblerRecipes ? 1 : 1 << (4 + machine.processingTier());
            if (map == RecipeMaps.fusionRecipes
                && GregTechAPI.METATILEENTITIES[machine.machineId()] instanceof MTELargeFusionComputer reactor) {
                long startup = recipe.getMetadataOrDefault(GTRecipeConstants.FUSION_THRESHOLD, 0L);
                return reactor.getMaxPara() * reactor.extraPara(startup);
            }
            return parallels();
        }

        private long powerFactor(Stage stage) {
            GTRecipe recipe = stage.recipe();
            if (stage.map() == GoodGeneratorRecipeMaps.neutronActivatorRecipes) return 1;
            long voltage = overclockVoltage(stage.map(), recipe);
            return voltage == Long.MAX_VALUE ? Long.MAX_VALUE : voltage / recipe.mEUt;
        }

        private long overclockVoltage(RecipeMap<?> map, GTRecipe recipe) {
            if (map == GoodGeneratorRecipeMaps.naquadahFuelRefineFactoryRecipes) {
                int tier = recipe.getMetadataOrDefault(GTRecipeConstants.NFR_COIL_TIER, recipe.mSpecialValue);
                return (long) recipe.mEUt << (2 * (machine.processingTier() - Math.max(0, tier)));
            }
            return voltage(map);
        }

        private long voltage(RecipeMap<?> map) {
            if (map == RecipeMaps.fusionRecipes) {
                var controller = GregTechAPI.METATILEENTITIES[machine.machineId()];
                if (controller instanceof MTEFusionComputer reactor) return GTValues.V[reactor.tier()];
                if (controller instanceof MTELargeFusionComputer reactor) return GTValues.V[reactor.tier()];
            }
            return machine.voltage();
        }

        private int heat() {
            return furnace() ? heats[unit] : machine.heat();
        }

        private double energy(GTRecipe recipe) {
            if (GregTechAPI.METATILEENTITIES[machine.machineId()] instanceof MTEMegaAlloyBlastSmelter) return Math.pow(
                0.95,
                Math.max(
                    machine.coil()
                        .getTier() + 1
                        - GTUtility.getTier(recipe.mEUt),
                    0));
            return furnace() ? MegaElectricBlastFurnace.recipeEnergyMultiplier(recipe, heat()) : stats.energyUsage();
        }

        private double speed(RecipeMap<?> map, GTRecipe recipe) {
            if (GregTechAPI.METATILEENTITIES[machine.machineId()] instanceof MTEPreciseAssembler)
                return map == GoodGeneratorRecipeMaps.preciseAssemblerRecipes ? 1 : 2;
            if (GregTechAPI.METATILEENTITIES[machine.machineId()] instanceof MTEMegaAlloyBlastSmelter)
                return 1 / (1 - 0.05 * Math.max(
                    0,
                    machine.coil()
                        .getTier() - 3));
            if (GregTechAPI.METATILEENTITIES[machine.machineId()] instanceof MTEComponentAssemblyLine)
                return Math.scalb(1D, machine.processingTier() - recipe.mSpecialValue);
            return stats.speed();
        }

        private boolean preferredTo(Station other, RecipeMap<?> map, GTRecipe recipe) {
            int modes = machine.maps()
                .size(),
                otherModes = other.machine.maps()
                    .size();
            if (modes != otherModes) return modes < otherModes;
            double rate = parallelLimit(map, recipe) * speed(map, recipe),
                otherRate = other.parallelLimit(map, recipe) * other.speed(map, recipe);
            return rate != otherRate ? rate > otherRate : voltage(map) > other.voltage(map);
        }
    }
}
