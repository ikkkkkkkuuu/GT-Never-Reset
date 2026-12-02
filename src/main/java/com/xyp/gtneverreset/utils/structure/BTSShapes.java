package com.xyp.gtneverreset.utils.structure;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.xyp.gtneverreset.GTNeverReset;

/** Shape metadata shared by the Eye, Kerr, Quasar, and conduit controllers. */
public final class BTSShapes {

    private static final String MANIFEST_PATH = "/assets/" + GTNeverReset.MODID
        + "/multiblock/beyond_the_stars_manifest.json";
    private static final Map<String, Map<Character, Integer>> COUNTS = new ConcurrentHashMap<>();

    private BTSShapes() {}

    /** The shapes are already ordered as StructureLib's depth, height and width axes. */
    public static String[][] load(String piece) {
        return MultiblockStructureLoader.load(piece);
    }

    public static int[] offset(String piece) {
        return coordinates(requireManifestPiece(piece).getAsJsonArray("off"));
    }

    public static int[] size(String piece) {
        JsonObject data = requireManifestPiece(piece);
        return new int[] { data.get("w")
            .getAsInt(),
            data.get("h")
                .getAsInt(),
            data.get("d")
                .getAsInt() };
    }

    public static String sha(String piece) {
        requireManifestPiece(piece);
        return manifest().get("sha")
            .getAsString();
    }

    public static int count(String piece, char symbol) {
        return COUNTS.computeIfAbsent(piece, BTSShapes::countSymbols)
            .getOrDefault(symbol, 0);
    }

    private static Map<Character, Integer> countSymbols(String piece) {
        Map<String, Integer> rowCounts = new HashMap<>();
        for (String[] layer : load(piece)) {
            for (String row : layer) rowCounts.merge(row, 1, Integer::sum);
        }

        Map<Character, Integer> counts = new HashMap<>();
        rowCounts.forEach(
            (row, frequency) -> {
                for (int i = 0; i < row.length(); i++) counts.merge(row.charAt(i), frequency, Integer::sum);
            });
        return Map.copyOf(counts);
    }

    /** Shared read-only geometry such as socket groups and the render centers. */
    public static JsonObject manifest() {
        return Metadata.MANIFEST;
    }

    public static JsonObject manifestPiece(String piece) {
        return manifest().getAsJsonObject("pieces")
            .getAsJsonObject(piece);
    }

    public static int[][] socketRels(String piece, char symbol) {
        JsonObject data = manifestPiece(piece);
        if (data == null || !data.has("sockets")) return new int[0][];
        JsonArray sockets = data.getAsJsonObject("sockets")
            .getAsJsonArray(String.valueOf(symbol));
        if (sockets == null) return new int[0][];

        int[][] result = new int[sockets.size()][];
        for (int i = 0; i < result.length; i++) {
            result[i] = coordinates(
                sockets.get(i)
                    .getAsJsonObject()
                    .getAsJsonArray("rel"));
        }
        return result;
    }

    private static JsonObject requireManifestPiece(String piece) {
        JsonObject data = manifestPiece(piece);
        if (data == null) throw new IllegalArgumentException("Unknown structure piece " + piece);
        return data;
    }

    private static int[] coordinates(JsonArray values) {
        return new int[] { values.get(0)
            .getAsInt(),
            values.get(1)
                .getAsInt(),
            values.get(2)
                .getAsInt() };
    }

    private static JsonObject loadManifest() {
        try (InputStream input = BTSShapes.class.getResourceAsStream(MANIFEST_PATH)) {
            if (input == null) throw new IOException("Missing manifest");
            try (InputStreamReader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
                return new JsonParser().parse(reader)
                    .getAsJsonObject();
            }
        } catch (IOException | RuntimeException failure) {
            throw new IllegalStateException("Cannot load multiblock geometry " + MANIFEST_PATH, failure);
        }
    }

    private static final class Metadata {

        private static final JsonObject MANIFEST = loadManifest();
    }
}
