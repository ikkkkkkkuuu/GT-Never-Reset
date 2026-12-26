package com.xyp.gtneverreset.common.gui;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import java.util.stream.IntStream;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.IPanelHandler;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.drawable.ItemDrawable;
import com.cleanroommc.modularui.factory.GuiData;
import com.cleanroommc.modularui.factory.PlayerInventoryGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.RichTooltip;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.LongValue;
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.InteractionSyncHandler;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.StringSyncValue;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.sizer.Unit.Measure;
import com.cleanroommc.modularui.widgets.Dialog;
import com.cleanroommc.modularui.widgets.PagedWidget;
import com.cleanroommc.modularui.widgets.TextWidget;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.xyp.gtneverreset.common.item.items.ItemUniversalWand;
import com.xyp.gtneverreset.common.packet.UniversalWandNetwork;
import com.xyp.gtneverreset.common.wand.UniversalWandAccelerationHandler;
import com.xyp.gtneverreset.common.wand.UniversalWandFeature;
import com.xyp.gtneverreset.config.UniversalWandConfig;
import com.xyp.gtnrlib.gui.theme.AE2Theme;
import com.xyp.gtnrlib.gui.theme.AE2Theme.Icon;
import com.xyp.gtnrlib.gui.theme.ae2.AE2Look;
import com.xyp.gtnrlib.gui.theme.ae2.AE2PanelPainter;
import com.xyp.gtnrlib.gui.theme.ae2.AE2SettingIcon;
import com.xyp.gtnrlib.gui.theme.ae2.IconSource;
import com.xyp.gtnrlib.gui.widget.AE2Button;
import com.xyp.gtnrlib.gui.widget.CloseButton;
import com.xyp.gtnrlib.gui.widget.Divider;
import com.xyp.gtnrlib.gui.widget.IconButton;
import com.xyp.gtnrlib.gui.widget.ListRow;
import com.xyp.gtnrlib.gui.widget.NumberEntryWidget;
import com.xyp.gtnrlib.gui.widget.PageTabs;
import com.xyp.gtnrlib.gui.widget.SlideSwitch;
import com.xyp.gtnrlib.gui.widget.ThemedButton;
import com.xyp.gtnrlib.gui.widget.ValueStepper;
import com.xyp.gtnrlib.gui.widget.VerticalButtonBar;

/** Item settings always refer to the exact stack that opened this screen. */
public final class UniversalWandGui {

    private static final int LEFT = VerticalButtonBar.WIDTH - VerticalButtonBar.OVERLAP;
    private static final int RIGHT = AE2Theme.PAGE_TAB_SIZE - AE2Theme.PAGE_TAB_INSET;
    private static final int PAD = 8, GAP = 6, TOP = 22;
    private static final int ROW = 20, BUTTON = 18, PAGE_W = 206, PAGE_H = ROW * 10 + 2 * AE2Look.WELL_EDGE;
    private static final int MAIN_W = LEFT + PAD + 112 + GAP + PAGE_W + PAD + RIGHT;
    private static final int MAIN_H = TOP + PAGE_H + PAD;
    private static final int CONTROL = 96, INSET = ListRow.END_INSET;
    private static final int PREVIEW_HEIGHT = 84, COMPACT_PREVIEW_HEIGHT = 60;
    private static final int PROTECTION_WIDTH = 106, CLOSE_SPACE = 16;
    private static final int RATES_PER_PAGE = 10;

    private static final int HISTORY_W = 316;
    private static final int HISTORY_H = 236;
    private static final int CONFIRM_W = 228;
    private static final int CONFIRM_H = 92;

    private static final int[] GAP_PRESETS = { 1, 8, 32, 128 };
    private static final int[] AOE_PRESETS = { 0, 2, 5, 13 };
    private static final int MAX_AOE_INDEX = (ItemUniversalWand.MAX_AOE_SIZE - 1) / 2;

    private UniversalWandGui() {}

