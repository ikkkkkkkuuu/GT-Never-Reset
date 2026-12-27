package com.xyp.gtneverreset.common.projector;

import java.util.Map;
import java.util.TreeMap;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.xyp.gtneverreset.common.projector.ProjectorStructure.Choice;
import com.xyp.gtneverreset.compat.forestry.AlvearyAdapter;
import com.xyp.gtneverreset.compat.forestry.AlvearyAdapter.Match;

public final class ProjectorAlveary {

    static final ExtendedFacing FACING = ExtendedFacing.of(ForgeDirection.NORTH);
    private static final int MODULES = 0, ROOF = 1;
    private static final int SIDE = 3, LAYER = SIDE * SIDE, BODY = 3 * LAYER, SIZE = BODY + LAYER;

    private ProjectorAlveary() {}

    public static Choice roof() {
        return Palette.SLAB;
    }

    public static void chooseRoof(ProjectorPlan plan, String key) {
        if (!ProjectorMachines.isAlveary(plan.machine) || roof().find(key) == null) return;
        plan.chooseBlock(roof(), key);
        for (int index = BODY; index < SIZE; index++) plan.cellChoices.remove(relativeKey(index));
    }

    static void prepare(ProjectorSimulation simulation) {
        Preview view = new Preview();
        simulation.world = view;
        simulation.canonical = FACING;
        simulation.choices.add(Palette.MODULE);
        simulation.choices.add(Palette.SLAB);
        for (int i = 0; i < SIZE; i++) {
            Integer group = groupAt(i);
            ItemStack item = Palette.MODULE.base();
            if (group != null) {
                Choice choice = simulation.choices.get(group);
                String selected = simulation.settings.cellChoices()
                    .getOrDefault(
                        relativeKey(i),
                        simulation.settings.choices()
                            .get(choice.key()));
                item = selected == null ? choice.base() : choice.find(selected);
                if (item == null) throw new IllegalArgumentException("Invalid alveary component");
            }
            view.put(i, item);
        }
        simulation.checked = true;
        simulation.formed = view.positions.size() == SIZE;
    }

    static boolean read(ProjectorPlan plan, int id, Match match) {
        Map<Long, String> edits = new TreeMap<>();
        ItemStack first = match.roofs()
            .get(0);
        boolean uniformRoof = match.roofs()
            .stream()
            .allMatch(first::isItemEqual);
        String slab = ProjectorPlan.blockKey(uniformRoof ? first : Palette.SLAB.base());
        for (int i = 0; i < SIZE; i++) {
            ItemStack stack = i < BODY ? match.components()
                .get(i)
                : match.roofs()
                    .get(i - BODY);
            if (i >= BODY && uniformRoof) continue;
            Choice choice = i < BODY ? Palette.MODULE : Palette.SLAB;
            if (!stack.isItemEqual(choice.base())) edits.put(relativeKey(i), ProjectorPlan.blockKey(stack));
        }
        if (plan.hasMachine()) return plan.machine == id && plan.cellChoices.equals(edits)
            && plan.chosenBlock(roof())
                .equals(slab);
        plan.selectMachine(id);
        plan.facing = FACING;
        plan.chooseBlock(roof(), slab);
        plan.cellChoices.putAll(edits);
        return true;
    }

    private static Integer groupAt(int index) {
        if (index >= BODY) return ROOF;
        if (AlvearyAdapter.moduleSlot(x(index), y(index), z(index))) return MODULES;
        return null;
    }

    private static int x(int index) {
        return index % SIDE - 1;
    }

    private static int y(int index) {
        return index / LAYER - 1;
    }

    private static int z(int index) {
        return index % LAYER / SIDE - 1;
    }

    private static long relativeKey(int index) {
        int[] abc = new int[3];
        FACING.getOffsetABC(new int[] { x(index), y(index), z(index) }, abc);
        return ProjectorPlan.pack(abc[0], abc[1], abc[2]);
    }

