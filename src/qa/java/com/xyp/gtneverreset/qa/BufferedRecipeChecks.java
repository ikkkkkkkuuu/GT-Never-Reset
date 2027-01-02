package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Supplier;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.api.mixinHelper.BufferedRecipeQuery;
import com.xyp.gtneverreset.common.machine.basicMachine.ModernFluidMachine;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.common.recipe.gtneverreset.FragmentWorldCollectionBackend;
import com.xyp.gtneverreset.common.recipe.gtneverreset.FragmentWorldCollectorRecipes.OreWeights;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.GTValues;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEBasicMachine;
import gregtech.api.recipe.FindRecipeQuery;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMapBuilder;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;

// Run with run-machine-stress.init.gradle and
// -PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/BufferedRecipeChecks.java
@Mod(
    modid = "bufferedrecipeqa",
    name = "Buffered recipe QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class BufferedRecipeChecks {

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
        Path path = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            checkQueries();
            checkCollector();
            checkCircuitSelection(server.worldServerForDimension(0));
            Files.writeString(path, "PASS\n" + report);
        } catch (Throwable error) {
            error.printStackTrace();
            Files.writeString(path, "FAIL\n" + report + error);
        } finally {
            server.initiateShutdown();
        }
    }

    private void checkQueries() {
        var map = RecipeMapBuilder.of("gtnr.qa.buffered_recipe")
            .maxIO(2, 1, 1, 0)
            .amperage(2)
            .build();
        GTRecipe first = add(map, new ItemStack(Items.name_tag, 2));
        GTRecipe second = add(map, new ItemStack(Items.bone));
        Supplier<FindRecipeQuery> valid = () -> query(map, first, new ItemStack(Items.name_tag, 2));
        check(
            "exact voltage times amperage",
            () -> valid.get()
                .voltage(4),
            first,
            true);
        check(
            "low voltage",
            () -> valid.get()
                .voltage(3),
            null,
            false);
        check(
            "no cache",
            () -> valid.get()
                .cachedRecipe(null),
            first,
            false);
        check("recipe switch", () -> query(map, first, new ItemStack(Items.bone)), second, false);
        check("insufficient items", () -> query(map, first, new ItemStack(Items.name_tag)), null, false);
        check("nullable slots", () -> query(map, first, null, new ItemStack(Items.name_tag, 2)), first, true);
        check(
            "filter",
            () -> valid.get()
                .filter(recipe -> false),
            null,
            false);
        check(
            "size checks disabled",
            () -> valid.get()
                .dontCheckStackSizes(true),
            first,
            false);
        check(
            "backend caching",
            () -> valid.get()
                .caching(true),
            first,
            false);
        first.mCanBeBuffered = false;
        check("buffering disabled", valid, first, false);
        first.mCanBeBuffered = true;
        first.mEnabled = false;
        check("recipe disabled", valid, null, false);
        first.mEnabled = true;
        first.mFakeRecipe = true;
        check("fake recipe", valid, null, false);

        GTRecipe wet = GTValues.RA.stdBuilder()
            .itemInputs(new ItemStack(Items.book))
            .fluidInputs(new FluidStack(FluidRegistry.WATER, 100))
            .itemOutputs(new ItemStack(Items.paper))
            .duration(1)
            .eut(8)
            .addTo(map)
            .iterator()
            .next();
        for (int amount : new int[] { 99, 100 }) {
            boolean enough = amount == 100;
            check(
                "water " + amount,
                () -> query(map, wet, new ItemStack(Items.book)).fluids(new FluidStack(FluidRegistry.WATER, amount)),
                enough ? wet : null,
                enough);
        }
    }

    private void checkCollector() {
        var map = RecipeMapBuilder.of("gtnr.qa.buffered_collector", FragmentWorldCollectionBackend::new)
            .maxIO(2, 1, 0, 0)
            .minInputs(1, 0)
            .build();
        GTRecipe recipe = add(map, new ItemStack(Items.name_tag));
        check("collector match", () -> query(map, recipe, new ItemStack(Items.name_tag)), recipe, true);
        check(
            "collector rejects extra input",
            () -> query(map, recipe, new ItemStack(Items.name_tag), new ItemStack(Items.bone)),
            null,
            false);

        var registered = GTNRRecipeMaps.FRAGMENT_WORLD_COLLECTION_RECIPES;
        GTRecipe ore = registered.getAllRecipes()
            .stream()
            .filter(candidate -> candidate.mSpecialItems instanceof OreWeights && candidate.mOutputs.length == 25)
            .findFirst()
            .orElseThrow();
        ItemStack marker = GTUtility.copyAmount(1, ore.mInputs[0]);
        ItemStack circuit = GTUtility.copyAmount(1, ore.mInputs[1]);
        check("registered ore", () -> query(registered, ore, marker, circuit).voltage(8), ore, true);
        check("registered ore without marker", () -> query(registered, ore, circuit).voltage(8), null, false);
    }

    private void checkCircuitSelection(World world) throws Exception {
        var map = GTNRRecipeMaps.MODERN_CENTRIFUGE_RECIPES;
        GTRecipe plain = add(map, new ItemStack(Items.name_tag));
        GTRecipe circuit = add(map, new ItemStack(Items.name_tag), GTUtility.getIntegratedCircuit(7));
        world.setBlock(4, 102, 6, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(4, 102, 6);
        tile.setInitialValuesAsNBT(null, (short) GTNRMachineID.ModernCentrifugeLV.id);
        var machine = (ModernFluidMachine) tile.getMetaTileEntity();
        var last = MTEBasicMachine.class.getDeclaredField("mLastRecipe");
        last.setAccessible(true);
        var lookup = ModernFluidMachine.class
            .getDeclaredMethod("findMatchingRecipe", ItemStack[].class, FluidStack[].class);
        lookup.setAccessible(true);
        last.set(machine, plain);
        for (int setting : new int[] { 7, 7, 8 }) {
            ItemStack[] inputs = { new ItemStack(Items.name_tag), GTUtility.getIntegratedCircuit(setting) };
            GTRecipe expected = setting == 7 ? circuit : plain;
            Object selected = lookup.invoke(machine, inputs, new FluidStack[0]);
            if (selected != expected) throw new AssertionError("Modern circuit " + setting);
            last.set(machine, selected);
            report.append("Modern circuit ")
                .append(setting)
                .append(" selected correctly\n");
        }
    }

    private static GTRecipe add(RecipeMap<?> map, ItemStack... inputs) {
        return GTValues.RA.stdBuilder()
            .itemInputs(inputs)
            .itemOutputs(new ItemStack(Items.apple))
            .duration(1)
            .eut(8)
            .ignoreCollision()
            .addTo(map)
            .iterator()
            .next();
    }

    private static FindRecipeQuery query(RecipeMap<?> map, GTRecipe cached, ItemStack... inputs) {
        return map.findRecipeQuery()
            .items(inputs)
            .fluids()
            .cachedRecipe(cached);
    }

    private void check(String name, Supplier<FindRecipeQuery> factory, GTRecipe expected, boolean hit) {
        GTRecipe nativeResult = factory.get()
            .find();
        if (nativeResult != expected) throw new AssertionError(name + " unexpected GT reference result");
        FindRecipeQuery query = factory.get();
        GTRecipe direct = ((BufferedRecipeQuery) (Object) query).gtnr$matchBufferedRecipe();
        if ((direct != null) != hit) throw new AssertionError(name + " buffered hit expected " + hit);
        if ((direct == null ? query.find() : direct) != nativeResult)
            throw new AssertionError(name + " differs from GT");
        report.append(name)
            .append(hit ? " hit\n" : " fallback\n");
    }
}
