package com.xyp.gtneverreset.common.machine.hatch;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.api.IItemVault;
import com.xyp.gtneverreset.loader.BlockLoader;
import com.xyp.gtneverreset.utils.enums.BlockIcons;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import appeng.api.config.AccessRestriction;
import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.config.SecurityPermissions;
import appeng.api.implementations.IPowerChannelState;
import appeng.api.networking.GridFlags;
import appeng.api.networking.IGridNode;
import appeng.api.networking.energy.IAEPowerStorage;
import appeng.api.networking.events.MENetworkCellArrayUpdate;
import appeng.api.networking.events.MENetworkChannelsChanged;
import appeng.api.networking.events.MENetworkEventSubscribe;
import appeng.api.networking.events.MENetworkPowerStatusChange;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.MachineSource;
import appeng.api.storage.ICellContainer;
import appeng.api.storage.IMEInventory;
import appeng.api.storage.IMEInventoryHandler;
import appeng.api.storage.StorageChannel;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.api.storage.data.IItemList;
import appeng.api.util.AECableType;
import appeng.api.util.DimensionalCoord;
import appeng.me.GridAccessException;
import appeng.me.helpers.AENetworkProxy;
import appeng.me.helpers.IGridProxyable;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.IMEConnectable;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.render.TextureFactory;

