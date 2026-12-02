package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import static com.xyp.gtneverreset.common.gui.modularui.BTSFormat.exact;
import static com.xyp.gtneverreset.common.gui.modularui.BTSFormat.f2;
import static com.xyp.gtneverreset.common.machine.multiblock.NuclearPlantController.MELTDOWN_HEAT;
import static com.xyp.gtneverreset.common.machine.multiblock.NuclearPlantController.RPM_REDLINE;
import static com.xyp.gtneverreset.common.machine.multiblock.NuclearPlantController.SCRAM_HEAT;
import static net.minecraft.util.StatCollector.translateToLocal;
import static net.minecraft.util.StatCollector.translateToLocalFormatted;

import net.minecraft.util.EnumChatFormatting;

import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSWaterGrade;
import com.xyp.gtneverreset.common.gui.modularui.BTSText;

/** Readouts shared by the plant console, both control blocks and the scanner. */
public final class NuclearPlantReadout {

    private NuclearPlantReadout() {}

    public static String tierLine(int tier, int edge, int rodsN, boolean circuitOverride) {
        // #tr gtneverreset.nuclear.readout.tier
        // # Tier %s · %sx%s octagon · rods %s/24
        // # zh_CN %s 级 · %s×%s 八边形 · 燃料棒 %s/24
        final String line = translateToLocalFormatted("gtneverreset.nuclear.readout.tier", tier, edge, edge, rodsN);
        if (!circuitOverride) return line;

        // #tr gtneverreset.nuclear.readout.circuit_override
        // # (Programmed Circuit - remove it to use the field)
        // # zh_CN （取下编程电路后可使用输入框）
        return line + " "
            + colored(EnumChatFormatting.YELLOW, translateToLocal("gtneverreset.nuclear.readout.circuit_override"));
    }

    public static String towerLine(String modules) {
        // #tr gtneverreset.nuclear.readout.towers
        // # Cooling towers: %s
        // # zh_CN 冷却塔：%s
        return translateToLocalFormatted("gtneverreset.nuclear.readout.towers", BTSText.resolve(modules));
    }

    public static String moduleLine(String modules) {
        // #tr gtneverreset.nuclear.readout.modules
        // # Plant modules: %s
        // # zh_CN 园区模块：%s
        return translateToLocalFormatted("gtneverreset.nuclear.readout.modules", BTSText.resolve(modules));
    }

    public static String towerSummary(int towers, String frontFault, String backFault) {
        // #tr gtneverreset.nuclear.readout.tower_count
        // # Cooling Tower x%s
        // # zh_CN 冷却塔 ×%s
        // #tr gtneverreset.nuclear.readout.tower_none
        // # no cooling towers
        // # zh_CN 未建成冷却塔
        final String summary = towers == 0 ? BTSText.lang("gtneverreset.nuclear.readout.tower_none")
            : BTSText.lang("gtneverreset.nuclear.readout.tower_count", towers);
        // #tr gtneverreset.nuclear.readout.front_tower_fault
        // # | front-left tower NOT FORMED: %s
        // # zh_CN | 左前方冷却塔未成型：%s
        // #tr gtneverreset.nuclear.readout.back_tower_fault
        // # | back-left tower NOT FORMED: %s
        // # zh_CN | 左后方冷却塔未成型：%s
        return BTSText.cat(
            summary,
            towerFault("gtneverreset.nuclear.readout.front_tower_fault", frontFault),
            towerFault("gtneverreset.nuclear.readout.back_tower_fault", backFault));
    }

