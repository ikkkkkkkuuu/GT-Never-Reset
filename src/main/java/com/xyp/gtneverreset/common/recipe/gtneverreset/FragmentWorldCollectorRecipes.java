package com.xyp.gtneverreset.common.recipe.gtneverreset;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;

import com.google.gson.Gson;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.enums.ModsItemlist;
import com.xyp.gtnrlib.mod.ModList;

import bwcrossmod.galacticgreg.VoidMinerUtility;
import galacticgreg.api.enums.DimensionDef.DimNames;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.Materials;
import gregtech.api.enums.Mods;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.StoneType;
import gregtech.api.interfaces.IOreMaterial;
import gregtech.api.recipe.RecipeMetadataKey;
import gregtech.api.recipe.metadata.SimpleRecipeMetadataKey;
import gregtech.api.util.GTModHandler;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTUtility;
import gregtech.common.WorldgenGTOreLayer;
import gregtech.common.ores.OreInfo;
import gregtech.common.ores.OreManager;
import gtPlusPlus.core.fluids.GTPPFluids;
import gtneioreplugin.plugin.block.ModBlocks;
import gtneioreplugin.util.DimensionHelper;

public final class FragmentWorldCollectorRecipes {

    public static final int MAX_ITEM_OUTPUTS = 25;
    public static final int FIRST_FLUID_CIRCUIT = 15;
    public static final int DRILL_INPUT_INDEX = 1;
    public static final int DRILL_CONSUMPTION_SCALE = 1_000_000;
    public static final RecipeMetadataKey<Integer> DRILL_CONSUMPTION_CHANCE = SimpleRecipeMetadataKey
        .create(Integer.class, "gtneverreset.fragment_world_drill_consumption_chance");

    private static final ModsItemlist[] DIMENSIONS = { ModsItemlist.DimensionOverworld, ModsItemlist.DimensionNether,
        ModsItemlist.DimensionEnd, ModsItemlist.DimensionTwilight, ModsItemlist.DimensionMoon,
        ModsItemlist.DimensionMars, ModsItemlist.DimensionVenus, ModsItemlist.DimensionMercury,
        ModsItemlist.DimensionCeres, ModsItemlist.DimensionIo, ModsItemlist.DimensionGanymede,
        ModsItemlist.DimensionPluto, ModsItemlist.DimensionEnceladus, ModsItemlist.DimensionTitan,
        ModsItemlist.DimensionTriton, ModsItemlist.DimensionBarnardC };
    private static final ModsItemlist[] PLANET_ROCKS = { ModsItemlist.MoonStone, ModsItemlist.MarsStone,
        ModsItemlist.VenusRock, ModsItemlist.MercuryRock, ModsItemlist.CeresRock, ModsItemlist.IoStone,
        ModsItemlist.GanymedeRock, ModsItemlist.PlutoStone, ModsItemlist.EnceladusRock, ModsItemlist.TitanStone,
        ModsItemlist.TritonStone };
    private static final Materials[] DRILLS = { Materials.Steel, Materials.Titanium, Materials.NaquadahAlloy,
        Materials.Neutronium, Materials.Infinity };
    private static final int[] DRILL_CONSUMPTION_CHANCES = { 100, 90, 80, 70, 60 };
    private static final int[] FLUID_MULTIPLIERS = { 1, 16, 128, 1024 };
    private static final int OVERWORLD_ORGANIC_CIRCUIT = 1;
    private static final int TWILIGHT_DAMASCUS_CIRCUIT = 10;
    private static final int DEEP_DARK_MIN_GROUP_SIZE = 16;
    private static final int DEEP_DARK_TARGET_CIRCUITS = 9;
    private static final int MARKER_OUTPUT_CHANCE = 10;
    private static final String DIMENSION_TIER_KEY_PREFIX = "gtnop.tier.";
    private static final Set<String> unavailable = new LinkedHashSet<>();
    private static boolean loaded;

    public static void scheduleRecipes() {
        if (GregTechAPI.sGTCompleteLoad == null) loadRecipes();
        else GregTechAPI.sGTCompleteLoad.add(FragmentWorldCollectorRecipes::loadRecipes);
    }

