package com.xyp.gtneverreset.loader;

import java.io.File;
import java.util.List;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.client.render.beyondthestars.BeyondTheStarsRenderers;
import com.xyp.gtneverreset.client.render.beyondthestars.KerrHoleRenderer;
import com.xyp.gtneverreset.common.block.blocks.BlockBeyondEyeStar;
import com.xyp.gtneverreset.common.block.blocks.BlockKerrHole;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.SLBlocks;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityKerrHole;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLCondensates;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLQuasarFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLRealityFluids;
import com.xyp.gtneverreset.common.item.items.beyondthestars.SLItems;
import com.xyp.gtneverreset.common.item.items.beyondthestars.SLP5Items;
import com.xyp.gtneverreset.common.item.items.beyondthestars.SLQuasarItems;
import com.xyp.gtneverreset.common.item.items.beyondthestars.SLUpgradeItems;
import com.xyp.gtneverreset.common.recipe.CraftingTableRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.AlloyBlastSmelterRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.AssemblerRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.AssemblyLineRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.BenderRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.CondensateAssemblerRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.CondensateGeneratorRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.FluidSolidifierRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.LargeChemicalReactorRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.VacuumFreezerRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.EyeRecipeRegistry;
import com.xyp.gtneverreset.common.recipe.gtneverreset.KerrDensificationRecipes;
import com.xyp.gtneverreset.config.ConfigRegistry;
import com.xyp.gtneverreset.utils.structure.BTSStructures;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public final class BeyondTheStarsContentLoader implements IContentLoader {

    private final QuasarContentLoader quasar = new QuasarContentLoader();

    public static final String ORIGINAL_MOD_ID = "beyondthestars";

    public static boolean isEnabled() {
        return !Loader.isModLoaded(ORIGINAL_MOD_ID);
    }

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        if (!isEnabled()) {
            GTNeverReset.LOG.info("skipping the Beyond-the-Stars port because the original mod is loaded");
            return;
        }
        ConfigRegistry.registerBeyondTheStars(false);
        SLItems.register();
        SLUpgradeItems.register();
        SLQuasarItems.register();
        SLP5Items.register();
        SLBlocks.register();
        SLFluids.register();
        SLQuasarFluids.register();
        SLCondensates.register();
        SLRealityFluids.register();
        BlockBeyondEyeStar.register();
        BlockKerrHole.register();
        quasar.preInit(event);
        for (IContentLoader loader : AdditionalContent.LOADERS) loader.preInit(event);
    }

    @Override
    public void init() {
        if (!isEnabled()) return;
        BTSStructures.registerChannels();
        SLBlocks.slGlass.registerGlassTiers();
        for (IContentLoader loader : AdditionalContent.LOADERS) loader.init();
    }

    @Override
    public void postInit() {
        if (!isEnabled()) return;
        quasar.postInit();
        CondensateGeneratorRecipes.registerAttractorDarkMatter();
        CondensateGeneratorRecipes.registerHomogenyRecipes();
        CondensateAssemblerRecipes.registerHomogenyRecipes();
        for (IContentLoader loader : AdditionalContent.LOADERS) loader.postInit();
        AssemblerRecipes.registerNuclearFuelRecipes();
        AssemblerRecipes.registerNuclearPlantRecipes();
        AssemblyLineRecipes.registerNuclearFuelRecipes();
        LargeChemicalReactorRecipes.registerNuclearFuelRecipes();
        VacuumFreezerRecipes.registerNuclearFuelRecipes();
        AlloyBlastSmelterRecipes.registerBeyondTheStarsRecipes();
        AssemblerRecipes.registerEyeAndKerrParts();
        AssemblerRecipes.registerFieldGeneratorRetrofitFrame();
        CraftingTableRecipes.registerLegacyKerrControllers();
        AssemblyLineRecipes.registerKerrControllers();
        AssemblyLineRecipes.registerEyeOfHarmony();
        CondensateAssemblerRecipes.registerEyeAndKerrRecipes();
        KerrDensificationRecipes.register();
        KerrDensificationRecipes.registerAttractorPellets();
        AssemblerRecipes.registerAttractorParts();
        AssemblyLineRecipes.registerAttractorParts();
        CondensateAssemblerRecipes.registerAttractorParts();
        BenderRecipes.registerAttractorDarkMatter();
        FluidSolidifierRecipes.registerAttractorDarkMatter();
    }

    @Override
    public void loadComplete() {
        if (!isEnabled()) return;
        EyeRecipeRegistry.onLoadComplete();
        CondensateAssemblerRecipes.registerResonanceChamberAlternatives();
        CondensateAssemblerRecipes.registerFieldGeneratorUpgrades();
        for (IContentLoader loader : AdditionalContent.LOADERS) loader.loadComplete();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void clientPreInit(File configDirectory) {
        if (!isEnabled()) return;
        ConfigRegistry.registerBeyondTheStars(true);
        quasar.clientPreInit(configDirectory);
        for (IContentLoader loader : AdditionalContent.LOADERS) loader.clientPreInit(configDirectory);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void clientInit() {
        if (!isEnabled()) return;
        BeyondTheStarsRenderers.register();
        quasar.clientInit();
        for (IContentLoader loader : AdditionalContent.LOADERS) loader.clientInit();
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityKerrHole.class, new KerrHoleRenderer());
    }

    @Override
    public void serverStarting(FMLServerStartingEvent event) {
        if (!isEnabled()) return;
        for (IContentLoader loader : AdditionalContent.LOADERS) loader.serverStarting(event);
    }

    @Override
    public void serverStopping() {
        if (!isEnabled()) return;
        for (IContentLoader loader : AdditionalContent.LOADERS) loader.serverStopping();
    }

    @Override
    public void serverStopped() {
        if (!isEnabled()) return;
        for (IContentLoader loader : AdditionalContent.LOADERS) loader.serverStopped();
    }

    private static final class AdditionalContent {

        private static final List<IContentLoader> LOADERS = List
            .of(new HomogenyContentLoader(), new NuclearFuelContentLoader(), new NuclearPlantContentLoader());
    }
}
