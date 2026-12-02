package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import static net.minecraft.util.StatCollector.translateToLocal;
import static net.minecraft.util.StatCollector.translateToLocalFormatted;

import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import net.minecraft.util.EnumChatFormatting;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.LongSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.StringSyncValue;
import com.cleanroommc.modularui.widgets.ListWidget;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSWaterGrade;
import com.xyp.gtneverreset.common.gui.modularui.BTSFormat;
import com.xyp.gtneverreset.common.gui.modularui.BTSGuiKit;
import com.xyp.gtneverreset.common.gui.modularui.BTSGuiKit.Badge;
import com.xyp.gtneverreset.common.gui.modularui.BTSRows;
import com.xyp.gtneverreset.common.gui.modularui.BTSText;
import com.xyp.gtneverreset.common.machine.multiblock.NuclearPlantController;
import com.xyp.gtneverreset.common.nuclear.BTSMilestone;
import com.xyp.gtneverreset.common.nuclear.BTSProgression;
import com.xyp.gtneverreset.common.nuclear.BTSUpgrade;

/**
 * Controller screen for the Reactor Silo: the plant's full instrument panel, grouped and
 * colour-coded exactly like the two control blocks - REACTOR (tier, cascade, fuel, steam,
 * heat/decay/radiation), STEAM CHAIN (spine pattern and multipliers, injectors and propellant,
 * coolant and starvation), TURBINE (RPM against the redline, cycles/min, steam buffer, rotor
 * condition per stage, and WHY the fan is being held back), OUTPUT (EU/t, the dynamo+laser
 * ceiling and the clamp), MATH (the numbered derivation of that EU/t - the pillars' own steam
 * sum -> throttle -> spine -> RPM/500 x rotors -> the output clamp - with every factor carrying
 * its current value, closing on the WEAKEST term and its fix; a plant with no Turbine Generator
 * gets the steam-export derivation instead, because it derives no EU at all) plus the
 * test-bench flags. Every line
 * is built by the controller's shared formatters, so no readout can drift from another. The control-rod throttle and
 * Build
 * Tier stay editable fields (a programmed circuit still overrides the throttle).
 */
public class MTEReactorSiloGui extends BTSControllerGui<NuclearPlantController> {

    public MTEReactorSiloGui(NuclearPlantController multiblock) {
        super(multiblock, false, null);
    }

    // =========================================================== the family header (spec 5.8)

    /** NOT BUILT, HELD, CLAMPED, RUNNING, OFFLINE: first match wins. */
    @Override
    protected Badge badgeCode() {
        if (!multiblock.isSiloBuilt()) return Badge.NOT_BUILT;
        if (!multiblock.getTurbineHoldReason()
            .isEmpty()) return Badge.HELD;
        if (multiblock.isOutputClamped() || multiblock.isGridCapped()) return Badge.CLAMPED;
        if (baseMetaTileEntity != null && baseMetaTileEntity.isActive()) return Badge.RUNNING;
        return Badge.OFFLINE;
    }

    @Override
    protected String subject() {
        // #tr beyondthestars.gui.silo.subject
        // # Silo T%s
        // # zh_CN 反应堆 T%s
        return multiblock.isSiloBuilt() ? BTSText.lang("beyondthestars.gui.silo.subject", multiblock.getReactorTier())
            : "";
    }

    /** "Rods 24/24": the committed rod count against the cap the campaign has unlocked (24 by design). */
    @Override
    protected String rightChip() {
        // #tr beyondthestars.gui.silo.right
        // # Rods %s/%s
        // # zh_CN 控制棒 %s/%s
        return BTSText.lang("beyondthestars.gui.silo.right", multiblock.getThrottleN(), multiblock.maxThrottle());
    }

    @Override
    protected List<String> rightChipTooltip() {
        // @formatter:off
        // #tr beyondthestars.gui.silo.right.tip
        // # Control rods committed, against the %s the campaign has unlocked. A Programmed Circuit in the controller slot overrides the Rods field.
        // # zh_CN 当前投入的控制棒数量，上限 %s。控制器内的编程电路会覆盖界面设置。
        // @formatter:on
        return Collections.singletonList(BTSText.lang("beyondthestars.gui.silo.right.tip", multiblock.maxThrottle()));
    }

    /** The Silo's gap row is full of fields and it has no render: the i button takes the column's top slot. */
    @Override
    protected boolean infoInButtonColumn() {
        return true;
    }

    @Override
    protected int statusPoolSize() {
        return 6;
    }

    /**
     * The three vitals over the unchanged instrument panel: Output against the hatch ceiling (yellow tick at the
     * ceiling), RPM against the operating redline (red tick at the 12,000 design redline), Heat against meltdown (red
     * tick at SCRAM), then the turbine hold as an amber note. Server side, from the same getters the panel's sync
     * values read.
     */
    @Override
    protected void addStatusRows(BTSRows.Builder rows) {
        final long out = multiblock.getLastEUOutput();
        final long ceiling = multiblock.outputCeiling();
        rows.bar(
            // #tr beyondthestars.gui.silo.output
            // # Output
            // # zh_CN 输出
            BTSText.lang("beyondthestars.gui.silo.output"),
            ceiling > 0 ? out / (double) ceiling : 0,
            BTSText.lit(BTSFormat.euT(out)),
            BTSGuiKit.Grad.GREEN,
            BTSGuiKit.tick(1.0, BTSGuiKit.TICK),
            // #tr beyondthestars.gui.silo.output.tip
            // # Output %s / %s EU/t (the dynamo + laser ceiling)
            // # zh_CN 输出 %s / %s EU/t（动力仓与激光源仓的总上限）
            BTSText.lang("beyondthestars.gui.silo.output.tip", BTSFormat.exact(out), BTSFormat.exact(ceiling)));
        final int rpm = multiblock.getRpm();
        final int limit = Math.max(1, multiblock.getRedlineRpm());
        rows.bar(
            // #tr beyondthestars.gui.silo.rpm
            // # RPM
            // # zh_CN 转速
            BTSText.lang("beyondthestars.gui.silo.rpm"),
            rpm / (double) limit,
            BTSText.lit(BTSFormat.exact(rpm)),
            BTSGuiKit.Grad.BLUE,
            BTSGuiKit.tick(NuclearPlantController.RPM_REDLINE / (double) limit, BTSGuiKit.TICK_RED),
            BTSText.lang(
                // #tr beyondthestars.gui.silo.rpm.tip
                // # RPM %s / %s operating redline (design redline %s)
                // # zh_CN 转速 %s / %s RPM（当前上限，设计上限 %s）
                "beyondthestars.gui.silo.rpm.tip",
                BTSFormat.exact(rpm),
                BTSFormat.exact(limit),
                BTSFormat.exact(NuclearPlantController.RPM_REDLINE)));
        final int heat = multiblock.getHeat();
        final double heatFrac = heat / (double) NuclearPlantController.MELTDOWN_HEAT;
        rows.bar(
            // #tr beyondthestars.gui.silo.heat
            // # Heat
            // # zh_CN 热量
            BTSText.lang("beyondthestars.gui.silo.heat"),
            heatFrac,
            BTSText.lit(BTSFormat.pct(heatFrac)),
            BTSGuiKit.Grad.GOLD,
            BTSGuiKit.tick(
                NuclearPlantController.SCRAM_HEAT / (double) NuclearPlantController.MELTDOWN_HEAT,
                BTSGuiKit.TICK_RED),
            BTSText.lang(
                // #tr beyondthestars.gui.silo.heat.tip
                // # Heat %s / %s meltdown (SCRAM at %s)
                // # zh_CN 热量 %s / %s（熔毁阈值，紧急停堆阈值 %s）
                "beyondthestars.gui.silo.heat.tip",
                BTSFormat.exact(heat),
                BTSFormat.exact(NuclearPlantController.MELTDOWN_HEAT),
                BTSFormat.exact(NuclearPlantController.SCRAM_HEAT)));
        final String hold = multiblock.getTurbineHoldReason();
        if (!hold.isEmpty()) {
            rows.note(BTSRows.ICON_WARN, BTSGuiKit.WARN, hold);
        }
    }

