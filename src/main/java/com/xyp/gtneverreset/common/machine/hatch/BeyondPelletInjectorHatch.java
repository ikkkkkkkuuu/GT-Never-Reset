package com.xyp.gtneverreset.common.machine.hatch;

import static net.minecraft.util.StatCollector.translateToLocal;
import static net.minecraft.util.StatCollector.translateToLocalFormatted;

import java.util.Locale;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.common.gui.modularui.BTSTip;
import com.xyp.gtneverreset.common.item.items.beyondthestars.SLP5Items;
import com.xyp.gtneverreset.common.machine.eye.field.AttractorField;
import com.xyp.gtneverreset.common.machine.eye.star.EyeAttractor;

import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchInputBus;

/**
 * P5: the Pellet Injector Hatch (MTE 28128; p5-t9-t10.md §3.3), the Eye of Harmony's pellet beam. An input bus for the
 * top collar of the T9 collimator stack: it holds Gated Pellets (any grade; it fires the highest it holds, or the grade
 * locked here) and an Injector Barrel (any slot; never consumed) whose Mk sets the cap, 4 / 8 / 16 pellets per second.
 * The rate is the Junction formula on the injector's own Burst Control Hatch (the other top-collar socket):
 * {@code n = cap · clamp(c + k·(s/15 − 0.5), 0, 1)}; the centre c is "auto" (ρ = 1 at V = 0) or set here, the gain k
 * defaults to 1. The Eye reads it once a field second and draws whole pellets; below T9 it fires only for the Deep
 * Link's test fire.
 * <p>
 * Settings (grade lock, centre, gain) are tile NBT and kept on the item when wrenched; the screwdriver cycles the grade
 * lock, OpenComputers and the Eye's GUI set all three.
 */
public class BeyondPelletInjectorHatch extends MTEHatchInputBus {

    /** 4 × 4 pellet slots (a barrel goes in any of them). */
    public static final int SLOTS = 16;

    /** 0 = fire the highest grade in stock, 1..3 = Magnetar / Ergomatter / Superdense only. */
    private int lockedGrade;
    private boolean centreAuto = true;
    private double centre = 0.5, gain = 1;

    public BeyondPelletInjectorHatch(int aID, String aName, String aNameRegional) {
        super(aID, aName, aNameRegional, 13, SLOTS, new String[] { "Fires pellets into the Great Attractor." });
    }

    public BeyondPelletInjectorHatch(String aName, int aTier, String[] aDescription, ITexture[][][] aTextures) {
        super(aName, aTier, SLOTS, aDescription, aTextures);
    }

    @Override
    public gregtech.api.metatileentity.MetaTileEntity newMetaEntity(IGregTechTileEntity aTileEntity) {
        return new BeyondPelletInjectorHatch(mName, mTier, mDescriptionArray, mTextures);
    }

