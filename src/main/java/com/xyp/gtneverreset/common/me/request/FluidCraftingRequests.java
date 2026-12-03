package com.xyp.gtneverreset.common.me.request;

import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEFluidStack;

public final class FluidCraftingRequests extends CraftingRequests<IAEFluidStack> {

    public FluidCraftingRequests(IGrid grid) {
        // Forge 1.7.10 fluid handlers represent each order as an int.
        super(grid, Integer.MAX_VALUE);
    }

    public void setTarget(IActionHost host, IAEFluidStack fluid, long target) {
        setTarget(host, fluid, target, 0);
    }

    @Override
    protected IMEMonitor<IAEFluidStack> getInventory(IStorageGrid storage) {
        return storage.getFluidInventory();
    }
}
