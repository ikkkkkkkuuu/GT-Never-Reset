package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.gtnewhorizon.cropsnh.api.CropsNHCrops;
import com.gtnewhorizon.cropsnh.api.SeedPlantingResult;
import com.gtnewhorizon.cropsnh.farming.SeedStats;
import com.gtnewhorizon.cropsnh.farming.registries.CropRegistry;
import com.gtnewhorizon.cropsnh.farming.registries.MutationRegistry;
import com.gtnewhorizon.cropsnh.init.CropsNHBlocks;
import com.gtnewhorizon.cropsnh.tileentity.TileEntityCropSticks;
import com.xyp.gtneverreset.compat.cropsnh.PrismaticFlowerCrop;
import com.xyp.gtneverreset.config.CropsNHConfig;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import thaumcraft.api.ThaumcraftApiHelper;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.common.config.ConfigBlocks;
import thaumcraft.common.tiles.TileAlchemyFurnaceAdvanced;
import thaumcraft.common.tiles.TileCrucible;

/** Run with run-machine-stress.init.gradle and this source file as benchFixture. */
@Mod(
    modid = "prismaticflowerqa",
    name = "Prismatic Flower QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class PrismaticFlowerChecks {

    private static final int THAUMIUM_BLOCK = 4;
    private int ticks;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END || ++ticks != 40) return;
        var server = MinecraftServer.getServer();
        var output = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            World world = server.worldServerForDimension(0);
            ItemStack fruit = harvest(world);
            verifyExtraction(world, fruit);
            Files.writeString(
                output,
                "PASS\nOne harvested fruit yielded one unit of each of " + Aspect.aspects.size()
                    + " registered aspects in both the crucible and the advanced alchemical furnace.\n");
        } catch (Throwable failure) {
            failure.printStackTrace();
            Files.writeString(output, "FAIL\n" + failure);
        } finally {
            server.initiateShutdown();
        }
    }

    private static ItemStack harvest(World world) {
        CropsNHConfig.enableInstantGrowth = false;
        var crop = CropRegistry.instance.get(PrismaticFlowerCrop.ID);
        require(crop != null, "missing prismatic flower");
        var mutations = MutationRegistry.instance.getDeterministicMutations()
            .stream()
            .filter(m -> m.getOutput() == crop)
            .toList();
        require(mutations.size() == 1, "expected one breeding route");
        var mutation = mutations.get(0);
        var parents = new ArrayList<>(List.of(CropsNHCrops.ManaBean, CropsNHCrops.Shimmerleaf));
        require(
            mutation.getParentCount() == 2 && mutation.getParents()
                .containsAll(parents),
            "incorrect parents");
        var substrate = new ItemStack(ConfigBlocks.blockCosmeticSolid, 1, THAUMIUM_BLOCK);
        int[] cost = mutation.canBreed(parents, null, new ItemStack[] { substrate });
        require(
            cost != null && cost[0] == 1 && mutation.canBreed(parents, null, new ItemStack[0]) == null,
            "machine breeding requires one thaumium block");

        var spawn = world.getSpawnPoint();
        int x = spawn.posX, y = 200, z = spawn.posZ;
        world.setBlock(x, y - 2, z, ConfigBlocks.blockCosmeticSolid, THAUMIUM_BLOCK, 3);
        world.setBlock(x, y - 1, z, Blocks.farmland, 7, 3);
        world.setBlock(x, y, z, CropsNHBlocks.blockCropSticks);
        var tile = (TileEntityCropSticks) world.getTileEntity(x, y, z);
        var seed = crop.getSeedItem(new SeedStats((byte) 31, (byte) 31, (byte) 31, true));
        require(
            tile.tryPlantSeed(seed)
                .getLeft() == SeedPlantingResult.SUCCESS && tile.areGrowthRequirementsMet(),
            "cannot plant above thaumium");
        require(mutation.canBreed(parents, world, tile, x, y, z), "cannot breed above thaumium");
        world.setBlock(x, y - 2, z, Blocks.stone);
        require(
            !tile.areGrowthRequirementsMet() && !mutation.canBreed(parents, world, tile, x, y, z),
            "stone accepted instead of thaumium");
        world.setBlock(x, y - 2, z, ConfigBlocks.blockCosmeticSolid, THAUMIUM_BLOCK, 3);
        tile.setGrowthProgress(crop.getGrowthDuration());
        var drops = tile.harvest(1.0);
        require(
            drops != null && !drops.isEmpty()
                && drops.stream()
                    .allMatch(GTNRItemList.PrismaticFruit.get(1)::isItemEqual)
                && tile.hasCrop()
                && !tile.isMature(),
            "fruit harvest and regrowth");
        ItemStack fruit = drops.get(0)
            .copy();
        fruit.stackSize = 1;
        return fruit;
    }

    private static void verifyExtraction(World world, ItemStack fruit) {
        var base = ThaumcraftApiHelper.getObjectAspects(fruit);
        verifyAspects(base);
        var control = ThaumcraftApiHelper.getBonusObjectTags(new ItemStack(Items.stick), base.copy());
        require(control.size() == 6, "normal item did not retain Thaumcraft's six-aspect limit");
        verifyAspects(ThaumcraftApiHelper.getBonusObjectTags(fruit, base));

        var furnace = new TileAlchemyFurnaceAdvanced();
        furnace.setWorldObj(world);
        furnace.heat = furnace.power1 = furnace.power2 = furnace.maxPower;
        require(furnace.process(fruit.copy()), "advanced alchemical furnace rejected fruit");
        verifyAspects(furnace.aspects);

        var spawn = world.getSpawnPoint();
        int x = spawn.posX + 2, y = 200, z = spawn.posZ;
        world.setBlock(x, y, z, ConfigBlocks.blockMetalDevice, 0, 3);
        var crucible = (TileCrucible) world.getTileEntity(x, y, z);
        crucible.tank.fill(new FluidStack(FluidRegistry.WATER, 1000), true);
        crucible.heat = 200;
        var drop = new EntityItem(world, x + 0.5, y + 1, z + 0.5, fruit.copy());
        crucible.attemptSmelt(drop);
        require(drop.isDead, "crucible did not consume fruit");
        verifyAspects(crucible.aspects);
    }

    private static void verifyAspects(AspectList actual) {
        require(
            actual.size() == Aspect.aspects.size(),
            "got " + actual.size() + " of " + Aspect.aspects.size() + " aspects");
        for (Aspect aspect : Aspect.aspects.values()) {
            require(actual.getAmount(aspect) == 1, "wrong amount of " + aspect.getTag());
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
