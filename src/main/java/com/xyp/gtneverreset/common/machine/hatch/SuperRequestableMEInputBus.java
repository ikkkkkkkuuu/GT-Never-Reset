package com.xyp.gtneverreset.common.machine.hatch;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.StatCollector;

import com.github.bsideup.jabel.Desugar;
import com.xyp.gtneverreset.common.me.request.ItemCraftingRequests;
import com.xyp.gtneverreset.common.me.stockio.StockingSlotMigration;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionHost;
import appeng.util.item.AEItemStack;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;

@IMetaTileEntity.SkipGenerateDescription
public class SuperRequestableMEInputBus extends SuperAdvancedMEInputBus {

    private static final int REQUESTABLE_SLOT_COUNT = 48;
    private static final String RESTOCK_SETTINGS_TAG = "itemRestockSettings";
    private static final RestockSettings NO_RESTOCK = new RestockSettings(0, 0);
    private final Map<Integer, RestockSettings> restockSettings = new HashMap<>();
    private int enabledRestockSlots;
    private IGrid requestGrid;
    private ItemCraftingRequests requests;
    private IActionHost requestHost;

    public SuperRequestableMEInputBus(int id, String name, String regionalName) {
        super(id, name, regionalName, REQUESTABLE_SLOT_COUNT);
    }

    protected SuperRequestableMEInputBus(String name, int tier, String[] description, ITexture[][][] textures) {
        super(name, tier, description, textures, REQUESTABLE_SLOT_COUNT);
    }

