package com.xyp.gtneverreset.common.block.blocks;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.client.GTNRCreativeTabs;
import com.xyp.gtneverreset.common.crafting.line.LineHardware;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.GregTechAPI;

public final class BlockLineModule extends Block {

    public static final String NAME = "line_module";
    public static final int CORE_COUNT = 3;
    // Preserve the original two banks of 13. Power modules use the next two metadata values.
    public static final int MODULE_COUNT = 13;
    private static final int POWER_META = CORE_COUNT + MODULE_COUNT * 2;
    private final IIcon[] icons = new IIcon[POWER_META + 2];
    private final IIcon[] caps = new IIcon[icons.length];

    /** Item damage of the processing or upgrade module in {@code socket}; level 2 selects the II variant. */
    public static int moduleMeta(int socket, int level) {
        if (socket == LineHardware.POWER) return POWER_META + (level >= 2 ? 1 : 0);
        return CORE_COUNT + socket + (level >= 2 ? MODULE_COUNT : 0);
    }

    public static int moduleIndex(int meta) {
        return meta >= POWER_META ? LineHardware.POWER : (meta - CORE_COUNT) % MODULE_COUNT;
    }

    public static int moduleLevel(int meta) {
        return meta == moduleMeta(moduleIndex(meta), 2) ? 2 : 1;
    }

    public BlockLineModule() {
        super(Material.iron);
        setBlockName(GTNeverReset.MODID + "." + NAME);
        setCreativeTab(GTNRCreativeTabs.BLOCKS);
        setStepSound(soundTypeMetal);
        setHardness(5);
        setResistance(10);
        setHarvestLevel("wrench", 2);
        GregTechAPI.registerMachineBlock(this, -1);
    }

    @Override
    public void onBlockAdded(World world, int x, int y, int z) {
        GregTechAPI.causeMachineUpdate(world, x, y, z);
    }

    @Override
    public void breakBlock(World world, int x, int y, int z, Block block, int meta) {
        super.breakBlock(world, x, y, z, block, meta);
        GregTechAPI.causeMachineUpdate(world, x, y, z);
    }

    @Override
    public String getHarvestTool(int metadata) {
        return super.getHarvestTool(0);
    }

    @Override
    public int getHarvestLevel(int metadata) {
        return super.getHarvestLevel(0);
    }

    @Override
    public boolean isToolEffective(String type, int metadata) {
        return super.isToolEffective(type, 0);
    }

    @Override
    public int damageDropped(int meta) {
        return meta >= 0 && meta < icons.length ? meta : 0;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        for (int i = 0; i < icons.length; i++) {
            icons[i] = register.registerIcon(GTNeverReset.MODID + ":line/module_" + i);
            caps[i] = register.registerIcon(GTNeverReset.MODID + ":line/cap_" + i);
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        return (side == 0 || side == 1 ? caps : icons)[damageDropped(meta)];
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void getSubBlocks(Item item, CreativeTabs tab, List<ItemStack> stacks) {
        for (int i = 0; i < icons.length; i++) stacks.add(new ItemStack(item, 1, i));
    }
}
