package com.xyp.gtneverreset.mixins.late.cropsnh;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

import com.gtnewhorizon.cropsnh.tileentity.multi.MTEIndustrialFarm;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.xyp.gtneverreset.common.machine.multiblock.MixedIndustrialFarmController;

import gregtech.api.metatileentity.implementations.MTEHatch.ConnectionType;

@Mixin(value = MTEIndustrialFarm.class, remap = false)
public abstract class MixinIndustrialFarmPower {

    private static final String FARM = "Lcom/gtnewhorizon/cropsnh/tileentity/multi/MTEIndustrialFarm;";
    private static final String ERROR = ":Lgregtech/api/structure/error/StructureError;";

    // Enter CropsNH's count, mixing and glass checks without changing the actual upgrade or overclock calculation.
    @ModifyExpressionValue(
        method = "checkMachine",
        slice = @Slice(
            from = @At(value = "FIELD", target = FARM + "SE_OCGAU_EXCLUSIVITY" + ERROR),
            to = @At(value = "FIELD", target = FARM + "SE_OCGAU_MULTI_AMP_EHATCH_COUNT" + ERROR)),
        at = @At(value = "FIELD", target = FARM + "overclockedGrowthAccelerationUnitCount:I"),
        require = 1,
        allow = 1)
    private int gtneverreset$checkMixedFarmEnergy(int upgrades) {
        return upgrades == 0 && (Object) this instanceof MixedIndustrialFarmController ? 1 : upgrades;
    }

    // Only bypass the exotic-input laser veto. The following glass check must still see the actual hatch.
    @ModifyExpressionValue(
        method = "checkMachine",
        slice = @Slice(
            from = @At(value = "FIELD", target = FARM + "SE_EHATCH_TYPE_NO_MIX" + ERROR),
            to = @At(value = "FIELD", target = FARM + "SE_LASER_NOT_ALLOWED" + ERROR, ordinal = 0)),
        at = @At(
            value = "INVOKE",
            target = "Lgregtech/api/metatileentity/implementations/MTEHatch;getConnectionType()Lgregtech/api/metatileentity/implementations/MTEHatch$ConnectionType;"),
        require = 1,
        allow = 1)
    private ConnectionType gtneverreset$allowUnboostedLaser(ConnectionType type) {
        if (type == ConnectionType.LASER && (Object) this instanceof MixedIndustrialFarmController farm
            && farm.overclockedGrowthAccelerationUnitCount == 0) return ConnectionType.CABLE;
        return type;
    }
}
