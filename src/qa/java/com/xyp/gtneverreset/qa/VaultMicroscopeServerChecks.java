package com.xyp.gtneverreset.qa;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.ShapelessRecipes;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.util.ForgeDirection;

import com.mojang.authlib.GameProfile;
import com.xyp.gtneverreset.common.machine.hatch.VaultPortHatch;
import com.xyp.gtneverreset.common.machine.multiblock.SingularityDataHub;
import com.xyp.gtneverreset.compat.thaumicenergistics.VaultMicroscopeScan;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.handshake.NetworkDispatcher;
import cpw.mods.fml.common.network.internal.FMLProxyPacket;
import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import io.netty.channel.embedded.EmbeddedChannel;
import thaumcraft.api.ThaumcraftApi;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.research.ScanResult;
import thaumcraft.common.Thaumcraft;
import thaumcraft.common.lib.crafting.ThaumcraftCraftingManager;
import thaumcraft.common.lib.research.ScanManager;

@Mod(
    modid = "gtnrvaultmicroscopeserverqa",
    name = "Vault microscope dedicated server QA",
    version = "1",
    dependencies = "required-after:gtneverreset;required-after:thaumicenergistics")
public final class VaultMicroscopeServerChecks {

    private static final int Y = 80;
    private static final long LARGE_COUNT = 3_000_000_000L;
    private static final int MIND_AMOUNT = 4;
    private static final int BULK_START = 100;
    private static final int BULK_SIZE = 260;
    private static final int COLD_PAIRS = 9;
    private static final int FIRST_COLD = 500;
    private static final TickEvent.ServerTickEvent START = new TickEvent.ServerTickEvent(TickEvent.Phase.START);
    private final Item samples = new Item().setHasSubtypes(true);
    private final Item[] ingredients = new Item[11];
    private int damageReads;
    private int dynamicReads;
    private boolean replacementChecked;
    private final Item unrelated = new Item() {

        @Override
        public int getDamage(ItemStack stack) {
            damageReads++;
            return super.getDamage(stack);
        }
    };
    private final StringBuilder timings = new StringBuilder();

    @Mod.EventHandler
    public void register(FMLPreInitializationEvent event) {
        GameRegistry.registerItem(samples, "samples");
        GameRegistry.registerItem(unrelated, "unrelated");
        for (int i = 0; i < ingredients.length; i++) {
            ingredients[i] = new Item().setHasSubtypes(true);
            GameRegistry.registerItem(ingredients[i], "ingredient" + i);
        }
        ThaumcraftApi.registerObjectTag(sample(0), new AspectList().add(Aspect.MIND, MIND_AMOUNT));
        ThaumcraftApi.registerObjectTag(sample(1), new AspectList().add(Aspect.CRAFT, 3));
        ThaumcraftApi.registerObjectTag(sample(2), new AspectList().add(Aspect.ELDRITCH, 3));
        ThaumcraftApi.registerObjectTag(sample(3), new AspectList().add(Aspect.FIRE, 64));
        ThaumcraftApi.registerObjectTag(sample(4), new AspectList().add(Aspect.WATER, 64));
        for (int i = BULK_START; i <= BULK_START + BULK_SIZE; i++) {
            ThaumcraftApi.registerObjectTag(sample(i), new AspectList().add(Aspect.MIND, 1));
        }
    }

    @Mod.EventHandler
    public void ready(FMLServerStartedEvent event) throws Exception {
        MinecraftServer server = MinecraftServer.getServer();
        Path result = Path.of(System.getProperty("gtnr.projector.server.result"));
        try {
            verifyScans(server, server.worldServerForDimension(0));
            Files.writeString(result.resolveSibling("timings.txt"), timings);
            Files.writeString(result, "PASS\n");
        } catch (Throwable failure) {
            Files.writeString(result, "FAIL " + failure + "\n" + timings);
            throw new AssertionError("vault microscope dedicated-server regression", failure);
        } finally {
            server.initiateShutdown();
        }
    }

