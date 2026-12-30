package com.xyp.gtneverreset.client.terminal;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.client.Minecraft;

import com.xyp.gtneverreset.api.mixinHelper.FluidSubstitutionToggle;
import com.xyp.gtneverreset.common.me.FluidSubstitution;

import appeng.api.storage.StorageName;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.client.gui.implementations.GuiPatternTerm;
import appeng.client.gui.slots.VirtualMEPatternSlot;
import appeng.client.gui.slots.VirtualMESlot;
import appeng.container.implementations.ContainerPatternTerm;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class FluidPatternDisplay {

    private static final Map<VirtualMESlot, Preview> PREVIEWS = new WeakHashMap<>();

    private FluidPatternDisplay() {}

    public static IAEStack<?> ingredient(VirtualMESlot slot, IAEStack<?> actual) {
        if (!(slot instanceof VirtualMEPatternSlot input) || !(actual instanceof IAEItemStack item)
            || input.getStorageName() != StorageName.CRAFTING_INPUT
            || !(Minecraft.getMinecraft().currentScreen instanceof GuiPatternTerm screen)
            || !(screen.inventorySlots instanceof ContainerPatternTerm container)
            || !container.isCraftingMode()
            || !(container instanceof FluidSubstitutionToggle settings)
            || !settings.gtnr$substitutesFluids()) return actual;

        Preview preview = PREVIEWS.get(slot);
        if (preview == null || !preview.item.isSameType(item) || preview.item.getStackSize() != item.getStackSize()) {
            preview = new Preview(item.copy(), FluidSubstitution.consumedFluid(item));
            PREVIEWS.put(slot, preview);
        }
        return preview.fluid == null ? actual : preview.fluid;
    }

    private record Preview(IAEItemStack item, IAEFluidStack fluid) {}
}