    public static String moduleSummary(boolean ventBuilt, boolean switchyardBuilt, boolean derrickBuilt,
        boolean annexBuilt, String ventFault, String switchyardFault, String derrickFault, String annexFault) {
        // #tr gtneverreset.nuclear.readout.module_vent
        // # Vent Stack
        // # zh_CN 排风塔
        final String vent = "gtneverreset.nuclear.readout.module_vent";
        // #tr gtneverreset.nuclear.readout.module_switchyard
        // # Switchyard
        // # zh_CN 开关场
        final String switchyard = "gtneverreset.nuclear.readout.module_switchyard";
        // #tr gtneverreset.nuclear.readout.module_derrick
        // # Derrick
        // # zh_CN 开采井架
        final String derrick = "gtneverreset.nuclear.readout.module_derrick";
        // #tr gtneverreset.nuclear.readout.module_annex
        // # Annex
        // # zh_CN 浓缩附楼
        final String annex = "gtneverreset.nuclear.readout.module_annex";
        return BTSText.cat(
            moduleStatus(vent, ventBuilt),
            " · ",
            moduleStatus(switchyard, switchyardBuilt),
            " · ",
            moduleStatus(derrick, derrickBuilt),
            " · ",
            moduleStatus(annex, annexBuilt),
            moduleFault(vent, ventFault),
            moduleFault(switchyard, switchyardFault),
            moduleFault(derrick, derrickFault),
            moduleFault(annex, annexFault));
    }

    private static String towerFault(String key, String fault) {
        if (fault.isEmpty()) return "";
        return BTSText
            .cat(" " + EnumChatFormatting.YELLOW, BTSText.lang(key, fault), EnumChatFormatting.RESET.toString());
    }

    private static String moduleStatus(String key, boolean built) {
        // #tr gtneverreset.nuclear.readout.module_missing
        // # no %s
        // # zh_CN 未建成%s
        final String status = built ? BTSText.lang(key)
            : BTSText.lang("gtneverreset.nuclear.readout.module_missing", BTSText.key(key));
        return BTSText.cat(
            (built ? EnumChatFormatting.GREEN : EnumChatFormatting.GRAY).toString(),
            status,
            EnumChatFormatting.RESET.toString());
    }

    private static String moduleFault(String key, String fault) {
        if (fault.isEmpty()) return "";
        // #tr gtneverreset.nuclear.readout.module_fault
        // # | %s NOT FORMED: %s
        // # zh_CN | %s未成型：%s
        return BTSText.cat(
            " " + EnumChatFormatting.YELLOW,
            BTSText.lang("gtneverreset.nuclear.readout.module_fault", BTSText.key(key), fault),
            EnumChatFormatting.RESET.toString());
    }

    public static String supplyLine(boolean siloBuilt, int rodsQueued, int pillarGaps, int propellantLitres,
        int coolantLitres) {
        if (!siloBuilt) {
            // @formatter:off
            // #tr gtneverreset.nuclear.readout.no_silo
            // # No Reactor Silo yet - its front face holds the Rod Input Bus, feedwater and output sockets
            // # zh_CN 反应堆竖井尚未建成，燃料棒输入总线、给水仓和输出口位于竖井正面
            // @formatter:on
            return colored(EnumChatFormatting.RED, translateToLocal("gtneverreset.nuclear.readout.no_silo"));
        }
        final EnumChatFormatting rodColor = pillarGaps == 0 ? EnumChatFormatting.GREEN
            : rodsQueued > 0 ? EnumChatFormatting.YELLOW : EnumChatFormatting.RED;
        // #tr gtneverreset.nuclear.readout.rod_queue
        // # %s rods queued -> %s pillar gaps
        // # zh_CN 待装填燃料棒 %s 根 → 燃料柱空位 %s 格
        final String queue = translateToLocalFormatted(
            "gtneverreset.nuclear.readout.rod_queue",
            exact(rodsQueued),
            exact(pillarGaps));
        // #tr gtneverreset.nuclear.readout.supply
        // # Supply · %s · propellant %s L · coolant %s L
        // # zh_CN 供料 · %s · 推进剂 %s L · 冷却液 %s L
        return translateToLocalFormatted(
            "gtneverreset.nuclear.readout.supply",
            colored(rodColor, queue),
            exact(propellantLitres),
            exact(coolantLitres));
    }

