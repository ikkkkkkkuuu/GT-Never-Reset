package com.xyp.gtneverreset.client.render;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.world.WorldEvent;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

import com.xyp.gtneverreset.common.machine.multiblock.SunwellController;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;

@SideOnly(Side.CLIENT)
public final class SunwellRenderer {

    public static final SunwellRenderer INSTANCE = new SunwellRenderer();

    private static final int SCAN_INTERVAL = 10;
    private static final int RENDER_DISTANCE = 64;
    private static final double RENDER_DISTANCE_SQUARED = RENDER_DISTANCE * RENDER_DISTANCE;
    private static final double WATER_DEPTH = 0.8D;
    private static final double PYLON_OFFSET = 4.0D;
    private static final double PYLON_TOP = 2.15D;
    private static final int PULSE_TICKS = 80;
    private static final double TAU = 2 * Math.PI;

    private final Map<SunwellController, Appearance> wells = new IdentityHashMap<>();
    private final Set<SunwellController> tracked = Collections.newSetFromMap(new IdentityHashMap<>());
    private World cachedWorld;
    private long clientTick;
    private long nextScan;

    private SunwellRenderer() {}

    public void track(SunwellController controller) {
        World world = controller.getBaseMetaTileEntity()
            .getWorld();
        if (world == null || world != Minecraft.getMinecraft().theWorld) return;
        if (world != cachedWorld) reset(world);
        if (tracked.add(controller) || controller.hasVisibleWater() && !wells.containsKey(controller))
            nextScan = Long.MIN_VALUE;
    }

    public void untrack(SunwellController controller) {
        tracked.remove(controller);
        wells.remove(controller);
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (event.world == cachedWorld) reset(null);
    }

    @SubscribeEvent
    public void onRenderWorld(RenderWorldLastEvent event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        Entity camera = minecraft.renderViewEntity;
        World world = minecraft.theWorld;
        if (world != cachedWorld) reset(world);
        if (world == null || camera == null || tracked.isEmpty()) return;
        updateAppearances(world, camera);
        if (wells.isEmpty()) return;

        float partial = event.partialTicks;
        double time = clientTick + partial;
        double cameraX = lerp(camera.lastTickPosX, camera.posX, partial);
        double cameraY = lerp(camera.lastTickPosY, camera.posY, partial);
        double cameraZ = lerp(camera.lastTickPosZ, camera.posZ, partial);
        int textureUnit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);

        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        try {
            OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthFunc(GL11.GL_LEQUAL);
            GL11.glDepthMask(false);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glShadeModel(GL11.GL_SMOOTH);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);

            Tessellator mesh = Tessellator.instance;
            mesh.startDrawingQuads();
            for (Appearance well : wells.values()) {
                if (!well.isVisible(cameraX, cameraY, cameraZ)) continue;
                double power = lerp(well.previousPower, well.power, partial);
                if (power == 0) continue;
                double surface = lerp(well.previousFill, well.fill, partial) * WATER_DEPTH;
                drawGoldenWater(
                    mesh,
                    well.x - cameraX,
                    well.y + surface - cameraY - 0.002D,
                    well.z - cameraZ,
                    time,
                    power);
            }
            mesh.draw();

