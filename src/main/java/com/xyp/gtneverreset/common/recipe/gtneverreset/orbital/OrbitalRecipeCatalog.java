package com.xyp.gtneverreset.common.recipe.gtneverreset.orbital;

import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.Furnace;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeSupport.RecipeData;
import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalSourceResolver.NativeSelector;
import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.recipes.OrbitalReagentRecipes;

import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gregtech.api.util.GTUtility.FluidId;
import gregtech.api.util.GTUtility.ItemId;

/** Startup-only registration, native recipe resolution and exact route composition. */
public final class OrbitalRecipeCatalog {

    private static final int MAX_GRAPH_PASSES = 256;

    // Flat step storage: each chain owns a contiguous range, without nested recipe lists.
    private final List<StepRef> chainSteps = new ArrayList<>();
    private final List<StepRef> sequenceSteps = new ArrayList<>();
    private final List<RecipeSequence> recipeSequences = new ArrayList<>();

    private final List<RecipeChain> chains = new ArrayList<>();
    private final Map<String, Integer> primary = new LinkedHashMap<>();
    private final List<Expansion> expansions = new ArrayList<>();
    private final List<ReagentRecycling> reagentRecycling = new ArrayList<>();
    private final Set<Object> deferredReagents = new LinkedHashSet<>();
    private final Set<StepRef> marks = new LinkedHashSet<>();
    private final Map<StepRef, InputSubstitution[]> substitutedInputs = new LinkedHashMap<>();
    private final Map<StepRef, Integer> roundedOutputChanceBatches = new LinkedHashMap<>();
    private final Map<Integer, Integer> substitutedChains = new LinkedHashMap<>();
    private final Map<Integer, ItemId> selectorCircuits = new LinkedHashMap<>();
    private final Set<Integer> availableInputChains = new LinkedHashSet<>();
    private final Map<Integer, Object[]> outputMarkers = new LinkedHashMap<>();
    private final Map<Integer, Object[]> displayOutputs = new LinkedHashMap<>();
    private final Map<Integer, Object[]> planningTargets = new LinkedHashMap<>();
    private final Set<Object> registeredReagentSyntheses = new LinkedHashSet<>();
    private final Set<Object> registeredReagentDecompositions = new LinkedHashSet<>();
    private final Set<Object> externalReagents = new LinkedHashSet<>();
    private final Map<StepRef, RecipeData> resolved = new LinkedHashMap<>();

    public Entry registerChain(String tag, Object root, Object[] outputs, StepRef... steps) {
        return registerChain(tag, root, outputs, null, steps);
    }

    public Entry registerChain(String tag, Object root, Object[] outputs, Object[] boundaries, StepRef... steps) {
        if (primary.putIfAbsent(tag, chains.size()) != null)
            throw new IllegalArgumentException("Duplicate route: " + tag);
        return registerAlternativeChain(tag, root, outputs, boundaries, steps);
    }

    public Entry registerAlternativeChain(String tag, Object root, Object[] outputs, StepRef... steps) {
        return registerAlternativeChain(tag, root, outputs, null, steps);
    }

    public Entry registerAlternativeChain(String tag, Object root, Object[] outputs, Object[] boundaries,
        StepRef... steps) {
        return add(tag, root, outputs, boundaries, null, 0, steps);
    }

    private Entry add(String tag, Object root, Object[] outputs, Object[] boundaries, Object substitute, int multiplier,
        StepRef... steps) {
        int start = chainSteps.size();
        Collections.addAll(chainSteps, steps);
        chains.add(
            new RecipeChain(
                tag,
                resourceKey(root),
                keys(outputs),
                start,
                chainSteps.size(),
                primary.get(tag),
                substitute,
                boundaries == null ? null : keys(boundaries),
                multiplier));
        return new Entry(chains.size() - 1);
    }

    private static Object[] keys(Object[] values) {
        return Arrays.stream(values)
            .map(OrbitalRecipeCatalog::resourceKey)
            .toArray();
    }

