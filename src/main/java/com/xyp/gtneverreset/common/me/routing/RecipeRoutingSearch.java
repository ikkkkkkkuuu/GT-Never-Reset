package com.xyp.gtneverreset.common.me.routing;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityOverloadedProvider;
import com.xyp.gtneverreset.common.machine.multiblock.AssemblerMatrix;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.me.routing.ae2.GridAccess;
import com.xyp.gtneverreset.common.me.routing.ae2.Patterns;
import com.xyp.gtneverreset.common.me.routing.ae2.ProviderCompat;
import com.xyp.gtneverreset.common.me.routing.machine.MachineLocator;
import com.xyp.gtneverreset.common.me.routing.recipe.PatternContents;
import com.xyp.gtneverreset.common.me.routing.recipe.RecipeMaps;
import com.xyp.gtneverreset.common.me.routing.recipe.SkippedCooling;

import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionHost;
import appeng.api.util.IInterfaceViewable;
import appeng.parts.p2p.PartP2PInterface;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.recipe.RecipeMap;

public final class RecipeRoutingSearch {

    public static final int MAX_ROWS = 4096;
    private static final int MAX_PROVIDERS = 16_384;

    private static final Comparator<ProviderScore> SUITABILITY_ORDER = Comparator
        .comparing((ProviderScore score) -> score.has(ProviderScore.SETUP_CONFLICTS))
        .thenComparing(score -> score.has(ProviderScore.BY_NAME))
        .thenComparing(score -> !score.has(ProviderScore.SETUP_FITS));

    private static final Comparator<ProviderScore> PREFERENCE_ORDER = Comparator
        .comparing((ProviderScore score) -> score.hasSpareSetup)
        .thenComparing(score -> score.has(ProviderScore.HAS_SAME_OUTPUT))
        .thenComparing(score -> score.freeSlots == 0);

    private static final Comparator<ProviderScore> POSITION_ORDER = Comparator
        .comparingInt((ProviderScore score) -> score.dim)
        .thenComparingInt(score -> score.x)
        .thenComparingInt(score -> score.y)
        .thenComparingInt(score -> score.z);

    private RecipeRoutingSearch() {}

    public static boolean canPlace(EntityPlayerMP player, IGrid grid, ItemStack pattern, Row row) {
        var provider = row.provider();
        var inventory = provider.getPatterns();
        if (inventory == null) return false;
        try {
            if (provider instanceof AssemblerMatrix && !inventory.isItemValidForSlot(0, pattern)) return false;
            var contents = PatternContents.of(pattern, player.worldObj);
            if (contents.hasFluidInputs() && !ProviderCompat.acceptsFluids(provider)) return false;
            var map = PatternRecipeMap.resolve(PatternRecipeMap.name(pattern));
            var output = Patterns.storedOutput(pattern, player.worldObj);
            var setup = contents.virtualSetup();
            MachineLocator.beginLookup(GridAccess.linkedGrids(grid));
            var checked = ProviderScorer.score(provider, inventory, map, setup, pattern, output, contents);
            if (checked.has(ProviderScore.SETUP_FITS)) return true;
            var shortcut = SkippedCooling.beforeFreezer(contents);
            if (shortcut != null) {
                var cooled = ProviderScorer.score(provider, inventory, null, setup, pattern, output, shortcut);
                if (cooled.has(ProviderScore.SETUP_FITS)) return true;
            }
            if ((provider instanceof PartP2PInterface || provider instanceof TileEntityOverloadedProvider)
                && (row.flags() & ProviderScore.SETUP_FITS) != 0) return false;
            return !checked.has(ProviderScore.SETUP_CONFLICTS) && (checked.has(ProviderScore.RECIPE_MATCH)
                || !checked.machineSeen && (row.flags() & (ProviderScore.REMEMBERED | ProviderScore.BY_NAME)) != 0);
        } catch (RuntimeException | LinkageError failure) {
            GTNeverReset.LOG.debug("could not recheck a pattern route", failure);
            return false;
        } finally {
            RecipeMaps.endLookup();
            MachineLocator.endLookup();
        }
    }

    public static Result find(EntityPlayerMP player, IGrid grid, ItemStack pattern, String localizedCategory) {
        return find(player, grid, pattern, localizedCategory, null);
    }

