package com.xyp.gtneverreset.compat.nei;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.FluidStack;

import org.lwjgl.input.Keyboard;

import com.glodblock.github.common.item.ItemFluidDrop;
import com.glodblock.github.common.item.ItemFluidPacket;
import com.glodblock.github.util.Util;
import com.xyp.gtneverreset.client.gui.QuickEncodingTerminalGui;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.packet.RecipeTransferPayload;
import com.xyp.gtneverreset.common.terminal.DualTerminalGuiObject;
import com.xyp.gtneverreset.common.terminal.TerminalIngredientEdits;
import com.xyp.gtneverreset.compat.nei.TerminalRecipeIngredients.Ingredient;
import com.xyp.gtneverreset.config.ClientConfig;
import com.xyp.gtneverreset.utils.enums.PackagedRecipeType;

import appeng.api.AEApi;
import appeng.api.storage.data.AEStackTypeRegistry;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.api.storage.data.IAEStackType;
import appeng.core.AELog;
import appeng.util.Platform;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import codechicken.nei.PositionedStack;
import codechicken.nei.api.IOverlayHandler;
import codechicken.nei.recipe.IRecipeHandler;
import codechicken.nei.recipe.StackInfo;
import gregtech.api.recipe.RecipeMaps;
import gregtech.common.items.ItemFluidDisplay;
import gregtech.common.items.ItemIntegratedCircuit;
import gregtech.nei.GTNEIDefaultHandler;

/** Transfers NEI recipes directly into the native-AE2 quick terminal container. */
public final class QuickTerminalRecipeTransferHandler implements IOverlayHandler {

    public static final QuickTerminalRecipeTransferHandler INSTANCE = new QuickTerminalRecipeTransferHandler();

    private static final int CRAFTING_RECIPE_X = 25;
    private static final int CRAFTING_RECIPE_Y = 6;
    private static final int RECIPE_SLOT_SIZE = 18;

    private QuickTerminalRecipeTransferHandler() {}

    @Override
    public boolean requireShiftForOverlayRecipe() {
        return false;
    }