    public void registerInputAlternative(String tag, ItemId alternative, int multiplier) {
        var original = chains.get(primary.get(tag));
        add(
            tag,
            alternative,
            original.protectedOutputs(),
            original.boundaryMaterials(),
            original.balanceRoot(),
            multiplier);
    }

    public void registerRootSubstitution(String tag, String sourceTag, Object root, Object replaced, Object[] outputs,
        StepRef step) {
        substitutedChains.put(chains.size(), primary.get(sourceTag));
        add(tag, root, outputs, null, resourceKey(replaced), 0, step);
    }

    /** Override key outputs for this tag's existing entries; their identities allow chaining across all tags. */
    public void setExistingEntriesKeyOutputs(String tag, Object... outputs) {
        int tagIndex = primary.getOrDefault(tag, -1);
        if (tagIndex < 0) throw new IllegalArgumentException("unknown key output tag: " + tag);
        Object[] outputKeys = Arrays.stream(outputs)
            .map(OrbitalRecipeCatalog::resourceKey)
            .toArray();
        for (int entry = 0; entry < chains.size(); entry++) {
            RecipeChain chain = chains.get(entry);
            if (chain == null || chain.tagIndex() != tagIndex) continue;
            outputMarkers.put(entry, outputKeys);
        }
    }

    private Object[] keyOutputs(int entry) {
        return outputMarkers.getOrDefault(
            entry,
            chains.get(entry)
                .protectedOutputs());
    }

    /** Explicit entry handles keep local rules independent of later registration order. */
    public final class Entry {

        private final int index;

        private Entry(int index) {
            this.index = index;
        }

        /** Presentation only: composition boundaries and execution targets keep their existing meanings. */
        public void setDisplayOutputs(Object... outputs) {
            displayOutputs.put(
                index,
                Arrays.stream(outputs)
                    .map(OrbitalRecipeCatalog::resourceKey)
                    .toArray());
        }

        public void setPlanningTargets(Object... outputs) {
            if (outputs.length == 0) throw new IllegalArgumentException("empty planning targets");
            planningTargets.put(
                index,
                Arrays.stream(outputs)
                    .map(OrbitalRecipeCatalog::resourceKey)
                    .toArray());
        }

        public void requireCircuit(int configuration) {
            if (configuration < 1 || configuration > 24) throw new IllegalArgumentException("invalid route circuit");
            selectorCircuits.put(index, ItemId.create(GTUtility.getIntegratedCircuit(configuration)));
        }

        public void useAvailableInputsOnly() {
            availableInputChains.add(index);
        }

        public void includeSynthesisStep(RecipeMap<?> map, Object target, Object inputs, int circuit) {
            includeSynthesisStep(target, registerNativeStep(map, inputs, target, circuit, false));
        }

        public void includeSynthesisStep(Object target, StepRef recipe) {
            expansions.add(new Expansion(recipe, resourceKey(target), true, index));
        }

        public void includeDecompositionStep(RecipeMap<?> map, Object target, Object outputs, int circuit) {
            expansions.add(
                new Expansion(
                    registerNativeStep(map, target, outputs, circuit, true),
                    resourceKey(target),
                    false,
                    index));
        }
    }

    public StepRef markRecipe(RecipeMap<?> map, Object input, Object output, int circuit) {
        return registerNativeStep(map, input, output, circuit, false);
    }

    /** Scan the native input, then replace its material form once in the startup cache, keeping all quantities. */
    public StepRef markRecipeWithSubstitutedInput(RecipeMap<?> map, ItemId original, ItemId replacement, Object output,
        int circuit) {
        return markRecipeWithSubstitutedInputs(
            map,
            new ItemId[] { original },
            new ItemId[] { replacement },
            output,
            circuit);
    }

    /** Convert a source material form using its exact whole-item ratio, preserving native processing work. */
    public StepRef markRecipeWithSubstitutedInput(RecipeMap<?> map, ItemId original, ItemId replacement, int multiplier,
        Object output, int circuit) {
        if (multiplier <= 0) throw new IllegalArgumentException("input substitution requires a positive ratio");
        StepRef mark = markRecipeWithSubstitutedInput(map, original, replacement, output, circuit);
        substitutedInputs.put(mark, new InputSubstitution[] { new InputSubstitution(replacement, multiplier) });
        return mark;
    }

