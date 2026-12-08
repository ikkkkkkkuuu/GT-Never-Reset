package com.xyp.gtneverreset.common.gui;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.stream.IntStream;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.IPanelHandler;
import com.cleanroommc.modularui.api.drawable.IDrawable;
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
import com.cleanroommc.modularui.widgets.Dialog;
import com.cleanroommc.modularui.widgets.PagedWidget;
import com.cleanroommc.modularui.widgets.TextWidget;
import com.xyp.gtneverreset.common.item.items.ItemUniversalWand;
import com.xyp.gtneverreset.common.packet.UniversalWandNetwork;
import com.xyp.gtneverreset.common.wand.UniversalWandAccelerationHandler;
import com.xyp.gtneverreset.common.wand.UniversalWandFeature;
import com.xyp.gtneverreset.config.UniversalWandConfig;
import com.xyp.gtnrlib.gui.theme.ae2.AE2Look;
import com.xyp.gtnrlib.gui.widget.AE2Button;
import com.xyp.gtnrlib.gui.widget.CloseButton;
import com.xyp.gtnrlib.gui.widget.Divider;
import com.xyp.gtnrlib.gui.widget.NumberEntryWidget;
import com.xyp.gtnrlib.gui.widget.SlideSwitch;
import com.xyp.gtnrlib.gui.widget.ThemedButton;
import com.xyp.gtnrlib.gui.widget.ValueStepper;

/** Item settings always refer to the exact stack that opened this screen. */
public final class UniversalWandGui {

    private static final int MAIN_W = 384;
    private static final int MAIN_H = 248;
    private static final int SIDEBAR_X = 8;
    private static final int SIDEBAR_W = 96;
    private static final int CONTENT_X = 112;
    private static final int CONTENT_Y = 35;
    private static final int CONTENT_W = 264;
    private static final int CONTENT_H = 205;
    private static final int PAGE_W = CONTENT_W - 2 * AE2Look.WELL_EDGE;
    private static final int PAGE_H = CONTENT_H - 2 * AE2Look.WELL_EDGE;
    private static final int INNER_X = 8;
    private static final int INNER_W = PAGE_W - 2 * INNER_X;

