package com.xyp.gtneverreset.common.me.routing;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.api.packaged.PackagedCoreRegistry;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityPackagedProvider;
import com.xyp.gtneverreset.common.machine.hatch.CircuitMEPatternBuffer;
import com.xyp.gtneverreset.common.machine.hatch.CrossRecipeMEPatternBuffer;
import com.xyp.gtneverreset.common.machine.multiblock.IntegratedAssembler;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.me.routing.ae2.Patterns;
import com.xyp.gtneverreset.common.me.routing.ae2.ProviderCompat;
import com.xyp.gtneverreset.common.me.routing.machine.AssemblyLineData;
import com.xyp.gtneverreset.common.me.routing.machine.MachineDiagnostics;
import com.xyp.gtneverreset.common.me.routing.machine.MachineInventory;
import com.xyp.gtneverreset.common.me.routing.machine.MachineLimits;
import com.xyp.gtneverreset.common.me.routing.machine.MachineLocator;
import com.xyp.gtneverreset.common.me.routing.machine.MachineModes;
import com.xyp.gtneverreset.common.me.routing.recipe.PatternContents;
import com.xyp.gtneverreset.common.me.routing.recipe.RecipeFit;
import com.xyp.gtneverreset.common.me.routing.recipe.RecipeMaps;

import appeng.api.util.IInterfaceViewable;
import appeng.parts.p2p.PartP2PInterface;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.interfaces.tileentity.RecipeMapWorkable;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipe.RecipeAssemblyLine;
import gregtech.common.tileentities.machines.multi.MTEAssemblyLine;

/** Checks one provider against the pattern: free slots, same-output patterns, the machine and its setup. */
public final class ProviderScorer {

    private static final boolean LOG_MACHINES = Boolean.getBoolean("gtneverreset.debugPatternRouting");

    private ProviderScorer() {}

    /**
     * @param wanted         recipe map of the NEI category, or null: then the GT lookup alone decides
     * @param nonConsumables what NEI showed as not consumed (molds, circuits), the fallback when the lookup fails
     * @param output         the pattern's main output, for same-output patterns
     */
    public static ProviderScore score(IInterfaceViewable view, IInventory patterns, RecipeMap<?> wanted,
        List<ItemStack> nonConsumables, ItemStack pattern, ItemStack output, PatternContents contents) {
        return score(view, patterns, wanted, nonConsumables, pattern, output, contents, true);
    }

    static ProviderScore score(IInterfaceViewable view, IInventory patterns, RecipeMap<?> wanted,
        List<ItemStack> nonConsumables, ItemStack pattern, ItemStack output, PatternContents contents,
        boolean collectConflicts) {
        if (contents.explicitMap() != null) wanted = contents.explicitMap();
        ProviderScore s = new ProviderScore(view);
        readIdentity(s, view);
        countSlots(s, view, patterns, pattern, output, collectConflicts);
        if (view instanceof TileEntityPackagedProvider provider) {
            scorePackaged(s, provider, contents);
            return s;
        }
        if (contents.requiresPackagedProvider()) {
            s.machineSeen = true;
            s.requiresRecipeMatch = true;
            return s;
        }
        if (view instanceof CircuitMEPatternBuffer) contents = contents.withVirtualSetup();
        else if (nonConsumables.isEmpty()) nonConsumables = contents.virtualSetup();
        if (view instanceof PartP2PInterface && !contents.isCraftingPattern()) {
            scoreTunnel(s, wanted, nonConsumables, pattern, contents);
        } else {
            scoreMachine(s, wanted, nonConsumables, pattern, contents);
        }
        return s;
    }

