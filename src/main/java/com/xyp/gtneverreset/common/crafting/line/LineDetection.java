package com.xyp.gtneverreset.common.crafting.line;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import net.minecraft.init.Blocks;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.api.line.LineMachine;
import com.xyp.gtneverreset.common.machine.multiblock.UniversalJointFactory;

import appeng.container.ContainerNull;
import bartworks.API.enums.CircuitImprint;
import bartworks.API.recipe.BartWorksRecipeMaps;
import bartworks.common.tileentities.multis.MTECircuitAssemblyLine;
import goodgenerator.api.recipe.GoodGeneratorRecipeMaps;
import gregtech.api.enums.Element;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.MetaTileEntityIDs;
import gregtech.api.interfaces.tileentity.RecipeMapWorkable;
import gregtech.api.metatileentity.implementations.MTEHatchInputBus;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.AssemblyLineUtils;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeConstants;
import gregtech.api.util.GTUtility;
import gregtech.common.blocks.ItemMachines;
import gregtech.common.items.behaviors.BehaviourDataOrb;

/** Select a registered recipe using machine settings and input samples. No detection path consumes inventory. */
final class LineDetection {

    private static final List<RecipeMap<?>> INDUSTRIAL_MODES = List.of(
        RecipeMaps.compressorRecipes,
        RecipeMaps.latheRecipes,
        RecipeMaps.polarizerRecipes,
        RecipeMaps.fermentingRecipes,
        RecipeMaps.fluidExtractionRecipes,
        RecipeMaps.extractorRecipes,
        RecipeMaps.laserEngraverRecipes,
        RecipeMaps.autoclaveRecipes,
        RecipeMaps.fluidSolidifierRecipes);

    private LineDetection() {}

    static LineRecipe detect(List<ItemStack> displayed, List<FluidStack> fluids, int core, List<MTEHatchInputBus> buses,
        World world) {
        LineRecipe found = null;
        FluidStack[] liquid = fluids.stream()
            .filter(Objects::nonNull)
            .map(FluidStack::copy)
            .toArray(FluidStack[]::new);
        for (ItemStack machine : displayed) {
            if (machine == null || machine.getItem() == null) continue;
            boolean extreme = LineWorkshop.extremeTable(machine);
            boolean craft = table(machine);
            if (!extreme && !craft && !(machine.getItem() instanceof ItemMachines)) continue;
            ItemStack[] inputs = displayed.stream()
                .filter(s -> s != null && s != machine && s.getItem() != null)
                .map(ItemStack::copy)
                .toArray(ItemStack[]::new);
            LineRecipe next = null;
            if (extreme) {
                for (ItemStack sample : inputs) {
                    var match = LineWorkshop.craft(true, sample, null);
                    if (match == null) continue;
                    if (next != null) return null;
                    next = match;
                }
            } else if (craft) {
                next = craft(machine, inputs, buses, world);
            } else {
                for (RecipeMap<?> pool : modes(machine, inputs, false)) {
                    var match = detectMode(pool, machine, inputs, liquid, core);
                    if (match == null) continue;
                    if (next != null) return null;
                    next = match;
                }
            }
            if (next == null) continue;
            if (found != null) return null;
            found = next;
        }
        return found;
    }

    private static boolean table(ItemStack machine) {
        return machine.getItem() == Item.getItemFromBlock(Blocks.crafting_table)
            || machine.getItem() instanceof ItemMachines
                && machine.getItemDamage() == MetaTileEntityIDs.LargeMolecularAssembler.ID;
    }

    private static LineRecipe craft(ItemStack machine, ItemStack[] inputs, List<MTEHatchInputBus> buses, World world) {
        for (MTEHatchInputBus bus : buses) {
            if (bus == null) continue;
            var grid = new InventoryCrafting(new ContainerNull(), 3, 3);
            for (int slot = 0; slot < Math.min(9, bus.getSizeInventory()); slot++) {
                ItemStack part = bus.getStackInSlot(slot);
                if (part != null && !part.isItemEqual(machine))
                    grid.setInventorySlotContents(slot, GTUtility.copyAmount(1, part));
            }
            var result = CraftingManager.getInstance()
                .findMatchingRecipe(grid, world);
            if (result == null) continue;
            ItemStack[] parts = new ItemStack[9];
            for (int i = 0; i < 9; i++) parts[i] = grid.getStackInSlot(i);
            var step = LineWorkshop.craft(false, result, parts);
            if (step != null) return step;
        }
        return inputs.length == 1 ? LineWorkshop.craft(false, inputs[0], null) : null;
    }

