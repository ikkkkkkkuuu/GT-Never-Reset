package com.xyp.gtneverreset.client.gui.crafting;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ChatComponentTranslation;

import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import com.xyp.gtneverreset.api.mixinHelper.CraftingMonitorScreen;
import com.xyp.gtneverreset.common.crafting.batch.CraftingBatchPlanner.BatchLimit;
import com.xyp.gtneverreset.common.me.CraftingDispatchDiagnostics.Reason;
import com.xyp.gtneverreset.common.packet.CraftingMonitorCellProgressPacket;
import com.xyp.gtneverreset.common.packet.CraftingMonitorRequestPacket;
import com.xyp.gtneverreset.common.packet.CraftingMonitorRequestPacket.Action;
import com.xyp.gtneverreset.common.packet.CraftingMonitorSnapshotPacket;
import com.xyp.gtneverreset.common.packet.CraftingMonitorSnapshotPacket.Machine;
import com.xyp.gtneverreset.common.packet.CraftingMonitorSnapshotPacket.Position;
import com.xyp.gtneverreset.common.packet.CraftingMonitorSnapshotPacket.Result;
import com.xyp.gtneverreset.common.packet.CraftingMonitorSnapshotPacket.StatusDetails;
import com.xyp.gtneverreset.common.packet.NetWorkHandler;
import com.xyp.gtnrlib.gui.theme.AE2Theme.Variant;
import com.xyp.gtnrlib.gui.theme.ae2.AE2Look;

import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEStack;
import appeng.api.util.NamedDimensionalCoord;
import appeng.client.gui.implementations.GuiCraftingCPU;
import appeng.client.render.highlighter.BlockPosHighlighter;
import appeng.core.localization.PlayerMessages;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import mcp.mobius.waila.overlay.tooltiprenderers.TTRenderBar;

@SideOnly(Side.CLIENT)
public final class CraftingMonitorTooltip {

    private static final long HOVER_DELAY_MS = 300;
    private static final long REFRESH_INTERVAL_MS = 500;
    private static final long REPLY_TIMEOUT_MS = 2000;
    private static final long PROGRESS_ANIMATION_MS = 180;
    private static final Variant SKIN = Variant.DARK_PURPLE;
    private static final AE2Look LOOK = AE2Look.of(SKIN);
    private static final int MAX_TOOLTIP_TARGETS = 2;
    private static final int MENU_WIDTH = 154;
    private static final int MENU_ROW_HEIGHT = 14;
    private static final int MENU_HEIGHT = MENU_ROW_HEIGHT * 5 + 6;
    private static int nextRequestId;

    private final CraftingMonitorCellOverlay cells = new CraftingMonitorCellOverlay();
    private IAEStack<?> hovered;
    private IAEStack<?> observed;
    private List<Machine> machines = List.of();
    private List<ProgressSample> progressSamples = List.of();
    private StatusDetails statusDetails;
    private Card card;
    private long nextRefresh;
    private long replyDeadline;
    private int statusRequest;
    private int snapshotId;
    private int actionRequest;
    private Menu menu;

    public static void accept(CraftingMonitorSnapshotPacket packet) {
        Minecraft minecraft = Minecraft.getMinecraft();
        CraftingMonitorTooltip monitor = currentMonitor(minecraft, packet.windowId());
        if (monitor != null) monitor.apply(packet, minecraft);
    }

    public static void acceptCells(CraftingMonitorCellProgressPacket packet) {
        CraftingMonitorTooltip monitor = currentMonitor(Minecraft.getMinecraft(), packet.windowId());
        if (monitor != null) monitor.cells.apply(packet);
    }

    private static CraftingMonitorTooltip currentMonitor(Minecraft minecraft, int windowId) {
        if (minecraft.thePlayer == null || !(minecraft.currentScreen instanceof GuiCraftingCPU gui)
            || minecraft.thePlayer.openContainer != gui.inventorySlots
            || gui.inventorySlots.windowId != windowId
            || !(gui instanceof CraftingMonitorScreen screen)) return null;
        return screen.gtnr$craftingMonitor();
    }

    public void beginFrame() {
        hovered = null;
        card = null;
        cells.beginFrame();
    }

    public boolean drawCellProgress(IAEStack<?> stack, int x, int y, int width, int height, int stateColor) {
        return cells.draw(stack, x, y, width, height, stateColor);
    }

