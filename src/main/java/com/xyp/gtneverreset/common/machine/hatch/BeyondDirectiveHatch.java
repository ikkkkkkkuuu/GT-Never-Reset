package com.xyp.gtneverreset.common.machine.hatch;

import static net.minecraft.util.StatCollector.translateToLocal;
import static net.minecraft.util.StatCollector.translateToLocalFormatted;

import java.util.Locale;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.ForgeDirection;

import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.xyp.gtneverreset.common.gui.modularui.BTSTip;
import com.xyp.gtneverreset.common.gui.modularui.hatch.DirectiveHatchGui;
import com.xyp.gtneverreset.common.machine.directive.DirectiveHost;
import com.xyp.gtneverreset.common.machine.directive.DirectiveSet;

import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.render.TextureFactory;
import gregtech.common.covers.Cover;
import gregtech.common.covers.CoverRedstoneTransmitterInternal;
import gregtech.common.covers.redstone.CoverAdvancedRedstoneTransmitterInternal;

/**
 * AUTOMATION PASS (plan item 18): the DIRECTIVE HATCH, MTE base+27 = 28127 (the id P4 reserved for it; one MTE for
 * every host, P4's Q-19 recommendation). It is GT's Grade-7 water Degasser Control Hatch pattern: once a second its
 * host tells it what it needs now as a 4-bit code ({@link DirectiveSet}), and the hatch puts that out as redstone, so
 * a machine can be run by plain redstone and logic gates, an AE2 export bus with a redstone card, GT covers, Steve's
 * Factory Manager or OpenComputers.
 * <ul>
 * <li><b>Where:</b> the Eye of Harmony's Sensor sockets ({@code n}) and the Kerr Ergosphere Engine's utility sockets
 * ({@code u}). A hatch adopts its host's first set when placed.</li>
 * <li><b>Output sets:</b> the code, one bit (15 / 0) or "any bit" ({@link DirectiveSet.Output}), optionally inverted,
 * on every side (GT's internal transmitter covers carry it, as on the Stellar Field Sensor Hatch). A comparator reads
 * the raw code.</li>
 * <li><b>Control sets:</b> the hatch emits nothing and reads the strongest redstone input (covers included); 1-15
 * sets the host's setpoint, 0 leaves it.</li>
 * <li><b>Window w</b> (1-60): the Eye's gauge band ±w, the Kerr's bolt reserve in minutes. Default 10.</li>
 * </ul>
 * Settings are saved in the tile (and survive a wrench through GT's own NBT); the code is not: the host re-pushes it,
 * and when the pushes stop (unformed and silent, unloaded) the output falls to 0 after {@link #STALE_TICKS}.
 */
public class BeyondDirectiveHatch extends MTEHatch {

    /** A code older than this (3 seconds) no longer drives the output. */
    public static final long STALE_TICKS = 60;
    public static final int WINDOW_MIN = 1, WINDOW_MAX = 60, WINDOW_DEFAULT = 10;

    private static final IIconContainer OVERLAY = Textures.BlockIcons
        .custom("gtneverreset:iconsets/OVERLAY_HATCH_DIRECTIVE");
    private static final IIconContainer OVERLAY_GLOW = Textures.BlockIcons
        .custom("gtneverreset:iconsets/OVERLAY_HATCH_DIRECTIVE_GLOW");

    // ------------------------------------------------------------------ settings (saved)
    private DirectiveSet set = DirectiveSet.EYE_TRIMS;
    private DirectiveSet.Output output = DirectiveSet.Output.CODE;
    private boolean invert;
    private int window = WINDOW_DEFAULT;

    // ------------------------------------------------------------------ live (the host re-pushes it every second)
    private DirectiveSet.Host host = DirectiveSet.Host.NONE;
    private int code;
    private int controlIn;
    private String controlLine = "";
    private final String[] labels = new String[4];
    private long lastPublish = Long.MIN_VALUE / 2;
    /** The comparator value last announced to the neighbours (-1: none yet; not saved). */
    private int lastComparator = -1;

    public BeyondDirectiveHatch(int aID, String aName, String aNameRegional) {
        super(aID, aName, aNameRegional, 11, 0, "Tells automation what the machine needs now, as redstone");
    }

    public BeyondDirectiveHatch(String aName, int aTier, String[] aDescription, ITexture[][][] aTextures) {
        super(aName, aTier, 0, aDescription, aTextures);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity aTileEntity) {
        return new BeyondDirectiveHatch(mName, mTier, mDescriptionArray, mTextures);
    }