    private static Set<RecipeMap<?>> modes(ItemStack machine, ItemStack[] inputs, boolean restoring) {
        Set<RecipeMap<?>> maps = new LinkedHashSet<>();
        var meta = ItemMachines.getMetaTileEntity(machine);
        if (meta == null) return maps;
        if (meta instanceof LineMachine custom) {
            var map = custom.lineRecipeMap();
            if (map != null && LineRecipe.moduleLevel(map) > 0) maps.add(map);
            return maps;
        }
        int id = machine.getItemDamage();
        if (industrial(machine)) {
            if (restoring) return new LinkedHashSet<>(INDUSTRIAL_MODES);
            int number = circuit(inputs);
            return number > 0 && number <= INDUSTRIAL_MODES.size() ? Set.of(INDUSTRIAL_MODES.get(number - 1))
                : Set.of();
        }
        if (id == MetaTileEntityIDs.ASSEMBLING_LINE_CONTROLLER.ID || id == MetaTileEntityIDs.AdvancedAssline.ID)
            return Set.of(RecipeMaps.assemblylineVisualRecipes);
        if (id == MetaTileEntityIDs.CircuitAssemblyLine.ID)
            return Set.of(BartWorksRecipeMaps.circuitAssemblyLineRecipes);
        if (id == MetaTileEntityIDs.PreciseAssembler.ID) return Set.of(GoodGeneratorRecipeMaps.preciseAssemblerRecipes);
        if (id == MetaTileEntityIDs.Industrial_MassFab.ID) return Set.of(RecipeMaps.multiblockMassFabricatorRecipes);
        if (id == MetaTileEntityIDs.Controller_IndustrialRockBreaker.ID)
            return Set.of(RecipeMaps.multiblockRockBreakerRecipes);
        if (id == MetaTileEntityIDs.Industrial_Arc_Furnace.ID) {
            int mode = circuit(inputs);
            if (restoring || mode == 1 || mode == 2) return Set.of(RecipeMaps.arcFurnaceRecipes);
            return Set.of();
        }
        if (id == MetaTileEntityIDs.Industrial_PlatePress.ID || id == MetaTileEntityIDs.Industrial_WashPlant.ID) {
            boolean press = id == MetaTileEntityIDs.Industrial_PlatePress.ID;
            RecipeMap<?> first = press ? RecipeMaps.benderRecipes : RecipeMaps.oreWasherRecipes;
            RecipeMap<?> second = press ? RecipeMaps.formingPressRecipes : RecipeMaps.chemicalBathRecipes;
            if (restoring) return Set.of(first, second);
            int mode = circuit(inputs);
            return mode == 1 ? Set.of(first) : mode == 2 ? Set.of(second) : Set.of();
        }
        if (meta instanceof RecipeMapWorkable workable) {
            try {
                Collection<RecipeMap<?>> available = workable.getAvailableRecipeMaps();
                if (available != null) maps.addAll(available);
                maps.add(workable.getRecipeMap());
            } catch (RuntimeException | LinkageError failure) {
                GTNeverReset.LOG.debug("cannot query production line modes of {}", meta.getClass(), failure);
            }
        }
        for (var group : LineRecipe.GROUPS) for (var map : group) {
            var sample = LineMachines.of(map.unlocalizedName).machine.get();
            if (sample != null && machine.isItemEqual(sample)) maps.add(map);
        }
        maps.removeIf(pool -> LineRecipe.moduleLevel(pool) == 0);
        return maps;
    }

    private static boolean industrial(ItemStack machine) {
        var meta = ItemMachines.getMetaTileEntity(machine);
        return meta instanceof UniversalJointFactory
            || meta != null && "industrialmultimachine.controller.tier.single".equals(meta.getMetaName());
    }

    private static int circuit(ItemStack[] inputs) {
        for (var item : inputs) if (item != null && GTUtility.isAnyIntegratedCircuit(item)) return item.getItemDamage();
        return 0;
    }

