package com.xyp.gtneverreset.common.block.blocks.beyondthestars.nuclear;

import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.client.GTNRCreativeTabs;
import com.xyp.gtneverreset.common.block.blocks.tile.beyondthestars.nuclear.TileEntityRodLoadingPort;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Optional inventory above a fuel pillar, filled by hand or via item automation. */
public class BlockRodLoadingPort extends BlockContainer {

    private static final String TEXTURE = GTNeverReset.MODID + ":beyond_the_stars/rodLoadingPort";

    @SideOnly(Side.CLIENT)
    private IIcon sideIcon;
    @SideOnly(Side.CLIENT)
    private IIcon topIcon;

    public BlockRodLoadingPort() {
        super(Material.iron);
        setHardness(5.0F);
        setResistance(10.0F);
        setStepSound(soundTypeMetal);
        // @formatter:off
        // #tr tile.gtneverreset.beyond_the_stars.rodLoadingPort.name
        // # Rod Loading Port
        // # zh_CN 燃料棒装填口
        // #tr tile.gtneverreset.beyond_the_stars.rodLoadingPort.tooltip
        // # Optional: sits on a §fReactor Silo§7 pillar.\nHand-feed fuel rods here.
        // # zh_CN 可选方块，放在§f反应堆竖井§7的燃料柱顶端。\n可在此手动装填燃料棒。
        // @formatter:on
        setBlockName(GTNeverReset.MODID + ".beyond_the_stars.rodLoadingPort");
        setBlockTextureName(TEXTURE + "Side");
        setCreativeTab(GTNRCreativeTabs.BLOCKS);
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new TileEntityRodLoadingPort();
    }

    @Override
    public int getRenderType() {
        return 0;
    }

    @Override
    public boolean isOpaqueCube() {
        return true;
    }

    @Override
    public boolean renderAsNormalBlock() {
        return true;
    }

    @Override
    public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX,
        float hitY, float hitZ) {
        final ItemStack held = player.getHeldItem();
        if (!TileEntityRodLoadingPort.isFuelRod(held)) return false;
        if (world.isRemote) return true;
        if (!(world.getTileEntity(x, y, z) instanceof TileEntityRodLoadingPort port)) return false;

        if (player.capabilities.isCreativeMode) {
            port.insertRods(held.copy());
        } else {
            port.insertRods(held);
            if (held.stackSize == 0) player.setCurrentItemOrArmor(0, null);
            player.inventoryContainer.detectAndSendChanges();
        }
        return true;
    }

    @Override
    public void breakBlock(World world, int x, int y, int z, Block block, int meta) {
        if (world.getBlock(x, y, z) == this) return;
        if (!world.isRemote && world.getTileEntity(x, y, z) instanceof TileEntityRodLoadingPort port) {
            for (int slot = 0; slot < port.getSizeInventory(); slot++) {
                final ItemStack stack = port.getStackInSlotOnClosing(slot);
                if (stack != null && stack.stackSize > 0) {
                    world.spawnEntityInWorld(new EntityItem(world, x + 0.5, y + 0.5, z + 0.5, stack));
                }
            }
        }
        super.breakBlock(world, x, y, z, block, meta);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        sideIcon = register.registerIcon(TEXTURE + "Side");
        topIcon = register.registerIcon(TEXTURE + "Top");
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        return side == 0 || side == 1 ? topIcon : sideIcon;
    }
}