    public static String heatLine(int heat, int decaySeconds, int radiationSeconds, boolean ventStack) {
        final EnumChatFormatting color = heat >= SCRAM_HEAT ? EnumChatFormatting.RED
            : heat >= SCRAM_HEAT / 2 ? EnumChatFormatting.YELLOW : EnumChatFormatting.GREEN;
        // #tr gtneverreset.nuclear.readout.heat_gauge
        // # Heat %s/%s
        // # zh_CN 热量 %s/%s
        final String gauge = translateToLocalFormatted(
            "gtneverreset.nuclear.readout.heat_gauge",
            exact(heat),
            exact(MELTDOWN_HEAT));
        // #tr gtneverreset.nuclear.readout.none
        // # none
        // # zh_CN 无
        final String decay = decaySeconds > 0 ? colored(EnumChatFormatting.GOLD, seconds(decaySeconds))
            : translateToLocal("gtneverreset.nuclear.readout.none");
        // #tr gtneverreset.nuclear.readout.radiation_clear
        // # clear
        // # zh_CN 已消散
        final String radiation = radiationSeconds > 0 ? colored(EnumChatFormatting.RED, seconds(radiationSeconds))
            : translateToLocal("gtneverreset.nuclear.readout.radiation_clear");
        // #tr gtneverreset.nuclear.readout.heat
        // # %s (SCRAM %s) · decay %s · radiation %s
        // # zh_CN %s（紧急停堆 %s）· 衰变 %s · 辐射 %s
        final String line = translateToLocalFormatted(
            "gtneverreset.nuclear.readout.heat",
            colored(color, gauge),
            exact(SCRAM_HEAT),
            decay,
            radiation);
        // #tr gtneverreset.nuclear.readout.vent_bonus
        // # · Vent Stack: windows halved
        // # zh_CN · 排风塔：持续时间减半
        return ventStack
            ? line + " "
                + colored(EnumChatFormatting.GREEN, translateToLocal("gtneverreset.nuclear.readout.vent_bonus"))
            : line;
    }

    public static String spineLine(boolean built, String pattern, int housings, int speedMilli, int effMilli,
        int swirl) {
        if (!built) {
            // #tr gtneverreset.nuclear.readout.no_spine
            // # Spine: not built
            // # zh_CN 主蒸汽导管：未建成
            return colored(EnumChatFormatting.GRAY, translateToLocal("gtneverreset.nuclear.readout.no_spine"));
        }
        // #tr gtneverreset.nuclear.readout.spine
        // # Spine [%s] %s housings · x%s spd · x%s eff · swirl %s
        // # zh_CN 主蒸汽导管 [%s] %s 个汽轮机外壳 · 速度 ×%s · 效率 ×%s · 涡流 %s
        final String line = translateToLocalFormatted(
            "gtneverreset.nuclear.readout.spine",
            pattern,
            housings,
            multiplier(speedMilli),
            multiplier(effMilli),
            swirl);
        // #tr gtneverreset.nuclear.readout.swirl_heat
        // # (heat if uncooled)
        // # zh_CN （缺少冷却时会发热）
        return swirl == 0 ? line : line + " " + translateToLocal("gtneverreset.nuclear.readout.swirl_heat");
    }

    public static String spiralLine(boolean built, int fitted, int timed, String propellant, int propMilli) {
        if (!built) {
            // #tr gtneverreset.nuclear.readout.no_spiral
            // # Spiral: not built
            // # zh_CN 螺旋室：未建成
            return colored(EnumChatFormatting.GRAY, translateToLocal("gtneverreset.nuclear.readout.no_spiral"));
        }
        final EnumChatFormatting timing = timed >= 8 ? EnumChatFormatting.GREEN
            : timed > 0 ? EnumChatFormatting.YELLOW : EnumChatFormatting.RED;
        // #tr gtneverreset.nuclear.readout.spiral
        // # Spiral %s/8 injectors · timed %s · %s · propellant x%s
        // # zh_CN 螺旋室 %s/8 个精密喷注器 · 准时喷注 %s · %s · 推进剂倍率 ×%s
        return translateToLocalFormatted(
            "gtneverreset.nuclear.readout.spiral",
            fitted,
            colored(timing, timed + "/8"),
            "none".equals(propellant) ? translateToLocal("gtneverreset.nuclear.readout.none")
                : BTSText.resolve(propellant),
            multiplier(propMilli));
    }

