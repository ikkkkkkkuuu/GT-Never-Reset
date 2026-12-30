package com.xyp.gtneverreset.compat.ae2thing;

import java.util.Set;

import net.minecraft.client.gui.GuiButton;

import com.asdflj.ae2thing.client.gui.FluidSubstitutionDisplay;
import com.asdflj.ae2thing.client.gui.widget.FluidSubstitutionButton;
import com.xyp.gtnrlib.mod.ModList;

import appeng.api.storage.data.IAEStack;
import appeng.client.gui.slots.VirtualMEPatternSlot;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public final class AE2ThingCompat {

    private static boolean fluidSubstitution;

    private AE2ThingCompat() {}

    /** Older AE2Thing releases provide the same mod ID but no fluid pattern implementation. */
    public static void detectFluidSubstitution(Set<String> loadedMods) {
        fluidSubstitution = loadedMods.contains(ModList.AE2Thing.ID)
            && AE2ThingCompat.class.getResource("/com/asdflj/ae2thing/api/pattern/IFluidSubstitutionContainer.class")
                != null;
    }

    public static boolean ownsFluidSubstitution() {
        return fluidSubstitution;
    }

    /** Keep GUI classes out of the mixin selection phase. */
    @SideOnly(Side.CLIENT)
    public static final class Client {

        private Client() {}

        public static boolean isFluidButton(GuiButton button) {
            return button instanceof FluidSubstitutionButton;
        }

        public static IAEStack<?> displayedIngredient(VirtualMEPatternSlot slot) {
            return FluidSubstitutionDisplay.getView(slot);
        }
    }
}
