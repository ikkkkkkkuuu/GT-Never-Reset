package com.xyp.gtneverreset.common.gui;

import java.util.function.Supplier;

import javax.annotation.Nonnull;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.GuiAxis;
import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.ItemDrawable;
import com.cleanroommc.modularui.drawable.UITexture;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.utils.item.InvWrapper;
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.DoubleSyncValue;
import com.cleanroommc.modularui.value.sync.GenericSyncValue;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.InteractionSyncHandler;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.StringSyncValue;
import com.cleanroommc.modularui.widget.scroll.VerticalScrollData;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.SliderWidget;
import com.cleanroommc.modularui.widgets.SlotGroupWidget;
import com.cleanroommc.modularui.widgets.layout.Grid;
import com.cleanroommc.modularui.widgets.slot.ItemSlot;
import com.cleanroommc.modularui.widgets.slot.ModularSlot;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.gtnewhorizon.gtnhlib.util.ServerThreadUtil;
import com.xyp.gtneverreset.api.packaged.PackagedTarget;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityPackagedProvider;
import com.xyp.gtneverreset.common.item.items.ItemPackagedCore;
import com.xyp.gtneverreset.compat.thaumcraft.ArcaneWorkbenchPatterns;
import com.xyp.gtneverreset.utils.enums.PackagedCraftingLock;
import com.xyp.gtnrlib.mod.ModList;

import appeng.api.implementations.ICraftingPatternItem;

public final class PackagedProviderGui {

    private static final UITexture FRAME_LEFT = texture("ex_pattern_provider", 256, 256, 0, 0, 169, 245);
    private static final UITexture FRAME_FILL = texture("ex_pattern_provider", 256, 256, 169, 0, 1, 245);
    private static final UITexture FRAME_RIGHT = texture("ex_pattern_provider", 256, 256, 169, 0, 7, 245);
    private static final IDrawable FRAME = (context, x, y, w, h, theme) -> {
        FRAME_LEFT.draw(context, x, y, 169, 245, theme);
        FRAME_FILL.draw(context, x + 169, y, 14, 245, theme);
        FRAME_RIGHT.draw(context, x + 183, y, 7, 245, theme);
    };
    private static final UITexture PATTERN_SLOT = PatternProviderGuiTextures.PATTERN_SLOT;
    private static final UITexture CORE_FRAME = texture("extra_panels", 128, 128, 0, 0, 28, 30);
    private static final UITexture BUTTON = PatternProviderGuiTextures.BUTTON;
    private static final UITexture HOVER = PatternProviderGuiTextures.HOVER;
    private static final UITexture OPTIMIZATION_ON = optimizationIcon(178);
    private static final UITexture OPTIMIZATION_OFF = optimizationIcon(194);

    private static UITexture texture(String name, int w, int h, int x, int y, int width, int height) {
        return PatternProviderGuiTextures.texture(name, w, h, x, y, width, height);
    }

    private static UITexture icon(String name) {
        return texture(name, 16, 16, 0, 0, 16, 16);
    }

    private static UITexture optimizationIcon(int index) {
        return UITexture.builder()
            .location(ModList.AE2.getResourceLocation(), "guis/states")
            .imageSize(256, 256)
            .subAreaXYWH(index % 16 * 16, index / 16 * 16, 16, 16)
            .build();
    }

