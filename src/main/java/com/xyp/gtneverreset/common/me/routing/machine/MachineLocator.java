package com.xyp.gtneverreset.common.me.routing.machine;

import java.util.Collection;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.IFluidHandler;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityOverloadedProvider;
import com.xyp.gtneverreset.common.machine.hatch.CrossRecipeMEPatternBuffer;
import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputME;
import com.xyp.gtneverreset.common.machine.multiMachineBase.CrossRecipeMultiblockBase;
import com.xyp.gtneverreset.common.me.PatternRecipeRouting;
import com.xyp.gtneverreset.common.me.routing.ae2.GridAccess;
import com.xyp.gtneverreset.common.me.routing.ae2.ProviderCompat;
import com.xyp.gtneverreset.common.me.routing.recipe.PatternContents;
import com.xyp.gtneverreset.mixins.late.gregtech.MultiblockProcessingAccessor;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridHost;
import appeng.api.networking.IGridNode;
import appeng.api.util.IInterfaceViewable;
import appeng.helpers.IInterfaceHost;
import appeng.parts.AEBasePart;
import appeng.parts.automation.PartExportBus;
import appeng.parts.misc.PartStorageBus;
import appeng.util.InventoryAdaptor;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.interfaces.tileentity.RecipeMapWorkable;
import gregtech.api.metatileentity.implementations.MTEBasicMachine;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gregtech.api.metatileentity.implementations.MTEHatchInputBus;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.recipe.RecipeMap;
import gregtech.common.tileentities.machines.MTEHatchCraftingInputME;

/** Resolves the GT machines receiving inputs from a pattern provider. */
public final class MachineLocator {

    private static final int MAX_SUBNET_NODES = 4096;
    private static final ThreadLocal<Lookup> LOOKUP = new ThreadLocal<>();

    private MachineLocator() {}

    public static void beginLookup(List<IGrid> networks) {
        LOOKUP.set(new Lookup(networks));
        HatchOwners.beginLookup();
    }

    public static void endLookup() {
        LOOKUP.remove();
        HatchOwners.endLookup();
    }

    public static MachineModes recipeMapsFed(IInterfaceViewable view, PatternContents contents) {
        MachineModes modes = new MachineModes();
        TileEntity tile = view.getTileEntity();
        if (!Worlds.isLoaded(tile)) return modes;
        PatternContents crossRecipe = view instanceof CrossRecipeMEPatternBuffer ? contents : null;
        addMachine(modes, tile, crossRecipe);
        for (TileEntity destination : deliveryTargets(view)) addMachine(modes, destination, crossRecipe);
        return modes;
    }

    public static boolean feedsUnformedMultiblock(IInterfaceViewable view) {
        TileEntity self = view.getTileEntity();
        if (unformedInput(self)) return true;
        for (TileEntity destination : deliveryTargets(view)) if (unformedInput(destination)) return true;
        return false;
    }

    public static boolean feedsVanillaFurnace(IInterfaceViewable view) {
        if (!(view instanceof TileEntityOverloadedProvider provider) || !Worlds.isLoaded(provider)) return false;
        for (var lane : provider.connections()) {
            if (lane.target.resolve(provider.getWorldObj()) instanceof TileEntityFurnace furnace
                && !furnace.isInvalid()) return true;
        }
        return false;
    }

    private static boolean unformedInput(TileEntity tile) {
        if (!(tile instanceof IGregTechTileEntity gt)) return false;
        IMetaTileEntity machine = gt.getMetaTileEntity();
        if (machine instanceof MTEMultiBlockBase controller) return !controller.mMachine;
        return (machine instanceof MTEHatchInputBus || machine instanceof MTEHatchInput)
            && HatchOwners.controllers(machine, tile)
                .isEmpty();
    }

    private static void addMachine(MachineModes modes, TileEntity tile, PatternContents crossRecipe) {
        if (!(tile instanceof IGregTechTileEntity gt) || !Worlds.isLoaded(tile)) return;
        IMetaTileEntity machine = gt.getMetaTileEntity();
        if (machine instanceof MTEHatch hatch) {
            for (var controller : HatchOwners.controllers(hatch, tile)) addRecipeMaps(modes, controller, crossRecipe);
            return;
        }
        if (machine != null && machine.getBaseMetaTileEntity() == gt) addRecipeMaps(modes, machine, crossRecipe);
    }

