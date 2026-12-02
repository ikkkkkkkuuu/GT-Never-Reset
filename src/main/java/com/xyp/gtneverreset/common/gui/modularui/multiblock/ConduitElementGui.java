package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import static gregtech.api.metatileentity.BaseTileEntity.TOOLTIP_DELAY;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.IPanelHandler;
import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.DoubleValue;
import com.cleanroommc.modularui.value.sync.DoubleSyncValue;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.ScrollingTextWidget;
import com.cleanroommc.modularui.widgets.SliderWidget;
import com.cleanroommc.modularui.widgets.TextWidget;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.xyp.gtneverreset.common.gui.modularui.BTSChecklist;
import com.xyp.gtneverreset.common.gui.modularui.BTSFormat;
import com.xyp.gtneverreset.common.gui.modularui.BTSGuiKit;
import com.xyp.gtneverreset.common.gui.modularui.BTSGuiKit.Badge;
import com.xyp.gtneverreset.common.gui.modularui.BTSGuiKit.Grad;
import com.xyp.gtneverreset.common.gui.modularui.BTSRows;
import com.xyp.gtneverreset.common.gui.modularui.BTSText;
import com.xyp.gtneverreset.common.machine.multiblock.MTEConduitElement;
import com.xyp.gtneverreset.common.machine.multiblock.MTEConduitElement.FuelMode;
import com.xyp.gtneverreset.common.machine.multiblock.MTEConduitJunction;
import com.xyp.gtneverreset.common.machine.multiblock.MTEConduitMirror;
import com.xyp.gtneverreset.common.machine.multiblock.MTEWormholeMouth;
import com.xyp.gtneverreset.common.quasar.conduit.ConduitNet;
import com.xyp.gtneverreset.common.quasar.engine.BurstRouting;

import gregtech.api.modularui2.GTGuiTextures;

/**
 * P4: the conduit elements' console on the controller GUI kit (controller-gui-spec.md §5.5, B-116): the Wormhole Mouth,
 * the Conduit Mirror and the Conduit Junction. The header says NOT FORMED, CLOSED, OPENING (the 10 s of paid upkeep
 * counting) or OPEN, the mouth's pairing and the throat's Mk. An open element shows the stream through it against the
 * throat cap, the upkeep, and per element the partner and the ring (Mouth), the two faces (Mirror) or the mode and
 * the three legs (Junction), each out-throat with what its ray reaches; a closed one a checklist of what opening
 * needs. The gap row keeps the fuel cycle and, on the Junction, its split / combine panel; <b>i</b> has the
 * questbook's words. Every setter is clamped on the server.
 */
public class ConduitElementGui<T extends MTEConduitElement<?>> extends BTSControllerGui<T> {

    private static final String K = "gtneverreset.beyond_the_stars.gui.conduit.";
    private static final int PANEL_W = 170;
    private static final int PANEL_H = 186;
    /** The limit field's top: Mk IV's throat cap (anything above changes nothing). */
    private static final double MAX_LIMIT = BurstRouting.throatCap(BurstRouting.MK_MAX);

    public ConduitElementGui(T multiblock) {
        super(multiblock, false, null);
    }

    @Override
    protected void registerSyncValues(PanelSyncManager syncManager) {
        super.registerSyncValues(syncManager);
        final MTEConduitElement<?> m = multiblock;
        syncManager.syncValue("cFuel", new IntSyncValue(m::getFuelModeOrdinal, m::setFuelModeOrdinal).allowC2S());
        if (m instanceof MTEConduitJunction) {
            final MTEConduitJunction j = (MTEConduitJunction) m;
            syncManager.syncValue("jMode", new IntSyncValue(j::getModeOrdinal, j::setModeOrdinal).allowC2S());
            syncManager.syncValue("jRatio", new DoubleSyncValue(j::getRatio, j::setRatio).allowC2S());
            syncManager.syncValue("jGain", new IntSyncValue(j::getGainIndex, j::setGainIndex).allowC2S());
            syncManager.syncValue("jOut3", new DoubleSyncValue(j::getOut3Share, j::setOut3Share).allowC2S());
            syncManager.syncValue("jLimit", new DoubleSyncValue(j::getLimit, j::setLimit).allowC2S());
        }
    }

    private static String tr(String key, Object... args) {
        return args.length == 0 ? StatCollector.translateToLocal(key)
            : StatCollector.translateToLocalFormatted(key, args);
    }

    private static String bu(double v) {
        return MTEConduitElement.bu(v);
    }

    private static String fuelName(FuelMode fuel) {
        return switch (fuel) {
            // #tr gtneverreset.beyond_the_stars.gui.conduit.fuel.name.auto
            // # Auto
            // # zh_CN 自动
            case AUTO -> tr(K + "fuel.name.auto");
            // #tr gtneverreset.beyond_the_stars.gui.conduit.fuel.name.spacetime
            // # Molten SpaceTime
            // # zh_CN 熔融时空
            case SPACETIME -> tr(K + "fuel.name.spacetime");
            // #tr gtneverreset.beyond_the_stars.gui.conduit.fuel.name.ergomatter
            // # Ergomatter
            // # zh_CN 能质
            case ERGOMATTER -> tr(K + "fuel.name.ergomatter");
        };
    }

    private static String fuelHelp(FuelMode fuel) {
        return switch (fuel) {
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.conduit.fuel.help.auto
            // # Ergomatter when the hatches hold enough, else Molten SpaceTime (a Mk IV throat takes Superdense Ergomatter first)
            // # zh_CN 能质足量时优先使用能质，否则使用熔融时空。Mk IV 喉管会优先使用超致密能质
            // @formatter:on
            case AUTO -> tr(K + "fuel.help.auto");
            // #tr gtneverreset.beyond_the_stars.gui.conduit.fuel.help.spacetime
            // # always Molten SpaceTime (Mk I-IV: 4 / 16 / 64 / 256 L/s)
            // # zh_CN 始终使用熔融时空（Mk I～IV：4 / 16 / 64 / 256 L/s）
            case SPACETIME -> tr(K + "fuel.help.spacetime");
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.conduit.fuel.help.ergomatter
            // # the Ergomatter family (Mk I-IV: 0.25 / 1 / 4 / 16 L/s, from Eye T7; Mk IV: Superdense Ergomatter 2 L/s first)
            // # zh_CN 使用能质系流体（来自 T7 和谐之眼，Mk I～IV：0.25 / 1 / 4 / 16 L/s）。Mk IV 优先消耗超致密能质 2 L/s
            // @formatter:on
            case ERGOMATTER -> tr(K + "fuel.help.ergomatter");
        };
    }