    public static ModularPanel build(GuiData data, PanelSyncManager syncManager) {
        EntityPlayer player = data.getPlayer();
        ItemStack expected = data instanceof PlayerInventoryGuiData inventoryData ? inventoryData.getUsedItemStack()
            : player.getHeldItem();

        BooleanSyncValue fortune = new BooleanSyncValue(
            () -> ItemUniversalWand.getEnchantMode(expected) == ItemUniversalWand.EnchantMode.FORTUNE,
            value -> ItemUniversalWand.setEnchantMode(
                player,
                expected,
                value ? ItemUniversalWand.EnchantMode.FORTUNE : ItemUniversalWand.EnchantMode.SILK)).allowC2S();
        BooleanSyncValue protection = new BooleanSyncValue(
            () -> ItemUniversalWand.isProtectionMode(expected),
            value -> ItemUniversalWand.setProtectionMode(player, expected, value)).allowC2S();
        BooleanSyncValue bedrock = new BooleanSyncValue(
            () -> ItemUniversalWand.isForceBedrock(expected),
            value -> ItemUniversalWand.setForceBedrock(player, expected, value)).allowC2S();
        BooleanSyncValue enhanced = new BooleanSyncValue(
            () -> ItemUniversalWand.isEnhancedChain(expected),
            value -> ItemUniversalWand.setEnhancedChain(player, expected, value)).allowC2S();
        BooleanSyncValue small = new BooleanSyncValue(
            () -> ItemUniversalWand.isGtSmallChainEnabled(expected),
            value -> ItemUniversalWand.setGtSmallChainEnabled(player, expected, value)).allowC2S();
        IntSyncValue cooldown = new IntSyncValue(
            () -> ItemUniversalWand.getBreakCooldown(expected),
            value -> ItemUniversalWand.setBreakCooldown(player, expected, value)).allowC2S();
        IntSyncValue radius = new IntSyncValue(
            () -> ItemUniversalWand.getEnhancedChainRadius(expected),
            value -> ItemUniversalWand.setEnhancedChainRadius(player, expected, value)).allowC2S();
        IntSyncValue max = new IntSyncValue(
            () -> ItemUniversalWand.getMaxMiningCount(expected),
            value -> ItemUniversalWand.setMaxMiningCount(player, expected, value)).allowC2S();
        BooleanSyncValue ae = new BooleanSyncValue(
            () -> ItemUniversalWand.isAePriority(expected),
            value -> { if (!player.worldObj.isRemote) ItemUniversalWand.setAePriority(player, expected, value); })
                .allowC2S();
        BooleanSyncValue aeBound = new BooleanSyncValue(
            () -> !ItemUniversalWand.getAeBinding(expected)
                .hasNoTags());
        BooleanSyncValue inventory = new BooleanSyncValue(
            () -> ItemUniversalWand.isInventoryCollection(expected),
            value -> {
                if (!player.worldObj.isRemote) ItemUniversalWand.setInventoryCollection(player, expected, value);
                else if (!value) ae.setBoolValue(false, false, false);
            }).allowC2S();
        BooleanSyncValue backfill = new BooleanSyncValue(
            () -> ItemUniversalWand.isOreBackfillEnabled(expected),
            value -> ItemUniversalWand.setOreBackfillEnabled(player, expected, value)).allowC2S();
        BooleanSyncValue crops = new BooleanSyncValue(
            () -> ItemUniversalWand.isCropHarvestEnabled(expected),
            value -> ItemUniversalWand.setCropHarvestEnabled(player, expected, value)).allowC2S();
        BooleanSyncValue cropSticks = new BooleanSyncValue(
            () -> ItemUniversalWand.isCropSticksEnabled(expected),
            value -> ItemUniversalWand.setCropSticksEnabled(player, expected, value)).allowC2S();
        BooleanSyncValue forceKill = new BooleanSyncValue(
            () -> ItemUniversalWand.isForceKillEnabled(expected),
            value -> ItemUniversalWand.setForceKillEnabled(player, expected, value)).allowC2S();
        BooleanSyncValue beheading = new BooleanSyncValue(
            () -> ItemUniversalWand.isBeheadingEnabled(expected),
            value -> ItemUniversalWand.setBeheadingEnabled(player, expected, value)).allowC2S();
        BooleanSyncValue spawnEgg = new BooleanSyncValue(
            () -> ItemUniversalWand.isSpawnEggEnabled(expected),
            value -> ItemUniversalWand.setSpawnEggEnabled(player, expected, value)).allowC2S();
        BooleanSyncValue teleport = new BooleanSyncValue(
            () -> ItemUniversalWand.isTeleportEnabled(expected),
            value -> ItemUniversalWand.setTeleportEnabled(player, expected, value)).allowC2S();
        BooleanSyncValue playerProtection = new BooleanSyncValue(
            () -> ItemUniversalWand.isPlayerProtectionEnabled(expected),
            value -> ItemUniversalWand.setPlayerProtectionEnabled(player, expected, value)).allowC2S();
        BooleanSyncValue noAggro = new BooleanSyncValue(
            () -> ItemUniversalWand.isNoAggroEnabled(expected),
            value -> ItemUniversalWand.setNoAggroEnabled(player, expected, value)).allowC2S();
        BooleanSyncValue flightOverride = new BooleanSyncValue(
            () -> ItemUniversalWand.isFlightSpeedOverrideEnabled(expected),
            value -> ItemUniversalWand.setFlightSpeedOverrideEnabled(player, expected, value)).allowC2S();
        IntSyncValue aoeSize = new IntSyncValue(
            () -> (ItemUniversalWand.getAoeSize(expected) - 1) / 2,
            value -> ItemUniversalWand
                .setAoeSize(player, expected, Math.max(0, Math.min(MAX_AOE_INDEX, value)) * 2 + 1)).allowC2S();
        BooleanSyncValue acceleration = new BooleanSyncValue(
            () -> ItemUniversalWand.isTimeAccelerationEnabled(expected),
            value -> ItemUniversalWand.setTimeAccelerationEnabled(player, expected, value)).allowC2S();
        IntSyncValue accelerationRate = new IntSyncValue(
            () -> ItemUniversalWand.getAccelerationRate(expected),
            value -> ItemUniversalWand.setAccelerationRate(player, expected, value)).allowC2S();
        IntSyncValue accelerationMode = new IntSyncValue(
            () -> ItemUniversalWand.getAccelerationMode(expected),
            value -> ItemUniversalWand.setAccelerationMode(player, expected, value)).allowC2S();
        BooleanSyncValue accelerationGtMode = new BooleanSyncValue(
            () -> ItemUniversalWand.isAccelerationGtMode(expected),
            value -> ItemUniversalWand.setAccelerationGtMode(player, expected, value)).allowC2S();

        syncManager.syncValue("wand_fortune", 0, fortune);
        syncManager.syncValue("wand_protection", 0, protection);
        syncManager.syncValue("wand_force_bedrock", 0, bedrock);
        syncManager.syncValue("wand_enhanced_chain", 0, enhanced);
        syncManager.syncValue("wand_gt_small_chain", 0, small);
        syncManager.syncValue("wand_break_cooldown", 0, cooldown);
        syncManager.syncValue("wand_enhanced_radius", 0, radius);
        syncManager.syncValue("wand_max_mining_count", 0, max);
        syncManager.syncValue("wand_collect_items", 0, inventory);
        syncManager.syncValue("wand_ae_priority", 0, ae);
        syncManager.syncValue("wand_ae_bound", 0, aeBound);
        syncManager.syncValue("wand_ore_backfill", 0, backfill);
        syncManager.syncValue("wand_crop_harvest", 0, crops);
        syncManager.syncValue("wand_crop_sticks", 0, cropSticks);
        syncManager.syncValue("wand_force_kill", 0, forceKill);
        syncManager.syncValue("wand_beheading", 0, beheading);
        syncManager.syncValue("wand_spawn_egg", 0, spawnEgg);
        syncManager.syncValue("wand_teleport", 0, teleport);
        syncManager.syncValue("wand_player_protection", 0, playerProtection);
        syncManager.syncValue("wand_no_aggro", 0, noAggro);
        syncManager.syncValue("wand_flight_speed_override", 0, flightOverride);
        syncManager.syncValue("wand_aoe_size", 0, aoeSize);
        syncManager.syncValue("wand_time_acceleration", 0, acceleration);
        syncManager.syncValue("wand_acceleration_rate", 0, accelerationRate);
        syncManager.syncValue("wand_acceleration_mode", 0, accelerationMode);
        syncManager.syncValue("wand_acceleration_gt_mode", 0, accelerationGtMode);

        IPanelHandler historyHandler = syncManager.syncedPanel(
            "gtneverreset_wand_acceleration_history",
            true,
            (historyManager, handler) -> historyPanel(player, historyManager));

        ModularPanel panel = ModularPanel.defaultPanel("gtneverreset_universal_wand", MAIN_W, MAIN_H);
        panel.width(
            () -> Math.min(
                MAIN_W,
                panel.getScreen()
                    .getScreenArea().width),
            Measure.PIXEL)
            .background(AE2PanelPainter.panelBackground(panel, LEFT, RIGHT))
            .disableThemeBackground(true)
            .disableHoverThemeBackground(true);
        // #tr gtnr.gui.universal_wand.title
        // # Universal Wand
        // # zh_CN 无用之杖
        panel.child(
            themedText(() -> tr("title"), false).left(LEFT + PAD)
                .onUpdateListener(title -> title.scale(title.getArea().width < 76 ? 0.68f : 1f))
                .top(1)
                .right(RIGHT + PAD + PAGE_W + GAP)
                .height(TOP - 2)
                .textAlign(Alignment.CenterLeft));
        // #tr gtnr.gui.universal_wand.protection
        // # Protection mode
        // # zh_CN 保护模式
        // #tr gtnr.gui.universal_wand.protection.tooltip
        // # Prevent accidental mining and pause automatic harvesting.
        // # zh_CN 防止误挖，暂停自动收菜。
        panel.child(
            stateSwitch("protection", protection).right(RIGHT + PAD + CLOSE_SPACE)
                .top(4)
                .size(PROTECTION_WIDTH, 15));
        panel.child(
            CloseButton.panelCorner()
                .right(RIGHT + 5));
        panel.child(
            buildOverview(
                expected,
                fortune,
                inventory,
                ae,
                aeBound,
                protection,
                crops,
                aoeSize,
                acceleration,
                accelerationRate));

        PagedWidget.Controller controller = new PagedWidget.Controller();
        PageTabs tabs = new PageTabs(controller::getActivePageIndex, controller::setPage);
        PagedWidget<?> pages = new PagedWidget<>().controller(controller)
            .right(RIGHT + PAD)
            .top(0)
            .size(PAGE_W, TOP + PAGE_H);
        // #tr gtnr.gui.universal_wand.tab.mining
        // # Mining
        // # zh_CN 采矿
        addPage(
            pages,
            tabs,
            "mining",
            Items.diamond_pickaxe,
            buildMiningPage(fortune, cooldown, enhanced, small, radius, max, backfill, bedrock));
        // #tr gtnr.gui.universal_wand.tab.collection
        // # Collection
        // # zh_CN 采集与收集
        addPage(pages, tabs, "collection", Items.wheat, buildCollectionPage(inventory, ae, crops, cropSticks));
        // #tr gtnr.gui.universal_wand.tab.combat
        // # Combat
        // # zh_CN 战斗
        addPage(pages, tabs, "combat", Items.diamond_sword, buildCombatPage(forceKill, beheading, spawnEgg, aoeSize));
        // #tr gtnr.gui.universal_wand.tab.abilities
        // # Abilities
        // # zh_CN 移动与保护
        addPage(
            pages,
            tabs,
            "abilities",
            Items.feather,
            buildAbilitiesPage(playerProtection, noAggro, teleport, flightOverride));
        // #tr gtnr.gui.universal_wand.tab.acceleration
        // # Acceleration
        // # zh_CN 时间加速
        addPage(
            pages,
            tabs,
            "acceleration",
            Items.clock,
            buildAccelerationPage(
                acceleration,
                accelerationRate,
                accelerationMode,
                accelerationGtMode,
                historyHandler));

        panel.child(pages);
        panel.child(
            tabs.right(0)
                .top(TOP));
        panel.child(
            new VerticalButtonBar().add(shortcut("enhanced_chain", enhanced, AE2SettingIcon.CRAFT_HAMMER))
                .add(shortcut("collect_items", inventory, Icon.DOWNLOAD))
                .add(shortcut("teleport", teleport, Icon.MOVE_TO))
                .add(shortcut("time_acceleration", acceleration, Icon.PLAY))
                .button(() -> Icon.FILE, () -> tr("acceleration_history"), historyHandler::openPanel)
                .available(UniversalWandFeature.ACCELERATION::allowed)
                .pos(0, 0));
        return panel;
    }

