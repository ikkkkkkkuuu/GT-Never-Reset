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
        int level = BlockLineModule.moduleLevel(meta);
        int socket = BlockLineModule.moduleIndex(meta);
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
            // # Up to %s steps and %s total parallels per batch
            // # zh_CN 每批最多 %s 道工序，总并行上限 %s
            var spec = LineHardware.withCapacity(level);
            lines.add(
                coreLine + EnumChatFormatting.GRAY
                    + " · "
                    + EnumChatFormatting.GREEN
                    + StatCollector.translateToLocalFormatted(
                        "gtnr.line.item.capacity",
                        spec.stepLimit(),
                        formatNumber(spec.runLimit())));
            addParallelTooltip(lines);
            return;
        }
        if (socket == LineHardware.POWER) {
            // #tr gtnr.line.item.laser
            // # Allows laser energy hatches.
            // # zh_CN 解锁激光能源仓。
            lines.add(
                coreLine + EnumChatFormatting.GREEN + " · " + StatCollector.translateToLocal("gtnr.line.item.laser"));
            if (level == 2) {
                // #tr gtnr.line.item.wireless
                // # Prepay each batch from the owner's GT wireless network. No energy hatch required.
                // # zh_CN 从机主的 GT 无线电网预付整批电量，可不装能源仓。
                lines.add(EnumChatFormatting.AQUA + StatCollector.translateToLocal("gtnr.line.item.wireless"));
                // #tr gtnr.line.item.wireless_time
                // # The fifth root of base ticks, rounded down, with a minimum of 10 ticks.
                // # zh_CN 基础耗时按 tick 开五次方，向下取整，最短 10 tick。
                lines.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("gtnr.line.item.wireless_time"));
            }
            return;
        }
        // #tr gtnr.line.item.standard
        // # Basic machines
        // # zh_CN 基础机型
        // #tr gtnr.line.item.advanced
        // # Basic and advanced machines
        // # zh_CN 包含基础和进阶机型
        lines.add(
            coreLine + EnumChatFormatting.GRAY
                + " · "
                + EnumChatFormatting.YELLOW
                + StatCollector.translateToLocal(level == 1 ? "gtnr.line.item.standard" : "gtnr.line.item.advanced"));
        // #tr gtnr.line.item.pools
        // # Recipe maps: %s
        // # zh_CN 支持配方池：%s
        var pools = LineRecipe.GROUPS.get(socket);
        StringJoiner joiner = new StringJoiner(", ");
        for (var pool : pools)
            if (LineRecipe.moduleLevel(pool) <= level) joiner.add(StatCollector.translateToLocal(pool.unlocalizedName));
        if (socket == 1) {
            // #tr gtnr.line.item.crafting
            // # 3×3 crafting
            // # zh_CN 普通工作台
            joiner.add(StatCollector.translateToLocal("gtnr.line.item.crafting"));
            if (level == 2) {
                // #tr gtnr.line.item.extreme_crafting
                // # Extreme crafting
                // # zh_CN 终极工作台
                joiner.add(StatCollector.translateToLocal("gtnr.line.item.extreme_crafting"));
            }
        }
        if (socket == 8) {
            // #tr gtnr.line.item.furnace_heat
            // # Blast furnace recipes above 5,402 K require tier II.
            // # zh_CN 超过 5,402 K 的高炉配方需要 II 级模块。
            lines.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("gtnr.line.item.furnace_heat"));
        }
        lines.add(
            EnumChatFormatting.GRAY
                + StatCollector.translateToLocalFormatted("gtnr.line.item.pools", joiner.toString()));
    }

    private static void addCoreTooltip(int tier, List<String> lines) {
        var spec = new LineHardware(tier, 0);
        // #tr gtnr.line.item.core_limits
        // # Per line: %s steps · %s base parallels · %s threads
        // # zh_CN 每套方案最多 %s 道工序 · 基础总并行 %s · 独立线程 %s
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
        addParallelTooltip(lines);
        // #tr gtnr.line.item.core_install
        // # Place in the center socket. All four locked lines can run at once.
        // # zh_CN 放入模块页中心槽，四套锁定方案可同时运行。
        lines.add(EnumChatFormatting.DARK_GRAY + StatCollector.translateToLocal("gtnr.line.item.core_install"));
    }

    private static void addParallelTooltip(List<String> lines) {
        // #tr gtnr.line.item.parallel_example
        // # Each thread runs one batch. Step counts of 1, 1 and 3 use 5 total parallels.
        // # zh_CN 每个线程跑一批。三道工序各执行 1、1、3 次，合计占用 5 并行。
        lines.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("gtnr.line.item.parallel_example"));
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
        // # Production Matrix Core I
        // # zh_CN 产线矩阵核心 I
        // #tr tile.gtneverreset.line_module.1.name
        // # Production Matrix Core II
        // # zh_CN 产线矩阵核心 II
        // #tr tile.gtneverreset.line_module.2.name
        // # Production Matrix Core III
        // # zh_CN 产线矩阵核心 III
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
        // #tr tile.gtneverreset.line_module.29.name
        // # Power Supply Line Module I
        // # zh_CN 产线供电模块 I
        // #tr tile.gtneverreset.line_module.30.name
        // # Power Supply Line Module II
        // # zh_CN 产线供电模块 II
        return super.getUnlocalizedName() + "." + getMetadata(stack.getItemDamage());
    }
}
