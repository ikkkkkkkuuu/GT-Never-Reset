package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import static com.xyp.gtneverreset.common.gui.modularui.multiblock.MilestoneConsole.BODY_HEIGHT;
import static com.xyp.gtneverreset.common.gui.modularui.multiblock.MilestoneConsole.COLOR_BG_INSET;
import static com.xyp.gtneverreset.common.gui.modularui.multiblock.MilestoneConsole.COLOR_BORDER_IDLE;
import static com.xyp.gtneverreset.common.gui.modularui.multiblock.MilestoneConsole.COLOR_MET;
import static com.xyp.gtneverreset.common.gui.modularui.multiblock.MilestoneConsole.COLOR_MISSING;
import static com.xyp.gtneverreset.common.gui.modularui.multiblock.MilestoneConsole.COLOR_TEXT_LOCKED;
import static com.xyp.gtneverreset.common.gui.modularui.multiblock.MilestoneConsole.COLOR_TEXT_MUTED;
import static com.xyp.gtneverreset.common.gui.modularui.multiblock.MilestoneConsole.COLOR_TEXT_READY;
import static com.xyp.gtneverreset.common.gui.modularui.multiblock.MilestoneConsole.COLOR_TEXT_UNLOCKED;
import static com.xyp.gtneverreset.common.gui.modularui.multiblock.MilestoneConsole.CONTENT_WIDTH;
import static com.xyp.gtneverreset.common.gui.modularui.multiblock.MilestoneConsole.INSPECTOR_WIDTH;
import static com.xyp.gtneverreset.common.gui.modularui.multiblock.MilestoneConsole.INSPECTOR_X;
import static com.xyp.gtneverreset.common.gui.modularui.multiblock.MilestoneConsole.NODE_HEIGHT;
import static com.xyp.gtneverreset.common.gui.modularui.multiblock.MilestoneConsole.RANK_SPACING;
import static com.xyp.gtneverreset.common.gui.modularui.multiblock.MilestoneConsole.TREE_COLUMN_WIDTH;
import static com.xyp.gtneverreset.common.gui.modularui.multiblock.MilestoneConsole.TREE_VIEWPORT_HEIGHT;
import static com.xyp.gtneverreset.common.gui.modularui.multiblock.MilestoneConsole.accentColor;
import static com.xyp.gtneverreset.common.gui.modularui.multiblock.MilestoneConsole.centeredLine;
import static com.xyp.gtneverreset.common.gui.modularui.multiblock.MilestoneConsole.connector;
import static com.xyp.gtneverreset.common.gui.modularui.multiblock.MilestoneConsole.enumKey;
import static com.xyp.gtneverreset.common.gui.modularui.multiblock.MilestoneConsole.insetBox;
import static com.xyp.gtneverreset.common.gui.modularui.multiblock.MilestoneConsole.number;
import static com.xyp.gtneverreset.common.gui.modularui.multiblock.MilestoneConsole.progressBar;
import static com.xyp.gtneverreset.common.gui.modularui.multiblock.MilestoneConsole.rankText;

import java.math.BigInteger;
import java.util.EnumMap;
import java.util.List;
import java.util.function.IntSupplier;

import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.drawable.DrawableStack;
import com.cleanroommc.modularui.drawable.DynamicDrawable;
import com.cleanroommc.modularui.drawable.Rectangle;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.GenericSyncValue;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.LongSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.SyncHandler;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.ScrollWidget;
import com.cleanroommc.modularui.widget.scroll.VerticalScrollData;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.xyp.gtneverreset.common.gui.modularui.multiblock.MilestoneConsole.TreeNodeBounds;
import com.xyp.gtneverreset.common.machine.multiblock.OrbitalRingController;
import com.xyp.gtneverreset.common.machine.multiblock.OrbitalRingMilestones.Milestone;
import com.xyp.gtneverreset.common.machine.multiblock.OrbitalRingMilestones.Upgrade;

import gregtech.api.enums.GTValues;
import gregtech.api.modularui2.GTGuiTextures;
import gregtech.api.util.GTUtility;
import gregtech.common.gui.modularui.multiblock.godforge.data.Milestones;
import gregtech.common.gui.modularui.multiblock.godforge.data.UpgradeColor;

public final class OrbitalRingGui extends CrossRecipeMultiblockGui<OrbitalRingController> {

