package com.xyp.gtneverreset.utils.recipes;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.GTNeverReset;

import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.util.GTOreDictUnificator;

public final class BTSRecipeGuard {

    private BTSRecipeGuard() {}

    public static void recipe(String id, Runnable registration) {
        try {
            registration.run();
        } catch (RuntimeException exception) {
            GTNeverReset.LOG.error("could not register Beyond-the-Stars recipe " + id, exception);
        }
    }

    public static Object[] anyCircuit(Materials tier, int count) {
        String ore = String.valueOf(OrePrefixes.circuit.get(tier));
        if (GTOreDictUnificator.getOres(ore)
            .isEmpty()) {
            throw new IllegalArgumentException("missing ore dictionary circuit " + ore);
        }
        return new Object[] { ore, count };
    }

    public static Object[] alInputs(Object... parts) {
        List<Object> inputs = new ArrayList<>();
        for (Object part : parts) {
            if (part instanceof ItemStack[]stacks) {
                inputs.addAll(Arrays.asList(stacks));
            } else if (part instanceof ItemStack || part instanceof Object[]ore && ore.length == 2
                && ore[0] instanceof String
                && ore[1] instanceof Number) {
                    inputs.add(part);
                } else {
                    throw new IllegalArgumentException("invalid assembly line input " + part);
                }
        }
        if (inputs.size() > 16) {
            throw new IllegalArgumentException("assembly line recipe has " + inputs.size() + " inputs");
        }
        return inputs.toArray();
    }

    public static ItemStack req(OrePrefixes prefix, Object material, long amount) {
        return nn(GTOreDictUnificator.get(prefix, material, amount), prefix + " of " + material);
    }

    public static FluidStack fluid(Fluid fluid, int amount) {
        return new FluidStack(nn(fluid, "fluid"), amount);
    }

    public static ItemStack stack(Item item, int count) {
        return new ItemStack(nn(item, "item"), count);
    }

    public static <T> T nn(T value, String component) {
        if (value == null) throw new IllegalArgumentException("missing recipe component " + component);
        return value;
    }
}
