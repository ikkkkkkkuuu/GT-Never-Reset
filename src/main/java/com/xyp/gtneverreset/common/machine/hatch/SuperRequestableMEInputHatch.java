package com.xyp.gtneverreset.common.machine.hatch;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.StatCollector;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.me.request.FluidCraftingRequests;
import com.xyp.gtneverreset.common.me.stockio.StockingSlotMigration;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionHost;
import appeng.util.item.AEFluidStack;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;

public final class SuperRequestableMEInputHatch extends SuperAdvancedMEInputHatch {

    private static final int REQUESTABLE_SLOT_COUNT = 48;
    private static final String REQUEST_TARGETS_TAG = "fluidRequestTargets";
    private final Map<Integer, Long> requestTargets = new HashMap<>();
    private final Map<Integer, Integer> requestAmounts = new HashMap<>();
    private FluidCraftingRequests requests;
    private IGrid requestGrid;
    private IActionHost requestHost;

    public SuperRequestableMEInputHatch(int id, String name, String regionalName) {
        super(id, name, regionalName, REQUESTABLE_SLOT_COUNT);
    }

    private SuperRequestableMEInputHatch(String name, int tier, String[] description, ITexture[][][] textures) {
        super(name, tier, description, textures, REQUESTABLE_SLOT_COUNT);
    }

