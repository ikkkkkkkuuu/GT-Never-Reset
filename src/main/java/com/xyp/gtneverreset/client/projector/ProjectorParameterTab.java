package com.xyp.gtneverreset.client.projector;

import static com.xyp.gtneverreset.client.projector.ProjectorWidgets.CONTROL;
import static com.xyp.gtneverreset.client.projector.ProjectorWidgets.ROW;
import static com.xyp.gtneverreset.client.projector.ProjectorWidgets.SMALL;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.LongConsumer;
import java.util.function.LongSupplier;
import java.util.stream.IntStream;

import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widgets.ListWidget;
import com.github.bsideup.jabel.Desugar;
import com.xyp.gtneverreset.common.projector.ProjectorAlveary;
import com.xyp.gtneverreset.common.projector.ProjectorInfusion;
import com.xyp.gtneverreset.common.projector.ProjectorMachines;
import com.xyp.gtneverreset.common.projector.ProjectorPlan;
import com.xyp.gtneverreset.common.projector.ProjectorStructure;
import com.xyp.gtneverreset.compat.bloodmagic.BloodRitualAdapter;
import com.xyp.gtneverreset.compat.bloodmagic.BloodRitualPayment;
import com.xyp.gtneverreset.compat.thaumcraft.InfusionAltarAdapter;
import com.xyp.gtnrlib.gui.widget.CycleDropdown;
import com.xyp.gtnrlib.gui.widget.GTNRListWidget;
import com.xyp.gtnrlib.gui.widget.HandleScrollData;
import com.xyp.gtnrlib.gui.widget.ListRow;
import com.xyp.gtnrlib.gui.widget.NumberEntryWidget;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public class ProjectorParameterTab {

    public static final int CHANNEL_MENUS = 16;
    private static final String LANG = ProjectorGui.LANG;

    private final ProjectorGui gui;
    private final ProjectorPlan working;
    private final ListWidget<IWidget, ?> parameterList;
    private Object parameterLayout;

    @Desugar
    private record ParameterLayout(int machine, boolean locked, List<String> channels) {}

    public ProjectorParameterTab(ProjectorGui gui) {
        this.gui = gui;
        this.working = gui.working;
        parameterList = new GTNRListWidget<>().scrollDirection(new HandleScrollData(gui.variant).rows(ROW))
            .crossAxisAlignment(Alignment.CrossAxis.START);
    }

    public ParentWidget<?> build() {
        int width = ProjectorGui.RIGHT_WIDTH, height = ProjectorGui.PAGE_HEIGHT;
        return new ParentWidget<>().size(width, height)
            .background(gui.well())
            .disableHoverThemeBackground(true)
            .child(
                parameterList.left(0)
                    .top(1)
                    .size(width, height - 2)
                    .onUpdateListener(list -> refresh(), true));
    }

    private void refresh() {
        ProjectorStructure structure = gui.structure();
        ParameterLayout layout = new ParameterLayout(
            working.machine,
            working.state == ProjectorPlan.State.LOCKED,
            structure == null ? List.of() : structure.channels);
        if (layout.equals(parameterLayout)) return;
        parameterLayout = layout;
        parameterList.removeAll();
        Consumer<IWidget> add = parameterList::child;
        var ritual = ProjectorMachines.ritual(layout.machine());
        if (ritual != null || ProjectorMachines.isInfusion(layout.machine())
            || ProjectorMachines.isAlveary(layout.machine())) {
            if (ritual != null) addRitualRows(add, ritual);
            else if (ProjectorMachines.isInfusion(layout.machine())) addInfusionRows(add);
            else addAlvearyRows(add);
            addPoseRows(add, layout.locked());
            parameterList.scheduleResize();
            return;
        }
        add.accept(
            gui.controlRow(
                // #tr gtneverreset.projector.gui.master
                // # Main tier
                // # zh_CN 主等级
                LANG + "master",
                entry(1, ProjectorPlan.MAX_MASTER, 1, () -> working.master, value -> working.master = (int) value)));
        add.accept(gui.controlRow(LANG + "hatch_tier", hatchTierDropdown()));
        if (!layout.channels()
            .isEmpty()) {
            // #tr gtneverreset.projector.gui.channels
            // # Structure channels
            // # zh_CN 结构通道
            add.accept(gui.header(LANG + "channels"));
            for (int i = 0; i < layout.channels()
                .size(); i++)
                add.accept(
                    channelRow(
                        layout.channels()
                            .get(i),
                        i));
        }
        if (layout.machine() > 0) addPoseRows(add, layout.locked());
        parameterList.scheduleResize();
    }

    private void addRitualRows(Consumer<IWidget> add, BloodRitualAdapter.Ritual ritual) {
        add.accept(gui.header(LANG + "blood_magic"));
        ItemStack diviner = BloodRitualPayment.diviner(ritual.maxRune());
        String tier = switch (diviner.getItemDamage()) {
            // #tr gtneverreset.projector.gui.ritual_dawn
            // # %s · Dawn
            // # zh_CN %s · 破晓
            case 2 -> "ritual_dawn";
            // #tr gtneverreset.projector.gui.ritual_dusk
            // # %s · Dusk or higher
            // # zh_CN %s · 幽暗及以上
            case 1 -> "ritual_dusk";
            // #tr gtneverreset.projector.gui.ritual_basic
            // # %s · Any tier
            // # zh_CN %s · 任意等级
            default -> "ritual_basic";
        };
        add.accept(
            new ListRow(() -> StatCollector.translateToLocalFormatted(LANG + tier, diviner.getDisplayName()))
                .width(gui.wellWidth));
        int price = BloodRitualPayment.costPerStone();
        // #tr gtneverreset.projector.gui.ritual_cost
        // # %s LP/stone · %s LP per set
        // # zh_CN 每块 %s LP · 每套 %s LP
        add.accept(
            new ListRow(
                () -> StatCollector.translateToLocalFormatted(
                    LANG + "ritual_cost",
                    price,
                    price * ritual.stones()
                        .size())).width(gui.wellWidth));
        // #tr gtneverreset.projector.gui.ritual_activate
        // # Activate manually after building.
        // # zh_CN 搭建后需手动激活仪式。
        add.accept(new ListRow(() -> StatCollector.translateToLocal(LANG + "ritual_activate")).width(gui.wellWidth));
        TreeMap<Integer, Integer> counts = new TreeMap<>();
        for (var stone : ritual.stones()) counts.merge(stone.meta(), 1, Integer::sum);
        counts.forEach(
            (meta, count) -> add
                .accept(new ListRow(() -> BloodRitualAdapter.stoneName(meta) + " ×" + count).width(gui.wellWidth)));
    }

    private CycleDropdown<Integer> hatchTierDropdown() {
        List<Integer> tiers = new ArrayList<>();
        for (int tier = 0; tier <= ProjectorPlan.MAX_HATCH_TIER; tier++) tiers.add(tier);
        return ProjectorWidgets
            .optionMenu(
                "hatch_tier",
                Integer.class,
                () -> working.hatchTier,
                tier -> working.hatchTier = tier,
                tier -> CycleDropdown
                    .iconOption(null, tier == null ? "" : ProjectorHatchPage.coloredTier(tier), Alignment.Center))
            .choices(tiers);
    }

    private void addAlvearyRows(Consumer<IWidget> add) {
        // #tr gtneverreset.projector.gui.alveary
        // # Forestry Alveary
        // # zh_CN 林业蜂箱组
        add.accept(gui.header(LANG + "alveary"));
        var roof = ProjectorAlveary.roof();
        // #tr gtneverreset.projector.gui.alveary_roof
        // # Roof default
        // # zh_CN 屋顶默认
        add.accept(
            gui.controlRow(
                LANG + "alveary_roof",
                ProjectorWidgets.optionMenu(
                    "alveary_roof",
                    String.class,
                    () -> working.chosenBlock(roof),
                    key -> ProjectorAlveary.chooseRoof(working, key),
                    key -> {
                        ItemStack item = roof.find(key);
                        return CycleDropdown.iconOption(item, item == null ? "" : item.getDisplayName());
                    })
                    .choices(
                        roof.blocks()
                            .stream()
                            .map(ProjectorPlan::blockKey)
                            .toList())
                    .name("alveary_roof")));
        // #tr gtneverreset.projector.gui.alveary_components
        // # Edit 17 slots in Components.
        // # zh_CN 组件页可替换 17 个功能位。
        add.accept(new ListRow(() -> StatCollector.translateToLocal(LANG + "alveary_components")).width(gui.wellWidth));
        // #tr gtneverreset.projector.gui.alveary_fixed
        // # Keep the top and center plain.
        // # zh_CN 顶层和正中心固定为普通组件。
        add.accept(new ListRow(() -> StatCollector.translateToLocal(LANG + "alveary_fixed")).width(gui.wellWidth));
        // #tr gtneverreset.projector.gui.alveary_space
        // # Keep the entrance ring clear.
        // # zh_CN 顶层四周需留一圈通风空间。
        add.accept(new ListRow(() -> StatCollector.translateToLocal(LANG + "alveary_space")).width(gui.wellWidth));
        // #tr gtneverreset.projector.gui.alveary_roof_hint
        // # Changing the roof resets all slabs.
        // # zh_CN 调整默认木种会统一全部台阶。
        add.accept(new ListRow(() -> StatCollector.translateToLocal(LANG + "alveary_roof_hint")).width(gui.wellWidth));
    }

    private void addInfusionRows(Consumer<IWidget> add) {
        // #tr gtneverreset.projector.gui.infusion_altar
        // # Infusion Altar
        // # zh_CN 注魔祭坛
        add.accept(gui.header(LANG + "infusion_altar"));
        List<Integer> counts = IntStream.rangeClosed(0, InfusionAltarAdapter.MAX_PEDESTALS / 2)
            .map(pairs -> pairs * 2)
            .boxed()
            .toList();
        // #tr gtneverreset.projector.gui.infusion_pedestals
        // # Outer stands
        // # zh_CN 外围基座
        add.accept(
            gui.controlRow(
                LANG + "infusion_pedestals",
                ProjectorWidgets
                    .optionMenu(
                        "infusion_pedestals",
                        Integer.class,
                        () -> ProjectorInfusion.pedestals(working.settings()),
                        count -> ProjectorInfusion
                            .configure(working, count, ProjectorInfusion.candles(working.settings())),
                        count -> CycleDropdown.iconOption(null, String.valueOf(count), Alignment.Center))
                    .choices(counts)
                    .name("infusion_pedestals")));
        // #tr gtneverreset.projector.gui.infusion_candles
        // # Candles
        // # zh_CN 稳定蜡烛
        add.accept(
            gui.controlRow(
                LANG + "infusion_candles",
                ProjectorWidgets
                    .optionMenu(
                        "infusion_candles",
                        Integer.class,
                        () -> ProjectorInfusion.candles(working.settings()),
                        count -> ProjectorInfusion
                            .configure(working, ProjectorInfusion.pedestals(working.settings()), count),
                        count -> CycleDropdown.iconOption(null, String.valueOf(count), Alignment.Center))
                    .choices(InfusionAltarAdapter.CANDLE_COUNTS)
                    .name("infusion_candles")));
        // #tr gtneverreset.projector.gui.infusion_pairs
        // # Pedestals form opposite pairs.
        // # zh_CN 外围基座按中心对称摆放。
        add.accept(new ListRow(() -> StatCollector.translateToLocal(LANG + "infusion_pairs")).width(gui.wellWidth));
        // #tr gtneverreset.projector.gui.infusion_bricks
        // # Each candle needs one arcane stone brick.
        // # zh_CN 每根蜡烛下垫一块奥术石砖。
        add.accept(new ListRow(() -> StatCollector.translateToLocal(LANG + "infusion_bricks")).width(gui.wellWidth));
        // #tr gtneverreset.projector.gui.infusion_activation
        // # Research Infusion, then use a wand on the matrix.
        // # zh_CN 研究注魔后用法杖右击矩阵。
        add.accept(
            new ListRow(() -> StatCollector.translateToLocal(LANG + "infusion_activation")).width(gui.wellWidth));
    }

    private void addPoseRows(Consumer<IWidget> add, boolean locked) {
        // #tr gtneverreset.projector.gui.pose
        // # Pose
        // # zh_CN 姿态
        add.accept(gui.header(LANG + "pose"));
        if (locked) add.accept(
            gui.controlRow(
                // #tr gtneverreset.projector.gui.height
                // # Height (y)
                // # zh_CN 高度（y）
                LANG + "height",
                entry(
                    0,
                    255,
                    MathHelper.floor_double(Minecraft.getMinecraft().thePlayer.posY),
                    () -> working.y,
                    value -> working.y = (int) value)));
        else add.accept(
            gui.controlRow(
                // #tr gtneverreset.projector.gui.raise
                // # Raised by
                // # zh_CN 抬高格数
                LANG + "raise",
                entry(
                    -ProjectorPlan.MAX_OFFSET,
                    ProjectorPlan.MAX_OFFSET,
                    0,
                    () -> working.verticalOffset,
                    value -> working.verticalOffset = working.groundSnap ? Math.max(0, (int) value) : (int) value)));
    }

    private ListRow channelRow(String channel, int index) {
        TreeMap<Integer, ItemStack> tiers = ProjectorChannels.tiers(channel, gui.structure());
        Widget<?> control;
        if (tiers.isEmpty()) {
            control = entry(
                0,
                ProjectorChannels.max(channel),
                0,
                () -> working.channels.getOrDefault(channel, 0),
                next -> working.setChannel(channel, (int) next));
        } else {
            List<Integer> choices = new ArrayList<>();
            choices.add(0);
            choices.addAll(tiers.keySet());
            // #tr gtneverreset.projector.gui.channel_default
            // # default
            // # zh_CN 默认
            String fallback = StatCollector.translateToLocal(LANG + "channel_default");
            control = ProjectorWidgets
                .optionMenu(
                    "channel_" + Math.min(index, CHANNEL_MENUS - 1),
                    Integer.class,
                    () -> ProjectorChannels.displayedTier(working, channel, tiers),
                    value -> working.setChannel(channel, value == null ? 0 : value),
                    value -> value == null || value == 0 ? CycleDropdown.iconOption(null, fallback)
                        : CycleDropdown.iconOption(tiers.get(value), ProjectorChannels.name(tiers.get(value))))
                .choices(choices);
        }
        String label = ProjectorChannels.title(channel);
        return new ListRow(() -> label).width(gui.wellWidth)
            .tooltipBuilder(tooltip -> tooltip.addLine(ProjectorChannels.label(channel)))
            .control(control, CONTROL, SMALL);
    }

    private static NumberEntryWidget entry(long min, long max, long reset, LongSupplier current, LongConsumer set) {
        return new NumberEntryWidget().wheel(true)
            .bounds(min, max)
            .textAlignment(Alignment.Center)
            .resetValue(reset)
            .follow(current)
            .onChange(set)
            .size(CONTROL, SMALL);
    }
}