    /** Replace multiple source item forms in one startup step; matching still uses all native identities. */
    public StepRef markRecipeWithSubstitutedInputs(RecipeMap<?> map, ItemId[] originals, ItemId[] replacements,
        Object output, int circuit) {
        if (originals.length == 0 || originals.length != replacements.length)
            throw new IllegalArgumentException("input substitutions require matching nonempty arrays");
        StepRef mark = markRecipe(map, originals.length == 1 ? originals[0] : originals.clone(), output, circuit);
        substitutedInputs.put(
            mark,
            Arrays.stream(replacements)
                .map(item -> new InputSubstitution(item, 1))
                .toArray(InputSubstitution[]::new));
        return mark;
    }

    /** Balance a finite source sequence and cancel its returned input once during startup. */
    public StepRef markRecipeSequence(RecipeMap<?> map, Object input, Object output, StepRef... steps) {
        if (steps.length == 0) throw new IllegalArgumentException("empty recipe sequence");
        StepRef mark = new StepRef(map, input, output);
        int start = sequenceSteps.size();
        Collections.addAll(sequenceSteps, steps);
        recipeSequences
            .add(new RecipeSequence(mark, resourceKey(input), resourceKey(output), start, sequenceSteps.size()));
        return mark;
    }

    /** Round chance outputs over the specified source batch, without changing the source pool recipe. */
    public StepRef markRecipeWithRoundedOutputChances(RecipeMap<?> map, Object input, Object output, int circuit,
        int batches) {
        if (batches <= 0) throw new IllegalArgumentException("invalid output chance batch");
        StepRef mark = markRecipe(map, input, output, circuit);
        roundedOutputChanceBatches.put(mark, batches);
        return mark;
    }

    /** Prepare a fixed source recipe without registering it in any GT recipe pool. */
    public StepRef markFixedRecipe(RecipeMap<?> map, Object input, Object output, GTRecipe recipe) {
        if (recipe == null || recipe.mEUt <= 0) throw new IllegalArgumentException("invalid fixed recipe");
        StepRef mark = new StepRef(map, input, output);
        resolved.put(mark, OrbitalRecipeSupport.prepareSourceRecipe(map, recipe));
        return mark;
    }

    /** Cache a dynamic source's deterministic long-quantity equivalent during startup. */
    public StepRef markPreparedRecipe(RecipeMap<?> map, Object input, Object output, RecipeData data) {
        if (data == null || data.inputs.isEmpty() || data.outputs.isEmpty() || data.times.isEmpty())
            throw new IllegalArgumentException("invalid prepared recipe");
        StepRef mark = new StepRef(map, input, output);
        resolved.put(mark, data);
        return mark;
    }

    /** Register named common reagents and their stored upstream syntheses once, during startup. */
    public void includeSynthesisPath(Object... targets) {
        Set<Object> pending = new LinkedHashSet<>(Arrays.asList(targets));
        Set<Object> visited = new LinkedHashSet<>();
        while (!pending.isEmpty()) {
            Object target = pending.iterator()
                .next();
            pending.remove(target);
            if (!visited.add(target)) continue;
            var recipe = OrbitalReagentRecipes.getInputSynthesis(target);
            if (recipe == null) continue;
            if (registeredReagentSyntheses.add(target))
                includeSynthesisStep(recipe.pool(), target, recipe.inputs(), recipe.circuit());
            if (recipe.inputs() instanceof Object[]inputs) Collections.addAll(pending, inputs);
            else pending.add(recipe.inputs());
        }
    }