    @Override
    public MetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new SuperRequestableMEInputBus(mName, mTier, mDescriptionArray, mTextures);
    }

    @Override
    public void onPostTick(IGregTechTileEntity tile, long timer) {
        super.onPostTick(tile, timer);
        if (tile.isServerSide() && enabledRestockSlots > 0) connectRequests(tile);
    }

    @Override
    protected boolean shouldRefreshStorage(IGregTechTileEntity tile, long timer) {
        // Spread the existing stocking-bus refresh across ticks when many buses load together.
        long phase = 73L * tile.getXCoord() + 151L * tile.getZCoord() + 199L * tile.getYCoord();
        return Math.floorMod(timer + phase, getAutoPullRefreshTime()) == 0;
    }

    @Override
    public void onDisableWorking() {
        disconnectRequests();
        super.onDisableWorking();
    }

    @Override
    public void onUnload() {
        disconnectRequests();
        super.onUnload();
    }

    @Override
    public void onRemoval() {
        disconnectRequests();
        super.onRemoval();
    }

    public long getRestockTarget(int index) {
        return restockSettings.getOrDefault(index, NO_RESTOCK).target;
    }

    public void setRestockTarget(int index, long target) {
        updateRestockSettings(index, Math.max(0, target), getRequestAmount(index));
    }

    public long getRequestAmount(int index) {
        return restockSettings.getOrDefault(index, NO_RESTOCK).requestAmount;
    }

    public void setRequestAmount(int index, long amount) {
        updateRestockSettings(index, getRestockTarget(index), Math.max(0, amount));
    }

    private void updateRestockSettings(int index, long target, long amount) {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (tile == null || !tile.isServerSide()
            || processingRecipe
            || isAutoPullItemList()
            || index < 0
            || index >= slots.length
            || slots[index] == null) return;
        RestockSettings previous = restockSettings.getOrDefault(index, NO_RESTOCK);
        if (target == previous.target && amount == previous.requestAmount) return;
        if (target > 0 || amount > 0) restockSettings.put(index, new RestockSettings(target, amount));
        else restockSettings.remove(index);
        if (previous.target > 0) enabledRestockSlots--;
        if (target > 0) enabledRestockSlots++;
        if (requests != null && (target > 0 || previous.target > 0)) {
            requests.setTarget(requestHost, AEItemStack.create(slots[index].config), target, amount);
        }
        if (enabledRestockSlots == 0) disconnectRequests();
        tile.markDirty();
    }

    @Override
    public void setSlotConfig(int index, ItemStack config) {
        if (index < 0 || index >= slots.length) return;
        Slot previous = slots[index];
        super.setSlotConfig(index, config);
        if (previous == slots[index]) return;
        RestockSettings removed = restockSettings.remove(index);
        if (removed == null || removed.target == 0) return;
        enabledRestockSlots--;
        if (enabledRestockSlots == 0) disconnectRequests();
        else if (requests != null) requests.setTarget(requestHost, AEItemStack.create(previous.config), 0, 0);
    }

    @Override
    protected void clearSlotConfigs() {
        if (processingRecipe) return;
        clearRestockSettings();
        super.clearSlotConfigs();
    }

    @Override
    protected boolean matchesMark(ItemStack current, ItemStack config) {
        return Objects.equals(AEItemStack.create(current), AEItemStack.create(config));
    }

    @Override
    public String[] getDescription() {
        // #tr gtnr.hatch.super_requestable_me_input_bus.machine_type
        // # Machine Type: {\\YELLOW}Requestable Stocking Input Bus{\\RESET}
        // # zh_CN 机器类型：{\\YELLOW}可请求存储输入总线{\\RESET}
        String machineType = StatCollector.translateToLocal("gtnr.hatch.super_requestable_me_input_bus.machine_type");
        // #tr gtnr.hatch.super_requestable_me_input_bus.request
        // # {\\GOLD}Auto-request{\\RESET} (manual): crafts items below target; order > 0 = batch (0 = shortage)
        // # zh_CN {\\GOLD}自动请求补货{\\RESET}（手动模式）：低于目标库存时向ME请求合成；下单量填0按缺口补货，正数按批量下单
        String request = StatCollector.translateToLocal("gtnr.hatch.super_requestable_me_input_bus.request");
        return new String[] { machineType, getRoleDescription(), getTierDescription(), getStockingDescription(),
            request, getPolicyDescription(), getAutoPullDescription(), getCatalystDescription(),
            getScrewdriverDescription(), getWireCutterDescription(), getDataStickDescription() };
    }

    @Override
    public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        writeRestockSettings(tag);
    }

    @Override
    public void loadNBTData(NBTTagCompound tag) {
        NBTTagCompound settings = fitLegacySlots(tag);
        clearRestockSettings();
        super.loadNBTData(settings);
        readRestockSettings(settings);
    }

    @Override
    public NBTTagCompound getCopiedData(EntityPlayer player) {
        NBTTagCompound tag = super.getCopiedData(player);
        writeRestockSettings(tag);
        return tag;
    }

    @Override
    public boolean pasteCopiedData(EntityPlayer player, NBTTagCompound tag) {
        NBTTagCompound settings = fitLegacySlots(tag);
        if (!super.pasteCopiedData(player, settings)) return false;
        clearRestockSettings();
        readRestockSettings(settings);
        return true;
    }

    private static NBTTagCompound fitLegacySlots(NBTTagCompound tag) {
        return StockingSlotMigration.fit(
            tag,
            SuperAdvancedMEInputBus.SLOT_COUNT,
            REQUESTABLE_SLOT_COUNT,
            RESTOCK_SETTINGS_TAG,
            "index",
            entry -> ItemStack.loadItemStackFromNBT(entry.getCompoundTag("item")) != null);
    }

    private void connectRequests(IGregTechTileEntity tile) {
        if (!tile.isAllowedToWork() || !(tile instanceof IActionHost host)) {
            disconnectRequests();
            return;
        }
        IGridNode node = host.getActionableNode();
        if (node == null || !node.isActive()) {
            disconnectRequests();
            return;
        }
        IGrid grid = node.getGrid();
        if (grid == requestGrid && requests != null && requestHost == host && requests.hasHost(host)) return;
        disconnectRequests();
        if (grid == null) return;
        requests = grid.getCache(ItemCraftingRequests.class);
        if (requests == null) return;
        requestGrid = grid;
        requestHost = host;
        restockSettings.forEach((index, setting) -> {
            if (setting.target > 0) {
                requests
                    .setTarget(host, AEItemStack.create(slots[index].config), setting.target, setting.requestAmount);
            }
        });
    }

    private void disconnectRequests() {
        if (requests != null) requests.removeHost(requestHost);
        requestGrid = null;
        requests = null;
        requestHost = null;
    }

    private void clearRestockSettings() {
        disconnectRequests();
        restockSettings.clear();
        enabledRestockSlots = 0;
    }

    private void writeRestockSettings(NBTTagCompound tag) {
        if (restockSettings.isEmpty()) {
            tag.removeTag(RESTOCK_SETTINGS_TAG);
            return;
        }
        NBTTagList list = new NBTTagList();
        restockSettings.forEach((index, setting) -> {
            NBTTagCompound entry = new NBTTagCompound();
            entry.setInteger("index", index);
            entry.setLong("target", setting.target);
            entry.setLong("requestAmount", setting.requestAmount);
            list.appendTag(entry);
        });
        tag.setTag(RESTOCK_SETTINGS_TAG, list);
    }

    private void readRestockSettings(NBTTagCompound tag) {
        if (isAutoPullItemList()) return;
        NBTTagList list = tag.getTagList(RESTOCK_SETTINGS_TAG, 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound entry = list.getCompoundTagAt(i);
            int index = entry.getInteger("index");
            if (index < 0 || index >= slots.length || slots[index] == null) continue;
            long target = Math.max(0, entry.getLong("target"));
            long amount = Math.max(0, entry.getLong("requestAmount"));
            if (target > 0 || amount > 0) restockSettings.put(index, new RestockSettings(target, amount));
        }
        for (RestockSettings setting : restockSettings.values()) {
            if (setting.target > 0) enabledRestockSlots++;
        }
    }

    @Desugar
    private record RestockSettings(long target, long requestAmount) {}
}
