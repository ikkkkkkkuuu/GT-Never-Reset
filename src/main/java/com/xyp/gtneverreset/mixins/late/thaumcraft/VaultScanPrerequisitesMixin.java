package com.xyp.gtneverreset.mixins.late.thaumcraft;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xyp.gtneverreset.compat.thaumicenergistics.VaultMicroscopeScan;

import thaumcraft.api.aspects.Aspect;
import thaumcraft.common.lib.research.PlayerKnowledge;
import thaumcraft.common.lib.research.ScanManager;

@Mixin(value = ScanManager.class, remap = false)
public abstract class VaultScanPrerequisitesMixin {

    // Thaumcraft checks parent aspects both when accepting a scan and when awarding its research points.
    @WrapOperation(
        method = { "validScan", "completeScan" },
        at = @At(
            value = "INVOKE",
            target = "Lthaumcraft/common/lib/research/PlayerKnowledge;hasDiscoveredParentAspects(Ljava/lang/String;Lthaumcraft/api/aspects/Aspect;)Z"),
        require = 2)
    private static boolean gtnr$allowsVaultAspect(PlayerKnowledge knowledge, String player, Aspect aspect,
        Operation<Boolean> original) {
        return VaultMicroscopeScan.ignoresAspectPrerequisites(player) || original.call(knowledge, player, aspect);
    }
}