    public static void loadRecipes() {
        if (loaded || !Mods.NEIOrePlugin.isModLoaded()) return;
        loaded = true;
        Data data = readData();
        Map<Block, List<OreRecipe>> oresByDimension = new LinkedHashMap<>();
        for (int dimension = 0; dimension < DIMENSIONS.length; dimension++) {
            ModsItemlist marker = DIMENSIONS[dimension];
            if (marker.get(1) == null) continue;
            List<OreRecipe> recipes = oresByDimension.computeIfAbsent(marker.getBlock(), ignored -> new ArrayList<>());
            collectLegacyOres(data, dimension, recipes);
        }
        collectRegisteredOres(oresByDimension);
        for (GTRecipeBuilder recipe : groupOreRecipes(oresByDimension)) {
            recipe.addTo(GTNRRecipeMaps.FRAGMENT_WORLD_COLLECTION_RECIPES);
        }
        for (int dimension = 0; dimension < DIMENSIONS.length; dimension++) {
            if (DIMENSIONS[dimension].get(1) != null) addFluidRecipes(data, dimension);
        }
        addSpecialRecipes();
        addMarkerRecipes();
        GTNeverReset.LOG.info(
            "registered {} fragment world collection recipes; unavailable source outputs: {}",
            GTNRRecipeMaps.FRAGMENT_WORLD_COLLECTION_RECIPES.getAllRecipes()
                .size(),
            unavailable);
    }

    private static void collectLegacyOres(Data data, int dimension, List<OreRecipe> recipes) {
        ModsItemlist marker = DIMENSIONS[dimension];
        int ores = data.dimensionCounts[dimension][0];
        for (int index = 0; index < ores; index++) {
            int vein = data.dimensionMaps[dimension][index];
            Outputs output = new Outputs();
            output.add(marker.get(1), 50);
            for (int slot = 0; slot < 4; slot++) {
                output.add(ore(data.ores[vein][slot], data.oreCounts[vein][slot]), 10000);
            }
            addRock(output, dimension);
            recipes.add(new OreRecipe(output, 24000 / data.oreCounts[vein][4]));
        }
    }

    private static void addFluidRecipes(Data data, int dimension) {
        ModsItemlist marker = DIMENSIONS[dimension];
        int ores = data.dimensionCounts[dimension][0];
        for (int index = 0; index < data.dimensionCounts[dimension][1]; index++) {
            int fluid = data.dimensionMaps[dimension][ores + index];
            for (int drill = 0; drill < DRILLS.length; drill++) {
                int amount = drill == 4 ? Integer.MAX_VALUE : data.fluidAmounts[fluid] * FLUID_MULTIPLIERS[drill];
                FluidStack output = fluid(data.fluids[fluid], amount);
                ItemStack head = GTOreDictUnificator.get(OrePrefixes.toolHeadDrill, DRILLS[drill], 1);
                if (output == null || head == null) continue;
                // The collector rolls drill consumption separately for rates below GT's 0.01% resolution.
                GTRecipeBuilder.builder()
                    .itemInputs(marker.get(0), head, circuit(FIRST_FLUID_CIRCUIT + index))
                    .inputChances(10000, 0, 10000)
                    .metadata(DRILL_CONSUMPTION_CHANCE, DRILL_CONSUMPTION_CHANCES[drill])
                    .itemOutputs(marker.get(1))
                    .outputChances(50)
                    .fluidOutputs(output)
                    .duration(200)
                    .eut(8)
                    .addTo(GTNRRecipeMaps.FRAGMENT_WORLD_COLLECTION_RECIPES);
            }
        }
    }

    private static GTRecipeBuilder collectionRecipe(int dimension, int circuit) {
        return collectionRecipe(DIMENSIONS[dimension].get(0), circuit);
    }

    private static GTRecipeBuilder collectionRecipe(ItemStack marker, int circuit) {
        return GTRecipeBuilder.builder()
            .itemInputs(GTUtility.copyOrNull(marker), circuit(circuit))
            .eut(8)
            .duration(200);
    }

