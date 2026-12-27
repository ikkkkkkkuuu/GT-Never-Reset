package com.xyp.gtneverreset.common.projector;

import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;

import com.github.bsideup.jabel.Desugar;
import com.xyp.gtneverreset.common.item.items.MultiblockProjector;
import com.xyp.gtneverreset.common.wireless.WirelessCardInventory;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.config.SecurityPermissions;
import appeng.api.networking.IGrid;
import appeng.api.networking.energy.IEnergyGrid;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.ISecurityGrid;
import appeng.api.networking.security.ISecurityProvider;
import appeng.api.networking.security.PlayerSource;
import appeng.api.networking.storage.IStorageGrid;
import appeng.helpers.WirelessTerminalGuiObject;
import appeng.tile.networking.TileWireless;
import appeng.util.Platform;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;

final class ProjectorWirelessAccess {

    private static final double TERMINAL_START_POWER = 0.5;

    private ProjectorWirelessAccess() {}

    static String binding(ItemStack stack) {
        return stack != null && stack.getItem() instanceof MultiblockProjector item ? item.getEncryptionKey(stack)
            : null;
    }

    static IActionHost resolve(String key) {
        if (key == null) return null;
        try {
            var endpoint = AEApi.instance()
                .registries()
                .locatable()
                .getLocatableBy(Long.parseLong(key));
            return endpoint instanceof IActionHost host ? host : null;
        } catch (NumberFormatException badKey) {
            return null;
        }
    }

    static IActionHost securityTerminal(String key) {
        IActionHost host = resolve(key);
        if (!(host instanceof ISecurityProvider provider) || !provider.isSecurityEnabled()
            || !Long.toString(provider.getSecurityKey())
                .equals(key))
            return null;
        var node = host.getActionableNode();
        if (node == null || !node.isActive() || node.getGrid() == null) return null;
        ISecurityGrid security = node.getGrid()
            .getCache(ISecurityGrid.class);
        // AE intentionally allows ordinary requests when security is absent, including while a grid boots.
        return security != null && security.isAvailable() ? host : null;
    }

    static Map<IGrid, Link> find(EntityPlayerMP player, SecurityPermissions permission) {
        return find(player, null, permission);
    }

    static Map<IGrid, Link> find(EntityPlayerMP player, String binding, SecurityPermissions permission) {
        Map<IGrid, Link> networks = new LinkedHashMap<>();
        if (binding != null) {
            IActionHost endpoint = securityTerminal(binding);
            var node = endpoint == null ? null : endpoint.getActionableNode();
            if (node != null && node.isActive()) {
                var grid = node.getGrid();
                if (allowed(grid, player, permission)) {
                    IEnergyGrid power = grid.getCache(IEnergyGrid.class);
                    if (power != null && power.isNetworkPowered())
                        networks.put(grid, new Link(binding, grid, power, new PlayerSource(player, endpoint), null));
                }
            }
            return networks;
        }
        var wireless = AEApi.instance()
            .registries()
            .wireless();
        for (ItemStack terminal : WirelessCardInventory.carried(player)) {
            var handler = wireless.getWirelessTerminalHandler(terminal);
            if (handler == null
                || !handler.hasInfinityPower(terminal) && !handler.hasPower(player, TERMINAL_START_POWER, terminal))
                continue;
            int location = WirelessCardInventory.location(player, terminal);
            int slot = location == 0 ? player.inventory.currentItem
                : location > 0 ? location - 1 : Platform.baublesSlotsOffset - location - 1;
            var host = new WirelessTerminalGuiObject(handler, terminal, player, player.worldObj, slot, 0, 0);
            IGrid grid = host.getGrid();
            if (networks.containsKey(grid) || !allowed(grid, player, permission)) continue;
            IActionHost access = activeAccess(host, grid, handler.hasInfinityRange(terminal));
            if (access != null) networks.put(
                grid,
                new Link(handler.getEncryptionKey(terminal), grid, host, new PlayerSource(player, access), terminal));
        }
        return networks;
    }

    static boolean allowed(IGrid grid, EntityPlayerMP player, SecurityPermissions permission) {
        ISecurityGrid security = grid == null ? null : grid.getCache(ISecurityGrid.class);
        return security != null && security.hasPermission(player, permission);
    }

    private static IActionHost activeAccess(WirelessTerminalGuiObject host, IGrid grid, boolean unlimited) {
        var node = host.getActionableNode();
        if (node != null && node.isActive() && node.getGrid() == grid) return host;
        if (unlimited) {
            // An unlimited-range terminal may encounter an inactive wireless point before an active point.
            for (var candidate : grid.getMachines(TileWireless.class)) {
                if (candidate.isActive() && candidate.getMachine() instanceof TileWireless access && access.isActive())
                    return access;
            }
        }
        return null;
    }

    @Desugar
    record Link(String key, IGrid grid, IEnergySource power, PlayerSource source, ItemStack terminal) {

        void sync(EntityPlayerMP player) {
            if (terminal != null) WirelessCardInventory.sync(player, terminal);
        }

        int extract(ItemStack item, int limit, boolean simulate) {
            IStorageGrid storage = grid.getCache(IStorageGrid.class);
            if (storage == null || storage.getItemInventory() == null) return 0;
            var request = AEItemStack.create(item)
                .setStackSize(limit);
            var taken = Platform.poweredExtraction(
                power,
                storage.getItemInventory(),
                request,
                source,
                simulate ? Actionable.SIMULATE : Actionable.MODULATE);
            return taken == null ? 0 : (int) Math.max(0, Math.min(limit, taken.getStackSize()));
        }

        int insert(ItemStack item, int count) {
            IStorageGrid storage = grid.getCache(IStorageGrid.class);
            if (storage == null || storage.getItemInventory() == null) return count;
            var request = AEItemStack.create(item)
                .setStackSize(count);
            var rest = Platform.poweredInsert(power, storage.getItemInventory(), request, source);
            return rest == null ? 0 : (int) Math.max(0, Math.min(count, rest.getStackSize()));
        }

        long insertFluid(Fluid fluid, long amount) {
            IStorageGrid storage = grid.getCache(IStorageGrid.class);
            if (storage == null || storage.getFluidInventory() == null) return amount;
            var request = AEFluidStack.create(new FluidStack(fluid, 1))
                .setStackSize(amount);
            var rest = Platform.poweredInsert(power, storage.getFluidInventory(), request, source);
            return rest == null ? 0 : Math.max(0, Math.min(amount, rest.getStackSize()));
        }
    }
}
