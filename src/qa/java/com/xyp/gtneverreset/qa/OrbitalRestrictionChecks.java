package com.xyp.gtneverreset.qa;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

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
import gregtech.api.enums.MetaTileEntityIDs;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeConstants;

/** Exercise both dispatch paths with the same operation and independently varied physical parts. */
public final class OrbitalRestrictionChecks {

    private static final int REJECT = -1;
    private final Method pack;

    private OrbitalRestrictionChecks() throws ReflectiveOperationException {
        pack = MachinePackage.class.getDeclaredMethod("pack", int.class);
        pack.setAccessible(true);
    }

    public static void verify() throws Exception {
        var checks = new OrbitalRestrictionChecks();
        checks.checkGlass();
        checks.checkPlant();
        checks.checkAssembly();
        checks.checkPreciseAssembler();
        checks.checkGlassControllers();
        checks.checkTools();
        log("all direct and preset restrictions passed");
    }

    private void checkGlass() throws Exception {
        int reactor = MetaTileEntityIDs.MegaChemicalReactor.ID;
        var chemical = RecipeMaps.multiblockChemicalReactorRecipes;
        var hv = operation(chemical, VoltageIndex.HV, 0);
        var ev = operation(chemical, VoltageIndex.EV, 0);
        var low = module(reactor, Map.of("glass", 1));
        var high = module(reactor, Map.of("glass", 2));
        require(low.glassTier() == VoltageIndex.HV && high.glassTier() == VoltageIndex.EV, "glass voltage mapping");
        var rack = install(low);
        check("HV reactor at HV", rack, hv, 0);
        check("HV reactor below EV", rack, ev, REJECT);
        var needsEVGlass = operation(chemical, VoltageIndex.HV, 0, VoltageIndex.EV);
        check("GLASS metadata rejects HV glass even at HV power", rack, needsEVGlass, REJECT);
        check("GLASS metadata accepts EV glass at HV power", install(high), needsEVGlass, 0);
        var mixed = install(low, high);
        check("only EV reactor qualifies", mixed, ev, 1);
        check("busy EV reactor cannot lend its glass", mixed, ev, REJECT, busy(1));
        check("HV station remains available at HV", mixed, hv, 0, busy(1));

        var factory = module(GTNRMachineID.UniversalJointFactory.id, Map.of("glass", 1));
        require(factory.glassTier() == VoltageIndex.HV, "joint factory starts with HV glass");
        check("joint factory glass grants bonuses without capping voltage", install(factory), ev, 0);
    }

    private void checkGlassControllers() throws Exception {
        for (int id : new int[] { 366, 368, 2730, 13366, 13367, 15515, 15517, 15569, 31150 }) {
            var low = module(id, Map.of("glass", 1));
            var high = module(id, Map.of("glass", 2));
            var source = operation(
                low.maps()
                    .get(0),
                VoltageIndex.EV,
                0);
            check("low glass " + id, install(low), source, REJECT);
            check("EV glass " + id, install(high), source, 0);
        }
        var furnace = module(29428, Map.of("coil", 1));
        var hot = module(29428, Map.of("coil", 12));
        int coldHeat = com.xyp.gtneverreset.common.machine.multiblock.MegaElectricBlastFurnace
            .initialHeat(furnace.coil(), gregtech.api.util.GTUtility.getTier(Long.MAX_VALUE));
        var smelting = operation(RecipeMaps.blastFurnaceRecipes, VoltageIndex.EV, coldHeat + 1);
        check("cold furnace", install(furnace), smelting, REJECT);
        check("upgraded coils", install(hot), smelting, 0);
    }

    private void checkTools() throws Exception {
        var blade = module(15540, Map.of("sawblade", 1));
        var blade2 = module(15540, Map.of("sawblade", 2));
        require(
            blade.channelLimit("sawblade") == 4 && blade.missing(null)
                .stream()
                .anyMatch(part -> gregtech.api.enums.ItemList.T1Sawblade.isStackEqual(part, false, true)),
            "sawblade in paid bill");
        var cutting = operation(RecipeMaps.cutterRecipes, VoltageIndex.ZPM, 0);
        check("T1 sawblade caps voltage at LuV", install(blade), cutting, REJECT);
        check("T2 sawblade permits ZPM", install(blade2), cutting, 0);
        require(
            !module(992, Map.of()).channelNames()
                .contains("sawblade"),
            "legacy cutter keeps native requirements");
        var magnet = module(358, Map.of("electromagnet", 5));
        require(
            magnet.performance(512)
                .parallels() == 256 && magnet.missing(null)
                    .stream()
                    .anyMatch(part -> gregtech.api.enums.ItemList.Electromagnet_Tengam.isStackEqual(part, false, true)),
            "electromagnet tier affects real materials and parallel");
        var laser = module(3004, Map.of("glass", 3, "laser_source", 1, "laser_power", 1));
        var lowGlass = module(3004, Map.of("glass", 1, "laser_source", 1));
        var higherPower = module(3004, Map.of("glass", 6, "laser_source", 4, "laser_power", 2));
        require(
            laser.channelLimit("laser_source") > 1 && laser.channelLimit("laser_power") == 1
                && higherPower.channelLimit("laser_power") == 4
                && laser.performance(Long.MAX_VALUE)
                    .parallels() == 6
                && higherPower.performance(Long.MAX_VALUE)
                    .parallels() == 10,
            "IV has only 256 A, UV supports four amperages including 1024 A");
        check(
            "laser cannot exceed glass",
            install(lowGlass),
            operation(RecipeMaps.laserEngraverRecipes, VoltageIndex.LV, 0),
            REJECT);
        check(
            "IV laser supports LuV recipe",
            install(laser),
            operation(RecipeMaps.laserEngraverRecipes, VoltageIndex.LuV, 0),
            0);
        check(
            "IV laser refuses ZPM recipe",
            install(laser),
            operation(RecipeMaps.laserEngraverRecipes, VoltageIndex.ZPM, 0),
            REJECT);
    }

