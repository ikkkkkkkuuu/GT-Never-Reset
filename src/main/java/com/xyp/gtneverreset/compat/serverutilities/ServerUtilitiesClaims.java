package com.xyp.gtneverreset.compat.serverutilities;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;

import com.xyp.gtnrlib.mod.ModList;

import serverutils.ServerUtilitiesConfig;
import serverutils.ServerUtilitiesPermissions;
import serverutils.data.ClaimedChunk;
import serverutils.data.ClaimedChunks;
import serverutils.lib.math.ChunkDimPos;

public final class ServerUtilitiesClaims {

    private ServerUtilitiesClaims() {}

    public static boolean isBlockEditDenied(EntityPlayerMP player, int x, int y, int z) {
        return ModList.ServerUtilities.isModLoaded() && ClaimedChunks.blockBlockEditing(player, x, y, z, 0);
    }

    public static boolean isBlockPlacementDenied(EntityPlayerMP player, int dimension, int x, int z, Block block) {
        if (!ModList.ServerUtilities.isModLoaded() || !ClaimedChunks.isActive()
            || !ServerUtilitiesConfig.teams.grief_protection) return false;

        // Backfill needs the permission for the replacement block while the position is still air.
        ClaimedChunk claim = ClaimedChunks.instance.getChunk(new ChunkDimPos(x >> 4, z >> 4, dimension));
        return claim != null && !ServerUtilitiesPermissions.hasBlockEditingPermission(player, block)
            && !claim.getTeam()
                .hasStatus(
                    claim.getTeam().universe.getPlayer(player),
                    claim.getData()
                        .getEditBlocksStatus());
    }
}
