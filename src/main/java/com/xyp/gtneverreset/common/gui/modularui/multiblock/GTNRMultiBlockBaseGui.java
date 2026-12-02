package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fluids.FluidStack;

import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.drawable.DynamicDrawable;
import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.network.NetworkUtils;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.value.sync.GenericListSyncHandler;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.ToggleButton;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.machine.multiMachineBase.GTNRMultiBlockBase;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadTask;

import gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase;
import gregtech.api.modularui2.GTGuiTextures;
import gregtech.common.gui.modularui.multiblock.base.MTEMultiBlockBaseGui;

public class GTNRMultiBlockBaseGui<T extends MTEExtendedPowerMultiBlockBase<?>> extends MTEMultiBlockBaseGui<T> {

    private static final String THEME_ID = GTNeverReset.MODID + ":multiblock";
    private static final String OUTPUT_AMOUNT_TAG = "gtneverreset:recipe_output";

    public GTNRMultiBlockBaseGui(T multiblock) {
        super(multiblock);
    }

    @Override
    protected void registerSyncValues(PanelSyncManager syncManager) {
        super.registerSyncValues(syncManager);
        if (!(multiblock instanceof GTNRMultiBlockBase<?>threadedMachine)) return;
        // Replace only the native GUI's data sources, never the server's actual output buffers.
        syncManager.syncValue(
            "itemOutput",
            new GenericListSyncHandler<>(
                () -> collectItemOutputs(threadedMachine),
                value -> multiblock.mOutputItems = value.toArray(new ItemStack[0]),
                GTNRMultiBlockBaseGui::readRecipeOutputItem,
                GTNRMultiBlockBaseGui::writeRecipeOutputItem,
                ItemStack::areItemStacksEqual,
                ItemStack::copy));
        syncManager.syncValue(
            "fluidOutput",
            new GenericListSyncHandler<>(
                () -> collectFluidOutputs(threadedMachine),
                value -> multiblock.mOutputFluids = value.toArray(new FluidStack[0]),
                NetworkUtils::readFluidStack,
                NetworkUtils::writeFluidStack,
                (left, right) -> left.isFluidEqual(right) && left.amount == right.amount,
                FluidStack::copy));
    }

    private List<ItemStack> collectItemOutputs(GTNRMultiBlockBase<?> machine) {
        List<ItemStack> items = new ArrayList<>();
        for (RecipeThreadTask task : machine.getRecipeThreadTasks()) {
            task.getOutputs()
                .appendDisplayItems(items);
        }
        return items;
    }

    private List<FluidStack> collectFluidOutputs(GTNRMultiBlockBase<?> machine) {
        List<FluidStack> fluids = new ArrayList<>();
        for (RecipeThreadTask task : machine.getRecipeThreadTasks()) {
            task.getOutputs()
                .appendDisplayFluids(fluids);
        }
        return fluids;
    }

