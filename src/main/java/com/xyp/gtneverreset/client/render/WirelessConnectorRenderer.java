package com.xyp.gtneverreset.client.render;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.world.WorldEvent;

import org.lwjgl.opengl.GL11;

import com.gtnewhorizon.structurelib.event.BlockChangeNotifier;
import com.xyp.gtneverreset.api.packaged.PackagedTarget;
import com.xyp.gtneverreset.common.block.blocks.BlockOverloadedProvider;
import com.xyp.gtneverreset.common.block.blocks.BlockPackagedProvider;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityOverloadedProvider;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityPackagedProvider;
import com.xyp.gtneverreset.common.item.items.ItemWirelessConnector;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Ports LT's held-connector overlay to Forge 1.7.10: blue bindings, yellow selection/preview,
 * an occluded inner host cube and lines ending at bound face centers. Only loaded hosts are inspected.
 * Connection coordinates are read from the server snapshot without loading target chunks.
 */
@SideOnly(Side.CLIENT)
public final class WirelessConnectorRenderer {

    private static final int BLUE_FACE = 0x600080FF;
    private static final int BLUE_LINE = 0xC00080FF;
    private static final int YELLOW_FACE = 0x60FFFF00;
    private static final int YELLOW_LINE = 0xC0FFFF00;
    private static final int SCAN_RADIUS_CHUNKS = 4;
    private final List<PackagedTarget> hosts = new ArrayList<>();
    private final Map<Chunk, ChunkHosts> byChunk = new IdentityHashMap<>();
    private int scan;
    private final List<TileEntity> visible = new ArrayList<>();
    private World cachedWorld;
    private long nextScan;

    public static void register() {
        var renderer = new WirelessConnectorRenderer();
        MinecraftForge.EVENT_BUS.register(renderer);
        BlockChangeNotifier.addListener((world, chunk, x, y, z, before, after, oldMeta, newMeta) -> {
            if (world.isRemote && world == renderer.cachedWorld
                && (before instanceof BlockPackagedProvider || after instanceof BlockPackagedProvider
                    || before instanceof BlockOverloadedProvider
                    || after instanceof BlockOverloadedProvider))
                renderer.byChunk.remove(chunk);
        });
    }

    /** Releases cached client-world references immediately on disconnect, even without another rendered frame. */
    @SubscribeEvent
    public void unload(WorldEvent.Unload event) {
        if (event.world == cachedWorld) {
            cachedWorld = null;
            byChunk.clear();
            hosts.clear();
            visible.clear();
            nextScan = 0;
        }
    }

