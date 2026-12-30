package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.machine.hatch.MEOutputAssembly;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;

import appeng.util.item.AEFluidStack;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.Materials;
import gregtech.api.enums.MetaTileEntityIDs;
import gregtech.api.enums.VoidingMode;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.GTUtility;
import gtPlusPlus.core.fluids.GTPPFluids;
import gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.production.chemplant.MTEChemicalPlant;

@Mod(
    modid = "meoutputassemblyserverqa",
    name = "ME output assembly dedicated-server QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class MEOutputAssemblyServerChecks {

    @Mod.EventHandler
    public void start(FMLServerStartedEvent event) throws Throwable {
        MinecraftServer server = MinecraftServer.getServer();
        Path result = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            Files.writeString(result, "PASS\n" + run(server.worldServerForDimension(0)));
        } catch (Throwable failure) {
            Files.writeString(result, "FAIL " + failure + "\n");
            throw failure;
        } finally {
            server.initiateShutdown();
        }
    }

    private static String run(World world) {
        var controller = place(world, 0, MetaTileEntityIDs.ChemicalPlant_Controller.ID);
        var plant = (MTEChemicalPlant) controller.getMetaTileEntity();
        plant.construct(new ItemStack(Items.stick, 8), false);
        var power = place(world, -3, MetaTileEntityIDs.ENERGY_HATCH_IV.ID);
        place(world, -2, MetaTileEntityIDs.MAINTENANCE_HATCH.ID);
        place(world, -1, MetaTileEntityIDs.INPUT_BUS_EV.ID);
        place(world, 1, MetaTileEntityIDs.INPUT_HATCH_EV.ID);
        place(world, 2, MetaTileEntityIDs.INPUT_HATCH_EV.ID);
        place(world, 3, MetaTileEntityIDs.OUTPUT_BUS_EV.ID);
        plant.setVoidingMode(VoidingMode.VOID_NONE);
        form(plant, controller);
        check(plant.protectsExcessFluid(), "fluid protection disabled");
        var bus = plant.mInputBusses.get(0);
        bus.setInventorySlotContents(bus.getCircuitSlot(), GTUtility.getIntegratedCircuit(21));
        plant.mInputHatches.get(0)
            .setFillableStack(new FluidStack(GTPPFluids.HydrogenPeroxide, 1_000));
        plant.mInputHatches.get(1)
            .setFillableStack(Materials.Ammonia.getGas(2_000));
        check(plant.checkProcessing() == CheckRecipeResultRegistry.FLUID_OUTPUT_FULL, "ordinary bus accepted fluids");

        var assemblyTile = place(world, 3, GTNRMachineID.MEOutputAssembly.id);
        var assembly = (MEOutputAssembly) assemblyTile.getMetaTileEntity();
        form(plant, controller);
        check(!plant.addChemicalPlantList(assemblyTile, 0), "duplicate bus accepted");
        check(
            plant.getOutputBusses()
                .equals(List.of(assembly)),
            "missing or duplicate item output");
        check(
            plant.getOutputHatches()
                .equals(List.of(assembly.getFluidOutput())),
            "missing or duplicate fluid output");
        var hydrazine = new FluidStack(GTPPFluids.Hydrazine, 1_000);
        var fuel = new FluidStack(GTPPFluids.CN3H7O3RocketFuel, 2_000);
        process(plant, controller, power, assembly, hydrazine);

        form(plant, controller);
        bus.setInventorySlotContents(bus.getCircuitSlot(), GTUtility.getIntegratedCircuit(3));
        plant.mInputHatches.get(0)
            .setFillableStack(new FluidStack(GTPPFluids.Monomethylhydrazine, 2_000));
        plant.mInputHatches.get(1)
            .setFillableStack(Materials.NitricAcid.getFluid(1_000));
        assembly.getFilters()
            .setFluid(0, hydrazine);
        check(plant.checkProcessing() == CheckRecipeResultRegistry.FLUID_OUTPUT_FULL, "ignored fluid filter");
        assembly.getFilters()
            .setFluid(0, fuel);
        process(plant, controller, power, assembly, fuel);
        long cached = assembly.getFluidOutput()
            .getProvider()
            .getCachedAmount();
        check(cached == hydrazine.amount + fuel.amount, "incorrect total");
        return "hydrazine=" + hydrazine.amount + "\nrocketFuel=" + fuel.amount + "\ncached=" + cached + "\n";
    }

    private static void form(MTEChemicalPlant plant, BaseMetaTileEntity controller) {
        if (!plant.checkStructure(true, controller)) {
            var errors = new ArrayList<StructureError>();
            plant.clearHatches();
            plant.checkMachine(controller, null, errors);
            throw new AssertionError(
                "formation " + errors.stream()
                    .map(StructureError::getDisplayString)
                    .toList());
        }
        plant.fixAllIssues();
        plant.setBatchMode(false);
        plant.mStartUpCheck = -1;
        plant.mUpdate = 1_000;
    }

    private static void process(MTEChemicalPlant plant, BaseMetaTileEntity controller, BaseMetaTileEntity power,
        MEOutputAssembly assembly, FluidStack expected) {
        var cache = assembly.getFluidOutput()
            .getProvider();
        var key = AEFluidStack.create(expected);
        power.setStoredEU(power.getEUCapacity());
        var result = plant.checkProcessing();
        check(
            result.wasSuccessful(),
            expected.getFluid()
                .getName() + " "
                + result.getDisplayString());
        check(cache.getCachedAmount(key) == 0, "recipe check committed fluid");
        int ticks = plant.mMaxProgresstime;
        for (int i = 0; i < ticks; i++) {
            power.setStoredEU(power.getEUCapacity());
            controller.updateEntity();
        }
        check(power.getStoredEU() < power.getEUCapacity(), "no power consumed");
        check(cache.getCachedAmount(key) == expected.amount, "incorrect output " + cache.getCachedAmount(key));
    }

    private static BaseMetaTileEntity place(World world, int offset, int id) {
        int x = 8 + offset;
        world.setBlockToAir(x, 80, 8);
        world.setBlock(x, 80, 8, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, 80, 8);
        tile.setInitialValuesAsNBT(null, (short) id);
        tile.setFrontFacing(ForgeDirection.NORTH);
        tile.updateEntity();
        return tile;
    }

    private static void check(boolean condition, String detail) {
        if (!condition) throw new AssertionError(detail);
    }
}
