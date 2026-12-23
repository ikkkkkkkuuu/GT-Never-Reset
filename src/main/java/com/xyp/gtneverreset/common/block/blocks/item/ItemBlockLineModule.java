package com.xyp.gtneverreset.common.block.blocks.item;

import static com.gtnewhorizon.gtnhlib.util.numberformatting.NumberFormatUtil.formatNumber;

import java.util.List;
import java.util.StringJoiner;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import com.xyp.gtneverreset.common.block.blocks.BlockLineModule;
import com.xyp.gtneverreset.common.crafting.line.LineHardware;
import com.xyp.gtneverreset.common.crafting.line.LineRecipe;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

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
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer player, List<String> lines, boolean advanced) {
        int meta = getMetadata(stack.getItemDamage());
        if (meta < BlockLineModule.CORE_COUNT) {
            addCoreTooltip(meta + 1, lines);
            return;
        }
        int offset = meta - BlockLineModule.CORE_COUNT;
        int level = offset >= BlockLineModule.MODULE_COUNT ? 2 : 1;
        int socket = offset % BlockLineModule.MODULE_COUNT;
        int requiredCore = LineHardware.minimumCore(socket);
        // #tr gtnr.line.item.need_core
        // # Requires Core %s
        // # zh_CN 需要核心 %s
        String coreLine = EnumChatFormatting.AQUA
            + StatCollector.translateToLocalFormatted("gtnr.line.item.need_core", roman(requiredCore));
        if (socket == LineHardware.EFFICIENCY) {
            // #tr gtnr.line.item.efficiency
            // # Base EU cost: -%s%%
            // # zh_CN 基础耗电：-%s%%
            lines.add(
                coreLine + EnumChatFormatting.GRAY
                    + " · "
                    + EnumChatFormatting.GREEN
                    + StatCollector.translateToLocalFormatted("gtnr.line.item.efficiency", level * 10));
            return;
        }
        if (socket == LineHardware.CAPACITY) {
            // #tr gtnr.line.item.capacity
            // # Total multiplier limit: ×%s
            // # zh_CN 总倍率上限：×%s
            lines.add(
                coreLine + EnumChatFormatting.GRAY
                    + " · "
                    + EnumChatFormatting.GREEN
                    + StatCollector.translateToLocalFormatted("gtnr.line.item.capacity", level == 1 ? 4 : 10));
            return;
        }
        // #tr gtnr.line.item.voltage_iv
        // # Up to IV recipes
        // # zh_CN 支持最高 IV 配方
        // #tr gtnr.line.item.voltage_all
        // # All voltage tiers
        // # zh_CN 支持全电压配方
        lines.add(
            coreLine + EnumChatFormatting.GRAY
                + " · "
                + EnumChatFormatting.YELLOW
                + StatCollector
                    .translateToLocal(level == 1 ? "gtnr.line.item.voltage_iv" : "gtnr.line.item.voltage_all"));
        // #tr gtnr.line.item.pools
        // # Recipe maps: %s
        // # zh_CN 支持配方池：%s
        var pools = LineRecipe.GROUPS.get(socket);
        StringJoiner joiner = new StringJoiner(", ");
        for (var pool : pools) joiner.add(StatCollector.translateToLocal(pool.unlocalizedName));
        lines.add(
            EnumChatFormatting.GRAY
                + StatCollector.translateToLocalFormatted("gtnr.line.item.pools", joiner.toString()));
    }

    private static void addCoreTooltip(int tier, List<String> lines) {
        var spec = new LineHardware(tier, 0);
        // #tr gtnr.line.item.core_limits
        // # Max steps: %s · Base total ×%s · Threads: %s
        // # zh_CN 工序上限：%s · 基础总倍率 ×%s · 线程：%s
        lines.add(
            EnumChatFormatting.AQUA + StatCollector.translateToLocalFormatted(
                "gtnr.line.item.core_limits",
                spec.stepLimit(),
                formatNumber(spec.runLimit()),
                spec.threads()));
        String ocKey = switch (tier) {
            case 1 -> "gtnr.line.base_oc";
            case 2 -> "gtnr.line.standard_oc";
            default -> "gtnr.line.perfect_oc";
        };
        lines.add(EnumChatFormatting.YELLOW + StatCollector.translateToLocal(ocKey));
        String unlockKey = switch (tier) {
            case 1 -> "gtnr.line.ring_unlock_1";
            case 2 -> "gtnr.line.ring_unlock_2";
            default -> "gtnr.line.ring_unlock_3";
        };
        lines.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal(unlockKey));
        // #tr gtnr.line.item.core_install
        // # Place in the center slot on the Core & Modules tab.
        // # zh_CN 放入产线封装器「核心与模块」页中心槽位。
        lines.add(EnumChatFormatting.DARK_GRAY + StatCollector.translateToLocal("gtnr.line.item.core_install"));
    }

    private static String roman(int tier) {
        return switch (tier) {
            case 1 -> "I";
            case 2 -> "II";
            default -> "III";
        };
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