    @SubscribeEvent
    public void render(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        World world = mc.theWorld;
        if (world != cachedWorld) {
            cachedWorld = world;
            byChunk.clear();
            hosts.clear();
            nextScan = 0;
        }
        visible.clear();
        if (world == null || mc.thePlayer == null || mc.renderViewEntity == null) return;
        ItemStack held = mc.thePlayer.getHeldItem();
        if (held == null || !(held.getItem() instanceof ItemWirelessConnector)) {
            if (!byChunk.isEmpty()) {
                byChunk.clear();
                hosts.clear();
                nextScan = 0;
            }
            return;
        }
        PackagedTarget selected = ItemWirelessConnector.selection(held);
        if (selected != null) {
            if (!byChunk.isEmpty()) byChunk.clear();
            if (!hosts.isEmpty()) hosts.clear();
            nextScan = 0;
            TileEntity provider = selected.resolve(world);
            if (isProvider(provider) && matchesSelection(held, provider)) visible.add(provider);
        } else {
            if (world.getTotalWorldTime() >= nextScan) {
                nextScan = world.getTotalWorldTime() + 4;
                hosts.clear();
                scanHosts(world.getChunkProvider(), world.provider.dimensionId, mc.thePlayer.posX, mc.thePlayer.posZ);
            }
            for (PackagedTarget host : hosts) {
                TileEntity provider = host.resolve(world);
                if (isProvider(provider) && !provider.isInvalid()) visible.add(provider);
            }
        }
        if (visible.isEmpty()) return;
        PackagedTarget preview = selected == null ? null : preview(mc, visible.get(0));
        Entity camera = mc.renderViewEntity;
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(
                -(camera.lastTickPosX + (camera.posX - camera.lastTickPosX) * event.partialTicks),
                -(camera.lastTickPosY + (camera.posY - camera.lastTickPosY) * event.partialTicks),
                -(camera.lastTickPosZ + (camera.posZ - camera.lastTickPosZ) * event.partialTicks));
            OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glDepthFunc(GL11.GL_GREATER);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            Tessellator t = Tessellator.instance;
            t.startDrawingQuads();
            color(t, selected == null ? 0x800080FF : 0x80FFFF00);
            for (TileEntity provider : visible) {
                for (int face = 0; face < 6; face++) {
                    quad(t, provider.xCoord + .25, provider.yCoord + .25, provider.zCoord + .25, .5, face, 0);
                }
            }
            t.draw();
            GL11.glDepthFunc(GL11.GL_LEQUAL);
            // AE OverlayRenderType's crumbling blend for highlighted faces.
            GL11.glBlendFunc(GL11.GL_DST_COLOR, GL11.GL_SRC_COLOR);
            t.startDrawingQuads();
            color(t, BLUE_FACE);
            for (TileEntity provider : visible) {
                for (PackagedTarget target : connections(provider)) {
                    if (target.dimension == world.provider.dimensionId)
                        quad(t, target.x, target.y, target.z, 1, target.face, .001);
                }
            }
            if (preview != null) {
                color(t, YELLOW_FACE);
                quad(t, preview.x, preview.y, preview.z, 1, preview.face, .001);
            }
            t.draw();
            GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
            GL11.glDepthMask(true);
            GL11.glLineWidth(3);
            t.startDrawing(GL11.GL_LINES);
            color(t, BLUE_LINE);
            for (TileEntity provider : visible) {
                for (PackagedTarget target : connections(provider)) {
                    if (target.dimension == world.provider.dimensionId) line(t, provider, target);
                }
            }
            if (preview != null) {
                color(t, YELLOW_LINE);
                line(t, visible.get(0), preview);
            }
            t.draw();
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private void scanHosts(IChunkProvider chunks, int dimension, double x, double z) {
        scan++;
        int centerX = (int) Math.floor(x) >> 4;
        int centerZ = (int) Math.floor(z) >> 4;
        for (int cx = centerX - SCAN_RADIUS_CHUNKS; cx <= centerX + SCAN_RADIUS_CHUNKS; cx++) {
            for (int cz = centerZ - SCAN_RADIUS_CHUNKS; cz <= centerZ + SCAN_RADIUS_CHUNKS; cz++) {
                if (!chunks.chunkExists(cx, cz)) continue;
                var chunk = chunks.provideChunk(cx, cz);
                if (!chunk.isChunkLoaded) continue;
                ChunkHosts cached = byChunk.computeIfAbsent(chunk, ignored -> new ChunkHosts());
                cached.lastSeen = scan;
                // Spread fallback rescans across 20 passes to catch late or replaced client tiles.
                if (cached.tileCount != chunk.chunkTileEntityMap.size() || Math.floorMod(scan + cx * 7 + cz, 20) == 0)
                    cached.refresh(chunk, dimension);
                if (!cached.providers.isEmpty()) hosts.addAll(cached.providers);
            }
        }
        byChunk.values()
            .removeIf(entry -> entry.lastSeen != scan);
    }

    private static final class ChunkHosts {

        private final List<PackagedTarget> providers = new ArrayList<>();
        private int tileCount = -1, lastSeen;

        private void refresh(Chunk chunk, int dimension) {
            providers.clear();
            tileCount = chunk.chunkTileEntityMap.size();
            for (Object tile : chunk.chunkTileEntityMap.values()) {
                if (tile instanceof TileEntity provider && isProvider(provider) && !provider.isInvalid())
                    providers.add(new PackagedTarget(dimension, provider.xCoord, provider.yCoord, provider.zCoord, 0));
            }
        }
    }

    /** Matches direct binding: an already-bound block cannot acquire another lane through a different face. */
    private static PackagedTarget preview(Minecraft mc, TileEntity provider) {
        MovingObjectPosition hit = mc.objectMouseOver;
        if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK
            || hit.sideHit < 0
            || hit.sideHit > 5) return null;
        PackagedTarget target = new PackagedTarget(
            mc.theWorld.provider.dimensionId,
            hit.blockX,
            hit.blockY,
            hit.blockZ,
            hit.sideHit);
        TileEntity destination = target.resolve(mc.theWorld);
        if (destination == null || destination == provider) return null;
        var connections = connections(provider);
        if (connections.size() >= TileEntityPackagedProvider.MAX_TARGETS) return null;
        if (provider instanceof TileEntityOverloadedProvider) {
            double dx = (double) target.x - provider.xCoord, dy = (double) target.y - provider.yCoord,
                dz = (double) target.z - provider.zCoord;
            if (!(destination instanceof IInventory) || dx * dx + dy * dy + dz * dz
                > TileEntityOverloadedProvider.RANGE * TileEntityOverloadedProvider.RANGE) return null;
        }
        for (PackagedTarget bound : connections) if (bound.sameBlock(target)) return null;
        return target;
    }