    private static void addPage(PagedWidget<?> pages, PageTabs tabs, String name, Item icon, Flow content) {
        IconSource source = IconSource.of(new ItemStack(icon));
        Supplier<String> title = () -> tr("tab." + name);
        tabs.tab(() -> source, title);
        pages.addPage(
            new ParentWidget<>().size(PAGE_W, TOP + PAGE_H)
                .child(
                    themedText(title, false).pos(0, 6)
                        .size(PAGE_W - PROTECTION_WIDTH - CLOSE_SPACE - 4, 12))
                .child(content.pos(0, TOP)));
    }

    private static IconButton shortcut(String key, BooleanSyncValue value, IconSource icon) {
        return new IconButton(() -> icon, () -> value.setBoolValue(!value.getBoolValue(), true, true))
            .name("quick_" + key)
            .selected(value::getBoolValue)
            .available(() -> controlAllowed(key))
            .tooltipDynamic(tooltip -> {
                tooltip.addLine(tr(key) + " · " + stateLabel(value.getBoolValue()));
                featureTooltip(tooltip, key);
            });
    }

    private static String stateLabel(boolean enabled) {
        return StatCollector.translateToLocal("gtnr.item.universal_wand." + (enabled ? "enabled" : "disabled"));
    }

    private static Flow buildOverview(ItemStack stack, BooleanSyncValue fortune, BooleanSyncValue inventory,
        BooleanSyncValue ae, BooleanSyncValue aeBound, BooleanSyncValue protection, BooleanSyncValue crops,
        IntSyncValue aoeSize, BooleanSyncValue acceleration, IntSyncValue rate) {
        Flow overview = Flow.column()
            .crossAxisAlignment(Alignment.CrossAxis.CENTER)
            .left(LEFT + PAD)
            .right(RIGHT + PAD + PAGE_W + GAP)
            .top(TOP)
            .height(PAGE_H);
        overview.background(
            (context, x, y, w, h, theme) -> AE2Look.of(overview)
                .drawWell(x, y, w, h));
        if (stack != null) {
            overview.child(
                new ParentWidget<>().widthRel(1f)
                    .height(() -> previewHeight(overview), Measure.PIXEL)
                    .child(
                        new ItemDrawable(stack).asWidget()
                            .center()
                            .width(() -> previewSize(overview), Measure.PIXEL)
                            .height(() -> previewSize(overview), Measure.PIXEL)));
        }
        // #tr gtnr.gui.universal_wand.summary_title
        // # Status
        // # zh_CN 当前状态
        overview.child(
            ListRow.header(() -> tr("summary_title"))
                .widthRel(1f));
        overview.child(statusLine(() -> tr(fortune.getBoolValue() ? "fortune" : "silk")));
        // #tr gtnr.gui.universal_wand.drops_ae
        // # AE first
        // # zh_CN 掉落优先入 AE
        // #tr gtnr.gui.universal_wand.drops_unbound
        // # Inventory (no link)
        // # zh_CN AE 未绑定，入背包
        // #tr gtnr.gui.universal_wand.drops_inventory
        // # To inventory
        // # zh_CN 掉落入背包
        // #tr gtnr.gui.universal_wand.drops_ground
        // # Drop on ground
        // # zh_CN 掉落在地面
        overview.child(statusLine(() -> {
            if (!inventory.getBoolValue()) return tr("drops_ground");
            if (!ae.getBoolValue()) return tr("drops_inventory");
            return tr(aeBound.getBoolValue() ? "drops_ae" : "drops_unbound");
        }));
        // #tr gtnr.gui.universal_wand.farming_paused
        // # Farming paused
        // # zh_CN 收菜已暂停
        // #tr gtnr.gui.universal_wand.farming_state
        // # Farming: %s
        // # zh_CN 收菜：%s
        overview.child(
            statusLine(
                () -> crops.getBoolValue() && protection.getBoolValue() ? tr("farming_paused")
                    : StatCollector.translateToLocalFormatted(
                        "gtnr.gui.universal_wand.farming_state",
                        stateLabel(crops.getBoolValue()))));
        overview.child(statusLine(() -> {
            int size = aoeSize.getIntValue() * 2 + 1;
            // #tr gtnr.gui.universal_wand.summary_aoe
            // # Area: %s×%s
            // # zh_CN 范围：%s×%s
            return StatCollector.translateToLocalFormatted("gtnr.gui.universal_wand.summary_aoe", size, size);
        }));
        overview.child(statusLine(() -> {
            // #tr gtnr.gui.universal_wand.summary_accel_off
            // # Accel: Off
            // # zh_CN 加速：关闭
            if (!acceleration.getBoolValue() || rate.getIntValue() <= 0) return tr("summary_accel_off");
            // #tr gtnr.gui.universal_wand.summary_accel_on
            // # Accel: %s
            // # zh_CN 加速：%s
            return StatCollector
                .translateToLocalFormatted("gtnr.gui.universal_wand.summary_accel_on", formatRate(rate.getIntValue()));
        }));
        return overview;
    }

    private static int previewHeight(Flow overview) {
        return overview.getArea().width < 80 ? COMPACT_PREVIEW_HEIGHT : PREVIEW_HEIGHT;
    }

    private static int previewSize(Flow overview) {
        return Math.min(previewHeight(overview), overview.getArea().width) - 8;
    }

