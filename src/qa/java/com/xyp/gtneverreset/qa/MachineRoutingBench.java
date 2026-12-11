package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;

import net.minecraft.server.MinecraftServer;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

@Mod(
    modid = "gtnrmachineroutingbench",
    name = "Machine and routing performance checks",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class MachineRoutingBench {

    private int ticks;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END || ++ticks != 40) return;
        var server = MinecraftServer.getServer();
        var world = server.worldServerForDimension(0);
        Path output = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            String machines = MachinePerformanceChecks.run(world);
            String routing = RoutingPerformanceChecks.run(world);
            Files.writeString(output, "PASS\n" + machines + "\n" + routing + "\n");
        } catch (Throwable failure) {
            Files.writeString(output, "FAIL\n" + failure);
            failure.printStackTrace();
        } finally {
            server.initiateShutdown();
        }
    }
}