    public static String coolantLine(boolean built, boolean starved, boolean ready, String coolant, int drain) {
        if (!built) {
            // #tr gtneverreset.nuclear.readout.no_coolant_chamber
            // # Coolant: no chamber
            // # zh_CN 冷却液：未建成螺旋室
            return colored(
                EnumChatFormatting.GRAY,
                translateToLocal("gtneverreset.nuclear.readout.no_coolant_chamber"));
        }
        if (starved) {
            // @formatter:off
            // #tr gtneverreset.nuclear.readout.coolant_starved
            // # Coolant STARVED - the Spiral chamber's Coolant Input Hatch holds no usable coolant
            // # zh_CN 冷却液耗尽，螺旋室的冷却液输入仓中没有可用的冷却液
            // @formatter:on
            return colored(EnumChatFormatting.RED, translateToLocal("gtneverreset.nuclear.readout.coolant_starved"));
        }
        if (!ready) {
            // @formatter:off
            // #tr gtneverreset.nuclear.readout.coolant_low
            // # Coolant short - the Coolant Input Hatch cannot cover the next cycle, so the interlock will refuse it
            // # zh_CN 冷却液不足以支撑下一循环，联锁保护将阻止启动
            // @formatter:on
            return colored(EnumChatFormatting.YELLOW, translateToLocal("gtneverreset.nuclear.readout.coolant_low"));
        }
        // #tr gtneverreset.nuclear.readout.coolant
        // # Coolant %s · %s L/t
        // # zh_CN 冷却液 %s · %s L/t
        return translateToLocalFormatted("gtneverreset.nuclear.readout.coolant", coolantName(coolant), exact(drain));
    }

    public static String rpmLine(int rpm, int redline, int unlocked, int cyclesPerMinute, int bufferSlugsTenths) {
        final EnumChatFormatting color = rpm >= redline ? EnumChatFormatting.RED
            : rpm > 0 ? EnumChatFormatting.GREEN : EnumChatFormatting.GRAY;
        // #tr gtneverreset.nuclear.readout.rpm_gauge
        // # RPM %s
        // # zh_CN 转速 %s RPM
        final String rpmText = translateToLocalFormatted("gtneverreset.nuclear.readout.rpm_gauge", exact(rpm));
        // #tr gtneverreset.nuclear.readout.overspeed
        // # (overspeed)
        // # zh_CN （超额定转速）
        final String overspeed = redline > RPM_REDLINE
            ? colored(EnumChatFormatting.GOLD, " " + translateToLocal("gtneverreset.nuclear.readout.overspeed"))
            : "";
        // #tr gtneverreset.nuclear.readout.unlocked_rpm
        // # (up to %s unlocked - set the RPM Limit field)
        // # zh_CN （已解锁至 %s，请调整转速上限）
        final String headroom = unlocked > redline
            ? colored(
                EnumChatFormatting.GOLD,
                " " + translateToLocalFormatted("gtneverreset.nuclear.readout.unlocked_rpm", exact(unlocked)))
            : "";
        // #tr gtneverreset.nuclear.readout.rpm
        // # %s/%s%s%s redline · %s cyc/min (redstone) · steam buffer %s cycles
        // # zh_CN %s/%s%s%s · 红石循环 %s 次/分 · 蒸汽缓存 %s 个循环
        return translateToLocalFormatted(
            "gtneverreset.nuclear.readout.rpm",
            colored(color, rpmText),
            exact(redline),
            overspeed,
            headroom,
            cyclesPerMinute,
            String.format("%.1f", bufferSlugsTenths / 10.0));
    }

