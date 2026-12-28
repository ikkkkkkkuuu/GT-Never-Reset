package com.xyp.gtneverreset.common.block.blocks.tile;

import java.io.File;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.net.URL;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.profiler.Profiler;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.common.util.ForgeDirection;

import com.mojang.authlib.GameProfile;
import com.xyp.gtneverreset.api.packaged.PackagedCoreRegistry;
import com.xyp.gtneverreset.api.packaged.PackagedTarget;
import com.xyp.gtneverreset.common.crafting.batch.CraftingBatchPlanner.BatchRequirement;
import com.xyp.gtneverreset.common.crafting.batch.CraftingBatchPlanner.MediumStrategy;
import com.xyp.gtneverreset.common.crafting.batch.CraftingBatchPlannerImpl;
import com.xyp.gtneverreset.common.item.items.ItemPackagedCore;
import com.xyp.gtneverreset.common.me.overloaded.OverloadedMachineBuffer;
import com.xyp.gtneverreset.common.me.wildcard.WildcardPatternCache;
import com.xyp.gtneverreset.utils.enums.PackagedCraftingLock;

import appeng.api.config.SecurityPermissions;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.security.ISecurityGrid;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.container.PrimaryGui;
import appeng.container.implementations.ContainerRenamer;
import appeng.helpers.ICustomNameObject;
import appeng.me.helpers.AENetworkProxy;
import cpw.mods.fml.common.Loader;

public final class OverloadedProviderContracts {

    public static void main(String[] args) throws Exception {
        String[] classpath = System.getProperty("java.class.path")
            .split(File.pathSeparator);
        URL[] urls = new URL[classpath.length];
        for (int i = 0; i < classpath.length; i++) urls[i] = new File(classpath[i]).toURI()
            .toURL();
        try (LaunchClassLoader loader = new LaunchClassLoader(urls)) {
            Launch.classLoader = loader;
            Launch.blackboard = new HashMap<>();
            Thread.currentThread()
                .setContextClassLoader(loader);
            Class.forName(OverloadedProviderContracts.class.getName(), true, loader)
                .getMethod("runChecks")
                .invoke(null);
        }
    }

    public static void runChecks() throws Exception {
        Loader.injectData("7", "10", "99", "99", "1.7.10", "9.05", new File("."), List.of());
        Bootstrap.func_151354_b();
        setField(Loader.instance(), Loader.class, "namedMods", new HashMap<>());
        cpw.mods.fml.common.registry.GameRegistry.registerTileEntity(TileEntityPackagedProvider.class, "provider_test");
        checkBatchAccounting();
        checkExpansionCache(Items.stick);
        checkOverflowPersistence(Items.stick);
        checkRecoveryQuantities(Items.stick);
        checkServiceLatency();
        checkConfiguration(new TileEntityPackagedProvider());
        checkConfiguration(new TileEntityOverloadedProvider());
        checkOverloadedReturns();
        checkPackagedDispatch();
        checkReceiptIndex();
        System.out.println("Overloaded and packaged provider contracts passed");
    }

    private static void checkConfiguration(TileEntityAENetworkBase tile) throws Exception {
        var world = new ProviderWorld();
        attach(tile, world);
        world.providerTile = tile;
        tile.yCoord = 64;
        if (tile instanceof TileEntityPackagedProvider packaged) {
            require(packaged.getCraftingPlayer() == null, "an unowned provider has no research identity");
        }
        tile.setOwnerName("Placer");
        var player = new EntityPlayer(world, new GameProfile(new UUID(0, 1), "Teammate")) {

            @Override
            public void addChatMessage(IChatComponent message) {}

            @Override
            public boolean canCommandSenderUseCommand(int level, String command) {
                return false;
            }

            @Override
            public ChunkCoordinates getPlayerCoordinates() {
                return worldObj.getSpawnPoint();
            }
        };
        var grid = (TestGrid) tile.gridProxy;
        grid.builder = player;
        require(!tile.canConfigure(null), "reject a missing player");
        require(tile.canConfigure(player) && tile.isUseableByPlayer(player), "allow a nearby teammate with BUILD");
        world.protectedBlock = true;
        require(!tile.canConfigure(player), "BUILD cannot override block protection");
        world.protectedBlock = false;
        grid.builder = null;
        require(!tile.canConfigure(player) && !tile.isUseableByPlayer(player), "revoking BUILD also closes access");
        grid.builder = player;
        player.worldObj = new ProviderWorld();
        require(!tile.canConfigure(player), "BUILD cannot authorize a player in another world");
        player.worldObj = world;
        world.providerTile = null;
        require(!tile.isUseableByPlayer(player), "a replaced provider cannot keep its inventory accessible");
        world.providerTile = tile;
        checkRemoteRename(tile, world, player, grid);
    }