public class VaultPortHatch extends MTEHatch
    implements ICellContainer, IGridProxyable, IActionHost, IPowerChannelState, IMEConnectable, IAEPowerStorage {

    private static final IIconContainer OVERLAY_FRONT = BlockIcons.OVERLAY_FRONT_ITEMVAULTPORTHATCH;

    public IItemVault controller;
    private AENetworkProxy gridProxy;
    private final BaseActionSource machineSource = new MachineSource(this);

    public final IMEInventoryHandler<IAEItemStack> itemHandler = new ItemMEInventory();
    public final IMEInventoryHandler<IAEFluidStack> fluidHandler = new FluidMEInventory();

    public VaultPortHatch(int aID, String aName, String aNameRegional) {
        super(
            aID,
            aName,
            aNameRegional,
            3,
            0,
            new String[] {
                // #tr gtnr.hatch.vault_port.tooltip.0
                // # Lets the ME network insert and extract items and fluids stored in the vault
                // # zh_CN 供 ME 网络存入和取出保险库中的物品与流体
                StatCollector.translateToLocal("gtnr.hatch.vault_port.tooltip.0"),
                // #tr gtnr.hatch.vault_port.network
                // # Connect ME on any side; requires a formed vault and one channel, and supplies ME power
                // # zh_CN 可从任意面连接 ME；需要保险库成型和一个频道，并为 ME 网络供电
                StatCollector.translateToLocal("gtnr.hatch.vault_port.network") });
    }

    public VaultPortHatch(String aName, int aTier, String[] aDescription, ITexture[][][] aTextures) {
        super(aName, aTier, 0, aDescription, aTextures);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity aTileEntity) {
        return new VaultPortHatch(mName, mTier, mDescriptionArray, mTextures);
    }

    @Override
    public void onFirstTick(IGregTechTileEntity baseMetaTileEntity) {
        super.onFirstTick(baseMetaTileEntity);
        AENetworkProxy proxy = getProxy();
        if (proxy != null) proxy.onReady();
    }

    @Override
    public void onPostTick(IGregTechTileEntity aBaseMetaTileEntity, long aTick) {
        super.onPostTick(aBaseMetaTileEntity, aTick);
        if (aBaseMetaTileEntity.isServerSide()) {
            if (controller != null && !controller.isValid()) {
                unbind();
            }
        }
    }

    @Override
    public void onRemoval() {
        unbind();
        super.onRemoval();
    }

    @Override
    public void onFacingChange() {
        super.onFacingChange();
        updateValidGridProxySides();
    }

    @Override
    public void securityBreak() {}

    public void bind(IItemVault controller) {
        if (this.controller == controller) return;
        unbind();
        this.controller = controller;
        if (controller == null) return;
        publishInventory(false);
        if (getPriority() != 0) refreshCellArray();
    }

    public void unbind() {
        if (this.controller == null) return;
        int oldPriority = getPriority();
        publishInventory(true);
        this.controller = null;
        if (oldPriority != 0) refreshCellArray();
    }

    private void publishInventory(boolean withdrawing) {
        if (controller.hasItem()) publishChannel(StorageChannel.ITEMS, controller.getStoreItems(), withdrawing);
        if (controller.hasFluid()) publishChannel(StorageChannel.FLUIDS, controller.getStoreFluids(), withdrawing);
    }

    private void publishChannel(StorageChannel channel, IItemList<? extends IAEStack<?>> snapshot,
        boolean withdrawing) {
        // The vault returns independent stacks. Use a plain list for signed deltas: AE iterates it once per
        // listener and again for stack watchers, and some IItemList implementations skip negative quantities.
        List<IAEStack<?>> changes = new ArrayList<>(snapshot.size());
        for (var stack : snapshot) {
            long amount = stack.getStackSize();
            if (amount <= 0) continue;
            // Publish only storage deltas, without carrying crafting/request flags from the original stack.
            stack.reset();
            stack.setStackSize(withdrawing ? -amount : amount);
            changes.add(stack);
        }
        if (!changes.isEmpty()) postInventoryChanges(channel, Collections.unmodifiableList(changes));
    }

    protected void postInventoryChanges(StorageChannel channel, List<IAEStack<?>> changes) {
        AENetworkProxy proxy = getProxy();
        if (proxy == null) return;
        try {
            proxy.getStorage()
                .postAlterationOfStoredItems(channel, changes, machineSource);
        } catch (GridAccessException ignored) {}
    }

    @Override
    public AENetworkProxy getProxy() {
        if (gridProxy == null) {
            if (getBaseMetaTileEntity() instanceof IGridProxyable) {
                gridProxy = new AENetworkProxy(this, "proxy", GTNRItemList.VaultPortHatch.get(1), true);
                gridProxy.setFlags(GridFlags.REQUIRE_CHANNEL);
                gridProxy.setIdlePowerUsage(0);
                var bmte = getBaseMetaTileEntity();
                updateValidGridProxySides();
                if (bmte.getWorld() != null) {
                    gridProxy.setOwner(
                        bmte.getWorld()
                            .getPlayerEntityByName(bmte.getOwnerName()));
                }
            }
        }
        return gridProxy;
    }

    public void updateValidGridProxySides() {
        AENetworkProxy proxy = getProxy();
        if (proxy != null) proxy.setValidSides(EnumSet.complementOf(EnumSet.of(ForgeDirection.UNKNOWN)));
    }

    public boolean canConfigureStoragePriority(EntityPlayer player) {
        if (player.worldObj.isRemote) return false;
        AENetworkProxy proxy = getProxy();
        if (proxy == null) return false;
        try {
            return proxy.getSecurity()
                .hasPermission(player, SecurityPermissions.BUILD);
        } catch (GridAccessException ignored) {
            return false;
        }
    }

    @Override
    public IGridNode getActionableNode() {
        AENetworkProxy gp = getProxy();
        return gp != null ? gp.getNode() : null;
    }

    @Override
    public IGridNode getGridNode(ForgeDirection forgeDirection) {
        AENetworkProxy gp = getProxy();
        return gp != null ? gp.getNode() : null;
    }

    @Override
    public AECableType getCableConnectionType(ForgeDirection forgeDirection) {
        return AECableType.SMART;
    }

    @Override
    public DimensionalCoord getLocation() {
        IGregTechTileEntity gtm = this.getBaseMetaTileEntity();
        return new DimensionalCoord(gtm.getWorld(), gtm.getXCoord(), gtm.getYCoord(), gtm.getZCoord());
    }

    @Override
    @SuppressWarnings("rawtypes")
    public List<IMEInventoryHandler> getCellArray(StorageChannel channel) {
        if (channel == StorageChannel.ITEMS) {
            return Collections.singletonList(itemHandler);
        } else if (channel == StorageChannel.FLUIDS) {
            return Collections.singletonList(fluidHandler);
        }
        return Collections.emptyList();
    }

    @Override
    public void saveChanges(IMEInventory cellInventory) {
        // This is handled by host itself.
    }

    public void postUpdateAEItem(IAEItemStack stack, long amount) {
        if (stack == null || amount == 0) return;
        // Preserve custom ports' callbacks and foreign stack conversion. Native getItemStack snapshots NBT
        // before any listener can change the request. AEItemStack.copy() would share the mutable definition.
        ItemStack item = stack.getItemStack();
        if (getClass() != VaultPortHatch.class || !(stack instanceof AEItemStack)) {
            postUpdateItem(item, amount);
            return;
        }
        postInventoryChanges(StorageChannel.ITEMS, new ItemChange(item, amount));
    }

    public void postUpdateItem(ItemStack itemStack, long amt) {
        if (itemStack == null || amt == 0) return;
        AENetworkProxy proxy = getProxy();
        if (proxy == null) return;
        try {
            proxy.getStorage()
                .postAlterationOfStoredItems(
                    StorageChannel.ITEMS,
                    Collections.singletonList(
                        AEItemStack.create(itemStack)
                            .setStackSize(amt)),
                    this.machineSource);
        } catch (GridAccessException e) {}
    }

    public void postUpdateFluid(FluidStack fluid, long amt) {
        if (fluid == null || amt == 0) return;
        AENetworkProxy proxy = getProxy();
        if (proxy == null) return;
        try {
            proxy.getStorage()
                .postAlterationOfStoredItems(
                    StorageChannel.FLUIDS,
                    Collections.singletonList(
                        AEFluidStack.create(fluid)
                            .setStackSize(amt)),
                    this.machineSource);
        } catch (GridAccessException e) {}
    }

    @Override
    public double injectAEPower(double amt, Actionable mode) {
        return 0;
    }

    @Override
    public double extractAEPower(double amt, Actionable mode, PowerMultiplier usePowerMultiplier) {
        return amt;
    }

    @Override
    public ITexture getCasingTexture() {
        return BlockLoader.eddingtonWallCasing.getCasingTexture();
    }

    @Override
    public ITexture[] getTexturesActive(ITexture aBaseTexture) {
        return new ITexture[] { aBaseTexture, TextureFactory.of(Textures.BlockIcons.OVERLAY_PIPE_IN),
            TextureFactory.builder()
                .addIcon(OVERLAY_FRONT)
                .extFacing()
                .build() };
    }

    @Override
    public ITexture[] getTexturesInactive(ITexture aBaseTexture) {
        return new ITexture[] { aBaseTexture, TextureFactory.of(Textures.BlockIcons.OVERLAY_PIPE_IN),
            TextureFactory.builder()
                .addIcon(OVERLAY_FRONT)
                .extFacing()
                .build() };
    }

    @MENetworkEventSubscribe
    public void powerRender(final MENetworkPowerStatusChange c) {
        refreshCellArray();
    }

    @MENetworkEventSubscribe
    public void channelRender(final MENetworkChannelsChanged c) {
        refreshCellArray();
    }

    public void refreshCellArray() {
        try {
            AENetworkProxy proxy = getProxy();
            if (proxy != null && proxy.isActive()) {
                proxy.getGrid()
                    .postEvent(new MENetworkCellArrayUpdate());
            }
        } catch (GridAccessException e) {}
    }

    @Override
    public void saveNBTData(NBTTagCompound aNBT) {
        super.saveNBTData(aNBT);

        if (this.gridProxy != null) {
            NBTTagCompound proxyTag = new NBTTagCompound();
            this.gridProxy.writeToNBT(proxyTag);
            aNBT.setTag("gridProxy", proxyTag);
        }
    }

    @Override
    public void loadNBTData(NBTTagCompound aNBT) {
        super.loadNBTData(aNBT);
        NBTTagCompound proxyTag = aNBT.getCompoundTag("gridProxy");
        AENetworkProxy proxy = getProxy();
        if (proxy != null) proxy.readFromNBT(proxyTag);
    }

    @Override
    public boolean isFacingValid(ForgeDirection facing) {
        return true;
    }

    @Override
    public int getPriority() {
        return controller == null ? 0 : controller.getStoragePriority();
    }

    @Override
    public boolean connectsToAllSides() {
        return true;
    }

    @Override
    public void setConnectsToAllSides(boolean connects) {
        updateValidGridProxySides();
    }

    @Override
    public boolean isPowered() {
        return getProxy() != null && getProxy().isPowered();
    }

    @Override
    public boolean isActive() {
        return getProxy() != null && getProxy().isActive();
    }

    @Override
    public double getAEMaxPower() {
        return Long.MAX_VALUE / 10000d;
    }

    @Override
    public double getAECurrentPower() {
        return Long.MAX_VALUE / 10000d;
    }

    @Override
    public boolean isAEPublicPowerStorage() {
        return true;
    }

    @Override
    public AccessRestriction getPowerFlow() {
        return AccessRestriction.READ_WRITE;
    }

    @Override
    public boolean isInfinite() {
        return true;
    }

    // AE ignores reentrant changes on the same monitor before iteration. Only construct the AE definition
    // for delivered changes, sharing one signed delta across all listeners and stack watchers.
    private static final class ItemChange extends AbstractList<IAEStack<?>> {

        private final ItemStack item;
        private final long amount;
        private IAEItemStack change;

        private ItemChange(ItemStack item, long amount) {
            this.item = item;
            this.amount = amount;
        }

        @Override
        public IAEItemStack get(int index) {
            if (index != 0) throw new IndexOutOfBoundsException(Integer.toString(index));
            if (change == null) change = AEItemStack.create(item)
                .setStackSize(amount);
            return change;
        }

        @Override
        public int size() {
            return 1;
        }
    }

    private final class ItemMEInventory implements IMEInventoryHandler<IAEItemStack> {

        @Override
        public IAEItemStack injectItems(IAEItemStack input, Actionable mode, BaseActionSource src) {
            if (input == null || (!(input instanceof AEItemStack) && input.getItemStack() == null)) return null;
            if (controller == null || getBaseMetaTileEntity() == null || !controller.hasItem()) return input;
            if (mode != Actionable.SIMULATE) getBaseMetaTileEntity().markDirty();
            long amount = controller.injectItems(input, mode != Actionable.SIMULATE);
            if (amount == 0) return input;
            if (amount == input.getStackSize()) return null;
            return AEItemStack.create(input.getItemStack())
                .setStackSize(input.getStackSize() - amount);
        }

        @Override
        public IAEItemStack extractItems(IAEItemStack request, Actionable mode, BaseActionSource src) {
            if (request == null) return null;
            if (controller == null || getBaseMetaTileEntity() == null || !controller.hasItem()) return null;
            if (mode != Actionable.SIMULATE) getBaseMetaTileEntity().markDirty();
            long amount = controller.extractItems(request, mode != Actionable.SIMULATE);
            if (amount == 0) return null;
            if (amount == request.getStackSize()) return request.copy();
            return AEItemStack.create(request.getItemStack())
                .setStackSize(amount);
        }

        @Override
        public StorageChannel getChannel() {
            return StorageChannel.ITEMS;
        }

        @Override
        public AccessRestriction getAccess() {
            return AccessRestriction.READ_WRITE;
        }

        @Override
        public boolean isPrioritized(IAEItemStack input) {
            return true;
        }

        @Override
        public boolean canAccept(IAEItemStack input) {
            if (input == null || controller == null || getBaseMetaTileEntity() == null || !controller.hasItem())
                return false;
            // A zero-size AE stack is a type probe. Simulate one unit without changing the caller's stack.
            if (input.getStackSize() == 0) input = input.copy()
                .setStackSize(1);
            return controller.injectItems(input, false) > 0;
        }

        @Override
        public int getPriority() {
            return VaultPortHatch.this.getPriority();
        }

        @Override
        public int getSlot() {
            return 0;
        }

        @Override
        public boolean validForPass(int i) {
            return true;
        }

        @Override
        public IItemList<IAEItemStack> getAvailableItems(IItemList<IAEItemStack> out, int iteration) {
            if (controller != null && controller.hasItem()) {
                controller.copyItemsTo(out);
            }
            return out;
        }
    }

    private final class FluidMEInventory implements IMEInventoryHandler<IAEFluidStack> {

        @Override
        public IAEFluidStack injectItems(IAEFluidStack input, Actionable mode, BaseActionSource src) {
            if (input == null || (!(input instanceof AEFluidStack) && input.getFluidStack() == null)) return null;
            if (controller == null || getBaseMetaTileEntity() == null || !controller.hasFluid()) return input;
            if (mode != Actionable.SIMULATE) getBaseMetaTileEntity().markDirty();
            long amount = controller.injectFluids(input, mode != Actionable.SIMULATE);
            if (amount == 0) return input;
            if (amount == input.getStackSize()) return null;
            return AEFluidStack.create(input.getFluidStack())
                .setStackSize(input.getStackSize() - amount);
        }

        @Override
        public IAEFluidStack extractItems(IAEFluidStack request, Actionable mode, BaseActionSource src) {
            if (request == null) return null;
            if (controller == null || getBaseMetaTileEntity() == null || !controller.hasFluid()) return null;
            if (mode != Actionable.SIMULATE) getBaseMetaTileEntity().markDirty();
            long amount = controller.extractFluids(request, mode != Actionable.SIMULATE);
            if (amount == 0) return null;
            if (amount == request.getStackSize()) return request.copy();
            return AEFluidStack.create(request.getFluidStack())
                .setStackSize(amount);
        }

        @Override
        public StorageChannel getChannel() {
            return StorageChannel.FLUIDS;
        }

        @Override
        public AccessRestriction getAccess() {
            return AccessRestriction.READ_WRITE;
        }

        @Override
        public boolean isPrioritized(IAEFluidStack input) {
            return true;
        }

        @Override
        public boolean canAccept(IAEFluidStack input) {
            if (input == null || controller == null || getBaseMetaTileEntity() == null || !controller.hasFluid())
                return false;
            if (input.getStackSize() == 0) input = input.copy()
                .setStackSize(1);
            return controller.injectFluids(input, false) > 0;
        }

        @Override
        public int getPriority() {
            return VaultPortHatch.this.getPriority();
        }

        @Override
        public int getSlot() {
            return 0;
        }

        @Override
        public boolean validForPass(int i) {
            return true;
        }

        @Override
        public IItemList<IAEFluidStack> getAvailableItems(IItemList<IAEFluidStack> out, int iteration) {
            if (controller != null && controller.hasFluid()) {
                controller.copyFluidsTo(out);
            }
            return out;
        }
    }

}
