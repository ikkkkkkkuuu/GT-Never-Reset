package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlock;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.transpose;
import static gregtech.api.enums.HatchElement.InputHatch;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTUtility.validMTEList;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.annotation.Nonnull;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.MathHelper;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.gtnewhorizon.gtnhlib.blockpos.BlockPos;
import com.gtnewhorizon.structurelib.alignment.IAlignmentLimits;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.api.machine.MultiblockTooltipSource;
import com.xyp.gtneverreset.client.render.SunwellRenderer;
import com.xyp.gtneverreset.common.machine.tooltip.AutoMultiblockTooltipBuilder;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;
import com.xyp.gtneverreset.common.world.SunwellAura;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;
import com.xyp.gtnrlib.mod.ModList;
import com.xyp.gtnrlib.world.IBlockStateListener;
import com.xyp.gtnrlib.world.WorldListener;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEEnhancedMultiBlockBase;
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gregtech.api.render.TextureFactory;
import gregtech.api.structure.error.ErrorType;
import gregtech.api.structure.error.StructureError;
import gregtech.api.structure.error.StructureErrorRegistry;
import gregtech.api.structure.error.StructureErrors;
import gregtech.api.util.MultiblockTooltipBuilder;
import gregtech.api.util.shutdown.ShutDownReason;
import gregtech.api.util.shutdown.ShutDownReasonRegistry;
import gregtech.common.blocks.ItemMachines;
import thaumcraft.common.config.ConfigBlocks;
import vazkii.botania.common.block.ModBlocks;
import vazkii.botania.common.block.ModFluffBlocks;