    private static LineRecipe detectMode(RecipeMap<?> pool, ItemStack machine, ItemStack[] inputs, FluidStack[] fluids,
        int core) {
        if (pool == RecipeMaps.assemblylineVisualRecipes) {
            LineRecipe selected = null;
            for (var stack : inputs) {
                if (!AssemblyLineUtils.isItemDataStick(stack)) continue;
                for (var line : AssemblyLineUtils.findALRecipeFromDataStick(stack)) {
                    if (selected != null) return null;
                    selected = LineWorkshop.assembly(line, inputs);
                }
            }
            return selected;
        }
        if (pool == RecipeMaps.multiblockRockBreakerRecipes) return LineWorkshop.rock(circuit(inputs), core);
        if (pool == RecipeMaps.multiblockMassFabricatorRecipes) return LineWorkshop.mass();
        if (pool == RecipeMaps.furnaceRecipes) {
            LineRecipe found = null;
            for (ItemStack item : inputs) {
                var recipe = LineWorkshop.smelt(item);
                if (recipe == null) continue;
                if (found != null && !found.id()
                    .equals(recipe.id())) return null;
                found = recipe;
            }
            return found;
        }
        if (pool == RecipeMaps.replicatorRecipes) {
            for (ItemStack sample : inputs) {
                if (!ItemList.Tool_DataOrb.isStackEqual(sample, false, true)) continue;
                String element = BehaviourDataOrb.getDataName(sample);
                for (GTRecipe candidate : pool.getAllRecipes()) {
                    var material = candidate.getMetadata(GTRecipeConstants.MATERIAL);
                    if (material != null && material.mElement != null
                        && material.mElement != Element._NULL
                        && (material.mElement == Element.get(element) || material.mElement.mName.equals(element)))
                        return LineRecipe.resolve(pool.unlocalizedName, LineRecipe.key(candidate));
                }
            }
            return null;
        }
        ItemStack imprint = null;
        ItemStack special = null;
        if (pool == BartWorksRecipeMaps.circuitAssemblyLineRecipes) {
            CircuitImprint selection = null;
            var tag = machine.getTagCompound();
            if (tag != null && tag.hasKey(MTECircuitAssemblyLine.IMPRINT_ID_KEY, 3)) {
                selection = CircuitImprint.IMPRINT_LOOKUPS_BY_IDS
                    .get(tag.getInteger(MTECircuitAssemblyLine.IMPRINT_ID_KEY));
            } else if (tag != null && tag.hasKey(MTECircuitAssemblyLine.IMPRINT_KEY, 10)) {
                var old = ItemStack.loadItemStackFromNBT(tag.getCompoundTag(MTECircuitAssemblyLine.IMPRINT_KEY));
                if (old != null)
                    selection = CircuitImprint.IMPRINT_LOOKUPS_BY_UNLOCALISED_NAMES.get(old.getUnlocalizedName());
            } else {
                for (var item : inputs) if (MTECircuitAssemblyLine.isValidImprint(item)) {
                    if (selection != null) return null;
                    selection = CircuitImprint.findCircuitImprintByImprintStack(item);
                }
            }
            if (selection == null || !selection.circuit.hasBeenSet() || !selection.imprint.hasBeenSet()) return null;
            imprint = selection.circuit.get(1);
            special = selection.imprint.get(1);
        }
        if (industrial(machine) || machine.getItemDamage() == MetaTileEntityIDs.Industrial_Arc_Furnace.ID
            || machine.getItemDamage() == MetaTileEntityIDs.Industrial_PlatePress.ID
            || machine.getItemDamage() == MetaTileEntityIDs.Industrial_WashPlant.ID) {
            inputs = inputs.clone();
            for (int i = 0; i < inputs.length; i++) if (GTUtility.isAnyIntegratedCircuit(inputs[i])) {
                inputs[i] = null;
                break;
            }
            inputs = Arrays.stream(inputs)
                .filter(Objects::nonNull)
                .toArray(ItemStack[]::new);
        }
        ItemStack required = imprint;
        var found = pool.findRecipeQuery()
            .items(inputs)
            .fluids(fluids)
            .specialSlot(special)
            .voltage(Long.MAX_VALUE)
            .dontCheckStackSizes(true)
            .notUnificated(true)
            .findAll()
            .filter(r -> LineRecipe.supported(pool, r))
            .filter(
                r -> required == null
                    || r.mOutputs.length > 0 && GTUtility.areStacksEqual(r.mOutputs[0], required, true))
            .limit(2)
            .toList();
        return found.size() == 1 ? LineRecipe.resolve(pool.unlocalizedName, LineRecipe.key(found.get(0))) : null;
    }