    private static void scorePackaged(ProviderScore score, TileEntityPackagedProvider provider,
        PatternContents contents) {
        var type = contents.packagedRecipe();
        var core = provider.getStackInSlot(TileEntityPackagedProvider.CORE);
        if (type != null) {
            score.requiresRecipeMatch = true;
            score.machineSeen = true;
            if (!contents.isValidPackagedPattern()) return;
            if (PackagedCoreRegistry.get(core) == null) {
                score.flags |= ProviderScore.RECIPE_MATCH;
            } else if (type.accepts(core)) {
                // A GT pool match alone does not verify the bound line's setup or research.
                score.flags |= ProviderScore.RECIPE_MATCH;
                if (contents.requiresPackagedProvider()) score.flags |= ProviderScore.SETUP_FITS;
                score.setupItems.add(core.copy());
                return;
            } else {
                // A named line provider can explain a conflict, but a name never overrides its core.
                if (contents.requiresPackagedProvider()) return;
                score.machineSeen = false;
            }
        } else if (contents.explicitMap() != null && PackagedCoreRegistry.get(core) != null) {
            score.machineSeen = true;
            score.requiresRecipeMatch = true;
            return;
        }
        var problem = ProviderCompat.packagedCoreProblem(core, type);
        if (problem != null) {
            score.flags |= ProviderScore.SETUP_CONFLICTS;
            score.reason = MachineLimits.Reason.ours(problem).wire;
        }
    }

    private static void scoreTunnel(ProviderScore score, RecipeMap<?> wanted, List<ItemStack> nonConsumables,
        ItemStack pattern, PatternContents contents) {
        List<IInterfaceViewable> endpoints = new ArrayList<>();
        endpoints.add(score.view);
        for (IInterfaceViewable output : ProviderCompat.p2pOutputsOf(score.view)) {
            var node = ProviderCompat.node(output);
            if (node != null && node.isActive()) endpoints.add(output);
        }
        boolean allFit = true;
        for (IInterfaceViewable endpoint : endpoints) {
            if (MachineLocator.deliveryTargets(endpoint)
                .isEmpty()) continue;
            ProviderScore member = new ProviderScore(endpoint);
            member.name = score.name;
            member.suffix = score.suffix;
            scoreMachine(member, wanted, nonConsumables, pattern, contents);
            allFit &= member.has(ProviderScore.SETUP_FITS);
            score.machineSeen |= member.machineSeen;
            score.feedsUnformedMultiblock |= member.feedsUnformedMultiblock;
            score.hasSpareSetup |= member.hasSpareSetup;
            if (member.has(ProviderScore.RECIPE_MATCH) && !score.has(ProviderScore.RECIPE_MATCH)) {
                score.primaryMachine = member.primaryMachine;
                score.matchedMap = member.matchedMap;
                score.setupItems.addAll(member.setupItems);
            }
            score.flags |= member.flags & (ProviderScore.RECIPE_MATCH | ProviderScore.OTHER_MODE);
            if (member.has(ProviderScore.SETUP_CONFLICTS)
                || !member.has(ProviderScore.RECIPE_MATCH) && (member.machineSeen || member.feedsUnformedMultiblock)) {
                score.flags |= ProviderScore.SETUP_CONFLICTS;
                if (score.reason.isEmpty())
                    score.reason = member.reason.isEmpty() ? incompatibleTunnel() : member.reason;
            }
        }
        if (allFit && score.has(ProviderScore.RECIPE_MATCH)) score.flags |= ProviderScore.SETUP_FITS;
    }

    private static String incompatibleTunnel() {
        // #tr gtnr.terminal.routing.p2p.incompatible
        // # A connected interface P2P endpoint cannot run this pattern.
        // # zh_CN 接口 P2P 隧道中有端点无法运行此样板。
        return MachineLimits.Reason.ours(new ChatComponentTranslation("gtnr.terminal.routing.p2p.incompatible")).wire;
    }