    /**
     * Short form, details behind Shift; the full bit tables live in the hatch GUI, docs/automation.md and the
     * questbook.
     */
    @Override
    public String[] getDescription() {
        // #tr gtnr.bts.tooltip.directive.set_heading
        // # Sets
        // # zh_CN 信号组
        String setHeading = translateToLocal("gtnr.bts.tooltip.directive.set_heading");
        // #tr gtnr.bts.tooltip.directive.control_heading
        // # Control sets
        // # zh_CN 控制组
        String controlHeading = translateToLocal("gtnr.bts.tooltip.directive.control_heading");
        // #tr gtnr.bts.tooltip.directive.output_heading
        // # Outputs
        // # zh_CN 输出
        String outputHeading = translateToLocal("gtnr.bts.tooltip.directive.output_heading");
        // #tr gtnr.bts.tooltip.directive.wiring_heading
        // # Wiring a bit
        // # zh_CN 单比特接线
        String wiringHeading = translateToLocal("gtnr.bts.tooltip.directive.wiring_heading");

        return BTSTip.withDetails(
            new String[] {
                // #tr gtnr.bts.tooltip.directive.signal
                // # Tells automation what its machine needs, as redstone.
                // # zh_CN 通过红石信号告知自动化系统机器当前需要什么。
                translateToLocal("gtnr.bts.tooltip.directive.signal"),
                // #tr gtnr.bts.tooltip.directive.code
                // # A 4-bit code: bits %s add up; %s when quiet.
                // # zh_CN 信号为 4 位代码，%s 可叠加，空闲时为 %s。
                translateToLocalFormatted(
                    "gtnr.bts.tooltip.directive.code",
                    BTSTip.num("[1] [2] [4] [8]"),
                    BTSTip.num("0")),
                // #tr gtnr.bts.tooltip.directive.machines
                // # Fits the %s, the %s
                // # zh_CN 适用于%s、%s
                translateToLocalFormatted(
                    "gtnr.bts.tooltip.directive.machines",
                    BTSTip.term(translateToLocal("gtnr.machine.bts_eye_of_harmony.name")),
                    BTSTip.term(translateToLocal("gt.blockmachines.multimachine.gtneverreset.quasarengine.name"))),
                // #tr gtnr.bts.tooltip.directive.kerr
                // # and the %s.
                // # zh_CN 以及%s。
                translateToLocalFormatted(
                    "gtnr.bts.tooltip.directive.kerr",
                    BTSTip.term(translateToLocal("gtnr.machine.bts_kerr_engine.name"))),
                // #tr gtnr.bts.tooltip.directive.optional
                // # Optional on every machine. Updates once a second.
                // # zh_CN 均为可选仓室。每秒更新一次。
                translateToLocal("gtnr.bts.tooltip.directive.optional"),
                // #tr gtnr.bts.tooltip.directive.controls
                // # Right-click: pick the set, the output and the window.
                // # zh_CN 右击选择信号组、输出和窗口。
                BTSTip.hint(translateToLocal("gtnr.bts.tooltip.directive.controls")) },
            // #tr gtnr.bts.tooltip.directive.sets
            // # %s (the GUI names every bit live):
            // # zh_CN %s（界面会实时标注每一位）：
            translateToLocalFormatted("gtnr.bts.tooltip.directive.sets", BTSTip.heading(setHeading)),
            // #tr gtnr.bts.tooltip.directive.eye_sets
            // # %s: Trims, Status, Transition, Slots;
            // # zh_CN %s：微调、状态、跃迁和槽位。
            BTSTip.bullet(
                translateToLocalFormatted(
                    "gtnr.bts.tooltip.directive.eye_sets",
                    BTSTip.term(translateToLocal("gtnr.machine.bts_eye_of_harmony.name")))),
            // #tr gtnr.bts.tooltip.directive.eye_galaxy_sets
            // # from T7: Field, Events, Galaxy Transition.
            // # zh_CN T7 起还支持稳定场、事件和星系跃迁。
            BTSTip.bullet(translateToLocal("gtnr.bts.tooltip.directive.eye_galaxy_sets")),
            // #tr gtnr.bts.tooltip.directive.kerr_sets
            // # %s: Hole, Status.
            // # zh_CN %s：黑洞和状态。
            BTSTip.bullet(
                translateToLocalFormatted(
                    "gtnr.bts.tooltip.directive.kerr_sets",
                    BTSTip.term(translateToLocal("gtnr.machine.bts_kerr_engine.name")))),
            // #tr gtnr.bts.tooltip.directive.quasar_sets
            // # %s: Disc, Horizon (with a Supermassive Lattice).
            // # zh_CN %s：吸积盘和视界（后者需要超大质量格架）。
            BTSTip.bullet(
                translateToLocalFormatted(
                    "gtnr.bts.tooltip.directive.quasar_sets",
                    BTSTip.term(translateToLocal("gt.blockmachines.multimachine.gtneverreset.quasarengine.name")))),
            // #tr gtnr.bts.tooltip.directive.control_sets
            // # %s: redstone %s sets a value instead:
            // # zh_CN %s：通过红石强度 %s 设置数值。
            translateToLocalFormatted(
                "gtnr.bts.tooltip.directive.control_sets",
                BTSTip.heading(controlHeading),
                BTSTip.num("1-15")),
            // #tr gtnr.bts.tooltip.directive.control_values
            // # the Kerr setpoint, the Eye time dial or its HSM feed;
            // # zh_CN 例如克尔黑洞的目标质量、和谐之眼的时间倍率或超致密恒星混合物进料速率。
            BTSTip.bullet(translateToLocal("gtnr.bts.tooltip.directive.control_values")),
            // #tr gtnr.bts.tooltip.directive.control_universe
            // # the universe's yield (T10): bit %s star matter, bit %s planets on; %s holds both off.
            // # zh_CN 宇宙产量（T10）：%s 开启恒星物质产出，%s 开启行星产出，%s 同时关闭两项。
            BTSTip.bullet(
                translateToLocalFormatted(
                    "gtnr.bts.tooltip.directive.control_universe",
                    BTSTip.num(1),
                    BTSTip.num(2),
                    BTSTip.num(4))),
            // #tr gtnr.bts.tooltip.directive.one_per_set
            // # One control hatch per set: with two, the last one wins.
            // # zh_CN 每组仅需一个控制仓。如果装了两个，以最后生效的为准。
            translateToLocal("gtnr.bts.tooltip.directive.one_per_set"),
            // #tr gtnr.bts.tooltip.directive.outputs
            // # %s: the whole code, one bit, or any bit; invertible.
            // # zh_CN %s：可输出完整代码、指定一位或任一位，支持反相。
            translateToLocalFormatted("gtnr.bts.tooltip.directive.outputs", BTSTip.heading(outputHeading)),
            // #tr gtnr.bts.tooltip.directive.window
            // # Window %s (default %s): the Eye gauge band,
            // # zh_CN 窗口范围为 %s（默认 %s），决定和谐之眼仪表的变动区间、
            translateToLocalFormatted(
                "gtnr.bts.tooltip.directive.window",
                BTSTip.num(WINDOW_MIN + "-" + WINDOW_MAX),
                BTSTip.num(WINDOW_DEFAULT)),
            // #tr gtnr.bts.tooltip.directive.window_other
            // # the Kerr bolt reserve in minutes, or the quasar E band.
            // # zh_CN 克尔螺栓的储备分钟数，或类星体 E 值的区间。
            translateToLocal("gtnr.bts.tooltip.directive.window_other"),
            // #tr gtnr.bts.tooltip.directive.wiring
            // # %s: a Machine Controller cover plus a
            // # zh_CN %s：可使用机器控制覆盖板搭配
            translateToLocalFormatted("gtnr.bts.tooltip.directive.wiring", BTSTip.heading(wiringHeading)),
            // #tr gtnr.bts.tooltip.directive.wiring_fluid
            // # Fluid Regulator cover on the feed tank, or an AE2 export
            // # zh_CN 供料储罐上的流体调节覆盖板，或使用带红石卡的
            translateToLocal("gtnr.bts.tooltip.directive.wiring_fluid"),
            // #tr gtnr.bts.tooltip.directive.wiring_ae
            // # bus with a redstone card. Comparators read the code.
            // # zh_CN AE2 输出总线。红石比较器可读取代码。
            translateToLocal("gtnr.bts.tooltip.directive.wiring_ae"));
    }