    private static ItemStack circuit(int number) {
        ItemStack stack = GTUtility.getIntegratedCircuit(number);
        stack.stackSize = 0;
        return stack;
    }

    private static void addRock(Outputs output, int dimension) {
        if (dimension == 0) {
            output.add(new ItemStack(Blocks.stone, 32), 10000);
            output.add(Materials.Stone.getDust(32), 10000);
            output.add(ModsItemlist.Deepslate.get(32), 10000);
            output.add(StoneType.Deepslate.getDust(true, 32), 10000);
        } else if (dimension == 1) {
            output.add(new ItemStack(Blocks.netherrack, 32), 10000);
            output.add(Materials.Netherrack.getDust(32), 10000);
            output.add(ModsItemlist.Basalt.get(32), 10000);
            output.add(Materials.Basalt.getDust(32), 10000);
        } else if (dimension == 2) {
            output.add(new ItemStack(Blocks.end_stone, 64), 10000);
            output.add(Materials.Endstone.getDust(64), 10000);
        } else if (dimension == 3) {
            output.add(ModsItemlist.Diorite.get(64), 10000);
            output.add(dust("Diorite", 64), 10000);
        } else if (dimension < 15) {
            output.add(PLANET_ROCKS[dimension - 4].get(64), 10000);
        } else output.add(new ItemStack(Blocks.stone, 64), 10000);
    }

    private static void collectRegisteredOres(Map<Block, List<OreRecipe>> oresByDimension) {
        List<WorldgenGTOreLayer> veins = new ArrayList<>(WorldgenGTOreLayer.sList);
        veins.sort(Comparator.comparing(vein -> vein.mWorldGenName));
        for (DimensionHelper.Dimension dimension : DimensionHelper.getAllDim()) {
            Block display = ModBlocks.getBlock(dimension.abbr());
            if (display == null) continue;
            List<OreRecipe> recipes = oresByDimension.computeIfAbsent(display, ignored -> new ArrayList<>());
            int veinCount = 0;
            for (WorldgenGTOreLayer vein : veins) {
                if (!vein.getAllowedDimensions()
                    .contains(dimension.internalName()) || vein.mWeight <= 0) continue;
                ItemStack[] ores = { veinOre(vein.mPrimary, 48), veinOre(vein.mSecondary, 32),
                    veinOre(vein.mBetween, 32), veinOre(vein.mSporadic, 16) };
                veinCount++;
                if (Arrays.asList(ores)
                    .contains(null)) continue;
                Outputs output = new Outputs();
                for (ItemStack ore : ores) output.add(ore, 10000);
                recipes.add(new OreRecipe(output, Math.max(1, 24000 / vein.mWeight)));
            }
            if (DimNames.DEEPDARK.equals(dimension.internalName())) collectDeepDarkDrops(recipes, veinCount);
        }
    }

    private static ItemStack veinOre(IOreMaterial material, int amount) {
        String name = material.getInternalName();
        ItemStack stack = oreDictionary("rawOre" + name, amount);
        if (stack != null) return stack;
        stack = oreDictionary("crushed" + name, amount);
        if (stack != null) return stack;
        try (OreInfo<IOreMaterial> info = OreInfo.getNewInfo()) {
            info.material = material;
            for (var stone : material.getValidStones()) {
                info.stoneType = stone;
                stack = OreManager.getStack(info, amount);
                if (stack != null) return stack;
            }
        }
        unavailable.add("vein ore:" + name);
        return null;
    }

