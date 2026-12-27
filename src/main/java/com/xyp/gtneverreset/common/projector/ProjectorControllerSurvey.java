package com.xyp.gtneverreset.common.projector;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;

import com.gtnewhorizon.gtnhlib.util.CoordinatePacker;
import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.wireless.WirelessCardInventory;
import com.xyp.gtneverreset.config.ToolsConfig;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;

/** Matches the observed footprint before passing the selected template to the blueprint scanner. */
public final class ProjectorControllerSurvey {

    public static final ProjectorControllerSurvey INSTANCE = new ProjectorControllerSurvey();
    private static final int MAX_PROBES = 32;
    private static final long SLICE = 2_000_000L;
    private final ArrayDeque<Request> requests = new ArrayDeque<>();
    private final WeakHashMap<EntityPlayerMP, Integer> nextAllowed = new WeakHashMap<>();

    private ProjectorControllerSurvey() {}

    public void start(EntityPlayerMP player, int x, int y, int z) {
        if (!ToolsConfig.enableMultiblockProjector || !player.isSneaking()
            || nextAllowed.getOrDefault(player, 0) > player.ticksExisted
            || requests.stream()
                .anyMatch(r -> r.player == player)
            || requests.size() >= 32) return;
        ItemStack tool = ProjectorServer.projectorAt(player, 0);
        if (tool == null || !near(player, x, y, z)) return;
        TileEntity tile = player.worldObj.getTileEntity(x, y, z);
        int id = ProjectorMachines.controllerAt(tile);
        if (id == 0) return;
        ExtendedFacing facing = ProjectorMachines.directionOf(tile);
        if (facing == null || !ProjectorMachines.validFacings(id)
            .test(facing)) return;
        nextAllowed.put(player, player.ticksExisted + 40);
        requests.add(new Request(player, tool, tile, id, facing));
        // #tr gtneverreset.projector.survey.begin
        // # Measuring the installed structure…
        // # zh_CN 正在测量现有结构…
        player.addChatMessage(new ChatComponentTranslation("gtneverreset.projector.survey.begin"));
    }

