package com.xyp.gtneverreset.config;

import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import net.minecraftforge.common.config.Configuration;

import com.gtnewhorizon.gtnhlib.config.Config;

public final class ConfigurationContracts {

    public static void main(String[] args) throws Exception {
        Set<Class<?>> clients = Set.of(ConfigRegistry.client());
        Set<String> categories = new HashSet<>();
        for (Class<?> type : ConfigRegistry.all()) {
            Config definition = type.getAnnotation(Config.class);
            boolean client = clients.contains(type);
            if (!ConfigRegistry.DIRECTORY.equals(definition.configSubDirectory()) || definition.categoryCulling()
                || client != ConfigRegistry.CLIENT_FILE.equals(definition.filename())
                || !categories.add(definition.filename() + "/" + definition.category())) {
                throw new AssertionError("Invalid or duplicate config category " + type.getName());
            }
            for (var field : type.getDeclaredFields()) {
                if (!Modifier.isPublic(field.getModifiers()) || field.isAnnotationPresent(Config.Ignore.class))
                    continue;
                if (!Modifier.isStatic(field.getModifiers())
                    || client && field.isAnnotationPresent(Config.Sync.class)) {
                    throw new AssertionError("Invalid config field " + field);
                }
            }
        }
        var budget = GregTechConfig.class.getField("recipeThreadFillBudgetMicros");
        var range = budget.getAnnotation(Config.RangeInt.class);
        if (!budget.isAnnotationPresent(Config.Sync.class) || budget.getAnnotation(Config.DefaultInt.class)
            .value() != 1000
            || GregTechConfig.recipeThreadFillBudgetMicros != 1000
            || range.min() != 1
            || range.max() != 50000) {
            throw new AssertionError("Unexpected recipe thread budget defaults or constraints");
        }
        migration();
        System.out.println("Configuration categories, recipe budget and legacy file migration passed");
    }

    private static void migration() throws Exception {
        Path temp = Files.createTempDirectory("gtnr-config-migration");
        var minecraftHome = cpw.mods.fml.relauncher.FMLInjectionData.class.getDeclaredField("minecraftHome");
        minecraftHome.setAccessible(true);
        Object previousHome = minecraftHome.get(null);
        minecraftHome.set(null, temp.toFile());
        try {
            Path directory = Files.createDirectories(temp.resolve(ConfigRegistry.DIRECTORY));
            Path legacyFile = directory.resolve("GTNeverReset.cfg");
            Configuration legacy = new Configuration(legacyFile.toFile());
            legacy.get("general.tools", "wirelessTerminalMagnetRange", 64)
                .set(37);
            legacy.get("general.quantum_crafting", "calculationLimitSeconds", 30)
                .set(123);
            legacy.get("general.recipe_speed", "fixedDuration", 1)
                .set(17);
            legacy.get("general.client.wireless_terminal", "buttonTheme", "auto")
                .set("dark");
            legacy.get("general.client.radial_menu.wheel", "outerRadius", 100)
                .set(146);
            legacy.get("general.wireless_monitor", "xOffset", 0)
                .set(91);
            legacy.save();
            byte[] before = Files.readAllBytes(legacyFile);
            ConfigMigration.migrate(temp.toFile(), ConfigRegistry.common());
            if (Files.exists(directory.resolve("client.cfg")))
                throw new AssertionError("Common registration created client settings");
            ConfigMigration.migrate(temp.toFile(), ConfigRegistry.client());
            Configuration client = new Configuration(
                directory.resolve("client.cfg")
                    .toFile());
            client.load();
            if (!"dark".equals(
                client.get("client.wireless_terminal", "buttonTheme", "auto")
                    .getString())
                || client.get("client.radial_menu.wheel", "outerRadius", 0)
                    .getInt() != 146
                || client.get("wireless_monitor", "xOffset", 0)
                    .getInt() != 91)
                throw new AssertionError("Client values lost");
            for (String[] entry : new String[][] { { "item", "tools", "wirelessTerminalMagnetRange", "37" },
                { "machine", "quantum_crafting", "calculationLimitSeconds", "123" },
                { "recipe", "recipe_speed", "fixedDuration", "17" } }) {
                Configuration file = new Configuration(
                    directory.resolve(entry[0] + ".cfg")
                        .toFile());
                file.load();
                if (!entry[3].equals(
                    file.get(entry[1], entry[2], 0)
                        .getString()))
                    throw new AssertionError("Lost " + entry[2]);
            }
            client.get("wireless_monitor", "xOffset", 0)
                .set(12);
            client.save();
            ConfigMigration.migrate(temp.toFile(), ConfigRegistry.all());
            client.load();
            if (client.get("wireless_monitor", "xOffset", 0)
                .getInt() != 12) throw new AssertionError("Existing settings overwritten");
            if (!Arrays.equals(before, Files.readAllBytes(legacyFile)))
                throw new AssertionError("Legacy file modified");
        } finally {
            minecraftHome.set(null, previousHome);
            try (var paths = Files.walk(temp)) {
                for (Path item : paths.sorted(java.util.Comparator.reverseOrder())
                    .toList()) Files.delete(item);
            }
        }
    }
}