    private static final TreeNodeBounds ROOT = new TreeNodeBounds(162, 19, 95);
    private static final List<Branch> BRANCHES = List.of(
        new Branch(Upgrade.THREADS, UpgradeColor.BLUE, 38, 67),
        new Branch(Upgrade.PARALLELS, UpgradeColor.BLUE, 286, 67),
        new Branch(Upgrade.HEAT, UpgradeColor.PURPLE, 162, 67),
        new Branch(Upgrade.SPEED, UpgradeColor.ORANGE, 100, 153),
        new Branch(Upgrade.EFFICIENCY, UpgradeColor.GREEN, 224, 153));

    private final MilestoneConsole console;
    private final EnumMap<Milestone, GenericSyncValue<BigInteger, ?>> progress = new EnumMap<>(Milestone.class);
    private final EnumMap<Upgrade, IntSyncValue> ranks = new EnumMap<>(Upgrade.class);
    private IntSyncValue points, running, voltageHeat;
    private LongSyncValue voltage;
    private BooleanSyncValue editable;
    private Branch selection = BRANCHES.get(0);
    private int target = 1;

    public OrbitalRingGui(OrbitalRingController machine) {
        super(machine);
        machineModeIcons.clear();
        // #tr gtnr.orbital.upgrades
        // # Upgrade Tree
        // # zh_CN 升级树
        console = new MilestoneConsole("orbital", "orbitalRing", machine.getLocalNameKey(), "gtnr.orbital.upgrades");
    }

    @Override
    protected Flow createRightPanelGapRow(ModularPanel parent, PanelSyncManager sync) {
        return console.addButtons(super.createRightPanelGapRow(parent, sync), parent, sync, this::createContent);
    }

    @Override
    protected boolean shouldDisplayRecipeLock() {
        return false;
    }

    private String tier() {
        return voltage.getLongValue() > 0 ? GTValues.VN[GTUtility.getTier(voltage.getLongValue())] : "—";
    }

    private int heat() {
        return OrbitalRingController.BASE_HEAT + voltageHeat.getIntValue() + value(Upgrade.HEAT);
    }

    private MilestoneConsole.Content createContent(PanelSyncManager sync) {
        var ledger = multiblock.milestones();
        running = new IntSyncValue(multiblock::getRunningRecipeThreads);
        voltage = new LongSyncValue(multiblock::getMaxInputVoltage);
        voltageHeat = new IntSyncValue(multiblock::getWirelessHeatBonus);
        sync.syncValue("orbitalRunning", running);
        sync.syncValue("orbitalVoltage", voltage);
        sync.syncValue("orbitalHeat", voltageHeat);
        for (Upgrade upgrade : Upgrade.values()) {
            var rank = new IntSyncValue(() -> ledger.rank(upgrade));
            ranks.put(upgrade, rank);
            sync.syncValue("orbitalRank_" + upgrade.name(), rank);
        }
        var action = new Purchase();
        sync.syncValue("purchase", action);
        sync.syncValue("points", points = new IntSyncValue(ledger::points));
        sync.syncValue(
            "editable",
            editable = new BooleanSyncValue(
                () -> !sync.isClient() && sync.isInitialised() && multiblock.canUpgrade(sync.getPlayer())));
        for (Milestone milestone : Milestone.values()) {
            var amount = GenericSyncValue.builder(BigInteger.class)
                .getter(() -> ledger.progress(milestone))
                .copyImmutable()
                .equals(BigInteger::equals)
                .serializer((buf, value) -> buf.writeStringToBuffer(value.toString()))
                .deserializer(buf -> new BigInteger(buf.readStringFromBuffer(128)))
                .build();
            amount.setValue(BigInteger.ZERO, false, false);
            progress.put(milestone, amount);
            sync.syncValue("progress_" + milestone.name(), amount);
        }
        var cards = List.of(
            // #tr gtnr.orbital.metal.volume
            // # Molten output
            // # zh_CN 熔炼总量
            card(Milestone.VOLUME, "gtnr.orbital.metal.volume", " L", Milestones.CONVERSION),
            // #tr gtnr.orbital.metal.types
            // # Distinct metals
            // # zh_CN 金属种类
            card(Milestone.METALS, "gtnr.orbital.metal.types", "", Milestones.COMPOSITION),
            // #tr gtnr.orbital.energy
            // # Wireless energy
            // # zh_CN 无线耗电
            card(Milestone.ENERGY, "gtnr.orbital.energy", " EU", Milestones.CHARGE),
            heatCard());
        return new MilestoneConsole.Content(points::getIntValue, cards, treePage(action));
    }