    public static Result find(EntityPlayerMP player, IGrid grid, ItemStack pattern, String localizedCategory,
        IActionHost terminal) {
        long start = System.nanoTime();
        try {
            var world = player.worldObj;
            var contents = PatternContents.of(pattern, world);
            var output = Patterns.storedOutput(pattern, world);
            var wanted = PatternRecipeMap.resolve(PatternRecipeMap.name(pattern));
            var setup = contents.virtualSetup();
            String pool = wanted == null ? "" : wanted.unlocalizedName;
            String key = RememberedChoices.key(pool, setup, output);
            var previous = RememberedChoices.lookup(player, key);
            var networks = GridAccess.linkedGrids(grid);
            var providers = GridAccess.patternProviders(networks, player);
            MachineLocator.beginLookup(networks);
            var scored = score(providers, wanted, setup, pattern, output, contents);
            var beforeFreezer = SkippedCooling.beforeFreezer(contents);
            if (beforeFreezer != null && scored.stream()
                .noneMatch(score -> score.has(ProviderScore.SETUP_FITS))) {
                RecipeMaps.endLookup();
                var shortcut = score(providers, null, setup, pattern, output, beforeFreezer);
                if (shortcut.stream()
                    .anyMatch(score -> score.has(ProviderScore.SETUP_FITS))) scored = shortcut;
            }
            String category = wanted == null ? "" : wanted.getDefaultRecipeCategory().unlocalizedName;
            List<String> words = ProviderNames.significantWords(
                localizedCategory.isEmpty() ? StatCollector.translateToLocal(category) : localizedCategory);
            List<Conflict> conflicts = new ArrayList<>();
            var rememberedPositions = new IdentityHashMap<ProviderScore, Integer>();
            var exactNames = new HashSet<ProviderScore>();
            var recipeNames = ProviderNames.recipeNames(pool, category, localizedCategory);
            for (ProviderScore score : scored) {
                if (ProviderNames.matchesExact(score.name, recipeNames)) exactNames.add(score);
                int rememberedIndex = previous.indexOf(RememberedChoices.providerKey(score.view));
                if (rememberedIndex >= 0 && (!score.chamberPoolRestricted || score.has(ProviderScore.RECIPE_MATCH))) {
                    score.flags |= ProviderScore.REMEMBERED;
                    rememberedPositions.put(score, rememberedIndex);
                }
                if (!score.machineSeen && !score.has(ProviderScore.RECIPE_MATCH)
                    && ProviderCompat.isCustomNamed(score.view)
                    && ProviderNames.containsAny(score.name, words)) {
                    score.flags |= ProviderScore.RECIPE_MATCH | ProviderScore.BY_NAME;
                }
                var patterns = score.view.getPatterns();
                for (int slot : score.sameOutputSlots) {
                    if (conflicts.size() >= MAX_ROWS) break;
                    ItemStack existing = patterns.getStackInSlot(slot);
                    if (existing != null) conflicts.add(
                        new Conflict(
                            score.view,
                            slot,
                            existing.copy(),
                            score.name,
                            score.icon,
                            Patterns.sameEncodedPattern(pattern, existing)));
                }
            }
            conflicts.sort(
                Comparator.comparing(Conflict::samePattern)
                    .reversed());
            int checked = scored.size();
            boolean unformed = scored.stream()
                .anyMatch(score -> score.feedsUnformedMultiblock);
            boolean anyFits = scored.stream()
                .anyMatch(score -> score.has(ProviderScore.SETUP_FITS));
            scored.removeIf(
                score -> !score.has(ProviderScore.REMEMBERED)
                    && (!score.has(ProviderScore.RECIPE_MATCH) || anyFits && score.has(ProviderScore.SETUP_CONFLICTS)));
            boolean cards = terminal != null && scored.stream()
                .anyMatch(score -> score.takesCard) && CapacityCards.canSource(grid, terminal, player);
            scored.sort(
                Comparator.comparing((ProviderScore score) -> !isAvailable(score, cards))
                    .thenComparing(SUITABILITY_ORDER)
                    .thenComparing(score -> !exactNames.contains(score))
                    .thenComparingInt(score -> rememberedPositions.getOrDefault(score, Integer.MAX_VALUE))
                    .thenComparing(PREFERENCE_ORDER)
                    .thenComparing(POSITION_ORDER));
            var rows = scored.stream()
                .limit(MAX_ROWS)
                .map(score -> row(score, cards))
                .toList();
            long elapsed = (System.nanoTime() - start) / 1_000_000L;
            if (elapsed >= 200)
                GTNeverReset.LOG.warn("pattern routing checked {} providers in {} ms", checked, elapsed);
            else GTNeverReset.LOG.debug("pattern routing checked {} providers in {} ms", checked, elapsed);
            return new Result(
                pool,
                key,
                rows,
                conflicts,
                scored.size() > MAX_ROWS || checked >= MAX_PROVIDERS,
                unformed,
                checked);
        } finally {
            RecipeMaps.endLookup();
            MachineLocator.endLookup();
        }
    }

