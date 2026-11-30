package com.xyp.gtneverreset.mixins.late.matterManipulator;

import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.recursive_pineapple.matter_manipulator.common.building.BlockSpec;
import com.recursive_pineapple.matter_manipulator.common.building.PendingMove;
import com.xyp.gtneverreset.loader.BlockLoader;

@Mixin(value = PendingMove.class, remap = false)
public abstract class MixinPendingMoveLifeGeneratorCell {

    @WrapOperation(
        method = "tryPlaceBlocks",
        at = @At(
            value = "INVOKE",
            target = "Lcom/recursive_pineapple/matter_manipulator/common/building/BlockSpec;fromBlock(Lcom/recursive_pineapple/matter_manipulator/common/building/BlockSpec;Lnet/minecraft/world/World;III)Lcom/recursive_pineapple/matter_manipulator/common/building/BlockSpec;",
            ordinal = 0))
    private BlockSpec gtnr$removeMovedCell(BlockSpec spec, World world, int x, int y, int z,
        Operation<BlockSpec> original) {
        if (!world.isRemote && world.blockExists(x, y, z) && world.getBlock(x, y, z) == BlockLoader.lifeGeneratorCell) {
            world.setBlockToAir(x, y, z);
        }
        return original.call(spec, world, x, y, z);
    }
}
