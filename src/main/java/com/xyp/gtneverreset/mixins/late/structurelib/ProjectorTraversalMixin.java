package com.xyp.gtneverreset.mixins.late.structurelib;

import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.gtnewhorizon.structurelib.structure.IStructureElement;
import com.gtnewhorizon.structurelib.structure.IStructureWalker;
import com.gtnewhorizon.structurelib.structure.StructureUtility;
import com.xyp.gtneverreset.common.projector.ProjectorSimulationWorld;

@Mixin(value = StructureUtility.class, remap = false)
public abstract class ProjectorTraversalMixin {

    @Inject(method = "iterateV2", at = @At("HEAD"), cancellable = true, require = 1)
    private static <T> void gtneverreset$continueSimulation(IStructureElement<T>[] piece, World world,
        ExtendedFacing facing, int x, int y, int z, int a, int b, int c, IStructureWalker<T> walker, String purpose,
        CallbackInfoReturnable<Boolean> result) {
        if (world instanceof ProjectorSimulationWorld scratch && scratch.traversal != null
            && piece.length >= 128
            && "survivalBuild".equals(purpose)) {
            result.setReturnValue(scratch.traversal.continuePiece(piece, facing, x, y, z, a, b, c, walker));
        }
    }
}