    private void verifyScans(MinecraftServer server, WorldServer world) throws Exception {
        EntityPlayerMP owner = player(server, world, "VaultMicroscopeOwner");
        EntityPlayerMP visitor = player(server, world, "VaultMicroscopeVisitor");
        String ownerName = owner.getCommandSenderName();
        var knowledge = Thaumcraft.proxy.getPlayerKnowledge();
        require(!knowledge.hasDiscoveredParentAspects(ownerName, Aspect.MIND), "fixture must lack MIND prerequisites");
        require(!ScanManager.completeScan(owner, result(0), "@"), "ordinary scan should require known components");

        var spawn = world.getSpawnPoint();
        int x = spawn.posX + 4;
        int z = spawn.posZ + 4;
        var controllerTile = place(world, owner, GTNRItemList.SingularityDataHub.get(1), x, z);
        var portTile = place(world, owner, GTNRItemList.VaultPortHatch.get(1), x + 3, z);
        var vault = (SingularityDataHub) controllerTile.getMetaTileEntity();
        var port = (VaultPortHatch) portTile.getMetaTileEntity();
        vault.locked = false;
        ItemStack variant = sample(0);
        var tag = new NBTTagCompound();
        tag.setBoolean("vaultQaVariant", true);
        variant.setTagCompound(tag);
        require(
            vault.injectItems(
                AEItemStack.create(sample(0))
                    .setStackSize(LARGE_COUNT),
                true) == LARGE_COUNT,
            "seed vault bulk sample");
        require(vault.injectItems(variant, true) == 1, "seed a second NBT variant for the same scan entry");
        require(vault.injectItems(sample(1), true) == 1, "seed distinct sample");

        Item microscope = GameRegistry.findItem("thaumicenergistics", "cell.microscope");
        require(microscope != null, "Thaumic Energistics microscope registration is missing");
        holdScan(world, owner, microscope, x, z, false);
        require(ScanManager.isValidScanTarget(owner, result(0), "@"), "unformed vault should be ignored");

        // The controller and port are placed normally. Simulate a formed multiblock without building its envelope.
        vault.mMachine = true;
        holdScan(world, owner, microscope, x, z, true);
        require(ScanManager.isValidScanTarget(owner, result(0), "@"), "looking away should cancel a pending scan");
        holdScan(world, owner, microscope, x, z, false);
        finishSmallScan();
        require(!ScanManager.isValidScanTarget(owner, result(0), "@"), "vault scan did not record the compound sample");
        require(!ScanManager.isValidScanTarget(owner, result(1), "@"), "vault scan did not record every sample");
        require(knowledge.hasDiscoveredAspect(ownerName, Aspect.MIND), "scan did not discover the compound aspect");
        short pool = knowledge.getAspectPoolFor(ownerName, Aspect.MIND);
        require(pool == MIND_AMOUNT + 2, "scan should award one sample's research points and first discovery bonus");
        holdScan(world, owner, microscope, x, z, false);
        finishSmallScan();
        require(knowledge.getAspectPoolFor(ownerName, Aspect.MIND) == pool, "repeat scan rewarded an existing entry");
        require(
            vault.getStoredItem(sample(0))
                .getStackSize() == LARGE_COUNT,
            "scan changed the long item count");
        require(
            vault.getStoredItem(variant)
                .getStackSize() == 1 && vault.itemsCount() == 3,
            "scan changed stored variants");
        require(!ScanManager.completeScan(owner, result(2), "@"), "bypass leaked to a later ordinary scan");

        holdScan(world, visitor, microscope, x + 3, z, false);
        require(ScanManager.isValidScanTarget(visitor, result(0), "@"), "unbound port should be ignored");
        vault.portHatch = port;
        port.bind(vault);
        Field privateAccess = BaseMetaTileEntity.class.getDeclaredField("mLockUpgrade");
        privateAccess.setAccessible(true);
        privateAccess.setBoolean(controllerTile, true);
        require(controllerTile.privateAccess(), "fixture did not lock the controller");
        holdScan(world, visitor, microscope, x + 3, z, false);
        require(ScanManager.isValidScanTarget(visitor, result(0), "@"), "port exposed the locked vault to a visitor");
        privateAccess.setBoolean(controllerTile, false);
        holdScan(world, visitor, microscope, x + 3, z, false);
        finishSmallScan();
        require(!ScanManager.isValidScanTarget(visitor, result(0), "@"), "bound port did not scan the vault contents");
        verifyTagGeneration(world, owner, visitor, microscope, x, z, vault);
        verifySharedBudget(server, world, microscope, x, z);
        verifyBatches(world, owner, visitor, microscope, x + 3, z, vault, privateAccess, controllerTile);
    }

