package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlock;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.transpose;
import static gregtech.api.enums.HatchElement.Energy;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.InputHatch;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.enums.HatchElement.OutputHatch;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTStructureUtility.ofSheetMetal;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.gtnhlib.blockpos.BlockPos;
import com.gtnewhorizon.structurelib.alignment.IAlignmentLimits;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.api.machine.MultiblockTooltipSource;
import com.xyp.gtneverreset.client.render.OrbitalRingRenderer;
import com.xyp.gtneverreset.common.block.blocks.BlockMaterialCasings;
import com.xyp.gtneverreset.common.machine.tooltip.AutoMultiblockTooltipBuilder;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;
import com.xyp.gtnrlib.world.IBlockStateListener;
import com.xyp.gtnrlib.world.WorldListener;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.GTMod;
import gregtech.api.GregTechAPI;
import gregtech.api.casing.Casings;
import gregtech.api.enums.HatchElement;
import gregtech.api.enums.Materials;
import gregtech.api.enums.Mods;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEEnhancedMultiBlockBase;
import gregtech.api.render.TextureFactory;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.MultiblockTooltipBuilder;

@IMetaTileEntity.SkipGenerateDescription
public final class OrbitalRingController extends MTEEnhancedMultiBlockBase<OrbitalRingController>
    implements ISurvivalConstructable, MultiblockTooltipSource {

    private static final String PIECE = "main";
    private static final int HORIZONTAL_OFFSET = 76, VERTICAL_OFFSET = 86, DEPTH_OFFSET = 27;
    private static final int PLASCRETE_META = 2;
    // Digits distinguish rotating armor and cylinders from the same materials on stationary supports.
    private static final String ROTOR_MATERIALS = "KDSAWVOBL";
    private static final Casings CASING = Casings.ChemicallyInertMachineCasing;
    private static final HatchElement[] PORT_TYPES = { InputBus, OutputBus, InputHatch, OutputHatch, Energy };
    private static final IIconContainer FRONT = Textures.BlockIcons
        .custom(GTNeverReset.MODID, "iconsets/orbital_ring_front");
    private static final IIconContainer CORE = Textures.BlockIcons
        .custom(Mods.GregTech.resourceDomain, "iconsets/GODFORGE_CONTROLLER_GLOW");

    private static IStructureDefinition<OrbitalRingController> createStructure(List<int[]> watchedOffsets) {
        String[][] shape = MultiblockStructureLoader.load("orbital_ring");
        // Lowercase marks the floating planet and its rings, isolated from GT machine updates.
        for (int y = 0; y < shape.length; y++) {
            for (int z = 0; z < shape[y].length; z++) {
                char[] row = shape[y][z].toCharArray();
                for (int x = 0; x < row.length; x++) {
                    if (row[x] == 'H') {
                        StructureHolder.portCount++;
                    } else if (Character.isLowerCase(row[x])) {
                        watchedOffsets.add(new int[] { x - HORIZONTAL_OFFSET, y - VERTICAL_OFFSET, z - DEPTH_OFFSET });
                        row[x] = Character.toUpperCase(row[x]);
                    } else if (Character.isDigit(row[x])) {
                        row[x] = ROTOR_MATERIALS.charAt(row[x] - '0');
                    }
                }
                shape[y][z] = new String(row);
            }
        }
        return StructureDefinition.<OrbitalRingController>builder()
            .addShape(PIECE, transpose(shape))
            .addElement('K', ofSheetMetal(Materials.NickelZincFerrite))
            .addElement('D', CASING.asElement())
            .addElement(
                'H',
                buildHatchAdder(OrbitalRingController.class).anyOf(PORT_TYPES)
                    // Empty ports build as casings. Installed hatches are checked before automatic placement.
                    .shouldReject(machine -> true)
                    .casingIndex(CASING.getTextureId())
                    .hint(1)
                    .buildAndChain(CASING.asElement()))
            .addElement('S', Casings.GrateMachineCasing.asElement())
            .addElement('A', ofSheetMetal(Materials.Tin))
            .addElement('W', ofBlock(GregTechAPI.sBlockReinforced, PLASCRETE_META))
            .addElement('V', Casings.FilterMachineCasing.asElement())
            .addElement('O', ofSheetMetal(Materials.AnnealedCopper))
            .addElement('B', Casings.RobustTungstenSteelMachineCasing.asElement())
            .addElement('Z', Casings.ZPMMachineCasing.asElement())
            .addElement(
                'L',
                ofBlock(
                    GTNRItemList.MagnesiumEuropiumLeadCasing.getBlock(),
                    BlockMaterialCasings.MAGNESIUM_EUROPIUM_LEAD_META))
            .build();
    }

    private final IBlockStateListener structureChanges = pos -> onMachineBlockUpdate();
    private ExtendedFacing watchedFacing;
    private boolean clientRotating;

    public OrbitalRingController(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private OrbitalRingController(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new OrbitalRingController(mName);
    }

    @Override
    public void onUnload() {
        stopWatching();
        super.onUnload();
    }

    @Override
    public void onRemoval() {
        stopWatching();
        super.onRemoval();
    }

    private void stopWatching() {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (watchedFacing != null && tile != null) {
            WorldListener.INSTANCE.unregisterBlockStateListener(tile.getWorld(), structureChanges);
        }
        watchedFacing = null;
    }

    @Override
    protected IAlignmentLimits getInitialAlignmentLimits() {
        return (direction, rotation, flip) -> direction.offsetY == 0 && rotation.isNotRotated() && flip.isNotFlipped();
    }

    @Override
    public IStructureDefinition<OrbitalRingController> getStructureDefinition() {
        return StructureHolder.DEFINITION;
    }

    @Override
    public void construct(ItemStack stack, boolean hintsOnly) {
        buildPiece(PIECE, stack, hintsOnly, HORIZONTAL_OFFSET, VERTICAL_OFFSET, DEPTH_OFFSET);
        if (!hintsOnly) onMachineBlockUpdate();
    }

    @Override
    public int survivalConstruct(ItemStack stack, int budget, ISurvivalBuildEnvironment environment) {
        if (mMachine) return -1;
        int placed = survivalBuildPiece(
            PIECE,
            stack,
            HORIZONTAL_OFFSET,
            VERTICAL_OFFSET,
            DEPTH_OFFSET,
            budget,
            environment,
            false,
            false);
        if (placed != 0) onMachineBlockUpdate();
        return placed;
    }

    @Override
    public void checkMachine(IGregTechTileEntity tile, ItemStack stack, List<StructureError> errors) {
        ExtendedFacing facing = getExtendedFacing();
        if (watchedFacing != facing && tile.getWorld() instanceof WorldServer world) {
            List<BlockPos> positions = new ArrayList<>(StructureHolder.WATCHED_OFFSETS.size());
            int[] offset = new int[3];
            for (int[] relative : StructureHolder.WATCHED_OFFSETS) {
                facing.getWorldOffset(relative, offset);
                positions.add(
                    new BlockPos(
                        tile.getXCoord() + offset[0],
                        tile.getYCoord() + offset[1],
                        tile.getZCoord() + offset[2]));
            }
            WorldListener.INSTANCE.registerBlockStateListener(world, structureChanges, positions);
            watchedFacing = facing;
        }
        checkPiece(PIECE, HORIZONTAL_OFFSET, VERTICAL_OFFSET, DEPTH_OFFSET, errors);
    }

    @Override
    public void collectTooltipStructureRequirements(List<StructureError> errors) {
        StructureTooltipHooks.onCheckHatches(this, 0, StructureHolder.portCount, PORT_TYPES);
    }

    @Override
    protected void runMachine(IGregTechTileEntity tile, long tick) {
        // This controller only validates the structure.
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int color,
        boolean active, boolean redstone) {
        ITexture casing = CASING.getCasingTexture();
        if (side != facing) return new ITexture[] { casing };
        return new ITexture[] { casing, TextureFactory.builder()
            .addIcon(FRONT)
            .extFacing()
            .build(),
            TextureFactory.builder()
                .addIcon(CORE)
                .extFacing()
                .glow(GTMod.proxy.mRenderGlowTextures)
                .build() };
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.orbital_ring.name";
    }

    @Override
    public MultiblockTooltipBuilder createTooltip() {
        return new AutoMultiblockTooltipBuilder().addAutoTooltipWithIntro(this)
            .toolTipFinisher();
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtnr.machine.orbital_ring.type
        // # Structural Display
        // # zh_CN 结构展示
        return StatCollector.translateToLocal("gtnr.machine.orbital_ring.type");
    }

    @Override
    public String getTooltipPath() {
        return "orbital-ring";
    }

    @Override
    public byte getUpdateData() {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        return (byte) (mMachine && tile != null && tile.isAllowedToWork() ? 1 : 0);
    }

    @Override
    public void onValueUpdate(byte value) {
        clientRotating = value == 1;
        if (clientRotating) trackAnimation();
    }

    @SideOnly(Side.CLIENT)
    private void trackAnimation() {
        OrbitalRingRenderer.INSTANCE.track(this);
    }

    @SideOnly(Side.CLIENT)
    public boolean isRotating() {
        return clientRotating;
    }

    @Override
    public boolean getDefaultHasMaintenanceChecks() {
        return false;
    }

    @Override
    public boolean supportsPowerPanel() {
        return false;
    }

    private static final class StructureHolder {

        private static int portCount;
        private static final List<int[]> WATCHED_OFFSETS = new ArrayList<>();
        private static final IStructureDefinition<OrbitalRingController> DEFINITION = createStructure(WATCHED_OFFSETS);
    }
}
