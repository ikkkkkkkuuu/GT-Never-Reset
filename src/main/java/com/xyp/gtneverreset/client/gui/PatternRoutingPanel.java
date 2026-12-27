package com.xyp.gtneverreset.client.gui;

import static com.xyp.gtneverreset.client.gui.AeStyle.GUI_FILL;
import static com.xyp.gtneverreset.client.gui.AeStyle.GUI_TEXT;
import static com.xyp.gtneverreset.client.gui.AeStyle.GUI_TEXT_BAD;
import static com.xyp.gtneverreset.client.gui.AeStyle.GUI_TEXT_DIM;
import static com.xyp.gtneverreset.client.gui.AeStyle.drawInset;
import static com.xyp.gtneverreset.client.gui.AeStyle.drawItem;
import static com.xyp.gtneverreset.client.gui.AeStyle.drawRaised;
import static com.xyp.gtneverreset.client.gui.AeStyle.drawShadow;
import static com.xyp.gtneverreset.client.gui.AeStyle.drawSlot;
import static com.xyp.gtneverreset.client.gui.AeStyle.drawWindow;
import static com.xyp.gtneverreset.client.gui.EntryText.displayName;
import static com.xyp.gtneverreset.client.gui.EntryText.flagsLine;
import static com.xyp.gtneverreset.client.gui.EntryText.resolveName;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.event.GuiScreenEvent;

import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import com.xyp.gtneverreset.common.gui.container.QuickEncodingTerminalContainer;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.terminal.RecipePoolMatches;
import com.xyp.gtneverreset.common.terminal.RecipePoolMatches.Status;
import com.xyp.gtneverreset.compat.nei.NEIWirelessTerminalConfig;
import com.xyp.gtneverreset.config.ClientConfig;
import com.xyp.gtneverreset.loader.ConfigLoader;

import appeng.items.misc.ItemEncodedPattern;
import codechicken.nei.recipe.GuiRecipe;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ObfuscationReflectionHelper;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/**
 * Pattern terminal side panel in AE2 window style. Built from Forge GUI events and plain buttons; AE2 GUIs are not
 * patched. NEI makes room for the panel via INEIGuiAdapter (see NeiCompat).
 */
public final class PatternRoutingPanel {

    private static final int MAX_W = 204;
    private static final int MIN_W = 150;
    /** Narrowest the panel gets to stay off the terminal on a small screen. */
    private static final int FIT_W = 110;
    /** Candidate row: machine name, CRIB caption (mold/circuit), flags. */
    private static final int ROW_H = 37;
    /**
     * Most rows the player can stretch the list to (settings().routingPanelRows); one more button for a half-scrolled
     * row.
     */
    public static final int MAX_ROWS = 20;
    public static final int MIN_ROWS = 2;
    /** Scroll bar right of the list. */
    private static final int SB_W = 7;
    /** Resize grip in the bottom-right corner. */
    private static final int GRIP = 10;
    /** How much of the way to the target the list moves per frame. */
    private static final float EASE = 0.35f;
    /** Height of a conflict row including its retrieval and replacement controls. */
    private static final int CONF_H = 26;
    private static final int CONF_ROWS = 3;
    private static final int HEADER = 27;
    private static final int FOOTER = 22;
    private static final int MIN_BODY_HEIGHT = 12;
    /** Title-bar room on the right: the "hide full" toggle and the side arrow. */
    private static final int TITLE_BUTTONS = 40;
    /** Current footer height (the status line may wrap). */
    private int footer = FOOTER;

    public static final PatternRoutingPanel INSTANCE = new PatternRoutingPanel();
    private static final int BASE_ID = 0x6A5000;

    private PatternRoutingPanel() {}

    // Terminal and layout
    private GuiContainer gui;
    private int px, py, pw, ph;
    private boolean visible;
    private Background bg;
    private final List<RowButton> rows = new ArrayList<>();
    private final List<ConflictRow> confRows = new ArrayList<>();
    private final List<GuiButton> extractButtons = new ArrayList<>();
    private final List<GuiButton> replaceButtons = new ArrayList<>();
    private GuiButton undo;
    private ScrollBar bar;
    /** Candidate for duplicate retrieval, or conflict for replacement. */
    private PatternRoutingEntry dialogFor;
    private DialogBox dialog;
    private GuiButton dialogYes, dialogNo;
    private RecipePoolMatches observedResult;
    private long actionSentAt;
    private boolean dismissed;
    /** Search field under the title: filters the list by name. */
    private GuiTextField search;
    private String query = "";
    private int searchH;
    private static final int SEARCH_H = 15;
    /** Dragging the scroll bar thumb: mouse offset from the thumb top. */
    private boolean barDragging;
    private int barGrab;
    /** Dragging the resize grip: mouse y and row count when it started. */
    private boolean resizing;
    private int resizeStartY, resizeStartRows;
    /** Title-bar arrow that moves the panel to the other side of the terminal. */
    private GuiButton side;
    /** Title-bar toggle: hide providers without a free slot. */
    private GuiButton hideFull;
    /** Where layoutHorizontal() actually put the panel. */
    private boolean onRight = true;
    /** Dragging the panel by its title: mouse offset from the panel corner. */
    private boolean dragging;
    private int dragDX, dragDY;
    private static final boolean NEI = Loader.isModLoaded("NotEnoughItems");
    // Block positions computed in relayout()
    private int listY, noteY, confY;

