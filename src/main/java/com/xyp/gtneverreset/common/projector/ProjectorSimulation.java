package com.xyp.gtneverreset.common.projector;

import java.io.IOException;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.structurelib.StructureEvent.StructureElementVisitedEvent;
import com.gtnewhorizon.structurelib.StructureLibAPI;
import com.gtnewhorizon.structurelib.alignment.IAlignment;
import com.gtnewhorizon.structurelib.alignment.constructable.ChannelDataAccessor;
import com.gtnewhorizon.structurelib.alignment.constructable.IConstructable;
import com.gtnewhorizon.structurelib.alignment.constructable.IMultiblockInfoContainer;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.gtnewhorizon.structurelib.structure.IChannelDefinition;
import com.gtnewhorizon.structurelib.structure.IStructureElement;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.mojang.authlib.GameProfile;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.projector.ProjectorStructure.Choice;
import com.xyp.gtneverreset.common.projector.ProjectorStructure.HatchSlot;
import com.xyp.gtneverreset.common.projector.ProjectorStructure.Material;
import com.xyp.gtneverreset.common.wireless.WirelessControllerContext;
import com.xyp.gtneverreset.compat.bloodmagic.BloodRitualAdapter;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import gregtech.GTMod;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.structure.error.PositionedStructureError;
import gregtech.api.structure.error.StructureError;
import gregtech.common.misc.GTStructureChannels;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;

public class ProjectorSimulation {

    public static final int CONTROLLER_X = 0, CONTROLLER_Y = 128, CONTROLLER_Z = 0, MAX_ROUNDS = 24_000,
        STABLE_ROUNDS = 3, MAX_BLOCKS = 4_000_000, CLIENT_BUDGET = 65_536;
    public static final String CHANNEL_TAG = "channels";
    private static final GameProfile PROFILE = new GameProfile(
        UUID.nameUUIDFromBytes("gtneverreset_projector_simulation".getBytes()),
        "[GTNR Projector]");

    public enum Stage {
        SETUP,
        BUILD,
        FINISH,
        COLLECT,
        DONE
    }

    public final ProjectorPlan.Settings settings;
    IStructureElement<Object> elevatorModuleSlot;
    public ExtendedFacing canonical = ExtendedFacing.DEFAULT;
    public ProjectorSimulationWorld world;
    public final List<HatchSlot> hatchSlots = new ArrayList<>();
    public final List<Choice> choices = new ArrayList<>();
    public final LongArrayList emptyCells = new LongArrayList();
    public final List<ProjectorStructure.Fault> faults = new ArrayList<>();
    public final List<String> errors = new ArrayList<>();
    public boolean formed, checked;
    public List<Material> materials = new ArrayList<>();
    public final List<String> channels = new ArrayList<>();
    public String limit = "";
    public String failure = "";
    public int rounds;
    public long nanos;
    public final int[] bounds = new int[6];
    public Actor actor;
    public IMetaTileEntity machine;
    public ItemStack trigger;
    public ProjectorItemSource source;
    public final Long2ObjectOpenHashMap<IStructureElement<Object>> elements = new Long2ObjectOpenHashMap<>();
    public final Map<IStructureElement<Object>, Integer> slotOfElement = new IdentityHashMap<>();
    public final Map<IStructureElement<Object>, Integer> choiceOfElement = new IdentityHashMap<>();
    private final int elementBudget;
    private final int[] offset = new int[3];
    private final Set<String> queried = new LinkedHashSet<>();
    private final Set<Class<?>> failedProbeTypes = new java.util.HashSet<>();
    private int stableRounds;
    private Stage stage = Stage.SETUP;
    private IGregTechTileEntity base;
    private TileEntity anchor;
    private IConstructable recipe;
    private int height, heightAttempts;
    private ProjectorPlanApplier collector;
    private ISurvivalBuildEnvironment environment;
    private ProjectorStructure result;

    public ProjectorSimulation(ProjectorPlan.Settings settings, int elementBudget) {
        this.settings = settings;
        // Start the tower low enough for its 183 blocks above the controller on the first pass.
        height = settings.machine() == GTNRMachineID.RoadOfHeaven.id ? 64 : CONTROLLER_Y;
        this.elementBudget = elementBudget;
    }

