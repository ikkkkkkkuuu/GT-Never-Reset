package com.xyp.gtneverreset.client.gui;

import java.util.List;

import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.me.routing.ProviderScore;

/** The localized view of a candidate or conflicting pattern in the routing panel. */
final class PatternRoutingEntry {

    static final int RECIPE_MATCH = ProviderScore.RECIPE_MATCH;
    static final int SETUP_FITS = ProviderScore.SETUP_FITS;
    static final int SETUP_CONFLICTS = ProviderScore.SETUP_CONFLICTS;
    static final int HAS_SAME_OUTPUT = ProviderScore.HAS_SAME_OUTPUT;
    static final int REMEMBERED = ProviderScore.REMEMBERED;
    static final int NO_FLUIDS = ProviderScore.NO_FLUIDS;
    static final int BY_NAME = ProviderScore.BY_NAME;
    static final int OTHER_MODE = ProviderScore.OTHER_MODE;

    ItemStack icon;
    String name = "";
    String providerName = "";
    String suffix = "";
    int freeSlots;
    boolean takesCard;
    boolean available;
    boolean samePattern;
    int patternSlot;
    String reason = "";
    String reasonText = "";
    String reasonFlag;
    int flags;
    int dim, x, y, z;
    int index;
    long voltage;
    List<ItemStack> setupItems = List.of();

    boolean has(int flag) {
        return (flags & flag) != 0;
    }
}