@IMetaTileEntity.SkipGenerateDescription
public final class SunwellController extends MTEEnhancedMultiBlockBase<SunwellController>
    implements ISurvivalConstructable, MultiblockTooltipSource {

    private static final String PIECE = "main";
    private static final String NBT_WATER = "sunwellWater";
    private static final int HORIZONTAL_OFFSET = 5, VERTICAL_OFFSET = 2, DEPTH_OFFSET = 0;
    private static final int WELL_DISTANCE = 5;
    private static final int WATER_REQUIRED = 25_000;
    private static final int TICKS_PER_SECOND = 20;
    private static final int STRUCTURE_CHECK_INTERVAL = 5;
    private static final int FOOTPRINT_RADIUS = 5;
    private static final int CLIENT_FORMED_BIT = 32;
    public static final int CASING_TEXTURE_ID = (126 << 7) | 126;

    private static final int ARCANE_STONE_BRICK_META = 7;
    private static final IIconContainer FRONT = Textures.BlockIcons
        .custom(GTNeverReset.MODID, "iconsets/sunwell_front");

    public static boolean isAvailable() {
        return ModList.Thaumcraft.isModLoaded() && ModList.Botania.isModLoaded();
    }

    public static ITexture createCasingTexture() {
        return TextureFactory.of(ConfigBlocks.blockCosmeticSolid, ARCANE_STONE_BRICK_META);
    }

    private static IStructureDefinition<SunwellController> createStructure() {
        return StructureDefinition.<SunwellController>builder()
            .addShape(PIECE, transpose(MultiblockStructureLoader.load("sunwell")))
            .addElement('A', ofBlock(ConfigBlocks.blockCosmeticSolid, ARCANE_STONE_BRICK_META))
            .addElement('G', ofBlock(ConfigBlocks.blockCosmeticOpaque, 1))
            .addElement('C', ofBlock(ConfigBlocks.blockCosmeticSolid, 6))
            .addElement('K', ofBlock(ModFluffBlocks.sunnyQuartz, 1))
            .addElement('L', ofBlock(ModBlocks.manaGlass, 0))
            .addElement('P', ofBlock(ModBlocks.pylon, 0))
            .addElement(
                'X',
                buildHatchAdder(SunwellController.class).atLeast(InputHatch)
                    .hatchItemFilterAnd(
                        (machine, trigger) -> stack -> isWaterHatch(ItemMachines.getMetaTileEntity(stack)))
                    .adder(
                        (machine, tile, texture) -> isWaterHatch(tile.getMetaTileEntity())
                            && machine.addInputHatchToMachineList(tile, texture))
                    .casingIndex(CASING_TEXTURE_ID)
                    .hint(1)
                    .buildAndChain(ofBlock(ConfigBlocks.blockCosmeticSolid, ARCANE_STONE_BRICK_META)))
            .build();
    }

    private static boolean isWaterHatch(IMetaTileEntity hatch) {
        return hatch != null && hatch.getClass() == MTEHatchInput.class;
    }

    private int waterStored;
    private final IBlockStateListener structureChanges = pos -> structureNeedsCheck = true;
    private ForgeDirection watchedFacing;
    private boolean structureNeedsCheck;
    private boolean footprintLoaded;
    private boolean clientFormed;
    private int clientWaterBuckets;

    public SunwellController(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private SunwellController(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new SunwellController(mName);
    }

    @Override
    public void onFirstTick(IGregTechTileEntity tile) {
        super.onFirstTick(tile);
        if (tile.isClientSide()) trackClient(true);
    }

    @SideOnly(Side.CLIENT)
    private void trackClient(boolean present) {
        if (present) SunwellRenderer.INSTANCE.track(this);
        else SunwellRenderer.INSTANCE.untrack(this);
    }

    @Override
    public void onPostTick(IGregTechTileEntity tile, long tick) {
        if (!(tile.getWorld() instanceof WorldServer world)) {
            super.onPostTick(tile, tick);
            return;
        }
        watchStructure(tile, world);
        boolean wasLoaded = footprintLoaded;
        footprintLoaded = isFootprintLoaded(world);
        if (footprintLoaded && (!wasLoaded || structureNeedsCheck && tick % STRUCTURE_CHECK_INTERVAL == 0)) {
            structureNeedsCheck = false;
            checkStructure(true, tile);
        }
        super.onPostTick(tile, tick);
        SunwellAura.INSTANCE.setActive(world, this, canEmitAura());
    }

    @Override
    public void onUnload() {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (tile != null && tile.isClientSide()) trackClient(false);
        unwatchStructure();
        super.onUnload();
    }

    @Override
    public void onRemoval() {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (tile != null && tile.isClientSide()) trackClient(false);
        unwatchStructure();
        super.onRemoval();
    }

    // The magic blocks do not send GregTech machine updates when they are replaced.
    private void watchStructure(IGregTechTileEntity tile, WorldServer world) {
        ForgeDirection facing = tile.getFrontFacing();
        if (facing == watchedFacing) return;

        int centerX = MathHelper.floor_double(getWellX());
        int centerZ = MathHelper.floor_double(getWellZ());
        int floorY = tile.getYCoord() - 1;
        List<BlockPos> watched = new ArrayList<>();
        for (int x = centerX - FOOTPRINT_RADIUS; x <= centerX + FOOTPRINT_RADIUS; x++) {
            for (int z = centerZ - FOOTPRINT_RADIUS; z <= centerZ + FOOTPRINT_RADIUS; z++) {
                for (int y = floorY; y <= floorY + 3; y++) {
                    if (x == tile.getXCoord() && y == tile.getYCoord() && z == tile.getZCoord()) continue;
                    watched.add(new BlockPos(x, y, z));
                }
            }
        }
        WorldListener.INSTANCE.registerBlockStateListener(world, structureChanges, watched);
        watchedFacing = facing;
        structureNeedsCheck = true;
    }

    private void unwatchStructure() {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (tile != null && tile.getWorld() instanceof WorldServer world) {
            WorldListener.INSTANCE.unregisterBlockStateListener(world, structureChanges);
            SunwellAura.INSTANCE.setActive(world, this, false);
        }
        watchedFacing = null;
        footprintLoaded = false;
    }

    @Override
    protected IAlignmentLimits getInitialAlignmentLimits() {
        return (direction, rotation, flip) -> direction.offsetY == 0 && rotation.isNotRotated() && flip.isNotFlipped();
    }

    @Override
    public IStructureDefinition<SunwellController> getStructureDefinition() {
        return StructureHolder.DEFINITION;
    }

    @Override
    public void construct(ItemStack stack, boolean hintsOnly) {
        buildPiece(PIECE, stack, hintsOnly, HORIZONTAL_OFFSET, VERTICAL_OFFSET, DEPTH_OFFSET);
    }

    @Override
    public int survivalConstruct(ItemStack stack, int budget, ISurvivalBuildEnvironment environment) {
        if (mMachine) return -1;
        return survivalBuildPiece(
            PIECE,
            stack,
            HORIZONTAL_OFFSET,
            VERTICAL_OFFSET,
            DEPTH_OFFSET,
            budget,
            environment,
            false,
            true);
    }

    @Override
    public void checkMachine(IGregTechTileEntity tile, ItemStack stack, List<StructureError> errors) {
        if (!isFootprintLoaded(tile.getWorld())) {
            errors.add(StructureErrorRegistry.UNKNOWN_STRUCTURE_ERROR);
            return;
        }
        if (checkPiece(PIECE, HORIZONTAL_OFFSET, VERTICAL_OFFSET, DEPTH_OFFSET, errors)) {
            collectTooltipStructureRequirements(errors);
        }
    }

    @Override
    public void collectTooltipStructureRequirements(List<StructureError> errors) {
        if (!StructureTooltipHooks.onCheckHatches(this, 1, 2, InputHatch) && mInputHatches.isEmpty()) {
            errors.add(StructureErrors.hatchCount(ErrorType.TOO_FEW, InputHatch, 0, 1));
        }
    }

    @Override
    protected void runMachine(IGregTechTileEntity tile, long tick) {
        boolean enabled = footprintLoaded && tile.isAllowedToWork();
        if (enabled && waterStored < WATER_REQUIRED && tick % TICKS_PER_SECOND == 0) {
            fillBasin(tile);
        }
        mProgresstime = 0;
        mMaxProgresstime = enabled && waterStored == WATER_REQUIRED ? 1 : 0;
    }

    @Override
    public void stopMachine(@Nonnull ShutDownReason reason) {
        if (reason == ShutDownReasonRegistry.STRUCTURE_INCOMPLETE) {
            // A repaired well resumes only if the operator left it enabled.
            mProgresstime = 0;
            mMaxProgresstime = 0;
            return;
        }
        super.stopMachine(reason);
    }

    private void fillBasin(IGregTechTileEntity tile) {
        for (MTEHatchInput hatch : validMTEList(mInputHatches)) {
            FluidStack water = new FluidStack(FluidRegistry.WATER, WATER_REQUIRED - waterStored);
            FluidStack drained = hatch.drain(ForgeDirection.UNKNOWN, water, true);
            if (drained == null || drained.amount <= 0) continue;
            waterStored += drained.amount;
            tile.markDirty();
            if (waterStored >= WATER_REQUIRED) break;
        }
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int colorIndex,
        boolean active, boolean redstone) {
        ITexture casing = Textures.BlockIcons.getCasingTextureForId(CASING_TEXTURE_ID);
        if (side != facing) return new ITexture[] { casing };
        var front = TextureFactory.builder()
            .addIcon(FRONT)
            .extFacing();
        if (active) front.glow();
        return new ITexture[] { casing, front.build() };
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.sunwell.name";
    }

    @Override
    public MultiblockTooltipBuilder createTooltip() {
        return new AutoMultiblockTooltipBuilder().addAutoTooltipWithIntro(this)
            .toolTipFinisher();
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtnr.machine.sunwell.type
        // # Magical Spring
        // # zh_CN 魔法泉井
        return StatCollector.translateToLocal("gtnr.machine.sunwell.type");
    }

    @Override
    public String getTooltipPath() {
        return "sunwell";
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        return Map.of("radius", SunwellAura.RADIUS, "water", WATER_REQUIRED);
    }

    @Override
    public boolean onRightclick(IGregTechTileEntity tile, EntityPlayer player) {
        if (tile.isServerSide() && mMachine && waterStored < WATER_REQUIRED) {
            // #tr gtnr.machine.sunwell.filling
            // # Sunwell water: %s / %s mB
            // # zh_CN 太阳之井注水进度：%s / %s mB
            player.addChatMessage(
                new ChatComponentTranslation("gtnr.machine.sunwell.filling", waterStored, WATER_REQUIRED));
        }
        return super.onRightclick(tile, player);
    }

    @Override
    public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        tag.setInteger(NBT_WATER, waterStored);
    }

    @Override
    public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        waterStored = Math.max(0, Math.min(WATER_REQUIRED, tag.getInteger(NBT_WATER)));
        mMaxProgresstime = 0;
    }

    @Override
    public byte getUpdateData() {
        return (byte) ((mMachine ? CLIENT_FORMED_BIT : 0) | (waterStored + 999) / 1000);
    }

    @Override
    public void onValueUpdate(byte value) {
        clientFormed = (value & CLIENT_FORMED_BIT) != 0;
        clientWaterBuckets = value & (CLIENT_FORMED_BIT - 1);
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (tile != null && tile.isClientSide()) trackClient(true);
    }

    @Override
    public boolean getDefaultHasMaintenanceChecks() {
        return false;
    }

    @Override
    public boolean supportsPowerPanel() {
        return false;
    }

    public int getWaterStored() {
        return waterStored;
    }

    public boolean canEmitAura() {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        return footprintLoaded && mMachine
            && waterStored == WATER_REQUIRED
            && tile != null
            && !tile.isDead()
            && tile.isAllowedToWork()
            && tile.isActive();
    }

    public boolean hasVisibleWater() {
        return clientFormed && clientWaterBuckets > 0;
    }

    public double getBasinFill() {
        return Math.min(1.0, clientWaterBuckets * 1000.0 / WATER_REQUIRED);
    }

    public double getWellX() {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        return tile.getXCoord() + tile.getBackFacing().offsetX * WELL_DISTANCE + 0.5;
    }

    public double getWellY() {
        return getBaseMetaTileEntity().getYCoord() + 0.5;
    }

    public double getWellZ() {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        return tile.getZCoord() + tile.getBackFacing().offsetZ * WELL_DISTANCE + 0.5;
    }

    private boolean isFootprintLoaded(World world) {
        int x = MathHelper.floor_double(getWellX());
        int z = MathHelper.floor_double(getWellZ());
        for (int chunkX = (x - FOOTPRINT_RADIUS) >> 4; chunkX <= (x + FOOTPRINT_RADIUS) >> 4; chunkX++) {
            for (int chunkZ = (z - FOOTPRINT_RADIUS) >> 4; chunkZ <= (z + FOOTPRINT_RADIUS) >> 4; chunkZ++) {
                if (!world.getChunkProvider()
                    .chunkExists(chunkX, chunkZ)) return false;
            }
        }
        return true;
    }

    private static final class StructureHolder {

        private static final IStructureDefinition<SunwellController> DEFINITION = createStructure();
    }
}
