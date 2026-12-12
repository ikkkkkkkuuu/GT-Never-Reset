package com.xyp.gtneverreset.mixins.late.neoecoae;

import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import com.xyp.gtneverreset.common.me.CircuitPatternCodec;
import com.xyp.gtneverreset.compat.neoecoae.NeoEcoCircuitUpload;
import com.xyp.gtneverreset.compat.proghatches.ProgrammingCircuitCompat;
import com.xyp.gtnrlib.mod.ModList;

import appeng.api.networking.IGridNode;
import cn.dancingsnow.neoecoae.crafting.upload.PatternContext;

@Mixin(value = PatternContext.class, remap = false)
public abstract class NeoEcoPatternContextMixin implements NeoEcoCircuitUpload.CircuitContexts {

    @Unique
    private PatternContext[] gtnr$circuits;
    @Unique
    private ItemStack gtnr$upload;
    @Unique
    private boolean gtnr$prepared;

    @Override
    public ItemStack gtnr$uploadPattern() {
        if (!gtnr$prepared) {
            PatternContext context = (PatternContext) (Object) this;
            gtnr$upload = ModList.ProgrammableHatches.isModLoaded()
                ? ProgrammingCircuitCompat.forUpload(context.pattern, context.details)
                : context.pattern;
            gtnr$prepared = true;
        }
        return gtnr$upload;
    }

    @Override
    public PatternContext gtnr$withCircuit(IGridNode node, int circuit) {
        // ECO caches GT lookups by context identity. Reuse the same probe across all hatches in one evaluation.
        if (gtnr$circuits == null) gtnr$circuits = new PatternContext[CircuitPatternCodec.MAX_CIRCUIT + 1];
        if (gtnr$circuits[circuit] == null) {
            PatternContext context = (PatternContext) (Object) this;
            gtnr$circuits[circuit] = PatternContext.of(
                CircuitPatternCodec.withCircuitInput(context.pattern, circuit),
                context.hint,
                context.world,
                node.getGrid());
        }
        return gtnr$circuits[circuit];
    }
}
