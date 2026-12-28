package com.xyp.gtneverreset.common.wand;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.block.Block;
import net.minecraft.block.BlockOre;
import net.minecraft.block.BlockRedstoneOre;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.oredict.OreDictionary;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.item.items.ItemUniversalWand;
import com.xyp.gtneverreset.compat.serverutilities.ServerUtilitiesClaims;
import com.xyp.gtneverreset.config.UniversalWandConfig;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.common.blocks.GTBlockOre;

/** Server-side bounded chain mining using the vanilla player harvest lifecycle. */
public final class UniversalWandMiningHandler {

    private static final Map<World, Map<BackfillPosition, EntityPlayerMP>> PENDING_BACKFILL = new HashMap<>();

    public static final int PREVIEW_MAX_BLOCKS = 65536;

    public static UniversalWandSearch createPreviewSearch(World world, MovingObjectPosition hit, ItemStack stack) {
        if (world == null || hit == null
            || stack == null
            || ItemUniversalWand.isProtectionMode(stack)
            || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK
            || !world.blockExists(hit.blockX, hit.blockY, hit.blockZ)) return null;
        int x = hit.blockX, y = hit.blockY, z = hit.blockZ;
        Block target = world.getBlock(x, y, z);
        if (world.isAirBlock(x, y, z) || target.getBlockHardness(world, x, y, z) < 0) return null;
        return createSearch(
            world,
            x,
            y,
            z,
            stack,
            target,
            world.getBlockMetadata(x, y, z),
            isGtOre(world, x, y, z),
            isGtSmallOre(world, x, y, z),
            Math.min(PREVIEW_MAX_BLOCKS, ItemUniversalWand.getMaxMiningCount(stack)),
            world::blockExists);
    }

    private static UniversalWandSearch createSearch(World world, int x, int y, int z, ItemStack stack, Block target,
        int metadata, boolean gtOreTarget, boolean targetSmall, int maxBlocks, UniversalWandSearch.Matcher available) {
        boolean includeSmall = ItemUniversalWand.isGtSmallChainEnabled(stack);
        return new UniversalWandSearch(
            x,
            y,
            z,
            Math.max(0, maxBlocks - 1),
            ItemUniversalWand.isEnhancedChain(stack),
            ItemUniversalWand.getEnhancedChainRadius(stack),
            (px, py, pz) -> matchesTarget(world, px, py, pz, target, metadata, gtOreTarget, targetSmall, includeSmall),
            available);
    }

    private static final Map<UUID, Long> KEY_LAST_HELD = new ConcurrentHashMap<>();
    private static final Set<UUID> KEY_HELD = Collections.newSetFromMap(new ConcurrentHashMap<UUID, Boolean>());
    private static final long KEY_GRACE_NANOS = 750_000_000L;
    private static final Map<UUID, MiningTask> TASKS = new ConcurrentHashMap<>();
    private static final ArrayDeque<MiningTask> READY = new ArrayDeque<>();
    private static final Map<UUID, ChainBudget> PLAYER_BUDGETS = new HashMap<>();
    private static final ChainBudget GLOBAL_BUDGET = new ChainBudget();
    private static final int PROBES_PER_PLAYER = 4096, ATTEMPTS_PER_PLAYER = 32;
    private static final int GLOBAL_PROBES = 16_384, GLOBAL_ATTEMPTS = 128;
    private static final long PLAYER_NANOS = 2_000_000L, GLOBAL_NANOS = 8_000_000L;
    private static final int IMMEDIATE_PROBES = 1024, PROBE_BATCH = 128;
    private static final String PENDING_DROPS = "gtneverresetUniversalWandPendingDrops";
    private static final ThreadLocal<HarvestScope> HARVEST = new ThreadLocal<>();
    private static final ThreadLocal<LivingDropScope> LIVING_DROPS = new ThreadLocal<>();

    public static LivingDropScope beginLivingDrops(EntityLivingBase victim, DamageSource source) {
        EntityPlayerMP player = dropOwner(victim, source);
        LivingDropScope scope = new LivingDropScope(victim, player);
        LIVING_DROPS.set(scope);
        return scope;
    }

