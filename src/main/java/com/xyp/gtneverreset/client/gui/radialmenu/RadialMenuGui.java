package com.xyp.gtneverreset.client.gui.radialmenu;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;

import org.lwjgl.input.Mouse;

import com.xyp.gtneverreset.client.radialmenu.MenuNode;
import com.xyp.gtneverreset.client.radialmenu.action.ActionExecutors;
import com.xyp.gtneverreset.client.radialmenu.action.ToolBeltMenu;
import com.xyp.gtneverreset.client.radialmenu.profile.ProfileManager;
import com.xyp.gtneverreset.client.radialmenu.render.RadialWheelRenderer;
import com.xyp.gtneverreset.client.radialmenu.render.RadialWheelRenderer.HeaderLayout;
import com.xyp.gtneverreset.client.radialmenu.script.ScriptHost;
import com.xyp.gtneverreset.config.ClientConfig;
import com.xyp.gtnrlib.client.fx.screen.FxFrostedBackdrop;
import com.xyp.gtnrlib.client.input.KeyInjector;
import com.xyp.gtnrlib.gui.wheel.ArcLayout;
import com.xyp.gtnrlib.gui.wheel.RadialGeometry;
import com.xyp.gtnrlib.gui.wheel.RevealTiming;
import com.xyp.gtnrlib.gui.wheel.SlotLayout;
import com.xyp.gtnrlib.gui.wheel.WheelColors;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public class RadialMenuGui extends GuiScreen {

    private static final int MAX_RING_LEVELS = 5;

    private static final double MIN_INLINE_SLOT_SPAN = 8.0;

    private static final double MAX_INLINE_SLOT_SPAN = 45.0;

    private final Deque<MenuNode> path = new ArrayDeque<>();

    private final Deque<List<MenuNode>> unfoldedBehind = new ArrayDeque<>();

    private final Set<MenuNode> expanded = Collections.newSetFromMap(new IdentityHashMap<MenuNode, Boolean>());

    private boolean sticky;

    private boolean closed;

    private final boolean scripted;

    private Map<MenuNode, RadialWheelAnimator> animators = new IdentityHashMap<>();

    private List<RadialWheelRing> rings = Collections.emptyList();

    private int hoveredRing;

    private int hoveredSlot = RadialGeometry.NO_SLOT;

    private int pointerRing;

    private int pointerSlot = RadialGeometry.NO_SLOT;

    private MenuNode hoverCandidate;

    private long hoverCandidateSince;

    private MenuNode lastChosen;

    private MenuNode scriptInline;

    private final FxFrostedBackdrop frostedBackdrop = new FxFrostedBackdrop();

    private double pointerArcAngle = Double.NaN;

    private float pointerArcAlpha;

    private long lastFrameNano;

    public RadialMenuGui(MenuNode root) {
        this(root, true);
    }

    public RadialMenuGui() {
        this(ProfileManager.active().root, false);
    }

    private RadialMenuGui(MenuNode root, boolean scripted) {
        if (!scripted) ToolBeltMenu.attach(root);
        refreshBuiltIns(root);
        this.allowUserInput = ClientConfig.radialMenu.allowInputWhileOpen;
        this.path.push(root);
        this.scripted = scripted;
        this.sticky = scripted;
    }

    public void replaceRoot(MenuNode root) {
        path.clear();
        unfoldedBehind.clear();
        path.push(root);
        forgetExpanded();
        lastChosen = null;
    }

    public boolean attachInline(MenuNode anchor, MenuNode submenu) {
        if (!scripted || anchor == null
            || submenu == null
            || submenu.childrenOrEmpty()
                .isEmpty()) {
            return false;
        }
        if (ClientConfig.radialMenu.scrollToSelect) {
            return false;
        }
        RadialWheelRing parent = ringHolding(anchor);
        if (parent == null) {
            return false;
        }

        anchor.action = null;
        anchor.children = new ArrayList<>(submenu.childrenOrEmpty());
        anchor.layout = submenu.layoutOrDefault();
        anchor.layout.opening = SlotLayout.Opening.Inline;
        anchor.style = submenu.style;

        scriptInline = null;
        expand(parent, anchor);
        scriptInline = anchor;

        animators.remove(anchor);
        sticky = true;
        return true;
    }

    public MenuNode lastChosen() {
        return lastChosen;
    }

    private RadialWheelRing ringHolding(MenuNode node) {
        for (RadialWheelRing ring : rings) {
            for (MenuNode child : ring.menu.childrenOrEmpty()) {
                if (child == node) {
                    return ring;
                }
            }
        }
        return null;
    }

    private void forgetExpanded() {
        for (MenuNode node : new ArrayList<>(expanded)) {
            collapse(node);
        }
        expanded.clear();
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        frostedBackdrop.close();

        if (scripted) {
            ScriptHost.wheelClosed(this);
        }
    }

    @Override
    public void initGui() {
        super.initGui();
        closed = false;
        for (MenuNode menu : path) refreshBuiltIns(menu);
        animators = new IdentityHashMap<>();
        if (ClientConfig.radialMenu.centerCursorOnOpen) {
            Mouse.setCursorPosition(this.mc.displayWidth / 2, this.mc.displayHeight / 2);
        }

        KeyInjector.resyncHeldKeys();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void updateScreen() {
        for (MenuNode menu : path) ToolBeltMenu.refresh(menu);
        for (MenuNode menu : expanded) ToolBeltMenu.refresh(menu);
    }

    private static void refreshBuiltIns(MenuNode menu) {
        if (menu.isBuiltIn()) {
            ToolBeltMenu.refresh(menu);
            return;
        }
        for (MenuNode child : menu.childrenOrEmpty()) {
            if (child != null) refreshBuiltIns(child);
        }
    }

    public boolean isSticky() {
        return sticky;
    }

    private MenuNode currentMenu() {
        return path.peek();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        int centerX = this.width / 2;
        int centerY = this.height / 2;

        boolean editMode = isEditModifierDown();
        rings = buildRings(editMode);

        resolvePointer(mouseX, mouseY, centerX, centerY);

        if (ClientConfig.radialMenu.scrollToSelect) {

            clampScrolledSelection();
        } else {
            hoveredRing = pointerRing;
            hoveredSlot = pointerSlot;

            if (expandHovered()) {
                rings = buildRings(editMode);
                resolvePointer(mouseX, mouseY, centerX, centerY);
                hoveredRing = pointerRing;
                hoveredSlot = pointerSlot;
            }
        }

        WheelColors colors = RadialWheelRenderer.colorsFor(currentMenu(), editMode);

        if (ClientConfig.radialMenu.wheel.dimBackground && (colors.background >>> 24) != 0) {
            drawRect(0, 0, this.width, this.height, colors.background);
        }

        double frameDelta = advanceFrameDelta();

        int focusRing = editMode ? pointerRing : hoveredRing;
        int focusSlot = editMode ? pointerSlot : hoveredSlot;
        advanceRingAnimators(focusRing, focusSlot);

        RadialWheelRing rootRing = rings.isEmpty() ? null : rings.get(0);
        RadialWheelAnimator rootAnimator = animators.get(currentMenu());
        float rootReveal = rootAnimator == null || rootRing == null ? 1.0F
            : rootAnimator.overallReveal(rootRing.slotCount);

        RadialWheelRing hovered = ringAt(focusRing);
        RadialWheelAnimator hoveredAnimator = hovered == null ? null : animators.get(hovered.menu);
        float hoveredWeight = hoveredAnimator == null ? 0.0F : hoveredAnimator.hover(focusSlot);
        updatePointerArc(hovered, focusSlot, frameDelta);

        String profileName = ProfileManager.activeName();
        HeaderLayout header = new HeaderLayout(this.width, profileName, breadcrumbSegments(), editMode, scripted);
        int blurTexture = -1;
        if (rootRing != null && rootReveal > 0.02F) {
            double maxOuter = rootRing.outer;
            for (int i = 1; i < rings.size(); i++) {
                maxOuter = Math.max(maxOuter, rings.get(i).outer);
            }
            float pad = (float) (maxOuter + ClientConfig.radialMenu.animation.hoverPush + 16.0);
            float left = Math.max(0.0F, Math.min(centerX - pad, header.left));
            float right = Math.min(this.width, Math.max(centerX + pad, header.right));
            float bottom = Math.min(this.height, centerY + pad);
            if (frostedBackdrop.captureRect(left, 0.0F, right, bottom)) {
                blurTexture = frostedBackdrop.textureId();
            }
        }

        drawRings(centerX, centerY, colors, editMode, blurTexture, focusRing, focusSlot);

        RadialWheelRenderer.drawCenterHub(
            currentMenu(),
            hovered == null ? null : hovered.childAt(focusSlot),
            focusSlot,
            colors,
            centerX,
            centerY,
            rootReveal,
            hoveredWeight,
            pointerArcAngle,
            pointerArcAlpha,
            editMode,
            editMode && canEditPointer(),
            path.size() > 1 && !rightClickEdits(),
            profileName,
            blurTexture);

        RadialWheelRenderer.drawHeader(header, colors, editMode, scripted, rootReveal, blurTexture);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void advanceRingAnimators(int focusRing, int focusSlot) {
        Map<MenuNode, RadialWheelAnimator> live = new IdentityHashMap<>();
        for (int i = 0; i < rings.size(); i++) {
            RadialWheelRing ring = rings.get(i);
            RadialWheelAnimator animator = animatorFor(ring.menu, live);
            int selected = i == focusRing ? focusSlot : RadialGeometry.NO_SLOT;
            animator.advance(ring.slotCount, selected);
        }
        animators = live;
    }

    private double advanceFrameDelta() {
        long now = System.nanoTime();
        if (lastFrameNano == 0L) {
            lastFrameNano = now;
            return 0.016;
        }
        double delta = Math.min((now - lastFrameNano) / 1.0e9, 0.1);
        lastFrameNano = now;
        return delta;
    }

    private void updatePointerArc(RadialWheelRing hovered, int slot, double delta) {
        boolean active = hovered != null && slot >= 0 && slot < hovered.slotCount;
        float targetAlpha = active ? 1.0F : 0.0F;
        double alphaBlend = 1.0 - Math.exp(-delta * 18.0);
        pointerArcAlpha += (float) ((targetAlpha - pointerArcAlpha) * alphaBlend);
        if (Math.abs(targetAlpha - pointerArcAlpha) < 0.005F) {
            pointerArcAlpha = targetAlpha;
        }
        if (!active) {
            return;
        }
        double targetAngle = RadialGeometry.normalizeDegrees(hovered.slotCenter(slot));
        if (Double.isNaN(pointerArcAngle) || pointerArcAlpha < 0.05F) {
            pointerArcAngle = targetAngle;
            return;
        }
        double diff = ((targetAngle - pointerArcAngle + 540.0) % 360.0) - 180.0;
        double angleBlend = 1.0 - Math.exp(-delta * 22.0);
        pointerArcAngle = RadialGeometry.normalizeDegrees(pointerArcAngle + diff * angleBlend);
    }

    private void drawRings(int centerX, int centerY, WheelColors baseColors, boolean editMode, int blurTexture,
        int focusRing, int focusSlot) {
        for (int i = 0; i < rings.size(); i++) {
            RadialWheelRing ring = rings.get(i);
            RadialWheelAnimator animator = animators.get(ring.menu);
            if (animator == null) {
                continue;
            }
            int selected = i == focusRing ? focusSlot : RadialGeometry.NO_SLOT;
            WheelColors colors = i == 0 ? baseColors : RadialWheelRenderer.colorsFor(ring.menu, editMode);
            RadialWheelRenderer
                .drawRing(ring, colors, centerX, centerY, selected, animator, editMode, expanded, blurTexture);
        }
    }

    private RadialWheelAnimator animatorFor(MenuNode menu, Map<MenuNode, RadialWheelAnimator> live) {
        RadialWheelAnimator animator = animators.get(menu);
        if (animator == null) {
            animator = new RadialWheelAnimator();
        }
        live.put(menu, animator);
        return animator;
    }

    private RadialWheelRing ringAt(int index) {
        return index >= 0 && index < rings.size() ? rings.get(index) : null;
    }

    private List<RadialWheelRing> buildRings(boolean editMode) {
        List<RadialWheelRing> built = new ArrayList<>();
        MenuNode base = currentMenu();
        built.add(RadialWheelRing.root(base, sectorCount(base, editMode)));

        double limit = Math.min(this.width, this.height) / 2.0 - 2.0;

        int levelStart = 0;
        for (int level = 0; level < MAX_RING_LEVELS; level++) {
            if (RadialWheelRing.outerRadius(level + 1) > limit) {
                break;
            }
            int levelEnd = built.size();
            List<int[]> origins = new ArrayList<>();
            List<Double> centers = new ArrayList<>();
            List<Double> spans = new ArrayList<>();

            for (int index = levelStart; index < levelEnd; index++) {
                RadialWheelRing ring = built.get(index);
                for (int slot = 0; slot < ring.slotCount; slot++) {
                    MenuNode child = ring.childAt(slot);
                    if (child == null || !isUnfolded(child)) {
                        continue;
                    }
                    int childSlots = sectorCount(child, editMode);
                    if (childSlots <= 0) {
                        continue;
                    }
                    origins.add(new int[] { index, slot, childSlots });
                    centers.add(ring.slotCenter(slot));
                    spans.add(childSlots * inlineSlotSpan(ring, level + 1));
                }
            }

            if (origins.isEmpty()) {
                break;
            }

            ArcLayout.Arc[] arcs = ArcLayout.place(toArray(centers), toArray(spans));
            for (int i = 0; i < origins.size(); i++) {
                int[] origin = origins.get(i);
                RadialWheelRing parent = built.get(origin[0]);
                built.add(
                    new RadialWheelRing(
                        parent.childAt(origin[1]),
                        level + 1,
                        arcs[i].start,
                        arcs[i].span,
                        origin[2],
                        origin[0],
                        origin[1]));
            }
            levelStart = levelEnd;
        }
        return built;
    }

    private static double inlineSlotSpan(RadialWheelRing parent, int level) {
        double childMid = (RadialWheelRing.innerRadius(level) + RadialWheelRing.outerRadius(level)) / 2.0;
        if (childMid <= 0.0) {
            return MIN_INLINE_SLOT_SPAN;
        }
        double span = parent.slotSpan() * parent.midRadius() / childMid;
        return Math.max(MIN_INLINE_SLOT_SPAN, Math.min(MAX_INLINE_SLOT_SPAN, span));
    }

    private static double[] toArray(List<Double> values) {
        double[] array = new double[values.size()];
        for (int i = 0; i < array.length; i++) {
            array[i] = values.get(i);
        }
        return array;
    }

    private boolean isUnfolded(MenuNode node) {
        return isInlineSubmenu(node) && expanded.contains(node);
    }

    private boolean isInlineSubmenu(MenuNode node) {
        return node != null && node.isCategory()
            && node.layoutOrDefault()
                .isInline()
            && !ClientConfig.radialMenu.scrollToSelect;
    }

    private boolean expandHovered() {
        MenuNode hovered = hoveredNode();
        if (hovered == null || !isInlineSubmenu(hovered) || expanded.contains(hovered)) {
            hoverCandidate = null;
            return false;
        }

        long now = System.currentTimeMillis();
        if (hoverCandidate != hovered) {
            hoverCandidate = hovered;
            hoverCandidateSince = now;
        }
        if (now - hoverCandidateSince < ClientConfig.radialMenu.inlineHoverDelayMs) {
            return false;
        }

        hoverCandidate = null;
        expand(ringAt(hoveredRing), hovered);
        return true;
    }

    private void expand(RadialWheelRing parent, MenuNode node) {
        if (parent != null) {
            for (MenuNode sibling : parent.menu.childrenOrEmpty()) {
                if (sibling != null && sibling != node) {
                    collapse(sibling);
                }
            }
        }
        expanded.add(node);
    }

    private void collapse(MenuNode node) {
        if (node == null) {
            return;
        }
        expanded.remove(node);
        if (node == scriptInline) {
            scriptInline = null;
            ScriptHost.inlineCollapsed(this);
        }
        for (MenuNode child : node.childrenOrEmpty()) {
            if (child != null && child.isCategory()) {
                collapse(child);
            }
        }
    }

    private void resolvePointer(int mouseX, int mouseY, int centerX, int centerY) {
        double dx = mouseX - centerX;
        double dy = mouseY - centerY;
        double distance = Math.sqrt(dx * dx + dy * dy);

        pointerRing = 0;
        pointerSlot = RadialGeometry.NO_SLOT;
        if (distance < ClientConfig.radialMenu.wheel.effectiveInnerRadius()) {
            return;
        }

        double angle = RadialGeometry.angleTo(centerX, centerY, mouseX, mouseY);
        int bestLevel = -1;
        for (int i = 0; i < rings.size(); i++) {
            RadialWheelRing ring = rings.get(i);
            if (distance < ring.inner || ring.level <= bestLevel) {
                continue;
            }
            int slot = ring.slotAt(angle);
            if (slot < 0) {
                continue;
            }
            bestLevel = ring.level;
            pointerRing = i;
            pointerSlot = slot;
        }
    }

    private void clampScrolledSelection() {
        RadialWheelRing ring = ringAt(hoveredRing);
        if (ring == null) {
            hoveredRing = 0;
            ring = ringAt(0);
        }
        int slotCount = ring == null ? 0 : ring.slotCount;
        hoveredSlot = slotCount <= 0 ? RadialGeometry.NO_SLOT : Math.min(hoveredSlot, slotCount - 1);
        if (hoveredSlot < 0 && slotCount > 0) {
            hoveredSlot = 0;
        }
    }

    private MenuNode hoveredNode() {
        RadialWheelRing ring = ringAt(hoveredRing);
        return ring == null ? null : ring.childAt(hoveredSlot);
    }

    private MenuNode pointedNode() {
        RadialWheelRing ring = ringAt(pointerRing);
        return ring == null ? null : ring.childAt(pointerSlot);
    }

    private int sectorCount(MenuNode menu, boolean editMode) {
        int count = menu.slotCount();
        if (editMode && !menu.isBuiltIn() && menu.layoutOrDefault().mode == SlotLayout.Mode.Dynamic) {
            count++;
        }
        return count;
    }

    private boolean isEditModifierDown() {
        return !scripted && !ClientConfig.radialMenu.rightClickToEdit && isShiftKeyDown();
    }

    private boolean rightClickEdits() {
        return !scripted && ClientConfig.radialMenu.rightClickToEdit;
    }

    private List<String> breadcrumbSegments() {
        List<String> segments = new ArrayList<>();
        MenuNode[] nodes = path.toArray(new MenuNode[0]);
        List<List<MenuNode>> behind = new ArrayList<>(unfoldedBehind);

        for (int i = nodes.length - (scripted ? 1 : 2); i >= 0; i--) {
            if (i < behind.size()) {
                for (MenuNode inline : behind.get(i)) {
                    appendTitle(segments, inline);
                }
            }
            appendTitle(segments, nodes[i]);
        }
        return segments;
    }

    private static void appendTitle(List<String> segments, MenuNode node) {
        if (node != null && node.title != null && !node.title.isEmpty()) {
            segments.add(node.title);
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        if ((button == 1 && rightClickEdits()) || (button == 0 && isEditModifierDown())) {
            rings = buildRings(isEditModifierDown());
            resolvePointer(mouseX, mouseY, this.width / 2, this.height / 2);
            if (!canEditPointer()) return;
            if (pointerSlot == RadialGeometry.NO_SLOT) {
                RadialGuiStack.push(new RadialMenuSettingsGui(currentMenu()));
            } else {
                openEditor();
            }
            return;
        }
        if (button == 1) {
            goBackOrClose();
            return;
        }
        if (button == 0) {
            activateHovered();
        }
    }

    private boolean canEditPointer() {
        if (pointerSlot == RadialGeometry.NO_SLOT) {
            return !currentMenu().isBuiltIn() || ToolBeltMenu.isMenu(currentMenu());
        }
        RadialWheelRing ring = ringAt(pointerRing);
        if (ring == null || ring.menu.isBuiltIn()) return false;
        MenuNode child = ring.childAt(pointerSlot);
        return child == null || !child.isBuiltIn() || ToolBeltMenu.isMenu(child);
    }

    private void openEditor() {
        MenuNode menu = ringAt(pointerRing).menu;
        int index = menu.childIndexForSlot(pointerSlot);
        if (index < 0) {
            index = menu.layoutOrDefault().mode == SlotLayout.Mode.Dynamic ? menu.appendIndex() : pointerSlot;
        }
        RadialGuiStack.push(new RadialSlotEditorGui(menu, index));
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        if (!ClientConfig.radialMenu.scrollToSelect) {
            return;
        }
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0) {
            return;
        }
        RadialWheelRing ring = ringAt(hoveredRing);
        int slotCount = ring == null ? sectorCount(currentMenu(), isEditModifierDown()) : ring.slotCount;
        if (slotCount <= 0) {
            return;
        }
        int step = wheel > 0 ? -1 : 1;
        hoveredSlot = ((hoveredSlot < 0 ? 0 : hoveredSlot) + step + slotCount) % slotCount;
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == 1) {

            close();
            return;
        }

    }

    public void onWheelKeyReleased() {
        if (closed) return;
        if (sticky) {
            return;
        }
        if (ClientConfig.radialMenu.releaseToSelect) {
            activateHovered();
        } else {
            close();
        }
    }

    private void activateHovered() {
        if (closed) return;
        RadialWheelRing ring = ringAt(hoveredRing);
        MenuNode selected = ring == null ? null : ring.childAt(hoveredSlot);
        if (selected == null) {
            close();
            return;
        }

        if (selected.isCategory()) {
            if (isInlineSubmenu(selected)) {

                expand(ring, selected);
                sticky = true;
                return;
            }
            enterMenu(ring, selected);
            return;
        }

        lastChosen = selected;
        if (selected.keepOpen) {
            sticky = true;
            ActionExecutors.enqueue(selected.action);
            return;
        }

        close();
        ActionExecutors.enqueue(selected.action);
    }

    private void enterMenu(RadialWheelRing from, MenuNode selected) {
        Deque<MenuNode> opened = new ArrayDeque<>();
        for (RadialWheelRing ring = from; ring != null && ring.level > 0; ring = ringAt(ring.parent)) {
            opened.push(ring.menu);
        }
        unfoldedBehind.push(new ArrayList<>(opened));
        path.push(selected);

        forgetExpanded();
        sticky = true;

        animators = new IdentityHashMap<>();

        hoveredRing = 0;
        hoveredSlot = ClientConfig.radialMenu.scrollToSelect ? 0 : RadialGeometry.NO_SLOT;
    }

    private void goBackOrClose() {
        MenuNode pointed = pointedNode();
        if (pointed != null && expanded.contains(pointed)) {
            collapse(pointed);
            return;
        }
        RadialWheelRing ring = ringAt(pointerRing);
        if (ring != null && ring.level > 0) {
            collapse(ring.menu);
            return;
        }

        if (path.size() > 1) {
            path.pop();
            forgetExpanded();

            if (!unfoldedBehind.isEmpty()) {
                expanded.addAll(unfoldedBehind.pop());
            }
            hoveredRing = 0;
            hoveredSlot = RadialGeometry.NO_SLOT;
        } else {
            close();
        }
    }

    private void close() {
        closed = true;
        Minecraft.getMinecraft()
            .displayGuiScreen(null);
    }

    public static class RadialWheelAnimator {

        private static final int MAX_SLOTS = SlotLayout.MAX_SLOTS + 1;

        private final float[] hoverRaw = new float[MAX_SLOTS];

        private long lastNano;

        private double revealElapsed;

        public void reset() {
            lastNano = 0L;
            revealElapsed = 0.0;
            for (int i = 0; i < hoverRaw.length; i++) {
                hoverRaw[i] = 0f;
            }
        }

        public void advance(int slotCount, int hoveredSlot) {
            long now = System.nanoTime();
            if (lastNano == 0L) {
                lastNano = now;
            }

            double delta = Math.min((now - lastNano) / 1.0e9, 0.1);
            lastNano = now;
            revealElapsed += delta;

            double duration = ClientConfig.radialMenu.animation.hoverDurationMs / 1000.0;
            double blend = duration <= 0.0 ? 1.0 : 1.0 - Math.exp(-delta * 4.5 / duration);
            for (int slot = 0; slot < hoverRaw.length; slot++) {
                float target = slot == hoveredSlot && slot < slotCount ? 1f : 0f;
                float current = hoverRaw[slot];
                float next = (float) (current + (target - current) * blend);
                hoverRaw[slot] = Math.abs(target - next) < 0.002f ? target : next;
            }
        }

        public float reveal(int slot, int slotCount) {
            return (float) RevealTiming.easeOutQuint(
                RevealTiming.slotProgress(
                    ClientConfig.radialMenu.animation.revealAnimation,
                    slot,
                    slotCount,
                    revealElapsed,
                    ClientConfig.radialMenu.animation.revealDurationMs / 1000.0));
        }

        public float overallReveal(int slotCount) {
            if (slotCount <= 0) {
                double duration = ClientConfig.radialMenu.animation.revealDurationMs / 1000.0;
                if (duration <= 0.0) {
                    return 1.0F;
                }
                return (float) RevealTiming.easeOutQuint(Math.min(1.0, revealElapsed / duration));
            }
            float max = 0.0F;
            for (int slot = 0; slot < slotCount; slot++) {
                max = Math.max(max, reveal(slot, slotCount));
            }
            return max;
        }

        public float hover(int slot) {
            if (slot < 0 || slot >= hoverRaw.length) {
                return 0f;
            }
            return hoverRaw[slot];
        }

        public float push(int slot) {
            return hover(slot) * ClientConfig.radialMenu.animation.hoverPush;
        }
    }

    public static final class RadialWheelRing {

        public final MenuNode menu;

        public final int level;

        public final double startAngle;

        public final double span;

        public final double inner;

        public final double outer;

        public final int slotCount;

        public final int parent;

        public final int parentSlot;

        public RadialWheelRing(MenuNode menu, int level, double startAngle, double span, int slotCount, int parent,
            int parentSlot) {
            this.menu = menu;
            this.level = level;
            this.startAngle = startAngle;
            this.span = span;
            this.slotCount = slotCount;
            this.parent = parent;
            this.parentSlot = parentSlot;
            this.inner = innerRadius(level);
            this.outer = innerRadius(level) + thickness();
        }

        public static RadialWheelRing root(MenuNode menu, int slotCount) {
            return new RadialWheelRing(menu, 0, -RadialGeometry.sectorSpan(slotCount) / 2.0, 360.0, slotCount, -1, -1);
        }

        public static double thickness() {
            return ClientConfig.radialMenu.wheel.outerRadius - ClientConfig.radialMenu.wheel.effectiveInnerRadius();
        }

        public static double innerRadius(int level) {
            return ClientConfig.radialMenu.wheel.effectiveInnerRadius()
                + level * (thickness() + ClientConfig.radialMenu.wheel.inlineRingSpacing);
        }

        public static double outerRadius(int level) {
            return innerRadius(level) + thickness();
        }

        public double midRadius() {
            return (inner + outer) / 2.0;
        }

        public double slotSpan() {
            return RadialGeometry.arcSlotSpan(span, slotCount);
        }

        public double slotStart(int slot) {
            return RadialGeometry.arcSlotStart(slot, slotCount, startAngle, span);
        }

        public double slotCenter(int slot) {
            return RadialGeometry.arcSlotCenter(slot, slotCount, startAngle, span);
        }

        public int slotAt(double angle) {
            return RadialGeometry.slotInArc(angle, startAngle, span, slotCount);
        }

        public MenuNode childAt(int slot) {
            return menu.childAt(slot);
        }
    }
}
