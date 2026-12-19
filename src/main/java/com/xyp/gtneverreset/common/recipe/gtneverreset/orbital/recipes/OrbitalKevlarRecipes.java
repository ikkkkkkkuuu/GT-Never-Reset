package com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.recipes;

import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.AcetaldehydeGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.AceticAcid;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.AceticAnhydride;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.AcetyleneGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.ActivatedRaneyNickelDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.AluminiumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.AluminiumOxideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.AmmoniaGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Aniline;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Benzene;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.BismuthDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.BismuthIIIOxideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Butanediol;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Butanol;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.ButynediolDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CalciumCarbideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CalciumCarbonateDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CalciumChlorideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CarbonDioxideGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CarbonDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CarbonMonoxideGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.ChlorineGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.ChloromethaneGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CobaltDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CobaltHydroxideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CobaltNaphthenateDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CobaltNitrateDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CopperDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CopperIIOxideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.DiaminodiphenylmethaneMixture;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.DilutedHydrochloricAcid;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.DimethylTerephthalate;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Dimethyldichlorosilane;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.DiphenylmethaneDiisocyanateDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.DiphenylmethaneDiisocyanateMixture;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.DistilledWater;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.EthyleneGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.EthyleneGlycol;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.EthyleneOxideGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.FermentationBase;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Formaldehyde;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.FormaldehydeCatalyst;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.GammaButyrolactone;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.GoldenBrownAlgaeBiomass;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.GoldenBrownCelluloseFiber;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.HydrochloricAcid;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.IronDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.IronIIIChloride;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.KevlarCatalystDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.KevlarFiber;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.KevlarPlate;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.LiquidCrystalKevlar;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.MethaneGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Methanol;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.MethylamineGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.NMethylpyrrolidone;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.NaphthenicAcid;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.NickelAluminideIngot;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.NickelDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.NickelTetracarbonyl;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.NitrationMixture;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.NitricAcid;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Nitroaniline;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Nitrobenzene;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.NitrogenDioxideGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.NitrogenMonoxideGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.OxygenGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PalladiumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.ParaphenylenediamineDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Paraxylene;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PentaerythritolDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Phosgene;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PolyurethaneResin;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PotassiumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PotassiumHydroxideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PropionicAcid;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.QuicklimeDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.Assembler;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.BlastFurnace;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.ChemicalBath;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.ChemicalDehydratorNonCell;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.ChemicalPlant;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.DistillationTower;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.Extractor;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.FluidSolidifier;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.LargeChemicalReactor;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.MixerNonCell;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RedAlgaeBiomass;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RedCelluloseFiber;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SiliconDioxideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SiliconDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SiliconeOil;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SilverDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SodiumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SodiumHydroxideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SodiumMethoxideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SulfurDichloride;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SulfurDioxideGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SulfurDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SulfurTrioxideGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SulfuricAcid;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.TerephthalicAcid;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.TerephthaloylChlorideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.ThionylChloride;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.TinDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Water;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.WovenKevlar;

import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeCatalog;

/** Independent precursor preparations followed by polymer synthesis through the final Kevlar plate. */
public final class OrbitalKevlarRecipes {

