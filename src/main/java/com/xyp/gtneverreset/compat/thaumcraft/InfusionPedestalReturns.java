package com.xyp.gtneverreset.compat.thaumcraft;

import java.util.List;
import java.util.UUID;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

import com.xyp.gtneverreset.api.mixinHelper.InfusionPedestalAccess;
import com.xyp.gtneverreset.api.mixinHelper.InfusionSourceAccess;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityPackagedProvider;
import com.xyp.gtneverreset.utils.enums.AltarStatus;

import thaumcraft.common.tiles.TileInfusionMatrix;
import thaumcraft.common.tiles.TilePedestal;

/** Remembers the job that supplied each peripheral stack and follows native container-item replacements. */
public final class InfusionPedestalReturns {

    public static final String TAG = "GTNRInfusionReturns";

    static void attach(TileInfusionMatrix matrix, TileEntityPackagedProvider provider, List<TilePedestal> pedestals) {
        String job = UUID.randomUUID()
            .toString();
        int[] positions = new int[pedestals.size() * 3];
        int i = 0;
        for (TilePedestal pedestal : pedestals) {
            positions[i++] = pedestal.xCoord;
            positions[i++] = pedestal.yCoord;
            positions[i++] = pedestal.zCoord;
            ((InfusionPedestalAccess) pedestal).gtnr$setInfusionJob(job);
        }
        NBTTagCompound returns = new NBTTagCompound();
        returns.setString("Provider", provider.essentiaIdentity());
        returns.setString("Job", job);
        returns.setIntArray("Pedestals", positions);
        ((InfusionSourceAccess) matrix).gtnr$setPedestalReturns(returns);
    }

    public static void replaceIngredient(NBTTagCompound returns, TilePedestal pedestal, int slot, ItemStack remainder) {
        InfusionPedestalAccess access = (InfusionPedestalAccess) pedestal;
        String job = access.gtnr$getInfusionJob();
        pedestal.setInventorySlotContents(slot, remainder);
        if (returns != null && remainder != null && job != null && job.equals(returns.getString("Job"))) {
            access.gtnr$setInfusionJob(job);
        }
    }

    static boolean collect(TileEntityPackagedProvider provider, TileInfusionMatrix matrix) {
        NBTTagCompound returns = ((InfusionSourceAccess) matrix).gtnr$getPedestalReturns();
        if (returns == null) return true; // Existing jobs have only a central result receipt.
        if (!provider.essentiaIdentity()
            .equals(returns.getString("Provider"))) return false;
        if (!returns.getBoolean("Finished")) {
            provider.setAltarStatus(AltarStatus.Interrupted);
            return false;
        }
        String job = returns.getString("Job");
        int[] positions = returns.getIntArray("Pedestals");
        World world = matrix.getWorldObj();
        for (int i = 0; i + 2 < positions.length; i += 3) {
            int x = positions[i], y = positions[i + 1], z = positions[i + 2];
            if (!world.getChunkProvider()
                .chunkExists(x >> 4, z >> 4)) {
                provider.setAltarStatus(AltarStatus.Unloaded);
                return false;
            }
            if (!(world.getTileEntity(x, y, z) instanceof TilePedestal pedestal)
                || !job.equals(((InfusionPedestalAccess) pedestal).gtnr$getInfusionJob())) continue;
            ItemStack stack = pedestal.getStackInSlot(0);
            if (stack != null && !provider.bufferReturn(pedestal, 0, stack.stackSize)) return false;
        }
        return true;
    }

    static boolean didNotFinish(TileInfusionMatrix matrix) {
        NBTTagCompound returns = ((InfusionSourceAccess) matrix).gtnr$getPedestalReturns();
        return returns != null && !returns.getBoolean("Finished");
    }

    static void clear(TileInfusionMatrix matrix) {
        InfusionSourceAccess access = (InfusionSourceAccess) matrix;
        if (access.gtnr$getPedestalReturns() == null) return;
        access.gtnr$setPedestalReturns(null);
        matrix.markDirty();
    }
}
