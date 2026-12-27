package com.xyp.gtneverreset.compat.mobsinfo;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.entity.EntityList;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.BiomeGenBase.SpawnListEntry;
import net.minecraft.world.gen.structure.MapGenNetherBridge;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeManager;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtnrlib.mod.ModList;

import thaumcraft.common.lib.world.ThaumcraftWorldGenerator;

public final class MobFarmSpawns {

    // Server thread only. Keep names, not worlds or MobsInfo recipes, across cycles.
    private static final Map<World, Set<String>> MONSTERS = new WeakHashMap<>();
    private static final int NETHER = -1, OVERWORLD = 0, END = 1;
    private static final String WITHER_SKELETON = "witherSkeleton";
    private static final int SAMPLE_RADIUS = 1024, SAMPLE_SPACING = 512, SAMPLE_HEIGHT = 64;

    private MobFarmSpawns() {}

    public static Set<String> monsters(World world) {
        return MONSTERS.computeIfAbsent(world, MobFarmSpawns::collect);
    }

    private static Set<String> collect(World world) {
        Set<String> names = new LinkedHashSet<>();
        Set<BiomeGenBase> biomes = new LinkedHashSet<>();
        int dimension = world.provider.dimensionId;
        switch (dimension) {
            case NETHER -> {
                biomes.add(BiomeGenBase.hell);
                Collections.addAll(biomes, BiomeDictionary.getBiomesForType(BiomeDictionary.Type.NETHER));
                addRegisteredBiomes(biomes, "biomesoplenty.common.biome.nether.");
            }
            case OVERWORLD -> addOverworldBiomes(biomes);
            case END -> {
                // Thaumcraft's Outer Lands also have the END tag.
                biomes.add(BiomeGenBase.sky);
                addRegisteredBiomes(biomes, "biomesoplenty.common.biome.end.");
            }
            default -> addModdedSpawns(world, biomes, names);
        }
        for (BiomeGenBase biome : biomes) {
            if (biome != null) addMonsters(names, biome.getSpawnableList(EnumCreatureType.monster));
        }
        if (dimension == NETHER) {
            addMonsters(names, new MapGenNetherBridge().getSpawnList());
            // Vanilla uses EntitySkeleton for both variants. MobsInfo registers the variant separately.
            names.add(WITHER_SKELETON);
        }
        return Collections.unmodifiableSet(names);
    }

    private static void addOverworldBiomes(Set<BiomeGenBase> biomes) {
        // Resolve vanilla biome IDs again so modded replacements use their own spawn tables.
        for (BiomeGenBase biome : BiomeGenBase.explorationBiomesList) {
            biomes.add(BiomeGenBase.getBiome(biome.biomeID));
        }
        biomes.addAll(BiomeManager.oceanBiomes);
        for (BiomeManager.BiomeType type : BiomeManager.BiomeType.values()) {
            var entries = BiomeManager.getBiomes(type);
            if (entries == null) continue;
            for (var entry : entries) biomes.add(entry.biome);
        }
        addRegisteredBiomes(biomes, "biomesoplenty.common.biome.overworld.", "rwg.biomes.base.", "rwg2.biomes.base.");
        if (ModList.Thaumcraft.isModLoaded()) {
            biomes.add(ThaumcraftWorldGenerator.biomeTaint);
            biomes.add(ThaumcraftWorldGenerator.biomeMagicalForest);
            biomes.add(ThaumcraftWorldGenerator.biomeEerie);
        }
        biomes.removeIf(
            biome -> biome == null || biome.biomeID == BiomeGenBase.hell.biomeID
                || biome.biomeID == BiomeGenBase.sky.biomeID);
    }

    private static void addRegisteredBiomes(Set<BiomeGenBase> biomes, String... prefixes) {
        for (BiomeGenBase biome : BiomeGenBase.getBiomeGenArray()) {
            if (biome == null) continue;
            String name = biome.getClass()
                .getName();
            for (String prefix : prefixes) {
                if (name.startsWith(prefix)) biomes.add(biome);
            }
        }
    }

    private static void addModdedSpawns(World world, Set<BiomeGenBase> biomes, Set<String> names) {
        if (ModList.TwilightForest.isModLoaded() && world.getWorldChunkManager()
            .getClass()
            .getName()
            .equals("twilightforest.world.TFWorldChunkManager")) {
            addTwilightForestSpawns(biomes, names);
            return;
        }
        // Forge has no complete biome registry per dimension. Sample the provider once at fixed locations.
        // An empty provider list is authoritative even when the dimension reuses an Overworld biome.
        var provider = world.getChunkProvider();
        for (int x = -SAMPLE_RADIUS; x <= SAMPLE_RADIUS; x += SAMPLE_SPACING) {
            for (int z = -SAMPLE_RADIUS; z <= SAMPLE_RADIUS; z += SAMPLE_SPACING) {
                addMonsters(names, provider.getPossibleCreatures(EnumCreatureType.monster, x, SAMPLE_HEIGHT, z));
            }
        }
    }

    private static void addTwilightForestSpawns(Set<BiomeGenBase> biomes, Set<String> names) {
        addRegisteredBiomes(biomes, "twilightforest.biomes.");
        try {
            Class<?> type = Class.forName("twilightforest.biomes.TFBiomeBase");
            var underground = type.getMethod("getUndergroundSpawnableList");
            for (BiomeGenBase biome : biomes) {
                if (type.isInstance(biome) && underground.invoke(biome) instanceof List<?>entries) {
                    addMonsters(names, entries);
                }
            }
        } catch (ReflectiveOperationException e) {
            GTNeverReset.LOG.warn("could not read Twilight Forest underground monster lists", e);
        }
    }

    private static void addMonsters(Set<String> names, List<?> entries) {
        if (entries == null) return;
        for (Object value : entries) {
            if (!(value instanceof SpawnListEntry entry) || entry.entityClass == null) continue;
            // Vanilla jungles include ocelots in the monster list.
            if (EntityAnimal.class.isAssignableFrom(entry.entityClass)) continue;
            String name = EntityList.classToStringMapping.get(entry.entityClass);
            if (name != null) names.add(name);
        }
    }
}
