package com.xyp.gtneverreset.loader;

import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.MinecraftForge;

import com.xyp.gtneverreset.common.flux.FluxTransferScheduler;
import com.xyp.gtneverreset.common.wireless.WirelessAutoConnect;
import com.xyp.gtneverreset.common.wireless.WirelessChannelManager;
import com.xyp.gtneverreset.common.wireless.WirelessComputationNetwork;
import com.xyp.gtneverreset.common.wireless.WirelessMonitorService;
import com.xyp.gtneverreset.common.world.WirelessPowerEvents;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import tectech.util.CommonValues;

public final class WirelessLoader implements IContentLoader {

    @Override
    public void init() {
        var eventBus = FMLCommonHandler.instance()
            .bus();
        MinecraftForge.EVENT_BUS.register(WirelessChannelManager.INSTANCE);
        eventBus.register(WirelessChannelManager.INSTANCE);
        MinecraftForge.EVENT_BUS.register(WirelessAutoConnect.INSTANCE);
        MinecraftForge.EVENT_BUS.register(WirelessPowerEvents.INSTANCE);
        eventBus.register(WirelessPowerEvents.INSTANCE);
        eventBus.register(this);
    }

    @SubscribeEvent
    public void finishComputationCycle(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && MinecraftServer.getServer()
            .getTickCounter() % 20 == CommonValues.MOVE_AT) WirelessComputationNetwork.finishCycle();
    }

    @Override
    public void serverStarting(FMLServerStartingEvent event) {
        WirelessMonitorService.reset();
    }

    @Override
    public void serverStopped() {
        WirelessComputationNetwork.clear();
        WirelessPowerEvents.INSTANCE.clear();
        WirelessMonitorService.reset();
        FluxTransferScheduler.clear();
        WirelessChannelManager.clear();
    }
}