    @Override
    protected Badge badgeCode() {
        final MTEConduitElement<?> m = multiblock;
        if (!m.isFormed()) return Badge.NOT_FORMED;
        if (m.isOpen()) return Badge.OPEN;
        return m.throatMk() > 0 && m.getReopen() > 0 ? Badge.OPENING : Badge.CLOSED;
    }

    @Override
    protected String subject() {
        if (badgeCode() == Badge.OPENING) {
            // #tr gtneverreset.beyond_the_stars.gui.conduit.opening
            // # paying %s / %s s
            // # zh_CN 正在供给维持燃料 %s / %s 秒
            return BTSText.lang(K + "opening", multiblock.getReopen(), BurstRouting.REOPEN_SECONDS);
        }
        if (multiblock instanceof MTEWormholeMouth) {
            return BTSText.lang(
                ((MTEWormholeMouth) multiblock).partnerProblem()
                    // #tr gtneverreset.beyond_the_stars.gui.conduit.paired
                    // # Paired
                    // # zh_CN 已配对
                    // #tr gtneverreset.beyond_the_stars.gui.conduit.notpaired
                    // # Not paired
                    // # zh_CN 未配对
                    .isEmpty() ? K + "paired" : K + "notpaired");
        }
        return "";
    }

    @Override
    protected String rightChip() {
        final int mk = multiblock.throatMk();
        // #tr gtneverreset.beyond_the_stars.gui.conduit.nothroat
        // # no throat
        // # zh_CN 未安装喉管
        // #tr gtneverreset.beyond_the_stars.gui.conduit.mk
        // # Mk %s
        // # zh_CN Mk %s
        return mk == 0 ? BTSText.lang(K + "nothroat") : BTSText.lang(K + "mk", MTEConduitElement.roman(mk));
    }

    @Override
    protected List<String> rightChipTooltip() {
        final List<String> out = new ArrayList<>();
        final int mk = multiblock.throatMk();
        out.add(
            // #tr gtneverreset.beyond_the_stars.gui.conduit.mk.tip0
            // # No Conduit Throat in the controller slot: the element is closed
            // # zh_CN 控制器槽中没有导管喉管，组件已关闭
            mk == 0 ? BTSText.lang(K + "mk.tip0")
                // #tr gtneverreset.beyond_the_stars.gui.conduit.mk.tip
                // # Conduit Throat Mk %s: %s through the whole element; above it is clipped
                // # zh_CN 导管喉管 Mk %s：整个组件的通过上限为 %s，超出部分将被截去
                : BTSText.lang(K + "mk.tip", MTEConduitElement.roman(mk), BTSFormat.buEu(BurstRouting.throatCap(mk))));
        // @formatter:off
        // #tr gtneverreset.beyond_the_stars.gui.conduit.mk.tip2
        // # Mk I / II / III / IV carry 24 / 384 / 6,144 / 524,288 Bu/t (2.4e14 / 3.8e15 / 6.1e16 / 5.2e18 EU/t)
        // # zh_CN Mk I / II / III / IV 可传输 24 / 384 / 6,144 / 524,288 Bu/t（2.4e14 / 3.8e15 / 6.1e16 / 5.2e18 EU/t）
        // @formatter:on
        out.add(BTSText.cat(BTSText.lit("§7"), BTSText.lang(K + "mk.tip2")));
        return out;
    }

    @Override
    protected void addStatusRows(BTSRows.Builder rows) {
        final Badge b = badgeCode();
        if (b == Badge.NOT_FORMED) {
            // #tr gtneverreset.beyond_the_stars.gui.conduit.notformed
            // # Not formed: the hologram projector shows the element
            // # zh_CN 结构未成型。使用全息投影仪查看组件结构
            rows.note(BTSRows.ICON_BAD, BTSGuiKit.BAD, BTSText.lang(K + "notformed"));
        } else if (b == Badge.OPEN) {
            openRows(rows);
        } else {
            closedRows(rows);
        }
        final String last = multiblock.lastNote();
        if (!last.isEmpty()) {
            rows.note(
                BTSRows.ICON_NONE,
                BTSGuiKit.DIM,
                BTSText.lang("gtneverreset.beyond_the_stars.gui.kit.last", last));
        }
    }

