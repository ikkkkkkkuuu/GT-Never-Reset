package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.machine.basicMachine.ModernFluidMachine;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;

import bartworks.system.material.WerkstoffLoader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.Materials;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTModHandler;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;

@Mod(
    modid = "modernnoncellqa",
    name = "Modern NonCell Recipe QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class ModernNonCellRecipeChecks {

    @Mod.EventHandler
    public void ready(FMLServerStartedEvent event) throws Exception {
        Path result = Path.of(System.getProperty("gtnr.modern.noncell.result"));
        Path reportPath = Path.of(System.getProperty("gtnr.modern.noncell.report"));
        StringBuilder report = new StringBuilder();
        try {
            MapAudit chemical = auditMap(
                report,
                "MODERN_CHEMICAL",
                GTNRRecipeMaps.MODERN_CHEMICAL_RECIPES,
                RecipeMaps.multiblockChemicalReactorRecipes);
            MapAudit mixer = auditMap(
                report,
                "MODERN_MIXER",
                GTNRRecipeMaps.MODERN_MIXER_RECIPES,
                RecipeMaps.mixerNonCellRecipes);
            MapAudit electrolyzer = auditMap(
                report,
                "MODERN_ELECTROLYZER",
                GTNRRecipeMaps.MODERN_ELECTROLYZER_RECIPES,
                RecipeMaps.electrolyzerNonCellRecipes);
            MapAudit centrifuge = auditMap(
                report,
                "MODERN_CENTRIFUGE",
                GTNRRecipeMaps.MODERN_CENTRIFUGE_RECIPES,
                RecipeMaps.centrifugeNonCellRecipes);

            for (MapAudit audit : new MapAudit[] { chemical, mixer, electrolyzer, centrifuge }) {
                require(audit.exactDups == 0, audit.name + " has zero unordered exact duplicates");
                require(audit.circuitVarGroups == 0, audit.name + " has zero same-reaction circuit-variant duplicates");
                require(audit.costDiffGroups == 0, audit.name + " has zero same-IO cost-diff duplicates");
            }
            require(mixer.circuitlessConflicts == 0, "MODERN_MIXER has zero circuitless conflicts");
            require(electrolyzer.circuitlessConflicts == 0, "MODERN_ELECTROLYZER has zero circuitless conflicts");
            require(centrifuge.circuitlessConflicts == 0, "MODERN_CENTRIFUGE has zero circuitless conflicts");
            require(
                chemical.circuitlessConflicts <= 1,
                "MODERN_CHEMICAL has at most the upstream Epichlorohydrin no-circuit vs C2 overlap");

            verifyCanonicalRecipes(report);
            verifyLiveMachineRouting(report);

            Files.writeString(reportPath, report.toString());
            Files.writeString(result, "PASS\n");
        } catch (Throwable error) {
            Files.writeString(reportPath, report.toString());
            Files.writeString(result, "FAIL " + error + "\n");
            error.printStackTrace();
        } finally {
            MinecraftServer.getServer()
                .initiateShutdown();
        }
    }

    private static void verifyCanonicalRecipes(StringBuilder report) {
        assertSingleCircuit(
            report,
            "2-Nitrochlorobenzene",
            GTNRRecipeMaps.MODERN_CHEMICAL_RECIPES,
            1,
            new FluidStack[] { Materials.Chlorobenzene.getFluid(1_000), Materials.NitrationMixture.getFluid(2_000) },
            new FluidStack[] { Materials.Nitrochlorobenzene.getFluid(1_000),
                Materials.DilutedSulfuricAcid.getFluid(1_000) });

        assertSingleCircuit(
            report,
            "Chloroform",
            GTNRRecipeMaps.MODERN_CHEMICAL_RECIPES,
            3,
            new FluidStack[] { Materials.Methane.getGas(1_000), Materials.Chlorine.getGas(6_000) },
            new FluidStack[] { Materials.Chloroform.getFluid(1_000), Materials.HydrochloricAcid.getFluid(3_000) });

        assertSingleCircuit(
            report,
            "Chloromethane",
            GTNRRecipeMaps.MODERN_CHEMICAL_RECIPES,
            1,
            new FluidStack[] { Materials.Methane.getGas(1_000), Materials.Chlorine.getGas(2_000) },
            new FluidStack[] { Materials.Chloromethane.getGas(1_000), Materials.HydrochloricAcid.getFluid(1_000) });

        assertSingleCircuit(
            report,
            "DinitrogenTetroxide",
            GTNRRecipeMaps.MODERN_CHEMICAL_RECIPES,
            6,
            new FluidStack[] { Materials.NitrogenDioxide.getGas(2_000) },
            new FluidStack[] { Materials.DinitrogenTetroxide.getGas(1_000) });

        assertSingleCircuit(
            report,
            "Acetaldehyde",
            GTNRRecipeMaps.MODERN_CHEMICAL_RECIPES,
            5,
            new FluidStack[] { Materials.Ethylene.getGas(2_000), Materials.Oxygen.getGas(1_000) },
            new FluidStack[] { Materials.Acetaldehyde.getGas(1_000) });

        assertSingleCircuit(
            report,
            "Ethyleneglycol",
            GTNRRecipeMaps.MODERN_CHEMICAL_RECIPES,
            1,
            new FluidStack[] { Materials.EthyleneOxide.getGas(1_000), Materials.Water.getFluid(1_000) },
            new FluidStack[] { Materials.Ethyleneglycol.getFluid(1_000) });

        assertSingleCircuit(
            report,
            "DistilledWater (C22 preserved)",
            GTNRRecipeMaps.MODERN_CHEMICAL_RECIPES,
            22,
            new FluidStack[] { Materials.Hydrogen.getGas(2_000), Materials.Oxygen.getGas(1_000) },
            new FluidStack[] { GTModHandler.getDistilledWater(1_000) });

        assertSingleCircuit(
            report,
            "Tetrafluoroethylene (no C11 duplicate)",
            GTNRRecipeMaps.MODERN_CHEMICAL_RECIPES,
            -1,
            new FluidStack[] { Materials.Chloroform.getFluid(2_000), Materials.HydrofluoricAcid.getFluid(4_000) },
            new FluidStack[] { Materials.Tetrafluoroethylene.getGas(1_000),
                Materials.HydrochloricAcid.getFluid(6_000) });

        assertSingleCircuit(
            report,
            "AquaRegia in MODERN_MIXER",
            GTNRRecipeMaps.MODERN_MIXER_RECIPES,
            1,
            new FluidStack[] { Materials.HydrochloricAcid.getFluid(3_000), Materials.NitricAcid.getFluid(1_000) },
            new FluidStack[] { WerkstoffLoader.AquaRegia.getFluidOrGas(4_000) });

        assertSingleCircuit(
            report,
            "Water electrolysis in MODERN_ELECTROLYZER",
            GTNRRecipeMaps.MODERN_ELECTROLYZER_RECIPES,
            1,
            new FluidStack[] { Materials.Water.getFluid(1_000) },
            new FluidStack[] { Materials.Hydrogen.getGas(2_000), Materials.Oxygen.getGas(1_000) });

        require(
            !GTNRRecipeMaps.PLATINUM_PROCESSING.getAllRecipes()
                .isEmpty(),
            "PlatinumProcessingRecipes still builds with deduplicated AquaRegia");

        for (GTRecipe recipe : GTNRRecipeMaps.MODERN_MIXER_RECIPES.getAllRecipes()) {
            if (recipe.mInputs.length == 0 && recipe.mFluidOutputs.length == 1 && recipe.mFluidOutputs[0] != null) {
                String outName = recipe.mFluidOutputs[0].getFluid()
                    .getName();
                require(
                    !"potion.tea".equals(outName) && !"potion.grapejuice".equals(outName),
                    "Unresolved OreDict crop recipes must not convert into water-only " + outName);
            }
        }
        report.append("PASS canonical recipe assertions\n");
    }

    private static void verifyLiveMachineRouting(StringBuilder report) {
        World world = MinecraftServer.getServer()
            .worldServerForDimension(0);
        world.setBlock(10, 80, 10, GregTechAPI.sBlockMachines, 0, 3);
        BaseMetaTileEntity tile = (BaseMetaTileEntity) world.getTileEntity(10, 80, 10);
        tile.setInitialValuesAsNBT(null, (short) GTNRMachineID.ModernChemicalReactorHV.id);
        ModernFluidMachine machine = (ModernFluidMachine) tile.getMetaTileEntity();

        // 1. Methane 1000 + Chlorine 6000 + Circuit 1 MUST produce Chloromethane (leaving 4000L Chlorine)
        machine.mInventory[machine.getCircuitSlot()] = GTUtility.getIntegratedCircuit(1);
        machine.restoreInputFluids(
            new FluidStack[] { Materials.Methane.getGas(1_000), Materials.Chlorine.getGas(6_000), null, null, null,
                null });
        require(
            machine.checkRecipe(false) == 2,
            "ModernChemicalReactorHV matches Circuit 1 Chloromethane with 6000L Chlorine");
        FluidStack[] remaining = machine.copyInputFluids();
        require(
            remaining[1] != null && remaining[1].isFluidEqual(Materials.Chlorine.getGas(1))
                && remaining[1].amount == 4_000,
            "Circuit 1 Chloromethane consumed 2000L Chlorine (left 4000L), not Chloroform");
        machine.endProcess();
        drainAllOutputs(machine);

        // 2. Methane 1000 + Chlorine 6000 + Circuit 3 MUST produce Chloroform (consuming all 6000L Chlorine)
        machine.mInventory[machine.getCircuitSlot()] = GTUtility.getIntegratedCircuit(3);
        machine.restoreInputFluids(
            new FluidStack[] { Materials.Methane.getGas(1_000), Materials.Chlorine.getGas(6_000), null, null, null,
                null });
        require(
            machine.checkRecipe(false) == 2,
            "ModernChemicalReactorHV matches Circuit 3 Chloroform with 6000L Chlorine");
        remaining = machine.copyInputFluids();
        require(remaining[1] == null, "Circuit 3 Chloroform consumed all 6000L Chlorine");
        machine.endProcess();
        drainAllOutputs(machine);

        // 3. HCl 1000 + Glycerol 1000: NO_CIRC yields Epichlorohydrin + Water; switching to Circuit 2 yields only
        // Epichlorohydrin even with mLastRecipe cached.
        machine.mInventory[machine.getCircuitSlot()] = null;
        machine.restoreInputFluids(
            new FluidStack[] { Materials.HydrochloricAcid.getFluid(1_000), Materials.Glycerol.getFluid(1_000), null,
                null, null, null });
        require(machine.checkRecipe(false) == 2, "ModernChemicalReactorHV matches no-circuit Epichlorohydrin + Water");
        machine.endProcess();
        require(
            countNonEmptyOutputs(machine) == 2,
            "No-circuit Epichlorohydrin produced both Epichlorohydrin and Water");
        drainAllOutputs(machine);

        machine.mInventory[machine.getCircuitSlot()] = GTUtility.getIntegratedCircuit(2);
        machine.restoreInputFluids(
            new FluidStack[] { Materials.HydrochloricAcid.getFluid(1_000), Materials.Glycerol.getFluid(1_000), null,
                null, null, null });
        require(machine.checkRecipe(false) == 2, "ModernChemicalReactorHV matches Circuit 2 Epichlorohydrin");
        machine.endProcess();
        require(
            countNonEmptyOutputs(machine) == 1,
            "Circuit 2 Epichlorohydrin took precedence over cached no-circuit recipe");
        report.append("PASS live ModernChemicalReactorHV routing checks\n");
    }

    private static void drainAllOutputs(ModernFluidMachine machine) {
        for (var tank : machine.getOutputTanks()) tank.drain(Integer.MAX_VALUE, true);
    }

    private static int countNonEmptyOutputs(ModernFluidMachine machine) {
        int count = 0;
        for (var tank : machine.getOutputTanks()) {
            if (tank.getFluidAmount() > 0) count++;
        }
        return count;
    }

    private static void assertSingleCircuit(StringBuilder report, String label, RecipeMap<?> map, int expectedCircuit,
        FluidStack[] fluidInputs, FluidStack[] fluidOutputs) {
        List<String> expectedIn = new ArrayList<>();
        for (FluidStack f : fluidInputs) expectedIn.add(fluidKey(f) + "@10000");
        expectedIn.sort(Comparator.naturalOrder());
        List<String> expectedOut = new ArrayList<>();
        for (FluidStack f : fluidOutputs) expectedOut.add(fluidKey(f) + "@10000");
        expectedOut.sort(Comparator.naturalOrder());
        String targetSig = "[]+" + expectedIn + "=>[]+" + expectedOut;

        List<Integer> foundCircuits = new ArrayList<>();
        for (GTRecipe r : map.getAllRecipes()) {
            if (reactionSignature(r, false).equals(targetSig)) {
                foundCircuits.add(extractCircuit(r));
            }
        }
        require(
            foundCircuits.size() == 1 && foundCircuits.get(0) == expectedCircuit,
            label + " expected single circuit [" + expectedCircuit + "] but found " + foundCircuits);
        report.append("PASS ")
            .append(label)
            .append(" -> circuits=")
            .append(foundCircuits)
            .append('\n');
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private record MapAudit(String name, int exactDups, int circuitVarGroups, int costDiffGroups,
        int circuitlessConflicts) {}

    private static MapAudit auditMap(StringBuilder report, String name, RecipeMap<?> map, RecipeMap<?> reference) {
        List<GTRecipe> recipes = new ArrayList<>(map.getAllRecipes());
        report.append("================ ")
            .append(name)
            .append(" (total=")
            .append(recipes.size())
            .append(", ref=")
            .append(
                reference.getAllRecipes()
                    .size())
            .append(") ================\n");

        Map<String, List<GTRecipe>> byExactNoOrder = new LinkedHashMap<>();
        Map<String, List<GTRecipe>> byReactionNoCircuit = new LinkedHashMap<>();
        Map<String, List<GTRecipe>> byReactionNoCost = new LinkedHashMap<>();
        List<GTRecipe> circuitless = new ArrayList<>();
        List<GTRecipe> circuited = new ArrayList<>();

        for (GTRecipe r : recipes) {
            int circuit = extractCircuit(r);
            String reaction = reactionSignature(r, true);
            String exact = circuit + "|" + reaction;
            String noCost = reactionSignature(r, false);
            byExactNoOrder.computeIfAbsent(exact, k -> new ArrayList<>())
                .add(r);
            byReactionNoCircuit.computeIfAbsent(reaction, k -> new ArrayList<>())
                .add(r);
            byReactionNoCost.computeIfAbsent(noCost, k -> new ArrayList<>())
                .add(r);
            if (circuit < 0) circuitless.add(r);
            else circuited.add(r);
        }

        int exactDups = 0;
        report.append("--- 1. Exact duplicates (same circuit, unordered outputs/inputs) ---\n");
        for (var entry : byExactNoOrder.entrySet()) {
            if (entry.getValue()
                .size() > 1) {
                exactDups++;
                report.append("  [x")
                    .append(
                        entry.getValue()
                            .size())
                    .append("] ")
                    .append(
                        describe(
                            entry.getValue()
                                .get(0)))
                    .append('\n');
            }
        }
        report.append("  Total exact dup groups: ")
            .append(exactDups)
            .append('\n');

        int circuitVarGroups = 0;
        report.append("--- 2. Same reaction, different circuits (same eut/dur/meta) ---\n");
        for (var entry : byReactionNoCircuit.entrySet()) {
            Set<Integer> circuits = new TreeSet<>();
            for (GTRecipe r : entry.getValue()) circuits.add(extractCircuit(r));
            if (circuits.size() > 1) {
                circuitVarGroups++;
                report.append("  circuits=")
                    .append(circuits)
                    .append(" | ")
                    .append(
                        describe(
                            entry.getValue()
                                .get(0)))
                    .append('\n');
            }
        }
        report.append("  Total circuit-variant groups: ")
            .append(circuitVarGroups)
            .append('\n');

        int costDiffGroups = 0;
        report.append("--- 3. Same IO reaction, different cost/dur/circuit ---\n");
        for (var entry : byReactionNoCost.entrySet()) {
            Set<String> costs = new HashSet<>();
            for (GTRecipe r : entry.getValue()) costs.add(r.mEUt + "x" + r.mDuration);
            if (costs.size() > 1) {
                Set<String> variants = new TreeSet<>();
                for (GTRecipe r : entry.getValue()) {
                    variants.add("C" + extractCircuit(r) + "@" + r.mEUt + "x" + r.mDuration + "t");
                }
                costDiffGroups++;
                report.append("  variants=")
                    .append(variants)
                    .append(" | ")
                    .append(
                        describe(
                            entry.getValue()
                                .get(0)))
                    .append('\n');
            }
        }
        report.append("  Total cost-diff groups: ")
            .append(costDiffGroups)
            .append('\n');

        int conflicts = 0;
        report.append("--- 4. Circuitless recipes conflicting with circuited recipes (input types subset) ---\n");
        Map<GTRecipe, Set<String>> circuitedTypes = new HashMap<>();
        for (GTRecipe r : circuited) circuitedTypes.put(r, inputTypeSet(r));
        for (GTRecipe nc : circuitless) {
            Set<String> ncTypes = inputTypeSet(nc);
            if (ncTypes.isEmpty()) continue;
            List<String> hits = new ArrayList<>();
            for (GTRecipe c : circuited) {
                if (circuitedTypes.get(c)
                    .containsAll(ncTypes)) {
                    hits.add("C" + extractCircuit(c) + ": " + describeShort(c));
                }
            }
            if (!hits.isEmpty()) {
                conflicts++;
                report.append("  NO_CIRC: ")
                    .append(describe(nc))
                    .append(" | ref=")
                    .append(findReferenceCircuits(nc, reference))
                    .append(" | conflicts(")
                    .append(hits.size())
                    .append(")=")
                    .append(hits.subList(0, Math.min(3, hits.size())))
                    .append('\n');
            }
        }
        report.append("  Total circuitless conflicts: ")
            .append(conflicts)
            .append("\n\n");
        return new MapAudit(name, exactDups, circuitVarGroups, costDiffGroups, conflicts);
    }

    private static String findReferenceCircuits(GTRecipe target, RecipeMap<?> reference) {
        String key = reactionSignature(target, false);
        Set<Integer> circuits = new TreeSet<>();
        for (GTRecipe r : reference.getAllRecipes()) {
            if (reactionSignature(r, false).equals(key)) circuits.add(extractCircuit(r));
        }
        return circuits.toString();
    }

    private static int extractCircuit(GTRecipe r) {
        int found = -1;
        for (ItemStack s : r.mInputs) {
            if (s != null && GTUtility.isAnyIntegratedCircuit(s)) {
                if (found >= 0) return -2;
                found = s.getItemDamage();
            }
        }
        return found;
    }

    private static Set<String> inputTypeSet(GTRecipe r) {
        Set<String> types = new HashSet<>();
        for (ItemStack s : r.mInputs) {
            if (s == null || GTUtility.isAnyIntegratedCircuit(s)) continue;
            types.add("I:" + Item.getIdFromItem(s.getItem()) + ":" + s.getItemDamage());
        }
        for (FluidStack f : r.mFluidInputs) {
            if (f == null) continue;
            types.add("F:" + f.getFluidID());
        }
        return types;
    }

    private static String reactionSignature(GTRecipe r, boolean includeCost) {
        List<String> inItems = new ArrayList<>();
        for (int i = 0; i < r.mInputs.length; i++) {
            ItemStack s = r.mInputs[i];
            if (s == null || GTUtility.isAnyIntegratedCircuit(s)) continue;
            inItems.add(itemKey(s) + "@" + r.getInputChance(i));
        }
        inItems.sort(Comparator.naturalOrder());

        List<String> inFluids = new ArrayList<>();
        for (int i = 0; i < r.mFluidInputs.length; i++) {
            FluidStack f = r.mFluidInputs[i];
            if (f == null) continue;
            inFluids.add(fluidKey(f) + "@" + r.getFluidInputChance(i));
        }
        inFluids.sort(Comparator.naturalOrder());

        List<String> outItems = new ArrayList<>();
        for (int i = 0; i < r.mOutputs.length; i++) {
            ItemStack s = r.mOutputs[i];
            if (s == null) continue;
            outItems.add(itemKey(s) + "@" + r.getOutputChance(i));
        }
        outItems.sort(Comparator.naturalOrder());

        List<String> outFluids = new ArrayList<>();
        for (int i = 0; i < r.mFluidOutputs.length; i++) {
            FluidStack f = r.mFluidOutputs[i];
            if (f == null) continue;
            outFluids.add(fluidKey(f) + "@" + r.getFluidOutputChance(i));
        }
        outFluids.sort(Comparator.naturalOrder());

        String base = inItems + "+" + inFluids + "=>" + outItems + "+" + outFluids;
        if (!includeCost) return base;
        return base + "|eu=" + r.mEUt + "|dur=" + r.mDuration + "|sv=" + r.mSpecialValue;
    }

    private static String itemKey(ItemStack s) {
        NBTTagCompound tag = s.getTagCompound();
        return Item.getIdFromItem(s.getItem()) + ":" + s.getItemDamage() + "x" + s.stackSize + (tag == null ? "" : tag);
    }

    private static String fluidKey(FluidStack f) {
        return f.getFluidID() + "x" + f.amount + (f.tag == null ? "" : f.tag);
    }

    private static String describe(GTRecipe r) {
        return "C" + extractCircuit(r) + " " + describeShort(r) + " [" + r.mEUt + "EU/t, " + r.mDuration + "t]";
    }

    private static String describeShort(GTRecipe r) {
        List<String> ins = new ArrayList<>();
        for (ItemStack s : r.mInputs) {
            if (s == null || GTUtility.isAnyIntegratedCircuit(s)) continue;
            ins.add(s.stackSize + "x" + s.getUnlocalizedName());
        }
        for (FluidStack f : r.mFluidInputs) {
            if (f == null) continue;
            ins.add(
                f.amount + "L "
                    + f.getFluid()
                        .getName());
        }
        List<String> outs = new ArrayList<>();
        for (ItemStack s : r.mOutputs) {
            if (s == null) continue;
            outs.add(s.stackSize + "x" + s.getUnlocalizedName());
        }
        for (FluidStack f : r.mFluidOutputs) {
            if (f == null) continue;
            outs.add(
                f.amount + "L "
                    + f.getFluid()
                        .getName());
        }
        return ins + " -> " + outs;
    }
}
