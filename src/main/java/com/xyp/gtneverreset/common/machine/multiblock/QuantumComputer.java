package com.xyp.gtneverreset.common.machine.multiblock;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.function.Consumer;

import javax.annotation.Nonnull;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.gtnewhorizon.structurelib.structure.StructureUtility;
import com.xyp.gtneverreset.api.machine.MultiblockTooltipSource;
import com.xyp.gtneverreset.common.crafting.quantum.ae2.QuantumCraftingCpuCluster;
import com.xyp.gtneverreset.common.gui.modularui.multiblock.QuantumComputerGui;
import com.xyp.gtneverreset.common.machine.tooltip.AutoMultiblockTooltipBuilder;
import com.xyp.gtneverreset.common.me.storage.MachineStorageTransfer;
import com.xyp.gtneverreset.common.me.storage.PortableMachineInventory;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import appeng.api.networking.GridFlags;
import appeng.api.networking.IGridNode;
import appeng.api.networking.events.MENetworkChannelsChanged;
import appeng.api.networking.events.MENetworkCraftingCpuChange;
import appeng.api.networking.events.MENetworkEventSubscribe;
import appeng.api.networking.events.MENetworkPowerStatusChange;
import appeng.api.networking.security.IActionHost;
import appeng.api.util.AECableType;
import appeng.api.util.DimensionalCoord;
import appeng.api.util.WorldCoord;
import appeng.helpers.ICustomNameObject;
import appeng.me.GridAccessException;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.me.helpers.AENetworkProxy;
import appeng.me.helpers.IGridProxyable;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.Textures;
import gregtech.api.enums.VoidingMode;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.modularui.IAddGregtechLogo;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase;
import gregtech.api.render.TextureFactory;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.GTUtility;
import gregtech.api.util.MultiblockTooltipBuilder;
import gregtech.common.gui.modularui.multiblock.base.MTEMultiBlockBaseGui;
import it.unimi.dsi.fastutil.objects.ReferenceArrayList;

/**
 * Compact, fixed-singularity AE crafting CPU controller. Five GregTech casings surround the controller in the
 * same 3x2x1 layout as the ore processor. Each accepted order receives its own persistent CPU; completed CPUs
 * are reclaimed only after both item and native fluid inventories are empty. The AE grid remains responsible
 * for channels, while this controller and its dispatches consume no energy.
 *
 * @see QuantumCraftingCpuCluster
 */
