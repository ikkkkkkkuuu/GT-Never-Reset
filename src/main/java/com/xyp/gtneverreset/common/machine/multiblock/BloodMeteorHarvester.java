package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlock;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlockUnlocalizedName;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.transpose;
import static gregtech.api.enums.HatchElement.Energy;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.Maintenance;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_ORE_FACTORY;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_ORE_FACTORY_ACTIVE;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTStructureUtility.ofFrame;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.StatCollector;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.gtnhlib.blockpos.BlockPos;
import com.gtnewhorizon.structurelib.alignment.IAlignmentLimits;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.api.machine.MultiblockTooltipSource;
import com.xyp.gtneverreset.common.machine.tooltip.AutoMultiblockTooltipBuilder;
import com.xyp.gtneverreset.common.world.BloodMeteorSite;
import com.xyp.gtneverreset.common.world.BloodMeteorSite.MeteorBlock;
import com.xyp.gtneverreset.compat.bloodmagic.BloodMeteorAdapter;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;
import com.xyp.gtnrlib.mod.ModList;

import gregtech.api.casing.Casings;
import gregtech.api.enums.Materials;
import gregtech.api.enums.TierEU;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase;
import gregtech.api.metatileentity.implementations.MTEHatchInputBus;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.recipe.check.SimpleCheckRecipeResult;
import gregtech.api.render.TextureFactory;
import gregtech.api.structure.error.StructureError;
import gregtech.api.structure.error.StructureErrors;
import gregtech.api.util.MultiblockTooltipBuilder;

