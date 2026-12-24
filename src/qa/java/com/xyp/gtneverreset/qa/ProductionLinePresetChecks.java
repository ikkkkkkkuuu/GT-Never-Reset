package com.xyp.gtneverreset.qa;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.UUID;

import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import com.xyp.gtneverreset.common.block.blocks.BlockLineModule;
import com.xyp.gtneverreset.common.crafting.line.LineHardware;
import com.xyp.gtneverreset.common.crafting.line.LineMaterial;
import com.xyp.gtneverreset.common.crafting.line.LinePlan;
import com.xyp.gtneverreset.common.crafting.line.LinePreset;
import com.xyp.gtneverreset.common.machine.multiblock.ProductionLineController;
import com.xyp.gtneverreset.common.me.ProductionLinePattern;
import com.xyp.gtneverreset.loader.BlockLoader;

import appeng.api.implementations.ICraftingPatternItem;
import gregtech.api.enums.Materials;
import gregtech.common.misc.WirelessNetworkManager;

final class ProductionLinePresetChecks {

    private ProductionLinePresetChecks() {}

    static void run(World world) {
        var errors = new ArrayList<Throwable>();
        for (var preset : LinePreset.values()) {
            try {
                check(world, preset);
            } catch (AssertionError | RuntimeException error) {
                errors.add(new AssertionError(preset.name(), error));
            }
        }
        if (!errors.isEmpty()) {
            var failure = new AssertionError("Invalid presets: " + errors.size());
            errors.forEach(failure::addSuppressed);
            throw failure;
        }
    }