@IMetaTileEntity.SkipGenerateDescription
@IMetaTileEntity.SkipGenerateName
public class QuantumComputer extends MTEExtendedPowerMultiBlockBase<QuantumComputer>
    implements ISurvivalConstructable, IActionHost, IGridProxyable, IAddGregtechLogo, ICustomNameObject,
    MultiblockTooltipSource, PortableMachineInventory.Owner {

    private static final String STRUCTURE_NAME = "quantum_computer";
    private static final String STRUCTURE_PIECE = "main";
    private static final int HORIZONTAL_OFFSET = 1;
    private static final int VERTICAL_OFFSET = 1;
    private static final int DEPTH_OFFSET = 0;
    private static final String CPU_RECOVERY = "cpuRecovery";

    public int width = 3;
    public int height = 2;
    public int depth = 1;
    public long maximumStorage = Long.MAX_VALUE;
    public int maximumParallel = Integer.MAX_VALUE;
    public boolean enabledSingularityCore = true;
    public String customName = "";
    public final List<QuantumCraftingCpuCluster> cpus = new ReferenceArrayList<>();

    public QuantumCraftingCpuCluster virtualCPU = null;
    private AENetworkProxy gridProxy;

    private boolean wasActive = false;
    private boolean removingCPUs;
    private final PortableMachineInventory portableInventory = new PortableMachineInventory(
        MachineStorageTransfer.QUANTUM_CPU);

    private IStructureDefinition<QuantumComputer> structureDefinition;

    public QuantumComputer(int aID, String aName, String aNameRegional) {
        super(aID, aName, aNameRegional);
    }

    public QuantumComputer(String aName) {
        super(aName);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity aTileEntity) {
        return new QuantumComputer(mName);
    }

    @Override
    public void onFirstTick(IGregTechTileEntity baseMetaTileEntity) {
        super.onFirstTick(baseMetaTileEntity);
        if (checkStructure(true, getBaseMetaTileEntity())) {
            this.mStartUpCheck = -1;
            this.mUpdate = 200;
        }
        getProxy().onReady();
    }

    @Override
    public void onPostTick(IGregTechTileEntity aBaseMetaTileEntity, long aTick) {
        super.onPostTick(aBaseMetaTileEntity, aTick);
        if (aBaseMetaTileEntity.isAllowedToWork()) aBaseMetaTileEntity.disableWorking();
        if (aBaseMetaTileEntity.isServerSide()) {
            if (aTick % 20 == 0 && portableInventory.restore(aBaseMetaTileEntity, this::readRecoveryContents)) {
                postCPUClusterChangeEvent();
            }
            boolean active = isActive();
            if (active != wasActive) {
                wasActive = active;
                if (active) createVirtualCPU();
                postCPUClusterChangeEvent();
            }
        }
    }

    @Override
    public void onBlockDestroyed() {
        World world = getBaseMetaTileEntity().getWorld();
        if (!world.isRemote && !world.captureBlockSnapshots && !world.restoringBlockSnapshots) {
            cancelCPUsForRemoval();
            cpus.forEach(QuantumCraftingCpuCluster::markDestroyed);
            if (virtualCPU != null) virtualCPU.markDestroyed();
        }
        super.onBlockDestroyed();
        postCPUClusterChangeEvent();
    }

    @Override
    public IStructureDefinition<QuantumComputer> getStructureDefinition() {
        if (structureDefinition != null) return structureDefinition;
        structureDefinition = StructureDefinition.<QuantumComputer>builder()
            .addShape(STRUCTURE_PIECE, StructureUtility.transpose(MultiblockStructureLoader.load(STRUCTURE_NAME)))
            .addElement('A', StructureUtility.ofBlock(GregTechAPI.sBlockCasings2, 0))
            .build();
        return structureDefinition;
    }

    @Override
    public void construct(ItemStack stack, boolean hintsOnly) {
        buildPiece(STRUCTURE_PIECE, stack, hintsOnly, HORIZONTAL_OFFSET, VERTICAL_OFFSET, DEPTH_OFFSET);
    }

    @Override
    public int survivalConstruct(ItemStack stack, int budget, ISurvivalBuildEnvironment env) {
        if (mMachine) return -1;
        return survivalBuildPiece(
            STRUCTURE_PIECE,
            stack,
            HORIZONTAL_OFFSET,
            VERTICAL_OFFSET,
            DEPTH_OFFSET,
            budget,
            env,
            false,
            true);
    }

    @Override
    public void checkMachine(IGregTechTileEntity tile, ItemStack stack, List<StructureError> errors) {
        boolean formed = checkPiece(STRUCTURE_PIECE, HORIZONTAL_OFFSET, VERTICAL_OFFSET, DEPTH_OFFSET, errors);
        getProxy().setValidSides(
            formed ? EnumSet.complementOf(EnumSet.of(ForgeDirection.UNKNOWN)) : EnumSet.noneOf(ForgeDirection.class));
        if (formed) createVirtualCPU();
        postCPUClusterChangeEvent();
    }

    public void postCPUClusterChangeEvent() {
        if (getProxy().getNode() == null) return;
        try {
            getProxy().getGrid()
                .postEvent(new MENetworkCraftingCpuChange(getProxy().getNode()));
        } catch (GridAccessException ignored) {}
    }

    public boolean isVirtualCPU(Object cluster) {
        return virtualCPU == cluster;
    }

    public void forEachCPU(final Consumer<CraftingCPUCluster> consumer) {
        if (removingCPUs || portableInventory.isPending() || !isActive()) return;

        for (final CraftingCPUCluster cpu : cpus) {
            consumer.accept(cpu);
        }
        if (virtualCPU != null) {
            virtualCPU.setVirtualCPUOwner(this);
            consumer.accept(virtualCPU);
        }
    }

    public void onVirtualCPUSubmitJob(final long usedBytes) {
        final boolean prevEmpty = cpus.isEmpty();

        virtualCPU.setVirtualCPUOwner(this);
        cpus.add(virtualCPU);

        if (prevEmpty) {
            markDirty();
        }

        virtualCPU.setAvailableStorage(usedBytes);
        virtualCPU = null;
        updateCPUNames();
        createVirtualCPU();
    }

    public void createVirtualCPU() {
        final long availableBytes = getAvailableBytes();
        if (virtualCPU != null) {
            virtualCPU.setAvailableStorage(availableBytes);
            virtualCPU.setAccelerators(maximumParallel);
            return;
        }

        WorldCoord pos = getWorldCoord();
        virtualCPU = new QuantumCraftingCpuCluster(pos, pos);
        virtualCPU.setVirtualCPUOwner(this);
        virtualCPU.setAvailableStorage(availableBytes);
        virtualCPU.setAccelerators(maximumParallel);
        if (hasCustomName()) virtualCPU.setName(customName);

        postCPUClusterChangeEvent();
    }

    /** Called by GT's actual player harvest before it constructs the controller drop. */
    public void prepareCPUPickup() {
        cancelCPUsForRemoval();
    }

    private void cancelCPUsForRemoval() {
        if (removingCPUs) return;
        portableInventory.preparePickup(getBaseMetaTileEntity());
        removingCPUs = true;
        for (QuantumCraftingCpuCluster cpu : List.copyOf(cpus)) cpu.cancelForRemoval();
    }

    public void onCPUDestroyed(final QuantumCraftingCpuCluster cluster) {
        if (removingCPUs) return;
        cpus.remove(cluster);
        updateCPUNames();
        createVirtualCPU();
        postCPUClusterChangeEvent();
        if (cpus.isEmpty()) {
            markDirty();
        }
    }

    @Override
    public IGridNode getActionableNode() {
        return getProxy().getNode();
    }

    @Override
    public DimensionalCoord getLocation() {
        return new DimensionalCoord(
            getBaseMetaTileEntity().getWorld(),
            getBaseMetaTileEntity().getXCoord(),
            getBaseMetaTileEntity().getYCoord(),
            getBaseMetaTileEntity().getZCoord());
    }

    @Override
    public IGridNode getGridNode(ForgeDirection dir) {
        return getProxy().getNode();
    }

    @Override
    public AECableType getCableConnectionType(ForgeDirection forgeDirection) {
        return AECableType.DENSE_COVERED;
    }

    @Override
    public AENetworkProxy getProxy() {
        if (gridProxy == null) {
            var bmte = getBaseMetaTileEntity();
            if (bmte instanceof IGridProxyable) {
                gridProxy = new AENetworkProxy(this, "proxy", GTNRItemList.QuantumComputer.get(1), true);
                gridProxy.setFlags(GridFlags.REQUIRE_CHANNEL);
                gridProxy.setIdlePowerUsage(0);
                if (bmte.getWorld() != null) {
                    gridProxy.setOwner(
                        bmte.getWorld()
                            .getPlayerEntityByName(bmte.getOwnerName()));
                }
            }
        }
        return gridProxy;
    }

    @Override
    public void securityBreak() {}

    @MENetworkEventSubscribe
    public void stateChange(final MENetworkPowerStatusChange c) {
        final boolean currentActive = isActive();
        if (wasActive != currentActive) {
            wasActive = currentActive;
            postCPUClusterChangeEvent();
        }
    }

    @MENetworkEventSubscribe
    public void stateChange(final MENetworkChannelsChanged c) {
        final boolean currentActive = isActive();
        if (wasActive != currentActive) {
            wasActive = currentActive;
            postCPUClusterChangeEvent();
        }
    }

    public WorldCoord getWorldCoord() {
        return new WorldCoord(
            getBaseMetaTileEntity().getXCoord(),
            getBaseMetaTileEntity().getYCoord(),
            getBaseMetaTileEntity().getZCoord());
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int color,
        boolean active, boolean redstone) {
        return side == facing
            ? new ITexture[] { Textures.BlockIcons.getCasingTextureForId(getCasingTextureID()),
                TextureFactory.of(
                    active ? Textures.BlockIcons.OVERLAY_ME_INPUT_HATCH_ACTIVE
                        : Textures.BlockIcons.OVERLAY_ME_INPUT_HATCH) }
            : new ITexture[] { Textures.BlockIcons.getCasingTextureForId(getCasingTextureID()) };
    }

    public int getCasingTextureID() {
        return GTUtility.getCasingTextureIndex(GregTechAPI.sBlockCasings2, 0);
    }

    public String getLocalNameKey() {
        return "gtnr.machine.quantum_computer.name";
    }

    @Override
    public MultiblockTooltipBuilder createTooltip() {
        return new AutoMultiblockTooltipBuilder().addAutoTooltip(this)
            .toolTipFinisher();
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtnr.machine.quantum_computer.recipe_type
        // # Quantum Computer
        // # zh_CN 量子计算机
        return StatCollector.translateToLocal("gtnr.machine.quantum_computer.recipe_type");
    }

    @Override
    public String getTooltipPath() {
        return "quantum-computer";
    }

    @Override
    public String getCustomName() {
        return customName != null ? customName : getMachineCraftingIcon().getDisplayName();
    }

    @Override
    public boolean hasCustomName() {
        return customName != null && !customName.isEmpty();
    }

    @Override
    public void setCustomName(String name) {
        customName = name;
        updateCPUNames();
        if (virtualCPU != null || !cpus.isEmpty()) {
            postCPUClusterChangeEvent();
        }
    }

    public void updateCPUNames() {
        final String parentName = hasCustomName() ? customName : "";
        if (virtualCPU != null) {
            virtualCPU.setName(parentName);
        }
        for (int index = 0; index < cpus.size(); index++) {
            cpus.get(index)
                .setName(parentName.isEmpty() ? "" : parentName + " #" + (index + 1));
        }
    }

    public int getWidthForGui() {
        return width;
    }

    public void setWidthFromGui(int width) {
        this.width = width;
    }

    public int getHeightForGui() {
        return height;
    }

    public void setHeightFromGui(int height) {
        this.height = height;
    }

    public int getDepthForGui() {
        return depth;
    }

    public void setDepthFromGui(int depth) {
        this.depth = depth;
    }

    public String getCustomNameForGui() {
        return hasCustomName() ? customName : "";
    }

    @Override
    @Nonnull
    protected MTEMultiBlockBaseGui<?> getGui() {
        return new QuantumComputerGui(this);
    }

    @Override
    public void setItemNBT(NBTTagCompound tag) {
        super.setItemNBT(tag);
        writePickupStorage(tag);
    }

    /** Copies only the refused CPU resources after real server-side pickup cancelled the jobs. */
    public void writePickupStorage(NBTTagCompound tag) {
        portableInventory.writePickup(tag, this::writeRecoveryContents);
    }

    @Override
    public PortableMachineInventory getPortableMachineInventory() {
        return portableInventory;
    }

    private NBTTagCompound writeRecoveryContents() {
        NBTTagList recovery = new NBTTagList();
        for (QuantumCraftingCpuCluster cpu : cpus) {
            if (cpu.getInventory()
                .isEmpty()) continue;
            NBTTagCompound entry = new NBTTagCompound();
            entry.setTag(
                "inventory",
                cpu.getInventory()
                    .writeInventory());
            recovery.appendTag(entry);
        }
        if (recovery.tagCount() == 0) return null;
        NBTTagCompound contents = new NBTTagCompound();
        contents.setTag(CPU_RECOVERY, recovery);
        return contents;
    }

    @Override
    public void saveNBTData(NBTTagCompound aNBT) {
        aNBT.setInteger("width", width);
        aNBT.setInteger("height", height);
        aNBT.setInteger("depth", depth);
        aNBT.setLong("maximumStorage", getMaximumStorage());
        aNBT.setInteger("maximumParallel", maximumParallel);
        aNBT.setBoolean("enabledSingularityCore", enabledSingularityCore);

        if (customName != null) aNBT.setString("customName", customName);

        getProxy().writeToNBT(aNBT);
        writeCPUNBT(aNBT);
        portableInventory.save(aNBT);

        super.saveNBTData(aNBT);
    }

    @Override
    public void loadNBTData(NBTTagCompound aNBT) {
        width = 3;
        height = 2;
        depth = 1;
        maximumStorage = Long.MAX_VALUE;
        maximumParallel = Integer.MAX_VALUE;
        enabledSingularityCore = true;

        if (aNBT.hasKey("customName")) setCustomName(aNBT.getString("customName"));

        getProxy().readFromNBT(aNBT);
        readCPUNBT(aNBT);
        portableInventory.load(aNBT);
        if (!portableInventory.isPending()) readRecoveryContents(aNBT);

        super.loadNBTData(aNBT);
    }

    private void readRecoveryContents(NBTTagCompound contents) {
        NBTTagList recovery = contents.getTagList(CPU_RECOVERY, Constants.NBT.TAG_COMPOUND);
        if (recovery.tagCount() == 0) return;
        List<QuantumCraftingCpuCluster> recovered = new ArrayList<>();
        for (int i = 0; i < recovery.tagCount(); i++) {
            WorldCoord coord = getWorldCoord();
            QuantumCraftingCpuCluster cluster = new QuantumCraftingCpuCluster(coord, coord);
            cluster.setVirtualCPUOwner(this);
            cluster.readRecoveryInventory(
                recovery.getCompoundTagAt(i)
                    .getTagList("inventory", Constants.NBT.TAG_COMPOUND));
            if (cluster.getInventory()
                .isEmpty()) continue;
            recovered.add(cluster);
        }
        cpus.addAll(recovered);
        updateCPUNames();
    }

    public void writeCPUNBT(final NBTTagCompound compound) {
        final NBTTagList clustersTag = new NBTTagList();
        cpus.forEach(cluster -> {
            NBTTagCompound clusterTag = new NBTTagCompound();
            cluster.writeToNBT(clusterTag);
            clusterTag.setLong("availableStorage", cluster.getAvailableStorage());
            clustersTag.appendTag(clusterTag);
        });
        compound.setTag("clusters", clustersTag);
    }

    public void readCPUNBT(final NBTTagCompound compound) {
        new ReferenceArrayList<>(cpus).forEach(CraftingCPUCluster::destroy);
        cpus.clear();

        final NBTTagList clustersTag = compound.getTagList("clusters", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < clustersTag.tagCount(); i++) {
            NBTTagCompound clusterTag = clustersTag.getCompoundTagAt(i);

            WorldCoord coord = getWorldCoord();
            QuantumCraftingCpuCluster cluster = new QuantumCraftingCpuCluster(coord, coord);
            cluster.setVirtualCPUOwner(this);
            cluster.setAvailableStorage(clusterTag.getLong("availableStorage"));
            cluster.readFromNBT(clusterTag);
            cluster.setAccelerators(Integer.MAX_VALUE);
            cpus.add(cluster);
        }
        updateCPUNames();
    }

    public long getMaximumStorage() {
        return Long.MAX_VALUE;
    }

    @Override
    public boolean isCorrectMachinePart(ItemStack stack) {
        return true;
    }

    @Override
    public boolean isRecipeLockingEnabled() {
        return false;
    }

    @Override
    public VoidingMode getVoidingMode() {
        return VoidingMode.VOID_NONE;
    }

    @Override
    public boolean isInputSeparationEnabled() {
        return false;
    }

    @Override
    public boolean isBatchModeEnabled() {
        return false;
    }

    public boolean isActive() {
        return mMachine && getProxy().isActive();
    }

    public long getAvailableBytes() {
        return Long.MAX_VALUE;
    }

    public long getUsedBytes() {
        long storage = 0;
        for (final CraftingCPUCluster cpu : cpus) {
            final long used = cpu.getUsedStorage();
            if (used > Long.MAX_VALUE - storage) return Long.MAX_VALUE;
            storage += used;
        }
        return storage;
    }

    public int getUsedParallel() {
        if (!isActive()) return 0;
        final long serverTick = CraftingCPUCluster.getServerTick();
        long used = 0;
        for (final QuantumCraftingCpuCluster cpu : cpus) {
            used += cpu.getRecentlyUsedOperations(serverTick);
        }
        return (int) Math.min(Integer.MAX_VALUE, used);
    }

    @Override
    public boolean getDefaultHasMaintenanceChecks() {
        return false;
    }

    @Override
    public boolean shouldCheckMaintenance() {
        return false;
    }

    @Override
    public void checkMaintenance() {}

}