    private void verifyTagGeneration(WorldServer world, EntityPlayerMP owner, EntityPlayerMP visitor, Item microscope,
        int x, int z, SingularityDataHub vault) {
        List<IRecipe> recipes = CraftingManager.getInstance()
            .getRecipeList();
        int originalSize = recipes.size();
        require(VaultMicroscopeScan.craftingRecipes(recipes, samples) == recipes, "ordinary tags filtered");
        try {
            // Count unrelated metadata queries and verify a subclass with null output is never probed early.
            recipes.add(new ShapelessRecipes(new ItemStack(unrelated), List.of(sample(3))));
            recipes.add(new ShapelessRecipes(sample(3), List.of(sample(4))) {

                @Override
                public ItemStack getRecipeOutput() {
                    dynamicReads++;
                    if (!replacementChecked
                        && VaultMicroscopeScan.ignoresAspectPrerequisites(owner.getCommandSenderName())) {
                        List<IRecipe> edited = new ArrayList<>(recipes);
                        edited.set(originalSize, this);
                        require(VaultMicroscopeScan.craftingRecipes(edited, samples) == edited, "stale recipe index");
                        replacementChecked = true;
                    }
                    return null;
                }
            });
            for (int i = 0; i < COLD_PAIRS * 2; i++) addChain(recipes, FIRST_COLD + i);
            timings.append("cold 12-level chains, ")
                .append(recipes.size())
                .append(" recipes\n");
            var hit = new MovingObjectPosition(
                x,
                Y,
                z,
                ForgeDirection.NORTH.ordinal(),
                Vec3.createVectorHelper(x, Y, z));
            long[] ordinary = new long[COLD_PAIRS];
            long[] microscopeTimes = new long[COLD_PAIRS];
            int last = 0;
            for (int pair = 0; pair < COLD_PAIRS; pair++) {
                // Alternate order and use fresh metadata for every chain so each run starts with uncached aspects.
                int base = FIRST_COLD + 2 * pair;
                last = base + 1;
                require(vault.injectItems(sample(last), true) == 1, "seed cold scan");
                int firstReads = -1;
                for (int pass = 0; pass < 2; pass++) {
                    boolean fromVault = (pair + pass) % 2 != 0;
                    int damage = fromVault ? last : base;
                    require(!ThaumcraftApi.exists(samples, damage), "fixture already tagged");
                    damageReads = dynamicReads = 0;
                    long start = System.nanoTime();
                    if (fromVault) {
                        VaultMicroscopeScan.scan(owner, (BaseMetaTileEntity) vault.getBaseMetaTileEntity(), hit);
                        finishSmallScan();
                        microscopeTimes[pair] = System.nanoTime() - start;
                        require(damageReads == 0, "vault scan queried unrelated fixed recipe metadata");
                    } else {
                        ScanResult target = result(damage);
                        require(
                            ScanManager.isValidScanTarget(owner, target, "@")
                                && ScanManager.completeScan(owner, target, "@"),
                            "ordinary cold scan failed");
                        ordinary[pair] = System.nanoTime() - start;
                        require(damageReads > 0, "ordinary scan did not inspect the unrelated recipe");
                    }
                    require(!ScanManager.isValidScanTarget(owner, result(damage), "@"), "cold scan missed research");
                    require(
                        dynamicReads > 0 && (pass == 0 || dynamicReads == firstReads),
                        "dynamic output reads changed");
                    firstReads = dynamicReads;
                }
                AspectList nativeTags = ThaumcraftCraftingManager.getObjectTags(sample(base));
                AspectList vaultTags = ThaumcraftCraftingManager.getObjectTags(sample(last));
                require(
                    nativeTags.getAmount(Aspect.FIRE) > 0
                        && nativeTags.getAmount(Aspect.FIRE) == vaultTags.getAmount(Aspect.FIRE)
                        && nativeTags.visSize() == vaultTags.visSize(),
                    "recursive aspect result or recipe priority changed");
                if (pair + 1 < COLD_PAIRS) {
                    require(vault.extractItems(AEItemStack.create(sample(last)), true) == 1, "clear cold sample");
                }
            }
            require(replacementChecked, "recipe table change not tested");
            summarize("ordinary", ordinary);
            summarize("microscope", microscopeTimes);

            damageReads = dynamicReads = 0;
            long start = System.nanoTime();
            holdScan(world, visitor, microscope, x, z, false);
            finishSmallScan();
            long cachedNs = System.nanoTime() - start;
            require(!ScanManager.isValidScanTarget(visitor, result(last), "@"), "cached scan missed research");
            require(damageReads == 0 && dynamicReads == 0, "cached scan visited recipes");
            timings.append(String.format(Locale.ROOT, "cached tags, fresh player research %.3f ms%n", cachedNs / 1e6));
        } finally {
            recipes.subList(originalSize, recipes.size())
                .clear();
        }
    }

