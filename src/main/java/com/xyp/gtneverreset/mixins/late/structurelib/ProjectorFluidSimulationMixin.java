package com.xyp.gtneverreset.mixins.late.structurelib;

import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.gtnewhorizon.structurelib.structure.AutoPlaceEnvironment;
import com.gtnewhorizon.structurelib.structure.IStructureElement;
import com.gtnewhorizon.structurelib.structure.IStructureElement.PlaceResult;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xyp.gtneverreset.common.projector.ProjectorSimulationWorld;

@Mixin(targets = "com.gtnewhorizon.structurelib.structure.SurvivalBuildStructureWalker", remap = false)
public abstract class ProjectorFluidSimulationMixin {

    @WrapOperation(
        method = "visit",
        at = @At(
            value = "INVOKE",
            target = "Lcom/gtnewhorizon/structurelib/structure/IStructureElement;survivalPlaceBlock(Ljava/lang/Object;Lnet/minecraft/world/World;IIILnet/minecraft/item/ItemStack;Lcom/gtnewhorizon/structurelib/structure/AutoPlaceEnvironment;)Lcom/gtnewhorizon/structurelib/structure/IStructureElement$PlaceResult;"))
    private PlaceResult gtneverreset$simulateItemlessFluids(IStructureElement<Object> element, Object machine,
        World world, int x, int y, int z, ItemStack trigger, AutoPlaceEnvironment environment,
        Operation<PlaceResult> original) {
        if (!(world instanceof ProjectorSimulationWorld simulation))
            return original.call(element, machine, world, x, y, z, trigger, environment);
        PlaceResult result;
        try {
            result = original.call(element, machine, world, x, y, z, trigger, environment);
        } catch (IllegalArgumentException invalidItem) {
            // StructureLib's standard block placement throws for fluid blocks without an ItemBlock.
            if (simulation.tryPlaceFluid(element, machine, x, y, z, trigger)) return PlaceResult.ACCEPT;
            throw invalidItem;
        }
        if ((result == PlaceResult.REJECT || result == PlaceResult.REJECT_CONTINUE)
            && simulation.tryPlaceFluid(element, machine, x, y, z, trigger)) return PlaceResult.ACCEPT;
        return result;
    }
}
