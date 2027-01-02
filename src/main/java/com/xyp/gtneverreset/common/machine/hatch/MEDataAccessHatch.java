package com.xyp.gtneverreset.common.machine.hatch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;

import com.cleanroommc.modularui.utils.item.IItemHandlerModifiable;
import com.cleanroommc.modularui.utils.item.ItemStackHandler;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import appeng.api.config.FuzzyMode;
import appeng.api.implementations.IPowerChannelState;
import appeng.api.networking.GridFlags;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.networking.storage.IBaseMonitor;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.IMEMonitorHandlerReceiver;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.util.AECableType;
import appeng.api.util.DimensionalCoord;
import appeng.me.GridAccessException;
import appeng.me.helpers.AENetworkProxy;
import appeng.me.helpers.IGridProxyable;
import appeng.util.item.AEItemStack;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Textures.BlockIcons;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchDataAccess;
import gregtech.api.render.TextureFactory;
import gregtech.api.util.GTRecipe.RecipeAssemblyLine;
import gregtech.api.util.GTUtility.ItemId;

/**
 * Exposes ME data sticks to assembly lines without moving or owning the physical items.
 * Network callbacks invalidate a snapshot; the server refreshes it before recipe reads and notifies GT watchers.
 * Only AE node state is persisted, so a loaded hatch must reconnect before granting access to research.
 */