    public static String rotorLine(boolean built, int stages, int totalStages, int avgMilli, String wear) {
        if (!built) {
            // #tr gtneverreset.nuclear.readout.no_rotor_gallery
            // # Rotor Assembly: not built
            // # zh_CN 转子总成：未建成
            return colored(EnumChatFormatting.GRAY, translateToLocal("gtneverreset.nuclear.readout.no_rotor_gallery"));
        }
        final EnumChatFormatting color = stages >= totalStages && avgMilli >= 900 ? EnumChatFormatting.GREEN
            : stages > 0 ? EnumChatFormatting.YELLOW : EnumChatFormatting.RED;
        // #tr gtneverreset.nuclear.readout.rotor_gauge
        // # Rotors %s/%s
        // # zh_CN 转子 %s/%s
        final String head = colored(
            color,
            translateToLocalFormatted("gtneverreset.nuclear.readout.rotor_gauge", stages, totalStages));
        if (stages <= 0) {
            // #tr gtneverreset.nuclear.readout.no_rotors
            // # %s · no rotors seated
            // # zh_CN %s · 尚未装入转子
            return translateToLocalFormatted("gtneverreset.nuclear.readout.no_rotors", head);
        }
        // #tr gtneverreset.nuclear.readout.rotor
        // # %s · avg x%s · wear %s (of 10)
        // # zh_CN %s · 平均倍率 ×%s · 磨损 %s（上限 10）
        return translateToLocalFormatted(
            "gtneverreset.nuclear.readout.rotor",
            head,
            multiplier(avgMilli),
            wear == null || wear.isEmpty() ? "-" : wear);
    }

    public static String holdLine(String reason) {
        // #tr gtneverreset.nuclear.readout.hold
        // # HOLD: %s
        // # zh_CN 暂停：%s
        return colored(
            EnumChatFormatting.YELLOW,
            translateToLocalFormatted("gtneverreset.nuclear.readout.hold", holdReasonText(reason)));
    }

    public static String holdReasonText(String reason) {
        return BTSText.resolve(reason);
    }

    public static String injectorsDryReason() {
        // @formatter:off
        // #tr gtneverreset.nuclear.readout.reason.injectors_dry
        // # injectors are dry - fill the Spiral chamber's Propellant Input Hatch; no cycle was started
        // # zh_CN 精密喷注器缺少推进剂。请补充螺旋室的推进剂输入仓，本次循环未启动
        // @formatter:on
        return BTSText.lang("gtneverreset.nuclear.readout.reason.injectors_dry");
    }

    public static String coolantInsufficientReason(int rpm, int waterPerTick) {
        // @formatter:off
        // #tr gtneverreset.nuclear.readout.reason.coolant_insufficient
        // # coolant cannot cover %s RPM (needs %s L/t of water, less of a better coolant) - top up the Spiral chamber's Coolant Input Hatch
        // # zh_CN 冷却不足以支撑 %s RPM（需要水 %s L/t，使用更高效的冷却液可减少用量）。请补充螺旋室的冷却液输入仓
        // @formatter:on
        return BTSText
            .lang("gtneverreset.nuclear.readout.reason.coolant_insufficient", exact(rpm), exact(waterPerTick));
    }

    public static String steamBufferShortReason(long steamLitres) {
        // @formatter:off
        // #tr gtneverreset.nuclear.readout.reason.steam_short
        // # steam buffer short of a %s L slug - cycle missed (clock faster than the reactor)
        // # zh_CN 蒸汽缓存不足 %s L，本次循环错过（红石时钟快于反应堆产汽速度）
        // @formatter:on
        return BTSText.lang("gtneverreset.nuclear.readout.reason.steam_short", exact(steamLitres));
    }

    public static String coolantLostReason() {
        // @formatter:off
        // #tr gtneverreset.nuclear.readout.reason.coolant_lost
        // # COOLANT LOST - spinning down; near SCRAM heat this can SEIZE the Spine
        // # zh_CN 冷却液耗尽，汽轮机正在减速。温度接近紧急停堆阈值时，主蒸汽导管可能卡死
        // @formatter:on
        return BTSText.lang("gtneverreset.nuclear.readout.reason.coolant_lost");
    }