    public static ModularPanel build(TileEntityPackagedProvider tile, PanelSyncManager sync) {
        BooleanSyncValue auto = new BooleanSyncValue(() -> tile.getAutoReturn());
        BooleanSyncValue essentia = new BooleanSyncValue(() -> tile.getNetworkEssentia());
        BooleanSyncValue infusionCore = new BooleanSyncValue(tile::hasInfusionCore);
        sync.syncValue("infusionCore", infusionCore);
        sync.syncValue("networkEssentia", essentia);
        IntSyncValue essentiaSpeed = new IntSyncValue(() -> tile.getEssentiaSpeed());
        sync.syncValue("essentiaSpeed", essentiaSpeed);
        IntSyncValue jobs = new IntSyncValue(tile::queuedJobs);
        IntSyncValue count = new IntSyncValue(
            () -> tile.connections()
                .size());
        IntSyncValue priority = new IntSyncValue(() -> tile.getPriority());
        StringSyncValue altar = new StringSyncValue(() -> tile.getAltarStatus().key);
        StringSyncValue missingAspect = new StringSyncValue(() -> tile.getArcaneMissingAspect());
        IntSyncValue missingUnits = new IntSyncValue(() -> tile.getArcaneMissingUnits());
        sync.syncValue("arcaneMissingAspect", missingAspect);
        sync.syncValue("arcaneMissingUnits", missingUnits);
        IntSyncValue lock = new IntSyncValue(
            () -> tile.getCraftingLock()
                .ordinal());
        BooleanSyncValue locked = new BooleanSyncValue(tile::craftingLocked);
        BooleanSyncValue visible = new BooleanSyncValue(() -> tile.shouldDisplay());
        BooleanSyncValue optimization = new BooleanSyncValue(tile::allowsPatternOptimization);
        sync.syncValue("patternOptimization", optimization);
        sync.syncValue("lock", lock);
        sync.syncValue("locked", locked);
        sync.syncValue("terminalVisible", visible);
        sync.syncValue("altar", altar);
        sync.syncValue("return", auto);
        sync.syncValue("jobs", jobs);
        sync.syncValue("targets", count);
        sync.syncValue("priority", priority);
        sync.registerSlotGroup("patterns", 9);
        sync.registerSlotGroup("returns", 9);
        sync.registerSlotGroup("core", 1);
        var targetsPanel = sync.syncedPanel("targets_panel", true, (manager, handler) -> targetPanel(tile, manager));
        var priorityPanel = sync
            .syncedPanel("priority_panel", true, (manager, handler) -> priorityPanel(tile, manager));
        InvWrapper inventory = new InvWrapper(tile);
        ModularPanel panel = ModularPanel.defaultPanel("wireless_packaged_provider", 190, 245)
            .background(FRAME)
            .disableHoverBackground();
        panel.child(
            IKey.lang("tile.wireless_packaged_pattern_provider.name")
                .color(0xff404040)
                .shadow(false)
                .asWidget()
                .pos(8, 6)
                .size(160, 9));
        // #tr gtnr.gui.packaged.patterns
        // # Patterns
        // # zh_CN 样板
        panel.child(
            IKey.lang("gtnr.gui.packaged.patterns")
                .color(0xff404040)
                .shadow(false)
                .asWidget()
                .pos(8, 31));
        // #tr gtnr.gui.packaged.returns
        // # Return Inventory
        // # zh_CN 回收物品栏
        panel.child(
            IKey.lang("gtnr.gui.packaged.returns")
                .color(0xff404040)
                .shadow(false)
                .asWidget()
                .pos(8, 116));
        panel.child(
            IKey.lang("container.inventory")
                .color(0xff404040)
                .shadow(false)
                .asWidget()
                .pos(8, 150));
        VerticalScrollData patternScroll = new VerticalScrollData(false, 12);
        patternScroll.texture(texture("big_scroller", 12, 15, 0, 0, 12, 15));
        patternScroll.setScrollSpeed(18);
        panel.child(
            IKey.dynamic(
                () -> (patternScroll.getScroll() / 18 + 1) + "-"
                    + Math.min(TileEntityPackagedProvider.PATTERN_ROWS, (patternScroll.getScroll() + 71) / 18 + 1)
                    + " / "
                    + TileEntityPackagedProvider.PATTERN_ROWS)
                .color(0xff404040)
                .shadow(false)
                .asWidget()
                .pos(104, 31));
        panel.child(
            new Grid().name("pattern_grid")
                .minColWidth(18)
                .gridOfWidthHeight(
                    TileEntityPackagedProvider.PATTERN_COLUMNS,
                    TileEntityPackagedProvider.PATTERN_ROWS,
                    (x, y, slot) -> new ItemSlot().slot(new ModularSlot(inventory, slot) {

                        @Override
                        public int getItemStackLimit(@Nonnull ItemStack stack) {
                            return 1;
                        }
                    }.slotGroup("patterns")
                        .filter(stack -> stack != null && stack.getItem() instanceof ICraftingPatternItem))
                        .background(PATTERN_SLOT))
                .pos(7, 41)
                .size(174, 72)
                .scrollable(patternScroll)
                .showScrollShadows(false));
        for (int slot = TileEntityPackagedProvider.PATTERNS; slot < TileEntityPackagedProvider.CORE; slot++) {
            panel.child(
                new ItemSlot().slot(
                    new ModularSlot(inventory, slot).slotGroup("returns")
                        .canPut(false))
                    .background(IDrawable.EMPTY)
                    .pos(7 + (slot - TileEntityPackagedProvider.PATTERNS) * 18, 126));
        }
        panel.child(
            CORE_FRAME.asWidget()
                .pos(186, 72)
                .size(28, 30)
                .excludeAreaInRecipeViewer());
        panel.child(new ItemSlot().slot(new ModularSlot(inventory, TileEntityPackagedProvider.CORE) {

            @Override
            public int getItemStackLimit(@Nonnull ItemStack stack) {
                return 1;
            }

            @Override
            public boolean canTakeStack(EntityPlayer player) {
                return tile.queuedJobs() == 0 && super.canTakeStack(player);
            }
        }.slotGroup("core")
            .canDragInto(false)
            .filter(stack -> stack.getItem() instanceof ItemPackagedCore))
            .background(IDrawable.EMPTY)
            // The original atlas slot begins at U=0; its five-pixel padding is vertical only.
            .pos(186, 77)
            // #tr gtnr.gui.packaged.core_slot
            // # {\\GOLD}Packaged Core Slot{\\RESET} (cannot swap while jobs are running)
            // # zh_CN {\\GOLD}封包核心槽{\\RESET}（决定可驱动的机器类型；有任务进行中时无法更换）
            .tooltip(
                t -> t.addLine(IKey.lang("gtnr.gui.packaged.core_slot"))
                    .addLine(
                        IKey.dynamic(
                            () -> missingUnits.getIntValue() > 0
                                ? missingAspect.getValue() + ": -" + missingUnits.getIntValue()
                                : ""))
                    .addLine(IKey.dynamic(() -> StatCollector.translateToLocal(altar.getValue())))));
        panel.child(
            SlotGroupWidget.playerInventory((index, slot) -> slot.background(IDrawable.EMPTY))
                .pos(7, 160));

        IDrawable lockIcon = (context, x, y, w, h,
            theme) -> texture("states", 256, 256, PackagedCraftingLock.read(lock.getIntValue()).iconX, 0, 16, 16)
                .draw(context, x, y, w, h, theme);
        panel.child(
            toolbar(
                -18,
                1,
                lockIcon,
                () -> StatCollector.translateToLocal(PackagedCraftingLock.read(lock.getIntValue()).key),
                () -> {}).name("crafting_lock")
                    .syncHandler(new InteractionSyncHandler().setOnMousePressed(mouse -> {
                        if (!mouse.isClient() && tile.canConfigure(sync.getPlayer())) {
                            tile.setCraftingLock(
                                PackagedCraftingLock.read(
                                    tile.getCraftingLock()
                                        .ordinal() + (mouse.mouseButton == 1 ? -1 : 1)));
                        }
                    })));
        IDrawable terminalIcon = (context, x, y, w, h,
            theme) -> texture("states", 256, 256, visible.getBoolValue() ? 64 : 80, 80, 16, 16)
                .draw(context, x, y, w, h, theme);
        panel.child(toolbar(-18, 23, terminalIcon, () -> {
            // #tr gtnr.gui.packaged.terminal
            // # Show in ME Pattern Access Terminal: %s
            // # zh_CN 在 ME 样板访问终端中显示：%s
            return StatCollector.translateToLocalFormatted("gtnr.gui.packaged.terminal", state(visible.getBoolValue()));
        }, () -> {
            if (tile.canConfigure(sync.getPlayer())) {
                tile.setTerminalVisible(!tile.shouldDisplay());
                tile.markDirty();
            }
        }).name("terminal_visible"));
        panel.child(
            new ButtonWidget<>().pos(5, 17)
                .size(160, 12)
                .background(IDrawable.EMPTY)
                // #tr gtnr.gui.packaged.locked
                // # Dispatch locked (click to unlock)
                // # zh_CN 派单已锁定（点击解锁）
                .overlay(
                    IKey.lang("gtnr.gui.packaged.locked")
                        .color(0xff404040)
                        .shadow(false))
                .setEnabledIf(widget -> locked.getBoolValue())
                .syncHandler(
                    new InteractionSyncHandler().setOnMousePressed(
                        mouse -> {
                            if (!mouse.isClient() && tile.canConfigure(sync.getPlayer())) tile.resetCraftingLock();
                        })));
        panel.child(toolbar(-18, 45, icon("frequency_select"), () -> {
            // #tr gtnr.gui.packaged.targets
            // # Bound targets: %s (click to manage)
            // # zh_CN 已绑定目标：%s 台（点击查看与管理）
            return StatCollector.translateToLocalFormatted("gtnr.gui.packaged.targets", count.getIntValue());
        }, () -> {}).name("targets")
            .onMousePressed(button -> {
                if (button != 0) return false;
                targetsPanel.openPanel();
                panel.setEnabled(false);
                return true;
            }));
        IDrawable returnIcon = (context, x, y, w, h,
            theme) -> icon(auto.getBoolValue() ? "auto_input_on" : "auto_input_off").draw(context, x, y, w, h, theme);
        panel.child(toolbar(-18, 67, returnIcon, () -> {
            // #tr gtnr.gui.packaged.auto_return
            // # Auto-collect outputs: %s | Active jobs: %s
            // # zh_CN 自动回收成品：%s | 进行中任务：%s
            return StatCollector.translateToLocalFormatted(
                "gtnr.gui.packaged.auto_return",
                state(auto.getBoolValue()),
                jobs.getIntValue());
        },
            () -> { if (tile.canConfigure(sync.getPlayer())) tile.setAutoReturn(!tile.getAutoReturn()); },
            () -> returnHint(auto.getBoolValue(), jobs.getIntValue(), PackagedCraftingLock.read(lock.getIntValue()))));
        panel.child(toolbar(-18, 89, icon("frequency_connect"), () -> {
            if (essentia.getBoolValue()) {
                // #tr gtnr.gui.packaged.essentia_ae
                // # Infusion essentia: {\\AQUA}ME (%sx){\\RESET} | L-click: switch to jars, R-click: speed (idle only)
                // # zh_CN 注魔源质：{\\AQUA}ME 网络（%s 倍速）{\\RESET} | 左键切回周围罐子，右键调速（须无进行中任务）
                return StatCollector
                    .translateToLocalFormatted("gtnr.gui.packaged.essentia_ae", essentiaSpeed.getIntValue());
            }
            // #tr gtnr.gui.packaged.essentia_altar
            // # Infusion essentia: {\\GOLD}Nearby Jars{\\RESET} | L-click: switch to ME (needs Thaumic Energistics)
            // # zh_CN 注魔源质：{\\GOLD}祭坛周围罐子{\\RESET} | 左键切为 ME 网络直供（需神秘能源，须无进行中任务）
            return StatCollector.translateToLocal("gtnr.gui.packaged.essentia_altar");
        }, () -> {}).name("essentia_mode")
            .setEnabledIf(widget -> infusionCore.getBoolValue())
            .syncHandler(new InteractionSyncHandler().setOnMousePressed(mouse -> {
                if (mouse.isClient() || !tile.canConfigure(sync.getPlayer())) return;
                if (mouse.mouseButton == 0) tile.setNetworkEssentia(!tile.getNetworkEssentia());
                else if (mouse.mouseButton == 1) tile.cycleEssentiaSpeed();
            })));
        IDrawable optimizationIcon = (context, x, y, w, h,
            theme) -> (optimization.getBoolValue() ? OPTIMIZATION_ON : OPTIMIZATION_OFF)
                .draw(context, x, y, w, h, theme);
        panel.child(toolbar(-18, 111, optimizationIcon, () -> {
            // #tr gtnr.gui.packaged.pattern_optimization
            // # Allow AE2 Pattern Optimization (auto-batching): %s
            // # zh_CN 允许 AE2 样板优化（自动倍增样板）：%s
            return StatCollector.translateToLocalFormatted(
                "gtnr.gui.packaged.pattern_optimization",
                state(optimization.getBoolValue()));
        }, () -> {
            if (tile.canConfigure(sync.getPlayer())) {
                tile.setPatternOptimization(!tile.allowsPatternOptimization());
            }
        }).name("pattern_optimization"));
        panel.child(toolbar(166, -5, texture("states", 256, 256, 144, 64, 16, 16), () -> {
            // #tr gtnr.gui.packaged.priority
            // # Pattern Priority: %s (click to edit)
            // # zh_CN 样板优先级：%s（点击修改）
            return StatCollector.translateToLocalFormatted("gtnr.gui.packaged.priority", priority.getIntValue());
        }, () -> {}).name("priority")
            .size(20, 20)
            .background(texture("states", 256, 256, 160, 192, 20, 20))
            .hoverBackground(texture("states", 256, 256, 160, 224, 22, 22))
            .onMousePressed(mouse -> {
                priorityPanel.openPanel();
                panel.setEnabled(false);
                return true;
            }));
        return panel;
    }

