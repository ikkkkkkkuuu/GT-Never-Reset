package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.util.GTRecipeBuilder.INGOTS;
import static gregtech.api.util.GTRecipeBuilder.MINUTES;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;
import static gregtech.api.util.GTRecipeConstants.AssemblyLine;
import static gregtech.api.util.GTRecipeConstants.RESEARCH_ITEM;
import static gregtech.api.util.GTRecipeConstants.SCANNING;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.block.blocks.BlockLightHunterCasing.Variant;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.BlockSLCasing;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.BlockSLCasing2;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.BlockSLCasing4;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.SLBlocks;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLQuasarFluids;
import com.xyp.gtneverreset.common.item.items.beyondthestars.SLItems;
import com.xyp.gtneverreset.common.item.items.beyondthestars.SLP5Items;
import com.xyp.gtneverreset.common.item.items.beyondthestars.SLQuasarItems;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItems;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsFuel;
import com.xyp.gtneverreset.loader.QuasarContentLoader;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import goodgenerator.items.GGMaterial;
import goodgenerator.util.ItemRefer;
import gregtech.api.casing.Casings;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipe.GTRecipe_WithAlt;
import gregtech.api.util.GTRecipe.RecipeAssemblyLine;
import gregtech.api.util.GTRecipeConstants;
import gregtech.api.util.recipe.Scanning;
import gtPlusPlus.core.fluids.GTPPFluids;
import gtPlusPlus.core.material.MaterialMisc;
import gtPlusPlus.core.material.MaterialsAlloy;
import gtPlusPlus.core.material.MaterialsElements;
import gtPlusPlus.xmod.gregtech.api.enums.GregtechItemList;
import tectech.recipe.TTRecipeAdder;
import tectech.thing.CustomItemList;

public final class AssemblyLineRecipes {

    private AssemblyLineRecipes() {}

    public static void register() {
        spacetimeAssemblyLineUnit();
        registerLightHunterStation();
        registerSatelliteFactories();
        registerSatelliteUpgrades();
        registerArcaneStarChart();
        registerMegaElectricBlastFurnace();
        registerGtlQuantumComputer();
        registerCrossRecipeElementReplicator();
    }

    private static void registerArcaneStarChart() {
        GTValues.RA.stdBuilder()
            .metadata(RESEARCH_ITEM, ItemList.Field_Generator_UHV.get(1))
            .metadata(SCANNING, new Scanning(20 * 60, TierEU.RECIPE_UHV))
            .itemInputs(
                CustomItemList.Machine_Multi_EyeOfHarmony.get(64),
                ItemList.Hull_UEV.get(4),
                ItemList.Field_Generator_UEV.get(8),
                ItemList.Sensor_UEV.get(16),
                ItemList.Emitter_UEV.get(16),
                new Object[] { OrePrefixes.circuit.get(Materials.UEV), 16 },
                GTOreDictUnificator.get(OrePrefixes.plateDense, Materials.Infinity, 8),
                ItemList.Casing_Advanced_Iridium.get(32),
                ItemList.Casing_Fusion_Coil.get(16),
                GTOreDictUnificator.get(OrePrefixes.wireGt08, Materials.SuperconductorUEV, 16))
            .fluidInputs(MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(18_432))
            .itemOutputs(GTNRItemList.ArcaneStarChart.get(1))
            .duration(20 * 60 * 4)
            .eut(TierEU.RECIPE_UMV)
            .addTo(GTRecipeConstants.AssemblyLine);
    }

    private static void registerMegaElectricBlastFurnace() {
        TTRecipeAdder.addResearchableAssemblylineRecipe(
            ItemList.LargeNaquadahReactor.get(1),
            256_000,
            64,
            (int) TierEU.RECIPE_UEV,
            4,
            new Object[] { GregtechItemList.Machine_Adv_BlastFurnace.get(64),
                GregtechItemList.Machine_Adv_BlastFurnace.get(64),
                GregtechItemList.Industrial_AlloyBlastSmelter.get(64),
                GregtechItemList.Industrial_AlloyBlastSmelter.get(64),
                GTOreDictUnificator.get(OrePrefixes.plateDense, Materials.BlackPlutonium, 4),
                GTOreDictUnificator.get(OrePrefixes.plateDense, Materials.Infinity, 4),
                MaterialsAlloy.ABYSSAL.getPlateDense(4), MaterialsAlloy.CINOBITE.getPlateDense(4),
                ItemList.Electric_Pump_UIV.get(16), ItemList.Electric_Piston_UIV.get(16),
                ItemList.Hatch_Energy_UIV.get(8), ItemList.Transformer_UIV_UEV.get(8),
                new Object[] { OrePrefixes.circuit.get(Materials.UIV), 16 },
                GTOreDictUnificator.get(OrePrefixes.block, Materials.Neutronium, 64),
                GTOreDictUnificator.get(OrePrefixes.wireGt16, Materials.SuperconductorUEV, 16),
                GTOreDictUnificator.get(OrePrefixes.wireGt16, Materials.SuperconductorUIV, 16) },
            new FluidStack[] { MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(144 * 100),
                Materials.CosmicNeutronium.getMolten(144 * 400), Materials.TranscendentMetal.getMolten(144 * 80),
                GGMaterial.tairitsu.getMolten(144 * 40) },
            GTNRItemList.MegaElectricBlastFurnace.get(1),
            20 * 60 * 5,
            (int) TierEU.RECIPE_UIV);
    }

    private static void registerGtlQuantumComputer() {
        TTRecipeAdder.addResearchableAssemblylineRecipe(
            CustomItemList.rack_Hatch.get(1),
            128_000,
            128,
            (int) TierEU.RECIPE_UV,
            2,
            new Object[] { CustomItemList.Machine_Multi_Computer.get(1), CustomItemList.eM_Computer_Bus.get(16),
                ItemList.Field_Generator_UHV.get(4), ItemList.Sensor_UHV.get(8), ItemList.Emitter_UHV.get(8),
                new Object[] { OrePrefixes.circuit.get(Materials.UHV), 8 },
                GTOreDictUnificator.get(OrePrefixes.plateDense, Materials.Infinity, 4),
                GTOreDictUnificator.get(OrePrefixes.wireGt04, Materials.SuperconductorUHV, 16) },
            new FluidStack[] { MaterialsAlloy.INDALLOY_140.getFluidStack(9_216),
                new FluidStack(GTPPFluids.Cryotheum, 16_000) },
            GTNRItemList.GtlQuantumComputer.get(1),
            20 * 60 * 2,
            (int) TierEU.RECIPE_UHV);
    }