    private void addChain(List<IRecipe> recipes, int damage) {
        // Different items force recursive lookups. The first of two equal-cost recipes must retain priority.
        ItemStack root = new ItemStack(ingredients[0], 1, damage);
        recipes.add(new ShapelessRecipes(root, List.of(sample(3))) {

            @Override
            public ItemStack getRecipeOutput() {
                dynamicReads++;
                return super.getRecipeOutput();
            }
        });
        recipes.add(new ShapelessRecipes(root.copy(), List.of(sample(4))));
        for (int i = 0; i < ingredients.length; i++) {
            ItemStack input = new ItemStack(ingredients[i], 1, damage);
            ItemStack output = i + 1 == ingredients.length ? sample(damage)
                : new ItemStack(ingredients[i + 1], 1, damage);
            recipes.add(new ShapelessRecipes(output, List.of(input, input.copy())));
        }
    }

    private void summarize(String name, long[] times) {
        double firstMs = times[0] / 1e6;
        Arrays.sort(times);
        timings.append(
            String.format(
                Locale.ROOT,
                "%s n=%d first %.3f ms, median %.3f ms, max %.3f ms%n",
                name,
                times.length,
                firstMs,
                times[times.length / 2] / 1e6,
                times[times.length - 1] / 1e6));
    }

    private void verifySharedBudget(MinecraftServer server, WorldServer world, Item microscope, int x, int z)
        throws Exception {
        var first = player(server, world, "VaultFirstQA");
        var second = player(server, world, "VaultSecondQA");
        VaultMicroscopeScan handler = VaultMicroscopeScan.INSTANCE;
        Field budget = VaultMicroscopeScan.class.getDeclaredField("remainingNs");
        budget.setAccessible(true);
        budget.setLong(handler, 0);
        holdScan(world, first, microscope, x, z, false);
        require(budget.getLong(handler) < 0, "capturing the initial snapshot did not debit the budget");
        holdScan(world, second, microscope, x, z, false);
        require(
            ScanManager.isValidScanTarget(first, result(0), "@")
                && ScanManager.isValidScanTarget(second, result(0), "@"),
            "small scans ignored the exhausted budget");
        for (int i = 0; i < 12; i++) {
            handler.onServerTick(START);
            // Simulate new work using up all remaining time before the next tick.
            budget.setLong(handler, 0);
        }
        for (var player : List.of(first, second)) {
            require(
                !ScanManager.isValidScanTarget(player, result(0), "@")
                    && !ScanManager.isValidScanTarget(player, result(1), "@"),
                "queued player was starved");
        }
        handler.clear();
    }