    private static void addRecipeMaps(MachineModes modes, IMetaTileEntity machine, PatternContents crossRecipe) {
        RecipeMap<?> current = currentRecipeMap(machine);
        Collection<RecipeMap<?>> available;
        if (machine instanceof MTEMultiBlockBase controller && !controller.mMachine) return;
        if (machine instanceof RecipeMapWorkable workable) {
            available = workable.getAvailableRecipeMaps();
        } else {
            available = current == null ? List.of() : List.of(current);
        }
        if (available.isEmpty() && current != null) available = List.of(current);
        if (crossRecipe != null && crossRecipe.explicitMap() == null
            && machine instanceof CrossRecipeMultiblockBase<?>threaded
            && threaded.searchesAllRecipeMaps()) {
            var lock = threaded.isRecipeLockingEnabled() ? threaded.getSingleRecipeCheck() : null;
            if (lock == null) modes.add(available, null);
            else modes.addPattern(available, crossRecipe.producedBy(lock.getRecipe()) ? lock.getRecipeMap() : null);
        } else if (crossRecipe != null && machine instanceof MTEMultiBlockBase controller) {
            modes.addPattern(available, patternMap(controller, current, crossRecipe));
        } else {
            if (available.isEmpty()) return;
            modes.add(available, current);
        }
        if (!modes.machines.contains(machine)) modes.machines.add(machine);
    }

    private static RecipeMap<?> patternMap(MTEMultiBlockBase controller, RecipeMap<?> current,
        PatternContents pattern) {
        RecipeMap<?> requested = pattern.explicitMap();
        RecipeMap<?> target = requested == null ? current : requested;
        if (target == null) return null;
        var lock = controller.isRecipeLockingEnabled() ? controller.getSingleRecipeCheck() : null;
        if (lock != null && (lock.getRecipeMap() != target || !pattern.producedBy(lock.getRecipe()))) return null;
        if (target == current) return current;
        if (controller instanceof CrossRecipeMultiblockBase<?>threaded) {
            return threaded.getAvailableRecipeMaps()
                .contains(target) ? target : null;
        }
        if (!(controller instanceof MultiblockProcessingAccessor access) || access.gtnr$getProcessingLogic() == null
            || controller.isRecipeLockingEnabled()
            || !controller.supportsMachineModeSwitch()) return null;
        // Mirrors and several chambers can point at the same machine. Probe its native mode API once per lookup
        // slice, without running setup or a recipe preflight on the live processing logic.
        Lookup lookup = LOOKUP.get();
        boolean supported = lookup == null ? canSelect(controller, target)
            : lookup.patternModes.computeIfAbsent(controller, ignored -> new IdentityHashMap<>())
                .computeIfAbsent(target, map -> canSelect(controller, map));
        return supported ? target : null;
    }

    private static boolean canSelect(MTEMultiBlockBase controller, RecipeMap<?> requested) {
        try (var selection = PatternRecipeRouting.select(controller, requested)) {
            return selection != null;
        } catch (RuntimeException | LinkageError failure) {
            GTNeverReset.LOG.debug("Cannot probe a pattern recipe mode on {}", controller.getClass(), failure);
            return false;
        }
    }

    private static RecipeMap<?> currentRecipeMap(IMetaTileEntity machine) {
        try {
            if (machine instanceof MTEMultiBlockBase controller) return controller.getRecipeMap();
            if (machine instanceof RecipeMapWorkable workable) return workable.getRecipeMap();
        } catch (RuntimeException | LinkageError ignored) {}
        return null;
    }

    /** Real inputs reached from this provider's own faces, including redirect blocks and subnet inputs. */
    public static List<TileEntity> deliveryTargets(IInterfaceViewable view) {
        Lookup lookup = LOOKUP.get();
        if (lookup == null) return deliveryTargets(view, new Lookup(List.of()));
        return lookup.targets.computeIfAbsent(view, provider -> deliveryTargets(provider, lookup));
    }

    private static List<TileEntity> deliveryTargets(IInterfaceViewable view, Lookup lookup) {
        Set<TileEntity> destinations = new LinkedHashSet<>();
        if (view instanceof MTEHatchCraftingInputME hatch) {
            for (var mirror : hatch.getProxyHatches()) {
                if (mirror != null && mirror.getMaster() == hatch
                    && mirror.getBaseMetaTileEntity() instanceof TileEntity tile
                    && Worlds.isLoaded(tile)) destinations.add(tile);
            }
        } else if (view instanceof SuperMTEHatchCraftingInputME hatch) {
            for (var mirror : hatch.getProxyHatches()) {
                if (mirror != null && mirror.getMaster() == hatch
                    && mirror.getBaseMetaTileEntity() instanceof TileEntity tile
                    && Worlds.isLoaded(tile)) destinations.add(tile);
            }
        }
        addTargetsAround(view, lookup, destinations);
        return List.copyOf(destinations);
    }

