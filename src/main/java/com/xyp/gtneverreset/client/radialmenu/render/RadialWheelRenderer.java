package com.xyp.gtneverreset.client.radialmenu.render;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

import com.xyp.gtneverreset.client.gui.radialmenu.RadialMenuGui.RadialWheelAnimator;
import com.xyp.gtneverreset.client.gui.radialmenu.RadialMenuGui.RadialWheelRing;
import com.xyp.gtneverreset.client.radialmenu.MenuNode;
import com.xyp.gtneverreset.client.radialmenu.profile.ProfileManager;
import com.xyp.gtneverreset.config.ClientConfig;
import com.xyp.gtneverreset.utils.enums.SlotPlate;
import com.xyp.gtnrlib.client.fx.screen.FxShapes;
import com.xyp.gtnrlib.gui.wheel.RadialGeometry;
import com.xyp.gtnrlib.gui.wheel.RevealAnimation;
import com.xyp.gtnrlib.gui.wheel.StyleResolver;
import com.xyp.gtnrlib.gui.wheel.WheelColors;
import com.xyp.gtnrlib.utils.Colors;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class RadialWheelRenderer {

    private static final int MIN_TEXT_ALPHA = 12;

    private static final double REF_OUTER_RADIUS = 146.0;

    private static final double REF_CORNER_RADIUS = 9.0;

    private static final double HUB_GAP = 4.0;

    private static final float HOVER_TINT = 0.50F;

    private static final float GLOW_STRENGTH = 0.45F;

    private static final float GLINT_INTENSITY = 0.50F;

    private static final int EDIT_ACCENT_RGB = 0xF5B544;

    private static final int SCRIPT_ACCENT_RGB = 0x56C2F0;

    private static final int TEXT_PRIMARY = 0xFFF4F7FC;

    private static final int TEXT_SECONDARY = 0xFFA2ACB9;

    private static final int TEXT_MUTED = 0xFF727C8E;

    private static final int TEXT_EDIT = 0xFFF9CD70;

    private static final int TEXT_SCRIPT = 0xFF81DCFA;

    private static final int CORNER_SEGMENTS = 6;
    private static final Map<RadialWheelAnimator, CachedPetal[]> PETALS = new WeakHashMap<>();

    private static final ResourceLocation INVENTORY = new ResourceLocation("textures/gui/container/inventory.png");

    private static final ResourceLocation WIDGETS = new ResourceLocation("textures/gui/widgets.png");

    public static WheelColors colorsFor(MenuNode menu, boolean editMode) {
        WheelColors resolved = StyleResolver
            .resolve(ClientConfig.radialMenu.colors.defaultColors(), ProfileManager.active().style, menu.style);

        if (!editMode) {
            return resolved;
        }

        return new WheelColors(
            resolved.ring,
            Colors.blendRgb(resolved.highlight, EDIT_ACCENT_RGB, 0.45F),
            resolved.border,
            Colors.blendRgb(resolved.highlightBorder, EDIT_ACCENT_RGB, 0.55F),
            resolved.background,
            resolved.icon);
    }

    public static void drawRing(RadialWheelRing ring, WheelColors colors, int centerX, int centerY, int hoveredSlot,
        RadialWheelAnimator animator, boolean editMode, Set<MenuNode> expanded, int blurTexture) {
        MenuNode menu = ring.menu;
        int slotCount = ring.slotCount;
        if (slotCount <= 0) {
            return;
        }
        CachedPetal[] petals = PETALS.get(animator);
        if (petals == null || petals.length != slotCount) {
            petals = new CachedPetal[slotCount];
            PETALS.put(animator, petals);
        }

        boolean grows = ClientConfig.radialMenu.animation.revealAnimation != RevealAnimation.FADE;
        double rootOuter = ClientConfig.radialMenu.wheel.outerRadius;
        double radiusScale = Math.max(0.45, rootOuter / REF_OUTER_RADIUS);
        double visualGap = ClientConfig.radialMenu.wheel.sectorGap;
        double cornerR = REF_CORNER_RADIUS * radiusScale;
        int border = ClientConfig.radialMenu.wheel.drawOutline ? colors.border : transparent(colors.highlightBorder);
        int highlightBorder = ClientConfig.radialMenu.wheel.drawHighlightOutline ? colors.highlightBorder : 0;
        boolean softGlowIcons = ClientConfig.radialMenu.wheel.slotPlate == null
            || ClientConfig.radialMenu.wheel.slotPlate == SlotPlate.NONE;

        int accentRgb = colors.highlight & 0x00FFFFFF;
        int accentBrightRgb = Colors.mixWhite(accentRgb, 0.42F);

        double[] screenSize = scaledScreenSize();
        double span = ring.slotSpan();

        GL11.glPushMatrix();
        FxShapes.prepareState();

        for (int slot = 0; slot < slotCount; slot++) {
            float reveal = animator.reveal(slot, slotCount);
            if (reveal <= 0.01F) {
                continue;
            }
            float hover = animator.hover(slot);
            MenuNode child = menu.childAt(slot);
            boolean filled = child != null;
            boolean isExpanded = filled && expanded != null && expanded.contains(child);

            double push = animator.push(slot) * (filled ? 1.0 : 0.45);
            double rIn = sectorRadius(ring.inner, reveal, grows, push);
            double rOut = sectorRadius(ring.outer, reveal, grows, push);
            double start = ring.slotStart(slot);
            double end = start + span;
            double midAngle = start + span * 0.5;
            double midR = (rIn + rOut) * 0.5;
            int surface = Colors.scaleAlpha(lerpArgb(colors.ring, colors.highlight, hover), reveal);

            if (!filled && !editMode) {
                drawEmptyDot(
                    centerX,
                    centerY,
                    midAngle,
                    midR,
                    accentRgb,
                    accentBrightRgb,
                    hover,
                    (surface >>> 24) / 255F);
                continue;
            }

            CachedPetal previous = petals[slot];
            if (previous == null || !previous.matches(centerX, centerY, rIn, rOut, start, end, visualGap, cornerR)) {
                petals[slot] = new CachedPetal(
                    centerX,
                    centerY,
                    rIn,
                    rOut,
                    start,
                    end,
                    visualGap,
                    cornerR,
                    PetalMesh.build(centerX, centerY, rIn, rOut, start, end, visualGap, cornerR));
            }
            PetalMesh mesh = petals[slot].mesh;
            if (mesh == null) {
                continue;
            }
            int outline = (highlightBorder >>> 24) == 0 ? border : lerpArgb(border, highlightBorder, hover);
            outline = Colors.scaleAlpha(outline, reveal);

            if (filled) {
                drawFilledPetal(
                    mesh,
                    centerX,
                    centerY,
                    rIn,
                    rOut,
                    start,
                    end,
                    visualGap,
                    colors.ring,
                    colors.highlight,
                    surface >>> 24,
                    accentBrightRgb,
                    hover,
                    reveal,
                    outline,
                    highlightBorder,
                    child.isCategory(),
                    isExpanded,
                    blurTexture,
                    screenSize[0],
                    screenSize[1]);

                if (softGlowIcons && hover > 0.02F && arrived(animator, slot, slotCount)) {
                    double gx = centerX + RadialGeometry.offsetX(midAngle, midR);
                    double gy = centerY + RadialGeometry.offsetY(midAngle, midR);
                    float glowR = Math.max(12.0F, ClientConfig.radialMenu.wheel.effectiveIconSize() * 0.95F);
                    FxShapes.glow(
                        (float) gx,
                        (float) gy,
                        glowR,
                        Colors.withAlpha(
                            accentBrightRgb,
                            Math.round((colors.highlight >>> 24) * 0.34F * hover * reveal)));
                }
            } else {
                drawEditEmptyPetal(
                    mesh,
                    centerX,
                    centerY,
                    midAngle,
                    midR,
                    surface,
                    accentBrightRgb,
                    outline,
                    hover,
                    reveal,
                    !menu.isBuiltIn(),
                    blurTexture,
                    screenSize[0],
                    screenSize[1]);
            }
        }

        restoreStateFromFx();
        GL11.glPopMatrix();

        drawPlates(ring, centerX, centerY, hoveredSlot, grows, animator);
        drawIcons(ring, centerX, centerY, grows, animator);
    }

    public static void drawCenterHub(MenuNode rootMenu, MenuNode hovered, int focusSlot, WheelColors colors,
        int centerX, int centerY, float reveal, float hoveredWeight, double pointerArcAngle, float pointerArcAlpha,
        boolean editMode, boolean canEdit, boolean canGoBack, String profileName, int blurTexture) {
        if (reveal <= 0.02F) {
            return;
        }

        double innerRadius = ClientConfig.radialMenu.wheel.effectiveInnerRadius();
        double maxRadius = innerRadius - HUB_GAP;
        double scale = 0.86 + 0.14 * reveal;
        double radius = maxRadius * scale;

        boolean centerEditFocus = canEdit && focusSlot == RadialGeometry.NO_SLOT;
        boolean emptySlotFocus = canEdit && focusSlot != RadialGeometry.NO_SLOT && hovered == null;

        int surfaceRgb = colors.ring & 0x00FFFFFF;
        float surfaceAlpha = (colors.ring >>> 24) / 255F * reveal;
        int accentRgb = editMode ? EDIT_ACCENT_RGB : (colors.highlight & 0x00FFFFFF);
        int accentBrightRgb = Colors.mixWhite(accentRgb, 0.42F);

        double[] screenSize = scaledScreenSize();

        if (radius >= 6.0) {
            GL11.glPushMatrix();
            FxShapes.prepareState();

            if (blurTexture >= 0 && surfaceAlpha > 0) {
                drawBlurredDisc(centerX, centerY, radius, blurTexture, screenSize[0], screenSize[1], surfaceAlpha);
            }

            int centerArgb = Colors.withAlpha(Colors.scaleRgb(surfaceRgb, 1.15F), Math.round(255 * surfaceAlpha));
            int edgeArgb = Colors.withAlpha(Colors.scaleRgb(surfaceRgb, 0.78F), Math.round(255 * surfaceAlpha));
            fillDiscGradient(centerX, centerY, radius, centerArgb, edgeArgb);

            float coreGlowStrength = centerEditFocus ? 0.45F : hoveredWeight * 0.35F;
            if (coreGlowStrength > 0.02F) {
                FxShapes.glow(
                    centerX,
                    centerY,
                    (float) (radius * 0.92),
                    Colors.withAlpha(accentRgb, Math.round(255 * coreGlowStrength * surfaceAlpha)));
            }

            if (radius >= 14.0) {
                int sheenPeak = Colors.withAlpha(0xF5FAFF, Math.round(255 * 0.14F * GLINT_INTENSITY * surfaceAlpha));
                arcBandDouble(centerX, centerY, radius * 0.46, radius - 0.6, -54.0, 54.0, 0x00F5FAFF, sheenPeak);
            }

            int rimColor;
            if (centerEditFocus) {
                rimColor = Colors.withAlpha(accentBrightRgb, Math.round(255 * 0.85F * reveal));
            } else {
                int idleRim = Colors.withAlpha(0xDEEAF9, Math.round(255 * 0.28F));
                int activeRim = Colors.withAlpha(accentBrightRgb, Math.round(255 * 0.78F));
                rimColor = Colors.fadeAlpha(lerpArgb(idleRim, activeRim, hoveredWeight), reveal);
            }
            FxShapes.ring(centerX, centerY, (float) Math.max(1.0, radius - 1.35), (float) radius, rimColor);

            if (radius >= 16.0) {
                double innerTrack = radius - 3.2;
                FxShapes.ring(
                    centerX,
                    centerY,
                    (float) Math.max(1.0, innerTrack - 0.75),
                    (float) innerTrack,
                    Colors.withAlpha(0xDCE8FA, Math.round(255 * 0.16F * reveal)));

                int tickColor = Colors.withAlpha(0xD7E4F8, Math.round(255 * 0.26F * reveal));
                double tickOuter = innerTrack - 1.0;
                for (int i = 0; i < 24; i++) {
                    double a = i * 15.0;
                    double tLen = (i % 6 == 0) ? 2.6 : 1.4;
                    if (tickOuter - tLen > 4.0) {
                        drawRadialTick(centerX, centerY, a, tickOuter - tLen, tickOuter, 0.75, tickColor);
                    }
                }
            }

            if (!Double.isNaN(pointerArcAngle) && pointerArcAlpha > 0.02F) {
                float pa = pointerArcAlpha * reveal;
                drawTaperedArc(
                    centerX,
                    centerY,
                    Math.max(1.0, radius - 1.4),
                    radius + 0.8,
                    pointerArcAngle,
                    42.0,
                    Colors.withAlpha(accentBrightRgb, Math.round(255 * 0.95F * pa)));
                drawTaperedArc(
                    centerX,
                    centerY,
                    radius - 0.4,
                    radius + 3.2,
                    pointerArcAngle,
                    36.0,
                    Colors.withAlpha(accentRgb, Math.round(255 * 0.35F * GLOW_STRENGTH * pa)));
            }

            restoreStateFromFx();
            GL11.glPopMatrix();
        }

        int textAlpha = Math.round(255 * reveal);
        boolean labelBelowHeader = maxRadius < 14.0;
        if (textAlpha < MIN_TEXT_ALPHA || (!labelBelowHeader && radius < 14.0)) {
            return;
        }

        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        int labelY = labelBelowHeader ? HeaderLayout.TOP + HeaderLayout.HEIGHT + font.FONT_HEIGHT + 9 : centerY;
        int wrapWidth = labelBelowHeader ? Math.max(1, (int) screenSize[0] - 12) : (int) Math.floor(radius * 1.62);

        if (centerEditFocus) {
            // #tr gtnr.radialmenu.wheel.menu_settings
            // # Menu settings
            // # zh_CN 菜单设置
            String settingsLabel = I18n.format("gtnr.radialmenu.wheel.menu_settings");
            drawHubEditSettings(font, centerX, labelY, radius, wrapWidth, settingsLabel, reveal);
            return;
        }

        if (emptySlotFocus) {
            // #tr gtnr.radialmenu.wheel.add_slot
            // # Add slot
            // # zh_CN 添加槽位
            String addLabel = I18n.format("gtnr.radialmenu.wheel.add_slot");
            drawHubCenteredText(font, centerX, labelY, wrapWidth, addLabel, Colors.withAlpha(TEXT_EDIT, textAlpha), 2);
            return;
        }

        if (hovered != null) {
            drawHubHoveredSlot(font, centerX, labelY, radius, wrapWidth, hovered, canEdit, labelBelowHeader, reveal);
            return;
        }

        String idleTitle = rootMenu != null && rootMenu.title != null && !rootMenu.title.isEmpty() ? rootMenu.title
            : profileName;
        if (idleTitle == null || idleTitle.isEmpty()) {
            return;
        }
        if (canGoBack && (radius >= 22.0 || labelBelowHeader)) {
            // #tr gtnr.radialmenu.wheel.back_hint
            // # Right-click back
            // # zh_CN 右键返回
            String backHint = I18n.format("gtnr.radialmenu.wheel.back_hint");
            drawHubTitleAndSub(
                font,
                centerX,
                labelY,
                wrapWidth,
                idleTitle,
                Colors.withAlpha(TEXT_PRIMARY, Math.round(0xEC * reveal)),
                backHint,
                Colors.withAlpha(TEXT_MUTED, Math.round(0xDC * reveal)),
                labelBelowHeader);
        } else {
            drawHubCenteredText(
                font,
                centerX,
                labelY,
                wrapWidth,
                idleTitle,
                Colors.withAlpha(TEXT_SECONDARY, Math.round(0xE8 * reveal)),
                2);
        }
    }

    public static final class HeaderLayout {

        private static final String SEPARATOR = " \u203A ";
        private static final int TOP = 9;
        private static final int HEIGHT = 19;
        private static final int PAD_X = 11;
        private static final int DOT_SIZE = 4;
        private static final int DOT_GAP = 6;
        private final String rootLabel;
        private final List<String> path;
        private final String badgeText;
        private final int badgeWidth;
        private final int separatorWidth;
        private final int width;
        public final float left;
        public final float right;

        public HeaderLayout(int screenWidth, String profileName, List<String> segments, boolean editMode,
            boolean scripted) {
            FontRenderer font = Minecraft.getMinecraft().fontRenderer;
            rootLabel = profileName == null ? "" : profileName;
            path = segments;
            if (editMode) {
                // #tr gtnr.radialmenu.wheel.editing
                // # EDIT
                // # zh_CN 编辑中
                badgeText = I18n.format("gtnr.radialmenu.wheel.editing");
            } else if (scripted) {
                // #tr gtnr.radialmenu.wheel.scripted
                // # SCRIPT
                // # zh_CN 脚本
                badgeText = I18n.format("gtnr.radialmenu.wheel.scripted");
            } else {
                badgeText = null;
            }
            badgeWidth = badgeText == null ? 0 : font.getStringWidth(badgeText) + 10;
            separatorWidth = font.getStringWidth(SEPARATOR);
            int contentWidth = DOT_SIZE + DOT_GAP + font.getStringWidth(rootLabel);
            for (int i = 0; i < path.size(); i++) {
                if (!rootLabel.isEmpty() || i > 0) contentWidth += separatorWidth;
                contentWidth += font.getStringWidth(path.get(i));
            }
            if (badgeText != null) contentWidth += 7 + badgeWidth;
            width = Math.max(50, contentWidth + PAD_X * 2);
            left = (screenWidth - width) * 0.5F;
            right = left + width;
        }
    }

    public static void drawHeader(HeaderLayout header, WheelColors colors, boolean editMode, boolean scripted,
        float reveal, int blurTexture) {
        if (reveal <= 0.02F) {
            return;
        }

        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        String rootLabel = header.rootLabel;
        List<String> path = header.path;
        String badgeText = header.badgeText;
        int badgeBg = 0;
        int badgeBorder = 0;
        int badgeFg = 0;
        if (editMode) {
            badgeBg = Colors.withAlpha(EDIT_ACCENT_RGB, Math.round(255 * 0.24F * reveal));
            badgeBorder = Colors.withAlpha(Colors.mixWhite(EDIT_ACCENT_RGB, 0.35F), Math.round(255 * 0.55F * reveal));
            badgeFg = TEXT_EDIT;
        } else if (scripted) {
            badgeBg = Colors.withAlpha(SCRIPT_ACCENT_RGB, Math.round(255 * 0.24F * reveal));
            badgeBorder = Colors.withAlpha(Colors.mixWhite(SCRIPT_ACCENT_RGB, 0.35F), Math.round(255 * 0.55F * reveal));
            badgeFg = TEXT_SCRIPT;
        }

        boolean hasRoot = !rootLabel.isEmpty();
        int badgeWidth = header.badgeWidth;
        int pillHeight = HeaderLayout.HEIGHT;
        double pillLeft = header.left;
        double pillTop = HeaderLayout.TOP - (1.0 - reveal) * 3.0;
        double pillRight = header.right;
        double pillBottom = pillTop + pillHeight;
        double pillRadius = pillHeight * 0.5;

        int surfaceRgb = colors.ring & 0x00FFFFFF;
        float surfaceAlpha = (colors.ring >>> 24) / 255F * reveal;
        int accentRgb = editMode ? EDIT_ACCENT_RGB : scripted ? SCRIPT_ACCENT_RGB : (colors.highlight & 0x00FFFFFF);
        int accentBrightRgb = Colors.mixWhite(accentRgb, 0.42F);

        int pillBg = Colors.withAlpha(surfaceRgb, Math.round(255 * surfaceAlpha));
        int pillBorder = editMode ? Colors.withAlpha(accentBrightRgb, Math.round(255 * 0.65F * reveal))
            : scripted ? Colors.withAlpha(accentBrightRgb, Math.round(255 * 0.65F * reveal))
                : Colors.withAlpha(0xDEEAF9, Math.round(255 * 0.24F * reveal));

        double[] screenSize = scaledScreenSize();

        GL11.glPushMatrix();
        FxShapes.prepareState();

        if (blurTexture >= 0 && surfaceAlpha > 0) {
            drawBlurredRoundedRect(
                pillLeft,
                pillTop,
                pillRight,
                pillBottom,
                pillRadius,
                blurTexture,
                screenSize[0],
                screenSize[1],
                surfaceAlpha);
        }

        fillRoundedRect(pillLeft, pillTop, pillRight, pillBottom, pillRadius, pillBg);
        outlineRoundedRect(pillLeft, pillTop, pillRight, pillBottom, pillRadius, 0.95, pillBorder);

        double pillCenterX = (pillLeft + pillRight) * 0.5;
        double pillMidY = (pillTop + pillBottom) * 0.5;
        double glowHalf = Math.max(10.0, (header.width - pillHeight) * 0.45);
        drawHorizontalGlowLine(
            pillCenterX - glowHalf,
            pillCenterX + glowHalf,
            pillBottom - 1.3,
            1.2,
            Colors.withAlpha(accentBrightRgb, Math.round(255 * 0.85F * reveal)));

        double dotCenterX = pillLeft + HeaderLayout.PAD_X + HeaderLayout.DOT_SIZE * 0.5;
        FxShapes.glow(
            (float) dotCenterX,
            (float) pillMidY,
            5.0F,
            Colors.withAlpha(accentBrightRgb, Math.round(255 * 0.70F * reveal)));
        FxShapes.disc(
            (float) dotCenterX,
            (float) pillMidY,
            1.8F,
            Colors.withAlpha(accentBrightRgb, Math.round(255 * reveal)));

        double badgeLeft = pillRight - HeaderLayout.PAD_X - badgeWidth;
        double badgeTop = pillTop + 3.5;
        double badgeBottom = pillBottom - 3.5;
        if (badgeText != null) {
            double badgeRadius = (badgeBottom - badgeTop) * 0.5;
            fillRoundedRect(badgeLeft, badgeTop, badgeLeft + badgeWidth, badgeBottom, badgeRadius, badgeBg);
            outlineRoundedRect(
                badgeLeft,
                badgeTop,
                badgeLeft + badgeWidth,
                badgeBottom,
                badgeRadius,
                0.85,
                badgeBorder);
        }

        restoreStateFromFx();
        GL11.glPopMatrix();

        int textAlpha = Math.round(255 * reveal);
        if (textAlpha < MIN_TEXT_ALPHA) {
            return;
        }

        int cursorX = (int) Math.round(pillLeft + HeaderLayout.PAD_X + HeaderLayout.DOT_SIZE + HeaderLayout.DOT_GAP);
        int textY = (int) Math.round(pillTop + (pillHeight - font.FONT_HEIGHT) * 0.5 + 0.5);

        if (hasRoot) {
            int rootColor = Colors.withAlpha(path.isEmpty() ? TEXT_PRIMARY : TEXT_SECONDARY, textAlpha);
            font.drawStringWithShadow(rootLabel, cursorX, textY, rootColor);
            cursorX += font.getStringWidth(rootLabel);
        }

        int sepColor = Colors.withAlpha(TEXT_MUTED, textAlpha);
        for (int i = 0; i < path.size(); i++) {
            if (hasRoot || i > 0) {
                font.drawString(HeaderLayout.SEPARATOR, cursorX, textY, sepColor);
                cursorX += header.separatorWidth;
            }
            boolean isCurrent = i == path.size() - 1;
            int segColor = Colors.withAlpha(isCurrent ? TEXT_PRIMARY : TEXT_SECONDARY, textAlpha);
            String segment = path.get(i);
            font.drawStringWithShadow(segment, cursorX, textY, segColor);
            cursorX += font.getStringWidth(segment);
        }

        if (badgeText != null) {
            int badgeTextX = (int) Math.round(badgeLeft + (badgeWidth - font.getStringWidth(badgeText)) * 0.5);
            font.drawStringWithShadow(badgeText, badgeTextX, textY, Colors.withAlpha(badgeFg, textAlpha));
        }
    }

    private static void drawEmptyDot(int centerX, int centerY, double midAngle, double midR, int accentRgb,
        int accentBrightRgb, float hover, float reveal) {
        double px = centerX + RadialGeometry.offsetX(midAngle, midR);
        double py = centerY + RadialGeometry.offsetY(midAngle, midR);
        float dotR = 1.8F + 1.0F * hover;
        int dotRgb = hover > 0.05F ? Colors.lerpRgb(0xCDD9EE, accentBrightRgb, hover) : 0xCDD9EE;
        int dotColor = Colors.withAlpha(dotRgb, Math.round(255 * (0.28F + 0.52F * hover) * reveal));
        FxShapes.disc((float) px, (float) py, dotR, dotColor);

        if (hover > 0.05F) {
            float haloR = dotR + 3.6F * hover;
            FxShapes.ring(
                (float) px,
                (float) py,
                Math.max(0.5F, haloR - 0.85F),
                haloR,
                Colors.withAlpha(accentRgb, Math.round(255 * 0.35F * hover * reveal)));
        }
    }

    private static void drawFilledPetal(PetalMesh mesh, int centerX, int centerY, double rIn, double rOut,
        double startDeg, double endDeg, double gapPx, int ringArgb, int highlightArgb, int alpha, int accentBrightRgb,
        float hover, float reveal, int outline, int highlightBorder, boolean isCategory, boolean isExpanded,
        int blurTexture, double scaledW, double scaledH) {
        if (hover > 0.02F && (highlightBorder >>> 24) != 0) {
            int bloomColor = Colors.scaleAlpha(highlightBorder, 0.52F * GLOW_STRENGTH * hover * reveal);
            drawLoopBloom(mesh, 6.5 * GLOW_STRENGTH + 2.0, bloomColor);
        }

        if (blurTexture >= 0 && alpha > 0) {
            mesh.drawBlurred(blurTexture, scaledW, scaledH, alpha / 255F);
        }
        int baseRgb = ringArgb & 0x00FFFFFF;
        int highlightRgb = highlightArgb & 0x00FFFFFF;
        int idleInRgb = Colors.scaleRgb(baseRgb, 0.86F);
        int idleOutRgb = Colors.scaleRgb(baseRgb, 1.16F);
        int activeInRgb = (ringArgb >>> 24) == 0 ? Colors.scaleRgb(highlightRgb, 0.86F)
            : Colors.lerpRgb(baseRgb, highlightRgb, HOVER_TINT * 0.55F);
        int activeOutRgb = (ringArgb >>> 24) == 0 ? Colors.scaleRgb(highlightRgb, 1.16F)
            : Colors.lerpRgb(Colors.scaleRgb(baseRgb, 1.15F), highlightRgb, HOVER_TINT * 1.15F);
        int innerArgb = Colors.withAlpha(Colors.lerpRgb(idleInRgb, activeInRgb, hover), alpha);
        int outerArgb = Colors.withAlpha(Colors.lerpRgb(idleOutRgb, activeOutRgb, hover), alpha);

        mesh.drawRadialGradient(centerX, centerY, rIn, rOut, innerArgb, outerArgb);

        double insetOut = inset(rOut, gapPx, endDeg - startDeg);
        double cornerAngleOut = Math.toDegrees(mesh.effectiveCornerR / Math.max(1.0, rOut));
        double arcFrom = startDeg + insetOut + cornerAngleOut;
        double arcTo = endDeg - insetOut - cornerAngleOut;

        if (arcTo > arcFrom + 1.0) {
            int sheenColor = Colors.withAlpha(0xF0F7FF, Math.round(alpha * (0.08F + 0.16F * hover) * GLINT_INTENSITY));
            arcBandDouble(centerX, centerY, Math.max(rIn, rOut - 5.5), rOut, arcFrom, arcTo, 0x00F0F7FF, sheenColor);
        }

        drawPetalOutline(mesh, outline, outerArgb);

        if ((highlightBorder >>> 24) != 0 && hover > 0.02F && arcTo > arcFrom + 1.0) {
            double mid = (arcFrom + arcTo) * 0.5;
            double usable = (arcTo - arcFrom) * 0.88;
            double accentThickness = Math.max(1.8, ClientConfig.radialMenu.wheel.borderWidth + 0.8);
            drawTaperedArc(
                centerX,
                centerY,
                Math.max(rIn, rOut - accentThickness),
                rOut,
                mid,
                usable,
                Colors.scaleAlpha(highlightBorder, hover * reveal));
        }

        if (isCategory) {
            double available = Math.max(0.0, arcTo - arcFrom);
            if (available > 3.0) {
                double markerSpan = Math.min(13.0, available * 0.34);
                double mid = (arcFrom + arcTo) * 0.5;
                int markerRgb = isExpanded ? accentBrightRgb : Colors.lerpRgb(0xE2ECFC, accentBrightRgb, hover);
                float markerAlpha = (isExpanded ? 0.95F : (0.45F + 0.50F * hover)) * reveal;
                drawTaperedArc(
                    centerX,
                    centerY,
                    Math.max(rIn, rOut - 5.0),
                    Math.max(rIn, rOut - 3.4),
                    mid,
                    markerSpan,
                    Colors.withAlpha(markerRgb, Math.round(255 * markerAlpha)));
            }
        }
    }

    private static void drawEditEmptyPetal(PetalMesh mesh, int centerX, int centerY, double midAngle, double midR,
        int surface, int accentBrightRgb, int outline, float hover, float reveal, boolean showPlus, int blurTexture,
        double scaledW, double scaledH) {
        int fill = Colors.scaleAlpha(surface, 0.35F + 0.25F * hover);
        if (blurTexture >= 0 && (fill >>> 24) != 0) {
            mesh.drawBlurred(blurTexture, scaledW, scaledH, (fill >>> 24) / 255F);
        }
        mesh.drawRadialGradient(centerX, centerY, 0.0, 1.0, fill, fill);
        drawPetalOutline(mesh, outline, fill);

        if (showPlus) {
            double cx = centerX + RadialGeometry.offsetX(midAngle, midR);
            double cy = centerY + RadialGeometry.offsetY(midAngle, midR);
            int plusRgb = Colors.lerpRgb(0xB4C0D2, accentBrightRgb, hover);
            int plusColor = Colors.withAlpha(plusRgb, Math.round(255 * (0.65F + 0.35F * hover) * reveal));
            double arm = 3.8 + 0.8 * hover;
            double halfThick = 0.65;
            fillQuad(cx - arm, cy - halfThick, cx + arm, cy + halfThick, plusColor);
            fillQuad(cx - halfThick, cy - arm, cx + halfThick, cy + arm, plusColor);
        }
    }

    private static void drawHubHoveredSlot(FontRenderer font, int centerX, int centerY, double radius, int wrapWidth,
        MenuNode hovered, boolean canEdit, boolean labelBelowHeader, float reveal) {
        int textAlpha = Math.round(255 * reveal);
        String title = hovered.title == null ? "" : hovered.title;
        boolean showIcon = hovered.icon != null && radius >= 22.0;
        int iconSize = radius >= 34.0 ? 14 : 12;

        String sub = null;
        int subColor = Colors.withAlpha(TEXT_MUTED, Math.round(0xDD * reveal));
        if (canEdit) {
            // #tr gtnr.radialmenu.wheel.edit_slot_hint
            // # Click to edit
            // # zh_CN 点击编辑
            sub = I18n.format("gtnr.radialmenu.wheel.edit_slot_hint");
            subColor = Colors.withAlpha(TEXT_EDIT, Math.round(0xE8 * reveal));
        } else if (hovered.isCategory() && (radius >= 26.0 || labelBelowHeader)) {
            // #tr gtnr.radialmenu.wheel.submenu_hint
            // # Submenu
            // # zh_CN 子菜单
            sub = I18n.format("gtnr.radialmenu.wheel.submenu_hint");
            subColor = Colors.withAlpha(TEXT_SECONDARY, Math.round(0xCC * reveal));
        }

        List<String> lines = title.isEmpty() ? Collections.<String>emptyList() : wrapText(font, title, wrapWidth, 2);
        int textHeight = lines.size() * font.FONT_HEIGHT;
        int subHeight = sub != null && (radius >= 28.0 || labelBelowHeader) ? 7 : 0;
        int iconBlock = showIcon ? iconSize + (lines.isEmpty() ? 0 : 3) : 0;
        int totalHeight = iconBlock + textHeight + (subHeight > 0 ? subHeight + 2 : 0);

        int y = centerY - totalHeight / 2;
        if (showIcon) {
            IconRenderer.draw(hovered.icon, centerX - iconSize / 2, y, iconSize);
            y += iconSize + 3;
        }

        int titleColor = Colors.withAlpha(TEXT_PRIMARY, textAlpha);
        for (String line : lines) {
            font.drawStringWithShadow(line, centerX - font.getStringWidth(line) / 2, y, titleColor);
            y += font.FONT_HEIGHT;
        }

        if (subHeight > 0) {
            drawScaledCenteredText(font, sub, centerX, y + 2, 0.75F, subColor, labelBelowHeader);
        }
    }

    private static void drawHubEditSettings(FontRenderer font, int centerX, int centerY, double radius, int wrapWidth,
        String label, float reveal) {
        int textAlpha = Math.round(255 * reveal);
        List<String> lines = wrapText(font, label, wrapWidth, 2);
        int textHeight = lines.size() * font.FONT_HEIGHT;
        boolean showDot = radius >= 22.0;
        int totalHeight = textHeight + (showDot ? 8 : 0);
        int y = centerY - totalHeight / 2;

        if (showDot) {
            GL11.glPushMatrix();
            FxShapes.prepareState();
            FxShapes.glow(centerX, y + 2.5F, 5.5F, Colors.withAlpha(EDIT_ACCENT_RGB, Math.round(0x66 * reveal)));
            FxShapes.disc(centerX, y + 2.5F, 2.0F, Colors.withAlpha(EDIT_ACCENT_RGB, Math.round(0xF5 * reveal)));
            restoreStateFromFx();
            GL11.glPopMatrix();
            y += 8;
        }

        int color = Colors.withAlpha(TEXT_EDIT, textAlpha);
        for (String line : lines) {
            font.drawStringWithShadow(line, centerX - font.getStringWidth(line) / 2, y, color);
            y += font.FONT_HEIGHT;
        }
    }

    private static void drawHubTitleAndSub(FontRenderer font, int centerX, int centerY, int wrapWidth, String title,
        int titleColor, String sub, int subColor, boolean labelBelowHeader) {
        List<String> lines = wrapText(font, title, wrapWidth, 2);
        int textHeight = lines.size() * font.FONT_HEIGHT;
        int totalHeight = textHeight + 9;
        int y = centerY - totalHeight / 2;
        for (String line : lines) {
            font.drawStringWithShadow(line, centerX - font.getStringWidth(line) / 2, y, titleColor);
            y += font.FONT_HEIGHT;
        }
        drawScaledCenteredText(font, sub, centerX, y + 2, 0.75F, subColor, labelBelowHeader);
    }

    private static void drawHubCenteredText(FontRenderer font, int centerX, int centerY, int wrapWidth, String text,
        int color, int maxLines) {
        List<String> lines = wrapText(font, text, wrapWidth, maxLines);
        int top = centerY - lines.size() * font.FONT_HEIGHT / 2;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            font.drawStringWithShadow(line, centerX - font.getStringWidth(line) / 2, top + i * font.FONT_HEIGHT, color);
        }
    }

    private static void drawScaledCenteredText(FontRenderer font, String text, int centerX, int y, float scale,
        int color, boolean shadow) {
        if (text == null || text.isEmpty() || ((color >>> 24) & 0xFF) < MIN_TEXT_ALPHA) {
            return;
        }
        GL11.glPushMatrix();
        GL11.glTranslatef(centerX, y, 0.0F);
        GL11.glScalef(scale, scale, 1.0F);
        font.drawString(text, -font.getStringWidth(text) / 2, 0, color, shadow);
        GL11.glPopMatrix();
    }

    private static void beginBlurredTexture(int blurTexture) {
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, blurTexture);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL13.GL_COMBINE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_COMBINE_RGB, GL11.GL_MODULATE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE0_RGB, GL11.GL_TEXTURE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE1_RGB, GL13.GL_PRIMARY_COLOR);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_COMBINE_ALPHA, GL11.GL_REPLACE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE0_ALPHA, GL13.GL_PRIMARY_COLOR);
    }

    private static void endBlurredTexture() {
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL11.GL_MODULATE);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
    }

    private static void drawBlurredDisc(double cx, double cy, double radius, int blurTexture, double scaledW,
        double scaledH, float alpha) {
        int segments = 48;
        beginBlurredTexture(blurTexture);
        int argb = Colors.withAlpha(0xFFFFFF, Math.round(255 * alpha));

        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawing(GL11.GL_TRIANGLE_FAN);
        vertexTextured(tessellator, cx, cy, scaledW, scaledH, argb);
        for (int i = 0; i <= segments; i++) {
            double a = 360.0 * i / segments;
            double x = cx + RadialGeometry.offsetX(a, radius);
            double y = cy + RadialGeometry.offsetY(a, radius);
            vertexTextured(tessellator, x, y, scaledW, scaledH, argb);
        }
        tessellator.draw();
        endBlurredTexture();
    }

    private static void drawBlurredRoundedRect(double left, double top, double right, double bottom, double radius,
        int blurTexture, double scaledW, double scaledH, float alpha) {
        double r = Math.min(radius, Math.min((right - left) * 0.5, (bottom - top) * 0.5));
        int cornerSteps = 10;
        double cx = (left + right) * 0.5;
        double cy = (top + bottom) * 0.5;
        int argb = Colors.withAlpha(0xFFFFFF, Math.round(255 * alpha));

        beginBlurredTexture(blurTexture);

        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawing(GL11.GL_TRIANGLE_FAN);
        vertexTextured(tessellator, cx, cy, scaledW, scaledH, argb);

        addCornerArcTextured(tessellator, left + r, top + r, r, 270.0, 360.0, cornerSteps, scaledW, scaledH, argb);
        addCornerArcTextured(tessellator, right - r, top + r, r, 0.0, 90.0, cornerSteps, scaledW, scaledH, argb);
        addCornerArcTextured(tessellator, right - r, bottom - r, r, 90.0, 180.0, cornerSteps, scaledW, scaledH, argb);
        addCornerArcTextured(tessellator, left + r, bottom - r, r, 180.0, 270.0, cornerSteps, scaledW, scaledH, argb);
        vertexTextured(tessellator, left, top + r, scaledW, scaledH, argb);

        tessellator.draw();
        endBlurredTexture();
    }

    private static void addCornerArcTextured(Tessellator tessellator, double cx, double cy, double r, double startDeg,
        double endDeg, int steps, double scaledW, double scaledH, int argb) {
        for (int i = 0; i <= steps; i++) {
            double a = startDeg + (endDeg - startDeg) * i / steps;
            double x = cx + RadialGeometry.offsetX(a, r);
            double y = cy + RadialGeometry.offsetY(a, r);
            vertexTextured(tessellator, x, y, scaledW, scaledH, argb);
        }
    }

    private static void drawLoopBloom(PetalMesh mesh, double width, int nearArgb) {
        double[] px = mesh.outlineX, py = mesh.outlineY;
        int count = mesh.outlineCount;
        if (count < 3 || width <= 0.1 || ((nearArgb >>> 24) & 0xFF) == 0) {
            return;
        }
        mesh.prepareNormals();
        double[] nx = mesh.nx, ny = mesh.ny;
        int farArgb = transparent(nearArgb);

        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawing(GL11.GL_QUAD_STRIP);
        for (int i = 0; i <= count; i++) {
            int idx = i % count;
            vertexColored(tessellator, px[idx], py[idx], nearArgb);
            vertexColored(tessellator, px[idx] + nx[idx] * width, py[idx] + ny[idx] * width, farArgb);
        }
        tessellator.draw();
    }

    private static void drawPetalOutline(PetalMesh mesh, int argb, int fill) {
        double[] px = mesh.outlineX;
        double[] py = mesh.outlineY;
        int count = mesh.outlineCount;
        boolean smoothEdges = ClientConfig.radialMenu.wheel.smoothEdges;
        if ((argb >>> 24) == 0) {
            if (smoothEdges) {
                drawLoopBloom(mesh, 1.0, fill);
            }
            return;
        }
        if (count < 3) {
            return;
        }
        mesh.prepareNormals();
        double[] nx = mesh.nx, ny = mesh.ny;

        double half = ClientConfig.radialMenu.wheel.borderWidth * 0.5;
        double feather = 0.55;
        int clear = transparent(argb);

        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawing(GL11.GL_QUAD_STRIP);
        for (int i = 0; i <= count; i++) {
            int idx = i % count;
            vertexColored(tessellator, px[idx] - nx[idx] * half, py[idx] - ny[idx] * half, argb);
            vertexColored(tessellator, px[idx] + nx[idx] * half, py[idx] + ny[idx] * half, argb);
        }
        tessellator.draw();

        if (!smoothEdges) {
            return;
        }
        tessellator.startDrawing(GL11.GL_QUAD_STRIP);
        for (int i = 0; i <= count; i++) {
            int idx = i % count;
            vertexColored(tessellator, px[idx] + nx[idx] * half, py[idx] + ny[idx] * half, argb);
            vertexColored(
                tessellator,
                px[idx] + nx[idx] * (half + feather),
                py[idx] + ny[idx] * (half + feather),
                clear);
        }
        tessellator.draw();

        tessellator.startDrawing(GL11.GL_QUAD_STRIP);
        for (int i = 0; i <= count; i++) {
            int idx = i % count;
            vertexColored(
                tessellator,
                px[idx] - nx[idx] * (half + feather),
                py[idx] - ny[idx] * (half + feather),
                clear);
            vertexColored(tessellator, px[idx] - nx[idx] * half, py[idx] - ny[idx] * half, argb);
        }
        tessellator.draw();
    }

    private static void computeOutwardNormals(double[] px, double[] py, int count, double[] outNx, double[] outNy) {
        double signedArea = 0.0;
        for (int i = 0; i < count; i++) {
            int j = (i + 1) % count;
            signedArea += px[i] * py[j] - px[j] * py[i];
        }
        double orient = signedArea >= 0.0 ? 1.0 : -1.0;

        for (int i = 0; i < count; i++) {
            int prev = (i - 1 + count) % count;
            int next = (i + 1) % count;

            double dx1 = px[i] - px[prev];
            double dy1 = py[i] - py[prev];
            double l1 = Math.sqrt(dx1 * dx1 + dy1 * dy1);
            double n1x = l1 > 1.0e-6 ? (dy1 / l1) * orient : 0.0;
            double n1y = l1 > 1.0e-6 ? (-dx1 / l1) * orient : 0.0;

            double dx2 = px[next] - px[i];
            double dy2 = py[next] - py[i];
            double l2 = Math.sqrt(dx2 * dx2 + dy2 * dy2);
            double n2x = l2 > 1.0e-6 ? (dy2 / l2) * orient : 0.0;
            double n2y = l2 > 1.0e-6 ? (-dx2 / l2) * orient : 0.0;

            double mx = n1x + n2x;
            double my = n1y + n2y;
            double ml = Math.sqrt(mx * mx + my * my);
            if (ml > 1.0e-6) {
                outNx[i] = mx / ml;
                outNy[i] = my / ml;
            } else {
                outNx[i] = n2x;
                outNy[i] = n2y;
            }
        }
    }

    private static void drawTaperedArc(double centerX, double centerY, double from, double to, double centerAngle,
        double totalSpan, int peakArgb) {
        if (totalSpan <= 0.1 || ((peakArgb >>> 24) & 0xFF) == 0) {
            return;
        }
        double start = centerAngle - totalSpan * 0.5;
        int segments = Math.max(12, RadialGeometry.arcSegments(totalSpan));
        int baseAlpha = (peakArgb >>> 24) & 0xFF;

        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();

        for (int i = 0; i < segments; i++) {
            double t0 = (double) i / segments;
            double t1 = (double) (i + 1) / segments;
            double w0 = Math.sin(Math.PI * t0);
            double w1 = Math.sin(Math.PI * t1);

            int c0 = (peakArgb & 0x00FFFFFF) | (Math.round(baseAlpha * (float) (w0 * w0)) << 24);
            int c1 = (peakArgb & 0x00FFFFFF) | (Math.round(baseAlpha * (float) (w1 * w1)) << 24);

            double a = start + totalSpan * t0;
            double b = start + totalSpan * t1;

            vertexColored(
                tessellator,
                centerX + RadialGeometry.offsetX(a, from),
                centerY + RadialGeometry.offsetY(a, from),
                c0);
            vertexColored(
                tessellator,
                centerX + RadialGeometry.offsetX(a, to),
                centerY + RadialGeometry.offsetY(a, to),
                c0);
            vertexColored(
                tessellator,
                centerX + RadialGeometry.offsetX(b, to),
                centerY + RadialGeometry.offsetY(b, to),
                c1);
            vertexColored(
                tessellator,
                centerX + RadialGeometry.offsetX(b, from),
                centerY + RadialGeometry.offsetY(b, from),
                c1);
        }
        tessellator.draw();
    }

    private static void drawRadialTick(double centerX, double centerY, double angle, double from, double to,
        double thickness, int argb) {
        double x1 = centerX + RadialGeometry.offsetX(angle, from);
        double y1 = centerY + RadialGeometry.offsetY(angle, from);
        double x2 = centerX + RadialGeometry.offsetX(angle, to);
        double y2 = centerY + RadialGeometry.offsetY(angle, to);
        double dx = x2 - x1;
        double dy = y2 - y1;
        double len = Math.sqrt(dx * dx + dy * dy);
        if (len <= 0.0) {
            return;
        }
        double nx = -dy / len * (thickness * 0.5);
        double ny = dx / len * (thickness * 0.5);

        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        vertexColored(tessellator, x1 + nx, y1 + ny, argb);
        vertexColored(tessellator, x2 + nx, y2 + ny, argb);
        vertexColored(tessellator, x2 - nx, y2 - ny, argb);
        vertexColored(tessellator, x1 - nx, y1 - ny, argb);
        tessellator.draw();
    }

    private static void drawHorizontalGlowLine(double left, double right, double y, double height, int centerArgb) {
        if (right <= left) {
            return;
        }
        double mid = (left + right) * 0.5;
        int edgeArgb = transparent(centerArgb);

        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        vertexColored(tessellator, left, y + height, edgeArgb);
        vertexColored(tessellator, mid, y + height, centerArgb);
        vertexColored(tessellator, mid, y, centerArgb);
        vertexColored(tessellator, left, y, edgeArgb);

        vertexColored(tessellator, mid, y + height, centerArgb);
        vertexColored(tessellator, right, y + height, edgeArgb);
        vertexColored(tessellator, right, y, edgeArgb);
        vertexColored(tessellator, mid, y, centerArgb);
        tessellator.draw();
    }

    private static double sectorRadius(double radius, float reveal, boolean grows, double push) {
        return (grows ? radius * reveal : radius) + push;
    }

    private static double[] scaledScreenSize() {
        Minecraft mc = Minecraft.getMinecraft();
        ScaledResolution res = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
        return new double[] { Math.max(1.0, res.getScaledWidth_double()), Math.max(1.0, res.getScaledHeight_double()) };
    }

    private static void restoreStateFromFx() {
        GL11.glShadeModel(GL11.GL_FLAT);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    private static void fillDiscGradient(double centerX, double centerY, double radius, int centerArgb, int edgeArgb) {
        int segments = 48;
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawing(GL11.GL_TRIANGLE_FAN);
        vertexColored(tessellator, centerX, centerY, centerArgb);
        for (int i = 0; i <= segments; i++) {
            double angle = 360.0 * i / segments;
            vertexColored(
                tessellator,
                centerX + RadialGeometry.offsetX(angle, radius),
                centerY + RadialGeometry.offsetY(angle, radius),
                edgeArgb);
        }
        tessellator.draw();
    }

    private static void fillRoundedRect(double left, double top, double right, double bottom, double radius, int argb) {
        double r = Math.min(radius, Math.min((right - left) * 0.5, (bottom - top) * 0.5));
        if (r <= 0.5) {
            fillQuad(left, top, right, bottom, argb);
            return;
        }
        fillQuad(left + r, top, right - r, bottom, argb);
        fillQuad(left, top + r, left + r, bottom - r, argb);
        fillQuad(right - r, top + r, right, bottom - r, argb);

        fillCornerFan(left + r, top + r, r, 270.0, 360.0, argb);
        fillCornerFan(right - r, top + r, r, 0.0, 90.0, argb);
        fillCornerFan(right - r, bottom - r, r, 90.0, 180.0, argb);
        fillCornerFan(left + r, bottom - r, r, 180.0, 270.0, argb);
    }

    private static void outlineRoundedRect(double left, double top, double right, double bottom, double radius,
        double width, int argb) {
        double r = Math.min(radius, Math.min((right - left) * 0.5, (bottom - top) * 0.5));
        double innerR = Math.max(0.0, r - width);

        fillQuad(left + r, top, right - r, top + width, argb);
        fillQuad(left + r, bottom - width, right - r, bottom, argb);
        if (bottom - top > r * 2.0) {
            fillQuad(left, top + r, left + width, bottom - r, argb);
            fillQuad(right - width, top + r, right, bottom - r, argb);
        }

        arcBandDouble(left + r, top + r, innerR, r, 270.0, 360.0, argb, argb);
        arcBandDouble(right - r, top + r, innerR, r, 0.0, 90.0, argb, argb);
        arcBandDouble(right - r, bottom - r, innerR, r, 90.0, 180.0, argb, argb);
        arcBandDouble(left + r, bottom - r, innerR, r, 180.0, 270.0, argb, argb);
    }

    private static void fillCornerFan(double cx, double cy, double r, double startAngle, double endAngle, int argb) {
        int segments = 12;
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawing(GL11.GL_TRIANGLE_FAN);
        vertexColored(tessellator, cx, cy, argb);
        for (int i = 0; i <= segments; i++) {
            double a = startAngle + (endAngle - startAngle) * i / segments;
            vertexColored(tessellator, cx + RadialGeometry.offsetX(a, r), cy + RadialGeometry.offsetY(a, r), argb);
        }
        tessellator.draw();
    }

    private static void fillQuad(double left, double top, double right, double bottom, int argb) {
        if (right <= left || bottom <= top) {
            return;
        }
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        vertexColored(tessellator, left, bottom, argb);
        vertexColored(tessellator, right, bottom, argb);
        vertexColored(tessellator, right, top, argb);
        vertexColored(tessellator, left, top, argb);
        tessellator.draw();
    }

    private static double inset(double radius, double gap, double spanDegrees) {
        return Math.min(RadialGeometry.gapInsetDegrees(radius, gap), spanDegrees * 0.42);
    }

    private static void arcBandDouble(double centerX, double centerY, double from, double to, double fromAngle,
        double toAngle, int fromArgb, int toArgb) {
        double sweep = toAngle - fromAngle;
        int segments = RadialGeometry.arcSegments(Math.abs(sweep));

        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();

        for (int i = 0; i < segments; i++) {
            double a = fromAngle + sweep * i / segments;
            double b = fromAngle + sweep * (i + 1) / segments;

            vertexColored(
                tessellator,
                centerX + RadialGeometry.offsetX(a, from),
                centerY + RadialGeometry.offsetY(a, from),
                fromArgb);
            vertexColored(
                tessellator,
                centerX + RadialGeometry.offsetX(a, to),
                centerY + RadialGeometry.offsetY(a, to),
                toArgb);
            vertexColored(
                tessellator,
                centerX + RadialGeometry.offsetX(b, to),
                centerY + RadialGeometry.offsetY(b, to),
                toArgb);
            vertexColored(
                tessellator,
                centerX + RadialGeometry.offsetX(b, from),
                centerY + RadialGeometry.offsetY(b, from),
                fromArgb);
        }
        tessellator.draw();
    }

    private static void vertexColored(Tessellator tessellator, double x, double y, int argb) {
        tessellator.setColorRGBA((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF);
        tessellator.addVertex(x, y, 0.0);
    }

    private static void vertexTextured(Tessellator tessellator, double x, double y, double scaledW, double scaledH,
        int argb) {
        tessellator.setColorRGBA((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF);
        tessellator.addVertexWithUV(x, y, 0.0, x / scaledW, 1.0 - y / scaledH);
    }

    private static int transparent(int argb) {
        return argb & 0x00FFFFFF;
    }

    private static int lerpArgb(int from, int to, float t) {
        if (t <= 0.0F) {
            return from;
        }
        if (t >= 1.0F) {
            return to;
        }
        int a0 = (from >>> 24) & 0xFF;
        int r0 = (from >> 16) & 0xFF;
        int g0 = (from >> 8) & 0xFF;
        int b0 = from & 0xFF;
        int a1 = (to >>> 24) & 0xFF;
        int r1 = (to >> 16) & 0xFF;
        int g1 = (to >> 8) & 0xFF;
        int b1 = to & 0xFF;
        int a = Math.round(a0 + (a1 - a0) * t);
        int r = Math.round(r0 + (r1 - r0) * t);
        int g = Math.round(g0 + (g1 - g0) * t);
        int b = Math.round(b0 + (b1 - b0) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static void drawPlates(RadialWheelRing ring, int centerX, int centerY, int hoveredSlot, boolean grows,
        RadialWheelAnimator animator) {
        SlotPlate plate = ClientConfig.radialMenu.wheel.slotPlate;
        if (plate == null || plate == SlotPlate.NONE) {
            return;
        }

        int slotCount = ring.slotCount;
        for (int slot = 0; slot < slotCount; slot++) {
            if (ring.childAt(slot) == null || !arrived(animator, slot, slotCount)) {
                continue;
            }
            double iconRadius = iconRadius(ring, slot, grows, animator);
            int x = iconLeft(centerX, ring, slot, iconRadius);
            int y = iconTop(centerY, ring, slot, iconRadius);
            drawTexture(INVENTORY, x - scaled(1), y - scaled(1), 7, 141, scaled(18), scaled(18));
        }

        if (plate == SlotPlate.SELECTED) {
            for (int slot = 0; slot < slotCount; slot++) {
                if (ring.childAt(slot) == null || !arrived(animator, slot, slotCount)) {
                    continue;
                }
                double iconRadius = iconRadius(ring, slot, grows, animator);
                drawSelection(iconLeft(centerX, ring, slot, iconRadius), iconTop(centerY, ring, slot, iconRadius));
            }
            return;
        }

        if (plate != SlotPlate.HOTBAR || hoveredSlot < 0
            || ring.childAt(hoveredSlot) == null
            || !arrived(animator, hoveredSlot, slotCount)) {
            return;
        }
        double hoveredRadius = iconRadius(ring, hoveredSlot, grows, animator);
        int x = iconLeft(centerX, ring, hoveredSlot, hoveredRadius);
        int y = iconTop(centerY, ring, hoveredSlot, hoveredRadius);
        drawSelection(x, y);
    }

    private static void drawSelection(int x, int y) {
        drawTexture(WIDGETS, x - scaled(4), y - scaled(4), 0, 22, scaled(24), scaled(24));
    }

    private static int scaled(int atSixteen) {
        return Math.max(1, Math.round(atSixteen * ClientConfig.radialMenu.wheel.effectiveIconSize() / 16.0F));
    }

    private static void drawTexture(ResourceLocation texture, int x, int y, int u, int v, int width, int height) {
        Minecraft.getMinecraft()
            .getTextureManager()
            .bindTexture(texture);

        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);

        float scale = 1.0F / 256.0F;
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.addVertexWithUV(x, y + height, 0.0, u * scale, (v + height) * scale);
        tessellator.addVertexWithUV(x + width, y + height, 0.0, (u + width) * scale, (v + height) * scale);
        tessellator.addVertexWithUV(x + width, y, 0.0, (u + width) * scale, v * scale);
        tessellator.addVertexWithUV(x, y, 0.0, u * scale, v * scale);
        tessellator.draw();

        GL11.glDisable(GL11.GL_BLEND);
    }

    private static int iconLeft(int centerX, RadialWheelRing ring, int slot, double iconRadius) {
        double angle = ring.slotCenter(slot);
        return (int) Math.round(centerX + RadialGeometry.offsetX(angle, iconRadius))
            - ClientConfig.radialMenu.wheel.effectiveIconSize() / 2;
    }

    private static int iconTop(int centerY, RadialWheelRing ring, int slot, double iconRadius) {
        double angle = ring.slotCenter(slot);
        return (int) Math.round(centerY + RadialGeometry.offsetY(angle, iconRadius))
            - ClientConfig.radialMenu.wheel.effectiveIconSize() / 2;
    }

    private static double iconRadius(RadialWheelRing ring, int slot, boolean grows, RadialWheelAnimator animator) {
        float reveal = animator.reveal(slot, ring.slotCount);
        return (grows ? ring.midRadius() * reveal : ring.midRadius()) + animator.push(slot);
    }

    private static boolean arrived(RadialWheelAnimator animator, int slot, int slotCount) {
        return animator.reveal(slot, slotCount) > 0.5F;
    }

    private static void drawIcons(RadialWheelRing ring, int centerX, int centerY, boolean grows,
        RadialWheelAnimator animator) {
        int iconSize = ClientConfig.radialMenu.wheel.effectiveIconSize();
        for (int slot = 0; slot < ring.slotCount; slot++) {
            MenuNode child = ring.childAt(slot);
            if (child == null || child.icon == null || !arrived(animator, slot, ring.slotCount)) {
                continue;
            }
            double iconRadius = iconRadius(ring, slot, grows, animator);
            int left = iconLeft(centerX, ring, slot, iconRadius);
            int top = iconTop(centerY, ring, slot, iconRadius);
            float hover = animator.hover(slot);
            if (hover > 0.02F) {
                float scale = 1.0F + 0.10F * hover;
                float cx = left + iconSize * 0.5F;
                float cy = top + iconSize * 0.5F;
                GL11.glPushMatrix();
                GL11.glTranslatef(cx, cy, 0.0F);
                GL11.glScalef(scale, scale, 1.0F);
                GL11.glTranslatef(-cx, -cy, 0.0F);
                IconRenderer.draw(child.icon, left, top, iconSize);
                GL11.glPopMatrix();
            } else {
                IconRenderer.draw(child.icon, left, top, iconSize);
            }
        }
    }

    private static List<String> wrapText(FontRenderer font, String text, int maxWidth, int maxLines) {
        if (text == null || text.isEmpty() || maxLines <= 0) {
            return Collections.emptyList();
        }
        if (font.getStringWidth(text) <= maxWidth) {
            return Collections.singletonList(text);
        }

        List<String> lines = new ArrayList<>();
        String remaining = text.trim();
        int ellipsisWidth = font.getStringWidth("...");

        while (!remaining.isEmpty() && lines.size() < maxLines) {
            boolean lastLine = lines.size() == maxLines - 1;
            if (font.getStringWidth(remaining) <= maxWidth) {
                lines.add(remaining);
                break;
            }
            if (lastLine) {
                String trimmed = font.trimStringToWidth(remaining, Math.max(0, maxWidth - ellipsisWidth))
                    .trim();
                lines.add(trimmed + "...");
                break;
            }
            String fit = font.trimStringToWidth(remaining, maxWidth);
            if (fit.isEmpty()) {
                fit = remaining.substring(0, 1);
            } else {
                int split = fit.lastIndexOf(' ');
                if (split > 0 && split >= fit.length() / 2) {
                    fit = fit.substring(0, split);
                }
            }
            lines.add(fit.trim());
            remaining = remaining.substring(fit.length())
                .trim();
        }
        return lines;
    }

    private record CachedPetal(int x, int y, double inner, double outer, double start, double end, double gap,
        double corner, PetalMesh mesh) {

        boolean matches(int cx, int cy, double rIn, double rOut, double from, double to, double gapPx, double radius) {
            return x == cx && y == cy
                && inner == rIn
                && outer == rOut
                && start == from
                && end == to
                && gap == gapPx
                && corner == radius;
        }
    }

    private static final class PetalMesh {

        final double[] outerX;
        final double[] outerY;
        final double[] innerX;
        final double[] innerY;
        final int stripCount;
        final double[] outlineX;
        final double[] outlineY;
        final int outlineCount;
        final double effectiveCornerR;
        private double[] nx, ny;

        private PetalMesh(double[] outerX, double[] outerY, double[] innerX, double[] innerY, int stripCount,
            double[] outlineX, double[] outlineY, int outlineCount, double effectiveCornerR) {
            this.outerX = outerX;
            this.outerY = outerY;
            this.innerX = innerX;
            this.innerY = innerY;
            this.stripCount = stripCount;
            this.outlineX = outlineX;
            this.outlineY = outlineY;
            this.outlineCount = outlineCount;
            this.effectiveCornerR = effectiveCornerR;
        }

        void prepareNormals() {
            if (nx != null) return;
            nx = new double[outlineCount];
            ny = new double[outlineCount];
            computeOutwardNormals(outlineX, outlineY, outlineCount, nx, ny);
        }

        static PetalMesh build(double cx, double cy, double rIn, double rOut, double startDeg, double endDeg,
            double gapPx, double cornerR) {
            double span = endDeg - startDeg;
            if (span <= 0.5 || rOut <= rIn + 1.0) {
                return null;
            }
            double insetIn = inset(rIn, gapPx, span);
            double insetOut = inset(rOut, gapPx, span);
            double aIn0 = startDeg + insetIn;
            double aIn1 = endDeg - insetIn;
            double aOut0 = startDeg + insetOut;
            double aOut1 = endDeg - insetOut;
            if (aIn1 <= aIn0 + 0.5 || aOut1 <= aOut0 + 0.5) {
                return null;
            }

            double innerArcLen = Math.toRadians(aIn1 - aIn0) * rIn;
            double maxR = Math.min(cornerR, Math.min((rOut - rIn) * 0.42, innerArcLen * 0.42));
            if (maxR < 0.8) {
                maxR = 0.0;
            }

            double dOutDeg = Math.toDegrees(maxR / Math.max(1.0, rOut));
            double dInDeg = Math.toDegrees(maxR / Math.max(1.0, rIn));

            double pOutStartX = cx + RadialGeometry.offsetX(aOut0, rOut);
            double pOutStartY = cy + RadialGeometry.offsetY(aOut0, rOut);
            double pOutEndX = cx + RadialGeometry.offsetX(aOut1, rOut);
            double pOutEndY = cy + RadialGeometry.offsetY(aOut1, rOut);
            double pInStartX = cx + RadialGeometry.offsetX(aIn0, rIn);
            double pInStartY = cy + RadialGeometry.offsetY(aIn0, rIn);
            double pInEndX = cx + RadialGeometry.offsetX(aIn1, rIn);
            double pInEndY = cy + RadialGeometry.offsetY(aIn1, rIn);

            double dirLx = pOutStartX - pInStartX;
            double dirLy = pOutStartY - pInStartY;
            double lenL = Math.sqrt(dirLx * dirLx + dirLy * dirLy);
            double uxL = lenL > 1.0e-6 ? dirLx / lenL : 0.0;
            double uyL = lenL > 1.0e-6 ? dirLy / lenL : 0.0;

            double dirRx = pOutEndX - pInEndX;
            double dirRy = pOutEndY - pInEndY;
            double lenR = Math.sqrt(dirRx * dirRx + dirRy * dirRy);
            double uxR = lenR > 1.0e-6 ? dirRx / lenR : 0.0;
            double uyR = lenR > 1.0e-6 ? dirRy / lenR : 0.0;

            double midLeftX = (pOutStartX + pInStartX) * 0.5;
            double midLeftY = (pOutStartY + pInStartY) * 0.5;
            double midRightX = (pOutEndX + pInEndX) * 0.5;
            double midRightY = (pOutEndY + pInEndY) * 0.5;

            double oArc0 = aOut0 + dOutDeg;
            double oArc1 = aOut1 - dOutDeg;
            double iArc0 = aIn0 + dInDeg;
            double iArc1 = aIn1 - dInDeg;

            double oArc0X = cx + RadialGeometry.offsetX(oArc0, rOut);
            double oArc0Y = cy + RadialGeometry.offsetY(oArc0, rOut);
            double oArc1X = cx + RadialGeometry.offsetX(oArc1, rOut);
            double oArc1Y = cy + RadialGeometry.offsetY(oArc1, rOut);
            double iArc0X = cx + RadialGeometry.offsetX(iArc0, rIn);
            double iArc0Y = cy + RadialGeometry.offsetY(iArc0, rIn);
            double iArc1X = cx + RadialGeometry.offsetX(iArc1, rIn);
            double iArc1Y = cy + RadialGeometry.offsetY(iArc1, rIn);

            double tlStartX = pOutStartX - uxL * maxR;
            double tlStartY = pOutStartY - uyL * maxR;
            double blStartX = pInStartX + uxL * maxR;
            double blStartY = pInStartY + uyL * maxR;
            double trEndX = pOutEndX - uxR * maxR;
            double trEndY = pOutEndY - uyR * maxR;
            double brEndX = pInEndX + uxR * maxR;
            double brEndY = pInEndY + uyR * maxR;

            int arcSteps = Math.max(10, RadialGeometry.arcSegments(Math.max(1.0, oArc1 - oArc0)));
            int total = 3 + CORNER_SEGMENTS * 2 + arcSteps;
            double[] ox = new double[total];
            double[] oy = new double[total];
            double[] ix = new double[total];
            double[] iy = new double[total];
            int k = 0;

            ox[k] = midLeftX;
            oy[k] = midLeftY;
            ix[k] = midLeftX;
            iy[k] = midLeftY;
            k++;

            for (int i = 0; i <= CORNER_SEGMENTS; i++) {
                double t = (double) i / CORNER_SEGMENTS;
                ox[k] = quadBezier(tlStartX, pOutStartX, oArc0X, t);
                oy[k] = quadBezier(tlStartY, pOutStartY, oArc0Y, t);
                ix[k] = quadBezier(blStartX, pInStartX, iArc0X, t);
                iy[k] = quadBezier(blStartY, pInStartY, iArc0Y, t);
                k++;
            }

            for (int i = 1; i < arcSteps; i++) {
                double t = (double) i / arcSteps;
                double oa = oArc0 + (oArc1 - oArc0) * t;
                double ia = iArc0 + (iArc1 - iArc0) * t;
                ox[k] = cx + RadialGeometry.offsetX(oa, rOut);
                oy[k] = cy + RadialGeometry.offsetY(oa, rOut);
                ix[k] = cx + RadialGeometry.offsetX(ia, rIn);
                iy[k] = cy + RadialGeometry.offsetY(ia, rIn);
                k++;
            }

            for (int i = 0; i <= CORNER_SEGMENTS; i++) {
                double t = (double) i / CORNER_SEGMENTS;
                ox[k] = quadBezier(oArc1X, pOutEndX, trEndX, t);
                oy[k] = quadBezier(oArc1Y, pOutEndY, trEndY, t);
                ix[k] = quadBezier(iArc1X, pInEndX, brEndX, t);
                iy[k] = quadBezier(iArc1Y, pInEndY, brEndY, t);
                k++;
            }

            ox[k] = midRightX;
            oy[k] = midRightY;
            ix[k] = midRightX;
            iy[k] = midRightY;
            k++;

            double[] outlineX = new double[k * 2];
            double[] outlineY = new double[k * 2];
            int oc = 0;
            for (int i = 0; i < k; i++) {
                oc = appendUnique(outlineX, outlineY, oc, ox[i], oy[i]);
            }
            for (int i = k - 1; i >= 0; i--) {
                oc = appendUnique(outlineX, outlineY, oc, ix[i], iy[i]);
            }
            if (oc > 2 && distSq(outlineX[0], outlineY[0], outlineX[oc - 1], outlineY[oc - 1]) < 1.0e-4) {
                oc--;
            }

            return new PetalMesh(ox, oy, ix, iy, k, outlineX, outlineY, oc, maxR);
        }

        void drawBlurred(int blurTexture, double scaledW, double scaledH, float alpha) {
            beginBlurredTexture(blurTexture);
            int argb = Colors.withAlpha(0xFFFFFF, Math.round(255 * alpha));

            Tessellator tessellator = Tessellator.instance;
            tessellator.startDrawing(GL11.GL_QUAD_STRIP);
            for (int i = 0; i < stripCount; i++) {
                vertexTextured(tessellator, outerX[i], outerY[i], scaledW, scaledH, argb);
                vertexTextured(tessellator, innerX[i], innerY[i], scaledW, scaledH, argb);
            }
            tessellator.draw();
            endBlurredTexture();
        }

        void drawRadialGradient(double cx, double cy, double rIn, double rOut, int innerArgb, int outerArgb) {
            double rSpan = Math.max(1.0, rOut - rIn);
            Tessellator tessellator = Tessellator.instance;
            tessellator.startDrawing(GL11.GL_QUAD_STRIP);
            for (int i = 0; i < stripCount; i++) {
                int cOut = innerArgb == outerArgb ? outerArgb
                    : lerpArgb(innerArgb, outerArgb, radialFraction(outerX[i] - cx, outerY[i] - cy, rIn, rSpan));
                int cIn = innerArgb == outerArgb ? innerArgb
                    : lerpArgb(innerArgb, outerArgb, radialFraction(innerX[i] - cx, innerY[i] - cy, rIn, rSpan));
                vertexColored(tessellator, outerX[i], outerY[i], cOut);
                vertexColored(tessellator, innerX[i], innerY[i], cIn);
            }
            tessellator.draw();
        }

        private static float radialFraction(double dx, double dy, double rIn, double rSpan) {
            double r = Math.sqrt(dx * dx + dy * dy);
            return (float) Math.max(0.0, Math.min(1.0, (r - rIn) / rSpan));
        }

        private static double quadBezier(double p0, double p1, double p2, double t) {
            double u = 1.0 - t;
            return u * u * p0 + 2.0 * u * t * p1 + t * t * p2;
        }

        private static int appendUnique(double[] xs, double[] ys, int count, double x, double y) {
            if (count > 0 && distSq(xs[count - 1], ys[count - 1], x, y) < 1.0e-4) {
                return count;
            }
            xs[count] = x;
            ys[count] = y;
            return count + 1;
        }

        private static double distSq(double x0, double y0, double x1, double y1) {
            double dx = x1 - x0;
            double dy = y1 - y0;
            return dx * dx + dy * dy;
        }
    }
}
