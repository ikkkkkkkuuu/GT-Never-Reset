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
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtnrlib.mod.ModList;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.ITexture;
import gregtech.api.render.TextureFactory;

public final class BlockMaterialCasings extends Block {

    public static final String REGISTRY_NAME = "gtnr.blockcasings2";
    public static final String LEGACY_REGISTRY_NAME = "nitrobenzene_nitrogen_casing";
    public static final int LEGACY_NITROBENZENE_NITROGEN_META = 0;
    public static final int MAGNESIUM_ALKYL_NITROGEN_META = 0;
    public static final int NITROBENZENE_NITROGEN_META = 1;
    public static final int TITANIUM_LITHIUM_PRASEODYMIUM_META = 2;
    public static final int ALKYL_PALLADIUM_NITROGEN_META = 3;
    public static final int MAGNESIUM_EUROPIUM_LEAD_META = 4;
    public static final int PIKYONIUM_META = 5;
    // 6 is reserved for the stellar plasma core.
    public static final int LAFIUM_META = 7;
    public static final int EXTREME_STRENGTH_TRITANIUM_META = 8;
    private static final Variant[] VARIANTS = Variant.values();
    private static final Variant[] VARIANTS_BY_METADATA = new Variant[16];
    private static final int MACHINE_METADATA_MASK;

    static {
        int mask = 0;
        for (Variant variant : VARIANTS) {
            VARIANTS_BY_METADATA[variant.metadata] = variant;
            mask |= 1 << variant.metadata;
        }
        MACHINE_METADATA_MASK = mask;
    }

    private final boolean legacy;

    public BlockMaterialCasings(boolean legacy) {
        super(Material.iron);
        this.legacy = legacy;
        setBlockName(Variant.NITROBENZENE_NITROGEN.blockName);
        setHardness(5.0f);
        setResistance(10.0f);
        setStepSound(soundTypeMetal);
        setHarvestLevel("wrench", 2);
        setCreativeTab(GTNRCreativeTabs.BLOCKS);
        GregTechAPI.registerMachineBlock(this, legacy ? 1 << LEGACY_NITROBENZENE_NITROGEN_META : MACHINE_METADATA_MASK);
    }

    public boolean hasMultipleVariants() {
        return !legacy;
    }

    public String getUnlocalizedName(int metadata) {
        return "tile." + variantForMetadata(metadata).blockName;
    }

