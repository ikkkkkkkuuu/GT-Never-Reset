package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidStack;

import com.gtnewhorizon.cropsnh.api.CropsNHCrops;
import com.gtnewhorizon.cropsnh.api.ICropCard;
import com.gtnewhorizon.cropsnh.farming.registries.CropRegistry;
import com.gtnewhorizon.cropsnh.farming.registries.MutationRegistry;
import com.gtnewhorizon.cropsnh.init.CropsNHFluids;
import com.xyp.gtneverreset.common.machine.multiblock.LargeCropBreeder;
import com.xyp.gtneverreset.common.machine.multiblock.crop.ArchivedSeedStats;
import com.xyp.gtneverreset.common.machine.multiblock.crop.CropBreedingPlanner;
import com.xyp.gtneverreset.compat.cropsnh.NetherStarFlowerCrop;
import com.xyp.gtneverreset.compat.cropsnh.SunnariumFlowerCrop;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gregtech.api.metatileentity.implementations.MTEHatchOutputBus;

@Mod(
    modid = "gtnrcroproutebench",
    name = "Crop route performance checks",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class CropRoutePerformanceChecks {

    private static final int WARMUP = 6, RUNS = 21, QUERIES = 32;
    private int ticks;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END || ++ticks != 40) return;
        var server = MinecraftServer.getServer();
        Path output = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            Files.writeString(output, "PASS\n" + run(server.worldServerForDimension(0)) + "\n");
        } catch (Throwable failure) {
            Files.writeString(output, "FAIL\n" + failure);
            failure.printStackTrace();
        } finally {
            server.initiateShutdown();
        }
    }

    private static String run(World world) throws Exception {
        var spawn = world.getSpawnPoint();
        int x = spawn.posX + 6, y = 245, z = spawn.posZ + 4;
        require(world.isAirBlock(x, y, z), "occupied crop breeder test position");
        world.setBlock(x, y, z, GregTechAPI.sBlockMachines, 0, 3);
        // The isolated world shuts down immediately after this measurement.
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, y, z);
        tile.setInitialValuesAsNBT(null, (short) GTNRMachineID.LargeCropBreeder.id);
        var machine = (LargeCropBreeder) tile.getMetaTileEntity();
        var netherStar = CropRegistry.instance.get(NetherStarFlowerCrop.ID);
        var sunnarium = CropRegistry.instance.get(SunnariumFlowerCrop.ID);
        require(netherStar != null && sunnarium != null, "registered flower species unavailable");
        List<String> targets = List.of(netherStar.getId(), sunnarium.getId());
        var saved = new NBTTagCompound();
        machine.saveNBTData(saved);
        var samples = new NBTTagList();
        for (ICropCard parent : List.of(CropsNHCrops.Withereed, CropsNHCrops.Blazereed, CropsNHCrops.Glowheat)) {
            var sample = ArchivedSeedStats.initial()
                .writeToNBT(new NBTTagCompound());
            sample.setString("id", parent.getId());
            samples.appendTag(sample);
        }
        saved.setTag("cropArchive", samples);
        saved.setInteger("cropActiveChance", 100);
        saved.setTag(
            "cropActiveSeed",
            netherStar.getSeedItem(ArchivedSeedStats.initial())
                .writeToNBT(new NBTTagCompound()));
        machine.loadNBTData(saved);
        long digest = verify(machine, targets, false);
        long[] batches = new long[RUNS];
        int totalSteps = 0;
        for (int run = -WARMUP; run < RUNS; run++) {
            int steps = 0;
            long start = System.nanoTime();
            for (int i = 0; i < QUERIES; i++) {
                machine.setTargetCrop(targets.get(i % targets.size()));
                steps += machine.getPlan().steps.size();
            }
            long nanos = System.nanoTime() - start;
            require(steps == QUERIES * 3 / 2, "incorrect count in timed target switches");
            if (run >= 0) {
                batches[run] = nanos;
                totalSteps += steps;
            }
        }
        // Complete the restored in-flight crop through the normal archive insertion path.
        var complete = LargeCropBreeder.class.getDeclaredMethod("outputAfterRecipe");
        complete.setAccessible(true);
        complete.invoke(machine);
        require(
            machine.getArchivedCrops()
                .contains(netherStar.getId()),
            "finished seed was not archived");
        long changedDigest = verify(machine, targets, true);
        require(changedDigest != digest, "archive insertion kept the old routes");
        machine.loadNBTData(saved);
        require(verify(machine, targets, false) == digest, "archive restore changed original routes");
        verifyBatch(world, saved, false);
        verifyBatch(world, saved, true);
        Arrays.sort(batches);
        return String.format(
            Locale.ROOT,
            "crop actual mutations=%d archived=%d targets=%s queriesPerBatch=%d batches=%d steps=%d medianUsPerQuery=%.3f p95BatchUsPerQuery=%.3f digest=%016x afterArchive=%016x restored=true",
            MutationRegistry.instance.getDeterministicMutations()
                .size(),
            samples.tagCount(),
            targets,
            QUERIES,
            RUNS,
            totalSteps,
            batches[RUNS / 2] / (1e3 * QUERIES),
            batches[(int) Math.ceil(RUNS * .95) - 1] / (1e3 * QUERIES),
            digest,
            changedDigest) + "\narchived seed batch checked: full, one empty slot, limited fertilizer, limited power, "
            + "16 parallels, native and custom bus";
    }

    private static void verifyBatch(World world, NBTTagCompound saved, boolean custom) {
        var machine = new BatchProbe();
        var tile = new BaseMetaTileEntity();
        tile.setWorldObj(world);
        tile.setMetaTileEntity(machine);
        machine.setBaseMetaTileEntity(tile);
        machine.loadNBTData(saved);
        machine.setTargetCrop(CropsNHCrops.Withereed.getId());
        var inputTile = new BaseMetaTileEntity();
        inputTile.setWorldObj(world);
        inputTile.setInitialValuesAsNBT(
            null,
            (short) ItemList.Hatch_Input_UV.get(1)
                .getItemDamage());
        var input = (MTEHatchInput) inputTile.getMetaTileEntity();
        machine.mInputHatches.add(input);
        var outputTile = new BaseMetaTileEntity();
        outputTile.setWorldObj(world);
        MTEHatchOutputBus output;
        if (custom) {
            output = new MTEHatchOutputBus("qa.custom.crop", 3, 16, new String[0], null) {};
            outputTile.setMetaTileEntity(output);
            output.setBaseMetaTileEntity(outputTile);
        } else {
            outputTile.setInitialValuesAsNBT(
                null,
                (short) ItemList.Hatch_Output_Bus_HV.get(1)
                    .getItemDamage());
            output = (MTEHatchOutputBus) outputTile.getMetaTileEntity();
        }
        machine.mOutputBusses.add(output);
        for (int slot = 0; slot < output.getSizeInventory(); slot++)
            output.setInventorySlotContents(slot, new ItemStack(Items.diamond, 64));
        machine.checkBatch(input, 16, 0);
        output.setInventorySlotContents(0, null);
        int perStack = CropsNHCrops.Withereed.getSeedItem(ArchivedSeedStats.initial())
            .getMaxStackSize();
        machine.checkBatch(input, 16, Math.min(16, perStack));
        for (int slot = 0; slot < output.getSizeInventory(); slot++) output.setInventorySlotContents(slot, null);
        machine.checkBatch(input, 0, 0);
        machine.checkBatch(input, 3, 3);
        machine.supply = 512 * 5;
        machine.checkBatch(input, 16, 5);
        machine.supply = 512 * 16;
        machine.checkBatch(input, 16, 16);
        require(machine.simulations == (custom ? 16 : 1), "unexpected fertilizer probes " + machine.simulations);
    }

    private static final class BatchProbe extends LargeCropBreeder {

        private int simulations;
        private long supply = 512 * 16;

        private BatchProbe() {
            super("qa.crop.batch");
        }

        @Override
        public long getMaxInputVoltage() {
            return Integer.MAX_VALUE;
        }

        @Override
        public long getMaxInputEu() {
            return supply;
        }

        @Override
        public int getMaxParallelRecipes() {
            return 16;
        }

        @Override
        public int depleteInputQuantity(FluidStack fluid, boolean simulate) {
            if (simulate) simulations++;
            return super.depleteInputQuantity(fluid, simulate);
        }

        private void checkBatch(MTEHatchInput hatch, int available, int expected) {
            int offered = 28800 * available + 137;
            hatch.setFillableStack(new FluidStack(CropsNHFluids.enrichedFertilizer, offered));
            simulations = 0;
            var result = checkProcessing();
            require(result.wasSuccessful() == (expected > 0), "batch result " + result + " expected " + expected);
            if (expected > 0) require(getCurrentParallel() == expected, "batch size " + getCurrentParallel());
            require(
                hatch.getFluid() != null && hatch.getFluid().amount == offered - 28800 * expected,
                "incorrect fertilizer consumption for " + expected);
        }
    }

    private static long verify(LargeCropBreeder machine, List<String> targets, boolean archivedIntermediate) {
        long digest = 1;
        for (int i = 0; i < targets.size(); i++) {
            String id = targets.get(i);
            machine.setTargetCrop(id);
            require(
                machine.isTargetValid() && machine.getTargetCrop()
                    .equals(id),
                "target selection failed " + id);
            CropBreedingPlanner.Plan plan = machine.getPlan();
            require(plan.steps.size() == i + (archivedIntermediate ? 0 : 1), "wrong step count for " + id);
            require(plan.reachable.contains(id) == (!archivedIntermediate || i != 0), "wrong reachability for " + id);
            var available = new HashSet<>(machine.getArchivedCrops());
            for (String reachable : plan.reachable) digest = 31 * digest + reachable.hashCode();
            for (var mutation : plan.steps) {
                for (var parent : mutation.getParents()) {
                    require(available.contains(parent.getId()), "route misses parent " + parent.getId());
                    digest = 31 * digest + parent.getId()
                        .hashCode();
                }
                String result = mutation.getOutput()
                    .getId();
                require(available.add(result), "duplicate route step " + result);
                digest = 31 * digest + result.hashCode();
            }
            require(available.contains(id), "route failed to produce target " + id);
        }
        return digest;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