    @Override
    public void overlayRecipe(GuiContainer gui, IRecipeHandler recipe, int recipeIndex, boolean shift) {
        if (!(gui instanceof QuickEncodingTerminalGui terminal)) return;

        try {
            boolean crafting = isCraftingRecipe(recipe);
            List<PositionedStack> recipeInputs = safeList(recipe.getIngredientStacks(recipeIndex));
            var arcaneLayout = TerminalRecipeIngredients.isArcane(recipe.getOverlayIdentifier())
                ? TerminalRecipeIngredients.arcaneLayout(recipeInputs)
                : null;
            List<Ingredient<?>> namedInputs = TerminalRecipeIngredients
                .inputs(recipe, recipeInputs, !crafting && terminal.shouldPrioritizeFluids());
            String interfaceSearch = ClientConfig.wirelessTerminal.fillSearchFromNeiRecipes
                ? interfaceSearchText(recipe, namedInputs, crafting)
                : null;
            List<Ingredient<?>> transferInputs = !crafting && terminal.shouldKeepNonConsumables()
                ? retainSupportedNonConsumables(namedInputs)
                : namedInputs;
            List<Ingredient<?>> transferOutputs = TerminalRecipeIngredients
                .outputs(recipe, recipeIndex, useAllRecipeResults(recipe));
            if (!crafting) {
                if (terminal.shouldCombine()) {
                    transferInputs = TerminalRecipeIngredients.compress(transferInputs);
                    transferOutputs = TerminalRecipeIngredients.compress(transferOutputs);
                }
                transferInputs = TerminalRecipeIngredients.clearNull(transferInputs);
                transferOutputs = TerminalRecipeIngredients.clearNull(transferOutputs);
                if (transferInputs.size() > DualTerminalGuiObject.PATTERN_SLOT_COUNT) {
                    terminal.showProcessingLimit(true);
                    return;
                }
                if (transferOutputs.size() > DualTerminalGuiObject.PATTERN_SLOT_COUNT) {
                    terminal.showProcessingLimit(false);
                    return;
                }
            }
            IAEStack<?>[] inputs = crafting ? collectCraftingInputs(recipeInputs) : collectStacks(transferInputs);
            if (arcaneLayout != null) {
                inputs = new IAEStack<?>[DualTerminalGuiObject.PATTERN_SLOT_COUNT];
                for (int i = 0; i < 9; i++) {
                    inputs[i] = AEItemStack.create(ItemStack.loadItemStackFromNBT(arcaneLayout.getCompoundTagAt(i)));
                }
            }
            IAEStack<?>[] outputs = crafting ? new IAEStack<?>[DualTerminalGuiObject.PATTERN_SLOT_COUNT]
                : collectStacks(transferOutputs);
            String recipeMap = null;
            PackagedRecipeType packaged = null;
            boolean shortcut = shift;
            if (recipe instanceof GTNEIDefaultHandler gt) {
                recipeMap = PatternRecipeMap.nameForImport(gt.getRecipeMap());
                shortcut = GuiScreen.isShiftKeyDown();
            } else if ("smelting".equals(recipe.getOverlayIdentifier())) {
                recipeMap = PatternRecipeMap.nameForImport(RecipeMaps.furnaceRecipes);
            } else if (!crafting && arcaneLayout == null) {
                packaged = PackagedRecipeType.fromOverlay(recipe.getOverlayIdentifier());
            }
            boolean hasInterchangeableInputs = hasInterchangeableInputs(recipeInputs, crafting);
            boolean encode = (shortcut || isAltDown()) && !hasInterchangeableInputs;

            // GT-Never-Reset has one processing layout: every processing recipe is
            // transferred as 4x4, while crafting recipes keep their shaped 3x3 positions.
            terminal.transferRecipe(
                new RecipeTransferPayload(
                    crafting,
                    encode,
                    4,
                    false,
                    inputs,
                    outputs,
                    arcaneLayout,
                    recipeMap,
                    packaged),
                interfaceSearch,
                recipeInputs,
                crafting ? null : outputChances(transferOutputs));
        } catch (RuntimeException | LinkageError failure) {
            AELog.warn(failure, "Failed to transfer an NEI recipe to the GT-Never-Reset quick terminal");
        }
    }

    /** Promote only zero-sized circuits and items supported by the virtual mold selector, before zero filtering. */
    private static List<Ingredient<?>> retainSupportedNonConsumables(List<Ingredient<?>> inputs) {
        List<Ingredient<?>> result = new ArrayList<>();
        for (Ingredient<?> order : inputs) {
            if (order == null) continue;
            if (order.getStack() instanceof ItemStack item) {
                ItemStack copy = item.copy();
                if (copy.stackSize == 0 && (copy.getItem() instanceof ItemIntegratedCircuit
                    || TerminalRecipeIngredients.isVirtualMold(copy))) copy.stackSize = 1;
                result.add(new Ingredient<>(copy, order.getIndex()));
            } else {
                result.add(order);
            }
        }
        return result;
    }

    private static String interfaceSearchText(IRecipeHandler recipe, List<Ingredient<?>> inputs, boolean crafting) {
        if (crafting) {
            ItemStack assembler = AEApi.instance()
                .definitions()
                .blocks()
                .molecularAssembler()
                .maybeStack(1)
                .orNull();
            return assembler == null ? recipe.getRecipeName() : Platform.getItemDisplayName(assembler);
        }
        if (recipe instanceof GTNEIDefaultHandler) {
            return TerminalRecipeIngredients.interfaceName(recipe, inputs);
        }
        return recipe.getRecipeName();
    }

    private static boolean isCraftingRecipe(IRecipeHandler recipe) {
        String identifier = recipe.getOverlayIdentifier();
        if (identifier == null) return false;
        identifier = identifier.toLowerCase(Locale.ROOT);
        return "crafting".equals(identifier) || "crafting2x2".equals(identifier);
    }

    private static boolean useAllRecipeResults(IRecipeHandler recipe) {
        String identifier = recipe.getOverlayIdentifier();
        return !"smelting".equals(identifier) && !"brewing".equals(identifier);
    }

