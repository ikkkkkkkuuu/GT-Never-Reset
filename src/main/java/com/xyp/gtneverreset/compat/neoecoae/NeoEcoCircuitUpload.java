package com.xyp.gtneverreset.compat.neoecoae;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.item.ItemStack;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.xyp.gtneverreset.common.machine.hatch.CircuitMEPatternBuffer;
import com.xyp.gtneverreset.common.machine.hatch.CrossRecipeMEPatternBuffer;
import com.xyp.gtneverreset.common.me.CircuitPatternCodec;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;

import appeng.api.networking.IGridNode;
import cn.dancingsnow.neoecoae.crafting.upload.MatchResult;
import cn.dancingsnow.neoecoae.crafting.upload.PatternContext;
import cn.dancingsnow.neoecoae.crafting.upload.PatternRouteProbe;
import cn.dancingsnow.neoecoae.crafting.upload.PatternSlotAccess;
import cn.dancingsnow.neoecoae.crafting.upload.PatternSlotAccess.SlotRef;
import cn.dancingsnow.neoecoae.crafting.upload.PatternStacks;
import cn.dancingsnow.neoecoae.crafting.upload.PatternTargetSelector.Evaluation;
import cn.dancingsnow.neoecoae.crafting.upload.PatternTransfer;
import cn.dancingsnow.neoecoae.crafting.upload.PatternUploadTarget;
import gregtech.common.items.ItemIntegratedCircuit;

public final class NeoEcoCircuitUpload {

    private static final String MISSING_CIRCUIT = "gui.neoecoae.pattern_upload.reason.machine_circuit_missing";
    // ECO retains the exact physical slot reference in its undo receipt, even when the terminal is reopened.
    private static final Map<SlotRef, ItemStack> ORIGINAL_PATTERNS = new WeakHashMap<>();

    private NeoEcoCircuitUpload() {}

    public static MatchResult match(CircuitMEPatternBuffer buffer, IGridNode node, PatternContext context,
        PatternRouteProbe probe, Operation<MatchResult> original) {
        int config = CircuitPatternCodec.circuit(context.details);
        ItemStack upload = ((CircuitContexts) (Object) context).gtnr$uploadPattern();
        if (config == -2 || upload == null) return MatchResult
            .of(MatchResult.Level.CIRCUIT_CONFLICT, "gui.neoecoae.pattern_upload.reason.circuits_multiple");

        // ECO already reads GTNR's saved selector for cross-recipe buffers. Keep its pool and lock checks intact.
        if (!(buffer instanceof CrossRecipeMEPatternBuffer) && CircuitPatternCodec.storedCircuit(context.pattern) >= 0)
            return matchWithCircuit(buffer, node, context, probe, original, config);

        MatchResult result = original.call(probe, buffer, context, true);
        if (config != -1 || upload != context.pattern
            || result == null
            || !MISSING_CIRCUIT.equals(result.reason)
            || !validCircuit(result.circuit)
            || context.hint != null && !context.hint.isRecipeUnchanged()) return result;

        // A native terminal may omit zero-size tools. Ask ECO to verify its selection as an explicit input.
        return matchWithCircuit(buffer, node, context, probe, original, result.circuit.getItemDamage());
    }

    private static MatchResult matchWithCircuit(CircuitMEPatternBuffer buffer, IGridNode node, PatternContext context,
        PatternRouteProbe probe, Operation<MatchResult> original, int circuit) {
        PatternContext explicit = ((CircuitContexts) (Object) context).gtnr$withCircuit(node, circuit);
        if (explicit == null || explicit.inputError != null) return MatchResult.of(MatchResult.Level.INCOMPATIBLE);
        return original.call(probe, buffer, explicit, true);
    }

    private static boolean validCircuit(ItemStack stack) {
        return stack != null && stack.getItem() instanceof ItemIntegratedCircuit
            && stack.getItemDamage() >= 0
            && stack.getItemDamage() <= CircuitPatternCodec.MAX_CIRCUIT;
    }