    public static ProjectorStructure run(ProjectorPlan.Settings settings) {
        ProjectorSimulation simulation = new ProjectorSimulation(settings, Integer.MAX_VALUE);
        while (!simulation.step(Long.MAX_VALUE / 4)) {}
        return simulation.result();
    }

    public ProjectorStructure result() {
        return result;
    }

    public boolean step(long budgetNanos) {
        long start = System.nanoTime();
        long deadline = start + budgetNanos;
        var updateManager = GTMod.proxy.getRunnableUpdateManager();
        boolean updates = updateManager.isCurrentThreadEnabled();
        if (updates) updateManager.setCurrentThreadEnabled(false);
        try {
            do {
                switch (stage) {
                    case SETUP -> setup();
                    case BUILD -> buildRound();
                    case FINISH -> finish();
                    case COLLECT -> {
                        if (collector.advance(deadline)) {
                            result = collector.result();
                            stage = Stage.DONE;
                        }
                    }
                    default -> {}
                }
            } while (stage != Stage.DONE && System.nanoTime() < deadline);
        } catch (RuntimeException | LinkageError e) {
            fail(e);
        } finally {
            if (updates) updateManager.setCurrentThreadEnabled(true);
            nanos += System.nanoTime() - start;
            if (result != null) result.nanos = nanos;
        }
        return stage == Stage.DONE;
    }

    private void fail(Throwable error) {
        if (world != null) world.traversal = null;
        failure = error.getClass()
            .getSimpleName() + ": "
            + error.getMessage();
        GTNeverReset.LOG.warn("Projector simulation of machine {} failed", settings.machine(), error);
        try {
            result = new ProjectorPlanApplier(this).collect();
        } catch (RuntimeException | LinkageError again) {
            result = new ProjectorStructure(this, 0);
        }
        stage = Stage.DONE;
    }

    private void setup() {
        if (ProjectorMachines.isAlveary(settings.machine())) {
            ProjectorAlveary.prepare(this);
            stage = Stage.FINISH;
            return;
        }
        world = new ProjectorSimulationWorld();
        world.controllerHeight = height;
        canonical = ProjectorOrientation.canonical(ProjectorMachines.validFacings(settings.machine()));
        var ritual = ProjectorMachines.ritual(settings.machine());
        if (ritual != null) {
            prepareRitual(ritual);
            return;
        }
        world.traversal = new ProjectorTraversal(this);
        actor = new Actor(world);
        ItemStack controller = ProjectorMachines.stackOf(settings.machine());
        if (controller != null) place(controller, CONTROLLER_X, height, CONTROLLER_Z);
        anchor = world.getTileEntity(CONTROLLER_X, height, CONTROLLER_Z);
        if (anchor instanceof IGregTechTileEntity tile && tile.getMetaTileID() == settings.machine()) {
            base = tile;
            machine = base.getMetaTileEntity();
            if (machine instanceof IConstructable gt) recipe = gt;
            base.setFrontFacing(canonical.getDirection());
            if (machine instanceof IAlignment alignment) alignment.setExtendedFacing(canonical);
        } else if (anchor != null && ProjectorMachines.controllerAt(anchor) == settings.machine()) {
            if (ProjectorMachines.isInfusion(settings.machine())) {
                ProjectorInfusion.prepare(this);
                stage = Stage.FINISH;
                return;
            }
            IMultiblockInfoContainer<TileEntity> definition = IMultiblockInfoContainer.get(anchor.getClass());
            if (definition != null && ProjectorMachines.orient(anchor, canonical))
                recipe = definition.toConstructable(anchor, canonical);
        }
        if (recipe == null) {
            // #tr gtneverreset.projector.failure.no_controller
            // # the controller could not be placed
            // # zh_CN 控制器放不下去
            failure = "gtneverreset.projector.failure.no_controller";
            stage = Stage.FINISH;
            return;
        }
        trigger = new ItemStack(StructureLibAPI.getDefaultHologramItem(), settings.master());
        trigger.setTagCompound(new NBTTagCompound());
        trigger.getTagCompound()
            .setTag(CHANNEL_TAG, new ProjectorChannelTrace(queried));
        for (Map.Entry<String, Integer> channel : settings.channels()
            .entrySet()) {
            if (channel.getValue() >= 1)
                ChannelDataAccessor.setChannelData(trigger, channel.getKey(), channel.getValue());
        }
        ChannelDataAccessor.setChannelData(trigger, GTStructureChannels.HATCH.get(), 1);
        queried.clear();
        source = new ProjectorItemSource();
        environment = ISurvivalBuildEnvironment.create(source, actor);
        world.consumeChanged();
        stage = Stage.BUILD;
    }

