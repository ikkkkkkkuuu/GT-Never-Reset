package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadTask;
import com.xyp.gtneverreset.common.machine.orbital.MachinePackage;
import com.xyp.gtneverreset.common.machine.orbital.OrbitalMachineRack;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.common.recipe.gtneverreset.PlatinumProcessingRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.PlatinumProcessingRecipes.Stage;
import com.xyp.gtneverreset.common.recipe.gtneverreset.PlatinumProcessingRecipes.Stages;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;

import goodgenerator.api.recipe.GoodGeneratorRecipeMaps;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.GTValues;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeConstants;
import tectech.recipe.TecTechRecipeMaps;

/** Exercise real controller registrations and the normal station selector, without consuming a player's inventory. */
public final class OrbitalLineStationChecks {

    private OrbitalLineStationChecks() {}

    public static void verify() throws Exception {
        var lines = GTNRRecipeMaps.ORBITAL_LINES.getAllRecipes();
        Set<RecipeMap<?>> needed = new LinkedHashSet<>();
        for (GTRecipe recipe : lines) {
            var line = recipe.getMetadata(PlatinumProcessingRecipes.STAGES);
            if (line != null) for (var stage : line.entries()) needed.add(stage.map());
        }
        var rack = new OrbitalMachineRack();
        List<MachinePackage> equipment = new ArrayList<>();
        List<String> report = new ArrayList<>();
        NBTTagList modules = new NBTTagList();
        var pack = MachinePackage.class.getDeclaredMethod("pack", int.class);
        pack.setAccessible(true);
        for (var candidate : GregTechAPI.METATILEENTITIES) {
            if (candidate == null) continue;
            var controller = candidate.getStackForm(1);
            var plan = MachinePackage.inspect(controller, 1);
            if (plan == null || plan.maps()
                .stream()
                .noneMatch(needed::contains)) continue;
            if (!plan.singleBlock()) {
                var upgraded = MachinePackage.inspect(controller, 16);
                if (upgraded != null) plan = upgraded;
            }
            var entry = ((ItemStack) pack.invoke(plan, 1)).writeToNBT(new NBTTagCompound());
            entry.setInteger("moduleSlot", equipment.size());
            modules.appendTag(entry);
            equipment.add(plan);
        }
        // Load the complete rack once so a large machine catalogue only rebuilds the provider index once.
        NBTTagCompound saved = new NBTTagCompound();
        saved.setTag("orbitalMachines", modules);
        rack.load(saved);
        boolean reloaded = rack.stationCount() == equipment.size();
        if (!reloaded) {
            report.add("FAIL only " + rack.stationCount() + "/" + equipment.size() + " machines reloaded");
        }
        int complete = 0;
        for (GTRecipe recipe : lines) {
            var line = recipe.getMetadata(PlatinumProcessingRecipes.STAGES);
            if (line == null || line.entries()
                .isEmpty()) {
                report.add("FAIL missing stage metadata");
                continue;
            }
            String id = line.title() + " " + recipe.mEUt + " EU/t " + recipe.mDuration + " ticks";
            try {
                var assignment = rack.select(GTNRRecipeMaps.ORBITAL_LINES, recipe, List.of(), Long.MAX_VALUE);
                if (assignment == null && warmFurnace(line, rack, equipment, report)) {
                    assignment = rack.select(GTNRRecipeMaps.ORBITAL_LINES, recipe, List.of(), Long.MAX_VALUE);
                }
                if (assignment == null || assignment.parallels() <= 0 || assignment.voltage() < recipe.mEUt) {
                    report.add("FAIL " + id + " " + assignment);
                    for (Stage stage : line.entries()) inspectStage(recipe, line, stage, rack, equipment, report);
                    continue;
                }
                for (Stage stage : line.entries()) {
                    if (stage.map() == GoodGeneratorRecipeMaps.neutronActivatorRecipes
                        || stage.map() == TecTechRecipeMaps.godforgeExoticMatterRecipes
                        || stage.recipe()
                            .getMetadataOrDefault(GTRecipeConstants.FUSION_THRESHOLD, 0L) > 0
                        || stage.recipe()
                            .getMetadata(GTRecipeConstants.QFT_CATALYST) != null) {
                        if (rack.select(stage.map(), stage.recipe(), List.of(), Long.MAX_VALUE) != null)
                            throw new IllegalStateException(
                                "direct processing bypassed requirements " + stage.map().unlocalizedName);
                    }
                }
                int[] machines = Arrays.stream(assignment.stations())
                    .map(
                        i -> equipment.get(i)
                            .machineId())
                    .toArray();
                report.add("PASS " + id + " x" + assignment.parallels() + " machines " + Arrays.toString(machines));
                complete++;
            } catch (RuntimeException | LinkageError failure) {
                report.add("FAIL " + id + " " + failure);
            }
        }
        String summary = complete + "/" + lines.size() + " presets assigned with " + equipment.size() + " machines";
        report.add(0, summary);
        Files.write(Path.of("station-coverage.txt"), report);
        System.out.println("[orbital] " + summary);
        if (!reloaded || lines.isEmpty() || complete != lines.size())
            throw new AssertionError(summary + ", see station-coverage.txt");
    }