    private static void scoreMachine(ProviderScore s, RecipeMap<?> wanted, List<ItemStack> nonConsumables,
        ItemStack pattern, PatternContents contents) {
        IInterfaceViewable view = s.view;
        if (contents.isCraftingPattern()) {
            // Crafting pattern: AE2 itself knows which providers craft (interface next to a molecular assembler,
            // GT Large Molecular Assembler).
            if (ProviderCompat.isCraftingProvider(view)) {
                s.flags |= ProviderScore.RECIPE_MATCH | ProviderScore.SETUP_FITS;
                if (view.getTileEntity() instanceof IGregTechTileEntity machine) s.primaryMachine = machine;
                else for (TileEntity target : MachineLocator.deliveryTargets(view)) {
                    if (target instanceof IGregTechTileEntity machine) {
                        s.primaryMachine = machine;
                        break;
                    }
                }
            }
            return;
        }
        var furnaceMap = gregtech.api.recipe.RecipeMaps.furnaceRecipes;
        if ((wanted == null || wanted == furnaceMap) && MachineLocator.feedsVanillaFurnace(view)) {
            s.machineSeen = true;
            if (contents.matchesVanillaSmelting()) {
                s.flags |= ProviderScore.RECIPE_MATCH | ProviderScore.SETUP_FITS;
                s.matchedMap = furnaceMap;
            } else {
                s.flags |= ProviderScore.SETUP_CONFLICTS;
            }
            return;
        }
        // A malformed explicit request cannot run as an untyped pattern. The cooling shortcut also drops
        // the map for its lookup, but a cross-recipe chamber would still receive the original tagged pattern.
        if (view instanceof CrossRecipeMEPatternBuffer && contents.explicitMap() == null
            && PatternRecipeMap.name(pattern) != null) {
            s.requiresRecipeMatch = true;
            s.machineSeen = true;
            return;
        }
        MachineModes modes = MachineLocator.recipeMapsFed(view, contents);
        RecipeMap<?> chamberMap = assignedChamberPool(view, modes);
        s.requiresRecipeMatch = chamberMap != null;
        if (modes.isEmpty()) {
            s.feedsUnformedMultiblock = MachineLocator.feedsUnformedMultiblock(view);
            s.machineSeen = s.requiresRecipeMatch;
            return;
        }
        s.machineSeen = true;
        if (chamberMap != null) {
            // The cooling shortcut looks up a different output but still routes the original pattern.
            RecipeMap<?> patternMap = wanted != null ? wanted
                : PatternRecipeMap.resolve(PatternRecipeMap.name(pattern));
            if (patternMap != null && patternMap != chamberMap) return;
            Set<RecipeMap<?>> selected = Set.of(chamberMap);
            modes.current.retainAll(selected);
            modes.otherModes.retainAll(selected);
        }
        Collection<RecipeMap<?>> maps = modes.current;
        if (LOG_MACHINES && wanted != null && !maps.contains(wanted) && GTNeverReset.LOG.isDebugEnabled()) {
            GTNeverReset.LOG.debug(
                "  {} ({}): machine {}, maps {}, wanted {}",
                s.name,
                view.getClass()
                    .getSimpleName(),
                MachineDiagnostics.describe(view),
                MachineDiagnostics.names(maps),
                wanted.unlocalizedName);
        }
        MachineInventory machine = MachineInventory.of(view, modes.all());
        if (LOG_MACHINES && GTNeverReset.LOG.isDebugEnabled()) logMachine(s, view, maps, machine);
        // AE2 captions only CRIBs; for other providers show what the machine is set up with ([5], mold, lens).
        if (s.suffix.isEmpty() && !machine.setupItems.isEmpty()) s.setupItems.addAll(oneOfEach(machine.setupItems));
        if (wanted != null) scoreForCategory(s, maps, wanted, contents, machine, nonConsumables);
        else if (!contents.isEmpty()) scoreByLookup(s, maps, contents, machine);
        if (!s.has(ProviderScore.RECIPE_MATCH)) {
            RecipeMap<?> mode = otherModeFor(modes.otherModes, wanted, contents, machine);
            if (mode != null) {
                s.flags |= ProviderScore.RECIPE_MATCH | ProviderScore.SETUP_CONFLICTS | ProviderScore.OTHER_MODE;
                s.matchedMap = mode;
                s.reason = MachineLimits.Reason.ours(
                    new ChatComponentTranslation(
                        // #tr gtnr.terminal.routing.othermode
                        // # The machine is in another mode. Switch it to %s.
                        // # zh_CN 机器处于其他模式，请切换到 %s。
                        "gtnr.terminal.routing.othermode",
                        new ChatComponentTranslation(mode.unlocalizedName))).wire;
            }
        }
        scoreAssemblyLineResearch(s, modes, wanted, contents);
        scoreLimits(s, modes, contents, machine);
        s.primaryMachine = primaryMachine(modes.machines, s.matchedMap);
    }

