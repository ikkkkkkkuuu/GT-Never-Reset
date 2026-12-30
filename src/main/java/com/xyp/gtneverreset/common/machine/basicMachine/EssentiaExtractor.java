package com.xyp.gtneverreset.common.machine.basicMachine;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;

import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.xyp.gtneverreset.common.gui.modularui.singleblock.EssentiaExtractorGui;
import com.xyp.gtneverreset.compat.thaumicenergistics.ThaumicEnergisticsSupply;

import appeng.api.config.Actionable;
import appeng.api.implementations.IPowerChannelState;
import appeng.api.networking.GridFlags;
import appeng.api.util.AECableType;
import appeng.me.helpers.AENetworkProxy;
import appeng.me.helpers.IGridProxyable;
import gregtech.api.enums.Textures.BlockIcons;
import gregtech.api.enums.TierEU;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEBasicMachine;
import gregtech.api.render.TextureFactory;
import gregtech.api.util.GTUtility;
import thaumcraft.api.ThaumcraftApiHelper;
import thaumcraft.api.aspects.AspectList;

@IMetaTileEntity.SkipGenerateName
@IMetaTileEntity.SkipGenerateDescription
public final class EssentiaExtractor extends MTEBasicMachine implements IPowerChannelState {

    private static final int SECONDS_PER_ITEM = 5;
    public static final int TICKS_PER_ITEM = SECONDS_PER_ITEM * 20;
    private static final String BATCH_KEY = "gtnrEssentiaBatch";
    private static final String PROXY_KEY = "proxy";

    // GT owns the timer. The same batch holds the yield in progress and any remainder after completion.
    private AspectList batch = new AspectList();
    private AENetworkProxy proxy;
    private boolean storageBlocked;

    public EssentiaExtractor(int id) {
        super(
            id,
            "gtneverreset.me_essentia_extractor.tier.3",
            "",
            VoltageIndex.HV,
            1,
            new String[0],
            1,
            0,
            null,
            null,
            TextureFactory.of(BlockIcons.OVERLAY_FRONT_INDUSTRIAL_EXTRACTOR_ACTIVE),
            TextureFactory.of(BlockIcons.OVERLAY_FRONT_INDUSTRIAL_EXTRACTOR));
    }

    private EssentiaExtractor(EssentiaExtractor prototype) {
        super(prototype.mName, prototype.mTier, 1, prototype.mDescriptionArray, prototype.mTextures, 1, 0);
    }