    /** The questbook's "Step 10 - Read the Panel", the panel's own manual. */
    @Override
    protected void addInfoRows(BTSRows.Builder rows) {
        // @formatter:off
        // #tr beyondthestars.gui.silo.info.math
        // # {\\YELLOW}MATH {\\GRAY}At the foot of the status page (and of both control blocks, and the scanner) the MATH group walks your CURRENT output in four numbered steps, every factor carrying the value it has right now: pillars x fuel, spine speed x efficiency, RPM/500 x rotors, the output ceiling. With no rotor turning it says how the steam figure is derived instead.
        // # zh_CN {\\YELLOW}计算 {\\GRAY}状态页底部、两个控制块及扫描仪都分四步列出实际输出：燃料柱数 × 燃料、导管增速 × 效率、转速/500 × 转子、输出上限。转子未旋转时显示蒸汽计算。
        // @formatter:on
        rows.para(BTSText.lang("beyondthestars.gui.silo.info.math"), BTSGuiKit.VALUE);
        // @formatter:off
        // #tr beyondthestars.gui.silo.info.weakest
        // # {\\YELLOW}WEAKEST TERM {\\GRAY}The fifth line ranks pillars filled, fuel grade, throttle, spine and, where a generator exists, RPM, rotor condition and the output clamp; it names the one costing you the most and tells you the fix.
        // # zh_CN {\\YELLOW}主要瓶颈 {\\GRAY}第五行比较已填燃料柱、燃料等级、控制棒、导管，以及发电时的转速、转子状态和输出上限，指出最大的损失及解决方法。
        // @formatter:on
        rows.para(BTSText.lang("beyondthestars.gui.silo.info.weakest"), BTSGuiKit.VALUE);
        // @formatter:off
        // #tr beyondthestars.gui.silo.info.do
        // # {\\YELLOW}DO THIS {\\GRAY}Read the Weakest term line. Fix that one thing. Read it again. Repeat until it says Every term is at its ceiling.
        // # zh_CN {\\YELLOW}操作建议 {\\GRAY}先解决“主要瓶颈”一行指出的问题，再次查看。重复操作，直至所有因素达到上限。
        // @formatter:on
        rows.para(BTSText.lang("beyondthestars.gui.silo.info.do"), BTSGuiKit.VALUE);
        // @formatter:off
        // #tr beyondthestars.gui.silo.info.nei
        // # {\\YELLOW}NEI {\\GRAY}Look up the Nuclear Plant Foundation in NEI. The fuel, propellant, coolant and water tabs show the multipliers and where to supply each resource.
        // # zh_CN {\\YELLOW}NEI {\\GRAY}在 NEI 中查询核电站基座，查看燃料棒、推进剂、冷却液和供水的倍率及对应接口。
        // @formatter:on
        rows.para(BTSText.lang("beyondthestars.gui.silo.info.nei"), BTSGuiKit.VALUE);
        // @formatter:off
        // #tr beyondthestars.gui.silo.info.campaign
        // # {\\YELLOW}CAMPAIGN {\\GRAY}The four MILESTONES lines climb just by running, seven tiers each, paying multipliers into that derivation and unlocking control rods past 24/24 and a redline above 12,000. Their points buy the Upgrade Tree (the button on the left of the gap row).
        // # zh_CN {\\YELLOW}运行里程碑 {\\GRAY}四条里程碑各有七级，运转即可累积进度。它们提高倍率，解锁超过 24/24 的控制棒设置和超过 12,000 RPM 的转速。使用底部左侧按钮进入升级树消费点数。
        // @formatter:on
        rows.para(BTSText.lang("beyondthestars.gui.silo.info.campaign"), BTSGuiKit.VALUE);
    }