    private static RecipeMap<?> assignedChamberPool(IInterfaceViewable view, MachineModes modes) {
        if (!(view instanceof CrossRecipeMEPatternBuffer chamber)) return null;
        RecipeMap<?> assigned = PatternRecipeMap.resolve(chamber.getAssignedTerminalRecipeMap());
        if (assigned == null) return null;
        for (IMetaTileEntity machine : modes.machines) {
            if (machine instanceof MTEMultiBlockBase controller && controller.getAvailableRecipeMaps()
                .contains(assigned)) return assigned;
        }
        // A controller can remain attached while its structure is being rechecked.
        return chamber.getControllerRecipeMaps()
            .contains(assigned.unlocalizedName) ? assigned : null;
    }

    private static IGregTechTileEntity primaryMachine(List<IMetaTileEntity> machines, RecipeMap<?> map) {
        IGregTechTileEntity fallback = null;
        for (IMetaTileEntity machine : machines) {
            IGregTechTileEntity base = machine.getBaseMetaTileEntity();
            if (base == null || base.getMetaTileEntity() != machine) continue;
            if (map == null) return base;
            if (machine instanceof MTEMultiBlockBase controller && controller.getRecipeMap() == map
                || machine instanceof RecipeMapWorkable workable && workable.getRecipeMap() == map) return base;
            if (fallback == null) fallback = base;
        }
        return fallback;
    }

    /**
     * The machine would take the recipe but can't run it: not enough power for its EU/t (lasers, amps and the
     * machine's discount counted), too little coil heat, too low a glass or casing tier, ... as the machine itself
     * checks before starting a recipe.
     */
    private static void scoreLimits(ProviderScore s, MachineModes modes, PatternContents contents,
        MachineInventory machine) {
        if (!s.has(ProviderScore.RECIPE_MATCH) || s.has(ProviderScore.SETUP_CONFLICTS) || contents.isEmpty()) return;
        // The map the pattern was matched in: the NEI tab, or the one GT's lookup fitted. Never just the first map
        // with some recipe from these inputs, that may be another recipe of a multi-mode machine.
        RecipeMap<?> map = s.matchedMap;
        if (map == null) return;
        MachineLimits.Reason why;
        if (map == gregtech.api.recipe.RecipeMaps.assemblylineVisualRecipes) {
            RecipeAssemblyLine r = AssemblyLineData.recipeFor(modes.machines, contents.outputItem());
            if (r == null) return;
            why = MachineLimits.whyNotPower(modes.machines, MTEAssemblyLine.class, r.mEUt);
            if (why == null) why = MachineLimits.whyNotPower(modes.machines, IntegratedAssembler.class, r.mEUt);
        } else {
            GTRecipe recipe = contents.recipeIn(map, machine.items);
            if (recipe == null) return;
            why = MachineLimits.whyNot(modes.machines, map, recipe);
        }
        if (why == null) return;
        s.flags = (s.flags & ~ProviderScore.SETUP_FITS) | ProviderScore.RECIPE_MATCH | ProviderScore.SETUP_CONFLICTS;
        s.reason = why.wire;
    }

    /**
     * GT can't look assembly line recipes up; the data sticks the line reads (data access hatches, optical data
     * input) tell whether it can run this one. Without an NEI tab only a researched line counts as a match.
     */
    private static void scoreAssemblyLineResearch(ProviderScore s, MachineModes modes, RecipeMap<?> wanted,
        PatternContents contents) {
        RecipeMap<?> assemblyLine = gregtech.api.recipe.RecipeMaps.assemblylineVisualRecipes;
        if (!modes.current.contains(assemblyLine) || (wanted != null && wanted != assemblyLine)) return;
        // Another mode decided already (its reason says which); a recipe matched for another machine behind the
        // same provider is not the assembly line's business.
        if (s.has(ProviderScore.OTHER_MODE)) return;
        // Only a machine that actually fits it in another map wins over the line; a mere conflict elsewhere doesn't.
        if (s.matchedMap != null && s.matchedMap != assemblyLine && s.has(ProviderScore.SETUP_FITS)) return;
        Boolean researched = AssemblyLineData.researched(modes.machines, contents.outputItem());
        if (researched == null) {
            // Sticks unreadable: GT's lookup "conflict" says nothing about an assembly line (lines share
            // components), so don't claim a wrong circuit; the recipe kind matches.
            s.flags &= ~ProviderScore.SETUP_CONFLICTS;
            return;
        }
        // No NEI tab: an unresearched line still counts when GT's lookup found the pattern among assembly line
        // recipes. That lookup's "conflict" means nothing here: many lines share components (hatches of each tier),
        // the line runs only what its sticks hold.
        if (wanted == null && !researched && !s.has(ProviderScore.RECIPE_MATCH)) return;
        s.flags &= ~(ProviderScore.SETUP_FITS | ProviderScore.SETUP_CONFLICTS);
        s.flags |= ProviderScore.RECIPE_MATCH | (researched ? ProviderScore.SETUP_FITS : ProviderScore.SETUP_CONFLICTS);
        s.matchedMap = assemblyLine;
        s.reason = researched ? ""
            // #tr gtnr.terminal.routing.research
            // # The assembly line has no data stick with this recipe.
            // # zh_CN 装配线没有记录此配方的数据闪存。
            : MachineLimits.Reason.ours(new ChatComponentTranslation("gtnr.terminal.routing.research")).wire;
    }

