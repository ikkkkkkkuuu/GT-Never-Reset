package com.xyp.gtneverreset.common.block.blocks.tile;

import static appeng.util.item.AEFluidStackType.FLUID_STACK_TYPE;
import static appeng.util.item.AEItemStackType.ITEM_STACK_TYPE;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;

import com.cleanroommc.modularui.api.IGuiHolder;
import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.xyp.gtneverreset.api.machine.OverloadedMachineConfiguration;
import com.xyp.gtneverreset.api.mixinHelper.ITerminalVisibilityToggle;
import com.xyp.gtneverreset.api.mixinHelper.LargeInventoryCrafting;
import com.xyp.gtneverreset.api.packaged.PackagedTarget;
import com.xyp.gtneverreset.common.gui.OverloadedProviderGui;
import com.xyp.gtneverreset.common.machine.basicMachine.ModernFluidMachine;
import com.xyp.gtneverreset.common.me.CircuitPatternCodec;
import com.xyp.gtneverreset.common.me.CraftingDispatchDiagnostics;
import com.xyp.gtneverreset.common.me.CraftingDispatchDiagnostics.Reason;
import com.xyp.gtneverreset.common.me.CraftingMachineMonitor;
import com.xyp.gtneverreset.common.me.overloaded.OverloadedMachineBuffer;
import com.xyp.gtneverreset.common.me.overloaded.OverloadedMachineInput;
import com.xyp.gtneverreset.common.me.overloaded.OverloadedProviderInventory;
import com.xyp.gtneverreset.common.me.wildcard.WildcardPatternCache;
import com.xyp.gtneverreset.common.me.wildcard.WildcardPatternGenerator;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtnrlib.mod.ModList;

import appeng.api.config.SecurityPermissions;
import appeng.api.implementations.ICraftingPatternItem;
import appeng.api.networking.GridFlags;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.crafting.ICraftingProviderHelper;
import appeng.api.networking.events.MENetworkCraftingPatternChange;
import appeng.api.networking.security.ISecurityGrid;
import appeng.api.networking.security.MachineSource;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStackType;
import appeng.api.util.IInterfaceViewable;
import appeng.container.ContainerNull;
import appeng.helpers.ICustomNameObject;
import appeng.me.GridAccessException;
import appeng.me.cache.CraftingGridCache;
import appeng.me.helpers.AENetworkProxy;
import appeng.util.PatternMultiplierHelper;
import appeng.util.Platform;
import appeng.util.inv.MEInventoryCrafting;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEBasicMachine;