    public static void registerRecipeChains(OrbitalRecipeCatalog catalog) {
        // Finishing: retain all precursors as inputs; combine both polymer syntheses through the final plate.
        var kevlar = catalog.registerChain(
            "kevlar",
            ParaphenylenediamineDust,
            new Object[] { KevlarPlate },
            new Object[] {},
            catalog.markRecipe(
                LargeChemicalReactor,
                new Object[] { ParaphenylenediamineDust, TerephthaloylChlorideDust },
                LiquidCrystalKevlar,
                1),
            catalog.markRecipe(FluidSolidifier, LiquidCrystalKevlar, KevlarFiber, -1),
            catalog.markRecipe(Assembler, KevlarFiber, WovenKevlar, 8),
            catalog.markRecipe(ChemicalBath, new Object[] { WovenKevlar, PolyurethaneResin }, KevlarPlate, -1));
        kevlar.includeSynthesisStep(
            LargeChemicalReactor,
            PolyurethaneResin,
            new Object[] { KevlarCatalystDust, PentaerythritolDust, DiphenylmethaneDiisocyanateDust, EthyleneGlycol,
                SiliconeOil },
            1);

        // Liquid-crystal precursors: diamine, acid chloride, solvent, then algae-derived calcium chloride.
        var paraphenylenediamine = catalog.registerAlternativeChain(
            "kevlar",
            Benzene,
            new Object[] { ParaphenylenediamineDust },
            new Object[] { ParaphenylenediamineDust },
            catalog.markRecipe(
                LargeChemicalReactor,
                new Object[] { Nitroaniline, PalladiumDust, NitrogenDioxideGas },
                ParaphenylenediamineDust,
                1));
        paraphenylenediamine.includeSynthesisStep(
            LargeChemicalReactor,
            Nitrobenzene,
            new Object[] { Benzene, SulfuricAcid, NitricAcid, DistilledWater },
            1);

        catalog.registerAlternativeChain(
            "kevlar",
            Benzene,
            new Object[] { TerephthaloylChlorideDust },
            new Object[] { TerephthaloylChlorideDust },
            catalog.markRecipe(
                LargeChemicalReactor,
                new Object[] { ThionylChloride, DimethylTerephthalate, CarbonDioxideGas },
                TerephthaloylChlorideDust,
                1));
        catalog.registerAlternativeChain(
            "kevlar",
            CarbonDust,
            new Object[] { NMethylpyrrolidone },
            new Object[] { NMethylpyrrolidone },
            catalog.markRecipe(
                LargeChemicalReactor,
                new Object[] { MethylamineGas, GammaButyrolactone },
                NMethylpyrrolidone,
                -1));
        var calciumChloride = catalog.registerAlternativeChain(
            "kevlar",
            RedAlgaeBiomass,
            new Object[] { CalciumChlorideDust },
            new Object[] { CalciumChlorideDust },
            catalog.markRecipe(
                LargeChemicalReactor,
                new Object[] { CalciumCarbonateDust, HydrochloricAcid },
                CalciumChlorideDust,
                8));
        calciumChloride.includeSynthesisStep(Extractor, CalciumCarbonateDust, RedCelluloseFiber, -1);

        // Resin precursors: use algae-derived butanol for the catalyst, then prepare the four other feeds.
        var kevlarCatalyst = catalog.registerAlternativeChain(
            "kevlar",
            TinDust,
            new Object[] { KevlarCatalystDust },
            new Object[] { KevlarCatalystDust },
            catalog.markRecipe(
                LargeChemicalReactor,
                new Object[] { TinDust, Butanol, PropionicAcid, IronIIIChloride },
                KevlarCatalystDust,
                1));
        kevlarCatalyst.includeSynthesisStep(
            ChemicalPlant,
            Butanol,
            new Object[] { GoldenBrownCelluloseFiber, RedCelluloseFiber, FermentationBase },
            5);

        catalog.registerAlternativeChain(
            "kevlar",
            SodiumDust,
            new Object[] { PentaerythritolDust },
            new Object[] { PentaerythritolDust },
            catalog.markRecipe(
                LargeChemicalReactor,
                new Object[] { SodiumHydroxideDust, Formaldehyde, AcetaldehydeGas },
                PentaerythritolDust,
                -1));
        var diphenylmethaneDiisocyanate = catalog.registerAlternativeChain(
            "kevlar",
            Benzene,
            new Object[] { DiphenylmethaneDiisocyanateDust },
            new Object[] { DiphenylmethaneDiisocyanateDust },
            catalog.markRecipe(
                DistillationTower,
                DiphenylmethaneDiisocyanateMixture,
                DiphenylmethaneDiisocyanateDust,
                -1));
        diphenylmethaneDiisocyanate.includeSynthesisStep(
            LargeChemicalReactor,
            Nitrobenzene,
            new Object[] { Benzene, SulfuricAcid, NitricAcid, DistilledWater },
            1);
        var ethyleneGlycol = catalog.registerAlternativeChain(
            "kevlar",
            EthyleneGas,
            new Object[] { EthyleneGlycol },
            new Object[] { EthyleneGlycol },
            catalog.markRecipe(LargeChemicalReactor, new Object[] { EthyleneOxideGas, Water }, EthyleneGlycol, 1));
        ethyleneGlycol.requireCircuit(1);
        var siliconeOil = catalog.registerAlternativeChain(
            "kevlar",
            SiliconDust,
            new Object[] { SiliconeOil },
            new Object[] { SiliconeOil },
            catalog.markRecipe(
                LargeChemicalReactor,
                new Object[] { EthyleneOxideGas, Dimethyldichlorosilane, Water },
                SiliconeOil,
                2));
        siliconeOil.requireCircuit(2);

        // Expand each precursor once before combining the finishing steps.
        catalog.includeSynthesisStep(Assembler, GoldenBrownCelluloseFiber, GoldenBrownAlgaeBiomass, -1);
        catalog.includeSynthesisStep(Assembler, RedCelluloseFiber, RedAlgaeBiomass, -1);

        // Monomer input branch: aniline nitration -> diamine; dilute acids return before final reagent expansion.
        catalog.includeSynthesisStep(
            LargeChemicalReactor,
            Nitroaniline,
            new Object[] { Aniline, AceticAnhydride, NitrationMixture },
            2);
        catalog.includeSynthesisStep(LargeChemicalReactor, Aniline, new Object[] { Nitrobenzene, PalladiumDust }, 1);
        catalog.includeSynthesisStep(ChemicalDehydratorNonCell, AceticAnhydride, AceticAcid, -1);
        catalog.includeSynthesisStep(MixerNonCell, NitrationMixture, new Object[] { NitricAcid, SulfuricAcid }, 1);

        // Solvent input branch: acetylene + formaldehyde -> butynediol -> butanediol -> lactone -> NMP.
        catalog
            .includeSynthesisStep(LargeChemicalReactor, GammaButyrolactone, new Object[] { Butanediol, CopperDust }, 1);
        catalog.includeSynthesisStep(
            LargeChemicalReactor,
            Butanediol,
            new Object[] { ButynediolDust, ActivatedRaneyNickelDust },
            1);
        catalog.includeSynthesisStep(
            LargeChemicalReactor,
            ButynediolDust,
            new Object[] { CopperIIOxideDust, BismuthIIIOxideDust, SiliconDioxideDust, AcetyleneGas, Formaldehyde },
            1);
        catalog
            .includeSynthesisStep(LargeChemicalReactor, CopperIIOxideDust, new Object[] { CopperDust, OxygenGas }, -1);
        catalog.includeSynthesisStep(
            LargeChemicalReactor,
            BismuthIIIOxideDust,
            new Object[] { BismuthDust, OxygenGas },
            -1);
        catalog.includeSynthesisStep(LargeChemicalReactor, AcetyleneGas, new Object[] { CalciumCarbideDust, Water }, 1);
        catalog.includeSynthesisStep(BlastFurnace, CalciumCarbideDust, new Object[] { QuicklimeDust, CarbonDust }, -1);
        catalog.includeSynthesisStep(
            LargeChemicalReactor,
            MethylamineGas,
            new Object[] { AluminiumOxideDust, SiliconDioxideDust, Methanol, AmmoniaGas },
            10);
        catalog.includeSynthesisStep(
            ChemicalPlant,
            Formaldehyde,
            new Object[] { Methanol, OxygenGas, FormaldehydeCatalyst },
            21);
        catalog.includeSynthesisStep(
            LargeChemicalReactor,
            ActivatedRaneyNickelDust,
            new Object[] { NickelAluminideIngot, SodiumHydroxideDust, Water },
            -1);
        catalog
            .includeSynthesisStep(BlastFurnace, NickelAluminideIngot, new Object[] { NickelDust, AluminiumDust }, -1);

        // Acid-chloride input branch: paraxylene -> terephthalic acid -> dimethyl ester -> acid chloride.
        catalog.includeSynthesisStep(
            LargeChemicalReactor,
            DimethylTerephthalate,
            new Object[] { TerephthalicAcid, Methanol, SulfuricAcid },
            1);
        catalog.includeSynthesisStep(
            LargeChemicalReactor,
            TerephthalicAcid,
            new Object[] { Paraxylene, CobaltNaphthenateDust, OxygenGas },
            -1);
        catalog.includeSynthesisStep(LargeChemicalReactor, Paraxylene, new Object[] { Benzene, MethaneGas }, 3);
        catalog.includeSynthesisStep(
            LargeChemicalReactor,
            CobaltNaphthenateDust,
            new Object[] { CobaltHydroxideDust, NaphthenicAcid },
            1);
        catalog.includeSynthesisStep(
            LargeChemicalReactor,
            CobaltHydroxideDust,
            new Object[] { CobaltNitrateDust, PotassiumHydroxideDust },
            -1);
        catalog
            .includeSynthesisStep(LargeChemicalReactor, CobaltNitrateDust, new Object[] { CobaltDust, NitricAcid }, -1);
        catalog.includeSynthesisStep(
            LargeChemicalReactor,
            PotassiumHydroxideDust,
            new Object[] { PotassiumDust, Water },
            1);
        catalog.includeSynthesisStep(
            LargeChemicalReactor,
            ThionylChloride,
            new Object[] { SulfurTrioxideGas, SulfurDichloride },
            -1);
        catalog
            .includeSynthesisStep(LargeChemicalReactor, SulfurDichloride, new Object[] { SulfurDust, ChlorineGas }, 2);
        catalog.includeSynthesisStep(
            LargeChemicalReactor,
            SulfurTrioxideGas,
            new Object[] { SulfurDioxideGas, OxygenGas },
            1);
        catalog.includeSynthesisStep(LargeChemicalReactor, SulfurDioxideGas, new Object[] { SulfurDust, OxygenGas }, 3);

        // Resin input branches: diamino mixture -> diisocyanate; polyol, silicone oil and catalyst synthesis.
        catalog.includeSynthesisStep(
            LargeChemicalReactor,
            DiphenylmethaneDiisocyanateMixture,
            new Object[] { DiaminodiphenylmethaneMixture, Phosgene },
            1);
        catalog.includeSynthesisStep(
            LargeChemicalReactor,
            DiaminodiphenylmethaneMixture,
            new Object[] { Formaldehyde, Aniline, HydrochloricAcid },
            1);
        catalog
            .includeSynthesisStep(LargeChemicalReactor, Phosgene, new Object[] { CarbonMonoxideGas, ChlorineGas }, 2);
        catalog.includeSynthesisStep(
            LargeChemicalReactor,
            EthyleneOxideGas,
            new Object[] { EthyleneGas, OxygenGas, SilverDust, AluminiumOxideDust },
            2);
        catalog.includeSynthesisStep(
            LargeChemicalReactor,
            Dimethyldichlorosilane,
            new Object[] { SiliconDust, ChloromethaneGas },
            1);
        catalog.includeSynthesisStep(LargeChemicalReactor, AcetaldehydeGas, new Object[] { EthyleneGas, OxygenGas }, 5);
        catalog.includeSynthesisStep(
            LargeChemicalReactor,
            PropionicAcid,
            new Object[] { EthyleneGas, CarbonMonoxideGas, NickelTetracarbonyl, Water },
            1);
        catalog.includeSynthesisStep(
            LargeChemicalReactor,
            IronIIIChloride,
            new Object[] { IronDust, HydrochloricAcid },
            -1);

        // Final reagent boundaries and native dilute-acid recovery; do not discard other coproducts.
        catalog.includeSynthesisPath(
            QuicklimeDust,
            SodiumHydroxideDust,
            AceticAcid,
            AmmoniaGas,
            NickelTetracarbonyl,
            MethaneGas,
            Methanol,
            CarbonMonoxideGas,
            CarbonDioxideGas);
        catalog.includeDecompositionPath(SodiumMethoxideDust);
        catalog.includeSynthesisStep(
            LargeChemicalReactor,
            NitrogenDioxideGas,
            new Object[] { NitrogenMonoxideGas, OxygenGas },
            1);
        catalog
            .includeSynthesisStep(LargeChemicalReactor, NitrogenMonoxideGas, new Object[] { AmmoniaGas, OxygenGas }, 1);
        catalog.includeSynthesisStep(
            LargeChemicalReactor,
            ChloromethaneGas,
            new Object[] { Methanol, HydrochloricAcid },
            2);
        catalog.includeDecompositionStep(DistillationTower, DilutedHydrochloricAcid, HydrochloricAcid, -1);
        catalog.registerDeferredReagents(
            Nitrobenzene,
            AceticAcid,
            Methanol,
            SodiumHydroxideDust,
            CarbonMonoxideGas,
            CarbonDioxideGas,
            SulfurDioxideGas);
    }
}