    @Override
    public String[] getDescription() {
        // #tr gtnr.bts.tooltip.pellet_injector.pellets_heading
        // # Pellets
        // # zh_CN 弹丸
        String pelletsHeading = translateToLocal("gtnr.bts.tooltip.pellet_injector.pellets_heading");
        // #tr gtnr.bts.tooltip.pellet_injector.rate_heading
        // # Rate
        // # zh_CN 射速
        String rateHeading = translateToLocal("gtnr.bts.tooltip.pellet_injector.rate_heading");
        // #tr gtnr.bts.tooltip.pellet_injector.hold_heading
        // # Hold rating
        // # zh_CN 约束等级
        String holdHeading = translateToLocal("gtnr.bts.tooltip.pellet_injector.hold_heading");

        return BTSTip.withDetails(
            new String[] {
                // #tr gtnr.bts.tooltip.pellet_injector.purpose
                // # Fires pellets into the Great Attractor. Higher-GeV pellets hold bigger flows.
                // # zh_CN 向巨引源发射弹丸。弹丸能量越高，就越能约束较大的星系流。
                translateToLocal("gtnr.bts.tooltip.pellet_injector.purpose"),
                // #tr gtnr.bts.tooltip.pellet_injector.location
                // # Goes on the top collar of the Eye's T9 collimator stack.
                // # zh_CN 安装在和谐之眼 T9 准直塔的顶部环带。
                translateToLocal("gtnr.bts.tooltip.pellet_injector.location"),
                // #tr gtnr.bts.tooltip.pellet_injector.barrel_rate
                // # Rate cap by barrel: Mk I %s, Mk II %s, Mk III %s pellets/s.
                // # zh_CN 射速由炮管型号决定：Mk I 为 %s，Mk II 为 %s，Mk III 为 %s 发/秒。
                translateToLocalFormatted(
                    "gtnr.bts.tooltip.pellet_injector.barrel_rate",
                    BTSTip.num(4),
                    BTSTip.num(8),
                    BTSTip.num(16)),
                // #tr gtnr.bts.tooltip.pellet_injector.tier_gate
                // # Ignored below Eye T9 except for the Deep Link test fire.
                // # zh_CN 和谐之眼低于 T9 时不发射弹丸，深空链路试射除外。
                translateToLocal("gtnr.bts.tooltip.pellet_injector.tier_gate"),
                // #tr gtnr.bts.tooltip.pellet_injector.screwdriver
                // # Screwdriver: lock the grade fired.
                // # zh_CN 用螺丝刀锁定发射的弹丸等级。
                BTSTip.hint(translateToLocal("gtnr.bts.tooltip.pellet_injector.screwdriver")) },
            // #tr gtnr.bts.tooltip.pellet_injector.pellets
            // # %s: Magnetar %s, Ergomatter %s, Superdense %s.
            // # zh_CN %s：磁星 %s，能层物质 %s，超致密能层物质 %s。
            translateToLocalFormatted(
                "gtnr.bts.tooltip.pellet_injector.pellets",
                BTSTip.heading(pelletsHeading),
                BTSTip.num("1.25 EeV"),
                BTSTip.num("5 EeV"),
                BTSTip.num("20 EeV")),
            // #tr gtnr.bts.tooltip.pellet_injector.rate
            // # %s: pellets/s = cap x clamp(c + k (s/15 - 0.5)),
            // # zh_CN %s：每秒弹丸数 = 上限 × clamp(c + k × (s/15 − 0.5))。
            translateToLocalFormatted("gtnr.bts.tooltip.pellet_injector.rate", BTSTip.heading(rateHeading)),
            // #tr gtnr.bts.tooltip.pellet_injector.redstone
            // # s from the Burst Control Hatch beside it (mode Pellet beam).
            // # zh_CN s 是相邻伽马暴控制仓在弹丸束模式下的红石信号。
            translateToLocal("gtnr.bts.tooltip.pellet_injector.redstone"),
            // #tr gtnr.bts.tooltip.pellet_injector.regulation
            // # c auto fires rho 1 at V 0; k defaults to %s.
            // # zh_CN V 为 0 时，c 自动将发射强度维持在 ρ = 1，k 默认为 %s。
            translateToLocalFormatted("gtnr.bts.tooltip.pellet_injector.regulation", BTSTip.num(1)),
            // #tr gtnr.bts.tooltip.pellet_injector.hold_rating
            // # %s: clamp(floor(4 (rho_max - 2)), 0, 12),
            // # zh_CN %s：clamp(floor(4 × (ρ_max − 2)), 0, 12)。
            translateToLocalFormatted("gtnr.bts.tooltip.pellet_injector.hold_rating", BTSTip.heading(holdHeading)),
            // #tr gtnr.bts.tooltip.pellet_injector.max_flow
            // # rho_max = cap x GeV / 10^10. The largest Galactic Flow it holds.
            // # zh_CN ρ_max = 射速上限 × GeV / 10^10，决定所能约束的最大星系流。
            translateToLocal("gtnr.bts.tooltip.pellet_injector.max_flow"),
            // #tr gtnr.bts.tooltip.pellet_injector.example
            // # Superdense on Mk I: rho_max %s, rating %s.
            // # zh_CN Mk I 炮管使用超致密弹丸时，ρ_max 为 %s，约束等级为 %s。
            translateToLocalFormatted("gtnr.bts.tooltip.pellet_injector.example", BTSTip.num(8), BTSTip.num(12)));
    }

    @Override
    public boolean allowSelectCircuit() {
        return false;
    }

    /** Only Gated Pellets and Injector Barrels go in. */
    @Override
    public boolean allowPutStack(IGregTechTileEntity aBaseMetaTileEntity, int aIndex, ForgeDirection side,
        ItemStack aStack) {
        return (SLP5Items.pelletGrade(aStack) > 0 || SLP5Items.barrelTier(aStack) > 0)
            && super.allowPutStack(aBaseMetaTileEntity, aIndex, side, aStack);
    }

    // ------------------------------------------------------------------ what the Eye reads

    /** The best Injector Barrel in the slots (1..3), 0 none. */
    public int barrelMk() {
        int best = 0;
        for (int i = 0; i < SLOTS; i++) best = Math.max(best, SLP5Items.barrelTier(mInventory[i]));
        return best;
    }