    /** Register one stored synthesis step, retaining the caller's existing upstream input boundary. */
    public void includeSynthesisStep(Object target) {
        var recipe = OrbitalReagentRecipes.getInputSynthesis(target);
        if (recipe == null) throw new IllegalArgumentException("unknown reagent synthesis: " + target);
        if (registeredReagentSyntheses.add(target))
            includeSynthesisStep(recipe.pool(), target, recipe.inputs(), recipe.circuit());
    }

    public void includeSynthesisStep(RecipeMap<?> map, Object target, Object inputs, int circuit) {
        // Furnace and fluid-container fallback recipes are generated on lookup, rather than listed in
        // getAllRecipes(). Keep native container returns and processing work in the composed route.
        StepRef mark = map == Furnace || map == RecipeMaps.cannerRecipes
            ? markFixedRecipe(
                map,
                inputs,
                target,
                OrbitalSourceResolver.require(map, new ItemStack[] { ((ItemId) inputs).getItemStack(1) }))
            : registerNativeStep(map, inputs, target, circuit, true);
        expansions.add(new Expansion(mark, resourceKey(target), true));
    }

    /** Register the stored downstream decomposition path once, during startup. */
    public void includeDecompositionPath(Object... targets) {
        Set<Object> pending = new LinkedHashSet<>(Arrays.asList(targets));
        while (!pending.isEmpty()) {
            Object target = pending.iterator()
                .next();
            pending.remove(target);
            if (!registeredReagentDecompositions.add(target)) continue;
            var recipe = OrbitalReagentRecipes.getOutputDecomposition(target);
            if (recipe == null) continue;
            includeDecompositionStep(recipe.pool(), target, recipe.inputs(), recipe.outputs(), recipe.circuit());
            if (recipe.outputs() instanceof Object[]outputs) Collections.addAll(pending, outputs);
            else pending.add(recipe.outputs());
        }
    }

    public void includeDecompositionStep(RecipeMap<?> map, Object target, Object outputs, int circuit) {
        includeDecompositionStep(map, target, target, outputs, circuit);
    }

    /** Match specific input identities while balancing only the output branch's target resource. */
    public void includeDecompositionStep(RecipeMap<?> map, Object target, Object inputs, Object outputs, int circuit) {
        expansions
            .add(new Expansion(registerNativeStep(map, inputs, outputs, circuit, true), resourceKey(target), false));
    }

    /** Reuse one coproduct for another reagent before synthesizing or decomposing their net remainders. */
    public void registerReagentRecycling(RecipeMap<?> map, Object returned, Object needed, int circuit) {
        reagentRecycling.add(
            new ReagentRecycling(
                registerNativeStep(map, returned, needed, circuit, true),
                resourceKey(returned),
                resourceKey(needed)));
        deferredReagents.add(resourceKey(returned));
        deferredReagents.add(resourceKey(needed));
    }

    /** Keep reusable reagents intact until every main line, branch and returned input has been combined. */
    public void registerDeferredReagents(Object... resources) {
        for (Object resource : resources) deferredReagents.add(resourceKey(resource));
    }

    /** Declare external supply; compilation applies this boundary after collecting all reagent paths. */
    public void registerExternalReagents(Object... resources) {
        for (Object resource : resources) externalReagents.add(resourceKey(resource));
    }

    private StepRef registerNativeStep(RecipeMap<?> map, Object input, Object output, int circuit, boolean optional) {
        if (input == null && output == null)
            throw new IllegalArgumentException("recipe mark must identify an input or output: " + map);
        StepRef mark = new StepRef(map, input, output, new NativeSelector(map, input, output, circuit), optional);
        marks.add(mark);
        return mark;
    }

    private String routeName(int entry) {
        return chains.get(entry)
            .tag() + " ["
            + entry
            + "]";
    }