    private static IAEStack<?>[] collectCraftingInputs(List<PositionedStack> recipeInputs) {
        IAEStack<?>[] result = new IAEStack<?>[DualTerminalGuiObject.PATTERN_SLOT_COUNT];
        int fallbackSlot = 0;
        for (PositionedStack positioned : recipeInputs) {
            if (positioned == null) continue;
            int column = (positioned.relx - CRAFTING_RECIPE_X) / RECIPE_SLOT_SIZE;
            int row = (positioned.rely - CRAFTING_RECIPE_Y) / RECIPE_SLOT_SIZE;
            int slot = column >= 0 && column < 3 && row >= 0 && row < 3 ? column + row * 3 : fallbackSlot;
            fallbackSlot = Math.max(fallbackSlot, slot + 1);
            if (slot >= 9) continue;
            IAEStack<?> stack = toAlternativeStack(TerminalRecipeIngredients.selectedInput(positioned), true);
            if (stack != null) result[slot] = stack.setStackSize(1);
        }
        return result;
    }

    private static IAEStack<?>[] collectStacks(List<Ingredient<?>> ordered) {
        IAEStack<?>[] result = new IAEStack<?>[DualTerminalGuiObject.PATTERN_SLOT_COUNT];
        if (ordered == null) return result;
        int fallbackSlot = 0;
        for (Ingredient<?> order : ordered) {
            if (order == null) continue;
            int slot = order.getIndex();
            if (slot < 0 || slot >= result.length) slot = fallbackSlot;
            fallbackSlot = Math.max(fallbackSlot, slot + 1);
            if (slot >= result.length) break;
            result[slot] = toAEStack(order.getStack());
        }
        return result;
    }

    // Use the final slot order after combining and removing empty stacks. Identical items can have different odds.
    private static int[] outputChances(List<Ingredient<?>> outputs) {
        if (outputs.stream()
            .noneMatch(output -> output.getOutputChance() < PositionedStack.CHANCE_FULL)) return null;
        int[] chances = new int[outputs.size()];
        for (Ingredient<?> output : outputs) chances[output.getIndex()] = output.getOutputChance();
        return chances;
    }

    private static IAEStack<?> toAEStack(Object stack) {
        if (stack instanceof ItemStack item) return toProcessingStack(item);
        if (stack instanceof FluidStack fluid) return AEFluidStack.create(fluid.copy());
        return null;
    }

    private static boolean hasInterchangeableInputs(List<PositionedStack> recipeInputs, boolean crafting) {
        for (PositionedStack positioned : recipeInputs) {
            List<ItemStack> alternatives = TerminalRecipeIngredients.inputAlternatives(positioned);
            if (alternatives.size() < 2) continue;
            IAEStack<?> firstType = null;
            for (ItemStack alternative : alternatives) {
                IAEStack<?> candidate = toAlternativeStack(
                    TerminalRecipeIngredients.resolveEnergyCrystalInput(positioned, alternative),
                    crafting);
                if (candidate == null) continue;
                candidate.setStackSize(1);
                if (firstType == null) {
                    firstType = candidate;
                } else if (!firstType.toNBTGeneric()
                    .equals(candidate.toNBTGeneric())) {
                        return true;
                    }
            }
        }
        return false;
    }

    private static List<PositionedStack> safeList(List<PositionedStack> stacks) {
        return stacks == null ? Collections.emptyList() : stacks;
    }

    private static boolean isAltDown() {
        return Keyboard.isKeyDown(Keyboard.KEY_LMENU) || Keyboard.isKeyDown(Keyboard.KEY_RMENU);
    }

    public static IAEStack<?> manualAlternative(List<PositionedStack> ingredients, IAEStack<?> current,
        ItemStack held) {
        if (held == null || !(current instanceof IAEItemStack item) || current.getStackSize() <= 0) return null;
        IAEStack<?> replacement = toAlternativeStack(held, false);
        if (replacement == null || !replacement.isItem() || sameIngredientType(current, replacement)) return null;
        for (PositionedStack ingredient : ingredients) {
            if (ingredient instanceof GTNEIDefaultHandler.FixedPositionedStack gt && gt.recipe != null) {
                return TerminalIngredientEdits.interchangeable(gt.recipe.mRecipe, item.getItemStack(), held)
                    ? replacement.setStackSize(current.getStackSize())
                    : null;
            }
        }
        return null;
    }