    private static void addTargetsAround(IInterfaceViewable view, Lookup lookup, Set<TileEntity> destinations) {
        TileEntity tile = view.getTileEntity();
        if (!(view instanceof IInterfaceHost host) || !Worlds.isLoaded(tile)) return;
        EnumSet<ForgeDirection> sides = host.getTargets();
        if (sides == null) return;
        IGridNode ownNode = ProviderCompat.node(view);
        IGrid own = ownNode == null ? null : ownNode.getGrid();
        for (ForgeDirection side : sides) {
            TileEntity adjacent = Worlds.neighbour(tile, side);
            TileEntity destination = Redirects.follow(adjacent);
            if (destination == null) continue;
            destinations.add(destination);
            if (own == null || !(destination instanceof IGridHost gridHost)
                || destination instanceof IGregTechTileEntity) continue;
            IGridNode node = gridHost.getGridNode(side.getOpposite());
            IGrid subnet = node == null ? null : node.getGrid();
            if (subnet != null && subnet != own
                && !GridAccess.containsSame(lookup.terminalGrids, subnet)
                && acceptsPushFrom(adjacent, side.getOpposite()))
                destinations.addAll(lookup.subnets.computeIfAbsent(subnet, MachineLocator::subnetInputs));
        }
    }

    private static boolean acceptsPushFrom(TileEntity destination, ForgeDirection side) {
        if (destination instanceof IInterfaceHost || destination instanceof IFluidHandler) return true;
        try {
            return InventoryAdaptor.getAdaptor(destination, side) != null;
        } catch (RuntimeException | LinkageError ignored) {
            return false;
        }
    }

    private static List<TileEntity> subnetInputs(IGrid subnet) {
        Set<TileEntity> inputs = new LinkedHashSet<>();
        try {
            var nodes = subnet.getNodes();
            if (nodes.size() > MAX_SUBNET_NODES) return List.of();
            for (IGridNode node : nodes) {
                if (!node.isActive()) continue;
                IGridHost host = node.getMachine();
                if (host instanceof IGregTechTileEntity && host instanceof TileEntity tile) {
                    addMachineInput(inputs, tile);
                } else if (host instanceof IMetaTileEntity machine
                    && machine.getBaseMetaTileEntity() instanceof TileEntity tile) {
                        addMachineInput(inputs, tile);
                    } else if (host instanceof IInterfaceHost provider) {
                        TileEntity tile = provider.getTileEntity();
                        if (provider.getTargets() == null) continue;
                        for (ForgeDirection side : provider.getTargets())
                            addMachineInput(inputs, Redirects.follow(Worlds.neighbour(tile, side)));
                    } else if (host instanceof AEBasePart part && isSubnetOutput(part)) {
                        addMachineInput(inputs, Redirects.follow(Worlds.neighbour(part.getTile(), part.getSide())));
                    }
            }
        } catch (RuntimeException | LinkageError e) {
            GTNeverReset.LOG.debug("pattern routing subnet lookup failed", e);
        }
        return List.copyOf(inputs);
    }

    private static boolean isSubnetOutput(AEBasePart part) {
        if (part instanceof PartExportBus || part instanceof PartStorageBus) return true;
        return switch (part.getClass()
            .getName()) {
            case "com.glodblock.github.common.parts.PartFluidExportBus", "com.glodblock.github.common.parts.PartFluidStorageBus" -> true;
            default -> false;
        };
    }

    private static void addMachineInput(Set<TileEntity> inputs, TileEntity tile) {
        if (!(tile instanceof IGregTechTileEntity gt) || !Worlds.isLoaded(tile)) return;
        IMetaTileEntity machine = gt.getMetaTileEntity();
        if (machine instanceof MTEHatchInputBus || machine instanceof MTEHatchInput
            || machine instanceof MTEBasicMachine) inputs.add(tile);
    }

    private static final class Lookup {

        private final List<IGrid> terminalGrids;
        private final Map<IInterfaceViewable, List<TileEntity>> targets = new IdentityHashMap<>();
        private final Map<IGrid, List<TileEntity>> subnets = new IdentityHashMap<>();
        private final Map<MTEMultiBlockBase, Map<RecipeMap<?>, Boolean>> patternModes = new IdentityHashMap<>();

        private Lookup(List<IGrid> terminalGrids) {
            this.terminalGrids = terminalGrids;
        }
    }
}