    @Override
    public MetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new EssentiaExtractor(this);
    }

    @Override
    public void onFirstTick(IGregTechTileEntity tile) {
        super.onFirstTick(tile);
        if (tile.isServerSide()) {
            getProxy().setOwner(
                tile.getWorld()
                    .getPlayerEntityByName(tile.getOwnerName()));
            getProxy().onReady();
        }
    }

    @Override
    public void onPostTick(IGregTechTileEntity tile, long tick) {
        // Changes to ME capacity do not trigger GT's input inventory checks.
        if (tile.isServerSide() && mMaxProgresstime == 0 && tick % 20 == 0) {
            if (batch.size() > 0) flushBatch();
            if (batch.size() == 0 && getInputAt(0) != null && isActive()) tile.markInventoryBeenModified();
        }
        super.onPostTick(tile, tick);
    }

    @Override
    public int checkRecipe(boolean skipOC) {
        if (batch.size() > 0 || !isActive()) return FOUND_RECIPE_BUT_DID_NOT_MEET_REQUIREMENTS;
        ItemStack input = getInputAt(0);
        AspectList output = essentiaOf(input);
        if (output == null) return DID_NOT_FIND_RECIPE;
        storageBlocked = !ThaumicEnergisticsSupply.storeEssentia(getProxy(), output, Actionable.SIMULATE);
        if (storageBlocked) return FOUND_RECIPE_BUT_DID_NOT_MEET_REQUIREMENTS;

        batch = output;
        input.stackSize--;
        mEUt = (int) TierEU.RECIPE_HV;
        mMaxProgresstime = TICKS_PER_ITEM;
        return FOUND_AND_SUCCESSFULLY_USED_RECIPE;
    }

    @Override
    public void endProcess() {
        flushBatch();
    }

    private void flushBatch() {
        int before = batch.visSize();
        ThaumicEnergisticsSupply.storeEssentia(getProxy(), batch, Actionable.MODULATE);
        if (batch.visSize() != before) markDirty();
    }

    public boolean isStorageBlocked() {
        return mMaxProgresstime == 0 && (batch.size() > 0 || storageBlocked && getInputAt(0) != null);
    }

    @Override
    public boolean allowPutStack(IGregTechTileEntity tile, int slot, ForgeDirection side, ItemStack stack) {
        return super.allowPutStack(tile, slot, side, stack) && acceptsItem(stack);
    }

    public static boolean acceptsItem(ItemStack stack) {
        return essentiaOf(stack) != null;
    }

    private static AspectList essentiaOf(ItemStack stack) {
        if (stack == null || stack.stackSize <= 0) return null;
        ItemStack single = GTUtility.copyAmount(1, stack);
        AspectList aspects = ThaumcraftApiHelper
            .getBonusObjectTags(single, ThaumcraftApiHelper.getObjectAspects(single));
        if (aspects == null) return null;
        removeInvalidAspects(aspects);
        return aspects.size() > 0 ? aspects : null;
    }

    private static void removeInvalidAspects(AspectList list) {
        list.aspects.entrySet()
            .removeIf(entry -> entry.getKey() == null || entry.getValue() <= 0);
    }

    @Override
    public AENetworkProxy getProxy() {
        if (proxy == null) {
            proxy = new AENetworkProxy((IGridProxyable) getBaseMetaTileEntity(), PROXY_KEY, getStackForm(1), true);
            proxy.setFlags(GridFlags.REQUIRE_CHANNEL);
        }
        return proxy;
    }

    @Override
    public AECableType getCableConnectionType(ForgeDirection side) {
        return AECableType.SMART;
    }

    @Override
    public boolean isActive() {
        return getProxy().isActive();
    }

    @Override
    public boolean isPowered() {
        return getProxy().isPowered();
    }

    @Override
    public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        getProxy().writeToNBT(tag);
        if (batch.size() > 0) batch.writeToNBT(tag, BATCH_KEY);
    }

    @Override
    public void setItemNBT(NBTTagCompound tag) {
        super.setItemNBT(tag);
        if (batch.size() == 0) return;
        batch.writeToNBT(tag, BATCH_KEY);
        // Carry unfinished work through wrenching without turning it into free output.
        if (mMaxProgresstime > 0) {
            tag.setInteger("mProgresstime", mProgresstime);
            tag.setInteger("mMaxProgresstime", mMaxProgresstime);
            tag.setInteger("mEUt", mEUt);
        }
    }

    @Override
    public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        if (tag.hasKey(PROXY_KEY)) getProxy().readFromNBT(tag);
        batch.readFromNBT(tag, BATCH_KEY);
        removeInvalidAspects(batch);
        storageBlocked = false;
    }

    @Override
    public int getCapacity() {
        return 0;
    }

    @Override
    public boolean showPipeFacing() {
        return false;
    }

    @Override
    public String[] getDescription() {
        return new String[] {
            // #tr gtnr.essentia_extractor.process
            // # Extracts all essentia from one item every %s seconds at %s EU/t
            // # zh_CN 每 %s 秒分解一件物品，提取其全部源质，耗电 %s EU/t
            StatCollector
                .translateToLocalFormatted("gtnr.essentia_extractor.process", SECONDS_PER_ITEM, TierEU.RECIPE_HV),
            // #tr gtnr.essentia_extractor.network
            // # Connect any face to ME essentia storage (1 channel)
            // # zh_CN 任意面可直连 ME 网络，源质直接存入网络（占用 1 个频道）
            StatCollector.translateToLocal("gtnr.essentia_extractor.network"),
            // #tr gtnr.essentia_extractor.wait
            // # Waits for ME storage before consuming the next item
            // # zh_CN 等待 ME 源质存储空间时不会消耗下一件物品
            StatCollector.translateToLocal("gtnr.essentia_extractor.wait") };
    }

    @Override
    protected boolean useMui2() {
        return true;
    }

    @Override
    public ModularPanel buildUI(PosGuiData data, PanelSyncManager syncManager, UISettings settings) {
        return new EssentiaExtractorGui(this, getUIProperties()).build(data, syncManager, settings);
    }
}
