package com.xyp.gtneverreset.mixins.late.appliedenergistics2;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import appeng.api.config.PinsRows;
import appeng.client.gui.implementations.GuiMEMonitorable;
import appeng.client.me.ItemRepo;

@Mixin(value = GuiMEMonitorable.class, remap = false)
public interface AccessorGuiMEMonitorable {

    @Accessor("repo")
    ItemRepo gtnr$getItemRepo();

    @Accessor("craftingPinsRows")
    PinsRows gtnr$getCraftingPinsRows();

    @Accessor("craftingPinsRows")
    void gtnr$setCraftingPinsRows(PinsRows rows);

    @Accessor("playerPinsRows")
    PinsRows gtnr$getPlayerPinsRows();

    @Accessor("playerPinsRows")
    void gtnr$setPlayerPinsRows(PinsRows rows);
}
