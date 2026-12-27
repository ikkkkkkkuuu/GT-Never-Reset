package com.xyp.gtneverreset.client.projector;

import static com.xyp.gtneverreset.client.projector.ProjectorWidgets.ROW;
import static com.xyp.gtneverreset.client.projector.ProjectorWidgets.column;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.StringValue;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.github.bsideup.jabel.Desugar;
import com.gtnewhorizon.gtnhlib.util.data.ItemId;
import com.xyp.gtneverreset.common.projector.ProjectorMachines;
import com.xyp.gtneverreset.compat.nech.ReworkSearch;
import com.xyp.gtneverreset.config.ClientConfig;
import com.xyp.gtnrlib.gui.theme.AE2Theme;
import com.xyp.gtnrlib.gui.widget.GhostItemSlot;
import com.xyp.gtnrlib.gui.widget.IconRowList;
import com.xyp.gtnrlib.gui.widget.IconRowList.Row;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import it.unimi.dsi.fastutil.ints.Int2IntLinkedOpenHashMap;

@SideOnly(Side.CLIENT)
public class ProjectorMachineTab {

    private static final String LANG = ProjectorGui.LANG;
    private static List<Machine> machineOrder;
    private static String machineLanguage;
    private static final int RECENT_LIMIT = 5;
    private static final Set<String> ambiguousNames = new HashSet<>();

    private final ProjectorGui gui;
    private final ReworkSearch pinyin = new ReworkSearch();
    private final GhostItemSlot machineSlot = new GhostItemSlot();
    private final IconRowList machineList = new IconRowList(this::machineRows);
    private Int2IntLinkedOpenHashMap carried = new Int2IntLinkedOpenHashMap();
    private String search = "";
    private int inventoryVersion;
    private MachineRowsKey machineRowsKey;
    private List<Row> machineRows = Collections.emptyList();

    @Desugar
    private record Machine(int id, ItemStack stack, String name, String searchName, String aliases) {}

    @Desugar
    private record MachineRowsKey(String search, int machine, int inventory, String language) {}

    public ProjectorMachineTab(ProjectorGui gui) {
        this.gui = gui;
    }

    public Flow build() {
        TextFieldWidget field = new TextFieldWidget().setMaxLength(64)
            .name("projector_machine_search")
            // #tr gtneverreset.projector.gui.search
            // # Search machines
            // # zh_CN 搜索机器
            .hintText(StatCollector.translateToLocal(LANG + "search"));
        field.autoUpdateOnChange(true)
            .value(new StringValue.Dynamic(() -> search, text -> {
                if (search.equals(text)) return;
                search = text;
                machineList.scrollToTop();
            }));
        machineSlot.clearable(false)
            .filter(this::acceptsController)
            .onChange(item -> {
                ItemStack stack = item.toStack();
                if (ProjectorMachines.isRitualMaster(stack)) {
                    // The block alone does not specify a ritual. Filter the catalog without changing the plan.
                    search = stack.getDisplayName();
                    field.setText(search);
                    machineList.scrollToTop();
                    showMachine();
                } else gui.selectMachine(ProjectorMachines.supportedIdOf(stack));
            });
        showMachine();
        int width = ProjectorGui.RIGHT_WIDTH, height = ProjectorGui.PAGE_HEIGHT;
        return column().size(width, height)
            .childPadding(4)
            .child(
                Flow.row()
                    .size(width, ROW)
                    .childPadding(4)
                    .child(machineSlot)
                    .child(
                        column().size(width - ROW - 4, ROW)
                            .child(
                                IKey.dynamic(this::machineName)
                                    .asWidget()
                                    .alignment(Alignment.CenterLeft)
                                    .widthRel(1f)
                                    .height(ROW / 2))
                            .child(
                                // #tr gtneverreset.projector.gui.drag_hint
                                // # Drag controller · Right-click to favorite
                                // # zh_CN 拖入控制器 · 右键收藏
                                IKey.lang(LANG + "drag_hint")
                                    .asWidget()
                                    .color(gui.muted)
                                    .alignment(Alignment.CenterLeft)
                                    .widthRel(1f)
                                    .height(ROW / 2))))
            .child(
                field.width(gui.wellWidth)
                    .height(AE2Theme.TEXT_FIELD_HEIGHT))
            .child(machineList.size(width, height - ROW - AE2Theme.TEXT_FIELD_HEIGHT - 8));
    }