    /** A shared source can belong to several routes, including through nested sequences. Look up owners on failure. */
    private List<String> stepLocations(StepRef mark) {
        List<String> locations = new ArrayList<>();
        for (int entry = 0; entry < chains.size(); entry++) {
            RecipeChain chain = chains.get(entry);
            if (chain == null) continue;
            for (int i = chain.start(); i < chain.end(); i++) {
                if (chainSteps.get(i) == mark) locations
                    .add(routeName(entry) + " step " + (i - chain.start() + 1) + "/" + (chain.end() - chain.start()));
            }
        }
        for (Expansion expansion : expansions) {
            if (expansion.recipe() == mark) locations.add(
                (expansion.entry() < 0 ? "shared reagent" : routeName(expansion.entry()))
                    + (expansion.synthesis() ? " synthesis" : " decomposition"));
        }
        for (var recycling : reagentRecycling) {
            if (recycling.recipe() == mark) locations.add("reagent recycling");
        }
        for (var sequence : recipeSequences) {
            for (int i = sequence.start(); i < sequence.end(); i++) {
                if (sequenceSteps.get(i) != mark) continue;
                for (String owner : stepLocations(sequence.mark())) locations.add(
                    owner + " / sequence step "
                        + (i - sequence.start() + 1)
                        + "/"
                        + (sequence.end() - sequence.start()));
            }
        }
        if (locations.isEmpty()) locations.add("standalone source");
        return locations;
    }

    private String describeStep(StepRef mark) {
        return String.join(", ", stepLocations(mark)) + ": " + mark;
    }

    private static boolean equivalentWork(RecipeData a, RecipeData b) {
        if (a.times.size() != 1 || b.times.size() != 1) return a.times.equals(b.times);
        var x = a.times.entrySet()
            .iterator()
            .next();
        var y = b.times.entrySet()
            .iterator()
            .next();
        return x.getKey()
            .map()
            == y.getKey()
                .map()
            && x.getValue()
                .equals(y.getValue())
            && x.getKey()
                .recipe().mEUt
                == y.getKey()
                    .recipe().mEUt;
    }

    // Resolve each native recipe pool once at load time. A missing step only excludes its dependent lines.
    private void scanMarkedRecipes() {
        Set<NativeSelector> selectors = new LinkedHashSet<>();
        for (StepRef step : marks) selectors.add(step.selector);
        var sources = new OrbitalSourceResolver(selectors);
        for (StepRef mark : marks) {
            try {
                for (RecipeData source : sources
                    .preparedSources(mark.selector, roundedOutputChanceBatches.getOrDefault(mark, 0))) {
                    var prepared = source;
                    InputSubstitution[] replacements = substitutedInputs.get(mark);
                    if (replacements != null) {
                        Object[] originals = mark.input() instanceof Object[]markedInputs ? markedInputs
                            : new Object[] { mark.input() };
                        for (int index = 0; index < replacements.length; index++) {
                            prepared = Objects.requireNonNull(
                                prepared.withAlternativeInput(
                                    originals[index],
                                    replacements[index].item(),
                                    replacements[index].multiplier()),
                                () -> "missing source input for substitution: " + mark);
                        }
                    }
                    var previous = resolved.putIfAbsent(mark, prepared);
                    // GT may register both production and recycling copies of the same unified recipe.
                    if (previous != null
                        && (!previous.inputs.equals(prepared.inputs) || !previous.outputs.equals(prepared.outputs)
                            || !previous.catalysts.equals(prepared.catalysts)
                            || !equivalentWork(previous, prepared)))
                        throw new IllegalStateException("ambiguous recipe mark " + mark);

                }
            } catch (RuntimeException ex) {
                resolved.remove(mark);
                GTNeverReset.LOG.warn("invalid orbital source {}", describeStep(mark), ex);
            }
        }
        for (StepRef mark : marks) {
            if (resolved.containsKey(mark)) continue;
            if (!mark.optional) GTNeverReset.LOG.warn("Unresolved orbital step: {}", describeStep(mark));
        }
        for (RecipeSequence sequence : recipeSequences) {
            if (!resolved.keySet()
                .containsAll(sequenceSteps.subList(sequence.start(), sequence.end()))) continue;
            try {
                RecipeData prepared = composeMarkedSteps(
                    sequenceSteps,
                    sequence.start(),
                    sequence.end(),
                    new Object[] { sequence.output() }).netInputsAndOutputs(sequence.input());
                validateConnections(
                    prepared,
                    collectIntermediateResources(sequenceSteps, sequence.start(), sequence.end()),
                    new LinkedHashSet<>(Arrays.asList(sequence.input(), sequence.output())),
                    "sequence " + sequence.mark());
                resolved.put(sequence.mark(), prepared);
            } catch (RuntimeException ex) {
                GTNeverReset.LOG.warn("invalid orbital source sequence {}", describeStep(sequence.mark()), ex);
            }
        }
    }