    // ------------------------------------------------------------------ the host's side

    /** Called by the host once a second (server side) with itself. */
    public void publish(DirectiveHost from) {
        final IGregTechTileEntity base = getBaseMetaTileEntity();
        if (base == null || !base.isServerSide() || from == null) return;
        lastPublish = base.getTimer();
        host = from.directiveHost();
        if (set.host != host) set = DirectiveSet.first(host);
        for (int i = 0; i < labels.length; i++) labels[i] = from.directiveBitLabel(set, i);
        if (set.control) {
            code = 0;
            controlIn = base.getStrongestRedstone();
            if (controlIn > 0) from.directiveControl(set, controlIn);
            controlLine = from.directiveControlLine(set);
        } else {
            controlIn = 0;
            controlLine = "";
            code = from.directiveCode(set, window) & 15;
        }
    }

    private boolean fresh() {
        final IGregTechTileEntity base = getBaseMetaTileEntity();
        return base != null && base.getTimer() - lastPublish <= STALE_TICKS;
    }

    /** The host's last code (0 once stale, or on a control set). */
    public int currentCode() {
        return fresh() && !set.control ? code : 0;
    }

    /** The redstone this hatch drives now on every side. */
    public int currentOutput() {
        if (set.control || !fresh()) return 0;
        final int v = output.apply(code);
        return invert ? 15 - v : v;
    }

