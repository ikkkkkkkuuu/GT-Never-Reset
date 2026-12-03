package com.xyp.gtnrlib.mixins.early.command;

import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.xyp.gtnrlib.client.command.GuiTextFieldExtras;
import com.xyp.gtnrlib.client.gui.command.CommandSuggestions;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Connects Brigadier suggestions to the vanilla chat screen. */
@Mixin(GuiChat.class)
@SideOnly(Side.CLIENT)
public class GuiChatMixin extends GuiScreen {

    @Shadow
    protected GuiTextField inputField;
    @Shadow
    private String defaultInputFieldText;
    @Unique
    private CommandSuggestions gtnrlib$commandSuggestions;
    @Unique
    private String gtnrlib$lastText = "";
    @Unique
    private int gtnrlib$lastCursor;

    @Inject(method = "initGui", at = @At("TAIL"))
    private void onInitGui(CallbackInfo ci) {
        this.gtnrlib$initializeCommandSuggestions();
    }

    @Unique
    private void gtnrlib$initializeCommandSuggestions() {
        ((GuiTextFieldExtras) this.inputField).gtnrlib$chatInput(true);
        CommandSuggestions.CommandSuggestionsConfig config = new CommandSuggestions.CommandSuggestionsConfig(
            false,
            false,
            1,
            10,
            true,
            -805306368);
        this.gtnrlib$commandSuggestions = new CommandSuggestions(
            this.mc,
            this,
            this.inputField,
            this.fontRendererObj,
            config,
            (lines, x, y) -> drawHoveringText(lines, x, y, this.fontRendererObj));
        this.gtnrlib$commandSuggestions.updateCommandInfo();
        this.gtnrlib$commandSuggestions.refreshCommands();
        gtnrlib$rememberInput();
    }

    @Inject(method = "handleMouseInput", at = @At("HEAD"), cancellable = true)
    private void onHandleMouseInput(CallbackInfo ci) {
        if (this.gtnrlib$commandSuggestions != null
            && this.gtnrlib$commandSuggestions.handleMouseScroll(Mouse.getEventDWheel())) {
            ci.cancel();
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void onMouseClicked(int mouseX, int mouseY, int mouseButton, CallbackInfo ci) {
        if (this.gtnrlib$commandSuggestions == null) return;
        gtnrlib$updateSuggestions();
        if (this.gtnrlib$commandSuggestions.handleMouseClick(mouseX, mouseY, mouseButton)) {
            gtnrlib$rememberInput();
            ci.cancel();
        }
    }

    @Inject(method = "drawScreen", at = @At("TAIL"))
    private void onDrawScreen(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        if (this.gtnrlib$commandSuggestions != null) {
            gtnrlib$updateSuggestions();
            this.gtnrlib$commandSuggestions.render(mouseX, mouseY);
        }
    }

    @Override
    public void handleKeyboardInput() {
        if (Keyboard.getEventKeyState() && this.gtnrlib$commandSuggestions != null) {
            gtnrlib$updateSuggestions();
            if (this.gtnrlib$commandSuggestions.handleKeyPress(Keyboard.getEventKey())) {
                gtnrlib$rememberInput();
                return;
            }
        }
        super.handleKeyboardInput();
    }

    @Unique
    private void gtnrlib$updateSuggestions() {
        String text = this.inputField.getText();
        int cursor = this.inputField.getCursorPosition();
        if (text.equals(this.gtnrlib$lastText) && cursor == this.gtnrlib$lastCursor) return;
        gtnrlib$rememberInput();
        this.gtnrlib$commandSuggestions.allowSuggestions(!text.equals(this.defaultInputFieldText));
        this.gtnrlib$commandSuggestions.updateCommandInfo();
    }

    @Unique
    private void gtnrlib$rememberInput() {
        this.gtnrlib$lastText = this.inputField.getText();
        this.gtnrlib$lastCursor = this.inputField.getCursorPosition();
    }
}
