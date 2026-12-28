package com.xyp.gtneverreset.qa;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.LongPredicate;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayerFactory;

import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.me.routing.ProviderScore;
import com.xyp.gtneverreset.common.me.routing.RecipeRoutingSearch;
import com.xyp.gtneverreset.common.me.routing.RecipeRoutingTasks;
import com.xyp.gtneverreset.common.me.routing.ae2.GridAccess;
import com.xyp.gtneverreset.common.me.routing.recipe.PatternContents;
import com.xyp.gtneverreset.common.terminal.RecipePoolMatches;

import appeng.api.AEApi;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IMachineSet;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.ISecurityGrid;
import appeng.api.util.DimensionalCoord;
import appeng.api.util.IInterfaceViewable;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.recipe.RecipeMaps;

/** Same API-level AE grid fixture on either revision, using live GT machines, recipes, scorer and tick dispatcher. */
public final class RoutingPerformanceChecks {

    private static final int COUNT = 512;
    private static final int WARMUP = 6;
    private static final int RUNS = 24;

    private RoutingPerformanceChecks() {}

    public static String run(World world) throws Exception {
        var player = FakePlayerFactory.getMinecraft((WorldServer) world);
        var spawn = world.getSpawnPoint();
        int x = spawn.posX + 5, y = 245, z = spawn.posZ + 3;
        if (!world.isAirBlock(x, y, z)) throw new AssertionError("routing test position is occupied");
        world.setBlock(x, y, z, GregTechAPI.sBlockMachines, 0, 3);
        try {
            var tile = (BaseMetaTileEntity) world.getTileEntity(x, y, z);
            tile.setInitialValuesAsNBT(
                null,
                (short) ItemList.Machine_LV_Macerator.get(1)
                    .getItemDamage());
            ItemStack pattern = maceratorPattern(world);
            var fixture = new Fixture(player, tile, pattern);
            long[] work = new long[RUNS];
            List<Long> slices = new ArrayList<>();
            int maxTicks = 0;
            for (int run = -WARMUP; run < RUNS; run++) {
                Job job = fixture.submit();
                long total = 0;
                int ticks = 0;
                while (job.result == null && ++ticks < 10000) {
                    long start = System.nanoTime();
                    RecipeRoutingTasks.INSTANCE.serverTick(fixture.tick);
                    long elapsed = System.nanoTime() - start;
                    total += elapsed;
                    if (run >= 0) slices.add(elapsed);
                }
                if (job.result == null || job.result.providers() != COUNT
                    || job.result.rows()
                        .size() != COUNT
                    || job.result.rows()
                        .stream()
                        .anyMatch(row -> !row.available() || (row.flags() & ProviderScore.SETUP_FITS) == 0))
                    throw new AssertionError(
                        "invalid routing result: " + (job.result == null ? "timed out" : job.result.providers()));
                if (run >= 0) {
                    maxTicks = Math.max(maxTicks, ticks);
                    work[run] = total;
                }
            }
            if (fixture.constructor != null) {
                var cancelled = fixture.submit();
                var current = fixture.submit();
                while (current.result == null) RecipeRoutingTasks.INSTANCE.serverTick(fixture.tick);
                if (cancelled.result != null || cancelled.search != null)
                    throw new AssertionError("replaced lookup ran");
                verifyConflictPriority(fixture);
                var revoked = new Job(fixture);
                revoked.advance(0);
                fixture.authorized = false;
                revoked.advance(Long.MAX_VALUE);
                if (revoked.result == null || !revoked.result.rows()
                    .isEmpty()
                    || !revoked.result.conflicts()
                        .isEmpty())
                    throw new AssertionError("revoked grid exposed data from a previous slice");
            }
            Arrays.sort(work);
            slices.sort(Long::compare);
            return String.format(
                Locale.ROOT,
                "routing providers=%d runs=%d workMedianMs=%.3f workP95Ms=%.3f sliceP95Ms=%.3f sliceMaxMs=%.3f maxSlices=%d",
                COUNT,
                RUNS,
                work[RUNS / 2] / 1e6,
                work[(int) Math.ceil(RUNS * .95) - 1] / 1e6,
                slices.get((int) Math.ceil(slices.size() * .95) - 1) / 1e6,
                slices.get(slices.size() - 1) / 1e6,
                maxTicks);
        } finally {
            RecipeRoutingTasks.clear();
            world.setBlockToAir(x, y, z);
        }
    }

