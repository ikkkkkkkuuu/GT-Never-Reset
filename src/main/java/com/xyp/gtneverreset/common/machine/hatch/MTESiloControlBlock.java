package com.xyp.gtneverreset.common.machine.hatch;

import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_SCREEN;

import net.minecraft.entity.player.EntityPlayer;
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

public class MTESiloControlBlock extends MTEHatch {

    private NuclearPlantController parent;

    public MTESiloControlBlock(int id, String name, String regionalName) {
        super(id, name, regionalName, 4, 0, new String[0]);
    }

    private MTESiloControlBlock(String name, int tier, String[] description, ITexture[][][] textures) {
        super(name, tier, 0, description, textures);
    }

    @Override
    public MetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new MTESiloControlBlock(mName, mTier, mDescriptionArray, mTextures);
    }

    public void setParent(NuclearPlantController parent) {
        this.parent = parent;
    }

    public NuclearPlantController getParent() {
        return parent;
    }

    @Override
    public boolean onRightclick(IGregTechTileEntity base, EntityPlayer player) {
        if (!base.isServerSide()) return true;
        // #tr gtneverreset.beyond_the_stars.silo_control.chat.title
        // # == Silo Control Block ==
        // # zh_CN == 反应堆控制块 ==
        ChatComponentTranslation title = new ChatComponentTranslation(
            "gtneverreset.beyond_the_stars.silo_control.chat.title");
        title.getChatStyle()
            .setColor(EnumChatFormatting.AQUA);
        player.addChatMessage(title);
        if (parent == null || !parent.isValid()) {
            MTETurbineControlBlock.sendNotLinked(player);
            return true;
        }
        for (String line : parent.controlBlockReport(false)) {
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
            // #tr gtneverreset.beyond_the_stars.silo_control.tooltip.panel
            // # Reactor panel of the Nuclear Plant.
            // # zh_CN 核电站的反应堆控制面板。
            StatCollector.translateToLocal("gtneverreset.beyond_the_stars.silo_control.tooltip.panel"),
            // #tr gtneverreset.beyond_the_stars.silo_control.tooltip.socket
            // # Goes in the silo face, right above the controller.
            // # zh_CN 安装在反应堆正面，位于控制器正上方。
            StatCollector.translateToLocal("gtneverreset.beyond_the_stars.silo_control.tooltip.socket"),
            // #tr gtneverreset.beyond_the_stars.silo_control.tooltip.readout
            // # Right-click: tier, rods, heat and supplies.
            // # zh_CN 右击查看反应堆等级、燃料棒、热量和补给。
            BTSTip.hint(StatCollector.translateToLocal("gtneverreset.beyond_the_stars.silo_control.tooltip.readout")) };
    }
}
