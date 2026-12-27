package com.xyp.gtneverreset.qa;

import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.UUID;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTSizeTracker;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.common.block.blocks.BlockLineModule;
import com.xyp.gtneverreset.common.crafting.line.LineHardware;
import com.xyp.gtneverreset.common.crafting.line.LineMaterial;
import com.xyp.gtneverreset.common.crafting.line.LinePlan;
import com.xyp.gtneverreset.common.crafting.line.LineRecipe;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadFillBudget;
import com.xyp.gtneverreset.common.machine.multiblock.ProductionLineController;
import com.xyp.gtneverreset.common.me.ProductionLinePattern;
import com.xyp.gtneverreset.loader.BlockLoader;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import appeng.api.AEApi;
import appeng.api.implementations.ICraftingPatternItem;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.MetaTileEntityIDs;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.GTRecipe;
import gregtech.common.misc.WirelessNetworkManager;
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
            var controller = place(world, 0, 90, 0, true);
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
                plan.energy.longValueExact() == 103_547_160 && plan.workTicks == 10_653 && plan.peak == 9720,
                "accounting " + plan.energy + " " + plan.workTicks + " " + plan.peak);
            require(plan.inputs.size() == 7 && plan.outputs.size() == 2, "net bill");
            require(
                plan.move(0, 2).inputs.equals(plan.inputs) && plan.move(0, 2).outputs.equals(plan.outputs),
                "cycle cancellation");
            verifyBoxCode(controller.hardware(), plan);
            verifyExpectedYields();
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
            // Older controllers had the core at 13 and no power socket.
            tag.getCompoundTag("lineModules")
                .setInteger("Size", 14);
            var copy = (ProductionLineController) machine(world, siteX(1), 90, 0, GTNRItemList.ProductionLine.get(1))
                .getMetaTileEntity();
            copy.loadNBTData(tag);
            require(
                copy.sockets()
                    .getSlots() == 15
                    && copy.sockets()
                        .getStackInSlot(13)
                        .getItemDamage() == 2
                    && copy.sockets()
                        .getStackInSlot(14) == null,
                "legacy core and empty power socket");
            require(copy.locked(0) && copy.plan(0).inputs.equals(plan.inputs), "reload");
            ItemStack pattern = ProductionLinePattern.encode(plan);
            var details = ((ICraftingPatternItem) pattern.getItem()).getPatternForItem(pattern, world);
            require(details != null && ProductionLinePattern.matches(details, plan), "AE fluid round trip");
            require(!new LineHardware(1, 0).accepts(plan), "module check");
            require(new LineHardware(1, 1).accepts(plan), "chemistry");
            var tile = controller.getBaseMetaTileEntity();
            verifyCapacity(controller, plan);
            controller.sockets()
                .setStackInSlot(13, new ItemStack(BlockLoader.lineModule, 1, 0));
            require(
                controller.checkStructure(true, tile) && controller.hardware()
                    .runLimit() == 160 && controller.getTotalRecipeThreads() == 4,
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
            verifyPower(world, plan);
            var balanced = plan;
            var failures = new ArrayList<Throwable>();
            for (Runnable check : new Runnable[] { ProductionLineRecipeChecks::run,
                ProductionLineResearchChecks::verify, () -> verifyFourPlans(world, balanced),
                () -> ProductionLinePresetChecks.run(world), () -> verifyPattern((WorldServer) world, balanced) }) {
                try {
                    check.run();
                } catch (AssertionError | RuntimeException | LinkageError error) {
                    failures.add(error);
                }
            }
            if (!failures.isEmpty()) {
                var failure = new AssertionError("Production line QA failures: " + failures.size());
                failures.forEach(failure::addSuppressed);
                throw failure;
            }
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

    private static void verifyBoxCode(LineHardware hardware, LinePlan plan) throws Exception {
        String code = plan.exportBoxCode();
        require(code.startsWith("H4sI"), "Box code format");
        var decoded = LinePlan.importCode(code, hardware);
        require(
            decoded != null && decoded.exportCode()
                .equals(plan.exportCode()),
            "Box round trip");
        var snapshot = CompressedStreamTools.func_152457_a(
            Base64.getDecoder()
                .decode(code),
            new NBTSizeTracker(1024 * 1024));
        var first = snapshot.getCompoundTag("Routing1");
        require(
            snapshot.getInteger("TotalRouting") == 3 && first.getCompoundTag("machine")
                .hasKey("modID"),
            "Box snapshot");
        first.setInteger("Time", 1);
        first.setLong("Voltage", 1);
        first.setInteger("OutputChance1", 1);
        var checked = LinePlan.importCode(
            Base64.getEncoder()
                .encodeToString(CompressedStreamTools.compress(snapshot)),
            hardware);
        require(
            checked != null && checked.energy.equals(plan.energy) && checked.outputs.equals(plan.outputs),
            "snapshot cost must not override server");
        first.getCompoundTag("OutputItem1")
            .setString("modID", "missing");
        require(
            LinePlan.importCode(
                Base64.getEncoder()
                    .encodeToString(CompressedStreamTools.compress(snapshot)),
                hardware) == null && LinePlan.importCode("H4sIAAAA", hardware) == null,
            "invalid Box code");
    }

    private static void verifyCapacity(ProductionLineController controller, LinePlan plan) {
        var sockets = controller.sockets();
        var tierOne = sockets.getStackInSlot(LineHardware.CAPACITY);
        require(
            tierOne.getItemDamage() == 15 && controller.hardware()
                .stepLimit() == 128
                && controller.hardware()
                    .runLimit() == 1_280_000,
            "capacity I");
        var previous = controller.hardware();
        sockets.setStackInSlot(LineHardware.CAPACITY, null);
        require(
            controller.hardware()
                .stepLimit() == 128
                && controller.hardware()
                    .runLimit() == 128_000,
            "base limits");
        sockets.setStackInSlot(LineHardware.CAPACITY, new ItemStack(BlockLoader.lineModule, 1, 28));
        require(controller.checkStructure(true, controller.getBaseMetaTileEntity()), "capacity II structure");
        var frame = controller.hardware();
        require(frame.stepLimit() == 999 && frame.runLimit() == 99_900_000, "capacity II");

        var entry = plan.save()
            .getCompoundTagAt(0);
        entry.setInteger("runs", 100_000);
        var steps = new NBTTagList();
        for (int i = 0; i < 999; i++) steps.appendTag(entry.copy());
        var full = LinePlan.load(steps);
        require(full != null && full.runs == 99_900_000 && frame.accepts(full), "maximum batch");
        String code = full.exportCode();
        var decoded = LinePlan.importCode(code, frame);
        require(
            decoded != null && decoded.steps.size() == 999
                && decoded.runs == 99_900_000
                && decoded.exportCode()
                    .equals(code)
                && decoded.energy.equals(full.energy),
            "maximum code round trip");
        require(
            LinePlan.importCode(code, previous) == null && full.edit(0, 100_001) == null
                && full.rescale(1, frame.runLimit()) == null,
            "run overflow");
        var balanced = full.rescale(0, frame.runLimit());
        require(
            balanced != null && balanced.runs == 999
                && balanced.steps.size() == 999
                && balanced.rescale(0, 998) == null,
            "balance at step limit");
        require(
            balanced.append(
                plan.steps.get(0)
                    .recipe())
                == null,
            "step overflow");
        var excess = balanced.save();
        excess.appendTag(entry);
        require(LinePlan.load(excess) == null, "excessive saved steps");

        sockets.setStackInSlot(ProductionLineController.POWER, new ItemStack(BlockLoader.lineModule, 1, 30));
        var rate = controller.hardware()
            .rate(full, 0);
        require(rate != null && rate.eut() == 0 && rate.ticks() > 10, "large wireless batch");
        long ticks = full.workTicks;
        require(
            BigInteger.valueOf(rate.ticks())
                .pow(5)
                .longValueExact() <= ticks
                && BigInteger.valueOf(rate.ticks() + 1)
                    .pow(5)
                    .longValueExact() > ticks,
            "wireless fifth root");
        sockets.setStackInSlot(ProductionLineController.POWER, null);
    }

    private static void verifyExpectedYields() {
        var pool = RecipeMaps.centrifugeRecipes;
        for (GTRecipe candidate : pool.getAllRecipes()) {
            if (!LineRecipe.supported(pool, candidate)) continue;
            for (int index = 0; index < candidate.mOutputs.length; index++) {
                var stack = candidate.mOutputs[index];
                if (stack == null || stack.stackSize <= 0) continue;
                int chance = candidate.getOutputChance(index);
                if (chance <= 0 || chance >= 10000) continue;
                var material = LineMaterial.of(stack);
                if (Arrays.stream(candidate.mInputs)
                    .anyMatch(
                        s -> s != null && LineMaterial.of(s)
                            .inputKey()
                            .equals(material.inputKey())))
                    continue;
                if (Arrays.stream(candidate.mOutputs)
                    .filter(
                        s -> s != null && LineMaterial.of(s)
                            .equals(material))
                    .count() > 1) continue;
                long weight = (long) stack.stackSize * chance;
                if (weight % 10000 == 0) continue;
                var recipe = LineRecipe.resolve(pool.unlocalizedName, LineRecipe.key(candidate));
                var single = LinePlan.EMPTY.append(recipe);
                require(single.outputs.getOrDefault(material, 0L) == weight / 10000, "round down fractional item");
                var pooled = single.append(recipe)
                    .edit(1, 9999);
                require(pooled.outputs.get(material) == weight, "round after pooling across steps");
                var tagged = stack.copy();
                tagged.setTagCompound(new NBTTagCompound());
                tagged.stackTagCompound.setInteger("test", 1);
                require(
                    LineMaterial.of(tagged)
                        .inputKey()
                        .equals(material.inputKey()),
                    "match inputs independent of NBT");
                return;
            }
        }
        throw new AssertionError("No probabilistic centrifuge output");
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

    private static void supplyBatch(ProductionLineController controller, LinePlan plan) {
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
                // Preserve any inputs left by other batches.
                while (bus.mInventory[items] != null && bus.mInventory[items].stackSize > 0) items++;
                bus.mInventory[items++] = stack;
            }
        }
    }

    private static void verifyMixed(ProductionLineController controller, LinePlan plan) {
        supplyBatch(controller, plan);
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
        require(
            task.getOutputs()
                .flush(controller),
            "deliver mixed outputs");
        require(
            controller.mOutputHatches.get(0)
                .getFluid().amount == 3000,
            "fluid output hatch");
    }

    private static void verifyPower(World world, LinePlan plan) {
        var controller = place(world, siteX(2), 90, 0);
        var tile = (BaseMetaTileEntity) controller.getBaseMetaTileEntity();
        var sockets = controller.sockets();
        var laserModule = new ItemStack(BlockLoader.lineModule, 1, BlockLineModule.moduleMeta(LineHardware.POWER, 1));
        var wirelessModule = new ItemStack(
            BlockLoader.lineModule,
            1,
            BlockLineModule.moduleMeta(LineHardware.POWER, 2));
        require(laserModule.getItemDamage() == 29 && wirelessModule.getItemDamage() == 30, "power metadata");
        require(
            sockets.isItemValid(14, laserModule) && sockets.isItemValid(14, wirelessModule)
                && !sockets.isItemValid(13, laserModule)
                && !sockets.isItemValid(14, sockets.getStackInSlot(13))
                && !sockets.isItemValid(14, sockets.getStackInSlot(LineHardware.CAPACITY)),
            "power socket filter");

        var hatch = controller.mEnergyHatches.get(0)
            .getBaseMetaTileEntity();
        int x = hatch.getXCoord(), y = hatch.getYCoord(), z = hatch.getZCoord();
        machine(world, x, y, z, new ItemStack(GregTechAPI.sBlockMachines, 1, MetaTileEntityIDs.IV4AEnergyHatch.ID));
        sockets.setStackInSlot(ProductionLineController.CORE, new ItemStack(BlockLoader.lineModule, 1, 0));
        require(!controller.checkStructure(true, tile), "core I must reject a multi-amp hatch");
        sockets.setStackInSlot(ProductionLineController.CORE, new ItemStack(BlockLoader.lineModule, 1, 1));
        require(controller.checkStructure(true, tile), "core II accepts a multi-amp hatch");
        sockets.setStackInSlot(ProductionLineController.CORE, new ItemStack(BlockLoader.lineModule, 1, 2));
        machine(
            world,
            x,
            y,
            z,
            new ItemStack(GregTechAPI.sBlockMachines, 1, MetaTileEntityIDs.UV16384AtLaserTargetHatch.ID));
        require(!controller.checkStructure(true, tile), "laser without power module");
        sockets.setStackInSlot(ProductionLineController.POWER, laserModule);
        require(
            controller.checkStructure(true, tile) && controller.getExoticEnergyHatches()
                .size() == 1
                && controller.getMaxInputVoltage() > 0
                && !controller.hardware()
                    .wireless(),
            "laser power I");
        world.setBlock(x, y, z, GregTechAPI.sBlockCasings2, 0, 3);
        require(!controller.checkStructure(true, tile), "power I without energy hatch");
        sockets.setStackInSlot(ProductionLineController.POWER, wirelessModule);
        sockets.setStackInSlot(ProductionLineController.CORE, new ItemStack(BlockLoader.lineModule, 1, 1));
        require(!controller.checkStructure(true, tile), "power II on core II");
        sockets.setStackInSlot(ProductionLineController.CORE, new ItemStack(BlockLoader.lineModule, 1, 2));
        require(
            controller.checkStructure(true, tile) && controller.getExoticAndNormalEnergyHatchList()
                .isEmpty()
                && controller.hardware()
                    .wireless(),
            "wireless without energy hatch");

        var owner = UUID.randomUUID();
        tile.setOwnerUuid(owner);
        WirelessNetworkManager.strongCheckOrAddUser(owner);
        BigInteger original = WirelessNetworkManager.getUserEU(owner);
        try {
            verifyPrepayment(controller, tile, plan, owner);
        } finally {
            WirelessNetworkManager.setUserEU(owner, original);
        }
    }

    private static void verifyPrepayment(ProductionLineController controller, BaseMetaTileEntity tile, LinePlan plan,
        UUID owner) {
        require(controller.replace(0, plan) && controller.toggleLock(0), "wireless plan");
        var cost = controller.hardware()
            .wirelessCost(plan);
        require(cost.equals(BigInteger.valueOf(93_192_444)), "efficiency I wireless cost");
        var bus = controller.mInputBusses.get(0);
        WirelessNetworkManager.setUserEU(owner, cost);
        require(
            !controller.checkProcessing()
                .wasSuccessful() && WirelessNetworkManager.getUserEU(owner)
                    .equals(cost),
            "missing inputs charged wireless energy");
        supplyBatch(controller, plan);
        var shortfall = cost.subtract(BigInteger.ONE);
        WirelessNetworkManager.setUserEU(owner, shortfall);
        var failure = controller.checkProcessing();
        require(
            failure.getID()
                .equals(
                    CheckRecipeResultRegistry.insufficientStartupPower(cost)
                        .getID())
                && controller.getRecipeThreadTasks()
                    .isEmpty()
                && WirelessNetworkManager.getUserEU(owner)
                    .equals(shortfall),
            "insufficient wireless energy " + failure);
        // Only top up the network. A lost item or even one litre of fluid would prevent the next start.
        WirelessNetworkManager.setUserEU(owner, cost.multiply(BigInteger.TWO));
        controller.startRecipeProcessing();
        controller.setCheckRecipeResult(controller.checkProcessing());
        controller.endRecipeProcessing();
        require(
            controller.getCheckRecipeResult()
                .wasSuccessful()
                && controller.getRecipeThreadTasks()
                    .size() == 1
                && WirelessNetworkManager.getUserEU(owner)
                    .equals(cost),
            "single wireless prepayment");
        var task = controller.getRecipeThreadTasks()
            .get(0);
        require(task.getEUt() == 0 && task.getDuration() == 10, "wireless minimum duration");
        controller.mStartUpCheck = -1;
        controller.mUpdate = 1000;
        tile.enableWorking();
        tile.updateEntity();
        require(
            task.getProgress() == 1 && WirelessNetworkManager.getUserEU(owner)
                .equals(cost),
            "prepaid tick");

        var save = new NBTTagCompound();
        controller.saveNBTData(save);
        controller.loadNBTData(save);
        require(
            controller.checkStructure(true, tile) && controller.hardware()
                .wireless()
                && controller.getRecipeThreadTasks()
                    .size() == 1
                && controller.getRecipeThreadTasks()
                    .get(0)
                    .getProgress() == 1,
            "prepaid task reload");
        controller.mStartUpCheck = -1;
        controller.mUpdate = 1000;
        tile.enableWorking();
        for (int tick = 1; tick <= 10; tick++) tile.updateEntity();
        require(
            controller.getRecipeThreadTasks()
                .isEmpty() && controller.recipesDone == 1
                && WirelessNetworkManager.getUserEU(owner)
                    .equals(cost),
            "prepaid task charged again on reload");
        require(
            controller.mOutputHatches.get(0)
                .getFluid().amount == 3000 && Arrays.stream(controller.mOutputBusses.get(0).mInventory)
                    .filter(i -> i != null && i.isItemEqual(GTNRItemList.Zsm5Plate.get(1)))
                    .mapToInt(i -> i.stackSize)
                    .sum() == 1,
            "wireless delivery");

        // A failed extraction at the end of a GT input transaction must cancel the prepaid task.
        supplyBatch(controller, plan);
        controller.startRecipeProcessing();
        var beforeRollback = controller.checkProcessing();
        require(
            beforeRollback.wasSuccessful() && WirelessNetworkManager.getUserEU(owner)
                .signum() == 0,
            "prepayment before rollback " + beforeRollback
                + " "
                + WirelessNetworkManager.getUserEU(owner)
                + " "
                + Arrays.toString(bus.mInventory));
        controller.setCheckRecipeResult(CheckRecipeResultRegistry.NO_RECIPE);
        controller.endRecipeProcessing();
        require(
            controller.getRecipeThreadTasks()
                .isEmpty()
                && WirelessNetworkManager.getUserEU(owner)
                    .equals(cost),
            "cancelled startup refund");

        WirelessNetworkManager.setUserEU(owner, cost.multiply(BigInteger.TWO));
        for (int i = 1; i <= 2; i++) {
            supplyBatch(controller, plan);
            controller.startRecipeProcessing();
            controller.setCheckRecipeResult(controller.checkProcessing());
            controller.endRecipeProcessing();
            require(
                controller.getCheckRecipeResult()
                    .wasSuccessful()
                    && controller.getRecipeThreadTasks()
                        .size() == i
                    && WirelessNetworkManager.getUserEU(owner)
                        .equals(i == 1 ? cost : BigInteger.ZERO),
                "prepay per thread " + i);
        }
    }

    private static void verifyFourPlans(World world, LinePlan chemistry) {
        var step = LinePlan.EMPTY.append(
            chemistry.steps.get(0)
                .recipe());
        for (int core = 1; core <= 3; core++) {
            int perPlan = 1 << (2 * (core - 1));
            var machine = place(world, siteX(2 + core), 90, 0);
            var tile = (BaseMetaTileEntity) machine.getBaseMetaTileEntity();
            machine.sockets()
                .setStackInSlot(ProductionLineController.CORE, new ItemStack(BlockLoader.lineModule, 1, core - 1));
            require(
                machine.checkStructure(true, tile) && machine.getTotalRecipeThreads() == 4 * perPlan,
                "thread capacity " + core);
            for (int i = 0; i < 4; i++)
                require(machine.replace(i, step.edit(0, i + 1)) && machine.toggleLock(i), "lock line " + i);

            // Only line 1 has enough inputs. It cannot take any of the other lines' slots.
            for (int i = 0; i < perPlan; i++) {
                supplyBatch(machine, step);
                require(
                    machine.checkProcessing()
                        .wasSuccessful(),
                    "start line 1 on core " + core + ", batch " + i);
            }
            supplyBatch(machine, step);
            require(
                !machine.checkProcessing()
                    .wasSuccessful(),
                "per-line quota");
            supplyBatch(machine, step);
            for (int i = 0; i < 3 * perPlan; i++) {
                int slot = i % 3 + 1;
                if (i != 0) supplyBatch(machine, machine.plan(slot));
                require(
                    machine.checkProcessing()
                        .wasSuccessful(),
                    "core " + core + ", slot " + slot + ", batch " + i);
            }
            int[] active = new int[4];
            for (var task : machine.getRecipeThreadTasks()) {
                int slot = task.getStation();
                active[slot]++;
                require(
                    task.getOutputs()
                        .getItemAmount(GTNRItemList.AluminiumSulfateDust.get(1))
                        .intValueExact() == 17 * (slot + 1),
                    "line outputs " + slot);
            }
            for (int count : active) require(count == perPlan, "independent threads " + Arrays.toString(active));
            var saved = new NBTTagCompound();
            machine.saveNBTData(saved);
            machine.loadNBTData(saved);
            require(
                machine.getRecipeThreadTasks()
                    .size() == 4 * perPlan,
                "four lines after reload");
            require(machine.checkStructure(true, tile), "reload formation");
            machine.mStartUpCheck = -1;
            machine.mUpdate = 1000;
            var hatch = machine.mEnergyHatches.get(0);
            ((BaseMetaTileEntity) hatch.getBaseMetaTileEntity()).setStoredEU(hatch.maxEUStore());
            tile.enableWorking();
            tile.updateEntity();
            require(
                machine.getRecipeThreadTasks()
                    .stream()
                    .filter(task -> task.getProgress() == 1)
                    .count() == 4 * perPlan,
                "all threads advance on the same tick " + Arrays.toString(active));
            System.out.println("production line advancing batches per plan " + Arrays.toString(active));
        }
        var missing = place(world, siteX(6), 90, 0);
        for (int i = 0; i < 4; i++) {
            require(missing.replace(i, i == 0 ? chemistry : step) && missing.toggleLock(i), "missing material setup");
        }
        var tile = (BaseMetaTileEntity) missing.getBaseMetaTileEntity();
        var hatch = missing.mEnergyHatches.get(0);
        ((BaseMetaTileEntity) hatch.getBaseMetaTileEntity()).setStoredEU(hatch.maxEUStore());
        missing.mStartUpCheck = -1;
        missing.mUpdate = 1000;
        supplyBatch(missing, step.edit(0, 3));
        tile.enableWorking();
        for (int i = 0; i < 64 && missing.getRecipeThreadTasks()
            .size() < 3; i++) {
            RecipeThreadFillBudget.INSTANCE.onServerTick(new TickEvent.ServerTickEvent(TickEvent.Phase.START));
            tile.updateEntity();
        }
        require(
            missing.getRecipeThreadTasks()
                .size() == 3,
            "auto-start three supplied lines");
        for (int i = 0; i < 3; i++) require(
            missing.getRecipeThreadTasks()
                .get(i)
                .getStation() == i + 1,
            "skip starved line");
    }

    private static void verifyPattern(WorldServer world, LinePlan plan) {
        var selected = ProductionLinePattern.encode(plan, "1", "0", "LineQA");
        require(
            selected != null && "LineQA".equals(
                selected.getTagCompound()
                    .getString("author")),
            "pattern author");
        var details = ((ICraftingPatternItem) selected.getItem()).getPatternForItem(selected, world);
        require(
            ProductionLinePattern.matches(details, plan) && !ProductionLinePattern.matches(details, plan.move(0, 1))
                && ProductionLinePattern.selectedOutputs(plan, "1-1", "0")
                    .size() == 1
                && ProductionLinePattern.selectedOutputs(plan, "0", "1")
                    .size() == 1
                && ProductionLinePattern.encode(plan, "1,1", "", "") == null
                && ProductionLinePattern.encode(plan, "0", "0", "") == null,
            "pattern output selection");
        var machine = place(world, siteX(7), 90, 0);
        var tile = (BaseMetaTileEntity) machine.getBaseMetaTileEntity();
        var player = FakePlayerFactory.getMinecraft(world);
        player.setPosition(tile.getXCoord() + .5, tile.getYCoord() + 1, tile.getZCoord() - 1);
        tile.setOwnerUuid(player.getUniqueID());
        tile.setOwnerName(player.getCommandSenderName());
        tile.updateEntity();
        tile.updateEntity();
        require(tile.isUseableByPlayer(player) && machine.checkStructure(true, tile), "encoder access");
        require(machine.replace(0, plan) && machine.toggleLock(0), "pattern plan");
        var bus = machine.mInputBusses.get(0);
        require(!machine.writePattern(player, 0, "", ""), "empty bus");
        var blank = AEApi.instance()
            .definitions()
            .materials()
            .blankPattern()
            .maybeStack(1)
            .get();
        for (ItemStack item : new ItemStack[] { blank, selected }) {
            bus.mInventory[0] = item;
            require(
                !machine.writePattern(player, 0, "2", "0") && item.stackSize == 1,
                "invalid filter consumed pattern");
            require(
                machine.writePattern(player, 0, "0", "1"),
                "machine pattern write " + machine.getCheckRecipeResult());
            var task = machine.getRecipeThreadTasks()
                .get(0);
            require(task.getDuration() == 100 && task.getEUt() == 0 && task.getStation() == -1, "encoding duration");
            machine.mStartUpCheck = -1;
            machine.mUpdate = 1000;
            tile.enableWorking();
            for (int i = 0; i < 100; i++) tile.updateEntity();
            require(
                machine.getRecipeThreadTasks()
                    .isEmpty()
                    && Arrays.stream(machine.mOutputBusses.get(0).mInventory)
                        .anyMatch(
                            output -> output != null && output.getItem() instanceof ICraftingPatternItem pattern
                                && ProductionLinePattern.matches(pattern.getPatternForItem(output, world), plan)),
                "encoded output");
        }
    }

    private static int siteX(int index) {
        int width = MultiblockStructureLoader.load("production_line")[0][0].length();
        return index * Math.max(40, width + 2);
    }

    public static ProductionLineController place(World world, int x, int y, int z) {
        return place(world, x, y, z, false);
    }

    private static ProductionLineController place(World world, int x, int y, int z, boolean checkSupport) {
        return place(
            world,
            x,
            y,
            z,
            checkSupport,
            new ItemList[] { ItemList.Hatch_Input_Bus_IV, ItemList.Hatch_Output_Bus_IV, ItemList.Hatch_Energy_LuV,
                ItemList.Hatch_Maintenance, ItemList.Hatch_Input_IV, ItemList.Hatch_Output_IV, ItemList.Hatch_Input_IV,
                ItemList.Hatch_Input_IV, ItemList.Hatch_Input_IV });
    }

    static ProductionLineController placePreset(World world, int index) {
        var hatches = new ItemList[20];
        Arrays.fill(hatches, ItemList.Hatch_Input_MAX);
        hatches[0] = hatches[1] = ItemList.Hatch_Input_Bus_IV;
        hatches[2] = ItemList.Hatch_Maintenance;
        hatches[3] = ItemList.Hatch_Output_Bus_IV;
        hatches[4] = ItemList.Hatch_Output_IV;
        hatches[5] = ItemList.Hatch_Energy_LuV;
        return place(world, siteX(8 + index), 90, 0, false, hatches);
    }

    private static ProductionLineController place(World world, int x, int y, int z, boolean checkSupport,
        ItemList[] hatches) {
        var shape = MultiblockStructureLoader.load("production_line");
        int width = shape[0][0].length(), height = shape.length, depth = shape[0].length;
        ChunkCoordinates anchor = null;
        for (int row = 0; row < height; row++) {
            require(shape[row].length == depth, "inconsistent structure depth");
            for (int slice = 0; slice < depth; slice++) {
                String line = shape[row][slice];
                require(line.length() == width, "inconsistent structure width");
                int col = line.indexOf('~');
                if (col < 0) continue;
                require(anchor == null && col == line.lastIndexOf('~'), "multiple controller markers");
                anchor = new ChunkCoordinates(col, row, slice);
            }
        }
        require(anchor != null, "missing controller marker");
        int east = x + anchor.posX, top = y + anchor.posY, north = z - anchor.posZ;
        require(top < world.getHeight() && top - height + 1 >= 0, "structure outside world height");
        // Let neighboring chunks finish terrain decoration before the top of the test rig changes the height map.
        for (int cx = ((east - width + 1) >> 4) - 1; cx <= (east >> 4) + 1; cx++) {
            for (int cz = (north >> 4) - 1; cz <= ((north + depth - 1) >> 4) + 1; cz++)
                world.getChunkFromChunkCoords(cx, cz);
        }
        var tile = machine(world, x, y, z, GTNRItemList.ProductionLine.get(1));
        var controller = (ProductionLineController) tile.getMetaTileEntity();
        int n = 0, farthest = 0;
        ChunkCoordinates support = null;
        for (int row = 0; row < height; row++)
            for (int slice = 0; slice < depth; slice++) for (int col = 0; col < width; col++) {
                char ch = shape[row][slice].charAt(col);
                int a = east - col, b = top - row, c = north + slice;
                if (ch == ' ' || ch == '~') continue;
                if (checkSupport && "ABDTN".indexOf(ch) >= 0) {
                    int distance = (a - x) * (a - x) + (c - z) * (c - z);
                    if (distance > farthest) {
                        farthest = distance;
                        support = new ChunkCoordinates(a, b, c);
                    }
                }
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
        require(n == hatches.length, "not enough hatch positions for production line checks");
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
        if (checkSupport) {
            require(support != null, "missing remote frame support");
            int a = support.posX, b = support.posY, c = support.posZ;
            var block = world.getBlock(a, b, c);
            int meta = world.getBlockMetadata(a, b, c);
            require(world.setBlockToAir(a, b, c), "could not remove frame support " + support);
            try {
                require(!controller.checkStructure(true, tile), "formed with missing frame support " + support);
            } finally {
                world.setBlock(a, b, c, block, meta, 3);
            }
            require(controller.checkStructure(true, tile), "failed to reform after restoring " + support);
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