    private static void checkRemoteRename(TileEntityAENetworkBase tile, ProviderWorld world, EntityPlayer player,
        TestGrid grid) {
        var renamer = new ContainerRenamer(player.inventory, (ICustomNameObject) tile);
        player.openContainer = renamer;
        require(renamer.canInteractWith(player), "AE2 can open the nearby provider through IInventory");
        player.setPosition(24, 64, 0);
        require(!renamer.canInteractWith(player), "a local renamer still requires proximity");
        renamer.setPrimaryGui(new PrimaryGui(null, null, null, ForgeDirection.UNKNOWN));
        require(renamer.canInteractWith(player), "a terminal can rename its provider beyond eight blocks");
        var other = new ContainerRenamer(player.inventory, new TileEntityOverloadedProvider());
        other.setPrimaryGui(renamer.getPrimaryGui());
        player.openContainer = other;
        require(!renamer.canInteractWith(player), "a different provider's renamer cannot grant remote access");
        player.openContainer = renamer;
        renamer.setNewName("Remote provider");
        require("Remote provider".equals(tile.getInventoryName()), "AE2 rename updates the provider");
        world.protectedBlock = true;
        require(!renamer.canInteractWith(player), "remote rename respects block protection");
        world.protectedBlock = false;
        grid.builder = null;
        require(!renamer.canInteractWith(player), "remote rename respects BUILD revocation");
        grid.builder = player;
        player.worldObj = new ProviderWorld();
        require(!renamer.canInteractWith(player), "remote rename closes on dimension change");
        player.worldObj = world;
        world.loaded = false;
        require(!renamer.canInteractWith(player), "remote rename cannot load the provider chunk");
        world.loaded = true;
        world.providerTile = null;
        require(!renamer.canInteractWith(player), "remote rename closes when the provider is replaced");
        world.providerTile = tile;
        player.openContainer = player.inventoryContainer;
        require(!tile.isUseableByPlayer(player), "closing the renamer restores the normal distance limit");
    }

    private static void checkRecoveryQuantities(Item item) throws Exception {
        var write = TileEntityOverloadedProvider.class.getDeclaredMethod("writeStacks", List.class);
        write.setAccessible(true);
        for (int amount : new int[] { 128, 256, 1000000, Integer.MAX_VALUE }) {
            ItemStack stack = new ItemStack(item, amount);
            NBTTagCompound identity = new NBTTagCompound();
            identity.setString("identity", "preserved");
            stack.setTagCompound(identity);
            var saved = (net.minecraft.nbt.NBTTagList) write.invoke(null, List.of(stack));
            NBTTagCompound entry = saved.getCompoundTagAt(0);
            require(
                entry.getInteger("Amount") == amount,
                "recovery stores full quantities independently of byte Count");
            require(identity.equals(entry.getCompoundTag("tag")), "recovery preserves item NBT");
        }
    }

    private static void checkServiceLatency() {
        for (int count : new int[] { 0, 1, 8, 9, 127, 1024 }) {
            boolean[] visited = new boolean[count];
            int cursor = 0;
            int budget = TileEntityOverloadedProvider.serviceBudget(count);
            require(budget <= count, "a lane is not serviced twice in the same tick");
            for (int tick = 0; tick < 5; tick++) {
                for (int work = 0; work < budget; work++) visited[cursor++ % count] = true;
            }
            for (boolean serviced : visited) require(serviced, "all lanes are serviced within five ticks");
        }
    }

