package com.xyp.gtneverreset.common.wireless;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.math.BigInteger;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.chunk.IChunkProvider;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import com.xyp.gtneverreset.client.render.WirelessConnectorRenderer;
import com.xyp.gtneverreset.common.wireless.WirelessPowerSavedData.Connection;
import com.xyp.gtneverreset.common.wireless.WirelessPowerSavedData.SourceAccess;

import gregtech.common.misc.GlobalVariableStorage;
import gregtech.common.misc.WirelessNetworkManager;
import gregtech.common.misc.spaceprojects.SpaceProjectManager;

public final class WirelessPowerContracts {

    public static void main(String[] args) throws ReflectiveOperationException, IOException {
        UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        GlobalVariableStorage.GlobalEnergy.clear();
        GlobalVariableStorage.GlobalEnergy.put(null, BigInteger.ZERO);
        GlobalVariableStorage.GlobalEnergy.put(first, BigInteger.ONE);
        GlobalVariableStorage.GlobalEnergy.put(second, BigInteger.TEN);

        WirelessPowerSavedData data = new WirelessPowerSavedData("GTNR_WirelessPowerContracts");
        List<UUID> sources = data.sources();
        require(!sources.contains(null), "an ownerless global energy entry must not become a network source");
        require(sources.contains(first) && sources.contains(second), "real owners must remain listed");
        require(
            data.name(null)
                .isEmpty(),
            "an ownerless account must render without a name");
        require(
            data.name(first)
                .equals(
                    first.toString()
                        .substring(0, 8)),
            "an unknown player name must fall back to the UUID prefix");

        UUID missing = UUID.randomUUID();
        long missingBalance = WirelessNetworkManager.getUserEU(missing)
            .longValueExact();
        require(WirelessPowerTransfer.offeredAmperes(32, 1, 32, missingBalance) == 0, "missing source offers no EU");
        require(
            !GlobalVariableStorage.GlobalEnergy.containsKey(missing),
            "reading a missing source must not create it");
        checkAccess(data, first, second);
        checkTransferRate();
        checkIndexes();
        checkConnectorScan();
        checkMonitorSamples();
        checkManipulatorPlacementHooks();
        GlobalVariableStorage.GlobalEnergy.clear();
        System.out.println("Wireless power contracts passed");
    }

    private static void checkManipulatorPlacementHooks() throws IOException {
        String placeBlockAtDesc = "(Lnet/minecraft/item/ItemStack;Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;IIIIFFFI)Z";
        require(
            invokesMethod(
                "/com/recursive_pineapple/matter_manipulator/common/building/PendingBuild.class",
                "tryPlaceBlocks",
                "net/minecraft/item/ItemBlock",
                "placeBlockAt",
                placeBlockAtDesc),
            "PendingBuild.tryPlaceBlocks must invoke ItemBlock.placeBlockAt for MixinPendingBuildWirelessPower");
        require(
            invokesMethod(
                "/com/recursive_pineapple/matter_manipulator/common/building/fsm/FSMBuild.class",
                "placeBlock",
                "net/minecraft/item/ItemBlock",
                "placeBlockAt",
                placeBlockAtDesc),
            "FSMBuild.placeBlock must invoke ItemBlock.placeBlockAt for MixinFSMBuildWirelessPower");
        require(
            WirelessPowerContracts.class.getResource(
                "/com/xyp/gtneverreset/mixins/late/matterManipulator/MixinFSMBuildWirelessPower.class") != null,
            "MixinFSMBuildWirelessPower must be compiled into the main source set");
    }