    private static String returnHint(boolean enabled, int jobs, PackagedCraftingLock lock) {
        if (jobs > 0) {
            if (enabled) {
                // #tr gtnr.gui.packaged.finish_before_disable
                // # Wait for all active jobs to finish before disabling collection.
                // # zh_CN 请等进行中的任务全部完成后再关闭自动回收。
                return StatCollector.translateToLocal("gtnr.gui.packaged.finish_before_disable");
            }
            // #tr gtnr.gui.packaged.resume_collection
            // # Re-enable collection for saved jobs. If outputs were removed, check the target list for recovery.
            // # zh_CN 请重新开启自动回收以处理存档中的任务。若成品已取走，可在目标列表中手动恢复。
            return StatCollector.translateToLocal("gtnr.gui.packaged.resume_collection");
        }
        if (lock == PackagedCraftingLock.Result) {
            // #tr gtnr.gui.packaged.result_collection
            // # Assembly lines, altars and Alchemic Chemistry Sets require auto-collection with the return lock.
            // # zh_CN 等待成品返回模式下，装配线、祭坛和炼金术台需开启自动回收才能派单。
            return StatCollector.translateToLocal("gtnr.gui.packaged.result_collection");
        }
        // #tr gtnr.gui.packaged.external_output
        // # When off, route assembly line outputs to ME yourself. Prefetch, altar and alchemy jobs pause.
        // # zh_CN 关闭后请自行将装配线成品送回 ME 网络。装配线暂停预取，祭坛和炼金术台暂停派单。
        return StatCollector.translateToLocal("gtnr.gui.packaged.external_output");
    }