    @Override
    public int damageDropped(int metadata) {
        return legacy ? LEGACY_NITROBENZENE_NITROGEN_META : variantForMetadata(metadata).metadata;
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
    public int getLightValue(IBlockAccess world, int x, int y, int z) {
        return variantForMetadata(world.getBlockMetadata(x, y, z)) == Variant.MAGNESIUM_EUROPIUM_LEAD ? 15 : 0;
    }

    @Override
    public boolean canCreatureSpawn(EnumCreatureType type, IBlockAccess world, int x, int y, int z) {
        return false;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void getSubBlocks(Item item, CreativeTabs tab, List<ItemStack> stacks) {
        if (legacy) {
            super.getSubBlocks(item, tab, stacks);
            return;
        }
        for (Variant variant : VARIANTS) {
            stacks.add(new ItemStack(item, 1, variant.metadata));
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        // GregTech registers the casing icons in its block atlas.
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int metadata) {
        return variantForMetadata(metadata) == Variant.MAGNESIUM_EUROPIUM_LEAD
            ? Textures.BlockIcons.MACHINE_CASING_PLASMA_HEATER.getIcon()
            : Textures.BlockIcons.MACHINE_CASING_SOLID_STEEL.getIcon();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getRenderColor(int metadata) {
        return variantForMetadata(metadata).color;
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

    private Variant variantForMetadata(int metadata) {
        if (!legacy && metadata >= 0 && metadata < VARIANTS_BY_METADATA.length) {
            Variant variant = VARIANTS_BY_METADATA[metadata];
            if (variant != null) return variant;
        }
        return Variant.NITROBENZENE_NITROGEN;
    }

    public enum Variant {

        // #tr tile.gtneverreset.magnesium_alkyl_nitrogen_casing.name
        // # Magnesium Alkyl Nitrogen Machine Casing
        // # zh_CN 镁烷氮机器外壳
        MAGNESIUM_ALKYL_NITROGEN(MAGNESIUM_ALKYL_NITROGEN_META, "magnesium_alkyl_nitrogen_casing",
            MaterialLoader.MAGNESIUM_ALKYL_NITROGEN_COLOR, GTNRItemList.MagnesiumAlkylNitrogenCasing),
        // #tr tile.gtneverreset.nitrobenzene_nitrogen_casing.name
        // # Nitrobenzene Nitrogen Machine Casing
        // # zh_CN 硝基苯氮机器外壳
        NITROBENZENE_NITROGEN(NITROBENZENE_NITROGEN_META, LEGACY_REGISTRY_NAME,
            MaterialLoader.NITROBENZENE_NITROGEN_COLOR, GTNRItemList.NitrobenzeneNitrogenCasing),
        // #tr tile.gtneverreset.titanium_lithium_praseodymium_casing.name
        // # Titanium Lithium Praseodymium Machine Casing
        // # zh_CN 钛锂镨机器外壳
        TITANIUM_LITHIUM_PRASEODYMIUM(TITANIUM_LITHIUM_PRASEODYMIUM_META, "titanium_lithium_praseodymium_casing",
            MaterialLoader.TITANIUM_LITHIUM_PRASEODYMIUM_COLOR, GTNRItemList.TitaniumLithiumPraseodymiumCasing),
        // #tr tile.gtneverreset.alkyl_palladium_nitrogen_casing.name
        // # Alkyl Palladium Nitrogen Machine Casing
        // # zh_CN 烷基钯氮机器外壳
        ALKYL_PALLADIUM_NITROGEN(ALKYL_PALLADIUM_NITROGEN_META, "alkyl_palladium_nitrogen_casing",
            MaterialLoader.ALKYL_PALLADIUM_NITROGEN_COLOR, GTNRItemList.AlkylPalladiumNitrogenCasing),
        // #tr tile.gtneverreset.magnesium_europium_lead_casing.name
        // # Magnesium Europium Lead Machine Casing
        // # zh_CN 镁铕铅机器外壳
        MAGNESIUM_EUROPIUM_LEAD(MAGNESIUM_EUROPIUM_LEAD_META, "magnesium_europium_lead_casing",
            MaterialLoader.MAGNESIUM_EUROPIUM_LEAD_COLOR, GTNRItemList.MagnesiumEuropiumLeadCasing),
        // #tr tile.gtneverreset.pikyonium_casing.name
        // # Pikyonium Machine Casing
        // # zh_CN 皮卡优机器外壳
        PIKYONIUM(PIKYONIUM_META, "pikyonium_casing", 0x609FEF, GTNRItemList.PikyoniumCasing),
        // #tr tile.gtneverreset.lafium_casing.name
        // # Lafium Machine Casing
        // # zh_CN 路菲恩机器外壳
        LAFIUM(LAFIUM_META, "lafium_casing", 0x6568C8, GTNRItemList.LafiumCasing),
        // #tr tile.gtneverreset.extreme_strength_tritanium_casing.name
        // # Extreme Strength Tritanium Machine Casing
        // # zh_CN 极限强度三钛合金机械方块
        EXTREME_STRENGTH_TRITANIUM(EXTREME_STRENGTH_TRITANIUM_META, "extreme_strength_tritanium_casing", 0xEC7375,
            GTNRItemList.ExtremeStrengthTritaniumCasing);

        private final int metadata;
        private final String blockName;
        private final int color;
        private final GTNRItemList item;

        Variant(int metadata, String name, int color, GTNRItemList item) {
            this.metadata = metadata;
            this.blockName = ModList.GTNeverReset.getResourceLocation() + "." + name;
            this.color = color;
            this.item = item;
        }

        public int metadata() {
            return metadata;
        }

        public GTNRItemList item() {
            return item;
        }

        public ITexture createCasingTexture() {
            return TextureFactory.of(
                Textures.BlockIcons.MACHINE_CASING_SOLID_STEEL,
                new short[] { (short) (color >> 16 & 255), (short) (color >> 8 & 255), (short) (color & 255), 0 });
        }
    }
}