public final class TileEntityOverloadedProvider extends TileEntityAENetworkBase implements IInventory,
    ICraftingProvider, IGuiHolder<PosGuiData>, IInterfaceViewable, ITerminalVisibilityToggle, ICustomNameObject {

    public static final int PATTERNS = 450;
    public static final int MAX_TARGETS = 1024;
    public static final int RANGE = 128;
    private static final int LEGACY_PATTERNS = 36;
    private static final int SERVICE_INTERVAL = 5;
    private final ItemStack[] inventory = new ItemStack[PATTERNS + 9];
    private final List<Lane> lanes = new ArrayList<>();
    private final List<PackagedTarget> clientTargets = new ArrayList<>();
    private final List<PackagedTarget> visibleTargets = Collections.unmodifiableList(clientTargets);
    private final Set<ICraftingPatternDetails> patterns = new LinkedHashSet<>();
    private final Map<Integer, WildcardPatternCache<List<ICraftingPatternDetails>>> patternCaches = new HashMap<>();
    private final List<FluidStack> returnedFluids = new ArrayList<>();
    private final List<ItemStack> recoveredItems = new ArrayList<>();
    private boolean patternsDirty = true;
    private boolean wildcardToolsAsConfiguration;
    private boolean autoReturn = true;
    private boolean roundRobin = true;
    private boolean patternOptimization = true;
    private boolean terminalVisible = true;
    private String customName = "";
    private int dispatchCursor;
    private int workCursor;

    @Override
    protected ItemStack getVisualRepresentation() {
        return GTNRItemList.OverloadedWirelessPatternProvider.get(1);
    }

    @Override
    public AENetworkProxy getProxy() {
        AENetworkProxy proxy = super.getProxy();
        proxy.setFlags(GridFlags.REQUIRE_CHANNEL);
        proxy.setIdlePowerUsage(4 + lanes.size());
        return proxy;
    }

    /**
     * The placing player and any player the connected AE network allows to build may configure the provider. ME
     * interface terminals expose the same pattern inventory under {@link SecurityPermissions#BUILD}, so checking only
     * the owner would lock permitted teammates out of the block GUI.
     */
    public boolean canConfigure(EntityPlayer player) {
        if (player == null) return false;
        if (worldObj != null && worldObj.isRemote) return true;
        if (ownerName.equals(player.getCommandSenderName())) return true;
        try {
            ISecurityGrid security = getProxy().getGrid()
                .getCache(ISecurityGrid.class);
            return security != null && security.hasPermission(player, SecurityPermissions.BUILD);
        } catch (GridAccessException e) {
            return false;
        }
    }

    public List<Lane> connections() {
        return Collections.unmodifiableList(lanes);
    }

    public boolean hasPendingDeliveryTo(int x, int y, int z) {
        for (Lane lane : lanes) {
            if (lane.target.x == x && lane.target.y == y && lane.target.z == z && !lane.machineBuffer.isEmpty())
                return true;
        }
        return false;
    }

    public boolean bind(PackagedTarget target) {
        if (!isServerSide() || target == null
            || target.face < 0
            || target.face > 5
            || target.dimension != worldObj.provider.dimensionId
            || lanes.size() >= MAX_TARGETS
            || target.resolve(worldObj) == this
            || !(target.resolve(worldObj) instanceof IInventory)
            || distanceSquared(target) > RANGE * RANGE) return false;
        for (Lane lane : lanes) if (lane.target.sameBlock(target)) return false;
        lanes.add(new Lane(target));
        patternsDirty = true;
        worldObj.markBlockForUpdate(xCoord, yCoord, zCoord);
        markDirty();
        return true;
    }

    private double distanceSquared(PackagedTarget target) {
        double dx = (double) target.x - xCoord, dy = (double) target.y - yCoord, dz = (double) target.z - zCoord;
        return dx * dx + dy * dy + dz * dz;
    }

    public boolean unlink(PackagedTarget target) {
        if (!isServerSide()) return false;
        for (int i = 0; i < lanes.size(); i++) {
            Lane lane = lanes.get(i);
            if (lane.target.equals(target) && lane.pending.isEmpty() && lane.machineBuffer.isEmpty()) {
                lanes.remove(i);
                patternsDirty = true;
                worldObj.markBlockForUpdate(xCoord, yCoord, zCoord);
                markDirty();
                return true;
            }
        }
        return false;
    }

    public void retry(PackagedTarget target) {
        if (!isServerSide() || !getProxy().isActive()) return;
        for (Lane lane : lanes) if (lane.target.equals(target)) {
            service(lane);
            new ReturnPass().flush();
            break;
        }
    }

    public List<PackagedTarget> visibleConnections() {
        return visibleTargets;
    }

    @Override
    public Packet getDescriptionPacket() {
        NBTTagCompound tag = new NBTTagCompound();
        NBTTagList targets = new NBTTagList();
        for (Lane lane : lanes) targets.appendTag(lane.target.write());
        tag.setTag("WirelessConnections", targets);
        tag.setString("CustomName", customName);
        return new S35PacketUpdateTileEntity(xCoord, yCoord, zCoord, 0, tag);
    }

    @Override
    public void onDataPacket(NetworkManager network, S35PacketUpdateTileEntity packet) {
        if (worldObj == null || !worldObj.isRemote) return;
        customName = packet.func_148857_g()
            .getString("CustomName");
        NBTTagList targets = packet.func_148857_g()
            .getTagList("WirelessConnections", 10);
        clientTargets.clear();
        for (int i = 0; i < Math.min(targets.tagCount(), MAX_TARGETS); i++) {
            PackagedTarget target = PackagedTarget.read(targets.getCompoundTagAt(i));
            if (target != null && target.dimension == worldObj.provider.dimensionId) clientTargets.add(target);
        }
    }

    public boolean getAutoReturn() {
        return autoReturn;
    }

    @Override
    public boolean allowsPatternOptimization() {
        return patternOptimization;
    }

    public void togglePatternOptimization() {
        if (isServerSide()) {
            patternOptimization = !patternOptimization;
            markDirty();
        }
    }

    @Override
    public boolean shouldDisplay() {
        return terminalVisible;
    }

    @Override
    public void toggleTerminalVisibility() {
        if (isServerSide()) {
            terminalVisible = !terminalVisible;
            markDirty();
        }
    }

    @Override
    public int rows() {
        int lastNonNullIndex = PATTERNS - 1;
        while (lastNonNullIndex >= 0 && inventory[lastNonNullIndex] == null) lastNonNullIndex--;
        int calculatedRows = (lastNonNullIndex + 9) / 9 + 1;
        if ((lastNonNullIndex + 1) % 9 == 0) calculatedRows++;
        return Math.min(calculatedRows, PATTERNS / 9);
    }

    @Override
    public int rowSize() {
        return 9;
    }

    @Override
    public int getPriority() {
        return 0;
    }

    @Override
    public String getName() {
        return getInventoryName();
    }

    @Override
    public TileEntity getTileEntity() {
        return this;
    }

    @Override
    public ItemStack getSelfRep() {
        return getVisualRepresentation();
    }

    @Override
    public IAEStackType<?>[] getSupportedStackTypes() {
        return new IAEStackType<?>[] { ITEM_STACK_TYPE, FLUID_STACK_TYPE };
    }

    @Override
    public IInventory getPatterns() {
        return new InventoryBasic(getInventoryName(), hasCustomName(), PATTERNS) {

            @Override
            public ItemStack getStackInSlot(int slot) {
                return slot >= 0 && slot < PATTERNS ? inventory[slot] : null;
            }

            @Override
            public ItemStack decrStackSize(int slot, int amount) {
                return slot >= 0 && slot < PATTERNS ? TileEntityOverloadedProvider.this.decrStackSize(slot, amount)
                    : null;
            }

            @Override
            public void setInventorySlotContents(int slot, ItemStack stack) {
                if (slot >= 0 && slot < PATTERNS && (stack == null || isItemValidForSlot(slot, stack)))
                    TileEntityOverloadedProvider.this.setInventorySlotContents(slot, stack);
            }

            @Override
            public int getInventoryStackLimit() {
                return 1;
            }

            @Override
            public boolean isItemValidForSlot(int slot, ItemStack stack) {
                return slot >= 0 && slot < PATTERNS
                    && stack != null
                    && stack.stackSize == 1
                    && stack.getItem() instanceof ICraftingPatternItem;
            }

            @Override
            public void markDirty() {
                patternsDirty = true;
                TileEntityOverloadedProvider.this.markDirty();
            }
        };
    }

    public void multiplyPatterns(boolean fast, boolean divide) {
        if (!isServerSide()) return;
        CraftingGridCache.pauseRebuilds();
        try {
            for (int slot = 0; slot < PATTERNS; slot++) {
                ItemStack stack = inventory[slot];
                if (stack == null || !(stack.getItem() instanceof ICraftingPatternItem item)) continue;
                ICraftingPatternDetails details = item.getPatternForItem(stack, worldObj);
                if (details == null || details.isCraftable()) continue;
                int max = divide ? PatternMultiplierHelper.getMaxBitDivider(details)
                    : PatternMultiplierHelper.getMaxBitMultiplier(details);
                if (max <= 0) continue;
                ItemStack modified = stack.copy();
                PatternMultiplierHelper.applyModification(modified, (fast ? Math.min(3, max) : 1) * (divide ? -1 : 1));
                setInventorySlotContents(slot, modified);
            }
        } finally {
            CraftingGridCache.unpauseRebuilds();
        }
    }

    public void toggleAutoReturn() {
        if (isServerSide()) {
            autoReturn = !autoReturn;
            markDirty();
        }
    }

    public boolean getRoundRobin() {
        return roundRobin;
    }

    public void toggleDistribution() {
        if (isServerSide()) {
            roundRobin = !roundRobin;
            markDirty();
        }
    }

    @Override
    public void updateEntity() {
        super.updateEntity();
        if (!isServerSide()) return;
        if (patternsDirty) {
            try {
                getProxy().getGrid()
                    .postEvent(new MENetworkCraftingPatternChange(this, getProxy().getNode()));
                patternsDirty = false;
            } catch (GridAccessException ignored) {}
        }
        if (!getProxy().isActive()) return;
        ReturnPass returns = new ReturnPass();
        returns.flush();
        for (int i = 0; i < serviceBudget(lanes.size()); i++) {
            service(lanes.get(Math.floorMod(workCursor++, lanes.size())));
            returns.flush();
        }
    }

    static int serviceBudget(int connections) {
        return (connections + SERVICE_INTERVAL - 1) / SERVICE_INTERVAL;
    }

    @Override
    public void provideCrafting(ICraftingProviderHelper helper) {
        patterns.clear();
        boolean wildcardTools = connectsToConfigurableMachine();
        if (wildcardTools != wildcardToolsAsConfiguration) {
            wildcardToolsAsConfiguration = wildcardTools;
            for (int slot = 0; slot < PATTERNS; slot++) {
                if (WildcardPatternGenerator.isWildcardPattern(inventory[slot])) patternCaches.remove(slot);
            }
        }
        for (int slot = 0; slot < PATTERNS; slot++) {
            ItemStack stack = inventory[slot];
            if (stack == null || !(stack.getItem() instanceof ICraftingPatternItem)) {
                patternCaches.remove(slot);
                continue;
            }
            List<ICraftingPatternDetails> expanded = patternCaches
                .computeIfAbsent(slot, ignored -> new WildcardPatternCache<>())
                .get(stack, worldObj, () -> decodePatterns(stack));
            for (ICraftingPatternDetails details : expanded) {
                if (patterns.add(details)) helper.addCraftingOption(this, details);
            }
        }
    }

    private List<ICraftingPatternDetails> decodePatterns(ItemStack stack) {
        boolean wildcard = WildcardPatternGenerator.isWildcardPattern(stack)
            && !WildcardPatternGenerator.isGeneratedPattern(stack);
        List<ICraftingPatternDetails> decoded;
        if (wildcard) {
            decoded = WildcardPatternGenerator.generateAllDetails(stack, worldObj);
        } else {
            decoded = Collections.singletonList(CircuitPatternCodec.decode(stack, worldObj));
        }
        List<ICraftingPatternDetails> result = new ArrayList<>();
        for (ICraftingPatternDetails details : decoded) {
            if (details == null || details.isCraftable()) continue;
            result.add(wildcardToolsAsConfiguration && wildcard ? withVirtualTools(details) : details);
        }
        return result;
    }

    /** Only a connected GT singleblock can receive wildcard circuits and molds as configuration. */
    private boolean connectsToConfigurableMachine() {
        if (worldObj == null) return false;
        for (Lane lane : lanes) {
            if (lane.target.resolve(worldObj) instanceof BaseMetaTileEntity gt && OverloadedMachineInput.supports(gt))
                return true;
        }
        return false;
    }

    /**
     * Wildcard templates keep circuits and reusable molds in their ordinary input list. A connected GT singleblock
     * applies them as configuration, so AE must not demand them as ingredients from the network.
     */
    private ICraftingPatternDetails withVirtualTools(ICraftingPatternDetails details) {
        int circuit = CircuitPatternCodec.circuit(details);
        ItemStack[] molds = CircuitPatternCodec.molds(details);
        if (circuit < 0 && (molds == null || molds.length == 0)) return details;
        ICraftingPatternDetails runtime = CircuitPatternCodec.runtime(details.getPattern(), worldObj, details, molds);
        return runtime == null ? details : runtime;
    }

    public boolean supportsBatchCrafting(ICraftingPatternDetails details) {
        if (!isServerSide() || details.isCraftable()
            || details.isInputOnly()
            || details.canSubstitute()
            || !patterns.contains(details)
            || lanes.isEmpty()) return false;
        // Ordinary inventories require a whole delivery to fit; only GT targets have persistent overflow.
        boolean supported = false;
        for (Lane lane : lanes) {
            TileEntity target = lane.target.resolve(worldObj);
            if (roundRobin && target == null) continue;
            if (!(target instanceof BaseMetaTileEntity gt) || !OverloadedMachineInput.supports(gt)) return false;
            supported = true;
        }
        return supported;
    }

    @Override
    public boolean isBusy() {
        Reason reason = dispatchBlockReason();
        CraftingDispatchDiagnostics.report(this, reason);
        return reason != null;
    }

    private Reason dispatchBlockReason() {
        if (!isServerSide() || !getProxy().isActive()) return Reason.PROVIDER_OFFLINE;
        if (lanes.isEmpty()) return Reason.NO_TARGETS;
        for (int offset = 0; offset < lanes.size(); offset++) {
            if (acceptsDelivery(lanes.get(Math.floorMod(dispatchCursor + offset, lanes.size())))) return null;
        }
        return Reason.NO_READY_TARGET;
    }

    /** A lane can take new work only after its previous delivery reached an idle, empty target. */
    private boolean acceptsDelivery(Lane lane) {
        if (!lane.pending.isEmpty() || !lane.machineBuffer.isEmpty()) return false;
        TileEntity target = lane.target.resolve(worldObj);
        if (!(target instanceof IInventory)) return false;
        return !(target instanceof BaseMetaTileEntity gt && OverloadedMachineInput.supports(gt))
            || OverloadedMachineInput.isIdle((MTEBasicMachine) gt.getMetaTileEntity());
    }

    @Override
    public boolean pushPattern(ICraftingPatternDetails details, InventoryCrafting table) {
        if (isBusy()) return false;
        if (!patterns.contains(details)) return CraftingDispatchDiagnostics.reject(this, Reason.PATTERN_UNAVAILABLE);
        long crafts = table instanceof LargeInventoryCrafting large ? large.gtnr$getAssemblerSize() : 1;
        if (crafts <= 0) return false;
        if (crafts > 1 && !supportsBatchCrafting(details))
            return CraftingDispatchDiagnostics.reject(this, Reason.UNSUPPORTED_BATCH);
        if (roundRobin && crafts > 1) return pushRoundRobinBatch(details, table, crafts);
        List<ItemStack> inputs = new ArrayList<>();
        for (int i = 0; i < table.getSizeInventory(); i++) {
            ItemStack stack = table.getStackInSlot(i);
            if (stack != null && stack.stackSize > 0) inputs.add(stack.copy());
        }
        boolean ordinaryItems = java.util.Arrays.stream(details.getCondensedAEInputs())
            .allMatch(input -> input instanceof IAEItemStack)
            && !details.getPattern()
                .getTagCompound()
                .hasKey("gtnrPatternCircuit")
            && !details.getPattern()
                .getTagCompound()
                .hasKey("gtnrPatternMolds");
        for (int offset = 0; offset < Math.min(16, lanes.size()); offset++) {
            int index = Math.floorMod(dispatchCursor + offset, lanes.size());
            Lane lane = lanes.get(index);
            if (!lane.pending.isEmpty() || !lane.machineBuffer.isEmpty()) continue;
            if (!(lane.target.resolve(worldObj) instanceof IInventory target)) continue;
            if (target instanceof BaseMetaTileEntity gt && OverloadedMachineInput.supports(gt)) {
                if (!OverloadedMachineInput
                    .push(gt, details, table, ForgeDirection.getOrientation(lane.target.face), lane.machineBuffer))
                    continue;
                ((OverloadedMachineConfiguration) gt.getMetaTileEntity()).gtnr$setProvider(xCoord, yCoord, zCoord);
            } else {
                if (!ordinaryItems || inputs.isEmpty()
                    || !OverloadedProviderInventory.insert(target, lane.target.face, inputs, false)) continue;
            }
            recordOutputs(lane, details);
            if (target instanceof TileEntity tile) {
                CraftingMachineMonitor
                    .capture(this, this, ForgeDirection.UNKNOWN, tile, ForgeDirection.getOrientation(lane.target.face));
            }
            dispatchCursor = roundRobin ? index + 1 : index;
            markDirty();
            return true;
        }
        dispatchCursor = Math.floorMod(dispatchCursor + 16, lanes.size());
        return CraftingDispatchDiagnostics.reject(this, Reason.TARGET_REJECTED);
    }

    private boolean pushRoundRobinBatch(ICraftingPatternDetails details, InventoryCrafting table, long crafts) {
        if (!(table instanceof MEInventoryCrafting source)) return false;
        MEInventoryCrafting single = splitBatch(source, crafts, 1);
        if (single == null) return false;
        List<Integer> candidates = new ArrayList<>();
        for (int offset = 0; offset < lanes.size(); offset++) {
            int index = Math.floorMod(dispatchCursor + offset, lanes.size());
            Lane lane = lanes.get(index);
            if (!lane.pending.isEmpty() || !lane.machineBuffer.isEmpty()) continue;
            if (lane.target.resolve(worldObj) instanceof BaseMetaTileEntity gt && OverloadedMachineInput
                .prepare(gt, details, single, ForgeDirection.getOrientation(lane.target.face), lane.machineBuffer)
                != null) candidates.add(index);
        }
        while (!candidates.isEmpty()) {
            List<OverloadedMachineInput.PreparedInput> prepared = new ArrayList<>();
            long share = crafts / candidates.size();
            int remainder = (int) (crafts % candidates.size());
            boolean retry = false;
            for (int i = 0; i < candidates.size(); i++) {
                long allocated = share + (i < remainder ? 1 : 0);
                if (allocated == 0) break;
                Lane lane = lanes.get(candidates.get(i));
                MEInventoryCrafting portion = splitBatch(source, crafts, allocated);
                if (portion == null) return false;
                var input = lane.target.resolve(worldObj) instanceof BaseMetaTileEntity gt ? OverloadedMachineInput
                    .prepare(gt, details, portion, ForgeDirection.getOrientation(lane.target.face), lane.machineBuffer)
                    : null;
                if (input == null) {
                    candidates.remove(i);
                    retry = true;
                    break;
                }
                prepared.add(input);
            }
            if (retry) continue;
            if (!OverloadedMachineInput.commit(prepared))
                return CraftingDispatchDiagnostics.reject(this, Reason.TARGET_REJECTED);
            for (int i = 0; i < prepared.size(); i++) {
                Lane lane = lanes.get(candidates.get(i));
                BaseMetaTileEntity gt = (BaseMetaTileEntity) lane.target.resolve(worldObj);
                ((OverloadedMachineConfiguration) gt.getMetaTileEntity()).gtnr$setProvider(xCoord, yCoord, zCoord);
                recordOutputs(lane, details);
                CraftingMachineMonitor
                    .capture(this, this, ForgeDirection.UNKNOWN, gt, ForgeDirection.getOrientation(lane.target.face));
            }
            int next = remainder > 0 ? remainder : prepared.size();
            dispatchCursor = candidates.get(next - 1) + 1;
            markDirty();
            return true;
        }
        return CraftingDispatchDiagnostics.reject(this, Reason.TARGET_REJECTED);
    }

    private static MEInventoryCrafting splitBatch(MEInventoryCrafting source, long total, long crafts) {
        MEInventoryCrafting result = new MEInventoryCrafting(new ContainerNull(), source.getSizeInventory(), 1);
        if (!(result instanceof LargeInventoryCrafting large)) return null;
        large.gtnr$setAssemblerSize(crafts);
        for (int slot = 0; slot < source.getSizeInventory(); slot++) {
            var stack = source.getAEStackInSlot(slot);
            if (stack == null) continue;
            long amount = stack.getStackSize();
            if (amount <= 0 || amount % total != 0) return null;
            result.setInventorySlotContents(
                slot,
                stack.copy()
                    .setStackSize(amount / total * crafts));
        }
        return result;
    }

    private static void recordOutputs(Lane lane, ICraftingPatternDetails details) {
        lane.outputs.clear();
        lane.fluidOutputs.clear();
        for (var output : details.getCondensedAEOutputs()) {
            if (output instanceof IAEItemStack item) lane.outputs.add(item.getItemStack());
            else if (output instanceof IAEFluidStack fluid) lane.fluidOutputs.add(fluid.getFluidStack());
        }
    }

    private void service(Lane lane) {
        if (!lane.machineBuffer.isEmpty() && worldObj.getChunkProvider()
            .chunkExists(lane.target.x >> 4, lane.target.z >> 4)) {
            TileEntity resolved = lane.target.resolve(worldObj);
            if (!(resolved instanceof BaseMetaTileEntity gt
                && gt.getMetaTileEntity() instanceof OverloadedMachineConfiguration configuration
                && configuration.gtnr$hasPending()
                && configuration.gtnr$isProvider(xCoord, yCoord, zCoord))) {
                recoveredItems.addAll(lane.machineBuffer.getItems());
                returnedFluids.addAll(lane.machineBuffer.getFluids());
                lane.machineBuffer.replace(Collections.emptyList(), Collections.emptyList(), ForgeDirection.UNKNOWN);
                markDirty();
            }
        }
        if (!(lane.target.resolve(worldObj) instanceof IInventory target)) return;
        if (!lane.machineBuffer.isEmpty() && target instanceof BaseMetaTileEntity gt
            && gt.getMetaTileEntity() instanceof MTEBasicMachine machine
            && machine instanceof OverloadedMachineConfiguration configuration
            && configuration.gtnr$hasPending()) {
            if (OverloadedMachineInput.refill(machine, lane.machineBuffer)) markDirty();
        }
        if (!lane.pending.isEmpty()
            && OverloadedProviderInventory.insert(target, lane.target.face, lane.pending, false)) {
            lane.pending.clear();
            markDirty();
        }
        if (!autoReturn) return;
        if (returnedFluids.size() < 9 && target instanceof BaseMetaTileEntity gt
            && gt.getMetaTileEntity() instanceof MTEBasicMachine machine) {
            List<FluidStack> outputs = new ArrayList<>();
            if (machine instanceof ModernFluidMachine modern) {
                // These tanks contain only products, including byproducts omitted from the AE pattern.
                for (var tank : modern.getOutputTanks()) {
                    FluidStack fluid = tank.getFluid();
                    if (fluid != null && fluid.amount > 0) outputs.add(fluid.copy());
                }
            } else {
                FluidStack fluid = machine.getDrainableStack();
                // A new delivery can replace the pattern hints before the previous product is collected.
                if (fluid != null && fluid.amount > 0
                    && (machine.isDrainableStackSeparate() || lane.fluidOutputs.stream()
                        .anyMatch(output -> output.isFluidEqual(fluid))))
                    outputs.add(fluid.copy());
            }
            for (FluidStack fluid : outputs) {
                if (returnedFluids.size() >= 9) break;
                for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
                    FluidStack extracted;
                    if (machine instanceof ModernFluidMachine) {
                        extracted = gt.drain(side, fluid, true);
                    } else {
                        // Native GT typed drains may validate the input tank instead of the output tank.
                        if (!machine.isLiquidOutput(side) || !gt.getCoverAtSide(side)
                            .letsFluidOut(fluid.getFluid())) continue;
                        FluidStack offered = gt.drain(side, fluid.amount, false);
                        if (offered == null || offered.amount <= 0 || !offered.isFluidEqual(fluid)) continue;
                        extracted = gt.drain(side, Math.min(fluid.amount, offered.amount), true);
                    }
                    if (extracted != null && extracted.amount > 0) {
                        returnedFluids.add(extracted);
                        markDirty();
                        break;
                    }
                }
            }
        }
        int returnSlot = PATTERNS;
        while (returnSlot < inventory.length && inventory[returnSlot] != null) returnSlot++;
        if (returnSlot == inventory.length) return;
        for (int slot = 0; slot < target.getSizeInventory(); slot++) {
            ItemStack stack = target.getStackInSlot(slot);
            if (stack == null) continue;
            boolean outputSlot = target instanceof BaseMetaTileEntity gt
                && gt.getMetaTileEntity() instanceof MTEBasicMachine machine
                    ? slot >= machine.getOutputSlot() && slot < machine.getOutputSlot() + machine.mOutputItems.length
                    : isOutput(lane, stack);
            if (!outputSlot || !OverloadedProviderInventory.canExtract(target, slot, stack)) continue;
            inventory[returnSlot] = target.decrStackSize(slot, Math.min(stack.stackSize, stack.getMaxStackSize()));
            target.markDirty();
            markDirty();
            do {
                returnSlot++;
            } while (returnSlot < inventory.length && inventory[returnSlot] != null);
            if (returnSlot == inventory.length) break;
        }
    }

    private boolean isOutput(Lane lane, ItemStack stack) {
        for (ItemStack output : lane.outputs) if (OverloadedProviderInventory.same(output, stack)) return true;
        for (ICraftingPatternDetails pattern : patterns) {
            for (var output : pattern.getCondensedAEOutputs()) {
                if (output instanceof IAEItemStack item && OverloadedProviderInventory.same(item.getItemStack(), stack))
                    return true;
            }
        }
        return false;
    }

    // Retry fully rejected stacks next tick. A storage handler may accept a limited amount per call,
    // so partial returns remain eligible when the next lane is serviced.
    private final class ReturnPass {

        private Set<Object> rejected;
        private boolean unavailable;
        private MachineSource source;

        private MachineSource source() {
            if (source == null) source = new MachineSource(TileEntityOverloadedProvider.this);
            return source;
        }

        private void reject(Object stack) {
            if (rejected == null) rejected = Collections.newSetFromMap(new IdentityHashMap<>());
            rejected.add(stack);
        }

        private void flush() {
            if (unavailable) return;
            try {
                int recoveryBudget = 9;
                for (var iterator = recoveredItems.listIterator(); iterator.hasNext() && recoveryBudget-- > 0;) {
                    ItemStack stack = iterator.next();
                    if (rejected != null && rejected.contains(stack)) continue;
                    var remainder = Platform.poweredInsert(
                        getProxy().getEnergy(),
                        getProxy().getStorage()
                            .getItemInventory(),
                        AEItemStack.create(stack),
                        source());
                    if (remainder != null && remainder.getStackSize() == stack.stackSize) {
                        reject(stack);
                        continue;
                    }
                    if (remainder == null) iterator.remove();
                    else iterator.set(remainder.getItemStack());
                    markDirty();
                }
                int fluidBudget = 9;
                for (var iterator = returnedFluids.listIterator(); iterator.hasNext() && fluidBudget-- > 0;) {
                    FluidStack fluid = iterator.next();
                    if (rejected != null && rejected.contains(fluid)) continue;
                    var remainder = Platform.poweredInsert(
                        getProxy().getEnergy(),
                        getProxy().getStorage()
                            .getFluidInventory(),
                        AEFluidStack.create(fluid),
                        source());
                    if (remainder != null && remainder.getStackSize() == fluid.amount) {
                        reject(fluid);
                        continue;
                    }
                    if (remainder == null) iterator.remove();
                    else iterator.set(remainder.getFluidStack());
                    markDirty();
                }
                for (int slot = PATTERNS; slot < inventory.length; slot++) {
                    ItemStack stack = inventory[slot];
                    if (stack == null || rejected != null && rejected.contains(stack)) continue;
                    var remainder = Platform.poweredInsert(
                        getProxy().getEnergy(),
                        getProxy().getStorage()
                            .getItemInventory(),
                        AEItemStack.create(stack),
                        source());
                    if (remainder != null && remainder.getStackSize() == stack.stackSize) {
                        reject(stack);
                        continue;
                    }
                    inventory[slot] = remainder == null ? null : remainder.getItemStack();
                    markDirty();
                }
            } catch (GridAccessException ignored) {
                unavailable = true;
            }
        }
    }

    public List<ItemStack> takeDrops() {
        List<ItemStack> drops = new ArrayList<>();
        for (int i = 0; i < inventory.length; i++) {
            if (inventory[i] != null) drops.add(inventory[i]);
            inventory[i] = null;
        }
        for (Lane lane : lanes) {
            recoveredItems.addAll(lane.pending);
            lane.pending.clear();
            boolean hadPending = !lane.machineBuffer.isEmpty();
            recoveredItems.addAll(lane.machineBuffer.getItems());
            returnedFluids.addAll(lane.machineBuffer.getFluids());
            lane.machineBuffer
                .replace(java.util.Collections.emptyList(), java.util.Collections.emptyList(), ForgeDirection.UNKNOWN);
            if (hadPending && lane.target.resolve(worldObj) instanceof BaseMetaTileEntity gt
                && gt.getMetaTileEntity() instanceof OverloadedMachineConfiguration configuration
                && configuration.gtnr$isProvider(xCoord, yCoord, zCoord)) configuration.gtnr$setPending(false);
        }
        ItemStack provider = getVisualRepresentation();
        if (!recoveredItems.isEmpty() || !returnedFluids.isEmpty()) {
            NBTTagCompound recovery = new NBTTagCompound();
            recovery.setTag("Items", writeStacks(recoveredItems));
            recovery.setTag("Fluids", writeFluids(returnedFluids));
            NBTTagCompound itemTag = new NBTTagCompound();
            itemTag.setTag("OverloadedRecovery", recovery);
            provider.setTagCompound(itemTag);
        }
        drops.add(provider);
        recoveredItems.clear();
        returnedFluids.clear();
        return drops;
    }

    public void restoreRecovery(ItemStack stack) {
        if (!isServerSide() || !stack.hasTagCompound()) return;
        NBTTagCompound recovery = stack.getTagCompound()
            .getCompoundTag("OverloadedRecovery");
        readStacks(recovery.getTagList("Items", 10), recoveredItems);
        readFluids(recovery.getTagList("Fluids", 10), returnedFluids);
        markDirty();
    }

    @Override
    public ModularPanel buildUI(PosGuiData data, PanelSyncManager sync, UISettings settings) {
        settings.canInteractWith(this::isUseableByPlayer);
        return OverloadedProviderGui.build(this, sync, settings);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public ModularScreen createScreen(PosGuiData data, ModularPanel panel) {
        return new ModularScreen(ModList.ModIds.GT_NEVER_RESET, panel);
    }

    @Override
    public void securityBreak() {
        if (isServerSide()) worldObj.func_147480_a(xCoord, yCoord, zCoord, true);
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        if (hasCustomName()) tag.setString("CustomName", customName);
        else tag.removeTag("CustomName");
        NBTTagList stacks = new NBTTagList();
        for (int slot = 0; slot < inventory.length; slot++) {
            if (inventory[slot] == null) continue;
            NBTTagCompound entry = inventory[slot].writeToNBT(new NBTTagCompound());
            entry.setInteger("Slot", slot);
            stacks.appendTag(entry);
        }
        tag.setTag("Inventory", stacks);
        tag.setInteger("PatternSlots", PATTERNS);
        tag.setTag("ReturnedFluids", writeFluids(returnedFluids));
        tag.setTag("RecoveredItems", writeStacks(recoveredItems));
        NBTTagList targets = new NBTTagList();
        for (Lane lane : lanes) {
            NBTTagCompound entry = lane.target.write();
            entry.setTag("Pending", writeStacks(lane.pending));
            entry.setTag("Outputs", writeStacks(lane.outputs));
            lane.machineBuffer.writeToNBT(entry);
            entry.setTag("FluidOutputs", writeFluids(lane.fluidOutputs));
            targets.appendTag(entry);
        }
        tag.setTag("Targets", targets);
        tag.setBoolean("AutoReturn", autoReturn);
        tag.setBoolean("RoundRobin", roundRobin);
        tag.setBoolean("PatternOptimization", patternOptimization);
        tag.setBoolean("TerminalVisible", terminalVisible);
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        patternCaches.clear();
        patterns.clear();
        customName = tag.getString("CustomName");
        readFluids(tag.getTagList("ReturnedFluids", 10), returnedFluids);
        recoveredItems.clear();
        readStacks(tag.getTagList("RecoveredItems", 10), recoveredItems);
        java.util.Arrays.fill(inventory, null);
        NBTTagList stacks = tag.getTagList("Inventory", 10);
        int savedPatternSlots = tag.hasKey("PatternSlots") ? tag.getInteger("PatternSlots") : LEGACY_PATTERNS;
        for (int i = 0; i < stacks.tagCount(); i++) {
            NBTTagCompound entry = stacks.getCompoundTagAt(i);
            int slot = entry.getInteger("Slot");
            if (slot >= savedPatternSlots) slot += PATTERNS - savedPatternSlots;
            if (slot >= 0 && slot < inventory.length) inventory[slot] = ItemStack.loadItemStackFromNBT(entry);
        }
        lanes.clear();
        NBTTagList targets = tag.getTagList("Targets", 10);
        for (int i = 0; i < Math.min(MAX_TARGETS, targets.tagCount()); i++) {
            NBTTagCompound entry = targets.getCompoundTagAt(i);
            PackagedTarget target = PackagedTarget.read(entry);
            if (target == null) continue;
            Lane lane = new Lane(target);
            readStacks(entry.getTagList("Pending", 10), lane.pending);
            readStacks(entry.getTagList("Outputs", 10), lane.outputs);
            lane.machineBuffer.readFromNBT(entry);
            readFluids(entry.getTagList("FluidOutputs", 10), lane.fluidOutputs);
            lanes.add(lane);
        }
        autoReturn = !tag.hasKey("AutoReturn") || tag.getBoolean("AutoReturn");
        roundRobin = !tag.hasKey("RoundRobin") || tag.getBoolean("RoundRobin");
        patternOptimization = !tag.hasKey("PatternOptimization") || tag.getBoolean("PatternOptimization");
        terminalVisible = !tag.hasKey("TerminalVisible") || tag.getBoolean("TerminalVisible");
        patternsDirty = true;
    }

    private static NBTTagList writeStacks(List<ItemStack> stacks) {
        NBTTagList list = new NBTTagList();
        for (ItemStack stack : stacks) {
            NBTTagCompound tag = stack.writeToNBT(new NBTTagCompound());
            tag.setInteger("Amount", stack.stackSize);
            list.appendTag(tag);
        }
        return list;
    }

    private static NBTTagList writeFluids(List<FluidStack> fluids) {
        NBTTagList list = new NBTTagList();
        for (FluidStack fluid : fluids) list.appendTag(fluid.writeToNBT(new NBTTagCompound()));
        return list;
    }

    private static void readFluids(NBTTagList list, List<FluidStack> fluids) {
        fluids.clear();
        for (int i = 0; i < list.tagCount(); i++) {
            FluidStack fluid = FluidStack.loadFluidStackFromNBT(list.getCompoundTagAt(i));
            if (fluid != null && fluid.amount > 0) fluids.add(fluid);
        }
    }

    private static void readStacks(NBTTagList list, List<ItemStack> stacks) {
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound tag = list.getCompoundTagAt(i);
            ItemStack stack = ItemStack.loadItemStackFromNBT(tag);
            if (stack != null && tag.getInteger("Amount") > 0) {
                stack.stackSize = tag.getInteger("Amount");
                stacks.add(stack);
            }
        }
    }

    @Override
    public int getSizeInventory() {
        return inventory.length;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return inventory[slot];
    }

    @Override
    public ItemStack decrStackSize(int slot, int count) {
        if (inventory[slot] == null || count <= 0) return null;
        ItemStack taken = inventory[slot].splitStack(Math.min(count, inventory[slot].stackSize));
        if (inventory[slot].stackSize == 0) inventory[slot] = null;
        patternCaches.remove(slot);
        patternsDirty = true;
        markDirty();
        return taken;
    }

    @Override
    public ItemStack getStackInSlotOnClosing(int slot) {
        ItemStack stack = inventory[slot];
        inventory[slot] = null;
        patternCaches.remove(slot);
        patternsDirty = true;
        markDirty();
        return stack;
    }

    @Override
    public void setInventorySlotContents(int slot, ItemStack stack) {
        inventory[slot] = stack;
        patternCaches.remove(slot);
        patternsDirty = true;
        markDirty();
    }

    @Override
    public String getInventoryName() {
        return hasCustomName() ? customName : "tile.overloaded_wireless_pattern_provider.name";
    }

    @Override
    public boolean hasCustomInventoryName() {
        return hasCustomName();
    }

    @Override
    public String getCustomName() {
        return customName;
    }

    @Override
    public boolean hasCustomName() {
        return !customName.isEmpty();
    }

    @Override
    public void setCustomName(String name) {
        if (worldObj != null && worldObj.isRemote) return;
        customName = name == null ? "" : name;
        markDirty();
        if (worldObj != null) worldObj.markBlockForUpdate(xCoord, yCoord, zCoord);
    }

    @Override
    public int getInventoryStackLimit() {
        return 64;
    }

    @Override
    public boolean isUseableByPlayer(EntityPlayer player) {
        return worldObj != null && worldObj.getTileEntity(xCoord, yCoord, zCoord) == this
            && (worldObj.isRemote || canConfigure(player))
            && player.getDistanceSq(xCoord + .5, yCoord + .5, zCoord + .5) <= 64;
    }

    @Override
    public void openInventory() {}

    @Override
    public void closeInventory() {}

    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return slot < PATTERNS && stack != null && stack.getItem() instanceof ICraftingPatternItem;
    }

    public static final class Lane {

        public final PackagedTarget target;
        private final List<ItemStack> pending = new ArrayList<>();
        private final List<ItemStack> outputs = new ArrayList<>();
        private final OverloadedMachineBuffer machineBuffer = new OverloadedMachineBuffer();
        private final List<FluidStack> fluidOutputs = new ArrayList<>();

        private Lane(PackagedTarget target) {
            this.target = target;
        }

        public int pendingKinds() {
            return pending.size() + machineBuffer.getItems()
                .size()
                + machineBuffer.getFluids()
                    .size();
        }
    }
}