    private static EntityPlayerMP dropOwner(EntityLivingBase victim, DamageSource source) {
        if (victim instanceof EntityPlayer || victim.worldObj.isRemote) return null;
        EntityPlayerMP player = null;
        if (source != null && source.getEntity() instanceof EntityPlayerMP sourcePlayer) player = sourcePlayer;
        if (player == null && victim.func_94060_bK() instanceof EntityPlayerMP creditedPlayer) player = creditedPlayer;
        return player != null && !player.isDead
            && player.worldObj == victim.worldObj
            && ItemUniversalWand.isHeldBy(player) ? player : null;
    }

    /** Direct item spawns belong only to the currently executing death-drop callback. */
    public static final class LivingDropScope implements AutoCloseable {

        private final LivingDropScope previous = LIVING_DROPS.get();
        private final EntityLivingBase victim;
        private final EntityPlayerMP player;
        private final ItemStack wand;
        private final UniversalWandStorage.Destination destination;
        private final UniversalWandDropBuffer drops = new UniversalWandDropBuffer();

        private LivingDropScope(EntityLivingBase victim, EntityPlayerMP player) {
            this.victim = victim;
            this.player = player;
            wand = player == null ? null : player.getHeldItem();
            destination = player == null ? null : new UniversalWandStorage.Destination(wand);
        }

        private boolean owns(World world) {
            return player != null && destination.collects()
                && !player.isDead
                && player.worldObj == world
                && victim.worldObj == world
                && player.getHeldItem() == wand
                && ItemUniversalWand.isHeldBy(player);
        }

        @Override
        public void close() {
            if (LIVING_DROPS.get() != this) return;
            if (previous == null) LIVING_DROPS.remove();
            else LIVING_DROPS.set(previous);
            if (!drops.isEmpty()) releaseSoloDrops(
                drops,
                destination,
                player,
                victim.worldObj,
                (int) Math.floor(victim.posX),
                (int) Math.floor(victim.posY),
                (int) Math.floor(victim.posZ));
        }
    }

    /** Attribution is limited to synchronous callbacks of this exact player's harvest. */
    public static final class HarvestScope implements AutoCloseable {

        private final HarvestScope previous;
        private final EntityPlayerMP player;
        private final World world;
        private final int x;
        private final int y;
        private final int z;
        private final ItemStack wand;
        private final boolean blockHarvest;
        private final boolean dropToPlayer;
        private final boolean backfillOre;
        private boolean harvested;
        private MiningTask chain;
        private final UniversalWandStorage.Destination destination;
        private final UniversalWandDropBuffer soloDrops;

        private HarvestScope(EntityPlayerMP player, int x, int y, int z, boolean blockHarvest, boolean autoHarvest) {
            this.previous = HARVEST.get();
            this.player = player;
            this.world = player.worldObj;
            this.x = x;
            this.y = y;
            this.z = z;
            this.wand = player.getHeldItem();
            this.blockHarvest = blockHarvest;
            this.backfillOre = blockHarvest && ItemUniversalWand.isOreBackfillEnabled(wand) && isOre(world, x, y, z);
            this.dropToPlayer = autoHarvest && UniversalWandConfig.universalWandDropToPlayer;
            MiningTask active = ACTIVE.get();
            if (blockHarvest && active != null
                && active.player == player
                && active.stack == wand
                && active.world == world
                && active.targetX == x
                && active.targetY == y
                && active.targetZ == z) chain = active;
            this.destination = chain == null ? new UniversalWandStorage.Destination(wand) : chain.destination;
            this.soloDrops = chain == null && (autoHarvest || destination.collects()) ? new UniversalWandDropBuffer()
                : null;
            HARVEST.set(this);
        }

        public void complete(boolean harvested) {
            this.harvested = harvested;
        }

        private boolean ownsHeldTool() {
            return player.getHeldItem() == wand;
        }

        @Override
        public void close() {
            if (harvested && backfillOre && chain != null) {
                PENDING_BACKFILL.computeIfAbsent(world, ignored -> new HashMap<>())
                    .put(new BackfillPosition(x, y, z), player);
            }
            if (previous == null) HARVEST.remove();
            else HARVEST.set(previous);
            if (soloDrops != null && !soloDrops.isEmpty()) releaseSoloDrops(
                soloDrops,
                destination,
                player,
                dropToPlayer ? player.worldObj : world,
                dropToPlayer ? (int) Math.floor(player.posX) : x,
                dropToPlayer ? (int) Math.floor(player.posY) : y,
                dropToPlayer ? (int) Math.floor(player.posZ) : z);
            if (chain != null && ACTIVE.get() != chain) {
                if (harvested) {
                    chain.brokenCount = 1;
                    mineChain(chain, true);
                } else finishTask(chain, false, true);
            }
        }
    }