    private static boolean near(EntityPlayerMP player, int x, int y, int z) {
        double reach = player.theItemInWorldManager.getBlockReachDistance() + 2;
        return player.getDistanceSq(x + 0.5, y + 0.5, z + 0.5) <= reach * reach
            && ProjectorBuildSite.loaded(player.worldObj, x, y, z);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || requests.isEmpty()) return;
        Request active = requests.remove();
        try {
            if (active.valid()) {
                // Only one partially built template may retain a large scratch world at a time.
                if (!active.advance()) requests.addFirst(active);
                return;
            }
        } catch (RuntimeException | LinkageError e) {
            GTNeverReset.LOG.warn("Projector could not survey controller {}", active.plan.machine, e);
        }
        active.failed();
    }

    @SubscribeEvent
    public void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        requests.removeIf(r -> r.player == event.player);
        nextAllowed.remove(event.player);
    }

    public void clear() {
        requests.clear();
        nextAllowed.clear();
    }

    private static final class Request {

        private final EntityPlayerMP player;
        private final ItemStack tool, initial;
        private final TileEntity anchor;
        private final World world;
        private final ProjectorPlan plan = new ProjectorPlan();
        private final List<String> dimensions = new ArrayList<>();
        private final int[] local = new int[3], offset = new int[3];
        private final Set<Integer> sampled = new HashSet<>();
        private LongSet observed;
        private ProjectorSimulation trial;
        private ProjectorStructure chosen, candidate;
        private ProjectorSiteSurvey report;
        private int probes, axis, cursor, hits, bestError = Integer.MAX_VALUE, low = 1, high, value = 1;
        private boolean initialized;

        private Request(EntityPlayerMP player, ItemStack tool, TileEntity tile, int id, ExtendedFacing facing) {
            this.player = player;
            this.tool = tool;
            initial = tool.copy();
            anchor = tile;
            world = player.worldObj;
            plan.selectMachine(id);
            plan.x = tile.xCoord;
            plan.y = tile.yCoord;
            plan.z = tile.zCoord;
            plan.facing = facing;
        }

        private boolean valid() {
            return !player.isDead && world == player.worldObj
                && ProjectorServer.projectorAt(player, 0) == tool
                && ItemStack.areItemStacksEqual(initial, tool)
                && near(player, plan.x, plan.y, plan.z)
                && world.getTileEntity(plan.x, plan.y, plan.z) == anchor
                && ProjectorMachines.controllerAt(anchor) == plan.machine
                && ProjectorMachines.directionOf(anchor) == plan.facing;
        }

        private boolean advance() {
            if (report != null) return applyReading();
            if (!initialized) {
                initialized = true;
                if (ProjectorMachines.isInfusion(plan.machine) || ProjectorMachines.isAlveary(plan.machine)) {
                    report = new ProjectorSiteSurvey(world, plan.x, plan.y, plan.z, null, ProjectorSimulation::run);
                    return false;
                }
                LongOpenHashSet hidden = new LongOpenHashSet();
                observed = ProjectorStructureCapture.formedBlocks(world, plan.x, plan.y, plan.z, plan.machine, hidden);
                if (observed != null && !observed.isEmpty()) observed.addAll(hidden);
                trial = new ProjectorSimulation(plan.settings(), 4096);
                return false;
            }
            if (trial != null) {
                if (!trial.step(SLICE)) return false;
                candidate = trial.result();
                trial = null;
                if (candidate == null || !candidate.failure.isEmpty()
                    || !candidate.limit.isEmpty()
                    || candidate.size <= 1) {
                    if (chosen == null) return failed();
                    high = value;
                    return next();
                }
                cursor = hits = 0;
            }
            if (observed == null || observed.isEmpty()) {
                chosen = candidate;
                return beginReading();
            }
            long end = System.nanoTime() + SLICE;
            while (cursor < candidate.size) {
                local[0] = candidate.a[cursor];
                local[1] = candidate.b[cursor];
                local[2] = candidate.c[cursor++];
                plan.facing.getWorldOffset(local, offset);
                if (observed.contains(
                    CoordinatePacker.pack(plan.x + offset[0], plan.y + offset[1], plan.z + offset[2]))) hits++;
                if ((cursor & 1023) == 0 && System.nanoTime() >= end) return false;
            }
            // Minimize symmetric difference, so extra layers and missing layers carry equal cost.
            int error = observed.size() + candidate.size - 2 * hits;
            if (chosen == null) {
                for (String key : candidate.channels) {
                    if (ProjectorSiteSurvey.dimensionKey(key) || ProjectorIndicators.tiers(key)
                        .isEmpty() && candidate.groupOfChannel(key) < 0) dimensions.add(key);
                }
                if (dimensions.isEmpty()) dimensions.add("");
            }
            if (error < bestError) {
                chosen = candidate;
                bestError = error;
            }
            if (error == 0) return beginReading();
            if (candidate.size < observed.size()) low = value;
            else high = value;
            return next();
        }

        private boolean next() {
            if (++probes >= MAX_PROBES) return beginReading();
            sampled.add(value);
            while (axis < dimensions.size()) {
                String key = dimensions.get(axis);
                int cap = key.isEmpty() ? ProjectorPlan.MAX_MASTER : ProjectorPlan.MAX_CHANNEL_VALUE;
                int next = high == 0 ? Math.min(cap, low * 2) : (low + high) / 2;
                if (next > low && sampled.add(next)) {
                    value = next;
                    ProjectorPlan proposal = plan.copy();
                    proposal.channels.putAll(chosen.settings.channels());
                    proposal.master = chosen.settings.master();
                    if (key.isEmpty()) proposal.master = value;
                    else proposal.setChannel(key, value);
                    trial = new ProjectorSimulation(proposal.settings(), 4096);
                    candidate = null;
                    return false;
                }
                axis++;
                sampled.clear();
                low = 1;
                high = 0;
            }
            return beginReading();
        }

        private boolean beginReading() {
            observed = null;
            trial = null;
            candidate = null;
            plan.master = chosen.settings.master();
            plan.channels.putAll(chosen.settings.channels());
            report = new ProjectorSiteSurvey(world, plan.x, plan.y, plan.z, plan, ignored -> chosen);
            return false;
        }

        private boolean applyReading() {
            report.tick(world);
            if (report.status() == ProjectorSiteSurvey.Status.SCANNING
                || report.status() == ProjectorSiteSurvey.Status.WAITING) return false;
            ProjectorPlan result = report.lock();
            if (result == null || !valid()) return failed();
            boolean infusion = ProjectorMachines.isInfusion(result.machine);
            boolean alveary = ProjectorMachines.isAlveary(result.machine);
            if ((infusion || alveary) && report.unresolved() > 0) return failed();
            ProjectorPlan previous = ProjectorPlan.read(tool);
            result.display = previous.display;
            result.buildStyle = previous.buildStyle;
            result.write(tool);
            WirelessCardInventory.sync(player, tool);
            if (alveary) {
                // #tr gtneverreset.projector.survey.alveary
                // # Aligned to the center of the alveary. Copied its components and roof.
                // # zh_CN 已对齐蜂箱组中心，读入组件和屋顶布局。
                player.addChatMessage(new ChatComponentTranslation("gtneverreset.projector.survey.alveary"));
                return true;
            }
            if (infusion) {
                // #tr gtneverreset.projector.survey.infusion
                // # Aligned to the altar with %s outer pedestals and %s candles.
                // # zh_CN 已对齐注魔祭坛，外围基座 %s 个，蜡烛 %s 根。
                player.addChatMessage(
                    new ChatComponentTranslation(
                        "gtneverreset.projector.survey.infusion",
                        ProjectorInfusion.pedestals(result.settings()),
                        ProjectorInfusion.candles(result.settings())));
                return true;
            }
            // #tr gtneverreset.projector.survey.locked
            // # Aligned to the controller. Read %s hatch positions.
            // # zh_CN 已对齐控制器，识别到 %s 个仓位。
            // #tr gtneverreset.projector.survey.review
            // # Aligned to the controller with %s hatch positions. Check dimensions and tiers before building.
            // # zh_CN 已对齐控制器，识别到 %s 个仓位。尺寸或等级存在不确定项，请在搭建前复核。
            boolean exact = bestError == 0 && report.ready() && report.unresolved() == 0;
            player.addChatMessage(
                new ChatComponentTranslation(
                    exact ? "gtneverreset.projector.survey.locked" : "gtneverreset.projector.survey.review",
                    report.hatches()));
            return true;
        }

        private boolean failed() {
            // #tr gtneverreset.projector.survey.failed
            // # Scan stopped. The projector design was left unchanged.
            // # zh_CN 扫描已中止，原投影方案未变。
            player.addChatMessage(new ChatComponentTranslation("gtneverreset.projector.survey.failed"));
            return true;
        }
    }
}
