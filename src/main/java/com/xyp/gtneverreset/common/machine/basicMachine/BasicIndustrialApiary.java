package com.xyp.gtneverreset.common.machine.basicMachine;

import static forestry.api.apiculture.BeeManager.beeRoot;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_BOTTOM_INDUSTRIAL_APIARY;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_BOTTOM_INDUSTRIAL_APIARY_ACTIVE;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_BOTTOM_INDUSTRIAL_APIARY_ACTIVE_GLOW;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_BOTTOM_INDUSTRIAL_APIARY_GLOW;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_INDUSTRIAL_APIARY;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_INDUSTRIAL_APIARY_ACTIVE;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_INDUSTRIAL_APIARY_ACTIVE_GLOW;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_INDUSTRIAL_APIARY_GLOW;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_SIDE_INDUSTRIAL_APIARY;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_SIDE_INDUSTRIAL_APIARY_ACTIVE;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_SIDE_INDUSTRIAL_APIARY_ACTIVE_GLOW;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_SIDE_INDUSTRIAL_APIARY_GLOW;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_TOP_INDUSTRIAL_APIARY;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_TOP_INDUSTRIAL_APIARY_ACTIVE;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_TOP_INDUSTRIAL_APIARY_ACTIVE_GLOW;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_TOP_INDUSTRIAL_APIARY_GLOW;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Queue;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.StatCollector;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.util.ForgeDirection;

import org.jetbrains.annotations.Nullable;

import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.google.common.collect.ImmutableSet;
import com.mojang.authlib.GameProfile;
import com.xyp.gtneverreset.common.gui.modularui.singleblock.BasicIndustrialApiaryGui;

import forestry.api.apiculture.EnumBeeChromosome;
import forestry.api.apiculture.EnumBeeType;
import forestry.api.apiculture.FlowerManager;
import forestry.api.apiculture.IAlleleBeeAcceleratableEffect;
import forestry.api.apiculture.IAlleleBeeEffect;
import forestry.api.apiculture.IAlleleBeeSpecies;
import forestry.api.apiculture.IApiaristTracker;
import forestry.api.apiculture.IBee;
import forestry.api.apiculture.IBeeGenome;
import forestry.api.apiculture.IBeeHousing;
import forestry.api.apiculture.IBeeHousingInventory;
import forestry.api.apiculture.IBeeListener;
import forestry.api.apiculture.IBeeModifier;
import forestry.api.apiculture.IBeekeepingLogic;
import forestry.api.apiculture.IBeekeepingMode;
import forestry.api.core.BiomeHelper;
import forestry.api.core.EnumHumidity;
import forestry.api.core.EnumTemperature;
import forestry.api.core.ForestryAPI;
import forestry.api.core.IErrorLogic;
import forestry.api.core.IErrorState;
import forestry.api.genetics.IEffectData;
import forestry.api.genetics.IIndividual;
import forestry.apiculture.genetics.Bee;
import forestry.apiculture.genetics.alleles.AlleleEffectThrottled;
import forestry.core.errors.EnumErrorCode;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEBasicMachine;
import gregtech.api.render.TextureFactory;
import gregtech.api.util.GTItemTransfer;
import gregtech.api.util.GTUtility;
import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;