    private static TextWidget<?> statusLine(Supplier<String> text) {
        return themedText(text, false).widthRel(1f)
            .expanded()
            .textAlign(Alignment.Center);
    }

    private static Flow settingsPage() {
        Flow page = Flow.column()
            .size(PAGE_W, PAGE_H)
            .padding(0, 0, AE2Look.WELL_EDGE, AE2Look.WELL_EDGE)
            .crossAxisAlignment(Alignment.CrossAxis.CENTER);
        return page.background(AE2PanelPainter.well(page, PAGE_W))
            .disableHoverThemeBackground(true);
    }

    private static Flow buildMiningPage(BooleanSyncValue fortune, IntSyncValue cooldown, BooleanSyncValue enhanced,
        BooleanSyncValue small, IntSyncValue radius, IntSyncValue max, BooleanSyncValue backfill,
        BooleanSyncValue bedrock) {
        Flow page = settingsPage();
        // #tr gtnr.gui.universal_wand.harvest_mode
        // # Harvest
        // # zh_CN 采集模式
        // #tr gtnr.gui.universal_wand.silk
        // # Silk Touch
        // # zh_CN 精准采集
        // #tr gtnr.gui.universal_wand.fortune
        // # Fortune
        // # zh_CN 时运
        page.child(choiceRow("harvest_mode", fortune, "silk", "fortune"));
        // #tr gtnr.gui.universal_wand.cooldown
        // # Cooldown (ticks)
        // # zh_CN 破坏冷却（刻）
        // #tr gtnr.gui.universal_wand.cooldown.tooltip
        // # Mining cooldown after breaking a block: 0–20 ticks. Zero adds no cooldown.
        // # zh_CN 破坏方块后的挖掘冷却，范围 0–20 刻；0 表示不添加冷却。
        page.child(numberRow("cooldown", cooldown, 0, 20));
        // #tr gtnr.gui.universal_wand.section.chain
        // # Chain mining
        // # zh_CN 连锁挖掘
        page.child(sectionHeader("section.chain"));
        // #tr gtnr.gui.universal_wand.enhanced_chain
        // # Enhanced chain
        // # zh_CN 增强连锁
        // #tr gtnr.gui.universal_wand.enhanced_chain.tooltip
        // # Chain across gaps between matching blocks, with adjustable gap and block limits.
        // # zh_CN 跨越匹配方块之间的间隔继续连锁，间隔与数量可调。
        page.child(toggleRow("enhanced_chain", enhanced));
        // #tr gtnr.gui.universal_wand.gt_small_chain
        // # Small ores
        // # zh_CN 连锁贫瘠矿
        // #tr gtnr.gui.universal_wand.gt_small_chain.tooltip
        // # Chain matching GT large ores together with their small ore variants.
        // # zh_CN GT 大矿石与对应的小矿石（贫瘠矿）混合连锁。
        page.child(toggleRow("gt_small_chain", small));
        // #tr gtnr.gui.universal_wand.radius
        // # Maximum gap
        // # zh_CN 最大间隔
        // #tr gtnr.gui.universal_wand.radius.tooltip
        // # Maximum consecutive non-matching blocks: 1–128. Resets at each matching block.
        // # zh_CN 允许跨越的连续非匹配方块数，范围 1–128；每遇到匹配方块重新计数。
        page.child(numberRow("radius", radius, 1, 128));
        // #tr gtnr.gui.universal_wand.quick_presets
        // # Presets
        // # zh_CN 快捷预设
        page.child(
            new ListRow(() -> tr("quick_presets")).size(PAGE_W, ROW)
                .control(presets("radius", radius, GAP_PRESETS, Integer::toString), 126, BUTTON));
        // #tr gtnr.gui.universal_wand.max_count
        // # Max blocks
        // # zh_CN 最大挖掘方块
        // #tr gtnr.gui.universal_wand.max_count.tooltip
        // # Maximum blocks processed by one chain-mining operation. Minimum: 1.
        // # zh_CN 一次连锁挖掘最多处理的方块数，最小为 1。
        page.child(numberRow("max_count", max, 1, Integer.MAX_VALUE));
        // #tr gtnr.gui.universal_wand.ore_backfill
        // # Backfill mined ores
        // # zh_CN 矿脉回填石头
        // #tr gtnr.gui.universal_wand.ore_backfill.tooltip
        // # Replace successfully chain-mined ores with stone. Does not fill ordinary blocks or single-block mining.
        // # zh_CN 用石头回填成功连锁挖掉的矿石；不填普通方块，单独挖掘时不回填。
        page.child(toggleRow("ore_backfill", backfill));
        // #tr gtnr.gui.universal_wand.force_bedrock
        // # Force bedrock mining
        // # zh_CN 强制挖掘基岩
        // #tr gtnr.gui.universal_wand.force_bedrock.tooltip
        // # Allow R to remove the targeted vanilla bedrock.
        // # zh_CN 允许按 R 移除准星指向的原版基岩。
        page.child(toggleRow("force_bedrock", bedrock));
        return page;
    }

    private static Flow buildCollectionPage(BooleanSyncValue inventory, BooleanSyncValue ae, BooleanSyncValue crops,
        BooleanSyncValue cropSticks) {
        Flow page = settingsPage();
        // #tr gtnr.gui.universal_wand.section.drops
        // # Drop Collection
        // # zh_CN 掉落物收集
        page.child(sectionHeader("section.drops"));
        // #tr gtnr.gui.universal_wand.collect_items
        // # Item collection
        // # zh_CN 物品收集
        // #tr gtnr.gui.universal_wand.collect_items.tooltip
        // # Collect harvest and kill drops. Turning this off also turns off AE priority.
        // # zh_CN 自动拾取采集和击杀产生的掉落物。关闭此项会同时关闭 AE 优先存入。
        page.child(toggleRow("collect_items", inventory));
        // #tr gtnr.gui.universal_wand.ae_priority
        // # Store drops in AE first
        // # zh_CN AE 优先存入
        // #tr gtnr.gui.universal_wand.ae_priority.tooltip
        // # Requires item collection. Send drops to the bound ME network first. Only leftovers go to your inventory.
        // # zh_CN 需要先开启物品收集。掉落优先存入绑定的 ME 网络，装不下的部分才进背包。
        page.child(
            toggleRow("ae_priority", ae).available(() -> inventory.getBoolValue() && controlAllowed("ae_priority")));
        // #tr gtnr.gui.universal_wand.collection_hint
        // # Sneak-right-click an ME Wireless Access Point to bind or unbind. Enable item collection before AE priority.
        // # zh_CN 潜行右键 ME 无线访问点可绑定或解绑。 先开启物品收集，再开启 AE 优先存入。
        page.child(hint("collection_hint"));
        // #tr gtnr.gui.universal_wand.section.farming
        // # Automatic Farming
        // # zh_CN 自动农作
        page.child(sectionHeader("section.farming"));
        // #tr gtnr.gui.universal_wand.crop_harvest
        // # Automatic crop harvesting
        // # zh_CN 全自动收菜
        // #tr gtnr.gui.universal_wand.crop_harvest.tooltip
        // # While held, harvest mature crops in a 16x16x3 area every second. Pauses in protection mode.
        // # zh_CN 手持时每秒自动收获周围 16×16×3 范围的成熟作物；保护模式下暂停。
        page.child(toggleRow("crop_harvest", crops));
        // #tr gtnr.gui.universal_wand.crop_sticks
        // # Crop-stick support
        // # zh_CN 支持作物架
        // #tr gtnr.gui.universal_wand.crop_sticks.tooltip
        // # Include Crops NH crops in automatic harvesting, keeping crops and sticks intact.
        // # zh_CN 自动收菜时也收获 Crops NH 作物架，保留作物与架子。
        page.child(toggleRow("crop_sticks", cropSticks));
        page.child(hint("crop_harvest.tooltip"));
        return page;
    }

