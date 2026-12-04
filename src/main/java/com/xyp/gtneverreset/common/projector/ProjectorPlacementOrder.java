package com.xyp.gtneverreset.common.projector;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFalling;

enum ProjectorPlacementOrder {

    SOLID,
    FALLING,
    CONTROLLER,
    FLUID;

    static ProjectorPlacementOrder of(Block block, boolean controller) {
        if (ProjectorFluids.fluidOf(block) != null) return FLUID;
        if (controller) return CONTROLLER;
        return block instanceof BlockFalling ? FALLING : SOLID;
    }
}