    void remember(int id) {
        if (id <= 0) return;
        int[] recent = IntStream.concat(IntStream.of(id), Arrays.stream(ClientConfig.projectorRecent))
            .distinct()
            .limit(RECENT_LIMIT)
            .toArray();
        if (Arrays.equals(recent, ClientConfig.projectorRecent)) return;
        ClientConfig.projectorRecent = recent;
        preferencesChanged();
    }

    private void favorite(int id) {
        int[] ids = ClientConfig.projectorFavorites;
        ClientConfig.projectorFavorites = Arrays.stream(ids)
            .anyMatch(value -> value == id)
                ? Arrays.stream(ids)
                    .filter(value -> value != id)
                    .toArray()
                : IntStream.concat(Arrays.stream(ids), IntStream.of(id))
                    .toArray();
        preferencesChanged();
    }

    private void preferencesChanged() {
        gui.configChanged = true;
        machineRowsKey = null;
    }

    public void showMachine() {
        ItemStack stack = ProjectorMachines.stackOf(gui.working.machine);
        machineSlot.item(stack == null ? null : ItemId.createWithoutNBT(stack));
    }

    public void refreshCarried(EntityPlayer player) {
        var current = new Int2IntLinkedOpenHashMap();
        for (ItemStack stack : ProjectorClient.carried(player)) {
            int id = ProjectorMachines.supportedIdOf(stack);
            if (id > 0) current.addTo(id, stack.stackSize);
        }
        if (!carried.equals(current)) {
            carried = current;
            inventoryVersion++;
        }
    }

    public int firstCarried() {
        return carried.isEmpty() ? 0 : carried.firstIntKey();
    }

    private boolean acceptsController(ItemStack stack) {
        if (ProjectorMachines.isRitualMaster(stack) || ProjectorMachines.supportedIdOf(stack) > 0) return true;
        // #tr gtneverreset.projector.gui.not_controller
        // # Not a multiblock controller the projector can build
        // # zh_CN 这不是投影仪能搭的多方块控制器
        gui.notice("not_controller");
        return false;
    }

    private String machineName() {
        ItemStack stack = ProjectorMachines.stackOf(gui.working.machine);
        if (stack == null) return EnumChatFormatting.GRAY + StatCollector.translateToLocal(LANG + "no_machine");
        return nameOf(gui.working.machine, stack);
    }

    private static String nameOf(int id, ItemStack stack) {
        if (!ProjectorMachines.isInfusion(id)) return stack.getDisplayName();
        // #tr gtneverreset.projector.gui.infusion_name
        // # Infusion Altar · %s
        // # zh_CN 注魔祭坛 · %s
        return StatCollector.translateToLocalFormatted(LANG + "infusion_name", stack.getDisplayName());
    }

    private static List<Machine> machineOrder(String language) {
        if (machineOrder == null || !language.equals(machineLanguage)) {
            List<Machine> order = new ArrayList<>();
            for (int id : ProjectorMachines.supported()) {
                ItemStack stack = ProjectorMachines.stackOf(id);
                if (stack == null) continue;
                String name = nameOf(id, stack);
                String ritual = ProjectorMachines.ritualKey(id);
                // #tr gtneverreset.projector.gui.blood_magic
                // # Blood Magic
                // # zh_CN 血魔法
                String aliases = ritual == null ? ""
                    : StatCollector.translateToLocal(LANG + "blood_magic") + " Blood Magic "
                        + new ItemStack(stack.getItem()).getDisplayName()
                        + " "
                        + ritual;
                if (ProjectorMachines.isInfusion(id)) {
                    // #tr gtneverreset.projector.gui.infusion_search
                    // # Thaumcraft
                    // # zh_CN 神秘时代 神秘祭坛
                    aliases = StatCollector.translateToLocal(LANG + "infusion_search")
                        + " Thaumcraft Infusion Altar Runic Matrix";
                }
                if (ProjectorMachines.isAlveary(id)) {
                    // #tr gtneverreset.projector.gui.alveary_search
                    // # Forestry Alveary
                    // # zh_CN 林业 蜂箱组 大型蜂箱
                    aliases = StatCollector.translateToLocal(LANG + "alveary_search") + " Forestry Alveary";
                }
                order.add(
                    new Machine(
                        id,
                        stack,
                        name,
                        EnumChatFormatting.getTextWithoutFormattingCodes(name)
                            .toLowerCase(Locale.ROOT),
                        aliases.toLowerCase(Locale.ROOT)));
            }
            Set<String> seen = new HashSet<>();
            ambiguousNames.clear();
            for (Machine machine : order) {
                if (!seen.add(machine.searchName())) ambiguousNames.add(machine.searchName());
            }
            Collator names = Collator.getInstance(Locale.forLanguageTag(language.replace('_', '-')));
            order.sort(
                Comparator.comparing(Machine::searchName, names)
                    .thenComparingInt(Machine::id));
            machineOrder = order;
            machineLanguage = language;
        }
        return machineOrder;
    }

