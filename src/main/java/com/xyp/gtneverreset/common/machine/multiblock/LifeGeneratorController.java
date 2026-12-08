package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlock;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofChain;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.transpose;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.Maintenance;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTUtility.validMTEList;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.structurelib.alignment.IAlignmentLimits;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.api.machine.MultiblockTooltipSource;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityLifeGeneratorCell;
import com.xyp.gtneverreset.common.gui.modularui.multiblock.LifeGeneratorGui;
import com.xyp.gtneverreset.common.machine.tooltip.AutoMultiblockTooltipBuilder;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;
import com.xyp.gtneverreset.compat.botania.LifeGeneratorFlowers;
import com.xyp.gtneverreset.loader.BlockLoader;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.HatchElement;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase;
import gregtech.api.metatileentity.implementations.MTEHatchInputBus;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.render.TextureFactory;
import gregtech.api.structure.error.ErrorType;
import gregtech.api.structure.error.StructureError;
import gregtech.api.structure.error.StructureErrorRegistry;
import gregtech.api.structure.error.StructureErrors;
import gregtech.api.util.MultiblockTooltipBuilder;
import gregtech.common.blocks.ItemMachines;
import gregtech.common.gui.modularui.multiblock.base.MTEMultiBlockBaseGui;
import gregtech.common.misc.WirelessNetworkManager;
import gregtech.common.tileentities.machines.MTEHatchCraftingInputME;
import gregtech.common.tileentities.machines.MTEHatchInputBusME;