    // State
    private String lastKey;
    /** When to send the request for lastKey (ms), -1 = already sent. */
    private long sendAt = -1;
    private static final long DEBOUNCE_MS = 150;
    /** No answer this long after a request: the server most likely lacks the mod (or another channel version). */
    private static final long REPLY_TIMEOUT_MS = 10_000;
    /** When the last list request went out (ms), 0 = none outstanding. */
    private long requestSentAt;
    /** The list as the server sent it; uploads refer to its indexes. */
    private List<PatternRoutingEntry> received = Collections.emptyList();
    /** What the panel shows: {@link #received}, without full providers when they are hidden. */
    private List<PatternRoutingEntry> entries = Collections.emptyList();
    private List<PatternRoutingEntry> conflicts = Collections.emptyList();
    private int conflictOffset;
    private Status note;
    /** List scroll in pixels: shown, and where the wheel/thumb wants it (the list eases toward it). */
    private float scrollPx, scrollTarget;
    private int maxScrollPx;
    /** Height of the list viewport this frame. */
    private int viewH;
    private boolean waiting;
    private String status = "";
    private int statusColor;
    private long statusUntil;
    private String lastActionName;
    /** Pattern the list is shown for (title icon). */
    private ItemStack currentPattern;

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        var current = Minecraft.getMinecraft().currentScreen;
        if (gui != null && current != gui && !(current instanceof GuiRecipe)) {
            gui = null;
            resetList();
            query = "";
            visible = false;
            dismissed = false;
            if (search != null) search.setText("");
            dialogFor = null;
        }
        if (gui != null && current == gui && settings().autoOpenPatternRouting) {
            receiveMatches();
            Status result = terminal().consumePatternUndoResult();
            if (result != null) {
                actionSentAt = 0;
                String message = switch (result) {
                    case UNDONE -> "patternrouter.result.undone";
                    case EXTRACT_FAILED -> "patternrouter.result.invfull";
                    default -> "patternrouter.result.undo_failed";
                };
                setStatus(
                    PatternRoutingText.translate(message),
                    result == Status.UNDONE ? 0x1E7A1E : GUI_TEXT_BAD,
                    4000);
            }
            if (actionSentAt != 0 && System.currentTimeMillis() - actionSentAt >= REPLY_TIMEOUT_MS) {
                actionSentAt = 0;
                ItemStack pattern = findPattern();
                if (pattern != null) request(pattern);
                // #tr gtnr.terminal.routing.panel.status.action_timeout
                // # No reply for the last action. Refreshing the list.
                // # zh_CN 上一次操作未收到回复，正在刷新列表。
                setStatus(I18n.format("gtnr.terminal.routing.panel.status.action_timeout"), GUI_TEXT_BAD, 4000);
            }
            if (search != null) search.updateCursorCounter();
        }
    }

    /** The panel takes the keyboard: its search field has focus or the duplicates question is open. */
    public boolean wantsKeys(Object screen) {
        return screen == gui && gui != null && (dialogFor != null || search != null && search.isFocused());
    }

    boolean isSearchFocused(Object screen) {
        return screen == gui && gui != null && search != null && search.isFocused();
    }

    void focusSearch(Object screen) {
        if (screen == gui && gui != null && search != null && search.getVisible()) {
            search.setFocused(true);
        }
    }

    /**
     * A key in the terminal (from the AE2 GUI mixin): typed into the search field while it has focus, and eaten so AE2,
     * NEI and the inventory key don't act on it. Esc and Enter only leave the field.
     */
    public boolean onKey(Object screen, char typed, int key) {
        if (screen == gui && gui != null && dialogFor != null) {
            // The duplicates question: Enter = yes, Esc = cancel (nothing uploaded), other keys do nothing.
            if (key == org.lwjgl.input.Keyboard.KEY_RETURN) answerDialog(true);
            else if (key == org.lwjgl.input.Keyboard.KEY_ESCAPE) dialogFor = null;
            return true;
        }
        if (screen != gui || gui == null) return false;
        if (key == org.lwjgl.input.Keyboard.KEY_ESCAPE && visible && (search == null || !search.isFocused())) {
            dismissed = true;
            visible = false;
            relayout();
            return true;
        }
        if (search == null || !search.isFocused()) return false;
        if (key == org.lwjgl.input.Keyboard.KEY_ESCAPE || key == org.lwjgl.input.Keyboard.KEY_RETURN) {
            search.setFocused(false);
            return true;
        }
        search.textboxKeyTyped(typed, key);
        if (!search.getText()
            .equals(query)) {
            query = search.getText();
            applyFilter();
            scrollPx = scrollTarget = 0;
        }
        return true;
    }

    @SubscribeEvent
    public void onInitGui(GuiScreenEvent.InitGuiEvent.Post e) {
        if (!isPatternTerm(e.gui)) return;
        boolean restoreSearchFocus = gui == e.gui && search != null && search.isFocused();
        if (gui != e.gui) resetList();
        gui = (GuiContainer) e.gui;
        rows.clear();
        confRows.clear();
        extractButtons.clear();
        replaceButtons.clear();
        bg = new Background(BASE_ID);
        e.buttonList.add(bg);
        for (int i = 0; i <= MAX_ROWS; i++) {
            RowButton b = new RowButton(BASE_ID + 1 + i, i);
            rows.add(b);
            e.buttonList.add(b);
        }
        for (int i = 0; i < CONF_ROWS; i++) {
            ConflictRow c = new ConflictRow(BASE_ID + 30 + i, i);
            confRows.add(c);
            e.buttonList.add(c);
            GuiButton x = new PanelButton(
                BASE_ID + 40 + i,
                52,
                16,
                PatternRoutingText.translate("patternrouter.button.extract"));
            extractButtons.add(x);
            e.buttonList.add(x);
            GuiButton replace = new PanelButton(
                BASE_ID + 50 + i,
                52,
                12,
                PatternRoutingText.translate("patternrouter.button.replace"));
            replaceButtons.add(replace);
            e.buttonList.add(replace);
        }
        undo = new PanelButton(BASE_ID + 101, 46, 16, PatternRoutingText.translate("patternrouter.button.undo"));
        e.buttonList.add(undo);
        search = new GuiTextField(Minecraft.getMinecraft().fontRenderer, 0, 0, 10, 10);
        search.setEnableBackgroundDrawing(false);
        search.setMaxStringLength(48);
        search.setTextColor(0xFFFFFF);
        search.setText(query);
        bar = new ScrollBar(BASE_ID + 100);
        e.buttonList.add(bar);
        side = new PanelButton(BASE_ID + 102, 14, 14, "");
        e.buttonList.add(side);
        hideFull = new PanelButton(BASE_ID + 103, 14, 14, "");
        e.buttonList.add(hideFull);
        // Last: drawn over the list.
        dialog = new DialogBox(BASE_ID + 105);
        e.buttonList.add(dialog);
        PanelButton yes = new PanelButton(
            BASE_ID + 106,
            44,
            16,
            PatternRoutingText.translate("patternrouter.dupes.yes"));
        PanelButton no = new PanelButton(BASE_ID + 107, 44, 16, PatternRoutingText.translate("patternrouter.dupes.no"));
        yes.z = no.z = 310;
        dialogYes = yes;
        dialogNo = no;
        e.buttonList.add(dialogYes);
        e.buttonList.add(dialogNo);
        layoutHorizontal();
        relayout();
        if (restoreSearchFocus && search.getVisible()) search.setFocused(true);
    }

    @SubscribeEvent
    public void onDrawPre(GuiScreenEvent.DrawScreenEvent.Pre e) {
        if (e.gui != gui || gui == null || bg == null) return;
        if (!settings().autoOpenPatternRouting) {
            hide();
            return;
        }
        ItemStack pattern = findPattern();
        if (pattern != null) {
            String key = keyOf(pattern);
            long now = System.currentTimeMillis();
            if (!key.equals(lastKey)) {
                // A fresh pattern is asked for at once; while it keeps changing (x2 / /2 clicks) wait until it
                // stays the same for a moment, so the server gets one request instead of one per click.
                boolean fresh = lastKey == null;
                lastKey = key;
                dismissed = false;
                sendAt = fresh ? now : now + DEBOUNCE_MS;
                entries = received = Collections.emptyList();
                conflicts = Collections.emptyList();
                note = null;
                waiting = true;
            }
            if (sendAt >= 0 && now >= sendAt
                && !((QuickEncodingTerminalGui) gui).routesImportedPatternAutomatically()) {
                request(pattern);
            }
        } else if (lastKey != null) {
            lastKey = null;
            resetList();
        }
        if (pattern != null) currentPattern = pattern;
        visible = !dismissed
            && (pattern != null && !((QuickEncodingTerminalGui) gui).routesImportedPatternAutomatically()
                || terminal().canUndoPatternUpload()
                || System.currentTimeMillis() < statusUntil);
        if (dragging) drag(e.mouseX, e.mouseY);
        if (resizing) resize(e.mouseY);
        if (barDragging) {
            if (Mouse.isButtonDown(0)) scrollToThumb(e.mouseY - barGrab);
            else {
                barDragging = false;
                // Let go: glide to the nearest whole row, no row is left cut by the list edge.
                scrollTarget = Math.round(scrollPx / ROW_H) * ROW_H;
            }
        }
        // Ease toward the target; the thumb drag sets both, so it follows the mouse exactly.
        float d = scrollTarget - scrollPx;
        scrollPx = Math.abs(d) < 0.5f ? scrollTarget : scrollPx + d * EASE;
        if (!dragging) layoutHorizontal();
        relayout();
    }

    /** Grip held: one row more or less per row height the mouse moved; saved on release. */
    private void resize(int my) {
        if (Mouse.isButtonDown(0)) {
            int rows = resizeStartRows + Math.round((my - resizeStartY) / (float) ROW_H);
            settings().routingPanelRows = Math.max(MIN_ROWS, Math.min(rows, MAX_ROWS));
            return;
        }
        resizing = false;
        // Stretched past the screen: keep what fits.
        settings().routingPanelRows = Math.max(MIN_ROWS, Math.min(settings().routingPanelRows, rowsCap));
        ConfigLoader.saveClient();
    }

    /** Thumb top at this y: the matching scroll position. */
    private void scrollToThumb(int thumbY) {
        int room = viewH - thumbHeight();
        float f = room <= 0 ? 0 : (thumbY - listY) / (float) room;
        scrollTarget = scrollPx = Math.max(0, Math.min(1, f)) * maxScrollPx;
    }

    private int thumbHeight() {
        int content = entries.size() * ROW_H;
        return content <= 0 ? viewH : Math.max(12, Math.min(viewH, viewH * viewH / content));
    }

    private int thumbY() {
        return listY + (maxScrollPx <= 0 ? 0 : Math.round((viewH - thumbHeight()) * scrollPx / maxScrollPx));
    }

    /**
     * Mouse wheel over the panel (from the AE2 GUI mixin): scrolls the list and is eaten, so the terminal grid and NEI
     * under it don't scroll too. Returns false when the mouse is elsewhere.
     */
    public boolean onWheel(Object screen, int mx, int my, int dwheel) {
        if (screen != gui || gui == null || !visible || dwheel == 0) return false;
        if (mx < px || mx >= px + pw || my < py || my >= py + ph) return false;
        if (dialogFor != null) return true;
        if (conflicts.size() > confCap && my >= confY && my < confY + confHeight(confCap)) {
            conflictOffset = clamp(conflictOffset - Integer.signum(dwheel), 0, conflicts.size() - confCap);
            relayout();
            return true;
        }
        // A row per notch, always to a whole row: the list glides there and stops with no row cut by its edge.
        int row = Math.round(scrollTarget / ROW_H) - Integer.signum(dwheel);
        scrollTarget = Math.max(0, Math.min(maxScrollPx, row * ROW_H));
        return true;
    }

    /** List index shown in this row button this frame. */
    private int rowIndex(int slot) {
        return (int) scrollPx / ROW_H + slot;
    }

    /** Follow the mouse while the button is held; on release push off NEI's page bar and save. */
    private void drag(int mx, int my) {
        int left = field("guiLeft", "field_147003_i");
        int top = field("guiTop", "field_147009_r");
        if (Mouse.isButtonDown(0)) {
            settings().routingPanelDocked = false;
            settings().routingPanelX = clamp(mx - dragDX, 2, gui.width - pw - 2) - left;
            settings().routingPanelY = clamp(my - dragDY, 2, gui.height - ph - 2) - top;
            layoutHorizontal();
            return;
        }
        dragging = false;
        int y = top + settings().routingPanelY;
        int bar = neiBarBottom(px, pw, y);
        // Dropped onto NEI's page bar: move just below it.
        if (bar > y) settings().routingPanelY = Math.min(bar, gui.height - ph - 2) - top;
        ConfigLoader.saveClient();
    }

    @SubscribeEvent
    public void onDrawPost(GuiScreenEvent.DrawScreenEvent.Post e) {
        if (e.gui != gui || gui == null) return;
        if (!visible) return;
        for (RowButton b : rows) {
            if (b.visible && dialogFor == null && !barDragging && !resizing && b.hovered(e.mouseX, e.mouseY)) {
                PatternRoutingEntry en = entries.get(rowIndex(b.slot));
                List<String> tip = new ArrayList<>();
                tip.add(displayName(en));
                if (!en.providerName.isEmpty()) {
                    // #tr gtnr.terminal.routing.tip.provider_name
                    // # Target: %s
                    // # zh_CN 接收端：%s
                    tip.add(I18n.format("gtnr.terminal.routing.tip.provider_name", en.providerName));
                }
                tip.add(flagsLine(en, true));
                if (en.reasonText != null && !en.reasonText.isEmpty()) {
                    // Why it doesn't fit, wrapped so a long GT message stays readable.
                    for (String line : Minecraft.getMinecraft().fontRenderer
                        .listFormattedStringToWidth(en.reasonText, 220)) tip.add("§c" + line);
                }
                if (en.available) tip.add("§7" + PatternRoutingText.translate("patternrouter.tip.click"));
                tip.add("§7" + PatternRoutingText.translate("patternrouter.tip.highlight"));
                drawTooltip(tip, e.mouseX, e.mouseY);
            }
        }
        for (ConflictRow c : confRows) {
            if (dialogFor == null && c.visible && c.mousePressed(Minecraft.getMinecraft(), e.mouseX, e.mouseY)) {
                drawTooltip(
                    List.of(
                        displayName(conflicts.get(conflictOffset + c.slot)),
                        "§7" + PatternRoutingText.translate("patternrouter.tip.highlight.conflict")),
                    e.mouseX,
                    e.mouseY);
            }
        }
        for (int i = 0; i < extractButtons.size(); i++) {
            GuiButton extract = extractButtons.get(i);
            GuiButton replace = replaceButtons.get(i);
            if (replace.visible && dialogFor == null && AeStyle.isOver(replace, e.mouseX, e.mouseY)) {
                var entry = conflicts.get(conflictOffset + i);
                drawTooltip(
                    List.of(
                        displayName(entry),
                        "§7" + PatternRoutingText.translate("patternrouter.tip.replace", entry.patternSlot + 1)),
                    e.mouseX,
                    e.mouseY);
            }
            if (extract.visible && dialogFor == null && AeStyle.isOver(extract, e.mouseX, e.mouseY)) {
                List<String> tip = new ArrayList<>();
                tip.add(displayName(conflicts.get(conflictOffset + i)));
                tip.add("§7" + PatternRoutingText.translate("patternrouter.tip.extract"));
                drawTooltip(tip, e.mouseX, e.mouseY);
            }
        }
        if (undo != null && undo.visible && dialogFor == null && AeStyle.isOver(undo, e.mouseX, e.mouseY)) {
            List<String> tip = new ArrayList<>();
            for (String key : List.of("patternrouter.tip.undo", "patternrouter.tip.undo_old")) {
                tip.addAll(
                    Minecraft.getMinecraft().fontRenderer
                        .listFormattedStringToWidth("§7" + PatternRoutingText.translate(key), 215));
            }
            drawTooltip(tip, e.mouseX, e.mouseY);
        }
        if (side != null && side.visible && AeStyle.isOver(side, e.mouseX, e.mouseY)) {
            drawTooltip(
                Collections.singletonList(
                    PatternRoutingText
                        .translate(onRight ? "patternrouter.tip.side.left" : "patternrouter.tip.side.right")),
                e.mouseX,
                e.mouseY);
        }
        if (hideFull != null && hideFull.visible && AeStyle.isOver(hideFull, e.mouseX, e.mouseY)) {
            drawTooltip(
                Collections.singletonList(
                    PatternRoutingText.translate(
                        settings().routingHideFull ? "patternrouter.tip.hidefull.on"
                            : "patternrouter.tip.hidefull.off")),
                e.mouseX,
                e.mouseY);
        }
    }

    @SubscribeEvent
    public void onAction(GuiScreenEvent.ActionPerformedEvent.Pre e) {
        if (e.gui != gui || gui == null) return;
        if (!ownsButton(e.button)) return;
        int id = e.button.id;
        e.setCanceled(true);
        if (e.button == bg) return;
        if (actionSentAt != 0) {
            // Wait for the action's refreshed snapshot before accepting another selection.
            setStatus(PatternRoutingText.translate("patternrouter.status.busy"), GUI_TEXT_DIM, 2000);
            return;
        }
        if (dialogFor != null) return;
        if (e.button == undo) {
            if (terminal().canUndoPatternUpload()) {
                actionSentAt = System.currentTimeMillis();
                terminal().requestUndoPatternUpload();
            }
        } else if (e.button == side) {
            settings().routingPreferLeft = onRight;
            settings().routingPanelDocked = true;
            ConfigLoader.saveClient();
            layoutHorizontal();
            relayout();
        } else if (e.button == hideFull) {
            settings().routingHideFull = !settings().routingHideFull;
            ConfigLoader.saveClient();
            applyFilter();
            scrollPx = scrollTarget = 0;
        } else if (replaceButtons.contains(e.button)) {
            int i = conflictOffset + replaceButtons.indexOf(e.button);
            if (i < conflicts.size() && conflicts.get(i).available) dialogFor = conflicts.get(i);
        } else if (e.button instanceof ConflictRow) {
            int i = conflictOffset + ((ConflictRow) e.button).slot;
            if (i < conflicts.size()) highlight(conflicts.get(i));
        } else if (e.button instanceof RowButton && GuiScreen.isShiftKeyDown()) {
            int index = rowIndex(((RowButton) e.button).slot);
            if (index < entries.size()) highlight(entries.get(index));
        } else if (e.button instanceof RowButton) {
            int index = rowIndex(((RowButton) e.button).slot);
            if (index < entries.size()) {
                PatternRoutingEntry picked = entries.get(index);
                if (!picked.available) return;
                if (duplicateCount() > 0) dialogFor = picked;
                else upload(picked, false);
            }
        } else if (extractButtons.contains(e.button)) {
            int i = conflictOffset + extractButtons.indexOf(e.button);
            if (i < conflicts.size() && terminal().requestExtractRecipePoolConflict(i)) {
                lastActionName = displayName(conflicts.get(i));
                actionSentAt = System.currentTimeMillis();
                setStatus(PatternRoutingText.translate("patternrouter.status.extracting"), GUI_TEXT_DIM, 3000);
            }
        }
    }

    /** Only the original duplicate prompt permits an upload when the player chooses No. */
    private void answerDialog(boolean yes) {
        PatternRoutingEntry picked = dialogFor;
        dialogFor = null;
        if (picked == null) return;
        if (conflicts.contains(picked)) {
            if (yes && terminal().requestReplaceRecipePoolConflict(picked.index)) {
                lastActionName = picked.name;
                actionSentAt = System.currentTimeMillis();
                setStatus(PatternRoutingText.translate("patternrouter.status.uploading"), GUI_TEXT_DIM, 3000);
            }
        } else if (entries.contains(picked)) upload(picked, yes);
    }

    private void upload(PatternRoutingEntry picked, boolean removeDupes) {
        if (!terminal().requestRecipePoolMatchUpload(picked.index, removeDupes)) return;
        lastActionName = picked.providerName.isEmpty() ? displayName(picked) : picked.providerName;
        actionSentAt = System.currentTimeMillis();
        setStatus(PatternRoutingText.translate("patternrouter.status.uploading"), GUI_TEXT_DIM, 3000);
    }

    private void highlight(PatternRoutingEntry entry) {
        terminal().requestHighlightRecipePoolProvider(entry.index, conflicts.contains(entry));
        Minecraft.getMinecraft().thePlayer.closeScreen();
    }

    private void receiveMatches() {
        RecipePoolMatches result = terminal().getRecipePoolMatches();
        if (result == null || observedResult == result || sendAt >= 0) return;
        observedResult = result;
        var next = new ArrayList<PatternRoutingEntry>();
        for (int i = 0; i < result.machines()
            .size(); i++) {
            var machine = result.machines()
                .get(i);
            var entry = new PatternRoutingEntry();
            entry.index = i;
            entry.icon = machine.icon();
            entry.name = machine.name();
            entry.providerName = machine.providerName();
            entry.voltage = machine.voltage();
            entry.freeSlots = machine.freeSlots();
            entry.takesCard = !machine.full() && machine.freeSlots() == 0;
            entry.available = machine.available();
            entry.flags = machine.flags();
            entry.dim = machine.dimension();
            entry.x = machine.x();
            entry.y = machine.y();
            entry.z = machine.z();
            entry.reason = machine.reason();
            entry.setupItems = machine.setup();
            EntryText.localize(entry);
            String rating = voltage(machine.voltage());
            if (!rating.isEmpty()) entry.suffix = entry.suffix.isEmpty() ? rating : rating + " " + entry.suffix;
            next.add(entry);
        }
        received = next;
        applyFilter();
        var conflictEntries = new ArrayList<PatternRoutingEntry>();
        for (int i = 0; i < result.conflicts()
            .size(); i++) {
            var conflict = result.conflicts()
                .get(i);
            var entry = new PatternRoutingEntry();
            entry.index = i;
            entry.icon = conflict.icon();
            entry.name = resolveName(conflict.name(), conflict.icon());
            entry.samePattern = conflict.samePattern();
            entry.available = conflict.replaceable();
            entry.patternSlot = conflict.slot();
            entry.suffix = PatternRoutingText.translate(
                entry.samePattern ? "patternrouter.conflict.duplicate" : "patternrouter.conflict.alternative");
            conflictEntries.add(entry);
        }
        conflicts = conflictEntries;
        conflictOffset = 0;
        note = result.status();
        scrollPx = scrollTarget = 0;
        waiting = false;
        requestSentAt = 0;
        if (actionSentAt != 0 || note.isUploaded()) {
            actionSentAt = 0;
            switch (note) {
                case REPLACED -> setStatus(
                    PatternRoutingText.translate("patternrouter.result.replaced", lastActionName),
                    0x1E7A1E,
                    4000);
                case UPLOADED -> setStatus(
                    PatternRoutingText.translate("patternrouter.result.ok", lastActionName),
                    0x1E7A1E,
                    4000);
                case UPLOADED_WITH_EXTRACTION_FAILURE -> setStatus(
                    PatternRoutingText.translate("patternrouter.result.partial", lastActionName),
                    GUI_TEXT_BAD,
                    4000);
                case READY -> setStatus(
                    PatternRoutingText.translate("patternrouter.result.extracted", lastActionName),
                    0x1E7A1E,
                    4000);
                case EXTRACT_FAILED -> setStatus(
                    PatternRoutingText.translate("patternrouter.result.invfull"),
                    GUI_TEXT_BAD,
                    4000);
                default -> setStatus(PatternRoutingText.translate("patternrouter.result.gone"), GUI_TEXT_BAD, 4000);
            }
        }
    }

    private static String voltage(long voltage) {
        if (voltage <= 0) return "";
        int tier = gregtech.api.util.GTUtility.getTier(voltage);
        return gregtech.api.enums.GTValues.VN[tier] + " " + voltage + " EU/t";
    }

    private void applyFilter() {
        String q = query.trim()
            .toLowerCase();
        if (!settings().routingHideFull && q.isEmpty()) {
            entries = received;
            return;
        }
        entries = new ArrayList<>();
        for (PatternRoutingEntry e : received) {
            // Full means all capacity cards in as well: a click on a full interface adds a card first.
            if (settings().routingHideFull && e.freeSlots == 0 && !e.takesCard) continue;
            if (!q.isEmpty() && !plain(displayName(e) + ' ' + e.providerName).contains(q)) continue;
            entries.add(e);
        }
    }

    private static String plain(String s) {
        String t = net.minecraft.util.EnumChatFormatting.getTextWithoutFormattingCodes(s);
        return t == null ? "" : t.toLowerCase();
    }

    /** The search row shows once there is something to search, and stays while a query is typed. */
    private boolean searchShown() {
        return search != null && (received.size() > 1 || !query.isEmpty());
    }

    // ------------------------------------------------------------------ NEI

    public boolean overlaps(GuiContainer g, int x, int y, int w, int h) {
        return g == gui && visible && x < px + pw && x + w > px && y < py + ph && y + h > py;
    }

    public boolean ownsButton(GuiButton button) {
        return button.id >= BASE_ID && button.id <= BASE_ID + 200;
    }

    // ------------------------------------------------------------------ layout

    private static boolean isPatternTerm(GuiScreen g) {
        return g instanceof QuickEncodingTerminalGui;
    }

    /** Minimum y when docked below the 4x4 pattern panel; 2 otherwise. */
    private int dockedMinY = 2;

    /**
     * Width and side. Free-dragged panels move anywhere inside the screen without being pushed back across the
     * terminal. Docked panels sit beside the terminal, falling back under the pattern panel on the right when 4x4 mode
     * narrows the top-right edge.
     */
    private void layoutHorizontal() {
        int left = field("guiLeft", "field_147003_i");
        int xSize = field("xSize", "field_146999_f");
        if (!settings().routingPanelDocked) {
            pw = Math.max(FIT_W, Math.min(MAX_W, gui.width - 4));
            px = clamp(left + settings().routingPanelX, 2, gui.width - pw - 2);
            onRight = px + pw / 2 >= left + xSize / 2;
            dockedMinY = 2;
            return;
        }
        QuickEncodingTerminalGui terminal = (QuickEncodingTerminalGui) gui;
        // The terminal with AE2's button column (left) and cell column (right) is never covered: Minecraft draws
        // slot items after buttons, so they would show through the panel and clicks would reach the slots.
        int rightX = terminal.routingRightEdge();
        int rightSpace = gui.width - rightX - 2;
        int underRightX = terminal.routingRightEdgeBelowPattern();
        int underRightSpace = gui.width - underRightX - 2;
        int patternBottom = terminal.routingPatternBottom();
        boolean canDockUnderPattern = rightSpace < MIN_W && underRightSpace >= FIT_W
            && gui.height - patternBottom - 2 >= minimumHeight(Math.min(MAX_W, underRightSpace));
        int effectiveRightX = canDockUnderPattern ? underRightX : rightX;
        int effectiveRightSpace = canDockUnderPattern ? underRightSpace : rightSpace;
        int leftEdge = terminal.routingLeftEdge();
        int leftSpace = leftEdge - 2;
        boolean preferLeft = settings().routingPreferLeft;
        boolean useRight = preferLeft ? leftSpace < MIN_W && effectiveRightSpace > leftSpace
            : effectiveRightSpace >= MIN_W || effectiveRightSpace >= leftSpace;
        dockedMinY = useRight && canDockUnderPattern ? patternBottom : 2;
        pw = Math.max(FIT_W, Math.min(MAX_W, useRight ? effectiveRightSpace : leftSpace));
        px = useRight ? Math.min(effectiveRightX, gui.width - pw - 2) : Math.max(2, leftEdge - pw);
        onRight = useRight;
    }

    /** Full conflict title, or the short one when it doesn't fit (English is longer). */
    private String conflictTitle(FontRenderer fr, int w) {
        String full = PatternRoutingText.translate("patternrouter.conflict.title", conflicts.size());
        if (fr.getStringWidth(full) <= w) return full;
        return fr
            .trimStringToWidth(PatternRoutingText.translate("patternrouter.conflict.title.short", conflicts.size()), w);
    }

    /** Machine rows and conflict rows that fit on screen this frame (see relayout). */
    private int rowsCap = MIN_ROWS, confCap = CONF_ROWS;

    private int listHeight(int cap) {
        int shown = Math.min(entries.size(), cap);
        return shown * ROW_H + (shown > 0 ? 4 : 0);
    }

    private int confHeight(int cap) {
        int shown = Math.min(conflicts.size(), cap);
        return shown == 0 ? 0 : 14 + shown * CONF_H + (conflicts.size() > cap ? 10 : 0) + 4;
    }

    private int minimumHeight(int panelWidth) {
        FontRenderer fr = Minecraft.getMinecraft().fontRenderer;
        int body = listHeight(1) + confHeight(1) + noteHeight(fr, panelWidth);
        return HEADER + (searchShown() ? SEARCH_H : 0) + Math.max(body, MIN_BODY_HEIGHT) + footerHeight(fr, panelWidth);
    }

    private int noteHeight(FontRenderer fr, int panelWidth) {
        String text = noteText();
        return text.isEmpty() ? 0
            : fr.listFormattedStringToWidth(text, panelWidth - 16)
                .size() * 10 + 4;
    }

    private int footerHeight(FontRenderer fr, int panelWidth) {
        if (System.currentTimeMillis() >= statusUntil || status.isEmpty()) return FOOTER;
        int lines = fr.listFormattedStringToWidth(status, statusWidth(panelWidth))
            .size();
        return Math.max(FOOTER, lines * 10 + 10) + (terminal().canUndoPatternUpload() ? 19 : 0);
    }

    private static int statusWidth(int panelWidth) {
        return panelWidth - 16 - GRIP;
    }

    /** Vertical layout by content: list, note, conflicts, status line. */
    private void relayout() {
        int top = field("guiTop", "field_147009_r");
        FontRenderer fr = Minecraft.getMinecraft().fontRenderer;
        int noteBlock = noteHeight(fr, pw);
        footer = footerHeight(fr, pw);
        // Fit the screen height: fewer conflict rows first ("…and N more"), then fewer machine rows (scrollable).
        searchH = searchShown() ? SEARCH_H : 0;
        int minDockedY = settings().routingPanelDocked ? Math.max(2, dockedMinY) : 2;
        int avail = gui.height - minDockedY - 2 - HEADER - searchH - footer - noteBlock;
        rowsCap = Math.max(MIN_ROWS, Math.min(settings().routingPanelRows, MAX_ROWS));
        confCap = CONF_ROWS;
        while (listHeight(rowsCap) + confHeight(confCap) > avail && confCap > 1) confCap--;
        while (listHeight(rowsCap) + confHeight(confCap) > avail && rowsCap > 1) rowsCap--;
        int shown = Math.min(entries.size(), rowsCap);
        viewH = shown * ROW_H;
        maxScrollPx = Math.max(0, entries.size() * ROW_H - viewH);
        scrollTarget = Math.max(0, Math.min(scrollTarget, maxScrollPx));
        scrollPx = Math.max(0, Math.min(scrollPx, maxScrollPx));
        boolean scrollable = maxScrollPx > 0;
        int confShown = Math.min(conflicts.size(), confCap);
        conflictOffset = Math.min(conflictOffset, conflicts.size() - confShown);
        int confBlock = confHeight(confCap);

        int listBlock = listHeight(rowsCap);
        int body = listBlock + noteBlock + confBlock;
        ph = HEADER + searchH + Math.max(body, MIN_BODY_HEIGHT) + footer;
        if (!settings().routingPanelDocked) {
            py = clamp(top + settings().routingPanelY, 2, gui.height - ph - 2);
        } else {
            py = Math.max(minDockedY, Math.min(Math.max(top, minDockedY), gui.height - ph - 2));
            // Move below NEI's page bar when the panel still fits on screen.
            int barBottom = neiBarBottom(px, pw, py);
            if (barBottom + ph <= gui.height - 2) py = Math.max(py, barBottom);
        }
        listY = py + HEADER + searchH;
        if (search != null) {
            search.xPosition = px + 9;
            search.yPosition = py + HEADER + 2;
            search.width = pw - 18;
            search.height = 10;
            search.setVisible(visible && searchH > 0);
            if (!search.getVisible()) search.setFocused(false);
        }
        noteY = listY + listBlock;
        confY = noteY + noteBlock;

        bg.xPosition = px;
        bg.yPosition = py;
        bg.width = pw;
        bg.height = ph;
        bg.visible = visible;
        int offset = (int) scrollPx % ROW_H;
        for (RowButton b : rows) {
            int y = listY + b.slot * ROW_H - offset;
            b.xPosition = px + 5;
            b.yPosition = y;
            b.width = pw - 10 - (scrollable ? SB_W + 1 : 0);
            b.height = ROW_H - 1;
            b.visible = visible && rowIndex(b.slot) < entries.size() && y < listY + viewH;
        }
        bar.xPosition = px + pw - 5 - SB_W;
        bar.yPosition = listY;
        bar.width = SB_W;
        bar.height = viewH;
        bar.visible = visible && scrollable;
        for (int i = 0; i < CONF_ROWS; i++) {
            ConflictRow c = confRows.get(i);
            GuiButton x = extractButtons.get(i);
            GuiButton replace = replaceButtons.get(i);
            boolean on = visible && i < confShown;
            c.xPosition = px + 5;
            c.yPosition = confY + 14 + i * CONF_H;
            c.width = pw - 10;
            c.height = CONF_H - 1;
            c.visible = on;
            replace.visible = on && conflicts.get(conflictOffset + i).available;
            int labelWidth = Math.max(fr.getStringWidth(x.displayString), fr.getStringWidth(replace.displayString));
            x.width = replace.width = clamp(labelWidth + 10, 29, 52);
            x.xPosition = px + pw - 7 - x.width;
            x.height = replace.visible ? 12 : 16;
            x.yPosition = c.yPosition + (replace.visible ? 0 : (CONF_H - 1 - x.height) / 2);
            x.visible = on;
            replace.xPosition = x.xPosition;
            replace.yPosition = c.yPosition + 13;
        }
        undo.xPosition = px + 6;
        undo.yPosition = py + ph - 20;
        undo.visible = visible && terminal().canUndoPatternUpload();
        side.xPosition = px + pw - 5 - side.width;
        side.yPosition = py + 6;
        side.displayString = onRight ? "◀" : "▶";
        side.visible = visible;
        hideFull.xPosition = side.xPosition - 2 - hideFull.width;
        hideFull.yPosition = side.yPosition;
        hideFull.displayString = settings().routingHideFull ? "■" : "□";
        hideFull.visible = visible;
        // NEI hides its item slots under every button of the GUI and ignores GuiButton.visible: park the hidden
        // ones off screen, or NEI keeps a hole where the panel was.
        park(bg);
        for (GuiButton b : rows) park(b);
        for (GuiButton b : confRows) park(b);
        for (GuiButton b : extractButtons) park(b);
        for (GuiButton b : replaceButtons) park(b);
        park(undo);
        park(bar);
        layoutDialog();
        park(side);
        park(hideFull);
        // Refresh NEI's slot mask right away when the panel appears, disappears, moves or resizes.
        long key = visible ? (((long) px & 0xFFFF) << 48) | (((long) py & 0xFFFF) << 32) | ((long) pw << 16) | ph : -1;
        if (NEI && key != neiLayoutKey && !dragging) {
            neiLayoutKey = key;
            NEIWirelessTerminalConfig.refreshItemPanelLayout();
        }
    }

    private static void park(GuiButton b) {
        if (b != null && !b.visible) {
            b.xPosition = -10000;
            b.yPosition = -10000;
        }
    }

    /** Panel area NEI's mask was last refreshed for (-1: no panel). */
    private long neiLayoutKey = Long.MIN_VALUE;

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(v, Math.max(min, max)));
    }

    /** Bottom (plus a gap) of the lowest NEI page bar the panel at (x, y) would cover; 0 if none or no NEI. */
    private int neiBarBottom(int x, int w, int y) {
        if (!NEI) return 0;
        int bottom = 0;
        for (int[] r : NEIWirelessTerminalConfig.routingPageBars()) {
            boolean overlapX = x < r[0] + r[2] && x + w > r[0];
            boolean overlapY = r[1] < y + ph && r[1] + r[3] + 2 > y;
            if (overlapX && overlapY) bottom = Math.max(bottom, r[1] + r[3] + 2);
        }
        return bottom;
    }

    private int field(String dev, String srg) {
        Integer v = ObfuscationReflectionHelper.getPrivateValue(GuiContainer.class, gui, dev, srg);
        return v == null ? 0 : v;
    }

    // ------------------------------------------------------------------ logic

    /**
     * The encoded pattern in the terminal's output slot (slot 1 of its pattern inventory, the one the server reads).
     * Ghost slots of the crafting grid may show an encoded pattern as an ingredient: never take those.
     */
    private static ClientConfig.WirelessTerminal settings() {
        return ClientConfig.wirelessTerminal;
    }

    private QuickEncodingTerminalContainer terminal() {
        return (QuickEncodingTerminalContainer) gui.inventorySlots;
    }

    private ItemStack findPattern() {
        ItemStack stack = terminal().getEncodedPatternOutput();
        return stack != null && stack.getItem() instanceof ItemEncodedPattern ? stack : null;
    }

    private static String keyOf(ItemStack pattern) {
        return pattern.stackSize + ":" + pattern.getTagCompound();
    }

    private void request(ItemStack pattern) {
        sendAt = -1;
        actionSentAt = 0;
        var map = PatternRecipeMap.resolve(PatternRecipeMap.name(pattern));
        terminal().requestRecipePoolMatches(
            map == null ? "" : map.unlocalizedName,
            map == null ? "" : PatternRoutingText.translate(map.getDefaultRecipeCategory().unlocalizedName));
        observedResult = null;
        requestSentAt = System.currentTimeMillis();
        entries = received = Collections.emptyList();
        conflicts = Collections.emptyList();
        note = null;
        waiting = true;
    }

    private void resetList() {
        // Ask again for the same pattern next time; otherwise a reopened terminal showed an empty panel.
        lastKey = null;
        sendAt = -1;
        entries = received = Collections.emptyList();
        conflicts = Collections.emptyList();
        note = null;
        waiting = false;
        requestSentAt = 0;
        actionSentAt = 0;
        scrollPx = scrollTarget = 0;
        barDragging = resizing = false;
    }

    void hide() {
        if (!visible && lastKey == null && dialogFor == null && statusUntil == 0) return;
        visible = false;
        dismissed = false;
        dragging = false;
        dialogFor = null;
        currentPattern = null;
        statusUntil = 0;
        if (search != null) search.setFocused(false);
        resetList();
        if (gui != null && bg != null) relayout();
    }

    private void setStatus(String text, int color, long ms) {
        status = text;
        statusColor = color;
        statusUntil = System.currentTimeMillis() + ms;
    }

    private String noteText() {
        if (waiting && requestSentAt > 0 && System.currentTimeMillis() - requestSentAt > REPLY_TIMEOUT_MS) {
            return PatternRoutingText.translate("patternrouter.note.noreply");
        }
        if (waiting) return PatternRoutingText.translate("patternrouter.note.waiting");
        if (note == Status.UNFORMED) return PatternRoutingText.translate("patternrouter.note.unformed");
        if (note == Status.NO_PATTERN) return PatternRoutingText.translate("patternrouter.note.nopattern");
        if (note == null || note.isUploaded() || !entries.isEmpty()) return "";
        if (!received.isEmpty() && !query.trim()
            .isEmpty()) return PatternRoutingText.translate("patternrouter.note.nomatch");
        return received.isEmpty() ? PatternRoutingText.translate("patternrouter.note.empty")
            : PatternRoutingText.translate("patternrouter.note.allfull");
    }

    private void drawTooltip(List<String> lines, int x, int y) {
        AeStyle.drawTooltip(lines, x, y, gui.width, gui.height);
    }

    /** Panel window, title, note, conflict header, status line. Drawn first. */
    private class Background extends GuiButton {

        Background(int id) {
            super(id, 0, 0, 1, 1, "");
            this.enabled = false;
        }

        @Override
        public void drawButton(Minecraft mc, int mx, int my) {
            if (!visible) return;
            FontRenderer fr = mc.fontRenderer;
            drawShadow(xPosition, yPosition, width, height);
            drawWindow(xPosition, yPosition, width, height);
            // Title: the pattern being uploaded in a slot, plus the caption.
            int tx = xPosition + 8;
            if (currentPattern != null) {
                drawSlot(xPosition + 5, yPosition + 4);
                drawItem(mc, currentPattern, xPosition + 6, yPosition + 5);
                tx = xPosition + 27;
            }
            int titleRoom = xPosition + width - TITLE_BUTTONS - tx;
            String title = PatternRoutingText.translate("patternrouter.title");
            if (fr.getStringWidth(title) > titleRoom) title = PatternRoutingText.translate("patternrouter.title.short");
            fr.drawString(ellipsize(fr, title, titleRoom), tx, yPosition + 9, GUI_TEXT);
            boolean statusShown = System.currentTimeMillis() < statusUntil && !status.isEmpty();
            if (entries.size() > rowsCap && !statusShown) {
                // Position in the footer, left of the resize grip (the title keeps its room).
                int first = rowIndex(0) + 1;
                String page = first + "-" + Math.min(first + rowsCap - 1, entries.size()) + "/" + entries.size();
                fr.drawString(
                    page,
                    xPosition + width - GRIP - 6 - fr.getStringWidth(page),
                    yPosition + height - footer + 7,
                    GUI_TEXT_DIM);
            }
            int shown = Math.min(entries.size(), rowsCap);
            if (shown > 0) drawInset(xPosition + 4, listY - 1, width - 8, shown * ROW_H + 1);
            drawGrip(xPosition + width - GRIP - 3, yPosition + height - GRIP - 3, resizing || overGrip(mx, my));
            if (search != null && search.getVisible()) {
                // Search row under the title, inset like AE2's own search box.
                drawInset(xPosition + 5, yPosition + HEADER - 1, width - 10, SEARCH_H - 2);
                search.drawTextBox();
                if (search.getText()
                    .isEmpty() && !search.isFocused()) {
                    fr.drawString(
                        PatternRoutingText.translate("patternrouter.search.hint"),
                        search.xPosition,
                        search.yPosition + 1,
                        0xC8C8C8);
                }
            }
            String n = noteText();
            if (!n.isEmpty()) {
                List<String> wrapped = fr.listFormattedStringToWidth(n, width - 16);
                for (int i = 0; i < wrapped.size(); i++) {
                    fr.drawString(wrapped.get(i), xPosition + 8, noteY + i * 10, GUI_TEXT_DIM);
                }
            }
            int confShown = Math.min(conflicts.size(), confCap);
            if (confShown > 0) {
                fr.drawString(conflictTitle(fr, width - 16), xPosition + 8, confY + 3, GUI_TEXT_BAD);
                drawInset(xPosition + 4, confY + 13, width - 8, confShown * CONF_H + 1);
                if (conflicts.size() > confCap) {
                    fr.drawString(
                        PatternRoutingText.translate(
                            "patternrouter.conflict.more",
                            conflictOffset + 1,
                            conflictOffset + confShown,
                            conflicts.size()),
                        xPosition + 8,
                        confY + 15 + confShown * CONF_H,
                        GUI_TEXT_DIM);
                }
            }
            if (System.currentTimeMillis() < statusUntil && !status.isEmpty()) {
                List<String> lines = fr.listFormattedStringToWidth(status, statusWidth(width));
                for (int i = 0; i < lines.size(); i++) {
                    fr.drawString(lines.get(i), xPosition + 8, yPosition + height - footer + 6 + i * 10, statusColor);
                }
            }
        }

        /** A press on the title bar (not on the side arrow) starts dragging; never counts as a button click. */
        @Override
        public boolean mousePressed(Minecraft mc, int mx, int my) {
            if (dialogFor != null) {
                // The panel background is visited before the list rows and dialog buttons.
                if (dialogYes.visible && AeStyle.isOver(dialogYes, mx, my)) answerDialog(true);
                else if (dialogNo.visible && AeStyle.isOver(dialogNo, mx, my)) answerDialog(false);
                else if (!AeStyle.isOver(dialog, mx, my)) dialogFor = null;
                return true;
            }
            boolean inTitle = visible && mx >= xPosition
                && mx < xPosition + width
                && my >= yPosition
                && my < yPosition + HEADER;
            boolean onArrow = side != null && AeStyle.isOver(side, mx, my)
                || hideFull != null && AeStyle.isOver(hideFull, mx, my);
            // Any click: focus the search field when on it, leave it otherwise.
            if (search != null && search.getVisible()) search.mouseClicked(mx, my, 0);
            if (visible && overGrip(mx, my)) {
                resizing = true;
                resizeStartY = my;
                resizeStartRows = rowsCap;
                return false;
            }
            if (inTitle && !onArrow) {
                dragging = true;
                dragDX = mx - px;
                dragDY = my - py;
            }
            return false;
        }
    }

    /** Candidate row: machine icon slot, name, CRIB caption, flags. */
    private class RowButton extends GuiButton {

        final int slot;

        RowButton(int id, int slot) {
            super(id, 0, 0, 1, 1, "");
            this.slot = slot;
        }

        /** Over the row and inside the list: a half-scrolled row's hidden part takes no hover or click. */
        boolean hovered(int mx, int my) {
            return AeStyle.isOver(this, mx, my) && my >= listY && my < listY + viewH;
        }

        @Override
        public boolean mousePressed(Minecraft mc, int mx, int my) {
            return enabled && visible && dialogFor == null && hovered(mx, my);
        }

        @Override
        public void drawButton(Minecraft mc, int mx, int my) {
            if (!visible || rowIndex(slot) >= entries.size()) return;
            withClip(mc, xPosition, listY, width, viewH, () -> drawRow(mc, mx, my));
        }

        private void drawRow(Minecraft mc, int mx, int my) {
            PatternRoutingEntry e = entries.get(rowIndex(slot));
            boolean hover = hovered(mx, my) && !barDragging && !resizing;
            boolean pressed = hover && org.lwjgl.input.Mouse.isButtonDown(0);
            // Raised tile; bluish highlight on hover like AE2 selection.
            drawRaised(xPosition + 1, yPosition + 1, width - 2, height - 2, hover ? 0xFFD3DCE8 : GUI_FILL, pressed);
            int stripe = (e.flags & PatternRoutingEntry.SETUP_FITS) != 0 ? 0xFF2E9E2E
                : (e.flags & PatternRoutingEntry.SETUP_CONFLICTS) != 0 ? 0xFFC03030
                    : (e.flags & PatternRoutingEntry.RECIPE_MATCH) != 0 ? 0xFF4A7FC0 : 0xFF8B8B8B;
            drawRect(xPosition + 2, yPosition + 2, xPosition + 5, yPosition + height - 2, stripe);
            drawRect(xPosition + 2, yPosition + 2, xPosition + 3, yPosition + height - 2, 0x40FFFFFF);
            int sy = yPosition + (height - 18) / 2;
            drawSlot(xPosition + 7, sy);
            drawItem(mc, e.icon, xPosition + 8, sy + 1);
            if (hover) drawRect(xPosition + 8, sy + 1, xPosition + 24, sy + 17, 0x60FFFFFF);
            FontRenderer fr = mc.fontRenderer;
            int tx = xPosition + 29, tw = width - 33;
            int reserved = Math.min(fr.getStringWidth(e.name), tw / 2);
            String providerLabel = e.providerName.isEmpty() ? ""
                : ellipsize(fr, e.providerName, Math.max(0, tw - reserved - 4));
            int providerWidth = fr.getStringWidth(providerLabel);
            int titleWidth = providerLabel.isEmpty() ? tw : tw - providerWidth - 4;
            boolean hasSuffix = e.suffix != null && !e.suffix.isEmpty();
            if (providerLabel.isEmpty() && !hasSuffix && fr.getStringWidth(e.name) > tw) {
                // No caption: the long name gets the second line too.
                List<String> lines = fr.listFormattedStringToWidth(e.name, tw);
                fr.drawString(lines.get(0), tx, yPosition + 4, GUI_TEXT);
                String rest = e.name.substring(
                    Math.min(
                        e.name.length(),
                        lines.get(0)
                            .length()))
                    .trim();
                fr.drawString(ellipsize(fr, rest, tw), tx, yPosition + 14, GUI_TEXT);
            } else {
                fr.drawString(ellipsize(fr, e.name, titleWidth), tx, yPosition + 4, GUI_TEXT);
                if (!providerLabel.isEmpty()) {
                    fr.drawString(providerLabel, tx + tw - providerWidth, yPosition + 4, GUI_TEXT_DIM);
                }
                if (hasSuffix) fr.drawString(ellipsize(fr, e.suffix, tw), tx, yPosition + 14, GUI_TEXT_DIM);
            }
            fr.drawString(ellipsize(fr, flagsLine(e, fr, tw), tw), tx, yPosition + 25, GUI_TEXT_DIM);
        }
    }

    /** Scroll bar: inset track, raised thumb; a press on the track jumps there, a drag moves the list with it. */
    private class ScrollBar extends GuiButton {

        ScrollBar(int id) {
            super(id, 0, 0, 1, 1, "");
        }

        @Override
        public void drawButton(Minecraft mc, int mx, int my) {
            if (!visible) return;
            drawInset(xPosition, yPosition, width, height);
            boolean hot = barDragging || AeStyle.isOver(this, mx, my);
            drawRaised(xPosition, thumbY(), width, thumbHeight(), hot ? 0xFFD3DCE8 : GUI_FILL, false);
        }

        @Override
        public boolean mousePressed(Minecraft mc, int mx, int my) {
            if (!visible || dialogFor != null || !AeStyle.isOver(this, mx, my)) return false;
            int top = thumbY(), h = thumbHeight();
            barGrab = my >= top && my < top + h ? my - top : h / 2;
            barDragging = true;
            scrollToThumb(my - barGrab);
            return false; // no click sound, no action
        }
    }

    /**
     * The fold button goes under the last button of AE2's column next to the terminal, with AE2's own spacing; if that
     * runs off the screen, under the outer column. AE2 lays the columns out by terminal size and screen, so this is
     * worked out from where its buttons actually are.
     */
    private void layoutDialog() {
        if (dialog == null) return;
        if (dialogFor != null && (!visible || !entries.contains(dialogFor) && !conflicts.contains(dialogFor)))
            dialogFor = null;
        boolean on = visible && dialogFor != null;
        FontRenderer fr = Minecraft.getMinecraft().fontRenderer;
        int w = pw - 16;
        int lines = on ? fr.listFormattedStringToWidth(dialogText(), w - 12)
            .size() : 0;
        int h = 8 + lines * 10 + 4 + 16 + 6;
        dialog.xPosition = px + 8;
        dialog.width = w;
        dialog.height = h;
        dialog.yPosition = Math.max(py + HEADER, Math.min(listY + 6, py + ph - footer - h));
        dialog.visible = on;
        dialogYes.width = dialogNo.width = Math.min(44, (w - 18) / 2);
        dialogYes.yPosition = dialogNo.yPosition = dialog.yPosition + h - 16 - 6;
        dialogYes.xPosition = dialog.xPosition + w / 2 - dialogYes.width - 3;
        dialogNo.xPosition = dialog.xPosition + w / 2 + 3;
        dialogYes.visible = dialogNo.visible = on;
        park(dialog);
        park(dialogYes);
        park(dialogNo);
    }

    private String dialogText() {
        if (conflicts.contains(dialogFor)) return PatternRoutingText.translate(
            "patternrouter.replace.ask",
            ellipsize(Minecraft.getMinecraft().fontRenderer, dialogFor.name, pw - 30),
            dialogFor.patternSlot + 1);
        return PatternRoutingText.translate("patternrouter.dupes.ask", duplicateCount()) + "\n§8"
            + PatternRoutingText.translate("patternrouter.dupes.hint");
    }

    private long duplicateCount() {
        return conflicts.stream()
            .filter(entry -> entry.samePattern)
            .count();
    }

    /** Raised box with the duplicates question; the panel behind is dimmed. */
    private class DialogBox extends GuiButton {

        DialogBox(int id) {
            super(id, 0, 0, 1, 1, "");
            this.enabled = false;
        }

        @Override
        public void drawButton(Minecraft mc, int mx, int my) {
            if (!visible) return;
            GL11.glTranslatef(0, 0, 300); // over the item icons of the rows
            drawRect(px + 1, py + 1, px + pw - 1, py + ph - 1, 0x80202020);
            drawShadow(xPosition, yPosition, width, height);
            drawWindow(xPosition, yPosition, width, height);
            FontRenderer fr = mc.fontRenderer;
            List<String> lines = fr.listFormattedStringToWidth(dialogText(), width - 12);
            for (int i = 0; i < lines.size(); i++) {
                fr.drawString(lines.get(i), xPosition + 6, yPosition + 8 + i * 10, GUI_TEXT);
            }
            GL11.glTranslatef(0, 0, -300);
        }
    }

    /** Bottom-right corner where the grip is. */
    private boolean overGrip(int mx, int my) {
        int gx = px + pw - GRIP - 3, gy = py + ph - GRIP - 3;
        return mx >= gx && mx < gx + GRIP && my >= gy && my < gy + GRIP;
    }

    /** Diagonal ridges like a window resize corner. */
    private static void drawGrip(int x, int y, boolean hot) {
        int dark = hot ? 0xFF2A2A2A : AeStyle.BEVEL_DARK;
        for (int i = 0; i < GRIP; i++) {
            for (int k = 0; k < 3; k++) {
                int d = GRIP - 1 - k * 3; // ridge: x + y == d
                int j = d - i;
                if (j < 0 || j >= GRIP) continue;
                GuiButton.drawRect(x + i, y + j, x + i + 1, y + j + 1, dark);
                if (i + 1 < GRIP && j + 1 < GRIP) {
                    GuiButton.drawRect(x + i + 1, y + j, x + i + 2, y + j + 1, AeStyle.BEVEL_LIGHT);
                }
            }
        }
    }

    /** Draws only inside this rectangle (GUI coordinates). */
    private static void withClip(Minecraft mc, int x, int y, int w, int h, Runnable draw) {
        ScaledResolution sr = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
        int f = sr.getScaleFactor();
        boolean was = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(x * f, mc.displayHeight - (y + h) * f, Math.max(0, w * f), Math.max(0, h * f));
        try {
            draw.run();
        } finally {
            if (!was) GL11.glDisable(GL11.GL_SCISSOR_TEST);
        }
    }

    /** The text cut to this width, ending in "…" when something was cut. */
    static String ellipsize(FontRenderer fr, String s, int w) {
        if (s == null || fr.getStringWidth(s) <= w) return s == null ? "" : s;
        String dots = "…";
        return fr.trimStringToWidth(s, Math.max(0, w - fr.getStringWidth(dots))) + dots;
    }

    /** Conflict row: machine that already holds a pattern for this output. The Extract button is separate. */
    private class ConflictRow extends GuiButton {

        final int slot;

        ConflictRow(int id, int slot) {
            super(id, 0, 0, 1, 1, "");
            this.slot = slot;
            this.enabled = false;
        }

        @Override
        public void drawButton(Minecraft mc, int mx, int my) {
            if (!visible || conflictOffset + slot >= conflicts.size()) return;
            PatternRoutingEntry e = conflicts.get(conflictOffset + slot);
            drawRaised(xPosition + 1, yPosition + 1, width - 2, height - 2, 0xFFD9CDB8, false);
            drawRect(
                xPosition + 2,
                yPosition + 2,
                xPosition + 5,
                yPosition + height - 2,
                e.samePattern ? 0xFFBC4232 : 0xFFD08A1E);
            int end = extractButtons.get(slot).xPosition - 3;
            int tx = xPosition + 8;
            if (end - tx >= 55) {
                int sy = yPosition + (height - 18) / 2;
                drawSlot(xPosition + 7, sy);
                drawItem(mc, e.icon, xPosition + 8, sy + 1);
                tx += 21;
            }
            FontRenderer fr = mc.fontRenderer;
            int tw = end - tx;
            fr.drawString(ellipsize(fr, e.name, tw), tx, yPosition + 4, GUI_TEXT);
            String number = "#" + (e.patternSlot + 1);
            String detail = number + " " + e.suffix;
            fr.drawString(fr.getStringWidth(detail) <= tw ? detail : number, tx, yPosition + 14, GUI_TEXT_DIM);
        }

        /** A click on the row (the Extract button is a separate button) highlights the old pattern's interface. */
        @Override
        public boolean mousePressed(Minecraft mc, int mx, int my) {
            return visible && mx >= xPosition
                && my >= yPosition
                && mx < extractButtons.get(slot).xPosition
                && my < yPosition + height;
        }

        @Override
        public void func_146113_a(net.minecraft.client.audio.SoundHandler handler) {
            // no click sound for a highlight
        }
    }
}