    @Override
    protected void registerSyncValues(PanelSyncManager syncManager) {
        super.registerSyncValues(syncManager);
        syncManager.syncValue("siloBuilt", new BooleanSyncValue(multiblock::isSiloBuilt));
        syncManager.syncValue("siloTier", new IntSyncValue(multiblock::getReactorTier));
        // M1: the tier of the shell PHYSICALLY on the pad, measured off the world. It is what
        // tells "no silo yet" from "a silo is standing and does not pass" - two states the
        // panel used to print the same build instruction for.
        // B2: legacySiloTier() is that measurement narrowed to the state the line actually
        // describes - a standing shell whose FACE still conflicts. A silo halfway through
        // being hand-built reads 0 here and is told to keep projecting, not to migrate.
        syncManager.syncValue("siloEdge", new IntSyncValue(multiblock::getEdge));
        // Tidy B2: is a Programmed Circuit in the controller slot driving the rods? Read off
        // the slot SERVER-side and synced, so the tier line and the Rods field's tooltip can say
        // why the field is being ignored (AXIS 1).
        syncManager.syncValue("throttleOverride", new BooleanSyncValue(multiblock::isThrottleOverridden));
        // The circuit's own rod count, also read live off the slot: throttleN is only committed
        // at the next campaign start, so it would quote the previous setting until then.
        syncManager.syncValue("throttleCircuitN", new IntSyncValue(multiblock::getCircuitThrottle));
        syncManager.syncValue("modules", new StringSyncValue(multiblock::getModulesSummary));
        // D-17 / D-22: the other four buildings. Every one of these is written SERVER-side by
        // checkMachine and read CLIENT-side here, so all of them have to come across as sync
        // values - a client-side read of the fields themselves is 0/false and would print "no
        // Switchyard" on a plant that has one.
        syncManager.syncValue("plantModules", new StringSyncValue(multiblock::getPlantModulesSummary));
        syncManager.syncValue("ventStack", new BooleanSyncValue(multiblock::isVentStackBuilt));
        syncManager.syncValue("switchyard", new BooleanSyncValue(multiblock::isSwitchyardBuilt));
        syncManager.syncValue("derrick", new BooleanSyncValue(multiblock::isDerrickBuilt));
        syncManager.syncValue("annex", new BooleanSyncValue(multiblock::isAnnexBuilt));
        syncManager.syncValue("derrickCycles", new IntSyncValue(multiblock::getDerrickCycles));
        syncManager.syncValue("annexCycles", new IntSyncValue(multiblock::getAnnexCycles));
        syncManager.syncValue("moduleStall", new StringSyncValue(multiblock::getModuleStall));
        // The grid soft cap, as a NUMBER rather than as the config flag: gridCeiling() already
        // folds in both "is the cap on" and "is a yard standing", so the client cannot reach a
        // different verdict than the tick that clamped the output did.
        syncManager.syncValue("gridCeiling", new LongSyncValue(multiblock::gridCeiling));
        syncManager.syncValue("gridCapEnabled", new BooleanSyncValue(multiblock::isGridCapEnabled));
        syncManager.syncValue("gridCapped", new BooleanSyncValue(multiblock::isGridCapped));
        // D-20: the supply lines now sit on three different buildings, so the panel carries the
        // three figures together - a rod queue of 0 against non-zero pillar gaps IS the missing
        // output, and 0 L of propellant is a fan that will never accelerate.
        syncManager.syncValue("rodsQueued", new IntSyncValue(multiblock::getRodsQueued));
        syncManager.syncValue("pillarGaps", new IntSyncValue(multiblock::getPillarGaps));
        syncManager.syncValue("propellantLitres", new IntSyncValue(multiblock::getPropellantLitres));
        syncManager.syncValue("coolantLitres", new IntSyncValue(multiblock::getChamberCoolantLitres));
        syncManager.syncValue("fuelColumns", new IntSyncValue(multiblock::getFuelColumns));
        syncManager.syncValue("columnCap", new IntSyncValue(multiblock::getColumnCap));
        syncManager.syncValue("fuelName", new StringSyncValue(multiblock::getFuelDisplayName));
        // B2: the terms of the EU/t derivation, so the math section can label every factor with
        // the value it has RIGHT NOW rather than with the formula's constants.
        syncManager.syncValue("fuelMult", new IntSyncValue(multiblock::getActiveFuelMult));
        // R7: fuelMult is the BEST grade in the silo, which is not what the cascade summed.
        // The pre-throttle sum and the grade census come across too, so the client renders the
        // server's arithmetic instead of re-deriving a different (higher) number from a label.
        syncManager.syncValue("fuelBase", new LongSyncValue(multiblock::getFuelBaseSteam));
        syncManager.syncValue("fuelMix", new StringSyncValue(multiblock::getFuelGradeMix));
        syncManager.syncValue("throttleN", new IntSyncValue(multiblock::getThrottleN));
        syncManager.syncValue("steamAfterSpine", new LongSyncValue(multiblock::getSteamAfterSpine));
        syncManager.syncValue("liveDemand", new LongSyncValue(multiblock::getLiveEUDemand));
        syncManager.syncValue("steamPerTick", new LongSyncValue(multiblock::getSteamPerTick));
        syncManager.syncValue("heat", new IntSyncValue(multiblock::getHeat));
        syncManager.syncValue("decaySeconds", new IntSyncValue(multiblock::getDecaySeconds));
        syncManager.syncValue("radiationSeconds", new IntSyncValue(multiblock::getRadiationSeconds));
        syncManager.syncValue("deckInstalled", new BooleanSyncValue(multiblock::isTurbineInstalled));
        syncManager.syncValue("euOutput", new LongSyncValue(multiblock::getLastEUOutput));
        syncManager.syncValue("euDemand", new LongSyncValue(multiblock::getLastEUDemand));
        syncManager.syncValue("euCeiling", new LongSyncValue(multiblock::outputCeiling));
        syncManager.syncValue("dynamoCap", new LongSyncValue(multiblock::getDynamoCapacity));
        syncManager.syncValue("laserCap", new LongSyncValue(multiblock::getLaserCapacity));
        syncManager.syncValue("laserCount", new IntSyncValue(multiblock::getLaserHatchCount));
        syncManager.syncValue("laserLinked", new IntSyncValue(multiblock::getLinkedLaserHatchCount));
        // C1/C5: the manifold's Energy Hatches are not a structure DEMAND - the panel reports how
        // many are in as a NOTE, because the structure check no longer stops the plant over it.
        // They are a LOAD, though: the Extraction Derrick and the Enrichment Annex draw through
        // them (1,920 and 480 EU/t), so with a module standing the note turns from grey to red.
        syncManager.syncValue("energyHatches", new IntSyncValue(multiblock::getEnergyHatchCount));
        syncManager.syncValue("euClamped", new BooleanSyncValue(multiblock::isOutputClamped));
        syncManager.syncValue("steamOutput", new LongSyncValue(multiblock::getBoostedSteamOutput));
        syncManager.syncValue("cascadeMode", new BooleanSyncValue(multiblock::isCascadeMode));
        syncManager.syncValue("liveColumns", new IntSyncValue(multiblock::getLiveColumns));
        syncManager.syncValue("totalColumns", new IntSyncValue(multiblock::getTotalColumns));
        syncManager.syncValue("spineBuilt", new BooleanSyncValue(multiblock::isSpineBuilt));
        syncManager.syncValue("spinePattern", new StringSyncValue(multiblock::getSpinePattern));
        syncManager.syncValue("spineHousings", new IntSyncValue(multiblock::getSpineHousings));
        syncManager.syncValue("spineSpeed", new IntSyncValue(multiblock::getSpineSpeedMilli));
        syncManager.syncValue("spineEff", new IntSyncValue(multiblock::getSpineEffMilli));
        syncManager.syncValue("spineSwirl", new IntSyncValue(multiblock::getSpineSwirl));
        syncManager.syncValue("spiralBuilt", new BooleanSyncValue(multiblock::isSpiralBuilt));
        syncManager.syncValue("injectors", new IntSyncValue(multiblock::getRegisteredInjectors));
        syncManager.syncValue("goodInjectors", new IntSyncValue(multiblock::getLastGoodInjectors));
        syncManager.syncValue("propellant", new StringSyncValue(multiblock::getPropellantName));
        syncManager.syncValue("cycleProp", new IntSyncValue(multiblock::getLastCyclePropMilli));
        syncManager.syncValue("chamberCoolant", new StringSyncValue(multiblock::getChamberCoolantName));
        syncManager.syncValue("chamberDrain", new IntSyncValue(multiblock::getChamberCoolantDrain));
        syncManager.syncValue("chamberStarved", new BooleanSyncValue(multiblock::isChamberStarved));
        // M8: the TC-7 interlock's two refusals, as the interlock itself asks them. Without
        // these the coolant line reads "idle" and the weakest-term line says "cycle faster" on
        // a plant that is refusing every single cycle for want of coolant.
        syncManager.syncValue("coolantReady", new BooleanSyncValue(multiblock::isChamberCoolantReady));
        // D-26 THE WATER OUTPUT TERM / AXIS 1. ONE handle for the whole mechanic: the feedwater
        // GRADE (-1 plain or none, 0 distilled, 1..8 purified) is written server-side inside
        // drawFeedwater, and every derived number - the x1.05..x1.40 multiplier, the label, the
        // factor printed in step 3 - is a pure function of it that the client reaches by running
        // the identical static body in BTSWaterGrade that the server's tick ran. Syncing the
        // multiplier as well would be a second handle that could disagree with the first.
        syncManager.syncValue("feedwaterGrade", new IntSyncValue(multiblock::getFeedwaterGrade));
        syncManager.syncValue("injectorsDry", new BooleanSyncValue(multiblock::isInjectorsDry));
        syncManager.syncValue("rpm", new IntSyncValue(multiblock::getRpm));
        syncManager.syncValue("cyclesPerMinute", new IntSyncValue(multiblock::getCyclesPerMinute));
        syncManager.syncValue("bufferSlugs", new IntSyncValue(multiblock::getSteamBufferSlugsTenths));
        // D-25 OUTPUT SAFETY. Every one of these is written SERVER-side (the mode by
        // /btssafety, the record by the tick that caught the over-injection) and read
        // CLIENT-side here, so all six have to come across as sync values - a client-side read
        // of the fields is 0/false and would tell a player their armed plant is in test mode.
        // The four figures are LONGS, because the whole point of this release is that a hatch
        // row can absorb 2,199,023,255,552 EU/t and an int cannot say so.
        syncManager.syncValue("overruns", new IntSyncValue(multiblock::getOutputOverruns));
        syncManager.syncValue("overrunOffered", new LongSyncValue(multiblock::getOutputOverrunOffered));
        syncManager.syncValue("overrunCapacity", new LongSyncValue(multiblock::getOutputOverrunCapacity));
        syncManager.syncValue("overrunDynamo", new LongSyncValue(multiblock::getOutputOverrunDynamo));
        syncManager.syncValue("overrunLaser", new LongSyncValue(multiblock::getOutputOverrunLaser));
        syncManager.syncValue("holdReason", new StringSyncValue(multiblock::getTurbineHoldReason));
        syncManager.syncValue("galleryBuilt", new BooleanSyncValue(multiblock::isGalleryBuilt));
        syncManager.syncValue("galleryActive", new BooleanSyncValue(multiblock::isGalleryActive));
        syncManager.syncValue("galleryStages", new IntSyncValue(multiblock::getGalleryStages));
        syncManager.syncValue("rotorFactor", new IntSyncValue(multiblock::getAvgRotorFactorMilli));
        syncManager.syncValue("rotorWear", new StringSyncValue(multiblock::getRotorWear));
        // D-23 PROGRESSION / AXIS 1: the four milestone counters are written SERVER-side (in
        // onRunningTick, the campaign commit, the two module deposits and the cycle scorer), so
        // they have to come across as sync values or the client would read four zeros and paint
        // a finished campaign as a fresh one. Only the COUNTERS are synced: tier, multiplier,
        // next threshold, unlocks and points are pure functions of them, and the client runs
        // the same static code the server does (BTSMilestone / BTSProgression) - so no readout
        // can drift, and thirty separate handles are not needed for what four longs determine.
        syncManager.syncValue("progUptime", new LongSyncValue(multiblock::getProgUptime));
        syncManager.syncValue("progBurnup", new LongSyncValue(multiblock::getProgBurnup));
        syncManager.syncValue("progReproc", new LongSyncValue(multiblock::getProgReproc));
        syncManager.syncValue("progPerfect", new LongSyncValue(multiblock::getProgPerfect));
        // D-24 UPGRADE TREE / AXIS 1: ONE sync value for the whole tree - the purchased-node
        // bitmask. Points earned, points spent, affordability, prerequisites, gates and all
        // twelve effect channels are PURE FUNCTIONS of this long plus the four counters above,
        // and the client runs the identical static bodies (BTSUpgrade / BTSProgression) the
        // server's tick runs. Twenty-five nodes therefore cost one handle, not twenty-five, and
        // no derived readout can drift from the plant.
        syncManager.syncValue("treeNodes", new LongSyncValue(multiblock::getUpgradeNodes));
        // D-24 PURCHASE, SERVER-AUTHORITATIVE. registerServerSyncedAction runs the body ONLY on
        // the server (executeClient = false), so the click sends a node INDEX and the server
        // re-asks every rule against its own record before a single bit moves. The client is
        // never trusted with affordability - its tooltip's verdict is decoration, and the
        // authority is NuclearPlantController.buyUpgrade / refundUpgrade.
        //
        // Registered on the MAIN panel's sync manager, not the tree sub-panel's: this manager
        // provably exists on both sides for the whole life of the GUI, which the sub-panel's
        // only does while it happens to be open.
        syncManager.registerServerSyncedAction("btsTreeBuy", packet -> {
            final BTSUpgrade node = BTSUpgrade.byIndex(packet.readByte());
            if (node != null) multiblock.buyUpgrade(node);
        });
        syncManager.registerServerSyncedAction("btsTreeRefund", packet -> {
            final BTSUpgrade node = BTSUpgrade.byIndex(packet.readByte());
            if (node != null) multiblock.refundUpgrade(node);
        });
        syncManager.syncValue(
            "throttleSetting",
            new IntSyncValue(multiblock::getThrottleSetting, multiblock::setThrottleSetting).allowC2S());
        syncManager.syncValue(
            "buildTierSetting",
            new IntSyncValue(multiblock::getBuildTierSetting, multiblock::setBuildTierSetting).allowC2S());
        // F4: the authorised overspeed. A WRITEABLE handle, so it is also the value every
        // redline readout on this panel derives from - the client takes the unlocked ceiling
        // from the synced counters and node mask and runs the same NuclearPlantController
        // .operatingRedline body the server runs (AXIS 1).
        syncManager.syncValue(
            "rpmLimitSetting",
            new IntSyncValue(multiblock::getRpmLimitSetting, multiblock::setRpmLimitSetting).allowC2S());
    }