    private void openRows(BTSRows.Builder rows) {
        final MTEConduitElement<?> m = multiblock;
        final double cap = Math.max(1e-9, m.throatCap());
        final double through = m.throughBu(), clipped = m.clippedBu(), lost = m.lostBu();
        rows.bar(
            // #tr gtneverreset.beyond_the_stars.gui.conduit.through
            // # Through
            // # zh_CN 通过量
            BTSText.lang(K + "through"),
            through / cap,
            BTSText.lit(BTSFormat.buCompact(through) + " Bu/t = " + BTSFormat.euOfBu(through)),
            Grad.MAGENTA,
            null,
            // #tr gtneverreset.beyond_the_stars.gui.conduit.through.tip
            // # %s through last second, cap %s
            // # zh_CN 上一秒通过了 %s，上限为 %s
            BTSText.lang(K + "through.tip", BTSFormat.buEu(through), BTSFormat.buEuShort(cap)),
            BTSText.cat(
                BTSText.lit("§7"),
                // #tr gtneverreset.beyond_the_stars.gui.conduit.through.tip2
                // # Clipped %s, lost %s
                // # zh_CN 截去 %s，损失 %s
                BTSText.lang(K + "through.tip2", BTSFormat.buEuShort(clipped), BTSFormat.buEuShort(lost))));
        rows.stat(
            BTSText.lang("gtneverreset.beyond_the_stars.gui.kit.eut"),
            BTSText.lit(BTSFormat.euValue(through)),
            BTSText.lang("gtneverreset.beyond_the_stars.gui.kit.eut.tip"));
        if (clipped > 0.005) {
            rows.note(
                BTSRows.ICON_WARN,
                BTSGuiKit.WARN,
                // #tr gtneverreset.beyond_the_stars.gui.conduit.clipped
                // # Clipped %s (over the throat cap)
                // # zh_CN 截去 %s（超过喉管上限）
                BTSText.lang(K + "clipped", BTSFormat.buEuShort(clipped)),
                // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.conduit.clipped.tip
                // # The throat caps the whole element: fit a bigger Conduit Throat, or split the stream
                // # zh_CN 喉管限制整个组件的通过量。可换用更高等级的喉管，或将暴流分流
                // @formatter:on
                BTSText.lang(K + "clipped.tip"));
        }
        if (lost > 0.005) {
            rows.note(
                BTSRows.ICON_WARN,
                BTSGuiKit.WARN,
                // #tr gtneverreset.beyond_the_stars.gui.conduit.lost
                // # Lost %s
                // # zh_CN 损失 %s
                BTSText.lang(K + "lost", BTSFormat.buEuShort(lost)),
                // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.conduit.lost.tip
                // # A stream reached nothing out of a throat (a block in the way, nothing within 64 blocks), or came in while closed
                // # zh_CN 暴流未能到达目标（途中遇到方块或 64 格内没有目标），或在组件关闭时进入
                // @formatter:on
                BTSText.lang(K + "lost.tip"));
        }
        upkeepRow(rows);
        if (m instanceof MTEWormholeMouth) {
            final MTEWormholeMouth mouth = (MTEWormholeMouth) m;
            partnerRow(rows, mouth);
            rows.stat(
                // #tr gtneverreset.beyond_the_stars.gui.conduit.in.ring
                // # In (ring)
                // # zh_CN 环口输入
                BTSText.lang(K + "in.ring"),
                BTSText.lit(bu(m.inBu(0)) + " Bu/t §7= §f" + BTSFormat.euOfBu(m.inBu(0))),
                // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.conduit.in.ring.tip
                // # A stream enters the ring through the front face (the controller's side) and leaves the partner out of its back
                // # zh_CN 暴流从环的正面（控制器侧）进入，从配对虫洞的背面流出
                // @formatter:on
                BTSText.lang(K + "in.ring.tip"));
            // #tr gtneverreset.beyond_the_stars.gui.conduit.out.back
            // # Out
            // # zh_CN 输出
            routeRow(rows, K + "out.back", 0);
        } else if (m instanceof MTEConduitMirror) {
            rows.stat(
                // #tr gtneverreset.beyond_the_stars.gui.conduit.in.front
                // # In front
                // # zh_CN 正面输入
                BTSText.lang(K + "in.front"),
                BTSText.lit(bu(m.inBu(0)) + " Bu/t §7= §f" + BTSFormat.euOfBu(m.inBu(0))),
                // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.conduit.in.mirror.tip
                // # Bu/t in on each throat last second (1 Bu/t = 10^13 EU/t): in through either, out of the other
                // # zh_CN 各喉管上一秒的输入（1 Bu/t = 10^13 EU/t）。暴流从任一喉管进入，由另一端流出
                // @formatter:on
                BTSText.lang(K + "in.mirror.tip"));
            rows.stat(
                // #tr gtneverreset.beyond_the_stars.gui.conduit.in.side
                // # In side
                // # zh_CN 侧面输入
                BTSText.lang(K + "in.side"),
                BTSText.lit(bu(m.inBu(1)) + " Bu/t §7= §f" + BTSFormat.euOfBu(m.inBu(1))),
                BTSText.lang(K + "in.mirror.tip"));
            // #tr gtneverreset.beyond_the_stars.gui.conduit.out.side
            // # Out (side)
            // # zh_CN 侧面输出
            routeRow(rows, K + "out.side", 1);
            // #tr gtneverreset.beyond_the_stars.gui.conduit.out.front
            // # Out (front)
            // # zh_CN 正面输出
            routeRow(rows, K + "out.front", 0);
        } else if (m instanceof MTEConduitJunction) {
            junctionRows(rows, (MTEConduitJunction) m);
        }
    }

    private void partnerRow(BTSRows.Builder rows, MTEWormholeMouth mouth) {
        final String problem = mouth.partnerProblem();
        final int[] p = mouth.getPartner();
        rows.stat(
            // #tr gtneverreset.beyond_the_stars.gui.conduit.partner
            // # Partner
            // # zh_CN 配对虫洞
            BTSText.lang(K + "partner"),
            problem.isEmpty() && p != null ? BTSText.lit(p[1] + ", " + p[2] + ", " + p[3])
                // #tr gtneverreset.beyond_the_stars.gui.conduit.partner.none
                // # not paired
                // # zh_CN 未配对
                // #tr gtneverreset.beyond_the_stars.gui.conduit.partner.bad
                // # not ready
                // # zh_CN 尚未就绪
                : BTSText.lit("§c" + (p == null ? tr(K + "partner.none") : tr(K + "partner.bad"))),
            // #tr gtneverreset.beyond_the_stars.gui.conduit.partner.tip
            // # Paired with the mouth at %s
            // # zh_CN 已与位于 %s 的虫洞口配对
            problem.isEmpty() && p != null ? BTSText.lang(K + "partner.tip", MTEWormholeMouth.label(p))
                : BTSText.lit("§c" + problem),
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.conduit.partner.how
            // # Pair: right-click one mouth with a Data Stick, then the other. Both must be chunk-loaded.
            // # zh_CN 用同一根数据棒依次右击两个虫洞口进行配对。两个虫洞口的区块都必须保持加载。
            // @formatter:on
            BTSText.cat(BTSText.lit("§7"), BTSText.lang(K + "partner.how")));
    }

