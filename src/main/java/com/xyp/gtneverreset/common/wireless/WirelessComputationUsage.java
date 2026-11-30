package com.xyp.gtneverreset.common.wireless;

import net.minecraft.world.World;
import net.minecraftforge.common.DimensionManager;

import com.xyp.gtneverreset.common.machine.multiblock.GtlQuantumComputerController;
import com.xyp.gtneverreset.common.wireless.WirelessComputationNetwork.Controller;
import com.xyp.gtneverreset.mixins.late.gregtech.wireless.WirelessComputationModuleAccessor;
import com.xyp.gtneverreset.mixins.late.gregtech.wireless.WirelessComputationUsageAccessor;

import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.util.GTUtility;
import gtnhintergalactic.tile.multi.elevator.TileEntitySpaceElevator;
import gtnhintergalactic.tile.multi.elevatormodules.TileEntityModuleMiner;
import tectech.thing.metaTileEntity.multi.MTENetworkSwitch;
import tectech.thing.metaTileEntity.multi.MTEQuantumComputer;
import tectech.thing.metaTileEntity.multi.MTEResearchStation;
import tectech.thing.metaTileEntity.multi.base.TTMultiblockBase;

public final class WirelessComputationUsage {

    public static final long UNAVAILABLE = -1;

    private WirelessComputationUsage() {}

    /** Samples machine-side recipe usage, which may include computation from other inputs. */
    public static long forController(Controller controller) {
        if (controller == null) return UNAVAILABLE;
        var position = controller.position();
        World world = DimensionManager.getWorld(position.dimension());
        if (world == null || world.isRemote || !world.blockExists(position.x(), position.y(), position.z()))
            return UNAVAILABLE;
        if (!(world.getTileEntity(position.x(), position.y(), position.z()) instanceof BaseMetaTileEntity tile)
            || tile.isDead()
            || tile.getMetaTileID() != controller.metaId()) return UNAVAILABLE;
        var machine = tile.getMetaTileEntity();
        if (machine instanceof GtlQuantumComputerController || machine instanceof MTEQuantumComputer
            || machine instanceof MTENetworkSwitch) return 0;
        if (machine instanceof TileEntitySpaceElevator elevator) return elevatorUsage(elevator);
        return machine instanceof TTMultiblockBase consumer ? recipeUsage(consumer, tile) : UNAVAILABLE;
    }

    private static long elevatorUsage(TileEntitySpaceElevator elevator) {
        if (!elevator.mMachine) return 0;
        long total = 0;
        for (var module : elevator.mProjectModuleHatches) {
            if (!(module instanceof TileEntityModuleMiner miner) || !miner.isConnected()
                || !miner.isDataInputListEmpty()) continue;
            var tile = miner.getBaseMetaTileEntity();
            if (tile == null || tile.isDead() || tile.getMetaTileEntity() != miner) continue;
            if (!(module instanceof WirelessComputationModuleAccessor accessor)) return UNAVAILABLE;
            if (accessor.gtnr$getParentElevator() != elevator) continue;
            long used = recipeUsage(miner, tile);
            if (used == UNAVAILABLE) return UNAVAILABLE;
            total = GTUtility.addSafe(total, used);
        }
        return total;
    }

    private static long recipeUsage(TTMultiblockBase machine, IGregTechTileEntity tile) {
        if (!(machine instanceof WirelessComputationUsageAccessor data)) return UNAVAILABLE;
        long required = Math.max(0, data.gtnr$getRequiredComputation());
        if (required == 0 && !(machine instanceof TileEntityModuleMiner) && !(machine instanceof MTEResearchStation))
            return UNAVAILABLE;
        if (!machine.mMachine || machine.mMaxProgresstime <= 0 || !tile.isAllowedToWork() || !tile.isActive()) return 0;
        long available = data.gtnr$getAvailableComputation();
        if (machine instanceof MTEResearchStation station) {
            // Research progress advances by the available computation, including any supply above its minimum.
            return Math.max(0, Math.min(available, station.computationRemaining));
        }
        return required <= available ? required : 0;
    }
}
