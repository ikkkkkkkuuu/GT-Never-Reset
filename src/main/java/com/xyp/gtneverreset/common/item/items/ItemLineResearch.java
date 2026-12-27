package com.xyp.gtneverreset.common.item.items;

import java.util.List;

import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.client.GTNRCreativeTabs;
import com.xyp.gtneverreset.loader.ItemLoader;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public final class ItemLineResearch extends Item {

    private static final Part[] PARTS = Part.values();
    private final IIcon[] icons = new IIcon[PARTS.length];

    public ItemLineResearch() {
        setHasSubtypes(true);
        setCreativeTab(GTNRCreativeTabs.ITEMS);
    }

    @Override
    public String getUnlocalizedName(ItemStack stack) {
        return "item.gtneverreset.line_" + PARTS[index(stack.getItemDamage())].id;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerIcons(IIconRegister registry) {
        for (Part part : PARTS) icons[part.ordinal()] = registry.registerIcon(GTNeverReset.MODID + ":line/" + part.id);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIconFromDamage(int damage) {
        return icons[index(damage)];
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void getSubItems(Item item, CreativeTabs tab, List<ItemStack> items) {
        for (Part part : PARTS) items.add(part.get(1));
    }

    private static int index(int damage) {
        return damage < 0 || damage >= PARTS.length ? 0 : damage;
    }

    public enum Part {

        // #tr item.gtneverreset.line_precision.name
        // # Precision Lithography Study
        // # zh_CN 精密光刻研究资料
        PRECISION("precision"),
        // #tr item.gtneverreset.line_fluid.name
        // # Fluid Regulation Prototype
        // # zh_CN 流量调节实验样机
        FLUID("fluid"),
        // #tr item.gtneverreset.line_forming.name
        // # Forming Process Study
        // # zh_CN 材料成型研究资料
        FORMING("forming"),
        // #tr item.gtneverreset.line_separation.name
        // # Separation Process Study
        // # zh_CN 分离工艺研究资料
        SEPARATION("separation"),
        // #tr item.gtneverreset.line_thermal.name
        // # Thermal Cycle Study
        // # zh_CN 热循环实验记录
        THERMAL("thermal"),
        // #tr item.gtneverreset.line_assembly.name
        // # Assembly Architecture Study
        // # zh_CN 装配系统研究资料
        ASSEMBLY("assembly"),
        // #tr item.gtneverreset.line_parallel.name
        // # Parallel Processing Study
        // # zh_CN 并行加工研究资料
        PARALLEL("parallel"),
        // #tr item.gtneverreset.line_power.name
        // # Laser Coupling Study
        // # zh_CN 激光耦合实验记录
        POWER("power"),
        // #tr item.gtneverreset.line_capacity.name
        // # Storage Scaling Study
        // # zh_CN 扩容技术研究资料
        CAPACITY("capacity"),
        // #tr item.gtneverreset.line_extension.name
        // # Spatial Expansion Component
        // # zh_CN 空间延展组件
        EXTENSION("extension"),
        // #tr item.gtneverreset.line_compression.name
        // # Spatial Compression Component
        // # zh_CN 空间压缩组件
        COMPRESSION("compression"),
        // #tr item.gtneverreset.line_confinement.name
        // # Spatial Confinement Component
        // # zh_CN 空间约束组件
        CONFINEMENT("confinement"),
        // #tr item.gtneverreset.line_barrier.name
        // # Spatial Barrier Component
        // # zh_CN 空间屏障组件
        BARRIER("barrier");

        private final String id;

        Part(String id) {
            this.id = id;
        }

        public ItemStack get(int amount) {
            return new ItemStack(ItemLoader.lineResearch, amount, ordinal());
        }
    }
}
