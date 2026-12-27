package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.monster.EntitySilverfish;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.BiomeGenBase.SpawnListEntry;
import net.minecraftforge.common.util.ForgeDirection;

import com.kuba6000.mobsinfo.api.MobDrop;
import com.kuba6000.mobsinfo.api.MobRecipe;
import com.xyp.gtneverreset.common.machine.multiblock.PrimitiveMobFarmController;
import com.xyp.gtneverreset.common.projector.ProjectorSimulationWorld;
import com.xyp.gtneverreset.compat.mobsinfo.MobFarmDrops;
import com.xyp.gtneverreset.compat.mobsinfo.MobFarmSpawns;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.metatileentity.BaseMetaTileEntity;

// Run :runServer25 with -I src/qa/resources/run-machine-stress.init.gradle -PbenchOutput=build/mob-farm-qa
// -PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/MobFarmDimensionChecks.java --no-configuration-cache
@Mod(
    modid = "mobfarmdimensionqa",
    name = "Mob Farm Dimensions QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class MobFarmDimensionChecks {

    private final StringBuilder report = new StringBuilder();

    @Mod.EventHandler
    public void start(FMLServerStartedEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END) return;
        FMLCommonHandler.instance()
            .bus()
            .unregister(this);
        MinecraftServer server = MinecraftServer.getServer();
        try {
            checkDimensions(server);
            checkNether(server.worldServerForDimension(-1));
            report.insert(0, "PASS\n");
        } catch (Throwable error) {
            error.printStackTrace();
            report.append("FAIL ")
                .append(error);
        } finally {
            Files.writeString(Path.of(System.getProperty("gtnr.bench.output"), "result.txt"), report);
            server.initiateShutdown();
        }
    }

    private void checkDimensions(MinecraftServer server) throws ReflectiveOperationException {
        World overworld = server.worldServerForDimension(0);
        var desert = BiomeGenBase.desert.getSpawnableList(EnumCreatureType.monster);
        var extra = new SpawnListEntry(EntitySilverfish.class, 1, 1, 1);
        desert.add(extra);
        try {
            var names = MobFarmSpawns.monsters(overworld);
            require(
                overworld.getBiomeGenForCoords(0, 0) != BiomeGenBase.desert && names.contains("Silverfish"),
                "Overworld includes monsters from another biome");
            require(
                !names.contains("Blaze") && !names.contains("witherSkeleton") && !names.contains("Ghast"),
                "no Nether mobs in the Overworld");
        } finally {
            desert.remove(extra);
        }
        var end = MobFarmSpawns.monsters(server.worldServerForDimension(1));
        require(
            end.contains("Enderman") && !end.contains("Blaze")
                && !end.contains("witherSkeleton")
                && !end.contains("Silverfish")
                && !end.contains("Thaumcraft.EldritchGuardian"),
            "End pool isolation");
        var empty = new ProjectorSimulationWorld();
        require(MobFarmDrops.roll(empty, 0) == null, "no recipe when the dimension disables spawns in a plains biome");
        World moon = server.worldServerForDimension(-28);
        int chunks = moon.getChunkProvider()
            .getLoadedChunkCount();
        var lunar = MobFarmSpawns.monsters(moon);
        report.append("Moon ")
            .append(lunar)
            .append('\n');
        require(
            moon.provider.dimensionId == -28 && lunar.contains("GalacticraftCore.EvolvedZombie")
                && !lunar.contains("Zombie")
                && !lunar.contains("witherSkeleton"),
            "Moon provider isolation");
        require(
            chunks == moon.getChunkProvider()
                .getLoadedChunkCount(),
            "sampling loads no Moon chunks");
        if (Loader.isModLoaded("TwilightForest")) {
            int id = Class.forName("twilightforest.TwilightForestMod")
                .getField("dimensionID")
                .getInt(null);
            var twilight = MobFarmSpawns.monsters(server.worldServerForDimension(id));
            report.append("Twilight Forest ")
                .append(twilight)
                .append('\n');
            require(
                twilight.stream()
                    .anyMatch(name -> name.startsWith("TwilightForest.")) && !twilight.contains("witherSkeleton"),
                "Twilight Forest dimension pool");
        }
    }

    private void checkNether(World world) {
        var spawns = world.getBiomeGenForCoords(0, 0)
            .getSpawnableList(EnumCreatureType.monster);
        require(
            spawns.stream()
                .noneMatch(e -> e.entityClass == EntityBlaze.class),
            "ordinary Nether outside fortress");
        var names = MobFarmSpawns.monsters(world);
        report.append("Nether ")
            .append(names)
            .append('\n');
        require(
            names.containsAll(List.of("Ghast", "PigZombie", "LavaSlime", "Skeleton", "Blaze", "witherSkeleton"))
                && !names.contains("WitherBoss"),
            "Nether biome, fortress and Wither Skeleton");

        var tile = place(world, 0, GTNRMachineID.PrimitiveMobFarm);
        var farm = (PrimitiveMobFarmController) tile.getMetaTileEntity();
        farm.construct(new ItemStack(Items.stick), false);
        var bus = place(world, 1, GTNRMachineID.MobFarmOutputBus).getMetaTileEntity();
        require(farm.checkStructure(true, tile), "farm formed above the Nether roof");
        var sword = new ItemStack(Items.iron_sword);
        sword.addEnchantment(Enchantment.looting, 1);
        farm.setInventorySlotContents(PrimitiveMobFarmController.WEAPON_SLOT, sword);
        farm.setDiscardEquipment(true);
        int rods = 0, skulls = 0;
        for (int i = 0; i < 64; i++) {
            if (!farm.checkProcessing()
                .wasSuccessful() || farm.mOutputFluids.length != 1
                || farm.mOutputFluids[0].amount != 120
                || farm.mMaxProgresstime != 100) {
                throw new AssertionError("cycle " + i);
            }
            for (ItemStack item : farm.mOutputItems) {
                if (item.getItem() == Items.blaze_rod) rods += item.stackSize;
                if (item.getItem() == Items.skull && item.getItemDamage() == 1) skulls += item.stackSize;
            }
            farm.addItemOutputs(farm.mOutputItems);
        }
        require(rods == 64, "64 Looting I cycles, 64 blaze rods, 120 L XP per cycle");
        report.append("Wither Skeleton skulls from random rolls: ")
            .append(skulls)
            .append('\n');
        require(
            Arrays.stream(bus.getRealInventory())
                .anyMatch(s -> s != null && s.getItem() == Items.blaze_rod),
            "filtered output bus receives blaze rods");
        checkDistinctRolls(farm);
    }

    private void checkDistinctRolls(PrimitiveMobFarmController farm) {
        var originals = new HashMap<String, MobRecipe>();
        try {
            for (String name : List.of("Blaze", "Skeleton", "witherSkeleton", "PigZombie", "LavaSlime")) {
                MobRecipe recipe = MobRecipe.getRecipeByEntityName(name);
                originals.put(name, recipe);
                var test = recipe.copy();
                test.mOutputs.clear();
                test.mOutputs.add(MobDrop.create(new ItemStack(Items.paper).setStackDisplayName(name)));
                if (name.equals("Blaze")) {
                    test.mOutputs.add(MobDrop.create(Items.name_tag));
                    test.mOutputs.add(MobDrop.create(new ItemStack(Items.name_tag).setStackDisplayName("Twinkie")));
                }
                if (name.equals("witherSkeleton")) {
                    var skull = recipe.mOutputs.stream()
                        .filter(
                            d -> d.stack.getItem() == Items.skull && d.stack.getItemDamage() == 1
                                && d.chance > 0
                                && !d.variableChance
                                && d.chanceModifiers.isEmpty())
                        .findFirst()
                        .orElseThrow();
                    test.mOutputs.add(
                        skull.copy()
                            .withChance(10000));
                    test.mOutputs.add(
                        MobDrop.create(Items.diamond)
                            .withHardPlayerRestriction());
                    var conditional = MobDrop.create(Items.emerald);
                    conditional.variableChance = true;
                    test.mOutputs.add(conditional);
                }
                MobRecipe.MobNameToRecipeMap.put(name, test);
            }
            for (boolean discardEquipment : new boolean[] { false, true }) {
                farm.setDiscardEquipment(discardEquipment);
                require(
                    farm.checkProcessing()
                        .wasSuccessful(),
                    "controlled roll with discardEquipment=" + discardEquipment);
                require(
                    Arrays.stream(farm.mOutputItems)
                        .noneMatch(s -> s.getItem() == Items.name_tag),
                    "plain and renamed name tags excluded with discardEquipment=" + discardEquipment);
            }
            require(
                MobRecipe.getRecipeByEntityName("Blaze").mOutputs.stream()
                    .filter(d -> d.stack.getItem() == Items.name_tag)
                    .count() == 2,
                "shared Blaze recipe retains both name tags");
            require(
                Arrays.stream(farm.mOutputItems)
                    .anyMatch(s -> s.getItem() == Items.skull && s.getItemDamage() == 1),
                "guaranteed skull from the copied Wither Skeleton recipe survives filtering");
            require(
                Arrays.stream(farm.mOutputItems)
                    .noneMatch(s -> s.getItem() == Items.diamond || s.getItem() == Items.emerald),
                "player-only and conditional drops remain excluded");
            for (String name : originals.keySet()) {
                require(
                    Arrays.stream(farm.mOutputItems)
                        .filter(s -> s.getItem() == Items.paper && name.equals(s.getDisplayName()))
                        .mapToInt(s -> s.stackSize)
                        .sum() == 1,
                    "exactly one roll for " + name);
            }
        } finally {
            MobRecipe.MobNameToRecipeMap.putAll(originals);
        }
    }

    private static BaseMetaTileEntity place(World world, int x, GTNRMachineID machine) {
        world.setBlockToAir(x, 160, 0);
        world.setBlock(x, 160, 0, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, 160, 0);
        tile.setInitialValuesAsNBT(null, (short) machine.id);
        tile.setFrontFacing(ForgeDirection.NORTH);
        return tile;
    }

    private void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        report.append(message)
            .append('\n');
    }
}
