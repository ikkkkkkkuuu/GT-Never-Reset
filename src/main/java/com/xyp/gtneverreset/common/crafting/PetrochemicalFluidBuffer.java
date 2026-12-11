package com.xyp.gtneverreset.common.crafting;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadOutputs.FluidOutputRouter;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadTask;
import com.xyp.gtneverreset.common.recipe.gtneverreset.PetrochemicalPlantRecipes;

import gregtech.api.enums.Materials;

public final class PetrochemicalFluidBuffer implements FluidOutputRouter {

    private static final long CAPACITY_PER_PARALLEL = 64_000L;
    private static final int BUFFER_LIGHT_FUEL = 1;
    private static final int BUFFER_HEAVY_FUEL = 2;
    private static final int BUFFER_BOTH_FUELS = BUFFER_LIGHT_FUEL | BUFFER_HEAVY_FUEL;

    private final IntSupplier maxParallelSupplier;
    private final Map<Fluid, FluidStack> fluids = new LinkedHashMap<>();
    private final FluidOutputRouter[] fuelRouters = { this, new FuelOutputs(BUFFER_LIGHT_FUEL),
        new FuelOutputs(BUFFER_HEAVY_FUEL), new FuelOutputs(BUFFER_BOTH_FUELS) };

    public PetrochemicalFluidBuffer() {
        this(() -> 1);
    }

    public PetrochemicalFluidBuffer(IntSupplier maxParallelSupplier) {
        this.maxParallelSupplier = maxParallelSupplier;
    }

    public FluidOutputRouter outputsForStation(int station) {
        return station > 0 && station <= BUFFER_BOTH_FUELS ? fuelRouters[station] : this;
    }

    public int selectFuelStation(FluidStack[] outputs, List<RecipeThreadTask> inFlight,
        IntFunction<FluidOutputRouter> routerForStation) {
        long light = 0;
        long heavy = 0;
        for (FluidStack stack : outputs) {
            if (stack == null) continue;
            if (stack.getFluid() == DieselFeeds.LIGHT) light += stack.amount;
            if (stack.getFluid() == DieselFeeds.HEAVY) heavy += stack.amount;
        }
        int station = 0;
        // Keep producing diesel when a crude's yield fills one fuel buffer before the other.
        if (light > 0 && light <= available(DieselFeeds.LIGHT, inFlight, routerForStation))
            station |= BUFFER_LIGHT_FUEL;
        if (heavy > 0 && heavy <= available(DieselFeeds.HEAVY, inFlight, routerForStation))
            station |= BUFFER_HEAVY_FUEL;
        return station == 0 ? -1 : station;
    }

    public void prependInputs(List<FluidStack> inputs) {
        inputs.addAll(
            0,
            fluids.values()
                .stream()
                .filter(stack -> stack.amount > 0)
                .toList());
    }

    public int limitParallels(FluidStack[] outputs, List<RecipeThreadTask> inFlight, FluidOutputRouter router,
        IntFunction<FluidOutputRouter> routerForStation) {
        Map<Fluid, Long> amounts = new HashMap<>();
        for (FluidStack stack : outputs) {
            if (stack != null && stack.amount > 0 && router.routes(stack))
                amounts.merge(stack.getFluid(), (long) stack.amount, Long::sum);
        }
        int limit = Integer.MAX_VALUE;
        for (var output : amounts.entrySet()) {
            int remaining = available(output.getKey(), inFlight, routerForStation);
            limit = Math.min(limit, (int) (remaining / output.getValue()));
        }
        return limit;
    }

    @Override
    public boolean routes(FluidStack stack) {
        return stack != null && PetrochemicalPlantRecipes.isIntermediate(stack);
    }

    @Override
    public boolean canStore(List<FluidStack> stacks) {
        Map<Fluid, Long> amounts = new HashMap<>();
        for (FluidStack stack : stacks) {
            Fluid fluid = stack.getFluid();
            if (amounts.merge(fluid, (long) stack.amount, Long::sum) > freeSpace(fluid)) return false;
        }
        return true;
    }

    @Override
    public void store(List<FluidStack> stacks) {
        for (FluidStack stack : stacks) {
            FluidStack stored = fluids.get(stack.getFluid());
            if (stored == null) fluids.put(stack.getFluid(), stack.copy());
            else stored.amount += stack.amount;
        }
    }

    public NBTTagList save() {
        NBTTagList data = new NBTTagList();
        for (FluidStack stack : fluids.values()) {
            if (stack.amount > 0) data.appendTag(stack.writeToNBT(new NBTTagCompound()));
        }
        return data;
    }

    public void load(NBTTagList data) {
        fluids.clear();
        for (int i = 0; i < data.tagCount(); i++) {
            FluidStack stack = FluidStack.loadFluidStackFromNBT(data.getCompoundTagAt(i));
            if (fuelRouters[BUFFER_BOTH_FUELS].routes(stack) && stack.amount > 0)
                fluids.putIfAbsent(stack.getFluid(), stack);
        }
    }

    private int available(Fluid type, List<RecipeThreadTask> inFlight,
        IntFunction<FluidOutputRouter> routerForStation) {
        int remaining = freeSpace(type);
        FluidStack fluid = new FluidStack(type, 1);
        for (RecipeThreadTask task : inFlight) {
            if (remaining == 0) break;
            FluidOutputRouter taskRouter = routerForStation.apply(task.getStation());
            if (taskRouter == null || !taskRouter.routes(fluid)) continue;
            remaining -= task.getOutputs()
                .getFluidAmount(fluid)
                .min(BigInteger.valueOf(remaining))
                .intValueExact();
        }
        return remaining;
    }

    private int freeSpace(Fluid fluid) {
        int capacity = capacityPerFluid();
        FluidStack stored = fluids.get(fluid);
        return stored == null ? capacity : Math.max(0, capacity - stored.amount);
    }

    private int capacityPerFluid() {
        long parallels = Math.max(1L, maxParallelSupplier.getAsInt());
        return (int) Math.min(Integer.MAX_VALUE, parallels * CAPACITY_PER_PARALLEL);
    }

    private static final class DieselFeeds {

        private static final Fluid LIGHT = Materials.LightFuel.getFluid(1)
            .getFluid();
        private static final Fluid HEAVY = Materials.HeavyFuel.getFluid(1)
            .getFluid();
    }

    private final class FuelOutputs implements FluidOutputRouter {

        private final int station;

        private FuelOutputs(int station) {
            this.station = station;
        }

        @Override
        public boolean routes(FluidStack stack) {
            if (stack == null) return false;
            Fluid type = stack.getFluid();
            return type == DieselFeeds.LIGHT && (station & BUFFER_LIGHT_FUEL) != 0
                || type == DieselFeeds.HEAVY && (station & BUFFER_HEAVY_FUEL) != 0
                || PetrochemicalFluidBuffer.this.routes(stack);
        }

        @Override
        public boolean canStore(List<FluidStack> stacks) {
            return PetrochemicalFluidBuffer.this.canStore(stacks);
        }

        @Override
        public void store(List<FluidStack> stacks) {
            PetrochemicalFluidBuffer.this.store(stacks);
        }
    }
}