    private MilestoneConsole.Card card(Milestone goal, String title, String unit, Milestones art) {
        var amount = progress.get(goal);
        IntSupplier level = () -> goal.level(amount.getValue());
        // #tr gtnr.orbital.earned
        // # Points earned %s
        // # zh_CN 已获得 %s 点
        // #tr gtnr.orbital.reward
        // # Next reward +%s points
        // # zh_CN 下一阶段 +%s 点
        // #tr gtnr.orbital.complete
        // # Completed
        // # zh_CN 已达成
        return new MilestoneConsole.Card(
            enumKey(goal),
            title,
            art,
            () -> rankText(level.getAsInt(), goal.maxLevel()),
            () -> number(amount.getValue(), true) + unit
                + (level.getAsInt() == goal.maxLevel() ? ""
                    : " / " + number(goal.threshold(level.getAsInt() + 1), true) + unit),
            () -> amount.getValue() + unit
                + (level.getAsInt() == goal.maxLevel() ? "" : " / " + goal.threshold(level.getAsInt() + 1) + unit),
            () -> level.getAsInt() == goal.maxLevel() ? 1
                : amount.getValue()
                    .doubleValue()
                    / goal.threshold(level.getAsInt() + 1)
                        .doubleValue(),
            () -> tr("gtnr.orbital.earned", goal.earned(amount.getValue())),
            () -> level.getAsInt() == goal.maxLevel() ? tr("gtnr.orbital.complete")
                : tr("gtnr.orbital.reward", level.getAsInt() + 1));
    }

    private MilestoneConsole.Card heatCard() {
        // #tr gtnr.orbital.grid
        // # Wireless %s Heat %s K
        // # zh_CN 无线 %s 炉温 %s K
        // #tr gtnr.orbital.coils
        // # Furnace heat
        // # zh_CN 星环炉温
        // #tr gtnr.orbital.base
        // # Naquadah Alloy %s K
        // # zh_CN 硅岩合金线圈 %s K
        // #tr gtnr.orbital.bonus
        // # Grid %s +%s K
        // # zh_CN 无线 %s 加成 +%s K
        // #tr gtnr.orbital.upgrade_heat
        // # Upgrades +%s K
        // # zh_CN 升级加成 +%s K
        return new MilestoneConsole.Card(
            "heat",
            "gtnr.orbital.coils",
            Milestones.CATALYST,
            () -> heat() + " K",
            () -> tr("gtnr.orbital.base", OrbitalRingController.BASE_HEAT),
            () -> tr("gtnr.orbital.grid", tier(), heat()),
            () -> (double) heat() / OrbitalRingController.MAX_HEAT,
            () -> tr("gtnr.orbital.bonus", tier(), voltageHeat.getIntValue()),
            () -> tr("gtnr.orbital.upgrade_heat", value(Upgrade.HEAT)));
    }

    private ParentWidget<?> treePage(Purchase action) {
        var page = new ParentWidget<>().name("orbitalUpgradesPage")
            .size(CONTENT_WIDTH, BODY_HEIGHT);
        var frame = new ParentWidget<>().size(TREE_COLUMN_WIDTH, TREE_VIEWPORT_HEIGHT)
            .background(
                new DrawableStack(
                    GTGuiTextures.BACKGROUND_STAR,
                    new Rectangle().hollow(1)
                        .color(COLOR_BORDER_IDLE)));
        var data = new VerticalScrollData();
        data.setScrollSize(
            BRANCHES.stream()
                .mapToInt(
                    branch -> branch.node(branch.upgrade.maxRank())
                        .y())
                .max()
                .orElseThrow() + 24);
        var tree = new ScrollWidget<>(data).name("orbitalUpgradeScroll")
            .pos(2, 2)
            .size(TREE_COLUMN_WIDTH - 4, TREE_VIEWPORT_HEIGHT - 4);
        for (Branch branch : BRANCHES) {
            Upgrade upgrade = branch.upgrade;
            TreeNodeBounds from = upgrade.parent == null ? ROOT
                : BRANCHES.stream()
                    .filter(b -> b.upgrade == upgrade.parent)
                    .findFirst()
                    .orElseThrow()
                    .node(Upgrade.BRANCH_RANK);
            for (int level = 1; level <= upgrade.maxRank(); level++) {
                int next = level;
                var to = branch.node(level);
                tree.child(connector(from, to, branch.color, () -> rank(upgrade) >= next));
                from = to;
            }
        }
        tree.child(
            centeredLine(
                IKey.lang(multiblock.getLocalNameKey())
                    .style(EnumChatFormatting.GOLD),
                ROOT.left(),
                ROOT.top() + 3,
                ROOT.width()).background(GTGuiTextures.BUTTON_SPACE_PRESSED_32x16));
        for (Branch branch : BRANCHES) {
            tree.child(
                centeredLine(
                    IKey.str(upgradeName(branch.upgrade))
                        .style(EnumChatFormatting.GOLD)
                        .scale(.8f),
                    branch.x - 29,
                    branch.y - 23,
                    58));
            for (int level = 1; level <= branch.upgrade.maxRank(); level++) tree.child(node(branch, level));
        }
        page.child(frame.child(tree));
        page.child(summary());
        page.child(inspector(action));
        return page;
    }