    public static ItemStack forTarget(ItemStack pattern, PatternUploadTarget target, PatternContext context,
        MatchResult match) {
        if (!(target instanceof Target provider) || !match.allowsAuto()) return pattern;
        CircuitMEPatternBuffer buffer = provider.gtnr$circuitBuffer();
        if (buffer == null) return pattern;
        ItemStack upload = ((CircuitContexts) (Object) context).gtnr$uploadPattern();
        if (upload == null) return pattern;
        boolean addCircuit = upload == context.pattern && validCircuit(match.circuit)
            && CircuitPatternCodec.circuit(context.details) == -1;
        // Untagged patterns otherwise run in the controller's current mode, even when ECO selected another pool.
        var map = buffer instanceof CrossRecipeMEPatternBuffer && PatternRecipeMap.name(pattern) == null
            ? PatternRecipeMap.resolve(match.configuredRecipeMap)
            : null;
        if (!addCircuit && map == null && upload == context.pattern) return pattern;
        ItemStack copy = upload.copy();
        if (map != null) PatternRecipeMap.write(copy, PatternRecipeMap.nameForImport(map));
        if (addCircuit) copy.getTagCompound()
            .setInteger(CircuitPatternCodec.CIRCUIT, match.circuit.getItemDamage());
        return copy;
    }

    public static PatternTransfer.Result move(PatternSlotAccess from, int fromSlot, PatternSlotAccess to, int toSlot,
        ItemStack expected, Operation<PatternTransfer.Result> original, PatternContext context, Evaluation evaluation,
        SlotRef physical) {
        ItemStack encoded = forTarget(expected, evaluation.target, context, evaluation.match);
        if (encoded == expected) return original.call(from, fromSlot, to, toSlot, expected);
        PatternTransfer.Result result = transfer(from, fromSlot, to, toSlot, expected, encoded, original);
        // ECO builds its undo receipt from this session-local copy after a successful move.
        if (result.succeeded()) {
            ORIGINAL_PATTERNS.put(physical, expected.copy());
            expected.setTagCompound(encoded.getTagCompound());
        }
        return result;
    }

    public static PatternTransfer.Result undo(PatternSlotAccess from, int fromSlot, PatternSlotAccess to, int toSlot,
        ItemStack expected, Operation<PatternTransfer.Result> original, SlotRef recorded) {
        ItemStack restored = ORIGINAL_PATTERNS.get(recorded);
        if (restored == null) return original.call(from, fromSlot, to, toSlot, expected);
        PatternTransfer.Result result = transfer(from, fromSlot, to, toSlot, expected, restored, original);
        if (result.succeeded()) ORIGINAL_PATTERNS.remove(recorded);
        return result;
    }

    private static PatternTransfer.Result transfer(PatternSlotAccess from, int fromSlot, PatternSlotAccess to,
        int toSlot, ItemStack expected, ItemStack moving, Operation<PatternTransfer.Result> original) {
        if (!from.isLive() || !PatternStacks.sameItem(from.get(fromSlot), expected))
            return PatternTransfer.reject(PatternTransfer.REASON_SOURCE_CHANGED);
        return original.call(new CircuitSource(from, expected, moving), fromSlot, to, toSlot, moving);
    }

    public interface Target {

        CircuitMEPatternBuffer gtnr$circuitBuffer();
    }

    public interface CircuitContexts {

        ItemStack gtnr$uploadPattern();

        PatternContext gtnr$withCircuit(IGridNode node, int circuit);
    }

    /** Present the selected circuit to ECO's transfer checks, preserving the original stack on split or rollback. */
    private record CircuitSource(PatternSlotAccess source, ItemStack original, ItemStack encoded)
        implements PatternSlotAccess {

        @Override
        public ItemStack get(int slot) {
            ItemStack stack = source.get(slot);
            return PatternStacks.sameItem(stack, original) ? PatternStacks.copy(encoded, stack.stackSize) : stack;
        }

        @Override
        public void set(int slot, ItemStack stack) {
            source.set(
                slot,
                PatternStacks.sameItem(stack, encoded) ? PatternStacks.copy(original, stack.stackSize) : stack);
        }

        @Override
        public int size() {
            return source.size();
        }

        @Override
        public boolean accepts(int slot, ItemStack stack) {
            return source.accepts(slot, stack);
        }

        @Override
        public void changed() {
            source.changed();
        }

        @Override
        public boolean isLive() {
            return source.isLive();
        }
    }
}