    /** Keeps the vanilla stack wire format, with a full count in oversized stacks' display-only NBT. */
    public static void writeRecipeOutputItem(PacketBuffer buffer, ItemStack stack) {
        if (stack == null || stack.stackSize <= Byte.MAX_VALUE) {
            NetworkUtils.writeItemStack(buffer, stack);
            return;
        }
        ItemStack display = stack.copy();
        display.stackSize = Byte.MAX_VALUE;
        boolean sharesTag = stack.getItem()
            .isDamageable()
            || stack.getItem()
                .getShareTag();
        boolean hasSharedTag = sharesTag && display.hasTagCompound();
        NBTTagCompound tag = hasSharedTag ? display.getTagCompound() : new NBTTagCompound();
        NBTTagCompound output = new NBTTagCompound();
        output.setByte("version", (byte) 1);
        output.setInteger("amount", stack.stackSize);
        output.setBoolean("hasSharedTag", hasSharedTag);
        if (tag.hasKey(OUTPUT_AMOUNT_TAG)) output.setTag("previous", tag.getTag(OUTPUT_AMOUNT_TAG));
        tag.setTag(OUTPUT_AMOUNT_TAG, output);
        try {
            if (sharesTag) display.setTagCompound(tag);
            int start = buffer.writerIndex();
            buffer.writeItemStackToBuffer(display);
            if (!sharesTag) {
                // Vanilla and EndlessIDs both terminate a non-sharing item with the native null NBT marker.
                // Keep their own item header and replace only that marker. The original private tag stays private.
                int trailer = buffer.writerIndex() - Short.BYTES;
                if (trailer < start || buffer.getShort(trailer) != -1) {
                    throw new IOException("missing native recipe output item NBT marker");
                }
                buffer.writerIndex(trailer);
                buffer.writeNBTTagCompoundToBuffer(tag);
            }
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    public static ItemStack readRecipeOutputItem(PacketBuffer buffer) {
        ItemStack stack = NetworkUtils.readItemStack(buffer);
        if (stack == null || stack.stackSize != Byte.MAX_VALUE || !stack.hasTagCompound()) return stack;
        NBTTagCompound tag = stack.getTagCompound();
        NBTTagCompound output = tag.getCompoundTag(OUTPUT_AMOUNT_TAG);
        int amount = output.getInteger("amount");
        if (output.getByte("version") == 1 && amount > Byte.MAX_VALUE) {
            stack.stackSize = amount;
            if (!output.getBoolean("hasSharedTag")) stack.setTagCompound(null);
            else if (output.hasKey("previous")) tag.setTag(OUTPUT_AMOUNT_TAG, output.getTag("previous"));
            else tag.removeTag(OUTPUT_AMOUNT_TAG);
        }
        return stack;
    }

    @Override
    protected ModularPanel getBasePanel(PosGuiData guiData, PanelSyncManager syncManager, UISettings uiSettings) {
        uiSettings.useTheme(THEME_ID);
        return super.getBasePanel(guiData, syncManager, uiSettings);
    }

    @Override
    protected Widget<? extends Widget<?>> makeLogoWidget(PanelSyncManager syncManager, ModularPanel parent) {
        return GTGuiTextures.PICTURE_GODFORGE_LOGO.asWidget()
            .size(18)
            .marginTop(4);
    }

    @Override
    protected ToggleButton createMuffleButton() {
        return super.createMuffleButton().overlay(false, GTGuiTextures.GODFORGE_SOUND_ON)
            .overlay(true, GTGuiTextures.GODFORGE_SOUND_OFF);
    }

    @Override
    protected ToggleButton createPowerSwitchButton() {
        return super.createPowerSwitchButton().overlay(false, GTGuiTextures.TT_OVERLAY_BUTTON_POWER_SWITCH_DISABLED)
            .overlay(true, GTGuiTextures.TT_OVERLAY_BUTTON_POWER_SWITCH_ON);
    }

    @Override
    protected IWidget createStructureUpdateButton(PanelSyncManager syncManager) {
        return ((ToggleButton) super.createStructureUpdateButton(syncManager))
            .overlay(false, GTGuiTextures.TT_OVERLAY_BUTTON_STRUCTURE_CHECK_OFF)
            .overlay(true, GTGuiTextures.TT_OVERLAY_BUTTON_STRUCTURE_CHECK);
    }

    @Override
    protected ButtonWidget<?> createVoidExcessButton(PanelSyncManager syncManager) {
        return super.createVoidExcessButton(syncManager).overlay(new DynamicDrawable(() -> {
            return switch (multiblock.getVoidingMode()) {
                case VOID_NONE -> GTGuiTextures.TT_OVERLAY_BUTTON_VOIDING_OFF;
                case VOID_ITEM -> GTGuiTextures.TT_OVERLAY_BUTTON_VOIDING_ITEMS;
                case VOID_FLUID -> GTGuiTextures.TT_OVERLAY_BUTTON_VOIDING_FLUIDS;
                case VOID_ALL -> GTGuiTextures.TT_OVERLAY_BUTTON_VOIDING_BOTH;
            };
        }));
    }

    @Override
    protected ToggleButton createInputSeparationButton(PanelSyncManager syncManager) {
        return super.createInputSeparationButton(syncManager)
            .overlay(false, GTGuiTextures.TT_OVERLAY_BUTTON_INPUT_SEPARATION_OFF)
            .overlay(true, GTGuiTextures.TT_OVERLAY_BUTTON_INPUT_SEPARATION);
    }

    @Override
    protected ToggleButton createBatchModeButton(PanelSyncManager syncManager) {
        return super.createBatchModeButton(syncManager).overlay(false, GTGuiTextures.TT_OVERLAY_BUTTON_BATCH_MODE_OFF)
            .overlay(true, GTGuiTextures.TT_OVERLAY_BUTTON_BATCH_MODE);
    }

    @Override
    protected ToggleButton createLockToSingleRecipeButton(PanelSyncManager syncManager) {
        return super.createLockToSingleRecipeButton(syncManager)
            .overlay(false, GTGuiTextures.TT_OVERLAY_BUTTON_RECIPE_UNLOCKED)
            .overlay(true, GTGuiTextures.TT_OVERLAY_BUTTON_RECIPE_LOCKED);
    }

    @Override
    protected ButtonWidget<?> createPowerPanelButton(PanelSyncManager syncManager, ModularPanel parent) {
        return super.createPowerPanelButton(syncManager, parent).overlay(GTGuiTextures.TT_OVERLAY_BUTTON_POWER_PANEL);
    }
}
