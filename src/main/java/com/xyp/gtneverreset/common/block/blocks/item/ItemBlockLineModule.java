package com.xyp.gtneverreset.common.block.blocks.item;

import net.minecraft.block.Block;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;

public final class ItemBlockLineModule extends ItemBlock {

    public ItemBlockLineModule(Block block) {
        super(block);
        setHasSubtypes(true);
    }

    @Override
    public int getMetadata(int damage) {
        return field_150939_a.damageDropped(damage);
    }

    @Override
    public String getUnlocalizedName(ItemStack stack) {
        // #tr tile.gtneverreset.line_module.0.name
        // # Production Line Core I
        // # zh_CN 产线封装核心 I
        // #tr tile.gtneverreset.line_module.1.name
        // # Production Line Core II
        // # zh_CN 产线封装核心 II
        // #tr tile.gtneverreset.line_module.2.name
        // # Production Line Core III
        // # zh_CN 产线封装核心 III
        // #tr tile.gtneverreset.line_module.3.name
        // # Chemical Processing Line Module I
        // # zh_CN 产线化工模块 I
        // #tr tile.gtneverreset.line_module.4.name
        // # Assembly Line Module I
        // # zh_CN 产线装配模块 I
        // #tr tile.gtneverreset.line_module.5.name
        // # Fractionation Line Module I
        // # zh_CN 产线精馏模块 I
        // #tr tile.gtneverreset.line_module.6.name
        // # Smelting Line Module I
        // # zh_CN 产线熔炼模块 I
        // #tr tile.gtneverreset.line_module.7.name
        // # Machining Line Module I
        // # zh_CN 产线精密加工模块 I
        // #tr tile.gtneverreset.line_module.8.name
        // # Fluid Processing Line Module I
        // # zh_CN 产线流体处理模块 I
        // #tr tile.gtneverreset.line_module.9.name
        // # Forming Line Module I
        // # zh_CN 产线成型模块 I
        // #tr tile.gtneverreset.line_module.10.name
        // # Separation Line Module I
        // # zh_CN 产线分离模块 I
        // #tr tile.gtneverreset.line_module.11.name
        // # Thermal Processing Line Module I
        // # zh_CN 产线热处理模块 I
        // #tr tile.gtneverreset.line_module.12.name
        // # Electronics Line Module I
        // # zh_CN 产线电路模块 I
        // #tr tile.gtneverreset.line_module.13.name
        // # Ore Processing Line Module I
        // # zh_CN 产线矿物处理模块 I
        // #tr tile.gtneverreset.line_module.14.name
        // # Energy Efficiency Line Module I
        // # zh_CN 产线能效模块 I
        // #tr tile.gtneverreset.line_module.15.name
        // # Capacity Line Module I
        // # zh_CN 产线扩容模块 I
        // #tr tile.gtneverreset.line_module.16.name
        // # Chemical Processing Line Module II
        // # zh_CN 产线化工模块 II
        // #tr tile.gtneverreset.line_module.17.name
        // # Assembly Line Module II
        // # zh_CN 产线装配模块 II
        // #tr tile.gtneverreset.line_module.18.name
        // # Fractionation Line Module II
        // # zh_CN 产线精馏模块 II
        // #tr tile.gtneverreset.line_module.19.name
        // # Smelting Line Module II
        // # zh_CN 产线熔炼模块 II
        // #tr tile.gtneverreset.line_module.20.name
        // # Machining Line Module II
        // # zh_CN 产线精密加工模块 II
        // #tr tile.gtneverreset.line_module.21.name
        // # Fluid Processing Line Module II
        // # zh_CN 产线流体处理模块 II
        // #tr tile.gtneverreset.line_module.22.name
        // # Forming Line Module II
        // # zh_CN 产线成型模块 II
        // #tr tile.gtneverreset.line_module.23.name
        // # Separation Line Module II
        // # zh_CN 产线分离模块 II
        // #tr tile.gtneverreset.line_module.24.name
        // # Thermal Processing Line Module II
        // # zh_CN 产线热处理模块 II
        // #tr tile.gtneverreset.line_module.25.name
        // # Electronics Line Module II
        // # zh_CN 产线电路模块 II
        // #tr tile.gtneverreset.line_module.26.name
        // # Ore Processing Line Module II
        // # zh_CN 产线矿物处理模块 II
        // #tr tile.gtneverreset.line_module.27.name
        // # Energy Efficiency Line Module II
        // # zh_CN 产线能效模块 II
        // #tr tile.gtneverreset.line_module.28.name
        // # Capacity Line Module II
        // # zh_CN 产线扩容模块 II
        return super.getUnlocalizedName() + "." + getMetadata(stack.getItemDamage());
    }
}
