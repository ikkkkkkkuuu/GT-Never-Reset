package com.xyp.gtneverreset.common.projector;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;

import com.gtnewhorizon.gtnhlib.util.CoordinatePacker;
import com.gtnewhorizon.gtnhlib.util.map.ItemStackMap;
import com.gtnewhorizon.structurelib.util.InventoryUtility;
import com.xyp.gtneverreset.common.projector.ProjectorStructure.Material;
import com.xyp.gtneverreset.common.projector.ProjectorWirelessAccess.Link;
import com.xyp.gtneverreset.common.wireless.WirelessCardInventory;
import com.xyp.gtneverreset.config.ProjectorConfig;

import appeng.api.config.SecurityPermissions;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

public final class ProjectorBuildMaterials {

    private static final String ESCROW = "gtneverresetProjectorMaterials";
    private static final String FLUID_ESCROW = "gtneverresetProjectorFluidMaterials";
    public static final Refunds REFUNDS = new Refunds();

    private final EntityPlayerMP player;
    private final ItemStack projector;
    private final String binding;
    private final ProjectorMaterialCrafting.Batch delivery;
    private final LongOpenHashSet missingPositions = new LongOpenHashSet();
    private final Map<ItemStack, Integer> required = new ItemStackMap<>(true);
    private final Map<ItemStack, NBTTagCompound> balances = new ItemStackMap<>(true);

    ProjectorBuildMaterials(EntityPlayerMP player, ItemStack projector, ProjectorMaterialCrafting.Batch delivery) {
        this.player = player;
        this.projector = projector;
        this.binding = ProjectorWirelessAccess.binding(projector);
        this.delivery = delivery;
    }

    void require(int x, int y, int z, ItemStack item) {
        if (missingPositions.add(CoordinatePacker.pack(x, y, z))) required.merge(item, 1, Integer::sum);
    }

    boolean reserve(ProjectorPlan plan, boolean batch) {
        if (delivery != null && (!delivery.matches(projector) || player.capabilities.isCreativeMode)) return false;
        if ((delivery != null || binding != null)
            && WirelessCardInventory.location(player, projector) == Integer.MIN_VALUE) return false;
        if (!Objects.equals(binding, ProjectorWirelessAccess.binding(projector))) return false;
        if (required.isEmpty()) return true;
        NBTTagCompound persisted = player.getEntityData()
            .getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        NBTTagList escrow = persisted.getTagList(ESCROW, Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < escrow.tagCount(); i++) {
            NBTTagCompound entry = escrow.getCompoundTagAt(i);
            ItemStack item = ItemStack.loadItemStackFromNBT(entry);
            if (item != null) balances.put(item, entry);
        }
        List<Material> shortages = new ArrayList<>();
        boolean supplied = false;
        for (var need : required.entrySet()) {
            ItemStack item = need.getKey();
            int amount = unreserved(item, need.getValue());
            int held = delivery == null ? 0 : delivery.held(item, amount, false);
            int shortage = amount - held - extract(player, binding, item, amount - held, true);
            if (shortage > 0) shortages.add(new Material(item, shortage));
            if (shortage < need.getValue()) supplied = true;
        }
        boolean partial = delivery == null ? ProjectorConfig.partialBuild : delivery.allowsPartial();
        if (!shortages.isEmpty()) {
            if (delivery == null && plan.writeToNBT()
                .equals(
                    ProjectorPlan.read(projector)
                        .writeToNBT())) {
                List<Material> demand = new ArrayList<>();
                for (Material missing : shortages) {
                    ItemStack stack = missing.stack();
                    demand.add(new Material(stack, required.get(stack)));
                }
                if (ProjectorMaterialCrafting.supply(player, plan, projector, batch, demand)) return false;
            }
            if (partial && supplied) {
                // #tr gtneverreset.projector.build.partial
                // # Some materials are missing. Placing only the blocks that can be supplied.
                // # zh_CN 缺少部分材料，本次仅放置已有材料对应的方块。
                player.addChatMessage(new ChatComponentTranslation("gtneverreset.projector.build.partial"));
            } else reportShortage();
            for (Material missing : shortages) reportItem(missing.stack(), missing.count());
            if (!partial || !supplied) return false;
        }

        // Multiple terminals may expose the same grid, and simulated extraction need
        // not test the terminal's charge. Commit every reservation before any placement.
        if (delivery != null) delivery.handedOver();
        player.getEntityData()
            .setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
        persisted.setTag(ESCROW, escrow);
        for (var need : required.entrySet()) {
            ItemStack item = need.getKey();
            int amount = unreserved(item, need.getValue());
            if (amount == 0) continue;
            int held = delivery == null ? 0 : delivery.held(item, amount, true);
            if (held > 0) credit(escrow, item, held);
            int taken = extract(player, binding, item, amount - held, false);
            if (taken > 0) credit(escrow, item, taken);
            if (held + taken != amount && !partial) {
                reportShortage();
                reportItem(item, amount - held - taken);
                return false;
            }
        }
        return true;
    }