    @Override
    public void onPostTick(IGregTechTileEntity aBaseMetaTileEntity, long aTick) {
        super.onPostTick(aBaseMetaTileEntity, aTick);
        if (!aBaseMetaTileEntity.isServerSide()) return;
        final byte strength = (byte) currentOutput();
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) emit(aBaseMetaTileEntity, side, strength);
        aBaseMetaTileEntity.setActive(fresh() && (set.control ? controlIn > 0 : code != 0));
        // GT tells the neighbours only when a redstone output changes; in Bit n / Any mode the code can change with
        // the output steady, so a comparator reading the raw code would go stale without this (B-72)
        final int comparator = currentCode();
        if (comparator != lastComparator) {
            lastComparator = comparator;
            aBaseMetaTileEntity.issueBlockUpdate();
        }
    }

    /**
     * As the Stellar Field Sensor Hatch: GT's internal transmitter covers carry the signal, other covers keep theirs.
     */
    private static void emit(IGregTechTileEntity base, ForgeDirection side, byte strength) {
        final Cover cover = base.getCoverAtSide(side);
        if (cover instanceof CoverRedstoneTransmitterInternal
            || cover instanceof CoverAdvancedRedstoneTransmitterInternal) {
            base.setOutputRedstoneSignal(side, strength);
        } else {
            base.setInternalOutputRedstoneSignal(side, strength);
        }
    }

    /** A comparator against the hatch reads the raw code (0 on a control set or when stale). */
    @Override
    public byte getComparatorValue(ForgeDirection side) {
        return (byte) currentCode();
    }

    // ------------------------------------------------------------------ settings (GUI, OpenComputers, bench)

    /**
     * A setting changed (GUI, OpenComputers, bench): mark the chunk for saving. GT does that only for inventory
     * changes, so a setting changed with nothing else happening in the chunk was lost on a restart (B-71).
     */
    private void settingsChanged() {
        final IGregTechTileEntity base = getBaseMetaTileEntity();
        if (base != null) base.markDirty();
    }

    public DirectiveSet getSet() {
        return set;
    }

    public void setSet(DirectiveSet s) {
        if (s != null) set = s;
        settingsChanged();
    }

    public int getSetOrdinal() {
        return set.ordinal();
    }

    public void setSetOrdinal(int ordinal) {
        set = DirectiveSet.VALUES[Math.floorMod(ordinal, DirectiveSet.VALUES.length)];
        settingsChanged();
    }

    /** The GUI's cycle: the next set of the host the hatch sits in (any set while it has none). */
    public void cycleSet() {
        if (host == DirectiveSet.Host.NONE) setSetOrdinal(set.ordinal() + 1);
        else set = (set.host == host ? set : DirectiveSet.first(host)).next();
        settingsChanged();
    }

    public DirectiveSet.Output getOutput() {
        return output;
    }

    public void setOutput(DirectiveSet.Output o) {
        if (o != null) output = o;
        settingsChanged();
    }

    public int getOutputOrdinal() {
        return output.ordinal();
    }

    public void setOutputOrdinal(int ordinal) {
        output = DirectiveSet.Output.of(ordinal);
        settingsChanged();
    }

    public boolean isInvert() {
        return invert;
    }

    public void setInvert(boolean invert) {
        this.invert = invert;
        settingsChanged();
    }

    public int getWindow() {
        return window;
    }

    public void setWindow(int w) {
        window = Math.max(WINDOW_MIN, Math.min(WINDOW_MAX, w));
        settingsChanged();
    }

    public DirectiveSet.Host getHost() {
        return fresh() ? host : DirectiveSet.Host.NONE;
    }

    /** The control input last read (0..15), 0 on an output set. */
    public int getControlIn() {
        return fresh() ? controlIn : 0;
    }

    /** Bit {@code i}'s label (0..3) as the host names it, or the set's default. */
    public String label(int i) {
        final String l = labels[i];
        return l == null || l.isEmpty() ? set.bit(i) : l;
    }

    /** The bits of the current code by name, e.g. "Helium, Super Coolant", or "none". */
    public String bitsLine() {
        final int c = currentCode();
        if (c == 0) return "none";
        final StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            if ((c & (1 << i)) == 0) continue;
            if (sb.length() > 0) sb.append(", ");
            sb.append(label(i));
        }
        return sb.toString();
    }

    /** One line for the GUI, the host's scanner and the bench. */
    /** Bench: the settings alone ("set EYE_STATUS, output BIT_3, invert true, w 25"). */
    public String settingsLine() {
        return "set " + set.name() + ", output " + output.name() + ", invert " + invert + ", w " + window;
    }

    public String statusLine() {
        if (!fresh()) {
            return set.label + ": no machine reporting (place it in an Eye n, a Kerr u or a Quasar d socket)";
        }
        if (set.control) {
            return String.format(
                Locale.ROOT,
                "%s: input %d%s",
                set.label,
                controlIn,
                controlLine.isEmpty() ? "" : " -> " + controlLine);
        }
        return String.format(
            Locale.ROOT,
            "%s: code %d (%s), %s%s -> %d",
            set.label,
            currentCode(),
            bitsLine(),
            output.label,
            invert ? ", inverted" : "",
            currentOutput());
    }

    /** What a control set drives now, as the host words it ("" on an output set or when stale; GUI, bench). */
    public String getControlLine() {
        return fresh() && set.control ? controlLine : "";
    }

    // ------------------------------------------------------------------ GT plumbing (as the sensor hatch)

    @Override
    public boolean isValidSlot(int aIndex) {
        return false;
    }

    @Override
    public boolean isFacingValid(ForgeDirection facing) {
        return true;
    }

    @Override
    public boolean allowGeneralRedstoneOutput() {
        return true;
    }

    @Override
    public boolean allowPullStack(IGregTechTileEntity aBaseMetaTileEntity, int aIndex, ForgeDirection side,
        ItemStack aStack) {
        return false;
    }

    @Override
    public boolean allowPutStack(IGregTechTileEntity aBaseMetaTileEntity, int aIndex, ForgeDirection side,
        ItemStack aStack) {
        return false;
    }

    @Override
    public boolean onRightclick(IGregTechTileEntity aBaseMetaTileEntity, EntityPlayer aPlayer, ForgeDirection side,
        float aX, float aY, float aZ) {
        openGui(aPlayer);
        return true;
    }

    @Override
    public void saveNBTData(NBTTagCompound aNBT) {
        super.saveNBTData(aNBT);
        writeSettings(aNBT);
    }

    /** QM-05: the settings travel with a wrenched hatch too (GT's own setItemNBT writes nothing). */
    @Override
    public void setItemNBT(NBTTagCompound aNBT) {
        super.setItemNBT(aNBT);
        writeSettings(aNBT);
    }

    /** The one writer of the settings, for the tile and the item (loadNBTData reads both). */
    private void writeSettings(NBTTagCompound aNBT) {
        aNBT.setString("btsDirSet", set.name());
        aNBT.setInteger("btsDirOutput", output.ordinal());
        aNBT.setBoolean("btsDirInvert", invert);
        aNBT.setInteger("btsDirWindow", window);
    }

    @Override
    public void loadNBTData(NBTTagCompound aNBT) {
        super.loadNBTData(aNBT);
        final DirectiveSet s = DirectiveSet.parse(aNBT.getString("btsDirSet"));
        if (s != null) set = s;
        output = DirectiveSet.Output.of(aNBT.getInteger("btsDirOutput"));
        invert = aNBT.getBoolean("btsDirInvert");
        setWindow(aNBT.hasKey("btsDirWindow") ? aNBT.getInteger("btsDirWindow") : WINDOW_DEFAULT);
    }

    @Override
    public ITexture[] getTexturesActive(ITexture aBaseTexture) {
        return new ITexture[] { aBaseTexture, TextureFactory.of(OVERLAY), TextureFactory.builder()
            .addIcon(OVERLAY_GLOW)
            .glow()
            .build() };
    }

    @Override
    public ITexture[] getTexturesInactive(ITexture aBaseTexture) {
        return new ITexture[] { aBaseTexture, TextureFactory.of(OVERLAY) };
    }

    @Override
    protected boolean useMui2() {
        return true;
    }

    @Override
    public ModularPanel buildUI(PosGuiData data, PanelSyncManager syncManager, UISettings uiSettings) {
        return new DirectiveHatchGui(this).build(data, syncManager, uiSettings);
    }
}
