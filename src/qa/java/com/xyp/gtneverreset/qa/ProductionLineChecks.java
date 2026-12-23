package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.common.crafting.line.LineHardware;
import com.xyp.gtneverreset.common.crafting.line.LinePlan;
import com.xyp.gtneverreset.common.crafting.line.LineRecipe;
import com.xyp.gtneverreset.common.machine.multiblock.ProductionLineController;
import com.xyp.gtneverreset.common.me.ProductionLinePattern;
import com.xyp.gtneverreset.loader.BlockLoader;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import appeng.api.implementations.ICraftingPatternItem;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.GTRecipe;
import gtPlusPlus.core.fluids.GTPPFluids;

@Mod(modid = "linechecks", name = "Production line checks", version = "1", dependencies = "required-after:gtneverreset")
public final class ProductionLineChecks {

    @Mod.EventHandler
    public void start(FMLServerStartedEvent e) throws Exception {
        if (Boolean.getBoolean("gtnr.production.line.qa")) return;
        var server = net.minecraft.server.MinecraftServer.getServer();
        Path result = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            World world = server.worldServerForDimension(0);
            var controller = place(world, 0, 90, 0);
            var plan = example();
            require(plan.runs == 3, "initial count");
            require(plan.edit(0, -1) == null && plan.rescale(-1, 160) == null, "invalid edits");
            plan = plan.rescale(0, 160);
            require(
                plan != null && plan.runs == 5
                    && plan.steps.get(2)
                        .runs() == 3,
                "balance");
            require(
                plan.energy.longValueExact() == 6924000 && plan.workTicks == 1900 && plan.reserves.size() == 2,
                "accounting " + plan.energy + " " + plan.reserves);
            require(plan.inputs.size() == 7 && plan.outputs.size() == 2, "net bill");
            require(
                LinePlan.importCode(plan.exportCode(), controller.hardware()).outputs.equals(plan.outputs),
                "code round trip");
            require(LinePlan.importCode(plan.exportCode() + ",0", controller.hardware()) == null, "invalid code");
            require(
                plan.rescale(1, 160)
                    .rescale(-1, 160).inputs.equals(plan.inputs),
                "whole line scaling");
            require(plan.rescale(0, 4) == null, "automatic balance respects cap");
            require(
                LineRecipe.resolve(
                    plan.steps.get(0)
                        .recipe()
                        .map(),
                    "0".repeat(64)) == null,
                "fabricated key");
            require(
                controller.replace(0, plan) && controller.toggleLock(0) && !controller.replace(0, LinePlan.EMPTY),
                "lock");
            var tag = new NBTTagCompound();
            controller.saveNBTData(tag);
            var copy = (ProductionLineController) machine(world, 12, 90, 0, GTNRItemList.ProductionLine.get(1))
                .getMetaTileEntity();
            copy.loadNBTData(tag);
            require(
                copy.sockets()
                    .getStackInSlot(13)
                    .getItemDamage() == 2,
                "saved core");
            require(copy.locked(0) && copy.plan(0).inputs.equals(plan.inputs), "reload");
            ItemStack pattern = ProductionLinePattern.encode(plan);
            var details = ((ICraftingPatternItem) pattern.getItem()).getPatternForItem(pattern, world);
            require(details != null && ProductionLinePattern.matches(details, plan), "AE fluid round trip");
            require(!new LineHardware(1, 0).accepts(plan), "module check");
            require(new LineHardware(1, 1).accepts(plan), "chemistry");
            require(new LineHardware(3, 2 << 24).runLimit() == 1280000, "capacity");
            var tile = controller.getBaseMetaTileEntity();
            controller.sockets()
                .setStackInSlot(12, new ItemStack(BlockLoader.lineModule, 1, 28));
            require(
                controller.checkStructure(true, tile) && controller.hardware()
                    .runLimit() == 1280000,
                "upgraded physical capacity");
            controller.sockets()
                .setStackInSlot(13, new ItemStack(BlockLoader.lineModule, 1, 0));
            require(
                controller.checkStructure(true, tile) && controller.hardware()
                    .runLimit() == 160 && controller.getTotalRecipeThreads() == 1,
                "core downgrade");
            controller.sockets()
                .setStackInSlot(0, null);
            require(
                controller.checkStructure(true, tile) && !controller.hardware()
                    .accepts(plan),
                "physical module removal");
            controller.sockets()
                .setStackInSlot(0, new ItemStack(BlockLoader.lineModule, 1, 3));
            controller.sockets()
                .setStackInSlot(13, new ItemStack(BlockLoader.lineModule, 1, 2));
            require(
                controller.checkStructure(true, tile) && controller.hardware()
                    .accepts(plan),
                "restore");
            verifyRun(world, controller);
            verifyMixed(controller, plan);
            Files.writeString(result, "PASS\n");
        } catch (Throwable error) {
            java.io.StringWriter trace = new java.io.StringWriter();
            error.printStackTrace(new java.io.PrintWriter(trace));
            Files.writeString(result, trace.toString());
            error.printStackTrace();
        } finally {
            server.initiateShutdown();
        }
    }

    public static LinePlan example() {
        var pool = RecipeMaps.multiblockChemicalReactorRecipes;
        LinePlan plan = LinePlan.EMPTY;
        for (int i = 0; i < 3; i++) {
            final int stage = i;
            var recipe = pool.getAllRecipes()
                .stream()
                .filter(r -> switch (stage) {
                case 0 -> Arrays.stream(r.mOutputs)
                    .anyMatch(item -> item != null && item.isItemEqual(GTNRItemList.AluminiumSulfateDust.get(1)));
                case 1 -> Arrays.stream(r.mOutputs)
                    .anyMatch(item -> item != null && item.isItemEqual(GTNRItemList.Zsm5Plate.get(1)));
                default -> r.mDuration == 400 && r.mEUt == 1920
                    && Arrays.stream(r.mFluidOutputs)
                        .anyMatch(f -> f != null && f.getFluid() == GTPPFluids.HydrogenPeroxide);
                })
                .findFirst()
                .orElseThrow();
            var step = LineRecipe.resolve(pool.unlocalizedName, LineRecipe.key(recipe));
            require(
                step != null,
                "rejected stage " + stage + " " + recipe.mSpecialValue + " " + recipe.getMetadataStorage());
            plan = plan.append(step);
        }
        return plan;
    }

    private static void verifyRun(World world, ProductionLineController machine) {
        var pool = RecipeMaps.benderRecipes;
        GTRecipe recipe = pool.getAllRecipes()
            .stream()
            .filter(
                r -> Arrays.stream(r.mInputs)
                    .anyMatch(item -> item != null && item.getItem() == net.minecraft.init.Items.ender_pearl))
            .findFirst()
            .orElseThrow();
        LinePlan plan = LinePlan.EMPTY.append(LineRecipe.resolve(pool.unlocalizedName, LineRecipe.key(recipe)));
        require(plan != null && machine.replace(1, plan) && machine.toggleLock(1), "bender lock");
        var bus = machine.mInputBusses.get(0);
        bus.mInventory[0] = new ItemStack(net.minecraft.init.Items.ender_pearl);
        bus.mInventory[1] = ItemList.Machine_IV_Bender.get(1);
        bus.mInventory[2] = gregtech.api.util.GTUtility.getIntegratedCircuit(1);
        var detected = machine.detect();
        require(
            detected != null && detected.id()
                .equals(LineRecipe.key(recipe)),
            "manual step detection");
        bus.mInventory[1] = null;
        bus.mInventory[2] = null;
        var result = machine.checkProcessing();
        require(result.wasSuccessful(), "start " + result);
        require(bus.mInventory[0] == null || bus.mInventory[0].stackSize == 0, "debit");
        require(
            machine.getRecipeThreadTasks()
                .size() == 1,
            "task");
        var task = machine.getRecipeThreadTasks()
            .get(0);
        require(
            task.getOutputs()
                .getItemAmount(recipe.mOutputs[0])
                .intValueExact() == 1,
            "pending output");
        var pattern = ProductionLinePattern.encode(plan);
        require(
            ProductionLinePattern
                .matches(((ICraftingPatternItem) pattern.getItem()).getPatternForItem(pattern, world), plan),
            "AE item round trip");
    }

    private static void verifyMixed(ProductionLineController controller, LinePlan plan) {
        var bus = controller.mInputBusses.get(0);
        int items = 0, fluids = 0;
        for (var entry : plan.inputs.entrySet()) {
            var key = entry.getKey();
            if (key.fluid()) {
                var fluid = key.fluidStack();
                fluid.amount = Math.toIntExact(entry.getValue());
                require(
                    controller.mInputHatches.get(fluids++)
                        .fill(fluid.copy(), true) == fluid.amount,
                    "fill " + fluid);
            } else {
                ItemStack stack = key.itemStack();
                stack.stackSize = Math.toIntExact(entry.getValue());
                bus.mInventory[items++] = stack;
            }
        }
        require(
            !controller.checkProcessing()
                .wasSuccessful(),
            "missing retained inputs");
        require(bus.mInventory[0] != null && bus.mInventory[0].stackSize == 2, "failure debited items");
        for (var key : plan.reserves.keySet()) bus.mInventory[items++] = key.itemStack();
        var started = controller.checkProcessing();
        require(started.wasSuccessful(), "mixed start " + started);
        require(!controller.canChangeModules(), "busy socket guard");
        require(
            controller.getRecipeThreadTasks()
                .size() == 2,
            "two lines in flight");
        var task = controller.getRecipeThreadTasks()
            .get(1);
        require(
            task.getOutputs()
                .getFluidAmount(new net.minecraftforge.fluids.FluidStack(GTPPFluids.HydrogenPeroxide, 1))
                .longValueExact() == 3000,
            "fluid result");
        require(
            task.getOutputs()
                .getItemAmount(GTNRItemList.Zsm5Plate.get(1))
                .intValueExact() == 1,
            "item result");
        for (var key : plan.reserves.keySet()) require(
            Arrays.stream(bus.mInventory)
                .anyMatch(i -> i != null && i.stackSize == 1 && i.isItemEqual(key.itemStack())),
            "lost catalyst");
        require(
            task.getOutputs()
                .flush(controller),
            "deliver mixed outputs");
        require(
            controller.mOutputHatches.get(0)
                .getFluid().amount == 3000,
            "fluid output hatch");
    }

    public static ProductionLineController place(World world, int x, int y, int z) {
        var tile = machine(world, x, y, z, GTNRItemList.ProductionLine.get(1));
        var controller = (ProductionLineController) tile.getMetaTileEntity();
        var shape = MultiblockStructureLoader.load("production_line");
        var hatches = new ItemList[] { ItemList.Hatch_Input_Bus_IV, ItemList.Hatch_Output_Bus_IV,
            ItemList.Hatch_Energy_IV, ItemList.Hatch_Maintenance, ItemList.Hatch_Input_IV, ItemList.Hatch_Output_IV,
            ItemList.Hatch_Input_IV, ItemList.Hatch_Input_IV, ItemList.Hatch_Input_IV };
        int n = 0;
        for (int row = 0; row < shape.length; row++) for (int depth = 0; depth < shape[row].length; depth++)
            for (int col = 0; col < shape[row][depth].length(); col++) {
                char ch = shape[row][depth].charAt(col);
                int a = x + 6 - col, b = y + 6 - row, c = z + depth;
                if (ch == ' ' || ch == '~') continue;
                if (ch == 'X' && n < hatches.length) {
                    machine(world, a, b, c, hatches[n++].get(1));
                } else if (ch == 'I') world.setBlock(a, b, c, net.minecraft.init.Blocks.glass);
                else if (ch == 'G') world.setBlock(a, b, c, net.minecraft.init.Blocks.glowstone);
                else if (ch == 'T' || ch == 'N') {
                    var part = ch == 'T' ? GTNRItemList.TitaniumLithiumPraseodymiumCasing
                        : GTNRItemList.NitrobenzeneNitrogenCasing;
                    world.setBlock(
                        a,
                        b,
                        c,
                        part.getBlock(),
                        part.get(1)
                            .getItemDamage(),
                        3);
                } else world.setBlock(a, b, c, GregTechAPI.sBlockCasings2, ch == 'D' ? 13 : ch == 'B' ? 3 : 0, 3);
            }
        for (int i = 0; i <= 13; i++) controller.sockets()
            .setStackInSlot(i, new ItemStack(BlockLoader.lineModule, 1, i == 13 ? 2 : 3 + i));
        controller.fixAllIssues();
        controller.mMachine = controller.checkStructure(true, tile);
        if (!controller.mMachine) {
            var errors = new ArrayList<StructureError>();
            controller.clearHatches();
            controller.checkMachine(tile, null, errors);
            throw new AssertionError(
                "formation " + errors.stream()
                    .map(StructureError::getDisplayString)
                    .toList());
        }
        return controller;
    }

    private static BaseMetaTileEntity machine(World world, int x, int y, int z, ItemStack item) {
        world.setBlockToAir(x, y, z);
        world.setBlock(x, y, z, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, y, z);
        tile.setInitialValuesAsNBT(null, (short) item.getItemDamage());
        tile.setOwnerName("LineQA");
        tile.setOwnerUuid(new java.util.UUID(1L, 1L));
        tile.setFrontFacing(ForgeDirection.NORTH);
        tile.updateEntity();
        return tile;
    }

    private static void require(boolean ok, String text) {
        if (!ok) throw new AssertionError(text);
    }
}