    private static ButtonWidget<?> toolbar(int x, int y, IDrawable icon, Supplier<String> tooltip, Runnable action) {
        return toolbar(x, y, icon, tooltip, action, null);
    }

    /** Toolbar art comes from the original AE2 atlas; no generic MUI button is drawn behind it. */
    private static ButtonWidget<?> toolbar(int x, int y, IDrawable icon, Supplier<String> tooltip, Runnable action,
        Supplier<String> hint) {
        return new ButtonWidget<>().pos(x, y)
            .size(18, 20)
            .background(BUTTON)
            .hoverBackground(HOVER)
            .overlay((context, px, py, w, h, theme) -> icon.draw(context, px + 1, py + 1, 16, 16, theme))
            .hoverOverlay((context, px, py, w, h, theme) -> icon.draw(context, px + 1, py + 2, 16, 16, theme))
            .excludeAreaInRecipeViewer()
            .tooltip(t -> {
                t.addLine(IKey.dynamic(tooltip));
                if (hint != null) t.addLine(IKey.dynamic(hint));
            })
            .syncHandler(
                new InteractionSyncHandler().setOnMousePressed(mouse -> { if (!mouse.isClient()) action.run(); }));
    }

    private static String state(boolean enabled) {
        if (enabled) {
            // #tr gtnr.gui.packaged.enabled
            // # Enabled
            // # zh_CN 启用
            return StatCollector.translateToLocal("gtnr.gui.packaged.enabled");
        }
        // #tr gtnr.gui.packaged.disabled
        // # Disabled
        // # zh_CN 关闭
        return StatCollector.translateToLocal("gtnr.gui.packaged.disabled");
    }