@IMetaTileEntity.SkipGenerateName
@IMetaTileEntity.SkipGenerateDescription
public final class BasicIndustrialApiary extends MTEBasicMachine
    implements IBeeHousing, IBeeHousingInventory, IErrorLogic, IBeeModifier, IBeeListener {

    public static final int BEE_CYCLE_LENGTH = 550;
    public static final int BREEDING_DURATION_TICKS = 100;
    public static final int BASE_EUT_USAGE = 128;
    public static final int OUTPUT_SLOT_COUNT = 9;
    public static final int OUTPUT_SLOT_STACK_LIMIT = 65_536;
    public static final float PRODUCTION_MODIFIER = 1f;
    public static final float HOUSING_TIME_MODIFIER = 4f;
    private static final int INPUT_SLOT_COUNT = 2;
    private static final int QUEEN_SLOT_OFFSET = 0;
    private static final int DRONE_SLOT_OFFSET = 1;
    private static final int POLLEN_REFRESH_INTERVAL = 5;
    private static final IBeekeepingLogic DUMMY_LOGIC = new DummyBeekeepingLogic();

    private final Queue<ItemStack> mOutputQueue = new ArrayDeque<>();
    private final HashSet<IErrorState> mErrorStates = new HashSet<>();
    private boolean mAutoCycle = true;
    private boolean perBeeTickMode;
    private ItemStack usedQueen;
    private IBee usedQueenBee;
    private IEffectData[] effectData = new IEffectData[2];
    private boolean breedingInThisOperation;
    private IIndividual retrievedPollen;
    private int pollinationDelay = BEE_CYCLE_LENGTH;
    private int pollinationAttempts;
    private float usedBeeLife;
    private GameProfile owner;
    private String flowerType = "";
    private ChunkCoordinates flowerCoords;
    private Block flowerBlock;
    private int flowerBlockMeta;

    public BasicIndustrialApiary(int id) {
        super(
            id,
            "gtneverreset.basic_industrial_apiary.tier.3",
            "",
            VoltageIndex.HV,
            1,
            new String[0],
            INPUT_SLOT_COUNT,
            OUTPUT_SLOT_COUNT,
            overlay(OVERLAY_SIDE_INDUSTRIAL_APIARY_ACTIVE, OVERLAY_SIDE_INDUSTRIAL_APIARY_ACTIVE_GLOW),
            overlay(OVERLAY_SIDE_INDUSTRIAL_APIARY, OVERLAY_SIDE_INDUSTRIAL_APIARY_GLOW),
            overlay(OVERLAY_FRONT_INDUSTRIAL_APIARY_ACTIVE, OVERLAY_FRONT_INDUSTRIAL_APIARY_ACTIVE_GLOW),
            overlay(OVERLAY_FRONT_INDUSTRIAL_APIARY, OVERLAY_FRONT_INDUSTRIAL_APIARY_GLOW),
            overlay(OVERLAY_TOP_INDUSTRIAL_APIARY_ACTIVE, OVERLAY_TOP_INDUSTRIAL_APIARY_ACTIVE_GLOW),
            overlay(OVERLAY_TOP_INDUSTRIAL_APIARY, OVERLAY_TOP_INDUSTRIAL_APIARY_GLOW),
            overlay(OVERLAY_BOTTOM_INDUSTRIAL_APIARY_ACTIVE, OVERLAY_BOTTOM_INDUSTRIAL_APIARY_ACTIVE_GLOW),
            overlay(OVERLAY_BOTTOM_INDUSTRIAL_APIARY, OVERLAY_BOTTOM_INDUSTRIAL_APIARY_GLOW));
    }

    private BasicIndustrialApiary(BasicIndustrialApiary prototype) {
        super(
            prototype.mName,
            prototype.mTier,
            1,
            prototype.mDescriptionArray,
            prototype.mTextures,
            INPUT_SLOT_COUNT,
            OUTPUT_SLOT_COUNT);
    }

    @Override
    public MetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new BasicIndustrialApiary(this);
    }

    public boolean isAutoCycle() {
        return mAutoCycle;
    }

    public void setAutoCycle(boolean autoCycle) {
        mAutoCycle = autoCycle;
    }

    public ItemStack getUsedQueen() {
        return usedQueen;
    }

    public List<IErrorState> getCurrentErrors() {
        return new ArrayList<>(mErrorStates);
    }

    public int getQueenSlotIndex() {
        return getInputSlot() + QUEEN_SLOT_OFFSET;
    }

    public int getDroneSlotIndex() {
        return getInputSlot() + DRONE_SLOT_OFFSET;
    }

    public boolean isOutputSlot(int slotIndex) {
        final int start = getOutputSlot();
        return slotIndex >= start && slotIndex < start + OUTPUT_SLOT_COUNT;
    }

    public int getOutputSlotCount(int relativeIndex) {
        if (relativeIndex < 0 || relativeIndex >= OUTPUT_SLOT_COUNT) return 0;
        final ItemStack stack = getOutputAt(relativeIndex);
        return GTUtility.isStackInvalid(stack) ? 0 : stack.stackSize;
    }

    public static boolean acceptsQueenSlot(ItemStack stack) {
        return stack != null && (beeRoot.isMember(stack, EnumBeeType.QUEEN.ordinal())
            || beeRoot.isMember(stack, EnumBeeType.PRINCESS.ordinal()));
    }

    public static boolean acceptsDroneSlot(ItemStack stack) {
        return stack != null && beeRoot.isMember(stack, EnumBeeType.DRONE.ordinal());
    }

    public static float effectiveProductionChance(float baseChance, float speed, float productionModifier) {
        return Bee.getFinalChance(baseChance, speed, productionModifier, HOUSING_TIME_MODIFIER);
    }

    @Override
    public int getSlotLimit(int slot) {
        if (isOutputSlot(slot)) return OUTPUT_SLOT_STACK_LIMIT;
        return super.getSlotLimit(slot);
    }

    @Override
    public int getStackSizeLimit(int slot, @Nullable ItemStack stack) {
        if (isOutputSlot(slot)) {
            if (stack != null && stack.getMaxStackSize() <= 1) return 1;
            return OUTPUT_SLOT_STACK_LIMIT;
        }
        return super.getStackSizeLimit(slot, stack);
    }

    @Override
    public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        tag.setBoolean("mAutoCycle", mAutoCycle);
        tag.setBoolean("perBeeTickMode", perBeeTickMode);
        if (usedQueen != null) tag.setTag("usedQueen", usedQueen.writeToNBT(new NBTTagCompound()));
        tag.setBoolean("breedingInThisOperation", breedingInThisOperation);
        tag.setInteger("pollinationDelay", pollinationDelay);
        tag.setFloat("usedBeeLife", usedBeeLife);
        tag.setTag("mOutputQueue", GTUtility.saveItemList(mOutputQueue));
    }

    @Override
    public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        if (tag.hasKey("mAutoCycle")) mAutoCycle = tag.getBoolean("mAutoCycle");
        perBeeTickMode = tag.getBoolean("perBeeTickMode");
        usedQueen = tag.hasKey("usedQueen") ? ItemStack.loadItemStackFromNBT(tag.getCompoundTag("usedQueen")) : null;
        usedQueenBee = null;
        breedingInThisOperation = tag.getBoolean("breedingInThisOperation");
        pollinationDelay = perBeeTickMode ? BEE_CYCLE_LENGTH : Math.max(20, tag.getInteger("pollinationDelay"));
        retrievedPollen = null;
        pollinationAttempts = 0;
        usedBeeLife = tag.getFloat("usedBeeLife");

        mOutputQueue.clear();
        for (int i = 0; i < mOutputItems.length; ++i) {
            ItemStack item = mOutputItems[i];
            if (item != null) mOutputQueue.add(item);
            mOutputItems[i] = null;
        }

        NBTBase outputQueue = tag.getTag("mOutputQueue");
        if (outputQueue instanceof NBTTagList outputList) {
            mOutputQueue.addAll(GTUtility.loadItemList(outputList));
        }
    }

    @Override
    public int checkRecipe() {
        if (perBeeTickMode && !breedingInThisOperation && usedQueen != null) {
            return resumeQueenBeeTick();
        }
        if (!canWork()) return DID_NOT_FIND_RECIPE;

        final ItemStack queen = getQueen();
        usedQueen = queen.copy();
        if (beeRoot.getType(queen) == EnumBeeType.QUEEN) {
            return startQueenCycle(queen);
        }
        return startBreedingCycle();
    }

    private int startQueenCycle(ItemStack queen) {
        final IBee bee = beeRoot.getMember(queen);
        if (bee == null) return DID_NOT_FIND_RECIPE;
        usedQueenBee = bee;
        retrievedPollen = null;
        pollinationAttempts = 0;
        breedingInThisOperation = false;
        perBeeTickMode = true;
        setQueen(null);

        beginBeeTickProgress();
        return FOUND_AND_SUCCESSFULLY_USED_RECIPE;
    }

    private int resumeQueenBeeTick() {
        if (!canWork(usedQueen)) return DID_NOT_FIND_RECIPE;
        if (usedQueenBee == null) usedQueenBee = beeRoot.getMember(usedQueen);
        if (usedQueenBee == null || !usedQueenBee.isAlive()) {
            usedQueen = null;
            usedQueenBee = null;
            perBeeTickMode = false;
            return DID_NOT_FIND_RECIPE;
        }
        beginBeeTickProgress();
        return FOUND_AND_SUCCESSFULLY_USED_RECIPE;
    }

    private void beginBeeTickProgress() {
        usedBeeLife = BEE_CYCLE_LENGTH;
        mMaxProgresstime = BEE_CYCLE_LENGTH;
        pollinationDelay = BEE_CYCLE_LENGTH;
        mProgresstime = 0;
        mEUt = BASE_EUT_USAGE;
    }

    private void produceSingleBeeTick(IBee bee) {
        final IBeekeepingMode mode = beeRoot.getBeekeepingMode(getWorld());
        final IBeeModifier beeModifier = mode.getBeeModifier();
        final IBeeGenome genome = bee.getGenome();
        final IAlleleBeeSpecies primary = genome.getPrimary();
        final IAlleleBeeSpecies secondary = genome.getSecondary();
        final float speed = genome.getSpeed();
        final float prodMod = getProductionModifier(null, 0f) + beeModifier.getProductionModifier(null, 0f);

        final HashMap<GTUtility.ItemId, Float> drops = new HashMap<>();
        final HashMap<GTUtility.ItemId, ItemStack> dropStacks = new HashMap<>();
        accumulateDrops(drops, dropStacks, primary.getProductChances(), 1f, speed, prodMod);
        accumulateDrops(drops, dropStacks, secondary.getProductChances(), 0.5f, speed, prodMod);
        // Specialty products are always allowed here regardless of climate or jubilance checks.
        accumulateDrops(drops, dropStacks, primary.getSpecialtyChances(), 1f, speed, prodMod);

        for (Map.Entry<GTUtility.ItemId, Float> entry : drops.entrySet()) {
            final float expected = entry.getValue();
            final int guaranteed = (int) expected;
            final int count = guaranteed + (getWorld().rand.nextFloat() < (expected - guaranteed) ? 1 : 0);
            if (count > 0) {
                final ItemStack stack = dropStacks.get(entry.getKey())
                    .copy();
                stack.stackSize = count;
                mOutputQueue.add(stack);
            }
        }
    }

    private void accumulateDrops(HashMap<GTUtility.ItemId, Float> drops, HashMap<GTUtility.ItemId, ItemStack> stacks,
        Map<ItemStack, Float> chances, float chanceScale, float speed, float prodMod) {
        for (Map.Entry<ItemStack, Float> entry : chances.entrySet()) {
            final ItemStack product = entry.getKey();
            if (product == null || product.stackSize <= 0) continue;
            final GTUtility.ItemId id = GTUtility.ItemId.createNoCopy(product);
            final float effective = effectiveProductionChance(entry.getValue() * chanceScale, speed, prodMod);
            drops.merge(id, effective * product.stackSize, Float::sum);
            stacks.computeIfAbsent(id, k -> product);
        }
    }

    private void enqueueOffspring(IBee bee) {
        final IApiaristTracker breedingTracker = beeRoot.getBreedingTracker(getWorld(), getOwner());
        if (!bee.canSpawn()) {
            final ItemStack princess = beeRoot.getMemberStack(bee, EnumBeeType.PRINCESS.ordinal());
            if (princess != null) mOutputQueue.add(princess);
            return;
        }
        final IBee spawnedPrincess = bee.spawnPrincess(this);
        if (spawnedPrincess != null) {
            final ItemStack princess = beeRoot.getMemberStack(spawnedPrincess, EnumBeeType.PRINCESS.ordinal());
            breedingTracker.registerPrincess(spawnedPrincess);
            if (princess != null) mOutputQueue.add(princess);
        }
        final IBee[] spawnedDrones = bee.spawnDrones(this);
        if (spawnedDrones != null && spawnedDrones.length > 0) {
            final HashMap<GTUtility.ItemId, ItemStack> mergedDrones = new HashMap<>(spawnedDrones.length);
            for (IBee spawnedDrone : spawnedDrones) {
                final ItemStack droneStack = beeRoot.getMemberStack(spawnedDrone, EnumBeeType.DRONE.ordinal());
                breedingTracker.registerDrone(spawnedDrone);
                if (droneStack == null) continue;
                final GTUtility.ItemId id = GTUtility.ItemId.createNoCopy(droneStack);
                final ItemStack existing = mergedDrones.get(id);
                if (existing != null) {
                    existing.stackSize += droneStack.stackSize;
                } else {
                    mOutputQueue.add(droneStack);
                    mergedDrones.put(id, droneStack);
                }
            }
        }
    }

    private int startBreedingCycle() {
        final IBee princess = beeRoot.getMember(getQueen());
        final IBee drone = beeRoot.getMember(getDrone());
        if (princess == null || drone == null) return DID_NOT_FIND_RECIPE;

        breedingInThisOperation = true;
        perBeeTickMode = false;
        retrievedPollen = null;
        usedQueenBee = princess;
        usedBeeLife = 0f;

        princess.mate(drone);
        final ItemStack queenStack = beeRoot.getMemberStack(princess, EnumBeeType.QUEEN.ordinal());
        if (queenStack != null) mOutputQueue.add(queenStack);
        beeRoot.getBreedingTracker(getWorld(), getOwner())
            .registerQueen(princess);

        setQueen(null);
        final ItemStack droneSlot = getDrone();
        droneSlot.stackSize -= 1;
        if (droneSlot.stackSize <= 0) setDrone(null);

        mMaxProgresstime = BREEDING_DURATION_TICKS;
        mProgresstime = 0;
        mEUt = BASE_EUT_USAGE;
        return FOUND_AND_SUCCESSFULLY_USED_RECIPE;
    }

    @Override
    protected boolean hasEnoughEnergyToCheckRecipe() {
        return getBaseMetaTileEntity().isUniversalEnergyStored(BASE_EUT_USAGE * 8L);
    }

    @Override
    public boolean needsClientTick() {
        return true;
    }

    @Override
    public void onPostTick(IGregTechTileEntity tile, long tick) {
        if (tile.isClientSide()) {
            if (tile.isActive() && usedQueen != null && tick % 2 == 0) {
                final IBee bee = beeRoot.getMember(usedQueen);
                if (bee != null) effectData = bee.doFX(effectData, this);
            }
            return;
        }

        mCharge = tile.getStoredEU() / 2 > tile.getEUCapacity() / 3;
        mDecharge = tile.getStoredEU() < tile.getEUCapacity() / 3;

        final boolean isActive = tile.isActive();
        final boolean drainableBacklog = !isOutputEmpty() || (!isActive && !mOutputQueue.isEmpty());
        if (!drainableBacklog) {
            mOutputBlocked = 0;
        } else {
            mOutputBlocked++;
        }

        if (drainableBacklog && (tile.hasInventoryBeenModified() || tick % 600 == 0 || mOutputBlocked % 300 == 1)) {
            if (!isActive) {
                tryFlushQueue(tile);
            }
            doTransfer(tile);
        }

        if (!isActive) {
            if (!mOutputQueue.isEmpty()) return;

            if (tile.isAllowedToWork()
                && (tile.hasInventoryBeenModified() || tick % 600 == 0
                    || tile.hasWorkJustBeenEnabled()
                    || (perBeeTickMode && usedQueen != null && tick % 100 == 0))
                && hasEnoughEnergyToCheckRecipe()) {
                if (checkRecipe() == FOUND_AND_SUCCESSFULLY_USED_RECIPE) {
                    tile.setActive(true);
                }
            }
            return;
        }

        if (mProgresstime < 0) {
            mProgresstime++;
            return;
        }
        if (mStuttering) {
            if (!tile.isAllowedToWork()) return;
            if (tick % 100 == 0) mStuttering = false;
            return;
        }
        if (hasErrors()) {
            if (!tile.isAllowedToWork()) return;
            if (tick % 100 == 0 && !canWork(usedQueen)) stutterProcess();
            return;
        }

        if (!drainEnergyForProcess(mEUt)) {
            mStuttering = true;
            stutterProcess();
            return;
        }

        mProgresstime++;
        if (usedQueen != null) {
            if (usedQueenBee == null) usedQueenBee = beeRoot.getMember(usedQueen);
            if (usedQueenBee != null) {
                doEffect();
                if (!breedingInThisOperation && mProgresstime % pollinationDelay == 0) {
                    if (retrievedPollen == null) retrievedPollen = usedQueenBee.retrievePollen(this);
                    // Progress restarts each bee tick, but stale pollen still expires after five attempts.
                    pollinationAttempts = (pollinationAttempts + 1) % POLLEN_REFRESH_INTERVAL;
                    if (retrievedPollen != null
                        && (usedQueenBee.pollinateRandom(this, retrievedPollen) || pollinationAttempts == 0)) {
                        retrievedPollen = null;
                    }
                }
            }
        }

        if (mProgresstime % 100 == 0 && !canWork(usedQueen)) {
            stutterProcess();
            return;
        }

        if (mProgresstime >= mMaxProgresstime) {
            if (perBeeTickMode && !breedingInThisOperation) {
                finishBeeTick(tile);
            } else {
                finishCycle(tile);
            }
        }
    }

    private void finishBeeTick(IGregTechTileEntity tile) {
        if (usedQueenBee == null && usedQueen != null) {
            usedQueenBee = beeRoot.getMember(usedQueen);
        }
        if (usedQueenBee != null) {
            doAcceleratedEffects();
            produceSingleBeeTick(usedQueenBee);

            // Forestry applies the world's beekeeping mode inside Bee.age.
            usedQueenBee.age(getWorld(), getLifespanModifier(usedQueenBee.getGenome(), usedQueenBee.getMate(), 1f));

            if (usedQueenBee.isAlive()) {
                final ItemStack agedQueen = usedQueen.copy();
                if (!agedQueen.hasTagCompound()) agedQueen.setTagCompound(new NBTTagCompound());
                usedQueenBee.writeToNBT(agedQueen.getTagCompound());
                usedQueen = agedQueen;
                tile.markDirty();

                final boolean flushed = tryFlushQueue(tile);
                doTransfer(tile);
                mOutputBlocked = 0;
                mStuttering = false;

                if (flushed && tile.isAllowedToWork() && hasEnoughEnergyToCheckRecipe() && canWork(usedQueen)) {
                    beginBeeTickProgress();
                } else {
                    mEUt = 0;
                    mProgresstime = 0;
                    mMaxProgresstime = 0;
                    tile.setActive(false);
                }
                return;
            }

            enqueueOffspring(usedQueenBee);
        }
        finishCycle(tile);
    }

    private void finishCycle(IGregTechTileEntity tile) {
        if (!perBeeTickMode && usedQueenBee != null && !breedingInThisOperation) {
            doAcceleratedEffects();
        }
        if (mAutoCycle) {
            recycleBees(tile);
        }

        final boolean flushed = tryFlushQueue(tile);
        doTransfer(tile);
        clearActiveOperation(tile);

        if (flushed && tile.isAllowedToWork()
            && hasEnoughEnergyToCheckRecipe()
            && checkRecipe() == FOUND_AND_SUCCESSFULLY_USED_RECIPE) {
            tile.setActive(true);
        }
    }

    private void clearActiveOperation(IGregTechTileEntity tile) {
        mOutputBlocked = 0;
        mEUt = 0;
        mProgresstime = 0;
        mMaxProgresstime = 0;
        mStuttering = false;
        perBeeTickMode = false;
        breedingInThisOperation = false;
        usedQueen = null;
        usedQueenBee = null;
        retrievedPollen = null;
        tile.setActive(false);
    }

    private void recycleBees(IGregTechTileEntity tile) {
        final int queenSlot = getQueenSlotIndex();
        final int droneSlot = getDroneSlotIndex();
        final Iterator<ItemStack> iterator = mOutputQueue.iterator();
        while (iterator.hasNext()) {
            final ItemStack stack = iterator.next();
            if (GTUtility.isStackInvalid(stack)) {
                iterator.remove();
                continue;
            }
            if (beeRoot.isMember(stack, EnumBeeType.QUEEN.ordinal())
                || beeRoot.isMember(stack, EnumBeeType.PRINCESS.ordinal())) {
                if (tryInsertIntoInputSlot(tile, queenSlot, stack)) {
                    iterator.remove();
                }
            } else if (beeRoot.isMember(stack, EnumBeeType.DRONE.ordinal())) {
                if (tryInsertIntoInputSlot(tile, droneSlot, stack)) {
                    iterator.remove();
                }
            }
        }
    }

    private boolean tryInsertIntoInputSlot(IGregTechTileEntity tile, int slotIndex, ItemStack source) {
        final int maxStack = Math.min(source.getMaxStackSize(), getInventoryStackLimit());
        final ItemStack existing = getStackInSlot(slotIndex);
        if (GTUtility.isStackInvalid(existing)) {
            final int move = Math.min(maxStack, source.stackSize);
            setInventorySlotContents(slotIndex, source.splitStack(move));
            return source.stackSize <= 0;
        }
        if (GTUtility.areStacksEqual(existing, source) && existing.stackSize < maxStack) {
            final int move = Math.min(maxStack - existing.stackSize, source.stackSize);
            existing.stackSize += move;
            source.stackSize -= move;
            tile.markDirty();
            return source.stackSize <= 0;
        }
        return false;
    }

    private boolean tryFlushQueue(IGregTechTileEntity tile) {
        boolean changed = false;
        final Iterator<ItemStack> iterator = mOutputQueue.iterator();
        while (iterator.hasNext()) {
            final ItemStack stack = iterator.next();
            if (GTUtility.isStackInvalid(stack)) {
                iterator.remove();
                continue;
            }
            if (insertIntoOutputSlots(stack)) {
                changed = true;
            }
            if (stack.stackSize <= 0) {
                iterator.remove();
            }
        }
        if (changed) {
            tile.markDirty();
            tile.markInventoryBeenModified();
        }
        return mOutputQueue.isEmpty();
    }

    private boolean insertIntoOutputSlots(ItemStack source) {
        boolean moved = false;
        final int outputStart = getOutputSlot();

        for (int i = 0; i < OUTPUT_SLOT_COUNT && source.stackSize > 0; ++i) {
            final int slotIndex = outputStart + i;
            final int limit = getStackSizeLimit(slotIndex, source);
            final ItemStack existing = getStackInSlot(slotIndex);
            if (!GTUtility.isStackInvalid(existing) && GTUtility.areStacksEqual(existing, source)
                && existing.stackSize < limit) {
                final int move = Math.min(limit - existing.stackSize, source.stackSize);
                existing.stackSize += move;
                source.stackSize -= move;
                moved = true;
            }
        }

        for (int i = 0; i < OUTPUT_SLOT_COUNT && source.stackSize > 0; ++i) {
            final int slotIndex = outputStart + i;
            final int limit = getStackSizeLimit(slotIndex, source);
            final ItemStack existing = getStackInSlot(slotIndex);
            if (GTUtility.isStackInvalid(existing)) {
                final int move = Math.min(limit, source.stackSize);
                setInventorySlotContents(slotIndex, source.splitStack(move));
                moved = true;
            }
        }

        return moved;
    }

    private void doTransfer(IGregTechTileEntity tile) {
        if (doesAutoOutput() && !isOutputEmpty() && tile.getFrontFacing() != mMainFacing) {
            final GTItemTransfer transfer = new GTItemTransfer();
            transfer.outOfMachine(this, tile.getFrontFacing());
            transfer.setStacksToTransfer(OUTPUT_SLOT_COUNT);
            transfer.setMaxItemsPerTransfer(OUTPUT_SLOT_STACK_LIMIT);
            transfer.transfer();
        }
    }

    public void cancelProcess() {
        final IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (tile == null || !tile.isServerSide()) return;
        if (usedQueen == null || !beeRoot.isMember(usedQueen, EnumBeeType.QUEEN.ordinal())) return;
        if (!tile.isActive() && !perBeeTickMode) return;
        if (!GTUtility.isStackInvalid(getQueen())) return;

        final ItemStack returnedQueen = usedQueen;
        if (!perBeeTickMode) {
            mOutputQueue.clear();
        }
        clearActiveOperation(tile);
        setQueen(returnedQueen);
        tile.disableWorking();
    }

    private void doEffect() {
        final IBeeGenome genome = usedQueenBee.getGenome();
        final IAlleleBeeEffect effect = genome.getEffect();
        if (!(effect instanceof IAlleleBeeAcceleratableEffect)) {
            effectData[0] = effect.validateStorage(effectData[0]);
            effect.doEffect(genome, effectData[0], this);
        }

        if (!effect.isCombinable()) return;

        final IAlleleBeeEffect secondary = (IAlleleBeeEffect) genome.getInactiveAllele(EnumBeeChromosome.EFFECT);
        if (!secondary.isCombinable()) return;

        if (!(secondary instanceof IAlleleBeeAcceleratableEffect)) {
            effectData[1] = secondary.validateStorage(effectData[1]);
            secondary.doEffect(genome, effectData[1], this);
        }
    }

    private void doAcceleratedEffects() {
        final IBeeGenome genome = usedQueenBee.getGenome();
        final IAlleleBeeEffect effect = genome.getEffect();
        if (effect instanceof IAlleleBeeAcceleratableEffect acceleratable) {
            effectData[0] = effect.validateStorage(effectData[0]);
            effectData[0] = acceleratable.doEffectAccelerated(
                genome,
                effectData[0],
                this,
                usedBeeLife
                    / (effect instanceof AlleleEffectThrottled throttled ? (float) throttled.getThrottle() : 1f));
        }

        if (!effect.isCombinable()) return;

        final IAlleleBeeEffect secondary = (IAlleleBeeEffect) genome.getInactiveAllele(EnumBeeChromosome.EFFECT);
        if (!secondary.isCombinable()) return;

        if (secondary instanceof IAlleleBeeAcceleratableEffect acceleratable) {
            effectData[1] = secondary.validateStorage(effectData[1]);
            effectData[1] = acceleratable.doEffectAccelerated(
                genome,
                effectData[1],
                this,
                usedBeeLife
                    / (secondary instanceof AlleleEffectThrottled throttled ? (float) throttled.getThrottle() : 1f));
        }
    }

    @Override
    public boolean isItemValidForSlot(int index, ItemStack stack) {
        if (stack == null) return false;
        if (index < getInputSlot()) return true;
        if (index == getQueenSlotIndex()) return acceptsQueenSlot(stack);
        if (index == getDroneSlotIndex()) return acceptsDroneSlot(stack);
        return false;
    }

    @Override
    public boolean allowPutStack(IGregTechTileEntity tile, int index, ForgeDirection side, ItemStack stack) {
        return super.allowPutStack(tile, index, side, stack) && isItemValidForSlot(index, stack);
    }

    @Override
    public void setInventorySlotContents(int index, ItemStack stack) {
        if (index == getQueenSlotIndex() && stack != null
            && getBaseMetaTileEntity() != null
            && getBaseMetaTileEntity().isClientSide()) {
            usedQueen = stack.copy();
        }
        super.setInventorySlotContents(index, stack);
    }

    @Override
    public int getCapacity() {
        return 0;
    }

    @Override
    public void onBlockDestroyed() {
        final IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (tile != null && tile.isServerSide()) {
            final List<ItemStack> drops = new ArrayList<>();
            final int outputStart = getOutputSlot();
            for (int i = 0; i < OUTPUT_SLOT_COUNT; ++i) {
                final ItemStack stack = getStackInSlot(outputStart + i);
                if (!GTUtility.isStackInvalid(stack)) {
                    drops.add(stack.copy());
                    setInventorySlotContents(outputStart + i, null);
                }
            }
            if (perBeeTickMode || !tile.isActive()) {
                for (ItemStack queued : mOutputQueue) {
                    if (!GTUtility.isStackInvalid(queued)) drops.add(queued.copy());
                }
            }
            if (usedQueen != null && (tile.isActive() || perBeeTickMode)) {
                drops.add(usedQueen.copy());
            }
            if (!drops.isEmpty()) {
                GTUtility
                    .dropItemsOrClusters(tile.getWorld(), tile.getXCoord(), tile.getYCoord(), tile.getZCoord(), drops);
            }
        }
        mOutputQueue.clear();
        usedQueen = null;
        usedQueenBee = null;
        super.onBlockDestroyed();
    }

    @Override
    public String[] getDescription() {
        return new String[] {
            // #tr gtnr.basic_industrial_apiary.tagline
            // # HV Industrial Apiary without upgrade slots
            // # zh_CN 无升级槽的 HV 级基础工业蜂箱
            StatCollector.translateToLocal("gtnr.basic_industrial_apiary.tagline"),
            // #tr gtnr.basic_industrial_apiary.formula_header
            // # Effective production chance (percent): 2.8 * b^0.52 * (p + t)^0.52 * s^0.37
            // # zh_CN 有效产出概率（百分比）：2.8 * b^0.52 * (p + t)^0.52 * s^0.37
            StatCollector.translateToLocal("gtnr.basic_industrial_apiary.formula_header"),
            // #tr gtnr.basic_industrial_apiary.formula_params
            // # Fixed parameters: p = 1, t = 4; outputs every bee tick (27.5s) at %s EU/t
            // # zh_CN 固定参数：p = 1，t = 4；每蜜蜂刻（27.5 秒）实时产出，耗电 %s EU/t
            StatCollector.translateToLocalFormatted("gtnr.basic_industrial_apiary.formula_params", BASE_EUT_USAGE),
            // #tr gtnr.basic_industrial_apiary.output_stack
            // # Each output slot stacks up to %s items
            // # zh_CN 每个输出槽最高堆叠 %s 个物品
            StatCollector
                .translateToLocalFormatted("gtnr.basic_industrial_apiary.output_stack", OUTPUT_SLOT_STACK_LIMIT),
            // #tr gtnr.basic_industrial_apiary.specialty
            // # Allows all specialty products regardless of climate or jubilance restrictions
            // # zh_CN 允许无视气候与喜悦限制产出所有特殊产物（含巨型蜂箱专属蜜蜂）
            StatCollector.translateToLocal("gtnr.basic_industrial_apiary.specialty"),
            // #tr gtnr.basic_industrial_apiary.automation
            // # Built-in full auto-cycling for queens, princesses, and drones
            // # zh_CN 内置完整自动循环（自动回填蜂后、公主蜂与雄蜂）
            StatCollector.translateToLocal("gtnr.basic_industrial_apiary.automation") };
    }

    @Override
    protected boolean useMui2() {
        return true;
    }

    @Override
    public ModularPanel buildUI(PosGuiData guiData, PanelSyncManager syncManager, UISettings uiSettings) {
        return new BasicIndustrialApiaryGui(this, getUIProperties()).build(guiData, syncManager, uiSettings);
    }

    @Override
    public void getWailaBody(ItemStack itemStack, List<String> currenttip, IWailaDataAccessor accessor,
        IWailaConfigHandler config) {
        super.getWailaBody(itemStack, currenttip, accessor, config);
        final NBTTagCompound tag = accessor.getNBTData();
        if (tag.hasKey("queen")) {
            currenttip.add(
                StatCollector.translateToLocalFormatted(
                    "GT5U.waila.industrial_apiary.current_queen",
                    StatCollector.translateToLocal(tag.getString("queen"))));
        }
        if (tag.hasKey("queenHealth") && tag.hasKey("queenMaxHealth")) {
            // #tr gtnr.waila.basic_industrial_apiary.queen_life
            // # Queen Life: %s / %s
            // # zh_CN 蜂后寿命：%s / %s
            currenttip.add(
                StatCollector.translateToLocalFormatted(
                    "gtnr.waila.basic_industrial_apiary.queen_life",
                    tag.getInteger("queenHealth"),
                    tag.getInteger("queenMaxHealth")));
        }
        if (tag.hasKey("dummyProduction")) {
            currenttip.add(
                StatCollector.translateToLocalFormatted(
                    "GT5U.waila.industrial_apiary.effective_production",
                    String.format("b^0.52 * %.2f", tag.getFloat("dummyProduction"))));
        }
        if (tag.hasKey("errors")) {
            final NBTTagCompound errorNbt = tag.getCompoundTag("errors");
            for (int i = 0; i < errorNbt.getInteger("size"); i++) {
                currenttip.add(
                    StatCollector.translateToLocalFormatted(
                        "GT5U.waila.industrial_apiary.error",
                        StatCollector.translateToLocal("for." + errorNbt.getString("e" + i))));
            }
        }
    }

    @Override
    public void getWailaNBTData(EntityPlayerMP player, TileEntity tile, NBTTagCompound tag, World world, int x, int y,
        int z) {
        super.getWailaNBTData(player, tile, tag, world, x, y, z);
        if (usedQueen != null) {
            final IBee bee = beeRoot.getMember(usedQueen);
            if (bee != null) {
                final IBeeGenome genome = bee.getGenome();
                tag.setString(
                    "queen",
                    genome.getPrimary()
                        .getUnlocalizedName());
                if (beeRoot.isMember(usedQueen, EnumBeeType.QUEEN.ordinal())) {
                    tag.setInteger("queenHealth", bee.getHealth());
                    tag.setInteger("queenMaxHealth", bee.getMaxHealth());
                }
                float prodModifier = getProductionModifier(genome, 0f);
                prodModifier += beeRoot.getBeekeepingMode(world)
                    .getBeeModifier()
                    .getProductionModifier(genome, prodModifier);
                final float dummyProduction = 100f * effectiveProductionChance(0.01f, genome.getSpeed(), prodModifier);
                tag.setFloat("dummyProduction", dummyProduction);
            }
        }
        if (hasErrors()) {
            final NBTTagCompound errorNbt = new NBTTagCompound();
            int errorCounter = 0;
            for (IErrorState error : mErrorStates) {
                errorNbt.setString("e" + errorCounter++, error.getDescription());
            }
            errorNbt.setInteger("size", errorCounter);
            tag.setTag("errors", errorNbt);
        }

        getWailaNBTTagWithItems(
            mOutputQueue.stream()
                .limit(mOutputItems.length)
                .toArray(ItemStack[]::new),
            "outputRecipeItems",
            tag);
    }

    @Override
    public Iterable<IBeeModifier> getBeeModifiers() {
        return Collections.singletonList(this);
    }

    @Override
    public Iterable<IBeeListener> getBeeListeners() {
        return Collections.singletonList(this);
    }

    @Override
    public IBeeHousingInventory getBeeInventory() {
        return this;
    }

    @Override
    public IBeekeepingLogic getBeekeepingLogic() {
        return DUMMY_LOGIC;
    }

    @Override
    public int getBlockLightValue() {
        return getBaseMetaTileEntity().getLightLevelAtSide(ForgeDirection.UP);
    }

    @Override
    public boolean canBlockSeeTheSky() {
        return getBaseMetaTileEntity().getSkyAtSide(ForgeDirection.UP);
    }

    @Override
    public World getWorld() {
        return getBaseMetaTileEntity().getWorld();
    }

    @Override
    public GameProfile getOwner() {
        if (owner == null) {
            owner = new GameProfile(getBaseMetaTileEntity().getOwnerUuid(), getBaseMetaTileEntity().getOwnerName());
        }
        return owner;
    }

    @Override
    public Vec3 getBeeFXCoordinates() {
        return Vec3.createVectorHelper(
            getBaseMetaTileEntity().getXCoord() + 0.5,
            getBaseMetaTileEntity().getYCoord() + 0.5,
            getBaseMetaTileEntity().getZCoord() + 0.5);
    }

    @Override
    public BiomeGenBase getBiome() {
        return getBaseMetaTileEntity().getBiome();
    }

    @Override
    public EnumTemperature getTemperature() {
        if (BiomeHelper.isBiomeHellish(getBiome())) return EnumTemperature.HELLISH;
        final float biomeTemperature = getBiome().getFloatTemperature(
            getBaseMetaTileEntity().getXCoord(),
            getBaseMetaTileEntity().getYCoord(),
            getBaseMetaTileEntity().getZCoord());
        return EnumTemperature.getFromValue(biomeTemperature);
    }

    @Override
    public EnumHumidity getHumidity() {
        return EnumHumidity.getFromValue(getBiome().rainfall);
    }

    @Override
    public IErrorLogic getErrorLogic() {
        return this;
    }

    @Override
    public ChunkCoordinates getCoordinates() {
        return getBaseMetaTileEntity().getCoords();
    }

    @Override
    public ItemStack getQueen() {
        return getStackInSlot(getQueenSlotIndex());
    }

    @Override
    public ItemStack getDrone() {
        return getStackInSlot(getDroneSlotIndex());
    }

    @Override
    public void setQueen(ItemStack stack) {
        setInventorySlotContents(getQueenSlotIndex(), stack);
    }

    @Override
    public void setDrone(ItemStack stack) {
        setInventorySlotContents(getDroneSlotIndex(), stack);
    }

    @Override
    public boolean addProduct(ItemStack stack, boolean all) {
        if (GTUtility.isStackInvalid(stack)) return true;
        mOutputQueue.add(stack.copy());
        return true;
    }

    @Override
    public boolean setCondition(boolean condition, IErrorState errorState) {
        if (condition) mErrorStates.add(errorState);
        else mErrorStates.remove(errorState);
        return condition;
    }

    @Override
    public boolean contains(IErrorState errorState) {
        return mErrorStates.contains(errorState);
    }

    @Override
    public boolean hasErrors() {
        return !mErrorStates.isEmpty();
    }

    @Override
    public void clearErrors() {
        mErrorStates.clear();
    }

    @Override
    public void writeData(DataOutputStream data) throws IOException {
        data.writeInt(mErrorStates.size());
        for (IErrorState state : mErrorStates) data.writeUTF(state.getUniqueName());
    }

    @Override
    public void readData(DataInputStream data) throws IOException {
        mErrorStates.clear();
        for (int i = data.readInt(); i > 0; i--) {
            final IErrorState state = ForestryAPI.errorStateRegistry.getErrorState(data.readUTF());
            if (state != null) mErrorStates.add(state);
        }
    }

    @Override
    public ImmutableSet<IErrorState> getErrorStates() {
        return ImmutableSet.copyOf(mErrorStates);
    }

    private boolean checkFlower(IBee bee) {
        final World world = getWorld();
        final String requiredType = bee.getGenome()
            .getFlowerProvider()
            .getFlowerType();

        if (flowerCoords != null) {
            final int x = flowerCoords.posX;
            final int y = flowerCoords.posY;
            final int z = flowerCoords.posZ;
            if (!flowerType.equals(requiredType) || !world.blockExists(x, y, z)) {
                return findFlower(bee, requiredType);
            }
            if (world.getBlock(x, y, z) != flowerBlock || world.getBlockMetadata(x, y, z) != flowerBlockMeta) {
                if (!FlowerManager.flowerRegistry.isAcceptedFlower(requiredType, world, x, y, z)) {
                    return findFlower(bee, requiredType);
                }
                flowerBlock = world.getBlock(x, y, z);
                flowerBlockMeta = world.getBlockMetadata(x, y, z);
            }
            return true;
        }
        return findFlower(bee, requiredType);
    }

    private boolean findFlower(IBee bee, String requiredType) {
        flowerCoords = FlowerManager.flowerRegistry.getAcceptedFlowerCoordinates(this, bee, requiredType);
        if (flowerCoords != null) {
            flowerBlock = getWorld().getBlock(flowerCoords.posX, flowerCoords.posY, flowerCoords.posZ);
            flowerBlockMeta = getWorld().getBlockMetadata(flowerCoords.posX, flowerCoords.posY, flowerCoords.posZ);
            flowerType = requiredType;
            return true;
        }
        return false;
    }

    private boolean canWork(ItemStack queen) {
        clearErrors();
        if (queen == null) return true;
        if (beeRoot.isMember(queen, EnumBeeType.PRINCESS.ordinal())) return true;
        final IBee bee = beeRoot.getMember(queen);
        if (bee == null) return false;
        for (IErrorState err : bee.getCanWork(this)) setCondition(true, err);
        setCondition(!checkFlower(bee), EnumErrorCode.NO_FLOWER);
        return !hasErrors();
    }

    private boolean canWork() {
        clearErrors();
        final EnumBeeType beeType = beeRoot.getType(getQueen());
        if (beeType == EnumBeeType.PRINCESS) {
            setCondition(!beeRoot.isDrone(getDrone()), EnumErrorCode.NO_DRONE);
            return !hasErrors();
        }
        if (beeType == EnumBeeType.QUEEN) {
            final IBee bee = beeRoot.getMember(getQueen());
            if (bee == null) {
                setCondition(true, EnumErrorCode.NO_QUEEN);
                return false;
            }
            for (IErrorState err : bee.getCanWork(this)) setCondition(true, err);
            setCondition(!checkFlower(bee), EnumErrorCode.NO_FLOWER);
            return !hasErrors();
        }
        setCondition(true, EnumErrorCode.NO_QUEEN);
        return false;
    }

    @Override
    public float getTerritoryModifier(IBeeGenome genome, float currentModifier) {
        return 1f;
    }

    @Override
    public float getMutationModifier(IBeeGenome genome, IBeeGenome mate, float currentModifier) {
        return 1f;
    }

    @Override
    public float getLifespanModifier(IBeeGenome genome, IBeeGenome mate, float currentModifier) {
        return 1f;
    }

    @Override
    public float getProductionModifier(IBeeGenome genome, float currentModifier) {
        return PRODUCTION_MODIFIER;
    }

    @Override
    public float getFloweringModifier(IBeeGenome genome, float currentModifier) {
        return 1f;
    }

    @Override
    public float getGeneticDecay(IBeeGenome genome, float currentModifier) {
        return 1f;
    }

    @Override
    public boolean isSealed() {
        return false;
    }

    @Override
    public boolean isSelfLighted() {
        return false;
    }

    @Override
    public boolean isSelfUnlighted() {
        return false;
    }

    @Override
    public boolean isSunlightSimulated() {
        return false;
    }

    @Override
    public boolean isHellish() {
        return getBiome() == BiomeGenBase.hell;
    }

    @Override
    public void wearOutEquipment(int amount) {}

    @Override
    public void onQueenDeath() {}

    @Override
    public boolean onPollenRetrieved(IIndividual pollen) {
        return false;
    }

    private static ITexture overlay(IIconContainer base, IIconContainer glow) {
        return TextureFactory.of(
            TextureFactory.of(base),
            TextureFactory.builder()
                .addIcon(glow)
                .glow()
                .build());
    }

    private static final class DummyBeekeepingLogic implements IBeekeepingLogic {

        @Override
        public boolean canWork() {
            return true;
        }

        @Override
        public void doWork() {}

        @Override
        public void syncToClient() {}

        @Override
        public void syncToClient(EntityPlayerMP player) {}

        @Override
        public int getBeeProgressPercent() {
            return 0;
        }

        @Override
        public boolean canDoBeeFX() {
            return false;
        }

        @Override
        public void doBeeFX() {}

        @Override
        public void readFromNBT(NBTTagCompound tag) {}

        @Override
        public void writeToNBT(NBTTagCompound tag) {}
    }
}
