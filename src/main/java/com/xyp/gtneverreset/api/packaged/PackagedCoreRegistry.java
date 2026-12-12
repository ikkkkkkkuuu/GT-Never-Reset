package com.xyp.gtneverreset.api.packaged;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;

import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityPackagedProvider;
import com.xyp.gtneverreset.common.item.items.ItemPackagedCore;

import appeng.api.networking.crafting.ICraftingPatternDetails;

/** Registry separating common provider scheduling from each target mod's real crafting implementation. */
public final class PackagedCoreRegistry {

    private static final Map<String, Adapter> ADAPTERS = new LinkedHashMap<>();

    public static void register(String id, Adapter adapter) {
        if (id == null || id.isEmpty() || adapter == null || ADAPTERS.containsKey(id)) {
            throw new IllegalArgumentException("Invalid or duplicate packaged core: " + id);
        }
        ADAPTERS.put(id, adapter);
    }

    public static Map<String, Adapter> entries() {
        return Collections.unmodifiableMap(ADAPTERS);
    }

    public static Adapter get(ItemStack stack) {
        return stack != null && stack.getItem() instanceof ItemPackagedCore core ? ADAPTERS.get(core.adapterId) : null;
    }

    /**
     * Server-only adapter contract. A failed dispatch must leave all inventories unchanged. A successful dispatch
     * transfers ownership of the supplied ingredients to the real target and returns its expected central output.
     * Implementations must not synthesize unearned products or force-load chunks. Synchronous workbench adapters
     * consume native recipe resources and buffer their completed outputs before returning success.
     */
    public interface Adapter {

        /** Synchronous adapters already deposited paid-for results in the provider; no target receipt is needed. */
        default boolean returnsImmediately() {
            return false;
        }

        /**
         * External output routing does not create a collection job. Only opt in if dispatch checks that
         * the target is idle with empty inputs and outputs when there is no previous job.
         */
        default boolean supportsExternalOutput() {
            return false;
        }

        boolean accepts(TileEntity target);

        /** Whether this core accepts AE2 fluid stacks as pattern ingredients. */
        default boolean supportsFluidInputs() {
            return false;
        }

        ItemStack dispatch(TileEntityPackagedProvider provider, PackagedTarget target, ICraftingPatternDetails pattern,
            InventoryCrafting ingredients);

        /** Returns the real completed output inventory, or null while crafting/unavailable. */
        IInventory output(TileEntity target);

        /** Returns true when job-owned secondary returns have been collected or are absent. */
        default boolean collectAdditionalReturns(TileEntityPackagedProvider provider, TileEntity target) {
            return true;
        }

        /** Called after the expected output has safely moved into the provider's return inventory. */
        default void collected(TileEntity target) {}

        /** Maximum accepted receipts per target; adapters must also enforce physical input capacity. */
        default int maxInFlight() {
            return 1;
        }

        /** Whether releasing an interrupted receipt is safe; unknown adapters conservatively refuse. */
        default boolean canRelease(TileEntity target, ItemStack expected) {
            return false;
        }

        /** Explicit owner-requested interruption; ordinary adapters retain their stopped-job recovery rules. */
        default boolean interrupt(TileEntityPackagedProvider provider, TileEntity target, ItemStack expected) {
            return canRelease(target, expected);
        }
    }
}