    /** Simulate completed batches on the packed furnace, preserving both the cold refusal and its normal heat gain. */
    private static boolean warmFurnace(Stages line, OrbitalMachineRack rack, List<MachinePackage> equipment,
        List<String> report) {
        int required = line.entries()
            .stream()
            .filter(
                stage -> stage.map() == RecipeMaps.blastFurnaceRecipes
                    || stage.map() == RecipeMaps.alloyBlastSmelterRecipes)
            .mapToInt(
                stage -> stage.recipe()
                    .getMetadataOrDefault(GTRecipeConstants.COIL_HEAT, stage.recipe().mSpecialValue))
            .max()
            .orElse(0);
        for (int index = 0; index < equipment.size(); index++) {
            if (equipment.get(index)
                .machineId() != GTNRMachineID.MegaElectricBlastFurnace.id) continue;
            int initial = rack.describe(index, Long.MAX_VALUE)
                .maxHeat();
            if (required <= initial) return false;
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("duration", 1);
            tag.setInteger("progress", 1);
            tag.setInteger("parallels", 1);
            tag.setIntArray("reservedStations", new int[] { index });
            var completed = RecipeThreadTask.load(tag);
            int heat = initial;
            int jobs = 0;
            while (heat < required) {
                rack.finish(completed);
                jobs++;
                int next = rack.describe(index, Long.MAX_VALUE)
                    .maxHeat();
                if (next <= heat) throw new IllegalStateException("furnace stopped warming at " + heat);
                heat = next;
            }
            report.add(
                "HEAT " + line.title()
                    + " blocked at "
                    + initial
                    + " K, requires "
                    + required
                    + " K, after "
                    + jobs
                    + " completed jobs "
                    + heat
                    + " K");
            return true;
        }
        return false;
    }

    private static void inspectStage(GTRecipe recipe, Stages line, Stage stage, OrbitalMachineRack rack,
        List<MachinePackage> equipment, List<String> report) {
        var builder = GTValues.RA.stdBuilder()
            .itemInputsUnified(recipe.mInputs)
            .fluidInputs(recipe.mFluidInputs)
            .itemOutputs(recipe.mOutputs)
            .fluidOutputs(recipe.mFluidOutputs)
            .duration(recipe.mDuration)
            .eut(recipe.mEUt)
            .metadata(PlatinumProcessingRecipes.STAGES, new Stages(line.title(), List.of(stage)));
        if (recipe.isNBTSensitive) builder.nbtSensitive();
        GTRecipe probe = builder.build()
            .orElseThrow();
        if (rack.select(GTNRRecipeMaps.ORBITAL_LINES, probe, List.of(), Long.MAX_VALUE) != null) return;
        GTRecipe source = stage.recipe();
        report.add(
            "  BLOCKED " + stage.map().unlocalizedName
                + " EU/t="
                + source.mEUt
                + " ticks="
                + source.mDuration
                + " special="
                + source.mSpecialValue
                + " enabled="
                + source.mEnabled
                + " fake="
                + source.mFakeRecipe
                + " work="
                + stage.work()
                + " metadata="
                + source.getMetadataStorage()
                    .getEntries());
        boolean found = false;
        for (MachinePackage machine : equipment) {
            if (!machine.maps()
                .contains(stage.map())) continue;
            found = true;
            report.add(
                "    machine=" + machine.machineId()
                    + " size="
                    + machine.setting()
                    + " V="
                    + machine.voltage()
                    + " heat="
                    + machine.heat()
                    + " glass="
                    + machine.glassTier()
                    + " casing="
                    + machine.casingTier());
        }
        if (!found) report.add("    no packaged provider");
    }
}
