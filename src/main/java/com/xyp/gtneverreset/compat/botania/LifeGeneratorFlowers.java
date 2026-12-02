package com.xyp.gtneverreset.compat.botania;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;

import com.xyp.gtnrlib.mod.ModList;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import vazkii.botania.api.BotaniaAPI;
import vazkii.botania.common.block.ModBlocks;
import vazkii.botania.common.block.subtile.generating.SubTileDandelifeon;
import vazkii.botania.common.block.tile.TileSpecialFlower;
import vazkii.botania.common.item.block.ItemBlockSpecialFlower;
import vazkii.botania.common.lib.LibBlockNames;

public final class LifeGeneratorFlowers {

    private LifeGeneratorFlowers() {}

    public static boolean isAvailable() {
        return ModList.Botania.isModLoaded() && BotaniaContent.isAvailable();
    }

    public static ItemStack seed() {
        return isAvailable() ? BotaniaContent.seed() : null;
    }

    public static ItemStack cell() {
        return isAvailable() ? new ItemStack(BotaniaContent.cellItem()) : null;
    }

    public static boolean matches(ItemStack stack) {
        return stack != null && isAvailable() && BotaniaContent.matches(stack);
    }

    public static boolean matchesCell(ItemStack stack) {
        return stack != null && isAvailable()
            && stack.getItem() == BotaniaContent.cellItem()
            && stack.getItemDamage() == 0;
    }

    public static boolean isPlanted(World world, int x, int y, int z) {
        return isAvailable() && world.blockExists(x, y, z) && BotaniaContent.isPlanted(world, x, y, z);
    }

    @SideOnly(Side.CLIENT)
    public static IIcon icon() {
        return isAvailable() ? BotaniaContent.icon() : null;
    }

    @SideOnly(Side.CLIENT)
    public static IIcon cellIcon() {
        return ModList.Botania.isModLoaded() ? BotaniaContent.cellIcon() : null;
    }

    private static final class BotaniaContent {

        @SideOnly(Side.CLIENT)
        private static ItemStack iconStack;

        private static boolean isAvailable() {
            return ModBlocks.specialFlower != null && Item.getItemFromBlock(ModBlocks.specialFlower) != null
                && cellItem() != null;
        }

        private static Item cellItem() {
            return ModBlocks.cellBlock == null ? null : Item.getItemFromBlock(ModBlocks.cellBlock);
        }

        private static ItemStack seed() {
            return ItemBlockSpecialFlower.ofType(LibBlockNames.SUBTILE_DANDELIFEON);
        }

        private static boolean matches(ItemStack stack) {
            return stack.getItem() == Item.getItemFromBlock(ModBlocks.specialFlower)
                && LibBlockNames.SUBTILE_DANDELIFEON.equals(ItemBlockSpecialFlower.getType(stack));
        }

        private static boolean isPlanted(World world, int x, int y, int z) {
            return world.getBlock(x, y, z) == ModBlocks.specialFlower
                && world.getTileEntity(x, y, z) instanceof TileSpecialFlower flower
                && flower.getSubTile() instanceof SubTileDandelifeon;
        }

        @SideOnly(Side.CLIENT)
        private static IIcon icon() {
            if (iconStack == null) iconStack = seed();
            return BotaniaAPI.getSignatureForName(LibBlockNames.SUBTILE_DANDELIFEON)
                .getIconForStack(iconStack);
        }

        @SideOnly(Side.CLIENT)
        private static IIcon cellIcon() {
            return ModBlocks.cellBlock == null ? null : ModBlocks.cellBlock.getIcon(1, 0);
        }
    }
}
