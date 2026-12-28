package com.xyp.gtneverreset.client.radialmenu.script;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.client.radialmenu.profile.ProfileStorage;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class ScriptStore {

    private static final String FILE = "script-store.json";
    private static final long RETRY_DELAY_NANOS = TimeUnit.SECONDS.toNanos(5);

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting()
        .create();

    private static Map<String, String> values;

    private static boolean dirty;
    private static int dirtyTicks;
    private static long retryAfter;

    public static synchronized String get(String key) {
        if (key == null || key.isEmpty()) {
            return null;
        }
        load();
        return values.get(key);
    }

    public static synchronized void set(String key, String value) {
        if (key == null || key.isEmpty()) {
            return;
        }
        load();
        String previous = value == null ? values.remove(key) : values.put(key, value);
        if (value == null ? previous != null : !value.equals(previous)) {
            dirty = true;
        }
    }

    static synchronized void tick(boolean running) {
        if (dirty && (!running || ++dirtyTicks >= 20)) flush();
    }

    public static synchronized void flush() {
        if (!dirty || values == null || retryAfter != 0 && System.nanoTime() - retryAfter < 0) {
            return;
        }

        File file = new File(ProfileStorage.rootDir(), FILE);
        try {
            ProfileStorage.writeAtomically(file, GSON.toJson(values));
            dirty = false;
            dirtyTicks = 0;
            retryAfter = 0;
        } catch (IOException | RuntimeException failure) {
            retryAfter = System.nanoTime() + RETRY_DELAY_NANOS;
            GTNeverReset.LOG.warn("Could not write the script store", failure);
        }
    }

    public static synchronized void reload() {
        flush();
        if (!dirty) values = null;
    }

    private static void load() {
        if (values != null) {
            return;
        }
        values = new TreeMap<>();

        File file = new File(ProfileStorage.rootDir(), FILE);
        if (!file.isFile()) {
            return;
        }
        Reader reader = null;
        try {
            reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8);
            Map<String, String> read = GSON
                .fromJson(reader, new TypeToken<LinkedHashMap<String, String>>() {}.getType());
            if (read != null) {
                for (Map.Entry<String, String> entry : read.entrySet()) {
                    if (entry.getKey() != null && entry.getValue() != null) {
                        values.put(entry.getKey(), entry.getValue());
                    }
                }
            }
        } catch (Exception failure) {
            GTNeverReset.LOG.warn("Could not read the script store; starting from empty", failure);
        } finally {
            close(reader);
        }
    }

    private static void close(java.io.Closeable stream) {
        if (stream == null) {
            return;
        }
        try {
            stream.close();
        } catch (Exception ignored) {}
    }
}