    /** A group header (REACTOR, STEAM CHAIN, ...) as a kit section row: the header's own colour, a rule after it. */
    private static IWidget section(String group, BooleanSupplier shown) {
        // gold, as the approved mockup draws them (the scanner's bold aqua header() read as a second badge)
        return BTSGuiKit.section(() -> EnumChatFormatting.GOLD + group, () -> "")
            .setEnabledIf(w -> shown.getAsBoolean());
    }

    /** The MATH header's subtitle, the words after "MATH \u00b7 ". */
    private static String mathSubtitle(boolean galleryActive) {
        final String h = NuclearPlantController.mathHeader(galleryActive)
            .replaceAll("\u00a7.", "");
        final int dot = h.indexOf('\u00b7');
        return dot < 0 ? h
            : h.substring(dot + 1)
                .trim();
    }

    /** One terminal line, wrapped at the kit's 180 px row (it wrapped under the scrollbar at the list's 186). */
    private static IWidget row(Supplier<String> text) {
        return IKey.dynamic(() -> text.get())
            .asWidget()
            .width(180)
            .marginBottom(2);
    }

    /** One terminal line that only appears while it has something to say. */
    private static IWidget row(Supplier<String> text, BooleanSupplier shown) {
        return IKey.dynamic(() -> text.get())
            .asWidget()
            .width(180)
            .marginBottom(2)
            .setEnabledIf(w -> shown.getAsBoolean());
    }