    private void junctionRows(BTSRows.Builder rows, MTEConduitJunction j) {
        final boolean split = j.getMode() == MTEConduitJunction.Mode.SPLIT;
        if (split) {
            final int s = j.getLastLevel();
            rows.stat(
                // #tr gtneverreset.beyond_the_stars.gui.conduit.mode
                // # Mode
                // # zh_CN 模式
                BTSText.lang(K + "mode"),
                BTSText.lit(
                    tr(
                        // #tr gtneverreset.beyond_the_stars.gui.conduit.mode.split.v
                        // # Split c %s, k %s
                        // # zh_CN 分流 c %s，k %s
                        K + "mode.split.v",
                        String.format(Locale.ROOT, "%.2f", j.getRatio()),
                        MTEConduitJunction.fmtGain(j.getGain()))),
                BTSText.lang(
                    // #tr gtneverreset.beyond_the_stars.gui.conduit.mode.split.tip
                    // # Split: c %s, k %s, s %s -> out 1's share %s; out 3 takes %s%% first
                    // # zh_CN 分流：c %s，k %s，s %s → 输出 1 的份额为 %s；输出 3 优先取走 %s%%
                    K + "mode.split.tip",
                    String.format(Locale.ROOT, "%.2f", j.getRatio()),
                    MTEConduitJunction.fmtGain(j.getGain()),
                    // #tr gtneverreset.beyond_the_stars.gui.conduit.mode.nohatch
                    // # - (no Burst Control Hatch)
                    // # zh_CN －（无射线暴控制仓）
                    s < 0 ? tr(K + "mode.nohatch") : String.valueOf(s),
                    String.format(Locale.ROOT, "%.2f", j.share()),
                    String.format(Locale.ROOT, "%.0f", 100 * j.getOut3Share())),
                // #tr gtneverreset.beyond_the_stars.gui.conduit.limit.tip
                // # Out 1 limit %s: share 1 is of at most this; the rest goes to out 2
                // # zh_CN 输出 1 上限为 %s，按最多这么多暴流计算份额，超出的部分流向输出 2
                j.getLimit() > 0 ? BTSText.lang(K + "limit.tip", BTSFormat.buEu(j.getLimit()))
                    // #tr gtneverreset.beyond_the_stars.gui.conduit.limit.none
                    // # Out 1 limit: none (share 1 of the whole stream)
                    // # zh_CN 输出 1 无上限，按全部暴流计算份额
                    : BTSText.lang(K + "limit.none"));
            rows.stat(
                // #tr gtneverreset.beyond_the_stars.gui.conduit.in.big
                // # In (big)
                // # zh_CN 大喉管输入
                BTSText.lang(K + "in.big"),
                BTSText.lit(bu(j.inBu(0)) + " Bu/t §7= §f" + BTSFormat.euOfBu(j.inBu(0))),
                BTSText.lit(BTSFormat.buEu(j.inBu(0))));
            // #tr gtneverreset.beyond_the_stars.gui.conduit.out.1
            // # Out 1
            // # zh_CN 输出 1
            routeRow(rows, K + "out.1", 1);
            // #tr gtneverreset.beyond_the_stars.gui.conduit.out.2
            // # Out 2
            // # zh_CN 输出 2
            routeRow(rows, K + "out.2", 2);
            // #tr gtneverreset.beyond_the_stars.gui.conduit.out.3
            // # Out 3
            // # zh_CN 输出 3
            routeRow(rows, K + "out.3", 3);
        } else {
            rows.stat(
                BTSText.lang(K + "mode"),
                // #tr gtneverreset.beyond_the_stars.gui.conduit.mode.combine
                // # Combine
                // # zh_CN 合流
                BTSText.lang(K + "mode.combine"),
                BTSText.lang(
                // @formatter:off
                    // #tr gtneverreset.beyond_the_stars.gui.conduit.mode.combine.tip
                    // # Combine: in %s + %s + %s through the small throats, the sum out of the big one, capped by the throat
                    // # zh_CN 合流：小喉管输入 %s + %s + %s，汇总后从大喉管输出，受喉管上限限制
                    // @formatter:on
                    K + "mode.combine.tip",
                    BTSFormat.buEuShort(j.inBu(1)),
                    BTSFormat.buEuShort(j.inBu(2)),
                    BTSFormat.buEuShort(j.inBu(3))));
            final double small = j.inBu(1) + j.inBu(2) + j.inBu(3);
            rows.stat(
                // #tr gtneverreset.beyond_the_stars.gui.conduit.in.small
                // # In (small)
                // # zh_CN 小喉管输入
                BTSText.lang(K + "in.small"),
                BTSText.lit(bu(j.inBu(1)) + " + " + bu(j.inBu(2)) + " + " + bu(j.inBu(3))),
                BTSText.lit(BTSFormat.buEu(small)));
            rows.stat(
                BTSText.lang("gtneverreset.beyond_the_stars.gui.kit.eut"),
                BTSText.lit(BTSFormat.euValue(small)),
                BTSText.lang("gtneverreset.beyond_the_stars.gui.kit.eut.tip"));
            // #tr gtneverreset.beyond_the_stars.gui.conduit.out.big
            // # Out (big)
            // # zh_CN 大喉管输出
            routeRow(rows, K + "out.big", 0);
        }
    }

    /** An out-throat: its Bu/t and what the ray reaches (aqua), or where it is blocked (red). */
    private void routeRow(BTSRows.Builder rows, String labelKey, int out) {
        final ConduitNet.Route r = multiblock.lastRoute(out);
        final double flowBu = multiblock.outBu(out);
        final String flow = bu(flowBu) + " §7(" + BTSFormat.euOfBu(flowBu) + ")§f";
        final String where;
        final String tip;
        if (r == null) {
            // #tr gtneverreset.beyond_the_stars.gui.conduit.route.none
            // # no stream yet
            // # zh_CN 尚无暴流
            where = "§8" + tr(K + "route.none");
            // #tr gtneverreset.beyond_the_stars.gui.conduit.route.none.tip
            // # Not traced yet: no stream has left this throat
            // # zh_CN 该喉管尚未发出暴流，未追踪路径
            tip = tr(K + "route.none.tip");
        } else if (r.kind == ConduitNet.Kind.ELEMENT || r.kind == ConduitNet.Kind.RECEPTOR) {
            // "Conduit Mirror at 20265, 62, 133 (dim 0)" reads "Conduit Mirror": the place is in the tooltip
            final int at = r.label.indexOf(" at ");
            where = "§b" + (at > 0 ? r.label.substring(0, at) : r.label);
            tip = r.describe();
        } else {
            // #tr gtneverreset.beyond_the_stars.gui.conduit.route.blocked
            // # blocked
            // # zh_CN 阻塞
            // #tr gtneverreset.beyond_the_stars.gui.conduit.route.lost
            // # lost
            // # zh_CN 丢失
            where = "§c" + tr(r.kind == ConduitNet.Kind.BLOCKED ? K + "route.blocked" : K + "route.lost");
            tip = r.describe();
        }
        rows.stat(
            BTSText.lang(labelKey),
            BTSText.lit("§f" + flow + " " + where),
            BTSText.lit(BTSFormat.buEu(flowBu) + " -> " + tip));
    }

