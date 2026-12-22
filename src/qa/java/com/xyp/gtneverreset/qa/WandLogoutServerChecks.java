package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import net.minecraft.item.ItemStack;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.util.FakePlayer;

import com.mojang.authlib.GameProfile;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.crafting.quantum.ae2.QuantumCraftingMode;
import com.xyp.gtneverreset.common.packet.QuantumCraftingModePacket;
import com.xyp.gtneverreset.common.wand.UniversalWandProtectionHandler;
import com.xyp.gtneverreset.loader.ItemLoader;

import appeng.api.networking.security.PlayerSource;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.handshake.NetworkDispatcher;
import cpw.mods.fml.common.network.internal.FMLProxyPacket;
import cpw.mods.fml.relauncher.Side;
import io.netty.channel.embedded.EmbeddedChannel;

// Run with -I src/qa/resources/projector-dedicated-server-qa.init.gradle -PwandLogoutChecks :runServer25
@Mod(modid = "wandlogoutqa", name = "Wand logout QA", version = "1", dependencies = "required-after:gtneverreset")
public final class WandLogoutServerChecks {

    private FakePlayer viewer;
    private FMLProxyPacket reset;

    @Mod.EventHandler
    public void ready(FMLServerStartedEvent event) {
        var server = MinecraftServer.getServer();
        var world = server.worldServerForDimension(0);
        var leaving = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "Leaving"));
        viewer = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "Viewer"));
        var network = new NetworkManager(false);
        new EmbeddedChannel(network);
        var handler = new NetHandlerPlayServer(server, network, viewer);
        var dispatcher = new NetworkDispatcher(network, server.getConfigurationManager()) {

            @Override
            public void rejectHandshake(String reason) {
                throw new AssertionError("next player disconnected: " + reason);
            }

            @Override
            public void sendProxy(FMLProxyPacket message) {
                reset = message;
            }
        };
        network.channel()
            .attr(NetworkDispatcher.FML_DISPATCHER)
            .set(dispatcher);
        var protection = new UniversalWandProtectionHandler();
        // FML temporarily clears the play handler during login. A rejected login still fires logout.
        leaving.playerNetServerHandler = null;
        protection.onLogout(new PlayerEvent.PlayerLoggedOutEvent(leaving));
        var request = (FMLProxyPacket) NetworkRegistry.INSTANCE.getChannel(GTNeverReset.MODID, Side.CLIENT)
            .generatePacketFrom(new QuantumCraftingModePacket(true));
        request.setTarget(Side.SERVER);
        request.setDispatcher(dispatcher);
        request.processPacket(handler);

        // A previously protected player must still disappear from nearby clients' protection caches.
        leaving.inventory.mainInventory[0] = new ItemStack(ItemLoader.universalWand);
        protection.onTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.START, leaving));
        viewer.setPosition(leaving.posX, leaving.posY, leaving.posZ);
        world.playerEntities.add(leaving);
        world.playerEntities.add(viewer);
        try {
            protection.onLogout(new PlayerEvent.PlayerLoggedOutEvent(leaving));
            NetworkRegistry.INSTANCE.getChannel(GTNeverReset.MODID, Side.SERVER)
                .checkException();
            if (reset == null) throw new AssertionError("nearby viewer did not receive the reset");
            var payload = reset.payload()
                .duplicate();
            payload.readByte();
            UUID id = new UUID(payload.readLong(), payload.readLong());
            if (!leaving.getUniqueID()
                .equals(id) || payload.readBoolean() || payload.readBoolean())
                throw new AssertionError("wrong player or protection flags");
        } finally {
            world.playerEntities.remove(viewer);
            world.playerEntities.remove(leaving);
        }
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END) return;
        FMLCommonHandler.instance()
            .bus()
            .unregister(this);
        if (!QuantumCraftingMode.isEnabled(new PlayerSource(viewer, null)))
            throw new AssertionError("next player's crafting mode request was not handled");
        Files.writeString(Path.of(System.getProperty("gtnr.projector.server.result")), "PASS\n");
        MinecraftServer.getServer()
            .initiateShutdown();
    }
}