    public static String noSpinupCoolantReason() {
        // @formatter:off
        // #tr gtneverreset.nuclear.readout.reason.coolant_spinup
        // # no coolant in the Spiral chamber's Coolant Input Hatch - the turbine will not spin up
        // # zh_CN 螺旋室的冷却液输入仓为空，汽轮机无法升速
        // @formatter:on
        return BTSText.lang("gtneverreset.nuclear.readout.reason.coolant_spinup");
    }

    public static String mistimedPropellantReason(int wastedLitres) {
        // @formatter:off
        // #tr gtneverreset.nuclear.readout.reason.mistimed
        // # last cycle: %s L mistimed - no injector landed exactly 1 L in the ±2 tick window
        // # zh_CN 上一循环有 %s L 推进剂喷注时机不符。没有精密喷注器在 ±2 刻内恰好喷注 1 L
        // @formatter:on
        return BTSText.lang("gtneverreset.nuclear.readout.reason.mistimed", wastedLitres);
    }

    public static String noPropellantDeliveredReason() {
        // @formatter:off
        // #tr gtneverreset.nuclear.readout.reason.propellant_missing
        // # last cycle: no propellant reached the injectors - fill the Spiral chamber's Propellant Input Hatch; RPM only decays
        // # zh_CN 上一循环没有推进剂送达精密喷注器，转速只会下降。请补充螺旋室的推进剂输入仓
        // @formatter:on
        return BTSText.lang("gtneverreset.nuclear.readout.reason.propellant_missing");
    }

    public static String withVoidedPropellant(String previous, int voidedLitres) {
        // #tr gtneverreset.nuclear.readout.reason.clock_fast
        // # cycle missed (clock faster than the reactor)
        // # zh_CN 错过循环（红石时钟快于反应堆产汽速度）
        final String cause = previous.isEmpty() ? BTSText.lang("gtneverreset.nuclear.readout.reason.clock_fast")
            : previous;
        // #tr gtneverreset.nuclear.readout.reason.voided_propellant
        // # {\\SPACE}- %s L of propellant burned for nothing
        // # zh_CN ，白白消耗了 %s L 推进剂
        return BTSText.cat(cause, BTSText.lang("gtneverreset.nuclear.readout.reason.voided_propellant", voidedLitres));
    }

    public static String reactorNotRunningReason() {
        // @formatter:off
        // #tr gtneverreset.nuclear.readout.reason.reactor_stopped
        // # reactor not running - put fuel rods in the silo's Rod Input Bus and enable the controller
        // # zh_CN 反应堆未运行。请向竖井的燃料棒输入总线供料，并启用控制器
        // @formatter:on
        return BTSText.lang("gtneverreset.nuclear.readout.reason.reactor_stopped");
    }

    public static String noRotorAssemblyReason() {
        // #tr gtneverreset.nuclear.readout.reason.assembly_missing
        // # no Rotor Assembly - cycles cannot be accepted
        // # zh_CN 未建成转子总成，无法接受循环请求
        return BTSText.lang("gtneverreset.nuclear.readout.reason.assembly_missing");
    }

    public static String noCycleRequestsReason() {
        // @formatter:off
        // #tr gtneverreset.nuclear.readout.reason.no_cycle
        // # no cycle requests - pulse the Turbine Control Block with redstone; RPM is decaying
        // # zh_CN 没有循环请求，转速正在下降。请向汽轮机控制块发送红石脉冲
        // @formatter:on
        return BTSText.lang("gtneverreset.nuclear.readout.reason.no_cycle");
    }