@IMetaTileEntity.SkipGenerateDescription
public final class BloodMeteorHarvester extends MTEExtendedPowerMultiBlockBase<BloodMeteorHarvester>
    implements ISurvivalConstructable, MultiblockTooltipSource {

    private static final String PIECE = "main";
    private static final int OFFSET_X = 10, OFFSET_Y = 5, OFFSET_Z = 1;
    private static final int RITUAL_DEPTH = 9;
    private static final Casings CASING = Casings.RobustTungstenSteelMachineCasing;
    private static final int MAX_RADIUS = 32;
    private static final int FLIGHT_TIMEOUT = 650;
    private static final int WORK_TICKS = 20;
    private static final int EXTERNAL_RECHECK_TICKS = 20;
    private static final int BLOCKS_PER_TICK = 16;

    private static IStructureDefinition<BloodMeteorHarvester> createStructure() {
        return StructureDefinition.<BloodMeteorHarvester>builder()
            .addShape(PIECE, transpose(MultiblockStructureLoader.load("blood_meteor_harvester")))
            .addElement(
                'C',
                buildHatchAdder(BloodMeteorHarvester.class).atLeast(InputBus, OutputBus, Energy, Maintenance)
                    .casingIndex(CASING.getTextureId())
                    .hint(1)
                    .buildAndChain(CASING.asElement()))
            .addElement('T', CASING.asElement())
            .addElement('H', ofFrame(Materials.TungstenSteel))
            .addElement('P', ofBlock(BloodMeteorAdapter.largeBloodstoneBrick(), 0))
            .addElement('G', ofBlock(Blocks.glowstone, 0))
            .addElement('B', ofBlock(BloodMeteorAdapter.masterRitualStone(), 0))
            .addElement('W', ofBlockUnlocalizedName(ModList.BloodMagic.ID, "ritualStone", 1))
            .addElement('F', ofBlockUnlocalizedName(ModList.BloodMagic.ID, "ritualStone", 2))
            .addElement('E', ofBlockUnlocalizedName(ModList.BloodMagic.ID, "ritualStone", 3))
            .addElement('A', ofBlockUnlocalizedName(ModList.BloodMagic.ID, "ritualStone", 4))
            .addElement('D', ofBlockUnlocalizedName(ModList.BloodMagic.ID, "ritualStone", 5))
            .build();
    }

    private final Deque<MeteorBlock> pendingBlocks = new ArrayDeque<>();
    private final Deque<ItemStack> pendingDrops = new ArrayDeque<>();
    private Flight flight;

    private boolean waitingForExternalState;

    public BloodMeteorHarvester(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private BloodMeteorHarvester(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new BloodMeteorHarvester(mName);
    }

    @Override
    public void onRemoval() {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (tile.getWorld() instanceof WorldServer world) {
            for (ItemStack stack : pendingDrops) {
                world.spawnEntityInWorld(
                    new EntityItem(
                        world,
                        tile.getXCoord() + 0.5,
                        tile.getYCoord() + 0.5,
                        tile.getZCoord() + 0.5,
                        stack));
            }
            pendingDrops.clear();
        }
        super.onRemoval();
    }

    @Override
    protected IAlignmentLimits getInitialAlignmentLimits() {
        return (direction, rotation, flip) -> direction.offsetY == 0 && rotation.isNotRotated() && flip.isNotFlipped();
    }

    @Override
    public IStructureDefinition<BloodMeteorHarvester> getStructureDefinition() {
        return StructureHolder.DEFINITION;
    }

    @Override
    public void construct(ItemStack stack, boolean hintsOnly) {
        buildPiece(PIECE, stack, hintsOnly, OFFSET_X, OFFSET_Y, OFFSET_Z);
    }

    @Override
    public int survivalConstruct(ItemStack stack, int budget, ISurvivalBuildEnvironment environment) {
        if (mMachine) return -1;
        return survivalBuildPiece(PIECE, stack, OFFSET_X, OFFSET_Y, OFFSET_Z, budget, environment, false, true);
    }

    @Override
    public void checkMachine(IGregTechTileEntity tile, ItemStack stack, List<StructureError> errors) {
        if (!checkPiece(PIECE, OFFSET_X, OFFSET_Y, OFFSET_Z, errors)) return;
        collectTooltipStructureRequirements(errors);
    }

    @Override
    public void collectTooltipStructureRequirements(List<StructureError> errors) {
        checkHasInputBus(errors);
        checkHasOutputBus(errors);
        checkOneEnergyHatch(errors);
        checkOneMaintenanceHatch(errors);
        if (mInputBusses.stream()
            .anyMatch(bus -> bus.getClass() != MTEHatchInputBus.class)) {
            // #tr GT5U.gui.text.structure_error.blood_meteor_input
            // # Use a standard item input bus.
            // # zh_CN 请使用普通物品输入总线。
            errors.add(StructureErrors.of("GT5U.gui.text.structure_error.blood_meteor_input"));
        }
    }

    @Override
    protected boolean shouldCheckRecipeThisTick(long tick) {
        // GT's normal recipe scheduling follows hatches, so it cannot see changes to the ritual site or Soul Network.
        return super.shouldCheckRecipeThisTick(tick) || waitingForExternalState && tick % EXTERNAL_RECHECK_TICKS == 0;
    }

    @Override
    public CheckRecipeResult checkProcessing() {
        waitingForExternalState = false;
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (!(tile.getWorld() instanceof WorldServer world)) return CheckRecipeResultRegistry.NO_RECIPE;
        if (!flushDrops()) {
            waitingForExternalState = true;
            return CheckRecipeResultRegistry.ITEM_OUTPUT_FULL;
        }

        EntityPlayerMP owner = findOwner(world, tile);
        if (owner == null) {
            waitingForExternalState = true;
            // #tr GT5U.gui.text.recipe_result.blood_meteor_owner
            // # The machine owner must be online in this dimension.
            // # zh_CN 机器所有者须在线且位于当前维度。
            return SimpleCheckRecipeResult.ofFailure("blood_meteor_owner");
        }
        if (getMaxInputVoltage() < TierEU.IV) {
            return CheckRecipeResultRegistry.insufficientVoltage(TierEU.IV);
        }
        if (!pendingBlocks.isEmpty()) {
            if (!pendingBlocks.getFirst()
                .isLoaded(world)) return siteUnavailable();
            return startWork();
        }
        if (flight != null) {
            if (flight.expires() >= world.getTotalWorldTime()) {
                waitingForExternalState = true;
                // #tr GT5U.gui.text.recipe_result.blood_meteor_falling
                // # Waiting for the meteor to land.
                // # zh_CN 等待陨石落地。
                return SimpleCheckRecipeResult.ofFailure("blood_meteor_falling");
            }
            flight = null;
            markDirty();
        }
        if (!ModList.BloodMagic.isModLoaded() || !BloodMeteorAdapter.isRitualEnabled()) {
            // #tr GT5U.gui.text.recipe_result.blood_meteor_disabled
            // # The Mark of the Falling Tower is disabled.
            // # zh_CN 血魔法坠星仪式已禁用。
            return SimpleCheckRecipeResult.ofFailure("blood_meteor_disabled");
        }

        Offering offering = findOffering(null);
        if (offering == null) return CheckRecipeResultRegistry.NO_RECIPE;
        if (!BloodMeteorAdapter.canPay(owner, offering.stack())) {
            waitingForExternalState = true;
            // #tr GT5U.gui.text.recipe_result.blood_meteor_lp
            // # Insufficient LP in the machine owner's Soul Network.
            // # zh_CN 机器所有者的灵魂网络 LP 不足。
            return SimpleCheckRecipeResult.ofFailure("blood_meteor_lp");
        }
        BloodMeteorSite site = landingSite(world, tile, offering.stack());
        if (site == null || !site.ready(world, owner)) return siteUnavailable();
        return startWork();
    }

    @Override
    public boolean onRunningTick(ItemStack stack) {
        if (!super.onRunningTick(stack)) return false;
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (!(tile.getWorld() instanceof WorldServer world)) return true;
        EntityPlayerMP owner = findOwner(world, tile);
        if (owner == null) return true;
        if (!pendingBlocks.isEmpty() || !pendingDrops.isEmpty()) {
            harvest(world, owner);
        } else if (mProgresstime == 0 && flight == null && BloodMeteorAdapter.isRitualEnabled()) {
            launch(world, tile, owner);
        }
        return true;
    }

    public void onMeteorImpact(UUID id, WorldServer world, int x, int y, int z) {
        if (flight == null || !id.equals(flight.id())) return;
        Flight landed = flight;
        flight = null;
        markDirty();

        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (tile.getWorld() != world || !tile.isAllowedToWork()
            || landed.expires() < world.getTotalWorldTime()
            || !BloodMeteorAdapter.isRitualEnabled()
            || !checkStructure(true, tile)
            || getMaxInputVoltage() < TierEU.IV) return;
        EntityPlayerMP owner = findOwner(world, tile);
        if (owner == null || !landed.owner()
            .equals(owner.getUniqueID())) return;
        Offering offering = findOffering(landed.offering());
        if (offering == null || !BloodMeteorAdapter.canPay(owner, offering.stack())) return;
        BlockPos center = ritualCenter(tile);
        if (x != center.x || z != center.z || y < center.y) return;
        BloodMeteorSite site = new BloodMeteorSite(
            x,
            y,
            z,
            BloodMeteorAdapter.radius(offering.stack()),
            world.getBlock(x, y, z));

        List<MeteorBlock> placed;
        try {
            placed = site.place(
                world,
                owner,
                rule -> BloodMeteorAdapter.place(world, x, y, z, landed.offering(), rule),
                () -> consumeOffering(owner, offering, landed.offering()));
        } catch (RuntimeException failure) {
            GTNeverReset.LOG.error("failed to place a Blood Magic meteor at {}, {}, {}", x, y, z, failure);
            tile.disableWorking();
            return;
        }
        placed.stream()
            .sorted(
                Comparator.comparingInt(MeteorBlock::y)
                    .reversed())
            .forEachOrdered(pendingBlocks::addLast);
        if (!placed.isEmpty()) markDirty();
    }

    private CheckRecipeResult startWork() {
        mMaxProgresstime = WORK_TICKS;
        lEUt = -TierEU.RECIPE_IV;
        mEfficiency = Math
            .max(1000, getMaxEfficiency(getControllerSlot()) - (getIdealStatus() - getRepairStatus()) * 1000);
        mEfficiencyIncrease = 10000;
        return CheckRecipeResultRegistry.SUCCESSFUL;
    }

    private void launch(WorldServer world, IGregTechTileEntity tile, EntityPlayerMP owner) {
        Offering offering = findOffering(null);
        if (offering == null || !BloodMeteorAdapter.canPay(owner, offering.stack())) return;
        BloodMeteorSite site = landingSite(world, tile, offering.stack());
        if (site == null || !site.ready(world, owner)) return;
        ItemStack focus = offering.stack()
            .copy();
        focus.stackSize = 1;
        UUID id = BloodMeteorAdapter.launch(
            world,
            site.x(),
            world.getActualHeight() + 1,
            site.z(),
            tile.getXCoord(),
            tile.getYCoord(),
            tile.getZCoord(),
            focus);
        if (id != null) {
            flight = new Flight(id, owner.getUniqueID(), focus, world.getTotalWorldTime() + FLIGHT_TIMEOUT);
            markDirty();
        }
    }

    private void harvest(WorldServer world, EntityPlayerMP owner) {
        for (int index = 0; index < BLOCKS_PER_TICK && flushDrops() && !pendingBlocks.isEmpty(); index++) {
            MeteorBlock block = pendingBlocks.getFirst();
            if (!block.isLoaded(world)) return;
            pendingBlocks.removeFirst();
            List<ItemStack> drops = block.mine(world, owner);
            if (drops == null) continue;
            for (ItemStack drop : drops) {
                if (drop != null && drop.stackSize > 0) pendingDrops.addLast(drop);
            }
        }
    }

    private boolean flushDrops() {
        while (!pendingDrops.isEmpty()) {
            ItemStack stack = pendingDrops.getFirst();
            int initialSize = stack.stackSize;
            addOutputPartial(stack);
            if (stack.stackSize != initialSize) markDirty();
            if (stack.stackSize > 0) return false;
            pendingDrops.removeFirst();
        }
        return true;
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int colorIndex,
        boolean active, boolean redstone) {
        ITexture casing = CASING.getCasingTexture();
        if (side != facing) return new ITexture[] { casing };
        return new ITexture[] { casing, TextureFactory.builder()
            .addIcon(active ? OVERLAY_FRONT_ORE_FACTORY_ACTIVE : OVERLAY_FRONT_ORE_FACTORY)
            .extFacing()
            .build() };
    }

    @Override
    public MultiblockTooltipBuilder createTooltip() {
        return new AutoMultiblockTooltipBuilder().addAutoTooltipWithIntro(this)
            .toolTipFinisher();
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtnr.machine.blood_meteor_harvester.type
        // # Meteor Harvester
        // # zh_CN 坠星采掘机
        return StatCollector.translateToLocal("gtnr.machine.blood_meteor_harvester.type");
    }

    @Override
    public String getTooltipPath() {
        return "blood_meteor_harvester";
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        return Map.of("radius", MAX_RADIUS);
    }

    @Override
    public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        if (flight != null) tag.setTag("meteorFlight", flight.save());
        else tag.removeTag("meteorFlight");
        NBTTagList blocks = new NBTTagList();
        for (MeteorBlock block : pendingBlocks) {
            NBTTagCompound entry = new NBTTagCompound();
            entry.setIntArray("pos", new int[] { block.x(), block.y(), block.z() });
            entry.setString("block", Block.blockRegistry.getNameForObject(block.block()));
            entry.setInteger("meta", block.meta());
            blocks.appendTag(entry);
        }
        tag.setTag("meteorBlocks", blocks);
        NBTTagList drops = new NBTTagList();
        for (ItemStack drop : pendingDrops) drops.appendTag(drop.writeToNBT(new NBTTagCompound()));
        tag.setTag("meteorDrops", drops);
    }

    @Override
    public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        flight = Flight.load(tag.getCompoundTag("meteorFlight"));
        pendingBlocks.clear();
        NBTTagList blocks = tag.getTagList("meteorBlocks", 10);
        for (int i = 0; i < blocks.tagCount(); i++) {
            NBTTagCompound entry = blocks.getCompoundTagAt(i);
            int[] pos = entry.getIntArray("pos");
            Block block = Block.getBlockFromName(entry.getString("block"));
            if (pos.length == 3 && block != null) {
                pendingBlocks.addLast(new MeteorBlock(pos[0], pos[1], pos[2], block, entry.getInteger("meta")));
            }
        }
        pendingDrops.clear();
        NBTTagList drops = tag.getTagList("meteorDrops", 10);
        for (int i = 0; i < drops.tagCount(); i++) {
            ItemStack stack = ItemStack.loadItemStackFromNBT(drops.getCompoundTagAt(i));
            if (stack != null && stack.stackSize > 0) pendingDrops.addLast(stack);
        }
        mProgresstime = 0;
        mMaxProgresstime = 0;
    }

    @Override
    public boolean protectsExcessItem() {
        return true;
    }

    @Override
    public boolean supportsCraftingMEBuffer() {
        return false;
    }

    private static EntityPlayerMP findOwner(WorldServer world, IGregTechTileEntity tile) {
        UUID owner = tile.getOwnerUuid();
        if (owner == null) return null;
        return world.func_152378_a(owner) instanceof EntityPlayerMP player && !player.isDead ? player : null;
    }

    private Offering findOffering(ItemStack focus) {
        for (MTEHatchInputBus bus : mInputBusses) {
            if (!bus.isValid()) continue;
            for (int slot = 0; slot < bus.getSizeInventory(); slot++) {
                if (!bus.isValidSlot(slot)) continue;
                ItemStack stack = bus.getStackInSlot(slot);
                if (stack == null || stack.stackSize <= 0 || focus != null && !sameOffering(stack, focus)) continue;
                int radius = BloodMeteorAdapter.radius(stack);
                if (radius > 0 && radius <= MAX_RADIUS) return new Offering(bus, slot, stack);
            }
        }
        return null;
    }

    private static boolean consumeOffering(EntityPlayerMP owner, Offering offering, ItemStack focus) {
        if (!offering.bus()
            .isValid()) return false;
        ItemStack current = offering.bus()
            .getStackInSlot(offering.slot());
        if (current == null || current.stackSize <= 0
            || !sameOffering(current, focus)
            || !BloodMeteorAdapter.pay(owner, focus)) return false;
        offering.bus()
            .decrStackSize(offering.slot(), 1);
        offering.bus()
            .getBaseMetaTileEntity()
            .markDirty();
        return true;
    }

    private static boolean sameOffering(ItemStack actual, ItemStack expected) {
        return actual.isItemEqual(expected) && ItemStack.areItemStackTagsEqual(actual, expected);
    }

    private static BloodMeteorSite landingSite(WorldServer world, IGregTechTileEntity tile, ItemStack offering) {
        BlockPos center = ritualCenter(tile);
        return BloodMeteorSite.find(
            world,
            center.x,
            center.y,
            center.z,
            BloodMeteorAdapter.radius(offering),
            BloodMeteorAdapter.masterRitualStone());
    }

    private static BlockPos ritualCenter(IGregTechTileEntity tile) {
        ForgeDirection inward = tile.getBackFacing();
        return new BlockPos(
            tile.getXCoord() + inward.offsetX * RITUAL_DEPTH,
            tile.getYCoord(),
            tile.getZCoord() + inward.offsetZ * RITUAL_DEPTH);
    }

    private CheckRecipeResult siteUnavailable() {
        waitingForExternalState = true;
        // #tr GT5U.gui.text.recipe_result.blood_meteor_site
        // # The meteor needs a target in the Master Ritual Stone's column and a loaded, editable impact area.
        // # zh_CN 陨石须能撞到主仪式石所在列的方块，落区须已加载且允许编辑。
        return SimpleCheckRecipeResult.ofFailure("blood_meteor_site");
    }

    private record Offering(MTEHatchInputBus bus, int slot, ItemStack stack) {}

    private record Flight(UUID id, UUID owner, ItemStack offering, long expires) {

        private NBTTagCompound save() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setString("id", id.toString());
            tag.setString("owner", owner.toString());
            tag.setTag("offering", offering.writeToNBT(new NBTTagCompound()));
            tag.setLong("expires", expires);
            return tag;
        }

        private static Flight load(NBTTagCompound tag) {
            ItemStack offering = ItemStack.loadItemStackFromNBT(tag.getCompoundTag("offering"));
            if (offering == null) return null;
            try {
                return new Flight(
                    UUID.fromString(tag.getString("id")),
                    UUID.fromString(tag.getString("owner")),
                    offering,
                    tag.getLong("expires"));
            } catch (IllegalArgumentException ignored) {
                return null;
            }
        }
    }

    private static final class StructureHolder {

        private static final IStructureDefinition<BloodMeteorHarvester> DEFINITION = createStructure();
    }
}