    public static boolean cycleRecipeIngredient(QuickEncodingTerminalGui terminal, List<PositionedStack> ingredients,
        int wheel) {

        IAEStack<?> current = terminal.getHoveredRecipeInput();
        if (current == null || current.getStackSize() <= 0) return false;

        int direction = wheel < 0 ? 1 : -1;
        for (PositionedStack ingredient : ingredients) {
            IAEStack<?> replacement = findAdjacentAlternative(
                ingredient,
                current,
                direction,
                terminal.isCraftingEncodingMode());
            if (replacement == null) continue;
            // Processing alternatives carry their own recipe quantity (e.g. water 37 mB, lubricant 9 mB).
            if (terminal.isCraftingEncodingMode()) replacement.setStackSize(1);
            terminal.replaceRecipeIngredient(current, replacement);
            return true;
        }
        return false;
    }

    private static IAEStack<?> findAdjacentAlternative(PositionedStack ingredient, IAEStack<?> current, int direction,
        boolean crafting) {
        List<ItemStack> alternatives = TerminalRecipeIngredients.inputAlternatives(ingredient);
        if (alternatives.size() < 2) return null;

        int currentIndex = -1;
        for (int index = 0; index < alternatives.size(); index++) {
            IAEStack<?> candidate = toAlternativeStack(
                TerminalRecipeIngredients.resolveEnergyCrystalInput(ingredient, alternatives.get(index)),
                crafting);
            if (sameIngredientType(candidate, current)) {
                currentIndex = index;
                break;
            }
        }
        if (currentIndex < 0) return null;

        for (int step = 1; step < alternatives.size(); step++) {
            int index = Math.floorMod(currentIndex + direction * step, alternatives.size());
            IAEStack<?> candidate = toAlternativeStack(
                TerminalRecipeIngredients.resolveEnergyCrystalInput(ingredient, alternatives.get(index)),
                crafting);
            if (candidate != null && !sameIngredientType(candidate, current)) return candidate;
        }
        return null;
    }

    private static IAEStack<?> toAlternativeStack(ItemStack item, boolean crafting) {
        if (item == null) return null;
        ItemStack copy = item.copy();
        return crafting ? AEItemStack.create(copy) : toProcessingStack(copy);
    }

    private static boolean sameIngredientType(IAEStack<?> first, IAEStack<?> second) {
        return first != null && second != null
            && first.getStackType() == second.getStackType()
            && first.isSameType((Object) second);
    }

    /** Converts NEI's display item into any AE stack type registered by integrations, including essentia. */
    private static IAEStack<?> toProcessingStack(ItemStack item) {
        if (item == null) return null;

        // Filled cells, buckets, and other real containers are item ingredients.
        // Only NEI's synthetic fluid representations belong in an AE fluid slot.
        if (isFluidDisplay(item)) {
            IAEStack<?> fluid = Util.getAEFluidFromItem(item);
            if (fluid != null) {
                if (StackInfo.isFluidDisplayItem(item)) {
                    // NEI's display count can exceed FluidStack's int amount.
                    NBTTagCompound display = StackInfo.itemStackToNBT(item);
                    if (display != null && display.hasKey("Count")) fluid.setStackSize(display.getLong("Count"));
                }
                return fluid;
            }
        }

        for (IAEStackType<?> type : AEStackTypeRegistry.getSortedTypes()) {
            if ("item".equals(type.getId()) || "fluid".equals(type.getId())) continue;
            IAEStack<?> converted = type.convertStackFromItem(item);
            if (converted != null) return converted;
        }
        return AEItemStack.create(item.copy());
    }

    private static boolean isFluidDisplay(ItemStack stack) {
        return StackInfo.isFluidDisplayItem(stack) || stack.getItem() instanceof ItemFluidDisplay
            || stack.getItem() instanceof ItemFluidDrop
            || stack.getItem() instanceof ItemFluidPacket;
    }
}
