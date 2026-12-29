package com.xyp.gtneverreset.qa;

import static gregtech.api.recipe.RecipeMaps.fluidExtractionRecipes;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.IIcon;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.cropsnh.api.CropsNHCrops;
import com.gtnewhorizon.cropsnh.api.ICropCard;
import com.gtnewhorizon.cropsnh.api.ICropMutation;
import com.gtnewhorizon.cropsnh.api.SeedPlantingResult;
import com.gtnewhorizon.cropsnh.compatibility.NEI.NEICropsNHCropHandler;
import com.gtnewhorizon.cropsnh.compatibility.NEI.NEICropsNHCropstickBreedingHandler;
import com.gtnewhorizon.cropsnh.farming.SeedStats;
import com.gtnewhorizon.cropsnh.farming.registries.CropRegistry;
import com.gtnewhorizon.cropsnh.farming.registries.MutationRegistry;
import com.gtnewhorizon.cropsnh.init.CropsNHBlocks;
import com.gtnewhorizon.cropsnh.recipes.CropsNHGTRecipeMaps;
import com.gtnewhorizon.cropsnh.tileentity.TileEntityCropSticks;
import com.xyp.gtneverreset.compat.cropsnh.ExplosiveFlowerCrop;
import com.xyp.gtneverreset.compat.cropsnh.NetherStarFlowerCrop;
import com.xyp.gtneverreset.compat.cropsnh.RocketFuelFlowerCrop;
import com.xyp.gtneverreset.compat.cropsnh.SunnariumFlowerCrop;
import com.xyp.gtneverreset.config.CropsNHConfig;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import codechicken.nei.recipe.GuiRecipe;
import codechicken.nei.recipe.GuiUsageRecipe;
import codechicken.nei.recipe.Recipe.RecipeId;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEBasicMachine;
import gregtech.nei.GTNEIDefaultHandler;
import gtPlusPlus.core.fluids.GTPPFluids;

@Mod(modid = "rocketfuelflowerqa", name = "Rocket Fuel Flower QA", version = "1", dependencies = "after:gtneverreset")
public final class RocketFuelFlowerChecks {

    private final StringBuilder report = new StringBuilder();
    private volatile boolean ready;
    private volatile Throwable failure;
    private boolean launched, showingRecipe, finished;
    private int ticks, frames, extractionTicks;
    private MTEBasicMachine extractor;
    private Object cofhListener;
    private ICropCard crop;
    private ItemStack leaf;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void server(TickEvent.ServerTickEvent event) {
        if (ready || failure != null || event.phase != TickEvent.Phase.END || !GregTechAPI.sFullLoadFinished) return;
        var players = MinecraftServer.getServer()
            .getConfigurationManager().playerEntityList;
        if (players.isEmpty()) return;
        try {
            if (extractor != null) {
                var fluid = extractor.getDrainableStack();
                if (fluid == null && ++extractionTicks < 200) return;
                require(
                    fluid != null && fluid.getFluid() == GTPPFluids.RP1RocketFuel
                        && fluid.amount == 100
                        && extractor.getStackInSlot(extractor.getInputSlot()) == null,
                    "HV fluid extractor consumed the leaf and filled its output tank with 100 L of RP-1 rocket fuel");
                ready = true;
                return;
            }
            CropsNHConfig.enableInstantGrowth = false;
            CropsNHConfig.enableFastGrowthTickRate = false;
            crop = CropRegistry.instance.get(RocketFuelFlowerCrop.ID);
            require(
                crop != null && crop.getTier() == 10 && crop.getMachineBreedingRecipeTier() == VoltageIndex.HV,
                "tier 10 rocket fuel flower with HV machine breeding");
            var mutations = MutationRegistry.instance.getDeterministicMutations()
                .stream()
                .filter(m -> m.getOutput() == crop)
                .toList();
            require(mutations.size() == 1, "one deterministic mutation");
            var mutation = mutations.get(0);
            var parents = new ArrayList<>(List.of(CropsNHCrops.OilBerry, CropsNHCrops.Blazereed));
            require(
                mutation.getParentCount() == 2 && mutation.getParents()
                    .containsAll(parents),
                "Oil Berry x Blazereed");
            var steel = Materials.StainlessSteel.getBlocks(1);
            int[] cost = mutation.canBreed(parents, null, new ItemStack[] { steel.copy() });
            require(
                cost != null && cost[0] == 1 && mutation.canBreed(parents, null, new ItemStack[0]) == null,
                "machine breeding requires one stainless steel block");
            require(
                CropsNHGTRecipeMaps.fakeCropBreederRecipeMap.getAllRecipes()
                    .stream()
                    .anyMatch(r -> r.getMetadata(CropsNHGTRecipeMaps.CROPSNH_CROP_MUTATION_METADATAKEY) == mutation),
                "machine breeding recipe visible in NEI");
            var player = (EntityPlayerMP) players.get(0);
            plant(player, steel, mutation);
            verifyExtraction();
            startExtractor(player.worldObj);
        } catch (Throwable error) {
            failure = error;
        }
    }

