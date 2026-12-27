package com.xyp.gtneverreset.common.projector;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.BlockFluidFinite;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.IFluidBlock;

import com.gtnewhorizon.gtnhlib.util.CoordinatePacker;
import com.xyp.gtneverreset.common.projector.ProjectorBuildSite.Cell;

import bartworks.common.loaders.FluidLoader;
import bartworks.common.tileentities.classic.TileEntityDimIDBridge;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;

final class ProjectorFluids {

    private ProjectorFluids() {}

    static boolean vatDisplay(Block block, World world, int x, int y, int z) {
        if (block != FluidLoader.bioFluidBlock || world.getBlock(x, y, z) != block) return false;
        TileEntity tile = world.getTileEntity(x, y, z);
        // Do not let an invalidated tile from a previous block authorize draining its replacement.
        return tile != null && !tile.isInvalid()
            && tile.getClass() == TileEntityDimIDBridge.class
            && tile.getWorldObj() == world
            && tile.xCoord == x
            && tile.yCoord == y
            && tile.zCoord == z;
    }

    static Fluid fluidOf(Block block) {
        if (block == Blocks.water || block == Blocks.flowing_water) return FluidRegistry.WATER;
        if (block == Blocks.lava || block == Blocks.flowing_lava) return FluidRegistry.LAVA;
        if (block instanceof IFluidBlock fluidBlock) return fluidBlock.getFluid();
        return block.getMaterial()
            .isLiquid() ? FluidRegistry.lookupFluidForBlock(block) : null;
    }

    static Block placementBlock(Block block) {
        if (block == Blocks.flowing_water) return Blocks.water;
        if (block == Blocks.flowing_lava) return Blocks.lava;
        return block;
    }

    static boolean sameBlock(Block first, Block second) {
        return placementBlock(first) == placementBlock(second);
    }

    static boolean rises(Fluid fluid) {
        return fluid != null && fluid.getDensity() < 0;
    }

    // Connected pools are independent. A missing wall invalidates its own pool before the first source is installed.
    static final class Pools {

        private final Long2ObjectOpenHashMap<Pool> at = new Long2ObjectOpenHashMap<>();
        private final LongArrayList pending = new LongArrayList();
        private int checked;

        void plan(Cell cell) {
            if (cell.block == FluidLoader.bioFluidBlock) return;
            long key = CoordinatePacker.pack(cell.x, cell.y, cell.z);
            if (at.containsKey(key)) return;
            Pool pool = new Pool(cell.fluid);
            for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
                Pool other = at
                    .get(CoordinatePacker.pack(cell.x + side.offsetX, cell.y + side.offsetY, cell.z + side.offsetZ));
                if (other != null && side.offsetY + cell.y >= 0 && side.offsetY + cell.y < 256)
                    pool = pool.join(other.root());
            }
            at.put(key, pool);
            pending.add(key);
        }

        boolean check(World world, long deadline) {
            while (checked < pending.size()) {
                if (System.nanoTime() >= deadline) return false;
                long key = pending.getLong(checked++);
                Pool pool = at.get(key)
                    .root();
                if (pool.open) continue;
                int x = CoordinatePacker.unpackX(key), y = CoordinatePacker.unpackY(key),
                    z = CoordinatePacker.unpackZ(key);
                pool.open = !sealed(world, pool.fluid, x, y, z, true);
            }
            return true;
        }

        boolean accepts(World world, Cell cell) {
            if (cell.block == FluidLoader.bioFluidBlock) return true;
            Pool pool = at.get(CoordinatePacker.pack(cell.x, cell.y, cell.z));
            if (pool == null || pool.root().open) return false;
            return sealed(world, cell.fluid, cell.x, cell.y, cell.z, false);
        }

        void failed(Cell cell) {
            Pool pool = at.get(CoordinatePacker.pack(cell.x, cell.y, cell.z));
            if (pool != null) pool.root().open = true;
        }

        private boolean sealed(World world, Fluid fluid, int x, int y, int z, boolean preview) {
            if (!ProjectorBuildSite.loaded(world, x, y, z)) return false;
            Fluid present = fluidOf(world.getBlock(x, y, z));
            if (present != null && present != fluid) return false;
            int sink = rises(fluid) ? 1 : -1;
            for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
                if (side.offsetY == -sink) continue;
                int bx = x + side.offsetX, by = y + side.offsetY, bz = z + side.offsetZ;
                if (!ProjectorBuildSite.loaded(world, bx, by, bz)) return false;
                if ((preview || side.offsetY == 0) && at.containsKey(CoordinatePacker.pack(bx, by, bz))) continue;
                Block wall = world.getBlock(bx, by, bz);
                Fluid adjacent = fluidOf(wall);
                if (adjacent != null) {
                    if (adjacent != fluid || world.getBlockMetadata(bx, by, bz)
                        != (wall instanceof BlockFluidFinite finite ? finite.getMaxRenderHeightMeta() : 0))
                        return false;
                } else if (!wall.getMaterial()
                    .blocksMovement() || wall.isReplaceable(world, bx, by, bz)) return false;
            }
            return true;
        }
    }

    private static final class Pool {

        private final Fluid fluid;
        private Pool parent = this;
        private int count = 1;
        private boolean open;

        private Pool(Fluid fluid) {
            this.fluid = fluid;
        }

        private Pool root() {
            Pool node = this;
            while (node.parent != node) {
                node.parent = node.parent.parent;
                node = node.parent;
            }
            return node;
        }

        private Pool join(Pool other) {
            if (this == other) return this;
            if (other.count > count) return other.join(this);
            other.parent = this;
            count += other.count;
            open |= other.open || other.fluid != fluid;
            return this;
        }
    }
}