            GL11.glEnable(GL11.GL_TEXTURE_2D);
            IIcon water = Blocks.water.getIcon(1, 0);
            minecraft.getTextureManager()
                .bindTexture(TextureMap.locationBlocksTexture);
            mesh.startDrawingQuads();
            for (Appearance well : wells.values()) {
                if (!well.isVisible(cameraX, cameraY, cameraZ)) continue;
                double surface = lerp(well.previousFill, well.fill, partial) * WATER_DEPTH;
                double power = lerp(well.previousPower, well.power, partial);
                drawWater(
                    mesh,
                    water,
                    well,
                    well.x - cameraX,
                    well.y + surface - cameraY,
                    well.z - cameraZ,
                    time,
                    power);
            }
            mesh.draw();

            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
            mesh.startDrawingQuads();
            for (Appearance well : wells.values()) {
                if (well.power == 0 && well.previousPower == 0 || !well.isVisible(cameraX, cameraY, cameraZ)) continue;
                double surface = lerp(well.previousFill, well.fill, partial) * WATER_DEPTH;
                double power = lerp(well.previousPower, well.power, partial);
                drawAura(mesh, well.x - cameraX, well.y - cameraY, well.z - cameraZ, surface, time, power);
            }
            mesh.draw();
        } finally {
            GL11.glPopAttrib();
            OpenGlHelper.setActiveTexture(textureUnit);
        }
    }

    private void updateAppearances(World world, Entity camera) {
        long tick = world.getTotalWorldTime();
        if (tick == clientTick) return;

        long previousTick = clientTick;
        clientTick = tick;
        if (tick >= nextScan || tick < previousTick) {
            scanWells(world, camera);
            nextScan = tick + SCAN_INTERVAL;
        }

        int elapsed = previousTick == Long.MIN_VALUE ? 1 : (int) Math.max(1, Math.min(20, tick - previousTick));
        for (Appearance well : wells.values()) {
            boolean hasWater = well.controller.hasVisibleWater();
            well.previousFill = well.fill;
            well.fill = approach(well.fill, hasWater ? well.controller.getBasinFill() : 0, 0.1D * elapsed);
            well.previousPower = well.power;
            well.power = approach(well.power, hasWater && well.tile.isActive() ? 1 : 0, elapsed / 20.0D);
        }
    }

    private void scanWells(World world, Entity camera) {
        for (var iterator = tracked.iterator(); iterator.hasNext();) {
            SunwellController controller = iterator.next();
            IGregTechTileEntity tile = controller.getBaseMetaTileEntity();
            if (tile == null || tile.isDead() || tile.getWorld() != world || tile.getMetaTileEntity() != controller) {
                iterator.remove();
                continue;
            }
            if (controller.hasVisibleWater() && world.blockExists(tile.getXCoord(), tile.getYCoord(), tile.getZCoord()))
                rememberWell(world, camera, controller, tile);
        }
        wells.values()
            .removeIf(well -> well.lastSeen != clientTick);
    }

    private void rememberWell(World world, Entity camera, SunwellController controller, IGregTechTileEntity tile) {
        double x = controller.getWellX();
        double y = controller.getWellY() - 0.5D;
        double z = controller.getWellZ();
        if (distanceSquared(x - camera.posX, y - camera.posY, z - camera.posZ) > RENDER_DISTANCE_SQUARED) return;

        Appearance well = wells.computeIfAbsent(controller, ignored -> new Appearance(controller, tile));
        well.lastSeen = clientTick;
        well.x = x;
        well.y = y;
        well.z = z;
        int bx = (int) Math.floor(x);
        int by = (int) Math.floor(y);
        int bz = (int) Math.floor(z);
        well.waterColor = Blocks.water.colorMultiplier(world, bx, by, bz);
        well.waterLight = 0.35D + 0.65D * world.getLightBrightness(bx, by, bz);
    }

    private void reset(World world) {
        tracked.clear();
        wells.clear();
        cachedWorld = world;
        clientTick = Long.MIN_VALUE;
        nextScan = Long.MIN_VALUE;
    }

    private static void drawGoldenWater(Tessellator mesh, double x, double y, double z, double time, double power) {
        for (int row = -2; row <= 2; row++) {
            for (int column = -2; column <= 2; column++) {
                double left = column - 0.5D;
                double near = row - 0.5D;
                goldVertex(mesh, x, y, z, left, near + 1, time, power);
                goldVertex(mesh, x, y, z, left + 1, near + 1, time, power);
                goldVertex(mesh, x, y, z, left + 1, near, time, power);
                goldVertex(mesh, x, y, z, left, near, time, power);
            }
        }
    }

    private static void goldVertex(Tessellator mesh, double x, double y, double z, double offsetX, double offsetZ,
        double time, double power) {
        double radius = Math.hypot(offsetX, offsetZ);
        double diffuse = 1 - radius / 3.6D;
        double shimmer = 0.5D + 0.5D * Math.sin(time * 0.11D - radius * 1.45D);
        double gold = 0.82D * diffuse + 0.18D * shimmer;
        mesh.setColorRGBA_F(
            (float) (0.91D + gold * 0.09D),
            (float) (0.48D + gold * 0.35D),
            (float) (0.13D + gold * 0.22D),
            (float) ((0.59D + gold * 0.16D) * power));
        mesh.addVertex(x + offsetX, y, z + offsetZ);
    }

    private static void drawWater(Tessellator mesh, IIcon water, Appearance well, double x, double y, double z,
        double time, double power) {
        double idleRed = ((well.waterColor >> 16) & 255) / 255.0D * well.waterLight;
        double idleGreen = ((well.waterColor >> 8) & 255) / 255.0D * well.waterLight;
        double idleBlue = (well.waterColor & 255) / 255.0D * well.waterLight;
        for (int row = -2; row <= 2; row++) {
            for (int column = -2; column <= 2; column++) {
                double glint = (Math.sin(time * 0.16D - Math.hypot(row, column) * 1.6D) + 1) * 0.5D;
                mesh.setColorRGBA_F(
                    (float) lerp(idleRed, 1, power),
                    (float) lerp(idleGreen, 0.66D + glint * 0.16D, power),
                    (float) lerp(idleBlue, 0.18D + glint * 0.16D, power),
                    (float) lerp(0.82D, 0.45D, power));
                double left = x + column - 0.5D;
                double near = z + row - 0.5D;
                mesh.addVertexWithUV(left, y, near + 1, water.getMinU(), water.getMaxV());
                mesh.addVertexWithUV(left + 1, y, near + 1, water.getMaxU(), water.getMaxV());
                mesh.addVertexWithUV(left + 1, y, near, water.getMaxU(), water.getMinV());
                mesh.addVertexWithUV(left, y, near, water.getMinU(), water.getMinV());
            }
        }
    }

    private static void drawAura(Tessellator mesh, double x, double y, double z, double surface, double time,
        double power) {
        double phase = (time % PULSE_TICKS) / PULSE_TICKS;
        double pulseRadius = 0.3D + phase * 2.12D;
        ring(
            mesh,
            x,
            y + surface + 0.012D,
            z,
            pulseRadius,
            0.08D,
            0,
            TAU,
            32,
            power * Math.sin(Math.PI * phase) * 0.42D);

        double haloY = y + 1.85D + Math.sin(time * 0.07D) * 0.09D;
        double angle = time * 0.027D;
        ring(mesh, x, haloY, z, 0.51D, 0.04D, 0, TAU, 24, power * 0.65D);
        for (int i = 0; i < 4; i++) {
            double ray = angle + i * TAU / 4;
            ring(mesh, x, haloY, z, 0.81D, 0.037D, ray + 0.19D, ray + 1.38D, 7, power * 0.58D);
            ray(mesh, x, haloY, z, ray, power * 0.82D);

            int sideX = (i & 1) == 0 ? -1 : 1;
            int sideZ = (i & 2) == 0 ? -1 : 1;
            double cornerX = x + sideX * PYLON_OFFSET;
            double cornerZ = z + sideZ * PYLON_OFFSET;
            double travel = (phase + 1 - i / 4.0D) % 1;
            double breath = 0.5D + 0.5D * Math.cos(travel * TAU);
            double glow = power * (0.08D + 0.58D * breath * breath);
            ring(mesh, cornerX, y + PYLON_TOP, cornerZ, 0.38D, 0.06D, 0, TAU, 16, glow * 0.72D);
            beam(mesh, cornerX, y + PYLON_TOP, cornerZ, glow * 0.25D);
            trail(mesh, cornerX, y + PYLON_TOP + 0.2D, cornerZ, sideX, sideZ, y + surface + 0.11D, travel, power);
        }
        ember(mesh, x - 0.34D, y + surface, z + 0.29D, (time % 42) / 42.0D, power);
        ember(mesh, x + 0.47D, y + surface, z - 0.27D, ((time + 19) % 53) / 53.0D, power);
    }

    private static void ring(Tessellator mesh, double x, double y, double z, double radius, double width, double from,
        double to, int segments, double alpha) {
        mesh.setColorRGBA_F(1, 0.76F, 0.26F, (float) alpha);
        double cos = Math.cos(from);
        double sin = Math.sin(from);
        double inner = radius - width;
        for (int i = 1; i <= segments; i++) {
            double angle = from + (to - from) * i / segments;
            double nextCos = Math.cos(angle);
            double nextSin = Math.sin(angle);
            mesh.addVertex(x + inner * cos, y, z + inner * sin);
            mesh.addVertex(x + radius * cos, y, z + radius * sin);
            mesh.addVertex(x + radius * nextCos, y, z + radius * nextSin);
            mesh.addVertex(x + inner * nextCos, y, z + inner * nextSin);
            cos = nextCos;
            sin = nextSin;
        }
    }

    private static void ray(Tessellator mesh, double x, double y, double z, double angle, double alpha) {
        double dx = Math.cos(angle);
        double dz = Math.sin(angle);
        mesh.setColorRGBA_F(1, 0.88F, 0.45F, (float) alpha);
        mesh.addVertex(x + dx * 0.64D, y, z + dz * 0.64D);
        mesh.addVertex(x + dx * 0.85D - dz * 0.095D, y, z + dz * 0.85D + dx * 0.095D);
        mesh.addVertex(x + dx * 1.16D, y, z + dz * 1.16D);
        mesh.addVertex(x + dx * 0.85D + dz * 0.095D, y, z + dz * 0.85D - dx * 0.095D);
    }

    private static void beam(Tessellator mesh, double x, double y, double z, double alpha) {
        for (int plane = 0; plane < 2; plane++) {
            double dx = plane == 0 ? 0.15D : 0;
            double dz = plane == 1 ? 0.15D : 0;
            mesh.setColorRGBA_F(1, 0.78F, 0.31F, (float) alpha);
            mesh.addVertex(x - dx, y, z - dz);
            mesh.addVertex(x + dx, y, z + dz);
            mesh.setColorRGBA_F(1, 0.78F, 0.31F, 0);
            mesh.addVertex(x + dx * 0.26D, y + 1.15D, z + dz * 0.26D);
            mesh.addVertex(x - dx * 0.26D, y + 1.15D, z - dz * 0.26D);
        }
    }

    private static void trail(Tessellator mesh, double x, double y, double z, int sideX, int sideZ, double landingY,
        double travel, double power) {
        double front = Math.min(1, travel * 1.25D);
        double back = Math.max(0, travel * 1.25D - 0.25D);
        double frontY = lerp(y, landingY, front) + 0.32D * Math.sin(Math.PI * front);
        double backY = lerp(y, landingY, back) + 0.32D * Math.sin(Math.PI * back);
        double frontX = x - sideX * 2.65D * front;
        double frontZ = z - sideZ * 2.65D * front;
        double backX = x - sideX * 2.65D * back;
        double backZ = z - sideZ * 2.65D * back;
        double dx = sideZ * 0.056D;
        double dz = sideX * 0.056D;
        mesh.setColorRGBA_F(1, 0.72F, 0.21F, 0);
        mesh.addVertex(backX - dx * 0.25D, backY, backZ + dz * 0.25D);
        mesh.addVertex(backX + dx * 0.25D, backY, backZ - dz * 0.25D);
        mesh.setColorRGBA_F(1, 0.86F, 0.42F, (float) (power * Math.sin(Math.PI * travel) * 0.58D));
        mesh.addVertex(frontX + dx, frontY, frontZ - dz);
        mesh.addVertex(frontX - dx, frontY, frontZ + dz);
    }

    private static void ember(Tessellator mesh, double x, double y, double z, double rise, double power) {
        double alpha = power * Math.sin(Math.PI * rise) * 0.42D;
        double emberY = y + 0.08D + rise * 0.72D;
        double size = 0.035D;
        mesh.setColorRGBA_F(1, 0.78F, 0.32F, (float) alpha);
        mesh.addVertex(x - size, emberY, z);
        mesh.addVertex(x, emberY + size * 1.5D, z + size);
        mesh.addVertex(x + size, emberY, z);
        mesh.addVertex(x, emberY - size * 1.5D, z - size);
    }

    private static double approach(double value, double target, double step) {
        return value < target ? Math.min(target, value + step) : Math.max(target, value - step);
    }

    private static double lerp(double from, double to, double progress) {
        return from + (to - from) * progress;
    }

    private static double distanceSquared(double x, double y, double z) {
        return x * x + y * y + z * z;
    }

    private static final class Appearance {

        private final SunwellController controller;
        private final IGregTechTileEntity tile;
        private long lastSeen;
        private double x, y, z;
        private int waterColor;
        private double waterLight;
        private double previousFill, fill;
        private double previousPower, power;

        private Appearance(SunwellController controller, IGregTechTileEntity tile) {
            this.controller = controller;
            this.tile = tile;
        }

        private boolean isVisible(double cameraX, double cameraY, double cameraZ) {
            return (fill > 0 || previousFill > 0) && controller.hasVisibleWater()
                && !tile.isDead()
                && distanceSquared(x - cameraX, y - cameraY, z - cameraZ) <= RENDER_DISTANCE_SQUARED;
        }
    }
}
