package com.xyp.gtneverreset.common.world;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleFunction;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.world.WorldEvent;

import com.xyp.gtneverreset.common.machine.multiblock.SunwellController;
import com.xyp.gtneverreset.compat.botania.SunwellBotania;
import com.xyp.gtneverreset.compat.thaumcraft.SunwellThaumcraft;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

public final class SunwellAura {

    public static final SunwellAura INSTANCE = new SunwellAura();
    public static final int RADIUS = 1024;

    private static final int INTERVAL_TICKS = 20;
    private static final int RADIUS_SQUARED = RADIUS * RADIUS;

    private final Map<WorldServer, Set<SunwellController>> activeWells = new HashMap<>();

    private SunwellAura() {}

    public void setActive(WorldServer world, SunwellController controller, boolean active) {
        if (active) {
            activeWells.computeIfAbsent(world, ignored -> new HashSet<>())
                .add(controller);
            return;
        }
        Set<SunwellController> wells = activeWells.get(world);
        if (wells != null) wells.remove(controller);
    }

    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer world)
            || world.getTotalWorldTime() % INTERVAL_TICKS != 0) return;
        Set<SunwellController> active = activeWells.get(world);
        if (active == null || active.isEmpty()) return;

        active.removeIf(well -> !isLoaded(world, well));
        if (active.isEmpty()) return;
        List<WellCenter> centers = new ArrayList<>(active.size());
        for (SunwellController well : active) {
            if (well.canEmitAura()) {
                centers.add(new WellCenter(well.getWellX(), well.getWellY(), well.getWellZ()));
            }
        }
        if (centers.isEmpty()) return;

        for (Object entity : world.playerEntities) {
            if (!(entity instanceof EntityPlayerMP player) || !player.isEntityAlive()) continue;
            double strength = strengthAt(centers, player.posX, player.posY, player.posZ);
            if (strength <= 0) continue;
            int effects = SunwellThaumcraft.apply(player, strength, INTERVAL_TICKS);
            showPlayerEffects(world, player, effects);
        }
        ToDoubleFunction<TileEntity> tileStrength = tile -> strengthAt(
            centers,
            tile.xCoord + 0.5,
            tile.yCoord + 0.5,
            tile.zCoord + 0.5);
        SunwellBotania.apply(world, tileStrength, INTERVAL_TICKS);
        SunwellThaumcraft.applyWorkbenches(world, tileStrength, INTERVAL_TICKS);
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (event.world instanceof WorldServer world) activeWells.remove(world);
    }

    private static boolean isLoaded(WorldServer world, SunwellController well) {
        var tile = well.getBaseMetaTileEntity();
        if (tile == null || tile.isDead()) return false;
        int x = tile.getXCoord();
        int z = tile.getZCoord();
        return world.getChunkProvider()
            .chunkExists(x >> 4, z >> 4) && world.getTileEntity(x, tile.getYCoord(), z) == tile;
    }

    private static double strengthAt(List<WellCenter> centers, double x, double y, double z) {
        double nearestSquared = RADIUS_SQUARED;
        for (WellCenter center : centers) {
            double dx = x - center.x;
            double dy = y - center.y;
            double dz = z - center.z;
            nearestSquared = Math.min(nearestSquared, dx * dx + dy * dy + dz * dz);
        }
        return 1.0 - Math.sqrt(nearestSquared) / RADIUS;
    }

    private static void showPlayerEffects(WorldServer world, EntityPlayerMP player, int effects) {
        if ((effects & SunwellThaumcraft.CHARGED) != 0) {
            world.func_147487_a("flame", player.posX, player.posY + 1.0, player.posZ, 2, 0.23, 0.12, 0.23, 0.01);
        }
        if ((effects & SunwellThaumcraft.NORMAL_CLEANSED) != 0) {
            // #tr gtnr.machine.sunwell.normal_cleansed
            // # The Sunwell cleansed 1 point of normal Warp.
            // # zh_CN 太阳之井净化了 1 点普通扭曲。
            player.addChatMessage(new ChatComponentTranslation("gtnr.machine.sunwell.normal_cleansed"));
            world.func_147487_a("smoke", player.posX, player.posY + 0.75, player.posZ, 9, 0.35, 0.4, 0.35, 0.015);
        }
        if ((effects & SunwellThaumcraft.PERMANENT_CLEANSED) != 0) {
            // #tr gtnr.machine.sunwell.permanent_cleansed
            // # The Sunwell cleansed 1 point of permanent Warp.
            // # zh_CN 太阳之井净化了 1 点永久扭曲。
            player.addChatMessage(new ChatComponentTranslation("gtnr.machine.sunwell.permanent_cleansed"));
            for (int point = 0; point < 20; point++) {
                double angle = point * Math.PI / 10;
                world.func_147487_a(
                    "flame",
                    player.posX + Math.cos(angle) * 0.8,
                    player.posY + 0.12,
                    player.posZ + Math.sin(angle) * 0.8,
                    1,
                    0,
                    0,
                    0,
                    0.01);
            }
        }
    }

    private record WellCenter(double x, double y, double z) {}
}