    private static void collectDeepDarkDrops(List<OreRecipe> recipes, int veinCount) {
        var drops = VoidMinerUtility.dropMapsByDimName.get(DimNames.DEEPDARK);
        if (drops == null) return;
        var entries = new ArrayList<>(
            drops.getInternalMap()
                .entrySet());
        entries.removeIf(entry -> entry.getValue() <= 0);
        entries.sort(
            Map.Entry.comparingByKey(
                Comparator.comparing(
                    (GTUtility.ItemId id) -> Item.itemRegistry.getNameForObject(id.item())
                        .toString())
                    .thenComparingInt(GTUtility.ItemId::metaData)));
        double maxWeight = entries.stream()
            .mapToDouble(Map.Entry::getValue)
            .max()
            .orElse(1);
        int availableCircuits = Math.max(1, DEEP_DARK_TARGET_CIRCUITS - veinCount);
        int groupSize = Math
            .clamp(Math.ceilDiv(entries.size(), availableCircuits), DEEP_DARK_MIN_GROUP_SIZE, MAX_ITEM_OUTPUTS);
        for (int start = 0; start < entries.size(); start += groupSize) {
            Outputs output = new Outputs();
            for (int i = start; i < Math.min(start + groupSize, entries.size()); i++) {
                var entry = entries.get(i);
                int chance = Math.max(1, (int) Math.round(10000 * (entry.getValue() / maxWeight)));
                output.add(
                    entry.getKey()
                        .getItemStack(16),
                    chance);
            }
            recipes.add(new OreRecipe(output, 200));
        }
    }

    private static List<GTRecipeBuilder> groupOreRecipes(Map<Block, List<OreRecipe>> oresByDimension) {
        List<GTRecipeBuilder> groupedRecipes = new ArrayList<>();
        Block overworld = ModsItemlist.DimensionOverworld.getBlock();
        Block twilight = ModsItemlist.DimensionTwilight.getBlock();
        for (var entry : oresByDimension.entrySet()) {
            Block marker = entry.getKey();
            List<OreRecipe> veins = entry.getValue();
            // Stable sorting keeps the original registration order for equally sized veins.
            veins.sort(
                Comparator.comparingInt((OreRecipe vein) -> vein.outputs.items.size())
                    .reversed());
            List<OreGroup> groups = new ArrayList<>();
            for (OreRecipe vein : veins) {
                OreGroup group = null;
                for (OreGroup candidate : groups) {
                    if (candidate.outputs.items.size() + vein.outputs.items.size() <= MAX_ITEM_OUTPUTS) {
                        group = candidate;
                        break;
                    }
                }
                if (group == null) {
                    group = new OreGroup();
                    groups.add(group);
                }
                group.outputs.items.addAll(vein.outputs.items);
                group.outputs.chances.addAll(vein.outputs.chances);
                group.duration += vein.duration;
            }
            int reservedCircuit = marker == overworld ? OVERWORLD_ORGANIC_CIRCUIT
                : marker == twilight ? TWILIGHT_DAMASCUS_CIRCUIT : 0;
            int availableCircuits = FIRST_FLUID_CIRCUIT - (reservedCircuit == 0 ? 1 : 2);
            if (groups.size() > availableCircuits) {
                throw new IllegalStateException(
                    "Fragment collector dimension " + Block.blockRegistry.getNameForObject(marker)
                        + " requires "
                        + groups.size()
                        + " ore groups with current packing, but has only "
                        + availableCircuits
                        + " ore circuits");
            }
            ItemStack markerStack = new ItemStack(marker, 0);
            int circuit = 1;
            for (OreGroup group : groups) {
                if (circuit == reservedCircuit) circuit++;
                groupedRecipes.add(
                    group.outputs.apply(collectionRecipe(markerStack, circuit))
                        .duration(group.duration));
                circuit++;
            }
        }
        return groupedRecipes;
    }

    private static ItemStack ore(String name, int amount) {
        if (name.equals("Goethite")) name = "BrownLimonite";
        if (name.equals("Hematite")) name = "BandedIron";
        if (name.equals("Plutonium239")) name = "Plutonium";
        ItemStack raw = oreDictionary("rawOre" + name, amount);
        if (raw != null) return raw;
        ItemStack crushed = oreDictionary("crushed" + name, amount);
        if (crushed != null) return crushed;
        unavailable.add("ore:" + name);
        return null;
    }

    private static ItemStack dust(String name, int amount) {
        ItemStack stack = oreDictionary("dust" + name, amount);
        if (stack == null) unavailable.add("dust:" + name);
        return stack;
    }

    private static ItemStack oreDictionary(String name, int amount) {
        for (ItemStack candidate : OreDictionary.getOres(name, false)) {
            if (candidate == null || candidate.getItem() == null) continue;
            return GTUtility.copyAmount(amount, candidate);
        }
        return null;
    }