    private static List<ProviderScore> score(Iterable<IInterfaceViewable> providers, RecipeMap<?> wanted,
        List<ItemStack> setup, ItemStack pattern, ItemStack output, PatternContents contents) {
        List<ProviderScore> result = new ArrayList<>();
        for (IInterfaceViewable view : providers) {
            if (result.size() >= MAX_PROVIDERS) break;
            var patterns = view.getPatterns();
            if (patterns == null) continue;
            try {
                if (view instanceof AssemblerMatrix && !patterns.isItemValidForSlot(0, pattern)) continue;
                var candidate = ProviderScorer.score(view, patterns, wanted, setup, pattern, output, contents);
                if (contents.hasFluidInputs() && !ProviderCompat.acceptsFluids(view)) {
                    candidate.flags = (candidate.flags & ~ProviderScore.SETUP_FITS) | ProviderScore.SETUP_CONFLICTS
                        | ProviderScore.NO_FLUIDS;
                }
                result.add(candidate);
            } catch (RuntimeException | LinkageError failure) {
                GTNeverReset.LOG.debug("could not check a pattern provider", failure);
            }
        }
        return result;
    }

    private static boolean isAvailable(ProviderScore score, boolean cards) {
        return !score.has(ProviderScore.SETUP_CONFLICTS) && !score.duplicatePattern && !isFull(score, cards);
    }

    private static boolean isFull(ProviderScore score, boolean cards) {
        return score.freeSlots == 0 && !(score.takesCard && cards);
    }

    private static Row row(ProviderScore score, boolean cards) {
        var machine = score.getPrimaryMachine();
        String name = machine == null ? score.name
            : machine.getMetaTileEntity()
                .getLocalNameKey();
        ItemStack icon = machine == null ? score.icon
            : machine.getMetaTileEntity()
                .getStackForm(1);
        long voltage = machine == null ? 0 : inputVoltage(machine);
        return new Row(
            score.view,
            name,
            score.name,
            icon,
            voltage,
            score.freeSlots,
            score.takesCard,
            isAvailable(score, cards),
            isFull(score, cards),
            score.flags,
            score.reason,
            List.copyOf(score.setupItems),
            score.dim,
            score.x,
            score.y,
            score.z);
    }

    private static long inputVoltage(IGregTechTileEntity machine) {
        var meta = machine.getMetaTileEntity();
        if (meta instanceof MTEMultiBlockBase controller) {
            long voltage = 0;
            // Display one energy packet's voltage. Some GT processing APIs aggregate hatch power.
            for (var hatch : controller.getExoticAndNormalEnergyHatchList()) {
                var base = hatch.getBaseMetaTileEntity();
                if (base != null) voltage = Math.max(voltage, base.getInputVoltage());
            }
            return voltage > 0 ? voltage : Math.max(0, controller.getMaxInputVoltage());
        }
        return meta instanceof MetaTileEntity electric && electric.isElectric() ? Math.max(0, machine.getInputVoltage())
            : 0;
    }

    public record Row(IInterfaceViewable provider, String name, String providerName, ItemStack icon, long voltage,
        int freeSlots, boolean takesCard, boolean available, boolean full, int flags, String reason,
        List<ItemStack> setup, int dimension, int x, int y, int z) {}

    public record Conflict(IInterfaceViewable provider, int slot, ItemStack pattern, String name, ItemStack icon,
        boolean samePattern) {}

    public record Result(String pool, String preferenceKey, List<Row> rows, List<Conflict> conflicts, boolean truncated,
        boolean unformed, int providers) {}
}
