package com.xyp.gtneverreset.common.projector;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.IFluidBlock;

final class ProjectorFluids {

    private ProjectorFluids() {}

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
}
