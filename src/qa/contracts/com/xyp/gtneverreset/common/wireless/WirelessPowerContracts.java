package com.xyp.gtneverreset.common.wireless;

import java.math.BigInteger;
import java.util.List;
import java.util.UUID;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import com.xyp.gtneverreset.common.wireless.WirelessPowerSavedData.SourceAccess;

import gregtech.common.misc.GlobalVariableStorage;
import gregtech.common.misc.WirelessNetworkManager;
import gregtech.common.misc.spaceprojects.SpaceProjectManager;

public final class WirelessPowerContracts {

    public static void main(String[] args) {
        UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        GlobalVariableStorage.GlobalEnergy.clear();
        GlobalVariableStorage.GlobalEnergy.put(null, BigInteger.ZERO);
        GlobalVariableStorage.GlobalEnergy.put(first, BigInteger.ONE);
        GlobalVariableStorage.GlobalEnergy.put(second, BigInteger.TEN);

        WirelessPowerSavedData data = new WirelessPowerSavedData("GTNR_WirelessPowerContracts");
        List<UUID> sources = data.sources();
        require(!sources.contains(null), "an ownerless global energy entry must not become a network source");
        require(sources.contains(first) && sources.contains(second), "real owners must remain listed");
        require(data.name(null).isEmpty(), "an ownerless account must render without a name");
        require(
            data.name(first)
                .equals(first.toString().substring(0, 8)),
            "an unknown player name must fall back to the UUID prefix");

        UUID missing = UUID.randomUUID();
        long missingBalance = WirelessNetworkManager.getUserEU(missing).longValueExact();
        require(WirelessPowerTransfer.offeredAmperes(32, 1, 32, missingBalance) == 0, "missing source offers no EU");
        require(!GlobalVariableStorage.GlobalEnergy.containsKey(missing), "reading a missing source must not create it");
        checkAccess(data, first, second);
        checkTransferRate();
        GlobalVariableStorage.GlobalEnergy.clear();
        System.out.println("Wireless power contracts passed");
    }

    private static void checkAccess(WirelessPowerSavedData data, UUID user, UUID leader) {
        UUID outsider = UUID.randomUUID();
        require(data.canUseSource(user, user), "own team can supply power without approval");
        require(!data.canUseSource(user, leader), "external power requires approval");
        require(data.requestAccess(user, leader), "first request should be accepted");
        require(!data.requestAccess(user, leader), "duplicate request should be ignored");
        require(!data.canUseSource(user, leader), "pending request must not allow power");
        require(!data.respondToRequest(outsider, user, true), "another player cannot approve the request");

        NBTTagCompound pending = new NBTTagCompound();
        data.writeToNBT(pending);
        data = new WirelessPowerSavedData();
        data.readFromNBT(pending);
        require(data.pendingRequests(leader).equals(List.of(user)), "pending requests must survive reload");
        require(data.respondToRequest(leader, user, false), "leader can decline the request");
        require(data.sourceAccess(user, leader) == SourceAccess.AVAILABLE, "declining must not allow power");
        require(data.requestAccess(user, leader), "declined requests can be submitted again");
        require(data.respondToRequest(leader, user, true), "leader can approve the request");

        NBTTagCompound granted = new NBTTagCompound();
        data.writeToNBT(granted);
        data.readFromNBT(granted);
        require(data.canUseSource(user, leader), "approved access must survive reload");
        require(data.approvedUsers(leader).equals(List.of(user)), "leader can see approved users");
        require(!data.canUseSource(outsider, leader), "a grant is scoped to the requester");
        require(data.revokeAccess(leader, user), "leader can revoke access");
        require(!data.canUseSource(user, leader), "revocation must immediately deny power");

        UUID teamConnection = UUID.randomUUID();
        UUID legacyConnection = UUID.randomUUID();
        NBTTagList connections = new NBTTagList();
        connections.appendTag(connectionTag(teamConnection, user, user));
        connections.appendTag(connectionTag(legacyConnection, user, leader));
        var legacy = new NBTTagCompound();
        legacy.setTag("connections", connections);
        data.readFromNBT(legacy);
        require(!data.canUseSource(user, data.connection(legacyConnection).powerSource()), "legacy foreign links need approval");
        // Both the native /sp and /gt global_energy_join commands update this team mapping.
        SpaceProjectManager.putInTeam(user, leader);
        require(data.canUseSource(user, leader), "native team join must allow access immediately");
        require(data.connection(teamConnection).powerSource().equals(leader), "own-team devices must follow a native join");

        SpaceProjectManager.putInTeam(user, user);
        require(!data.canUseSource(user, leader), "native leave must remove implicit access immediately");
        require(data.connection(teamConnection).powerSource().equals(user), "own-team devices must follow a native leave");

        require(data.requestAccess(user, leader), "external source permits an access request");
        require(data.respondToRequest(leader, user, true), "leader can grant access");
        SpaceProjectManager.putInTeam(leader, user);
        require(!data.canUseSource(user, leader), "an old leader's grant must not follow them to another account");
    }

    private static NBTTagCompound connectionTag(UUID id, UUID owner, UUID source) {
        var tag = new NBTTagCompound();
        tag.setString("id", id.toString());
        tag.setString("owner", owner.toString());
        tag.setString("source", source.toString());
        return tag;
    }

    private static void checkTransferRate() {
        WirelessPowerTransfer.TransferRate rate = new WirelessPowerTransfer.TransferRate();
        long[] accepted = new long[120];
        for (int tick = 0; tick < accepted.length; tick++) {
            if (tick >= 4 && tick < 35) accepted[tick] = (tick + 1) * 32L;
            if (tick == 44 || tick == 64 || tick == 91) accepted[tick] = 128;
            if (accepted[tick] > 0) rate.record(tick, accepted[tick]);

            long total = 0;
            for (int sample = Math.max(0, tick - 19); sample <= tick; sample++) total += accepted[sample];
            require(rate.average(tick) == total / 20.0, "incorrect average EU/t at tick " + tick);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