    private void upkeepRow(BTSRows.Builder rows) {
        final MTEConduitElement<?> m = multiblock;
        final String line = m.getFuelLine();
        final boolean shortFuel = line.isEmpty() || line.endsWith("SHORT");
        final String v = line.isEmpty() ? "-" : line.replace(" - SHORT", "");
        rows.stat(
            // #tr gtneverreset.beyond_the_stars.gui.conduit.upkeep
            // # Upkeep
            // # zh_CN 维持燃料
            BTSText.lang(K + "upkeep"),
            // #tr gtneverreset.beyond_the_stars.gui.conduit.upkeep.short
            // # SHORT
            // # zh_CN 供给不足
            BTSText.lit(shortFuel ? "§c" + tr(K + "upkeep.short") : "§a" + v),
            // #tr gtneverreset.beyond_the_stars.gui.conduit.upkeep.tip
            // # Fuel %s: %s
            // # zh_CN 燃料 %s：%s
            BTSText.lang(K + "upkeep.tip", fuelName(m.getFuelMode()), v),
            BTSText.cat(
                BTSText.lit("§7"),
                BTSText.lang(
                    // #tr gtneverreset.beyond_the_stars.gui.conduit.upkeep.used
                    // # %s fuel hatches; used %s L SpaceTime, %s L Ergomatter
                    // # zh_CN %s 个燃料输入仓；消耗了 %s L 时空和 %s L 能质
                    K + "upkeep.used",
                    m.fuelHatchCount(),
                    String.format(Locale.ROOT, "%,d", m.getLitresSpaceTime()),
                    String.format(Locale.ROOT, "%,d", m.getLitresErgomatter()))));
    }

    /** §5.5 Closed: what opening needs. */
    private void closedRows(BTSRows.Builder rows) {
        final MTEConduitElement<?> m = multiblock;
        // #tr gtneverreset.beyond_the_stars.gui.conduit.sec.open
        // # Opens after %s s of full upkeep
        // # zh_CN 持续足量供应 %s 秒后开启
        rows.section(BTSText.lang(K + "sec.open", BurstRouting.REOPEN_SECONDS), "");
        final BTSChecklist c = new BTSChecklist();
        final int mk = m.throatMk();
        c.add(
            mk > 0,
            // #tr gtneverreset.beyond_the_stars.gui.conduit.chk.throat
            // # Conduit Throat
            // # zh_CN 导管喉管
            BTSText.lang(K + "chk.throat"),
            // #tr gtneverreset.beyond_the_stars.gui.conduit.chk.empty
            // # empty
            // # zh_CN 空
            mk > 0 ? BTSText.lang(K + "mk", MTEConduitElement.roman(mk)) : BTSText.lang(K + "chk.empty"),
            -1,
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.conduit.chk.throat.tip
            // # A Conduit Throat in the controller slot sets the cap (Mk I / II / III / IV: 24 / 384 / 6,144 / 524,288 Bu/t, 2.4e14 / 3.8e15 / 6.1e16 / 5.2e18 EU/t) and the upkeep
            // # zh_CN 控制器槽中的导管喉管决定维持燃料与上限（Mk I / II / III / IV：24 / 384 / 6,144 / 524,288 Bu/t，2.4e14 / 3.8e15 / 6.1e16 / 5.2e18 EU/t）
            // @formatter:on
            BTSText.lang(K + "chk.throat.tip"));
        final int hatches = m.fuelHatchCount();
        c.add(
            hatches > 0,
            // #tr gtneverreset.beyond_the_stars.gui.conduit.chk.hatch
            // # Throat fuel hatch
            // # zh_CN 喉管燃料输入仓
            BTSText.lang(K + "chk.hatch"),
            BTSText.lit(String.valueOf(hatches)),
            -1,
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.conduit.chk.hatch.tip
            // # Input Hatches with the fuel: Molten SpaceTime 4 / 16 / 64 L/s, or Ergomatter 0.25 / 1 / 4 L/s (from Eye T7)
            // # zh_CN 输入仓提供熔融时空 4 / 16 / 64 L/s，或能质 0.25 / 1 / 4 L/s（来自 T7 和谐之眼）
            // @formatter:on
            BTSText.lang(K + "chk.hatch.tip"));
        final String line = m.getFuelLine();
        final boolean paying = mk > 0 && !line.isEmpty() && !line.endsWith("SHORT");
        final int r = m.getReopen();
        c.add(
            paying ? BTSChecklist.State.WARN : BTSChecklist.State.BAD,
            // #tr gtneverreset.beyond_the_stars.gui.conduit.chk.upkeep
            // # Upkeep paid
            // # zh_CN 燃料供给充足
            BTSText.lang(K + "chk.upkeep"),
            BTSText.lit(r + " / " + BurstRouting.REOPEN_SECONDS + " s"),
            r / (float) BurstRouting.REOPEN_SECONDS,
            // #tr gtneverreset.beyond_the_stars.gui.conduit.chk.upkeep.tip
            // # Fuel choice %s; a short second closes the element and restarts the count
            // # zh_CN 燃料选择 %s；任意一秒供给不足时，组件关闭并重新计时
            BTSText.lang(K + "chk.upkeep.tip", fuelName(m.getFuelMode())),
            line.isEmpty() ? "" : BTSText.lit("§7" + line));
        rows.checks(c);
        if (m instanceof MTEWormholeMouth) partnerRow(rows, (MTEWormholeMouth) m);
    }