    @Override
    public MetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new SuperRequestableMEInputHatch(mName, mTier, mDescriptionArray, mTextures);
    }

    @Override
    public void onPostTick(IGregTechTileEntity tile, long timer) {
        super.onPostTick(tile, timer);
        if (tile.isServerSide() && !requestTargets.isEmpty()) connectRequests(tile);
    }

    @Override
    protected boolean shouldRefreshStorage(IGregTechTileEntity tile, long timer) {
        int phase = 73 * tile.getXCoord() + 151 * tile.getZCoord() + 199 * tile.getYCoord();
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

    public long getRequestTarget(int index) {
        return requestTargets.getOrDefault(index, 0L);
    }

    public void setRequestTarget(int index, long target) {
        updateRequestSettings(index, Math.max(0, target), getRequestAmount(index));
    }

    public int getRequestAmount(int index) {
        return requestAmounts.getOrDefault(index, 0);
    }

    public void setRequestAmount(int index, int amount) {
        updateRequestSettings(index, getRequestTarget(index), Math.max(0, amount));
    }

    private void updateRequestSettings(int index, long target, int requestAmount) {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (tile == null || !tile.isServerSide()
            || processingRecipe
            || isAutoPullFluidList()
            || index < 0
            || index >= slots.length
            || slots[index] == null) return;
        long previousTarget = getRequestTarget(index);
        if (target == previousTarget && requestAmount == getRequestAmount(index)) return;
        if (target > 0) requestTargets.put(index, target);
        else requestTargets.remove(index);
        if (requestAmount > 0) requestAmounts.put(index, requestAmount);
        else requestAmounts.remove(index);
        if (requests != null && (target > 0 || previousTarget > 0)) {
            requests.setTarget(requestHost, AEFluidStack.create(slots[index].config), target, requestAmount);
        }
        if (requestTargets.isEmpty()) disconnectRequests();
        tile.markDirty();
    }

    @Override
    public void setSlotConfig(int index, FluidStack config) {
        if (index < 0 || index >= slots.length) return;
        Slot previous = slots[index];
        super.setSlotConfig(index, config);
        if (previous == slots[index]) return;
        requestAmounts.remove(index);
        if (requestTargets.remove(index) != null && requests != null) {
            if (previous != null) requests.setTarget(requestHost, AEFluidStack.create(previous.config), 0, 0);
            if (requestTargets.isEmpty()) disconnectRequests();
        }
    }

    @Override
    protected void clearSlotConfigs() {
        if (processingRecipe) return;
        clearRequestSettings();
        super.clearSlotConfigs();
    }

    @Override
    public String[] getDescription() {
        String[] base = super.getDescription();
        String[] description = Arrays.copyOf(base, base.length + 2);
        // #tr gtnr.hatch.super_requestable_me_input_hatch.tooltip
        // # In manual mode, set a stock target on a marked fluid to request missing fluid from ME crafting CPUs
        // # zh_CN 手动标记模式下可为流体设置目标库存，缺少时向 ME 合成 CPU 自动请求
        description[base.length] = StatCollector
            .translateToLocal("gtnr.hatch.super_requestable_me_input_hatch.tooltip");
        // #tr gtnr.hatch.super_requestable_me_input_hatch.fixed_request_amount
        // # Set a fixed order amount for each request. Set it to 0 to order only the shortage.
        // # zh_CN 可设置每次补货的固定下单量，填 0 时按库存缺口下单。
        description[base.length + 1] = StatCollector
            .translateToLocal("gtnr.hatch.super_requestable_me_input_hatch.fixed_request_amount");
        return description;
    }

    @Override
    public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        writeTargets(tag);
    }

    @Override
    public void loadNBTData(NBTTagCompound tag) {
        NBTTagCompound settings = fitLegacySlots(tag);
        clearRequestSettings();
        super.loadNBTData(settings);
        readTargets(settings);
    }

    @Override
    public NBTTagCompound getCopiedData(EntityPlayer player) {
        NBTTagCompound tag = super.getCopiedData(player);
        writeTargets(tag);
        return tag;
    }

    @Override
    public boolean pasteCopiedData(EntityPlayer player, NBTTagCompound tag) {
        NBTTagCompound settings = fitLegacySlots(tag);
        if (!super.pasteCopiedData(player, settings)) return false;
        clearRequestSettings();
        readTargets(settings);
        return true;
    }

    private static NBTTagCompound fitLegacySlots(NBTTagCompound tag) {
        return StockingSlotMigration.fit(
            tag,
            SuperAdvancedMEInputHatch.SLOT_COUNT,
            REQUESTABLE_SLOT_COUNT,
            REQUEST_TARGETS_TAG,
            "slot",
            entry -> FluidStack.loadFluidStackFromNBT(entry.getCompoundTag("fluid")) != null);
    }

    private void connectRequests(IGregTechTileEntity tile) {
        if (!isAllowedToWork() || isAutoPullFluidList() || !(tile instanceof IActionHost host)) {
            disconnectRequests();
            return;
        }
        IGridNode node = host.getActionableNode();
        if (node == null || !node.isActive()) {
            disconnectRequests();
            return;
        }
        IGrid grid = node.getGrid();
        if (grid == requestGrid && requests != null && requests.hasHost(host)) return;
        disconnectRequests();
        if (grid == null) return;
        requests = grid.getCache(FluidCraftingRequests.class);
        if (requests == null) return;
        requestGrid = grid;
        requestHost = host;
        requestTargets.forEach(
            (index, target) -> requests
                .setTarget(host, AEFluidStack.create(slots[index].config), target, getRequestAmount(index)));
    }

    private void disconnectRequests() {
        if (requests != null) requests.removeHost(requestHost);
        requests = null;
        requestGrid = null;
        requestHost = null;
    }

    private void clearRequestSettings() {
        disconnectRequests();
        requestTargets.clear();
        requestAmounts.clear();
    }

    private void writeTargets(NBTTagCompound tag) {
        if (requestTargets.isEmpty() && requestAmounts.isEmpty()) {
            tag.removeTag(REQUEST_TARGETS_TAG);
            return;
        }
        NBTTagList list = new NBTTagList();
        requestTargets.forEach((index, target) -> appendRequestSettings(list, index, target, getRequestAmount(index)));
        requestAmounts.forEach(
            (index, amount) -> {
                if (!requestTargets.containsKey(index)) appendRequestSettings(list, index, 0, amount);
            });
        tag.setTag(REQUEST_TARGETS_TAG, list);
    }

    private static void appendRequestSettings(NBTTagList list, int index, long target, int requestAmount) {
        NBTTagCompound entry = new NBTTagCompound();
        entry.setInteger("slot", index);
        entry.setLong("amount", target);
        entry.setInteger("requestAmount", requestAmount);
        list.appendTag(entry);
    }

    private void readTargets(NBTTagCompound tag) {
        if (isAutoPullFluidList()) return;
        NBTTagList list = tag.getTagList(REQUEST_TARGETS_TAG, 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound entry = list.getCompoundTagAt(i);
            int index = entry.getInteger("slot");
            if (index < 0 || index >= slots.length || slots[index] == null) continue;
            long target = entry.getLong("amount");
            int requestAmount = entry.getInteger("requestAmount");
            if (target > 0) requestTargets.put(index, target);
            if (requestAmount > 0) requestAmounts.put(index, requestAmount);
        }
    }
}
