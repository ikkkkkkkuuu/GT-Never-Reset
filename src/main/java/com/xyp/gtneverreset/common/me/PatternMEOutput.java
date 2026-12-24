package com.xyp.gtneverreset.common.me;

import static com.gtnewhorizon.gtnhlib.util.numberformatting.NumberFormatUtil.getFluidUnit;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.annotation.Nonnull;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.StatCollector;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.machine.hatch.MEOutputCapacityOverride;
import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputME;
import com.xyp.gtneverreset.config.GregTechConfig;

import appeng.api.networking.security.BaseActionSource;
import appeng.api.storage.IMEInventory;
import appeng.api.storage.ISaveProvider;
import appeng.api.storage.StorageChannel;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.me.GridAccessException;
import appeng.me.helpers.AENetworkProxy;
import appeng.me.helpers.IGridProxyable;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import gregtech.api.enums.OutputBusType;
import gregtech.api.enums.OutputHatchType;
import gregtech.api.interfaces.IOutputBus;
import gregtech.api.interfaces.IOutputBusTransaction;
import gregtech.api.interfaces.IOutputHatch;
import gregtech.api.interfaces.IOutputHatchTransaction;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.util.GTUtility;
import gregtech.common.tileentities.machines.outputme.base.MTEHatchOutputMEBase;
import gregtech.common.tileentities.machines.outputme.util.AECacheCounter;

/**
 * Composes the same native GT output providers used by the maximum-capacity ME bus and hatch.
 * Product caches are independent of pattern ingredients, persist with the master, and use its existing ME channel.
 * Mirrors return these same adapters so one controller cannot count the same cache twice.
 */
public final class PatternMEOutput {

    private static final long DEFAULT_CACHE_CAPACITY = 1600;

    private final SuperMTEHatchCraftingInputME owner;
    private final Runnable markDirty;
    private final Provider<IAEItemStack> items;
    private final Provider<IAEFluidStack> fluids;
    public final IOutputBus itemOutput = new ItemOutput();
    public final IOutputHatch fluidOutput = new FluidOutput();

    public PatternMEOutput(SuperMTEHatchCraftingInputME owner) {
        this(owner, owner::markDirty);
    }

    /** Allows cache persistence and transaction checks without constructing a world or AE network. */
    PatternMEOutput(SuperMTEHatchCraftingInputME owner, Runnable markDirty) {
        this.owner = owner;
        this.markDirty = markDirty;
        items = new Provider<>(new Environment<IAEItemStack>() {

            public StorageChannel getChannel() {
                return StorageChannel.ITEMS;
            }

            public IMEInventory<IAEItemStack> getNetworkInvtory() throws GridAccessException {
                return owner.getProxy()
                    .getStorage()
                    .getItemInventory();
            }

            public NBTTagCompound saveStackToNBT(IAEItemStack stack) {
                NBTTagCompound tag = new NBTTagCompound();
                tag.setTag(
                    "stack",
                    GTUtility.saveItem(
                        stack.copy()
                            .setStackSize(1)
                            .getItemStack()));
                tag.setLong("amount", stack.getStackSize());
                return tag;
            }

            public IAEItemStack loadStackFromNBT(NBTTagCompound tag) {
                IAEItemStack stack = AEItemStack.create(GTUtility.loadItem(tag.getCompoundTag("stack")));
                return stack == null ? null : stack.setStackSize(tag.getLong("amount"));
            }

            @Override
            public String getTypePrefix() {
                return "item";
            }

            @Override
            public String getUnitSuffix() {
                return "";
            }

            @Override
            public String getLocalizedName(NBTTagCompound tag) {
                ItemStack stack = ItemStack.loadItemStackFromNBT(tag);
                return stack == null ? null : stack.getDisplayName();
            }

            public MTEHatchOutputMEBase<IAEItemStack> getProvider() {
                return items;
            }
        });
        fluids = new Provider<>(new Environment<IAEFluidStack>() {

            public StorageChannel getChannel() {
                return StorageChannel.FLUIDS;
            }

            public IMEInventory<IAEFluidStack> getNetworkInvtory() throws GridAccessException {
                return owner.getProxy()
                    .getStorage()
                    .getFluidInventory();
            }

            public NBTTagCompound saveStackToNBT(IAEFluidStack stack) {
                NBTTagCompound tag = new NBTTagCompound();
                tag.setTag(
                    "stack",
                    stack.copy()
                        .setStackSize(1)
                        .getFluidStack()
                        .writeToNBT(new NBTTagCompound()));
                tag.setLong("amount", stack.getStackSize());
                return tag;
            }

            public IAEFluidStack loadStackFromNBT(NBTTagCompound tag) {
                IAEFluidStack stack = AEFluidStack
                    .create(FluidStack.loadFluidStackFromNBT(tag.getCompoundTag("stack")));
                return stack == null ? null : stack.setStackSize(tag.getLong("amount"));
            }

            @Override
            public String getTypePrefix() {
                return "fluid";
            }

            @Override
            public String getUnitSuffix() {
                return " " + getFluidUnit();
            }

            @Override
            public String getLocalizedName(NBTTagCompound tag) {
                FluidStack stack = FluidStack.loadFluidStackFromNBT(tag);
                return stack == null ? null : stack.getLocalizedName();
            }

            public MTEHatchOutputMEBase<IAEFluidStack> getProvider() {
                return fluids;
            }
        });
    }