@IMetaTileEntity.SkipGenerateDescription
public class MEDataAccessHatch extends MTEHatchDataAccess
    implements IGridProxyable, IPowerChannelState, IMEMonitorHandlerReceiver<IAEItemStack> {

    private final MEDataStickSnapshot snapshot = new MEDataStickSnapshot();
    private final ItemStackHandler automationInventory = new ItemStackHandler(0);
    private AENetworkProxy proxy;
    private IMEMonitor<IAEItemStack> monitor;
    private ItemStack dataStickTemplate;
    private boolean refreshPending = true;
    private boolean refreshing;
    private boolean ready;

    public MEDataAccessHatch(int id, String name, String regionalName) {
        super(id, name, regionalName, VoltageIndex.IV);
    }

    public MEDataAccessHatch(String name, String[] description, ITexture[][][] textures) {
        super(name, VoltageIndex.IV, description, textures);
    }

    @Override
    public MetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new MEDataAccessHatch(mName, mDescriptionArray, mTextures);
    }

    @Override
    public void onFirstTick(IGregTechTileEntity tile) {
        super.onFirstTick(tile);
        if (tile.isServerSide()) {
            ready = true;
            getProxy().onReady();
            refreshSnapshot();
        }
    }

    @Override
    public void onPostTick(IGregTechTileEntity tile, long tick) {
        super.onPostTick(tile, tick);
        if (tile.isServerSide()) {
            if (tick % 400 == 0) refreshPending = true;
            refreshSnapshot();
        }
    }

    @Override
    public void onUnload() {
        disconnect();
        super.onUnload();
    }

    @Override
    public void onRemoval() {
        disconnect();
        super.onRemoval();
    }

    private void disconnect() {
        ready = false;
        setMonitor(null);
        if (snapshot.clear()) super.onContentsChanged(-1);
    }

    @Override
    public void onFacingChange() {
        getProxy().setValidSides(EnumSet.of(getBaseMetaTileEntity().getFrontFacing()));
        refreshPending = true;
    }

    @Override
    public void gridChanged() {
        refreshPending = true;
    }

    @Override
    public void securityBreak() {}

    /** Invalidates the inherited recipe cache only when the visible research actually changes. */
    private void refreshSnapshot() {
        if (refreshing || !ready || !getBaseMetaTileEntity().isServerSide()) return;
        refreshing = true;
        try {
            if (!isActive() || !isPowered()) {
                setMonitor(null);
                if (snapshot.clear()) super.onContentsChanged(-1);
                return;
            }
            setMonitor(
                getProxy().getStorage()
                    .getItemInventory());
            if (!refreshPending) return;
            // The monitor broadcasts every ME item transfer. Resolve the template once per research refresh.
            ItemStack dataStick = ItemList.Tool_DataStick.get(1);
            dataStickTemplate = dataStick;
            refreshPending = false;
            List<ItemStack> contents = new ArrayList<>();
            for (IAEItemStack stack : monitor.getStorageList()
                .findFuzzy(AEItemStack.create(dataStick), FuzzyMode.IGNORE_ALL)) {
                // Craftable-only entries and zero-sized cached entries must not authorize research.
                if (stack.getStackSize() <= 0) continue;
                ItemStack copy = stack.getItemStack();
                copy.stackSize = 1;
                contents.add(copy);
            }
            if (snapshot.replace(contents, dataStick)) super.onContentsChanged(-1);
        } catch (GridAccessException ignored) {
            setMonitor(null);
            refreshPending = true;
            if (snapshot.clear()) super.onContentsChanged(-1);
        } finally {
            refreshing = false;
        }
    }

    private void setMonitor(IMEMonitor<IAEItemStack> next) {
        if (monitor == next) return;
        if (monitor != null) monitor.removeListener(this);
        monitor = next;
        dataStickTemplate = null;
        refreshPending = true;
        if (monitor != null) monitor.addListener(this, monitor);
    }

    @Override
    public void postChange(IBaseMonitor<IAEItemStack> source, Iterable<IAEItemStack> changes,
        BaseActionSource actionSource) {
        ItemStack dataStick = dataStickTemplate;
        if (source != monitor || refreshPending || dataStick == null) return;
        // AE2 broadcasts each insertion/extraction as a singleton list. Avoid one iterator per hatch.
        if (changes instanceof List<IAEItemStack>list && list.size() == 1) {
            if (matchesDataStick(list.get(0), dataStick)) refreshPending = true;
            return;
        }
        for (IAEItemStack stack : changes) {
            if (matchesDataStick(stack, dataStick)) {
                refreshPending = true;
                return;
            }
        }
    }

    private static boolean matchesDataStick(IAEItemStack stack, ItemStack dataStick) {
        return stack.getItem() == dataStick.getItem() && stack.getItemDamage() == dataStick.getItemDamage();
    }

    @Override
    public void onListUpdate() {
        refreshPending = true;
    }

    @Override
    public boolean isValid(Object token) {
        return ready && monitor != null && token == monitor;
    }

    @Override
    public List<RecipeAssemblyLine> getAssemblyLineRecipes() {
        refreshSnapshot();
        return super.getAssemblyLineRecipes();
    }

    @Override
    public int getSizeInventory() {
        refreshSnapshot();
        return snapshot.size();
    }

    @Override
    public ItemStack getStackInSlot(int index) {
        refreshSnapshot();
        return snapshot.get(index);
    }

    /** The virtual research slots must never be offered to item-transfer handlers. */
    @Override
    public IItemHandlerModifiable getInventoryHandler() {
        return automationInventory;
    }

    @Override
    public boolean isValidSlot(int index) {
        return false;
    }

    @Override
    public boolean isItemValidForSlot(int index, ItemStack stack) {
        return false;
    }

    @Override
    public boolean allowPullStack(IGregTechTileEntity tile, int index, ForgeDirection side, ItemStack stack) {
        return false;
    }

    @Override
    public boolean allowPutStack(IGregTechTileEntity tile, int index, ForgeDirection side, ItemStack stack) {
        return false;
    }

    @Override
    public ItemStack decrStackSize(int index, int amount) {
        return null;
    }

    @Override
    public void setInventorySlotContents(int index, ItemStack stack) {}

    @Override
    public boolean shouldDropItemAt(int index) {
        return false;
    }

    @Override
    public AENetworkProxy getProxy() {
        if (proxy == null) {
            proxy = new AENetworkProxy(this, "proxy", GTNRItemList.MEDataAccessHatch.get(1), true);
            proxy.setFlags(GridFlags.REQUIRE_CHANNEL);
            proxy.setValidSides(EnumSet.of(getBaseMetaTileEntity().getFrontFacing()));
            if (getBaseMetaTileEntity().getWorld() != null) {
                proxy.setOwner(
                    getBaseMetaTileEntity().getWorld()
                        .getPlayerEntityByName(getBaseMetaTileEntity().getOwnerName()));
            }
        }
        return proxy;
    }

    @Override
    public IGridNode getGridNode(ForgeDirection side) {
        return getProxy().getNode();
    }

    @Override
    public AECableType getCableConnectionType(ForgeDirection side) {
        return side == getBaseMetaTileEntity().getFrontFacing() ? AECableType.SMART : AECableType.NONE;
    }

    @Override
    public DimensionalCoord getLocation() {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        return new DimensionalCoord(tile.getWorld(), tile.getXCoord(), tile.getYCoord(), tile.getZCoord());
    }

    @Override
    public ITexture[] getTexturesActive(ITexture background) {
        return new ITexture[] { background, TextureFactory.of(BlockIcons.OVERLAY_ME_INPUT_HATCH_ACTIVE) };
    }

    @Override
    public ITexture[] getTexturesInactive(ITexture background) {
        return new ITexture[] { background, TextureFactory.of(BlockIcons.OVERLAY_ME_INPUT_HATCH) };
    }

    @Override
    public String[] getDescription() {
        int tier = Math.max(0, Math.min(mTier, GTValues.VN.length - 1));
        return new String[] {
            // #tr gtnr.tooltip.gtneverreset.me_data_access.machine_type
            // # Machine Type: {\\YELLOW}ME Data Access Hatch{\\RESET}
            // # zh_CN 机器类型：{\\YELLOW}ME数据访问仓{\\RESET}
            StatCollector.translateToLocal("gtnr.tooltip.gtneverreset.me_data_access.machine_type"),
            // #tr gtnr.tooltip.gtneverreset.me_data_access.role
            // # Data Access for Multiblocks
            // # zh_CN 多方块机器的数据访问接口
            StatCollector.translateToLocal("gtnr.tooltip.gtneverreset.me_data_access.role"),
            // #tr gtnr.tooltip.gtneverreset.me_data_access.tier
            // # Hatch Tier: %s
            // # zh_CN 仓室等级：%s
            StatCollector.translateToLocalFormatted(
                "gtnr.tooltip.gtneverreset.me_data_access.tier",
                GTValues.TIER_COLORS[tier] + GTValues.VN[tier]),
            // #tr gtnr.tooltip.gtneverreset.me_data_access.0
            // # Supplies multiblocks with recipes from Data Sticks in ME storage (1 ME channel)
            // # zh_CN 读取ME网络中存储的所有闪存，为多方块机器提供配方（消耗1个ME频道）
            StatCollector.translateToLocal("gtnr.tooltip.gtneverreset.me_data_access.0"),
            // #tr gtnr.tooltip.gtneverreset.me_data_access.1
            // # Data Sticks stay in ME storage and can serve multiple machines; no manual loading needed
            // # zh_CN 闪存保留在ME存储中，无需手动装入，可供多台机器共享
            StatCollector.translateToLocal("gtnr.tooltip.gtneverreset.me_data_access.1"),
            // #tr gtnr.tooltip.gtneverreset.me_data_access.2
            // # Connect ME on the front face; requires ME network power.
            // # zh_CN 从正面连接ME网络；需要ME网络供电。
            StatCollector.translateToLocal("gtnr.tooltip.gtneverreset.me_data_access.2") };
    }

    @Override
    public boolean onRightclick(IGregTechTileEntity tile, EntityPlayer player) {
        return false;
    }

    @Override
    public void saveNBTData(NBTTagCompound nbt) {
        super.saveNBTData(nbt);
        getProxy().writeToNBT(nbt);
    }

    @Override
    public void loadNBTData(NBTTagCompound nbt) {
        super.loadNBTData(nbt);
        ready = false;
        setMonitor(null);
        snapshot.clear();
        refreshPending = true;
        getProxy().readFromNBT(nbt);
        super.onContentsChanged(-1);
    }

    @Override
    public boolean isPowered() {
        return proxy != null && proxy.isPowered();
    }

    @Override
    public boolean isActive() {
        return proxy != null && proxy.isActive();
    }

    static final class MEDataStickSnapshot {

        private Map<ItemId, ItemStack> sticks = Collections.emptyMap();
        private ItemStack[] slots = new ItemStack[0];

        /** Replaces network contents, preserving NBT identity and reporting additions, removals or research changes. */
        boolean replace(Iterable<ItemStack> contents, ItemStack dataStick) {
            Map<ItemId, ItemStack> next = new LinkedHashMap<>();
            for (ItemStack stack : contents) {
                if (stack == null || stack.stackSize <= 0 || !matches(stack, dataStick)) continue;
                ItemStack copy = stack.copy();
                copy.stackSize = 1;
                next.put(ItemId.createNoCopy(copy.getItem(), copy.getItemDamage(), copy.getTagCompound()), copy);
            }
            if (sticks.keySet()
                .equals(next.keySet())) return false;
            sticks = next;
            slots = next.values()
                .toArray(new ItemStack[0]);
            return true;
        }

        static boolean matches(ItemStack stack, ItemStack dataStick) {
            return stack != null && dataStick != null
                && stack.getItem() == dataStick.getItem()
                && stack.getItemDamage() == dataStick.getItemDamage();
        }

        boolean clear() {
            if (slots.length == 0) return false;
            sticks = Collections.emptyMap();
            slots = new ItemStack[0];
            return true;
        }

        int size() {
            return slots.length;
        }

        ItemStack get(int index) {
            return index < 0 || index >= slots.length ? null : slots[index].copy();
        }
    }

}