    private void prepareRitual(BloodRitualAdapter.Ritual ritual) {
        // Only the local registry defines the structure. The named catalog icon is never placed or charged.
        world.setBlock(CONTROLLER_X, height, CONTROLLER_Z, BloodRitualAdapter.master(), 0, 2);
        for (var stone : ritual.stones()) {
            world.setBlock(
                CONTROLLER_X + stone.x(),
                height + stone.y(),
                CONTROLLER_Z + stone.z(),
                BloodRitualAdapter.stone(),
                stone.meta(),
                2);
        }
        if (world.outOfHeight && shiftOrigin()) return;
        checked = true;
        formed = ritual.formsFacingNorth(world, CONTROLLER_X, height, CONTROLLER_Z);
        if (!formed || world.positions.size() != ritual.stones()
            .size() + 1) throw new IllegalStateException("Incomplete ritual layout " + ritual.key());
        stage = Stage.FINISH;
    }

    private void buildRound() {
        int placedBefore = world.placed;
        boolean instrument = !StructureLibAPI.isInstrumentEnabled();
        if (instrument) StructureLibAPI.enableInstrument(this);
        try {
            world.traversal.beginRound();
            if (recipe instanceof ISurvivalConstructable survival) {
                survival.survivalConstruct(trigger, elementBudget, environment);
            } else {
                recipe.construct(trigger, false);
            }
        } finally {
            if (instrument) StructureLibAPI.disableInstrument();
        }
        rounds++;
        // Blocks that break themselves after placement (portals without a frame) would otherwise loop forever.
        stableRounds = world.placed == placedBefore ? stableRounds + 1 : 0;
        boolean building = recipe instanceof ISurvivalConstructable && world.consumeChanged()
            && stableRounds < STABLE_ROUNDS;
        if (!building && stableRounds < STABLE_ROUNDS && world.traversal.needsVerification()) building = true;
        if (world.outOfHeight && shiftOrigin()) return;
        if (world.outOfHeight) limit = "height";
        else if (world.hitCapacity || elements.size() > MAX_BLOCKS) limit = "size";
        else if (building && rounds >= MAX_ROUNDS) limit = "rounds";
        if (!building || !limit.isEmpty()) stage = Stage.FINISH;
    }

    Object context() {
        return machine != null ? machine : anchor;
    }

    IChannelDefinition channelDefinition(String channel) {
        var definition = recipe.getStructureDefinition();
        return definition == null ? null : definition.getChannelDefinition(channel);
    }

    private boolean shiftOrigin() {
        // Retry in a fresh scratch world. A builder may stop as soon as its first layer is out of bounds.
        if (++heightAttempts > 3 || world.highest - world.lowest >= 256) return false;
        int dy = world.lowest < 0 ? -world.lowest : 255 - world.highest;
        if (dy == 0 || height + dy < 0 || height + dy > 255) return false;
        height += dy;
        elements.clear();
        queried.clear();
        recipe = null;
        machine = null;
        base = null;
        stableRounds = 0;
        stage = Stage.SETUP;
        return true;
    }