    private static final int HISTORY_W = 336;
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
            value -> ItemUniversalWand.setAePriority(player, expected, value)).allowC2S();
        BooleanSyncValue inventory = new BooleanSyncValue(
            () -> ItemUniversalWand.isInventoryCollection(expected),
            value -> ItemUniversalWand.setInventoryCollection(player, expected, value)).allowC2S();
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

        PagedWidget.Controller tabs = new PagedWidget.Controller();
        PagedWidget<?> pages = new PagedWidget<>().controller(tabs)
            .pos(CONTENT_X + AE2Look.WELL_EDGE, CONTENT_Y + AE2Look.WELL_EDGE)
            .size(PAGE_W, PAGE_H)
            .addPage(buildMiningPage(fortune, cooldown, enhanced, small, radius, max, backfill, bedrock))
            .addPage(buildCollectionPage(inventory, ae, crops, cropSticks))
            .addPage(buildCombatPage(forceKill, beheading, spawnEgg, aoeSize))
            .addPage(buildAbilitiesPage(playerProtection, noAggro, teleport, flightOverride))
            .addPage(
                buildAccelerationPage(
                    acceleration,
                    accelerationRate,
                    accelerationMode,
                    accelerationGtMode,
                    historyHandler));

        ModularPanel panel = ModularPanel.defaultPanel("gtneverreset_universal_wand", MAIN_W, MAIN_H);
        panel.child(
            (expected == null ? IDrawable.EMPTY : new ItemDrawable(expected)).asWidget()
                .pos(8, 6)
                .size(16, 16));
        // #tr gtnr.gui.universal_wand.title
        // # Universal Wand
        // # zh_CN 无用之杖
        panel.child(
            themedText(() -> tr("title"), false).pos(28, 10)
                .size(136, 12));
        // #tr gtnr.gui.universal_wand.protection
        // # Protection mode
        // # zh_CN 保护模式
        // #tr gtnr.gui.universal_wand.protection.tooltip
        // # Prevent accidental mining and pause automatic harvesting.
        // # zh_CN 防止误挖，暂停自动收菜。
        panel.child(
            stateSwitch("protection", protection).pos(212, 8)
                .size(146, 14));
        panel.child(CloseButton.panelCorner());
        panel.child(
            new Divider().pos(8, 28)
                .size(MAIN_W - 16, Divider.HEIGHT));

        // #tr gtnr.gui.universal_wand.tab.mining
        // # Mining
        // # zh_CN 采矿
        panel.child(navTab(tabs, 0, "mining"));
        // #tr gtnr.gui.universal_wand.tab.collection
        // # Collection
        // # zh_CN 采集与收集
        panel.child(navTab(tabs, 1, "collection"));
        // #tr gtnr.gui.universal_wand.tab.combat
        // # Combat
        // # zh_CN 战斗
        panel.child(navTab(tabs, 2, "combat"));
        // #tr gtnr.gui.universal_wand.tab.abilities
        // # Abilities
        // # zh_CN 移动与保护
        panel.child(navTab(tabs, 3, "abilities"));
        // #tr gtnr.gui.universal_wand.tab.acceleration
        // # Acceleration
        // # zh_CN 时间加速
        panel.child(navTab(tabs, 4, "acceleration"));

        panel.child(buildSummaryCard(fortune, aoeSize, acceleration, accelerationRate));
        panel.child(wellFrame(CONTENT_X, CONTENT_Y, CONTENT_W, CONTENT_H));
        panel.child(pages);
        return panel;
    }

    private static ParentWidget<?> buildSummaryCard(BooleanSyncValue fortune, IntSyncValue aoeSize,
        BooleanSyncValue acceleration, IntSyncValue accelerationRate) {
        ParentWidget<?> card = wellFrame(SIDEBAR_X, 179, SIDEBAR_W, 61);
        // #tr gtnr.gui.universal_wand.summary_title
        // # Active status
        // # zh_CN 当前状态
        card.child(
            themedText(() -> tr("summary_title"), true).pos(6, 5)
                .size(SIDEBAR_W - 12, 10));
        card.child(
            themedText(() -> tr(fortune.getBoolValue() ? "fortune" : "silk"), false).pos(6, 19)
                .size(SIDEBAR_W - 12, 10));
        card.child(themedText(() -> {
            int size = aoeSize.getIntValue() * 2 + 1;
            // #tr gtnr.gui.universal_wand.summary_aoe
            // # Area: %s×%s
            // # zh_CN 范围：%s×%s
            return StatCollector.translateToLocalFormatted("gtnr.gui.universal_wand.summary_aoe", size, size);
        }, false).pos(6, 32)
            .size(SIDEBAR_W - 12, 10));
        card.child(themedText(() -> {
            int currentRate = accelerationRate.getIntValue();
            boolean active = acceleration.getBoolValue() && currentRate > 0;
            // #tr gtnr.gui.universal_wand.summary_accel_off
            // # Accel: Off
            // # zh_CN 加速：关闭
            if (!active) return tr("summary_accel_off");
            // #tr gtnr.gui.universal_wand.summary_accel_on
            // # Accel: %s
            // # zh_CN 加速：%s
            return StatCollector
                .translateToLocalFormatted("gtnr.gui.universal_wand.summary_accel_on", formatRate(currentRate));
        }, false).pos(6, 45)
            .size(SIDEBAR_W - 12, 10));
        return card;
    }

    private static ParentWidget<?> buildMiningPage(BooleanSyncValue fortune, IntSyncValue cooldown,
        BooleanSyncValue enhanced, BooleanSyncValue small, IntSyncValue radius, IntSyncValue max,
        BooleanSyncValue backfill, BooleanSyncValue bedrock) {
        ParentWidget<?> page = new ParentWidget<>().size(PAGE_W, PAGE_H);
        // #tr gtnr.gui.universal_wand.harvest_mode
        // # Harvest mode
        // # zh_CN 采集模式
        page.child(
            themedText(() -> tr("harvest_mode"), false).pos(INNER_X, 11)
                .size(76, 12));
        // #tr gtnr.gui.universal_wand.silk
        // # Silk Touch
        // # zh_CN 精准采集
        page.child(
            new AE2Button(() -> tr("silk"), () -> fortune.setBoolValue(false, true, true))
                .selected(() -> !fortune.getBoolValue())
                .pos(88, 7)
                .size(80, 18));
        // #tr gtnr.gui.universal_wand.fortune
        // # Fortune
        // # zh_CN 时运
        page.child(
            new AE2Button(() -> tr("fortune"), () -> fortune.setBoolValue(true, true, true))
                .selected(fortune::getBoolValue)
                .pos(172, 7)
                .size(82, 18));

        // #tr gtnr.gui.universal_wand.cooldown
        // # Break cooldown (ticks)
        // # zh_CN 破坏冷却（刻）
        // #tr gtnr.gui.universal_wand.cooldown.tooltip
        // # Mining cooldown after breaking a block: 0–20 ticks. Zero adds no cooldown.
        // # zh_CN 破坏方块后的挖掘冷却，范围 0–20 刻；0 表示不添加冷却。
        page.child(numberRow("cooldown", cooldown, 0, 20, 31));
        page.child(
            new Divider().pos(INNER_X, 54)
                .size(INNER_W, Divider.HEIGHT));

        // #tr gtnr.gui.universal_wand.enhanced_chain
        // # Enhanced chain
        // # zh_CN 增强连锁
        // #tr gtnr.gui.universal_wand.enhanced_chain.tooltip
        // # Chain across gaps between matching blocks, with adjustable gap and block limits.
        // # zh_CN 跨越匹配方块之间的间隔继续连锁，间隔与数量可调。
        page.child(
            stateSwitch("enhanced_chain", enhanced).pos(INNER_X, 61)
                .size(118, 16));
        // #tr gtnr.gui.universal_wand.gt_small_chain
        // # Small ores
        // # zh_CN 连锁贫瘠矿
        // #tr gtnr.gui.universal_wand.gt_small_chain.tooltip
        // # Chain matching GT large ores together with their small ore variants.
        // # zh_CN GT 大矿石与对应的小矿石（贫瘠矿）混合连锁。
        page.child(
            stateSwitch("gt_small_chain", small).pos(134, 61)
                .size(120, 16));

        // #tr gtnr.gui.universal_wand.radius
        // # Maximum gap
        // # zh_CN 最大间隔
        // #tr gtnr.gui.universal_wand.radius.tooltip
        // # Maximum consecutive non-matching blocks: 1–128. Resets at each matching block.
        // # zh_CN 允许跨越的连续非匹配方块数，范围 1–128；每遇到匹配方块重新计数。
        page.child(numberRow("radius", radius, 1, 128, 82));
        // #tr gtnr.gui.universal_wand.quick_presets
        // # Presets
        // # zh_CN 快捷预设
        page.child(
            themedText(() -> tr("quick_presets"), true).pos(INNER_X, 108)
                .size(112, 12));
        for (int i = 0; i < GAP_PRESETS.length; i++) {
            int preset = GAP_PRESETS[i];
            page.child(
                new AE2Button(() -> Integer.toString(preset), () -> radius.setIntValue(preset, true, true))
                    .selected(() -> radius.getIntValue() == preset)
                    .available(() -> controlAllowed("radius"))
                    .pos(128 + i * 32, 104)
                    .size(30, 16));
        }

        // #tr gtnr.gui.universal_wand.max_count
        // # Max blocks
        // # zh_CN 最大挖掘方块
        // #tr gtnr.gui.universal_wand.max_count.tooltip
        // # Maximum blocks processed by one chain-mining operation. Minimum: 1.
        // # zh_CN 一次连锁挖掘最多处理的方块数，最小为 1。
        page.child(numberRow("max_count", max, 1, Integer.MAX_VALUE, 126));
        page.child(
            new Divider().pos(INNER_X, 150)
                .size(INNER_W, Divider.HEIGHT));

        // #tr gtnr.gui.universal_wand.ore_backfill
        // # Backfill mined ores
        // # zh_CN 矿脉回填石头
        // #tr gtnr.gui.universal_wand.ore_backfill.tooltip
        // # Replace successfully chain-mined ores with stone. Does not fill ordinary blocks or single-block mining.
        // # zh_CN 用石头回填成功连锁挖掉的矿石；不填普通方块，单独挖掘时不回填。
        page.child(
            stateSwitch("ore_backfill", backfill).pos(INNER_X, 158)
                .size(118, 16));
        // #tr gtnr.gui.universal_wand.force_bedrock
        // # Force bedrock mining
        // # zh_CN 强制挖掘基岩
        // #tr gtnr.gui.universal_wand.force_bedrock.tooltip
        // # Allow R to remove the targeted vanilla bedrock.
        // # zh_CN 允许按 R 移除准星指向的原版基岩。
        page.child(
            stateSwitch("force_bedrock", bedrock).pos(134, 158)
                .size(120, 16));

        // #tr gtnr.gui.universal_wand.number_hint
        // # Tip: Number fields support scroll wheel, expressions, and right-click reset.
        // # zh_CN 提示：数值框支持滚轮调节、算式输入（如 64*4）与右键重置。
        page.child(
            themedText(() -> tr("number_hint"), true).pos(INNER_X, 180)
                .size(INNER_W, 18));
        return page;
    }

    private static ParentWidget<?> buildCollectionPage(BooleanSyncValue inventory, BooleanSyncValue ae,
        BooleanSyncValue crops, BooleanSyncValue cropSticks) {
        ParentWidget<?> page = new ParentWidget<>().size(PAGE_W, PAGE_H);
        // #tr gtnr.gui.universal_wand.section.drops
        // # Drop Collection
        // # zh_CN 掉落物收集
        page.child(sectionHeader("section.drops", 8));
        // #tr gtnr.gui.universal_wand.collect_items
        // # Item collection
        // # zh_CN 物品收集
        // #tr gtnr.gui.universal_wand.collect_items.tooltip
        // # Collect harvest and kill drops into your inventory; drop any overflow.
        // # zh_CN 采集与击杀掉落优先收入背包，满时掉落。
        page.child(
            stateSwitch("collect_items", inventory).pos(INNER_X, 24)
                .size(INNER_W, 16));
        // #tr gtnr.gui.universal_wand.ae_priority
        // # Store drops in AE first
        // # zh_CN AE 优先存入
        // #tr gtnr.gui.universal_wand.ae_priority.tooltip
        // # Store drops in bound AE first, then your inventory. Enables item collection.
        // # zh_CN 掉落优先存入已绑定 AE，剩余收入背包；开启时自动启用物品收集。
        page.child(
            stateSwitch("ae_priority", ae).pos(INNER_X, 46)
                .size(INNER_W, 16));

        page.child(
            new Divider().pos(INNER_X, 68)
                .size(INNER_W, Divider.HEIGHT));
        // #tr gtnr.gui.universal_wand.section.farming
        // # Automatic Farming
        // # zh_CN 自动农作
        page.child(sectionHeader("section.farming", 76));
        // #tr gtnr.gui.universal_wand.crop_harvest
        // # Automatic crop harvesting
        // # zh_CN 全自动收菜
        // #tr gtnr.gui.universal_wand.crop_harvest.tooltip
        // # While held, harvest mature crops in a 16x16x3 area every second. Pauses in protection mode.
        // # zh_CN 手持时每秒自动收获周围 16×16×3 范围的成熟作物；保护模式下暂停。
        page.child(
            stateSwitch("crop_harvest", crops).pos(INNER_X, 92)
                .size(INNER_W, 16));
        // #tr gtnr.gui.universal_wand.crop_sticks
        // # Crop-stick support
        // # zh_CN 支持作物架
        // #tr gtnr.gui.universal_wand.crop_sticks.tooltip
        // # Include Crops NH crops in automatic harvesting, keeping crops and sticks intact.
        // # zh_CN 自动收菜时也收获 Crops NH 作物架，保留作物与架子。
        page.child(
            stateSwitch("crop_sticks", cropSticks).glowWhen(crops::getBoolValue)
                .pos(INNER_X, 114)
                .size(INNER_W, 16));

        page.child(
            new Divider().pos(INNER_X, 138)
                .size(INNER_W, Divider.HEIGHT));
        // #tr gtnr.gui.universal_wand.collection_hint
        // # AE priority enables collection; disabling collection also disables AE priority.
        // # zh_CN AE 优先会自动开启物品收集；关闭物品收集时也会同时关闭 AE 优先。
        page.child(
            themedText(() -> tr("collection_hint"), true).pos(INNER_X, 148)
                .size(INNER_W, 44));
        return page;
    }

    private static ParentWidget<?> buildCombatPage(BooleanSyncValue forceKill, BooleanSyncValue beheading,
        BooleanSyncValue spawnEgg, IntSyncValue aoeSize) {
        ParentWidget<?> page = new ParentWidget<>().size(PAGE_W, PAGE_H);
        // #tr gtnr.gui.universal_wand.section.combat
        // # Combat Features
        // # zh_CN 战斗特性
        page.child(sectionHeader("section.combat", 8));
        // #tr gtnr.gui.universal_wand.force_kill
        // # Force kill
        // # zh_CN 强制击杀
        // #tr gtnr.gui.universal_wand.force_kill.tooltip
        // # Attempt to kill the target directly, excluding players and known allies.
        // # zh_CN 尝试直接击杀目标，排除玩家与已识别友方。
        page.child(
            stateSwitch("force_kill", forceKill).pos(INNER_X, 24)
                .size(INNER_W, 16));
        // #tr gtnr.gui.universal_wand.beheading
        // # Beheading
        // # zh_CN 斩首
        // #tr gtnr.gui.universal_wand.beheading.tooltip
        // # Get an extra skull from vanilla or Special Mobs skeletons, wither skeletons, zombies and creepers.
        // # zh_CN 击杀原版及 Special Mobs 的骷髅、凋灵骷髅、僵尸或苦力怕，额外获得头颅。
        page.child(
            stateSwitch("beheading", beheading).pos(INNER_X, 46)
                .size(INNER_W, 16));
        // #tr gtnr.gui.universal_wand.spawn_egg
        // # Spawn Egg
        // # zh_CN 生物捕捉
        // #tr gtnr.gui.universal_wand.spawn_egg.tooltip
        // # Get a spawn egg from supported mobs on kill. Original mob data is not retained.
        // # zh_CN 击杀支持的生物时获得刷怪蛋，不保留原生物数据。
        page.child(
            stateSwitch("spawn_egg", spawnEgg).pos(INNER_X, 68)
                .size(INNER_W, 16));

        page.child(
            new Divider().pos(INNER_X, 92)
                .size(INNER_W, Divider.HEIGHT));
        // #tr gtnr.gui.universal_wand.section.aoe
        // # Area Attack
        // # zh_CN 范围攻击
        page.child(sectionHeader("section.aoe", 100));
        // #tr gtnr.gui.universal_wand.aoe_size
        // # Attack area
        // # zh_CN 范围攻击大小
        // #tr gtnr.gui.universal_wand.aoe_size.tooltip
        // # Attack area: 1x1 to 27x27, extending 3 blocks above and below. 1x1 disables area attacks.
        // # zh_CN 攻击范围 1×1–27×27，高度上下各 3 格；1×1 关闭范围攻击。
        page.child(
            themedText(() -> tr("aoe_size"), false).pos(INNER_X, 121)
                .size(112, 12)
                .tooltipDynamic(tooltip -> featureTooltip(tooltip, "aoe_size")));
        page.child(new ValueStepper(() -> {
            int size = aoeSize.getIntValue() * 2 + 1;
            return size + "×" + size;
        }, step -> {
            int next = Math.max(0, Math.min(MAX_AOE_INDEX, aoeSize.getIntValue() + step));
            aoeSize.setIntValue(next, true, true);
        }).wheel(true)
            .available(() -> controlAllowed("aoe_size"))
            .tooltipDynamic(tooltip -> featureTooltip(tooltip, "aoe_size"))
            .pos(128, 117)
            .size(126, 18));
        for (int i = 0; i < AOE_PRESETS.length; i++) {
            int index = AOE_PRESETS[i];
            int size = index * 2 + 1;
            page.child(
                new AE2Button(() -> size + "×" + size, () -> aoeSize.setIntValue(index, true, true))
                    .selected(() -> aoeSize.getIntValue() == index)
                    .available(() -> controlAllowed("aoe_size"))
                    .pos(INNER_X + i * 62, 144)
                    .size(58, 18));
        }
        return page;
    }

    private static ParentWidget<?> buildAbilitiesPage(BooleanSyncValue playerProtection, BooleanSyncValue noAggro,
        BooleanSyncValue teleport, BooleanSyncValue flightOverride) {
        ParentWidget<?> page = new ParentWidget<>().size(PAGE_W, PAGE_H);
        // #tr gtnr.gui.universal_wand.section.survival
        // # Survival Protection
        // # zh_CN 生存防护
        page.child(sectionHeader("section.survival", 8));
        // #tr gtnr.gui.universal_wand.player_protection
        // # Player protection
        // # zh_CN 玩家保护
        // #tr gtnr.gui.universal_wand.player_protection.tooltip
        // # While carried, prevent damage and death and clear harmful effects.
        // # zh_CN 携带时免疫伤害与死亡，并清除负面药效。
        page.child(
            stateSwitch("player_protection", playerProtection).pos(INNER_X, 24)
                .size(INNER_W, 16));
        // #tr gtnr.gui.universal_wand.no_aggro
        // # Advanced stealth
        // # zh_CN 高级隐身
        // #tr gtnr.gui.universal_wand.no_aggro.tooltip
        // # While carried, hide, stop natural and vanilla spawner spawns, and keep interactions enabled.
        // # zh_CN 携带时隐身、免仇恨，不触发自然刷怪与原版刷怪笼；仍可交互。
        page.child(
            stateSwitch("no_aggro", noAggro).pos(INNER_X, 46)
                .size(INNER_W, 16));

        page.child(
            new Divider().pos(INNER_X, 70)
                .size(INNER_W, Divider.HEIGHT));
        // #tr gtnr.gui.universal_wand.section.mobility
        // # Mobility
        // # zh_CN 机动与飞行
        page.child(sectionHeader("section.mobility", 78));
        // #tr gtnr.gui.universal_wand.teleport
        // # Teleport
        // # zh_CN 传送
        // #tr gtnr.gui.universal_wand.teleport.tooltip
        // # Sneak-right-click to blink or right-click a travel anchor. Skipped if another action runs.
        // # zh_CN 潜行右键向准星方向瞬移，或右键传送锚点传送（触发其他右键功能时不生效）。
        page.child(
            stateSwitch("teleport", teleport).pos(INNER_X, 94)
                .size(INNER_W, 16));
        // #tr gtnr.gui.universal_wand.flight_speed_override
        // # Flight speed override
        // # zh_CN 飞行速度覆盖
        // #tr gtnr.gui.universal_wand.flight_speed_override.tooltip
        // # On: use wand speed, ignore armor boosts, brake faster (default). Off: keep armor boosts.
        // # zh_CN 开启：按工具速度飞行并屏蔽装备加速，松手更快刹停（默认）。关闭：保留装备加速。
        page.child(
            stateSwitch("flight_speed_override", flightOverride).pos(INNER_X, 116)
                .size(INNER_W, 16));
        return page;
    }

    private static ParentWidget<?> buildAccelerationPage(BooleanSyncValue enabled, IntSyncValue rate, IntSyncValue mode,
        BooleanSyncValue gtMode, IPanelHandler historyHandler) {
        ParentWidget<?> page = new ParentWidget<>().size(PAGE_W, PAGE_H);
        BooleanSupplier accelAllowed = UniversalWandFeature.ACCELERATION::allowed;

        // #tr gtnr.gui.universal_wand.time_acceleration
        // # Time acceleration
        // # zh_CN 时间加速
        // #tr gtnr.gui.universal_wand.time_acceleration.tooltip
        // # While enabled, sneak-right-click the target to apply the selected acceleration settings
        // # zh_CN 开启后手持工具 Shift+右键目标，应用当前加速配置
        page.child(
            stateSwitch("time_acceleration", enabled).pos(INNER_X, 8)
                .size(116, 16));
        // #tr gtnr.gui.universal_wand.acceleration_history
        // # History (Permanent Targets)
        // # zh_CN 永久加速历史
        page.child(
            new AE2Button(() -> tr("acceleration_history"), historyHandler::openPanel).available(accelAllowed)
                .pos(134, 6)
                .size(120, 18));

        // #tr gtnr.gui.universal_wand.acceleration_engine
        // # Engine
        // # zh_CN 加速方式
        page.child(
            themedText(() -> tr("acceleration_engine"), false).pos(INNER_X, 32)
                .size(66, 12));
        // #tr gtnr.gui.universal_wand.acceleration_engine_normal
        // # Normal
        // # zh_CN 普通模式
        // #tr gtnr.gui.universal_wand.acceleration_engine_normal.tooltip
        // # Speed up full operation with normal energy use. Reapply to update a target.
        // # zh_CN 完整加速目标运行，正常消耗能源；重新应用后生效。
        page.child(
            new AE2Button(() -> tr("acceleration_engine_normal"), () -> gtMode.setBoolValue(false, true, true))
                .selected(() -> !gtMode.getBoolValue())
                .available(accelAllowed)
                .tooltipDynamic(tooltip -> featureTooltip(tooltip, "acceleration_engine_normal"))
                .pos(78, 28)
                .size(86, 18));
        // #tr gtnr.gui.universal_wand.acceleration_engine_gt
        // # GT
        // # zh_CN GT 模式
        // #tr gtnr.gui.universal_wand.acceleration_engine_gt.tooltip
        // # Advance GT machine progress; accelerate other targets normally. Reapply to update a target.
        // # zh_CN GT 机器加速进度，其他目标正常加速；重新应用后生效。
        page.child(
            new AE2Button(() -> tr("acceleration_engine_gt"), () -> gtMode.setBoolValue(true, true, true))
                .selected(gtMode::getBoolValue)
                .available(accelAllowed)
                .tooltipDynamic(tooltip -> featureTooltip(tooltip, "acceleration_engine_gt"))
                .pos(168, 28)
                .size(86, 18));

        page.child(
            new Divider().pos(INNER_X, 51)
                .size(INNER_W, Divider.HEIGHT));

        int[] rates = IntStream.concat(IntStream.of(0), IntStream.of(UniversalWandConfig.accelerationRates()))
            .toArray();
        int pageCount = Math.max(1, (rates.length + 9) / 10);
        PagedWidget.Controller ratePages = new PagedWidget.Controller();
        PagedWidget<?> gears = new PagedWidget<>().controller(ratePages)
            .pos(INNER_X, 72)
            .size(INNER_W, 40);
        for (int p = 0; p < pageCount; p++) {
            ParentWidget<?> grid = new ParentWidget<>().size(INNER_W, 40);
            for (int index = p * 10; index < Math.min(rates.length, p * 10 + 10); index++) {
                int selectedRate = rates[index];
                int cell = index % 10;
                // #tr gtnr.gui.universal_wand.acceleration_off
                // # OFF
                // # zh_CN 关闭
                Supplier<String> label = () -> selectedRate == 0 ? tr("acceleration_off") : formatRate(selectedRate);
                grid.child(
                    new AE2Button(label, () -> rate.setIntValue(selectedRate, true, true))
                        .selected(() -> rate.getIntValue() == selectedRate)
                        .available(accelAllowed)
                        .tooltipAutoUpdate(true)
                        .tooltipBuilder(
                            tooltip -> tooltip.addLine(selectedRate == 0 ? tr("acceleration_off") : "x" + selectedRate))
                        .pos(cell % 5 * 50, cell / 5 * 21)
                        .size(46, 18));
            }
            gears.addPage(grid);
        }

        // #tr gtnr.gui.universal_wand.acceleration_multiplier
        // # Acceleration multiplier
        // # zh_CN 加速倍率
        page.child(
            themedText(() -> tr("acceleration_multiplier"), true).pos(INNER_X, 57)
                .size(160, 12));
        if (pageCount > 1) {
            // #tr gtnr.gui.universal_wand.page_prev
            // # Previous page
            // # zh_CN 上一页
            page.child(
                new AE2Button(() -> "<", () -> ratePages.setPage(Math.max(0, ratePages.getActivePageIndex() - 1)))
                    .available(() -> ratePages.getActivePageIndex() > 0)
                    .addTooltipLine(IKey.lang("gtnr.gui.universal_wand.page_prev"))
                    .pos(184, 55)
                    .size(16, 14));
            page.child(
                themedText(() -> (ratePages.getActivePageIndex() + 1) + "/" + pageCount, true).pos(202, 57)
                    .size(34, 12)
                    .textAlign(Alignment.Center));
            // #tr gtnr.gui.universal_wand.page_next
            // # Next page
            // # zh_CN 下一页
            page.child(
                new AE2Button(
                    () -> ">",
                    () -> ratePages.setPage(Math.min(pageCount - 1, ratePages.getActivePageIndex() + 1)))
                        .available(() -> ratePages.getActivePageIndex() < pageCount - 1)
                        .addTooltipLine(IKey.lang("gtnr.gui.universal_wand.page_next"))
                        .pos(238, 55)
                        .size(16, 14));
        }
        page.child(gears);

        page.child(
            new Divider().pos(INNER_X, 117)
                .size(INNER_W, Divider.HEIGHT));
        // #tr gtnr.gui.universal_wand.acceleration_duration
        // # Duration mode
        // # zh_CN 持续模式
        page.child(
            themedText(() -> tr("acceleration_duration"), true).pos(INNER_X, 123)
                .size(INNER_W, 12));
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
                        .pos(INNER_X, 137 + value * 21)
                        .size(INNER_W, 18));
        }
        return page;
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
        // #tr gtnr.gui.universal_wand.history_subtitle
        // # My Acceleration > Permanent
        // # zh_CN 我的加速 > 永久加速
        panel.child(
            themedText(() -> tr("history_subtitle"), true).pos(10, 22)
                .size(HISTORY_W - 24, 10));
        panel.child(
            new Divider().pos(10, 35)
                .size(HISTORY_W - 20, Divider.HEIGHT));

        ParentWidget<?> listWell = wellFrame(10, 41, HISTORY_W - 20, 148);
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
                .size(240, 10));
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
                .size(240, 10));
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
            }).pos(252, 4)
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
                () -> UniversalWandNetwork.requestAccelerationManagement(4, 0, 0, 0, 0)).pos(134, barY)
                    .size(52, 20));
        // #tr gtnr.gui.universal_wand.history_clear_all
        // # Clear All
        // # zh_CN 清空全部
        // #tr gtnr.gui.universal_wand.history_clear_all.tooltip
        // # Remove all permanent acceleration targets (asks for confirmation)
        // # zh_CN 清理所有永久加速目标（点击后会二次确认）
        panel.child(
            new AE2Button(() -> tr("history_clear_all"), confirmClearAll::openPanel)
                .available(() -> !historyEntry(history, 0).isEmpty())
                .addTooltipLine(IKey.lang("gtnr.gui.universal_wand.history_clear_all.tooltip"))
                .pos(190, barY)
                .size(78, 20));
        // #tr gtnr.gui.universal_wand.history_back
        // # Back
        // # zh_CN 返回
        panel.child(
            new AE2Button(() -> tr("history_back"), panel::closeIfOpen).pos(272, barY)
                .size(54, 20));
        return panel;
    }

    private static ModularPanel confirmClearAllPanel() {
        ModularPanel dialog = new Dialog<>("gtneverreset_wand_confirm_clear_all").size(CONFIRM_W, CONFIRM_H);
        dialog.child(CloseButton.panelCorner());
        // #tr gtnr.gui.universal_wand.confirm_clear_all.title
        // # Confirm Clear All
        // # zh_CN 确认清空全部
        dialog.child(
            themedText(() -> tr("confirm_clear_all.title"), false).pos(10, 8)
                .size(CONFIRM_W - 28, 12));
        dialog.child(
            new Divider().pos(10, 23)
                .size(CONFIRM_W - 20, Divider.HEIGHT));
        // #tr gtnr.gui.universal_wand.confirm_clear_all.body
        // # Remove every permanent acceleration target? This cannot be undone.
        // # zh_CN 确定要清理全部永久加速目标吗？此操作无法撤销。
        dialog.child(
            themedText(() -> tr("confirm_clear_all.body"), false).pos(10, 31)
                .size(CONFIRM_W - 20, 28));
        // #tr gtnr.gui.universal_wand.confirm_clear_all.confirm
        // # Confirm
        // # zh_CN 确认清理
        dialog.child(new AE2Button(() -> tr("confirm_clear_all.confirm"), () -> {
            UniversalWandNetwork.requestAccelerationManagement(3, 0, 0, 0, 0);
            dialog.closeIfOpen();
        }).pos(10, 64)
            .size(100, 20));
        // #tr gtnr.gui.universal_wand.confirm_clear_all.cancel
        // # Cancel
        // # zh_CN 取消
        dialog.child(
            new AE2Button(() -> tr("confirm_clear_all.cancel"), dialog::closeIfOpen).pos(118, 64)
                .size(100, 20));
        return dialog;
    }

    private static AE2Button navTab(PagedWidget.Controller tabs, int index, String name) {
        return new AE2Button(() -> tr("tab." + name), () -> tabs.setPage(index))
            .selected(() -> tabs.getActivePageIndex() == index)
            .pos(SIDEBAR_X, CONTENT_Y + index * 28)
            .size(SIDEBAR_W, 24);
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

    private static ParentWidget<?> numberRow(String key, IntSyncValue value, int min, int max, int y) {
        ParentWidget<?> row = new ParentWidget<>().pos(INNER_X, y)
            .size(INNER_W, 18);
        row.child(
            themedText(() -> tr(key), false).pos(0, 4)
                .size(116, 12)
                .tooltipDynamic(tooltip -> featureTooltip(tooltip, key)));
        row.child(
            new NumberEntryWidget().bounds(min, max)
                .resetValue(min)
                .wheel(true)
                .available(() -> controlAllowed(key))
                .value(
                    new LongValue.Dynamic(
                        value::getIntValue,
                        next -> value.setIntValue((int) Math.max(min, Math.min(max, next)), true, true)))
                .pos(120, 0)
                .size(126, 18));
        return row;
    }

    private static TextWidget<?> sectionHeader(String key, int y) {
        return themedText(() -> tr(key), true).pos(INNER_X, y)
            .size(INNER_W, 12);
    }

    private static ParentWidget<?> wellFrame(int x, int y, int width, int height) {
        ParentWidget<?> well = new ParentWidget<>().pos(x, y)
            .size(width, height);
        well.background((context, wx, wy, w, h, theme) -> {
            AE2Look look = AE2Look.of(well);
            look.drawWell(wx, wy, w, h);
        });
        return well;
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
        return rate <= 99999 ? "x" + rate : "x" + String.format(Locale.ROOT, "%.1e", (double) rate);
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

    private static String historyName(String[] values) {
        String key = new String(
            Base64.getDecoder()
                .decode(values[6]),
            StandardCharsets.UTF_8);
        String name = new String(
            Base64.getDecoder()
                .decode(values[7]),
            StandardCharsets.UTF_8);
        return !key.isEmpty() && StatCollector.canTranslate(key) ? StatCollector.translateToLocal(key)
            // #tr gtnr.gui.universal_wand.history_unknown
            // # Unknown block (unloaded)
            // # zh_CN 未知方块（未加载）
            : name.isEmpty() ? tr("history_unknown") : name;
    }

    private static String historyEntry(StringSyncValue history, int row) {
        String[] entries = history.getStringValue()
            .split(";");
        if (entries.length <= row + 1) return "";
        String entry = entries[row + 1];
        return entry.split(",", -1).length == 9 ? entry : "";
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
