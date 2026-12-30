package com.xyp.gtneverreset.mixins.late.appliedenergistics2.fluid;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.inventory.Container;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.xyp.gtneverreset.api.mixinHelper.FluidSubstitutionToggle;
import com.xyp.gtneverreset.client.terminal.FluidSubstitutionButton;

import appeng.client.gui.AEBaseGui;
import appeng.client.gui.implementations.GuiPatternTerm;
import appeng.client.gui.widgets.GuiImgButton;
import appeng.container.implementations.ContainerPatternTerm;

@Mixin(GuiPatternTerm.class)
public abstract class FluidPatternGuiMixin extends AEBaseGui {

    @Shadow(remap = false)
    @Final
    private ContainerPatternTerm container;
    @Shadow(remap = false)
    protected GuiImgButton substitutionsEnabledBtn;
    @Unique
    private FluidSubstitutionButton gtnr$fluidButton;

    protected FluidPatternGuiMixin(Container container) {
        super(container);
    }

    @Inject(method = "initGui", at = @At("RETURN"))
    private void gtnr$addFluidButton(CallbackInfo ci) {
        if (!container.getCraftingModeSupport() || !(container.getPatternTerminal() instanceof FluidSubstitutionToggle))
            return;
        gtnr$fluidButton = new FluidSubstitutionButton((FluidSubstitutionToggle) container);
        buttonList.add(gtnr$fluidButton);
        gtnr$positionFluidButton();
    }

    @Inject(method = "updateButtonVisibility", at = @At("RETURN"), remap = false)
    private void gtnr$refreshFluidButton(CallbackInfo ci) {
        if (gtnr$fluidButton != null) gtnr$positionFluidButton();
    }

    @Unique
    private void gtnr$positionFluidButton() {
        gtnr$fluidButton.xPosition = substitutionsEnabledBtn.xPosition - 10;
        gtnr$fluidButton.yPosition = substitutionsEnabledBtn.yPosition + 10;
        gtnr$fluidButton.visible = gtnr$fluidButton.enabled = container.isCraftingMode();
    }

    @Inject(method = "actionPerformed", at = @At("HEAD"), cancellable = true)
    private void gtnr$toggleFluidButton(GuiButton button, CallbackInfo ci) {
        if (gtnr$fluidButton != null && button == gtnr$fluidButton) {
            gtnr$fluidButton.toggle();
            ci.cancel();
        }
    }
}