    public static String outputLine(boolean galleryActive, boolean hallInstalled, long emitted, long demand,
        boolean clamped, boolean gridCapped, long steamOut) {
        if (!galleryActive && !hallInstalled) {
            // #tr gtneverreset.nuclear.readout.steam_export
            // # Steam export %s L/t (no generator)
            // # zh_CN 蒸汽外送 %s L/t（未安装发电机）
            return translateToLocalFormatted("gtneverreset.nuclear.readout.steam_export", exact(steamOut));
        }
        // #tr gtneverreset.nuclear.readout.rotor_assembly
        // # Rotor Assembly
        // # zh_CN 转子总成
        // #tr gtneverreset.nuclear.readout.legacy_turbine_hall
        // # legacy Turbine Hall
        // # zh_CN 旧式汽轮机大厅
        final String generator = translateToLocal(
            galleryActive ? "gtneverreset.nuclear.readout.rotor_assembly"
                : "gtneverreset.nuclear.readout.legacy_turbine_hall");
        // #tr gtneverreset.nuclear.readout.generating
        // # Generating %s (%s)
        // # zh_CN 发电 %s（%s）
        final String line = translateToLocalFormatted(
            "gtneverreset.nuclear.readout.generating",
            colored(EnumChatFormatting.GREEN, exact(emitted) + " EU/t"),
            generator);
        if (!clamped) return line;

        // #tr gtneverreset.nuclear.readout.grid_clamped
        // # [GRID-CAPPED from %s - no Switchyard]
        // # zh_CN [缺少开关场，电网限额低于需求 %s]
        // #tr gtneverreset.nuclear.readout.output_clamped
        // # [CLAMPED from %s]
        // # zh_CN [输出受限，需求 %s]
        final String limit = translateToLocalFormatted(
            gridCapped ? "gtneverreset.nuclear.readout.grid_clamped" : "gtneverreset.nuclear.readout.output_clamped",
            exact(demand));
        return line + " " + colored(EnumChatFormatting.RED, limit);
    }

    public static String feedwaterLine(int grade, boolean galleryActive) {
        if (grade < 1) return "";

        final String gradeName = BTSWaterGrade.label(grade);
        final String output = multiplier(BTSWaterGrade.outputMilli(grade));
        if (!galleryActive) {
            // @formatter:off
            // #tr gtneverreset.nuclear.readout.feedwater_export
            // # Feedwater: %s - x%s once a Rotor Assembly turns those litres into EU
            // # zh_CN 给水：%s · 装配转子总成后发电倍率 ×%s
            // #tr gtneverreset.nuclear.readout.feedwater_export_note
            // # (a steam-export plant is paid in litres, and the grade moves no litres)
            // # zh_CN （给水等级不改变蒸汽外送量）
            // @formatter:on
            return colored(
                EnumChatFormatting.AQUA,
                translateToLocalFormatted("gtneverreset.nuclear.readout.feedwater_export", gradeName, output))
                + " "
                + colored(
                    EnumChatFormatting.GRAY,
                    translateToLocal("gtneverreset.nuclear.readout.feedwater_export_note"));
        }
        // @formatter:off
        // #tr gtneverreset.nuclear.readout.feedwater_generation
        // # Feedwater: %s - output x%s
        // # zh_CN 给水：%s · 发电倍率 ×%s
        // #tr gtneverreset.nuclear.readout.feedwater_generation_note
        // # (plain and distilled water run at x1.00 - the grade is a bonus, not a requirement)
        // # zh_CN （普通水和蒸馏水的倍率为 ×1.00，纯净水等级可提升发电量）
        // @formatter:on
        return colored(
            EnumChatFormatting.AQUA,
            translateToLocalFormatted("gtneverreset.nuclear.readout.feedwater_generation", gradeName, output))
            + " "
            + colored(
                EnumChatFormatting.GRAY,
                translateToLocal("gtneverreset.nuclear.readout.feedwater_generation_note"));
    }

    private static String coolantName(String coolant) {
        if ("idle".equals(coolant)) {
            // #tr gtneverreset.nuclear.readout.coolant_idle
            // # idle
            // # zh_CN 待机
            return translateToLocal("gtneverreset.nuclear.readout.coolant_idle");
        }
        return BTSText.resolve(coolant);
    }

    private static String seconds(int seconds) {
        // #tr gtneverreset.nuclear.readout.seconds
        // # %s s
        // # zh_CN %s 秒
        return translateToLocalFormatted("gtneverreset.nuclear.readout.seconds", seconds);
    }

    private static String multiplier(int milli) {
        return f2(milli / 1000.0);
    }

    private static String colored(EnumChatFormatting color, String text) {
        return color + text + EnumChatFormatting.RESET;
    }
}
