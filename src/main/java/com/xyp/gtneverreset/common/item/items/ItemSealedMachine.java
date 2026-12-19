package com.xyp.gtneverreset.common.item.items;

import java.util.List;

import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.util.StatCollector;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.client.GTNRCreativeTabs;
import com.xyp.gtneverreset.common.gui.recipe.OrbitalPackingFrontend;
import com.xyp.gtneverreset.common.machine.orbital.MachinePackage;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public final class ItemSealedMachine extends Item {

    @SideOnly(Side.CLIENT)
    private IIcon installedIcon;

    public ItemSealedMachine() {
        // #tr item.gtnr.sealed_machine.name
        // # Blank Orbital Structure Module
        // # zh_CN 空白星环结构模组
        setUnlocalizedName("gtnr.sealed_machine");
        setCreativeTab(GTNRCreativeTabs.ITEMS);
        setTextureName(GTNeverReset.MODID + ":orbital_module");
        setMaxStackSize(1);
    }

    @Override
    public String getItemStackDisplayName(ItemStack stack) {
        ItemStack controller = MachinePackage.controller(stack);
        // #tr gtnr.orbital.module.name
        // # Orbital Structure Module · %s ×%s
        // # zh_CN 星环结构模组 · %s ×%s
        return controller == null ? super.getItemStackDisplayName(stack)
            : StatCollector.translateToLocalFormatted(
                "gtnr.orbital.module.name",
                controller.getDisplayName(),
                MachinePackage.quantity(stack));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerIcons(IIconRegister register) {
        super.registerIcons(register);
        installedIcon = register.registerIcon(GTNeverReset.MODID + ":orbital_module_filled");
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIconIndex(ItemStack stack) {
        return MachinePackage.sealed(stack) ? installedIcon : itemIcon;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(ItemStack stack, int pass) {
        return getIconIndex(stack);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer player, List<String> lines, boolean advanced) {
        if (!MachinePackage.sealed(stack)) {
            // #tr gtnr.orbital.module.blank
            // # Put in {\\GOLD}Orbital Ring{\\RESET} {\\AQUA}module slot{\\RESET} with machines & blocks to pack
            // # zh_CN 放入{\\GOLD}星环阵列{\\RESET}的{\\AQUA}模组槽{\\RESET}，配齐同种主机与结构材料即可封装
            lines.add(StatCollector.translateToLocal("gtnr.orbital.module.blank"));
            // #tr gtnr.orbital.module.cell
            // # Supply blocks in material slots and/or one regular {\\YELLOW}ME item storage cell{\\RESET}
            // # zh_CN 结构材料可放入材料槽，也可搭配一张常规 {\\YELLOW}ME 物品存储元件{\\RESET}
            lines.add(StatCollector.translateToLocal("gtnr.orbital.module.cell"));
            // #tr gtnr.orbital.module.nei
            // # {\\GRAY}Press U in NEI to browse all supported machines and block bills{\\RESET}
            // # zh_CN {\\GRAY}按 U 可在 NEI 中查询所有可封装机器与所需材料{\\RESET}
            lines.add(StatCollector.translateToLocal("gtnr.orbital.module.nei"));
            return;
        }
        MachinePackage.channelValues(stack)
            .forEach((key, value) -> {
                // #tr gtnr.orbital.module.channel
                // # {\\GRAY}%s {\\AQUA}%s{\\RESET}
                // # zh_CN {\\GRAY}%s {\\AQUA}%s{\\RESET}
                lines.add(
                    StatCollector.translateToLocalFormatted(
                        "gtnr.orbital.module.channel",
                        OrbitalPackingFrontend.channelLabel(key),
                        value));
            });
        if (MachinePackage.displayOnly(stack)) {
            // #tr gtnr.orbital.preview
            // # {\\YELLOW}NEI preview only{\\RESET} · Structure tier {\\AQUA}%s{\\RESET} (not usable)
            // # zh_CN {\\YELLOW}仅供 NEI 预览{\\RESET} · 结构档位 {\\AQUA}%s{\\RESET}（不可直接安装或拆封）
            lines.add(StatCollector.translateToLocalFormatted("gtnr.orbital.preview", MachinePackage.size(stack)));
            return;
        }
        int total = MachinePackage.total(stack);
        int paid = MachinePackage.paidCount(stack);
        if (total <= 0) {
            // #tr gtnr.orbital.package.single
            // # {\\AQUA}Singleblock machine{\\RESET} · no structure blocks needed
            // # zh_CN {\\AQUA}单方块机器{\\RESET} · 无需结构方块
            lines.add(StatCollector.translateToLocal("gtnr.orbital.package.single"));
        } else if (paid == total) {
            // #tr gtnr.orbital.package
            // # Structure tier {\\AQUA}%s{\\RESET} · {\\YELLOW}%s{\\RESET} structure blocks per machine
            // # zh_CN 结构档位 {\\AQUA}%s{\\RESET} · 每台含 {\\YELLOW}%s{\\RESET} 个结构方块
            lines.add(
                StatCollector.translateToLocalFormatted(
                    "gtnr.orbital.package",
                    MachinePackage.size(stack),
                    String.format("%,d", total)));
        } else {
            // #tr gtnr.orbital.package.partial
            // # Structure tier {\\AQUA}%s{\\RESET} · {\\YELLOW}%s / %s{\\RESET} blocks per machine
            // # zh_CN 结构档位 {\\AQUA}%s{\\RESET} · 每台含 {\\YELLOW}%s / %s{\\RESET} 个结构方块
            lines.add(
                StatCollector.translateToLocalFormatted(
                    "gtnr.orbital.package.partial",
                    MachinePackage.size(stack),
                    String.format("%,d", paid),
                    String.format("%,d", total)));
        }
        // #tr gtnr.orbital.package.hint
        // # Install on {\\AQUA}Modules{\\RESET} tab; unpack in {\\GOLD}module slot{\\RESET} for full refund
        // # zh_CN 放入{\\GOLD}星环阵列{\\RESET}的{\\AQUA}结构模组{\\RESET}页即可生效；放回模组槽拆封可全额取回
        lines.add(StatCollector.translateToLocal("gtnr.orbital.package.hint"));
    }
}