    @Override
    protected ListWidget<IWidget, ?> createTerminalTextWidget(PanelSyncManager syncManager, ModularPanel parent) {
        final BooleanSyncValue siloBuilt = syncManager.findSyncHandler("siloBuilt", BooleanSyncValue.class);
        final IntSyncValue tier = syncManager.findSyncHandler("siloTier", IntSyncValue.class);
        final IntSyncValue edge = syncManager.findSyncHandler("siloEdge", IntSyncValue.class);
        final BooleanSyncValue throttleOverride = syncManager
            .findSyncHandler("throttleOverride", BooleanSyncValue.class);
        final StringSyncValue modules = syncManager.findSyncHandler("modules", StringSyncValue.class);
        final StringSyncValue plantModules = syncManager.findSyncHandler("plantModules", StringSyncValue.class);
        final BooleanSyncValue ventStack = syncManager.findSyncHandler("ventStack", BooleanSyncValue.class);
        final BooleanSyncValue switchyard = syncManager.findSyncHandler("switchyard", BooleanSyncValue.class);
        final BooleanSyncValue derrick = syncManager.findSyncHandler("derrick", BooleanSyncValue.class);
        final BooleanSyncValue annex = syncManager.findSyncHandler("annex", BooleanSyncValue.class);
        final IntSyncValue derrickCycles = syncManager.findSyncHandler("derrickCycles", IntSyncValue.class);
        final IntSyncValue annexCycles = syncManager.findSyncHandler("annexCycles", IntSyncValue.class);
        final StringSyncValue moduleStall = syncManager.findSyncHandler("moduleStall", StringSyncValue.class);
        final LongSyncValue gridCeiling = syncManager.findSyncHandler("gridCeiling", LongSyncValue.class);
        final BooleanSyncValue gridCapEnabled = syncManager.findSyncHandler("gridCapEnabled", BooleanSyncValue.class);
        final BooleanSyncValue gridCapped = syncManager.findSyncHandler("gridCapped", BooleanSyncValue.class);
        final IntSyncValue rodsQueued = syncManager.findSyncHandler("rodsQueued", IntSyncValue.class);
        final IntSyncValue pillarGaps = syncManager.findSyncHandler("pillarGaps", IntSyncValue.class);
        final IntSyncValue propellantLitres = syncManager.findSyncHandler("propellantLitres", IntSyncValue.class);
        final IntSyncValue coolantLitres = syncManager.findSyncHandler("coolantLitres", IntSyncValue.class);
        final IntSyncValue columns = syncManager.findSyncHandler("fuelColumns", IntSyncValue.class);
        final IntSyncValue columnCap = syncManager.findSyncHandler("columnCap", IntSyncValue.class);
        final StringSyncValue fuelName = syncManager.findSyncHandler("fuelName", StringSyncValue.class);
        final IntSyncValue fuelMult = syncManager.findSyncHandler("fuelMult", IntSyncValue.class);
        final LongSyncValue fuelBase = syncManager.findSyncHandler("fuelBase", LongSyncValue.class);
        final StringSyncValue fuelMix = syncManager.findSyncHandler("fuelMix", StringSyncValue.class);
        final IntSyncValue throttleN = syncManager.findSyncHandler("throttleN", IntSyncValue.class);
        final LongSyncValue steamAfterSpine = syncManager.findSyncHandler("steamAfterSpine", LongSyncValue.class);
        final LongSyncValue liveDemand = syncManager.findSyncHandler("liveDemand", LongSyncValue.class);
        final LongSyncValue steamPerTick = syncManager.findSyncHandler("steamPerTick", LongSyncValue.class);
        final IntSyncValue heat = syncManager.findSyncHandler("heat", IntSyncValue.class);
        final IntSyncValue decaySeconds = syncManager.findSyncHandler("decaySeconds", IntSyncValue.class);
        final IntSyncValue radiationSeconds = syncManager.findSyncHandler("radiationSeconds", IntSyncValue.class);
        final BooleanSyncValue deckInstalled = syncManager.findSyncHandler("deckInstalled", BooleanSyncValue.class);
        final BooleanSyncValue cascadeMode = syncManager.findSyncHandler("cascadeMode", BooleanSyncValue.class);
        final IntSyncValue liveColumns = syncManager.findSyncHandler("liveColumns", IntSyncValue.class);
        final IntSyncValue totalColumns = syncManager.findSyncHandler("totalColumns", IntSyncValue.class);
        final BooleanSyncValue spineBuilt = syncManager.findSyncHandler("spineBuilt", BooleanSyncValue.class);
        final StringSyncValue spinePattern = syncManager.findSyncHandler("spinePattern", StringSyncValue.class);
        final IntSyncValue spineHousings = syncManager.findSyncHandler("spineHousings", IntSyncValue.class);
        final IntSyncValue spineSpeed = syncManager.findSyncHandler("spineSpeed", IntSyncValue.class);
        final IntSyncValue spineEff = syncManager.findSyncHandler("spineEff", IntSyncValue.class);
        final IntSyncValue spineSwirl = syncManager.findSyncHandler("spineSwirl", IntSyncValue.class);
        final BooleanSyncValue spiralBuilt = syncManager.findSyncHandler("spiralBuilt", BooleanSyncValue.class);
        final IntSyncValue injectors = syncManager.findSyncHandler("injectors", IntSyncValue.class);
        final IntSyncValue goodInjectors = syncManager.findSyncHandler("goodInjectors", IntSyncValue.class);
        final StringSyncValue propellant = syncManager.findSyncHandler("propellant", StringSyncValue.class);
        final IntSyncValue cycleProp = syncManager.findSyncHandler("cycleProp", IntSyncValue.class);
        final StringSyncValue chamberCoolant = syncManager.findSyncHandler("chamberCoolant", StringSyncValue.class);
        final IntSyncValue chamberDrain = syncManager.findSyncHandler("chamberDrain", IntSyncValue.class);
        final BooleanSyncValue chamberStarved = syncManager.findSyncHandler("chamberStarved", BooleanSyncValue.class);
        final BooleanSyncValue coolantReady = syncManager.findSyncHandler("coolantReady", BooleanSyncValue.class);
        final BooleanSyncValue injectorsDry = syncManager.findSyncHandler("injectorsDry", BooleanSyncValue.class);
        final IntSyncValue feedwaterGrade = syncManager.findSyncHandler("feedwaterGrade", IntSyncValue.class);
        final IntSyncValue rpm = syncManager.findSyncHandler("rpm", IntSyncValue.class);
        final IntSyncValue rpmLimit = syncManager.findSyncHandler("rpmLimitSetting", IntSyncValue.class);
        final IntSyncValue cyclesPerMinute = syncManager.findSyncHandler("cyclesPerMinute", IntSyncValue.class);
        final IntSyncValue bufferSlugs = syncManager.findSyncHandler("bufferSlugs", IntSyncValue.class);
        final IntSyncValue overruns = syncManager.findSyncHandler("overruns", IntSyncValue.class);
        final LongSyncValue overrunOffered = syncManager.findSyncHandler("overrunOffered", LongSyncValue.class);
        final LongSyncValue overrunCapacity = syncManager.findSyncHandler("overrunCapacity", LongSyncValue.class);
        final LongSyncValue overrunDynamo = syncManager.findSyncHandler("overrunDynamo", LongSyncValue.class);
        final LongSyncValue overrunLaser = syncManager.findSyncHandler("overrunLaser", LongSyncValue.class);
        final StringSyncValue holdReason = syncManager.findSyncHandler("holdReason", StringSyncValue.class);
        final BooleanSyncValue galleryBuilt = syncManager.findSyncHandler("galleryBuilt", BooleanSyncValue.class);
        final BooleanSyncValue galleryActive = syncManager.findSyncHandler("galleryActive", BooleanSyncValue.class);
        final IntSyncValue galleryStages = syncManager.findSyncHandler("galleryStages", IntSyncValue.class);
        final IntSyncValue rotorFactor = syncManager.findSyncHandler("rotorFactor", IntSyncValue.class);
        final StringSyncValue rotorWear = syncManager.findSyncHandler("rotorWear", StringSyncValue.class);
        final LongSyncValue euOutput = syncManager.findSyncHandler("euOutput", LongSyncValue.class);
        final LongSyncValue euDemand = syncManager.findSyncHandler("euDemand", LongSyncValue.class);
        final LongSyncValue euCeiling = syncManager.findSyncHandler("euCeiling", LongSyncValue.class);
        final LongSyncValue dynamoCap = syncManager.findSyncHandler("dynamoCap", LongSyncValue.class);
        final LongSyncValue laserCap = syncManager.findSyncHandler("laserCap", LongSyncValue.class);
        final IntSyncValue laserCount = syncManager.findSyncHandler("laserCount", IntSyncValue.class);
        final IntSyncValue laserLinked = syncManager.findSyncHandler("laserLinked", IntSyncValue.class);
        final IntSyncValue energyHatches = syncManager.findSyncHandler("energyHatches", IntSyncValue.class);
        final BooleanSyncValue euClamped = syncManager.findSyncHandler("euClamped", BooleanSyncValue.class);
        final LongSyncValue steamOutput = syncManager.findSyncHandler("steamOutput", LongSyncValue.class);
        final LongSyncValue progUptime = syncManager.findSyncHandler("progUptime", LongSyncValue.class);
        final LongSyncValue progBurnup = syncManager.findSyncHandler("progBurnup", LongSyncValue.class);
        final LongSyncValue progReproc = syncManager.findSyncHandler("progReproc", LongSyncValue.class);
        final LongSyncValue progPerfect = syncManager.findSyncHandler("progPerfect", LongSyncValue.class);
        final LongSyncValue treeNodes = syncManager.findSyncHandler("treeNodes", LongSyncValue.class);
        // The four counters in BTSMilestone ordinal order - the one shape every static
        // derivation in BTSProgression takes. Re-read on every frame, like every other row.
        final Supplier<long[]> progress = () -> new long[] { progUptime.getLongValue(), progBurnup.getLongValue(),
            progReproc.getLongValue(), progPerfect.getLongValue() };

        return super.createTerminalTextWidget(syncManager, parent)
            // --- REACTOR
            // #tr gtneverreset.nuclear.section.reactor
            // # REACTOR
            // # zh_CN 反应堆
            .child(section(translateToLocal("gtneverreset.nuclear.section.reactor"), () -> true))
            .child(row(NuclearPlantController::siloAbsentLine, () -> !siloBuilt.getBoolValue()))
            .child(
                row(
                    () -> NuclearPlantReadout.tierLine(
                        tier.getIntValue(),
                        edge.getIntValue(),
                        throttleN.getIntValue(),
                        throttleOverride.getBoolValue()),
                    siloBuilt::getBoolValue))
            .child(
                row(
                    () -> NuclearPlantReadout.supplyLine(
                        siloBuilt.getBoolValue(),
                        rodsQueued.getIntValue(),
                        pillarGaps.getIntValue(),
                        propellantLitres.getIntValue(),
                        coolantLitres.getIntValue())))
            // D-21: UNGATED, exactly like statusReport's. The tower inventory used to ride
            // the tail of tierLine, which is gated on siloBuilt - so a tower fault was
            // invisible on a bare platform, which is the state a player builds towers in and
            // the state where the only other panel (the Silo Control Block) does not exist
            // yet, because it IS one of the silo face's sockets.
            .child(row(() -> NuclearPlantReadout.towerLine(modules.getStringValue())))
            // D-17: the other four buildings, on the same terms and for the same reason - all
            // four are most likely to be built on a BARE PLATFORM, where this is the only panel
            // that exists (the Silo Control Block IS one of the silo face's sockets).
            .child(row(() -> NuclearPlantReadout.moduleLine(plantModules.getStringValue())))
            .child(
                row(
                    () -> NuclearPlantController.cascadeLine(
                        cascadeMode.getBoolValue(),
                        liveColumns.getIntValue(),
                        totalColumns.getIntValue(),
                        columns.getIntValue(),
                        columnCap.getIntValue(),
                        fuelName.getStringValue(),
                        steamPerTick.getLongValue()),
                    siloBuilt::getBoolValue))
            .child(
                row(
                    () -> NuclearPlantReadout.heatLine(
                        heat.getIntValue(),
                        decaySeconds.getIntValue(),
                        radiationSeconds.getIntValue(),
                        ventStack.getBoolValue()),
                    siloBuilt::getBoolValue))
            // The two feedstock modules and whatever is holding them up. Ungated on the
            // silo - a Derrick on a bare platform mines perfectly well - but hidden while
            // neither of them stands, which is most plants.
            // C2: ...unless there is a STALL to report, which is exactly the case where a module
            // has just been broken open with a committed batch inside it. The batch is being
            // HELD, not eaten, and the player can only know that if the line stays up.
            .child(
                row(
                    () -> NuclearPlantController.selfFuelLine(
                        derrick.getBoolValue(),
                        annex.getBoolValue(),
                        derrickCycles.getIntValue(),
                        annexCycles.getIntValue(),
                        moduleStall.getStringValue(),
                        progress.get(),
                        treeNodes.getLongValue()),
                    () -> derrick.getBoolValue() || annex.getBoolValue()
                        || !moduleStall.getStringValue()
                            .isEmpty()))
            // --- STEAM CHAIN
            // #tr gtneverreset.nuclear.section.steam
            // # STEAM CHAIN
            // # zh_CN 蒸汽系统
            .child(section(translateToLocal("gtneverreset.nuclear.section.steam"), siloBuilt::getBoolValue))
            .child(
                row(
                    () -> NuclearPlantReadout.spineLine(
                        spineBuilt.getBoolValue(),
                        spinePattern.getStringValue(),
                        spineHousings.getIntValue(),
                        spineSpeed.getIntValue(),
                        spineEff.getIntValue(),
                        spineSwirl.getIntValue()),
                    siloBuilt::getBoolValue))
            .child(
                row(
                    () -> NuclearPlantReadout.spiralLine(
                        spiralBuilt.getBoolValue(),
                        injectors.getIntValue(),
                        goodInjectors.getIntValue(),
                        propellant.getStringValue(),
                        cycleProp.getIntValue()),
                    siloBuilt::getBoolValue))
            .child(
                row(
                    () -> NuclearPlantReadout.coolantLine(
                        spiralBuilt.getBoolValue(),
                        chamberStarved.getBoolValue(),
                        coolantReady.getBoolValue(),
                        chamberCoolant.getStringValue(),
                        chamberDrain.getIntValue()),
                    siloBuilt::getBoolValue))
            // D-26: the feedwater grade, gated exactly as the controller's own statusReport()
            // gates it - a purified grade only. A plant on plain or distilled water sees no new
            // row at all, which is the visible half of "no water grade is ever mandatory".
            .child(
                row(
                    () -> NuclearPlantReadout.feedwaterLine(feedwaterGrade.getIntValue(), galleryActive.getBoolValue()),
                    () -> siloBuilt.getBoolValue() && feedwaterGrade.getIntValue() >= 1))
            // --- TURBINE
            // #tr gtneverreset.nuclear.section.turbine
            // # TURBINE
            // # zh_CN 汽轮机
            .child(section(translateToLocal("gtneverreset.nuclear.section.turbine"), siloBuilt::getBoolValue))
            .child(
                row(
                    () -> NuclearPlantReadout.rpmLine(
                        rpm.getIntValue(),
                        NuclearPlantController.operatingRedline(
                            BTSProgression.redlineRpm(
                                progress.get(),
                                treeNodes.getLongValue(),
                                NuclearPlantController.RPM_REDLINE),
                            rpmLimit.getIntValue()),
                        BTSProgression
                            .redlineRpm(progress.get(), treeNodes.getLongValue(), NuclearPlantController.RPM_REDLINE),
                        cyclesPerMinute.getIntValue(),
                        bufferSlugs.getIntValue()),
                    siloBuilt::getBoolValue))
            .child(
                row(
                    () -> NuclearPlantReadout.rotorLine(
                        galleryBuilt.getBoolValue(),
                        galleryStages.getIntValue(),
                        NuclearPlantController.GALLERY_STAGES,
                        rotorFactor.getIntValue(),
                        rotorWear.getStringValue()),
                    siloBuilt::getBoolValue))
            // The interlock's voice: WHY the fan is not accelerating (missing coolant
            // headroom, dry injectors, a missed slug). Absent while everything is fine.
            .child(
                row(
                    () -> NuclearPlantReadout.holdLine(holdReason.getStringValue()),
                    () -> !holdReason.getStringValue()
                        .isEmpty()))
            // --- OUTPUT
            // #tr gtneverreset.nuclear.section.output
            // # OUTPUT
            // # zh_CN 输出
            .child(section(translateToLocal("gtneverreset.nuclear.section.output"), siloBuilt::getBoolValue))
            .child(
                row(
                    () -> NuclearPlantReadout.outputLine(
                        galleryActive.getBoolValue(),
                        deckInstalled.getBoolValue(),
                        euOutput.getLongValue(),
                        euDemand.getLongValue(),
                        euClamped.getBoolValue(),
                        gridCapped.getBoolValue(),
                        steamOutput.getLongValue()),
                    siloBuilt::getBoolValue))
            .child(
                row(
                    () -> NuclearPlantController
                        .ceilingLine(euCeiling.getLongValue(), dynamoCap.getLongValue(), laserCap.getLongValue()),
                    galleryBuilt::getBoolValue))
            // D-25: the over-injection guard's MODE, directly under the ceiling it guards, and
            // gated exactly as the ceiling is so the GUI, both control blocks and the scanner
            // show it in the same states. NOT gated on the mode itself - a line that only
            // appeared in test mode could not warn anybody that they are armed.
            .child(
                row(
                    () -> NuclearPlantController.outputSafetyLine(
                        overruns.getIntValue(),
                        overrunOffered.getLongValue(),
                        overrunCapacity.getLongValue(),
                        overrunDynamo.getLongValue(),
                        overrunLaser.getLongValue()),
                    galleryBuilt::getBoolValue))
            // D-17: the grid soft cap, in whichever of its four states this plant is in, right
            // under the hatch ceiling it shares a Math.min with.
            .child(
                row(
                    () -> NuclearPlantController.switchyardLine(
                        switchyard.getBoolValue(),
                        gridCapEnabled.getBoolValue(),
                        liveDemand.getLongValue(),
                        euCeiling.getLongValue()),
                    galleryBuilt::getBoolValue))
            .child(
                row(
                    () -> NuclearPlantController.laserLine(laserCount.getIntValue(), laserLinked.getIntValue()),
                    galleryBuilt::getBoolValue))
            // C1/C5: a non-fatal note, not an error. The REACTOR never draws EU, so the line only
            // appears while a Derrick or an Annex stands (they draw through these sockets) and the
            // manifold is short of its four Energy Hatches (tidy B4).
            .child(
                row(
                    () -> NuclearPlantController.energyHatchNote(
                        true,
                        energyHatches.getIntValue(),
                        derrick.getBoolValue() || annex.getBoolValue()),
                    () -> galleryBuilt.getBoolValue() && energyHatches.getIntValue() < 4
                        && (derrick.getBoolValue() || annex.getBoolValue())))
            // --- MATH: the Water-Line-style derivation of the number above. Four numbered
            // steps from the pillars to the manifold, every factor carrying its CURRENT value,
            // then the one term that is costing the most and what to do about it.
            // R9: steps 3 and 4 are GENERATOR steps and get the export step instead when there
            // is no generator, so the panel never invents rotors it has nowhere to seat.
            // R1-B (B1): the gate is galleryACTIVE - housings AND rotors - which is what the
            // OUTPUT group's own line uses. Gating on galleryBuilt alone made the two groups
            // disagree on a formable plant: OUTPUT said "Steam export ... (no generator)" while
            // MATH printed the EU derivation right underneath it.
            // The group's title is too wide for one kit row: the SEC row says MATH, a grey line under it says
            // what the group derives ("how that EU/t is derived" / "how that steam figure is derived").
            // #tr gtneverreset.nuclear.section.math
            // # MATH
            // # zh_CN 计算过程
            .child(section(translateToLocal("gtneverreset.nuclear.section.math"), siloBuilt::getBoolValue))
            .child(
                row(
                    () -> EnumChatFormatting.GRAY + mathSubtitle(galleryActive.getBoolValue()),
                    siloBuilt::getBoolValue))
            .child(
                row(
                    () -> NuclearPlantController.mathSteamLine(
                        cascadeMode.getBoolValue(),
                        columns.getIntValue(),
                        fuelMult.getIntValue(),
                        throttleN.getIntValue(),
                        fuelBase.getLongValue(),
                        fuelMix.getStringValue(),
                        steamPerTick.getLongValue()),
                    siloBuilt::getBoolValue))
            .child(
                row(
                    () -> NuclearPlantController.mathSpineLine(
                        spineSpeed.getIntValue(),
                        spineEff.getIntValue(),
                        steamAfterSpine.getLongValue()),
                    siloBuilt::getBoolValue))
            .child(
                row(
                    () -> NuclearPlantController.mathTurbineLine(
                        rpm.getIntValue(),
                        rotorFactor.getIntValue(),
                        BTSProgression.outputMilli(progress.get()),
                        BTSProgression.upgradeMilli(treeNodes.getLongValue()),
                        // Derived CLIENT-side from the synced grade through the same static body
                        // the server's euDemandOf() call ran, so the factor this line prints is
                        // provably the factor the plant performed.
                        BTSWaterGrade.outputMilli(feedwaterGrade.getIntValue()),
                        liveDemand.getLongValue()),
                    () -> siloBuilt.getBoolValue() && galleryActive.getBoolValue()))
            .child(
                row(
                    () -> NuclearPlantController
                        .mathClampLine(liveDemand.getLongValue(), euCeiling.getLongValue(), gridCeiling.getLongValue()),
                    () -> siloBuilt.getBoolValue() && galleryActive.getBoolValue()))
            .child(
                row(
                    () -> NuclearPlantController.mathExportLine(spineSpeed.getIntValue(), steamOutput.getLongValue()),
                    () -> siloBuilt.getBoolValue() && !galleryActive.getBoolValue()))
            // B2: the weakest-term line takes every optional piece's BUILT flag, so it can
            // tell an UNTUNED Spine (wrench its housings) from an ABSENT one (build it first).
            .child(
                row(
                    () -> NuclearPlantController.mathLimiterLine(
                        spineBuilt.getBoolValue(),
                        spineHousings.getIntValue(),
                        spiralBuilt.getBoolValue(),
                        galleryBuilt.getBoolValue(),
                        galleryActive.getBoolValue(),
                        columns.getIntValue(),
                        columnCap.getIntValue(),
                        totalColumns.getIntValue(),
                        NuclearPlantController.avgFuelMilli(
                            cascadeMode.getBoolValue(),
                            columns.getIntValue(),
                            fuelMult.getIntValue(),
                            fuelBase.getLongValue()),
                        throttleN.getIntValue(),
                        // F7: the live cap, derived CLIENT-side from the same two synced values
                        // and the same static body the server's maxThrottle() calls (AXIS 1) -
                        // no thirtieth sync handle for a number four longs already determine.
                        BTSProgression.maxThrottle(progress.get(), treeNodes.getLongValue(), 24),
                        spineSpeed.getIntValue(),
                        spineEff.getIntValue(),
                        rpm.getIntValue(),
                        NuclearPlantController.operatingRedline(
                            BTSProgression.redlineRpm(
                                progress.get(),
                                treeNodes.getLongValue(),
                                NuclearPlantController.RPM_REDLINE),
                            rpmLimit.getIntValue()),
                        injectors.getIntValue(),
                        injectorsDry.getBoolValue(),
                        coolantReady.getBoolValue(),
                        rotorFactor.getIntValue(),
                        liveDemand.getLongValue(),
                        euCeiling.getLongValue(),
                        gridCeiling.getLongValue()),
                    siloBuilt::getBoolValue))
            // --- D-23 MILESTONES: the campaign record, in the same order and off the same
            // static formatters statusReport() uses, so the GUI, both control blocks and the
            // scanner cannot print three different tiers for the same line. UNGATED on the
            // silo - REPROCESSING accumulates on a bare platform's Derrick, and this is the
            // only panel that exists while a player is still building the silo.
            // #tr gtneverreset.nuclear.section.milestone
            // # MILESTONES
            // # zh_CN 里程碑
            .child(section(translateToLocal("gtneverreset.nuclear.section.milestone"), () -> true))
            .child(row(() -> BTSMilestone.milestoneLine(BTSMilestone.UPTIME, progUptime.getLongValue())))
            .child(row(() -> BTSMilestone.milestoneLine(BTSMilestone.BURNUP, progBurnup.getLongValue())))
            .child(row(() -> BTSMilestone.milestoneLine(BTSMilestone.REPROCESSING, progReproc.getLongValue())))
            .child(row(() -> BTSMilestone.milestoneLine(BTSMilestone.TURBINE, progPerfect.getLongValue())))
            .child(row(() -> BTSMilestone.milestoneSummaryLine(progress.get())))
            .child(row(() -> BTSMilestone.milestoneUnlockLine(progress.get())))
            // --- D-24 UPGRADES: what those points have been spent on, and what the purchases
            // are moving. Off the same two static formatters statusReport() calls, so the GUI,
            // both control blocks and the scanner print one tree. The graph itself lives on the
            // side panel behind the button in the gap row.
            .child(row(() -> BTSUpgrade.treeSummaryLine(treeNodes.getLongValue(), progress.get())))
            .child(row(() -> BTSUpgrade.treeEffectLine(treeNodes.getLongValue())));
    }

