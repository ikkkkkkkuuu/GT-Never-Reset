package com.xyp.gtneverreset.common.me.routing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityOverloadedProvider;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.me.routing.ae2.GridAccess;
import com.xyp.gtneverreset.common.me.routing.ae2.Patterns;
import com.xyp.gtneverreset.common.me.routing.ae2.ProviderCompat;
import com.xyp.gtneverreset.common.me.routing.machine.MachineLocator;
import com.xyp.gtneverreset.common.me.routing.recipe.PatternContents;
import com.xyp.gtneverreset.common.me.routing.recipe.SkippedCooling;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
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
            MachineLocator.endLookup();
        }
    }

    public static Result find(EntityPlayerMP player, IGrid grid, ItemStack pattern, String localizedCategory) {
        return find(player, grid, pattern, localizedCategory, null);
    }

    public static Result find(EntityPlayerMP player, IGrid grid, ItemStack pattern, String localizedCategory,
        IActionHost terminal) {
        Search search = new Search(player, grid, pattern, localizedCategory, terminal);
        return search.advance(Long.MAX_VALUE);
    }

    /** All mutable search and recipe data belongs to one player's request. Only advanced on the server thread. */
    public static final class Search {

        private final EntityPlayerMP player;
        private final IGrid grid;
        private final IActionHost terminal;
        private final int conflictLimit;
        private final ItemStack pattern;
        private final ItemStack output;
        private final RecipeMap<?> wanted;
        private final List<ItemStack> setup;
        private final String pool;
        private final String preferenceKey;
        private final List<RememberedChoices.ProviderKey> previous;
        private final Set<String> recipeNames;
        private final List<String> words;
        private final Map<String, Boolean> exactNames = new HashMap<>();
        private List<IGrid> networks;
        private GridAccess.ProviderNodes collecting;
        private List<IGridNode> nodes;
        private final Set<IInterfaceViewable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        private PatternContents contents;
        private Scores scores = new Scores();
        private Scores regularScores;
        private int index;
        private int rankIndex;
        private PriorityQueue<ProviderScore> ranked;
        private int eligible;
        private List<Row> rows;
        private boolean cards;
        private long workNanos;
        private long maxSliceNanos;
        private int slices;

        public Search(EntityPlayerMP player, IGrid grid, ItemStack pattern, String localizedCategory,
            IActionHost terminal) {
            this(player, grid, pattern, localizedCategory, terminal, MAX_ROWS);
        }

        public Search(EntityPlayerMP player, IGrid grid, ItemStack pattern, String localizedCategory,
            IActionHost terminal, int conflictLimit) {
            long start = System.nanoTime();
            this.player = player;
            this.grid = grid;
            this.terminal = terminal;
            this.conflictLimit = Math.max(0, Math.min(MAX_ROWS, conflictLimit));
            this.pattern = pattern.copy();
            contents = PatternContents.of(this.pattern, player.worldObj);
            output = Patterns.storedOutput(this.pattern, player.worldObj);
            wanted = PatternRecipeMap.resolve(PatternRecipeMap.name(this.pattern));
            setup = contents.virtualSetup();
            pool = wanted == null ? "" : wanted.unlocalizedName;
            String source = contents.requiresPackagedProvider() ? "packaged:" + contents.packagedRecipe()
                .name() : pool;
            preferenceKey = RememberedChoices.key(source, setup, output);
            previous = RememberedChoices.lookup(player, preferenceKey);
            String category = wanted == null ? "" : wanted.getDefaultRecipeCategory().unlocalizedName;
            String title = localizedCategory.isEmpty() ? StatCollector.translateToLocal(category) : localizedCategory;
            words = ProviderNames.searchTerms(title, category);
            recipeNames = ProviderNames.recipeNames(pool, category, localizedCategory);
            workNanos = System.nanoTime() - start;
        }

        /** A null result means that the scheduler should resume this request next tick. */
        public Result advance(long deadline) {
            long start = System.nanoTime();
            var result = advanceSlice(deadline);
            long elapsed = System.nanoTime() - start;
            maxSliceNanos = Math.max(maxSliceNanos, slices++ == 0 ? elapsed + workNanos : elapsed);
            workNanos += elapsed;
            if (result != null) {
                long workMillis = workNanos / 1_000_000L;
                long maxMillis = maxSliceNanos / 1_000_000L;
                String message = "pattern routing checked {} providers in {} ms of work over {} slices (slowest {} ms)";
                if (workMillis >= 200 || maxMillis >= 50)
                    GTNeverReset.LOG.warn(message, result.providers(), workMillis, slices, maxMillis);
                else GTNeverReset.LOG.debug(message, result.providers(), workMillis, slices, maxMillis);
            }
            return result;
        }

        private Result advanceSlice(long deadline) {
            List<IGrid> linked = GridAccess.linkedGrids(grid);
            List<IGrid> permitted = GridAccess.permittedNetworks(linked, player);
            if (networks == null) {
                networks = permitted;
                collecting = new GridAccess.ProviderNodes(networks);
            } else if (!networks.equals(permitted)) {
                return new Result(pool, preferenceKey, List.of(), List.of(), false, false, 0);
            }
            if (collecting != null) {
                nodes = collecting.advance(deadline);
                if (nodes == null) return null;
                collecting = null;
            }
            // These caches refer to live tiles and must expire before another tick or another player's lookup.
            MachineLocator.beginLookup(linked);
            try {
                do {
                    if (ranked != null) {
                        if (rankIndex < scores.candidates.size()) {
                            var score = scores.candidates.get(rankIndex++);
                            if (!scores.fits || score.has(ProviderScore.REMEMBERED)
                                || !score.has(ProviderScore.SETUP_CONFLICTS)) {
                                ranked.add(score);
                                eligible++;
                            }
                        } else if (!ranked.isEmpty() && rows.size() < MAX_ROWS) {
                            var score = ranked.remove();
                            if (GridAccess.activeOn(score.view, networks)) rows.add(row(score, cards));
                        } else {
                            // A node can move to another network between scoring and result publication.
                            rows.removeIf(row -> !GridAccess.activeOn(row.provider(), networks));
                            List<Conflict> conflicts = new ArrayList<>();
                            appendActive(conflicts, scores.duplicates);
                            appendActive(conflicts, scores.otherConflicts);
                            return new Result(
                                pool,
                                preferenceKey,
                                rows,
                                conflicts,
                                eligible > MAX_ROWS || scores.checked >= MAX_PROVIDERS,
                                scores.unformed,
                                scores.checked);
                        }
                    } else if (index < nodes.size() && scores.checked < MAX_PROVIDERS) {
                        inspect(nodes.get(index++));
                    } else {
                        if (regularScores == null && !scores.fits) {
                            var shortcut = SkippedCooling.beforeFreezer(contents);
                            if (shortcut != null) {
                                regularScores = scores;
                                scores = new Scores();
                                contents = shortcut;
                                index = 0;
                                seen.clear();
                                continue;
                            }
                        }
                        if (regularScores != null && !scores.fits) scores = regularScores;
                        regularScores = null;
                        rank();
                        rows = new ArrayList<>(Math.min(MAX_ROWS, scores.candidates.size()));
                    }
                } while (System.nanoTime() < deadline);
                return null;
            } finally {
                MachineLocator.endLookup();
            }
        }

        private void appendActive(List<Conflict> result, List<Conflict> candidates) {
            for (Conflict conflict : candidates) {
                if (result.size() >= conflictLimit) break;
                if (!GridAccess.activeOn(conflict.provider(), networks)) continue;
                result.add(conflictLimit == MAX_ROWS ? conflict : conflict.detached());
            }
        }

        private void inspect(IGridNode listed) {
            try {
                if (!(listed.getMachine() instanceof IInterfaceViewable view)) return;
                var provider = ProviderCompat.p2pInputOf(view);
                if (!seen.add(provider) || !GridAccess.activeOn(provider, networks)) return;
                var inventory = provider.getPatterns();
                if (inventory == null) return;
                var score = ProviderScorer.score(
                    provider,
                    inventory,
                    regularScores == null ? wanted : null,
                    setup,
                    pattern,
                    output,
                    contents,
                    scores.conflictsScanned < MAX_ROWS && conflictLimit > 0);
                if (contents.hasFluidInputs() && !ProviderCompat.acceptsFluids(provider)) {
                    score.flags = (score.flags & ~ProviderScore.SETUP_FITS) | ProviderScore.SETUP_CONFLICTS
                        | ProviderScore.NO_FLUIDS;
                }
                scores.checked++;
                scores.unformed |= score.feedsUnformedMultiblock;
                scores.fits |= score.has(ProviderScore.SETUP_FITS);
                if (!previous.isEmpty() && (!score.requiresRecipeMatch || score.has(ProviderScore.RECIPE_MATCH))) {
                    int order = previous.indexOf(RememberedChoices.providerKey(provider));
                    if (order >= 0) {
                        score.flags |= ProviderScore.REMEMBERED;
                        score.rememberedOrder = order;
                    }
                }
                if (!score.machineSeen && !score.has(ProviderScore.RECIPE_MATCH) && matchesByName(score)) {
                    score.flags |= ProviderScore.RECIPE_MATCH | ProviderScore.BY_NAME;
                }
                boolean replaceable = !score.duplicatePattern && !score.has(ProviderScore.SETUP_CONFLICTS)
                    && (score.has(ProviderScore.REMEMBERED) || score.has(ProviderScore.RECIPE_MATCH));
                ItemStack single = pattern;
                if (replaceable && !score.sameOutputSlots.isEmpty() && pattern.stackSize > 1) {
                    single = pattern.copy();
                    single.stackSize = 1;
                }
                for (int slot : score.sameOutputSlots) {
                    if (scores.conflictsScanned >= MAX_ROWS) break;
                    ItemStack existing = inventory.getStackInSlot(slot);
                    if (existing == null) continue;
                    scores.conflictsScanned++;
                    boolean duplicate = Patterns.sameEncodedPattern(pattern, existing);
                    var bucket = duplicate ? scores.duplicates : scores.otherConflicts;
                    // Keep fallback candidates for providers that disconnect between slices. Reuse only identical
                    // private snapshots. Each published row gets its own copy and keeps its original slot identity.
                    ItemStack last = bucket.isEmpty() ? null
                        : bucket.get(bucket.size() - 1)
                            .pattern();
                    ItemStack snapshot = conflictLimit < MAX_ROWS && ItemStack.areItemStacksEqual(last, existing) ? last
                        : existing.copy();
                    bucket.add(
                        new Conflict(
                            provider,
                            slot,
                            existing,
                            snapshot,
                            score.name,
                            score.icon,
                            duplicate,
                            replaceable && existing.stackSize == 1 && inventory.isItemValidForSlot(slot, single)));
                }
                score.sameOutputSlots = List.of();
                if (score.has(ProviderScore.REMEMBERED) || score.has(ProviderScore.RECIPE_MATCH)) {
                    scores.takesCard |= score.takesCard;
                    score.exactName = matchesExactName(score.name);
                    score.encounterOrder = scores.checked;
                    scores.candidates.add(score);
                }
            } catch (RuntimeException | LinkageError failure) {
                GTNeverReset.LOG.debug("could not check a pattern provider", failure);
            }
        }

        private boolean matchesByName(ProviderScore score) {
            if (score.view instanceof TileEntityOverloadedProvider provider) {
                if (!provider.hasCustomName() || contents.isCraftingPattern()) return false;
                // An exact pool title can be shorter than the minimum length for fuzzy matching.
                if (matchesExactName(score.name)) return true;
            } else if (words.isEmpty() || !ProviderCompat.isCustomNamed(score.view)) return false;
            return ProviderNames.containsAny(score.name, words);
        }

        private boolean matchesExactName(String name) {
            return exactNames.computeIfAbsent(name, key -> ProviderNames.matchesExact(key, recipeNames));
        }

        private void rank() {
            cards = terminal != null && scores.takesCard && CapacityCards.canSource(grid, terminal, player);
            ranked = new PriorityQueue<>(
                Comparator.comparing((ProviderScore score) -> !isAvailable(score, cards))
                    .thenComparing(SUITABILITY_ORDER)
                    .thenComparing(score -> !score.exactName)
                    .thenComparingInt(score -> score.rememberedOrder)
                    .thenComparing(PREFERENCE_ORDER)
                    .thenComparing(POSITION_ORDER)
                    .thenComparingInt(score -> score.encounterOrder));
        }

        private static final class Scores {

            private final List<ProviderScore> candidates = new ArrayList<>();
            private final List<Conflict> duplicates = new ArrayList<>();
            private final List<Conflict> otherConflicts = new ArrayList<>();
            private int conflictsScanned;
            private boolean takesCard;
            private int checked;
            private boolean fits;
            private boolean unformed;
        }
    }

    private static boolean isAvailable(ProviderScore score, boolean cards) {
        return !score.has(ProviderScore.SETUP_CONFLICTS) && !score.duplicatePattern && !isFull(score, cards);
    }

    private static boolean isFull(ProviderScore score, boolean cards) {
        return score.freeSlots == 0 && !(score.takesCard && cards);
    }

    private static Row row(ProviderScore score, boolean cards) {
        var machine = score.getPrimaryMachine();
        if (machine != null && machine.getMetaTileEntity() == null) machine = null;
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

    public record Conflict(IInterfaceViewable provider, int slot, ItemStack original, ItemStack pattern, String name,
        ItemStack icon, boolean samePattern, boolean replaceable) {

        private Conflict detached() {
            return new Conflict(provider, slot, original, pattern.copy(), name, icon, samePattern, replaceable);
        }

        public boolean unchanged(ItemStack current) {
            return current == original && ItemStack.areItemStacksEqual(current, pattern);
        }
    }

    public record Result(String pool, String preferenceKey, List<Row> rows, List<Conflict> conflicts, boolean truncated,
        boolean unformed, int providers) {}
}
