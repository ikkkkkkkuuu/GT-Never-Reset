package com.xyp.gtneverreset.common.packet;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTSizeTracker;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;

import com.xyp.gtneverreset.common.terminal.WirelessTerminalSession;
import com.xyp.gtnrlib.network.ServerboundPacket;

import io.netty.buffer.ByteBuf;

public final class TerminalBookmarkPacket extends ServerboundPacket {

    private static final int MAX_ITEMS = 36;
    private static final int MAX_COUNT = 36 * 64;
    private static final int MAX_BYTES = 24 * 1024;
    private int windowId;
    private byte[] encoded;
    private List<ItemStack> requests;

    public TerminalBookmarkPacket() {}

    private TerminalBookmarkPacket(int windowId, byte[] encoded) {
        this.windowId = windowId;
        this.encoded = encoded;
    }

    public static void send(int windowId, List<ItemStack> items) {
        for (int start = 0; start < items.size(); start += MAX_ITEMS) {
            sendBatch(windowId, items.subList(start, Math.min(items.size(), start + MAX_ITEMS)));
        }
    }

    private static void sendBatch(int windowId, List<ItemStack> items) {
        var entries = new NBTTagList();
        for (ItemStack item : items) {
            var entry = item.writeToNBT(new NBTTagCompound());
            // Vanilla stores Count as a byte. A bookmark can request several stacks in one transfer.
            entry.setByte("Count", (byte) 1);
            entry.setInteger("amount", Math.min(item.stackSize, MAX_COUNT));
            entries.appendTag(entry);
        }
        var tag = new NBTTagCompound();
        tag.setTag("items", entries);
        try {
            byte[] payload = CompressedStreamTools.compress(tag);
            if (payload.length <= MAX_BYTES) {
                NetWorkHandler.sendToServer(new TerminalBookmarkPacket(windowId, payload));
            } else if (items.size() > 1) {
                int middle = items.size() / 2;
                sendBatch(windowId, items.subList(0, middle));
                sendBatch(windowId, items.subList(middle, items.size()));
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Could not encode terminal bookmarks", e);
        }
    }

    @Override
    protected void write(ByteBuf buffer) {
        buffer.writeInt(windowId);
        buffer.writeBytes(encoded);
    }

    @Override
    protected void read(ByteBuf buffer) {
        windowId = buffer.readInt();
        if (buffer.readableBytes() > MAX_BYTES) throw new IllegalArgumentException("Terminal bookmarks too large");
        byte[] payload = new byte[buffer.readableBytes()];
        buffer.readBytes(payload);
        NBTTagList entries;
        try {
            entries = CompressedStreamTools.func_152457_a(payload, new NBTSizeTracker(2 * 1024 * 1024L))
                .getTagList("items", Constants.NBT.TAG_COMPOUND);
        } catch (IOException e) {
            throw new IllegalArgumentException("Invalid terminal bookmark data", e);
        }
        if (entries.tagCount() < 1 || entries.tagCount() > MAX_ITEMS)
            throw new IllegalArgumentException("Invalid terminal bookmark count");
        requests = new ArrayList<>(entries.tagCount());
        for (int i = 0; i < entries.tagCount(); i++) {
            NBTTagCompound entry = entries.getCompoundTagAt(i);
            ItemStack item = ItemStack.loadItemStackFromNBT(entry);
            int amount = entry.getInteger("amount");
            if (item == null || amount <= 0 || amount > MAX_COUNT)
                throw new IllegalArgumentException("Invalid terminal bookmark item");
            item.stackSize = amount;
            requests.add(item);
        }
    }

    @Override
    public void handleServer(EntityPlayerMP player) {
        WirelessTerminalSession.pullBookmarks(player, windowId, requests);
    }
}
