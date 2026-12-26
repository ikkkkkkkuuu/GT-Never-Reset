package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntityNote;

import com.gtnewhorizon.structurelib.alignment.constructable.IMultiblockInfoContainer;
import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureUtility;
import com.xyp.gtneverreset.common.projector.ProjectorMachines;
import com.xyp.gtneverreset.common.projector.ProjectorPlan;
import com.xyp.gtneverreset.common.projector.ProjectorSimulation;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@Mod(
    modid = "gtnrprojectorsimulationqa",
    name = "Projector simulation checks",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class ProjectorSimulationChecks {

    @Mod.EventHandler
    public void register(FMLInitializationEvent event) {
        IMultiblockInfoContainer.registerTileClass(TileEntityNote.class, new Fixture());
    }

    @Mod.EventHandler
    public void ready(FMLServerStartedEvent event) throws Exception {
        Path result = Path.of(System.getProperty("gtnr.projector.server.result"));
        try {
            ProjectorPlan draft = new ProjectorPlan();
            int fixture = ProjectorMachines.supportedIdOf(new ItemStack(Blocks.noteblock));
            require(fixture > 0, "missing external test anchor");
            draft.selectMachine(fixture);
            var simulation = new ProjectorSimulation(draft.settings(), 1024);
            int slices = 0;
            while (!simulation.step(3_000_000L)) require(++slices < 20000, "no progress");
            var shape = simulation.result();
            System.out.println(
                "GTNR large simulation: cells=" + shape.size
                    + " y="
                    + shape.originY
                    + " slices="
                    + slices
                    + " rounds="
                    + shape.rounds
                    + " limit="
                    + shape.limit
                    + " failure="
                    + shape.failure);
            require(
                shape.failure.isEmpty() && shape.limit.isEmpty() && shape.size == Fixture.TOTAL,
                "incomplete large structure");
            require(shape.originY != 128 && shape.indexOf(0, 0, 0) >= 0, "simulation height did not move");
            require(
                shape.materials.stream()
                    .mapToInt(m -> m.count())
                    .sum() == Fixture.TOTAL,
                "lost material count");
            var seen = new java.util.HashSet<Integer>();
            int runs = 0;
            for (int id : ProjectorMachines.supported()) {
                if (id == fixture) continue;
                require(seen.add(id), "duplicate id " + id);
                require(ProjectorMachines.supportedIdOf(ProjectorMachines.stackOf(id)) == id, "catalog mismatch " + id);
                draft.selectMachine(id);
                var baseline = ProjectorSimulation.run(draft.settings());
                if (baseline.size < 128 || !baseline.failure.isEmpty() || !baseline.limit.isEmpty()) continue;
                var stepped = new ProjectorSimulation(draft.settings(), 256);
                while (!stepped.step(8_000_000L)) {}
                var actual = stepped.result();
                require(
                    actual.size == baseline.size && actual.emptyCells.length == baseline.emptyCells.length
                        && actual.hatchSlots.size() == baseline.hatchSlots.size()
                        && actual.choices.size() == baseline.choices.size()
                        && Arrays.equals(actual.a, baseline.a)
                        && Arrays.equals(actual.b, baseline.b)
                        && Arrays.equals(actual.c, baseline.c)
                        && Arrays.equals(actual.blocks, baseline.blocks),
                    "stepped simulation changed machine " + id + " sizes=" + baseline.size + "/" + actual.size);
                runs++;
            }
            require(runs > 0, "no multi-round templates");
            System.out.println("GTNR catalog: " + seen.size() + " entries, " + runs + " large templates agree");
            Files.writeString(result, "PASS");
        } catch (Throwable error) {
            Files.writeString(result, "FAIL " + error);
            throw error;
        } finally {
            MinecraftServer.getServer()
                .initiateShutdown();
        }
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    // Synthetic dimensions exercise both the old 250k boundary and a controller near one end.
    private static final class Fixture implements IMultiblockInfoContainer<TileEntityNote> {

        static final int HEIGHT = 200, WIDTH = 50, DEPTH = 26, TOTAL = HEIGHT * WIDTH * DEPTH;
        private final IStructureDefinition<TileEntityNote> definition;

        Fixture() {
            String[][] layers = new String[DEPTH][HEIGHT];
            for (String[] rows : layers) Arrays.fill(rows, "x".repeat(WIDTH));
            layers[0][0] = "~" + "x".repeat(WIDTH - 1);
            definition = IStructureDefinition.<TileEntityNote>builder()
                .addShape("volume", layers)
                .addElement('x', StructureUtility.ofBlock(Blocks.stone, 0))
                .build();
        }

        @Override
        public void construct(ItemStack trigger, boolean hints, TileEntityNote tile, ExtendedFacing facing) {
            tile.getWorldObj()
                .setBlock(tile.xCoord, tile.yCoord, tile.zCoord, Blocks.noteblock, 0, 2);
        }

        @Override
        public int survivalConstruct(ItemStack trigger, int budget, ISurvivalBuildEnvironment env, TileEntityNote tile,
            ExtendedFacing facing) {
            return definition.survivalBuild(
                tile,
                trigger,
                "volume",
                tile.getWorldObj(),
                facing,
                tile.xCoord,
                tile.yCoord,
                tile.zCoord,
                0,
                0,
                0,
                budget,
                env,
                false);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public String[] getDescription(ItemStack stack) {
            return new String[0];
        }
    }
}