    private static void verifyConflictPriority(Fixture fixture) {
        int limit = RecipePoolMatches.MAX_CONFLICTS;
        var nodes = GridAccess.providerNodes(List.of(fixture.grid));
        // Ordinary same-output conflicts fill the first page. Exact duplicates arrive later.
        for (int i = 0; i < limit * 2 + 2; i++) {
            var provider = (IInterfaceViewable) nodes.get(i)
                .getMachine();
            var copy = fixture.pattern.copy();
            if (i < limit + 1) copy.getTagCompound()
                .setInteger("otherPattern", i + 1);
            provider.getPatterns()
                .setInventorySlotContents(0, copy);
        }
        var search = new RecipeRoutingSearch.Search(fixture.player, fixture.grid, fixture.pattern, "", null, limit);
        var conflicts = search.advance(Long.MAX_VALUE)
            .conflicts();
        if (conflicts.size() != limit) throw new AssertionError("wrong conflict count " + conflicts.size());
        for (int i = 0; i < limit; i++) {
            var conflict = conflicts.get(i);
            if (!conflict.samePattern() || conflict.provider() != nodes.get(i + limit + 1)
                .getMachine()
                || !conflict.unchanged(conflict.original())
                || conflict.unchanged(
                    conflict.original()
                        .copy()))
                throw new AssertionError("lost exact duplicate priority or identity at " + i);
        }
        var first = conflicts.get(0);
        if (first.pattern() == conflicts.get(1)
            .pattern()) throw new AssertionError("shared published snapshot");
        fixture.watch = nodes.get(limit + 1);
        search = new RecipeRoutingSearch.Search(fixture.player, fixture.grid, fixture.pattern, "", null, limit);
        for (int slice = 0; !fixture.encountered && slice < 10_000; slice++) {
            if (search.advance(0) != null) throw new AssertionError("search completed before provider inspection");
        }
        if (!fixture.encountered) throw new AssertionError("provider not inspected");
        fixture.inactive = fixture.watch;
        var replacement = search.advance(Long.MAX_VALUE)
            .conflicts();
        if (replacement.size() != limit || replacement.get(0)
            .provider()
            != nodes.get(limit + 2)
                .getMachine()
            || replacement.get(limit - 1)
                .provider()
                != nodes.get(limit * 2 + 1)
                    .getMachine())
            throw new AssertionError("disconnected provider was not replaced by the next duplicate");
        fixture.inactive = fixture.watch = null;
        first.original()
            .getTagCompound()
            .setBoolean("changed", true);
        if (first.unchanged(first.original())) throw new AssertionError("mutable conflict snapshot");
    }

    private static ItemStack maceratorPattern(World world) {
        var map = RecipeMaps.maceratorRecipes;
        var recipes = new ArrayList<>(map.getAllRecipes());
        recipes.removeIf(
            recipe -> recipe.mInputs.length != 1 || recipe.mInputs[0] == null
                || recipe.mOutputs.length != 1
                || recipe.mOutputs[0] == null);
        recipes.sort(Comparator.comparing(recipe -> itemId(recipe.mInputs[0]) + " -> " + itemId(recipe.mOutputs[0])));
        for (var recipe : recipes) {
            if (recipe.mEUt <= 0 || recipe.mEUt > 32
                || recipe.mInputs.length != 1
                || recipe.mInputs[0] == null
                || recipe.mInputs[0].stackSize <= 0
                || recipe.mOutputs.length != 1
                || recipe.mOutputs[0] == null
                || recipe.mOutputs[0].stackSize <= 0
                || recipe.mFluidInputs.length != 0
                || recipe.getOutputChance(0) < 10000) continue;
            ItemStack pattern = AEApi.instance()
                .definitions()
                .items()
                .encodedUltimatePattern()
                .maybeStack(1)
                .get();
            var tag = new NBTTagCompound();
            var in = new NBTTagList();
            in.appendTag(
                AEItemStack.create(recipe.mInputs[0])
                    .toNBTGeneric());
            var out = new NBTTagList();
            out.appendTag(
                AEItemStack.create(recipe.mOutputs[0])
                    .toNBTGeneric());
            tag.setTag("in", in);
            tag.setTag("out", out);
            pattern.setTagCompound(tag);
            var contents = PatternContents.of(pattern, world);
            if (contents.recipeIn(map, List.of()) == null || contents.startsOtherRecipe(map, List.of())) continue;
            PatternRecipeMap.write(pattern, map.unlocalizedName);
            System.out.println("routing workload " + itemId(recipe.mInputs[0]) + " -> " + itemId(recipe.mOutputs[0]));
            return pattern;
        }
        throw new AssertionError("no eligible macerator recipe");
    }

    private static String itemId(ItemStack stack) {
        return Item.itemRegistry.getNameForObject(stack.getItem()) + "@"
            + stack.getItemDamage()
            + "x"
            + stack.stackSize
            + (stack.hasTagCompound() ? stack.getTagCompound()
                .toString() : "");
    }

    private static final class Fixture {

