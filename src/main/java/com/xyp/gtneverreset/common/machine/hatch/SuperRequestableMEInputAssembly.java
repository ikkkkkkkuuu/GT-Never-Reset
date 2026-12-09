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
        // #tr gtnr.hatch.super_requestable_me_input_assembly.machine_type
        // # Machine Type: {\\YELLOW}Requestable Stocking Input Assembly{\\RESET}
        // # zh_CN 机器类型：{\\YELLOW}可请求存储输入总成{\\RESET}
        String machineType = StatCollector
            .translateToLocal("gtnr.hatch.super_requestable_me_input_assembly.machine_type");
        // #tr gtnr.hatch.super_requestable_me_input_assembly.role
        // # Advanced item & fluid input for Multiblocks
        // # zh_CN 多方块机器的进阶物品与流体输入端
        String role = StatCollector.translateToLocal("gtnr.hatch.super_requestable_me_input_assembly.role");
        // #tr gtnr.hatch.super_requestable_me_input_assembly.stocking
        // # Retrieves directly from ME; keeps up to {\\AQUA}48 item & 48 fluid{\\RESET} types in stock (1 ME channel)
        // # zh_CN 可直接从ME网络中抽取物品与流体；可标记{\\AQUA}48种物品与48种流体{\\RESET}（共用1个ME频道）
        String stocking = StatCollector.translateToLocal("gtnr.hatch.super_requestable_me_input_assembly.stocking");
        // #tr gtnr.hatch.super_requestable_me_input_assembly.requests
        // # {\\GOLD}Auto-request{\\RESET} (manual): crafts items & fluids below target; order > 0 = batch (0 =
        // shortage)
        // # zh_CN {\\GOLD}自动请求补货{\\RESET}（手动模式）：物品与流体低于目标库存时向ME请求合成；下单量填0按缺口补货，正数按批量下单
        String requests = StatCollector.translateToLocal("gtnr.hatch.super_requestable_me_input_assembly.requests");
        // #tr gtnr.hatch.super_requestable_me_input_assembly.policy
        // # Right-click marks to set per-slot {\\GOLD}reserve & fixed supply{\\RESET}; no local storage
        // # zh_CN 右键标记可独立设置{\\GOLD}保留量与固定供给量{\\RESET}；本地不存物料，按消耗从ME扣除
        String policy = StatCollector.translateToLocal("gtnr.hatch.super_requestable_me_input_assembly.policy");
        // #tr gtnr.hatch.super_requestable_me_input_assembly.autopull
        // # Independent Auto-Pull with {\\AQUA}ore dict / fluid name regex{\\RESET}; toggling or pickup clears marks
        // # zh_CN 物品与流体支持独立自动拉取及{\\AQUA}矿词/流体名正则过滤{\\RESET}；开关自动拉取或拆下将清除标记与设置
        String autopull = StatCollector.translateToLocal("gtnr.hatch.super_requestable_me_input_assembly.autopull");
        // #tr gtnr.hatch.super_requestable_me_input_assembly.screwdriver
        // # Toggle item Auto-Pull by right-clicking with screwdriver, or use the GUI.
        // # zh_CN 使用螺丝刀右键或在GUI中开关物品自动拉取（流体自动拉取请在GUI中设置）。
        String screwdriver = StatCollector
            .translateToLocal("gtnr.hatch.super_requestable_me_input_assembly.screwdriver");
        // #tr gtnr.hatch.super_requestable_me_input_assembly.data_stick
        // # Configuration data (items & fluids) can be copy/pasted using a data stick.
        // # zh_CN 物品与流体配置数据可使用闪存复制/粘贴。
        String dataStick = StatCollector.translateToLocal("gtnr.hatch.super_requestable_me_input_assembly.data_stick");
        return new String[] { machineType, role, getTierDescription(), stocking, requests, policy, autopull,
            getCatalystDescription(), screwdriver, getWireCutterDescription(), dataStick };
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
