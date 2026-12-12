package com.xyp.gtneverreset.mixins.late.neoecoae;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xyp.gtneverreset.common.machine.hatch.CircuitMEPatternBuffer;
import com.xyp.gtneverreset.compat.neoecoae.NeoEcoCircuitUpload;

import appeng.api.networking.IGridNode;
import appeng.api.util.IInterfaceViewable;
import cn.dancingsnow.neoecoae.crafting.upload.MatchResult;
import cn.dancingsnow.neoecoae.crafting.upload.PatternContext;
import cn.dancingsnow.neoecoae.crafting.upload.PatternRouteProbe;

@Mixin(targets = "cn.dancingsnow.neoecoae.platform.ae2.upload.Ae2InterfaceTarget", remap = false)
public abstract class NeoEcoInterfaceTargetMixin implements NeoEcoCircuitUpload.Target {

    @Shadow
    @Final
    private IInterfaceViewable viewable;
    @Shadow
    @Final
    private IGridNode node;

    @Override
    public CircuitMEPatternBuffer gtnr$circuitBuffer() {
        return viewable instanceof CircuitMEPatternBuffer buffer ? buffer : null;
    }

    @WrapOperation(
        method = "match",
        at = @At(
            value = "INVOKE",
            target = "Lcn/dancingsnow/neoecoae/crafting/upload/PatternRouteProbe;match(Ljava/lang/Object;Lcn/dancingsnow/neoecoae/crafting/upload/PatternContext;Z)Lcn/dancingsnow/neoecoae/crafting/upload/MatchResult;"))
    private MatchResult gtnr$matchCircuitBuffer(PatternRouteProbe probe, Object host, PatternContext context,
        boolean programmable, Operation<MatchResult> original) {
        if (!(host instanceof CircuitMEPatternBuffer buffer)) return original.call(probe, host, context, programmable);
        return NeoEcoCircuitUpload.match(buffer, node, context, probe, original);
    }
}
