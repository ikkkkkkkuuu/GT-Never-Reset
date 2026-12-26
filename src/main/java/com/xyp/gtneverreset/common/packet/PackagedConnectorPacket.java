package com.xyp.gtneverreset.common.packet;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityAENetworkBase;
import com.xyp.gtneverreset.common.item.items.ItemWirelessConnector;
import com.xyp.gtnrlib.network.ServerboundPacket;

import cpw.mods.fml.common.eventhandler.Event;
import io.netty.buffer.ByteBuf;

/** The request contains only the hit position; selection, permissions and sneak state come from the server. */
public final class PackagedConnectorPacket extends ServerboundPacket {

    private int x, y, z, face;

    public PackagedConnectorPacket() {}

    public PackagedConnectorPacket(int x, int y, int z, int face) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.face = face;
    }

    @Override
    protected void read(ByteBuf buffer) {
        x = buffer.readInt();
        y = buffer.readInt();
        z = buffer.readInt();
        face = buffer.readUnsignedByte();
    }

    @Override
    protected void write(ByteBuf buffer) {
        buffer.writeInt(x);
        buffer.writeInt(y);
        buffer.writeInt(z);
        buffer.writeByte(face);
    }

    @Override
    public void handleServer(EntityPlayerMP player) {
        ItemStack held = player.getHeldItem();
        var world = player.getServerForPlayer();
        if (player.isDead || held == null
            || !(held.getItem() instanceof ItemWirelessConnector)
            || this.face > 5
            || this.y < 0
            || this.y >= world.getHeight()
            || !world.getChunkProvider()
                .chunkExists(this.x >> 4, this.z >> 4))
            return;
        double reach = player.theItemInWorldManager.getBlockReachDistance() + 1;
        if (player.getDistanceSq(x + .5, y + .5, z + .5) > reach * reach || !mayInteract(player, held, x, y, z, face))
            return;
        // The connector may have changed hands or lost access since selection. Only the clicked end needs reach.
        if (player.isSneaking()) {
            var selected = ItemWirelessConnector.selection(held);
            if (selected != null && selected.resolve(world) instanceof TileEntityAENetworkBase
                && !mayInteract(player, held, selected.x, selected.y, selected.z, selected.face)) return;
        }
        ItemWirelessConnector.use(player, x, y, z, face);
        player.inventory.markDirty();
        player.inventoryContainer.detectAndSendChanges();
    }

    private static boolean mayInteract(EntityPlayerMP player, ItemStack held, int x, int y, int z, int face) {
        var world = player.getServerForPlayer();
        if (!world.canMineBlock(player, x, y, z) || !player.canPlayerEdit(x, y, z, face, held)) return false;
        PlayerInteractEvent event = ForgeEventFactory
            .onPlayerInteract(player, PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK, x, y, z, face, world);
        return !event.isCanceled() && event.useItem != Event.Result.DENY
            && event.useBlock != Event.Result.DENY
            && player.getHeldItem() == held;
    }
}