    private void verifyBatches(WorldServer world, EntityPlayerMP owner, EntityPlayerMP visitor, Item microscope, int x,
        int z, SingularityDataHub vault, Field privateAccess, BaseMetaTileEntity controller) throws Exception {
        for (int i = BULK_START; i < BULK_START + BULK_SIZE; i++) {
            require(vault.injectItems(sample(i), true) == 1, "seed bulk sample");
        }
        long[] snapshotTimes = new long[9];
        for (int i = 0; i < snapshotTimes.length; i++) {
            long start = System.nanoTime();
            var snapshot = vault.getStoreItems();
            snapshotTimes[i] = System.nanoTime() - start;
            require(snapshot.size() == vault.itemsCount(), "initial snapshot changed item identities");
        }
        summarize("initial snapshot of " + vault.itemsCount() + " types", snapshotTimes);
        VaultMicroscopeScan handler = VaultMicroscopeScan.INSTANCE;
        holdScan(world, owner, microscope, x, z, false);
        handler.onServerTick(START);
        int partial = scanned(owner);
        require(partial > 0 && partial < BULK_SIZE, "first batch should record only part of the vault");
        vault.mMachine = false;
        handler.onServerTick(START);
        vault.mMachine = true;
        handler.onServerTick(START);
        require(scanned(owner) == partial, "work continued after the vault became invalid");

        holdScan(world, owner, microscope, x, z, false);
        float health = owner.getHealth();
        owner.setHealth(0);
        require(!owner.isDead && !owner.isEntityAlive(), "expected the zero-health interval before removal");
        handler.onServerTick(START);
        owner.setHealth(health);
        finishSmallScan();
        require(scanned(owner) == partial, "queued scan survived death");

        holdScan(world, owner, microscope, x, z, false);
        var network = owner.playerNetServerHandler.netManager;
        network.channel()
            .close()
            .syncUninterruptibly();
        require(!network.isChannelOpen(), "fixture network stayed open");
        finishSmallScan();
        require(scanned(owner) == partial, "scan continued after disconnect before the logout event");

        holdScan(world, visitor, microscope, x, z, false);
        handler.onServerTick(new TickEvent.ServerTickEvent(TickEvent.Phase.END));
        require(scanned(visitor) == 0, "large scan ran before the next tick's shared budget");
        privateAccess.setBoolean(controller, true);
        handler.onServerTick(START);
        privateAccess.setBoolean(controller, false);
        handler.onServerTick(START);
        require(scanned(visitor) == 0, "queued port scan survived access revocation");

        holdScan(world, visitor, microscope, x, z, false);
        handler.onLogout(new PlayerEvent.PlayerLoggedOutEvent(visitor));
        handler.onServerTick(START);
        require(scanned(visitor) == 0, "queued scan survived logout");
        holdScan(world, visitor, microscope, x, z, false);
        handler.clear();
        handler.onServerTick(START);
        require(scanned(visitor) == 0, "queued scan survived server cleanup");

        holdScan(world, visitor, microscope, x, z, false);
        int afterSnapshot = BULK_START + BULK_SIZE;
        require(vault.injectItems(sample(afterSnapshot), true) == 1, "seed later item");
        holdScan(world, visitor, microscope, x, z, false);
        long maxNs = 0;
        long totalNs = 0;
        int ticks = 0;
        do {
            long start = System.nanoTime();
            handler.onServerTick(START);
            long elapsed = System.nanoTime() - start;
            totalNs += elapsed;
            maxNs = Math.max(maxNs, elapsed);
            ticks++;
            require(!VaultMicroscopeScan.ignoresAspectPrerequisites(visitor.getCommandSenderName()), "bypass leaked");
            if (ticks == 1) require(scanned(visitor) < BULK_SIZE, "one tick processed the whole vault");
            if (ticks > BULK_SIZE + 4) throw new AssertionError("incomplete bulk scan, recorded " + scanned(visitor));
        } while (scanned(visitor) != BULK_SIZE);
        require(ScanManager.isValidScanTarget(visitor, result(afterSnapshot), "@"), "duplicate scan replaced snapshot");
        require(!ScanManager.completeScan(visitor, result(2), "@"), "queued scan affected ordinary research");
        timings.append(
            String.format(
                Locale.ROOT,
                "bulk %d items in %d ticks, total batch work %.3f ms, max batch %.3f ms%n",
                BULK_SIZE,
                ticks,
                totalNs / 1e6,
                maxNs / 1e6));
        holdScan(world, visitor, microscope, x, z, false);
        for (int i = 0; i < BULK_SIZE + 5; i++) handler.onServerTick(START);
        require(!ScanManager.isValidScanTarget(visitor, result(afterSnapshot), "@"), "new scan missed later item");
    }

