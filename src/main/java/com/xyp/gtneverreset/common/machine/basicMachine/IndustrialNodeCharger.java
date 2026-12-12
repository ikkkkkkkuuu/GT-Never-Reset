package com.xyp.gtneverreset.common.machine.basicMachine;

import static gregtech.api.enums.GTValues.V;
import static gregtech.api.enums.GTValues.VN;
import static gregtech.api.enums.GTValues.VP;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.gtnhlib.util.numberformatting.NumberFormatUtil;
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
    private static final int CYCLE_SECONDS = CYCLE_TICKS / 20;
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
        String scanArea = TooltipHelper.coloredText(
            AuraNodeCharging.SCAN_WIDTH + "×" + AuraNodeCharging.SCAN_HEIGHT + "×" + AuraNodeCharging.SCAN_WIDTH,
            TooltipHelper.RANGE_COLOR);
        String scanHeight = TooltipHelper
            .coloredText(Integer.toString(AuraNodeCharging.SCAN_HEIGHT), TooltipHelper.RANGE_COLOR);
        String cycleSeconds = TooltipHelper.coloredText(Integer.toString(CYCLE_SECONDS), TooltipHelper.TIME_COLOR);
        String cycleTicks = TooltipHelper
            .coloredText(NumberFormatUtil.formatNumber(CYCLE_TICKS), TooltipHelper.TIME_COLOR);
        String chanceNumerator = TooltipHelper.coloredText(
            NumberFormatUtil.formatNumber(AuraNodeCharging.chanceNumerator(mTier)),
            TooltipHelper.EFF_COLOR);
        String gainRange = TooltipHelper.coloredText(
            NumberFormatUtil.formatNumber(AuraNodeCharging.MIN_GAIN) + "–"
                + NumberFormatUtil.formatNumber(AuraNodeCharging.MAX_GAIN),
            TooltipHelper.AMOUNT_COLOR);
        String primalChance = TooltipHelper.coloredText(
            TooltipHelper.percentageFormat.format(AuraNodeCharging.PRIMAL_CHANCE),
            TooltipHelper.EFF_COLOR);
        String anyChance = TooltipHelper.coloredText(
            TooltipHelper.percentageFormat.format(1.0 - AuraNodeCharging.PRIMAL_CHANCE),
            TooltipHelper.EFF_COLOR);
        return new String[] {
            // #tr gtnr.tooltip.industrial_node_charger.scan
            // # Charges normal or jarred aura nodes within %s (height %s)
            // # zh_CN 为周围 %s（高 %s）范围内的普通或罐装灵气节点充能
            StatCollector.translateToLocalFormatted("gtnr.tooltip.industrial_node_charger.scan", scanArea, scanHeight),
            // #tr gtnr.tooltip.industrial_node_charger.cycle
            // # Every %s s (%s powered ticks), picks one random node
            // # zh_CN 每累计运行 %s 秒（%s 刻），随机选取一个节点尝试充能
            StatCollector
                .translateToLocalFormatted("gtnr.tooltip.industrial_node_charger.cycle", cycleSeconds, cycleTicks),
            // #tr gtnr.tooltip.industrial_node_charger.chance
            // # Charge chance: %s / current total vis (max 100%%)
            // # zh_CN 充能概率：%s ÷ 节点当前要素总量（最高 100%%）
            StatCollector.translateToLocalFormatted("gtnr.tooltip.industrial_node_charger.chance", chanceNumerator),
            // #tr gtnr.tooltip.industrial_node_charger.gain
            // # On success, adds %s to one aspect and capacity (%s primal, %s any)
            // # zh_CN 成功时随机一种要素的当前值与上限增加 %s（%s 基本要素，%s 任意要素）
            StatCollector.translateToLocalFormatted(
                "gtnr.tooltip.industrial_node_charger.gain",
                gainRange,
                primalChance,
                anyChance),
            // #tr gtnr.tooltip.industrial_node_charger.power
            // # Power usage: %s (max %s A input)
            // # zh_CN 运行耗电：%s（最大输入 %s A）
            StatCollector.translateToLocalFormatted(
                "gtnr.tooltip.industrial_node_charger.power",
                TooltipHelper.euRateText(VP[mTier]),
                TooltipHelper.ampText(maxAmperesIn())) };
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
