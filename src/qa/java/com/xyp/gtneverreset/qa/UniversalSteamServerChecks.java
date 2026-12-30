package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.common.machine.hatch.CrossRecipeMEPatternBuffer;
import com.xyp.gtneverreset.common.machine.multiblock.UniversalSteamMachineController;
import com.xyp.gtneverreset.common.machine.tooltip.MultiblockPerformanceReader;
import com.xyp.gtneverreset.common.machine.tooltip.StructureSummary;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipReader;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import appeng.api.AEApi;
import appeng.container.ContainerNull;
import appeng.util.inv.MEInventoryCrafting;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.recipe.RecipeMaps;
import gtPlusPlus.xmod.gregtech.api.enums.GregtechItemList;
import gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.base.MTEHatchCustomFluidBase;

// -I src/qa/resources/run-machine-stress.init.gradle -PbenchOutput=build/steam-server-qa :runServer25
// -PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/UniversalSteamServerChecks.java --no-configuration-cache
@Mod(
    modid = "steamserverqa",
    name = "Universal Steam Server QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class UniversalSteamServerChecks {

    private static final int Y = 80;
    private static final UUID OWNER = UUID.fromString("cbff7aad-92c7-480e-ab73-93b9ffc1a531");
    private BaseMetaTileEntity controller;
    private UniversalSteamMachineController machine;
    private MTEHatchCustomFluidBase steam;

    @Mod.EventHandler
    public void start(FMLServerStartedEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END) return;
        var server = MinecraftServer.getServer();
        var world = server.worldServerForDimension(0);
        var result = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            controller = place(world, 0, 0, GTNRItemList.UniversalSteamMachine.get(1));
            controller.disableWorking();
            machine = (UniversalSteamMachineController) controller.getMetaTileEntity();
            machine.construct(new ItemStack(Items.stick), false);
            steam = (MTEHatchCustomFluidBase) place(world, -2, 0, GregtechItemList.Hatch_Input_Steam.get(1))
                .getMetaTileEntity();
            place(world, -1, 0, GregtechItemList.Hatch_Input_Bus_Steam.get(1));
            place(world, 1, 0, GregtechItemList.Hatch_Output_Bus_Steam.get(1));
            verifyModules(world);
            var structure = StructureTooltipReader.readStructure(machine);
            require(
                structure.size()
                    .equals(new StructureSummary.Size(5, 5, 5))
                    && structure.hatches()
                        .stream()
                        .anyMatch(
                            h -> h.nameKeys()
                                .contains("GTPP.MBTT.SteamHatch")),
                "steam structure tooltip " + structure);
            var stats = MultiblockPerformanceReader.readPerformance(machine, structure)
                .stats();
            require(stats.parallels() == 16_384 && stats.recipeThreads() == 1, "base stats " + stats);
            verifyMacerator();
            verifyPattern(world);
            Files.writeString(
                result,
                "PASS\nSteam bus processing, LuV boundary and reload, tagged furnace pattern, modules and tooltips\n");
        } catch (Throwable failure) {
            Files.writeString(result, "FAIL " + failure + "\n");
            failure.printStackTrace();
        } finally {
            FMLCommonHandler.instance()
                .bus()
                .unregister(this);
            server.initiateShutdown();
        }
    }

    private static BaseMetaTileEntity place(World world, int x, int z, ItemStack stack) {
        world.setBlockToAir(x, Y, z);
        world.setBlock(x, Y, z, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, Y, z);
        tile.setInitialValuesAsNBT(null, (short) stack.getItemDamage());
        tile.setOwnerName("SteamQA");
        tile.setOwnerUuid(OWNER);
        tile.setFrontFacing(ForgeDirection.NORTH);
        tile.updateEntity();
        return tile;
    }

    private void verifyModules(World world) {
        for (var invalid : List.of(
            ItemList.Hatch_Energy_LV.get(1),
            GregtechItemList.Hatch_Input_Debug_Steam.get(1),
            GTNRItemList.StaticSpeedControllerT1.get(1),
            GTNRItemList.PowerConsumptionControllerT1.get(1),
            GTNRItemList.ThreadControllerT1.get(1),
            GTNRItemList.PerfectOverclockController.get(1))) {
            place(world, 2, 0, invalid);
            require(!machine.checkStructure(true, controller), "accepted " + invalid);
        }
        place(world, 2, 0, GTNRItemList.StaticParallelControllerT1.get(1));
        require(
            machine.checkStructure(true, controller) && machine.getMaxParallelRecipes() == 16_384 * 9
                && machine.getTotalRecipeThreads() == 1
                && !machine.shouldCheckMaintenance(),
            "parallel module");
        place(world, 2, 1, GTNRItemList.DynamicParallelControllerT1.get(1));
        require(!machine.checkStructure(true, controller), "multiple parallel modules");
        world.setBlock(2, Y, 1, GregTechAPI.sBlockCasings1, 10, 3);
        require(machine.checkStructure(true, controller), "restored casing");
        machine.mStartUpCheck = -1;
        machine.mUpdate = 1000;
        controller.enableWorking();
    }

    private void verifyMacerator() {
        machine.setMachineMode(
            machine.getAvailableRecipeMaps()
                .indexOf(RecipeMaps.maceratorRecipes));
        var input = machine.mInputBusses.get(0).mInventory;
        input[0] = ItemList.Brittle_Netherite_Scrap.get(2);
        steam.setFillableStack(Materials.Steam.getGas(61_439));
        require(
            !machine.checkProcessing()
                .wasSuccessful() && input[0].stackSize == 2,
            "one litre short");
        steam.setFillableStack(Materials.Steam.getGas(64_000));
        var start = machine.checkProcessing();
        require(start.wasSuccessful() && input[0].stackSize == 1, "single LuV start " + start.getDisplayString());
        require(
            !machine.checkProcessing()
                .wasSuccessful() && input[0].stackSize == 1,
            "single thread");
        input[0] = null;
        for (int i = 0; i < 10; i++) {
            steam.setFillableStack(Materials.Steam.getGas(64_000));
            controller.updateEntity();
            require(
                machine.getStoredSteam() == 2_560,
                "LuV consumption tick " + i + " stored " + machine.getStoredSteam());
            if (i == 4) {
                var saved = new NBTTagCompound();
                machine.saveNBTData(saved);
                machine.loadNBTData(saved);
                require(
                    machine.checkStructure(true, controller) && machine.getRecipeThreadTasks()
                        .get(0)
                        .getProgress() == 5,
                    "reloaded active LuV recipe");
            }
        }
        var product = machine.mOutputBusses.get(0).mInventory[0];
        require(
            product != null && product.isItemEqual(ItemList.Netherite_Nanoparticles.get(1))
                && product.stackSize == 1
                && machine.getRecipeThreadTasks()
                    .isEmpty(),
            "one LuV product on tick ten");
    }

    private void verifyPattern(World world) {
        var hatch = (CrossRecipeMEPatternBuffer) place(world, 2, 1, GTNRItemList.CrossRecipeMEPatternBuffer.get(1))
            .getMetaTileEntity();
        require(machine.checkStructure(true, controller) && machine.mDualInputHatches.contains(hatch), "ME buffer");
        var encoded = AEApi.instance()
            .definitions()
            .items()
            .encodedUltimatePattern()
            .maybeStack(1)
            .get();
        var tag = new NBTTagCompound();
        var in = new NBTTagList();
        var out = new NBTTagList();
        var feed = AEItemStack.create(new ItemStack(Blocks.cobblestone));
        in.appendTag(feed.toNBTGeneric());
        out.appendTag(
            AEItemStack.create(new ItemStack(Blocks.stone))
                .toNBTGeneric());
        tag.setTag("in", in);
        tag.setTag("out", out);
        encoded.setTagCompound(tag);
        PatternRecipeMap.write(encoded, RecipeMaps.furnaceRecipes.unlocalizedName);
        hatch.onPatternChange(0, encoded);
        var slot = hatch.inventories()
            .next();
        var delivery = new MEInventoryCrafting(new ContainerNull(), 1, 1);
        delivery.setInventorySlotContents(0, feed);
        require(slot.insertItemsAndFluids(delivery), "ME delivery");
        var start = machine.checkProcessing();
        require(
            start.wasSuccessful() && slot.isEmpty()
                && machine.getRecipeMap() == RecipeMaps.maceratorRecipes
                && machine.getRecipeThreadTasks()
                    .get(0)
                    .getEUt() == 4,
            "furnace pattern in macerator mode " + start.getDisplayString());
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
