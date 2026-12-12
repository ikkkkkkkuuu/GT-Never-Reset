package com.xyp.gtneverreset.compat.proghatches;

import java.lang.reflect.Method;
import java.util.Optional;

import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.me.CircuitPatternCodec;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import gregtech.common.items.ItemIntegratedCircuit;

/** Reads Programmable Hatches selectors without depending on its item classes at launch. */
public final class ProgrammingCircuitCompat {

    private static final String ITEM_CLASS = "reobf.proghatches.item.ItemProgrammingCircuit";
    private static final Method GET_CIRCUIT = findCircuitReader();

    private ProgrammingCircuitCompat() {}

    /** Convert only the upload copy. The terminal and any manually inserted patterns retain their original cards. */
    public static ItemStack forUpload(ItemStack pattern, ICraftingPatternDetails details) {
        int selected = CircuitPatternCodec.circuit(details);
        boolean wrapped = false;
        for (IAEStack<?> input : details.getAEInputs()) {
            if (!isCard(input)) continue;
            int config = configuration(((IAEItemStack) input).getItemStack());
            if (config == -2 || (wrapped || selected != -1) && selected != config) return null;
            selected = config;
            wrapped = true;
        }
        if (!wrapped) return pattern;
        ItemStack stripped = CircuitPatternCodec.withoutInputs(pattern, ProgrammingCircuitCompat::isCard);
        return selected < 0 ? stripped : CircuitPatternCodec.withCircuitInput(stripped, selected);
    }

    private static boolean isCard(IAEStack<?> stack) {
        return stack instanceof IAEItemStack item && ITEM_CLASS.equals(
            item.getItem()
                .getClass()
                .getName());
    }

    /** An empty card clears the selector. A present but unreadable target must never act as a reset. */
    private static int configuration(ItemStack card) {
        if (GET_CIRCUIT == null) return -2;
        try {
            Object target = GET_CIRCUIT.invoke(null, card);
            if (target instanceof Optional<?>optional) target = optional.orElse(null);
            if (target == null && (!card.hasTagCompound() || !card.getTagCompound()
                .hasKey("targetCircuit"))) return -1;
            if (target instanceof ItemStack circuit && circuit.getItem() instanceof ItemIntegratedCircuit) {
                int config = circuit.getItemDamage();
                if (config >= 0 && config <= CircuitPatternCodec.MAX_CIRCUIT) return config;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {}
        return -2;
    }

    private static Method findCircuitReader() {
        try {
            return Class.forName(ITEM_CLASS)
                .getMethod("getCircuit", ItemStack.class);
        } catch (ReflectiveOperationException | LinkageError | SecurityException ignored) {
            return null;
        }
    }
}