    @Override
    protected void addInfoRows(BTSRows.Builder rows) {
        final MTEConduitElement<?> m = multiblock;
        // @formatter:off
        // #tr gtneverreset.beyond_the_stars.gui.conduit.info.mouth
        // # §eWORMHOLE §7Two mouths are one wormhole: a stream entering one ring through its front face leaves the partner out of its back, at any distance, even in another dimension. Pair them with a Data Stick. On a quasar's jet port: the ring's front-face centre on the port cell, facing the quasar.
        // # zh_CN §e虫洞 §7将两个虫洞口配对即可组成一个虫洞。暴流从一端环口正面进入，从另一端背面流出，可跨任意距离及维度。使用数据棒配对。对接类星体时，须将环的正面中心对准喷口格，并让正面朝向类星体。
        // @formatter:on
        if (m instanceof MTEWormholeMouth) rows.para(BTSText.lang(K + "info.mouth"), BTSGuiKit.VALUE);
        // @formatter:off
        // #tr gtneverreset.beyond_the_stars.gui.conduit.info.mirror
        // # §eMIRROR §7Turns a stream through 90 degrees: in through the front throat, out of the side one (or the other way round). Its facing picks the plane.
        // # zh_CN §e反射镜 §7让暴流转向 90 度。暴流可由正面喉管进入、侧面流出，也可反向通过。方块朝向决定转弯所在平面。
        // @formatter:on
        else if (m instanceof MTEConduitMirror) rows.para(BTSText.lang(K + "info.mirror"), BTSGuiKit.VALUE);
        // @formatter:off
        // #tr gtneverreset.beyond_the_stars.gui.conduit.info.junction
        // # §eJUNCTION §7Split: the big throat in; out 3 takes its fixed share first, out 1 and out 2 share the rest by c + k x (s/15 - 0.5), s from its Burst Control Hatch. Combine: three in, the sum out of the big throat.
        // # zh_CN §e交汇器 §7分流时从大喉管进入，输出 3 优先取固定份额，输出 1 与输出 2 按 c + k × (s/15 − 0.5) 分享剩余暴流，s
        // @formatter:on
        // 来自射线暴控制仓。合流时三个入口的暴流汇总后从大喉管流出。
        else if (m instanceof MTEConduitJunction) rows.para(BTSText.lang(K + "info.junction"), BTSGuiKit.VALUE);
        for (String k : new String[] { "throats", "upkeep", "rays", "auto" }) {
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.conduit.info.throats
            // # §eTHROATS §7A Conduit Throat in the controller: Mk I / II / III / IV carry 24 / 384 / 6,144 / 524,288 Bu/t (2.4e14 / 3.8e15 / 6.1e16 / 5.2e18 EU/t) through the whole element; the excess is clipped, never damage.
            // # zh_CN §e喉管 §7控制器槽中的 Mk I / II / III / IV 导管喉管决定整个组件可通过 24 / 384 / 6,144 / 524,288 Bu/t（2.4e14 / 3.8e15 / 6.1e16 / 5.2e18 EU/t）。超出上限的暴流被截去，不会造成损坏。
            // #tr gtneverreset.beyond_the_stars.gui.conduit.info.upkeep
            // # §eUPKEEP §7One unit an element: Molten SpaceTime 4 / 16 / 64 L/s, or Ergomatter 0.25 / 1 / 4 L/s after Eye T7 (the fuel button: Auto / SpaceTime / Ergomatter). Short upkeep closes it; it reopens after 10 s of full upkeep.
            // # zh_CN §e维持燃料 §7每个组件消耗一份燃料：熔融时空 4 / 16 / 64 L/s，或从 T7 和谐之眼开始使用能质 0.25 / 1 / 4
            // @formatter:on
            // L/s。燃料按钮可选择自动、时空或能质。供给不足会使其关闭，连续足量供给 10 秒后重新开启。
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.conduit.info.rays
            // # §eRAYS §7A stream leaves a throat in a straight line and must reach the next throat or a GRB Receptor Port through up to 64 blocks of air. The Out rows name the target, or where it is blocked.
            // # zh_CN §e暴流路径 §7暴流沿直线离开喉管，须在至多 64 格空气的路径内抵达下一个喉管或伽马射线暴接收端口。输出栏显示目标或被阻挡的位置。
            // #tr gtneverreset.beyond_the_stars.gui.conduit.info.auto
            // # §eAUTOMATE §7OpenComputers: bts_mouth, bts_mirror, bts_junction (getLink, getThroat, getUpkeep, isOpen; the Junction's split). Keep every element chunk-loaded.
            // # zh_CN §e自动化 §7OpenComputers 组件为 bts_mouth、bts_mirror、bts_junction，支持 getLink、getThroat、getUpkeep、isOpen 以及交汇器的分流控制。所有组件的区块都要保持加载。
            // @formatter:on
            rows.para(BTSText.lang(K + "info." + k), BTSGuiKit.VALUE);
        }
    }

    @Override
    protected boolean isPowerSwitchDisabled() {
        return true;
    }

    @Override
    protected String powerSwitchDisabledKey() {
        // #tr gtneverreset.beyond_the_stars.gui.conduit.switch
        // # The power switch does nothing here: an element is open while its upkeep is paid
        // # zh_CN 电源开关在此无效。维持燃料充足时组件开启
        return K + "switch";
    }

    @Override
    protected boolean shouldDisplayVoidExcess() {
        return false;
    }

    @Override
    protected boolean shouldDisplayInputSeparation() {
        return false;
    }

    @Override
    protected boolean shouldDisplayBatchMode() {
        return false;
    }

    @Override
    protected boolean shouldDisplayRecipeLock() {
        return false;
    }

    /** Right, on screen left to right: [Junction panel (Junction only)] [fuel cycle] [i] (the row is reversed). */
    @Override
    protected void addRightButtons(Flow row, ModularPanel parent, PanelSyncManager syncManager) {
        final IntSyncValue fuel = syncManager.findSyncHandler("cFuel", IntSyncValue.class);
        row.child(
            new ButtonWidget<>().size(18, 18)
                .marginLeft(2)
                .overlay(GTGuiTextures.OVERLAY_BUTTON_CYCLIC)
                .onMousePressed(b -> {
                    fuel.setIntValue(
                        Math.floorMod(
                            fuel.getIntValue() + (b == 1 ? -1 : 1),
                            MTEConduitElement.FuelMode.VALUES.length));
                    return true;
                })
                .tooltipDynamic(t -> {
                    // #tr gtneverreset.beyond_the_stars.gui.conduit.fuel.tip
                    // # Throat fuel: %s (click: next, right-click: previous)
                    // # zh_CN 喉管燃料：%s（左击下一项，右击上一项）
                    t.addLine(tr(K + "fuel.tip", fuelName(FuelMode.of(fuel.getIntValue()))));
                    for (FuelMode f : FuelMode.VALUES) {
                        t.addLine(EnumChatFormatting.GRAY + fuelName(f) + ": " + fuelHelp(f));
                    }
                    // #tr gtneverreset.beyond_the_stars.gui.conduit.fuel.tip2
                    // # The Upkeep row shows the choice and the litres a second.
                    // # zh_CN 维持燃料一栏显示所选燃料和每秒用量。
                    t.addLine(EnumChatFormatting.GRAY + tr(K + "fuel.tip2"));
                })
                .tooltipAutoUpdate(true)
                .tooltipShowUpTimer(TOOLTIP_DELAY));
        if (!(multiblock instanceof MTEConduitJunction)) return;
        final IPanelHandler panel = syncManager
            .syncedPanel("jSplitPanel", true, (sub, handler) -> buildJunctionPanel(syncManager, parent));
        row.child(
            // #tr gtneverreset.beyond_the_stars.gui.conduit.button.junction
            // # Split / combine: mode, ratio c, gain k, out 3 share, out 1 limit
            // # zh_CN 分流 / 合流：模式、比例 c、增益 k、输出 3 份额、输出 1 上限
            BTSGuiKit.panelButton(GTGuiTextures.OVERLAY_BUTTON_EDIT_PARAMETERS_ENABLED, panel, K + "button.junction"));
    }