    private static void check(World world, LinePreset preset) {
        LinePlan plan = preset.plan();
        require(plan != null && plan.executable() && plan.steps.size() > 1, "missing preset");
        var product = switch (preset) {
            case NETHERITE -> LineMaterial.of(Materials.Netherite.getIngots(1));
            case PLATINUM -> LineMaterial.of(Materials.Platinum.getDust(1));
            case PURIFIED_WATER -> LineMaterial.of(Materials.Grade8PurifiedWater.getFluid(1));
            case NAQUADAH -> LineMaterial.of(Materials.Naquadah.getIngots(1));
            case PRISMATIC_ACID -> LineMaterial.of(Materials.PrismaticAcid.getFluid(1));
            case TITANIUM -> LineMaterial.of(Materials.Titanium.getIngots(1));
            case TUNGSTEN -> LineMaterial.of(Materials.Tungsten.getIngots(1));
        };
        require(plan.outputs.getOrDefault(product, 0L) > 0 && !plan.inputs.containsKey(product), "missing net product");
        switch (preset) {
            case TITANIUM -> require(
                plan.inputs.size() == 1
                    && plan.inputs.getOrDefault(LineMaterial.of(Materials.Ilmenite.getDust(1)), 0L) == 5
                    && plan.outputs.get(product) == 1,
                "titanium reagent recovery");
            case TUNGSTEN -> require(
                plan.inputs.size() == 2
                    && plan.inputs.getOrDefault(LineMaterial.of(Materials.Tungstate.getDust(1)), 0L) == 14
                    && plan.inputs.getOrDefault(LineMaterial.of(Materials.Water.getFluid(1)), 0L) == 10_000
                    && plan.outputs.get(product) == 2,
                "tungsten reagent recovery");
            case PLATINUM -> require(
                plan.runs > LineHardware.withCapacity(1)
                    .runLimit() && plan.outputs.containsKey(LineMaterial.of(Materials.Palladium.getDust(1)))
                    && plan.outputs.containsKey(LineMaterial.of(Materials.Iridium.getDust(1)))
                    && plan.outputs.containsKey(LineMaterial.of(Materials.Osmium.getDust(1))),
                "platinum recovery");
            case NAQUADAH -> require(plan.retained.size() == 2 && plan.outputs.get(product) == 40, "activation cost");
            case NETHERITE -> require(plan.outputs.get(product) == 144, "netherite ingot count");
            case PRISMATIC_ACID -> require(plan.outputs.get(product) == 256_000, "prismatic acid volume");
            case PURIFIED_WATER -> require(
                plan.retained.size() == 15 && plan.outputs.get(product) == 13_500,
                "water yield");
        }
        var result = LinePlan.load(plan.save());
        require(
            result != null && result.exportCode()
                .equals(plan.exportCode()) && result.retained.equals(plan.retained),
            "saved preset");
        for (String code : new String[] { plan.exportCode(), plan.exportBoxCode() }) {
            var imported = LinePlan.importCode(code, LineHardware.withCapacity(2));
            require(
                imported != null && imported.inputs.equals(plan.inputs)
                    && imported.outputs.equals(plan.outputs)
                    && imported.retained.equals(plan.retained),
                "code round trip");
        }
        var pattern = ProductionLinePattern.encode(plan);
        require(
            pattern != null && pattern.getItem() instanceof ICraftingPatternItem encoder
                && ProductionLinePattern.matches(encoder.getPatternForItem(pattern, world), plan),
            "AE pattern");

        var machine = ProductionLineChecks.placePreset(world, preset.ordinal());
        for (int module = 0; module <= LineHardware.POWER; module++) {
            machine.sockets()
                .setStackInSlot(
                    module == LineHardware.POWER ? ProductionLineController.POWER : module,
                    new ItemStack(BlockLoader.lineModule, 1, BlockLineModule.moduleMeta(module, 2)));
        }
        var tile = machine.getBaseMetaTileEntity();
        require(machine.checkStructure(true, tile) && machine.replace(0, plan) && machine.toggleLock(0), "preset lock");
        var owner = UUID.randomUUID();
        tile.setOwnerUuid(owner);
        WirelessNetworkManager.strongCheckOrAddUser(owner);
        BigInteger original = WirelessNetworkManager.getUserEU(owner);
        try {
            var cost = machine.hardware()
                .wirelessCost(plan);
            WirelessNetworkManager.setUserEU(owner, cost);
            int items = 0, fluids = 0;
            for (var input : plan.inputs.entrySet()) {
                if (input.getKey()
                    .fluid()) {
                    var fluid = input.getKey()
                        .fluidStack();
                    fluid.amount = Math.toIntExact(input.getValue());
                    while (fluid.amount > 0) {
                        require(fluids < machine.mInputHatches.size(), "not enough input hatches");
                        int filled = machine.mInputHatches.get(fluids++)
                            .fill(fluid.copy(), true);
                        require(
                            filled > 0,
                            "cannot fill " + fluid.getFluid()
                                .getName());
                        fluid.amount -= filled;
                    }
                } else {
                    stock(machine, items++, input.getKey(), input.getValue());
                }
            }
            if (!plan.retained.isEmpty()) {
                require(
                    !machine.checkProcessing()
                        .wasSuccessful() && WirelessNetworkManager.getUserEU(owner)
                            .equals(cost),
                    "missing retained input must not consume EU");
                for (var input : plan.retained.entrySet()) stock(machine, items++, input.getKey(), input.getValue());
            }
            machine.startRecipeProcessing();
            machine.setCheckRecipeResult(machine.checkProcessing());
            machine.endRecipeProcessing();
            require(
                machine.getCheckRecipeResult()
                    .wasSuccessful()
                    && machine.getRecipeThreadTasks()
                        .size() == 1
                    && WirelessNetworkManager.getUserEU(owner)
                        .signum() == 0,
                "start and debit " + machine.getCheckRecipeResult()
                    .getID());
            var outputs = machine.getRecipeThreadTasks()
                .get(0)
                .getOutputs();
            plan.outputs.forEach((key, quantity) -> {
                BigInteger amount = key.fluid() ? outputs.getFluidAmount(key.fluidStack())
                    : outputs.getItemAmount(key.itemStack());
                require(amount.longValueExact() == quantity, "incorrect yield");
            });
            for (var input : plan.retained.entrySet()) {
                long left = machine.getStoredInputs()
                    .stream()
                    .filter(
                        item -> item != null && LineMaterial.of(item)
                            .equals(input.getKey()))
                    .mapToLong(item -> item.stackSize)
                    .sum();
                require(left == input.getValue(), "consumed retained inputs " + left);
            }
            System.out.println(
                "matrix preset " + preset
                    + " steps="
                    + plan.steps.size()
                    + " runs="
                    + plan.runs
                    + " output="
                    + plan.outputs.get(product)
                    + " EU="
                    + cost);
        } finally {
            WirelessNetworkManager.setUserEU(owner, original);
        }
    }

    private static void stock(ProductionLineController machine, int slot, LineMaterial material, long count) {
        var stack = material.itemStack();
        stack.stackSize = Math.toIntExact(count);
        machine.mInputBusses.get(slot / 16).mInventory[slot % 16] = stack;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
