package com.xyp.gtnrlib.client.render.icon;

import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.ref.WeakReference;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

import javax.imageio.ImageIO;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

import org.apache.logging.log4j.Logger;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class PlayerHeadCache {

    private static final int FACE = 8;

    private static final int FACE_U = 8;

    private static final int FACE_V = 8;

    private static final int HAT_U = 40;

    private static final int HAT_V = 8;

    private static final int SKIN_WIDTH = 64;

    private static final long REFRESH_MS = 10_000L;

    private final Map<String, Head> heads = new HashMap<>();
    private final Map<String, WeakReference<AbstractClientPlayer>> online = new HashMap<>();
    private WeakReference<World> indexedWorld = new WeakReference<>(null);
    private long indexedTick;

    private final Supplier<File> directory;
    private final String texturePrefix;
    private final Logger logger;

    public PlayerHeadCache(Supplier<File> directory, String texturePrefix, Logger logger) {
        this.directory = directory;
        this.texturePrefix = texturePrefix;
        this.logger = logger;
    }

    public ResourceLocation texture(String name) {
        String key = key(name);
        if (key == null) {
            return null;
        }

        Head head = heads.get(key);
        if (head == null) {
            head = new Head();
            heads.put(key, head);
            loadFromDisk(key, head);
        }

        long now = System.currentTimeMillis();
        if (now >= head.nextAttempt) {
            AbstractClientPlayer player = findLoaded(key);
            head.nextAttempt = now + (player == null ? 1000L : REFRESH_MS);
            if (player != null) capture(key, player.getLocationSkin(), head);
        }
        return head.location;
    }

    public List<String> listCached() {
        List<String> names = new ArrayList<>();
        File[] files = headsDir().listFiles();
        if (files != null) {
            for (File file : files) {
                String fileName = file.getName();
                if (file.isFile() && fileName.toLowerCase(Locale.ROOT)
                    .endsWith(".png")) {
                    names.add(fileName.substring(0, fileName.length() - 4));
                }
            }
        }
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    public List<String> listLoaded() {
        List<String> names = new ArrayList<>();
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null) {
            return names;
        }
        for (Object entity : mc.theWorld.playerEntities) {
            if (entity instanceof EntityPlayer) {
                String name = ((EntityPlayer) entity).getCommandSenderName();
                if (name != null && !name.isEmpty()) {
                    names.add(name);
                }
            }
        }
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    public void refresh() {
        online.clear();
        indexedWorld.clear();
        for (Head head : heads.values()) {
            release(head);
        }
        heads.clear();
    }

    private void release(Head head) {
        if (head.location != null) {
            DynamicIconTextures.release(head.location);
        }
        head.location = null;
        head.texture = null;
        head.size = 0;
    }

    private void capture(String key, ResourceLocation skin, Head head) {
        if (skin == null) {
            return;
        }
        try {
            Minecraft.getMinecraft()
                .getTextureManager()
                .bindTexture(skin);

            int width = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
            int height = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);

            if (width < SKIN_WIDTH || height < width / 2) {
                return;
            }
            int scale = width / SKIN_WIDTH;

            ByteBuffer pixels = BufferUtils.createByteBuffer(width * height * 4);
            GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);

            int size = FACE * scale;
            int[] face = new int[size * size];
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    int skinPixel = read(pixels, width, FACE_U * scale + x, FACE_V * scale + y);
                    int hatPixel = read(pixels, width, HAT_U * scale + x, HAT_V * scale + y);
                    face[y * size + x] = over(hatPixel, skinPixel);
                }
            }

            store(key, head, face, size, false);
        } catch (Throwable failure) {

            logger.warn("Could not read the skin of " + key, failure);
        }
    }

    private int read(ByteBuffer pixels, int width, int x, int y) {
        int index = (y * width + x) * 4;
        int r = pixels.get(index) & 0xFF;
        int g = pixels.get(index + 1) & 0xFF;
        int b = pixels.get(index + 2) & 0xFF;
        int a = pixels.get(index + 3) & 0xFF;
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private int over(int top, int bottom) {
        int topAlpha = top >>> 24;
        if (topAlpha == 0) {
            return bottom;
        }
        if (topAlpha == 255) {
            return top;
        }
        float alpha = topAlpha / 255.0F;
        int r = Math.round(((top >> 16) & 0xFF) * alpha + ((bottom >> 16) & 0xFF) * (1 - alpha));
        int g = Math.round(((top >> 8) & 0xFF) * alpha + ((bottom >> 8) & 0xFF) * (1 - alpha));
        int b = Math.round((top & 0xFF) * alpha + (bottom & 0xFF) * (1 - alpha));
        int a = Math.max(bottom >>> 24, topAlpha);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private void store(String key, Head head, int[] face, int size, boolean fromDisk) {
        if (head.texture == null || head.size != size) {
            release(head);
            head.texture = new DynamicTexture(size, size);
            head.size = size;
            head.location = Minecraft.getMinecraft()
                .getTextureManager()
                .getDynamicTextureLocation(texturePrefix, head.texture);
            head.saved = false;
        }

        int[] data = head.texture.getTextureData();
        boolean changed = false;
        for (int i = 0; i < face.length && i < data.length; i++) {
            if (data[i] != face[i]) {
                data[i] = face[i];
                changed = true;
            }
        }
        if (changed || !head.saved) {
            head.texture.updateDynamicTexture();
            head.saved = fromDisk || save(key, face, size);
        }
    }

    private boolean save(String key, int[] face, int size) {
        File file = headFile(key);
        if (file == null) {
            return false;
        }
        try {
            File dir = file.getParentFile();
            if (!dir.isDirectory() && !dir.mkdirs()) {
                return false;
            }
            BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            image.setRGB(0, 0, size, size, face, 0, size);
            ImageIO.write(image, "png", file);
            return true;
        } catch (Exception failure) {
            logger.warn("Could not cache the head of " + key, failure);
            return false;
        }
    }

    private void loadFromDisk(String key, Head head) {
        File file = headFile(key);
        if (file == null || !file.isFile()) {
            return;
        }
        try {
            BufferedImage image = ImageIO.read(file);
            if (image == null || image.getWidth() <= 0) {
                return;
            }
            int size = image.getWidth();
            int[] face = new int[size * size];
            image.getRGB(0, 0, size, Math.min(size, image.getHeight()), face, 0, size);
            store(key, head, face, size, true);
        } catch (Exception failure) {
            logger.warn("Could not read the cached head of " + key, failure);
        }
    }

    private AbstractClientPlayer findLoaded(String key) {
        World world = Minecraft.getMinecraft().theWorld;
        if (world == null) return null;
        if (indexedWorld.get() != world || indexedTick != world.getTotalWorldTime()) {
            online.clear();
            indexedWorld = new WeakReference<>(world);
            indexedTick = world.getTotalWorldTime();
            for (Object entity : world.playerEntities) {
                if (entity instanceof AbstractClientPlayer player) {
                    online.putIfAbsent(key(player.getCommandSenderName()), new WeakReference<>(player));
                }
            }
        }
        var player = online.get(key);
        return player == null ? null : player.get();
    }

    private String key(String name) {
        if (name == null) {
            return null;
        }
        String trimmed = name.trim()
            .toLowerCase(Locale.ROOT);
        if (trimmed.isEmpty()) {
            return null;
        }
        StringBuilder builder = null;
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-') continue;
            if (builder == null) builder = new StringBuilder(trimmed);
            builder.setCharAt(i, '_');
        }
        return builder == null ? trimmed : builder.toString();
    }

    private File headsDir() {
        return directory.get();
    }

    private File headFile(String key) {
        return key == null || key.isEmpty() ? null : new File(headsDir(), key + ".png");
    }

    private static final class Head {

        ResourceLocation location;

        DynamicTexture texture;

        int size;

        long nextAttempt;

        boolean saved;
    }
}