    private List<Row> machineRows() {
        String language = Minecraft.getMinecraft()
            .getLanguageManager()
            .getCurrentLanguage()
            .getLanguageCode();
        MachineRowsKey key = new MachineRowsKey(search, gui.working.machine, inventoryVersion, language);
        if (key.equals(machineRowsKey)) return machineRows;
        machineRowsKey = key;
        List<Row> rows = new ArrayList<>();
        String wanted = search.toLowerCase(Locale.ROOT);
        Map<Integer, Machine> found = new HashMap<>();
        List<Row> all = new ArrayList<>();
        for (Machine machine : machineOrder(language)) {
            if (!matchesName(machine.searchName(), wanted) && !machine.aliases()
                .contains(wanted)
                && !Integer.toString(machine.id())
                    .equals(wanted))
                continue;
            found.put(machine.id(), machine);
            all.add(machineRow(machine, ""));
        }
        // #tr gtneverreset.projector.gui.starred
        // # Favorites
        // # zh_CN 收藏
        addGroup(rows, found, ClientConfig.projectorFavorites, "starred");
        // #tr gtneverreset.projector.gui.recent
        // # Recently used
        // # zh_CN 最近使用
        addGroup(rows, found, ClientConfig.projectorRecent, "recent");
        if (!carried.isEmpty()) {
            // #tr gtneverreset.projector.gui.carried
            // # In your inventory
            // # zh_CN 背包里有
            rows.add(Row.header(StatCollector.translateToLocal(LANG + "carried")));
            for (Int2IntLinkedOpenHashMap.Entry entry : carried.int2IntEntrySet()) {
                Machine machine = found.get(entry.getIntKey());
                if (machine != null) rows.add(machineRow(machine, "×" + entry.getIntValue()));
            }
        }
        // #tr gtneverreset.projector.gui.all_machines
        // # All machines
        // # zh_CN 全部机器
        rows.add(Row.header(StatCollector.translateToLocal(LANG + "all_machines")));
        rows.addAll(all);
        return machineRows = rows;
    }

    private boolean matchesName(String name, String wanted) {
        return name.contains(wanted) || !wanted.isBlank() && pinyin.contains(name, wanted);
    }

    private void addGroup(List<Row> rows, Map<Integer, Machine> found, int[] ids, String label) {
        boolean first = true;
        for (int id : ids) {
            Machine machine = found.get(id);
            if (machine == null) continue;
            if (first) rows.add(Row.header(StatCollector.translateToLocal(LANG + label)));
            first = false;
            rows.add(machineRow(machine, ""));
        }
    }

    private Row machineRow(Machine machine, String detail) {
        int id = machine.id();
        if (ambiguousNames.contains(machine.searchName())) {
            var prototype = ProjectorMachines.prototype(id);
            Class<?> type = prototype == null ? null : prototype.getClass();
            // #tr gtneverreset.projector.gui.legacy_machine
            // # Legacy
            // # zh_CN 旧版
            if (type != null && (type.getSimpleName()
                .contains("Legacy") || type.isAnnotationPresent(Deprecated.class)))
                detail += " " + StatCollector.translateToLocal(LANG + "legacy_machine");
            else if (type != null && type.getName()
                .startsWith("com.xyp.gtneverreset.")) detail += " GTNR";
            detail += " #" + id;
        }
        if (Arrays.stream(ClientConfig.projectorFavorites)
            .anyMatch(value -> value == id)) detail = "★ " + detail;
        return Row
            .item(
                machine.stack(),
                machine.name(),
                detail.trim(),
                id == gui.working.machine,
                () -> gui.selectMachine(id))
            .onRightClick(() -> favorite(id));
    }
}