    private static FluidStack fluid(String name, int amount) {
        String materialName = switch (name) {
            case "RawOil" -> "Oil";
            case "Oil" -> "OilMedium";
            default -> name;
        };
        Materials material = switch (name) {
            case "NetherAir" -> Materials.NetherAir;
            case "NaturalGas" -> Materials.NaturalGas;
            case "Helium3" -> Materials.Helium3;
            case "HydrochloricAcid" -> Materials.HydrochloricAcid;
            default -> Materials.get(materialName);
        };
        if (material != Materials._NULL) {
            FluidStack nativeFluid = material.getFluid(amount);
            if (nativeFluid == null) nativeFluid = material.getGas(amount);
            if (nativeFluid != null) return nativeFluid;
        }
        String nativeName = switch (name) {
            case "RawOil" -> "oil";
            case "Oil" -> "oilmedium";
            case "UnknowWater" -> "unknowwater";
            case "CoalGas" -> "coalgas";
            default -> name.toLowerCase(Locale.ROOT);
        };
        FluidStack stack = FluidRegistry.getFluidStack(nativeName, amount);
        if (stack == null) stack = FluidRegistry.getFluidStack("fluid." + nativeName, amount);
        if (stack == null) unavailable.add("fluid:" + name);
        return stack;
    }

