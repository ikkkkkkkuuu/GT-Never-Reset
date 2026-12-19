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
            // # Place in the Orbital Ring module slot with controllers and structure blocks to pack.
            // # zh_CN 放入星环阵列的模组槽，配齐主机与结构材料即可封装。
            lines.add(StatCollector.translateToLocal("gtnr.orbital.module.blank"));
            // #tr gtnr.orbital.module.cell
            // # Supply structure blocks in the material slots and/or one regular ME item storage cell.
            // # zh_CN 结构材料可放在材料槽中，也可搭配一张常规 ME 物品存储元件。
            lines.add(StatCollector.translateToLocal("gtnr.orbital.module.cell"));
            return;
        }
        if (MachinePackage.displayOnly(stack)) {
            // #tr gtnr.orbital.preview
            // # NEI preview only · Structure tier %s
            // # zh_CN 仅供 NEI 预览 · 结构档位 %s
            lines.add(StatCollector.translateToLocalFormatted("gtnr.orbital.preview", MachinePackage.size(stack)));
            return;
        }
        int total = MachinePackage.total(stack);
        int paid = MachinePackage.paidCount(stack);
        if (total <= 0) {
            // #tr gtnr.orbital.package.single
            // # Singleblock machine · no structure blocks needed
            // # zh_CN 单方块机器 · 无需结构方块
            lines.add(StatCollector.translateToLocal("gtnr.orbital.package.single"));
        } else if (paid == total) {
            // #tr gtnr.orbital.package
            // # Structure tier %s · %s structure blocks per machine
            // # zh_CN 结构档位 %s · 每台含 %s 个结构方块
            lines.add(
                StatCollector.translateToLocalFormatted(
                    "gtnr.orbital.package",
                    MachinePackage.size(stack),
                    String.format("%,d", total)));
        } else {
            // #tr gtnr.orbital.package.partial
            // # Structure tier %s · %s / %s blocks per machine
            // # zh_CN 结构档位 %s · 每台含 %s / %s 个结构方块
            lines.add(
                StatCollector.translateToLocalFormatted(
                    "gtnr.orbital.package.partial",
                    MachinePackage.size(stack),
                    String.format("%,d", paid),
                    String.format("%,d", total)));
        }
        // #tr gtnr.orbital.package.hint
        // # Place on the Modules tab to use, or unpack in the module slot to recover everything.
        // # zh_CN 放入星环阵列“结构模组”页即可生效；放回模组槽拆封可全额取回。
        lines.add(StatCollector.translateToLocal("gtnr.orbital.package.hint"));
    }
}