    private static boolean isProvider(TileEntity tile) {
        return tile instanceof TileEntityPackagedProvider || tile instanceof TileEntityOverloadedProvider;
    }

    private static boolean matchesSelection(ItemStack stack, TileEntity tile) {
        String type = stack.getTagCompound()
            .getCompoundTag("SelectedProvider")
            .getString("HostType");
        return tile instanceof TileEntityOverloadedProvider ? "overloaded_provider".equals(type)
            : type.isEmpty() || "provider".equals(type);
    }

    private static List<PackagedTarget> connections(TileEntity tile) {
        return tile instanceof TileEntityOverloadedProvider provider ? provider.visibleConnections()
            : ((TileEntityPackagedProvider) tile).connections();
    }

    private static void color(Tessellator t, int argb) {
        t.setColorRGBA(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24);
    }

    private static void line(Tessellator t, TileEntity provider, PackagedTarget target) {
        ForgeDirection direction = ForgeDirection.getOrientation(target.face);
        t.addVertex(provider.xCoord + .5, provider.yCoord + .5, provider.zCoord + .5);
        t.addVertex(
            target.x + .5 + direction.offsetX * .501,
            target.y + .5 + direction.offsetY * .501,
            target.z + .5 + direction.offsetZ * .501);
    }

    /** Shared axis-aligned face geometry preserves upstream's 0.001-block surface offset. Culling is disabled. */
    private static void quad(Tessellator t, double x, double y, double z, double size, int face, double epsilon) {
        double X = x + size, Y = y + size, Z = z + size;
        switch (face) {
            case 0, 1 -> {
                double plane = face == 0 ? y - epsilon : Y + epsilon;
                t.addVertex(x, plane, z);
                t.addVertex(X, plane, z);
                t.addVertex(X, plane, Z);
                t.addVertex(x, plane, Z);
            }
            case 2, 3 -> {
                double plane = face == 2 ? z - epsilon : Z + epsilon;
                t.addVertex(x, y, plane);
                t.addVertex(x, Y, plane);
                t.addVertex(X, Y, plane);
                t.addVertex(X, y, plane);
            }
            case 4, 5 -> {
                double plane = face == 4 ? x - epsilon : X + epsilon;
                t.addVertex(plane, y, z);
                t.addVertex(plane, Y, z);
                t.addVertex(plane, Y, Z);
                t.addVertex(plane, y, Z);
            }
        }
    }
}
