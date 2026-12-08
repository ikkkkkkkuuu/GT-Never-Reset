package com.xyp.gtneverreset.client.gui.radialmenu;

import static com.xyp.gtneverreset.client.radialmenu.render.IconRenderer.ATLAS;
import static com.xyp.gtneverreset.client.radialmenu.render.IconRenderer.FILE_ICONS;
import static com.xyp.gtneverreset.client.radialmenu.render.IconRenderer.HEAD_ICONS;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;

import org.lwjgl.input.Mouse;

import com.xyp.gtneverreset.client.radialmenu.IconSpec;
import com.xyp.gtneverreset.client.radialmenu.profile.ProfileStorage;
import com.xyp.gtneverreset.client.radialmenu.render.IconRenderer;
import com.xyp.gtnrlib.client.render.icon.PotionIcons;
import com.xyp.gtnrlib.client.render.icon.SpriteAtlas;
import com.xyp.gtnrlib.gui.widget.RadialUi;
import com.xyp.gtnrlib.gui.widget.RadialUiCheckbox;
import com.xyp.gtnrlib.gui.widget.RadialUiTabButton;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public class RadialIconPickerGui extends RadialUiScreen {

    private static final int ID_TAB_BASE = 10;
    private static final int ID_COLOR = 20;
    private static final int ID_REFRESH = 21;
    private static final int ID_ORIGINAL = 22;

    private static final int CELL = 20;

    private static final String VANILLA = "minecraft";

    private static final int COLOR_WIDTH = 66;

    private static final int NAME_HEIGHT = 10;

    private final Callback callback;

    private Tab tab = Tab.Items;

    private final List<Entry> itemEntries = new ArrayList<>();
    private final List<Entry> visible = new ArrayList<>();

    private GuiTextField searchField;
    private String query = "";

    private String color = "";

    private boolean originalColors = true;

    private int gridTop;
    private int gridLeft;
    private int columns;
    private int scrollRow;

    public RadialIconPickerGui(Callback callback) {
        this(callback, null);
    }

    /** @param currentColor tint of the icon being replaced, so re-picking does not silently reset it to white */
    public RadialIconPickerGui(Callback callback, String currentColor) {
        this.callback = callback;
        if (currentColor != null && !currentColor.trim()
            .isEmpty()) {
            this.color = currentColor;
        }
    }

    @Override
    protected String titleKey() {
        // #tr gtnr.radialmenu.editor.pick_icon
        // # Pick an icon
        // # zh_CN 选择图标
        return "gtnr.radialmenu.editor.pick_icon";
    }

    @Override
    protected int panelWidth() {
        return 360;
    }

    @Override
    protected void buildControls() {
        if (itemEntries.isEmpty()) {
            loadItems();
        }

        int left = contentLeft();
        int y = contentTop();

        int refreshLeft = contentRight() - RadialUi.ROW;
        int colorLeft = refreshLeft - RadialUi.GAP - COLOR_WIDTH;
        int searchWidth = colorLeft - RadialUi.GAP - left;

        searchField = new GuiTextField(this.fontRendererObj, left + 1, y + 3, searchWidth - 2, 14);
        searchField.setMaxStringLength(64);
        searchField.setText(query);
        searchField.setCursorPositionEnd();
        searchField.setFocused(true);

        GuiButton colorButton = new GuiButton(ID_COLOR, colorLeft, y, COLOR_WIDTH, RadialUi.ROW, "");
        // Only sprites and untinted-by-choice PNGs take a colour; an item or an effect carries its own.
        colorButton.enabled = tab == Tab.Sprites || (tab == Tab.Files && !originalColors);
        this.buttonList.add(colorButton);
        // #tr gtnr.radialmenu.icons.color.tooltip
        // # Tint built-in icons and custom PNGs. Item icons keep their original colors
        // # zh_CN 为内置图标和自定义 PNG 着色；物品图标保持原色
        tooltip(ID_COLOR, I18n.format("gtnr.radialmenu.icons.color.tooltip"));
        // #tr gtnr.radialmenu.icons.refresh
        // # R
        // # zh_CN 刷
        this.buttonList.add(
            new GuiButton(
                ID_REFRESH,
                refreshLeft,
                y,
                RadialUi.ROW,
                RadialUi.ROW,
                I18n.format("gtnr.radialmenu.icons.refresh")));
        // #tr gtnr.radialmenu.icons.refresh.tooltip
        // # Reload PNG files from the icons folder
        // # zh_CN 重新读取图标文件夹中的 PNG 文件
        tooltip(ID_REFRESH, I18n.format("gtnr.radialmenu.icons.refresh.tooltip"));

        y += RadialUi.STEP;

        Tab[] tabs = Tab.values();
        int tabWidth = (contentWidth() - (tabs.length - 1) * 2) / tabs.length;
        for (int i = 0; i < tabs.length; i++) {
            this.buttonList.add(
                new RadialUiTabButton(
                    ID_TAB_BASE + i,
                    left + i * (tabWidth + 2),
                    y,
                    tabWidth,
                    I18n.format(tabs[i].labelKey),
                    tabs[i] == tab));
        }

        int afterTabs = y + RadialUiTabButton.HEIGHT;

        if (tab == Tab.Files) {
            this.buttonList.add(
                new RadialUiCheckbox(
                    ID_ORIGINAL,
                    left,
                    afterTabs + RadialUi.GAP,
                    contentWidth(),
                    // #tr gtnr.radialmenu.icons.original
                    // # Keep the image's own colors
                    // # zh_CN 保持图片原始颜色
                    I18n.format("gtnr.radialmenu.icons.original"),
                    originalColors));
            // #tr gtnr.radialmenu.icons.original.tooltip
            // # Use the PNG colors without applying the sprite tint
            // # zh_CN 使用 PNG 原色，忽略精灵图标的颜色设置
            tooltip(ID_ORIGINAL, I18n.format("gtnr.radialmenu.icons.original.tooltip"));
            afterTabs += RadialUi.STEP;
        }

        // The grid frame starts exactly where the tabs end, so the selected one runs into it.
        gridTop = afterTabs;
        gridLeft = left;
        columns = Math.max(1, contentWidth() / CELL);

        refilter();
        addBottomBar("gui.cancel", null, null);
    }

    /** The hovered name is drawn below the grid, so it gets a line of its own rather than the panel's padding. */
    @Override
    protected int footerHeight() {
        return NAME_HEIGHT;
    }

    private int gridBottom() {
        return viewportBottom();
    }

    private void loadItems() {
        List<String> names = new ArrayList<>();
        for (Object key : Item.itemRegistry.getKeys()) {
            names.add(String.valueOf(key));
        }

        Collections.sort(names, new Comparator<String>() {

            @Override
            public int compare(String left, String right) {
                int byMod = compareMods(domainOf(left), domainOf(right));
                return byMod != 0 ? byMod : registryId(left) - registryId(right);
            }
        });

        for (String name : names) {
            Item item = (Item) Item.itemRegistry.getObject(name);
            if (item == null) {
                continue;
            }
            for (int meta : metasOf(item)) {
                itemEntries.add(new Entry(name, meta, displayName(item, meta)));
            }
        }
    }

    private static List<Integer> metasOf(Item item) {
        List<ItemStack> stacks = new ArrayList<>();
        CreativeTabs[] tabs = null;
        try {
            tabs = item.getCreativeTabs();
        } catch (Throwable broken) {
            // Same class of failure as below: an override that assumes more than a GUI can give it.
        }
        if (tabs == null || tabs.length == 0) {
            // A null tab is what vanilla's own default is called with, and it yields the plain meta-0 stack.
            tabs = new CreativeTabs[] { null };
        }

        for (CreativeTabs creativeTab : tabs) {
            try {
                item.getSubItems(item, creativeTab, stacks);
            } catch (Throwable broken) {
                // getSubItems can reach into world or config state the picker has no business having; the rest of
                // the registry is still worth listing.
            }
        }

        List<Integer> metas = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();
        for (ItemStack stack : stacks) {
            if (stack != null && seen.add(stack.getItemDamage())) {
                metas.add(stack.getItemDamage());
            }
        }
        if (metas.isEmpty()) {
            metas.add(0);
        }
        return metas;
    }

    /** Resolved once, here, because the name comes from the item's own code and that code can throw. */
    private static String displayName(Item item, int meta) {
        try {
            return new ItemStack(item, 1, meta).getDisplayName();
        } catch (Throwable broken) {
            return "";
        }
    }

    private static String domainOf(String name) {
        int colon = name.indexOf(':');
        return colon < 0 ? "" : name.substring(0, colon);
    }

    /** Vanilla leads, because it is what a player reaches for first and what they can name from memory. */
    private static int compareMods(String left, String right) {
        boolean leftVanilla = VANILLA.equals(left);
        boolean rightVanilla = VANILLA.equals(right);
        if (leftVanilla != rightVanilla) {
            return leftVanilla ? -1 : 1;
        }
        return left.compareToIgnoreCase(right);
    }

    private static int registryId(String name) {
        Item item = (Item) Item.itemRegistry.getObject(name);
        return item == null ? Integer.MAX_VALUE : Item.getIdFromItem(item);
    }

    private int rowsVisible() {
        return Math.max(1, (gridBottom() - gridTop - 2) / CELL);
    }

    private void refilter() {
        String needle = query.trim()
            .toLowerCase();
        visible.clear();

        switch (tab) {
            case Items:
                for (Entry entry : itemEntries) {
                    if (matches(entry, needle)) {
                        visible.add(entry);
                    }
                }
                break;
            case Sprites:
                for (SpriteAtlas.Sprite sprite : ATLAS.search(needle)) {
                    visible.add(new Entry(sprite.name, 0, null));
                }
                break;
            case Effects:
                for (String name : PotionIcons.list()) {
                    // Matched on the translated name as well: a player looking for Speed should not have to know
                    // the game calls it potion.moveSpeed.
                    Entry entry = new Entry(name, 0, I18n.format(name));
                    if (matches(entry, needle)) {
                        visible.add(entry);
                    }
                }
                break;
            case Files:
                for (String name : FILE_ICONS.listFiles()) {
                    Entry entry = new Entry(name, 0, null);
                    if (matches(entry, needle)) {
                        visible.add(entry);
                    }
                }
                break;
            case Players:
                fillPlayers(needle);
                break;
            default:
                break;
        }
        clampScroll();
    }

    private void fillPlayers(String needle) {
        Set<String> seen = new HashSet<>();
        List<String> names = new ArrayList<>(HEAD_ICONS.listLoaded());
        names.addAll(HEAD_ICONS.listCached());

        String typed = query.trim();
        if (!typed.isEmpty()) {
            visible.add(new Entry(typed, 0, null));
            seen.add(typed.toLowerCase());
        }
        for (String name : names) {
            if (!seen.add(name.toLowerCase())) {
                continue;
            }
            Entry entry = new Entry(name, 0, null);
            if (matches(entry, needle)) {
                visible.add(entry);
            }
        }
    }

    private static boolean matches(Entry entry, String needle) {
        return needle.isEmpty() || entry.search.contains(needle);
    }

    private void clampScroll() {
        int maxRow = Math.max(0, (visible.size() + columns - 1) / columns - rowsVisible());
        scrollRow = Math.max(0, Math.min(maxRow, scrollRow));
    }

    private String hoverLabel(Entry entry) {
        switch (tab) {
            case Items:
                return entry.label + " (" + entry.id + (entry.meta != 0 ? "#" + entry.meta : "") + ")";
            case Effects:
                return entry.label;
            default:
                return entry.id;
        }
    }

    /** What to say when a tab has nothing in it. */
    private String emptyMessage() {
        switch (tab) {
            case Files:
                // #tr gtnr.radialmenu.icons.no_files
                // # Place PNGs in %s, then press R.
                // # zh_CN 将 PNG 放入 %s，再按 R 刷新。
                return I18n.format(
                    "gtnr.radialmenu.icons.no_files",
                    ProfileStorage.iconsDir()
                        .getPath());
            case Players:
                // #tr gtnr.radialmenu.icons.no_players
                // # Type a player name, or stand near someone to learn their head
                // # zh_CN 输入玩家名称，或站在某人附近以获取其头像
                return I18n.format("gtnr.radialmenu.icons.no_players");
            default:
                // #tr gtnr.radialmenu.icons.no_matches
                // # Nothing matches that search
                // # zh_CN 没有匹配项
                return I18n.format("gtnr.radialmenu.icons.no_matches");
        }
    }

    /** Builds the spec for an entry of the current tab, so drawing and picking cannot disagree about it. */
    private IconSpec specFor(Entry entry) {
        switch (tab) {
            case Sprites:
                return IconSpec.sprite(ATLAS.qualify(entry.id), color);
            case Effects:
                return IconSpec.effect(entry.id);
            case Players:
                return IconSpec.player(entry.id);
            case Files:
                IconSpec file = IconSpec.file(entry.id);
                // Null means untinted, which is how the artwork's own colours survive.
                file.color = originalColors ? null : color;
                return file;
            case Items:
            default:
                return IconSpec.item(entry.id, entry.meta);
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == ID_PRIMARY) {
            onCancel();
            return;
        }
        if (button.id == ID_COLOR) {
            RadialGuiStack.push(new RadialColorPickerGui(color, new RadialColorPickerGui.Result() {

                @Override
                public void onColorPicked(String hex) {
                    color = hex;
                    requestRebuild();
                }
            }));
            return;
        }
        if (button.id == ID_ORIGINAL) {
            ((RadialUiCheckbox) button).toggle();
            originalColors = ((RadialUiCheckbox) button).checked;
            requestRebuild();
            return;
        }
        if (button.id == ID_REFRESH) {
            // Picks up a PNG just dropped into the folder, without restarting the game.
            FILE_ICONS.refresh();
            requestRebuild();
            return;
        }

        int tabIndex = button.id - ID_TAB_BASE;
        Tab[] tabs = Tab.values();
        if (tabIndex >= 0 && tabIndex < tabs.length) {
            tab = tabs[tabIndex];
            scrollRow = 0;
            requestRebuild();
        }
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float partialTicks) {
        searchField.drawTextBox();
        RadialUi.list(gridLeft, gridTop, contentRight(), gridBottom());

        Entry hovered = null;
        int rows = rowsVisible();

        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                int index = (row + scrollRow) * columns + column;
                if (index >= visible.size()) {
                    break;
                }
                int x = gridLeft + 2 + column * CELL;
                int y = gridTop + 2 + row * CELL;

                if (mouseX >= x && mouseX < x + CELL && mouseY >= y && mouseY < y + CELL) {
                    drawRect(x, y, x + CELL, y + CELL, RadialUi.ROW_HOVER);
                    hovered = visible.get(index);
                }
                IconRenderer.draw(specFor(visible.get(index)), x + 2, y + 2);
            }
        }

        if (visible.isEmpty()) {
            this.drawCenteredString(
                this.fontRendererObj,
                EnumChatFormatting.GRAY + emptyMessage(),
                this.width / 2,
                gridTop + 8,
                RadialUi.TEXT);
        }

        if (hovered != null) {
            this.drawCenteredString(
                this.fontRendererObj,
                RadialUi.fit(hoverLabel(hovered), contentWidth()),
                this.width / 2,
                gridBottom() + RadialUi.GAP,
                0xFFFFFF80);
        }
    }

    @Override
    protected void drawOverlay(int mouseX, int mouseY, float partialTicks) {
        for (Object raw : this.buttonList) {
            GuiButton button = (GuiButton) raw;
            if (button.id != ID_COLOR) {
                continue;
            }
            int swatchTop = button.yPosition + 4;
            boolean inherited = color.trim()
                .isEmpty();

            int shown = inherited ? IconRenderer.resolveTint(null) : IconSpec.parseRgb(color, 0xFFFFFF);
            RadialUi.frame(
                button.xPosition + 4,
                swatchTop,
                button.xPosition + 16,
                swatchTop + 12,
                0xFF000000 | shown,
                0xFF000000);

            String label = inherited ? I18n.format("gtnr.radialmenu.editor.inherit") : color;
            this.fontRendererObj.drawString(
                RadialUi.fit(label, button.width - 24),
                button.xPosition + 20,
                button.yPosition + (RadialUi.ROW - 8) / 2,
                button.enabled ? RadialUi.TEXT : RadialUi.TEXT_MUTED);
            return;
        }
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            scrollRow += wheel > 0 ? -1 : 1;
            clampScroll();
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (!isShowing()) {
            return;
        }
        searchField.mouseClicked(mouseX, mouseY, mouseButton);

        if (mouseButton != 0) {
            return;
        }
        int rows = rowsVisible();
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                int index = (row + scrollRow) * columns + column;
                if (index >= visible.size()) {
                    return;
                }
                int x = gridLeft + 2 + column * CELL;
                int y = gridTop + 2 + row * CELL;
                if (mouseX >= x && mouseX < x + CELL && mouseY >= y && mouseY < y + CELL) {
                    callback.onIconPicked(specFor(visible.get(index)));
                    RadialGuiStack.pop();
                    return;
                }
            }
        }
    }

    @Override
    protected boolean handleKey(char typedChar, int keyCode) {
        if (searchField.textboxKeyTyped(typedChar, keyCode)) {
            query = searchField.getText();
            scrollRow = 0;
            refilter();
            return true;
        }
        return false;
    }

    public interface Callback {

        void onIconPicked(IconSpec icon);
    }

    private enum Tab {

        // #tr gtnr.radialmenu.icons.items
        // # Items
        // # zh_CN 物品
        Items("gtnr.radialmenu.icons.items"),
        // #tr gtnr.radialmenu.icons.sprites
        // # Sprites
        // # zh_CN 精灵图
        Sprites("gtnr.radialmenu.icons.sprites"),
        // #tr gtnr.radialmenu.icons.effects
        // # Effects
        // # zh_CN 效果
        Effects("gtnr.radialmenu.icons.effects"),
        // #tr gtnr.radialmenu.icons.files
        // # My PNGs
        // # zh_CN 我的 PNG 文件
        Files("gtnr.radialmenu.icons.files"),
        // #tr gtnr.radialmenu.icons.players
        // # Heads
        // # zh_CN 玩家头像
        Players("gtnr.radialmenu.icons.players");

        private final String labelKey;

        Tab(String labelKey) {
            this.labelKey = labelKey;
        }
    }

    private static final class Entry {

        final String id;
        final int meta;
        final String label;
        final String search;

        Entry(String id, int meta, String label) {
            this.id = id;
            this.meta = meta;
            this.label = label == null || label.isEmpty() ? id : label;
            this.search = (id + ' ' + this.label).toLowerCase();
        }
    }
}
