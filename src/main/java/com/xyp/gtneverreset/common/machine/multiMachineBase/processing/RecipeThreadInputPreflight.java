package com.xyp.gtneverreset.common.machine.multiMachineBase.processing;

import static gregtech.api.util.GTUtility.validMTEList;

import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.machine.hatch.SuperAdvancedMEInputBus;
import com.xyp.gtneverreset.common.machine.hatch.SuperRequestableMEInputAssembly;
import com.xyp.gtneverreset.common.machine.hatch.SuperRequestableMEInputBus;
import com.xyp.gtnrlib.utils.LongMath;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.networking.energy.IEnergyGrid;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.MachineSource;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.me.GridAccessException;
import appeng.me.helpers.AENetworkProxy;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.recipe.check.SimpleCheckRecipeResult;
import gregtech.common.tileentities.machines.MTEHatchInputBusME;
import gregtech.common.tileentities.machines.MTEHatchInputME;

/** Native stocking hatches simulate independently; their shared inventory and AE energy need a combined check. */
public final class RecipeThreadInputPreflight {

    public static boolean canCommit(MTEMultiBlockBase machine, RecipeThreadProcessingLogic logic) {
        return check(machine, logic).wasSuccessful();
    }

    public static CheckRecipeResult check(MTEMultiBlockBase machine, RecipeThreadProcessingLogic logic) {
        if (machine.mInputBusses.isEmpty() && machine.mInputHatches.isEmpty())
            return CheckRecipeResultRegistry.SUCCESSFUL;
        Requests<IAEItemStack> items = new Requests<>();
        Requests<IAEFluidStack> fluids = new Requests<>();
        Map<IEnergyGrid, Long> energy = new IdentityHashMap<>();
        Set<Object> seenStacks = Collections.newSetFromMap(new IdentityHashMap<>());
        try {
            for (var input : validMTEList(machine.mInputBusses)) if (input instanceof MTEHatchInputBusME stocking) {
                Class<?> busType = stocking.getClass();
                boolean expandedBus = busType == SuperAdvancedMEInputBus.class
                    || busType == SuperRequestableMEInputBus.class
                    || busType == SuperRequestableMEInputAssembly.class;
                // Some subclasses replace the recipe snapshot on read. Let their own processing hook debit it.
                if (busType != MTEHatchInputBusME.class && !expandedBus) continue;
                AENetworkProxy proxy = stocking.getProxy();
                if (!proxy.isReady()) proxy.onReady();
                IMEMonitor<IAEItemStack> inventory = proxy.getStorage()
                    .getItemInventory();
                IEnergyGrid grid = proxy.getEnergy();
                for (int slot = nextItemSlot(stocking, 0); slot >= 0; slot = nextItemSlot(stocking, slot + 1)) {
                    ItemStack stack = stocking.getStackInSlot(slot);
                    if (stack == null) continue;
                    int amount = logic.getPlannedConsumption(stack);
                    if (amount <= 0 || !seenStacks.add(stack)) continue;
                    if (!(stocking.getBaseMetaTileEntity() instanceof IActionHost host))
                        return CheckRecipeResultRegistry.INTERNAL_ERROR;
                    IAEItemStack request = AEItemStack.create(stack)
                        .setStackSize(amount);
                    CheckRecipeResult result = items
                        .add(inventory, grid, request, new MachineSource(host), energy, false);
                    if (!result.wasSuccessful()) return result;
                }
            }
            for (var input : validMTEList(machine.mInputHatches)) if (input instanceof MTEHatchInputME stocking) {
                AENetworkProxy proxy = stocking.getProxy();
                if (!proxy.isReady()) proxy.onReady();
                IMEMonitor<IAEFluidStack> inventory = proxy.getStorage()
                    .getFluidInventory();
                IEnergyGrid grid = proxy.getEnergy();
                for (FluidStack stack : stocking.getStoredFluids()) {
                    if (stack == null || !seenStacks.add(stack)) continue;
                    long amount = logic.getPlannedConsumption(stack);
                    if (amount <= 0) continue;
                    if (!(stocking.getBaseMetaTileEntity() instanceof IActionHost host))
                        return CheckRecipeResultRegistry.INTERNAL_ERROR;
                    IAEFluidStack request = AEFluidStack.create(stack)
                        .setStackSize(amount);
                    CheckRecipeResult result = fluids
                        .add(inventory, grid, request, new MachineSource(host), energy, true);
                    if (!result.wasSuccessful()) return result;
                }
            }
            if (!items.available()) return stockUnavailable(false);
            if (!fluids.available()) return stockUnavailable(true);
            for (Map.Entry<IEnergyGrid, Long> entry : energy.entrySet()) {
                double available = entry.getKey()
                    .extractAEPower(entry.getValue(), Actionable.SIMULATE, PowerMultiplier.CONFIG);
                if (!hasSufficientEnergy(available, entry.getValue())) return energyUnavailable();
            }
            return CheckRecipeResultRegistry.SUCCESSFUL;
        } catch (GridAccessException failure) {
            // #tr GT5U.gui.text.recipe_result.gtnr_thread_me_network_unavailable
            // # Cannot access the ME input network
            // # zh_CN 无法访问 ME 输入网络
            return SimpleCheckRecipeResult.ofFailure("gtnr_thread_me_network_unavailable");
        } catch (ArithmeticException failure) {
            // #tr GT5U.gui.text.recipe_result.gtnr_thread_me_request_overflow
            // # Single ME input request is too large
            // # zh_CN 单次请求的原料数量过大
            return SimpleCheckRecipeResult.ofFailure("gtnr_thread_me_request_overflow");
        }
    }