    public String prepareCard(IAEStack<?> stack, int windowId, String nativeTooltip, List<String> lines,
        int amountLines, int width, int height, FontRenderer font) {
        if (menu != null) return "";
        if (stack == null) return nativeTooltip;
        hovered = stack;
        long now = Minecraft.getSystemTime();
        if (observed == null || !stack.equals(observed)) {
            resetObservation();
            observed = stack.copy();
            nextRefresh = now + HOVER_DELAY_MS;
        }
        if (statusRequest != 0 && now >= replyDeadline) {
            statusRequest = 0;
            machines = List.of();
            progressSamples = List.of();
            statusDetails = null;
        }
        if (statusRequest == 0 && now >= nextRefresh) {
            statusRequest = send(windowId, stack, Action.STATUS, CraftingMonitorRequestPacket.STATUS_WITH_BATCH_LIMIT);
            replyDeadline = now + REPLY_TIMEOUT_MS;
            nextRefresh = now + REFRESH_INTERVAL_MS;
        }
        if (machines.isEmpty()
            && (statusDetails == null || statusDetails.jobPercent() < 0 && statusDetails.dispatchReason() == null
                && statusDetails.batchLimit() == null))
            return nativeTooltip;
        int titleEnd = nativeTooltip.indexOf('\n');
        String title = titleEnd < 0 ? nativeTooltip : nativeTooltip.substring(0, titleEnd);
        card = Card.create(
            title,
            lines.subList(0, amountLines),
            lines.subList(amountLines, lines.size()),
            width,
            height,
            font,
            statusDetails,
            stack instanceof IAEFluidStack,
            machines,
            progressSamples);
        return card == null ? nativeTooltip : "";
    }