    private void plant(EntityPlayerMP player, ItemStack steel, ICropMutation mutation) {
        var world = player.worldObj;
        world.getGameRules()
            .setOrCreateGameRule("doDaylightCycle", "false");
        world.getGameRules()
            .setOrCreateGameRule("randomTickSpeed", "0");
        world.setWorldTime(6000);
        var seed = crop.getSeedItem(new SeedStats((byte) 31, (byte) 31, (byte) 31, true));
        for (int x = -5; x <= 8; x++) {
            for (int z = -7; z <= 4; z++) world.setBlock(x, 77, z, Blocks.grass);
        }
        for (int x = 0; x < 4; x++) {
            world.setBlock(x, 78, 0, Block.getBlockFromItem(steel.getItem()), steel.getItemDamage(), 3);
            world.setBlock(x, 79, 0, Blocks.farmland, 7, 3);
            world.setBlock(x, 80, 0, CropsNHBlocks.blockCropSticks);
            var tile = (TileEntityCropSticks) world.getTileEntity(x, 80, 0);
            require(
                tile.tryPlantSeed(seed.copy())
                    .getLeft() == SeedPlantingResult.SUCCESS && tile.areGrowthRequirementsMet(),
                "planted above stainless steel at " + x);
            if (x == 0) {
                var parents = new ArrayList<>(mutation.getParents());
                require(mutation.canBreed(parents, world, tile, x, 80, 0), "in-world breeding accepts stainless steel");
                world.setBlock(x, 78, 0, Blocks.stone);
                require(
                    !tile.areGrowthRequirementsMet() && !mutation.canBreed(parents, world, tile, x, 80, 0),
                    "stone cannot replace stainless steel for growth or breeding");
                world.setBlock(x, 78, 0, Block.getBlockFromItem(steel.getItem()), steel.getItemDamage(), 3);
                require(
                    tile.areGrowthRequirementsMet() && tile.harvest(1.0) == null,
                    "immature flower cannot be harvested");
                tile.setGrowthProgress(crop.getGrowthDuration());
                var drops = tile.harvest(1.0);
                require(
                    drops != null && !drops.isEmpty()
                        && drops.stream()
                            .allMatch(GTNRItemList.RocketFuelLeaf.get(1)::isItemEqual)
                        && tile.hasCrop()
                        && !tile.isMature(),
                    "mature flower yields only leaves and regrows");
                leaf = drops.get(0)
                    .copy();
                leaf.stackSize = 1;
            }
            tile.setGrowthProgress(crop.getGrowthDuration() * x / 3);
            require(crop.getSpriteIndex(tile) == x, "growth stage " + (x + 1));
            world.markBlockForUpdate(x, 80, 0);
        }
        player.inventory.setInventorySlotContents(0, seed);
        player.inventory.setInventorySlotContents(1, leaf.copy());
        player.capabilities.isFlying = true;
        player.sendPlayerAbilities();
        player.setPositionAndUpdate(2, 80.1, 2.85);
    }

    private void verifyExtraction() {
        var matches = fluidExtractionRecipes.findRecipeQuery()
            .items(leaf.copy())
            .voltage(512)
            .findAll()
            .toList();
        require(matches.size() == 1, "one HV fluid extraction recipe for the harvested leaf");
        var recipe = matches.get(0);
        require(
            recipe.mEnabled && !recipe.mFakeRecipe
                && recipe.mInputs.length == 1
                && ItemStack.areItemStacksEqual(leaf, recipe.mInputs[0])
                && recipe.mFluidInputs.length == 0
                && recipe.mOutputs.length == 0
                && recipe.mFluidOutputs.length == 1
                && recipe.mEUt == 240
                && recipe.mDuration == 40,
            "one leaf, no other inputs or byproducts, 240 EU/t for 40 ticks");
        var output = recipe.mFluidOutputs[0];
        String name = output.getFluid()
            .getName();
        require(
            output.amount == 100 && output.getFluid() == GTPPFluids.RP1RocketFuel
                && "fluid.rocketfuelmixb".equals(name),
            "extraction output " + output.amount + " L " + name);
    }

