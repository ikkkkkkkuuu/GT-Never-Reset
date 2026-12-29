package com.xyp.gtneverreset.loader;

import com.gtnewhorizon.gtnhlib.chat.ChatComponentCustomRegistry;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityOverloadedProvider;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityPackagedProvider;
import com.xyp.gtneverreset.common.crafting.CraftingCompletionService;
import com.xyp.gtneverreset.common.machine.hatch.CircuitMEPatternBuffer;
import com.xyp.gtneverreset.common.machine.hatch.CrossRecipeMEPatternBuffer;
import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputME;
import com.xyp.gtneverreset.common.machine.multiblock.AssemblerMatrix;
import com.xyp.gtneverreset.common.me.ChatComponentInterfaceNameSuffix;
import com.xyp.gtneverreset.common.me.request.CraftingRequests;
import com.xyp.gtneverreset.common.me.request.FluidCraftingRequests;
import com.xyp.gtneverreset.common.me.request.ItemCraftingRequests;
import com.xyp.gtneverreset.common.me.routing.RecipeRoutingTasks;
import com.xyp.gtneverreset.compat.thaumicenergistics.VaultMicroscopeScan;
import com.xyp.gtnrlib.mod.ModList;

import appeng.api.AEApi;
import cpw.mods.fml.common.FMLCommonHandler;

public final class MELoader implements IContentLoader {

    @Override
    public void init() {
        var gridCaches = AEApi.instance()
            .registries()
            .gridCache();
        gridCaches.registerGridCache(FluidCraftingRequests.class, FluidCraftingRequests.class);
        gridCaches.registerGridCache(ItemCraftingRequests.class, ItemCraftingRequests.class);

        var eventBus = FMLCommonHandler.instance()
            .bus();
        eventBus.register(CraftingRequests.DISPATCHER);
        eventBus.register(RecipeRoutingTasks.INSTANCE);
        if (ModList.Thaumcraft.isModLoaded() && ModList.ThaumicEnergistics.isModLoaded()) {
            eventBus.register(VaultMicroscopeScan.INSTANCE);
        }
        if (!ModList.AE2ConvenienceFeatures.isModLoaded()) {
            eventBus.register(CraftingCompletionService.INSTANCE);
        }
    }

    @Override
    public void postInit() {
        var interfaceTerminal = AEApi.instance()
            .registries()
            .interfaceTerminal();
        interfaceTerminal.register(AssemblerMatrix.class);
        interfaceTerminal.register(SuperMTEHatchCraftingInputME.class);
        interfaceTerminal.register(CircuitMEPatternBuffer.class);
        interfaceTerminal.register(CrossRecipeMEPatternBuffer.class);
        interfaceTerminal.register(TileEntityOverloadedProvider.class);
        interfaceTerminal.register(TileEntityPackagedProvider.class);
        ChatComponentCustomRegistry.register(ChatComponentInterfaceNameSuffix::new);
    }

    @Override
    public void serverStopped() {
        CraftingCompletionService.clear();
        RecipeRoutingTasks.clear();
        CraftingRequests.DISPATCHER.clear();
        if (ModList.Thaumcraft.isModLoaded() && ModList.ThaumicEnergistics.isModLoaded()) {
            VaultMicroscopeScan.INSTANCE.clear();
        }
    }
}
