package com.xyp.gtneverreset.common.machine.multiblock;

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

import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeHooks;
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
import com.xyp.gtneverreset.loader.BlockLoader;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import gregtech.api.casing.Casings;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.HatchElement;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase;
import gregtech.api.metatileentity.implementations.MTEHatchInputBus;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.render.TextureFactory;
import gregtech.api.structure.error.ErrorType;
import gregtech.api.structure.error.StructureError;
import gregtech.api.structure.error.StructureErrors;
import gregtech.api.util.GTUtility;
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
    private static final int HORIZONTAL_OFFSET = 13, VERTICAL_OFFSET = 1, DEPTH_OFFSET = 13;
    private static final int STEP_TICKS = 10;
    private static final Casings CASING = Casings.SolidSteelMachineCasing;

    private final BitSet seedPattern = new BitSet(LifeGeneratorBoard.AREA);
    private int[] ages = new int[LifeGeneratorBoard.AREA];
    private int seedTier = -1;
    private int generation;
    private int stepTicks;
    private int invested;
    private int pendingReturn;
    private long round;
    private long pendingEnergy;
    private long lastRatedPower;
    private UUID pendingOwner;
    private boolean runningEnabled;
    private boolean cancelRequested;

    private final boolean[] blocked = new boolean[LifeGeneratorBoard.AREA];
    private int[] next = new int[LifeGeneratorBoard.AREA];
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
                .addElement('A', CASING.asElement())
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
                        .casingIndex(CASING.getTextureId())
                        .hint(1)
                        .buildAndChain(CASING.asElement()))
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
        if (checkPiece(PIECE, HORIZONTAL_OFFSET, VERTICAL_OFFSET, DEPTH_OFFSET, errors))
            collectTooltipStructureRequirements(errors);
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

    @Override
    public RecipeMap<?> getRecipeMap() {
        return null;
    }

    @Override
    protected void runMachine(IGregTechTileEntity tile, long tick) {
        mMaxProgresstime = 0;
        flushEnergy(tile);
        if (pendingReturn > 0 && tick % STEP_TICKS == 0) flushReturns(tile);
        if (cancelRequested || pendingEnergy > 0 || pendingReturn > 0 || !runningEnabled || !tile.isAllowedToWork())
            return;
        if (seedPattern.isEmpty() || !arenaLoaded(tile)) return;

        if (round == 0) {
            if (tick % STEP_TICKS == 0 || status == Status.SETTLED) beginRound(tile);
        } else {
            if (++stepTicks == STEP_TICKS) {
                stepTicks = 0;
                advanceRound(tile);
            }
            tile.markDirty();
        }
        if (round != 0) mMaxProgresstime = 1;
    }

    public void capturePattern(EntityPlayer player) {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (tile == null || !tile.isServerSide()
            || !mMachine
            || !arenaLoaded(tile)
            || !(player instanceof EntityPlayerMP serverPlayer)
            || player.worldObj != tile.getWorld()) return;
        if (runningEnabled || round != 0 || pendingReturn > 0 || pendingEnergy > 0) {
            status = Status.BUSY;
            return;
        }

        World world = tile.getWorld();
        int y = tile.getYCoord();
        BitSet capture = new BitSet(LifeGeneratorBoard.AREA);
        int tier = -1;
        for (int cell = 0; cell < LifeGeneratorBoard.AREA; cell++) {
            if (cell == LifeGeneratorBoard.CENTER) continue;
            int foundTier = casingTier(world, worldX(tile, cell), y, worldZ(tile, cell));
            if (foundTier < 0) continue;
            if (tier >= 0 && foundTier != tier) {
                status = Status.MIXED;
                return;
            }
            tier = foundTier;
            capture.set(cell);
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

        seedTier = tier;
        seedPattern.clear();
        for (int cell = capture.nextSetBit(0); cell >= 0; cell = capture.nextSetBit(cell + 1)) {
            int x = worldX(tile, cell);
            int z = worldZ(tile, cell);
            if (casingTier(world, x, y, z) == tier && world.setBlockToAir(x, y, z)) {
                seedPattern.set(cell);
                pendingReturn++;
            }
        }
        if (seedPattern.isEmpty()) seedTier = -1;
        status = seedPattern.isEmpty() ? Status.EMPTY : Status.CAPTURED;
        generation = 0;
        flushReturns(tile);
        tile.markDirty();
    }

    public void setRunningEnabled(boolean enabled) {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (tile == null || !tile.isServerSide() || cancelRequested) return;
        if (enabled && seedPattern.isEmpty()) {
            status = Status.EMPTY;
            return;
        }
        runningEnabled = enabled;
        if (enabled) tile.enableWorking();
        else tile.disableWorking();
        status = enabled ? Status.READY : Status.PAUSED;
        tile.markDirty();
    }

    public void abortRound() {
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
        LifeGeneratorBoard.evolve(ages, blocked, next);
        for (int cell = 0; cell < LifeGeneratorBoard.AREA; cell++) {
            if (ages[cell] != LifeGeneratorBoard.DEAD && next[cell] == LifeGeneratorBoard.DEAD) removeCell(tile, cell);
        }
        boolean living = false;
        for (int cell = 0; cell < LifeGeneratorBoard.AREA; cell++) {
            if (next[cell] == LifeGeneratorBoard.DEAD) continue;
            if (ages[cell] == LifeGeneratorBoard.DEAD && !placeCell(tile, cell)) next[cell] = LifeGeneratorBoard.DEAD;
            living |= next[cell] != LifeGeneratorBoard.DEAD;
        }
        int[] previous = ages;
        ages = next;
        next = previous;
        if (generation < Integer.MAX_VALUE) generation++;

        if (LifeGeneratorBoard.reachesCenter(ages)) {
            int age = LifeGeneratorBoard.settlementAge(ages);
            pendingEnergy = LifeGeneratorBoard.energy(age, GTValues.V[seedTier]);
            lastRatedPower = pendingEnergy / (generation * (long) STEP_TICKS);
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
            seedTier,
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
        ItemStack seed = ItemList.MACHINE_CASINGS[seedTier].get(1);
        List<SeedSlot> slots = new ArrayList<>();
        int remaining = count;
        for (MTEHatchInputBus bus : validMTEList(mInputBusses)) {
            IGregTechTileEntity input = bus.getBaseMetaTileEntity();
            for (int slot = 0; slot < input.getSizeInventory() && remaining > 0; slot++) {
                ItemStack stack = input.getStackInSlot(slot);
                if (!bus.isValidSlot(slot) || !GTUtility.areStacksEqual(seed, stack)) continue;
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
        if (pendingReturn == 0 || seedTier < 0) return;
        ItemStack stack = ItemList.MACHINE_CASINGS[seedTier].get(1);
        stack.stackSize = pendingReturn;
        for (var bus : validMTEList(mOutputBusses)) {
            if (stack.stackSize <= 0) break;
            bus.storePartial(stack, false);
        }
        if (pendingReturn != stack.stackSize) {
            pendingReturn = stack.stackSize;
            tile.markDirty();
        }
    }

    private void returnAtController(IGregTechTileEntity tile) {
        while (pendingReturn > 0 && seedTier >= 0) {
            ItemStack stack = ItemList.MACHINE_CASINGS[seedTier].get(1);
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
        ITexture casing = Textures.BlockIcons.getCasingTextureForId(CASING.getTextureId());
        if (side != facing) return new ITexture[] { casing };
        return new ITexture[] { casing, TextureFactory.builder()
            .addIcon(
                active ? Textures.BlockIcons.OVERLAY_FRONT_ORE_FACTORY_ACTIVE
                    : Textures.BlockIcons.OVERLAY_FRONT_ORE_FACTORY)
            .extFacing()
            .build() };
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.life_generator.name";
    }

    @Override
    public MultiblockTooltipBuilder createTooltip() {
        return new AutoMultiblockTooltipBuilder().addAutoTooltip(this)
            .toolTipFinisher();
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtnr.machine.life_generator.type
        // # Wireless Generator
        // # zh_CN 无线发电机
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

    public int getSeedTier() {
        return seedTier;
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

    public int getPendingReturn() {
        return pendingReturn;
    }

    public boolean isRunningEnabled() {
        return runningEnabled;
    }

    public String getStatusKey() {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (cancelRequested) return Status.CANCELLING.key;
        if (!mMachine) return Status.UNFORMED.key;
        if (pendingReturn > 0) return Status.RETURNING.key;
        if (pendingEnergy > 0) return Status.WIRELESS.key;
        if (tile != null && tile.isServerSide() && (runningEnabled || round != 0) && !arenaLoaded(tile))
            return Status.UNLOADED.key;
        if (round != 0)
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
        state.setInteger("tier", seedTier);
        state.setInteger("generation", generation);
        state.setInteger("steps", stepTicks);
        state.setInteger("invested", invested);
        state.setInteger("returns", pendingReturn);
        state.setLong("round", round);
        if (round != 0) state.setIntArray("ages", ages);
        state.setLong("energy", pendingEnergy);
        state.setLong("rated", lastRatedPower);
        if (pendingOwner != null) state.setString("owner", pendingOwner.toString());
        state.setBoolean("running", runningEnabled);
        state.setBoolean("cancel", cancelRequested);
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
        int tier = state.getInteger("tier");
        seedTier = state.hasKey("tier") && validTier(tier) ? tier : -1;
        if (seedTier < 0) seedPattern.clear();
        generation = Math.max(0, state.getInteger("generation"));
        stepTicks = Math.max(0, Math.min(STEP_TICKS - 1, state.getInteger("steps")));
        invested = Math.max(0, Math.min(getSeedCount(), state.getInteger("invested")));
        pendingReturn = seedTier < 0 ? 0
            : Math.max(0, Math.min(LifeGeneratorBoard.AREA - 1, state.getInteger("returns")));
        int[] storedAges = state.getIntArray("ages");
        round = invested > 0 && storedAges.length == LifeGeneratorBoard.AREA ? state.getLong("round") : 0;
        if (round == 0) {
            invested = 0;
            stepTicks = 0;
            Arrays.fill(ages, LifeGeneratorBoard.DEAD);
        } else {
            ages = storedAges;
        }
        lastRatedPower = Math.max(0, state.getLong("rated"));
        pendingEnergy = Math.max(0, state.getLong("energy"));
        pendingOwner = state.hasKey("owner") ? UUID.fromString(state.getString("owner")) : null;
        runningEnabled = !seedPattern.isEmpty() && state.getBoolean("running");
        cancelRequested = round != 0 && state.getBoolean("cancel");
    }

    @Override
    public boolean supportsPowerPanel() {
        return false;
    }

    private static boolean validTier(int tier) {
        return tier >= 0 && tier < ItemList.MACHINE_CASINGS.length
            && tier < GTValues.V.length
            && ItemList.MACHINE_CASINGS[tier].hasBeenSet();
    }

    private static int casingTier(World world, int x, int y, int z) {
        Block block = world.getBlock(x, y, z);
        Item item = Item.getItemFromBlock(block);
        int meta = world.getBlockMetadata(x, y, z);
        if (item == null || !validTier(meta)) return -1;
        ItemStack casing = ItemList.MACHINE_CASINGS[meta].get(1);
        return casing.getItem() == item && casing.getItemDamage() == meta ? meta : -1;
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

    private enum Status {

        // #tr gtnr.machine.life_generator.state.ready
        // # Ready
        // # zh_CN 就绪
        READY("gtnr.machine.life_generator.state.ready"),
        // #tr gtnr.machine.life_generator.state.unformed
        // # Structure incomplete
        // # zh_CN 结构未成型
        UNFORMED("gtnr.machine.life_generator.state.unformed"),
        // #tr gtnr.machine.life_generator.state.unloaded
        // # Waiting for arena chunks
        // # zh_CN 等待场地区块加载
        UNLOADED("gtnr.machine.life_generator.state.unloaded"),
        // #tr gtnr.machine.life_generator.state.empty
        // # No machine casings found
        // # zh_CN 未找到机器外壳
        EMPTY("gtnr.machine.life_generator.state.empty"),
        // #tr gtnr.machine.life_generator.state.mixed
        // # Casings must all be the same tier
        // # zh_CN 机器外壳等级必须一致
        MIXED("gtnr.machine.life_generator.state.mixed"),
        // #tr gtnr.machine.life_generator.state.denied
        // # No permission to collect casings
        // # zh_CN 无权收取外壳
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
        // # Waiting for matching casings
        // # zh_CN 等待同级外壳输入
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