    private void startExtractor(World world) {
        world.setBlock(6, 78, 2, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(6, 78, 2);
        tile.setInitialValuesAsNBT(
            null,
            (short) ItemList.Machine_HV_FluidExtractor.get(1)
                .getItemDamage());
        tile.setFrontFacing(ForgeDirection.NORTH);
        extractor = (MTEBasicMachine) tile.getMetaTileEntity();
        tile.setStoredEU(extractor.maxEUStore());
        tile.setInventorySlotContents(extractor.getInputSlot(), leaf.copy());
        tile.enableWorking();
    }

    @SubscribeEvent
    public void client(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getMinecraft();
        if (finished) {
            if (mc.theWorld != null) {
                mc.theWorld.sendQuittingDisconnectingPacket();
                mc.loadWorld(null);
                mc.displayGuiScreen(new GuiMainMenu());
            }
            mc.shutdown();
            return;
        }
        try {
            if (failure != null) throw failure;
            if (++ticks > 2400) throw new AssertionError("QA timeout");
            if (!launched && mc.theWorld == null && mc.currentScreen != null && ticks > 60) {
                launched = true;
                mc.gameSettings.pauseOnLostFocus = false;
                if (Loader.isModLoaded("CoFHCore")) {
                    // Avoid a concurrent ore dictionary rebuild during integrated server login.
                    cofhListener = Class.forName("cofh.core.util.FMLEventHandler")
                        .getField("instance")
                        .get(null);
                    FMLCommonHandler.instance()
                        .bus()
                        .unregister(cofhListener);
                }
                mc.launchIntegratedServer(
                    "rocket-fuel-" + System.currentTimeMillis(),
                    "Rocket Fuel Flower QA",
                    new WorldSettings(42, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
            }
            if (!ready || mc.thePlayer == null || showingRecipe) return;
            if (cofhListener != null) {
                FMLCommonHandler.instance()
                    .bus()
                    .register(cofhListener);
                cofhListener = null;
            }
            if (mc.currentScreen != null) mc.displayGuiScreen(null);
            mc.gameSettings.hideGUI = true;
            mc.thePlayer.capabilities.isFlying = true;
            mc.thePlayer.setPositionAndRotation(2, 81.72, 2.85, 180, 33);
        } catch (Throwable error) {
            finish(error);
        }
    }

    @SubscribeEvent
    public void render(TickEvent.RenderTickEvent event) {
        if (!ready || finished || event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.theWorld.getTileEntity(3, 80, 0) == null || ++frames < 80) return;
        try {
            if (showingRecipe) {
                screenshot(mc, "rocket-fuel-extraction.png");
                finish(null);
                return;
            }
            verifySprites();
            screenshot(mc, "rocket-fuel-stages.png");
            mc.ingameGUI.getChatGUI()
                .clearChatMessages();
            mc.gameSettings.hideGUI = false;
            var harvest = new NEICropsNHCropHandler();
            harvest.loadCraftingRecipes(leaf);
            var breeding = new NEICropsNHCropstickBreedingHandler();
            breeding.loadCraftingRecipes(crop.getSeedItem(SeedStats.DEFAULT_ANALYZED));
            require(harvest.numRecipes() == 1 && breeding.numRecipes() == 1, "NEI harvest and breeding pages");
            require(GuiUsageRecipe.openRecipeGui("item", leaf), "NEI leaf uses");
            var gui = (GuiRecipe<?>) mc.currentScreen;
            var handler = gui.currenthandlers.stream()
                .filter(GTNEIDefaultHandler.class::isInstance)
                .map(GTNEIDefaultHandler.class::cast)
                .filter(h -> h.getRecipeMap() == fluidExtractionRecipes)
                .findFirst()
                .orElseThrow();
            require(
                handler.numRecipes() == 1 && gui.openTargetRecipe(RecipeId.of(handler, 0)) >= 0,
                "NEI fluid extraction page");
            frames = 0;
            showingRecipe = true;
        } catch (Throwable error) {
            finish(error);
        }
    }

    private void verifySprites() {
        require(
            "火箭燃料花".equals(StatCollector.translateToLocal(crop.getUnlocalizedName()))
                && "火箭燃料叶".equals(leaf.getDisplayName()),
            "Chinese flower and leaf names");
        require(sprite(leaf.getIconIndex(), "gtneverreset:rocket_fuel_leaf"), "leaf icon");
        for (String id : List
            .of(RocketFuelFlowerCrop.ID, SunnariumFlowerCrop.ID, NetherStarFlowerCrop.ID, ExplosiveFlowerCrop.ID)) {
            var flower = CropRegistry.instance.get(id);
            require(
                flower != null && CropRegistry.instance.get(flower.getSeedItem(SeedStats.DEFAULT_ANALYZED)) == flower,
                "seed NBT resolves to " + id);
            var sprites = flower.getSprites();
            String path = id.replace(":", ":crops/") + "/";
            require(sprites.length == 4, "four growth stages for " + id);
            for (int i = 0; i < 4; i++) require(sprite(sprites[i], path + (i + 1)), path + (i + 1));
        }
    }

    private static boolean sprite(IIcon icon, String name) {
        return icon != null && name.equals(icon.getIconName())
            && icon.getIconWidth() == 16
            && icon.getIconHeight() == 16;
    }

    private static void screenshot(Minecraft mc, String name) {
        ScreenShotHelper.saveScreenshot(new File("."), name, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
    }

    private void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        report.append("PASS ")
            .append(message)
            .append('\n');
    }

    private void finish(Throwable error) {
        finished = true;
        if (error != null) error.printStackTrace();
        try {
            Files.writeString(Path.of("report.txt"), report);
            Files.writeString(Path.of("result.txt"), error == null ? "PASS" : "FAIL " + error);
        } catch (Exception io) {
            io.printStackTrace();
        }
    }
}