    private static IWidget keyValue(Supplier<String> label, Supplier<String> value, int width) {
        return Flow.row()
            .width(width)
            .height(9)
            .mainAxisAlignment(Alignment.MainAxis.SPACE_BETWEEN)
            .child(
                IKey.dynamic(label::get)
                    .color(BTSGuiKit.PANEL_TEXT)
                    .asWidget())
            .child(
                IKey.dynamic(value::get)
                    .color(BTSGuiKit.PANEL_TEXT)
                    .asWidget());
    }

    private static ScrollingTextWidget panelLine(Supplier<String> text, int width) {
        return new ScrollingTextWidget(IKey.dynamic(text::get)).width(width)
            .height(9)
            .color(BTSGuiKit.PANEL_TEXT)
            .shadow(false);
    }

    private static TextWidget<?> panelPara(Supplier<String> text, int width, int lines) {
        return IKey.dynamic(text::get)
            .color(BTSGuiKit.PANEL_TEXT)
            .asWidget()
            .textAlign(Alignment.TopLeft)
            .size(width, 9 * lines);
    }

    private static final IDrawable SLIDER_TRACK = (context, x, y, width, height, theme) -> {
        GuiDraw.drawRect(x, y, width, height, 0xFF373737);
        GuiDraw.drawRect(x + 1, y + 1, width - 2, height - 2, 0xFF8B8B8B);
    };

