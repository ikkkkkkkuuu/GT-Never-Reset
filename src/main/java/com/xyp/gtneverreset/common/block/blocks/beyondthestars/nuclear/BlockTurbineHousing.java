package com.xyp.gtneverreset.common.block.blocks.beyondthestars.nuclear;

import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.client.GTNRCreativeTabs;
import com.xyp.gtneverreset.common.block.blocks.tile.beyondthestars.nuclear.TileEntityTurbineHousing;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItems;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** A rotor socket whose metadata records the spin direction used by the Spine. */
public class BlockTurbineHousing extends BlockContainer {

    public static final int META_CW = 0;
    public static final int META_CCW = 1;

    private static final String TEXTURE = GTNeverReset.MODID + ":beyond_the_stars/turbineHousing";

    @SideOnly(Side.CLIENT)
    private IIcon cwIcon;
    @SideOnly(Side.CLIENT)
    private IIcon ccwIcon;

    public BlockTurbineHousing() {
        super(Material.iron);
        setHardness(6.0F);
        setResistance(12.0F);
        setStepSound(soundTypeMetal);
        // @formatter:off
        // #tr tile.gtneverreset.beyond_the_stars.turbineHousing.name
        // # Turbine Housing
        // # zh_CN 汽轮机外壳
        // #tr tile.gtneverreset.beyond_the_stars.turbineHousing.tooltip
        // # A rotor socket of the plant's turbine.\nSpine (§f4§7): right-click to flip the spin.\nGallery (§f8§7): right-click with a §fTurbine Rotor§7 to seat it.\n§8Sneak-right-click empty-handed to remove it.\nOnly gallery rotors count.
        // # zh_CN 核电园区汽轮机的转子插槽。\n主轴段（§f4§7 个）：右键切换旋转方向。\n转子廊道（§f8§7 个）：手持§f汽轮机转子§7右键装入。\n§8空手潜行右键可取出转子。\n仅转子廊道内的转子参与发电。
        // @formatter:on
        setBlockName(GTNeverReset.MODID + ".beyond_the_stars.turbineHousing");
        setBlockTextureName(TEXTURE + "CW");
        setCreativeTab(GTNRCreativeTabs.BLOCKS);
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new TileEntityTurbineHousing();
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
        if (held != null && held.getItem() == BTSItems.turbineRotor) {
            if (world.isRemote) return true;
            if (!(world.getTileEntity(x, y, z) instanceof TileEntityTurbineHousing housing)) return false;
            return seatRotor(player, held, housing);
        }

        if (player.isSneaking()) {
            if (held != null) return false;
            if (world.isRemote) return true;
            return world.getTileEntity(x, y, z) instanceof TileEntityTurbineHousing housing
                && extractRotor(player, housing);
        }

        if (world.isRemote) return true;
        final int spin = world.getBlockMetadata(x, y, z) == META_CW ? META_CCW : META_CW;
        world.setBlockMetadataWithNotify(x, y, z, spin, 3);
        // #tr chat.gtneverreset.beyond_the_stars.turbineHousing.clockwise
        // # CLOCKWISE
        // # zh_CN 顺时针
        // #tr chat.gtneverreset.beyond_the_stars.turbineHousing.anticlockwise
        // # ANTICLOCKWISE
        // # zh_CN 逆时针
        final String direction = spin == META_CW ? "chat.gtneverreset.beyond_the_stars.turbineHousing.clockwise"
            : "chat.gtneverreset.beyond_the_stars.turbineHousing.anticlockwise";
        // #tr chat.gtneverreset.beyond_the_stars.turbineHousing.spin
        // # Spin: %s
        // # zh_CN 旋转方向：%s
        final ChatComponentTranslation title = new ChatComponentTranslation(
            "chat.gtneverreset.beyond_the_stars.turbineHousing.spin",
            new ChatComponentTranslation(direction));
        title.getChatStyle()
            .setColor(EnumChatFormatting.AQUA);
        player.addChatMessage(title);
        // @formatter:off
        // #tr chat.gtneverreset.beyond_the_stars.turbineHousing.spin_rule
        // # Spine: turning with the swirl of the housings nearer the silo adds speed, against it adds efficiency. Gallery stages ignore spin.
        // # zh_CN 主轴段：顺着靠近竖井的外壳形成的涡流旋转可提高转速，逆向可提高效率。转子廊道不受旋转方向影响。
        // @formatter:on
        final ChatComponentTranslation rule = new ChatComponentTranslation(
            "chat.gtneverreset.beyond_the_stars.turbineHousing.spin_rule");
        rule.getChatStyle()
            .setColor(EnumChatFormatting.GRAY);
        player.addChatMessage(rule);
        return true;
    }

    @Override
    public void breakBlock(World world, int x, int y, int z, Block block, int meta) {
        if (world.getBlock(x, y, z) == this) return;
        if (!world.isRemote && world.getTileEntity(x, y, z) instanceof TileEntityTurbineHousing housing) {
            final ItemStack rotor = housing.extractRotor();
            if (rotor != null) {
                world.spawnEntityInWorld(new EntityItem(world, x + 0.5, y + 0.5, z + 0.5, rotor));
            }
        }
        super.breakBlock(world, x, y, z, block, meta);
    }

    @Override
    public int damageDropped(int meta) {
        return META_CW;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        cwIcon = register.registerIcon(TEXTURE + "CW");
        ccwIcon = register.registerIcon(TEXTURE + "CCW");
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        return meta == META_CCW ? ccwIcon : cwIcon;
    }

    private static boolean seatRotor(EntityPlayer player, ItemStack held, TileEntityTurbineHousing housing) {
        if (housing.hasRotor()) {
            // #tr chat.gtneverreset.beyond_the_stars.turbineHousing.occupied
            // # A rotor is already seated - sneak-right-click empty-handed to pull it
            // # zh_CN 已装有转子，空手潜行右键可取出
            player.addChatMessage(
                new ChatComponentTranslation("chat.gtneverreset.beyond_the_stars.turbineHousing.occupied"));
            return true;
        }
        if (!housing.installRotor(held)) return false;
        if (!player.capabilities.isCreativeMode) {
            held.stackSize--;
            if (held.stackSize == 0) player.setCurrentItemOrArmor(0, null);
            player.inventoryContainer.detectAndSendChanges();
        }
        // #tr chat.gtneverreset.beyond_the_stars.turbineHousing.seated
        // # Turbine Rotor seated (wear %s/%s)
        // # zh_CN 已装入汽轮机转子（磨损 %s/%s）
        player.addChatMessage(
            new ChatComponentTranslation(
                "chat.gtneverreset.beyond_the_stars.turbineHousing.seated",
                housing.getRotorDamage(),
                held.getMaxDamage()));
        return true;
    }

    private static boolean extractRotor(EntityPlayer player, TileEntityTurbineHousing housing) {
        final ItemStack rotor = housing.extractRotor();
        if (rotor == null) return false;
        // #tr chat.gtneverreset.beyond_the_stars.turbineHousing.extracted
        // # Turbine Rotor extracted (wear %s/%s)
        // # zh_CN 已取出汽轮机转子（磨损 %s/%s）
        player.addChatMessage(
            new ChatComponentTranslation(
                "chat.gtneverreset.beyond_the_stars.turbineHousing.extracted",
                rotor.getItemDamage(),
                rotor.getMaxDamage()));
        if (!player.inventory.addItemStackToInventory(rotor)) {
            player.entityDropItem(rotor, 0.5F);
        }
        player.inventoryContainer.detectAndSendChanges();
        return true;
    }
}
