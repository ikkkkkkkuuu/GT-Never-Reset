package com.xyp.gtneverreset.loader;

import com.xyp.gtneverreset.common.packet.NetWorkHandler;

import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;

public final class NetworkLoader implements IContentLoader {

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        NetWorkHandler.register();
    }

    @Override
    public void serverStarting(FMLServerStartingEvent event) {
        NetWorkHandler.startServer(event.getServer());
    }

    @Override
    public void serverStopping() {
        NetWorkHandler.stopServer();
    }
}
