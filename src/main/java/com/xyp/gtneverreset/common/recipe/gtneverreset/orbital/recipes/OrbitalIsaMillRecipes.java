package com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.recipes;

import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.AluminaMillingBall;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CrushedPineMaterials;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.IndiumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PineOil;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PlatinumMetallicPowder;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.CentrifugeNonCell;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.ChemicalPlant;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.FlotationCell;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.FluidHeater;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.Milling;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.VacuumFurnace;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RedMud;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Steam;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SuperheatedSteam;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Water;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.recipeItemId;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeCatalog;
import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeCatalog.StepRef;
import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeSupport;
import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalSourceResolver;

import gregtech.api.enums.Materials;
import gregtech.api.enums.Mods;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTUtility;
import gregtech.api.util.GTUtility.ItemId;
import gregtech.common.items.CombType;
import gregtech.loaders.misc.GTBees;
import gtPlusPlus.core.fluids.GTPPFluids;
import gtPlusPlus.xmod.bop.blocks.BOPBlockRegistrator;

/** Complete mineral flotation lines, with separate pine-oil production and red-mud recovery. */
public final class OrbitalIsaMillRecipes {

    public static void registerRecipeChains(OrbitalRecipeCatalog catalog) {
        // Main trunks: crushed minerals -> milling -> flotation -> native drying products.
        registerMineral(catalog, Materials.Sphalerite, GTPPFluids.SphaleriteFlotationFroth, IndiumDust, 0);
        registerMineral(catalog, Materials.Chalcopyrite, GTPPFluids.ChalcopyriteFlotationFroth, IndiumDust, 0);
        registerMineral(
            catalog,
            Materials.Nickel,
            GTPPFluids.NickelFlotationFroth,
            recipeItemId(Materials.Nickel.getDust(1)),
            0);
        registerMineral(catalog, Materials.Platinum, GTPPFluids.PlatinumFlotationFroth, PlatinumMetallicPowder, 0);
        registerMineral(
            catalog,
            Materials.Pentlandite,
            GTPPFluids.PentlanditeFlotationFroth,
            recipeItemId(Materials.Iron.getDust(1)),
            0);
        registerMineral(
            catalog,
            Materials.Redstone,
            GTPPFluids.RedstoneFlotationFroth,
            recipeItemId(Materials.Redstone.getDust(1)),
            0);
        registerMineral(
            catalog,
            Materials.Spessartine,
            GTPPFluids.SpessartineFlotationFroth,
            recipeItemId(Materials.Manganese.getDust(1)),
            0);
        registerMineral(
            catalog,
            Materials.Grossular,
            GTPPFluids.GrossularFlotationFroth,
            recipeItemId(Materials.Calcium.getDust(1)),
            0);
        registerMineral(
            catalog,
            Materials.Almandine,
            GTPPFluids.AlmandineFlotationFroth,
            recipeItemId(Materials.Aluminium.getDust(1)),
            0);
        registerMineral(
            catalog,
            Materials.Pyrope,
            GTPPFluids.PyropeFlotationFroth,
            recipeItemId(Materials.Magnesium.getDust(1)),
            0);
        registerMineral(
            catalog,
            Materials.Monazite,
            GTPPFluids.MonaziteFlotationFroth,
            recipeItemId(Materials.Erbium.getDust(1)),
            0);
        // Drying with combs uses a different input batch.
        if (Mods.Forestry.isModLoaded() && GTBees.combs != null) {
            registerMineral(catalog, Materials.Sphalerite, GTPPFluids.SphaleriteFlotationFroth, IndiumDust, 256);
            registerMineral(catalog, Materials.Chalcopyrite, GTPPFluids.ChalcopyriteFlotationFroth, IndiumDust, 40);
        }
        // Independent coproduct recovery and flotation-reagent production.
        registerRedMudRecipe(catalog);
        registerPineOilRecipe(catalog);
    }

