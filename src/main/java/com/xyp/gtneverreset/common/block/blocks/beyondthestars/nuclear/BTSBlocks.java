package com.xyp.gtneverreset.common.block.blocks.beyondthestars.nuclear;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.block.blocks.item.beyondthestars.nuclear.ItemBlockNuclearPlant;
import com.xyp.gtneverreset.common.block.blocks.tile.beyondthestars.nuclear.TileEntityRodLoadingPort;
import com.xyp.gtneverreset.common.block.blocks.tile.beyondthestars.nuclear.TileEntityTurbineHousing;

import cpw.mods.fml.common.registry.GameRegistry;

public final class BTSBlocks {

    public static BlockReactorFuelColumn reactorFuelColumn;
    public static BlockRodLoadingPort rodLoadingPort;
    public static BlockTurbineHousing turbineHousing;

    private BTSBlocks() {}

    public static void register() {
        reactorFuelColumn = new BlockReactorFuelColumn();
        GameRegistry.registerBlock(reactorFuelColumn, ItemBlockNuclearPlant.class, "bts_reactorFuelColumn");
        rodLoadingPort = new BlockRodLoadingPort();
        GameRegistry.registerBlock(rodLoadingPort, ItemBlockNuclearPlant.class, "bts_rodLoadingPort");
        GameRegistry.registerTileEntity(TileEntityRodLoadingPort.class, GTNeverReset.MODID + ":bts_rod_loading_port");
        turbineHousing = new BlockTurbineHousing();
        GameRegistry.registerBlock(turbineHousing, ItemBlockNuclearPlant.class, "bts_turbineHousing");
        GameRegistry.registerTileEntity(TileEntityTurbineHousing.class, GTNeverReset.MODID + ":bts_turbine_housing");
    }
}