    private static Flow buildCombatPage(BooleanSyncValue forceKill, BooleanSyncValue beheading,
        BooleanSyncValue spawnEgg, IntSyncValue aoeSize) {
        Flow page = settingsPage();
        // #tr gtnr.gui.universal_wand.section.combat
        // # Combat Features
        // # zh_CN 战斗特性
        page.child(sectionHeader("section.combat"));
        // #tr gtnr.gui.universal_wand.force_kill
        // # Force kill
        // # zh_CN 强制击杀
        // #tr gtnr.gui.universal_wand.force_kill.tooltip
        // # Attempt to kill the target directly, excluding players and known allies.
        // # zh_CN 尝试直接击杀目标，排除玩家与已识别友方。
        page.child(toggleRow("force_kill", forceKill));
        // #tr gtnr.gui.universal_wand.beheading
        // # Beheading
        // # zh_CN 斩首
        // #tr gtnr.gui.universal_wand.beheading.tooltip
        // # Get an extra skull from vanilla or Special Mobs skeletons, wither skeletons, zombies and creepers.
        // # zh_CN 击杀原版及 Special Mobs 的骷髅、凋灵骷髅、僵尸或苦力怕，额外获得头颅。
        page.child(toggleRow("beheading", beheading));
        // #tr gtnr.gui.universal_wand.spawn_egg
        // # Spawn Egg
        // # zh_CN 生物捕捉
        // #tr gtnr.gui.universal_wand.spawn_egg.tooltip
        // # Get a spawn egg from supported mobs on kill. Original mob data is not retained.
        // # zh_CN 击杀支持的生物时获得刷怪蛋，不保留原生物数据。
        page.child(toggleRow("spawn_egg", spawnEgg));
        // #tr gtnr.gui.universal_wand.section.aoe
        // # Area Attack
        // # zh_CN 范围攻击
        page.child(sectionHeader("section.aoe"));
        // #tr gtnr.gui.universal_wand.aoe_size
        // # Attack area
        // # zh_CN 范围攻击大小
        // #tr gtnr.gui.universal_wand.aoe_size.tooltip
        // # Attack area: 1x1 to 27x27, extending 3 blocks above and below. 1x1 disables area attacks.
        // # zh_CN 攻击范围 1×1–27×27，高度上下各 3 格；1×1 关闭范围攻击。
        ValueStepper area = new ValueStepper(() -> areaLabel(aoeSize.getIntValue()), step -> {
            int next = Math.max(0, Math.min(MAX_AOE_INDEX, aoeSize.getIntValue() + step));
            aoeSize.setIntValue(next, true, true);
        }).wheel(true)
            .available(() -> controlAllowed("aoe_size"))
            .tooltipDynamic(tooltip -> featureTooltip(tooltip, "aoe_size"));
        page.child(
            new ListRow(() -> tr("aoe_size")).size(PAGE_W, ROW)
                .control(area, CONTROL, BUTTON)
                .available(() -> controlAllowed("aoe_size"))
                .tooltipDynamic(tooltip -> featureTooltip(tooltip, "aoe_size")));
        page.child(
            presets("aoe_size", aoeSize, AOE_PRESETS, UniversalWandGui::areaLabel).size(PAGE_W - 2 * INSET, ROW));
        page.child(hint("aoe_size.tooltip"));
        return page;
    }

    private static String areaLabel(int index) {
        int size = index * 2 + 1;
        return size + "×" + size;
    }

    private static Flow buildAbilitiesPage(BooleanSyncValue playerProtection, BooleanSyncValue noAggro,
        BooleanSyncValue teleport, BooleanSyncValue flightOverride) {
        Flow page = settingsPage();
        // #tr gtnr.gui.universal_wand.section.survival
        // # Survival Protection
        // # zh_CN 生存防护
        page.child(sectionHeader("section.survival"));
        // #tr gtnr.gui.universal_wand.player_protection
        // # Player protection
        // # zh_CN 玩家保护
        // #tr gtnr.gui.universal_wand.player_protection.tooltip
        // # While carried, prevent damage and death and clear harmful effects.
        // # zh_CN 携带时免疫伤害与死亡，并清除负面药效。
        page.child(toggleRow("player_protection", playerProtection));
        // #tr gtnr.gui.universal_wand.no_aggro
        // # Advanced stealth
        // # zh_CN 高级隐身
        // #tr gtnr.gui.universal_wand.no_aggro.tooltip
        // # While carried, hide, stop natural and vanilla spawner spawns, and keep interactions enabled.
        // # zh_CN 携带时隐身、免仇恨，不触发自然刷怪与原版刷怪笼；仍可交互。
        page.child(toggleRow("no_aggro", noAggro));
        page.child(hint("no_aggro.tooltip"));
        // #tr gtnr.gui.universal_wand.section.mobility
        // # Mobility
        // # zh_CN 机动与飞行
        page.child(sectionHeader("section.mobility"));
        // #tr gtnr.gui.universal_wand.teleport
        // # Teleport
        // # zh_CN 传送
        // #tr gtnr.gui.universal_wand.teleport.tooltip
        // # Sneak-right-click to blink or right-click a travel anchor. Skipped if another action runs.
        // # zh_CN 潜行右键向准星方向瞬移，或右键传送锚点传送（触发其他右键功能时不生效）。
        page.child(toggleRow("teleport", teleport));
        // #tr gtnr.gui.universal_wand.flight_speed_override
        // # Flight speed override
        // # zh_CN 飞行速度覆盖
        // #tr gtnr.gui.universal_wand.flight_speed_override.tooltip
        // # On: use wand speed, ignore armor boosts, brake faster (default). Off: keep armor boosts.
        // # zh_CN 开启：按工具速度飞行并屏蔽装备加速，松手更快刹停（默认）。关闭：保留装备加速。
        page.child(toggleRow("flight_speed_override", flightOverride));
        page.child(hint("teleport.tooltip"));
        return page;
    }