    private void checkPlant() throws Exception {
        int plant = MetaTileEntityIDs.ChemicalPlant_Controller.ID;
        var map = RecipeMaps.chemicalPlantRecipes;
        var hv = operation(map, VoltageIndex.HV, 2);
        var strongHull = module(plant, Map.of("casing", 3, "machine_casing", 3));
        var strongMachine = module(plant, Map.of("casing", 2, "machine_casing", 4));
        var both = module(plant, Map.of("casing", 3, "machine_casing", 4));
        check("plant casing 3 accepts tier 2 at MV", install(strongHull), operation(map, VoltageIndex.MV, 2), 0);
        check("plant machine casing 3 caps voltage at MV", install(strongHull), hv, REJECT);
        check("plant casing 2 cannot run tier 2", install(strongMachine), hv, REJECT);
        check("plant requirements must hold on one station", install(strongHull, strongMachine), hv, REJECT);
        var mixed = install(strongHull, strongMachine, both);
        check("plant matches both exact boundaries", mixed, hv, 2);
        check("other plants cannot substitute for the busy eligible plant", mixed, hv, REJECT, busy(2));
    }

    private void checkAssembly() throws Exception {
        int assembly = MetaTileEntityIDs.ComponentAssemblyLine.ID;
        var map = GoodGeneratorRecipeMaps.componentAssemblyLineRecipes;
        var tierSeven = operation(map, VoltageIndex.EV, 7);
        var belowGlass = module(assembly, Map.of("glass", 5, "component_casing", 7));
        var belowCasing = module(assembly, Map.of("glass", 6, "component_casing", 6));
        var exact = module(assembly, Map.of("glass", 6, "component_casing", 7));
        require(
            belowGlass.glassTier() == VoltageIndex.ZPM && exact.glassTier() == VoltageIndex.UV,
            "component assembly glass boundary");
        check("assembly rejects glass below UV", install(belowGlass), tierSeven, REJECT);
        check("assembly rejects insufficient component casing", install(belowCasing), tierSeven, REJECT);
        check(
            "two incomplete assembly lines cannot share upgrades",
            install(belowGlass, belowCasing),
            tierSeven,
            REJECT);
        var mixed = install(belowGlass, belowCasing, exact);
        check("assembly accepts UV glass and matching casing", mixed, tierSeven, 2);
        check("busy assembly line cannot be bypassed", mixed, tierSeven, REJECT, busy(2));
        check("tier 6 casing can still run tier 6", mixed, operation(map, VoltageIndex.EV, 6), 1, busy(2));
    }

    private void checkPreciseAssembler() throws Exception {
        int id = MetaTileEntityIDs.PreciseAssembler.ID;
        var ordinary = RecipeMaps.assemblerRecipes;
        var precise = GoodGeneratorRecipeMaps.preciseAssemblerRecipes;
        var glassLow = module(id, Map.of("glass", 1, "machine_casing", 4, "unit_casing", 5));
        var hv = operation(ordinary, VoltageIndex.HV, 0);
        var tierTwo = operation(precise, VoltageIndex.HV, 2);
        check("assembler ordinary mode needs EV glass", install(glassLow), hv, REJECT);
        check("assembler precise mode needs EV glass", install(glassLow), tierTwo, REJECT);
        for (int casing : new int[] { 1, 2, 3, 4, 9, 10 }) {
            var plan = module(id, Map.of("glass", 2, "machine_casing", casing, "unit_casing", 1));
            var rack = install(plan);
            check("ordinary assembler at voltage tier " + (casing - 1), rack, operation(ordinary, casing - 1, 0), 0);
            check(
                "ordinary assembler next voltage tier " + casing,
                rack,
                operation(ordinary, casing, 0),
                casing == 10 ? 0 : REJECT);
        }
        for (int unit = 1; unit <= 5; unit++) {
            var plan = module(id, Map.of("glass", 2, "machine_casing", 4, "unit_casing", unit));
            var rack = install(plan);
            check(
                "precise assembler at unit tier " + (unit - 1),
                rack,
                operation(precise, VoltageIndex.HV, unit - 1),
                0);
            if (unit < 5) check(
                "precise assembler below unit tier " + unit,
                rack,
                operation(precise, VoltageIndex.HV, unit),
                REJECT);
        }
        var lowPower = module(id, Map.of("glass", 2, "machine_casing", 3, "unit_casing", 3));
        var lowUnit = module(id, Map.of("glass", 2, "machine_casing", 4, "unit_casing", 2));
        var exact = module(id, Map.of("glass", 2, "machine_casing", 4, "unit_casing", 3));
        var mixed = install(lowPower, lowUnit, exact);
        check("precise assembler requires both casing tiers", mixed, tierTwo, 2);
        check("precise assembler cannot borrow a busy unit", mixed, tierTwo, REJECT, busy(2));
    }