    List<Route> compile() {
        scanMarkedRecipes();
        expansions.removeIf(expansion -> expansion.synthesis() && externalReagents.contains(expansion.key()));
        RecipeData[] routes = new RecipeData[chains.size()];
        for (int i = 0; i < routes.length; i++) {
            RecipeChain chain = chains.get(i);
            if (!resolved.keySet()
                .containsAll(chainSteps.subList(chain.start(), chain.end()))) continue;
            if (chain.inputMultiplier() > 0 && routes[chain.tagIndex()] == null) continue;
            if (substitutedChains.containsKey(i) && routes[substitutedChains.get(i)] == null) continue;
            try {
                // Reuse the complete primary route for aliases, or balance and expand marked main-line steps.
                RecipeData route;
                if (chain.inputMultiplier() > 0) {
                    route = Objects.requireNonNull(
                        routes[chain.tagIndex()].withAlternativeInput(
                            chain.substitutedRoot(),
                            chain.balanceRoot(),
                            chain.inputMultiplier()),
                        "unrepresentable input alternative");
                } else {
                    route = composeChainSteps(chain);
                    route = expandInputsAndOutputs(route, chain.protectedOutputs(), false, i);
                    // Attach fixed sources before canceling the net materials.
                    if (chain.substitutedRoot() != null)
                        route = route.appendBalancedRecipe(routes[substitutedChains.get(i)], chain.substitutedRoot());
                    // Deferred reagents may still hide the final balance root; validate it after their expansion below.
                    route = route.netInputsAndOutputs();
                }
                // Check the terminal products of both marked routes and derived input variants.
                for (Object terminal : chain.protectedOutputs()) {
                    if (!route.outputs.containsKey(terminal)) throw new IllegalStateException(
                        "incomplete prepared route " + i
                            + " (tag="
                            + chain.tag()
                            + ", missing output="
                            + (terminal instanceof ItemId item ? item.getItemStack()
                                .getDisplayName()
                                : ((FluidId) terminal).getFluidStack()
                                    .getFluid()
                                    .getName())
                            + ")");
                }
                routes[i] = route;
            } catch (RuntimeException ex) {
                GTNeverReset.LOG.warn("invalid orbital material balance for {}", routeName(i), ex);
            }
        }

        List<Route> result = new ArrayList<>();
        for (int i = 0; i < routes.length; i++) {
            var chain = chains.get(i);
            if (routes[i] == null) continue;
            try {
                var net = expandInputsAndOutputs(routes[i], chain.protectedOutputs(), true, i)
                    .netInputsAndOutputs(chain.balanceRoot());
                var selector = selectorCircuits.get(i);
                validateRouteConnections(i, net);
                routes[i] = net.reduced();
                Set<Object> targets = new LinkedHashSet<>(
                    Arrays.asList(planningTargets.getOrDefault(i, displayOutputs.getOrDefault(i, keyOutputs(i)))));
                targets.retainAll(net.outputs.keySet());
                if (targets.isEmpty()) Collections.addAll(targets, chain.protectedOutputs());
                result.add(
                    new Route(
                        chain.tag(),
                        chain.balanceRoot(),
                        routes[i],
                        targets,
                        selector,
                        availableInputChains.contains(i)));
            } catch (RuntimeException ex) {
                GTNeverReset.LOG.warn("invalid orbital products for {}", routeName(i), ex);
            }
        }
        return result;
    }

    record Route(String tag, Object root, RecipeData data, Set<Object> targets, ItemId selector, boolean recovery) {}