    private static Flow buildAccelerationPage(BooleanSyncValue enabled, IntSyncValue rate, IntSyncValue mode,
        BooleanSyncValue gtMode, IPanelHandler historyHandler) {
        Flow page = settingsPage();
        BooleanSupplier accelAllowed = UniversalWandFeature.ACCELERATION::allowed;
        // #tr gtnr.gui.universal_wand.time_acceleration
        // # Time acceleration
        // # zh_CN 时间加速
        // #tr gtnr.gui.universal_wand.time_acceleration.tooltip
        // # Sneak-right-click to apply your settings to a target, including one accelerated by an NH teammate.
        // # zh_CN 开启后手持工具 Shift+右键目标，应用当前设置。也可调整同一 NH 队伍成员设置的加速。
        page.child(toggleRow("time_acceleration", enabled));
        // #tr gtnr.gui.universal_wand.acceleration_engine
        // # Engine
        // # zh_CN 加速方式
        // #tr gtnr.gui.universal_wand.acceleration_engine_normal
        // # Normal
        // # zh_CN 普通模式
        // #tr gtnr.gui.universal_wand.acceleration_engine_normal.tooltip
        // # Speed up full operation with normal energy use. Reapply to update a target.
        // # zh_CN 完整加速目标运行，正常消耗能源；重新应用后生效。
        // #tr gtnr.gui.universal_wand.acceleration_engine_gt
        // # GT
        // # zh_CN GT 模式
        // #tr gtnr.gui.universal_wand.acceleration_engine_gt.tooltip
        // # Advance GT machine progress; accelerate other targets normally. Reapply to update a target.
        // # zh_CN GT 机器加速进度，其他目标正常加速；重新应用后生效。
        page.child(choiceRow("acceleration_engine", gtMode, "acceleration_engine_normal", "acceleration_engine_gt"));
        addRates(page, rate, accelAllowed);
        // #tr gtnr.gui.universal_wand.acceleration_duration
        // # Duration mode
        // # zh_CN 持续模式
        page.child(sectionHeader("acceleration_duration"));
        // #tr gtnr.gui.universal_wand.acceleration_mode_0
        // # Timed 30s (full speed)
        // # zh_CN 限时 30 秒（全速）
        // #tr gtnr.gui.universal_wand.acceleration_mode_1
        // # Permanent (slows when idle/lagging)
        // # zh_CN 永久加速（空闲/卡顿时自动降速）
        // #tr gtnr.gui.universal_wand.acceleration_mode_2
        // # Permanent (always full speed)
        // # zh_CN 永久加速（始终全速）
        for (int value = 0; value < 3; value++) {
            int selectedMode = value;
            page.child(
                new AE2Button(
                    () -> tr("acceleration_mode_" + selectedMode),
                    () -> mode.setIntValue(selectedMode, true, true)).selected(() -> mode.getIntValue() == selectedMode)
                        .available(accelAllowed)
                        .name("acceleration_mode_" + selectedMode)
                        .size(PAGE_W - 2 * INSET, BUTTON)
                        .margin(0, 0, 1, 1));
        }
        // #tr gtnr.gui.universal_wand.acceleration_history
        // # History (Permanent Targets)
        // # zh_CN 永久加速历史
        page.child(
            new AE2Button(() -> tr("acceleration_history"), historyHandler::openPanel).available(accelAllowed)
                .name("history")
                .size(PAGE_W - 2 * INSET, BUTTON)
                .margin(0, 0, 1, 1));
        return page;
    }

    private static void addRates(Flow page, IntSyncValue rate, BooleanSupplier allowed) {
        int[] rates = IntStream.concat(IntStream.of(0), IntStream.of(UniversalWandConfig.accelerationRates()))
            .toArray();
        int pageCount = (rates.length + RATES_PER_PAGE - 1) / RATES_PER_PAGE;
        PagedWidget.Controller ratePages = new PagedWidget.Controller();
        PagedWidget<?> gears = new PagedWidget<>().controller(ratePages)
            .size(PAGE_W - 2 * INSET, ROW * 2);
        // #tr gtnr.gui.universal_wand.acceleration_multiplier
        // # Acceleration multiplier
        // # zh_CN 加速倍率
        ListRow title = sectionHeader("acceleration_multiplier");
        if (pageCount > 1) {
            ValueStepper pager = new ValueStepper(
                () -> (ratePages.getActivePageIndex() + 1) + "/" + pageCount,
                step -> ratePages.setPage(Math.floorMod(ratePages.getActivePageIndex() + step, pageCount))).wheel(true)
                    .name("rate_pages")
                    .size(60, BUTTON);
            page.child(
                Flow.row()
                    .size(PAGE_W, ROW)
                    .crossAxisAlignment(Alignment.CrossAxis.CENTER)
                    .child(title.width(PAGE_W - 60 - INSET))
                    .child(pager.margin(0, INSET, 0, 0)));
        } else page.child(title);
        int columns = RATES_PER_PAGE / 2;
        int pitch = (PAGE_W - 2 * INSET) / columns;
        for (int p = 0; p < pageCount; p++) {
            ParentWidget<?> grid = new ParentWidget<>().sizeRel(1f);
            for (int cell = 0; cell < RATES_PER_PAGE && p * RATES_PER_PAGE + cell < rates.length; cell++) {
                int selectedRate = rates[p * RATES_PER_PAGE + cell];
                // #tr gtnr.gui.universal_wand.acceleration_off
                // # OFF
                // # zh_CN 关闭
                String label = selectedRate == 0 ? tr("acceleration_off") : formatRate(selectedRate);
                grid.child(
                    new AE2Button(() -> label, () -> rate.setIntValue(selectedRate, true, true))
                        .name("rate_" + selectedRate)
                        .selected(() -> rate.getIntValue() == selectedRate)
                        .available(allowed)
                        .tooltipAutoUpdate(true)
                        .tooltipBuilder(
                            tooltip -> tooltip.addLine(selectedRate == 0 ? tr("acceleration_off") : "x" + selectedRate))
                        .pos(cell % columns * pitch + 1, cell / columns * ROW + 1)
                        .size(pitch - 2, BUTTON));
            }
            gears.addPage(grid);
        }
        page.child(gears);
    }

