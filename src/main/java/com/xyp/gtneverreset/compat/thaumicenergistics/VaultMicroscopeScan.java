package com.xyp.gtneverreset.compat.thaumicenergistics;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.RandomAccess;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.item.crafting.ShapelessRecipes;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.MovingObjectPosition;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.machine.hatch.VaultPortHatch;
import com.xyp.gtneverreset.common.machine.multiblock.SingularityDataHub;

import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IItemList;
import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.util.GTShapedRecipe;
import gregtech.api.util.GTShapelessRecipe;
import thaumcraft.api.research.ScanResult;
import thaumcraft.common.lib.research.ScanManager;

public final class VaultMicroscopeScan {

    public static final VaultMicroscopeScan INSTANCE = new VaultMicroscopeScan();
    private static final String SCAN_PREFIX = "@";
    private static final int IMMEDIATE_LIMIT = 4;
    private static final int BATCH_LIMIT = 128;
    private static final long TICK_BUDGET_NS = 3_000_000L;
    private static final ThreadLocal<Batch> CURRENT_BATCH = new ThreadLocal<>();
    private final Deque<Scan> pending = new ArrayDeque<>();
    private long remainingNs = TICK_BUDGET_NS;

    private VaultMicroscopeScan() {}

    public void clear() {
        pending.clear();
        remainingNs = TICK_BUDGET_NS;
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        pending.removeIf(scan -> scan.player == event.player);
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        // Give queued players the first slice of each tick, even when new snapshots consume the entire budget.
        remainingNs = TICK_BUDGET_NS;
        if (pending.isEmpty()) return;
        long start = System.nanoTime();
        long deadline = start + remainingNs;
        for (int remaining = pending.size(); remaining > 0 && !pending.isEmpty(); remaining--) {
            Scan scan = pending.removeFirst();
            try {
                if (accessibleVault(scan.player, scan.host) == scan.vault && !scan.advance(deadline)) {
                    pending.addLast(scan);
                }
            } catch (RuntimeException | LinkageError error) {
                GTNeverReset.LOG.warn("vault microscope scan failed", error);
            }
            if (System.nanoTime() >= deadline) break;
        }
        remainingNs -= System.nanoTime() - start;
    }

    public static boolean isVaultTarget(Object tile) {
        if (!(tile instanceof BaseMetaTileEntity host)) return false;
        IMetaTileEntity machine = host.getMetaTileEntity();
        return machine instanceof SingularityDataHub || machine instanceof VaultPortHatch;
    }

    public static void scan(EntityPlayerMP player, TileEntity tile, MovingObjectPosition hit) {
        if (!(tile instanceof BaseMetaTileEntity host) || hit == null
            || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK
            || hit.blockX != host.xCoord
            || hit.blockY != host.yCoord
            || hit.blockZ != host.zCoord) return;
        SingularityDataHub vault = accessibleVault(player, host);
        if (vault == null) return;
        for (Scan scan : INSTANCE.pending) {
            if (scan.player == player && scan.vault == vault) return;
        }

        PlayerInteractEvent interaction = ForgeEventFactory.onPlayerInteract(
            player,
            PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK,
            hit.blockX,
            hit.blockY,
            hit.blockZ,
            hit.sideHit,
            player.worldObj);
        if (interaction.isCanceled() || interaction.useBlock == Event.Result.DENY
            || interaction.useItem == Event.Result.DENY) return;

        INSTANCE.schedule(player, host, vault);
    }

    public static boolean ignoresAspectPrerequisites(String playerName) {
        Batch batch = CURRENT_BATCH.get();
        return batch != null && playerName.equals(batch.playerName);
    }

    public static List<IRecipe> craftingRecipes(List<IRecipe> recipes, Item item) {
        Batch batch = CURRENT_BATCH.get();
        if (batch == null || !(recipes instanceof RandomAccess)) return recipes;
        return batch.candidates(recipes, item);
    }

    private void schedule(EntityPlayerMP player, BaseMetaTileEntity host, SingularityDataHub vault) {
        long start = System.nanoTime();
        try {
            // Capture the contents at authorization time. Charge the snapshot against the same budget as TC work.
            IItemList<IAEItemStack> items = vault.getStoreItems();
            Iterator<IAEItemStack> cursor = items.iterator();
            if (!cursor.hasNext()) return;
            Scan scan = new Scan(player, host, vault, cursor);
            if (items.size() <= IMMEDIATE_LIMIT && pending.isEmpty()
                && System.nanoTime() - start < remainingNs
                && scan.advance(start + remainingNs)) return;
            pending.addLast(scan);
        } finally {
            remainingNs -= System.nanoTime() - start;
        }
    }