    private static void checkBatchAccounting() throws Exception {
        CraftingBatchPlannerImpl planner = new CraftingBatchPlannerImpl();
        require(
            planner.resolveMediumStrategy(List.of(true, false)) == MediumStrategy.Native,
            "mixed media must retain native dispatch");
        var plan = planner.planRequirements(
            100,
            MediumStrategy.Batch,
            List.of(new BatchRequirement("item", 2, 130, 1)),
            new long[] { 3 },
            requested -> requested);
        require(plan.getCrafts() == 65, "batch limited by available inputs");
        var rejected = planner.commit(plan, false, 100, 100);
        require(
            !rejected.isCommitted() && rejected.getTaskValueBeforeNativeDecrement() == 100
                && rejected.getRemainingOperationsBeforeNativeDecrement() == 100,
            "rejection preserves CPU counters");
        var accepted = planner.commit(plan, true, 100, 100);
        require(
            accepted.getTaskValueBeforeNativeDecrement() - 1 == 35
                && accepted.getRemainingOperationsBeforeNativeDecrement() - 1 == 35,
            "commit accounts for every craft");
    }

    private static void checkExpansionCache(Item item) {
        ItemStack template = new ItemStack(item);
        template.setTagCompound(new NBTTagCompound());
        Object world = new Object();
        AtomicInteger builds = new AtomicInteger();
        WildcardPatternCache<Object> firstSlot = new WildcardPatternCache<>();
        var builder = (java.util.function.Supplier<Object>) () -> {
            builds.incrementAndGet();
            template.getTagCompound()
                .setInteger("expandedCount", 2);
            return new Object();
        };
        Object first = firstSlot.get(template, world, builder);
        require(
            firstSlot.get(template.copy(), world, builder) == first && builds.get() == 1,
            "unchanged template reuses expansion after generator writes count");
        require(
            new WildcardPatternCache<>().get(template, world, builder) != first,
            "separate slots own separate mutable details");
        template.getTagCompound()
            .setString("filter", "Iron");
        Object changed = firstSlot.get(template, world, builder);
        require(changed != first, "in-place NBT edits invalidate expansion");
        require(firstSlot.get(template, new Object(), builder) != changed, "world changes invalidate expansion");
        firstSlot.get(null, world, () -> null);
        require(firstSlot.get(template, world, builder) != changed, "removed template can be rebuilt");
    }

    private static void checkOverflowPersistence(Item item) {
        OverloadedMachineBuffer buffer = new OverloadedMachineBuffer();
        ItemStack pending = new ItemStack(item, 1000000);
        buffer.replace(List.of(pending), List.of(), ForgeDirection.UP);
        pending.stackSize = 1;
        NBTTagCompound saved = new NBTTagCompound();
        buffer.writeToNBT(saved);
        require(
            saved.getCompoundTag("OverloadedInputBuffer")
                .getTagList("Items", 10)
                .getCompoundTagAt(0)
                .getInteger("Quantity") == 1000000,
            "large accepted batch saves without byte-count truncation or caller mutation");
        require(
            saved.getCompoundTag("OverloadedInputBuffer")
                .getInteger("Side") == ForgeDirection.UP.ordinal(),
            "refill side is persisted");
    }

