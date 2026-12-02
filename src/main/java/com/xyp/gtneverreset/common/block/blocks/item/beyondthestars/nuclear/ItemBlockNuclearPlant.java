package com.xyp.gtneverreset.common.block.blocks.item.beyondthestars.nuclear;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.item.items.beyondthestars.BTSTooltipItem;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public class ItemBlockNuclearPlant extends ItemBlock {

    public ItemBlockNuclearPlant(Block block) {
        super(block);
    }

    @Override
    @SideOnly(Side.CLIENT)
    @SuppressWarnings({ "rawtypes", "unchecked" })
    public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
        BTSTooltipItem.addLangTooltip(getUnlocalizedName(stack), lines);
    }
}
