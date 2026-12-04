package com.xyp.gtneverreset.common.block.blocks;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import com.xyp.gtneverreset.client.GTNRCreativeTabs;
import com.xyp.gtneverreset.loader.MaterialLoader;
import com.xyp.gtnrlib.mod.ModList;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.Textures;

public final class BlockMaterialCasings extends Block {

    public static final String REGISTRY_NAME = "gtnr.blockcasings2";
    public static final String LEGACY_REGISTRY_NAME = "nitrobenzene_nitrogen_casing";
    public static final int NITROBENZENE_NITROGEN_META = 0;
    public static final int ALKYL_PALLADIUM_NITROGEN_META = 1;
    private final boolean legacy;

    public BlockMaterialCasings(boolean legacy) {
        super(Material.iron);
        this.legacy = legacy;
        // #tr tile.gtneverreset.nitrobenzene_nitrogen_casing.name
        // # Nitrobenzene Nitrogen Machine Casing
        // # zh_CN 硝笨氮机器外壳
        setBlockName(ModList.GTNeverReset.getResourceLocation() + "." + LEGACY_REGISTRY_NAME);
        setHardness(5.0f);
        setResistance(10.0f);
        setStepSound(soundTypeMetal);
        setHarvestLevel("wrench", 2);
        setCreativeTab(GTNRCreativeTabs.BLOCKS);
        int machineMetadataMask = 1 << NITROBENZENE_NITROGEN_META;
        if (!legacy) machineMetadataMask |= 1 << ALKYL_PALLADIUM_NITROGEN_META;
        GregTechAPI.registerMachineBlock(this, machineMetadataMask);
    }

    public boolean hasMultipleVariants() {
        return !legacy;
    }

    public String getUnlocalizedName(int metadata) {
        if (damageDropped(metadata) == ALKYL_PALLADIUM_NITROGEN_META) {
            // #tr tile.gtneverreset.alkyl_palladium_nitrogen_casing.name
            // # Alkyl Palladium Nitrogen Machine Casing
            // # zh_CN 烷基钯氮机器外壳
            return "tile.gtneverreset.alkyl_palladium_nitrogen_casing";
        }
        return getUnlocalizedName();
    }

    @Override
    public int damageDropped(int metadata) {
        return !legacy && metadata == ALKYL_PALLADIUM_NITROGEN_META ? ALKYL_PALLADIUM_NITROGEN_META
            : NITROBENZENE_NITROGEN_META;
    }

    @Override
    public int getDamageValue(World world, int x, int y, int z) {
        return damageDropped(world.getBlockMetadata(x, y, z));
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
    @SideOnly(Side.CLIENT)
    public void getSubBlocks(Item item, CreativeTabs tab, List<ItemStack> stacks) {
        super.getSubBlocks(item, tab, stacks);
        if (!legacy) stacks.add(new ItemStack(item, 1, ALKYL_PALLADIUM_NITROGEN_META));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        // GregTech registers the Solid Steel icon in its block atlas.
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int metadata) {
        return Textures.BlockIcons.MACHINE_CASING_SOLID_STEEL.getIcon();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getRenderColor(int metadata) {
        return damageDropped(metadata) == ALKYL_PALLADIUM_NITROGEN_META ? MaterialLoader.ALKYL_PALLADIUM_NITROGEN_COLOR
            : MaterialLoader.NITROBENZENE_NITROGEN_COLOR;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int colorMultiplier(IBlockAccess world, int x, int y, int z) {
        return getRenderColor(world.getBlockMetadata(x, y, z));
    }

    @Override
    public boolean canBeReplacedByLeaves(IBlockAccess world, int x, int y, int z) {
        return false;
    }
}