    public static HarvestScope beginHarvest(EntityPlayerMP player, int x, int y, int z) {
        return new HarvestScope(player, x, y, z, true, false);
    }

    public static HarvestScope beginInteraction(EntityPlayerMP player, int x, int y, int z) {
        return new HarvestScope(player, x, y, z, false, false);
    }

    static HarvestScope beginAutoHarvest(EntityPlayerMP player, int x, int y, int z) {
        return new HarvestScope(player, x, y, z, false, true);
    }

    private static final class MiningTask {

        final EntityPlayerMP player;
        final ItemStack stack;
        final UniversalWandSearch search;
        final World world;
        final boolean dropToPlayer;
        UniversalWandStorage.Destination destination;
        UniversalWandDropBuffer drops = new UniversalWandDropBuffer();
        final int originX;
        final int originY;
        final int originZ;
        int brokenCount;
        int targetX, targetY, targetZ;
        boolean queued;

        MiningTask(EntityPlayerMP player, ItemStack stack, UniversalWandSearch search, int originX, int originY,
            int originZ) {
            this.player = player;
            this.stack = stack;
            this.search = search;
            this.world = player.worldObj;
            this.dropToPlayer = UniversalWandConfig.universalWandDropToPlayer;
            this.destination = new UniversalWandStorage.Destination(stack);
            this.originX = originX;
            this.originY = originY;
            this.originZ = originZ;
        }

        boolean valid() {
            return player.isEntityAlive() && player.worldObj == world
                && player.dimension == world.provider.dimensionId
                && player.getHeldItem() == stack
                && UniversalWandFeature.CHAIN.allowed()
                && !ItemUniversalWand.isProtectionMode(stack)
                && TASKS.get(player.getUniqueID()) == this;
        }

        boolean harvest(int x, int y, int z) {
            if (!valid()) return false;
            targetX = x;
            targetY = y;
            targetZ = z;
            if (harvestPosition(this, x, y, z)) brokenCount++;
            return true;
        }
    }

    private static final class ChainBudget {

        int probes, attempts;
        long nanos;

        boolean exhausted() {
            return probes >= GLOBAL_PROBES || attempts >= GLOBAL_ATTEMPTS || nanos >= GLOBAL_NANOS;
        }
    }

    public static void setKeyHeld(EntityPlayerMP player, boolean held) {
        if (player == null) return;
        UUID id = player.getUniqueID();
        if (held && UniversalWandFeature.CHAIN.allowed()
            && player.getHeldItem() != null
            && player.getHeldItem()
                .getItem() instanceof ItemUniversalWand) {
            KEY_HELD.add(id);
            KEY_LAST_HELD.put(id, System.nanoTime());
        } else {
            KEY_HELD.remove(id);
            KEY_LAST_HELD.remove(id);
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            resetChainBudgets();
            // Give unfinished chains first turn. New and resumed chains spend the same per-tick budgets.
            for (int left = READY.size(); left > 0 && !READY.isEmpty() && !GLOBAL_BUDGET.exhausted(); left--) {
                MiningTask task = READY.removeFirst();
                task.queued = false;
                mineChain(task, false);
            }
            return;
        }
        flushBackfill();
        UniversalWandActions.tick();
        if (!UniversalWandFeature.CHAIN.allowed()) {
            KEY_HELD.clear();
            KEY_LAST_HELD.clear();
        }
        UniversalWandAutoHarvestHandler.tick();
    }

    private static void resetChainBudgets() {
        PLAYER_BUDGETS.clear();
        GLOBAL_BUDGET.probes = GLOBAL_BUDGET.attempts = 0;
        GLOBAL_BUDGET.nanos = 0;
    }