    private static void registerCrossRecipeElementReplicator() {
        ItemStack researchItem = ItemList.ReplicatorZPM.get(1);
        ItemStack output = GTNRItemList.CrossRecipeElementReplicator.get(1);
        int scanDuration = 20 * 60 * 2;
        int voltage = (int) TierEU.RECIPE_ZPM;
        // The standard Assembly Line adder requires a fluid input.
        GTRecipe_WithAlt ingredients = GTValues.RA.stdBuilder()
            .itemInputs(
                ItemList.ReplicatorZPM.get(16),
                ItemList.Hull_ZPM.get(8),
                ItemList.ScannerZPM.get(1),
                ItemList.Field_Generator_ZPM.get(16),
                ItemList.Electric_Pump_ZPM.get(24),
                new Object[] { OrePrefixes.circuit.get(Materials.ZPM), 32 },
                GTOreDictUnificator.get(OrePrefixes.pipeMedium, Materials.Naquadah, 16),
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.NaquadahAlloy, 32),
                GTOreDictUnificator.get(OrePrefixes.stickLong, Materials.NaquadahAlloy, 16),
                GTOreDictUnificator.get(OrePrefixes.wireGt04, Materials.SuperconductorZPM, 16))
            .itemOutputs(output)
            .duration(20 * 60)
            .eut(voltage)
            .buildWithAlt()
            .orElseThrow(() -> new IllegalStateException("invalid cross-recipe element replicator ingredients"));
        RecipeAssemblyLine recipe = new RecipeAssemblyLine(
            researchItem,
            scanDuration,
            voltage,
            ingredients.mInputs,
            GTValues.emptyFluidStackArray,
            output,
            ingredients.mDuration,
            ingredients.mEUt);
        recipe.mOreDictAlt = ingredients.mOreDictAlt;
        RecipeAssemblyLine.sAssemblylineRecipes.add(recipe);