    private static int nextItemSlot(MTEHatchInputBusME bus, int fromIndex) {
        if (bus instanceof SuperAdvancedMEInputBus expanded) return expanded.nextConfiguredStorageSlot(fromIndex);
        return fromIndex < MTEHatchInputBusME.SLOT_COUNT ? fromIndex : -1;
    }

    public static boolean hasSufficientEnergy(double available, long required) {
        // AE multiplies and divides by the configured ratio even for an infinite energy grid.
        // Allow only rounding error from that conversion, not a missing item unit of energy.
        return available >= required
            || (available > 0 && required - available <= Math.min(0.001, 2 * Math.ulp((double) required)));
    }

    private static CheckRecipeResult stockUnavailable(boolean fluid) {
        if (fluid) {
            // #tr GT5U.gui.text.recipe_result.gtnr_thread_me_fluid_unavailable
            // # Not enough fluid in the ME network to start this recipe
            // # zh_CN ME 网络中的流体不足以启动本次配方
            return SimpleCheckRecipeResult.ofFailure("gtnr_thread_me_fluid_unavailable");
        }
        // #tr GT5U.gui.text.recipe_result.gtnr_thread_me_item_unavailable
        // # Not enough items in the ME network to start this recipe
        // # zh_CN ME 网络中的物品不足以启动本次配方
        return SimpleCheckRecipeResult.ofFailure("gtnr_thread_me_item_unavailable");
    }

    private static CheckRecipeResult energyUnavailable() {
        // #tr GT5U.gui.text.recipe_result.gtnr_thread_me_energy_unavailable
        // # Not enough ME network power to extract ingredients for this recipe
        // # zh_CN ME 网络电量不足，无法提取本次配方原料
        return SimpleCheckRecipeResult.ofFailure("gtnr_thread_me_energy_unavailable");
    }

    private static final class Requests<T extends IAEStack<T>> {

        private IMEMonitor<T> firstInventory;
        private Request<T> first;
        private Map<IMEMonitor<T>, Map<T, Request<T>>> others;

        private CheckRecipeResult add(IMEMonitor<T> inventory, IEnergyGrid grid, T stack, BaseActionSource source,
            Map<IEnergyGrid, Long> energy, boolean fluid) {
            T stock = inventory.extractItems(stack.copy(), Actionable.SIMULATE, source);
            if (stock == null || stock.getStackSize() != stack.getStackSize()) return stockUnavailable(fluid);
            long units = LongMath.ceilDiv(stack.getStackSize(), stack.getAmountPerUnit());
            double power = grid.extractAEPower(units, Actionable.SIMULATE, PowerMultiplier.CONFIG);
            // Match Platform.poweredExtraction's conversion from AE power to extractable units.
            if ((long) (power * stack.getAmountPerUnit() + 0.9) < stack.getStackSize()) return energyUnavailable();
            energy.put(grid, Math.addExact(energy.getOrDefault(grid, 0L), units));
            // Most starts debit just one item type. Allocate grouping maps only for further inventory/key pairs.
            if (first == null) {
                firstInventory = inventory;
                first = new Request<>(stack.copy(), source);
            } else if (inventory == firstInventory && first.stack.equals(stack)) {
                first.add(stack.getStackSize());
            } else {
                if (others == null) others = new IdentityHashMap<>();
                Map<T, Request<T>> requests = others.computeIfAbsent(inventory, ignored -> new HashMap<>());
                Request<T> request = requests.get(stack);
                if (request == null) requests.put(stack, new Request<>(stack.copy(), source));
                else request.add(stack.getStackSize());
            }
            return CheckRecipeResultRegistry.SUCCESSFUL;
        }

        private boolean available() {
            if (first != null && !first.available(firstInventory)) return false;
            if (others == null) return true;
            for (Map.Entry<IMEMonitor<T>, Map<T, Request<T>>> inventory : others.entrySet()) {
                for (Request<T> request : inventory.getValue()
                    .values()) {
                    if (!request.available(inventory.getKey())) return false;
                }
            }
            return true;
        }
    }

    private static final class Request<T extends IAEStack<T>> {

        private final T stack;
        private final BaseActionSource source;
        private boolean combined;

        private Request(T stack, BaseActionSource source) {
            this.stack = stack;
            this.source = source;
        }

        private void add(long amount) {
            stack.setStackSize(Math.addExact(stack.getStackSize(), amount));
            combined = true;
        }

        private boolean available(IMEMonitor<T> inventory) {
            if (!combined) return true; // The single request already passed the per-source simulation.
            T simulated = inventory.extractItems(stack.copy(), Actionable.SIMULATE, source);
            return simulated != null && simulated.getStackSize() == stack.getStackSize();
        }
    }
}