    private ButtonWidget<?> node(Branch branch, int level) {
        Upgrade upgrade = branch.upgrade;
        var bounds = branch.node(level);
        return MilestoneConsole.nodeButton(
            "orbital_" + upgrade.name() + "_" + level,
            bounds.left(),
            bounds.top(),
            bounds.width(),
            NODE_HEIGHT,
            IKey.str(effect(upgrade, level))
                .shadow(true)
                .scale(.82f)
                .color(
                    () -> rank(upgrade) >= level ? COLOR_TEXT_UNLOCKED
                        : ready(upgrade, level) ? COLOR_TEXT_READY : COLOR_TEXT_LOCKED),
            () -> rank(upgrade) >= level,
            () -> ready(upgrade, level),
            () -> selection == branch && target == level,
            () -> {
                selection = branch;
                target = level;
            })
            .tooltip(t -> t.addLine(IKey.str(upgradeName(upgrade) + "  " + rankText(level, upgrade.maxRank()))));
    }

    private ParentWidget<?> summary() {
        var strip = new ParentWidget<>().pos(0, TREE_VIEWPORT_HEIGHT + 4)
            .size(TREE_COLUMN_WIDTH, BODY_HEIGHT - TREE_VIEWPORT_HEIGHT - 4)
            .background(insetBox(COLOR_BG_INSET, COLOR_BORDER_IDLE));
        // #tr gtnr.orbital.capacity
        // # Threads %s/%s Parallels %s
        // # zh_CN 线程 %s/%s 每线程并行 %s
        // #tr gtnr.orbital.modifiers
        // # Speed %sx EU/t %s%%
        // # zh_CN 速度 %s 倍 耗电 %s%%
        strip.child(
            centeredLine(
                IKey.dynamic(
                    () -> tr(
                        "gtnr.orbital.capacity",
                        running.getIntValue(),
                        value(Upgrade.THREADS),
                        value(Upgrade.PARALLELS))),
                3,
                6,
                170).color(COLOR_TEXT_UNLOCKED));
        strip.child(
            centeredLine(
                IKey.dynamic(() -> tr("gtnr.orbital.modifiers", value(Upgrade.SPEED), value(Upgrade.EFFICIENCY))),
                3,
                24,
                170));
        strip.child(
            centeredLine(IKey.dynamic(() -> tr("gtnr.orbital.grid", tier(), heat())), 177, 6, 154)
                .color(COLOR_TEXT_UNLOCKED));
        strip.child(
            centeredLine(
                IKey.dynamic(
                    () -> OrbitalRingController.BASE_HEAT + " + "
                        + voltageHeat.getIntValue()
                        + " + "
                        + value(Upgrade.HEAT)
                        + " K"),
                177,
                24,
                154));
        return strip;
    }

