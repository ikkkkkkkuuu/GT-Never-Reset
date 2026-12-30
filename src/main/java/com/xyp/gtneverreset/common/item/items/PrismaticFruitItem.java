package com.xyp.gtneverreset.common.item.items;

import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.client.GTNRCreativeTabs;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public final class PrismaticFruitItem extends Item {

    public static final String REGISTRY_NAME = "prismatic_fruit";

    public PrismaticFruitItem() {
        // #tr item.gtneverreset.prismatic_fruit.name
        // # Prismatic Fruit
        // # zh_CN 万象果
        setUnlocalizedName("gtneverreset.prismatic_fruit");
        setTextureName(GTNeverReset.MODID + ":" + REGISTRY_NAME);
        setCreativeTab(GTNRCreativeTabs.ITEMS);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer player, List<String> lines, boolean advanced) {
        // #tr gtnr.tooltip.prismatic_fruit
        // # Yields 1 unit of every aspect when broken down
        // # zh_CN 每颗可分解出所有种类的源质，各 1 点
        lines.add(StatCollector.translateToLocal("gtnr.tooltip.prismatic_fruit"));
    }
}