    private static void checkOverloadedReturns() throws Exception {
        var world = new ProviderWorld();
        var tile = new TileEntityOverloadedProvider();
        attach(tile, world);
        require(tile.bind(world.target), "bind ordinary inventory");
        var service = TileEntityOverloadedProvider.class
            .getDeclaredMethod("service", TileEntityOverloadedProvider.Lane.class);
        service.setAccessible(true);
        var lane = tile.connections()
            .get(0);
        var reads = new AtomicInteger();
        for (int i = 0; i < TileEntityOverloadedProvider.PATTERNS; i++) {
            ItemStack output = new ItemStack(Items.stick, 1, i);
            patterns(tile).add(pattern(output, reads));
        }
        setField(tile, tile.getClass(), "patternsDirty", false);
        tile.updateEntity();
        require(reads.get() == 0, "empty slots must skip all 450 patterns");

        var chest = world.chest;
        chest.setInventorySlotContents(0, new ItemStack(Items.apple, 2));
        chest.setInventorySlotContents(1, new ItemStack(Items.stick, 7, 1));
        var tagged = new ItemStack(Items.stick, 3, 1);
        tagged.setTagCompound(new NBTTagCompound());
        tagged.getTagCompound()
            .setString("identity", "protected");
        chest.setInventorySlotContents(2, tagged);
        tile.toggleAutoReturn();
        tile.updateEntity();
        require(reads.get() == 0 && chest.getStackInSlot(1) != null, "disabled collection leaves outputs alone");
        tile.toggleAutoReturn();
        service.invoke(tile, lane);
        require(
            chest.getStackInSlot(0).stackSize == 2 && chest.getStackInSlot(2) == tagged,
            "preserve unrelated items and unmatched NBT");
        require(chest.getStackInSlot(1) == null, "matching stack reclaimed");
        require(reads.get() == TileEntityOverloadedProvider.PATTERNS, "one scan for all slots");
        service.invoke(tile, lane);
        require(reads.get() == TileEntityOverloadedProvider.PATTERNS, "unchanged outputs reuse the index");
        tile.provideCrafting(null);
        patterns(tile).add(pattern(tagged, reads));
        chest.setInventorySlotContents(1, new ItemStack(Items.stick, 5, 1));
        service.invoke(tile, lane);
        require(
            chest.getStackInSlot(1) != null && chest.getStackInSlot(2) == null,
            "replace cached output including NBT");
        require(reads.get() == TileEntityOverloadedProvider.PATTERNS + 1, "one rebuild after publication");
        int first = TileEntityOverloadedProvider.PATTERNS;
        require(
            tile.getStackInSlot(first).stackSize == 7 && tile.getStackInSlot(first + 1).stackSize == 3,
            "reclaim exactly the matching stack");
        for (int i = first + 1; i < tile.getSizeInventory(); i++)
            tile.setInventorySlotContents(i, new ItemStack(Items.apple));
        chest.setInventorySlotContents(1, new ItemStack(Items.stick));
        reads.set(0);
        service.invoke(tile, lane);
        require(reads.get() == 0 && chest.getStackInSlot(1) != null, "full buffer skips the target");
    }

    private static void checkPackagedDispatch() throws Exception {
        var world = new ProviderWorld();
        var tile = new TileEntityPackagedProvider();
        attach(tile, world);
        require(tile.bind(world.target), "bind external output");
        var pattern = pattern(new ItemStack(Items.apple), new AtomicInteger());
        patterns(tile).add(pattern);
        var altar = new TestAdapter(false);
        var line = new TestAdapter(true);
        installCore(tile, altar, "test_altar");
        tile.setAutoReturn(false);
        require(!tile.pushPattern(pattern, null) && altar.dispatches == 0, "altar requires auto-collection");
        installCore(tile, line, "test_line");
        tile.setCraftingLock(PackagedCraftingLock.Result);
        require(!tile.pushPattern(pattern, null) && line.dispatches == 0, "return lock needs a receipt");
        tile.setCraftingLock(PackagedCraftingLock.None);
        require(tile.pushPattern(pattern, null) && tile.queuedJobs() == 0, "external output leaves no stale receipt");
        require(!tile.pushPattern(pattern, null) && line.dispatches == 1, "no prefetch into occupied lane");
        world.chest.decrStackSize(0, 1);
        world.tick += 40;
        require(tile.pushPattern(pattern, null) && line.dispatches == 2, "external extraction frees the line");
        world.chest.decrStackSize(0, 1);
        tile.setAutoReturn(true);
        require(tile.pushPattern(pattern, null) && tile.queuedJobs() == 1, "normal mode records the job");
        tile.setAutoReturn(false);
        require(tile.getAutoReturn(), "cannot abandon a pending job");

        NBTTagCompound saved = new NBTTagCompound();
        tile.writeToNBT(saved);
        saved.setBoolean("AutoReturn", false);
        tile.readFromNBT(saved);
        tile.setInventorySlotContents(
            TileEntityPackagedProvider.CORE,
            new ItemStack(new ItemPackagedCore("test_line", "test_line")));
        require(tile.queuedJobs() == 1 && tile.isBusy(), "legacy disabled collection retains its receipt");
        tile.setAutoReturn(true);
        var collect = TileEntityPackagedProvider.class.getDeclaredMethod("collectCompleted");
        collect.setAccessible(true);
        collect.invoke(tile);
        require(
            tile.queuedJobs() == 0 && world.chest.getStackInSlot(0) == null,
            "collection can resume after loading a legacy job");
    }

