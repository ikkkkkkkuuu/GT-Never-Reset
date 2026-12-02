package com.xyp.gtneverreset.common.machine.hatch;

import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_HEAT_EXCHANGER;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_HEAT_EXCHANGER_ACTIVE;

import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.common.gui.modularui.BTSTip;

import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.CommonBaseMetaTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.render.TextureFactory;

public class MTEHatchSpineSensor extends MTEHatch {

    private static final byte HIGH_SIGNAL = 15;

    private long pulseUntil;

    public MTEHatchSpineSensor(int id, String name, String regionalName) {
        super(id, name, regionalName, 4, 0, new String[0]);
    }

    private MTEHatchSpineSensor(String name, int tier, String[] description, ITexture[][][] textures) {
        super(name, tier, 0, description, textures);
    }

    @Override
    public MetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new MTEHatchSpineSensor(mName, mTier, mDescriptionArray, mTextures);
    }

    /** Emits on the accepted cycle's tick, regardless of this hatch's position in the tile tick order. */
    public void pulse(int ticks) {
        IGregTechTileEntity base = getBaseMetaTileEntity();
        if (base == null || !base.isServerSide()) return;
        pulseUntil = base.getWorld()
            .getTotalWorldTime() + ticks;
        setSignal(base, HIGH_SIGNAL);
        if (base instanceof CommonBaseMetaTileEntity tile) tile.doBlockUpdateServer();
    }

    @Override
    public void onPostTick(IGregTechTileEntity base, long tick) {
        super.onPostTick(base, tick);
        if (!base.isServerSide()) return;
        byte strength = base.getWorld()
            .getTotalWorldTime() < pulseUntil ? HIGH_SIGNAL : 0;
        setSignal(base, strength);
    }

    @Override
    public boolean allowGeneralRedstoneOutput() {
        return true;
    }

    @Override
    public boolean isFacingValid(ForgeDirection facing) {
        return true;
    }

    @Override
    public ITexture[] getTexturesActive(ITexture baseTexture) {
        return new ITexture[] { baseTexture, TextureFactory.of(OVERLAY_FRONT_HEAT_EXCHANGER_ACTIVE) };
    }

    @Override
    public ITexture[] getTexturesInactive(ITexture baseTexture) {
        return new ITexture[] { baseTexture, TextureFactory.of(OVERLAY_FRONT_HEAT_EXCHANGER) };
    }

    @Override
    public String[] getDescription() {
        return new String[] {
            // #tr gtneverreset.beyond_the_stars.spine_sensor.tooltip.echo
            // # Redstone echo of the turbine cycles.
            // # zh_CN 发出与汽轮机循环同步的红石信号。
            StatCollector.translateToLocal("gtneverreset.beyond_the_stars.spine_sensor.tooltip.echo"),
            // #tr gtneverreset.beyond_the_stars.spine_sensor.tooltip.pulse
            // # Pulses %s ticks on every accepted cycle.
            // # zh_CN 每次成功启动循环时发出持续 %s 刻的脉冲。
            StatCollector
                .translateToLocalFormatted("gtneverreset.beyond_the_stars.spine_sensor.tooltip.pulse", BTSTip.num(2)),
            // #tr gtneverreset.beyond_the_stars.spine_sensor.tooltip.socket
            // # Optional: the Spiral chamber roof, front centre.
            // # zh_CN 可选仓室，安装在螺旋腔屋顶的前侧中央。
            StatCollector.translateToLocal("gtneverreset.beyond_the_stars.spine_sensor.tooltip.socket"),
            // #tr gtneverreset.beyond_the_stars.spine_sensor.tooltip.timing
            // # Time hand-fed propellant on its pulse.
            // # zh_CN 可用脉冲确定手动喷注的时机。
            StatCollector.translateToLocal("gtneverreset.beyond_the_stars.spine_sensor.tooltip.timing") };
    }

    private static void setSignal(IGregTechTileEntity base, byte strength) {
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            base.setInternalOutputRedstoneSignal(side, strength);
        }
    }
}