    private ParentWidget<?> inspector(Purchase action) {
        var panel = new ParentWidget<>().name("orbitalNodeInspector")
            .pos(INSPECTOR_X, 0)
            .size(INSPECTOR_WIDTH, BODY_HEIGHT)
            .background(insetBox(COLOR_BG_INSET, COLOR_BORDER_IDLE));
        panel.child(
            new DynamicDrawable(
                () -> new Rectangle().solid()
                    .color(accentColor(selection.color))).asWidget()
                        .pos(1, 1)
                        .size(INSPECTOR_WIDTH - 2, 3));
        panel.child(
            centeredLine(
                IKey.dynamic(() -> rankText(target, selection.upgrade.maxRank()))
                    .scale(.85f),
                6,
                14,
                INSPECTOR_WIDTH - 12).color(COLOR_TEXT_MUTED));
        panel.child(
            centeredLine(
                IKey.dynamic(() -> upgradeName(selection.upgrade))
                    .style(EnumChatFormatting.GOLD),
                6,
                32,
                INSPECTOR_WIDTH - 12));
        panel.child(
            centeredLine(
                IKey.dynamic(
                    () -> effect(selection.upgrade, target - 1) + "  ->  " + effect(selection.upgrade, target)),
                6,
                52,
                INSPECTOR_WIDTH - 12));
        panel.child(
            IKey.dynamic(() -> description(selection.upgrade))
                .scale(.85f)
                .asWidget()
                .pos(10, 76)
                .size(INSPECTOR_WIDTH - 20, 52)
                .textAlign(Alignment.TopCenter)
                .color(COLOR_TEXT_MUTED)
                .shadow(true));
        panel.child(
            centeredLine(
                IKey.dynamic(() -> requirement(selection.upgrade, target))
                    .scale(.85f),
                5,
                139,
                INSPECTOR_WIDTH - 10).color(
                    () -> ready(selection.upgrade, target) || rank(selection.upgrade) >= target ? COLOR_MET
                        : COLOR_MISSING));
        panel.child(
            progressBar(
                Milestones.CONVERSION,
                () -> (double) rank(selection.upgrade) / selection.upgrade.maxRank(),
                INSPECTOR_WIDTH - 26).pos(13, 174));
        // #tr gtnr.orbital.rank
        // # Current level %s / %s
        // # zh_CN 当前等级 %s / %s
        panel.child(
            centeredLine(
                IKey.dynamic(() -> tr("gtnr.orbital.rank", rank(selection.upgrade), selection.upgrade.maxRank()))
                    .scale(.85f),
                6,
                187,
                INSPECTOR_WIDTH - 12));
        panel.child(
            MilestoneConsole.actionButton(
                "orbitalNodeActionButton",
                this::actionText,
                () -> ready(selection.upgrade, target),
                () -> action.send(selection.upgrade, target)));
        return panel;
    }

    private static String description(Upgrade upgrade) {
        return switch (upgrade) {
            // #tr gtnr.orbital.effect.threads
            // # Run more independent orders at once. Level 2 opens the speed branch.
            // # zh_CN 同时运行更多独立订单。升至第 2 级后开放加工速度分支。
            case THREADS -> tr("gtnr.orbital.effect.threads");
            // #tr gtnr.orbital.effect.parallel
            // # Process more copies of a recipe in each thread, subject to power and available inputs.
            // # zh_CN 提高每个线程同时处理的配方份数，实际并行受供电和原料限制。
            case PARALLELS -> tr("gtnr.orbital.effect.parallel");
            // #tr gtnr.orbital.effect.heat
            // # Add heat to the coil and grid total. Level 2 opens the efficiency branch.
            // # zh_CN 在线圈与无线电压提供的炉温上额外加温。升至第 2 级后开放节能分支。
            case HEAT -> tr("gtnr.orbital.effect.heat");
            // #tr gtnr.orbital.effect.speed
            // # Shorten the base duration of new orders. The minimum is one tick.
            // # zh_CN 缩短新订单的基础耗时，单次加工最快为 1 tick。
            case SPEED -> tr("gtnr.orbital.effect.speed");
            // #tr gtnr.orbital.effect.energy
            // # Reduce the share of base EU/t charged before overclocking new orders.
            // # zh_CN 降低新订单在超频前的基础耗电比例。
            case EFFICIENCY -> tr("gtnr.orbital.effect.energy");
        };
    }

