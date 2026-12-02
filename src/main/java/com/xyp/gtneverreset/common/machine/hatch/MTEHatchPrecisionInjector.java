package com.xyp.gtneverreset.common.machine.hatch;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.StatCollector;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSFluids;
import com.xyp.gtneverreset.common.gui.modularui.BTSTip;

import gregtech.api.enums.Materials;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gtPlusPlus.core.fluids.GTPPFluids;

public class MTEHatchPrecisionInjector extends MTEHatchInput {

    private static final int CAPACITY = 16;
    private static final int MAX_EVENTS = 64;

    // Each event stores the world tick and the number of litres injected.
    private final List<long[]> events = new ArrayList<>();
    private boolean autoStocked;

    public MTEHatchPrecisionInjector(int id, String name, String regionalName) {
        super(id, name, regionalName, 4, new String[0]);
    }

    private MTEHatchPrecisionInjector(String name, int tier, String[] description, ITexture[][][] textures) {
        super(name, tier, description, textures);
    }

    @Override
    public MetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new MTEHatchPrecisionInjector(mName, mTier, mDescriptionArray, mTextures);
    }

    @Override
    public int getCapacity() {
        return CAPACITY;
    }

    @Override
    public boolean isFluidInputAllowed(FluidStack stack) {
        if (stack == null || stack.getFluid() == null) return false;
        Fluid fluid = stack.getFluid();
        return fluid == Materials.Benzene.mFluid || fluid == Materials.GasolinePremium.mFluid
            || fluid == GTPPFluids.H8N4C2O4RocketFuel
            || fluid == BTSFluids.naqPropellantT1
            || fluid == BTSFluids.naqPropellantT2
            || fluid == BTSFluids.naqPropellantT3
            || fluid == BTSFluids.naqPropellantT4
            || fluid == BTSFluids.naqPropellantT5
            || fluid == BTSFluids.naqPropellantT6;
    }

    @Override
    public int fill(FluidStack stack, boolean doFill) {
        int filled = super.fill(stack, doFill);
        IGregTechTileEntity base = getBaseMetaTileEntity();
        if (doFill && filled > 0 && base != null && base.isServerSide()) {
            // A manually timed fill owns the reserve and must get only one timestamp.
            autoStocked = false;
            stamp(base, filled);
        }
        return filled;
    }

    public boolean hasTimingStamps() {
        return !events.isEmpty();
    }

    public List<long[]> drainEvents() {
        List<long[]> drained = new ArrayList<>(events);
        events.clear();
        return drained;
    }

    public void consumeLitres(int litres) {
        if (mFluid == null) return;
        mFluid.amount -= litres;
        if (mFluid.amount <= 0) {
            mFluid = null;
            autoStocked = false;
        }
    }

    /** Stocks an empty port from the bulk line. The reserve stays unstamped until the controller fires. */
    public boolean stockReserve(FluidStack propellant) {
        if (propellant == null || propellant.getFluid() == null || storedLitres() > 0) return false;
        mFluid = new FluidStack(propellant.getFluid(), 1);
        autoStocked = true;
        return true;
    }

    /** Reclaims propellant left after a refused or missed cycle once its timing stamps have been cleared. */
    public void adoptReserve() {
        if (storedLitres() > 0 && events.isEmpty()) autoStocked = true;
    }

    public boolean autoTimedShot() {
        if (!autoStocked) return false;
        autoStocked = false;
        IGregTechTileEntity base = getBaseMetaTileEntity();
        if (storedLitres() < 1 || base == null || !base.isServerSide()) return false;
        stamp(base, 1);
        return true;
    }

    /** Burns a controller-owned litre when the cycle fires without a steam slug. */
    public boolean voidAutoReserve() {
        if (!autoStocked) return false;
        autoStocked = false;
        if (storedLitres() < 1) return false;
        consumeLitres(1);
        return true;
    }

    public FluidStack storedPropellant() {
        return mFluid;
    }

    public int storedLitres() {
        return mFluid == null ? 0 : mFluid.amount;
    }

    @Override
    public String[] getDescription() {
        return new String[] {
            // #tr gtneverreset.beyond_the_stars.injector.tooltip.port
            // # Propellant port in the Spiral chamber wall.
            // # zh_CN 安装在螺旋腔壁上的推进剂喷口。
            StatCollector.translateToLocal("gtneverreset.beyond_the_stars.injector.tooltip.port"),
            // #tr gtneverreset.beyond_the_stars.injector.tooltip.count
            // # The plant needs %s, along the helix.
            // # zh_CN 核电站沿螺旋线需要安装 %s 个。
            StatCollector
                .translateToLocalFormatted("gtneverreset.beyond_the_stars.injector.tooltip.count", BTSTip.num(8)),
            // #tr gtneverreset.beyond_the_stars.injector.tooltip.stock
            // # Stocked and timed for you from the Propellant Input Hatch.
            // # zh_CN 推进剂输入仓自动供料并控制喷注时机。
            StatCollector.translateToLocal("gtneverreset.beyond_the_stars.injector.tooltip.stock"),
            // #tr gtneverreset.beyond_the_stars.injector.tooltip.manual
            // # By hand: exactly %s inside the %s window.
            // # zh_CN 手动喷注必须精确注入 %s，且在 %s 的窗口内完成。
            StatCollector.translateToLocalFormatted(
                "gtneverreset.beyond_the_stars.injector.tooltip.manual",
                BTSTip.num("1 L"),
                BTSTip.num(getWindowDescription())),
            // #tr gtneverreset.beyond_the_stars.injector.tooltip.capacity
            // # Capacity: %s. Propellants: NEI, Nuclear Plant: Propellant.
            // # zh_CN 容量 %s。可在 NEI 的核电站推进剂分类中查看可用推进剂。
            StatCollector.translateToLocalFormatted(
                "gtneverreset.beyond_the_stars.injector.tooltip.capacity",
                BTSTip.num(CAPACITY + " L")) };
    }

    private static String getWindowDescription() {
        // #tr gtneverreset.beyond_the_stars.injector.tooltip.window
        // # ±2 tick
        // # zh_CN ±2 刻
        return StatCollector.translateToLocal("gtneverreset.beyond_the_stars.injector.tooltip.window");
    }

    private void stamp(IGregTechTileEntity base, int litres) {
        events.add(
            new long[] { base.getWorld()
                .getTotalWorldTime(), litres });
        if (events.size() > MAX_EVENTS) events.remove(0);
    }
}