    private static void registerMineral(OrbitalRecipeCatalog catalog, Materials mineral, Fluid froth, Object target,
        int combCount) {
        ItemId crushed = recipeItemId(GTOreDictUnificator.get(OrePrefixes.crushed, mineral, 1));
        ItemId milled = recipeItemId(GTOreDictUnificator.get(OrePrefixes.milled, mineral, 1));
        int circuit = combCount > 0 ? 2 : mineral == Materials.Sphalerite || mineral == Materials.Chalcopyrite ? 1 : -1;
        ItemStack[] furnaceItems = combCount > 0
            ? new ItemStack[] { GTBees.combs.getStackForType(CombType.INDIUM, combCount),
                GTUtility.getIntegratedCircuit(2) }
            : circuit > 0 ? new ItemStack[] { GTUtility.getIntegratedCircuit(circuit) } : new ItemStack[0];
        var drying = OrbitalRecipeSupport.prepareSourceRecipe(
            VacuumFurnace,
            OrbitalSourceResolver.require(VacuumFurnace, furnaceItems, new FluidStack(froth, 4_000)));
        Object[] products = drying.outputs.keySet()
            .stream()
            .filter(key -> !key.equals(GTUtility.FluidId.create(Water)))
            .toArray();
        StepRef[] steps = { catalog.markRecipe(Milling, new Object[] { crushed, AluminaMillingBall }, milled, 10),
            catalog.markRecipe(FlotationCell, milled, froth, -1),
            catalog.markPreparedRecipe(
                VacuumFurnace,
                combCount > 0 ? new Object[] { froth, recipeItemId(GTBees.combs.getStackForType(CombType.INDIUM, 1)) }
                    : froth,
                target,
                drying) };
        OrbitalRecipeCatalog.Entry mineralEntry;
        if (combCount == 0 && mineral == Materials.Sphalerite) {
            mineralEntry = catalog.registerChain("isamill", crushed, products, new Object[] {}, steps);
        } else {
            mineralEntry = catalog.registerAlternativeChain("isamill", crushed, products, new Object[] {}, steps);
        }
        mineralEntry.setPlanningTargets(target);
        mineralEntry.setDisplayOutputs(target, RedMud);
        if (combCount == 0 && circuit == 1 && Mods.Forestry.isModLoaded() && GTBees.combs != null)
            mineralEntry.requireCircuit(1);
    }

    private static void registerRedMudRecipe(OrbitalRecipeCatalog catalog) {
        var recovery = OrbitalRecipeSupport
            .prepareSourceRecipe(
                CentrifugeNonCell,
                OrbitalSourceResolver.require(
                    CentrifugeNonCell,
                    new ItemStack[] { GTUtility.getIntegratedCircuit(10) },
                    new FluidStack(RedMud, 1_000)))
            .withFullDustOutputs();
        catalog.registerAlternativeChain(
            "isamill",
            RedMud,
            recovery.outputs.keySet()
                .toArray(),
            new Object[] {},
            catalog.markPreparedRecipe(CentrifugeNonCell, RedMud, Water, recovery))
            .setDisplayOutputs();
    }

    private static void registerPineOilRecipe(OrbitalRecipeCatalog catalog) {
        ItemId pineLog = ItemId.create(new ItemStack(BOPBlockRegistrator.log_Pine));
        var pineOil = catalog.registerAlternativeChain(
            "isamill",
            pineLog,
            new Object[] { PineOil },
            new Object[] {},
            catalog.markPreparedRecipe(
                ChemicalPlant,
                CrushedPineMaterials,
                PineOil,
                OrbitalRecipeSupport
                    .prepareSourceRecipe(
                        ChemicalPlant,
                        OrbitalSourceResolver.require(
                            ChemicalPlant,
                            new ItemStack[] { CrushedPineMaterials.getItemStack(64),
                                GTUtility.getIntegratedCircuit(18) },
                            new FluidStack(SuperheatedSteam, 5_000)))
                    .withFullDustOutputs()));
        pineOil.includeSynthesisStep(ChemicalPlant, CrushedPineMaterials, pineLog, 14);
        pineOil.includeSynthesisStep(FluidHeater, SuperheatedSteam, Steam, -1);
        pineOil.includeSynthesisStep(FluidHeater, Steam, Water, 1);
    }
}