    // Chain each marked main line through its declared internal intermediates.
    private RecipeData composeChainSteps(RecipeChain chain) {
        return composeMarkedSteps(chainSteps, chain.start(), chain.end(), chain.protectedOutputs());
    }

    private RecipeData composeMarkedSteps(List<StepRef> steps, int start, int end, Object[] protectedOutputs) {
        Set<Object> connections = collectMarkedResources(steps, start, end);
        StepRef first = steps.get(start);
        var result = Objects.requireNonNull(resolved.get(first), first::toString);
        for (int index = start + 1; index < end; index++) {
            StepRef step = steps.get(index);
            var next = Objects.requireNonNull(resolved.get(step), step::toString);
            Object intermediate = null;
            for (Object key : next.inputs.keySet()) {
                // A fraction retained by another branch may still be this step's declared connection.
                if (!result.outputs.containsKey(key)
                    || !connections.contains(key) && !key.equals(resourceKey(step.input()))
                        && !Arrays.asList(protectedOutputs)
                            .contains(key))
                    continue;
                if (intermediate != null) throw new IllegalStateException("ambiguous internal connection for " + step);
                intermediate = key;
            }
            if (intermediate == null) throw new IllegalStateException("missing internal connection for " + step);
            result = result.appendBalancedRecipe(next, intermediate);
        }
        return result;
    }

    /** Keep main-line connections local; another route may use a common reagent as its entry marker. */
    private Set<Object> collectMarkedResources(List<StepRef> steps, int start, int end) {
        Set<Object> resources = new LinkedHashSet<>();
        for (int index = start; index < end; index++) {
            StepRef step = steps.get(index);
            for (Object marker : new Object[] { step.input(), step.output() }) {
                if (marker instanceof Object[]alternatives) {
                    for (Object resource : alternatives) resources.add(resourceKey(resource));
                } else if (marker != null) resources.add(resourceKey(marker));
            }
        }
        return resources;
    }

    // Prepend input syntheses and append output decompositions until the route is complete.
    private RecipeData expandInputsAndOutputs(RecipeData route, Object[] protectedOutputs, boolean finalReagents,
        int entry) {
        var finalOutputs = Arrays.asList(protectedOutputs);
        Set<Object> overridden = new LinkedHashSet<>();
        for (Expansion expansion : expansions) if (expansion.entry() == entry) overridden.add(expansion.key());
        for (int pass = 0; pass < MAX_GRAPH_PASSES; pass++) {
            boolean changed = false;
            for (var expansion : expansions) {
                Object key = expansion.key();
                if (expansion.entry() >= 0 && expansion.entry() != entry
                    || expansion.entry() < 0 && expansion.synthesis() && overridden.contains(key)) continue;
                if (!finalReagents && deferredReagents.contains(key)) continue;
                route = route.cancelReturnedResource(key);
                if (!expansion.synthesis() && finalOutputs.contains(key)) continue;
                var side = expansion.synthesis() ? route.inputs : route.outputs;
                if (!side.containsKey(key)) continue;
                var process = resolved.get(expansion.recipe());
                if (process == null) continue;
                route = expansion.synthesis() ? process.appendBalancedRecipe(route, key)
                    : route.appendBalancedRecipe(process, key);
                changed = true;
            }
            if (!changed) {
                // First close coproduct conversions; only their remaining net resources use direct recipes.
                for (var recycling : reagentRecycling) {
                    RecipeData conversion = resolved.get(recycling.recipe());
                    if (conversion != null)
                        route = route.recycleReagent(conversion, recycling.returned(), recycling.needed());
                }
                return route;
            }
        }
        throw new IllegalStateException("cyclic reagent synthesis/decomposition in recipe composition");
    }

    private Set<Object> collectIntermediateResources(List<StepRef> steps, int start, int end) {
        Set<Object> connections = collectMarkedResources(steps, start, end);
        Set<Object> inputs = new LinkedHashSet<>();
        Set<Object> outputs = new LinkedHashSet<>();
        for (int step = start; step < end; step++) {
            RecipeData source = resolved.get(steps.get(step));
            inputs.addAll(source.inputs.keySet());
            inputs.addAll(source.catalysts.keySet());
            outputs.addAll(source.outputs.keySet());
        }
        connections.retainAll(inputs);
        connections.retainAll(outputs);
        return connections;
    }

