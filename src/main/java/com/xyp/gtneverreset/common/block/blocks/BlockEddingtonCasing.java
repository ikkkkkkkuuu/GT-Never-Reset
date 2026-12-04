package com.xyp.gtneverreset.common.block.blocks;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.client.GTNRCreativeTabs;
import com.xyp.gtneverreset.common.machine.hatch.VaultPortHatch;
import com.xyp.gtneverreset.common.machine.multiblock.SingularityDataHub;
import com.xyp.gtnrlib.mod.ModList;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.GregTechAPI;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;

public class BlockEddingtonCasing extends Block {

    public static final String REGISTRY_NAME = "eddington_wall_casing";
    public static final int EDDINGTON_META = 0;
    private final ITexture casingTexture;
    @SideOnly(Side.CLIENT)
    private IIcon[] connectedIcons;

    public BlockEddingtonCasing() {
        this(1 << EDDINGTON_META);
    }

    protected BlockEddingtonCasing(int machineMetadataMask) {
        super(Material.iron);
        // #tr tile.gtneverreset.eddington_wall_casing.name
        // # Eddington Wall Casing
        // # zh_CN 爱丁顿壁外壳
        setBlockName(ModList.GTNeverReset.getResourceLocation() + ".eddington_wall_casing");
        setBlockTextureName(ModList.GTNeverReset.getResourcePath("stellar/sl_eddington"));
        setHardness(5.0f);
        setResistance(10.0f);
        setStepSound(soundTypeMetal);
        setHarvestLevel("wrench", 2);
        setCreativeTab(GTNRCreativeTabs.BLOCKS);
        GregTechAPI.registerMachineBlock(this, machineMetadataMask);
        casingTexture = GTNeverReset.proxy.createVaultCasingTexture(this);
    }

    public ITexture getCasingTexture() {
        return casingTexture;
    }

    @Override
    public void onBlockAdded(World world, int x, int y, int z) {
        GregTechAPI.causeMachineUpdate(world, x, y, z);
    }

    @Override
    public void breakBlock(World world, int x, int y, int z, Block block, int metadata) {
        super.breakBlock(world, x, y, z, block, metadata);
        GregTechAPI.causeMachineUpdate(world, x, y, z);
    }

    @Override
    public boolean canCreatureSpawn(EnumCreatureType type, IBlockAccess world, int x, int y, int z) {
        return false;
    }

    @Override
    public boolean canBeReplacedByLeaves(IBlockAccess world, int x, int y, int z) {
        return false;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        super.registerBlockIcons(register);
        IIcon[] variants = new IIcon[256];
        for (int mask = 0; mask < variants.length; mask++) {
            if (ConnectedCasingFaces.normalizeMask(mask) == mask) {
                variants[mask] = register
                    .registerIcon(ModList.GTNeverReset.getResourcePath("stellar/ctm/eddington_" + mask));
            }
        }
        for (int mask = 0; mask < variants.length; mask++) {
            variants[mask] = variants[ConnectedCasingFaces.normalizeMask(mask)];
        }
        connectedIcons = variants;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(IBlockAccess world, int x, int y, int z, int side) {
        IIcon icon = connectedIcons == null ? null
            : connectedIcons[ConnectedCasingFaces.getMask(world, x, y, z, side, BlockEddingtonCasing::matchesCasing)
                & 255];
        return icon == null ? blockIcon : icon;
    }

    private static boolean matchesCasing(IBlockAccess world, int x, int y, int z, int side) {
        Block block = world.getBlock(x, y, z);
        if (block instanceof BlockEddingtonCasing) return world.getBlockMetadata(x, y, z) == EDDINGTON_META;
        if (block != GregTechAPI.sBlockMachines) return false;
        TileEntity tile = world.getTileEntity(x, y, z);
        if (!(tile instanceof IGregTechTileEntity base)) return false;
        IMetaTileEntity machine = base.getMetaTileEntity();
        return machine instanceof SingularityDataHub || machine instanceof VaultPortHatch;
    }
}