    static boolean canBuild(EntityPlayerMP player, ProjectorBuildSite site) {
        int[][] bounds = new int[site.copies()][6];
        for (int i = 0; i < bounds.length; i++) site.copyBounds(i, bounds[i]);
        World world = player.worldObj;
        for (int[] hive : bounds) {
            int cx = hive[0] + 1, cy = hive[1] + 1, cz = hive[2] + 1;
            if (cy < 1 || cy + 2 >= world.getHeight()) return obstructed(player, cx, cy, cz);
            // Forestry can join adjacent bodies. The entrance layer also requires a transparent outer ring.
            for (int[] other : bounds) {
                if (hive == other) continue;
                int dx = Math.abs(other[0] - hive[0]), dy = Math.abs(other[1] - hive[1]),
                    dz = Math.abs(other[2] - hive[2]);
                if (dy < 3 && dx < 4 && dz < 4 || dy == 3 && dx < 3 && dz < 3) return obstructed(player, cx, cy, cz);
            }
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    int x = cx + dx, z = cz + dz;
                    if (!ProjectorBuildSite.loaded(world, x, cy + 1, z)) return obstructed(player, x, cy + 1, z);
                    if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
                        if (world.getBlock(x, cy + 1, z)
                            .isOpaqueCube()) return obstructed(player, x, cy + 1, z);
                        if (Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
                        for (int y = cy - 1; y <= cy + 1; y++) {
                            if (AlvearyAdapter.component(world.getTileEntity(x, y, z)))
                                return obstructed(player, x, y, z);
                        }
                    } else {
                        if (cy > 1 && AlvearyAdapter.component(world.getTileEntity(x, cy - 2, z)))
                            return obstructed(player, x, cy - 2, z);
                        if (AlvearyAdapter.component(world.getTileEntity(x, cy + 2, z)))
                            return obstructed(player, x, cy + 2, z);
                    }
                }
            }
        }
        return true;
    }

    static boolean touchesOtherHive(World world, ProjectorPlan plan, ProjectorBuildSite site,
        ProjectorBuildSite.Cell cell) {
        // Another build may have placed a neighboring part since the initial site check.
        var copy = site.placement(cell.copy);
        int dx = cell.x - plan.x - copy.x(), dy = cell.y - plan.y - copy.y(), dz = cell.z - plan.z - copy.z();
        if (dy == 2) return false;
        return dx != 0 && blockedNeighbor(world, cell.x + dx, cell.y, cell.z)
            || dy != 0 && cell.y + dy >= 0 && blockedNeighbor(world, cell.x, cell.y + dy, cell.z)
            || dz != 0 && blockedNeighbor(world, cell.x, cell.y, cell.z + dz);
    }

    private static boolean blockedNeighbor(World world, int x, int y, int z) {
        return !ProjectorBuildSite.loaded(world, x, y, z) || AlvearyAdapter.component(world.getTileEntity(x, y, z));
    }

    private static boolean obstructed(EntityPlayerMP player, int x, int y, int z) {
        // #tr gtneverreset.projector.build.alveary_obstructed
        // # Check alveary spacing and entrance clearance at %s, %s, %s.
        // # zh_CN 请检查 %s, %s, %s 附近的蜂箱组间距及顶层通风空间。
        player.addChatMessage(new ChatComponentTranslation("gtneverreset.projector.build.alveary_obstructed", x, y, z));
        return false;
    }

    private static final class Palette {

        static final Choice MODULE = Choice
            .of(AlvearyAdapter.plain(), AlvearyAdapter.components(), false, null, new int[0]);
        static final Choice SLAB = Choice
            .of(new ItemStack(Blocks.wooden_slab), AlvearyAdapter.roofs(), false, null, new int[0]);
    }

    // Installing a Forestry tile in a real chunk registers the preview world with the global multiblock tracker.
    // Keep the render tiles detached and expose only their block view to the projector.
    static final class Preview extends ProjectorSimulationWorld {

        private final Block[] blocks = new Block[SIZE];
        private final int[] metas = new int[SIZE];
        private final TileEntity[] tiles = new TileEntity[SIZE];

        private void put(int i, ItemStack item) {
            Block block = Block.getBlockFromItem(item.getItem());
            int meta = item.getItemDamage();
            int x = x(i), y = controllerHeight + y(i), z = z(i);
            blocks[i] = block;
            metas[i] = meta;
            positions.add(ProjectorPlan.pack(x, y, z));
            if (i < BODY && meta != 0) {
                TileEntity tile = block.createTileEntity(this, meta);
                tile.setWorldObj(this);
                tile.xCoord = x;
                tile.yCoord = y;
                tile.zCoord = z;
                tiles[i] = tile;
            }
        }

        private int index(int x, int y, int z) {
            int dy = y - controllerHeight;
            if (x < -1 || x > 1 || z < -1 || z > 1 || dy < -1 || dy > 2) return -1;
            return (dy + 1) * LAYER + (z + 1) * SIDE + x + 1;
        }

        Integer choiceAt(int x, int y, int z) {
            return groupAt(index(x, y, z));
        }

        @Override
        public Block getBlock(int x, int y, int z) {
            int i = index(x, y, z);
            return i < 0 || blocks == null || blocks[i] == null ? Blocks.air : blocks[i];
        }

        @Override
        public int getBlockMetadata(int x, int y, int z) {
            int i = index(x, y, z);
            return i < 0 || metas == null ? 0 : metas[i];
        }

        @Override
        public TileEntity getTileEntity(int x, int y, int z) {
            int i = index(x, y, z);
            return i < 0 || tiles == null ? null : tiles[i];
        }
    }
}
