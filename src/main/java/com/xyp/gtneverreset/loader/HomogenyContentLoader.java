package com.xyp.gtneverreset.loader;

import com.xyp.gtneverreset.common.block.blocks.beyondthestars.HomogenyBlocks;
import com.xyp.gtneverreset.common.fluid.beyondthestars.HomogenyFluids;
import com.xyp.gtneverreset.common.item.items.beyondthestars.HomogenyItems;
import com.xyp.gtneverreset.common.recipe.gtneverreset.HomogenyRecipes;

import cpw.mods.fml.common.event.FMLPreInitializationEvent;

public final class HomogenyContentLoader implements IContentLoader {

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        if (!BeyondTheStarsContentLoader.isEnabled()) return;
        HomogenyItems.register();
        HomogenyBlocks.register();
        HomogenyFluids.register();
    }

    @Override
    public void postInit() {
        if (!BeyondTheStarsContentLoader.isEnabled()) return;
        HomogenyRecipes.register();
    }
}
