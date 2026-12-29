package com.xyp.gtneverreset.common.me.routing;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.item.ItemStack;

import appeng.api.util.IInterfaceViewable;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import lombok.Getter;

/** One provider as checked for the pattern; becomes a list row. */
@Getter
public final class ProviderScore {

    public static final int RECIPE_MATCH = 1;
    public static final int SETUP_FITS = 2;
    public static final int SETUP_CONFLICTS = 4;
    public static final int HAS_SAME_OUTPUT = 8;
    public static final int REMEMBERED = 16;
    public static final int NO_FLUIDS = 32;
    public static final int BY_NAME = 64;
    public static final int OTHER_MODE = 128;

    final IInterfaceViewable view;
    ItemStack icon;
    IGregTechTileEntity primaryMachine;
    String name;
    /** AE2's caption (CRIBs), as chat JSON; empty if none. */
    String suffix;
    int freeSlots;
    boolean duplicatePattern;
    /** No free slot, but a capacity card still fits. */
    boolean takesCard;
    /** Why it doesn't fit (as text), "" if nothing specific. */
    String reason = "";
    /** The recipe map the pattern was matched in (NEI tab, or GT's lookup); null if none. */
    gregtech.api.recipe.RecipeMap<?> matchedMap;
    /** Routing flags. */
    int flags;
    int dim, x, y, z;
    /** Setup items of the machine (deduplicated) for the client-side caption. */
    final List<ItemStack> setupItems = new ArrayList<>();
    boolean feedsUnformedMultiblock;
    /** The machine behind this provider is known (its recipe maps were found). */
    boolean machineSeen;
    /** A remembered position cannot override a chamber's assigned pool or the installed packaged core. */
    boolean requiresRecipeMatch;
    /** Fits, but also holds circuits/molds this recipe doesn't use (multi-circuit setups). */
    boolean hasSpareSetup;
    boolean exactName;
    int rememberedOrder = Integer.MAX_VALUE;
    int encounterOrder;
    List<Integer> sameOutputSlots = List.of();

    ProviderScore(IInterfaceViewable view) {
        this.view = view;
    }

    public boolean has(int flag) {
        return (flags & flag) != 0;
    }
}