@IMetaTileEntity.SkipGenerateDescription
public class LifeGeneratorController extends MTEExtendedPowerMultiBlockBase<LifeGeneratorController>
    implements ISurvivalConstructable, MultiblockTooltipSource {

    private static final String PIECE = "main";
    private static final String NBT_STATE = "lifeGenerator";
    private static final int MODE_INPUT = 0;
    private static final int MODE_RUN = 1;
    private static final int MODE_OUTPUT = 2;
    private static final int HORIZONTAL_OFFSET = 13, VERTICAL_OFFSET = 1, DEPTH_OFFSET = 13;
    private static final int STEP_TICKS = 10;
    private static final IIconContainer FLOWER_FRONT = new FlowerFront();

    private final BitSet seedPattern = new BitSet(LifeGeneratorBoard.AREA);
    private int[] ages = new int[LifeGeneratorBoard.AREA];
    private int roundTier = -1;
    private int legacyReturnTier = -1;
    private int generation;
    private int stepTicks;
    private int invested;
    private int pendingReturn;
    private boolean returnsFlowers;
    private long round;
    private long pendingEnergy;
    private long lastRatedPower;
    private long lastSettledEnergy;
    private int lastSettledGeneration;
    private UUID pendingOwner;
    private boolean runningEnabled;
    private boolean cancelRequested;
    private LifeGeneratorLineage lineage = LifeGeneratorLineage.EMPTY;

    private final boolean[] blocked = new boolean[LifeGeneratorBoard.AREA];
    private int perimeterTier = -1;
    private int[] next = new int[LifeGeneratorBoard.AREA];
    private LifeGeneratorFrame seedFrame = LifeGeneratorFrame.EMPTY;
    private LifeGeneratorFrame liveFrame = LifeGeneratorFrame.EMPTY;
    private IStructureDefinition<LifeGeneratorController> structureDefinition;
    private Status status = Status.READY;

    public LifeGeneratorController(int id, String name, String regionalName) {
        super(id, name, regionalName);
        Arrays.fill(ages, LifeGeneratorBoard.DEAD);
    }

    private LifeGeneratorController(String name) {
        super(name);
        Arrays.fill(ages, LifeGeneratorBoard.DEAD);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new LifeGeneratorController(mName);
    }

    @Override
    public void onPostTick(IGregTechTileEntity tile, long tick) {
        if (tile.isServerSide() && cancelRequested && arenaLoaded(tile)) completeCancellation(tile);
        super.onPostTick(tile, tick);
    }

    @Override
    public void onRemoval() {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (tile != null && tile.isServerSide()) {
            if (cancelRequested) pendingReturn += invested;
            if (round != 0) finishRound(tile);
            returnAtController(tile);
            flushEnergy(tile);
        }
        super.onRemoval();
    }

    @Override
    protected IAlignmentLimits getInitialAlignmentLimits() {
        return (direction, rotation, flip) -> direction.offsetY == 0 && rotation.isNotRotated() && flip.isNotFlipped();
    }

    @Override
    public IStructureDefinition<LifeGeneratorController> getStructureDefinition() {
        if (structureDefinition == null) {
            structureDefinition = StructureDefinition.<LifeGeneratorController>builder()
                .addShape(PIECE, transpose(MultiblockStructureLoader.load("life_generator")))
                .addElement('A', LifeGeneratorCasing.element())
                .addElement('S', ofChain(ofBlock(Blocks.dirt, 0), ofBlock(Blocks.grass, 0)))
                .addElement(
                    'B',
                    buildHatchAdder(LifeGeneratorController.class).atLeast(InputBus, OutputBus, Maintenance)
                        .hatchItemFilterAnd((machine, trigger) -> stack -> {
                            IMetaTileEntity part = ItemMachines.getMetaTileEntity(stack);
                            return !(part instanceof MTEHatchInputBus bus) || isPhysicalBus(bus);
                        })
                        .adder(
                            (machine, tile,
                                texture) -> (tile.getMetaTileEntity() instanceof MTEHatchInputBus bus
                                    && isPhysicalBus(bus)
                                    && machine.addInputBusToMachineList(tile, texture))
                                    || machine.addOutputBusToMachineList(tile, texture)
                                    || machine.addMaintenanceToMachineList(tile, texture))
                        .casingIndex(LifeGeneratorCasing.textureId(-1))
                        .hint(1)
                        .buildAndChain(LifeGeneratorCasing.element()))
                .build();
        }
        return structureDefinition;
    }

    @Override
    public void construct(ItemStack stack, boolean hintsOnly) {
        buildPiece(PIECE, stack, hintsOnly, HORIZONTAL_OFFSET, VERTICAL_OFFSET, DEPTH_OFFSET);
    }

    @Override
    public int survivalConstruct(ItemStack stack, int budget, ISurvivalBuildEnvironment env) {
        if (mMachine) return -1;
        return survivalBuildPiece(
            PIECE,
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
        perimeterTier = -1;
        if (!checkPiece(PIECE, HORIZONTAL_OFFSET, VERTICAL_OFFSET, DEPTH_OFFSET, errors)) {
            perimeterTier = -1;
            return;
        }
        collectTooltipStructureRequirements(errors);
        if (perimeterTier < 0) errors.add(StructureErrorRegistry.UNKNOWN_STRUCTURE_ERROR);
        if (!errors.isEmpty()) {
            perimeterTier = -1;
            return;
        }
        int texture = getPerimeterTextureId();
        for (var hatch : mInputBusses) hatch.updateTexture(texture);
        for (var hatch : mOutputBusses) hatch.updateTexture(texture);
        for (var hatch : mMaintenanceHatches) hatch.updateTexture(texture);
    }

    @Override
    public void collectTooltipStructureRequirements(List<StructureError> errors) {
        requireHatch(errors, InputBus, mInputBusses.size());
        requireHatch(errors, OutputBus, mOutputBusses.size());
        if (shouldCheckMaintenance()) requireHatch(errors, Maintenance, mMaintenanceHatches.size());
    }

    private void requireHatch(List<StructureError> errors, HatchElement hatch, int count) {
        if (!StructureTooltipHooks.onCheckHatches(this, 1, Integer.MAX_VALUE, hatch) && count == 0)
            errors.add(StructureErrors.hatchCount(ErrorType.TOO_FEW, hatch, 0, 1));
    }

    void setPerimeterTier(int tier) {
        perimeterTier = tier;
    }

    @Override
    public RecipeMap<?> getRecipeMap() {
        return null;
    }

    @Override
    protected void runMachine(IGregTechTileEntity tile, long tick) {
        mProgresstime = 0;
        mMaxProgresstime = 0;
        flushEnergy(tile);
        if (pendingReturn > 0 && tick % STEP_TICKS == 0) flushReturns(tile);
        if (machineMode != MODE_RUN || cancelRequested
            || pendingEnergy > 0
            || pendingReturn > 0
            || !runningEnabled
            || !tile.isAllowedToWork()
            || !LifeGeneratorFlowers.isAvailable()) return;
        if (seedPattern.isEmpty() || !arenaLoaded(tile)) return;

        if (round == 0) {
            if (tick % STEP_TICKS == 0 || status == Status.SETTLED) beginRound(tile);
        } else {
            if (roundTier != perimeterTier) return;
            if (++stepTicks == STEP_TICKS) {
                stepTicks = 0;
                advanceRound(tile);
            }
            tile.markDirty();
        }
        if (round != 0) {
            mProgresstime = stepTicks;
            mMaxProgresstime = STEP_TICKS;
        }
    }

    public void activateMode(EntityPlayer player, boolean enabled) {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (tile == null || !tile.isServerSide()) return;
        if (machineMode == MODE_RUN) {
            setRunningEnabled(enabled);
        } else if (enabled && machineMode == MODE_INPUT) {
            capturePattern(player);
        } else if (enabled && machineMode == MODE_OUTPUT) {
            abortRound();
        }
    }

    private void capturePattern(EntityPlayer player) {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (tile == null || !tile.isServerSide()
            || !mMachine
            || !arenaLoaded(tile)
            || !LifeGeneratorFlowers.isAvailable()
            || !(player instanceof EntityPlayerMP serverPlayer)
            || player.worldObj != tile.getWorld()) return;
        if (runningEnabled || round != 0 || pendingReturn > 0 || pendingEnergy > 0) {
            status = Status.BUSY;
            return;
        }

        World world = tile.getWorld();
        int y = tile.getYCoord();
        BitSet capture = new BitSet(LifeGeneratorBoard.AREA);
        for (int cell = 0; cell < LifeGeneratorBoard.AREA; cell++) {
            if (cell == LifeGeneratorBoard.CENTER) continue;
            if (LifeGeneratorFlowers.isPlanted(world, worldX(tile, cell), y, worldZ(tile, cell))) capture.set(cell);
        }
        if (capture.isEmpty()) {
            status = Status.EMPTY;
            return;
        }
        for (int cell = capture.nextSetBit(0); cell >= 0; cell = capture.nextSetBit(cell + 1)) {
            int x = worldX(tile, cell);
            int z = worldZ(tile, cell);
            if (!world.canMineBlock(player, x, y, z)
                || !player.canPlayerEdit(x, y, z, ForgeDirection.UP.ordinal(), player.getCurrentEquippedItem())
                || ForgeHooks
                    .onBlockBreakEvent(world, serverPlayer.theItemInWorldManager.getGameType(), serverPlayer, x, y, z)
                    .isCanceled()) {
                status = Status.DENIED;
                return;
            }
        }

        seedPattern.clear();
        returnsFlowers = true;
        for (int cell = capture.nextSetBit(0); cell >= 0; cell = capture.nextSetBit(cell + 1)) {
            int x = worldX(tile, cell);
            int z = worldZ(tile, cell);
            if (LifeGeneratorFlowers.isPlanted(world, x, y, z) && world.setBlockToAir(x, y, z)) {
                seedPattern.set(cell);
                pendingReturn++;
            }
        }
        seedFrame = LifeGeneratorFrame.seed(seedPattern);
        status = seedPattern.isEmpty() ? Status.EMPTY : Status.CAPTURED;
        generation = 0;
        flushReturns(tile);
        tile.markDirty();
    }

    private void setRunningEnabled(boolean enabled) {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (tile == null || !tile.isServerSide() || cancelRequested) return;
        if (enabled && (seedPattern.isEmpty() || !LifeGeneratorFlowers.isAvailable())) {
            status = Status.EMPTY;
            return;
        }
        runningEnabled = enabled;
        if (enabled) tile.enableWorking();
        else tile.disableWorking();
        status = enabled ? Status.READY : Status.PAUSED;
        tile.markDirty();
    }

    private void abortRound() {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (tile == null || !tile.isServerSide()) return;
        runningEnabled = false;
        tile.disableWorking();
        if (round != 0) {
            cancelRequested = true;
            if (arenaLoaded(tile)) completeCancellation(tile);
        }
        if (mMachine && pendingReturn > 0) flushReturns(tile);
        tile.markDirty();
    }

    private void beginRound(IGregTechTileEntity tile) {
        if (perimeterTier < 0) return;
        World world = tile.getWorld();
        int y = tile.getYCoord();
        for (int cell = seedPattern.nextSetBit(0); cell >= 0; cell = seedPattern.nextSetBit(cell + 1)) {
            if (!world.isAirBlock(worldX(tile, cell), y, worldZ(tile, cell))) {
                status = Status.BLOCKED;
                return;
            }
        }
        UUID owner = tile.getOwnerUuid();
        if (owner == null) {
            status = Status.WIRELESS;
            return;
        }
        int count = getSeedCount();
        returnsFlowers = false;
        invested = consumeSeeds(count);
        if (invested != count) {
            pendingReturn += invested;
            invested = 0;
            status = Status.INPUT;
            tile.markDirty();
            return;
        }
        round = world.rand.nextLong();
        if (round == 0) round = 1;
        roundTier = perimeterTier;
        pendingOwner = owner;
        generation = 0;
        stepTicks = 0;
        for (int cell = seedPattern.nextSetBit(0); cell >= 0; cell = seedPattern.nextSetBit(cell + 1)) {
            if (!placeCell(tile, cell)) {
                runningEnabled = false;
                completeCancellation(tile);
                status = Status.BLOCKED;
                return;
            }
            ages[cell] = 0;
        }
        liveFrame = seedFrame;
        lineage = LifeGeneratorLineage.EMPTY.append(liveFrame);
        status = Status.ACTIVE;
        tile.markDirty();
    }

    private void advanceRound(IGregTechTileEntity tile) {
        World world = tile.getWorld();
        int y = tile.getYCoord();
        for (int cell = 0; cell < LifeGeneratorBoard.AREA; cell++) {
            int x = worldX(tile, cell);
            int z = worldZ(tile, cell);
            boolean owned = hasCell(tile, x, z);
            boolean culledSeed = owned && generation == 0 && LifeGeneratorBoard.isSettlementCell(cell);
            if (owned && (ages[cell] == LifeGeneratorBoard.DEAD || culledSeed)) {
                world.setBlockToAir(x, y, z);
                owned = false;
            }
            if (!owned) ages[cell] = LifeGeneratorBoard.DEAD;
            blocked[cell] = culledSeed || cell == LifeGeneratorBoard.CENTER || !owned && !world.isAirBlock(x, y, z);
        }
        byte[] parents = new byte[LifeGeneratorBoard.AREA];
        byte[] oldest = new byte[LifeGeneratorBoard.AREA];
        LifeGeneratorBoard.evolve(ages, blocked, next, parents, oldest);
        for (int cell = 0; cell < LifeGeneratorBoard.AREA; cell++) {
            if (ages[cell] != LifeGeneratorBoard.DEAD && next[cell] == LifeGeneratorBoard.DEAD) removeCell(tile, cell);
        }
        boolean living = false;
        for (int cell = 0; cell < LifeGeneratorBoard.AREA; cell++) {
            if (next[cell] == LifeGeneratorBoard.DEAD) continue;
            if (ages[cell] == LifeGeneratorBoard.DEAD && !placeCell(tile, cell)) {
                next[cell] = LifeGeneratorBoard.DEAD;
                parents[cell] = 0;
                oldest[cell] = 0;
            }
            living |= next[cell] != LifeGeneratorBoard.DEAD;
        }
        int[] previous = ages;
        ages = next;
        next = previous;
        if (generation < Integer.MAX_VALUE) generation++;
        liveFrame = LifeGeneratorFrame.live(generation, ages, blocked, parents, oldest);
        lineage = lineage.append(liveFrame);

        if (LifeGeneratorBoard.reachesCenter(ages)) {
            int age = LifeGeneratorBoard.settlementAge(ages);
            pendingEnergy = LifeGeneratorBoard.energy(age, GTValues.V[roundTier]);
            lastRatedPower = pendingEnergy / (generation * (long) STEP_TICKS);
            lastSettledEnergy = pendingEnergy;
            lastSettledGeneration = generation;
            finishRound(tile);
            status = Status.SETTLED;
            flushEnergy(tile);
        } else if (!living) {
            finishRound(tile);
            runningEnabled = false;
            status = Status.EXTINCT;
        }
    }

    private void completeCancellation(IGregTechTileEntity tile) {
        pendingReturn += invested;
        finishRound(tile);
        status = Status.STOPPED;
        tile.markDirty();
    }

    private void finishRound(IGregTechTileEntity tile) {
        clearCells(tile);
        Arrays.fill(ages, LifeGeneratorBoard.DEAD);
        round = 0;
        roundTier = -1;
        invested = 0;
        stepTicks = 0;
        cancelRequested = false;
        if (pendingEnergy == 0) pendingOwner = null;
    }

    private boolean placeCell(IGregTechTileEntity tile, int cell) {
        return BlockLoader.lifeGeneratorCell.placeCell(
            tile.getWorld(),
            worldX(tile, cell),
            tile.getYCoord(),
            worldZ(tile, cell),
            tile.getXCoord(),
            tile.getYCoord(),
            tile.getZCoord(),
            round);
    }

    public boolean ownsCell(int x, int y, int z, long roundId) {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (tile == null || round == 0 || roundId != round || y != tile.getYCoord()) return false;
        int localX = x - tile.getXCoord() + LifeGeneratorBoard.RADIUS;
        int localZ = z - tile.getZCoord() + LifeGeneratorBoard.RADIUS;
        return localX >= 0 && localX < LifeGeneratorBoard.SIZE
            && localZ >= 0
            && localZ < LifeGeneratorBoard.SIZE
            && ages[LifeGeneratorBoard.index(localX, localZ)] != LifeGeneratorBoard.DEAD;
    }

    private boolean hasCell(IGregTechTileEntity tile, int x, int z) {
        return tile.getWorld()
            .getTileEntity(x, tile.getYCoord(), z) instanceof TileEntityLifeGeneratorCell cell
            && cell.belongsTo(tile.getXCoord(), tile.getYCoord(), tile.getZCoord(), round);
    }

    private void removeCell(IGregTechTileEntity tile, int cell) {
        int x = worldX(tile, cell);
        int z = worldZ(tile, cell);
        if (tile.getWorld()
            .blockExists(x, tile.getYCoord(), z) && hasCell(tile, x, z))
            tile.getWorld()
                .setBlockToAir(x, tile.getYCoord(), z);
    }

    private void clearCells(IGregTechTileEntity tile) {
        for (int cell = 0; cell < LifeGeneratorBoard.AREA; cell++) {
            if (cell != LifeGeneratorBoard.CENTER) removeCell(tile, cell);
        }
    }

    private int consumeSeeds(int count) {
        List<SeedSlot> slots = new ArrayList<>();
        int remaining = count;
        for (MTEHatchInputBus bus : validMTEList(mInputBusses)) {
            IGregTechTileEntity input = bus.getBaseMetaTileEntity();
            for (int slot = 0; slot < input.getSizeInventory() && remaining > 0; slot++) {
                ItemStack stack = input.getStackInSlot(slot);
                if (!bus.isValidSlot(slot) || !LifeGeneratorFlowers.matchesCell(stack)) continue;
                int amount = Math.min(remaining, stack.stackSize);
                if (amount <= 0) continue;
                slots.add(new SeedSlot(input, slot, amount));
                remaining -= amount;
            }
            if (remaining == 0) break;
        }
        if (remaining > 0) return 0;
        int consumed = 0;
        for (SeedSlot slot : slots) {
            ItemStack removed = slot.input.decrStackSize(slot.index, slot.amount);
            if (removed != null) consumed += removed.stackSize;
            slot.input.markDirty();
        }
        updateSlots();
        return consumed;
    }

    private void flushReturns(IGregTechTileEntity tile) {
        if (pendingReturn == 0) return;
        ItemStack stack = returnStack();
        if (stack == null) return;
        stack.stackSize = pendingReturn;
        for (var bus : validMTEList(mOutputBusses)) {
            if (stack.stackSize <= 0) break;
            bus.storePartial(stack, false);
        }
        if (pendingReturn != stack.stackSize) {
            pendingReturn = stack.stackSize;
            if (pendingReturn == 0) {
                legacyReturnTier = -1;
                returnsFlowers = false;
            }
            tile.markDirty();
        }
    }

    private void returnAtController(IGregTechTileEntity tile) {
        while (pendingReturn > 0) {
            ItemStack stack = returnStack();
            if (stack == null) break;
            stack.stackSize = Math.min(stack.getMaxStackSize(), pendingReturn);
            boolean dropped = tile.getWorld()
                .spawnEntityInWorld(
                    new EntityItem(
                        tile.getWorld(),
                        tile.getXCoord() + 0.5,
                        tile.getYCoord() + 0.5,
                        tile.getZCoord() + 0.5,
                        stack));
            if (!dropped) break;
            pendingReturn -= stack.stackSize;
        }
    }

    private ItemStack returnStack() {
        if (legacyReturnTier >= 0) return ItemList.MACHINE_CASINGS[legacyReturnTier].get(1);
        return returnsFlowers ? LifeGeneratorFlowers.seed() : LifeGeneratorFlowers.cell();
    }

    private void flushEnergy(IGregTechTileEntity tile) {
        if (pendingEnergy > 0 && pendingOwner != null
            && WirelessNetworkManager.addEUToGlobalEnergyMap(pendingOwner, pendingEnergy)) {
            pendingEnergy = 0;
            pendingOwner = null;
            tile.markDirty();
        }
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int colorIndex,
        boolean active, boolean redstone) {
        ITexture casing = Textures.BlockIcons.getCasingTextureForId(getPerimeterTextureId());
        if (side != facing || !LifeGeneratorFlowers.isAvailable()) return new ITexture[] { casing };
        var front = TextureFactory.builder()
            .addIcon(FLOWER_FRONT)
            .extFacing();
        if (active) front.glow();
        return new ITexture[] { casing, front.build() };
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.life_generator.name";
    }

    @Override
    public MultiblockTooltipBuilder createTooltip() {
        return new AutoMultiblockTooltipBuilder().addAutoTooltipWithIntro(this)
            .toolTipFinisher();
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtnr.machine.life_generator.type
        // # Life Evolution Generator
        // # zh_CN 生命演化发电机
        return StatCollector.translateToLocal("gtnr.machine.life_generator.type");
    }

    @Override
    public String getTooltipPath() {
        return "life-generator";
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        return Map.of(
            "stepTicks",
            STEP_TICKS,
            "maxAge",
            LifeGeneratorBoard.MAX_SETTLEMENT_AGE,
            "euMultiplier",
            LifeGeneratorBoard.ENERGY_FACTOR);
    }

    public int getSeedCount() {
        return seedPattern.cardinality();
    }

    public int getPerimeterTier() {
        return perimeterTier;
    }

    public int getPerimeterTextureId() {
        return LifeGeneratorCasing.textureId(perimeterTier);
    }

    public int getGeneration() {
        return generation;
    }

    public long getPendingEnergy() {
        return pendingEnergy;
    }

    public long getLastRatedPower() {
        return lastRatedPower;
    }

    public long getLastSettledEnergy() {
        return lastSettledEnergy;
    }

    public int getLastSettledGeneration() {
        return lastSettledGeneration;
    }

    public LifeGeneratorFrame getBoardFrame() {
        return round == 0 ? seedFrame : liveFrame;
    }

    public LifeGeneratorLineage getLineageHistory() {
        return lineage;
    }

    public int getPendingReturn() {
        return pendingReturn;
    }

    public boolean isRunningEnabled() {
        return runningEnabled;
    }

    public String getStatusKey() {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (cancelRequested) return Status.CANCELLING.key;
        if (!LifeGeneratorFlowers.isAvailable()) return Status.BOTANIA.key;
        if (!mMachine) return Status.UNFORMED.key;
        if (pendingReturn > 0) return Status.RETURNING.key;
        if (pendingEnergy > 0) return Status.WIRELESS.key;
        if (tile != null && tile.isServerSide() && (runningEnabled || round != 0) && !arenaLoaded(tile))
            return Status.UNLOADED.key;
        if (round != 0 && perimeterTier != roundTier && machineMode == MODE_RUN) return Status.CASING_CHANGED.key;
        if (round != 0 && !(machineMode == MODE_INPUT && status == Status.BUSY))
            return runningEnabled && tile != null && tile.isAllowedToWork() ? Status.ACTIVE.key : Status.PAUSED.key;
        return status.key;
    }

    @Override
    protected MTEMultiBlockBaseGui<LifeGeneratorController> getGui() {
        return new LifeGeneratorGui(this);
    }

    @Override
    public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        NBTTagCompound state = new NBTTagCompound();
        state.setByteArray("seed", seedPattern.toByteArray());
        state.setInteger("roundTier", roundTier);
        if (legacyReturnTier >= 0) state.setInteger("legacyReturnTier", legacyReturnTier);
        state.setInteger("generation", generation);
        state.setInteger("steps", stepTicks);
        state.setInteger("invested", invested);
        state.setInteger("returns", pendingReturn);
        state.setBoolean("returnsFlowers", returnsFlowers);
        state.setLong("round", round);
        if (round != 0) state.setIntArray("ages", ages);
        state.setLong("energy", pendingEnergy);
        state.setLong("rated", lastRatedPower);
        state.setLong("settledEnergy", lastSettledEnergy);
        state.setInteger("settledGeneration", lastSettledGeneration);
        if (pendingOwner != null) state.setString("owner", pendingOwner.toString());
        state.setBoolean("running", runningEnabled);
        state.setBoolean("cancel", cancelRequested);
        if (!lineage.frames()
            .isEmpty()) state.setTag("lineage", lineage.write());
        tag.setTag(NBT_STATE, state);
    }

    @Override
    public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        NBTTagCompound state = tag.getCompoundTag(NBT_STATE);
        seedPattern.clear();
        seedPattern.or(BitSet.valueOf(state.getByteArray("seed")));
        seedPattern.clear(LifeGeneratorBoard.CENTER);
        if (seedPattern.length() > LifeGeneratorBoard.AREA)
            seedPattern.clear(LifeGeneratorBoard.AREA, seedPattern.length());
        boolean legacyFuel = !state.hasKey("roundTier") && state.hasKey("tier");
        roundTier = state.hasKey("roundTier") ? state.getInteger("roundTier") : -1;
        String casingTag = legacyFuel ? "tier" : "legacyReturnTier";
        int casingTier = state.getInteger(casingTag);
        legacyReturnTier = state.hasKey(casingTag) && validLegacyTier(casingTier) ? casingTier : -1;
        generation = Math.max(0, state.getInteger("generation"));
        stepTicks = Math.max(0, Math.min(STEP_TICKS - 1, state.getInteger("steps")));
        boolean missingLegacyCasing = legacyFuel && legacyReturnTier < 0;
        invested = missingLegacyCasing ? 0 : Math.max(0, Math.min(getSeedCount(), state.getInteger("invested")));
        pendingReturn = missingLegacyCasing ? 0
            : Math.max(0, Math.min(LifeGeneratorBoard.AREA - 1, state.getInteger("returns")));
        int[] storedAges = state.getIntArray("ages");
        round = invested > 0 && storedAges.length == LifeGeneratorBoard.AREA ? state.getLong("round") : 0;
        returnsFlowers = state.hasKey("returnsFlowers") ? state.getBoolean("returnsFlowers")
            : pendingReturn > 0 || round != 0;
        if (round == 0) {
            invested = 0;
            roundTier = -1;
            if (pendingReturn == 0) legacyReturnTier = -1;
            stepTicks = 0;
            Arrays.fill(ages, LifeGeneratorBoard.DEAD);
        } else {
            ages = storedAges;
        }
        seedFrame = LifeGeneratorFrame.seed(seedPattern);
        lineage = LifeGeneratorLineage.read(state.getTagList("lineage", Constants.NBT.TAG_COMPOUND));
        liveFrame = LifeGeneratorFrame.EMPTY;
        if (round != 0) {
            liveFrame = lineage.lastFrame();
            if (liveFrame.generation() != generation) {
                liveFrame = LifeGeneratorFrame.live(generation, ages);
                lineage = LifeGeneratorLineage.EMPTY.append(liveFrame);
            }
        }
        lastRatedPower = Math.max(0, state.getLong("rated"));
        lastSettledEnergy = Math.max(0, state.getLong("settledEnergy"));
        lastSettledGeneration = Math.max(0, state.getInteger("settledGeneration"));
        pendingEnergy = Math.max(0, state.getLong("energy"));
        pendingOwner = state.hasKey("owner") ? UUID.fromString(state.getString("owner")) : null;
        if (!tag.hasKey("machineMode") && (round != 0 || state.getBoolean("running"))) machineMode = MODE_RUN;
        if (machineMode < MODE_INPUT || machineMode > MODE_OUTPUT) machineMode = MODE_INPUT;
        cancelRequested = round != 0
            && (legacyFuel || roundTier < 0 || roundTier >= GTValues.V.length || state.getBoolean("cancel"));
        runningEnabled = !legacyFuel && !cancelRequested
            && machineMode == MODE_RUN
            && !seedPattern.isEmpty()
            && state.getBoolean("running");
    }

    @Override
    public byte getUpdateData() {
        return (byte) (perimeterTier + 1);
    }

    @Override
    public void onValueUpdate(byte value) {
        perimeterTier = Byte.toUnsignedInt(value) - 1;
    }

    @Override
    public boolean supportsPowerPanel() {
        return false;
    }

    @Override
    public boolean canBeMuffled() {
        return false;
    }

    @Override
    public boolean supportsMachineModeSwitch() {
        return true;
    }

    @Override
    public int nextMachineMode() {
        return switch (machineMode) {
            case MODE_INPUT -> MODE_RUN;
            case MODE_RUN -> MODE_OUTPUT;
            default -> MODE_INPUT;
        };
    }

    @Override
    public void setMachineMode(int mode) {
        if (mode < MODE_INPUT || mode > MODE_OUTPUT || mode == machineMode) return;
        super.setMachineMode(mode);
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (tile == null || !tile.isServerSide()) return;
        if (mode != MODE_RUN && runningEnabled) setRunningEnabled(false);
        status = Status.READY;
        tile.markDirty();
    }

    @Override
    public String getMachineModeName() {
        return StatCollector.translateToLocal(switch (machineMode) {
            // #tr gtnr.gui.life_generator.mode.run
            // # Run
            // # zh_CN 运行
            case MODE_RUN -> "gtnr.gui.life_generator.mode.run";
            // #tr gtnr.gui.life_generator.mode.output
            // # Output
            // # zh_CN 输出
            case MODE_OUTPUT -> "gtnr.gui.life_generator.mode.output";
            // #tr gtnr.gui.life_generator.mode.input
            // # Input
            // # zh_CN 输入
            default -> "gtnr.gui.life_generator.mode.input";
        });
    }

    private static boolean validLegacyTier(int tier) {
        return tier >= 0 && tier < ItemList.MACHINE_CASINGS.length && ItemList.MACHINE_CASINGS[tier].hasBeenSet();
    }

    private static boolean isPhysicalBus(MTEHatchInputBus bus) {
        return !(bus instanceof MTEHatchInputBusME || bus instanceof MTEHatchCraftingInputME);
    }

    private static int worldX(IGregTechTileEntity tile, int cell) {
        return tile.getXCoord() + cell % LifeGeneratorBoard.SIZE - LifeGeneratorBoard.RADIUS;
    }

    private static int worldZ(IGregTechTileEntity tile, int cell) {
        return tile.getZCoord() + cell / LifeGeneratorBoard.SIZE - LifeGeneratorBoard.RADIUS;
    }

    private static boolean arenaLoaded(IGregTechTileEntity tile) {
        var provider = tile.getWorld()
            .getChunkProvider();
        for (int x = (tile.getXCoord() - HORIZONTAL_OFFSET) >> 4; x
            <= (tile.getXCoord() + HORIZONTAL_OFFSET) >> 4; x++) {
            for (int z = (tile.getZCoord() - DEPTH_OFFSET) >> 4; z <= (tile.getZCoord() + DEPTH_OFFSET) >> 4; z++) {
                if (!provider.chunkExists(x, z)) return false;
            }
        }
        return true;
    }

    private record SeedSlot(IGregTechTileEntity input, int index, int amount) {}

    private static final class FlowerFront implements IIconContainer {

        @Override
        @SideOnly(Side.CLIENT)
        public IIcon getIcon() {
            return LifeGeneratorFlowers.icon();
        }

        @Override
        @SideOnly(Side.CLIENT)
        public IIcon getOverlayIcon() {
            return null;
        }

        @Override
        @SideOnly(Side.CLIENT)
        public ResourceLocation getTextureFile() {
            return TextureMap.locationBlocksTexture;
        }
    }

    private enum Status {

        // #tr gtnr.machine.life_generator.state.ready
        // # Ready
        // # zh_CN 就绪
        READY("gtnr.machine.life_generator.state.ready"),
        // #tr gtnr.machine.life_generator.state.unformed
        // # Structure incomplete
        // # zh_CN 结构未成型
        UNFORMED("gtnr.machine.life_generator.state.unformed"),
        // #tr gtnr.machine.life_generator.state.botania
        // # Botania is required
        // # zh_CN 需要安装植物魔法
        BOTANIA("gtnr.machine.life_generator.state.botania"),
        // #tr gtnr.machine.life_generator.state.unloaded
        // # Waiting for arena chunks
        // # zh_CN 等待场地区块加载
        UNLOADED("gtnr.machine.life_generator.state.unloaded"),
        // #tr gtnr.machine.life_generator.state.empty
        // # No Dandelifeon flowers found
        // # zh_CN 未找到启命英
        EMPTY("gtnr.machine.life_generator.state.empty"),
        // #tr gtnr.machine.life_generator.state.casing_changed
        // # Restore the round's casing tier or cancel it
        // # zh_CN 请恢复本轮外壳等级或中止本轮
        CASING_CHANGED("gtnr.machine.life_generator.state.casing_changed"),
        // #tr gtnr.machine.life_generator.state.denied
        // # No permission to collect flowers
        // # zh_CN 无权收取启命英
        DENIED("gtnr.machine.life_generator.state.denied"),
        // #tr gtnr.machine.life_generator.state.busy
        // # Stop rounds before capturing
        // # zh_CN 停止运行后才能记录
        BUSY("gtnr.machine.life_generator.state.busy"),
        // #tr gtnr.machine.life_generator.state.blocked
        // # A seed position is occupied
        // # zh_CN 种子位置被占用
        BLOCKED("gtnr.machine.life_generator.state.blocked"),
        // #tr gtnr.machine.life_generator.state.input
        // # Waiting for Cellular Blocks
        // # zh_CN 等待细胞方块输入
        INPUT("gtnr.machine.life_generator.state.input"),
        // #tr gtnr.machine.life_generator.state.captured
        // # Seed pattern recorded
        // # zh_CN 已记录种子图案
        CAPTURED("gtnr.machine.life_generator.state.captured"),
        // #tr gtnr.machine.life_generator.state.active
        // # Evolving
        // # zh_CN 演化中
        ACTIVE("gtnr.machine.life_generator.state.active"),
        // #tr gtnr.machine.life_generator.state.paused
        // # Paused
        // # zh_CN 已暂停
        PAUSED("gtnr.machine.life_generator.state.paused"),
        // #tr gtnr.machine.life_generator.state.wireless
        // # Waiting for the wireless grid
        // # zh_CN 等待无线电网
        WIRELESS("gtnr.machine.life_generator.state.wireless"),
        // #tr gtnr.machine.life_generator.state.returning
        // # Waiting for room in the output bus
        // # zh_CN 等待输出总线腾出空间
        RETURNING("gtnr.machine.life_generator.state.returning"),
        // #tr gtnr.machine.life_generator.state.cancelling
        // # Waiting for arena chunks to stop
        // # zh_CN 等待场地区块以结束本轮
        CANCELLING("gtnr.machine.life_generator.state.cancelling"),
        // #tr gtnr.machine.life_generator.state.stopped
        // # Round stopped
        // # zh_CN 本轮已中止
        STOPPED("gtnr.machine.life_generator.state.stopped"),
        // #tr gtnr.machine.life_generator.state.extinct
        // # All cells died
        // # zh_CN 细胞已全部死亡
        EXTINCT("gtnr.machine.life_generator.state.extinct"),
        // #tr gtnr.machine.life_generator.state.settled
        // # Round settled
        // # zh_CN 本轮已结算
        SETTLED("gtnr.machine.life_generator.state.settled");

        private final String key;

        Status(String key) {
            this.key = key;
        }
    }
}
