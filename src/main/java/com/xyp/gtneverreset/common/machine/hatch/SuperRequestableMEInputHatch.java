package com.xyp.gtneverreset.common.machine.hatch;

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
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;

@IMetaTileEntity.SkipGenerateDescription
public class SuperRequestableMEInputHatch extends SuperAdvancedMEInputHatch {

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

    protected SuperRequestableMEInputHatch(String name, int tier, String[] description, ITexture[][][] textures) {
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
        // #tr gtnr.hatch.super_requestable_me_input_hatch.machine_type
        // # Machine Type: {\\YELLOW}Requestable Stocking Input Hatch{\\RESET}
        // # zh_CN 机器类型：{\\YELLOW}可请求存储输入仓{\\RESET}
        String machineType = StatCollector.translateToLocal("gtnr.hatch.super_requestable_me_input_hatch.machine_type");
        // #tr gtnr.hatch.super_requestable_me_input_hatch.request
        // # {\\GOLD}Auto-request{\\RESET} (manual): crafts fluids below target; order > 0 = batch (0 = shortage)
        // # zh_CN {\\GOLD}自动请求补货{\\RESET}（手动模式）：低于目标库存时向ME请求合成；下单量填0按缺口补货，正数按批量下单
        String request = StatCollector.translateToLocal("gtnr.hatch.super_requestable_me_input_hatch.request");
        return new String[] { machineType, getRoleDescription(), getTierDescription(), getStockingDescription(),
            request, getPolicyDescription(), getAutoPullDescription(), getCatalystDescription(),
            getScrewdriverDescription(), getWireCutterDescription(), getDataStickDescription() };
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