    private static void addSpecialRecipes() {
        Outputs earth = new Outputs();
        earth.add(DIMENSIONS[0].get(1), 50);
        earth.add(new ItemStack(Blocks.dirt, 16), 6000);
        earth.add(new ItemStack(Blocks.gravel, 16), 4000);
        earth.add(new ItemStack(Blocks.sand, 16), 3000);
        earth.add(new ItemStack(Items.clay_ball, 64), 2000);
        for (int meta = 0; meta < 4; meta++) earth.add(new ItemStack(Blocks.sapling, 8, meta), 2000);
        earth.add(ModsItemlist.CherrySapling.get(8), 2000);
        earth.add(ModsItemlist.MangrovePropagule.get(8), 2000);
        earth.apply(collectionRecipe(0, 0))
            .fluidOutputs(new FluidStack(FluidRegistry.LAVA, 1000))
            .fluidOutputChances(500)
            .addTo(GTNRRecipeMaps.FRAGMENT_WORLD_COLLECTION_RECIPES);

        Outputs organic = new Outputs();
        organic.add(DIMENSIONS[0].get(1), 50);
        organic.add(new ItemStack(Items.reeds, 8), 2000);
        organic.add(GTModHandler.getIC2Item("rubberSapling", 4), 1000);
        organic.add(new ItemStack(Items.leather, 4), 500);
        organic.add(new ItemStack(Items.string, 8), 500);
        organic.add(ModsItemlist.Honeycomb.get(1), 2000);
        organic.add(new ItemStack(Blocks.soul_sand, 4), 5);
        organic.add(ModsItemlist.TotemOfUndying.get(1), 10);
        organic.apply(collectionRecipe(0, OVERWORLD_ORGANIC_CIRCUIT))
            .fluidOutputs(Materials.Oil.getFluid(1000))
            .fluidOutputChances(2000)
            .addTo(GTNRRecipeMaps.FRAGMENT_WORLD_COLLECTION_RECIPES);

        Outputs ancient = new Outputs();
        ancient.add(DIMENSIONS[3].get(1), 50);
        ancient.add(new ItemStack(Blocks.dirt, 16), 6000);
        ancient.add(ModsItemlist.Diorite.get(16), 6000);
        ancient.add(ModsItemlist.Andesite.get(16), 6000);
        ancient.add(ModsItemlist.Granite.get(16), 6000);
        ancient.add(ModsItemlist.RedGranite.get(16), 6000);
        ancient.add(ModsItemlist.Marble.get(16), 6000);
        ancient.add(new ItemStack(Blocks.sand, 16), 6000);
        ancient.add(new ItemStack(Blocks.gravel, 16), 6000);
        ancient.add(ModsItemlist.SkyStone.get(16), 500);
        ancient.apply(collectionRecipe(3, 0))
            .addTo(GTNRRecipeMaps.FRAGMENT_WORLD_COLLECTION_RECIPES);

        Outputs nether = new Outputs();
        nether.add(DIMENSIONS[1].get(1), 50);
        nether.add(new ItemStack(Blocks.soul_sand, 16), 6000);
        nether.add(ModsItemlist.SoulSoil.get(16), 3000);
        nether.add(ModsItemlist.AncientDebris.get(4), 500);
        nether.add(new ItemStack(Items.nether_wart, 12), 200);
        nether.add(ModsItemlist.CrimsonFungus.get(8), 2000);
        nether.add(ModsItemlist.WarpedFungus.get(8), 2000);
        nether.add(new ItemStack(Items.blaze_rod, 8), 500);
        nether.apply(collectionRecipe(1, 0))
            .fluidOutputs(new FluidStack(FluidRegistry.LAVA, 8000))
            .fluidOutputChances(5000)
            .addTo(GTNRRecipeMaps.FRAGMENT_WORLD_COLLECTION_RECIPES);

        Outputs end = new Outputs();
        end.add(DIMENSIONS[2].get(1), 50);
        end.add(new ItemStack(Blocks.dragon_egg), 5);
        end.add(ModsItemlist.DragonBreath.get(1), 500);
        end.add(ModsItemlist.ShulkerShell.get(8), 2000);
        end.add(ModsItemlist.ChorusFruit.get(16), 4000);
        end.add(ModsItemlist.ChorusFlower.get(1), 500);
        end.apply(collectionRecipe(2, 0))
            .addTo(GTNRRecipeMaps.FRAGMENT_WORLD_COLLECTION_RECIPES);

        Outputs frost = new Outputs();
        frost.add(DIMENSIONS[14].get(1), 50);
        // Ad Astra ice shards become native ice dust; the GTL-only spirit has no native processing chain.
        frost.add(Materials.Ice.getDust(1), 9500);
        frost.apply(collectionRecipe(14, 0))
            .addTo(GTNRRecipeMaps.FRAGMENT_WORLD_COLLECTION_RECIPES);

        Outputs barnard = new Outputs();
        barnard.add(DIMENSIONS[15].get(1), 50);
        barnard.add(ModsItemlist.BarnardaCLog.get(1), 500);
        barnard.add(ModsItemlist.BarnardaCLeaves.get(1), 9500);
        GTRecipeBuilder plants = barnard.apply(collectionRecipe(15, 0));
        FluidStack air = fluid("BarnardaAir", 16000);
        if (air != null) plants.fluidOutputs(air)
            .fluidOutputChances(2000);
        plants.addTo(GTNRRecipeMaps.FRAGMENT_WORLD_COLLECTION_RECIPES);

        GTRecipeBuilder.builder()
            .itemInputs(DIMENSIONS[3].get(0), Materials.Steel.getDust(1), circuit(TWILIGHT_DAMASCUS_CIRCUIT))
            .fluidInputs(Materials.Lubricant.getFluid(100))
            .itemOutputs(Materials.DamascusSteel.getDust(1))
            .duration(200)
            .eut(8)
            .addTo(GTNRRecipeMaps.FRAGMENT_WORLD_COLLECTION_RECIPES);
    }

