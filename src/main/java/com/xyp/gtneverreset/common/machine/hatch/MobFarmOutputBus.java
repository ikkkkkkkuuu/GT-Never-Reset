package com.xyp.gtneverreset.common.machine.hatch;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;

import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.xyp.gtneverreset.common.gui.modularui.hatch.MobFarmOutputBusGui;

import gregtech.api.enums.Textures;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.render.TextureFactory;
import gregtech.api.util.tooltip.TooltipHelper;

@IMetaTileEntity.SkipGenerateName
@IMetaTileEntity.SkipGenerateDescription
public final class MobFarmOutputBus extends MTEHatch {

    // #tr gtnr.hatch.mob_farm_output.name
    // # Mob Farm Output Bus
    // # zh_CN 刷怪塔输出总线
    public static final String NAME_KEY = "gtnr.hatch.mob_farm_output.name";
    public static final int SIDE = 4;
    private static final int SLOTS = SIDE * SIDE;

    public MobFarmOutputBus(int id, String name, String regionalName) {
        super(id, name, regionalName, VoltageIndex.ULV, SLOTS, new String[0]);
    }

    private MobFarmOutputBus(String name, ITexture[][][] textures) {
        super(name, VoltageIndex.ULV, SLOTS, new String[0], textures);
    }

    @Override
    public MetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new MobFarmOutputBus(mName, mTextures);
    }

    public ItemStack storeDrops(ItemStack stack) {
        for (int i = 0; i < SLOTS && stack != null; i++) {
            stack = inventoryHandler.insertItem(i, stack, false);
        }
        return stack;
    }

    @Override
    public boolean isValidSlot(int index) {
        return index >= 0 && index < SLOTS;
    }

    @Override
    public boolean allowPullStack(IGregTechTileEntity tile, int index, ForgeDirection side, ItemStack stack) {
        return side == tile.getFrontFacing();
    }

    @Override
    public boolean allowPutStack(IGregTechTileEntity tile, int index, ForgeDirection side, ItemStack stack) {
        return false;
    }

    @Override
    public boolean isFacingValid(ForgeDirection facing) {
        return true;
    }

    @Override
    public ITexture[] getTexturesActive(ITexture base) {
        return getTexturesInactive(base);
    }

    @Override
    public ITexture[] getTexturesInactive(ITexture base) {
        return new ITexture[] { base, TextureFactory.of(Textures.BlockIcons.OVERLAY_PIPE_OUT),
            TextureFactory.of(Textures.BlockIcons.ITEM_OUT_SIGN) };
    }

    @Override
    public String getLocalNameKey() {
        return NAME_KEY;
    }

    @Override
    public String[] getDescription() {
        String slots = TooltipHelper.coloredText(Integer.toString(SLOTS), TooltipHelper.AMOUNT_COLOR);
        return new String[] {
            // #tr gtnr.hatch.mob_farm_output.desc.0
            // # Dedicated item output bus for the Primitive Mob Farm
            // # zh_CN 原始刷怪塔模拟器专用物品输出总线
            StatCollector.translateToLocal("gtnr.hatch.mob_farm_output.desc.0"),
            // #tr gtnr.hatch.mob_farm_output.desc.1
            // # Capacity: %s slots
            // # zh_CN 容量：%s 格
            StatCollector.translateToLocalFormatted("gtnr.hatch.mob_farm_output.desc.1", slots),
            // #tr gtnr.hatch.mob_farm_output.desc.2
            // # Does not auto-output; extract items from the front
            // # zh_CN 不会自动弹出物品，需从正面抽取
            StatCollector.translateToLocal("gtnr.hatch.mob_farm_output.desc.2") };
    }

    @Override
    public boolean onRightclick(IGregTechTileEntity tile, EntityPlayer player) {
        openGui(player);
        return true;
    }

    @Override
    protected boolean forceUseMui2() {
        return true;
    }

    @Override
    public ModularPanel buildUI(PosGuiData data, PanelSyncManager sync, UISettings settings) {
        return new MobFarmOutputBusGui(this).build(data, sync, settings);
    }
}
