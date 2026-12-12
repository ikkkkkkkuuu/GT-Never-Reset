package com.xyp.gtneverreset.common.machine.basicMachine;

import static gregtech.api.enums.GTValues.V;
import static gregtech.api.enums.GTValues.VN;
import static gregtech.api.enums.GTValues.VP;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.compat.thaumcraft.AuraNodeCharging;

import gregtech.api.enums.Textures;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.implementations.MTETieredMachineBlock;
import gregtech.api.render.TextureFactory;
import gregtech.api.util.tooltip.TooltipHelper;

@IMetaTileEntity.SkipGenerateName
@IMetaTileEntity.SkipGenerateDescription
public final class IndustrialNodeCharger extends MTETieredMachineBlock {

    private static final int CYCLE_TICKS = 200;
    private static final String PROGRESS_KEY = "nodeChargerTicks";
    private static final ITexture FRONT = overlay("front");
    private static final ITexture FRONT_ACTIVE = overlay("front_active");
    private static final ITexture TOP = overlay("top");
    private static final ITexture SIDE = overlay("side");

    private int poweredTicks;

    public IndustrialNodeCharger(int id, int tier) {
        super(id, "gtneverreset.industrial_node_charger.tier." + tier, "", tier, 0, new String[0]);
    }

    private IndustrialNodeCharger(String name, int tier, ITexture[][][] textures) {
        super(name, tier, 0, new String[0], textures);
    }

    @Override
    public MetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new IndustrialNodeCharger(mName, mTier, mTextures);
    }

    @Override
    public void onPostTick(IGregTechTileEntity tile, long tick) {
        super.onPostTick(tile, tick);
        if (!tile.isServerSide()) return;
        boolean running = tile.isAllowedToWork() && tile.decreaseStoredEnergyUnits(VP[mTier], false);
        if (tile.isActive() != running) tile.setActive(running);
        if (!running) return;
        if (++poweredTicks < CYCLE_TICKS) return;
        poweredTicks = 0;
        AuraNodeCharging.chargeRandomNode(tile.getWorld(), tile.getXCoord(), tile.getYCoord(), tile.getZCoord(), mTier);
    }

    @Override
    public void saveNBTData(NBTTagCompound tag) {
        tag.setInteger(PROGRESS_KEY, poweredTicks);
    }

    @Override
    public void loadNBTData(NBTTagCompound tag) {
        poweredTicks = Math.max(0, tag.getInteger(PROGRESS_KEY)) % CYCLE_TICKS;
    }

    @Override
    public String getLocalName() {
        // #tr gtnr.industrial_node_charger.name
        // # Industrial Node Charger (%s)
        // # zh_CN 工业节点充能器 (%s)
        return StatCollector.translateToLocalFormatted("gtnr.industrial_node_charger.name", VN[mTier]);
    }

    @Override
    public String[] getDescription() {
        return new String[] {
            // #tr gtnr.tooltip.industrial_node_charger.power
            // # Consumes %s while running (15/16 A at rated voltage)
            // # zh_CN 运行时消耗 %s，相当于额定电压下的 15/16 A
            StatCollector.translateToLocalFormatted(
                "gtnr.tooltip.industrial_node_charger.power",
                TooltipHelper.euRateText(VP[mTier])),
            // #tr gtnr.tooltip.industrial_node_charger.scan
            // # Every %s powered ticks, picks a random aura node within 15 × 7 × 15
            // # zh_CN 每运行 %s 刻，从周围 15 × 7 × 15 范围内随机选择一个灵气节点
            StatCollector.translateToLocalFormatted("gtnr.tooltip.industrial_node_charger.scan", CYCLE_TICKS),
            // #tr gtnr.tooltip.industrial_node_charger.chance
            // # Charge chance is %s divided by the node's current total vis
            // # zh_CN 充能概率为 %s ÷ 节点当前要素总量
            StatCollector.translateToLocalFormatted(
                "gtnr.tooltip.industrial_node_charger.chance",
                AuraNodeCharging.chanceNumerator(mTier)),
            // #tr gtnr.tooltip.industrial_node_charger.gain
            // # On success, adds 550–1,100 to one aspect and its capacity
            // # zh_CN 充能成功时，随机一种要素的当前值和上限同时增加 550～1,100 点
            StatCollector.translateToLocal("gtnr.tooltip.industrial_node_charger.gain") };
    }

    @Override
    public ITexture[][][] getTextureSet(ITexture[] textures) {
        return new ITexture[0][][];
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int color,
        boolean active, boolean redstone) {
        ITexture casing = Textures.BlockIcons.MACHINE_CASINGS[mTier][color + 1];
        if (side == facing) return new ITexture[] { casing, active ? FRONT_ACTIVE : FRONT };
        if (side == ForgeDirection.DOWN) return new ITexture[] { casing };
        return new ITexture[] { casing, side == ForgeDirection.UP ? TOP : SIDE };
    }

    private static ITexture overlay(String face) {
        return TextureFactory.of(
            Textures.BlockIcons.custom(GTNeverReset.MODID, "basicmachines/industrial_node_charger/overlay_" + face));
    }

    @Override
    public boolean isEnetInput() {
        return true;
    }

    @Override
    public boolean isInputFacing(ForgeDirection side) {
        return true;
    }

    @Override
    public long maxEUInput() {
        return V[mTier];
    }

    @Override
    public long maxAmperesIn() {
        return 1;
    }

    @Override
    public long maxEUStore() {
        return VP[mTier] * CYCLE_TICKS;
    }

    @Override
    public boolean isFacingValid(ForgeDirection side) {
        return side.offsetY == 0 && side != ForgeDirection.UNKNOWN;
    }

    @Override
    public boolean isAccessAllowed(EntityPlayer player) {
        return true;
    }

    @Override
    public boolean isValidSlot(int slot) {
        return false;
    }

    @Override
    public boolean allowPutStack(IGregTechTileEntity tile, int slot, ForgeDirection side, ItemStack stack) {
        return false;
    }

    @Override
    public boolean allowPullStack(IGregTechTileEntity tile, int slot, ForgeDirection side, ItemStack stack) {
        return false;
    }
}