    private void credit(NBTTagList escrow, ItemStack item, int amount) {
        NBTTagCompound entry = balances.get(item);
        if (entry == null) {
            entry = new NBTTagCompound();
            ItemStack unit = item.copy();
            unit.stackSize = 1;
            unit.writeToNBT(entry);
            escrow.appendTag(entry);
            balances.put(item, entry);
        }
        entry.setInteger("Remaining", entry.getInteger("Remaining") + amount);
    }

    private int unreserved(ItemStack item, int amount) {
        NBTTagCompound balance = balances.get(item);
        return balance == null ? amount : Math.max(0, amount - balance.getInteger("Remaining"));
    }

    public static int available(EntityPlayerMP player, ItemStack item, int amount) {
        return available(player, ProjectorServer.projectorAt(player, 0), item, amount);
    }

    public static int available(EntityPlayerMP player, ItemStack projector, ItemStack item, int amount) {
        return availableForOrder(player, ProjectorWirelessAccess.binding(projector), item, amount);
    }

    static int availableForOrder(EntityPlayerMP player, String binding, ItemStack item, int amount) {
        // A previous reservation can move back to the backpack between planning and dispatch.
        // Only count unclaimed escrow, never supplies still committed to a running build.
        int reserved = 0;
        if (!ProjectorBuilder.isBuilding(player)) {
            var balances = player.getEntityData()
                .getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG)
                .getTagList(ESCROW, Constants.NBT.TAG_COMPOUND);
            for (int i = 0; i < balances.tagCount() && reserved < amount; i++) {
                NBTTagCompound entry = balances.getCompoundTagAt(i);
                ItemStack stored = ItemStack.loadItemStackFromNBT(entry);
                if (stored != null && item.isItemEqual(stored) && ItemStack.areItemStackTagsEqual(item, stored))
                    reserved += Math.max(0, Math.min(amount - reserved, entry.getInteger("Remaining")));
            }
        }
        return reserved + extract(player, binding, item, amount - reserved, true);
    }

    static int extract(EntityPlayerMP player, String binding, ItemStack item, int amount, boolean simulate) {
        if (amount == 0) return 0;
        if (binding != null) {
            // StructureLib can recurse into terminals which may expose this same grid a second time.
            int taken = 0;
            for (ItemStack candidate : WirelessCardInventory.carried(player)) {
                if (!candidate.isItemEqual(item) || !ItemStack.areItemStackTagsEqual(candidate, item)) continue;
                int count = Math.min(candidate.stackSize, amount - taken);
                if (!simulate) {
                    var slot = WirelessCardInventory.resolve(player, WirelessCardInventory.location(player, candidate));
                    if (slot == null) continue;
                    var removed = slot.inventory()
                        .decrStackSize(slot.index(), count);
                    if (removed == null) continue;
                    count = removed.stackSize;
                    slot.inventory()
                        .markDirty();
                }
                taken += count;
                if (taken == amount) break;
            }
            if (taken < amount)
                for (Link link : ProjectorWirelessAccess.find(player, binding, SecurityPermissions.EXTRACT)
                    .values()) taken += link.extract(item, amount - taken, simulate);
            return taken;
        }
        ItemStack request = item.copy();
        request.stackSize = amount;
        // Same exact-stack inventory and terminal extractors as IItemSource.fromPlayer.
        // takeAll only returns a boolean; here we need the actual amount even on a partial extraction.
        return InventoryUtility.takeFromInventory(player, request, simulate);
    }

    private void reportShortage() {
        // #tr gtneverreset.projector.build.missing
        // # Missing materials. No blocks placed. Restock and press Generate again.
        // # zh_CN 材料不足，本次未放置方块。补齐后再次点击生成。
        player.addChatMessage(new ChatComponentTranslation("gtneverreset.projector.build.missing"));
    }

    private void reportItem(ItemStack stack, int amount) {
        // #tr gtneverreset.projector.build.missing_item
        // # Missing %s × %s
        // # zh_CN 缺少 %s × %s
        player.addChatMessage(
            new ChatComponentTranslation("gtneverreset.projector.build.missing_item", stack.func_151000_E(), amount));
    }

    boolean canPlace(int x, int y, int z, ItemStack stack) {
        NBTTagCompound entry = balances.get(stack);
        return missingPositions.contains(CoordinatePacker.pack(x, y, z)) && entry != null
            && entry.getInteger("Remaining") > 0;
    }

    void placed(int x, int y, int z, ItemStack stack) {
        missingPositions.remove(CoordinatePacker.pack(x, y, z));
        NBTTagCompound entry = balances.get(stack);
        entry.setInteger("Remaining", entry.getInteger("Remaining") - 1);
    }

    static boolean refund(EntityPlayerMP player) {
        NBTTagCompound persisted = player.getEntityData()
            .getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        NBTTagList entries = persisted.getTagList(ESCROW, Constants.NBT.TAG_COMPOUND);
        boolean dirty = false;
        for (int i = entries.tagCount() - 1; i >= 0; i--) {
            NBTTagCompound entry = entries.getCompoundTagAt(i);
            int amount = entry.getInteger("Remaining");
            if (amount > 0) {
                ItemStack item = ItemStack.loadItemStackFromNBT(entry);
                if (item == null) continue;
                int left = returnToInventory(player, item, amount);
                if (left != amount) {
                    dirty = true;
                    entry.setInteger("Remaining", left);
                }
                if (left > 0) continue;
            }
            entries.removeTag(i);
        }
        if (entries.tagCount() == 0) persisted.removeTag(ESCROW);
        if (dirty) {
            player.inventory.markDirty();
            player.inventoryContainer.detectAndSendChanges();
        }
        // Return fluid escrow left by earlier versions that reserved fluid before building.
        boolean fluidBlocked = false;
        if (persisted.hasKey(FLUID_ESCROW)) {
            var networks = ProjectorWirelessAccess.find(player, SecurityPermissions.INJECT)
                .values();
            fluidBlocked = returnFluids(player, persisted, FLUID_ESCROW, networks);
        }
        return fluidBlocked || entries.tagCount() > 0;
    }

    static boolean returnFluids(EntityPlayerMP player, NBTTagCompound persisted, String key,
        Collection<Link> networks) {
        if (!persisted.hasKey(key)) return false;
        NBTTagCompound balances = persisted.getCompoundTag(key);
        boolean blocked = false;
        for (Object entry : balances.func_150296_c()
            .toArray()) {
            String name = (String) entry;
            long amount = balances.getLong(name);
            Fluid fluid = FluidRegistry.getFluid(name);
            if (fluid != null) {
                for (Link network : networks) {
                    if (amount <= 0) break;
                    long rest = network.insertFluid(fluid, amount);
                    if (rest == amount) continue;
                    amount = rest;
                    balances.setLong(name, amount);
                    network.sync(player);
                }
                blocked |= amount > 0;
            }
            if (amount <= 0) balances.removeTag(name);
        }
        if (balances.hasNoTags()) persisted.removeTag(key);
        return blocked;
    }

    static int returnToInventory(EntityPlayerMP player, ItemStack item, int amount) {
        ItemStack[] inventory = player.inventory.mainInventory;
        for (int pass = 0; pass < 2; pass++) for (int i = 0; i < inventory.length && amount > 0; i++) {
            ItemStack slot = inventory[i];
            if (pass == 0) {
                if (slot == null || !slot.isStackable()
                    || !item.isItemEqual(slot)
                    || !ItemStack.areItemStackTagsEqual(item, slot)) continue;
            } else {
                if (slot != null) continue;
                slot = item.copy();
                slot.stackSize = 0;
                inventory[i] = slot;
            }
            int moved = Math.min(
                amount,
                Math.max(
                    0,
                    Math.min(slot.getMaxStackSize(), player.inventory.getInventoryStackLimit()) - slot.stackSize));
            slot.stackSize += moved;
            amount -= moved;
        }
        return amount;
    }

    public static final class Refunds {

        @SubscribeEvent
        public void onPlayerTick(TickEvent.PlayerTickEvent event) {
            if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP player)
                || player.isDead
                || player.ticksExisted % 20 != 0
                || !player.getEntityData()
                    .hasKey(EntityPlayer.PERSISTED_NBT_TAG))
                return;
            NBTTagCompound persisted = player.getEntityData()
                .getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
            if ((persisted.hasKey(ESCROW) || persisted.hasKey(FLUID_ESCROW))
                && !ProjectorBuilder.INSTANCE.building(player)) refund(player);
            if (!ProjectorBuildActions.INSTANCE.busy(player) && ProjectorRemovedItems.pending(player))
                ProjectorRemovedItems.retry(player);
        }
    }
}