    /**
     * The mode (recipe map) the machine would need for the pattern when it is set to another one (Precise Assembler
     * set to plain assembling); null if none.
     */
    private static RecipeMap<?> otherModeFor(Collection<RecipeMap<?>> otherModes, RecipeMap<?> wanted,
        PatternContents contents, MachineInventory machine) {
        if (wanted != null) return otherModes.contains(wanted) ? wanted : null;
        if (contents.isEmpty()) return null;
        for (RecipeMap<?> map : otherModes) {
            if (contents.canMake(map) && RecipeFit.best(map, contents, machine) != RecipeFit.NONE) {
                return map;
            }
        }
        return null;
    }

    private static void readIdentity(ProviderScore s, IInterfaceViewable view) {
        int[] position = ProviderCompat.position(view);
        if (position != null) {
            s.dim = position[0];
            s.x = position[1];
            s.y = position[2];
            s.z = position[3];
        }
        s.icon = ProviderCompat.icon(view);
        s.name = ProviderCompat.rawName(view);
        IChatComponent suffix = ProviderCompat.nameSuffix(view);
        // Sent as JSON so the client translates it in the player's language.
        // AE2 returns an empty component (not null) for plain interfaces: treat it as "no caption".
        s.suffix = suffix == null || suffix.getUnformattedText()
            .trim()
            .isEmpty() ? "" : IChatComponent.Serializer.func_150696_a(suffix);
    }

    private static void countSlots(ProviderScore s, IInterfaceViewable view, IInventory patterns, ItemStack pattern,
        ItemStack output, boolean collectConflicts) {
        TileEntity te = view.getTileEntity();
        int size = patterns.getSizeInventory();
        int slots = Math.min(size, ProviderCompat.numSlots(view));
        for (int i = 0; i < size; i++) {
            ItemStack in = patterns.getStackInSlot(i);
            if (!s.duplicatePattern && Patterns.sameEncodedPattern(pattern, in)) s.duplicatePattern = true;
            if (i >= slots) continue;
            if (in == null) {
                if (patterns.isItemValidForSlot(i, pattern)) s.freeSlots++;
            } else if (output != null && (collectConflicts || !s.has(ProviderScore.HAS_SAME_OUTPUT))
                && RoutingItems.sameItem(Patterns.storedOutput(in, te != null ? te.getWorldObj() : null), output)) {
                    s.flags |= ProviderScore.HAS_SAME_OUTPUT;
                    if (collectConflicts) {
                        if (s.sameOutputSlots.isEmpty()) s.sameOutputSlots = new ArrayList<>();
                        s.sameOutputSlots.add(i);
                    }
                }
        }
        // A click on a full AE2 interface adds a capacity card first: it is full only with all cards in.
        if (s.freeSlots == 0 && !s.duplicatePattern) s.takesCard = CapacityCards.canInstall(view);
    }

