package com.xyp.gtneverreset.common.block.blocks.item;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityPackagedProvider;

public final class ItemBlockPackagedProvider extends ItemBlock {

    public ItemBlockPackagedProvider(Block block) {
        super(block);
    }

    @Override
    @SuppressWarnings({ "rawtypes", "unchecked" })
    public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
        // #tr gtnr.tooltip.packaged.provider.role
        // # {\\GOLD}Packaged Pattern Provider{\\RESET}: dispatches patterns to assembly lines & magic altars
        // # zh_CN {\\GOLD}无线封包样板供应器{\\RESET}：无线把处理样板发给装配线或魔法祭坛，并自动回收成品
        lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.provider.role"));
        // #tr gtnr.tooltip.packaged.provider.capacity
        // # Provides {\\AQUA}%s{\\RESET} processing pattern slots, 9 return slots, and 1 core slot (1 ME channel)
        // # zh_CN 提供 {\\AQUA}%s{\\RESET} 个处理样板槽、9 格回收栏与 1 个封包核心槽（消耗 1 个 ME 频道）
        lines.add(
            StatCollector.translateToLocalFormatted(
                "gtnr.tooltip.packaged.provider.capacity",
                TileEntityPackagedProvider.PATTERNS));
        // #tr gtnr.tooltip.packaged.provider.usage
        // # Install a {\\YELLOW}Packaged Core{\\RESET}; bind up to {\\AQUA}%s{\\RESET} targets via Wireless Connector
        // # zh_CN 先装入对应{\\YELLOW}封包核心{\\RESET}，再用物品无线连接器绑定同维度目标（最多 {\\AQUA}%s{\\RESET} 台）
        lines.add(
            StatCollector.translateToLocalFormatted(
                "gtnr.tooltip.packaged.provider.usage",
                TileEntityPackagedProvider.MAX_TARGETS));
        // #tr gtnr.tooltip.packaged.provider.power
        // # Idle power: 10 AE/t + 1 AE/t per target
        // # zh_CN 待机耗电 10 AE/t，每绑定 1 台目标 +1 AE/t
        lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.provider.power"));
        // #tr gtnr.tooltip.packaged.provider.access
        // # ME Build access to configure. Offline jobs use the placer's research and fake player permissions.
        // # zh_CN 配置需要 ME 建造权限。放置者离线时，派单沿用其研究并遵守领地假人权限。
        lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.provider.access"));
    }
}