        final EntityPlayerMP player;
        final ItemStack pattern;
        final IGrid grid;
        final TickEvent.ServerTickEvent tick = new TickEvent.ServerTickEvent(TickEvent.Phase.END);
        final Constructor<?> constructor;
        final Method advance;
        boolean authorized = true;
        IGridNode watch, inactive;
        boolean encountered;

        Fixture(EntityPlayerMP player, BaseMetaTileEntity tile, ItemStack pattern) throws Exception {
            this.player = player;
            this.pattern = pattern;
            List<IGridNode> nodes = new ArrayList<>();
            var listing = machines(nodes);
            var empty = machines(List.of());
            Class<?> source = AEApi.instance()
                .registries()
                .interfaceTerminal()
                .getSupportedClasses()
                .iterator()
                .next();
            var security = mock(
                ISecurityGrid.class,
                (s, m, a) -> m.getName()
                    .equals("hasPermission") ? authorized : null);
            grid = mock(IGrid.class, (s, m, a) -> switch (m.getName()) {
                case "getMachines" -> a[0] == source ? listing : empty;
                case "getCache" -> a[0] == ISecurityGrid.class ? security : null;
                default -> null;
            });
            var icon = ItemList.Machine_LV_Macerator.get(1);
            for (int i = 0; i < COUNT; i++) {
                var slots = new InventoryBasic("patterns", true, 9);
                var coord = new DimensionalCoord(player.worldObj, i, 64, 0);
                var nodeRef = new IGridNode[1];
                var provider = mock(IInterfaceViewable.class, (s, m, a) -> switch (m.getName()) {
                    case "getTileEntity" -> tile;
                    case "getGridNode" -> nodeRef[0];
                    case "getLocation" -> coord;
                    case "getPatterns" -> slots;
                    case "numSlots", "rowSize" -> 9;
                    case "rows" -> 1;
                    case "shouldDisplay" -> true;
                    case "getRawName", "getName" -> "Macerator";
                    case "getDisplayRep", "getSelfRep" -> icon;
                    default -> null;
                });
                nodeRef[0] = mock(IGridNode.class, (s, m, a) -> switch (m.getName()) {
                    case "getGrid" -> grid;
                    case "getMachine" -> provider;
                    case "isActive" -> {
                        if (s == watch) encountered = true;
                        yield s != inactive;
                    }
                    default -> null;
                });
                nodes.add(nodeRef[0]);
            }
            Class<?> cursor;
            try {
                cursor = Class.forName(RecipeRoutingSearch.class.getName() + "$Search");
            } catch (ClassNotFoundException baseline) {
                cursor = null;
            }
            constructor = cursor == null ? null
                : cursor.getConstructor(
                    EntityPlayerMP.class,
                    IGrid.class,
                    ItemStack.class,
                    String.class,
                    IActionHost.class);
            advance = cursor == null ? null : cursor.getMethod("advance", long.class);
        }

        Job submit() throws Exception {
            Job job = new Job(this);
            if (constructor == null) {
                Runnable lookup = () -> job.result = RecipeRoutingSearch.find(player, grid, pattern, "");
                RecipeRoutingTasks.class.getMethod("submit", EntityPlayerMP.class, Runnable.class)
                    .invoke(null, player, lookup);
            } else {
                LongPredicate lookup = job::advance;
                RecipeRoutingTasks.class.getMethod("submit", EntityPlayerMP.class, LongPredicate.class)
                    .invoke(null, player, lookup);
            }
            return job;
        }
    }

    private static IMachineSet machines(List<IGridNode> nodes) {
        return mock(IMachineSet.class, (s, m, a) -> switch (m.getName()) {
            case "iterator" -> nodes.iterator();
            case "size" -> nodes.size();
            case "isEmpty" -> nodes.isEmpty();
            default -> null;
        });
    }

    private static final class Job {

        final Fixture fixture;
        Object search;
        RecipeRoutingSearch.Result result;

        Job(Fixture fixture) {
            this.fixture = fixture;
        }

        boolean advance(long deadline) {
            try {
                if (search == null)
                    search = fixture.constructor.newInstance(fixture.player, fixture.grid, fixture.pattern, "", null);
                result = (RecipeRoutingSearch.Result) fixture.advance.invoke(search, deadline);
                return result != null;
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        }
    }

    private static <T> T mock(Class<T> type, InvocationHandler handler) {
        return type.cast(
            Proxy.newProxyInstance(
                type.getClassLoader(),
                new Class<?>[] { type },
                (self, method, args) -> switch (method.getName()) {
                case "hashCode" -> System.identityHashCode(self);
                case "equals" -> self == args[0];
                case "toString" -> type.getSimpleName();
                default -> handler.invoke(self, method, args);
                }));
    }
}
