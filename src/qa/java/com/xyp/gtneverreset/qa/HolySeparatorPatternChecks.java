package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.common.machine.hatch.CrossRecipeMEPatternBuffer;
import com.xyp.gtneverreset.common.machine.multiblock.HolySeparator;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import appeng.api.AEApi;
import appeng.container.ContainerNull;
import appeng.tile.networking.TileCreativeEnergyCell;
import appeng.util.inv.MEInventoryCrafting;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.TierEU;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchOutputBus;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTUtility;

@Mod(
    modid = "holyseparatorqa",
    name = "Holy Separator ME QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class HolySeparatorPatternChecks {

    private static final int Y = 128;
    private final BaseMetaTileEntity[] power = new BaseMetaTileEntity[4];
    private int originX;
    private BaseMetaTileEntity controller;
    private HolySeparator machine;
    private MTEHatchOutputBus output;
    private CrossRecipeMEPatternBuffer hatch;
    private int ticks;
    private boolean submitted;
    private boolean concurrent;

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
        var result = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            if (controller == null) {
                construct(server.worldServerForDimension(0));
                return;
            }
            if (++ticks > 500) throw new AssertionError(
                "timeout, active=" + hatch.isActive()
                    + ", threads="
                    + machine.getRunningRecipeThreads()
                    + ", concurrent="
                    + concurrent
                    + ", status="
                    + machine.getCheckRecipeResult()
                        .getDisplayString());
            for (var energy : power) energy.setStoredEU(32_000_000);
            if (!submitted) {
                if (!hatch.isActive()) return;
                submitOrders();
                submitted = true;
                controller.enableWorking();
                return;
            }
            require(machine.getRecipeMap() == RecipeMaps.latheRecipes, "tagged orders changed the selected mode");
            var tasks = machine.getRecipeThreadTasks();
            if (!concurrent) {
                if (machine.getRunningRecipeThreads() != 4 || tasks.stream()
                    .anyMatch(task -> task.getProgress() == 0)) return;
                for (int i = 0; i < 4; i++) {
                    var expected = product(i);
                    require(
                        tasks.stream()
                            .filter(
                                task -> task.getOutputs()
                                    .hasItemOutput(expected))
                            .count() == 1,
                        "missing or duplicate output for map " + i);
                }
                require(
                    !hatch.activeInventories(false)
                        .hasNext(),
                    "unconsumed ME delivery");
                concurrent = true;
            }
            if (!tasks.isEmpty()) return;
            for (int i = 0; i < 4; i++) require(delivered(product(i)) == 1, "incorrect delivery for map " + i);
            Files.writeString(
                result,
                "PASS\nFour concurrent ME orders on a formed Holy Separator with lathe selected\n"
                    + "Cutting with coolant, turning, grinding and non-cell centrifuging each delivered one item\n");
        } catch (Throwable failure) {
            Files.writeString(result, "FAIL " + failure + "\n");
            failure.printStackTrace();
        }
        FMLCommonHandler.instance()
            .bus()
            .unregister(this);
        server.initiateShutdown();
    }

    private void construct(World world) throws Exception {
        while (!world.isAirBlock(originX, Y, 0)) originX += 128;
        for (int cx = -5; cx <= 4; cx++)
            for (int cz = -2; cz <= 3; cz++) world.getChunkFromChunkCoords((originX >> 4) + cx, cz);
        controller = place(world, 0, 0, GTNRItemList.HolySeparator.get(1));
        controller.disableWorking();
        controller.updateEntity();
        machine = (HolySeparator) controller.getMetaTileEntity();
        machine.construct(new ItemStack(Items.stick), false);
        for (int i = 0; i < power.length; i++) power[i] = place(world, i - 2, 2, ItemList.Hatch_Energy_UHV.get(1));
        place(world, 2, 2, ItemList.Hatch_Maintenance.get(1));
        output = (MTEHatchOutputBus) place(world, -2, 1, ItemList.Hatch_Output_Bus_HV.get(1)).getMetaTileEntity();
        var input = place(world, 1, 1, GTNRItemList.CrossRecipeMEPatternBuffer.get(1));
        input.enableWorking();
        input.updateEntity();
        hatch = (CrossRecipeMEPatternBuffer) input.getMetaTileEntity();
        require(
            machine.checkStructure(true, controller) && machine.mDualInputHatches.contains(hatch),
            "formation failed with the cross-recipe buffer as the only input");
        machine.fixAllIssues();
        machine.setBatchMode(false);
        machine.mStartUpCheck = -1;
        machine.mUpdate = 1000;
        machine.setMachineMode(
            machine.getAvailableRecipeMaps()
                .indexOf(RecipeMaps.latheRecipes));
        var cell = new TileCreativeEnergyCell();
        cell.setWorldObj(world);
        cell.xCoord = originX;
        cell.yCoord = Y;
        cell.zCoord = -2;
        cell.getProxy()
            .onReady();
        hatch.getProxy()
            .onReady();
        AEApi.instance()
            .createGridConnection(
                cell.getProxy()
                    .getNode(),
                hatch.getProxy()
                    .getNode());
    }

    private BaseMetaTileEntity place(World world, int dx, int dy, ItemStack stack) {
        int x = originX + dx, y = Y + dy;
        world.setBlock(x, y, 0, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, y, 0);
        tile.setInitialValuesAsNBT(null, (short) stack.getItemDamage());
        tile.setFrontFacing(ForgeDirection.NORTH);
        return tile;
    }

    private void submitOrders() {
        List<RecipeMap<?>> maps = List.of(
            RecipeMaps.cutterRecipes,
            RecipeMaps.latheRecipes,
            RecipeMaps.maceratorRecipes,
            RecipeMaps.centrifugeNonCellRecipes);
        // Use the same solid input on all maps, so a fallback to the selected mode produces the wrong item.
        for (int i = 0; i < maps.size(); i++) {
            var map = maps.get(i);
            var builder = GTRecipeBuilder.builder()
                .itemInputs(new ItemStack(Blocks.command_block))
                .itemOutputs(product(i))
                .duration(640)
                .eut(TierEU.RECIPE_UHV);
            if (map == RecipeMaps.cutterRecipes) builder.fluidInputs(Materials.Water.getFluid(100));
            require(
                !builder.addTo(map)
                    .isEmpty(),
                "QA recipe registration failed for " + map.unlocalizedName);
            hatch.onPatternChange(i, pattern(map, i));
        }
        var slots = hatch.inventories();
        for (var map : maps) {
            boolean cutting = map == RecipeMaps.cutterRecipes;
            var table = new MEInventoryCrafting(new ContainerNull(), cutting ? 2 : 1, 1);
            table.setInventorySlotContents(0, AEItemStack.create(new ItemStack(Blocks.command_block)));
            if (cutting) table.setInventorySlotContents(1, AEFluidStack.create(Materials.Water.getFluid(100)));
            var slot = slots.next();
            require(hatch.pushPattern(slot.getPatternDetails(), table), "ME rejected " + map.unlocalizedName);
        }
    }

    private static ItemStack product(int index) {
        return new ItemStack(Blocks.wool, 1, index);
    }

    private static ItemStack pattern(RecipeMap<?> map, int index) {
        var encoded = AEApi.instance()
            .definitions()
            .items()
            .encodedUltimatePattern()
            .maybeStack(1)
            .get();
        var inputs = new NBTTagList();
        inputs.appendTag(
            AEItemStack.create(new ItemStack(Blocks.command_block))
                .toNBTGeneric());
        if (map == RecipeMaps.cutterRecipes) inputs.appendTag(
            AEFluidStack.create(Materials.Water.getFluid(100))
                .toNBTGeneric());
        var outputs = new NBTTagList();
        outputs.appendTag(
            AEItemStack.create(product(index))
                .toNBTGeneric());
        var tag = new NBTTagCompound();
        tag.setTag("in", inputs);
        tag.setTag("out", outputs);
        encoded.setTagCompound(tag);
        PatternRecipeMap.write(encoded, map.unlocalizedName);
        return encoded;
    }

    private long delivered(ItemStack expected) {
        long count = Arrays.stream(output.mInventory)
            .filter(item -> GTUtility.areStacksEqual(expected, item))
            .mapToLong(item -> item.stackSize)
            .sum();
        // The isolated ME grid has no storage. Jobs routed to the hatch remain in its output buffer.
        var tag = new NBTTagCompound();
        hatch.getMEOutput()
            .save(tag);
        var cache = tag.getTagList("patternMEItemOutput", 10);
        for (int i = 0; i < cache.tagCount(); i++) {
            var entry = cache.getCompoundTagAt(i);
            if (GTUtility.areStacksEqual(expected, GTUtility.loadItem(entry.getCompoundTag("stack"))))
                count += entry.getLong("amount");
        }
        return count;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