    /**
     * Tidy B1: the plant has no void protection, input separation, batch mode or recipe lock, so
     * GT's four left-hand gap buttons would only ever be greyed out. GT's own Tesla Tower GUI
     * hides them the same way. It also frees the row's width for the field labels below.
     */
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

    /** A short caption for the field drawn to its right (tidy B1), at 1.0 (controller-gui-spec.md 5.8). */
    private static IWidget fieldLabel(String langKey) {
        return IKey.lang(langKey)
            .asWidget()
            .marginLeft(4)
            .marginRight(2);
    }

    /**
     * The three editable fields, in the order they are DRAWN: [Tier] Build Tier on the left,
     * then [RPM] the RPM Limit, then [Rods] the control rods on the right, each with its caption
     * immediately to its left.
     * <p>
     * GT's gap row is {@code Flow.row().mainAxisAlignment(END)...reverseLayout(true)}, so the
     * flow lays its children out through a {@code ReversedList} - the LAST child added is the
     * LEFTMOST on screen. That is why the rods field is appended first and its caption straight
     * after it, and why the questbook's step 2 names Build Tier first: both describe the same
     * left-to-right strip. Add a child here and it lands on the LEFT of everything already in
     * the row.
     * <p>
     * Every field tooltip opens with a GOLD title and carries on in GRAY, the GT layout.
     */
    @Override
    protected Flow createRightPanelGapRow(ModularPanel parent, PanelSyncManager syncManager) {
        final BooleanSyncValue throttleOverride = syncManager
            .findSyncHandler("throttleOverride", BooleanSyncValue.class);
        final IntSyncValue throttleCircuitN = syncManager.findSyncHandler("throttleCircuitN", IntSyncValue.class);
        return super.createRightPanelGapRow(parent, syncManager).child(
            // D-23/D-24: the field's range is the full 1..36 because a MUI2 text field's bounds
            // are fixed when the widget is built, and the CLIENT does not get to decide what
            // this plant may do. setThrottleSetting clamps to the unlocked cap server-side and
            // the field re-syncs, so a plant with neither the BURNUP unlocks nor the tree's rod
            // nodes types 36 and lands on 24. That is the safe direction: a field offering a
            // value the server refuses, never a field refusing one the server would accept.
            // 36 is the absolute ceiling - 24 design + 6 from BURNUP T5/6/7 + 6 from the tree's
            // Rod Seals, Deep Burn Profile and Overpower Licence.
            new TextFieldWidget().formatAsInteger(true)
                .defaultNumber(24)
                .numbersInt(1, 36)
                .syncHandler("throttleSetting")
                // 22 (was 26): its 4 px went to the RPM field, whose "12,000" was cut at 34 (dev client round 1)
                .width(22)
                // Tidy B2: the tooltip is rebuilt while it is open, so a circuit dropped into
                // the controller slot shows up here at once.
                .tooltipDynamic(t -> {
                    // #tr beyondthestars.gui.throttle.title
                    // # Control Rods (1-36)
                    // # zh_CN 控制棒（1–36）
                    t.addLine(EnumChatFormatting.GOLD + translateToLocal("beyondthestars.gui.throttle.title"))
                // @formatter:off
                        // #tr beyondthestars.gui.throttle.tooltip
                        // # Rods N/24 set reactor power (24/24 = 100%). A Programmed Circuit in the controller overrides this field.
                        // # zh_CN 控制棒 N/24 决定反应堆功率（24/24 为满功率）。控制器中的编程电路可覆盖此设置。
                        // @formatter:on
                        .addLine(EnumChatFormatting.GRAY + translateToLocal("beyondthestars.gui.throttle.tooltip"))
                        // @formatter:off
                        // #tr beyondthestars.gui.throttle.milestone
                        // # Settings above 24/24 need the BURNUP milestones (T5 26/24, T6 28/24, T7 30/24) and the Upgrade Tree's rod nodes (Rod Seals, Deep Burn Profile, Overpower Licence: +2 each, up to 36/24). Until then the field clamps to what the plant has unlocked.
                        // # zh_CN 超过 24/24 需要燃耗里程碑（T5 为 26/24、T6 为 28/24、T7 为 30/24）和升级树中的控制棒升级（每项 +2，最多 36/24）。设置会限制在已解锁范围内。
                        // @formatter:on
                        .addLine(EnumChatFormatting.GRAY + translateToLocal("beyondthestars.gui.throttle.milestone"));
                    if (throttleOverride != null && throttleOverride.getBoolValue()) {
                        t.addLine(
                            EnumChatFormatting.YELLOW + translateToLocalFormatted(
                                // #tr beyondthestars.gui.throttle.override
                                // # A Programmed Circuit is setting rods %s/24 - remove it to use this field.
                                // # zh_CN 编程电路已将控制棒设为 %s/24。移除电路后才能使用此设置。
                                "beyondthestars.gui.throttle.override",
                                throttleCircuitN == null ? "?" : String.valueOf(throttleCircuitN.getIntValue())));
                    }
                })
                .tooltipAutoUpdate(true))
            // #tr beyondthestars.gui.throttle.label
            // # Rods
            // # zh_CN 控制棒
            .child(fieldLabel("beyondthestars.gui.throttle.label"))
            // F4: the RPM LIMIT, sitting next to the rods field because the two are the same
            // kind of control - an operating limit the player sets, held below a ceiling the
            // campaign raises. Range fixed at 12,000..19,500 for the same reason the rods field
            // is 1..36: a MUI2 field's bounds are decided when the widget is built and the
            // CLIENT does not get to decide what this plant may do. setRpmLimitSetting clamps
            // to the unlocked ceiling server-side and the field re-syncs.
            .child(
                new TextFieldWidget().formatAsInteger(true)
                    .defaultNumber(NuclearPlantController.RPM_REDLINE)
                    .numbersInt(NuclearPlantController.RPM_REDLINE, NuclearPlantController.RPM_LIMIT_MAX)
                    .syncHandler("rpmLimitSetting")
                    .width(38)
                    .tooltip(
                        // #tr beyondthestars.gui.rpmlimit.title
                        // # RPM Limit
                        // # zh_CN 转速限制
                        t -> t.addLine(EnumChatFormatting.GOLD + translateToLocal("beyondthestars.gui.rpmlimit.title"))
                            // #tr beyondthestars.gui.rpmlimit.tooltip
                            // # The redline the turbine is held to. 12,000 RPM is the design limit and the default.
                            // # zh_CN 汽轮机运行转速上限。设计值与默认值均为 12,000 RPM。
                            .addLine(EnumChatFormatting.GRAY + translateToLocal("beyondthestars.gui.rpmlimit.tooltip"))
                            .addLine(
                            // @formatter:off
                                // #tr beyondthestars.gui.rpmlimit.milestone
                                // # Settings above 12,000 need the TURBINE milestones (T5 13,500, T6 15,000) and the Upgrade Tree's Overspeed Certification (+10%) and Synchronous Condenser (+20%), up to 19,500. Coolant draw grows with the square of RPM: raise this only once the Spiral chamber can cool it, or the coolant interlock refuses cycles.
                                // # zh_CN 超过 12,000 RPM 需要汽轮机里程碑（T5 为 13,500，T6 为 15,000）及超速认证（+10%）和同步调相机（+20%）升级，最高 19,500。冷却液消耗随转速平方增长，冷却不足时无法开启循环。
                                // @formatter:on
                                EnumChatFormatting.GRAY + translateToLocal("beyondthestars.gui.rpmlimit.milestone"))))
            // #tr beyondthestars.gui.rpmlimit.label
            // # RPM
            // # zh_CN 转速
            .child(fieldLabel("beyondthestars.gui.rpmlimit.label"))
            .child(
                new TextFieldWidget().formatAsInteger(true)
                    .defaultNumber(1)
                    .numbersInt(1, 5)
                    .syncHandler("buildTierSetting")
                    .width(18)
                    .tooltip(
                        // #tr beyondthestars.gui.buildtier.title
                        // # Build Tier (1-5)
                        // # zh_CN 建造等级（1–5）
                        t -> t.addLine(EnumChatFormatting.GOLD + translateToLocal("beyondthestars.gui.buildtier.title"))
                            .addLine(
                            // @formatter:off
                                // #tr beyondthestars.gui.buildtier.tooltip
                                // # The Reactor Silo tier the hologram projector builds. A trigger stack of 2-5 overrides this. A standing silo is never re-tiered: dismantle it first.
                                // # zh_CN 全息投影仪使用的反应堆建造等级。手持数量 2–5 可覆盖此设置。已经建成的反应堆无法直接更改等级，请先拆除。
                                // @formatter:on
                                EnumChatFormatting.GRAY + translateToLocal("beyondthestars.gui.buildtier.tooltip"))))
            // #tr beyondthestars.gui.buildtier.label
            // # Tier
            // # zh_CN 等级
            .child(fieldLabel("beyondthestars.gui.buildtier.label"))
            // D-24: the upgrade tree opens on a panel of its own, so the controller's own layout
            // is untouched - this row is reverseLayout(true), so the last child added is the
            // LEFTMOST, and the three fields keep their places against the right edge. F8: that
            // panel is centred on the SCREEN rather than hung off this one's right edge, which
            // is what put two thirds of it off a 480x270 viewport at GUI Scale 4.
            .child(BTSUpgradeTreePanel.openButton(syncManager));
    }
}