    private static ModularPanel historyPanel(EntityPlayer player, PanelSyncManager manager) {
        AtomicInteger page = new AtomicInteger();
        StringSyncValue history = new StringSyncValue(
            () -> player.worldObj.isRemote ? ""
                : UniversalWandAccelerationHandler.history(player.getUniqueID(), page.get()));
        manager.syncValue("permanent_history", 0, history);

        ModularPanel panel = new Dialog<>("gtneverreset_wand_acceleration_history").size(HISTORY_W, HISTORY_H);
        panel.child(CloseButton.panelCorner());
        panel.child(
            themedText(() -> tr("acceleration_history"), false).pos(10, 8)
                .size(HISTORY_W - 32, 12));
        panel.child(themedText(() -> {
            String[] header = historyHeader(history);
            if (header.length < 3) return "";
            int own = ownHistoryCount(header);
            return StatCollector.translateToLocalFormatted(
                // #tr gtnr.gui.universal_wand.history_subtitle
                // # Mine (%s) · NH teammates (%s)
                // # zh_CN 我的 %s 项 · NH 队友 %s 项
                "gtnr.gui.universal_wand.history_subtitle",
                own,
                Integer.parseInt(header[2]) - own);
        }, true).pos(10, 22)
            .size(HISTORY_W - 24, 10));
        panel.child(
            new Divider().pos(10, 35)
                .size(HISTORY_W - 20, Divider.HEIGHT));

        ParentWidget<?> listWell = new ParentWidget<>().pos(10, 41)
            .size(HISTORY_W - 20, 148);
        listWell.background(AE2PanelPainter.well(listWell, HISTORY_W - 20));
        // #tr gtnr.gui.universal_wand.history_empty
        // # No permanent acceleration targets
        // # zh_CN 尚无永久加速目标
        listWell.child(
            themedText(() -> tr("history_empty"), true).pos(10, 68)
                .size(HISTORY_W - 40, 14)
                .textAlign(Alignment.Center)
                .setEnabledIf(widget -> historyEntry(history, 0).isEmpty()));

        for (int i = 0; i < UniversalWandAccelerationHandler.HISTORY_PAGE_SIZE; i++) {
            int row = i;
            int rowY = 4 + i * 28;
            ParentWidget<?> rowBox = new ParentWidget<>().pos(4, rowY)
                .size(HISTORY_W - 28, 27)
                .setEnabledIf(widget -> !historyEntry(history, row).isEmpty());
            rowBox.child(themedText(() -> {
                String entry = historyEntry(history, row);
                if (entry.isEmpty()) return "";
                String[] values = entry.split(",", -1);
                return StatCollector.translateToLocalFormatted(
                    // #tr gtnr.gui.universal_wand.history_named_entry
                    // # %s · x%s · %s
                    // # zh_CN %s · x%s · %s
                    "gtnr.gui.universal_wand.history_named_entry",
                    historyName(values),
                    values[4],
                    // #tr gtnr.gui.universal_wand.history_mode_1
                    // # Dynamic
                    // # zh_CN 动态降频
                    // #tr gtnr.gui.universal_wand.history_mode_2
                    // # Full speed
                    // # zh_CN 全速
                    StatCollector.translateToLocal("gtnr.gui.universal_wand.history_mode_" + values[5]));
            }, false).pos(4, 2)
                .size(HISTORY_W - 96, 10));
            rowBox.child(themedText(() -> {
                String entry = historyEntry(history, row);
                if (entry.isEmpty()) return "";
                String[] values = entry.split(",", -1);
                return StatCollector.translateToLocalFormatted(
                    // #tr gtnr.gui.universal_wand.history_location
                    // # Dimension %s %s, %s, %s · %s
                    // # zh_CN 维度 %s %s, %s, %s · %s
                    "gtnr.gui.universal_wand.history_location",
                    values[0],
                    values[1],
                    values[2],
                    values[3],
                    StatCollector.translateToLocal(
                        "gtnr.gui.universal_wand.acceleration_engine_" + ("0".equals(values[8]) ? "normal" : "gt")));
            }, true).pos(4, 14)
                .size(HISTORY_W - 96, 10));
            // #tr gtnr.gui.universal_wand.history_clear
            // # Clear
            // # zh_CN 清理
            rowBox.child(new AE2Button(() -> tr("history_clear"), () -> {
                String entry = historyEntry(history, row);
                if (entry.isEmpty()) return;
                String[] values = entry.split(",");
                UniversalWandNetwork.requestAccelerationManagement(
                    2,
                    Integer.parseInt(values[0]),
                    Integer.parseInt(values[1]),
                    Integer.parseInt(values[2]),
                    Integer.parseInt(values[3]));
            }).name("history_clear_" + row)
                .right(4)
                .top(4)
                .size(52, 18));
            if (i < UniversalWandAccelerationHandler.HISTORY_PAGE_SIZE - 1) {
                rowBox.child(
                    new Divider().pos(2, 26)
                        .size(HISTORY_W - 32, Divider.HEIGHT));
            }
            listWell.child(rowBox);
        }
        panel.child(listWell);

        InteractionSyncHandler previous = new InteractionSyncHandler().setOnMousePressed(mouse -> {
            if (!mouse.isClient() && mouse.mouseButton == 0) {
                int current = historyPageIndex(history);
                page.set(Math.max(0, current - 1));
            }
        });
        InteractionSyncHandler next = new InteractionSyncHandler().setOnMousePressed(mouse -> {
            if (!mouse.isClient() && mouse.mouseButton == 0) {
                int current = historyPageIndex(history);
                int total = historyPageCount(history);
                page.set(Math.min(Math.max(0, total - 1), current + 1));
            }
        });

        IPanelHandler confirmClearAll = IPanelHandler.simple(panel, (parent, p) -> confirmClearAllPanel(), true);

        int barY = 199;
        // #tr gtnr.gui.universal_wand.page_prev
        // # Previous page
        // # zh_CN 上一页
        panel.child(
            new ThemedButton<>().label(() -> "<", () -> historyPageIndex(history) > 0)
                .syncHandler(previous)
                .addTooltipLine(IKey.lang("gtnr.gui.universal_wand.page_prev"))
                .pos(10, barY)
                .size(22, 20));
        panel.child(themedText(() -> {
            String[] header = historyHeader(history);
            return header.length < 3 ? ""
                : (Integer.parseInt(header[0]) + 1) + " / " + header[1] + " (" + header[2] + ")";
        }, false).pos(34, barY + 5)
            .size(66, 12)
            .textAlign(Alignment.Center));
        // #tr gtnr.gui.universal_wand.page_next
        // # Next page
        // # zh_CN 下一页
        panel.child(
            new ThemedButton<>().label(() -> ">", () -> historyPageIndex(history) < historyPageCount(history) - 1)
                .syncHandler(next)
                .addTooltipLine(IKey.lang("gtnr.gui.universal_wand.page_next"))
                .pos(102, barY)
                .size(22, 20));
        // #tr gtnr.gui.universal_wand.history_refresh
        // # Refresh
        // # zh_CN 刷新
        panel.child(
            new AE2Button(
                () -> tr("history_refresh"),
                () -> UniversalWandNetwork.requestAccelerationManagement(4, 0, 0, 0, 0)).pos(130, barY)
                    .size(48, 20));
        // #tr gtnr.gui.universal_wand.history_clear_all
        // # Clear Mine
        // # zh_CN 清空我的
        // #tr gtnr.gui.universal_wand.history_clear_all.tooltip
        // # Remove only your permanent targets. Clear teammates' targets individually.
        // # zh_CN 只清理自己创建的永久加速。队友的加速可逐条清理。
        panel.child(
            new AE2Button(() -> tr("history_clear_all"), confirmClearAll::openPanel).name("history_clear_mine")
                .available(() -> ownHistoryCount(historyHeader(history)) > 0)
                .addTooltipLine(IKey.lang("gtnr.gui.universal_wand.history_clear_all.tooltip"))
                .pos(182, barY)
                .size(70, 20));
        // #tr gtnr.gui.universal_wand.history_back
        // # Back
        // # zh_CN 返回
        panel.child(
            new AE2Button(() -> tr("history_back"), panel::closeIfOpen).pos(256, barY)
                .size(50, 20));
        return panel;
    }

    private static ModularPanel confirmClearAllPanel() {
        ModularPanel dialog = new Dialog<>("gtneverreset_wand_confirm_clear_all").size(CONFIRM_W, CONFIRM_H);
        dialog.child(CloseButton.panelCorner());
        // #tr gtnr.gui.universal_wand.confirm_clear_all.title
        // # Clear My Targets
        // # zh_CN 清空我的永久加速
        dialog.child(
            themedText(() -> tr("confirm_clear_all.title"), false).pos(10, 8)
                .size(CONFIRM_W - 28, 12));
        dialog.child(
            new Divider().pos(10, 23)
                .size(CONFIRM_W - 20, Divider.HEIGHT));
        // #tr gtnr.gui.universal_wand.confirm_clear_all.body
        // # Remove all your permanent targets? This cannot be undone.
        // # zh_CN 确定要清空你创建的永久加速吗？此操作无法撤销。
        dialog.child(
            themedText(() -> tr("confirm_clear_all.body"), false).pos(10, 31)
                .size(CONFIRM_W - 20, 28));
        // #tr gtnr.gui.universal_wand.confirm_clear_all.confirm
        // # Confirm
        // # zh_CN 确认清理
        dialog.child(new AE2Button(() -> tr("confirm_clear_all.confirm"), () -> {
            UniversalWandNetwork.requestAccelerationManagement(3, 0, 0, 0, 0);
            dialog.closeIfOpen();
        }).name("history_confirm_clear")
            .pos(10, 64)
            .size(100, 20));
        // #tr gtnr.gui.universal_wand.confirm_clear_all.cancel
        // # Cancel
        // # zh_CN 取消
        dialog.child(
            new AE2Button(() -> tr("confirm_clear_all.cancel"), dialog::closeIfOpen).pos(118, 64)
                .size(100, 20));
        return dialog;
    }