    /** Runs player-order acceleration alongside the native retry cadence and capacity notifications. */
    public void tick(long timer) {
        boolean fastFlush = GregTechConfig.patternMEOutputFastFlush
            && (items.getCachedAmount() > 0 || fluids.getCachedAmount() > 0)
            && owner.hasRecentlyWorkingMEOutputController(GregTechConfig.patternMEOutputFastFlushHoldTicks)
            && MEOutputAcceleration.hasPlayerJob(owner.getProxy());
        items.tick(timer, fastFlush);
        fluids.tick(timer, fastFlush);
    }

    /** Explicitly retries exporting products, using the same powered insertion as native ME outputs. */
    public void flush() {
        items.flushCachedStack();
        fluids.flushCachedStack();
    }

    /** Persists long-sized cache entries, omitting empty caches so dropped hatches can stack with new ones. */
    public void save(NBTTagCompound tag) {
        items.saveCache(tag, "patternMEItemOutput");
        fluids.saveCache(tag, "patternMEFluidOutput");
    }

    /** Replaces cache contents, including when loading an older hatch without output caches. */
    public void load(NBTTagCompound tag) {
        items.loadCache(tag.getTagList("patternMEItemOutput", 10));
        fluids.loadCache(tag.getTagList("patternMEFluidOutput", 10));
    }

    /** Reports physical capacity only for the canonical, unfiltered pattern fluid destination. */
    public static long getFluidOutputSpace(IOutputHatch hatch) {
        return hatch instanceof FluidOutput output ? output.getPhysicalSpace() : 0;
    }

    /** Returns the shared product-output tooltip line for pattern input assemblies and mirrors. */
    public static String getDescriptionLine() {
        // #tr gtnr.tooltip.gtneverreset.pattern_me_output
        // # Built-in ME output: separate virtually unlimited ({\\GOLD}~9.22E{\\RESET}) item and fluid output caches
        // # zh_CN 自带 ME 产物输出：物品与流体各有{\\GOLD}近乎无限（最高约 922 京）{\\RESET}独立输出缓存
        return StatCollector.translateToLocal("gtnr.tooltip.gtneverreset.pattern_me_output");
    }

    /** Appends the shared product-output behavior to each input variant's existing tooltip. */
    public static String[] describe(String[] original) {
        List<String> lines = new ArrayList<>(Arrays.asList(original));
        lines.add(getDescriptionLine());
        return lines.toArray(new String[0]);
    }