    private static void checkReceiptIndex() throws Exception {
        var world = new ProviderWorld();
        var tile = new TileEntityPackagedProvider();
        attach(tile, world);
        var line = new TestAdapter(true, 3);
        installCore(tile, line, "test_prefetch");
        var target = world.target;
        var otherSide = new PackagedTarget(target.dimension, target.x, target.y, target.z, (target.face + 1) % 6);
        var otherWorld = new PackagedTarget(target.dimension + 1, target.x, target.y, target.z, target.face);
        ItemStack recipe = new ItemStack(Items.stick);
        recipe.setTagCompound(new NBTTagCompound());
        recipe.getTagCompound()
            .setInteger("variant", 7);
        ItemStack other = recipe.copy();
        other.getTagCompound()
            .setInteger("variant", 8);
        var saved = new NBTTagCompound();
        tile.writeToNBT(saved);
        var jobs = new NBTTagList();
        for (int i = 0; i < 2; i++) {
            var row = target.write();
            row.setString("Core", "test_prefetch");
            row.setTag("Expected", new ItemStack(Items.apple).writeToNBT(new NBTTagCompound()));
            row.setTag("Pattern", recipe.writeToNBT(new NBTTagCompound()));
            jobs.appendTag(row);
        }
        saved.setTag("GTNGJobs", jobs);
        tile.readFromNBT(saved);
        require(tile.busy(otherSide) && !tile.busy(otherWorld), "lane identity ignores only face");
        require(tile.canQueue(otherSide, line, recipe) && !tile.canQueue(otherSide, line, other), "legacy snapshots");
        var compact = new NBTTagCompound();
        tile.writeToNBT(compact);
        var entries = compact.getTagList("GTNGJobs", 10);
        require(
            entries.getCompoundTagAt(0)
                .hasKey("Pattern", 10)
                && !entries.getCompoundTagAt(1)
                    .hasKey("Pattern")
                && entries.getCompoundTagAt(1)
                    .hasKey("GTNRPatternRef", 3),
            "one inline pattern for equal receipts");
        var encoded = entries.getCompoundTagAt(0)
            .getCompoundTag("Pattern")
            .getCompoundTag("tag");
        encoded.setInteger("variant", 8);
        require(
            tile.canQueue(target, line, recipe) && !tile.canQueue(target, line, other),
            "mutating the saved tag must not alter live receipts");
        encoded.setInteger("variant", 7);
        tile.readFromNBT(compact);
        require(
            tile.queuedJobs() == 2 && tile.canQueue(target, line, recipe) && !tile.canQueue(target, line, other),
            "prefetch after compact save and reload");
        entries.getCompoundTagAt(1)
            .setInteger("GTNRPatternRef", 99);
        tile.readFromNBT(compact);
        require(
            tile.queuedJobs() == 2 && !tile.canQueue(target, line, recipe),
            "invalid reference blocks prefetch only");
        entries.removeTag(1);
        entries.getCompoundTagAt(0)
            .removeTag("Pattern");
        tile.readFromNBT(compact);
        require(
            tile.queuedJobs() == 1 && !tile.canQueue(target, line, recipe),
            "legacy no-pattern receipt must finish");
        compact.removeTag("GTNGJobs");
        tile.readFromNBT(compact);
        require(!tile.busy(target) && tile.canQueue(otherSide, line, other), "reload removes stale positions");
    }

    private static void installCore(TileEntityPackagedProvider tile, TestAdapter adapter, String id) {
        PackagedCoreRegistry.register(id, adapter);
        tile.setInventorySlotContents(TileEntityPackagedProvider.CORE, new ItemStack(new ItemPackagedCore(id, id)));
    }

    private static void attach(TileEntityAENetworkBase tile, ProviderWorld world) throws Exception {
        tile.setWorldObj(world);
        tile.gridProxy = new TestGrid();
        setField(tile, TileEntityAENetworkBase.class, "readyCalled", true);
    }

