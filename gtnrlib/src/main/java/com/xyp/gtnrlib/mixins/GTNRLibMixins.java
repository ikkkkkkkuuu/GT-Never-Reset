package com.xyp.gtnrlib.mixins;

import com.gtnewhorizon.gtnhmixins.builders.IMixins;
import com.gtnewhorizon.gtnhmixins.builders.MixinBuilder;
import com.xyp.gtnrlib.mod.ModList;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum GTNRLibMixins implements IMixins {

    FIRST_PERSON_ANIMATION(new MixinBuilder("Optional first-person pose application")
        .addClientMixins(
            "animation.ItemRendererMixin",
            "animation.LocalSwingMixin",
            "animation.OffhandSwingMixin",
            "animation.MinecraftAttackMixin",
            "animation.ItemBlockPlacementMixin")
        .setPhase(Phase.EARLY)),

    PROJECTOR_ARM(new MixinBuilder("Wrist projector player pose").addClientMixins("animation.ProjectorPlayerArmMixin")
        .setPhase(Phase.EARLY)),

    STRUCTURE_DEPLOYMENT(new MixinBuilder("Structure deployment camera shake")
        .addClientMixins("animation.StructureDeploymentCameraMixin")
        .setPhase(Phase.EARLY)),

    STRUCTURE_ROTATION(
        new MixinBuilder("Rotate selected world blocks").addClientMixins("animation.RotatingStructureMixin")
            .setPhase(Phase.EARLY)),

    TERRAIN_MASK(new MixinBuilder("Client terrain masks").addClientMixins("render.ChunkCacheBlockMaskMixin")
        .setPhase(Phase.EARLY)),

    TERRAIN_MASK_ANGELICA(
        new MixinBuilder("Client terrain masks for Angelica").addClientMixins("render.WorldSliceBlockMaskMixin")
            .setPhase(Phase.EARLY)
            .addRequiredMod(ModList.Angelica)),

    KEY_INPUT(new MixinBuilder("Key binding input access").addClientMixins("input.KeyBindingAccessor")
        .setPhase(Phase.EARLY)),

    ICON_TEXTURES(new MixinBuilder("Dynamic icon texture cleanup").addClientMixins("render.TextureManagerAccessor")
        .setPhase(Phase.EARLY)),

    COMMAND_TREE(new MixinBuilder("Chat command suggestions")
        .addClientMixins("command.GuiChatMixin", "command.GuiTextFieldMixin", "command.NetHandlerPlayClientMixin")
        .setPhase(Phase.EARLY)),

    TEXT_EFFECTS_COMMON(new MixinBuilder("Text effect formatting codes")
        .addClientMixins("texteffect.MixinEnumChatFormattingTextEffects")
        .setPhase(Phase.EARLY)),

    TEXT_EFFECTS_CLIENT(new MixinBuilder("Text effect rendering")
        .addClientMixins(
            "texteffect.MixinFontRendererTextEffects",
            "texteffect.MixinGuiNewChatTextEffects",
            "texteffect.MixinGuiTextFieldTextEffects")
        .setPhase(Phase.EARLY)),

    TEXT_EFFECTS_ANGELICA(new MixinBuilder("Optional Angelica text effect batching")
        .addClientMixins("texteffect.angelica.MixinFontBatchTextEffects")
        .setPhase(Phase.EARLY)
        .addRequiredMod(ModList.Angelica)),

    TEXT_EFFECTS_NEI(
        new MixinBuilder("Optional NEI text effect input").addClientMixins("texteffect.MixinNEIFormattedTextField")
            .setPhase(Phase.LATE)
            .addRequiredMod(ModList.NotEnoughItems)),

    TEXT_EFFECTS_IN_GAME_INFO(new MixinBuilder("Optional InGame Info XML text effects")
        .addClientMixins("ingameinfo.InGameInfoValueMixin", "ingameinfo.InGameInfoTextMixin")
        .setPhase(Phase.LATE)
        .addRequiredMod(ModList.InGameInfoXML)),

    TINKERS_CROSSBOW(new MixinBuilder("First-person crossbow")
        .addClientMixins("tconstruct.CrossbowFireMixin", "tconstruct.CrossbowAmmoAccess")
        .setPhase(Phase.LATE)
        .addRequiredMod(ModList.TinkersConstruct)),

    YSMU_FIRST_PERSON_ARMS(
        new MixinBuilder("First-person Yes Steve Model arms").addClientMixins("ysmu.FirstPersonHandRendererMixin")
            .setPhase(Phase.LATE)
            .addRequiredMod(ModList.YesSteveModelUnofficial)),

    THAUMCRAFT_WAND(new MixinBuilder("First-person wand handle").addClientMixins("thaumcraft.WandHandleMixin")
        .setPhase(Phase.LATE)
        .addRequiredMod(ModList.Thaumcraft));

    private final MixinBuilder builder;
}