    private static SlideSwitch stateSwitch(String key, BooleanSyncValue value) {
        return new SlideSwitch().name(key)
            .value(value::getBoolValue)
            .label(IKey.lang("gtnr.gui.universal_wand." + key))
            .available(() -> controlAllowed(key))
            .onMousePressed(button -> {
                if (button != 0 || !controlAllowed(key)) return false;
                value.setBoolValue(!value.getBoolValue(), true, true);
                return true;
            })
            .tooltipDynamic(tooltip -> featureTooltip(tooltip, key));
    }

    private static ListRow sectionHeader(String key) {
        return ListRow.header(() -> tr(key))
            .size(PAGE_W, ROW);
    }

    private static TextWidget<?> hint(String key) {
        return themedText(() -> tr(key), true).size(PAGE_W - 2 * ListRow.TEXT_INSET, 2 * ROW)
            .textAlign(Alignment.CenterLeft);
    }

    private static ListRow toggleRow(String key, BooleanSyncValue value) {
        return new ListRow(() -> tr(key)).name(key)
            .size(PAGE_W, ROW)
            .checkbox(value::getBoolValue, () -> value.setBoolValue(!value.getBoolValue(), true, true))
            .available(() -> controlAllowed(key))
            .tooltipDynamic(tooltip -> featureTooltip(tooltip, key));
    }

    private static ListRow choiceRow(String key, BooleanSyncValue value, String off, String on) {
        Flow choices = Flow.row()
            .childPadding(2)
            .child(choice(off, value, false))
            .child(choice(on, value, true));
        return new ListRow(() -> tr(key)).size(PAGE_W, ROW)
            .control(choices, 128, BUTTON)
            .available(() -> controlAllowed(off));
    }

    private static AE2Button choice(String key, BooleanSyncValue value, boolean selected) {
        AE2Button button = new AE2Button(() -> tr(key), () -> value.setBoolValue(selected, true, true)).name(key)
            .expanded()
            .height(BUTTON)
            .selected(() -> value.getBoolValue() == selected)
            .available(() -> controlAllowed(key));
        if (UniversalWandFeature.forControl(key) != null)
            button.tooltipDynamic(tooltip -> featureTooltip(tooltip, key));
        return button;
    }

    private static Flow presets(String key, IntSyncValue value, int[] options, IntFunction<String> label) {
        Flow row = Flow.row()
            .childPadding(2);
        for (int preset : options) {
            String text = label.apply(preset);
            row.child(
                new AE2Button(() -> text, () -> value.setIntValue(preset, true, true)).name(key + "_" + preset)
                    .expanded()
                    .height(BUTTON)
                    .selected(() -> value.getIntValue() == preset)
                    .available(() -> controlAllowed(key)));
        }
        return row;
    }

    private static ListRow numberRow(String key, IntSyncValue value, int min, int max) {
        NumberEntryWidget field = new NumberEntryWidget().bounds(min, max)
            .resetValue(min)
            .wheel(true)
            .available(() -> controlAllowed(key))
            .value(
                new LongValue.Dynamic(
                    value::getIntValue,
                    next -> value.setIntValue((int) Math.max(min, Math.min(max, next)), true, true)));
        return new ListRow(() -> tr(key)).size(PAGE_W, ROW)
            .control(field, CONTROL, BUTTON)
            .available(() -> controlAllowed(key))
            .tooltipDynamic(tooltip -> {
                featureTooltip(tooltip, key);
                // #tr gtnr.gui.universal_wand.number_hint
                // # Tip: Number fields support scroll wheel, expressions, and right-click reset.
                // # zh_CN 提示：数值框支持滚轮调节、算式输入（如 64*4）与右键重置。
                tooltip.addLine(tr("number_hint"));
            });
    }

    private static TextWidget<?> themedText(Supplier<String> text, boolean muted) {
        TextWidget<?> widget = IKey.dynamic(text)
            .asWidget();
        widget.color(() -> {
            AE2Look look = AE2Look.of(widget);
            if (!muted) return look.panelText(true);
            return look.isAE2() ? look.listDetail() : 0xFF2E2E2E;
        })
            .shadow(false);
        return widget;
    }

    private static String formatRate(int rate) {
        return rate <= 99999 ? "x" + rate
            : "x" + String.format(Locale.ROOT, "%.1e", (double) rate)
                .replace("e+0", "e");
    }

    private static String[] historyHeader(StringSyncValue history) {
        String raw = history.getStringValue();
        if (raw == null || raw.isEmpty()) return new String[0];
        return raw.split(";")[0].split(",");
    }

    private static int historyPageIndex(StringSyncValue history) {
        String[] header = historyHeader(history);
        return header.length >= 1 && !header[0].isEmpty() ? Integer.parseInt(header[0]) : 0;
    }

    private static int historyPageCount(StringSyncValue history) {
        String[] header = historyHeader(history);
        return header.length >= 2 && !header[1].isEmpty() ? Integer.parseInt(header[1]) : 1;
    }

    private static int ownHistoryCount(String[] header) {
        if (header.length < 3) return 0;
        return Integer.parseInt(header.length >= 4 ? header[3] : header[2]);
    }

    private static String historyName(String[] values) {
        String key = new String(
            Base64.getDecoder()
                .decode(values[6]),
            StandardCharsets.UTF_8);
        String name = new String(
            Base64.getDecoder()
                .decode(values[7]),
            StandardCharsets.UTF_8);
        String label = !key.isEmpty() && StatCollector.canTranslate(key) ? StatCollector.translateToLocal(key)
            // #tr gtnr.gui.universal_wand.history_unknown
            // # Unknown block (unloaded)
            // # zh_CN 未知方块（未加载）
            : name.isEmpty() ? tr("history_unknown") : name;
        // #tr gtnr.gui.universal_wand.history_teammate
        // # [Teammate] %s
        // # zh_CN [队友] %s
        return values.length == 10
            ? StatCollector.translateToLocalFormatted("gtnr.gui.universal_wand.history_teammate", label)
            : label;
    }

    private static String historyEntry(StringSyncValue history, int row) {
        String[] entries = history.getStringValue()
            .split(";");
        if (entries.length <= row + 1) return "";
        String entry = entries[row + 1];
        String[] values = entry.split(",", -1);
        return values.length == 9 || values.length == 10 && "team".equals(values[9]) ? entry : "";
    }

    private static boolean controlAllowed(String key) {
        UniversalWandFeature feature = UniversalWandFeature.forControl(key);
        return feature == null || feature.allowed();
    }

    private static void featureTooltip(RichTooltip tooltip, String key) {
        String translation = "gtnr.gui.universal_wand." + key + ".tooltip";
        if (StatCollector.canTranslate(translation)) tooltip.addLine(StatCollector.translateToLocal(translation));
        if (!controlAllowed(key)) tooltip.addLine(ItemUniversalWand.disabledFeatureTooltip());
    }

    private static String tr(String suffix) {
        return StatCollector.translateToLocal("gtnr.gui.universal_wand." + suffix);
    }
}
