package com.xyp.gtneverreset.common.packet;

import java.util.Queue;
import java.util.concurrent.ArrayBlockingQueue;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.config.ToolsConfig;
import com.xyp.gtnrlib.network.GregTechToolUsePacket;
import com.xyp.gtnrlib.network.PayloadHandler;
import com.xyp.gtnrlib.network.ServerboundPacket;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;

public final class NetWorkHandler {

    private static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel(GTNeverReset.MODID);
    private static final int MAX_QUEUED_ACTIONS = 1024;
    private static final int MAX_ACTIONS_PER_TICK = 64;
    private static final long ACTION_BUDGET_NANOS = 4_000_000L;
    private static final NetWorkHandler INSTANCE = new NetWorkHandler();
    private static volatile ServerActions serverActions;
    private static int nextPacketId;
    private static boolean initialized;

    private NetWorkHandler() {}

    public static synchronized void register() {
        if (initialized) return;
        initialized = true;
        nextPacketId = 0;
        registerServerbound(SwitchGuisPacket.class);
        registerServerbound(TeleportToInterfacePacket.class);
        registerServerbound(ToggleInterfaceVisibilityPacket.class);
        registerServerbound(SendHeldItemToNetworkPacket.class);
        registerServerbound(TerminalItemRequestPacket.class);
        registerServerbound(OpenWirelessCardPacket.class);
        registerServerbound(ToggleWirelessCardPacket.class);
        CHANNEL
            .registerMessage(new PayloadHandler.Client<>(), WirelessHighlightPacket.class, nextPacketId++, Side.CLIENT);
        CHANNEL.registerMessage(
            new PayloadHandler.Client<>(),
            WirelessVisualisationPacket.class,
            nextPacketId++,
            Side.CLIENT);
        registerServerbound(QuantumCraftingModePacket.class);
        registerServerbound(RecursivePatternQueryPacket.class);
        CHANNEL.registerMessage(
            new PayloadHandler.Client<>(),
            QuantumCraftingAvailabilityPacket.class,
            nextPacketId++,
            Side.CLIENT);
        CHANNEL.registerMessage(
            new PayloadHandler.Client<>(),
            QuantumCraftConfirmPacket.class,
            nextPacketId++,
            Side.CLIENT);
        CHANNEL.registerMessage(
            new PayloadHandler.Client<>(),
            RecursivePatternResultPacket.class,
            nextPacketId++,
            Side.CLIENT);
        registerServerbound(ToolBeltSwapPacket.class);
        registerServerbound(ToolBeltResizePacket.class);
        CHANNEL.registerMessage(new PayloadHandler.Client<>(), ToolBeltSyncPacket.class, nextPacketId++, Side.CLIENT);
        registerServerbound(PackagedConnectorPacket.class);
        // ID 17 is reserved for PackagedConnectorPacket.
        nextPacketId = 18;
        CHANNEL.registerMessage(
            new PayloadHandler.Server<>(),
            WirelessMonitorRequestPacket.class,
            nextPacketId++,
            Side.SERVER);
        CHANNEL.registerMessage(
            new PayloadHandler.Client<>(),
            WirelessMonitorSnapshotPacket.class,
            nextPacketId++,
            Side.CLIENT);
        registerServerbound(VeinMiningSettingPacket.class);
        registerServerbound(TerminalMagnetPacket.class);
        // ID 21 is reserved for TerminalMagnetPacket.
        nextPacketId = 22;
        registerServerbound(QuestSkipPacket.class);
        registerServerbound(UniversalWandNetwork.OpenGuiMessage.class);
        registerServerbound(UniversalWandNetwork.ForceBedrockMessage.class);
        CHANNEL.registerMessage(
            new PayloadHandler.Server<>(),
            UniversalWandNetwork.ChainKeyMessage.class,
            nextPacketId++,
            Side.SERVER);
        registerServerbound(UniversalWandNetwork.ChainStartMessage.class);
        // IDs 27 through 31 belonged to the removed wand building packets.
        nextPacketId = 32;
        registerServerbound(UniversalWandNetwork.FlightSpeedMessage.class);
        CHANNEL.registerMessage(
            new PayloadHandler.Client<>(),
            UniversalWandNetwork.FlightSpeedSyncMessage.class,
            nextPacketId++,
            Side.CLIENT);
        CHANNEL.registerMessage(
            new PayloadHandler.Client<>(),
            UniversalWandNetwork.ProtectionSyncMessage.class,
            nextPacketId++,
            Side.CLIENT);
        CHANNEL.registerMessage(
            new PayloadHandler.Client<>(),
            UniversalWandNetwork.AccelerationSyncMessage.class,
            nextPacketId++,
            Side.CLIENT);
        registerServerbound(UniversalWandNetwork.AccelerationManagementMessage.class);
        CHANNEL.registerMessage(
            new PayloadHandler.Client<>(),
            UniversalWandNetwork.AccelerationNoticeMessage.class,
            nextPacketId++,
            Side.CLIENT);
        // Forge 1.7.10 dispatches these markers in the server's inbound packet loop. Keep the vanilla use
        // packet between them so its handled result is visible before granting travel.
        CHANNEL.registerMessage(
            new PayloadHandler.Server<>(),
            UniversalWandNetwork.TravelFallbackRequest.class,
            nextPacketId++,
            Side.SERVER);
        CHANNEL.registerMessage(
            new PayloadHandler.Client<>(),
            UniversalWandNetwork.TravelFallbackGrant.class,
            nextPacketId++,
            Side.CLIENT);
        CHANNEL.registerMessage(
            new PayloadHandler.Server<>(),
            UniversalWandNetwork.TravelFallbackFinish.class,
            nextPacketId++,
            Side.SERVER);
        CHANNEL.registerMessage(
            new PayloadHandler.Client<>(),
            UniversalWandNetwork.FeatureMessage.class,
            nextPacketId++,
            Side.CLIENT);
        // Older servers send these two acknowledgements on the original host channel.
        nextPacketId = GregTechToolUsePacket.register(CHANNEL, nextPacketId);
        if (ToolsConfig.enableMultiblockProjector) {
            registerServerbound(OpenProjectorPacket.class);
            registerServerbound(ProjectorPlanPacket.class);
            registerServerbound(GenerateProjectorPacket.class);
            registerServerbound(GenerateProjectorBatchPacket.class);
        } else {
            // Reserve projector IDs when the item is disabled so later packets keep their IDs.
            nextPacketId += 4;
        }
        CHANNEL.registerMessage(
            new PayloadHandler.Client<>(),
            ProjectorDeploymentPacket.class,
            nextPacketId++,
            Side.CLIENT);
        CHANNEL.registerMessage(
            new PayloadHandler.Client<>(),
            CraftingCompletionPacket.class,
            nextPacketId++,
            Side.CLIENT);
        registerServerbound(CraftingMonitorRequestPacket.class);
        CHANNEL.registerMessage(
            new PayloadHandler.Client<>(),
            CraftingMonitorSnapshotPacket.class,
            nextPacketId++,
            Side.CLIENT);
        registerServerbound(CraftingMonitorCellRequestPacket.class);
        CHANNEL.registerMessage(
            new PayloadHandler.Client<>(),
            CraftingMonitorCellProgressPacket.class,
            nextPacketId++,
            Side.CLIENT);
        registerServerbound(ProjectorBuildActionPacket.class);
        CHANNEL.registerMessage(
            new PayloadHandler.Client<>(),
            ProjectorRemovalAnimationPacket.class,
            nextPacketId++,
            Side.CLIENT);
        registerServerbound(ProjectorRemovalReadyPacket.class);
        registerServerbound(TerminalBookmarkPacket.class);
        registerServerbound(ProjectorHiddenQueryPacket.class);
        CHANNEL.registerMessage(
            new PayloadHandler.Client<>(),
            ProjectorHiddenUpdatePacket.class,
            nextPacketId++,
            Side.CLIENT);
        registerServerbound(ProjectorSurveyPacket.class);
        FMLCommonHandler.instance()
            .bus()
            .register(INSTANCE);
    }

