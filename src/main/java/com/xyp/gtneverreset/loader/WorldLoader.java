package com.xyp.gtneverreset.loader;

import net.minecraftforge.common.MinecraftForge;

import com.xyp.gtneverreset.common.wireless.WirelessMonitorService;
import com.xyp.gtneverreset.common.world.MagnetPickup;
import com.xyp.gtneverreset.common.world.SunwellAura;
import com.xyp.gtneverreset.common.world.ToolBeltEvents;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;

public final class WorldLoader implements IContentLoader {

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        var eventBus = FMLCommonHandler.instance()
            .bus();
        eventBus.register(MagnetPickup.INSTANCE);
        eventBus.register(new WirelessMonitorService());
        MinecraftForge.EVENT_BUS.register(SunwellAura.INSTANCE);
        eventBus.register(SunwellAura.INSTANCE);
        ToolBeltEvents toolBeltEvents = new ToolBeltEvents();
        MinecraftForge.EVENT_BUS.register(toolBeltEvents);
        eventBus.register(toolBeltEvents);
    }

    @Override
    public void serverStarting(FMLServerStartingEvent event) {
        MagnetPickup.INSTANCE.clear();
    }

    @Override
    public void serverStopped() {
        MagnetPickup.INSTANCE.clear();
    }
}