    private void finish() {
        world.traversal = null;
        ProjectorPlanApplier applier = new ProjectorPlanApplier(this);
        if (recipe != null) {
            for (String channel : queried) {
                if (!channel.equals(GTStructureChannels.HATCH.get())
                    && !channel.equals(StructureLibAPI.CHANNEL_SHOW_ERROR)) channels.add(channel);
            }
            if (machine != null) {
                ProjectorHatchProbe hatches = new ProjectorHatchProbe(this);
                hatches.findSlots();
                hatches.fillHatchOnlySpots();
                hatches.replaceHatchesWithCasings();
            }
            new ProjectorChoiceProbe(this).findChoices();
            applier.applyChoices();
            applier.applyOverrides();
            applier.applyCellChoices();
            checkStructure();
            if (machine == null) ProjectorControllers.normalize(world, anchor);
        }
        collector = applier;
        stage = Stage.COLLECT;
    }

    private void checkStructure() {
        if (!(machine instanceof MTEMultiBlockBase multiblock)) return;
        List<StructureError> found = new ArrayList<>();
        multiblock.clearHatches();
        multiblock.checkMachine(base, multiblock.mInventory[1], found);
        checked = true;
        formed = found.isEmpty();
        for (StructureError error : found) {
            String line;
            try {
                line = describe(error.getDisplayString());
            } catch (RuntimeException | LinkageError e) {
                line = error.getId()
                    .name();
            }
            if (!errors.contains(line)) errors.add(line);
            if (faults.size() < ProjectorStructure.MAX_FAULTS) faults.add(locate(error, line));
        }
        if (settings.overrides()
            .isEmpty()) return;
        // Tiered machines give their hatches the casing texture of the chosen tier only in their full check.
        try {
            multiblock.checkStructure(true, base);
        } catch (RuntimeException e) {
            GTNeverReset.LOG.debug("Projector structure check of {} failed to finish", multiblock, e);
        }
    }

    public Choice choiceFor(IStructureElement<Object> element) {
        Integer index = choiceOfElement.get(element);
        Choice choice = index == null ? null : choices.get(index);
        return choice == null || choice.channel() != null ? null : choice;
    }

    private static String describe(String text) {
        String plain = EnumChatFormatting.getTextWithoutFormattingCodes(text);
        // Some GT packs only translate the hatch name in the generic missing-hatch message.
        if (plain == null || !plain.startsWith("Missing ")) return text;
        String name = plain.substring("Missing ".length());
        if (name.equals("Input")) {
            // #tr gtneverreset.projector.gui.needs_input
            // # Missing input bus or hatch
            // # zh_CN 缺少输入总线或输入仓
            return StatCollector.translateToLocal("gtneverreset.projector.gui.needs_input");
        }
        if (name.equals("Output")) {
            // #tr gtneverreset.projector.gui.needs_output
            // # Missing output bus or hatch
            // # zh_CN 缺少输出总线或输出仓
            return StatCollector.translateToLocal("gtneverreset.projector.gui.needs_output");
        }
        // #tr gtneverreset.projector.gui.needs
        // # Missing %s
        // # zh_CN 缺少%s
        return StatCollector.translateToLocalFormatted("gtneverreset.projector.gui.needs", name);
    }

    private ProjectorStructure.Fault locate(StructureError error, String message) {
        if (error instanceof PositionedStructureError) {
            // The GT5 positioned error payload starts with three world coordinates.
            PacketBuffer data = new PacketBuffer(Unpooled.buffer());
            try {
                error.serialize(data);
                int[] local = new int[3];
                relative(data.readInt(), data.readInt(), data.readInt(), local);
                return new ProjectorStructure.Fault(message, local[0], local[1], local[2], true);
            } catch (IOException | RuntimeException ex) {
                GTNeverReset.LOG.debug("could not locate structure fault", ex);
            } finally {
                data.release();
            }
        }
        return new ProjectorStructure.Fault(message, 0, 0, 0, false);
    }

    public void relative(int x, int y, int z, int[] out) {
        offset[0] = x - CONTROLLER_X;
        offset[1] = y - height;
        offset[2] = z - CONTROLLER_Z;
        canonical.getOffsetABC(offset, out);
    }

