package com.xyp.gtneverreset.common.machine.hatch;

import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_SCREEN;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.common.gui.modularui.BTSTip;
import com.xyp.gtneverreset.common.machine.multiblock.NuclearPlantController;

import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.render.TextureFactory;

public class MTETurbineControlBlock extends MTEHatch {

    private NuclearPlantController parent;
    // Persisted so a held-high redstone input cannot request another cycle after a reload.
    private boolean prevPowered;

    public MTETurbineControlBlock(int id, String name, String regionalName) {
        super(id, name, regionalName, 4, 0, new String[0]);
    }

    private MTETurbineControlBlock(String name, int tier, String[] description, ITexture[][][] textures) {
        super(name, tier, 0, description, textures);
    }

    @Override
    public MetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new MTETurbineControlBlock(mName, mTier, mDescriptionArray, mTextures);
    }

    public void setParent(NuclearPlantController parent) {
        this.parent = parent;
    }

    public NuclearPlantController getParent() {
        return parent;
    }

    @Override
    public void onPostTick(IGregTechTileEntity base, long tick) {
        super.onPostTick(base, tick);
        if (!base.isServerSide()) return;

        boolean powered = hasRedstoneInput(base);
        if (powered == prevPowered) return;
        prevPowered = powered;
        base.markDirty();
        if (powered && parent != null && parent.isValid()) parent.requestTurbineCycle();
    }

    @Override
    public void saveNBTData(NBTTagCompound nbt) {
        super.saveNBTData(nbt);
        nbt.setBoolean("btsPrevPowered", prevPowered);
    }

    @Override
    public void loadNBTData(NBTTagCompound nbt) {
        super.loadNBTData(nbt);
        prevPowered = nbt.getBoolean("btsPrevPowered");
    }

    @Override
    public boolean onRightclick(IGregTechTileEntity base, EntityPlayer player) {
        if (!base.isServerSide()) return true;
        // #tr gtneverreset.beyond_the_stars.turbine_control.chat.title
        // # == Turbine Control Block ==
        // # zh_CN == 汽轮机控制块 ==
        ChatComponentTranslation title = new ChatComponentTranslation(
            "gtneverreset.beyond_the_stars.turbine_control.chat.title");
        title.getChatStyle()
            .setColor(EnumChatFormatting.AQUA);
        player.addChatMessage(title);
        if (parent == null || !parent.isValid()) {
            sendNotLinked(player);
            return true;
        }
        for (String line : parent.controlBlockReport(true)) {
            player.addChatMessage(new ChatComponentText(line));
        }
        return true;
    }

    @Override
    public boolean isFacingValid(ForgeDirection facing) {
        return true;
    }

    @Override
    public ITexture[] getTexturesActive(ITexture baseTexture) {
        return new ITexture[] { baseTexture, TextureFactory.of(OVERLAY_SCREEN) };
    }

    @Override
    public ITexture[] getTexturesInactive(ITexture baseTexture) {
        return getTexturesActive(baseTexture);
    }

    @Override
    public String[] getDescription() {
        return new String[] {
            // #tr gtneverreset.beyond_the_stars.turbine_control.tooltip.panel
            // # Turbine panel of the Nuclear Plant.
            // # zh_CN 核电站的汽轮机控制面板。
            StatCollector.translateToLocal("gtneverreset.beyond_the_stars.turbine_control.tooltip.panel"),
            // #tr gtneverreset.beyond_the_stars.turbine_control.tooltip.pulse
            // # Each redstone pulse runs one turbine cycle.
            // # zh_CN 每次红石脉冲请求启动一次汽轮机循环。
            StatCollector.translateToLocal("gtneverreset.beyond_the_stars.turbine_control.tooltip.pulse"),
            // #tr gtneverreset.beyond_the_stars.turbine_control.tooltip.spin_down
            // # No pulses: the turbine spins down to zero.
            // # zh_CN 没有脉冲时，汽轮机逐渐减速至停止。
            BTSTip.warn(
                StatCollector.translateToLocal("gtneverreset.beyond_the_stars.turbine_control.tooltip.spin_down")),
            // #tr gtneverreset.beyond_the_stars.turbine_control.tooltip.socket
            // # Goes in the manifold's back face, above its Maintenance Hatch.
            // # zh_CN 安装在输出歧管背面，位于维护仓正上方。
            StatCollector.translateToLocal("gtneverreset.beyond_the_stars.turbine_control.tooltip.socket"),
            // #tr gtneverreset.beyond_the_stars.turbine_control.tooltip.readout
            // # Right-click: turbine and output readout.
            // # zh_CN 右击查看汽轮机状态和输出。
            BTSTip.hint(
                StatCollector.translateToLocal("gtneverreset.beyond_the_stars.turbine_control.tooltip.readout")) };
    }

    static void sendNotLinked(EntityPlayer player) {
        // @formatter:off
        // #tr gtneverreset.beyond_the_stars.nuclear_control.chat.not_linked
        // # Not linked: the Nuclear Plant Foundation is not formed - fix its structure, then right-click again.
        // # zh_CN 尚未连接。核电站基座未成型，请修复结构后再次右击。
        // @formatter:on
        ChatComponentTranslation message = new ChatComponentTranslation(
            "gtneverreset.beyond_the_stars.nuclear_control.chat.not_linked");
        message.getChatStyle()
            .setColor(EnumChatFormatting.YELLOW);
        player.addChatMessage(message);
    }

    private static boolean hasRedstoneInput(IGregTechTileEntity base) {
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            if (base.getInternalInputRedstoneSignal(side) > 0) return true;
        }
        return false;
    }
}
