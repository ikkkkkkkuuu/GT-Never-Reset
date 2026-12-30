package com.xyp.gtneverreset.compat.cropsnh;

import java.util.List;
import java.util.stream.Collectors;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;

import com.gtnewhorizon.cropsnh.api.BlockWithMeta;
import com.gtnewhorizon.cropsnh.api.CropCard;
import com.gtnewhorizon.cropsnh.api.CropsNHSoilTypes;
import com.gtnewhorizon.cropsnh.api.ICropStickTile;
import com.gtnewhorizon.cropsnh.api.ISeedStats;
import com.gtnewhorizon.cropsnh.api.ISoilList;
import com.gtnewhorizon.cropsnh.crops.abstracts.NHCropCard;
import com.gtnewhorizon.cropsnh.farming.requirements.SubSoilRequirement;
import com.gtnewhorizon.cropsnh.init.CropsNHItems;
import com.xyp.gtneverreset.GTNeverReset;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

abstract class ResourceFlowerCrop extends CropCard {

    private static final int GROWTH_STAGES = 4;
    private final String name;
    protected final SubSoilRequirement subSoil;
    @SideOnly(Side.CLIENT)
    private IIcon[] sprites;

    protected ResourceFlowerCrop(String name, int primaryColor, int secondaryColor, String substrateKey,
        ItemStack substrate) {
        this(
            name,
            primaryColor,
            secondaryColor,
            SubSoilRequirement.get(substrateKey)
                .addBlock(new BlockWithMeta(Block.getBlockFromItem(substrate.getItem()), substrate.getItemDamage())));
    }

    protected ResourceFlowerCrop(String name, int primaryColor, int secondaryColor, SubSoilRequirement subSoil) {
        super(GTNeverReset.MODID, name, primaryColor, secondaryColor);
        this.name = name;
        this.subSoil = subSoil;
        addGrowthRequirement(subSoil);
    }

    @Override
    public String getCreator() {
        return GTNeverReset.NAME;
    }

    @Override
    public ISoilList getSoilTypes() {
        return CropsNHSoilTypes.farmland;
    }

    @Override
    public ItemStack getSeedItem(ISeedStats stats) {
        ItemStack seed = new ItemStack(CropsNHItems.genericSeed);
        seed.setTagCompound(NHCropCard.writeNBT(this, stats));
        return seed;
    }

    @Override
    public List<ItemStack> getSoilsForNEI(boolean useCache) {
        return getSoilTypes().getNEIItemList()
            .collect(Collectors.toList());
    }

    @Override
    public List<ItemStack> getSubSoilsForNEI(boolean useCache) {
        return subSoil.getItemsForNEI();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerSprites(IIconRegister register) {
        sprites = new IIcon[GROWTH_STAGES];
        for (int stage = 0; stage < GROWTH_STAGES; stage++) {
            sprites[stage] = register.registerIcon(GTNeverReset.MODID + ":crops/" + name + "/" + (stage + 1));
        }
    }

    @Override
    public int getSpriteIndex(ICropStickTile tile) {
        return Math
            .max(0, Math.min(GROWTH_STAGES - 1, tile.getGrowthProgress() * (GROWTH_STAGES - 1) / getGrowthDuration()));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getSprite(ICropStickTile tile) {
        return sprites == null ? null : sprites[getSpriteIndex(tile)];
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon[] getSprites() {
        return sprites;
    }
}