    private String actionText() {
        if (rank(selection.upgrade) >= target) return tr("gtnr.orbital.complete");
        // #tr gtnr.orbital.tree.owner
        // # Owner of formed ring only
        // # zh_CN 需主机成型并由所有者操作
        if (!editable.getBoolValue()) return tr("gtnr.orbital.tree.owner");
        // #tr gtnr.orbital.locked
        // # Requires earlier upgrades
        // # zh_CN 请先解锁前置节点
        if (rank(selection.upgrade) + 1 != target
            || selection.upgrade.parent != null && rank(selection.upgrade.parent) < Upgrade.BRANCH_RANK)
            return tr("gtnr.orbital.locked");
        // #tr gtnr.orbital.insufficient
        // # Need %s more points
        // # zh_CN 还需 %s 点
        if (points.getIntValue() < target) return tr("gtnr.orbital.insufficient", target - points.getIntValue());
        // #tr gtnr.orbital.unlock
        // # Unlock for %s points
        // # zh_CN 消耗 %s 点解锁
        return tr("gtnr.orbital.unlock", target);
    }

    private boolean ready(Upgrade upgrade, int next) {
        return editable.getBoolValue() && rank(upgrade) + 1 == next
            && points.getIntValue() >= next
            && (upgrade.parent == null || rank(upgrade.parent) >= Upgrade.BRANCH_RANK);
    }

    private String requirement(Upgrade upgrade, int next) {
        if (rank(upgrade) >= next) return tr("gtnr.orbital.complete");
        // #tr gtnr.orbital.requires
        // # Requires %s level %s
        // # zh_CN 需先解锁%s第 %s 级
        if (upgrade.parent != null && rank(upgrade.parent) < Upgrade.BRANCH_RANK)
            return tr("gtnr.orbital.requires", upgradeName(upgrade.parent), Upgrade.BRANCH_RANK);
        if (next > rank(upgrade) + 1) return tr("gtnr.orbital.requires", upgradeName(upgrade), next - 1);
        // #tr gtnr.orbital.cost
        // # Cost %s points
        // # zh_CN 解锁消耗 %s 点
        return tr("gtnr.orbital.cost", next);
    }

    private static String upgradeName(Upgrade upgrade) {
        return switch (upgrade) {
            // #tr gtnr.orbital.tree.threads
            // # Threads
            // # zh_CN 配方线程
            case THREADS -> tr("gtnr.orbital.tree.threads");
            // #tr gtnr.orbital.tree.speed
            // # Speed
            // # zh_CN 加工速度
            case SPEED -> tr("gtnr.orbital.tree.speed");
            // #tr gtnr.orbital.tree.heat
            // # Heat
            // # zh_CN 额外炉温
            case HEAT -> tr("gtnr.orbital.tree.heat");
            // #tr gtnr.orbital.tree.energy
            // # EU/t
            // # zh_CN 节能
            case EFFICIENCY -> tr("gtnr.orbital.tree.energy");
            // #tr gtnr.orbital.tree.parallel
            // # Parallels
            // # zh_CN 每线程并行
            case PARALLELS -> tr("gtnr.orbital.tree.parallel");
        };
    }

    private int rank(Upgrade upgrade) {
        return ranks.get(upgrade)
            .getIntValue();
    }

    private int value(Upgrade upgrade) {
        return upgrade.value(rank(upgrade));
    }

    private static String effect(Upgrade upgrade, int rank) {
        int value = upgrade.value(rank);
        return switch (upgrade) {
            case HEAT -> "+" + value + " K";
            case SPEED -> value + "x";
            case EFFICIENCY -> value + "%";
            default -> Integer.toString(value);
        };
    }

    private static String tr(String key, Object... args) {
        return StatCollector.translateToLocalFormatted(key, args);
    }

    private record Branch(Upgrade upgrade, UpgradeColor color, int x, int y) {

        private TreeNodeBounds node(int rank) {
            return new TreeNodeBounds(x, y + (rank - 1) * RANK_SPACING, 50);
        }
    }

    private final class Purchase extends SyncHandler<Purchase> {

        private Purchase() {
            allowC2S();
        }

        void send(Upgrade upgrade, int rank) {
            syncToServer(
                0,
                buf -> buf.writeByte(upgrade.ordinal())
                    .writeByte(rank));
        }

        @Override
        public void readOnClient(int id, PacketBuffer buf) {}

        @Override
        public void readOnServer(int id, PacketBuffer buf) {
            if (id != 0 || buf.readableBytes() != 2) return;
            int branch = buf.readUnsignedByte();
            int next = buf.readUnsignedByte();
            var upgrades = Upgrade.values();
            if (branch < upgrades.length)
                multiblock.purchaseUpgrade(getSyncManager().getPlayer(), upgrades[branch], next);
        }
    }
}