    public ItemStack itemOf(Block block, int meta, int x, int y, int z) {
        // Block.getPickBlock calls the client-only getItem, so both sides use the block item instead.
        Item item = Item.getItemFromBlock(block);
        if (item == null) return null;
        return new ItemStack(item, 1, ProjectorStructure.damageOf(world, block, meta, x, y, z));
    }

    public void placeMachine(int id, int x, int y, int z) {
        ItemStack stack = ProjectorMachines.stackOf(id);
        if (stack == null || !place(stack, x, y, z)) return;
        if (world.getTileEntity(x, y, z) instanceof IGregTechTileEntity tile) tile.setFrontFacing(outward(x, y, z));
    }

    public boolean place(ItemStack stack, int x, int y, int z) {
        if (!(stack.getItem() instanceof ItemBlock itemBlock)) return false;
        return itemBlock.placeBlockAt(
            stack.copy(),
            actor,
            world,
            x,
            y,
            z,
            ForgeDirection.UP.ordinal(),
            0.5f,
            0.5f,
            0.5f,
            itemBlock.getMetadata(stack.getItemDamage()));
    }

    ForgeDirection outward(int x, int y, int z) {
        if (elevatorModuleSlot != null && elements.get(ProjectorPlan.pack(x, y, z)) == elevatorModuleSlot) {
            // Each socket faces away from the second column of its 1 x 5 x 2 module.
            var casing = elements.get(ProjectorPlan.pack(x, y - 1, z));
            for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
                if (side.offsetY == 0 && casing != null
                    && elements.get(ProjectorPlan.pack(x - side.offsetX, y, z - side.offsetZ)) == casing) return side;
            }
        }
        ForgeDirection vertical = ForgeDirection.UNKNOWN;
        for (ForgeDirection direction : ForgeDirection.VALID_DIRECTIONS) {
            int nx = x + direction.offsetX, ny = y + direction.offsetY, nz = z + direction.offsetZ;
            if (!world.isAirBlock(nx, ny, nz) || elements.containsKey(ProjectorPlan.pack(nx, ny, nz))) continue;
            if (direction.offsetY == 0) return direction;
            if (vertical == ForgeDirection.UNKNOWN) vertical = direction;
        }
        return vertical == ForgeDirection.UNKNOWN ? canonical.getDirection() : vertical;
    }

    public boolean checks(IStructureElement<Object> element, int x, int y, int z) {
        if (y < 0 || y >= world.getHeight()) return false;
        Object owner = context();
        if (owner == null || owner instanceof TileEntity tile && tile.isInvalid()) return false;
        try {
            return element.check(owner, world, x, y, z);
        } catch (RuntimeException e) {
            if (failedProbeTypes.add(element.getClass())) {
                GTNeverReset.LOG.debug(
                    "Ignoring unsupported {} probe on projector machine {} at {}, {}, {}",
                    element.getClass()
                        .getName(),
                    settings.machine(),
                    x,
                    y,
                    z,
                    e);
            }
            return false;
        }
    }

    public static class Actor extends EntityPlayer {

        public Actor(World world) {
            super(world, PROFILE);
        }

        @Override
        public void addChatMessage(IChatComponent message) {}

        @Override
        public void addChatComponentMessage(IChatComponent message) {}

        @Override
        public boolean canCommandSenderUseCommand(int level, String command) {
            return false;
        }

        @Override
        public ChunkCoordinates getPlayerCoordinates() {
            return new ChunkCoordinates(0, 0, 0);
        }
    }

    public static final class Visits {

        @SubscribeEvent
        public void visited(StructureElementVisitedEvent event) {
            if (event.getInstrumentIdentifier() instanceof ProjectorStructureCapture capture) {
                capture.visit(event);
                return;
            }
            if (!(event.getInstrumentIdentifier() instanceof ProjectorSimulation simulation)
                || event.getWorld() != simulation.world
                || simulation.machine != null && WirelessControllerContext.current() == simulation.machine) return;
            @SuppressWarnings("unchecked")
            IStructureElement<Object> element = (IStructureElement<Object>) event.getElement();
            simulation.elements.put(ProjectorPlan.pack(event.getX(), event.getY(), event.getZ()), element);
        }

    }
}