        GTValues.RA.stdBuilder()
            .itemInputs(researchItem)
            .itemOutputs(output)
            .special(recipe.newDataStickForNEI("Writes Research result", 1))
            .duration(scanDuration)
            .eut(voltage)
            .specialValue(-201)
            .ignoreCollision()
            .fake()
            .addTo(RecipeMaps.scannerFakeRecipes);
        RecipeMaps.assemblylineVisualRecipes.addFakeRecipe(
            false,
            recipe.mInputs,
            new ItemStack[] { output },
            new ItemStack[] { recipe.newDataStickForNEI("Reads Research result", 0) },
            recipe.mFluidInputs,
            null,
            recipe.mDuration,
            recipe.mEUt,
            0,
            recipe.mOreDictAlt,
            null,
            false);
    }

    private static void registerLightHunterStation() {
        GTValues.RA.stdBuilder()
            .metadata(RESEARCH_ITEM, ItemList.SpaceElevatorController.get(1))
            .metadata(SCANNING, new Scanning(2400, TierEU.RECIPE_UXV))
            .itemInputs(
                CustomItemList.Machine_Multi_Research.get(16),
                ItemList.MiningDroneUHV.get(64),
                ItemList.MiningDroneUEV.get(64),
                ItemList.MiningDroneUIV.get(64),
                ItemList.MiningDroneUMV.get(64),
                ItemList.MiningDroneUXV.get(64),
                ItemList.SpaceElevatorModuleMinerT3.get(64),
                GTOreDictUnificator.get(OrePrefixes.circuit, Materials.UXV, 32),
                ItemList.Energy_Cluster.get(64),
                GTOreDictUnificator.get(OrePrefixes.plateDense, Materials.Infinity, 16),
                GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.Tritanium, 16),
                ItemList.Gravistar.get(16))
            .fluidInputs(
                MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(1600000),
                Materials.UUMatter.getFluid(1600000),
                Materials.TranscendentMetal.getMolten(1600000))
            .itemOutputs(GTNRItemList.LightHunterSpaceStation.get(1))
            .duration(2400)
            .eut(TierEU.RECIPE_UXV)
            .addTo(GTRecipeConstants.AssemblyLine);
    }

    private static void registerSatelliteFactories() {
        GTValues.RA.stdBuilder()
            .metadata(RESEARCH_ITEM, GregtechItemList.Industrial_Mixer.get(1))
            .metadata(SCANNING, new Scanning(1200, TierEU.RECIPE_UXV))
            .itemInputs(
                GregtechItemList.Industrial_PlatePress.get(16),
                GregtechItemList.Industrial_WireFactory.get(16),
                ItemList.Machine_Multi_IndustrialElectromagneticSeparator.get(16),
                GregtechItemList.Industrial_Extruder.get(16),
                GregtechItemList.Industrial_Mixer.get(4),
                GTOreDictUnificator.get(OrePrefixes.circuit, Materials.UXV, 32),
                ItemList.Energy_Cluster.get(1),
                ItemList.Emitter_UXV.get(16),
                GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.CosmicNeutronium, 16),
                MaterialsAlloy.BLACK_TITANIUM.getPlate(32),
                GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.Infinity, 16),
                MaterialsAlloy.CINOBITE.getPlate(32))
            .fluidInputs(
                MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(16000),
                Materials.UUMatter.getFluid(16000),
                Materials.Cerium.getMolten(16000))
            .itemOutputs(GTNRItemList.MetalFormingSatelliteMkI.get(1))
            .duration(1200)
            .eut(TierEU.RECIPE_UXV)
            .addTo(GTRecipeConstants.AssemblyLine);

        GTValues.RA.stdBuilder()
            .metadata(RESEARCH_ITEM, GregtechItemList.Industrial_Centrifuge.get(1))
            .metadata(SCANNING, new Scanning(1200, TierEU.RECIPE_UXV))
            .itemInputs(
                ItemList.ChemicalBathUMV.get(64),
                GregtechItemList.Industrial_Sifter.get(64),
                GregtechItemList.Industrial_Centrifuge.get(64),
                ItemList.Machine_Multi_IndustrialElectromagneticSeparator.get(16),
                GregtechItemList.Controller_Vacuum_Furnace.get(16),
                GregtechItemList.Industrial_Electrolyzer.get(16),
                GTOreDictUnificator.get(OrePrefixes.circuit, Materials.UXV, 32),
                ItemList.Energy_Cluster.get(1),
                GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.Enderium, 16),
                GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.Osmiridium, 16),
                GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.Trinium, 16),
                GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.Quantium, 16))
            .fluidInputs(
                MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(16000),
                Materials.UUMatter.getFluid(16000),
                Materials.Neutronium.getMolten(16000))
            .itemOutputs(GTNRItemList.MineralProcessingSatelliteMkI.get(1))
            .duration(1200)
            .eut(TierEU.RECIPE_UXV)
            .addTo(GTRecipeConstants.AssemblyLine);

        GTValues.RA.stdBuilder()
            .metadata(RESEARCH_ITEM, ItemList.SpaceElevatorModulePumpT3.get(1))
            .metadata(SCANNING, new Scanning(1200, TierEU.RECIPE_UXV))
            .itemInputs(
                ItemList.AutoclaveUMV.get(16),
                ItemList.Machine_Multi_IndustrialExtractor.get(16),
                GregtechItemList.Machine_Adv_DistillationTower.get(16),
                ItemList.FluidHeaterUMV.get(16),
                ItemList.Machine_Multi_IndustrialBrewery.get(64),
                ItemList.Distillation_Tower.get(64),
                GTOreDictUnificator.get(OrePrefixes.circuit, Materials.UXV, 32),
                ItemList.Energy_Cluster.get(1),
                MaterialsElements.STANDALONE.CELESTIAL_TUNGSTEN.getPlate(32),
                MaterialsElements.STANDALONE.ASTRAL_TITANIUM.getPlate(32),
                MaterialsElements.getInstance().RHENIUM.getPlate(32),
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.Neutronium, 32))
            .fluidInputs(
                MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(16000),
                Materials.UUMatter.getFluid(16000),
                MaterialsElements.STANDALONE.HYPOGEN.getFluidStack(16000))
            .itemOutputs(GTNRItemList.FluidProcessingSatelliteMkI.get(1))
            .duration(1200)
            .eut(TierEU.RECIPE_UXV)
            .addTo(GTRecipeConstants.AssemblyLine);

        GTValues.RA.stdBuilder()
            .metadata(RESEARCH_ITEM, ItemRefer.Precise_Assembler.get(1))
            .metadata(SCANNING, new Scanning(1200, TierEU.RECIPE_UXV))
            .itemInputs(
                ItemList.Machine_Multi_Canner.get(16),
                ItemList.Machine_Multi_IndustrialElectromagneticSeparator.get(16),
                ItemList.AssemblingMachineUMV.get(16),
                ItemRefer.Precise_Assembler.get(64),
                GregtechItemList.Industrial_Arc_Furnace.get(64),
                GTOreDictUnificator.get(OrePrefixes.circuit, Materials.UXV, 32),
                ItemList.Energy_Cluster.get(1),
                ItemList.Field_Generator_UXV.get(16),
                MaterialsAlloy.HASTELLOY_C276.getPlate(32),
                GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.DraconiumAwakened, 16),
                MaterialsAlloy.HASTELLOY_X.getPlate(32),
                GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.Infinity, 16))
            .fluidInputs(
                MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(16000),
                Materials.UUMatter.getFluid(16000),
                Materials.TranscendentMetal.getMolten(16000))
            .itemOutputs(GTNRItemList.AssemblySatelliteMkI.get(1))
            .duration(1200)
            .eut(TierEU.RECIPE_UXV)
            .addTo(GTRecipeConstants.AssemblyLine);
    }

    private static void registerSatelliteUpgrades() {
        GTNRItemList[][] families = {
            { GTNRItemList.MetalFormingSatelliteMkI, GTNRItemList.MetalFormingSatelliteMkII,
                GTNRItemList.MetalFormingSatelliteMkIII, GTNRItemList.MetalFormingSatelliteMkIV },
            { GTNRItemList.MineralProcessingSatelliteMkI, GTNRItemList.MineralProcessingSatelliteMkII,
                GTNRItemList.MineralProcessingSatelliteMkIII, GTNRItemList.MineralProcessingSatelliteMkIV },
            { GTNRItemList.FluidProcessingSatelliteMkI, GTNRItemList.FluidProcessingSatelliteMkII,
                GTNRItemList.FluidProcessingSatelliteMkIII, GTNRItemList.FluidProcessingSatelliteMkIV },
            { GTNRItemList.AssemblySatelliteMkI, GTNRItemList.AssemblySatelliteMkII,
                GTNRItemList.AssemblySatelliteMkIII, GTNRItemList.AssemblySatelliteMkIV } };
        for (GTNRItemList[] family : families) {
            for (int grade = 1; grade < family.length; grade++) {
                int count = 1 << grade;
                GTValues.RA.stdBuilder()
                    .metadata(RESEARCH_ITEM, family[grade - 1].get(1))
                    .metadata(SCANNING, new Scanning(1200 * count, TierEU.RECIPE_UXV))
                    .itemInputs(
                        family[grade - 1].get(1),
                        ItemList.Field_Generator_UXV.get(count),
                        ItemList.Emitter_UXV.get(count),
                        new Object[] { OrePrefixes.circuit.get(Materials.UXV), 8 * count })
                    .fluidInputs(
                        Materials.SpaceTime.getMolten(2304 * count),
                        Materials.UUMatter.getFluid(16000 * count))
                    .itemOutputs(family[grade].get(1))
                    .eut(TierEU.RECIPE_UXV)
                    .duration(1200 * count)
                    .addTo(GTRecipeConstants.AssemblyLine);
            }
        }
    }

    private static void spacetimeAssemblyLineUnit() {
        GTValues.RA.stdBuilder()
            .metadata(RESEARCH_ITEM, ItemList.Casing_Assembler.get(1))
            .metadata(SCANNING, new Scanning(2400, TierEU.RECIPE_UHV))
            .itemInputs(
                GTOreDictUnificator.get(OrePrefixes.frameGt, Materials.Adamantium, 1),
                ItemList.Casing_Assembler.get(1),
                ItemRefer.Precise_Electronic_Unit_T4.get(1),
                ItemList.Robot_Arm_UHV.get(1),
                Materials.Neutronium.getNanite(1),
                ItemList.Circuit_Chip_Optical.get(6),
                new Object[] { OrePrefixes.circuit.get(Materials.UEV), 2 },
                GTOreDictUnificator.get(OrePrefixes.gearGt, Materials.BlueSteel, 4),
                GTOreDictUnificator.get(OrePrefixes.gearGt, Materials.RedSteel, 4),
                ItemList.Robot_Arm_ZPM.get(4),
                MaterialsAlloy.PIKYONIUM.getPlateDouble(6))
            .fluidInputs(
                Materials.LiquidCrystalKevlar.getFluid(5760),
                MaterialsAlloy.ABYSSAL.getFluidStack(1296),
                MaterialsAlloy.INCOLOY_MA956.getFluidStack(1296),
                MaterialsAlloy.PIKYONIUM.getFluidStack(1296))
            .itemOutputs(Variant.SPACETIME_ASSEMBLY_LINE_UNIT.stack(1))
            .duration(400)
            .eut(TierEU.RECIPE_UHV)
            .addTo(GTRecipeConstants.AssemblyLine);
    }

    public static void registerQuasarRecipes() {
        // SL-Q01 Quasar Engine (MTE 28120). Research: the Quasar Seed. Ergomatter 256,000 L -> Agent 256,000 L; the
        // Magnetar Matter re-costed to about 20,000 L: the card's 9,216 L plus its 8 dense plates and 8 frame boxes
        // (no such items exist: Magnetar Matter is our fluid) folded in as fluid, 21,888 L in all. UXV FG / Emitter /
        // Sensor x32 -> UMV x64 (B-72 stopgap); the Black Dwarf Matter condensate as molten Black Dwarf Matter (an
        // assembly line cannot draw from the BEC network), 448 ingots.
        machine("SL-Q01", "Quasar Engine (MTE 28120)", () -> QuasarContentLoader.quasarEngine, out -> {
            GTValues.RA.stdBuilder()
                .metadata(RESEARCH_ITEM, BTSRecipeGuard.stack(SLQuasarItems.quasarSeed, 1))
                .metadata(SCANNING, new Scanning(10 * MINUTES, TierEU.RECIPE_UXV))
                .itemInputs(
                    BTSRecipeGuard.alInputs(
                        denseQuasarPlates(Materials.WhiteDwarfMatter, 64),
                        denseQuasarPlates(Materials.BlackDwarfMatter, 64),
                        item(ItemList.Field_Generator_UMV, 64),
                        item(ItemList.Emitter_UMV, 64),
                        item(ItemList.Sensor_UMV, 64),
                        BTSRecipeGuard.anyCircuit(Materials.UXV, 64),
                        c2(BlockSLCasing2.EDDINGTON_WALL, 64),
                        c2(BlockSLCasing2.DISC_COIL_T3, 16),
                        c2(BlockSLCasing2.RIM_GAS_INJECTOR, 4),
                        c2(BlockSLCasing2.JET_COLLIMATOR, 8)))
                .fluidInputs(
                    BTSRecipeGuard.fluid(SLFluids.magnetarMatter, 21_888),
                    BTSRecipeGuard.fluid(SLFluids.excitedStellarPlasma, 2_000_000),
                    BTSRecipeGuard.fluid(SLFluids.antipolarizationAgent, 256_000),
                    molten(Materials.BlackDwarfMatter, 448 * INGOTS))
                .itemOutputs(out)
                .duration(2_400 * SECONDS)
                .eut(TierEU.RECIPE_UXV)
                .addTo(AssemblyLine);
        });

        // SL-Q10 Wormhole Mouth (28121). Research: the Rim Gas Injector. Ergomatter -> Agent, same litres.
        machine("SL-Q10", "Wormhole Mouth (MTE 28121)", () -> QuasarContentLoader.wormholeMouth, out -> {
            GTValues.RA.stdBuilder()
                .metadata(RESEARCH_ITEM, c2(BlockSLCasing2.RIM_GAS_INJECTOR, 1))
                .metadata(SCANNING, new Scanning(8 * MINUTES, TierEU.RECIPE_UMV))
                .itemInputs(
                    BTSRecipeGuard.alInputs(
                        SLBlocks.casing(BlockSLCasing.CASIMIR, 64),
                        item(ItemList.Field_Generator_UMV, 32),
                        item(ItemList.Sensor_UMV, 16),
                        BTSRecipeGuard.anyCircuit(Materials.UMV, 32),
                        c2(BlockSLCasing2.EDDINGTON_WALL, 16),
                        BTSRecipeGuard.stack(SLQuasarItems.conduitThroatMk2, 1),
                        denseQuasarSpaceTime(32)))
                .fluidInputs(
                    BTSRecipeGuard.fluid(SLFluids.antipolarizationAgent, 128_000),
                    molten(Materials.SpaceTime, 589_824),
                    nn(Materials.ExcitedDTEC.getFluid(128_000), "Excited DTEC"))
                .itemOutputs(out)
                .duration(1_200 * SECONDS)
                .eut(TierEU.RECIPE_UMV * 4)
                .addTo(AssemblyLine);
        });

        // SL-Q11 Conduit Mirror (28122). Research: the Superradiant Mirror Segment. The card's "BEC Metamaterial
        // Film" was never built: GT's MetaMaterial Wave Focus II (a focusing metamaterial) takes its place.
        machine("SL-Q11", "Conduit Mirror (MTE 28122)", () -> QuasarContentLoader.conduitMirror, out -> {
            GTValues.RA.stdBuilder()
                .metadata(RESEARCH_ITEM, BTSRecipeGuard.stack(SLItems.superradiantMirrorSegment, 1))
                .metadata(SCANNING, new Scanning(8 * MINUTES, TierEU.RECIPE_UMV))
                .itemInputs(
                    BTSRecipeGuard.alInputs(
                        BTSRecipeGuard.stack(SLItems.superradiantMirrorSegment, 4),
                        item(ItemList.MetaMaterial_WaveFocus2, 4),
                        SLBlocks.casing(BlockSLCasing.CASIMIR, 32),
                        c2(BlockSLCasing2.EDDINGTON_WALL, 32),
                        item(ItemList.Field_Generator_UMV, 8),
                        BTSRecipeGuard.stack(SLQuasarItems.conduitThroatMk2, 1),
                        BTSRecipeGuard.anyCircuit(Materials.UMV, 8)))
                .fluidInputs(
                    BTSRecipeGuard.fluid(SLFluids.antipolarizationAgent, 48_000),
                    molten(Materials.SpaceTime, 147_456))
                .itemOutputs(out)
                .duration(900 * SECONDS)
                .eut(TierEU.RECIPE_UMV * 4)
                .addTo(AssemblyLine);
        });

        // SL-Q12 Conduit Junction (28123). Research: the Jet Collimator Ring. It consumes a Wormhole Mouth, so it
        // also waits for the Mouth's MTE.
        machine("SL-Q12", "Conduit Junction (MTE 28123)", () -> QuasarContentLoader.conduitJunction, out -> {
            GTValues.RA.stdBuilder()
                .metadata(RESEARCH_ITEM, c2(BlockSLCasing2.JET_COLLIMATOR, 1))
                .metadata(SCANNING, new Scanning(8 * MINUTES, TierEU.RECIPE_UMV))
                .itemInputs(
                    BTSRecipeGuard.alInputs(
                        nn(QuasarContentLoader.wormholeMouth, "QuasarContentLoader.wormholeMouth (MTE 28121)").copy(),
                        SLBlocks.casing(BlockSLCasing.CASIMIR, 64),
                        SLBlocks.casing(BlockSLCasing.CASIMIR, 64),
                        item(ItemList.Field_Generator_UMV, 32),
                        item(ItemList.Sensor_UMV, 16),
                        item(ItemList.Emitter_UMV, 16),
                        BTSRecipeGuard.anyCircuit(Materials.UMV, 32),
                        BTSRecipeGuard.stack(SLQuasarItems.conduitThroatMk2, 3)))
                .fluidInputs(
                    BTSRecipeGuard.fluid(SLFluids.antipolarizationAgent, 192_000),
                    molten(Materials.SpaceTime, 589_824),
                    nn(Materials.ExcitedDTEC.getFluid(64_000), "Excited DTEC"))
                .itemOutputs(out)
                .duration(1_500 * SECONDS)
                .eut(TierEU.RECIPE_UMV * 4)
                .addTo(AssemblyLine);
        });

        // SL-Q16 Burst Thermaliser Crown (28124): ONE controller card, Mk by structure (Q-7). Research: the Burst
        // Thermaliser Casing.
        machine(
            "SL-Q16",
            "Burst Thermaliser Crown (MTE 28124)",
            () -> QuasarContentLoader.burstThermaliserCrown,
            out -> {
                GTValues.RA.stdBuilder()
                    .metadata(RESEARCH_ITEM, c2(BlockSLCasing2.BURST_THERMALISER, 1))
                    .metadata(SCANNING, new Scanning(8 * MINUTES, TierEU.RECIPE_UMV))
                    .itemInputs(
                        BTSRecipeGuard.alInputs(
                            // RC-2 never registers GT's Wireless_Dynamo_Energy_* (unset ItemList entries): TecTech's
                            // Energized Wireless Dynamo Hatch (tier 12 = UMV) is the pack's wireless output part
                            // (P4-55)
                            nn(
                                tectech.thing.CustomItemList.eM_dynamoWirelessMulti.get(2),
                                "CustomItemList.eM_dynamoWirelessMulti"),
                            c2(BlockSLCasing2.BURST_THERMALISER, 32),
                            c2(BlockSLCasing2.RADIATOR_PETAL, 12),
                            item(ItemList.Field_Generator_UMV, 8),
                            BTSRecipeGuard.anyCircuit(Materials.UMV, 16),
                            denseQuasarPlates(Materials.BlackDwarfMatter, 16)))
                    .fluidInputs(superCoolant(4_000_000), molten(Materials.SpaceTime, 147_456))
                    .itemOutputs(out)
                    .duration(1_200 * SECONDS)
                    .eut(TierEU.RECIPE_UMV * 4)
                    .addTo(AssemblyLine);
            });

        // SL-Q15 Conduit Throat Mk III (6,144 Bu/t): a post-T7 part, so it keeps its Ergomatter. Research: Mk II.
        BTSRecipeGuard.recipe(
            "SL-Q15",
            () -> GTValues.RA.stdBuilder()
                .metadata(RESEARCH_ITEM, BTSRecipeGuard.stack(SLQuasarItems.conduitThroatMk2, 1))
                .metadata(SCANNING, new Scanning(8 * MINUTES, TierEU.RECIPE_UXV))
                .itemInputs(
                    BTSRecipeGuard.alInputs(
                        BTSRecipeGuard.stack(SLQuasarItems.conduitThroatMk2, 4),
                        item(ItemList.Field_Generator_UMV, 16),
                        SLBlocks.casing(BlockSLCasing.CASIMIR, 64),
                        BTSRecipeGuard.anyCircuit(Materials.UMV, 16)))
                .fluidInputs(BTSRecipeGuard.fluid(SLQuasarFluids.ergomatter, 256_000))
                .itemOutputs(BTSRecipeGuard.stack(SLQuasarItems.conduitThroatMk3, 1))
                .duration(900 * SECONDS)
                .eut(TierEU.RECIPE_UMV * 4)
                .addTo(AssemblyLine));

        // SL-Q30 Containment Node L1. Assembly line, UXV; research: the Lattice Frame Casing. The card's 2 UXV Field
        // Generators -> 4 UMV (B-72).
        BTSRecipeGuard.recipe(
            "SL-Q30",
            () -> GTValues.RA.stdBuilder()
                .metadata(RESEARCH_ITEM, c4(BlockSLCasing4.LATTICE_FRAME, 1))
                .metadata(SCANNING, new Scanning(8 * MINUTES, TierEU.RECIPE_UXV))
                .itemInputs(
                    BTSRecipeGuard.alInputs(
                        c4(BlockSLCasing4.LATTICE_FRAME, 1),
                        item(ItemList.Field_Generator_UMV, 4),
                        BTSRecipeGuard.anyCircuit(Materials.UXV, 4),
                        // GT's assembly line takes at least 4 item stacks: the node's clamp (B-152)
                        denseQuasarPlates(Materials.BlackDwarfMatter, 2)))
                .fluidInputs(
                    BTSRecipeGuard.fluid(SLQuasarFluids.superdenseErgomatter, 8_000),
                    BTSRecipeGuard.fluid(SLFluids.magnetarMatter, 2_304))
                .itemOutputs(c4(BlockSLCasing4.NODE_L1, 1))
                .duration(300 * SECONDS)
                .eut(TierEU.RECIPE_UXV)
                .addTo(AssemblyLine));

        // SL-Q35 Conduit Throat Mk IV (524,288 Bu/t). Assembly line, UXV; research: the Mk III throat. The card's UXV
        // Field Generator -> 2 UMV (B-72); its 4 Superdense Ergomatter cells -> 4,000 L of the fluid.
        BTSRecipeGuard.recipe(
            "SL-Q35",
            () -> GTValues.RA.stdBuilder()
                .metadata(RESEARCH_ITEM, BTSRecipeGuard.stack(SLQuasarItems.conduitThroatMk3, 1))
                .metadata(SCANNING, new Scanning(8 * MINUTES, TierEU.RECIPE_UXV))
                .itemInputs(
                    BTSRecipeGuard.alInputs(
                        BTSRecipeGuard.stack(SLQuasarItems.conduitThroatMk3, 1),
                        item(ItemList.Field_Generator_UMV, 2),
                        // GT's assembly line takes at least 4 item stacks: the Mk III's own lining and circuits (B-152)
                        SLBlocks.casing(BlockSLCasing.CASIMIR, 16),
                        BTSRecipeGuard.anyCircuit(Materials.UXV, 4)))
                .fluidInputs(BTSRecipeGuard.fluid(SLQuasarFluids.superdenseErgomatter, 4_000))
                .itemOutputs(BTSRecipeGuard.stack(SLQuasarItems.conduitThroatMk4, 1))
                .duration(900 * SECONDS)
                .eut(TierEU.RECIPE_UXV)
                .addTo(AssemblyLine));
    }

    private static void machine(String id, String name, Supplier<ItemStack> output, Consumer<ItemStack> recipe) {
        BTSRecipeGuard.recipe(
            id,
            () -> recipe.accept(
                BTSRecipeGuard.nn(output.get(), name)
                    .copy()));
    }

    private static ItemStack c2(int meta, int count) {
        return SLBlocks.casing2(meta, count);
    }

    private static ItemStack c4(int meta, int count) {
        return SLBlocks.casing4(meta, count);
    }

    private static ItemStack item(ItemList entry, int count) {
        return BTSRecipeGuard.nn(entry.get(count), "ItemList." + entry.name());
    }

    static ItemStack[] denseQuasarSpaceTime(int count) {
        if (GTOreDictUnificator.get(OrePrefixes.plateDense, Materials.SpaceTime, 1) == null) {
            ItemStack block = GTOreDictUnificator.get(OrePrefixes.block, Materials.SpaceTime, count);
            if (block != null) return new ItemStack[] { block };
        }
        return denseQuasarPlates(Materials.SpaceTime, count);
    }

    static ItemStack[] denseQuasarPlates(Materials material, int count) {
        ItemStack dense = GTOreDictUnificator.get(OrePrefixes.plateDense, material, count);
        if (dense != null) return new ItemStack[] { dense };

        List<ItemStack> plates = new ArrayList<>();
        for (int remaining = count * 9; remaining > 0; remaining -= 64) {
            plates.add(BTSRecipeGuard.req(OrePrefixes.plate, material, Math.min(64, remaining)));
        }
        return plates.toArray(new ItemStack[0]);
    }

    private static <T> T nn(T value, String what) {
        return BTSRecipeGuard.nn(value, what);
    }

    private static FluidStack molten(Materials material, int litres) {
        return nn(material.getMolten(litres), "molten " + material);
    }

    private static FluidStack superCoolant(int litres) {
        return nn(Materials.SuperCoolant.getFluid(litres), "Materials.SuperCoolant fluid");
    }

    public static void registerKerrControllers() {
        // SL-K01 Kerr Ergosphere Engine (controller). Research: Black Hole Seed.
        // GTNH 2.9.0-RC-2: the BHC controller became an ingredient (every Spacetime Compression Field
        // Generator, the coremod's 64-controller Compressed Circuit Array), and BTSBlackHoleSwap moves all
        // of those onto this controller. So it is priced at BHC parity (B-30, costs doc §9): the BHC
        // controller's own compression lineage (HIP + Neutronium Compressor, 16 Advanced Implosion, 8
        // Compressor UIV, 4 Electric Implosion), its circuits, field generators, superdense plates and
        // fluids, with the Kerr's identity (a Black Hole Seed, a Superradiant Mirror Segment, Field Coils,
        // one BHC casing, TM screws, Super Coolant) in place of the BHC's lenses, ProtoHalkonite parts,
        // Kevlar and Oganesson. The old card price (2,048 SpaceTime ingots molten, 8 seeds, 15 min) made
        // one Eye T1 gate (236 generators) cost 480k SpaceTime ingots.
        BTSRecipeGuard.recipe(
            "SL-K01",
            () -> GTValues.RA.stdBuilder()
                .metadata(RESEARCH_ITEM, nn(ItemList.Black_Hole_Opener.get(1L), "ItemList.Black_Hole_Opener"))
                .metadata(SCANNING, new Scanning(4 * MINUTES, TierEU.RECIPE_UIV))
                .itemInputs(
                    BTSRecipeGuard.alInputs(
                        nn(ItemList.Machine_Multi_HIPCompressor.get(1L), "ItemList.Machine_Multi_HIPCompressor"),
                        nn(
                            ItemList.Machine_Multi_NeutroniumCompressor.get(1L),
                            "ItemList.Machine_Multi_NeutroniumCompressor"),
                        nn(ItemList.AdvancedImplosionCompressor.get(16L), "ItemList.AdvancedImplosionCompressor"),
                        nn(ItemList.CompressorUIV.get(8L), "ItemList.CompressorUIV"),
                        nn(ItemList.ElectricImplosionCompressor.get(4L), "ItemList.ElectricImplosionCompressor"),
                        nn(ItemList.Field_Generator_UEV.get(4L), "ItemList.Field_Generator_UEV"),
                        BTSRecipeGuard.anyCircuit(Materials.UIV, 4),
                        nn(ItemList.Black_Hole_Opener.get(1L), "ItemList.Black_Hole_Opener"),
                        BTSRecipeGuard.stack(SLItems.superradiantMirrorSegment, 1),
                        SLBlocks.casing(BlockSLCasing.FIELD_COIL, 4),
                        casingStack(Casings.ExtremeDensitySpaceBendingCasing, 1),
                        BTSRecipeGuard.req(OrePrefixes.plateSuperdense, Materials.Neutronium, 16L),
                        BTSRecipeGuard.req(OrePrefixes.plateSuperdense, Materials.Naquadria, 16L),
                        BTSRecipeGuard.req(OrePrefixes.plateSuperdense, Materials.CosmicNeutronium, 8L),
                        BTSRecipeGuard.req(OrePrefixes.screw, Materials.TranscendentMetal, 16L)))
                .fluidInputs(
                    molten(Materials.SpaceTime, 2_304),
                    molten(Materials.SuperconductorUIVBase, 43_200),
                    molten(Materials.Infinity, 14_400),
                    superCoolant(64_000))
                .itemOutputs(nn(GTNRItemList.BeyondKerrEngine.get(1), "GTNRItemList.BeyondKerrEngine.get(1)").copy())
                .duration(3_600)
                .eut(TierEU.RECIPE_UIV)
                .addTo(AssemblyLine));

        // SL-K02 Kerr Compressor Module. Kerr redesign: the module is a machine now, so the same inputs make
        // its CONTROLLER (MTE 28117) instead of the retired core block; the cost table is unchanged.
        // Research: the Kerr controller.
        BTSRecipeGuard.recipe(
            "SL-K02",
            () -> GTValues.RA.stdBuilder()
                .metadata(RESEARCH_ITEM, GTNRItemList.BeyondKerrEngine.get(1))
                .metadata(SCANNING, new Scanning(2 * MINUTES, TierEU.RECIPE_UIV))
                .itemInputs(
                    BTSRecipeGuard.alInputs(
                        nn(ItemList.Electric_Piston_UIV.get(32L), "ItemList.Electric_Piston_UIV"),
                        nn(ItemList.Field_Generator_UIV.get(8L), "ItemList.Field_Generator_UIV"),
                        BTSRecipeGuard.anyCircuit(Materials.UIV, 16),
                        denseQuasarPlates(Materials.Neutronium, 32),
                        nn(ItemList.Black_Hole_Opener.get(4L), "ItemList.Black_Hole_Opener"),
                        BTSRecipeGuard.req(OrePrefixes.gearGt, Materials.SpaceTime, 16L)))
                .fluidInputs(molten(Materials.SpaceTime, 73_728), superCoolant(500_000))
                .itemOutputs(
                    nn(GTNRItemList.BeyondKerrCompressor.get(1), "GTNRItemList.BeyondKerrCompressor.get(1)").copy())
                .duration(12_000)
                .eut(TierEU.RECIPE_UIV)
                .addTo(AssemblyLine));

        // SL-K03 Kerr Extractor Module: its CONTROLLER (MTE 28118), same inputs (Kerr redesign). Research: an
        // Extraction casing (one research
        // item per recipe: the scanner writes only the FIRST recipe sharing one, and SL-K02 has
        // GTNRItemList.BeyondKerrEngine.get(1)).
        BTSRecipeGuard.recipe(
            "SL-K03",
            () -> GTValues.RA.stdBuilder()
                .metadata(RESEARCH_ITEM, SLBlocks.casing(BlockSLCasing.EXTRACTION, 1))
                .metadata(SCANNING, new Scanning(2 * MINUTES, TierEU.RECIPE_UIV))
                .itemInputs(
                    BTSRecipeGuard.alInputs(
                        // Pistons, not pumps: the module runs GT's ITEM extractor recipes (Q-9/Q-22, B-17;
                        // cost audit #14).
                        nn(ItemList.Electric_Piston_UIV.get(32L), "ItemList.Electric_Piston_UIV"),
                        nn(ItemList.Field_Generator_UIV.get(8L), "ItemList.Field_Generator_UIV"),
                        BTSRecipeGuard.anyCircuit(Materials.UIV, 16),
                        denseQuasarPlates(Materials.Neutronium, 32),
                        SLBlocks.casing(BlockSLCasing.QUADRUPOLE, 4),
                        kerrNeutroniumPipes(16)))
                .fluidInputs(molten(Materials.SpaceTime, 73_728), superCoolant(500_000))
                .itemOutputs(
                    nn(GTNRItemList.BeyondKerrExtractor.get(1), "GTNRItemList.BeyondKerrExtractor.get(1)").copy())
                .duration(12_000)
                .eut(TierEU.RECIPE_UIV)
                .addTo(AssemblyLine));
        BTSRecipeGuard.recipe(
            "SL-P04",
            () -> GTValues.RA.stdBuilder()
                .metadata(RESEARCH_ITEM, SLBlocks.casing(BlockSLCasing.MIRROR, 1))
                .metadata(SCANNING, new Scanning(2 * MINUTES, TierEU.RECIPE_UIV))
                .itemInputs(
                    BTSRecipeGuard.alInputs(
                        BTSRecipeGuard.req(OrePrefixes.plate, Materials.Neutronium, 32L),
                        BTSRecipeGuard.req(OrePrefixes.foil, Materials.Infinity, 64L),
                        nn(ItemList.Emitter_UIV.get(4L), "ItemList.Emitter_UIV"),
                        BTSRecipeGuard.anyCircuit(Materials.UIV, 4),
                        SLBlocks.casing(BlockSLCasing.MIRROR, 4)))
                .fluidInputs(molten(Materials.Infinity, 18_432), molten(Materials.SpaceTime, 2_304))
                .itemOutputs(BTSRecipeGuard.stack(SLItems.superradiantMirrorSegment, 1))
                .duration(4_800)
                .eut(TierEU.RECIPE_UIV)
                .addTo(AssemblyLine));
    }

    private static ItemStack[] kerrNeutroniumPipes(int count) {
        final ItemStack huge = GTOreDictUnificator.get(OrePrefixes.pipeHuge, Materials.Neutronium, count);
        if (huge != null) return new ItemStack[] { huge };
        final ItemStack large = GTOreDictUnificator.get(OrePrefixes.pipeLarge, Materials.Neutronium, count);
        if (large != null) return new ItemStack[] { large };
        final List<ItemStack> plates = new ArrayList<>();
        int left = count * 6;
        while (left > 0) {
            final int n = Math.min(64, left);
            plates.add(BTSRecipeGuard.req(OrePrefixes.plate, Materials.Neutronium, n));
            left -= n;
        }
        return plates.toArray(new ItemStack[0]);
    }

    private static ItemStack casingStack(Casings casing, int count) {
        final Block block = nn(casing.getBlock(), "Casings." + casing.name());
        return new ItemStack(block, count, casing.getBlockMeta());
    }

    public static void registerEyeOfHarmony() {
        final List<Object> inputs = new ArrayList<>();
        inputs.add(CustomItemList.EOH_Reinforced_Spatial_Casing.get(64));
        inputs.add(CustomItemList.EOH_Reinforced_Temporal_Casing.get(64));
        inputs.add(CustomItemList.SpacetimeCompressionFieldGeneratorTier0.get(1));
        inputs.add(CustomItemList.TimeAccelerationFieldGeneratorTier0.get(1));
        inputs.add(CustomItemList.StabilisationFieldGeneratorTier0.get(1));
        inputs.add(BTSRecipeGuard.anyCircuit(Materials.UMV, 64));
        inputs.add(ItemList.Field_Generator_UMV.get(32));
        inputs.addAll(java.util.Arrays.asList(denseQuasarSpaceTime(64)));
        inputs.add(CustomItemList.EOH_Infinite_Energy_Casing.get(64));
        inputs.add(new ItemStack(SLItems.stabiliserPylon, 6));

        GTValues.RA.stdBuilder()
            .metadata(RESEARCH_ITEM, new ItemStack(SLItems.stabiliserPylon))
            .metadata(SCANNING, new Scanning(8 * MINUTES, TierEU.RECIPE_UMV))
            .itemInputs(inputs.toArray())
            .fluidInputs(
                Materials.SpaceTime.getMolten(294_912),
                Materials.ExcitedDTEC.getFluid(256_000),
                Materials.Infinity.getMolten(589_824))
            .itemOutputs(GTNRItemList.BeyondEyeOfHarmony.get(1))
            .duration(36_000)
            .eut(TierEU.RECIPE_UMV * 4)
            .addTo(AssemblyLine);
    }

    public static void registerAttractorParts() {
        BTSRecipeGuard.recipe(
            "SL-F06",
            () -> GTValues.RA.stdBuilder()
                .metadata(RESEARCH_ITEM, SLP5Items.barrel(2))
                .metadata(SCANNING, new Scanning(8 * MINUTES, TierEU.RECIPE_UXV))
                .itemInputs(
                    BTSRecipeGuard.alInputs(
                        BTSRecipeGuard.stack(SLP5Items.injectorBarrelMk2, 4),
                        item(ItemList.Field_Generator_UMV, 16),
                        SLBlocks.casing(BlockSLCasing.CASIMIR, 64),
                        BTSRecipeGuard.anyCircuit(Materials.UXV, 16)))
                .fluidInputs(BTSRecipeGuard.fluid(SLQuasarFluids.superdenseErgomatter, 16_000))
                .itemOutputs(SLP5Items.barrel(3))
                .duration(900 * SECONDS)
                .eut(TierEU.RECIPE_UXV)
                .addTo(AssemblyLine));
    }

    public static void registerNuclearFuelRecipes() {
        BTSRecipeGuard.recipe(
            "F-18n",
            () -> GTValues.RA.stdBuilder()
                .metadata(RESEARCH_ITEM, new ItemStack(BTSItems.fuelAssemblyThoriumBonded, 1))
                .metadata(SCANNING, new Scanning(5 * MINUTES, TierEU.RECIPE_ZPM))
                .itemInputs(
                    new ItemStack(BTSItems.fuelRodNaqBonded, 3),
                    new ItemStack(BTSItemsFuel.gridSpacer, 2),
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.Iridium, 2L),
                    BTSRecipeGuard.nn(GGMaterial.zircaloy4.get(OrePrefixes.plate, 4), "GGMaterial.zircaloy4"))
                .fluidInputs(Materials.Naquadah.getMolten(2 * INGOTS))
                .itemOutputs(new ItemStack(BTSItems.fuelAssemblyNaqBonded, 1))
                .duration(1 * MINUTES)
                .eut(TierEU.RECIPE_UV)
                .addTo(AssemblyLine));
    }
}
