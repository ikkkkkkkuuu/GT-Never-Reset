package com.xyp.gtneverreset.common.machine.multiMachineBase;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;

import org.jetbrains.annotations.NotNull;

import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.xyp.gtneverreset.api.machine.MultiblockTooltipSource;
import com.xyp.gtneverreset.common.gui.modularui.multiblock.ProductionHallGui;
import com.xyp.gtneverreset.common.machine.tooltip.AutoMultiblockTooltipBuilder;

import gregtech.api.casing.Casings;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.logic.ProcessingLogic;
import gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase;
import gregtech.api.render.TextureFactory;
import gregtech.api.util.MultiblockTooltipBuilder;
import gregtech.common.gui.modularui.multiblock.base.MTEMultiBlockBaseGui;

public abstract class MTEProductionHallBase<T extends MTEProductionHallBase<T>>
    extends MTEExtendedPowerMultiBlockBase<T> implements ISurvivalConstructable, MultiblockTooltipSource {

    protected static ITexture[] overlayPair(IIconContainer icon, IIconContainer glow) {
        return new ITexture[] { TextureFactory.builder()
            .addIcon(icon)
            .extFacing()
            .build(),
            TextureFactory.builder()
                .addIcon(glow)
                .extFacing()
                .glow()
                .build() };
    }

    // Recalculated by each server-side structure check.
    protected int mCasing;
    protected int casingTier = 1;

    protected MTEProductionHallBase(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    protected MTEProductionHallBase(String name) {
        super(name);
    }

    @Override
    protected ProcessingLogic createProcessingLogic() {
        return new ProcessingLogic().setMaxParallelSupplier(this::getTrueParallel);
    }

    protected abstract Casings faceCasing();

    protected abstract ITexture[] frontOverlay(boolean active);

    @Override
    public ITexture[] getTexture(IGregTechTileEntity baseTile, ForgeDirection side, ForgeDirection facing,
        int colorIndex, boolean active, boolean redstoneLevel) {
        ITexture base = faceCasing().getCasingTexture();
        if (side != facing) return new ITexture[] { base };
        ITexture[] overlay = frontOverlay(active);
        ITexture[] textures = new ITexture[overlay.length + 1];
        textures[0] = base;
        System.arraycopy(overlay, 0, textures, 1, overlay.length);
        return textures;
    }

    @Override
    public String[] getInfoData() {
        List<String> info = new ArrayList<>(Arrays.asList(super.getInfoData()));
        // #tr gtneverreset.beyond_the_stars.scanner.hall.parallel
        // # Parallel: %,d
        // # zh_CN 并行数：%,d
        info.add(
            StatCollector
                .translateToLocalFormatted("gtneverreset.beyond_the_stars.scanner.hall.parallel", getTrueParallel()));
        // #tr gtneverreset.beyond_the_stars.scanner.hall.casings
        // # Casings: %,d
        // # zh_CN 机器外壳数：%,d
        info.add(
            StatCollector.translateToLocalFormatted("gtneverreset.beyond_the_stars.scanner.hall.casings", mCasing));
        return info.toArray(new String[0]);
    }

    @Override
    protected MultiblockTooltipBuilder createTooltip() {
        return new AutoMultiblockTooltipBuilder().addAutoTooltipWithIntro(this)
            .toolTipFinisher();
    }

    @Override
    public TooltipStats getTooltipStats() {
        return new TooltipStats(getMaxParallelRecipes(), Double.NaN, Double.NaN, false);
    }

    @Override
    public List<TieredPart> getTooltipTieredParts() {
        return List.of();
    }

    @Override
    public List<String> getTooltipStructureNotes() {
        return List.of(emptyInteriorHint());
    }

    @Override
    protected @NotNull MTEMultiBlockBaseGui<?> getGui() {
        return new ProductionHallGui(this);
    }

    @Override
    public int getMaxParallelRecipes() {
        return 1;
    }

    public int getParallelDetail() {
        return casingTier;
    }

    /** Encoded GUI text computed from the supplied detail value. */
    public String parallelSource(int detail) {
        return "";
    }

    @Override
    public boolean hasRunningText() {
        return false;
    }

    @Override
    public boolean supportsInputSeparation() {
        return true;
    }

    @Override
    public boolean getDefaultInputSeparationMode() {
        return false;
    }

    @Override
    public boolean supportsVoidProtection() {
        return true;
    }

    @Override
    public boolean supportsBatchMode() {
        return true;
    }

    public int getCasingCount() {
        return mCasing;
    }

    public int getCasingTier() {
        return casingTier;
    }

    protected static String emptyInteriorHint() {
        // #tr gtneverreset.beyond_the_stars.tooltip.hall.interior
        // # Keep all pipes and cables outside the hollow interior.
        // # zh_CN 管道和线缆必须布置在空腔外。
        return StatCollector.translateToLocal("gtneverreset.beyond_the_stars.tooltip.hall.interior");
    }
}