    private ModularPanel buildJunctionPanel(PanelSyncManager main, ModularPanel parent) {
        final IntSyncValue mode = main.findSyncHandler("jMode", IntSyncValue.class);
        final DoubleSyncValue ratio = main.findSyncHandler("jRatio", DoubleSyncValue.class);
        final IntSyncValue gain = main.findSyncHandler("jGain", IntSyncValue.class);
        final DoubleSyncValue out3 = main.findSyncHandler("jOut3", DoubleSyncValue.class);
        final DoubleSyncValue limit = main.findSyncHandler("jLimit", DoubleSyncValue.class);
        final int w = PANEL_W - 8;
        final Flow column = Flow.column()
            .full()
            .padding(4)
            .childPadding(3)
            .crossAxisAlignment(Alignment.CrossAxis.START)
            .child(
                // #tr gtneverreset.beyond_the_stars.gui.conduit.panel.title
                // # Junction
                // # zh_CN 导管交汇器
                IKey.lang(K + "panel.title")
                    .color(BTSGuiKit.PANEL_TEXT)
                    .asWidget()
                    .style(EnumChatFormatting.BOLD)
                    .width(w)
                    .textAlign(Alignment.Center))
            .child(
                Flow.row()
                    .width(w)
                    .height(14)
                    .childPadding(3)
                    .crossAxisAlignment(Alignment.CrossAxis.CENTER)
                    .child(
                        new ButtonWidget<>().size(14, 14)
                            .overlay(GTGuiTextures.OVERLAY_BUTTON_CYCLIC)
                            .onMousePressed(b -> {
                                mode.setIntValue(1 - Math.floorMod(mode.getIntValue(), 2));
                                return true;
                            })
                            .tooltip(
                                // #tr gtneverreset.beyond_the_stars.gui.conduit.panel.mode.tip1
                                // # Split: in through the big throat, out of the three small ones.
                                // # zh_CN 分流：从大喉管进入，由三个小喉管流出。
                                t -> t.addLine(tr(K + "panel.mode.tip1"))
                                // @formatter:off
                                    // #tr gtneverreset.beyond_the_stars.gui.conduit.panel.mode.tip2
                                    // # Combine: in through the small throats, the sum out of the big one.
                                    // # zh_CN 合流：从各小喉管进入，汇总后从大喉管流出。
                                    // @formatter:on
                                    .addLine(tr(K + "panel.mode.tip2")))
                            .tooltipShowUpTimer(TOOLTIP_DELAY))
                    .child(
                        panelLine(
                            () -> tr(
                                // #tr gtneverreset.beyond_the_stars.gui.conduit.panel.mode
                                // # Mode: %s
                                // # zh_CN 模式：%s
                                K + "panel.mode",
                                // #tr gtneverreset.beyond_the_stars.gui.conduit.panel.split
                                // # Split
                                // # zh_CN 分流
                                // #tr gtneverreset.beyond_the_stars.gui.conduit.panel.combine
                                // # Combine
                                // # zh_CN 合流
                                tr(mode.getIntValue() == 0 ? K + "panel.split" : K + "panel.combine")),
                            w - 17)))
            .child(
                keyValue(
                    // #tr gtneverreset.beyond_the_stars.gui.conduit.panel.ratio
                    // # Ratio c (share 1)
                    // # zh_CN 比例 c（输出 1 的份额）
                    () -> tr(K + "panel.ratio"),
                    () -> String.format(Locale.ROOT, "%.2f", ratio.getDoubleValue()),
                    w))
            .child(
                new SliderWidget().bounds(0, 1)
                    .value(new DoubleValue.Dynamic(ratio::getDoubleValue, v -> {
                        final double c = Math.round(v * 100) / 100.0;
                        if (c != ratio.getDoubleValue()) ratio.setDoubleValue(c);
                    }))
                    .background(SLIDER_TRACK)
                    .size(w, 10))
            .child(
                Flow.row()
                    .width(w)
                    .height(14)
                    .childPadding(3)
                    .crossAxisAlignment(Alignment.CrossAxis.CENTER)
                    .child(
                        new ButtonWidget<>().size(14, 14)
                            .overlay(GTGuiTextures.OVERLAY_BUTTON_CYCLIC)
                            .onMousePressed(b -> {
                                gain.setIntValue(Math.floorMod(gain.getIntValue() + 1, BurstRouting.GAINS.length));
                                return true;
                            })
                            .tooltip(
                                // #tr gtneverreset.beyond_the_stars.gui.conduit.panel.gain.tip1
                                // # Gain k: share 1 = c + k x (s/15 - 0.5)
                                // # zh_CN 增益 k：份额 1 = c + k × (s/15 − 0.5)
                                t -> t.addLine(tr(K + "panel.gain.tip1"))
                                    // #tr gtneverreset.beyond_the_stars.gui.conduit.panel.gain.tip2
                                    // # s: the Burst Control Hatch's redstone.
                                    // # zh_CN s 为射线暴控制仓读取的红石信号强度。
                                    .addLine(EnumChatFormatting.GRAY + tr(K + "panel.gain.tip2"))
                                    // #tr gtneverreset.beyond_the_stars.gui.conduit.panel.gain.tip3
                                    // # k 0 ignores redstone.
                                    // # zh_CN k 为 0 时忽略红石信号。
                                    .addLine(EnumChatFormatting.GRAY + tr(K + "panel.gain.tip3")))
                            .tooltipShowUpTimer(TOOLTIP_DELAY))
                    .child(
                        panelLine(
                            () -> tr(
                                // #tr gtneverreset.beyond_the_stars.gui.conduit.panel.gain
                                // # Gain k: %s
                                // # zh_CN 增益 k：%s
                                K + "panel.gain",
                                MTEConduitJunction.fmtGain(
                                    BurstRouting.GAINS[Math.floorMod(gain.getIntValue(), BurstRouting.GAINS.length)])),
                            w - 17)))
            .child(
                keyValue(
                    // #tr gtneverreset.beyond_the_stars.gui.conduit.panel.out3
                    // # Out 3 takes first
                    // # zh_CN 输出 3 的优先份额
                    () -> tr(K + "panel.out3"),
                    () -> String.format(Locale.ROOT, "%.0f %%", 100 * out3.getDoubleValue()),
                    w))
            .child(
                new SliderWidget().bounds(0, 1)
                    .value(new DoubleValue.Dynamic(out3::getDoubleValue, v -> {
                        final double c = Math.round(v * 100) / 100.0;
                        if (c != out3.getDoubleValue()) out3.setDoubleValue(c);
                    }))
                    .background(SLIDER_TRACK)
                    .size(w, 10))
            .child(
                // P4-88: out 1's limit, Bu/t (0 = none); the Eye's J1 takes 7.5 per parallel
                Flow.row()
                    .width(w)
                    .height(12)
                    .childPadding(3)
                    .crossAxisAlignment(Alignment.CrossAxis.CENTER)
                    // #tr gtneverreset.beyond_the_stars.gui.conduit.panel.limit
                    // # Out 1 limit, Bu/t
                    // # zh_CN 输出 1 上限（Bu/t）
                    .child(panelLine(() -> tr(K + "panel.limit"), w - 63))
                    .child(
                        new TextFieldWidget().numbersDouble(v -> Math.max(0, Math.min(MAX_LIMIT, v)))
                            .value(new DoubleValue.Dynamic(limit::getDoubleValue, v -> {
                                final double l = Math.max(0, Math.min(MAX_LIMIT, v));
                                if (l != limit.getDoubleValue()) limit.setDoubleValue(l);
                            }))
                            .setTextAlignment(Alignment.Center)
                            .size(60, 12)
                            .tooltip(
                            // @formatter:off
                                // #tr gtneverreset.beyond_the_stars.gui.conduit.panel.limit.tip1
                                // # Out 1 limit (0 = none): share 1 is taken of at most this many Bu/t; the rest goes to out 2.
                                // # zh_CN 设定输出 1 的分配基数上限（0 为不限）。超出该上限的部分流向输出 2。
                                // @formatter:on
                                t -> t.addLine(tr(K + "panel.limit.tip1"))
                                // @formatter:off
                                    // #tr gtneverreset.beyond_the_stars.gui.conduit.panel.limit.tip2
                                    // # A loop on out 1 then steers the same few Bu/t however big the quasar grows.
                                    // # zh_CN 输出 1 上的回路可据此稳定分配少量暴流，类星体长大后也不会改变上限。
                                    // @formatter:on
                                    .addLine(EnumChatFormatting.GRAY + tr(K + "panel.limit.tip2"))
                                    // @formatter:off
                                    // #tr gtneverreset.beyond_the_stars.gui.conduit.panel.limit.tip3
                                    // # The Eye's J1 (the standard rig): 7.5 Bu/t (7.5e13 EU/t) per parallel, x its time dial.
                                    // # zh_CN 和谐之眼的 J1 标准接法：每并行需 7.5 Bu/t（7.5e13 EU/t），再乘以时间倍率。
                                    // @formatter:on
                                    .addLine(EnumChatFormatting.GRAY + tr(K + "panel.limit.tip3")))
                            .tooltipShowUpTimer(TOOLTIP_DELAY)))
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.conduit.panel.hint
            // # Out 3 is the fixed tap (e.g. 10% to a Kerr). Two Directive bits as 15 / 8 / 0 on the hatch: an all-binary rig.
            // # zh_CN 输出 3 是固定分流，例如向克尔引擎供给 10%。将两个指令位接入控制仓，输出红石强度 15 / 8 / 0，即可用开关量控制。
            // @formatter:on
            .child(panelPara(() -> EnumChatFormatting.DARK_GRAY + tr(K + "panel.hint"), w, 4));
        return new ModularPanel("jSplitPanel").relative(parent)
            .leftRel(1)
            .topRel(0)
            .size(PANEL_W, PANEL_H)
            .child(column);
    }
}