    private static void setField(Object target, Class<?> type, String name, Object value) throws Exception {
        var field = type.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    @SuppressWarnings("unchecked")
    private static Collection<ICraftingPatternDetails> patterns(TileEntity tile) throws Exception {
        var field = tile.getClass()
            .getDeclaredField("patterns");
        field.setAccessible(true);
        return (Collection<ICraftingPatternDetails>) field.get(tile);
    }

    private static ICraftingPatternDetails pattern(ItemStack output, AtomicInteger reads) {
        IAEStack<?>[] outputs = { stub(IAEItemStack.class, (proxy, method, args) -> {
            if (method.getName()
                .equals("getItemStack")) return output.copy();
            throw new AssertionError(method);
        }) };
        return stub(ICraftingPatternDetails.class, (proxy, method, args) -> switch (method.getName()) {
            case "hashCode" -> System.identityHashCode(proxy);
            case "equals" -> proxy == args[0];
            case "getPattern" -> output;
            case "getCondensedAEOutputs" -> {
                reads.incrementAndGet();
                yield outputs;
            }
            default -> throw new AssertionError(method);
        });
    }

    private static <T> T stub(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type }, handler));
    }

    private static final class TestGrid extends AENetworkProxy {

        private EntityPlayer builder;

        private TestGrid() {
            super(null, "provider", null, false);
        }

        @Override
        public boolean isActive() {
            return true;
        }

        @Override
        public ISecurityGrid getSecurity() {
            return stub(ISecurityGrid.class, (proxy, method, args) -> switch (method.getName()) {
                case "isAvailable" -> true;
                case "hasPermission" -> builder != null && args[0] == builder && args[1] == SecurityPermissions.BUILD;
                default -> throw new AssertionError(method);
            });
        }

        @Override
        public void writeToNBT(NBTTagCompound tag) {}
    }

    private static final class TestAdapter implements PackagedCoreRegistry.Adapter {

        private final boolean external;
        private final int capacity;
        private int dispatches;

        private TestAdapter(boolean external) {
            this(external, 1);
        }

        private TestAdapter(boolean external, int capacity) {
            this.external = external;
            this.capacity = capacity;
        }

        @Override
        public int maxInFlight() {
            return capacity;
        }

        @Override
        public boolean supportsExternalOutput() {
            return external;
        }

        @Override
        public boolean accepts(TileEntity target) {
            return target instanceof TileEntityChest;
        }

        @Override
        public ItemStack dispatch(TileEntityPackagedProvider provider, PackagedTarget target,
            ICraftingPatternDetails pattern, InventoryCrafting ingredients) {
            var chest = (TileEntityChest) target.resolve(provider.getWorldObj());
            if (chest.getStackInSlot(0) != null) return null;
            dispatches++;
            chest.setInventorySlotContents(0, new ItemStack(Items.apple));
            return new ItemStack(Items.apple);
        }

        @Override
        public IInventory output(TileEntity target) {
            return (IInventory) target;
        }
    }

    private static final class ProviderWorld extends World {

        private final TileEntityChest chest = new TileEntityChest();
        private final PackagedTarget target = new PackagedTarget(provider.dimensionId, 3, 65, 0, 1);
        private boolean protectedBlock;
        private boolean loaded = true;
        private TileEntity providerTile;
        private long tick;

        private ProviderWorld() {
            super(
                null,
                "provider",
                new WorldProviderSurface(),
                new WorldSettings(0, WorldSettings.GameType.SURVIVAL, false, false, WorldType.DEFAULT),
                new Profiler());
        }

        @Override
        protected IChunkProvider createChunkProvider() {
            return stub(
                IChunkProvider.class,
                (proxy, method, args) -> loaded && method.getName()
                    .equals("chunkExists"));
        }

        @Override
        public boolean isBlockIndirectlyGettingPowered(int x, int y, int z) {
            return false;
        }

        @Override
        public void markBlockForUpdate(int x, int y, int z) {}

        @Override
        public long getTotalWorldTime() {
            return tick;
        }

        @Override
        public int getBlockMetadata(int x, int y, int z) {
            return 0;
        }

        @Override
        public void markTileEntityChunkModified(int x, int y, int z, TileEntity tile) {}

        @Override
        public Block getBlock(int x, int y, int z) {
            return Blocks.air;
        }

        @Override
        public boolean canMineBlock(EntityPlayer player, int x, int y, int z) {
            return !protectedBlock;
        }

        @Override
        public ChunkCoordinates getSpawnPoint() {
            return new ChunkCoordinates(0, 64, 0);
        }

        @Override
        public TileEntity getTileEntity(int x, int y, int z) {
            require(loaded, "provider access must check the chunk before looking up the tile");
            if (providerTile != null && x == 0 && y == 64 && z == 0) return providerTile;
            return chest;
        }

        @Override
        public IChunkProvider getChunkProvider() {
            return createChunkProvider();
        }

        @Override
        public int getHeight() {
            return 256;
        }

        @Override
        protected int func_152379_p() {
            return 0;
        }

        @Override
        public Entity getEntityByID(int id) {
            return null;
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