    private static Operation operation(RecipeMap<?> map, int voltageTier, int requiredCasing) {
        return operation(map, voltageTier, requiredCasing, 0);
    }

    private static Operation operation(RecipeMap<?> map, int voltageTier, int requiredCasing, int requiredGlass) {
        int power = Math.toIntExact(GTValues.VP[voltageTier]);
        var builder = GTValues.RA.stdBuilder()
            .itemInputs(new ItemStack(Items.gold_ingot))
            .itemOutputs(new ItemStack(Items.gold_nugget, 9))
            .duration(20)
            .eut(power)
            .specialValue(requiredCasing);
        if (map == RecipeMaps.chemicalPlantRecipes)
            builder.metadata(GTRecipeConstants.CHEMPLANT_CASING_TIER, requiredCasing);
        if (map == GoodGeneratorRecipeMaps.preciseAssemblerRecipes)
            builder.metadata(GTRecipeConstants.PRECISE_ASSEMBLER_CASING_TIER, requiredCasing);
        if (requiredGlass > 0) builder.metadata(GTRecipeConstants.GLASS, requiredGlass);
        var original = builder.build()
            .orElseThrow();
        var stage = new Stage(map, original, (double) original.mEUt * original.mDuration);
        var preset = GTValues.RA.stdBuilder()
            .itemInputsUnified(original.mInputs)
            .itemOutputs(original.mOutputs)
            .duration(original.mDuration)
            .eut(power)
            .metadata(PlatinumProcessingRecipes.STAGES, new Stages("restriction-test", List.of(stage)))
            .build()
            .orElseThrow();
        return new Operation(map, original, preset);
    }

    private static MachinePackage module(int id, Map<String, Integer> parameters) {
        var plan = MachinePackage.inspect(GregTechAPI.METATILEENTITIES[id].getStackForm(1), 1, parameters);
        require(
            plan != null && plan.channelValues()
                .equals(parameters),
            "inspect " + id + " " + parameters);
        log(id + " " + parameters + " glass=" + plan.glassTier() + " casing=" + plan.casingTier());
        return plan;
    }

    private OrbitalMachineRack install(MachinePackage... plans) throws Exception {
        var rack = new OrbitalMachineRack();
        for (int i = 0; i < plans.length; i++) {
            var plan = plans[i];
            var stack = (ItemStack) pack.invoke(plan, 1);
            require(rack.install(i, stack), "install " + plan.machineId() + " " + plan.channelValues());
        }
        return rack;
    }

    private static RecipeThreadTask busy(int station) {
        var tag = new NBTTagCompound();
        tag.setInteger("duration", 20);
        tag.setInteger("parallels", 1);
        tag.setLong("eut", 1);
        tag.setIntArray("reservedStations", new int[] { station });
        return RecipeThreadTask.load(tag);
    }

    private static void check(String name, OrbitalMachineRack rack, Operation operation, int expected,
        RecipeThreadTask... active) {
        var running = List.of(active);
        var direct = rack.select(operation.map(), operation.source(), running, Long.MAX_VALUE);
        var line = rack.select(GTNRRecipeMaps.ORBITAL_LINES, operation.preset(), running, Long.MAX_VALUE);
        String result = name + " expected=" + expected + " direct=" + stations(direct) + " preset=" + stations(line);
        log(result);
        require(matches(direct, expected) && matches(line, expected), result);
    }

    private static String stations(OrbitalMachineRack.Assignment assignment) {
        return assignment == null ? "rejected" : Arrays.toString(assignment.stations()) + " at " + assignment.voltage();
    }

    private static boolean matches(OrbitalMachineRack.Assignment assignment, int expected) {
        return expected == REJECT ? assignment == null
            : assignment != null && assignment.parallels() > 0
                && Arrays.equals(assignment.stations(), new int[] { expected });
    }

    private static void log(String message) {
        System.out.println("[orbital-restrictions] " + message);
    }

    private static void require(boolean condition, String context) {
        if (!condition) throw new AssertionError("orbital station restriction: " + context);
    }

    private record Operation(RecipeMap<?> map, GTRecipe source, GTRecipe preset) {}
}
