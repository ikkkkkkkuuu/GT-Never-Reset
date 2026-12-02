package com.xyp.gtneverreset.mixins.late.gregtech;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.xyp.gtneverreset.common.machine.multiblock.QuantumComputer;
import com.xyp.gtneverreset.common.machine.multiblock.SingularityDataHub;

import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.common.blocks.BlockMachines;

@Mixin(BlockMachines.class)
public abstract class MachineStorageHarvestMixin {

    @Inject(method = "harvestBlock", at = @At("HEAD"))
    private void gtnr$prepareMachineStorageDrop(World world, EntityPlayer player, int x, int y, int z, int metadata,
        CallbackInfo callback) {
        if (world.isRemote || !(world.getTileEntity(x, y, z) instanceof IGregTechTileEntity tile)) return;
        if (tile.getMetaTileEntity() instanceof QuantumComputer computer) computer.prepareCPUPickup();
        else if (tile.getMetaTileEntity() instanceof SingularityDataHub vault) vault.prepareStoragePickup();
    }
}