    /** Supplies the real hatch environment; output providers never create additional tile entities or ME nodes. */
    private abstract class Environment<T extends IAEStack<T>> implements MTEHatchOutputMEBase.Environment<T> {

        public long getDefaultCapacity() {
            return DEFAULT_CACHE_CAPACITY;
        }

        public IGregTechTileEntity getBaseMetaTileEntity() {
            return owner.getBaseMetaTileEntity();
        }

        public IGridProxyable getIGridProxyable() {
            return owner;
        }

        public ItemStack getCellStack() {
            return null;
        }

        public ISaveProvider getISaveProvider() {
            return inventory -> markDirty.run();
        }

        public BaseActionSource getActionSource() {
            return owner.getMEOutputActionSource();
        }

        public EntityPlayer getLastClickedPlayer() {
            return null;
        }

        public byte getColor() {
            return owner.getColor();
        }

        public String getCopiedDataIdentifier(EntityPlayer player) {
            return "";
        }

        public ItemStack getVisual() {
            return owner.getSelfRep();
        }

        public void dispatchMarkDirty() {
            markDirty.run();
        }

        public void notifyOutputSpaceChanged() {
            owner.notifyMEOutputSpaceChanged();
        }

        public String getEnableKey() {
            return "GT5U.hatch.item.filter.enable";
        }

        public String getDisableKey() {
            return "GT5U.hatch.item.filter.disable";
        }
    }

    /**
     * Uses GT's native long counter, acceptance policy and network flushing, with the project's maximum capacity.
     * Only the existing master's proxy and cache-only persistence differ from a standalone output hatch.
     */
    private final class Provider<T extends IAEStack<T>> extends MTEHatchOutputMEBase<T> {

        private final Environment<T> environment;
        private boolean flushedThisTick;

        Provider(Environment<T> environment) {
            super(environment);
            this.environment = environment;
            MEOutputCapacityOverride.forceMaxCapacity(this);
        }

        @Override
        public AENetworkProxy getProxy() {
            return owner.getProxy();
        }

        void tick(long timer, boolean fastFlush) {
            flushedThisTick = false;
            super.onPostTick(owner.getBaseMetaTileEntity(), timer);
            if (fastFlush && !flushedThisTick && !cache.isEmpty()) {
                flushCachedStack();
            }
        }

        @Override
        public void flushCachedStack() {
            flushedThisTick = true;
            super.flushCachedStack();
        }

        void saveCache(NBTTagCompound tag, String key) {
            NBTTagList list = new NBTTagList();
            cache.iterateAll(
                (stack, amount) -> list.appendTag(
                    environment.saveStackToNBT(
                        stack.copy()
                            .setStackSize(amount))));
            if (list.tagCount() == 0) tag.removeTag(key);
            else tag.setTag(key, list);
        }

        void loadCache(NBTTagList list) {
            cache.updateAll((stack, amount) -> 0);
            for (int i = 0; i < list.tagCount(); i++) {
                T stack = environment.loadStackFromNBT(list.getCompoundTagAt(i));
                if (stack != null && stack.getStackSize() > 0) addToCache(stack);
            }
            MEOutputCapacityOverride.forceMaxCapacity(this);
        }
    }

    /**
     * Stages native AE stacks without changing the provider until commit, as GT's native output transactions do.
     * These unfiltered providers use the native default check mode (off); no cell or extra channel is required.
     */
    private final class Pending<T extends IAEStack<T>> {

        private final Provider<T> provider;
        private final List<T> stacks = new ArrayList<>();
        private boolean committed;

        Pending(Provider<T> provider) {
            this.provider = provider;
        }

        boolean hasSpace() {
            return provider.hasAvailableSpace();
        }

        boolean insert(T stack) {
            if (committed) throw new IllegalStateException("Output transaction already committed");
            if (!hasSpace()) return false;
            stacks.add(stack.copy());
            return true;
        }

