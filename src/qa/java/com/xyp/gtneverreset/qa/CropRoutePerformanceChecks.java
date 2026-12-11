package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;

import com.gtnewhorizon.cropsnh.api.CropsNHCrops;
import com.gtnewhorizon.cropsnh.api.ICropCard;
import com.gtnewhorizon.cropsnh.farming.registries.CropRegistry;
import com.gtnewhorizon.cropsnh.farming.registries.MutationRegistry;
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
import gregtech.api.metatileentity.BaseMetaTileEntity;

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
            changedDigest);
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
