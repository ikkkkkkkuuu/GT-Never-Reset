package com.xyp.gtneverreset.qa;

import java.lang.reflect.Method;
import java.util.Arrays;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import com.xyp.gtneverreset.common.gui.container.QuickEncodingTerminalContainer;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.me.routing.recipe.PatternContents;
import com.xyp.gtneverreset.common.packet.RecipeTransferPayload;
import com.xyp.gtneverreset.common.terminal.DualTerminalGuiObject;
import com.xyp.gtneverreset.utils.enums.PackagedRecipeType;

import appeng.api.AEApi;
import appeng.api.storage.StorageName;
import appeng.api.storage.data.IAEStack;
import appeng.items.misc.ItemEncodedPattern;
import appeng.util.item.AEItemStack;
import gregtech.api.enums.Materials;
import gregtech.api.enums.Mods;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.util.GTModHandler;
import gregtech.api.util.GTOreDictUnificator;
import io.netty.buffer.Unpooled;

/** Exercises non-GT processing transfers in the freshly opened server-side fixture terminal. */
final class PackagedRecipeChecks {

    private PackagedRecipeChecks() {}

    static void checkTransfers(QuickEncodingTerminalContainer container) throws Exception {
        Method apply = QuickEncodingTerminalContainer.class
            .getDeclaredMethod("applyRecipeTransfer", RecipeTransferPayload.class);
        apply.setAccessible(true);
        var terminal = (DualTerminalGuiObject) container.getPatternTerminal();
        var patterns = terminal.getInventoryByName("pattern");
        boolean crafting = container.isCraftingMode();
        if (patterns.getStackInSlot(0) != null || patterns.getStackInSlot(1) != null) {
            throw new AssertionError("packaged transfer checks require empty pattern slots");
        }
        try {
            check(
                container,
                apply,
                "altarrecipes",
                PackagedRecipeType.BLOOD_ALTAR,
                GTModHandler.getModItem(Mods.BloodMagic.ID, "reinforcedSlate", 1, 0),
                GTModHandler.getModItem(Mods.BloodMagic.ID, "blankSlate", 1, 0));
            check(
                container,
                apply,
                "thaumcraft.alchemy",
                PackagedRecipeType.CRUCIBLE,
                GTModHandler.getModItem(Mods.Thaumcraft.ID, "ItemResource", 1, 1),
                new ItemStack(Items.glowstone_dust));
            check(
                container,
                apply,
                "thaumcraft.infusion",
                PackagedRecipeType.INFUSION,
                GTModHandler.getModItem(Mods.Thaumcraft.ID, "WandCap", 1, 4),
                GTModHandler.getModItem(Mods.Thaumcraft.ID, "WandCap", 1, 5),
                GTModHandler.getModItem(Mods.Thaumcraft.ID, "ItemResource", 3, 14),
                GTOreDictUnificator.get(OrePrefixes.dust, Materials.Silver, 3));
            ItemStack daisy = GTModHandler.getModItem(Mods.Botania.ID, "specialFlower", 1, 0);
            daisy.setTagCompound(new NBTTagCompound());
            daisy.getTagCompound()
                .setString("type", "puredaisy");
            check(
                container,
                apply,
                "botania.petalApothecary",
                PackagedRecipeType.PETAL_APOTHECARY,
                daisy,
                GTModHandler.getModItem(Mods.Botania.ID, "petal", 4, 0),
                new ItemStack(Items.wheat_seeds));
        } finally {
            patterns.setInventorySlotContents(0, null);
            patterns.setInventorySlotContents(1, null);
            // Empty the processing snapshot and cancel the last pending quick upload before switching back.
            apply.invoke(container, new RecipeTransferPayload(false, false, 4, false, null, null));
            container.setCraftingMode(crafting);
            container.detectAndSendChanges();
        }
        if (terminal.getPackagedRecipe() != null || terminal.hasArcaneLayout()
            || terminal.getRecipeMapName() != null
            || !terminal.getAEInventoryByName(StorageName.CRAFTING_INPUT)
                .isEmpty()
            || !terminal.getAEInventoryByName(StorageName.CRAFTING_OUTPUT)
                .isEmpty()) {
            throw new AssertionError("packaged transfer checks left a recipe in the fixture terminal");
        }
        System.out.println("[quick-terminal-render-qa] four packaged recipe transfers, reloads and edits passed");
    }

    private static void check(QuickEncodingTerminalContainer container, Method apply, String overlay,
        PackagedRecipeType expected, ItemStack output, ItemStack... ingredients) throws Exception {
        var terminal = (DualTerminalGuiObject) container.getPatternTerminal();
        var patterns = terminal.getInventoryByName("pattern");
        ItemStack blank = AEApi.instance()
            .definitions()
            .materials()
            .blankPattern()
            .maybeStack(1)
            .get();
        patterns.setInventorySlotContents(0, blank);
        var inputs = Arrays.stream(ingredients)
            .map(AEItemStack::create)
            .toArray(IAEStack<?>[]::new);
        var payload = new RecipeTransferPayload(
            false,
            true,
            4,
            false,
            inputs,
            new IAEStack<?>[] { AEItemStack.create(output) },
            null,
            null,
            PackagedRecipeType.fromOverlay(overlay));
        var buffer = Unpooled.buffer();
        try {
            RecipeTransferPayload.CODEC.write(buffer, payload);
            apply.invoke(container, RecipeTransferPayload.CODEC.read(buffer));
        } finally {
            buffer.release();
        }
        ItemStack encoded = container.getEncodedPatternOutput();
        if (encoded == null || !(encoded.getItem() instanceof ItemEncodedPattern)
            || patterns.getStackInSlot(0) != null
            || PackagedRecipeType.fromPattern(encoded) != expected
            || PatternRecipeMap.name(encoded) != null
            || !PatternContents.of(encoded, container.getPlayerInv().player.worldObj)
                .isValidPackagedPattern()) {
            throw new AssertionError(overlay + " did not encode a routable processing pattern");
        }
        patterns.setInventorySlotContents(1, null);
        container.clear();
        patterns.setInventorySlotContents(1, encoded.copy());
        patterns.setInventorySlotContents(1, null);
        if (terminal.getPackagedRecipe() != expected || terminal.getRecipeMapName() != null) {
            throw new AssertionError(overlay + " lost its source on pattern reload");
        }
        var modified = payload.getInput(0);
        modified.setStackSize(modified.getStackSize() + 1);
        container.updateVirtualSlot(StorageName.CRAFTING_INPUT, 0, modified);
        if (terminal.getPackagedRecipe() != null) throw new AssertionError(overlay + " kept a stale source after edit");
        container.updateVirtualSlot(StorageName.CRAFTING_INPUT, 0, payload.getInput(0));
        if (terminal.getPackagedRecipe() != null) throw new AssertionError(overlay + " revived a discarded source");
    }
}
