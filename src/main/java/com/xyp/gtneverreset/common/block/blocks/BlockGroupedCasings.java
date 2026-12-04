package com.xyp.gtneverreset.common.block.blocks;

import java.util.List;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.common.block.blocks.BlockLightHunterCasing.Variant;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.IBlockWithActiveOffset;

public final class BlockGroupedCasings extends BlockEddingtonCasing implements IBlockWithActiveOffset {

    public static final String REGISTRY_NAME = "gtnr.blockcasings";
    public static final int ACTIVE_OFFSET = 32;
    private static final Variant[] VARIANTS_BY_METADATA = new Variant[ACTIVE_OFFSET];

    static {
        for (Variant variant : Variant.values()) {
            if (variant != Variant.FUSION_GLASS) VARIANTS_BY_METADATA[variant.baseMetadata()] = variant;
        }
    }

    public BlockGroupedCasings() {
        super(-1); // GregTech uses -1 for machine updates when metadata exceeds 31.
        for (Variant variant : Variant.values()) {
            if (variant != Variant.FUSION_GLASS) variant.bindGroupedBlock(this);
        }
    }

    public static Variant variantForMetadata(int metadata) {
        int baseMetadata = metadata & ~ACTIVE_OFFSET;
        if (baseMetadata < 0 || baseMetadata >= VARIANTS_BY_METADATA.length) return null;
        return VARIANTS_BY_METADATA[baseMetadata];
    }

    @Override
    public int getActiveOffset() {
        return ACTIVE_OFFSET;
    }

    @Override
    public int damageDropped(int metadata) {
        Variant variant = variantForMetadata(metadata);
        return variant == null ? EDDINGTON_META : variant.baseMetadata();
    }

    // Forge's harvest tables hold 16 entries. Every casing here uses the base wrench settings.
    @Override
    public String getHarvestTool(int metadata) {
        return super.getHarvestTool(EDDINGTON_META);
    }

    @Override
    public int getHarvestLevel(int metadata) {
        return super.getHarvestLevel(EDDINGTON_META);
    }

    @Override
    public boolean isToolEffective(String type, int metadata) {
        return super.isToolEffective(type, EDDINGTON_META);
    }

    @Override
    public boolean canCreatureSpawn(EnumCreatureType type, IBlockAccess world, int x, int y, int z) {
        return variantForMetadata(world.getBlockMetadata(x, y, z)) != null
            && isSideSolid(world, x, y, z, ForgeDirection.UP);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void getSubBlocks(Item item, CreativeTabs tab, List<ItemStack> stacks) {
        super.getSubBlocks(item, tab, stacks);
        for (Variant variant : Variant.values()) {
            if (variant != Variant.FUSION_GLASS) stacks.add(new ItemStack(item, 1, variant.baseMetadata()));
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int metadata) {
        Variant variant = variantForMetadata(metadata);
        if (variant == null) return super.getIcon(side, EDDINGTON_META);
        BlockLightHunterCasing legacyBlock = variant.legacyBlock();
        int legacyMetadata = (metadata & ACTIVE_OFFSET) == 0 ? 0 : legacyBlock.getActiveOffset();
        return legacyBlock.getIcon(side, legacyMetadata);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(IBlockAccess world, int x, int y, int z, int side) {
        if (world.getBlock(x, y, z) != this) return super.getIcon(world, x, y, z, side);
        int metadata = world.getBlockMetadata(x, y, z);
        Variant variant = variantForMetadata(metadata);
        if (variant == null) return super.getIcon(world, x, y, z, side);
        BlockLightHunterCasing legacyBlock = variant.legacyBlock();
        int legacyMetadata = (metadata & ACTIVE_OFFSET) == 0 ? 0 : legacyBlock.getActiveOffset();
        return legacyBlock.getVariantIcon(world, x, y, z, side, legacyMetadata);
    }
}