    private static void mineChain(MiningTask task, boolean immediate) {
        if (!task.valid()) {
            finishTask(task, false, true);
            return;
        }
        UUID id = task.player.getUniqueID();
        ChainBudget used = PLAYER_BUDGETS.computeIfAbsent(id, ignored -> new ChainBudget());
        long start = System.nanoTime();
        boolean failed = false;
        ACTIVE.set(task);
        try {
            // Bindings and collection switches can change in place. The previous slice has already settled.
            if (!immediate) task.destination = new UniversalWandStorage.Destination(task.stack);
            while (!task.search.isFinished()) {
                int probes = Math.min(PROBES_PER_PLAYER - used.probes, GLOBAL_PROBES - GLOBAL_BUDGET.probes);
                int attempts = Math.min(ATTEMPTS_PER_PLAYER - used.attempts, GLOBAL_ATTEMPTS - GLOBAL_BUDGET.attempts);
                if (probes <= 0 || attempts <= 0) break;
                // Preserve a short synchronous vein on a cold server. All clicks together get at most the first
                // 1024 probes and 32 harvest attempts before the time checks between small batches kick in.
                int burst = immediate ? IMMEDIATE_PROBES - GLOBAL_BUDGET.probes : 0;
                if (burst <= 0 || GLOBAL_BUDGET.attempts >= ATTEMPTS_PER_PLAYER) {
                    long elapsed = System.nanoTime() - start;
                    if (used.nanos + elapsed >= PLAYER_NANOS || GLOBAL_BUDGET.nanos + elapsed >= GLOBAL_NANOS) break;
                    probes = Math.min(probes, PROBE_BATCH);
                    attempts = 1;
                } else {
                    probes = Math.min(probes, burst);
                    attempts = Math.min(attempts, ATTEMPTS_PER_PLAYER - GLOBAL_BUDGET.attempts);
                }
                int before = task.search.getFound();
                int scanned = task.search.harvest(probes, attempts, task::harvest);
                int attempted = task.search.getFound() - before;
                used.probes += scanned;
                used.attempts += attempted;
                GLOBAL_BUDGET.probes += scanned;
                GLOBAL_BUDGET.attempts += attempted;
            }
        } catch (RuntimeException failure) {
            failed = true;
            GTNeverReset.LOG.error("universal wand chain stopped after a harvest failure", failure);
        } finally {
            ACTIVE.remove();
            boolean valid = task.valid();
            if (failed || !valid || task.search.isFinished()) finishTask(task, valid && !failed, true);
            else {
                // Never keep a whole large vein's drops in RAM until completion or across a player save.
                settleDrops(task, true);
                if (TASKS.get(id) == task) {
                    task.queued = true;
                    READY.addLast(task);
                }
            }
            long elapsed = System.nanoTime() - start;
            used.nanos += elapsed;
            GLOBAL_BUDGET.nanos += elapsed;
        }
    }

    private static boolean harvestPosition(MiningTask task, int x, int y, int z) {
        EntityPlayerMP player = task.player;
        if (!task.world.blockExists(x, y, z) || !task.search.matches(x, y, z)
            || task.world.getBlock(x, y, z)
                .getBlockHardness(task.world, x, y, z) < 0
            || !player.canPlayerEdit(x, y, z, 1, task.stack)
            || !task.world.canMineBlock(player, x, y, z)
            || MinecraftServer.getServer()
                .isBlockProtected((WorldServer) task.world, x, y, z, player))
            return false;
        return player.theItemInWorldManager.tryHarvestBlock(x, y, z);
    }

    private static final ThreadLocal<MiningTask> ACTIVE = new ThreadLocal<>();

    private static final ThreadLocal<Boolean> FORCED_BREAK = new ThreadLocal<>();

    public static final class ForcedBreakScope implements AutoCloseable {

        private final Boolean previous = FORCED_BREAK.get();

        private ForcedBreakScope() {
            FORCED_BREAK.set(true);
        }

        @Override
        public void close() {
            if (previous == null) FORCED_BREAK.remove();
            else FORCED_BREAK.set(previous);
        }
    }

