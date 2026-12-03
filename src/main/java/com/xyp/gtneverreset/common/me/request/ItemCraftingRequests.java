package com.xyp.gtneverreset.common.me.request;

import appeng.api.networking.IGrid;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEItemStack;

public final class ItemCraftingRequests extends CraftingRequests<IAEItemStack> {

    public ItemCraftingRequests(IGrid grid) {
        super(grid, Long.MAX_VALUE);
    }

    @Override
    protected IMEMonitor<IAEItemStack> getInventory(IStorageGrid storage) {
        return storage.getItemInventory();
    }
}