    public static void sendToAllAround(IMessage packet, NetworkRegistry.TargetPoint target) {
        CHANNEL.sendToAllAround(packet, target);
    }

    public static void sendToServer(IMessage packet) {
        CHANNEL.sendToServer(packet);
    }

    public static void sendTo(IMessage packet, EntityPlayerMP player) {
        CHANNEL.sendTo(packet, player);
    }

    public static synchronized void startServer(MinecraftServer server) {
        serverActions = new ServerActions(server, Thread.currentThread(), new ArrayBlockingQueue<>(MAX_QUEUED_ACTIONS));
    }

    public static synchronized void stopServer() {
        ServerActions session = serverActions;
        if (session != null && session.thread() == Thread.currentThread()) {
            serverActions = null;
            session.queue()
                .clear();
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        ServerActions session = serverActions;
        if (session == null || session.thread() != Thread.currentThread()) return;
        long start = System.nanoTime();
        for (int processed = 0; processed < MAX_ACTIONS_PER_TICK && serverActions == session
            && System.nanoTime() - start < ACTION_BUDGET_NANOS; processed++) {
            Runnable action = session.queue()
                .poll();
            if (action == null) break;
            action.run();
        }
    }

    private static <T extends ServerboundPacket> void registerServerbound(Class<T> type) {
        IMessageHandler<T, IMessage> handler = (message, context) -> {
            if (message.isInvalid()) return null;
            ServerActions session = serverActions;
            EntityPlayerMP player = context.getServerHandler().playerEntity;
            if (session == null || !(player.worldObj instanceof WorldServer requestWorld)
                || requestWorld.func_73046_m() != session.server()) return null;
            session.queue()
                .offer(() -> {
                    if (player.isDead || player.worldObj != requestWorld
                        || player.playerNetServerHandler == null
                        || !player.playerNetServerHandler.netManager.isChannelOpen()) return;
                    try {
                        message.handleServer(player);
                    } catch (RuntimeException | LinkageError failure) {
                        GTNeverReset.LOG.warn("could not handle serverbound packet {}", type.getSimpleName(), failure);
                    }
                });
            return null;
        };
        CHANNEL.registerMessage(handler, type, nextPacketId++, Side.SERVER);
    }

    private record ServerActions(MinecraftServer server, Thread thread, Queue<Runnable> queue) {}
}