    static LineRecipe restore(ItemStack machine, ItemStack[] items, FluidStack[] fluids, ItemStack[] outputs,
        FluidStack[] fluidOutputs) {
        if (machine == null || machine.getItem() == null
            || items == null
            || fluids == null
            || outputs == null
            || fluidOutputs == null
            || Arrays.stream(items)
                .anyMatch(i -> i == null || i.getItem() == null || i.stackSize < 0)
            || Arrays.stream(outputs)
                .anyMatch(i -> i == null || i.getItem() == null || i.stackSize < 0)
            || Arrays.stream(fluids)
                .anyMatch(f -> f == null || f.getFluid() == null || f.amount < 0)
            || Arrays.stream(fluidOutputs)
                .anyMatch(f -> f == null || f.getFluid() == null || f.amount < 0))
            return null;
        boolean extreme = LineWorkshop.extremeTable(machine);
        if (extreme || table(machine)) {
            if (outputs.length != 1 || fluids.length != 0 || fluidOutputs.length != 0) return null;
            LineRecipe step = LineWorkshop.craft(extreme, outputs[0], items);
            return step != null && sameItems(step.source().mOutputs, outputs) ? step : null;
        }
        if (!(machine.getItem() instanceof ItemMachines)) return null;
        LineRecipe result = null;
        for (var pool : modes(machine, items, true)) {
            if (pool == RecipeMaps.assemblylineVisualRecipes || pool == RecipeMaps.furnaceRecipes
                || pool == RecipeMaps.multiblockRockBreakerRecipes
                || pool == RecipeMaps.multiblockMassFabricatorRecipes) {
                LineRecipe step = null;
                if (pool == RecipeMaps.assemblylineVisualRecipes && outputs.length == 1) {
                    step = LineWorkshop.assemblyForOutput(outputs[0], items, null);
                } else if (pool == RecipeMaps.furnaceRecipes && items.length == 1) {
                    step = LineWorkshop.smelt(items[0]);
                } else if (pool == RecipeMaps.multiblockRockBreakerRecipes && outputs.length == 1) {
                    // Older exports can omit the zero-size circuit. Infer it only from the fixed three stone outputs.
                    int number = circuit(items);
                    if (items.length == 0) {
                        Item target = outputs[0].getItem();
                        if (target == Item.getItemFromBlock(Blocks.cobblestone)) number = 1;
                        if (target == Item.getItemFromBlock(Blocks.stone)) number = 2;
                        if (target == Item.getItemFromBlock(Blocks.obsidian)) number = 3;
                    }
                    for (int core = 1; core <= 3; core++) {
                        var rock = LineWorkshop.rock(number, core);
                        if (rock != null && sameItems(rock.source().mOutputs, outputs)) step = rock;
                    }
                    if (step != null && items.length == 0 && fluids.length == 0 && fluidOutputs.length == 0)
                        return step;
                } else if (pool == RecipeMaps.multiblockMassFabricatorRecipes) step = LineWorkshop.mass();
                if (step == null || !matches(step.source(), items, fluids, outputs, fluidOutputs)) continue;
                if (result != null) return null;
                result = step;
                continue;
            }
            for (var recipe : LineRecipe.producing(pool, outputs, fluidOutputs)) {
                if (!LineRecipe.supported(pool, recipe)) continue;
                if (!matches(LineRecipe.adjust(pool, recipe), items, fluids, outputs, fluidOutputs)) continue;
                var step = LineRecipe.resolve(pool.unlocalizedName, LineRecipe.key(recipe));
                if (step == null) continue;
                if (result != null && !result.id()
                    .equals(step.id())) return null;
                result = step;
            }
        }
        return result;
    }

    private static boolean matches(GTRecipe recipe, ItemStack[] inputs, FluidStack[] fluids, ItemStack[] outputs,
        FluidStack[] fluidOutputs) {
        return sameItems(recipe.mInputs, inputs) && sameItems(recipe.mOutputs, outputs)
            && quantities(recipe.mFluidInputs).equals(quantities(fluids))
            && quantities(recipe.mFluidOutputs).equals(quantities(fluidOutputs));
    }

    static boolean sameItems(ItemStack[] first, ItemStack[] second) {
        return quantities(first).equals(quantities(second));
    }

    private static Map<Object, Long> quantities(ItemStack[] stacks) {
        Map<Object, Long> counts = new HashMap<>();
        for (ItemStack item : stacks) if (item != null && item.getItem() != null) {
            var key = LineMaterial.of(item)
                .inputKey();
            counts.merge(key, (long) item.stackSize, Long::sum);
        }
        return counts;
    }

    private static Map<Object, Long> quantities(FluidStack[] stacks) {
        Map<Object, Long> counts = new HashMap<>();
        for (FluidStack fluid : stacks) if (fluid != null && fluid.getFluid() != null)
            counts.merge(fluid.getFluid(), (long) fluid.amount, Long::sum);
        return counts;
    }
}