    private static void scoreForCategory(ProviderScore s, Collection<RecipeMap<?>> maps, RecipeMap<?> wanted,
        PatternContents contents, MachineInventory machine, List<ItemStack> nonConsumables) {
        if (!maps.contains(wanted)) return;
        s.flags |= ProviderScore.RECIPE_MATCH;
        s.matchedMap = wanted;
        RecipeFit fit = contents.isEmpty() ? RecipeFit.NONE : RecipeFit.best(wanted, contents, machine);
        if (fit.fits()) {
            s.flags |= ProviderScore.SETUP_FITS;
            s.hasSpareSetup = fit == RecipeFit.WITH_SPARE_SETUP;
        } else if (fit == RecipeFit.CONFLICTING) {
            s.flags |= ProviderScore.SETUP_CONFLICTS;
        } else {
            // GT lookup failed (odd pattern amounts, or the assembly line, whose recipe comes from a data stick):
            // fall back to the items NEI marked as not consumed that this machine keeps in its inputs.
            List<ItemStack> setup = inputSetup(nonConsumables, wanted);
            if (!setup.isEmpty()) {
                s.flags |= holdsAll(machine, setup) ? ProviderScore.SETUP_FITS : ProviderScore.SETUP_CONFLICTS;
            }
        }
    }

    /**
     * Circuits, molds and lenses among NEI's non-consumables: things recipes of the map take from the input buses.
     * The assembly line's data stick sits in a data hatch the provider never sees.
     */
    private static List<ItemStack> inputSetup(List<ItemStack> nonConsumables, RecipeMap<?> map) {
        List<ItemStack> setup = new ArrayList<>();
        for (ItemStack st : nonConsumables) {
            if (RecipeMaps.isNonConsumable(st, Collections.singletonList(map))) setup.add(st);
        }
        return setup;
    }

    private static boolean holdsAll(MachineInventory machine, List<ItemStack> needed) {
        boolean all = true;
        for (ItemStack need : needed) {
            boolean found = false;
            for (ItemStack h : machine.items) found |= RoutingItems.matches(need, h);
            all &= found;
        }
        return all;
    }

    /** No category: the GT lookup alone decides which machine fits. */
    private static void scoreByLookup(ProviderScore s, Collection<RecipeMap<?>> maps, PatternContents contents,
        MachineInventory machine) {
        for (RecipeMap<?> map : maps) {
            if (!contents.canMake(map)) continue;
            RecipeFit fit = RecipeFit.best(map, contents, machine);
            if (fit.fits()) {
                // The first fit, or an exact one after it: the map the machine will run the pattern in.
                if (!s.has(ProviderScore.SETUP_FITS) || fit == RecipeFit.EXACT) s.matchedMap = map;
                s.flags = (s.flags & ~ProviderScore.SETUP_CONFLICTS) | ProviderScore.RECIPE_MATCH
                    | ProviderScore.SETUP_FITS;
                s.hasSpareSetup = fit == RecipeFit.WITH_SPARE_SETUP;
                if (fit == RecipeFit.EXACT) break;
                continue;
            }
            if (s.has(ProviderScore.SETUP_FITS)) continue; // a loose fit in another map beats a mismatch
            if (fit == RecipeFit.CONFLICTING) {
                s.flags |= ProviderScore.RECIPE_MATCH | ProviderScore.SETUP_CONFLICTS;
                if (s.matchedMap == null) s.matchedMap = map;
            }
        }
    }

    private static void logMachine(ProviderScore s, IInterfaceViewable view, Collection<RecipeMap<?>> maps,
        MachineInventory machine) {
        List<String> setup = new ArrayList<>();
        for (ItemStack st : machine.setupItems) setup.add(st.getUnlocalizedName() + "@" + st.getItemDamage());
        GTNeverReset.LOG.debug(
            "  {}: machine {}, maps {}, held {} items, config {}",
            s.name,
            MachineDiagnostics.describe(view),
            MachineDiagnostics.names(maps),
            machine.items.size(),
            setup);
    }

    private static List<ItemStack> oneOfEach(List<ItemStack> stacks) {
        List<ItemStack> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ItemStack st : stacks) {
            if (st != null && st.getItem() != null && seen.add(RoutingItems.idAndDamage(st))) {
                ItemStack one = st.copy();
                one.stackSize = 1;
                out.add(one);
            }
        }
        return out;
    }
}