    private static void addMarkerRecipes() {
        Map<String, Outputs> markerGroups = new HashMap<>();
        for (DimensionHelper.Dimension dimension : DimensionHelper.getAllDim()) {
            Block display = ModBlocks.getBlock(dimension.abbr());
            if (display == null) continue;
            String group = switch (dimension.internalName()) {
                case DimNames.EVERGLADES, DimNames.DEEPDARK -> dimension.internalName();
                default -> dimension.tierKey();
            };
            markerGroups.computeIfAbsent(group, ignored -> new Outputs())
                .add(new ItemStack(display), MARKER_OUTPUT_CHANCE);
        }

        addMarkerRecipe(GTNRItemList.FragmentWorldCollector.get(0), markerGroups.get(DIMENSION_TIER_KEY_PREFIX + 0));
        addMarkerRecipe(ModsItemlist.ContainmentFrame.get(0), markerGroups.get(DimNames.EVERGLADES));
        addMarkerRecipe(ModsItemlist.DarkPortal.get(0), markerGroups.get(DimNames.DEEPDARK));

        ItemStack[] catalysts = { ModsItemlist.HeavyDutyPlateTier1.get(0), ModsItemlist.HeavyDutyPlateTier2.get(0),
            ModsItemlist.HeavyDutyPlateTier3.get(0), ModsItemlist.HeavyDutyPlateTier4.get(0),
            ModsItemlist.HeavyDutyPlateTier5.get(0), ModsItemlist.HeavyDutyPlateTier6.get(0),
            ModsItemlist.HeavyDutyPlateTier7.get(0), ModsItemlist.HeavyDutyPlateTier8.get(0),
            ModsItemlist.LightweightAlloyPlate.get(0) };
        addFueledMarkerRecipes(markerGroups, catalysts, Materials.NitroFuel.getFluid(1000), 2);
        addFueledMarkerRecipes(markerGroups, catalysts, new FluidStack(GTPPFluids.RP1RocketFuel, 1000), 2);
        addFueledMarkerRecipes(markerGroups, catalysts, new FluidStack(GTPPFluids.DenseHydrazineFuelMixture, 700), 4);
        addFueledMarkerRecipes(markerGroups, catalysts, new FluidStack(GTPPFluids.CN3H7O3RocketFuel, 400), 6);
        addFueledMarkerRecipes(markerGroups, catalysts, new FluidStack(GTPPFluids.H8N4C2O4RocketFuel, 100), 9);
    }

    private static void addFueledMarkerRecipes(Map<String, Outputs> markerGroups, ItemStack[] catalysts,
        FluidStack fuel, int maxTier) {
        if (fuel == null) return;
        for (int tier = 1; tier <= maxTier; tier++) {
            addMarkerRecipe(catalysts[tier - 1], markerGroups.get(DIMENSION_TIER_KEY_PREFIX + tier), fuel.copy());
        }
    }

    private static void addMarkerRecipe(ItemStack catalyst, Outputs outputs, FluidStack... fuel) {
        if (catalyst == null || outputs == null || outputs.items.isEmpty()) return;
        outputs.apply(
            GTRecipeBuilder.builder()
                .itemInputs(catalyst.copy())
                .fluidInputs(fuel)
                .duration(200)
                .eut(8))
            .addTo(GTNRRecipeMaps.FRAGMENT_WORLD_COLLECTION_RECIPES);
    }

    private static Data readData() {
        String path = "/assets/" + ModList.GTNeverReset.getID() + "/recipes/fragment_world_collection.json";
        try (InputStream input = FragmentWorldCollectorRecipes.class.getResourceAsStream(path)) {
            if (input == null) throw new IllegalStateException("Missing collector recipe data: " + path);
            return new Gson().fromJson(new InputStreamReader(input, StandardCharsets.UTF_8), Data.class);
        } catch (Exception exception) {
            throw new IllegalStateException("Cannot load collector recipes", exception);
        }
    }

    private static final class Data {

        String[][] ores;
        int[][] oreCounts;
        String[] fluids;
        int[] fluidAmounts;
        int[][] dimensionCounts;
        int[][] dimensionMaps;
    }

    private record OreRecipe(Outputs outputs, int duration) {}

    private static final class OreGroup {

        private final Outputs outputs = new Outputs();
        private int duration;
    }

    private static final class Outputs {

        private final List<ItemStack> items = new ArrayList<>();
        private final List<Integer> chances = new ArrayList<>();

        void add(ItemStack stack, int chance) {
            if (stack == null || stack.getItem() == null) return;
            items.add(stack);
            chances.add(chance);
        }

        GTRecipeBuilder apply(GTRecipeBuilder recipe) {
            return recipe.itemOutputs(
                items.toArray(new ItemStack[0]),
                chances.stream()
                    .mapToInt(Integer::intValue)
                    .toArray());
        }
    }
}
