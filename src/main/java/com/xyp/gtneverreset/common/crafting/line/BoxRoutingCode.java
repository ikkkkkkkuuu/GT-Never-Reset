package com.xyp.gtneverreset.common.crafting.line;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.zip.GZIPInputStream;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTSizeTracker;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.FluidStack;

import com.google.common.io.ByteStreams;

/** Interchange for named item stacks and numbered routes. Recipe lookup remains authoritative. */
final class BoxRoutingCode {

    private static final int MAX_NBT_BYTES = 8 * 1024 * 1024;
    private static final int MAX_INGREDIENTS = 256;

    private BoxRoutingCode() {}

    static String encode(List<LinePlan.Step> steps) {
        if (steps.isEmpty()) return "";
        NBTTagCompound root = new NBTTagCompound();
        root.setInteger("TotalRouting", steps.size());
        int index = 0;
        for (var step : steps) {
            var machine = step.recipe()
                .machine();
            if (machine == null || machine.getItem() == null) return "";
            var recipe = step.recipe()
                .source();
            NBTTagCompound route = new NBTTagCompound();
            route.setTag("machine", writeItem(machine));
            route.setInteger("Parallel", step.runs());
            route.setInteger("Time", recipe.mDuration);
            route.setLong("Voltage", recipe.mEUt);
            route.setInteger("Sp", recipe.mSpecialValue);
            int input = 0, output = 0;
            for (var stack : recipe.mInputs) if (stack != null) route.setTag("InputItem" + ++input, writeItem(stack));
            for (int i = 0; i < recipe.mOutputs.length; i++) {
                var stack = recipe.mOutputs[i];
                if (stack == null) continue;
                route.setTag("OutputItem" + ++output, writeItem(stack));
                route.setInteger("OutputChance" + output, recipe.getOutputChance(i));
            }
            writeFluids(route, "InputFluid", recipe.mFluidInputs);
            writeFluids(route, "OutputFluid", recipe.mFluidOutputs);
            root.setTag("Routing" + ++index, route);
        }
        try {
            String code = Base64.getEncoder()
                .encodeToString(CompressedStreamTools.compress(root));
            return code.length() <= LinePlan.MAX_CODE ? code : "";
        } catch (IOException invalidTag) {
            return "";
        }
    }

    private static NBTTagCompound writeItem(ItemStack stack) {
        NBTTagCompound tag = new NBTTagCompound();
        String name = Item.itemRegistry.getNameForObject(stack.getItem());
        int separator = name.indexOf(':');
        tag.setString("modID", name.substring(0, separator));
        tag.setString("name", name.substring(separator + 1));
        tag.setInteger("Count", stack.stackSize);
        tag.setShort("Damage", (short) stack.getItemDamage());
        if (stack.hasTagCompound()) tag.setTag("tag", stack.getTagCompound());
        return tag;
    }

    private static void writeFluids(NBTTagCompound route, String prefix, FluidStack[] fluids) {
        int index = 0;
        for (var fluid : fluids)
            if (fluid != null) route.setTag(prefix + ++index, fluid.writeToNBT(new NBTTagCompound()));
    }

    static LinePlan decode(String code, LineHardware hardware) {
        if (!code.startsWith("H4sI")) return null;
        try {
            byte[] compressed = Base64.getDecoder()
                .decode(code);
            NBTTagCompound root;
            try (var gzip = new GZIPInputStream(new ByteArrayInputStream(compressed));
                var in = new DataInputStream(ByteStreams.limit(gzip, MAX_NBT_BYTES + 1L))) {
                root = CompressedStreamTools.func_152456_a(in, new NBTSizeTracker(MAX_NBT_BYTES));
                if (in.read() != -1) return null;
            }
            int count = root.getInteger("TotalRouting");
            if (count < 1 || count > hardware.stepLimit()) return null;
            List<LinePlan.Step> steps = new ArrayList<>(count);
            int remaining = hardware.runLimit();
            for (int i = 1; i <= count; i++) {
                var route = root.getCompoundTag("Routing" + i);
                int runs = route.getInteger("Parallel");
                if (runs < 1 || runs > remaining) return null;
                remaining -= runs;
                // The snapshot only selects a locally registered recipe. Never accept its costs or output chances.
                var recipe = LineRecipe.fromMachine(
                    readItem(route.getCompoundTag("machine")),
                    readItems(route, "InputItem"),
                    readFluids(route, "InputFluid"),
                    readItems(route, "OutputItem"),
                    readFluids(route, "OutputFluid"));
                if (recipe == null) return null;
                steps.add(new LinePlan.Step(recipe, runs));
            }
            return LinePlan.compile(steps);
        } catch (IOException | RuntimeException invalidRoute) {
            return null;
        }
    }

    private static ItemStack readItem(NBTTagCompound tag) {
        String id = tag.getString("modID") + ":" + tag.getString("name");
        int amount = tag.getInteger("Count");
        if (!Item.itemRegistry.containsKey(id) || amount < 0) throw new IllegalArgumentException("invalid item");
        var stack = new ItemStack((Item) Item.itemRegistry.getObject(id), amount, tag.getShort("Damage") & 0xffff);
        if (tag.hasKey("tag", 10)) stack.setTagCompound(tag.getCompoundTag("tag"));
        return stack;
    }

    private static ItemStack[] readItems(NBTTagCompound route, String prefix) {
        ItemStack[] result = new ItemStack[size(route, prefix)];
        for (int i = 0; i < result.length; i++) result[i] = readItem(route.getCompoundTag(prefix + (i + 1)));
        return result;
    }

    private static FluidStack[] readFluids(NBTTagCompound route, String prefix) {
        FluidStack[] result = new FluidStack[size(route, prefix)];
        for (int i = 0; i < result.length; i++) {
            result[i] = FluidStack.loadFluidStackFromNBT(route.getCompoundTag(prefix + (i + 1)));
            if (result[i] == null || result[i].amount < 0) throw new IllegalArgumentException("invalid fluid");
        }
        return result;
    }

    private static int size(NBTTagCompound route, String prefix) {
        int size = 0;
        while (route.hasKey(prefix + (size + 1))) {
            if (++size > MAX_INGREDIENTS) throw new IllegalArgumentException("too many entries");
        }
        return size;
    }
}