    // Local connections and declared branches must close without borrowing another route's boundaries.
    private void validateRouteConnections(int i, RecipeData route) {
        RecipeChain chain = chains.get(i);
        RecipeChain markedChain = chain.inputMultiplier() > 0 ? chains.get(chain.tagIndex()) : chain;
        Set<Object> markers = collectMarkedResources(chainSteps, markedChain.start(), markedChain.end());
        Set<Object> connections = collectIntermediateResources(chainSteps, markedChain.start(), markedChain.end());
        for (Expansion expansion : expansions) {
            if ((expansion.entry() < 0 || expansion.entry() == i
                || chain.inputMultiplier() > 0 && expansion.entry() == chain.tagIndex())
                && resolved.containsKey(expansion.recipe())
                && markers.contains(expansion.key())) connections.add(expansion.key());
        }
        Set<Object> boundaries = new LinkedHashSet<>();
        boundaries.add(chain.balanceRoot());
        Collections.addAll(boundaries, chain.protectedOutputs());
        Collections.addAll(boundaries, keyOutputs(i));
        if (chain.boundaryMaterials() != null) Collections.addAll(boundaries, chain.boundaryMaterials());
        validateConnections(route, connections, boundaries, routeName(i));
    }

    private void validateConnections(RecipeData route, Set<Object> connections, Set<Object> boundaries, String owner) {
        connections.removeAll(boundaries);
        connections.removeAll(externalReagents);
        for (Object key : connections) {
            if (route.inputs.containsKey(key) || route.catalysts.containsKey(key)) throw new IllegalStateException(
                "unresolved intermediate input in " + owner
                    + ": "
                    + (key instanceof ItemId id ? id.getItemStack() : key));
            if (route.outputs.containsKey(key))
                throw new IllegalStateException("unfinished or backward output in " + owner + ": " + key);
        }
    }

    private static Object resourceKey(Object resource) {
        return resource instanceof Fluid fluid ? FluidId.create(fluid) : resource;
    }

    private record RecipeChain(String tag, Object balanceRoot, Object[] protectedOutputs, int start, int end,
        int tagIndex, Object substitutedRoot, Object[] boundaryMaterials, int inputMultiplier) {}

    /** A single declared step. Identity never merges transformation or prepared-data variants. */
    public static final class StepRef {

        private final RecipeMap<?> map;
        private final Object input;
        private final Object output;
        private final NativeSelector selector;
        private final boolean optional;

        private StepRef(RecipeMap<?> map, Object input, Object output) {
            this(map, input, output, null, false);
        }

        private StepRef(RecipeMap<?> map, Object input, Object output, NativeSelector selector, boolean optional) {
            this.map = map;
            this.input = input;
            this.output = output;
            this.selector = selector;
            this.optional = optional;
        }

        Object input() {
            return input;
        }

        Object output() {
            return output;
        }

        @Override
        public String toString() {
            return selector == null ? map.unlocalizedName + " [prepared step]" : selector.toString();
        }
    }

    private record InputSubstitution(ItemId item, int multiplier) {}

    /** A startup-only contiguous source range, folded into one reusable cached processing step. */

    private record RecipeSequence(StepRef mark, Object input, Object output, int start, int end) {}

    /** Startup reagent instruction: apply the marked recipe to synthesize an input or decompose an output resource. */

    private record Expansion(StepRef recipe, Object key, boolean synthesis, int entry) {

        Expansion(StepRef recipe, Object key, boolean synthesis) {
            this(recipe, key, synthesis, -1);
        }
    }

    /** Startup-only coproduct conversion, with direct handling deferred for both reagent identities. */

    private record ReagentRecycling(StepRef recipe, Object returned, Object needed) {}

}