    /** AE2 19.2.17 priority page geometry and number-entry step sizes, adapted to MUI synchronization. */
    private static ModularPanel priorityPanel(TileEntityPackagedProvider tile, PanelSyncManager sync) {
        ModularPanel panel = ModularPanel.defaultPanel("packaged_priority", 176, 125)
            .background(texture("priority", 256, 256, 0, 0, 176, 125));
        addReturnTab(panel, tile, 150);
        IntSyncValue priority = new IntSyncValue(
            () -> tile.getPriority(),
            value -> { if (tile.canConfigure(sync.getPlayer())) tile.setPriority(value); }).allowC2S();
        sync.syncValue("priority", priority);
        // #tr gtnr.gui.packaged.priority_title
        // # Priority
        // # zh_CN 优先级
        panel.child(
            IKey.lang("gtnr.gui.packaged.priority_title")
                .color(0xff404040)
                .shadow(false)
                .asWidget()
                .pos(8, 6));
        panel.child(
            new TextFieldWidget().pos(60, 55)
                .size(61, 12)
                .background(IDrawable.EMPTY)
                .setTextColor(0xff404040)
                .value(priority)
                .numbersInt(Integer.MIN_VALUE, Integer.MAX_VALUE));
        int[] x = { 20, 48, 82, 120 };
        int[] widths = { 22, 28, 32, 38 };
        int[] steps = { 1, 10, 100, 1000 };
        int[] alternate = { 1, 8, 64, 512 };
        UITexture normal = UITexture.builder()
            .location(ModList.ModIds.GT_NEVER_RESET, "gui/packaged/button")
            .imageSize(200, 20)
            .adaptable(3)
            .build();
        UITexture hover = UITexture.builder()
            .location(ModList.ModIds.GT_NEVER_RESET, "gui/packaged/button_highlighted")
            .imageSize(200, 20)
            .adaptable(3)
            .build();
        for (int row = 0; row < 2; row++) for (int col = 0; col < 4; col++) {
            final int direction = row == 0 ? 1 : -1;
            final int step = col;
            panel.child(
                new ButtonWidget<>().name("priority_" + row + "_" + col)
                    .pos(x[col], row == 0 ? 30 : 72)
                    .size(widths[col], 20)
                    .background(normal)
                    .hoverBackground(hover)
                    .overlay(
                        IKey.str((row == 0 ? "+" : "-") + steps[col])
                            .color(0xff404040)
                            .shadow(false))
                    .syncHandler(new InteractionSyncHandler().setOnMousePressed(mouse -> {
                        if (!mouse.isClient() && tile.canConfigure(sync.getPlayer())) {
                            long value = (long) tile.getPriority()
                                + direction * (mouse.shift || mouse.ctrl ? alternate[step] : steps[step]);
                            tile.setPriority((int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, value)));
                        }
                    })));
        }
        return panel;
    }

    /** A bound-target list uses the upstream five-row background; active lanes cannot be removed. */
    private static ModularPanel targetPanel(TileEntityPackagedProvider tile, PanelSyncManager sync) {
        ModularPanel panel = ModularPanel.defaultPanel("packaged_targets", 195, 157)
            .background(texture("wireless_overloaded_list", 256, 256, 0, 0, 195, 157));
        addReturnTab(panel, tile, 173);
        final int[] page = { 0 };
        IntSyncValue pageValue = new IntSyncValue(
            () -> page[0] = Math.min(
                page[0],
                Math.max(
                    0,
                    tile.connections()
                        .size() - 5)));
        IntSyncValue pages = new IntSyncValue(
            () -> tile.connections()
                .size());
        sync.syncValue("page", pageValue);
        sync.syncValue("pages", pages);
        // #tr gtnr.gui.packaged.target_title
        // # Connected Targets
        // # zh_CN 已连接目标
        panel.child(
            IKey.lang("gtnr.gui.packaged.target_title")
                .color(0xff404040)
                .shadow(false)
                .asWidget()
                .pos(9, 9));
        for (int row = 0; row < 5; row++) {
            final int offset = row;
            var target = GenericSyncValue.builder(TargetRow.class)
                .getter(() -> TargetRow.at(tile, page[0] + offset))
                .serializer((buffer, value) -> value.write(buffer))
                .deserializer(TargetRow::read)
                .nullable()
                .copyImmutable()
                .build();
            sync.syncValue("target" + row, target);
            String action = "targetClick" + row;
            sync.registerSyncedAction(action, false, true, buffer -> {
                if (buffer.readableBytes() != TargetRow.CLICK_BYTES) return;
                TargetRow clicked = TargetRow.read(buffer);
                boolean right = buffer.readBoolean();
                boolean shift = buffer.readBoolean();
                ServerThreadUtil.addScheduledTask(() -> {
                    if (!target.isValid()) return;
                    EntityPlayer player = sync.getPlayer();
                    if (player.openContainer != sync.getContainer() || !tile.isUseableByPlayer(player)) return;
                    clicked.apply(tile, page[0] + offset, player, right, shift);
                });
            });
            panel.child(
                new ButtonWidget<>().name("target_row_" + row)
                    .pos(9, 38 + row * 21)
                    .size(160, 20)
                    .background(texture("wireless_overloaded_list", 256, 256, 0, 158, 160, 20))
                    .hoverBackground(texture("wireless_overloaded_list", 256, 256, 0, 180, 160, 20))
                    .overlay(
                        IKey.dynamic(
                            () -> target.getValue() == null ? ""
                                : target.getValue()
                                    .label())
                            .color(0xff404040)
                            .shadow(false))
                    .setEnabledIf(widget -> target.getValue() != null)
                    .tooltip(t -> {
                        // #tr gtnr.gui.packaged.remove_target
                        // # {\\YELLOW}R-click{\\RESET}: unlink | {\\RED}Shift+R-click{\\RESET}: force-stop stuck job
                        // # zh_CN {\\YELLOW}右键{\\RESET}解绑目标 | {\\RED}Shift+右键{\\RESET}尝试强停并释放卡住的任务
                        t.addLine(IKey.lang("gtnr.gui.packaged.remove_target"));
                        // #tr gtnr.gui.packaged.remove_target_busy
                        // # Busy targets cannot be unlinked; cancel the ME crafting job after releasing
                        // # zh_CN 任务进行中时无法直接解绑；释放任务后请手动取消对应的 ME 合成订单
                        t.addLine(IKey.lang("gtnr.gui.packaged.remove_target_busy"));
                        // #tr gtnr.gui.packaged.arcane_record
                        // # {\\AQUA}Arcane Core{\\RESET}: {\\YELLOW}L-click{\\RESET} to save 3x3 grid (1 blank)
                        // # zh_CN {\\AQUA}奥术工作台核心{\\RESET}：{\\YELLOW}左键{\\RESET}消耗 1 张空白样板，录入台上九宫格配方
                        t.addLine(IKey.lang("gtnr.gui.packaged.arcane_record"));
                        // #tr gtnr.gui.packaged.interrupt_materials
                        // # Force-stopping does not refund spent inputs; clear machine leftovers first
                        // # zh_CN 强停不会返还已消耗的原料，重新派单前请先清理机器内残留物品
                        t.addLine(IKey.lang("gtnr.gui.packaged.interrupt_materials"));
                    })
                    .onMousePressed(mouse -> {
                        TargetRow clicked = target.getValue();
                        if (clicked == null || mouse != 0 && mouse != 1) return false;
                        sync.callSyncedAction(action, buffer -> {
                            clicked.write(buffer);
                            buffer.writeBoolean(mouse == 1);
                            buffer.writeBoolean(Interactable.hasShiftDown());
                        });
                        return true;
                    }));
        }
        var scroll = new DoubleSyncValue(
            () -> page[0],
            value -> page[0] = Math.max(
                0,
                Math.min(
                    Math.max(
                        0,
                        tile.connections()
                            .size() - 5),
                    (int) Math.round(value)))).allowC2S();
        sync.syncValue("scroll", scroll);
        panel.child(
            new SliderWidget().name("target_scroll")
                .value(scroll)
                .setAxis(GuiAxis.Y)
                .sliderSize(12, 15)
                .sliderTexture(
                    (context, x, y, w, h,
                        theme) -> texture(
                            pages.getIntValue() > 5 ? "big_scroller" : "big_scroller_disabled",
                            12,
                            15,
                            0,
                            0,
                            12,
                            15).draw(context, x, y, w, h, theme))
                .pos(175, 38)
                .size(12, 105)
                .background(IDrawable.EMPTY)
                .onUpdateListener(widget -> {
                    int maximum = Math.max(1, pages.getIntValue() - 5);
                    if (widget.getMax() != maximum) widget.bounds(0, maximum);
                }));
        panel.child(
            IKey.dynamic(
                () -> Math.min(pages.getIntValue(), pageValue.getIntValue() + 1) + "-"
                    + Math.min(pages.getIntValue(), pageValue.getIntValue() + 5)
                    + " / "
                    + pages.getIntValue())
                .color(0xff404040)
                .shadow(false)
                .asWidget()
                .pos(70, 144));
        return panel;
    }

    /** The click echoes the row as displayed, so another player changing the list cannot redirect the action. */
    private record TargetRow(int x, int y, int z, int face, boolean busy) {

        private static final int CLICK_BYTES = 3 * Integer.BYTES + 4; // x, y, z, face, busy, right, shift

        private static TargetRow at(TileEntityPackagedProvider tile, int index) {
            if (index < 0 || index >= tile.connections()
                .size()) return null;
            PackagedTarget target = tile.connections()
                .get(index);
            return new TargetRow(target.x, target.y, target.z, target.face, tile.busy(target));
        }

        private String label() {
            return x + ", " + y + ", " + z + (busy ? " *" : "");
        }

        private void apply(TileEntityPackagedProvider tile, int index, EntityPlayer player, boolean right,
            boolean shift) {
            if (!equals(at(tile, index))) return;
            if (!right) {
                if (ModList.Thaumcraft.isModLoaded()) ArcaneWorkbenchPatterns.capture(tile, player, index);
            } else if (shift) {
                boolean released = tile.releaseInterrupted(index);
                // #tr gtnr.gui.packaged.recovery_result
                // # Released: %s. Check leftovers and cancel the AE request.
                // # zh_CN 任务已释放：%s。请检查剩余材料并取消对应的 AE 订单。
                player.addChatMessage(new ChatComponentTranslation("gtnr.gui.packaged.recovery_result", released));
            } else tile.removeTarget(index);
        }

        private void write(PacketBuffer buffer) {
            buffer.writeInt(x);
            buffer.writeInt(y);
            buffer.writeInt(z);
            buffer.writeByte(face);
            buffer.writeBoolean(busy);
        }

        private static TargetRow read(PacketBuffer buffer) {
            return new TargetRow(
                buffer.readInt(),
                buffer.readInt(),
                buffer.readInt(),
                buffer.readUnsignedByte(),
                buffer.readBoolean());
        }
    }

    /** Original parent-item tab; changing pages hides the main screen instead of stacking its art underneath. */
    private static void addReturnTab(ModularPanel panel, TileEntityPackagedProvider tile, int x) {
        panel.onCloseAction(
            () -> panel.getScreen()
                .getMainPanel()
                .setEnabled(true));
        panel.child(
            new ButtonWidget<>().pos(x, -22)
                .size(22, 22)
                .background(texture("states", 256, 256, 160, 192, 20, 20))
                .hoverBackground(texture("states", 256, 256, 160, 224, 22, 22))
                .overlay(
                    new ItemDrawable(tile.getSelfRep()).asIcon()
                        .size(16))
                .excludeAreaInRecipeViewer()
                // #tr gtnr.gui.packaged.back
                // # Back to Wireless Packaged Pattern Provider
                // # zh_CN 返回无线封包样板供应器
                .tooltip(t -> t.addLine(IKey.lang("gtnr.gui.packaged.back")))
                .onMousePressed(mouse -> {
                    panel.closeIfOpen();
                    return true;
                }));
    }
}
