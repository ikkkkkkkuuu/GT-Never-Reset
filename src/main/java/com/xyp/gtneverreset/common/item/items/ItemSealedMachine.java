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
            // # Insert in the Orbital Ring carrier slot with controllers and matching materials.
            // # zh_CN 放入星环阵列的载体槽，配齐主机及结构材料即可封装。
            lines.add(StatCollector.translateToLocal("gtnr.orbital.module.blank"));
            // #tr gtnr.orbital.module.cell
            // # Supply building blocks in the material slots or on one ME item storage cell.
            // # zh_CN 结构材料可放入材料槽或一张 ME 物品存储元件。
            lines.add(StatCollector.translateToLocal("gtnr.orbital.module.cell"));
            return;
        }
        if (MachinePackage.displayOnly(stack)) {
            // #tr gtnr.orbital.preview
            // # NEI preview only · structure setting %s
            // # zh_CN 仅供 NEI 预览 · 结构参数 %s
            lines.add(StatCollector.translateToLocalFormatted("gtnr.orbital.preview", MachinePackage.size(stack)));
            return;
        }
        // #tr gtnr.orbital.package
        // # Structure setting %s · %s / %s blocks per machine
        // # zh_CN 结构参数 %s · 每台已装入 %s / %s 个方块
        lines.add(
            StatCollector.translateToLocalFormatted(
                "gtnr.orbital.package",
                MachinePackage.size(stack),
                MachinePackage.paidCount(stack),
                MachinePackage.total(stack)));
        // #tr gtnr.orbital.package.hint
        // # Place in one slot on the Modules tab. Unpack to recover the blank module and contents.
        // # zh_CN 在星环阵列的结构模组页每格放入一个封装，拆封可取回空白模组、主机和材料。
        lines.add(StatCollector.translateToLocal("gtnr.orbital.package.hint"));
    }
}