    /** Pellets of a grade (1..3) in the slots. */
    public long pellets(int grade) {
        long n = 0;
        for (int i = 0; i < SLOTS; i++) {
            final ItemStack s = mInventory[i];
            if (s != null && s.stackSize > 0 && SLP5Items.pelletGrade(s) == grade) n += s.stackSize;
        }
        return n;
    }

    /** Takes up to {@code count} pellets of a grade; returns how many. */
    public long takePellets(int grade, long count) {
        long got = 0;
        for (int i = 0; i < SLOTS && got < count; i++) {
            final ItemStack s = mInventory[i];
            if (s == null || s.stackSize <= 0 || SLP5Items.pelletGrade(s) != grade) continue;
            final int t = (int) Math.min(s.stackSize, count - got);
            s.stackSize -= t;
            got += t;
            if (s.stackSize <= 0) mInventory[i] = null;
        }
        if (got > 0) {
            updateSlots();
            final IGregTechTileEntity base = getBaseMetaTileEntity();
            if (base != null) base.markDirty();
        }
        return got;
    }

    public int lockedGrade() {
        return lockedGrade;
    }

    public boolean centreAuto() {
        return centreAuto;
    }

    public double centre() {
        return centre;
    }

    public double gain() {
        return gain;
    }

    /** OpenComputers / the Eye's GUI: the grade lock (0 auto, 1..3). */
    public void setLockedGrade(int g) {
        lockedGrade = Math.max(0, Math.min(3, g));
        changed();
    }

    /** OpenComputers / the Eye's GUI: the centre (NaN or negative: auto) and the gain (0..4). */
    public void setBeam(double c, double k) {
        if (Double.isNaN(c) || c < 0) centreAuto = true;
        else {
            centreAuto = false;
            centre = Math.max(0, Math.min(1, c));
        }
        if (!Double.isNaN(k)) gain = Math.max(0, Math.min(4, k));
        changed();
    }

    private void changed() {
        final IGregTechTileEntity base = getBaseMetaTileEntity();
        if (base != null) base.markDirty();
    }

    /** One status line (scanner, the Eye's GUI). */
    public String statusLine() {
        final int mk = barrelMk();
        final StringBuilder sb = new StringBuilder();
        sb.append(mk > 0 ? "barrel Mk " + mk + " (" + AttractorField.cap(mk) + " /s)" : "no barrel");
        for (int g = 3; g >= 1; g--) {
            final long n = pellets(g);
            if (n > 0) sb.append(", ")
                .append(EyeAttractor.gradeName(g))
                .append(' ')
                .append(n);
        }
        sb.append(lockedGrade > 0 ? ", locked to " + EyeAttractor.gradeName(lockedGrade) : ", highest grade first");
        sb.append(centreAuto ? ", centre auto" : String.format(Locale.ROOT, ", centre %.3f", centre));
        sb.append(String.format(Locale.ROOT, ", gain %.2f", gain));
        return sb.toString();
    }

    @Override
    public void onScrewdriverRightClick(ForgeDirection side, EntityPlayer aPlayer, float aX, float aY, float aZ,
        ItemStack aTool) {
        lockedGrade = (lockedGrade + 1) % 4;
        changed();
        if (aPlayer != null) aPlayer.addChatComponentMessage(
            new ChatComponentText(
                "Pellet Injector: " + (lockedGrade == 0 ? "fires the highest grade in stock"
                    : "fires " + EyeAttractor.gradeName(lockedGrade) + " pellets only")));
    }

    // ------------------------------------------------------------------ NBT (tile and item: trap 2)

    private void writeSettings(NBTTagCompound nbt) {
        nbt.setByte("btsInjGrade", (byte) lockedGrade);
        nbt.setBoolean("btsInjAuto", centreAuto);
        nbt.setDouble("btsInjCentre", centre);
        nbt.setDouble("btsInjGain", gain);
    }

    @Override
    public void saveNBTData(NBTTagCompound aNBT) {
        super.saveNBTData(aNBT);
        writeSettings(aNBT);
    }

    @Override
    public void setItemNBT(NBTTagCompound aNBT) {
        super.setItemNBT(aNBT);
        writeSettings(aNBT);
    }

    @Override
    public void loadNBTData(NBTTagCompound aNBT) {
        super.loadNBTData(aNBT);
        if (!aNBT.hasKey("btsInjAuto")) return;
        lockedGrade = Math.max(0, Math.min(3, aNBT.getByte("btsInjGrade")));
        centreAuto = aNBT.getBoolean("btsInjAuto");
        centre = Math.max(0, Math.min(1, aNBT.getDouble("btsInjCentre")));
        gain = aNBT.hasKey("btsInjGain") ? Math.max(0, Math.min(4, aNBT.getDouble("btsInjGain"))) : 1;
    }
}