    private static boolean invokesMethod(String classResource, String callerMethod, String owner, String name,
        String descriptor) throws IOException {
        try (var input = WirelessPowerContracts.class.getResourceAsStream(classResource)) {
            if (input == null) return false;
            boolean[] found = { false };
            new ClassReader(input).accept(new ClassVisitor(Opcodes.ASM5) {

                @Override
                public MethodVisitor visitMethod(int access, String methodName, String methodDesc, String signature,
                    String[] exceptions) {
                    if (!methodName.equals(callerMethod)) return null;
                    return new MethodVisitor(Opcodes.ASM5) {

                        @Override
                        public void visitMethodInsn(int opcode, String targetOwner, String targetName,
                            String targetDesc, boolean itf) {
                            if (targetOwner.equals(owner) && targetName.equals(name) && targetDesc.equals(descriptor)) {
                                found[0] = true;
                            }
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return found[0];
        }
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
        require(
            data.pendingRequests(leader)
                .equals(List.of(user)),
            "pending requests must survive reload");
        require(data.respondToRequest(leader, user, false), "leader can decline the request");
        require(data.sourceAccess(user, leader) == SourceAccess.AVAILABLE, "declining must not allow power");
        require(data.requestAccess(user, leader), "declined requests can be submitted again");
        require(data.respondToRequest(leader, user, true), "leader can approve the request");

        NBTTagCompound granted = new NBTTagCompound();
        data.writeToNBT(granted);
        data.readFromNBT(granted);
        require(data.canUseSource(user, leader), "approved access must survive reload");
        require(
            data.approvedUsers(leader)
                .equals(List.of(user)),
            "leader can see approved users");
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
        require(
            !data.canUseSource(
                user,
                data.connection(legacyConnection)
                    .powerSource()),
            "legacy foreign links need approval");
        // Both the native /sp and /gt global_energy_join commands update this team mapping.
        SpaceProjectManager.putInTeam(user, leader);
        require(data.canUseSource(user, leader), "native team join must allow access immediately");
        require(
            data.connection(teamConnection)
                .powerSource()
                .equals(leader),
            "own-team devices must follow a native join");

        SpaceProjectManager.putInTeam(user, user);
        require(!data.canUseSource(user, leader), "native leave must remove implicit access immediately");
        require(
            data.connection(teamConnection)
                .powerSource()
                .equals(user),
            "own-team devices must follow a native leave");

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

    private static void checkIndexes() throws ReflectiveOperationException {
        UUID alice = UUID.randomUUID(), bob = UUID.randomUUID();
        UUID first = UUID.randomUUID(), second = UUID.randomUUID(), other = UUID.randomUUID();
        var data = new WirelessPowerSavedData();
        data.readFromNBT(
            bindings(
                binding(first, bob, 8, 2),
                binding(second, bob, 8, -8),
                binding(first, alice, 8, -9),
                binding(other, alice, 9, -9)));
        require(
            data.connections(alice)
                .equals(List.of(data.connection(first), data.connection(other))),
            "offline devices retain owner order after duplicate IDs are reconciled");
        require(
            data.connections(bob)
                .equals(List.of(data.connection(second))),
            "duplicate ID left a stale owner");
        require(
            data.connectionSnapshots(alice)
                .stream()
                .allMatch(row -> row.tile() == null && row.averageTransfer() == 0),
            "unloaded devices must be offline without being removed");
        data.remove(first, bob);
        require(data.connection(first) != null, "another owner removed a connection");

        // Exercise the same two-step index updates as a Matter Manipulator swap, without a live Forge world.
        var move = WirelessPowerSavedData.class.getDeclaredMethod("moveConnection", Connection.class, Connection.class);
        move.setAccessible(true);
        var swap = new WirelessPowerSavedData();
        swap.readFromNBT(bindings(binding(first, alice, 8, -8), binding(second, bob, 8, -9)));
        move.invoke(data, data.connection(first), swap.connection(first));
        move.invoke(data, data.connection(second), swap.connection(second));
        require(
            data.connections(alice)
                .equals(List.of(swap.connection(first), data.connection(other))),
            "moving a receiver must not reorder the owner's devices");
        require(
            data.connection(second) == swap.connection(second),
            "moving onto an occupied position lost its receiver");

        var replace = WirelessPowerSavedData.class.getDeclaredMethod("replaceAtPosition", Connection.class);
        replace.setAccessible(true);
        UUID third = UUID.randomUUID();
        var replacement = new WirelessPowerSavedData();
        replacement.readFromNBT(bindings(binding(third, alice, 8, -9)));
        replace.invoke(data, replacement.connection(third));
        require(
            data.connections(bob)
                .isEmpty() && data.connection(second) == null,
            "replaced receiver still indexed");
        require(
            data.connections(alice)
                .equals(List.of(data.connection(first), data.connection(other), data.connection(third))),
            "replacement crossed a dimension boundary or removed a moved receiver");
        data.remove(first, alice);
        require(
            data.connection(first) == null && data.connections(alice)
                .size() == 2,
            "unbinding left a stale index");

        var saved = new NBTTagCompound();
        data.writeToNBT(saved);
        data.readFromNBT(saved);
        var copy = new NBTTagCompound();
        data.writeToNBT(copy);
        require(saved.equals(copy), "derived indexes must not change the saved format or order");
        require(
            data.connections(alice)
                .equals(List.of(data.connection(other), data.connection(third))),
            "reload did not rebuild the owner index");
        data.readFromNBT(bindings(binding(first, bob, 8, -9), binding(second, alice, 8, -9)));
        replace.invoke(data, replacement.connection(third));
        require(
            data.connection(first) == null && data.connection(second) == null
                && data.connections(bob)
                    .isEmpty()
                && data.connections(alice)
                    .equals(List.of(replacement.connection(third))),
            "all stale bindings at a single position must be replaced");
    }

    private static NBTTagCompound binding(UUID id, UUID owner, int dimension, int x) {
        var tag = connectionTag(id, owner, owner);
        tag.setInteger("dimension", dimension);
        tag.setInteger("x", x);
        tag.setInteger("y", 70);
        tag.setInteger("z", -500);
        return tag;
    }

    private static NBTTagCompound bindings(NBTTagCompound... tags) {
        var data = new NBTTagCompound();
        var connections = new NBTTagList();
        for (var tag : tags) connections.appendTag(tag);
        data.setTag("connections", connections);
        return data;
    }

    private static void checkConnectorScan() throws ReflectiveOperationException {
        var visited = new HashSet<Long>();
        var chunks = (IChunkProvider) Proxy.newProxyInstance(
            IChunkProvider.class.getClassLoader(),
            new Class<?>[] { IChunkProvider.class },
            (proxy, method, args) -> {
                require(
                    method.getName()
                        .equals("chunkExists"),
                    "connector scan requested an unloaded chunk");
                int x = (int) args[0], z = (int) args[1];
                require(x >= -5 && x <= 3 && z >= -3 && z <= 5, "connector scan exceeded the original bounds");
                require(visited.add((long) x << 32 | (z & 0xffffffffL)), "duplicate connector chunk lookup");
                return false;
            });
        var scan = WirelessConnectorRenderer.class
            .getDeclaredMethod("scanHosts", IChunkProvider.class, int.class, double.class, double.class);
        scan.setAccessible(true);
        scan.invoke(new WirelessConnectorRenderer(), chunks, 0, -0.1, 16.0);
        require(visited.size() == 81, "connector scan omitted a nearby chunk");
    }

    private static void checkMonitorSamples() {
        var history = new WirelessEnergyHistory();
        UUID owner = UUID.randomUUID();
        BigInteger start = BigInteger.TEN.pow(400)
            .negate();
        history.add(owner, 10, start);
        var first = history.samples();
        history.add(owner, 10, BigInteger.ZERO);
        require(first == history.samples(), "duplicate tick invalidated the monitor cache");
        history.add(owner, 30, start.add(BigInteger.TEN));
        var second = history.samples();
        require(
            first.size() == 1 && second.size() == 2 && second == history.samples(),
            "snapshot not reused or mutated");
        require(
            history.average()
                .doubleValue() == 0.5,
            "high-precision balance delta lost");
        history.add(UUID.randomUUID(), 50, BigInteger.ONE);
        require(
            history.samples()
                .size() == 1 && history.average() == null,
            "team change kept another team's history");
        history.clear();
        require(
            history.samples()
                .isEmpty(),
            "cleared monitor exposed stale samples");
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
