package com.xyp.gtneverreset.common.block.blocks;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.world.World;

import com.xyp.gtneverreset.client.GTNRCreativeTabs;
import com.xyp.gtnrlib.mod.ModList;

import gregtech.api.GregTechAPI;

public final class BlockWorldCore extends Block {

    public static final String REGISTRY_NAME = "world_core";

    public BlockWorldCore() {
        super(Material.iron);
        // #tr tile.gtneverreset.world_core.name
        // # World Core
        // # zh_CN 世界核心
        setBlockName(ModList.GTNeverReset.getResourceLocation() + "." + REGISTRY_NAME);
        setBlockTextureName(ModList.GTNeverReset.getResourcePath(REGISTRY_NAME));
        setCreativeTab(GTNRCreativeTabs.BLOCKS);
        setStepSound(soundTypeMetal);
        setHardness(5);
        setResistance(10);
        setHarvestLevel("wrench", 2);
        GregTechAPI.registerMachineBlock(this, 1);
    }

    @Override
    public void onBlockAdded(World world, int x, int y, int z) {
        GregTechAPI.causeMachineUpdate(world, x, y, z);
    }

    @Override
    public void breakBlock(World world, int x, int y, int z, Block block, int metadata) {
        super.breakBlock(world, x, y, z, block, metadata);
        GregTechAPI.causeMachineUpdate(world, x, y, z);
    }
}