    public void endFrame(int mouseX, int mouseY, int width, int height, int windowId, FontRenderer font) {
        cells.endFrame(windowId);
        if (hovered == null && menu == null) resetObservation();
        if (menu == null && card == null) return;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_TEXTURE_BIT);
        try {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glColor4f(1, 1, 1, 1);
            if (menu != null) menu.draw(mouseX, mouseY, font);
            else card.draw(mouseX, mouseY, width, height, font);
        } finally {
            GL11.glPopAttrib();
        }
    }

    public boolean click(int mouseX, int mouseY, int button, int windowId, int left, int top, int width, int height) {
        if (menu != null) {
            Menu current = menu;
            if (button != 0 || !current.contains(mouseX, mouseY)) {
                closeMenu();
                return true;
            }
            int selection = (mouseY - current.y - 3) / MENU_ROW_HEIGHT;
            Machine target = current.machines.get(current.row);
            switch (selection) {
                case 0 -> current.row = (current.row + 1) % current.machines.size();
                case 1 -> select(Action.LOCATE_PROVIDER, target.provider() != null, windowId);
                case 2 -> select(Action.OPEN_MACHINE, target.canOpenMachine(), windowId);
                case 3 -> select(Action.OPEN_PROVIDER, target.canOpenProvider(), windowId);
                case 4 -> closeMenu();
                default -> {}
            }
            return true;
        }
        if (button != 1 || GuiScreen.isShiftKeyDown()
            || hovered == null
            || observed == null
            || !hovered.equals(observed)
            || machines.isEmpty()) {
            return false;
        }
        int x = Math.max(left, Math.min(mouseX, left + width - MENU_WIDTH));
        int y = Math.max(top, Math.min(mouseY, top + height - MENU_HEIGHT));
        menu = new Menu(x, y, observed, machines, snapshotId);
        return true;
    }

    public boolean keyPressed(int key) {
        if (menu == null || key != Keyboard.KEY_ESCAPE) return false;
        closeMenu();
        return true;
    }

    public void clear() {
        resetObservation();
        cells.clear();
        menu = null;
        card = null;
        hovered = null;
        actionRequest = 0;
    }

    private void apply(CraftingMonitorSnapshotPacket packet, Minecraft minecraft) {
        if (packet.result() == Result.STATUS && packet.requestId() == statusRequest) {
            statusRequest = 0;
            applyMachines(packet.machines(), Minecraft.getSystemTime());
            statusDetails = packet.details();
            snapshotId = packet.requestId();
            return;
        }
        if (packet.requestId() != actionRequest) return;
        actionRequest = 0;
        if (packet.result() == Result.LOCATED && packet.position() != null) {
            Position pos = packet.position();
            NamedDimensionalCoord coord = new NamedDimensionalCoord(pos.x(), pos.y(), pos.z(), pos.dimension(), "");
            String[] messages = { PlayerMessages.MachineHighlightedNamed.getUnlocalized(),
                PlayerMessages.MachineInOtherDimNamed.getUnlocalized() };
            BlockPosHighlighter.highlightNamedBlocks(minecraft.thePlayer, Map.of(coord, messages), providerName());
            minecraft.thePlayer.closeScreen();
        } else if (packet.result() == Result.DENIED) {
            // #tr gtnr.gui.crafting_monitor.unavailable
            // # That crafting target is no longer available or cannot be accessed here.
            // # zh_CN 此合成目标已失效，或无法从当前位置访问。
            minecraft.thePlayer.addChatMessage(new ChatComponentTranslation("gtnr.gui.crafting_monitor.unavailable"));
        }
    }

    private void applyMachines(List<Machine> updates, long now) {
        List<ProgressSample> samples = new ArrayList<>(updates.size());
        for (Machine update : updates) {
            double fraction = progressFraction(update);
            double from = fraction;
            if (update.active() && update.duration() > 0) {
                for (int index = 0; index < machines.size(); index++) {
                    Machine old = machines.get(index);
                    if (old.active() && old.duration() == update.duration()
                        && old.progress() <= update.progress()
                        && old.machine() != null
                        && old.machine()
                            .equals(update.machine())
                        && Objects.equals(old.provider(), update.provider())) {
                        from = progressSamples.get(index)
                            .valueAt(now);
                        break;
                    }
                }
            }
            samples.add(new ProgressSample(from, fraction, now));
        }
        machines = updates;
        progressSamples = samples;
    }

    private static double progressFraction(Machine machine) {
        return machine.duration() > 0 ? (double) progressTicks(machine) / machine.duration() : 0;
    }

    private static int progressTicks(Machine machine) {
        return Math.max(0, Math.min(machine.progress(), machine.duration()));
    }

    private void select(Action action, boolean enabled, int windowId) {
        if (!enabled) return;
        actionRequest = menu.snapshotId;
        NetWorkHandler
            .sendToServer(new CraftingMonitorRequestPacket(windowId, actionRequest, menu.stack, action, menu.row));
        closeMenu();
    }

    private void closeMenu() {
        menu = null;
        resetObservation();
    }

    private void resetObservation() {
        observed = null;
        machines = List.of();
        progressSamples = List.of();
        statusDetails = null;
        statusRequest = 0;
        snapshotId = 0;
    }

    private static int send(int windowId, IAEStack<?> stack, Action action, int row) {
        int id = ++nextRequestId;
        if (id == 0) id = ++nextRequestId;
        NetWorkHandler.sendToServer(new CraftingMonitorRequestPacket(windowId, id, stack, action, row));
        return id;
    }

    private static String displayName(Machine machine) {
        return machine.name()
            .isEmpty() ? providerName() : I18n.format(machine.name());
    }

    private static String providerName() {
        // #tr gtnr.gui.crafting_monitor.provider
        // # Pattern provider
        // # zh_CN 样板供应器
        return I18n.format("gtnr.gui.crafting_monitor.provider");
    }

    private static String formatPosition(Position pos) {
        // #tr gtnr.gui.crafting_monitor.position
        // # Dim %s (%s, %s, %s)
        // # zh_CN 维度 %s（%s, %s, %s）
        return I18n.format("gtnr.gui.crafting_monitor.position", pos.dimension(), pos.x(), pos.y(), pos.z());
    }

    private static String dispatchText(Reason reason) {
        String key = switch (reason) {
            // #tr gtnr.gui.crafting_monitor.dispatch.provider_offline
            // # Provider offline
            // # zh_CN 供应器离线
            case PROVIDER_OFFLINE -> "gtnr.gui.crafting_monitor.dispatch.provider_offline";
            // #tr gtnr.gui.crafting_monitor.dispatch.no_targets
            // # No processing target connected
            // # zh_CN 未连接加工目标
            case NO_TARGETS -> "gtnr.gui.crafting_monitor.dispatch.no_targets";
            // #tr gtnr.gui.crafting_monitor.dispatch.crafting_locked
            // # Crafting lock engaged
            // # zh_CN 合成锁尚未解除
            case CRAFTING_LOCKED -> "gtnr.gui.crafting_monitor.dispatch.crafting_locked";
            // #tr gtnr.gui.crafting_monitor.dispatch.no_core
            // # Dispatch core missing
            // # zh_CN 缺少派发核心
            case NO_CORE -> "gtnr.gui.crafting_monitor.dispatch.no_core";
            // #tr gtnr.gui.crafting_monitor.dispatch.work_queue_full
            // # Provider queue full
            // # zh_CN 供应器队列已满
            case WORK_QUEUE_FULL -> "gtnr.gui.crafting_monitor.dispatch.work_queue_full";
            // #tr gtnr.gui.crafting_monitor.dispatch.retry_cooldown
            // # Waiting to retry dispatch
            // # zh_CN 正等待重试派发
            case RETRY_COOLDOWN -> "gtnr.gui.crafting_monitor.dispatch.retry_cooldown";
            // #tr gtnr.gui.crafting_monitor.dispatch.pattern_unavailable
            // # Pattern unavailable at provider
            // # zh_CN 样板在供应器上已不可用
            case PATTERN_UNAVAILABLE -> "gtnr.gui.crafting_monitor.dispatch.pattern_unavailable";
            // #tr gtnr.gui.crafting_monitor.dispatch.unsupported_batch
            // # Provider cannot dispatch this batch
            // # zh_CN 此批次无法由该供应器派发
            case UNSUPPORTED_BATCH -> "gtnr.gui.crafting_monitor.dispatch.unsupported_batch";
            // #tr gtnr.gui.crafting_monitor.dispatch.no_ready_target
            // # No target ready to accept the batch
            // # zh_CN 暂无可接收该批次的目标
            case NO_READY_TARGET -> "gtnr.gui.crafting_monitor.dispatch.no_ready_target";
            // #tr gtnr.gui.crafting_monitor.dispatch.target_rejected
            // # Target did not accept the batch
            // # zh_CN 加工目标未接收该批次
            case TARGET_REJECTED -> "gtnr.gui.crafting_monitor.dispatch.target_rejected";
            // #tr gtnr.gui.crafting_monitor.dispatch.provider_disabled
            // # Pattern input assembly disabled
            // # zh_CN 样板总成已关闭
            case PROVIDER_DISABLED -> "gtnr.gui.crafting_monitor.dispatch.provider_disabled";
            // #tr gtnr.gui.crafting_monitor.dispatch.unsupported_input
            // # Input type unsupported by the pattern assembly
            // # zh_CN 样板总成不支持这类输入
            case UNSUPPORTED_INPUT -> "gtnr.gui.crafting_monitor.dispatch.unsupported_input";
            // #tr gtnr.gui.crafting_monitor.dispatch.pattern_slot_occupied
            // # Pattern slot still holds inputs and cannot switch to this pattern
            // # zh_CN 样板槽仍有未清空的原料，无法切换到当前样板
            case PATTERN_SLOT_OCCUPIED -> "gtnr.gui.crafting_monitor.dispatch.pattern_slot_occupied";
            // #tr gtnr.gui.crafting_monitor.dispatch.input_buffer_rejected
            // # Pattern assembly input buffer rejected the batch
            // # zh_CN 样板总成的输入缓存未接收该批次
            case INPUT_BUFFER_REJECTED -> "gtnr.gui.crafting_monitor.dispatch.input_buffer_rejected";
        };
        // #tr gtnr.gui.crafting_monitor.dispatch
        // # Latest GTNR dispatch blockage: %s
        // # zh_CN 最近一次 GTNR 派发受阻：%s
        return I18n.format("gtnr.gui.crafting_monitor.dispatch", I18n.format(key));
    }

    private static String batchLimitText(BatchLimit limit) {
        String key = switch (limit.factor()) {
            // #tr gtnr.gui.crafting_monitor.batch.medium
            // # This pattern and its providers only support single crafts
            // # zh_CN 当前样板与供应器组合仅支持单份投料
            case Medium -> "gtnr.gui.crafting_monitor.batch.medium";
            // #tr gtnr.gui.crafting_monitor.batch.physical
            // # Input slot capacity reached
            // # zh_CN 已达到实体输入槽的容量上限
            case PhysicalInput -> "gtnr.gui.crafting_monitor.batch.physical";
            // #tr gtnr.gui.crafting_monitor.batch.operations
            // # CPU operation limit reached for this tick
            // # zh_CN 已用完本刻的 CPU 操作次数
            case Operations -> "gtnr.gui.crafting_monitor.batch.operations";
            // #tr gtnr.gui.crafting_monitor.batch.material
            // # Too few available ingredients for a larger batch
            // # zh_CN 可用原料不足，无法投放更多份
            case Material -> "gtnr.gui.crafting_monitor.batch.material";
            // #tr gtnr.gui.crafting_monitor.batch.energy
            // # Not enough AE power for a larger batch
            // # zh_CN AE 能量不足，无法投放更多份
            case Energy -> "gtnr.gui.crafting_monitor.batch.energy";
            // #tr gtnr.gui.crafting_monitor.batch.arithmetic
            // # A larger batch would overflow an input or output count
            // # zh_CN 继续增加份数会导致输入或输出数量溢出
            case LongArithmetic -> "gtnr.gui.crafting_monitor.batch.arithmetic";
            // #tr gtnr.gui.crafting_monitor.batch.stack
            // # Pattern inputs or outputs cannot be scaled
            // # zh_CN 样板的输入或输出不支持批量放大
            case StackContract -> "gtnr.gui.crafting_monitor.batch.stack";
            case Requested, Task -> throw new IllegalArgumentException("Not a batch limit");
        };
        return I18n.format(key);
    }

    record ProgressSample(double from, double to, long receivedAt) {

        double valueAt(long now) {
            double elapsed = Math.max(0, Math.min(1, (double) (now - receivedAt) / PROGRESS_ANIMATION_MS));
            return from + (to - from) * elapsed;
        }
    }

    private record Card(String title, int width, int height, List<Line> lines) {

        private static final int MAX_WIDTH = 228;
        private static final int EDGE = 4;
        private static final int PADDING = 7;
        private static final int POINTER_GAP = 12;
        private static final int LINE_HEIGHT = 13;
        private static final int COLUMN_GAP = 8;
        private static final int BAR_HEIGHT = 12;

        private static Card create(String title, List<String> amounts, List<String> details, int screenWidth,
            int screenHeight, FontRenderer font, StatusDetails status, boolean fluid, List<Machine> machines,
            List<ProgressSample> samples) {
            int width = Math.min(MAX_WIDTH, screenWidth - 2 * EDGE);
            int contentWidth = width - 2 * PADDING;
            int maxRows = (screenHeight - 2 * (EDGE + PADDING)) / LINE_HEIGHT;
            if (contentWidth <= 0 || maxRows <= 0) return null;

            List<Line> lines = new ArrayList<>();
            lines.add(new Text(title, SKIN.colors.fieldText()));
            for (String amount : amounts) lines.add(new Text(amount, LOOK.listText()));
            if (status != null && status.jobPercent() >= 0) {
                // #tr gtnr.gui.crafting_monitor.job_progress
                // # CPU job progress: %s%%
                // # zh_CN CPU 整单进度：%s%%
                lines.add(
                    new Bar(
                        I18n.format("gtnr.gui.crafting_monitor.job_progress", status.jobPercent()),
                        status.jobPercent() / 100.0));
            }
            if (status != null && status.dispatchReason() != null) {
                appendWrapped(lines, dispatchText(status.dispatchReason()), LOOK.bad(), contentWidth, font);
            }
            if (status != null && status.batchLimit() != null) {
                BatchLimit limit = status.batchLimit();
                // #tr gtnr.gui.crafting_monitor.batch.size
                // # Last dispatch sent %s of %s remaining crafts
                // # zh_CN 上次投料 %s 份（投料前剩余 %s 份）
                String size = I18n.format(
                    "gtnr.gui.crafting_monitor.batch.size",
                    String.format(Locale.ROOT, "%,d", limit.crafts()),
                    String.format(Locale.ROOT, "%,d", limit.requested()));
                appendWrapped(lines, size, LOOK.listText(), contentWidth, font);
                appendWrapped(lines, batchLimitText(limit), LOOK.listMuted(), contentWidth, font);
            }
            long linked = machines.stream()
                .map(Machine::machine)
                .filter(Objects::nonNull)
                .distinct()
                .count();
            if (linked > 0) {
                // #tr gtnr.gui.crafting_monitor.linked_machines
                // # Linked machines: %s
                // # zh_CN 关联机器：%s 台
                lines.add(new Text(I18n.format("gtnr.gui.crafting_monitor.linked_machines", linked), LOOK.listMuted()));
            }
            long now = Minecraft.getSystemTime();
            for (int index = 0; index < Math.min(machines.size(), MAX_TOOLTIP_TARGETS); index++) {
                lines.add(Divider.INSTANCE);
                appendMachine(
                    lines,
                    machines.get(index),
                    samples.get(index)
                        .valueAt(now),
                    fluid,
                    contentWidth,
                    font);
            }
            if (machines.size() > MAX_TOOLTIP_TARGETS) {
                // #tr gtnr.gui.crafting_monitor.additional
                // # %s more targets
                // # zh_CN 另有 %s 个目标
                lines.add(
                    new Text(
                        I18n.format("gtnr.gui.crafting_monitor.additional", machines.size() - MAX_TOOLTIP_TARGETS),
                        LOOK.listMuted()));
            }
            for (String detail : details) {
                for (String line : font.listFormattedStringToWidth(detail, contentWidth)) {
                    lines.add(new Text(line, LOOK.listMuted()));
                    if (lines.size() >= maxRows) break;
                }
                if (lines.size() >= maxRows) break;
            }
            if (lines.size() >= maxRows) {
                if (GuiScreen.isShiftKeyDown()) return null;
                lines.subList(maxRows - 1, lines.size())
                    .clear();
            }
            if (!machines.isEmpty()) {
                // #tr gtnr.gui.crafting_monitor.actions
                // # Right-click for machine and pattern actions
                // # zh_CN 右键查看机器与样板操作
                lines.add(new Text(I18n.format("gtnr.gui.crafting_monitor.actions"), LOOK.listDetail()));
            }
            return new Card(title, width, 2 * PADDING + lines.size() * LINE_HEIGHT, lines);
        }

        private void draw(int mouseX, int mouseY, int screenWidth, int screenHeight, FontRenderer font) {
            int x = mouseX + POINTER_GAP;
            if (x + width + EDGE > screenWidth) x = mouseX - POINTER_GAP - width;
            x = Math.max(EDGE, Math.min(x, screenWidth - width - EDGE));
            int y = Math.max(EDGE, Math.min(mouseY - PADDING, screenHeight - height - EDGE));

            SKIN.panel.draw(x, y, width, height);
            for (int index = 0; index < lines.size(); index++) {
                lines.get(index)
                    .draw(x + PADDING, y + PADDING + index * LINE_HEIGHT, width - 2 * PADDING, font);
            }
        }

        private static void appendMachine(List<Line> lines, Machine machine, double fraction, boolean fluid,
            int contentWidth, FontRenderer font) {
            if (machine.machine() == null) {
                lines.add(new Text(displayName(machine), LOOK.listText()));
                if (machine.details()
                    .hatchControllerUnavailable()) {
                    // #tr gtnr.gui.crafting_monitor.hatch_controller_unavailable
                    // # Pattern assembly accepted the batch. The controller has not been detected.
                    // # zh_CN 样板总成已接单，暂未检测到关联控制器
                    appendWrapped(
                        lines,
                        I18n.format("gtnr.gui.crafting_monitor.hatch_controller_unavailable"),
                        LOOK.listMuted(),
                        contentWidth,
                        font);
                }
                if (machine.provider() != null) {
                    lines.add(new Text(formatPosition(machine.provider()), LOOK.listMuted()));
                }
                return;
            }
            boolean running = machine.active() && !machine.details()
                .workDisabled();
            lines.add(
                new Text(
                    displayName(machine),
                    SKIN.colors.fieldText(),
                    stateText(machine),
                    running ? LOOK.good() : LOOK.listMuted()));
            String parallel = "";
            if (running && machine.parallel() > 0) {
                // #tr gtnr.gui.crafting_monitor.parallel
                // # Actual parallel: %s
                // # zh_CN 实际并行：%s
                parallel = I18n.format("gtnr.gui.crafting_monitor.parallel", machine.parallel());
            }
            if (running && machine.duration() > 0) {
                int progress = progressTicks(machine);
                int percent = (int) ((long) progress * 100 / machine.duration());
                // #tr gtnr.gui.crafting_monitor.percent
                // # This cycle: %s%%
                // # zh_CN 本轮 %s%%
                lines.add(
                    new Text(
                        parallel,
                        LOOK.listText(),
                        I18n.format("gtnr.gui.crafting_monitor.percent", percent),
                        LOOK.listText()));
                lines.add(new Bar(formatMachineTime(progress, machine.duration()), fraction));
                appendOutput(lines, machine, fluid, contentWidth, font);
            } else if (!parallel.isEmpty()) {
                lines.add(new Text(parallel, LOOK.listText()));
            }
            if (!running && !machine.shutdown()
                .isEmpty()) {
                // #tr gtnr.gui.crafting_monitor.shutdown
                // # Stop reason: %s
                // # zh_CN 停机原因：%s
                String reason = I18n.format("gtnr.gui.crafting_monitor.shutdown", machine.shutdown());
                appendWrapped(lines, reason, LOOK.bad(), contentWidth, font);
            }
            if (machine.details()
                .waitingForOutput()
                && (running || machine.details()
                    .workDisabled())) {
                appendWrapped(lines, waitingForOutputText(), LOOK.bad(), contentWidth, font);
            }
            lines.add(new Text(formatPosition(machine.machine()), LOOK.listMuted()));
        }

        private static String formatMachineTime(int progress, int duration) {
            // #tr gtnr.gui.crafting_monitor.cycle_time
            // # %s / %s (left: %s)
            // # zh_CN %s / %s（剩余 %s）
            return I18n.format(
                "gtnr.gui.crafting_monitor.cycle_time",
                formatDuration(progress),
                formatDuration(duration),
                formatDuration(duration - progress));
        }

        private static String formatDuration(int ticks) {
            if (ticks < 20) {
                // #tr gtnr.gui.crafting_monitor.duration_ticks
                // # %s t
                // # zh_CN %s t
                return I18n.format("gtnr.gui.crafting_monitor.duration_ticks", ticks);
            }
            int seconds = ticks / 20;
            if (seconds >= 3600) {
                // #tr gtnr.gui.crafting_monitor.duration_hours
                // # %s h %s min %s s
                // # zh_CN %s 小时 %s 分 %s 秒
                return I18n.format(
                    "gtnr.gui.crafting_monitor.duration_hours",
                    seconds / 3600,
                    seconds / 60 % 60,
                    seconds % 60);
            }
            if (seconds >= 60) {
                // #tr gtnr.gui.crafting_monitor.duration_minutes
                // # %s min %s s
                // # zh_CN %s 分 %s 秒
                return I18n.format("gtnr.gui.crafting_monitor.duration_minutes", seconds / 60, seconds % 60);
            }
            // #tr gtnr.gui.crafting_monitor.duration_seconds
            // # %s s
            // # zh_CN %s 秒
            return I18n
                .format("gtnr.gui.crafting_monitor.duration_seconds", String.format(Locale.ROOT, "%.2f", ticks / 20.0));
        }

        private static void appendOutput(List<Line> lines, Machine machine, boolean fluid, int width,
            FontRenderer font) {
            var output = machine.details();
            if (output.cycleOutput()
                .signum() > 0) {
                String amount = formatOutput(output.cycleOutput(), fluid);
                String label;
                if (output.activeThreads() > 1) {
                    // #tr gtnr.gui.crafting_monitor.thread_output
                    // # Next thread to finish: %s (parallel: %s)
                    // # zh_CN 最先完成的一轮产出：%s（并行 %s）
                    label = I18n.format("gtnr.gui.crafting_monitor.thread_output", amount, output.cycleParallel());
                } else {
                    // #tr gtnr.gui.crafting_monitor.cycle_output
                    // # Cycle output: %s
                    // # zh_CN 本轮产出：%s
                    label = I18n.format("gtnr.gui.crafting_monitor.cycle_output", amount);
                }
                appendWrapped(lines, label, LOOK.listText(), width, font);
            }
            if (output.outputPerParallel()
                .signum() > 0) {
                // #tr gtnr.gui.crafting_monitor.parallel_output
                // # Average output per parallel: %s
                // # zh_CN 每并行平均产出：%s
                String label = I18n.format(
                    "gtnr.gui.crafting_monitor.parallel_output",
                    formatOutput(output.outputPerParallel(), fluid));
                appendWrapped(lines, label, LOOK.listText(), width, font);
            }
        }

        private static String formatOutput(BigInteger amount, boolean fluid) {
            String value = String.format(Locale.ROOT, "%,d", amount);
            if (fluid) {
                // #tr gtnr.gui.crafting_monitor.fluid_output
                // # %s L
                // # zh_CN %s L
                return I18n.format("gtnr.gui.crafting_monitor.fluid_output", value);
            }
            return value;
        }

        private static void appendWrapped(List<Line> lines, String text, int color, int width, FontRenderer font) {
            for (String line : font.listFormattedStringToWidth(text, width)) lines.add(new Text(line, color));
        }

        private static String waitingForOutputText() {
            // #tr gtnr.gui.crafting_monitor.output_wait
            // # Finished output waiting to be exported
            // # zh_CN 已加工完成，等待产物输出
            return I18n.format("gtnr.gui.crafting_monitor.output_wait");
        }

        private static String stateText(Machine machine) {
            if (machine.details()
                .workDisabled()) {
                // #tr gtnr.gui.crafting_monitor.work_disabled
                // # Processing disabled
                // # zh_CN 加工已关闭
                return I18n.format("gtnr.gui.crafting_monitor.work_disabled");
            }
            if (machine.active()) {
                // #tr gtnr.gui.crafting_monitor.running
                // # Processing
                // # zh_CN 加工中
                return I18n.format("gtnr.gui.crafting_monitor.running");
            }
            if (machine.details()
                .waitingForOutput()) return waitingForOutputText();
            if (machine.duration() > 0 || !machine.shutdown()
                .isEmpty()) {
                // #tr gtnr.gui.crafting_monitor.waiting
                // # Waiting
                // # zh_CN 等待中
                return I18n.format("gtnr.gui.crafting_monitor.waiting");
            }
            // #tr gtnr.gui.crafting_monitor.progress_unavailable
            // # Progress unavailable
            // # zh_CN 暂无加工进度
            return I18n.format("gtnr.gui.crafting_monitor.progress_unavailable");
        }

        private interface Line {

            void draw(int x, int y, int width, FontRenderer font);
        }

        private record Text(String left, int leftColor, String right, int rightColor) implements Line {

            private Text(String left, int color) {
                this(left, color, "", color);
            }

            @Override
            public void draw(int x, int y, int width, FontRenderer font) {
                if (right.isEmpty()) {
                    font.drawString(font.trimStringToWidth(left, width), x, y, leftColor, LOOK.listShadow());
                    return;
                }
                String rightText = font.trimStringToWidth(right, width);
                int rightWidth = font.getStringWidth(rightText);
                int leftWidth = Math.max(0, width - rightWidth - COLUMN_GAP);
                if (leftWidth > 0) {
                    font.drawString(font.trimStringToWidth(left, leftWidth), x, y, leftColor, LOOK.listShadow());
                }
                font.drawString(rightText, x + width - rightWidth, y, rightColor, LOOK.listShadow());
            }
        }

        private record Bar(String label, double fraction) implements Line {

            @Override
            public void draw(int x, int y, int width, FontRenderer font) {
                int top = y + (LINE_HEIGHT - BAR_HEIGHT) / 2;
                String text = font.trimStringToWidth(label, width - 4);
                if (Loader.isModLoaded("Waila")) {
                    NativeWailaBar.draw(x, top, width, text, fraction);
                    return;
                }
                LOOK.drawWell(x, top, width, BAR_HEIGHT);
                int filled = (int) ((width - 2) * fraction);
                if (filled > 0) Gui.drawRect(x + 1, top + 1, x + 1 + filled, top + BAR_HEIGHT - 1, SKIN.highlight);
                font.drawStringWithShadow(text, x + 2, top + 2, SKIN.colors.fieldText());
            }
        }

        private static final class NativeWailaBar {

            private static final TTRenderBar RENDERER = new TTRenderBar();
            private static final String COLOR_TOP = Integer.toString(SKIN.highlightTop);
            private static final String COLOR_BOTTOM = Integer.toString(SKIN.highlight);

            private static void draw(int x, int y, int width, String label, double fraction) {
                GL11.glPushMatrix();
                try {
                    GL11.glTranslatef(x, y, 0);
                    RENDERER.setMaxLineWidth(width);
                    RENDERER.draw(new String[] { label, COLOR_TOP, COLOR_BOTTOM, Double.toString(fraction) }, null);
                } finally {
                    GL11.glPopMatrix();
                }
            }
        }

        private enum Divider implements Line {

            INSTANCE;

            @Override
            public void draw(int x, int y, int width, FontRenderer font) {
                int center = y + LINE_HEIGHT / 2;
                Gui.drawRect(x, center, x + width, center + 1, SKIN.colors.line());
            }
        }
    }

    private static final class Menu {

        private final int x;
        private final int y;
        private final IAEStack<?> stack;
        private final List<Machine> machines;
        private final int snapshotId;
        private int row;

        private Menu(int x, int y, IAEStack<?> stack, List<Machine> machines, int snapshotId) {
            this.x = x;
            this.y = y;
            this.stack = stack;
            this.machines = machines;
            this.snapshotId = snapshotId;
        }

        private boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseX < x + MENU_WIDTH && mouseY >= y + 3 && mouseY < y + MENU_HEIGHT - 3;
        }

        private void draw(int mouseX, int mouseY, FontRenderer font) {
            Machine target = machines.get(row);
            SKIN.panel.draw(x, y, MENU_WIDTH, MENU_HEIGHT);
            String index = (row + 1) + " / " + machines.size() + "  ";
            drawRow(0, index + displayName(target), machines.size() > 1, mouseX, mouseY, font);
            // #tr gtnr.gui.crafting_monitor.locate_provider
            // # Locate pattern provider
            // # zh_CN 定位样板供应器
            drawRow(
                1,
                I18n.format("gtnr.gui.crafting_monitor.locate_provider"),
                target.provider() != null,
                mouseX,
                mouseY,
                font);
            // #tr gtnr.gui.crafting_monitor.open_machine
            // # Open machine
            // # zh_CN 打开机器
            drawRow(
                2,
                I18n.format("gtnr.gui.crafting_monitor.open_machine"),
                target.canOpenMachine(),
                mouseX,
                mouseY,
                font);
            // #tr gtnr.gui.crafting_monitor.open_provider
            // # Open pattern provider
            // # zh_CN 打开样板供应器
            drawRow(
                3,
                I18n.format("gtnr.gui.crafting_monitor.open_provider"),
                target.canOpenProvider(),
                mouseX,
                mouseY,
                font);
            // #tr gtnr.gui.crafting_monitor.close
            // # Close
            // # zh_CN 关闭
            drawRow(4, I18n.format("gtnr.gui.crafting_monitor.close"), true, mouseX, mouseY, font);
        }

        private void drawRow(int index, String text, boolean enabled, int mouseX, int mouseY, FontRenderer font) {
            int top = y + 3 + index * MENU_ROW_HEIGHT;
            boolean selected = enabled && contains(mouseX, mouseY) && mouseY >= top && mouseY < top + MENU_ROW_HEIGHT;
            if (selected) LOOK.drawSelectedRow(x + 2, top, MENU_WIDTH - 4, MENU_ROW_HEIGHT);
            int color = selected ? LOOK.selectedText() : enabled || index == 0 ? LOOK.listText() : LOOK.listMuted();
            font.drawString(font.trimStringToWidth(text, MENU_WIDTH - 12), x + 6, top + 3, color, LOOK.listShadow());
        }
    }
}
