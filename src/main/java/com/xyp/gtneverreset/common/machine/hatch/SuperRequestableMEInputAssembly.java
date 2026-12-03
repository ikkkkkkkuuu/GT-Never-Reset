package com.xyp.gtneverreset.common.machine.hatch;

import java.lang.reflect.Field;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.xyp.gtneverreset.common.gui.modularui.hatch.SuperRequestableMEInputAssemblyGui;

import appeng.api.networking.security.BaseActionSource;
import appeng.api.networking.storage.IStackWatcher;
import appeng.api.storage.StorageChannel;
import appeng.api.storage.data.IAEStack;
import appeng.api.storage.data.IItemList;
import appeng.me.helpers.AENetworkProxy;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;

@IMetaTileEntity.SkipGenerateDescription
public final class SuperRequestableMEInputAssembly extends SuperRequestableMEInputBus {

    private static final String FLUID_INPUT_TAG = "assemblyFluidInput";

    private FluidInput fluidInput;

    public SuperRequestableMEInputAssembly(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private SuperRequestableMEInputAssembly(String name, int tier, String[] description, ITexture[][][] textures) {
        super(name, tier, description, textures);
    }

    @Override
    public MetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new SuperRequestableMEInputAssembly(mName, mTier, mDescriptionArray, mTextures);
    }

    @Override
    public void onPostTick(IGregTechTileEntity tile, long timer) {
        super.onPostTick(tile, timer);
        if (tile.isServerSide()) getFluidInput().onPostTick(tile, timer);
    }

    @Override
    public void onEnableWorking() {
        super.onEnableWorking();
        getFluidInput().onEnableWorking();
    }

    @Override
    public void onDisableWorking() {
        super.onDisableWorking();
        getFluidInput().onDisableWorking();
    }

    @Override
    public void onUnload() {
        if (fluidInput != null) fluidInput.onUnload();
        super.onUnload();
    }

    @Override
    public void onRemoval() {
        if (fluidInput != null) fluidInput.onRemoval();
        super.onRemoval();
    }

    public SuperRequestableMEInputHatch getFluidInput() {
        if (fluidInput == null) fluidInput = new FluidInput();
        fluidInput.attach();
        return fluidInput;
    }

    @Override
    protected void addWatchedStacks(IStackWatcher watcher) {
        super.addWatchedStacks(watcher);
        getFluidInput().addWatchedStacks(watcher);
    }

    @Override
    @SuppressWarnings("rawtypes")
    public void onStackChange(IItemList list, IAEStack fullStack, IAEStack diffStack, BaseActionSource source,
        StorageChannel channel) {
        if (channel == StorageChannel.FLUIDS) {
            getFluidInput().onStackChange(list, fullStack, diffStack, source, channel);
        } else {
            super.onStackChange(list, fullStack, diffStack, source, channel);
        }
    }

    @Override
    public String[] getDescription() {
        return new String[] {
            // #tr gtnr.hatch.super_requestable_me_input_assembly.slots
            // # Supplies 48 marked items and 48 marked fluids to multiblock machines over one ME channel
            // # zh_CN 为多方块机器提供物品和流体，各 48 格标记，共用一个 ME 频道
            StatCollector.translateToLocal("gtnr.hatch.super_requestable_me_input_assembly.slots"),
            // #tr gtnr.hatch.super_requestable_me_input_assembly.requests
            // # Manual marks can request ME crafting when stock falls below their target
            // # zh_CN 手动标记的物品或流体低于目标库存时，可请求 ME 合成补货
            StatCollector.translateToLocal("gtnr.hatch.super_requestable_me_input_assembly.requests") };
    }

    @Override
    public ModularPanel buildUI(PosGuiData data, PanelSyncManager sync, UISettings settings) {
        return new SuperRequestableMEInputAssemblyGui(this).build(data, sync, settings);
    }

    @Override
    public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        NBTTagCompound fluidTag = new NBTTagCompound();
        getFluidInput().saveNBTData(fluidTag);
        fluidTag.removeTag("proxy");
        tag.setTag(FLUID_INPUT_TAG, fluidTag);
    }

    @Override
    public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        getFluidInput().loadNBTData(tag.getCompoundTag(FLUID_INPUT_TAG));

    }

    @Override
    public NBTTagCompound getCopiedData(EntityPlayer player) {
        NBTTagCompound tag = super.getCopiedData(player);
        tag.setTag(FLUID_INPUT_TAG, getFluidInput().getCopiedData(player));
        return tag;
    }

    @Override
    public boolean pasteCopiedData(EntityPlayer player, NBTTagCompound tag) {
        if (!super.pasteCopiedData(player, tag)) return false;
        return !tag.hasKey(FLUID_INPUT_TAG, 10)
            || getFluidInput().pasteCopiedData(player, tag.getCompoundTag(FLUID_INPUT_TAG));
    }

    private final class FluidInput extends SuperRequestableMEInputHatch {

        private static final Field BASE_TILE = baseTileField();

        private FluidInput() {
            super(
                SuperRequestableMEInputAssembly.this.mName,
                SuperRequestableMEInputAssembly.this.mTier,
                new String[0],
                null);
        }

        private void attach() {
            IGregTechTileEntity tile = SuperRequestableMEInputAssembly.this.getBaseMetaTileEntity();
            if (getBaseMetaTileEntity() == tile) return;
            // GregTech's normal setter would replace the assembly on the shared tile.
            try {
                BASE_TILE.set(this, tile);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException("Cannot attach assembly fluid input", e);
            }
        }

        private static Field baseTileField() {
            try {
                Field field = MetaTileEntity.class.getDeclaredField("mBaseMetaTileEntity");
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException e) {
                throw new IllegalStateException("Missing GT meta-tile base reference", e);
            }
        }

        @Override
        public boolean isValid() {
            return SuperRequestableMEInputAssembly.this.isValid();
        }

        @Override
        protected void configureWatchers() {
            SuperRequestableMEInputAssembly.this.configureWatchers();
        }

        @Override
        public AENetworkProxy getProxy() {
            return SuperRequestableMEInputAssembly.this.getProxy();
        }

        @Override
        public boolean connectsToAllSides() {
            return SuperRequestableMEInputAssembly.this.connectsToAllSides();
        }

        @Override
        public void setConnectsToAllSides(boolean connects) {
            SuperRequestableMEInputAssembly.this.setConnectsToAllSides(connects);
        }

        @Override
        public void updateAE2ProxyColor() {
            // The assembly updates its shared node.
        }
    }
}