    public static ForcedBreakScope beginForcedBreak() {
        return new ForcedBreakScope();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        if (ACTIVE.get() != null || Boolean.TRUE.equals(FORCED_BREAK.get())
            || event.isCanceled()
            || !(event.getPlayer() instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.getPlayer();
        UniversalWandActions.applyKeyRequest(player);
        World world = player.worldObj;
        ItemStack stack = player.getHeldItem();
        Long lastHeld = KEY_LAST_HELD.get(player.getUniqueID());
        boolean chainEligible = stack != null && stack.getItem() instanceof ItemUniversalWand
            && UniversalWandFeature.CHAIN.allowed()
            && KEY_HELD.contains(player.getUniqueID())
            && lastHeld != null
            && System.nanoTime() - lastHeld <= KEY_GRACE_NANOS;
        HarvestScope scope = HARVEST.get();
        if (!chainEligible || scope == null
            || !scope.blockHarvest
            || scope.player != player
            || scope.x != event.x
            || scope.y != event.y
            || scope.z != event.z
            || ItemUniversalWand.isProtectionMode(stack)
            || event.block.getBlockHardness(world, event.x, event.y, event.z) < 0) return;
        if (ServerUtilitiesClaims.isBlockEditDenied(player, event.x, event.y, event.z)) {
            event.setCanceled(true);
            return;
        }
        // An ordinary manual break while a chain is running still gets its own harvest scope and drops.
        if (TASKS.containsKey(player.getUniqueID())) return;
        UniversalWandSearch search = createSearch(
            world,
            event.x,
            event.y,
            event.z,
            stack,
            event.block,
            world.getBlockMetadata(event.x, event.y, event.z),
            isGtOre(world, event.x, event.y, event.z),
            isGtSmallOre(world, event.x, event.y, event.z),
            ItemUniversalWand.getMaxMiningCount(stack),
            (x, y, z) -> world.blockExists(x, y, z) && !ServerUtilitiesClaims.isBlockEditDenied(player, x, y, z));
        MiningTask task = new MiningTask(player, stack, search, event.x, event.y, event.z);
        if (TASKS.putIfAbsent(player.getUniqueID(), task) == null) scope.chain = task;
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.player instanceof EntityPlayerMP) clearPlayer(event.player.getUniqueID());
    }

    @SubscribeEvent
    public void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.player instanceof EntityPlayerMP) clearPlayer(event.player.getUniqueID());
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.player instanceof EntityPlayerMP) clearPlayer(event.player.getUniqueID());
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.player instanceof EntityPlayerMP player) releasePendingDrops(player);
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP player)) return;
        MiningTask task = TASKS.get(player.getUniqueID());
        if (task != null && !task.valid()) finishTask(task, false, true);
        if (player.ticksExisted % 20 == 0) releasePendingDrops(player);
    }

    private static MiningTask currentDropTask(World world) {
        HarvestScope scope = HARVEST.get();
        if (scope == null || scope.world != world || world.isRemote) return null;
        MiningTask task = scope.chain;
        return task != null && scope.ownsHeldTool() && TASKS.get(scope.player.getUniqueID()) == task ? task : null;
    }

    private static final ThreadLocal<Boolean> RELEASING = new ThreadLocal<>();

    private static UniversalWandDropBuffer currentDropBuffer(World world) {
        if (Boolean.TRUE.equals(RELEASING.get())) return null;
        HarvestScope scope = HARVEST.get();
        if (scope == null || scope.world != world || world.isRemote) return null;
        MiningTask task = currentDropTask(world);
        return task == null ? scope.soloDrops : task.drops;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onHarvestDrops(BlockEvent.HarvestDropsEvent event) {
        UniversalWandDropBuffer drops = currentDropBuffer(event.world);
        if (drops == null || event.harvester != HARVEST.get().player) return;
        for (ItemStack stack : event.drops) {
            if (event.isSilkTouching || event.world.rand.nextFloat() <= event.dropChance) drops.collect(stack);
        }
        event.drops.clear();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onEntityJoinWorld(EntityJoinWorldEvent event) {
        if (Boolean.TRUE.equals(RELEASING.get())) return;
        UniversalWandDropBuffer drops = currentDropBuffer(event.world);
        LivingDropScope living = LIVING_DROPS.get();
        if (living != null) drops = living.owns(event.world) ? living.drops : null;
        if (drops == null || !(event.entity instanceof EntityItem item)) return;
        ItemStack stack = item.getEntityItem();
        if (stack == null || stack.getItem() == null || stack.stackSize <= 0) return;
        drops.collect(stack);
        // World.spawnEntityInWorld otherwise ignores event cancellation for forced entities.
        item.forceSpawn = false;
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLivingDrops(LivingDropsEvent event) {
        if (event.entityLiving instanceof EntityPlayer) return;
        EntityPlayerMP player = dropOwner(event.entityLiving, event.source);
        if (player == null) return;
        UniversalWandCombatHandler.addConfiguredDrops(event, player);
        if (event.drops.isEmpty()) return;
        UniversalWandStorage.Destination destination = new UniversalWandStorage.Destination(player.getHeldItem());
        if (!destination.collects()) return;
        UniversalWandDropBuffer drops = new UniversalWandDropBuffer();
        for (EntityItem item : event.drops) drops.collect(item.getEntityItem());
        if (drops.isEmpty()) return;
        event.drops.clear();
        event.setCanceled(true);
        releaseSoloDrops(
            drops,
            destination,
            player,
            event.entityLiving.worldObj,
            (int) Math.floor(event.entityLiving.posX),
            (int) Math.floor(event.entityLiving.posY),
            (int) Math.floor(event.entityLiving.posZ));
    }

    private static void finishTask(MiningTask task, boolean notify, boolean allowTaskWorld) {
        if (!TASKS.remove(task.player.getUniqueID(), task)) return;
        if (task.queued) READY.remove(task);
        settleDrops(task, allowTaskWorld);
        if (notify) task.player
            // #tr gtnr.universal_wand.chain_complete
            // # Mining finished. Blocks mined this time: %s.
            // # zh_CN 挖掘结束，本次共挖掘%s个方块。
            .addChatMessage(new ChatComponentTranslation("gtnr.universal_wand.chain_complete", task.brokenCount));
    }

    private static void settleDrops(MiningTask task, boolean allowTaskWorld) {
        if (task.drops.isEmpty()) return;
        EntityPlayerMP player = task.player;
        if (allowTaskWorld) distributeDrops(task.drops, player, task.destination);
        if (!task.drops.isEmpty()) {
            boolean released = false;
            if (!task.dropToPlayer && allowTaskWorld) {
                released = tryReleaseDrops(
                    task.drops,
                    task.world,
                    task.originX + 0.5D,
                    task.originY + 0.5D,
                    task.originZ + 0.5D);
            }
            if (!released && (allowTaskWorld || player.worldObj != task.world)) {
                released = tryReleaseDrops(task.drops, player.worldObj, player.posX, player.posY, player.posZ);
            }
            if (!released && allowTaskWorld) {
                tryReleaseDrops(task.drops, task.world, task.originX + 0.5D, task.originY + 0.5D, task.originZ + 0.5D);
            }
            if (!task.drops.isEmpty()) {
                retainDrops(player, task.drops);
                task.drops = new UniversalWandDropBuffer();
            }
        }
    }

    // A pending drop already failed its original delivery. Do not feed it to a later, possibly different binding.
    private static void retainDrops(EntityPlayerMP player, UniversalWandDropBuffer drops) {
        NBTTagCompound persisted = player.getEntityData()
            .getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        drops.readFromNbt(persisted.getTagList(PENDING_DROPS, 10));
        persisted.setTag(PENDING_DROPS, drops.writeToNbt());
        player.getEntityData()
            .setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
    }

    private static void releasePendingDrops(EntityPlayerMP player) {
        NBTTagCompound persisted = player.getEntityData()
            .getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        if (!persisted.hasKey(PENDING_DROPS, 9)) return;
        UniversalWandDropBuffer drops = new UniversalWandDropBuffer();
        drops.readFromNbt(persisted.getTagList(PENDING_DROPS, 10));
        tryReleaseDrops(drops, player.worldObj, player.posX, player.posY, player.posZ);
        if (drops.isEmpty()) persisted.removeTag(PENDING_DROPS);
        else persisted.setTag(PENDING_DROPS, drops.writeToNbt());
        player.getEntityData()
            .setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
    }

    private static boolean tryReleaseDrops(UniversalWandDropBuffer drops, World world, double x, double y, double z) {
        Boolean previous = RELEASING.get();
        RELEASING.set(true);
        try {
            return drops.flush(world, x, y, z);
        } catch (RuntimeException failure) {
            GTNeverReset.LOG.error("Universal Wand drops retained after an item spawn failure", failure);
            return false;
        } finally {
            if (previous == null) RELEASING.remove();
            else RELEASING.set(previous);
        }
    }

    private static void distributeDrops(UniversalWandDropBuffer drops, EntityPlayerMP player,
        UniversalWandStorage.Destination destination) {
        Boolean previous = RELEASING.get();
        RELEASING.set(true);
        try {
            drops.distribute(player, destination);
        } catch (RuntimeException failure) {
            GTNeverReset.LOG.error("Universal Wand distribution stopped; remaining drops retained", failure);
        } finally {
            if (previous == null) RELEASING.remove();
            else RELEASING.set(previous);
        }
    }

    private static void releaseSoloDrops(UniversalWandDropBuffer drops, UniversalWandStorage.Destination destination,
        EntityPlayerMP player, World world, int x, int y, int z) {
        distributeDrops(drops, player, destination);
        if (!tryReleaseDrops(drops, world, x + 0.5D, y + 0.5D, z + 0.5D))
            tryReleaseDrops(drops, player.worldObj, player.posX, player.posY, player.posZ);
        if (!drops.isEmpty()) retainDrops(player, drops);
    }

    public static void distributeBedrock(EntityPlayerMP player, ItemStack wand, int x, int y, int z) {
        UniversalWandDropBuffer drops = new UniversalWandDropBuffer();
        drops.collect(new ItemStack(Blocks.bedrock));
        releaseSoloDrops(drops, new UniversalWandStorage.Destination(wand), player, player.worldObj, x, y, z);
    }

    /** Called before server player/world saves, while the destination chunks are still available. */
    public static void finishAllChains() {
        flushBackfill();
        for (MiningTask task : TASKS.values()) finishTask(task, false, true);
        READY.clear();
        resetChainBudgets();
        KEY_HELD.clear();
        KEY_LAST_HELD.clear();
        UniversalWandActions.clearAll();
        UniversalWandAutoHarvestHandler.clearAll();
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (event.world.isRemote) return;
        PENDING_BACKFILL.remove(event.world);
        UniversalWandAutoHarvestHandler.unload(event.world);
        for (Map.Entry<UUID, MiningTask> entry : TASKS.entrySet()) {
            if (entry.getValue().world == event.world) {
                finishTask(entry.getValue(), false, false);
                clearPlayer(entry.getKey());
            }
        }
    }

    private static void clearPlayer(UUID id) {
        MiningTask task = TASKS.get(id);
        if (task != null) finishTask(task, false, true);
        KEY_HELD.remove(id);
        KEY_LAST_HELD.remove(id);
        UniversalWandActions.clear(id);
        UniversalWandAutoHarvestHandler.clear(id);
    }

    private static boolean matchesTarget(World world, int x, int y, int z, Block target, int metadata,
        boolean gtOreTarget, boolean targetSmall, boolean includeSmall) {
        if (gtOreTarget) {
            if (includeSmall) return isGtOre(world, x, y, z);
            return targetSmall ? isGtSmallOre(world, x, y, z) : isGtLargeVeinOre(world, x, y, z);
        }
        return world.getBlock(x, y, z) == target && world.getBlockMetadata(x, y, z) == metadata;
    }

    /** GTNH beta-3 ore classification, shared by previews and actual mining. */
    private static boolean isGtOre(World world, int x, int y, int z) {
        return world.getBlock(x, y, z) instanceof GTBlockOre;
    }

    private static boolean isGtSmallOre(World world, int x, int y, int z) {
        return world.getBlock(x, y, z) instanceof GTBlockOre ore && ore.isSmallOre(world.getBlockMetadata(x, y, z));
    }

    private static boolean isGtLargeVeinOre(World world, int x, int y, int z) {
        return isGtOre(world, x, y, z) && !isGtSmallOre(world, x, y, z);
    }

    private static boolean isOre(World world, int x, int y, int z) {
        Block block = world.getBlock(x, y, z);
        if (block instanceof GTBlockOre || block instanceof BlockOre || block instanceof BlockRedstoneOre) return true;
        if (Item.getItemFromBlock(block) == null) return false;
        ItemStack stack = new ItemStack(block, 1, block.getDamageValue(world, x, y, z));
        for (int id : OreDictionary.getOreIDs(stack)) {
            if (OreDictionary.getOreName(id)
                .startsWith("ore")) return true;
        }
        return false;
    }

    private static void flushBackfill() {
        PENDING_BACKFILL.forEach((world, positions) -> {
            positions.forEach((position, player) -> {
                if (world.blockExists(position.x, position.y, position.z)
                    && world.isAirBlock(position.x, position.y, position.z)
                    && !ServerUtilitiesClaims.isBlockPlacementDenied(
                        player,
                        world.provider.dimensionId,
                        position.x,
                        position.z,
                        Blocks.stone)) {
                    world.setBlock(position.x, position.y, position.z, Blocks.stone, 0, 3);
                }
            });
        });
        PENDING_BACKFILL.clear();
    }

    private record BackfillPosition(int x, int y, int z) {}

}