    private static SingularityDataHub accessibleVault(EntityPlayerMP player, BaseMetaTileEntity host) {
        if (!player.isEntityAlive() || player.playerNetServerHandler == null
            || player.playerNetServerHandler.netManager == null
            || !player.playerNetServerHandler.netManager.isChannelOpen()
            || player.worldObj != host.getWorldObj()
            || host.isInvalid()
            || !player.worldObj.blockExists(host.xCoord, host.yCoord, host.zCoord)
            || !host.isUseableByPlayer(player)) return null;
        IMetaTileEntity machine = host.getMetaTileEntity();
        SingularityDataHub vault;
        if (machine instanceof SingularityDataHub controller) {
            vault = controller;
        } else if (machine instanceof VaultPortHatch port) {
            if (!(port.controller instanceof SingularityDataHub controller) || controller.portHatch != port)
                return null;
            vault = controller;
        } else {
            return null;
        }
        if (!vault.isValid() || !(vault.getBaseMetaTileEntity() instanceof BaseMetaTileEntity controllerHost)
            || controllerHost.getWorldObj() != player.worldObj
            || controllerHost.isInvalid()
            || !vault.isAccessAllowed(player)
            || controllerHost.privateAccess() && !player.getUniqueID()
                .equals(controllerHost.getOwnerUuid())
            || !player.worldObj.canMineBlock(player, host.xCoord, host.yCoord, host.zCoord)) return null;
        return vault;
    }

    private record Scan(EntityPlayerMP player, BaseMetaTileEntity host, SingularityDataHub vault,
        Iterator<IAEItemStack> items) {

        private boolean advance(long deadline) {
            Batch previous = CURRENT_BATCH.get();
            CURRENT_BATCH.set(new Batch(player.getCommandSenderName()));
            try {
                // AE2's MeaningfulItemIterator.hasNext() consumes an entry. Prime once, then once after each next(),
                // including at batch boundaries, or resuming will skip a stored item.
                for (int i = 0; i < BATCH_LIMIT; i++) {
                    // Once started, each native research transaction must finish on the server thread.
                    if (System.nanoTime() >= deadline) return false;
                    IAEItemStack item = items.next();
                    ScanResult result = new ScanResult(
                        (byte) 1,
                        Item.getIdFromItem(item.getItem()),
                        item.getItemDamage(),
                        null,
                        "");
                    if (ScanManager.isValidScanTarget(player, result, SCAN_PREFIX)) {
                        ScanManager.completeScan(player, result, SCAN_PREFIX);
                    }
                    if (!items.hasNext()) return true;
                }
                return false;
            } finally {
                if (previous == null) CURRENT_BATCH.remove();
                else CURRENT_BATCH.set(previous);
            }
        }
    }

    private static final class Batch {

        private final String playerName;
        private IRecipe[] order;
        private Item[] fixedOutputs;
        private Item lastItem;
        private List<IRecipe> lastCandidates;

        private Batch(String playerName) {
            this.playerName = playerName;
        }

        // Only cold aspect generation reaches this method. Preserve priority and let TC check metadata and
        // calculate the aspects. A changed recipe table, including a same-size replacement, falls back to TC.
        private List<IRecipe> candidates(List<IRecipe> recipes, Item item) {
            boolean first = order == null;
            if (first) {
                order = recipes.toArray(new IRecipe[0]);
                fixedOutputs = new Item[order.length];
            } else if (order.length != recipes.size()) return recipes;
            boolean reuse = lastItem == item && lastCandidates != null;
            List<IRecipe> candidates = reuse ? lastCandidates : new ArrayList<>();
            for (int i = 0; i < order.length; i++) {
                IRecipe recipe = order[i];
                if (first) fixedOutputs[i] = fixedOutput(recipe);
                else if (recipe != recipes.get(i)) return recipes;
                if (!reuse && (fixedOutputs[i] == null || fixedOutputs[i] == item)) candidates.add(recipe);
            }
            lastItem = item;
            lastCandidates = candidates;
            return candidates;
        }

        // Unknown implementations and subclasses may calculate outputs dynamically. Never probe those early.
        private static Item fixedOutput(IRecipe recipe) {
            if (recipe == null) return null;
            Class<?> type = recipe.getClass();
            if (type != GTShapedRecipe.class && type != GTShapelessRecipe.class
                && type != ShapedOreRecipe.class
                && type != ShapelessOreRecipe.class
                && type != ShapedRecipes.class
                && type != ShapelessRecipes.class) return null;
            ItemStack output = recipe.getRecipeOutput();
            return output == null ? null : output.getItem();
        }
    }
}
