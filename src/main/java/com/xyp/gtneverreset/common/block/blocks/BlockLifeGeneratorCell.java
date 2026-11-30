package com.xyp.gtneverreset.common.block.blocks;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;

import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityLifeGeneratorCell;
import com.xyp.gtnrlib.mod.ModList;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.ItemList;

public final class BlockLifeGeneratorCell extends BlockContainer {

    public static final String REGISTRY_NAME = "life_generator_cell";

    public BlockLifeGeneratorCell() {
        super(Material.iron);
        // #tr tile.gtneverreset.life_generator_cell.name
        // # Life Generator Cell
        // # zh_CN 启命英发电机细胞
        setBlockName(ModList.GTNeverReset.getResourceLocation() + "." + REGISTRY_NAME);
        setBlockTextureName("iron_block");
        setHardness(2.0f);
        setStepSound(soundTypeMetal);
    }

    @Override
    public TileEntity createNewTileEntity(World world, int metadata) {
        return new TileEntityLifeGeneratorCell();
    }

    public boolean placeCell(World world, int x, int y, int z, int tier, int controllerX, int controllerY,
        int controllerZ, long round) {
        if (world.isRemote || tier < 0
            || tier >= ItemList.MACHINE_CASINGS.length
            || !world.blockExists(x, y, z)
            || !world.isAirBlock(x, y, z)
            || !world.setBlock(x, y, z, this, tier, 2)) return false;

        if (world.getTileEntity(x, y, z) instanceof TileEntityLifeGeneratorCell cell) {
            cell.bind(controllerX, controllerY, controllerZ, round);
            return true;
        }
        if (world.getBlock(x, y, z) == this) world.setBlockToAir(x, y, z);
        return false;
    }

    @Override
    public void updateTick(World world, int x, int y, int z, Random random) {
        if (world.isRemote) return;
        if (world.getTileEntity(x, y, z) instanceof TileEntityLifeGeneratorCell cell) {
            cell.checkOwnership(this);
        } else {
            world.setBlockToAir(x, y, z);
        }
    }

    @Override
    public int quantityDropped(Random random) {
        return 0;
    }

    @Override
    public int getMobilityFlag() {
        // A piston destroys the cell instead of pushing it.
        return 1;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int tier) {
        if (tier < 0 || tier >= ItemList.MACHINE_CASINGS.length || !ItemList.MACHINE_CASINGS[tier].hasBeenSet())
            return super.getIcon(side, 0);

        Block casing = ItemList.MACHINE_CASINGS[tier].getBlock();
        return casing.getIcon(side, tier);
    }
}