    private int scanned(EntityPlayerMP player) {
        int count = 0;
        for (int i = BULK_START; i < BULK_START + BULK_SIZE; i++) {
            if (!ScanManager.isValidScanTarget(player, result(i), "@")) count++;
        }
        return count;
    }

    private static void finishSmallScan() {
        for (int i = 0; i < 4; i++) VaultMicroscopeScan.INSTANCE.onServerTick(START);
    }

    private static EntityPlayerMP player(MinecraftServer server, WorldServer world, String name) {
        EntityPlayerMP player = FakePlayerFactory.get(world, new GameProfile(UUID.randomUUID(), name));
        var network = new NetworkManager(false);
        new EmbeddedChannel(network);
        new NetHandlerPlayServer(server, network, player) {

            @Override
            public void sendPacket(Packet packet) {}
        };
        network.channel()
            .attr(NetworkDispatcher.FML_DISPATCHER)
            .set(new NetworkDispatcher(network, server.getConfigurationManager()) {

                @Override
                public void sendProxy(FMLProxyPacket packet) {}
            });
        player.capabilities.allowEdit = true;
        return player;
    }

    private static BaseMetaTileEntity place(WorldServer world, EntityPlayerMP player, ItemStack item, int x, int z) {
        world.setBlock(x, Y - 1, z, Blocks.stone);
        player.inventory.setInventorySlotContents(player.inventory.currentItem, item);
        require(
            ForgeHooks
                .onPlaceItemIntoWorld(item, player, world, x, Y - 1, z, ForgeDirection.UP.ordinal(), .5F, 1F, .5F),
            "failed to place vault fixture part");
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, Y, z);
        tile.updateEntity();
        tile.updateEntity();
        require(tile.getTimer() > 1, "GregTech did not initialize the placed vault tile");
        return tile;
    }

    private static void holdScan(WorldServer world, EntityPlayerMP player, Item microscope, int x, int z,
        boolean lookAway) {
        player.setPositionAndRotation(x + .5, Y + .5 - player.getEyeHeight(), z - 2.5, 0, 0);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, Y, z);
        require(tile.isUseableByPlayer(player), "fixture player cannot interact with the vault block");
        ItemStack stack = new ItemStack(microscope);
        player.inventory.setInventorySlotContents(player.inventory.currentItem, stack);
        require(
            !player.theItemInWorldManager
                .activateBlockOrUseItem(player, world, stack, x, Y, z, ForgeDirection.NORTH.ordinal(), .5F, .5F, 0F),
            "vault block activation intercepted the microscope");
        player.theItemInWorldManager.tryUseItem(player, world, stack);
        require(player.isUsingItem(), "microscope did not start its native use action");
        for (int count = microscope.getMaxItemUseDuration(stack) - 1; count > 0 && player.isUsingItem(); count--) {
            if (lookAway && count == 25) player.rotationYaw = 180;
            microscope.onUsingTick(stack, player, count);
            if (count == microscope.getMaxItemUseDuration(stack) - 1) {
                require(player.isUsingItem(), "microscope did not retain the vault target for its first use tick");
            }
        }
        require(!player.isUsingItem(), "microscope did not end its native use action");
    }

    private ItemStack sample(int damage) {
        return new ItemStack(samples, 1, damage);
    }

    private ScanResult result(int damage) {
        return new ScanResult((byte) 1, Item.getIdFromItem(samples), damage, null, "");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