        void commit() {
            if (committed) throw new IllegalStateException("Output transaction already committed");
            committed = true;
            for (T stack : stacks) provider.addToCache(stack);
            if (!stacks.isEmpty()) {
                provider.updateLastInputTick();
                markDirty.run();
            }
        }
    }

    /** Item output adapter for GT ejection and void-protection calculations. */
    private final class ItemOutput implements IOutputBus {

        public boolean isFiltered() {
            return false;
        }

        public boolean isFilteredToItem(GTUtility.ItemId id) {
            return true;
        }

        public OutputBusType getBusType() {
            return OutputBusType.MEUnfiltered;
        }

        public IOutputBusTransaction createTransaction() {
            return new ItemTransaction();
        }

        public boolean storePartial(ItemStack stack, boolean simulate) {
            IAEItemStack input = AEItemStack.create(stack);
            items.storePartial(input, simulate);
            stack.stackSize = (int) input.getStackSize();
            return stack.stackSize == 0;
        }
    }

    /** Item transaction keeps recipe simulations isolated from the persistent product cache. */
    private final class ItemTransaction implements IOutputBusTransaction {

        private final Pending<IAEItemStack> pending = new Pending<>(items);

        public IOutputBus getBus() {
            return itemOutput;
        }

        public boolean hasAvailableSpace() {
            return pending.hasSpace();
        }

        public boolean storePartial(GTUtility.ItemId id, @Nonnull ItemStack stack, long total, long perParallel) {
            if (!pending.insert(AEItemStack.create(stack))) return false;
            stack.stackSize = 0;
            return true;
        }

        public void complete(GTUtility.ItemId id) {}

        public void commit() {
            pending.commit();
        }
    }

    /** Fluid output adapter for GT ejection and void-protection calculations. */
    private final class FluidOutput implements IOutputHatch {

        public boolean isFiltered() {
            return false;
        }

        public boolean isFilteredToFluid(GTUtility.FluidId id) {
            return true;
        }

        public OutputHatchType getHatchType() {
            return OutputHatchType.MEUnfiltered;
        }

        public IOutputHatchTransaction createTransaction() {
            return new FluidTransaction();
        }

        public boolean storePartial(FluidStack stack, boolean simulate) {
            int offered = (int) Math.min(stack.amount, getPhysicalSpace());
            if (offered <= 0) return false;
            IAEFluidStack input = AEFluidStack.create(stack)
                .setStackSize(offered);
            fluids.storePartial(input, simulate);
            stack.amount -= offered - (int) input.getStackSize();
            return stack.amount == 0;
        }

        private long getPhysicalSpace() {
            return Math.max(0, fluids.getPhysicalSpace());
        }
    }

    /** Keeps one staged amount per fluid identity without modifying the provider during simulation. */
    private final class FluidTransaction implements IOutputHatchTransaction {

        private final AECacheCounter<GTUtility.FluidId> pending = new AECacheCounter<>();
        private final long availableSpace = Math.max(0, fluids.getPhysicalSpace());
        private boolean committed;

        public IOutputHatch getHatch() {
            return fluidOutput;
        }

        public boolean hasAvailableSpace() {
            return pending.getTotal() < availableSpace;
        }

        public boolean storePartial(GTUtility.FluidId id, @Nonnull FluidStack stack, long total, long perParallel) {
            if (committed) throw new IllegalStateException("Output transaction already committed");
            int amount = (int) Math.min(stack.amount, availableSpace - pending.getTotal());
            if (amount <= 0) return false;
            pending.insert(id, amount);
            stack.amount -= amount;
            return true;
        }

        public void complete(GTUtility.FluidId id) {}

        public void commit() {
            if (committed) throw new IllegalStateException("Output transaction already committed");
            committed = true;
            if (pending.isEmpty()) return;
            pending.iterateAll(
                (id, amount) -> fluids.addToCache(
                    AEFluidStack.create(id.getFluidStack())
                        .setStackSize(amount)));
            fluids.updateLastInputTick();
            markDirty.run();
        }
    }
}
