package com.xyp.gtneverreset.common.recipe.gtneverreset.orbital;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeCatalog.StepRef;

import bartworks.API.recipe.BartWorksRecipeMaps;
import bartworks.system.material.Werkstoff;
import bartworks.system.material.WerkstoffLoader;
import cpw.mods.fml.common.registry.GameRegistry;
import goodgenerator.api.recipe.GoodGeneratorRecipeMaps;
import goodgenerator.items.GGMaterial;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.Mods;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTModHandler;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTUtility;
import gregtech.api.util.GTUtility.ItemId;
import gtPlusPlus.core.fluids.GTPPFluids;
import gtPlusPlus.core.material.MaterialMisc;
import gtPlusPlus.core.material.MaterialsElements;
import gtPlusPlus.xmod.gregtech.api.enums.GregtechItemList;
import gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.production.chemplant.MTEChemicalPlant;
import gtnhlanth.api.recipe.LanthanidesRecipeMaps;
import gtnhlanth.common.register.BotWerkstoffMaterialPool;
import gtnhlanth.common.register.WerkstoffMaterialPool;
import kubatech.loaders.DEFCRecipes;
import tectech.recipe.TecTechRecipeMaps;

/**
 * Shared recipe resources. Access after material and fluid registration (recipe loading at load-complete).
 * Elemental forms follow atomic-number order; compounds and mixtures are added only when used.
 * Chemical names are written in full. Undefined sludge/solution compositions retain their source names.
 * IDs are read-only templates; obtain an ItemStack copy before modifying its NBT.
 */
public final class OrbitalRecipeResources {

    public static final int PLATINUM_LEAVES_PER_POWDER = 4;
    private static final Map<ItemId, ItemId> UNIFIED_DUSTS = new HashMap<>();
    private static final List<ItemStack> FRUIT_INPUTS = GTOreDictUnificator.getOresImmutable("listAllfruit");

    /** May be used before material registration without initializing the material IDs in the outer class. */
    public static final class RecipePools {

        public static final RecipeMap<?> BlastFurnace = RecipeMaps.blastFurnaceRecipes;
        public static final RecipeMap<?> ArcFurnace = RecipeMaps.arcFurnaceRecipes;
        public static final RecipeMap<?> LargeChemicalReactor = RecipeMaps.multiblockChemicalReactorRecipes;
        public static final RecipeMap<?> Sifter = RecipeMaps.sifterRecipes;
        public static final RecipeMap<?> DistillationTower = RecipeMaps.distillationTowerRecipes;
        public static final RecipeMap<?> Distillery = RecipeMaps.distilleryRecipes;
        public static final RecipeMap<?> Brewery = RecipeMaps.brewingRecipes;
        public static final RecipeMap<?> Fermenter = RecipeMaps.fermentingRecipes;
        public static final RecipeMap<?> MixerNonCell = RecipeMaps.mixerNonCellRecipes;
        public static final RecipeMap<?> ElectrolyzerNonCell = RecipeMaps.electrolyzerNonCellRecipes;
        public static final RecipeMap<?> CentrifugeNonCell = RecipeMaps.centrifugeNonCellRecipes;
        public static final RecipeMap<?> FluidHeater = RecipeMaps.fluidHeaterRecipes;
        public static final RecipeMap<?> FluidSolidifier = RecipeMaps.fluidSolidifierRecipes;
        public static final RecipeMap<?> FluidExtractor = RecipeMaps.fluidExtractionRecipes;
        public static final RecipeMap<?> Bender = RecipeMaps.benderRecipes;
        public static final RecipeMap<?> Compressor = RecipeMaps.compressorRecipes;
        public static final RecipeMap<?> Cutter = RecipeMaps.cutterRecipes;
        public static final RecipeMap<?> Furnace = RecipeMaps.furnaceRecipes;
        public static final RecipeMap<?> Macerator = RecipeMaps.maceratorRecipes;
        public static final RecipeMap<?> ForgeHammer = RecipeMaps.hammerRecipes;
        public static final RecipeMap<?> ChemicalBath = RecipeMaps.chemicalBathRecipes;
        public static final RecipeMap<?> ChemicalDehydratorNonCell = RecipeMaps.chemicalDehydratorNonCellRecipes;
        public static final RecipeMap<?> VacuumFreezer = RecipeMaps.vacuumFreezerRecipes;
        public static final RecipeMap<?> OilCracker = RecipeMaps.crackingRecipes;
        public static final RecipeMap<?> VacuumFurnace = RecipeMaps.vacuumFurnaceRecipes;
        public static final RecipeMap<?> FlotationCell = RecipeMaps.flotationCellRecipes;
        public static final RecipeMap<?> Milling = RecipeMaps.millingRecipes;
        public static final RecipeMap<?> Digester = LanthanidesRecipeMaps.digesterRecipes;
        public static final RecipeMap<?> DissolutionTank = LanthanidesRecipeMaps.dissolutionTankRecipes;
        public static final RecipeMap<?> ChemicalPlant = RecipeMaps.chemicalPlantRecipes;
        public static final RecipeMap<?> LaserEngraver = RecipeMaps.laserEngraverRecipes;
        public static final RecipeMap<?> AlloyBlastSmelter = RecipeMaps.alloyBlastSmelterRecipes;
        public static final RecipeMap<?> ElectromagneticSeparator = RecipeMaps.electroMagneticSeparatorRecipes;
        public static final RecipeMap<?> ThermalCentrifuge = RecipeMaps.thermalCentrifugeRecipes;
        public static final RecipeMap<?> Autoclave = RecipeMaps.autoclaveRecipes;
        public static final RecipeMap<?> NeutronActivator = GoodGeneratorRecipeMaps.neutronActivatorRecipes;
        public static final RecipeMap<?> BacterialVat = BartWorksRecipeMaps.bacterialVatRecipes;
        public static final RecipeMap<?> Extractor = RecipeMaps.extractorRecipes;
        public static final RecipeMap<?> ElectricImplosionCompressor = BartWorksRecipeMaps.electricImplosionCompressorRecipes;
        public static final RecipeMap<?> Assembler = RecipeMaps.assemblerRecipes;
        public static final RecipeMap<?> IndustrialCokeOven = RecipeMaps.industrialCokeOvenRecipes;
        public static final RecipeMap<?> QuantumForceTransformer = RecipeMaps.quantumForceTransformerRecipes;
        public static final RecipeMap<?> FusionCrafting = DEFCRecipes.fusionCraftingRecipes;
        public static final RecipeMap<?> Fusion = RecipeMaps.fusionRecipes;
        public static final RecipeMap<?> GodforgePlasma = TecTechRecipeMaps.godforgePlasmaRecipes;
    }

    // Elemental full dusts, ordered by atomic number. Initializers also register native dust aliases.
    public static final ItemId LithiumDust = dust(Materials.Lithium);
    public static final ItemId BerylliumDust = dust(Materials.Beryllium);
    public static final ItemId BoronDust = dust(Materials.Boron);
    public static final ItemId CarbonDust = dust(Materials.Carbon);
    public static final ItemId SodiumDust = dust(Materials.Sodium);
    public static final ItemId MagnesiumDust = dust(Materials.Magnesium);
    public static final ItemId AluminiumDust = dust(Materials.Aluminium);
    public static final ItemId SiliconDust = dust(Materials.Silicon);
    public static final ItemId PhosphorusDust = dust(Materials.Phosphorus);
    public static final ItemId SulfurDust = dust(Materials.Sulfur);
    public static final ItemId PotassiumDust = dust(Materials.Potassium);
    public static final ItemId CalciumDust = dust(Materials.Calcium);
    public static final ItemId ScandiumDust = dust(Materials.Scandium);
    public static final ItemId TitaniumDust = dust(Materials.Titanium);
    public static final ItemId VanadiumDust = dust(Materials.Vanadium);
    public static final ItemId ChromiumDust = dust(Materials.Chrome);
    public static final ItemId ManganeseDust = dust(Materials.Manganese);
    public static final ItemId IronDust = dust(Materials.Iron);
    public static final ItemId CobaltDust = dust(Materials.Cobalt);
    public static final ItemId NickelDust = dust(Materials.Nickel);
    public static final ItemId CopperDust = dust(Materials.Copper);
    public static final ItemId ZincDust = dust(Materials.Zinc);
    public static final ItemId GalliumDust = dust(Materials.Gallium);
    public static final ItemId GermaniumDust = dust(MaterialsElements.getInstance().GERMANIUM.getDust(1));
    public static final ItemId ArsenicDust = dust(Materials.Arsenic);
    public static final ItemId SeleniumDust = dust(MaterialsElements.getInstance().SELENIUM.getDust(1));
    public static final ItemId RubidiumDust = dust(Materials.Rubidium);
    public static final ItemId StrontiumDust = dust(Materials.Strontium);
    public static final ItemId YttriumDust = dust(Materials.Yttrium);
    public static final ItemId ZirconiumDust = dust(WerkstoffLoader.Zirconium);
    public static final ItemId NiobiumDust = dust(Materials.Niobium);
    public static final ItemId MolybdenumDust = dust(Materials.Molybdenum);
    public static final ItemId TechnetiumDust = dust(MaterialsElements.getInstance().TECHNETIUM.getDust(1));
    public static final ItemId RutheniumDust = dust(WerkstoffLoader.Ruthenium);
    public static final ItemId RhodiumDust = dust(WerkstoffLoader.Rhodium);
    public static final ItemId PalladiumDust = dust(Materials.Palladium);
    public static final ItemId SilverDust = dust(Materials.Silver);
    public static final ItemId CadmiumDust = dust(Materials.Cadmium);
    public static final ItemId IndiumDust = dust(Materials.Indium);
    public static final ItemId TinDust = dust(Materials.Tin);
    public static final ItemId AntimonyDust = dust(Materials.Antimony);
    public static final ItemId TelluriumDust = dust(Materials.Tellurium);
    public static final ItemId IodineDust = dust(MaterialsElements.getInstance().IODINE.getDust(1));
    public static final ItemId CaesiumDust = dust(Materials.Caesium);
    public static final ItemId BariumDust = dust(Materials.Barium);
    public static final ItemId LanthanumDust = dust(Materials.Lanthanum);
    public static final ItemId CeriumDust = dust(Materials.Cerium);
    public static final ItemId PraseodymiumDust = dust(Materials.Praseodymium);
    public static final ItemId NeodymiumDust = dust(Materials.Neodymium);
    public static final ItemId PromethiumDust = dust(Materials.Promethium);
    public static final ItemId SamariumDust = dust(Materials.Samarium);
    public static final ItemId EuropiumDust = dust(Materials.Europium);
    public static final ItemId GadoliniumDust = dust(Materials.Gadolinium);
    public static final ItemId TerbiumDust = dust(Materials.Terbium);
    public static final ItemId DysprosiumDust = dust(Materials.Dysprosium);
    public static final ItemId HolmiumDust = dust(Materials.Holmium);
    public static final ItemId ErbiumDust = dust(Materials.Erbium);
    public static final ItemId ThuliumDust = dust(Materials.Thulium);
    public static final ItemId YtterbiumDust = dust(Materials.Ytterbium);
    public static final ItemId LutetiumDust = dust(Materials.Lutetium);
    public static final ItemId HafniumDust = dust(WerkstoffMaterialPool.Hafnium);
    public static final ItemId TantalumDust = dust(Materials.Tantalum);
    public static final ItemId TungstenDust = dust(Materials.Tungsten);
    public static final ItemId RheniumDust = dust(MaterialsElements.getInstance().RHENIUM.getDust(1));
    public static final ItemId OsmiumDust = dust(Materials.Osmium);
    public static final ItemId IridiumDust = dust(Materials.Iridium);
    public static final ItemId PlatinumDust = dust(Materials.Platinum);
    public static final ItemId GoldDust = dust(Materials.Gold);
    public static final ItemId ThalliumDust = dust(MaterialsElements.getInstance().THALLIUM.getDust(1));
    public static final ItemId LeadDust = dust(Materials.Lead);
    public static final ItemId BismuthDust = dust(Materials.Bismuth);
    public static final ItemId PoloniumDust = dust(MaterialsElements.getInstance().POLONIUM.getDust(1));
    public static final ItemId FranciumDust = dust(Materials.Francium);
    public static final ItemId RadiumDust = dust(MaterialsElements.getInstance().RADIUM.getDust(1));
    public static final ItemId ThoriumDust = dust(Materials.Thorium);
    public static final ItemId ProtactiniumDust = dust(MaterialsElements.getInstance().PROTACTINIUM.getDust(1));
    public static final ItemId UraniumDust = dust(Materials.Uranium);
    public static final ItemId NeptuniumDust = dust(MaterialsElements.getInstance().NEPTUNIUM.getDust(1));
    public static final ItemId PlutoniumDust = dust(Materials.Plutonium);
    public static final ItemId AmericiumDust = dust(Materials.Americium);
    public static final ItemId CuriumDust = dust(MaterialsElements.getInstance().CURIUM.getDust(1));
    public static final ItemId CaliforniumDust = dust(WerkstoffLoader.Californium);
    public static final ItemId FermiumDust = dust(MaterialsElements.getInstance().FERMIUM.getDust(1));
    public static final ItemId FleroviumDust = dust(Materials.Flerovium);

    // Fictional elemental full dusts used by the naquadah processing family.
    public static final ItemId NaquadahDust = dust(Materials.Naquadah);
    public static final ItemId EnrichedNaquadahDust = dust(Materials.NaquadahEnriched);
    public static final ItemId NaquadriaDust = dust(Materials.Naquadria);
    public static final ItemId TriniumDust = dust(Materials.Trinium);
    public static final ItemId AdamantiumDust = dust(Materials.Adamantium);

    // Elemental ingots currently used by recipes.
    public static final ItemId PotassiumIngot = ItemId.create(Materials.Potassium.getIngots(1));
    public static final ItemId StrontiumIngot = ItemId.create(Materials.Strontium.getIngots(1));
    public static final ItemId TitaniumIngot = ItemId.create(Materials.Titanium.getIngots(1));
    public static final ItemId HotTitaniumIngot = ItemId
        .create(GTOreDictUnificator.get(OrePrefixes.ingotHot, Materials.Titanium, 1));
    public static final ItemId EnrichedNaquadahIngot = ItemId.create(Materials.NaquadahEnriched.getIngots(1));
    public static final ItemId HotEnrichedNaquadahIngot = ItemId
        .create(GTOreDictUnificator.get(OrePrefixes.ingotHot, Materials.NaquadahEnriched, 1));
    public static final ItemId NaquadriaIngot = ItemId.create(Materials.Naquadria.getIngots(1));
    public static final ItemId HotNaquadriaIngot = ItemId
        .create(GTOreDictUnificator.get(OrePrefixes.ingotHot, Materials.Naquadria, 1));
    public static final ItemId HafniumIngot = ItemId.create(WerkstoffMaterialPool.Hafnium.get(OrePrefixes.ingot, 1));
    public static final ItemId HotHafniumIngot = ItemId
        .create(WerkstoffMaterialPool.Hafnium.get(OrePrefixes.ingotHot, 1));
    public static final ItemId ZirconiumIngot = ItemId.create(WerkstoffLoader.Zirconium.get(OrePrefixes.ingot, 1));
    public static final ItemId HotZirconiumIngot = ItemId
        .create(WerkstoffLoader.Zirconium.get(OrePrefixes.ingotHot, 1));

    // Alloy ingots used by the crystalline-alloy input path.
    public static final ItemId CrystallineAlloyIngot = ItemId.create(Materials.CrystallineAlloy.getIngots(1));
    public static final ItemId HotCrystallineAlloyIngot = ItemId
        .create(GTOreDictUnificator.get(OrePrefixes.ingotHot, Materials.CrystallineAlloy, 1));
    public static final ItemId PulsatingIronIngot = ItemId.create(Materials.PulsatingIron.getIngots(1));

    // Elemental isotope full dusts.
    public static final ItemId Lithium7Dust = dust(MaterialsElements.getInstance().LITHIUM7.getDust(1));
    public static final ItemId Uranium232Dust = dust(MaterialsElements.getInstance().URANIUM232.getDust(1));
    public static final ItemId Uranium233Dust = dust(MaterialsElements.getInstance().URANIUM233.getDust(1));
    public static final ItemId Uranium235Dust = dust(Materials.Uranium235);
    public static final ItemId Plutonium238Dust = dust(MaterialsElements.getInstance().PLUTONIUM238.getDust(1));
    public static final ItemId Plutonium241Dust = dust(Materials.Plutonium241);

    // Compound full dusts currently used by recipes.
    public static final ItemId AdamantiumOxideDust = dust(GGMaterial.adamantine);
    public static final ItemId CalciumChlorideDust = dust(WerkstoffLoader.CalciumChloride);
    public static final ItemId CalciumCarbonateDust = dust(GregtechItemList.CalciumCarbonateDust.get(1));
    public static final ItemId CalciumHydrideDust = dust(Materials.Calciumhydride);
    public static final ItemId CalciumDisilicideDust = dust(Materials.CalciumDisilicide);
    public static final ItemId IridiumChlorideDust = dust(WerkstoffLoader.IridiumChloride);
    public static final ItemId IridiumDioxideDust = dust(WerkstoffLoader.IridiumDioxide);
    public static final ItemId PotassiumDichromateDust = dust(Materials.Potassiumdichromate);
    public static final ItemId PotassiumDisulfateDust = dust(WerkstoffLoader.PotassiumDisulfate);
    public static final ItemId PotassiumHydroxideDust = dust(Materials.PotassiumHydroxide);
    public static final ItemId PotassiumNitrateDust = dust(Materials.Saltpeter);
    public static final ItemId RhodiumNitrateDust = dust(WerkstoffLoader.RHNitrate);
    public static final ItemId RhodiumIIIChlorideDust = dust(Materials.RhodiumChloride);
    public static final ItemId RutheniumTetroxideDust = dust(WerkstoffLoader.RutheniumTetroxide);
    public static final ItemId SiliconDioxideDust = dust(Materials.SiliconDioxide);
    public static final ItemId SodiumChlorideDust = dust(Materials.Salt);
    public static final ItemId SodiumHydrideDust = dust(Materials.SodiumHydride);
    public static final ItemId SodiumBorohydrideDust = dust(Materials.SodiumBorohydride);
    public static final ItemId SodiumMethoxideDust = dust(Materials.SodiumMethoxide);
    public static final ItemId SodiumHydroxideDust = dust(Materials.SodiumHydroxide);
    public static final ItemId SodiumAluminateDust = dust(Materials.SodiumAluminate);
    public static final ItemId AluminiumHydroxideDust = dust(Materials.Aluminiumhydroxide);
    public static final ItemId SodiumNitrateDust = dust(WerkstoffLoader.SodiumNitrate);
    public static final ItemId SodiumRuthenateDust = dust(WerkstoffLoader.SodiumRuthenate);
    public static final ItemId SodiumSulfateDust = dust(WerkstoffLoader.Sodiumsulfate);
    public static final ItemId ZincSulfateDust = dust(WerkstoffLoader.ZincSulfate);
    public static final ItemId AmmoniumNitrateDust = dust(BotWerkstoffMaterialPool.AmmoniumNitrate);
    public static final ItemId RedZirconDust = dust(WerkstoffLoader.RedZircon);
    public static final ItemId ThoriumDioxideDust = dust(WerkstoffLoader.Thorianit);
    public static final ItemId HafniumDioxideDust = dust(WerkstoffMaterialPool.Hafnia);
    public static final ItemId ZirconiumDioxideDust = dust(WerkstoffMaterialPool.Zirconia);
    public static final ItemId HafniumTetrachlorideDust = dust(WerkstoffMaterialPool.HafniumTetrachloride);
    public static final ItemId ZirconiumTetrachlorideDust = dust(WerkstoffMaterialPool.ZirconiumTetrachloride);
    public static final ItemId HafniumIodideDust = dust(WerkstoffMaterialPool.HafniumIodide);
    public static final ItemId MagnesiumChlorideDust = dust(Materials.Magnesiumchloride);
    public static final ItemId LithiumTungstateDust = dust(Materials.Tungstate);
    public static final ItemId ManganeseTungstateDust = dust(WerkstoffLoader.Huebnerit);
    public static final ItemId IronTungstateDust = dust(WerkstoffLoader.Ferberite);
    public static final ItemId CalciumTungstateDust = dust(Materials.Scheelite);
    public static final ItemId TungsticAcidDust = dust(BotWerkstoffMaterialPool.TungsticAcid);
    public static final ItemId TungstenTrioxideDust = dust(BotWerkstoffMaterialPool.TungstenTrioxide);
    public static final ItemId RutileDust = dust(Materials.Rutile);
    public static final ItemId SphaleriteDust = dust(Materials.Sphalerite);
    public static final ItemId GalenaDust = dust(Materials.Galena);
    public static final ItemId CalciteDust = dust(Materials.Calcite);
    public static final ItemId SodiumCarbonateDust = dust(Materials.SodiumCarbonate);
    public static final ItemId HafniumZirconiumOxideBlendDust = dust(WerkstoffMaterialPool.HafniaZirconiaBlend);
    public static final ItemId LowPurityHafniumDust = dust(WerkstoffMaterialPool.LowPurityHafnium);
    public static final ItemId OrangeMetalCatalyst = ItemId.create(GregtechItemList.OrangeMetalCatalyst.get(1));
    public static final ItemId SugarDust = dust(Materials.Sugar);
    public static final ItemId VanadiumPentoxideDust = dust(GGMaterial.vanadiumPentoxide);
    public static final ItemId CeriumDioxideDust = dust(WerkstoffMaterialPool.CeriumDioxide);
    public static final ItemId CeriumChlorideDust = dust(WerkstoffMaterialPool.CeriumChloride);
    public static final ItemId CeriumOxalateDust = dust(WerkstoffMaterialPool.CeriumOxalate);
    public static final ItemId CeriumIIIOxideDust = dust(WerkstoffMaterialPool.CeriumIIIOxide);
    public static final ItemId EuropiumIIIOxideDust = dust(WerkstoffMaterialPool.EuropiumIIIOxide);
    public static final ItemId EuropiumOxideDust = dust(WerkstoffMaterialPool.EuropiumOxide);
    public static final ItemId LanthanumChlorideDust = dust(WerkstoffMaterialPool.LanthanumChloride);
    public static final ItemId NeodymiumOxideDust = dust(WerkstoffMaterialPool.NeodymiumOxide);
    public static final ItemId TerbiumNitrateDust = dust(WerkstoffMaterialPool.TerbiumNitrate);
    public static final ItemId StrontiumHydroxideDust = dust(MaterialMisc.STRONTIUM_HYDROXIDE.getDust(1));
    public static final ItemId TitaniumTrifluorideDust = dust(GGMaterial.titaniumTrifluoride);
    public static final ItemId NaquadahDioxideDust = dust(GGMaterial.naquadahine);
    public static final ItemId EnrichedNaquadahSulfateDust = dust(GGMaterial.enrichedNaquadahSulphate);
    public static final ItemId NaquadriaSulfateDust = dust(GGMaterial.naquadriaSulphate);
    public static final ItemId MagnesiumSulfateDust = dust(GGMaterial.magnesiumSulphate);
    public static final ItemId TriniumSulfateDust = dust(GGMaterial.triniumSulphate);
    public static final ItemId GalliumHydroxideDust = dust(GGMaterial.galliumHydroxide);
    public static final ItemId IndiumPhosphateDust = dust(GGMaterial.indiumPhosphate);
    public static final ItemId SodiumOxideDust = dust(Materials.SodiumOxide);
    public static final ItemId QuicklimeDust = dust(Materials.Quicklime);
    public static final ItemId BariumSulfateDust = dust(Materials.Barite);
    public static final ItemId TricalciumPhosphateDust = dust(Materials.TricalciumPhosphate);
    public static final ItemId PhosphateDust = dust(Materials.Phosphate);
    public static final ItemId CalciumFluorideDust = dust(WerkstoffMaterialPool.CalciumFluoride);
    public static final ItemId FluorsparDust = dust(WerkstoffLoader.Fluorspar);
    public static final ItemId BoraxDust = dust(Materials.Borax);
    public static final ItemId TriphenylphosphineDust = dust(Materials.Triphenylphosphene);

    // Purification reagents and reusable optical tools.
    public static final ItemId PreActivatedCarbonDust = dust(Materials.PreActivatedCarbon);
    public static final ItemId DirtyActivatedCarbonDust = dust(Materials.DirtyActivatedCarbon);
    public static final ItemId ActivatedCarbonDust = dust(Materials.ActivatedCarbon);
    public static final ItemId ActivatedCarbonFilterMesh = ItemId.create(ItemList.ActivatedCarbonFilterMesh.get(1));
    public static final ItemId ZincFoil = ItemId.create(GTOreDictUnificator.get(OrePrefixes.foil, Materials.Zinc, 1));
    public static final ItemId ZincIngot = ItemId.create(GTOreDictUnificator.get(OrePrefixes.ingot, Materials.Zinc, 1));
    public static final ItemId BlueTopazLens = ItemId
        .create(GTOreDictUnificator.get(OrePrefixes.lens, Materials.BlueTopaz, 1));
    public static final ItemId LapisDust = dust(Materials.Lapis);
    public static final ItemId CallistoIceDust = dust(Materials.CallistoIce);
    public static final ItemId LedoxDust = dust(Materials.Ledox);

    // Biological feedstocks, polymer intermediates and non-consumed tools.
    public static final ItemId RawMeatDust = dust(Materials.MeatRaw);
    public static final ItemId BoneDust = dust(Materials.Bone);
    public static final ItemId OsmiridiumDust = dust(Materials.Osmiridium);
    public static final ItemId MysteriousCrystalDust = dust(Materials.MysteriousCrystal);
    public static final ItemId TritaniumDust = dust(Materials.Tritanium);
    public static final ItemId CosmicNeutroniumDust = dust(Materials.CosmicNeutronium);
    public static final ItemId MytrylDust = dust(Materials.Mytryl);
    public static final ItemId RubyDust = dust(Materials.Ruby);
    public static final ItemId AshDust = dust(Materials.Ash);
    public static final ItemId EnergiumDust = ItemId.create(ItemList.IC2_Energium_Dust.get(1));
    public static final ItemId StemCells = ItemId.create(ItemList.Circuit_Chip_Stemcell.get(1));
    public static final ItemId BioCells = ItemId.create(ItemList.Circuit_Chip_Biocell.get(1));
    public static final ItemId Agar = modItem(Mods.NewHorizonsCoreMod, "GTNHBioItems", 2);
    public static final ItemId UnknownCrystal = modItem(Mods.GalaxySpace, "item.UnknowCrystal", 0);
    public static final ItemId TauCetiESeaweed = modItem(Mods.GalaxySpace, "tcetiedandelions", 0);
    public static final ItemId TauCetiESeaweedExtract = modItem(Mods.NewHorizonsCoreMod, "TCetiESeaweedExtract", 0);
    public static final ItemId PamSeaweed = modItem(Mods.PamsHarvestCraft, "seaweedItem", 0);
    public static final ItemId KevlarPlate = ItemId.create(Materials.Kevlar.getPlates(1));
    public static final ItemId KevlarFiber = ItemId.create(ItemList.KevlarFiber.get(1));
    public static final ItemId WovenKevlar = ItemId.create(ItemList.WovenKevlar.get(1));
    public static final ItemId GoldenBrownCelluloseFiber = ItemId
        .create(GregtechItemList.GoldenBrownCelluloseFiber.get(1));
    public static final ItemId RedCelluloseFiber = ItemId.create(GregtechItemList.RedCelluloseFiber.get(1));
    public static final ItemId GoldenBrownAlgaeBiomass = ItemId.create(GregtechItemList.GoldenBrownAlgaeBiomass.get(1));
    public static final ItemId RedAlgaeBiomass = ItemId.create(GregtechItemList.RedAlgaeBiomass.get(1));
    public static final ItemId FormaldehydeCatalyst = ItemId.create(GregtechItemList.FormaldehydeCatalyst.get(1));
    public static final ItemId KevlarCatalystDust = dust(Materials.KevlarCatalyst);
    public static final ItemId PentaerythritolDust = dust(Materials.Pentaerythritol);
    public static final ItemId DiphenylmethaneDiisocyanateDust = dust(Materials.DiphenylmethaneDiisocyanate);
    public static final ItemId ParaphenylenediamineDust = dust(Materials.ParaPhenylenediamine);
    public static final ItemId TerephthaloylChlorideDust = dust(Materials.TerephthaloylChloride);
    public static final ItemId OrganorhodiumCatalystDust = dust(Materials.OrganorhodiumCatalyst);
    public static final ItemId CopperIIOxideDust = dust(Materials.CupricOxide);
    public static final ItemId BismuthIIIOxideDust = dust(Materials.BismuthIIIOxide);
    public static final ItemId AluminiumOxideDust = dust(Materials.Aluminiumoxide);
    public static final ItemId ButynediolDust = dust(Materials.IIButinIIVdiol);
    public static final ItemId ActivatedRaneyNickelDust = dust(Materials.RaneyNickelActivated);
    public static final ItemId CalciumCarbideDust = dust(Materials.CalciumCarbide);
    public static final ItemId CobaltNaphthenateDust = dust(Materials.CobaltIINaphthenate);
    public static final ItemId CobaltHydroxideDust = dust(Materials.CobaltIIHydroxide);
    public static final ItemId CobaltNitrateDust = dust(Materials.CobaltIINitrate);
    public static final ItemId NickelAluminideIngot = ItemId.create(Materials.NickelAluminide.getIngots(1));
    public static final ItemId InfinityCatalystDust = dust(Materials.InfinityCatalyst);

    // Mixture full dusts currently used by recipes.
    public static final ItemId IlmeniteDust = dust(Materials.Ilmenite);
    public static final ItemId BauxiteDust = dust(Materials.Bauxite);
    public static final ItemId IlmeniteSlagDust = dust(Materials.IlmeniteSlag);
    public static final ItemId BauxiteSlagDust = dust(Materials.BauxiteSlag);

    // Source markers retain native crushed inputs; preprocessing replaces only these with full mineral dusts.
    public static final ItemId CrushedIlmenite = ItemId
        .create(GTOreDictUnificator.get(OrePrefixes.crushed, Materials.Ilmenite, 1));
    public static final ItemId CrushedBauxite = ItemId
        .create(GTOreDictUnificator.get(OrePrefixes.crushed, Materials.Bauxite, 1));
    public static final ItemId PurifiedSphalerite = ItemId
        .create(GTOreDictUnificator.get(OrePrefixes.crushedPurified, Materials.Sphalerite, 1));
    public static final ItemId PurifiedGalena = ItemId
        .create(GTOreDictUnificator.get(OrePrefixes.crushedPurified, Materials.Galena, 1));

    // Native crushed inputs and milled intermediates for indium flotation.
    public static final ItemId CrushedSphalerite = ItemId
        .create(GTOreDictUnificator.get(OrePrefixes.crushed, Materials.Sphalerite, 1));
    public static final ItemId CrushedChalcopyrite = ItemId
        .create(GTOreDictUnificator.get(OrePrefixes.crushed, Materials.Chalcopyrite, 1));
    public static final ItemId MilledSphalerite = ItemId
        .create(GTOreDictUnificator.get(OrePrefixes.milled, Materials.Sphalerite, 1));
    public static final ItemId MilledChalcopyrite = ItemId
        .create(GTOreDictUnificator.get(OrePrefixes.milled, Materials.Chalcopyrite, 1));
    public static final ItemId CrushedPineMaterials = ItemId.create(GregtechItemList.CrushedPineMaterials.get(1));

    public static final ItemId CrystallineAlloyDust = dust(Materials.CrystallineAlloy);
    public static final ItemId PulsatingIronDust = dust(Materials.PulsatingIron);
    public static final ItemId RedstoneAlloyDust = dust(Materials.RedstoneAlloy);
    public static final ItemId RedstoneDust = dust(Materials.Redstone);
    public static final ItemId CoalDust = dust(Materials.Coal);
    public static final ItemId EnderPearlDust = dust(Materials.EnderPearl);
    public static final ItemId EmeraldDust = dust(Materials.Emerald);
    public static final ItemId CrudeRhodiumMetalDust = dust(WerkstoffLoader.CrudeRhMetall);
    public static final ItemId IridiumMetalResidueDust = dust(WerkstoffLoader.IrLeachResidue);
    public static final ItemId LeachResidueDust = dust(WerkstoffLoader.LeachResidue);
    public static final ItemId MetallicSludgeResidueDust = dust(WerkstoffLoader.PGSDResidue2);
    public static final ItemId PalladiumMetallicPowder = dust(WerkstoffLoader.PDMetallicPowder);
    public static final ItemId PalladiumSaltDust = dust(WerkstoffLoader.PDSalt);
    public static final ItemId PlatinumMetallicPowder = dust(WerkstoffLoader.PTMetallicPowder);
    public static final ItemId PlatinumResidueDust = dust(WerkstoffLoader.PTResidue);
    public static final ItemId PlatinumSaltDust = dust(WerkstoffLoader.PTSaltCrude);
    public static final ItemId RarestMetalResidueDust = dust(WerkstoffLoader.IrOsLeachResidue);
    public static final ItemId RefinedPlatinumSaltDust = dust(WerkstoffLoader.PTSaltRefined);
    public static final ItemId ReprecipitatedPalladiumDust = dust(WerkstoffLoader.PDRawPowder);
    public static final ItemId ReprecipitatedPlatinumDust = dust(WerkstoffLoader.PTRawPowder);
    public static final ItemId ReprecipitatedRhodiumDust = dust(WerkstoffLoader.ReRh);
    public static final ItemId RhodiumFilterCakeDust = dust(WerkstoffLoader.RhFilterCake);
    public static final ItemId RhodiumSaltDust = dust(WerkstoffLoader.RHSalt);
    public static final ItemId SludgeResidueDust = dust(WerkstoffLoader.PGSDResidue);
    public static final ItemId MonaziteSulfateDust = dust(WerkstoffMaterialPool.MonaziteSulfate);
    public static final ItemId AcidicMonaziteDust = dust(WerkstoffMaterialPool.AcidicMonazitePowder);
    public static final ItemId MonaziteRareEarthFiltrateDust = dust(WerkstoffMaterialPool.MonaziteRareEarthFiltrate);
    public static final ItemId NeutralizedMonaziteRareEarthFiltrateDust = dust(
        WerkstoffMaterialPool.NeutralizedMonaziteRareEarthFiltrate);
    public static final ItemId MonaziteRareEarthHydroxideConcentrateDust = dust(
        WerkstoffMaterialPool.MonaziteRareEarthHydroxideConcentrate);
    public static final ItemId DriedMonaziteRareEarthConcentrateDust = dust(
        WerkstoffMaterialPool.DriedMonaziteRareEarthConcentrate);
    public static final ItemId CooledMonaziteRareEarthConcentrateDust = dust(
        WerkstoffMaterialPool.CooledMonaziteRareEarthConcentrate);
    public static final ItemId MonaziteRarerEarthSedimentDust = dust(WerkstoffMaterialPool.MonaziteRarerEarthSediment);
    public static final ItemId MonaziteHalogenicRareEarthMixtureDust = dust(
        WerkstoffMaterialPool.MonaziteHeterogenousHalogenicRareEarthMixture);
    public static final ItemId SaturatedMonaziteRareEarthMixtureDust = dust(
        WerkstoffMaterialPool.SaturatedMonaziteRareEarthMixture);
    public static final ItemId BastnasiteRareEarthOxideDust = dust(
        WerkstoffMaterialPool.BastnasiteRareEarthOxidePowder);
    public static final ItemId LeachedBastnasiteRareEarthOxidesDust = dust(
        WerkstoffMaterialPool.LeachedBastnasiteRareEarthOxides);
    public static final ItemId RoastedRareEarthOxidesDust = dust(WerkstoffMaterialPool.RoastedRareEarthOxides);
    public static final ItemId WetRareEarthOxidesDust = dust(WerkstoffMaterialPool.WetRareEarthOxides);
    public static final ItemId CeriumOxidizedRareEarthOxidesDust = dust(
        WerkstoffMaterialPool.CeriumOxidisedRareEarthOxides);
    public static final ItemId BastnasiteRarerEarthOxidesDust = dust(WerkstoffMaterialPool.BastnasiteRarerEarthOxides);
    public static final ItemId NeodymicRareEarthConcentrateDust = dust(
        WerkstoffMaterialPool.NeodymicRareEarthConcentrate);
    public static final ItemId SamaricRareEarthConcentrateDust = dust(
        WerkstoffMaterialPool.SamaricRareEarthConcentrate);
    public static final ItemId FluorinatedSamaricConcentrateDust = dust(
        WerkstoffMaterialPool.FluorinatedSamaricConcentrate);
    public static final ItemId SamariumTerbiumMixtureDust = dust(WerkstoffMaterialPool.SamariumTerbiumMixture);
    public static final ItemId NitratedSamariumTerbiumMixtureDust = dust(
        WerkstoffMaterialPool.NitratedSamariumTerbiumMixture);
    public static final ItemId SamaricResidueDust = dust(WerkstoffMaterialPool.SamaricResidue);
    public static final ItemId CeriumRichMixtureDust = dust(WerkstoffMaterialPool.CeriumRichMixture);
    public static final ItemId SamariumOreConcentrateDust = dust(WerkstoffMaterialPool.SamariumOreConcentrate);
    public static final ItemId DephosphatedSamariumConcentrateDust = dust(
        WerkstoffMaterialPool.DephosphatedSamariumConcentrate);
    public static final ItemId SamariumOxalateDust = dust(WerkstoffMaterialPool.SamariumOxalate);
    public static final ItemId SamariumChlorideDust = dust(WerkstoffMaterialPool.SamariumChloride);
    public static final ItemId SamariumChlorideSodiumChlorideBlendDust = dust(
        WerkstoffMaterialPool.SamariumChlorideSodiumChlorideBlend);
    public static final ItemId RarestEarthResidueDust = dust(WerkstoffMaterialPool.RarestEarthResidue);
    public static final ItemId ThoriumPhosphateCakeDust = dust(WerkstoffMaterialPool.ThoriumPhosphateCake);
    public static final ItemId ThoriumPhosphateConcentrateDust = dust(
        WerkstoffMaterialPool.ThoriumPhosphateConcentrate);
    public static final ItemId UraniumFiltrateDust = dust(WerkstoffMaterialPool.UraniumFiltrate);
    public static final ItemId NeutralizedUraniumFiltrateDust = dust(WerkstoffMaterialPool.NeutralizedUraniumFiltrate);
    public static final ItemId NaquadahOxideMixtureDust = dust(GGMaterial.naquadahEarth);
    public static final ItemId EnrichedNaquadahOxideMixtureDust = dust(GGMaterial.enrichedNaquadahEarth);
    public static final ItemId NaquadriaOxideMixtureDust = dust(GGMaterial.naquadriaEarth);
    public static final ItemId ConcentratedEnrichedNaquadahSludgeDust = dust(
        GGMaterial.concentratedEnrichedNaquadahSludge);
    public static final ItemId LowQualityNaquadriaPhosphateDust = dust(GGMaterial.lowQualityNaquadriaPhosphate);
    public static final ItemId LowQualityNaquadriaSulfateDust = dust(GGMaterial.lowQualityNaquadriaSulphate);
    public static final ItemId PrismaticNaquadahDust = dust(Materials.PrismaticNaquadah);

    // Physical entry markers and prismatic process intermediates.
    public static final ItemId Fruit = ItemId.create(new ItemStack(Items.apple));
    public static final ItemId BastnasiteDust = dust(Materials.Bastnasite);
    public static final ItemId MonaziteDust = dust(Materials.Monazite);
    public static final ItemId PrismarineShard = ItemId
        .create(GTOreDictUnificator.get(OrePrefixes.shard, Materials.Prismarine, 1));
    public static final ItemId PrismarinePrecipitate = ItemId.create(ItemList.Prismarine_Precipitate.get(1));
    public static final ItemId PrismaticCrystal = ItemId.create(ItemList.Prismatic_Crystal.get(1));
    public static final ItemId DiamondGem = ItemId
        .create(GTOreDictUnificator.get(OrePrefixes.gem, Materials.Diamond, 1));
    public static final ItemId EnderPearl = ItemId
        .create(GTOreDictUnificator.get(OrePrefixes.gem, Materials.EnderPearl, 1));
    public static final ItemId PulsatingCrystal = modItem(Mods.EnderIO, "itemMaterial", 5);
    public static final ItemId PulsatingCrystalDust = modItem(Mods.EnderIO, "itemMaterial", 14);

    // Advanced-material process items and optional singularity identities.
    public static final ItemId EnderQuantumComponent = modItem(Mods.SuperSolarPanels, "enderquantumcomponent", 0);
    public static final ItemId EnrichedSunnarium = modItem(Mods.AdvancedSolarPanel, "asp_crafting_items", 3);
    public static final ItemId IrradiantUranium = modItem(Mods.AdvancedSolarPanel, "asp_crafting_items", 2);
    public static final ItemId MagMatterRound = ItemId
        .create(GTOreDictUnificator.get(OrePrefixes.round, Materials.MagMatter, 1));
    public static final ItemId PhononicSeedCrystal = ItemId.create(ItemList.Phononic_Seed_Crystal.get(1));
    public static final ItemId RawCrystalChip = recipeItemId(ItemList.Circuit_Parts_RawCrystalChip.get(1));
    public static final ItemId RawCrystalParts = recipeItemId(ItemList.Circuit_Parts_RawCrystalParts.get(1));
    public static final ItemId CeriumLutetiumAluminiumOxygenBlendDust = dust(
        WerkstoffMaterialPool.CeriumDopedLutetiumAluminiumOxygenBlend);
    public static final ItemId CeriumLutetiumAluminiumGarnetDust = dust(
        WerkstoffMaterialPool.CeriumDopedLutetiumAluminiumGarnet);
    public static final ItemId CeriumLutetiumAluminiumGarnet = recipeItemId(
        WerkstoffMaterialPool.CeriumDopedLutetiumAluminiumGarnet.get(OrePrefixes.gem, 1));
    public static final ItemId FlawlessCeriumLutetiumAluminiumGarnet = recipeItemId(
        WerkstoffMaterialPool.CeriumDopedLutetiumAluminiumGarnet.get(OrePrefixes.gemFlawless, 1));
    public static final ItemId ExquisiteCeriumLutetiumAluminiumGarnet = recipeItemId(
        WerkstoffMaterialPool.CeriumDopedLutetiumAluminiumGarnet.get(OrePrefixes.gemExquisite, 1));
    public static final ItemId EternityDust = dust(Materials.Eternity);
    public static final ItemId EternalSingularity = modItem(Mods.EternalSingularity, "eternal_singularity", 0);
    public static final ItemId ChronicSingularity = modItem(Mods.EternalSingularity, "combined_singularity", 15);

    // Registered process items used by the netherite trunks and reagent branches.
    /** The netherite materials are only initialized if Et Futurum is installed. */
    public static final class Netherite {

        public static final ItemId AncientDebris = modItem(Mods.EtFuturumRequiem, "ancient_debris", 0);
        public static final ItemId NetheriteScrap = modItem(Mods.EtFuturumRequiem, "netherite_scrap", 0);
        public static final ItemId HotNetheriteScrap = ItemId.create(ItemList.Hot_Netherite_Scrap.get(1));
        public static final ItemId BrittleNetheriteScrap = ItemId.create(ItemList.Brittle_Netherite_Scrap.get(1));
        public static final ItemId NetheriteNanoparticles = ItemId.create(ItemList.Netherite_Nanoparticles.get(1));
        public static final ItemId IntenselyBondedNetheriteNanoparticles = ItemId
            .create(ItemList.Intensely_Bonded_Netherite_Nanoparticles.get(1));
        public static final ItemId HeavyHellishMud = ItemId.create(ItemList.Heavy_Hellish_Mud.get(1));
        public static final ItemId HellishMetalBlock = ItemId
            .create(GTOreDictUnificator.get(OrePrefixes.block, Materials.HellishMetal, 1));
        public static final ItemId KamiResource = modItem(Mods.ThaumicTinkerer, "kamiResource", 6);
        public static final ItemId RhodiumBlock = ItemId.create(MaterialsElements.getInstance().RHODIUM.getBlock(1));
        public static final ItemId Netherrack = ItemId.create(new ItemStack(Blocks.netherrack));
        public static final ItemId MilledNetherrack = ItemId
            .create(GTOreDictUnificator.get(OrePrefixes.milled, Materials.Netherrack, 1));
        public static final Fluid PoorNetherWaste = fluid(Materials.PoorNetherWaste.getFluid(1));
        public static final Fluid NetherAir = fluid(Materials.NetherAir.getFluid(1));
        public static final Fluid NetherSemiFluid = fluid(Materials.NetherSemiFluid.getFluid(1));
        public static final Fluid NefariousGas = fluid(Materials.NefariousGas.getFluid(1));
        public static final Fluid NefariousOil = fluid(Materials.NefariousOil.getFluid(1));
        public static final Fluid HellishMetalMolten = fluid(Materials.HellishMetal.getMolten(1));
        public static final Fluid NetherrackFlotationFroth = fluid(
            new FluidStack(GTPPFluids.NetherrackFlotationFroth, 1));
    }

    public static final ItemId AluminaMillingBall = ItemId.create(GregtechItemList.Milling_Ball_Alumina.get(1));

    public static ItemId resolvePlatinumLeafAlias() {
        return resolveCropsLeafAlias(12);
    }

    public static ItemId resolveCropsLeafAlias(int metadata) {
        return modItem(Mods.CropsNH, "materialLeaf", metadata);
    }

    public static ItemStack[] platinumInputAlternatives(ItemId platinumLeafAlias) {
        return platinumLeafAlias == null ? null
            : new ItemStack[] { PlatinumMetallicPowder.getItemStack(1),
                platinumLeafAlias.getItemStack(PLATINUM_LEAVES_PER_POWDER) };
    }

    // Elemental gases, liquids and melts, ordered by atomic number.
    public static final Fluid HydrogenGas = fluid(Materials.Hydrogen.getGas(1));
    public static final Fluid NitrogenGas = fluid(Materials.Nitrogen.getGas(1));
    public static final Fluid OxygenGas = fluid(Materials.Oxygen.getGas(1));
    public static final Fluid FluorineGas = fluid(Materials.Fluorine.getGas(1));
    public static final Fluid ChlorineGas = fluid(Materials.Chlorine.getGas(1));
    public static final Fluid PotassiumMolten = fluid(Materials.Potassium.getMolten(1));
    public static final Fluid StrontiumMolten = fluid(Materials.Strontium.getMolten(1));
    public static final Fluid XenonGas = fluid(WerkstoffLoader.Xenon.getFluidOrGas(1));
    public static final Fluid OganessonGas = fluid(WerkstoffLoader.Oganesson.getFluidOrGas(1));
    public static final Fluid EuropiumMolten = fluid(Materials.Europium.getMolten(1));
    public static final Fluid CeriumLutetiumAluminiumOxygenBlendMolten = fluid(
        WerkstoffMaterialPool.CeriumDopedLutetiumAluminiumOxygenBlend.getMolten(1));

    // Compound fluids currently used by recipes.
    public static final Fluid TitaniumTetrachloride = fluid(Materials.Titaniumtetrachloride.getFluid(1));
    public static final Fluid SodiumTungstate = fluid(BotWerkstoffMaterialPool.SodiumTungstate.getFluidOrGas(1));
    public static final Fluid IndiumConcentrate = fluid(new FluidStack(ItemList.sIndiumConcentrate, 1));
    public static final Fluid LeadZincSolution = fluid(new FluidStack(ItemList.sLeadZincSolution, 1));
    public static final Fluid NitricAcid = fluid(Materials.NitricAcid.getFluid(1));
    public static final Fluid HydrochloricAcid = fluid(Materials.HydrochloricAcid.getFluid(1));
    public static final Fluid AmmoniaGas = fluid(Materials.Ammonia.getGas(1));
    public static final Fluid Water = fluid(Materials.Water.getFluid(1));
    public static final Fluid Steam = fluid(Materials.Steam.getGas(1));
    public static final Fluid SuperheatedSteam = fluid(GTModHandler.getSuperHeatedSteam(1));
    public static final Fluid Grade2PurifiedWater = fluid(Materials.Grade2PurifiedWater.getFluid(1));
    public static final Fluid Air = fluid(Materials.Air.getGas(1));
    public static final Fluid OzoneGas = fluid(Materials.Ozone.getGas(1));
    public static final Fluid PolyAluminiumChloride = fluid(Materials.PolyAluminiumChloride.getFluid(1));
    public static final Fluid FlocculationWasteLiquid = fluid(Materials.FlocculationWasteLiquid.getFluid(1));
    public static final Fluid SuperCoolant = fluid(Materials.SuperCoolant.getFluid(1));
    public static final Fluid IC2Coolant = fluid(GTModHandler.getIC2Coolant(1));
    public static final Fluid CarbonMonoxideGas = fluid(Materials.CarbonMonoxide.getGas(1));
    public static final Fluid CarbonDioxideGas = fluid(Materials.CarbonDioxide.getGas(1));
    public static final Fluid MethaneGas = fluid(Materials.Methane.getGas(1));
    public static final Fluid Benzene = fluid(Materials.Benzene.getFluid(1));
    public static final Fluid Chlorobenzene = fluid(Materials.Chlorobenzene.getFluid(1));
    public static final Fluid PhosphorusTrichloride = fluid(Materials.PhosphorusTrichloride.getFluid(1));
    public static final Fluid TrimethylBorate = fluid(Materials.TrimethylBorate.getFluid(1));
    public static final Fluid BoricAcid = Objects.requireNonNull(FluidRegistry.getFluid("boricacid"), "boricacid");
    public static final Fluid Dimethylbenzene = fluid(Materials.Dimethylbenzene.getFluid(1));
    public static final Fluid SulfuricAcid = fluid(Materials.SulfuricAcid.getFluid(1));
    public static final Fluid DilutedSulfuricAcid = fluid(Materials.DilutedSulfuricAcid.getFluid(1));
    public static final Fluid Phenol = fluid(Materials.Phenol.getFluid(1));
    public static final Fluid EthyleneGas = fluid(Materials.Ethylene.getGas(1));
    public static final Fluid NitrogenDioxideGas = fluid(Materials.NitrogenDioxide.getGas(1));
    public static final Fluid NitrogenMonoxideGas = fluid(Materials.NitricOxide.getGas(1));
    public static final Fluid AmmoniumChlorideFluid = fluid(WerkstoffLoader.AmmoniumChloride.getFluidOrGas(1));
    public static final Fluid SodiumFormateFluid = fluid(WerkstoffLoader.Sodiumformate.getFluidOrGas(1));
    public static final Fluid FormicAcid = fluid(WerkstoffLoader.FormicAcid.getFluidOrGas(1));
    public static final Fluid CalciumChlorideFluid = fluid(WerkstoffLoader.CalciumChloride.getFluidOrGas(1));
    public static final Fluid RutheniumTetroxideFluid = fluid(WerkstoffLoader.RutheniumTetroxide.getFluidOrGas(1));
    public static final Fluid RhodiumSulfateGas = fluid(WerkstoffLoader.RHSulfate.getFluidOrGas(1));
    public static final Fluid PotassiumDisulfateMolten = fluid(WerkstoffLoader.PotassiumDisulfate.getMolten(1));
    public static final Fluid OxalicAcid = fluid(GGMaterial.oxalate.getFluidOrGas(1));
    public static final Fluid AmmoniumNitrateSolution = fluid(WerkstoffMaterialPool.AmmoniumNitrate.getFluidOrGas(1));
    public static final Fluid SodiumFluorosilicate = fluid(WerkstoffMaterialPool.SodiumFluorosilicate.getFluidOrGas(1));
    public static final Fluid CalciumFluorideFluid = fluid(WerkstoffMaterialPool.CalciumFluoride.getFluidOrGas(1));
    public static final Fluid Acetone = fluid(Materials.Acetone.getFluid(1));
    public static final Fluid AceticAcid = fluid(Materials.AceticAcid.getFluid(1));
    public static final Fluid ChloromethaneGas = fluid(Materials.Chloromethane.getGas(1));
    public static final Fluid HexafluorosilicicAcid = fluid(WerkstoffLoader.HexafluorosilicicAcid.getFluidOrGas(1));
    public static final Fluid HydratedAmmoniumNitrateSlurry = fluid(
        new FluidStack(GTPPFluids.HydratedAmmoniumNitrateSlurry, 1));
    public static final Fluid PhosphoricAcid = fluid(Materials.PhosphoricAcid.getFluid(1));
    public static final Fluid Nitrobenzene = fluid(new FluidStack(GTPPFluids.Nitrobenzene, 1));
    public static final Fluid HydrogenPeroxide = fluid(new FluidStack(GTPPFluids.HydrogenPeroxide, 1));
    public static final Fluid Ethylanthraquinone = fluid(new FluidStack(GTPPFluids.Ethylanthraquinone, 1));
    public static final Fluid Ethylanthrahydroquinone = fluid(new FluidStack(GTPPFluids.Ethylanthrahydroquinone, 1));
    public static final Fluid Anthracene = fluid(new FluidStack(GTPPFluids.Anthracene, 1));
    public static final Fluid DistilledWater = fluid(GTModHandler.getDistilledWater(1));
    public static final Fluid LiquidNitrogen = fluid(Materials.LiquidNitrogen.getFluid(1));
    public static final Fluid HafniumTetrachlorideSolution = fluid(
        WerkstoffMaterialPool.HafniumTetrachlorideSolution.getFluidOrGas(1));
    public static final Fluid ZirconiumTetrachlorideSolution = fluid(
        WerkstoffMaterialPool.ZirconiumTetrachlorideSolution.getFluidOrGas(1));

    // Biological media and polymer-processing fluids used by the registered chains.
    public static final Fluid Xenoxene = fluid(Materials.Xenoxene.getFluid(1));
    public static final Fluid RawRadox = fluid(Materials.RadoxRaw.getFluid(1));
    public static final Fluid DilutedXenoxene = fluid(Materials.XenoxeneDiluted.getFluid(1));
    public static final Fluid SuperHeavyRadox = fluid(Materials.RadoxSuperHeavy.getFluid(1));
    public static final Fluid HeavyRadox = fluid(Materials.RadoxHeavy.getFluid(1));
    public static final Fluid LightRadox = fluid(Materials.RadoxLight.getGas(1));
    public static final Fluid SuperLightRadox = fluid(Materials.RadoxSuperLight.getGas(1));
    public static final Fluid CrackedRadox = fluid(Materials.RadoxCracked.getGas(1));
    public static final Fluid RadoxGas = fluid(Materials.RadoxGas.getGas(1));
    public static final Fluid RadoxPolymerMolten = fluid(Materials.RadoxPolymer.getMolten(1));
    public static final Fluid GrowthMediumRaw = fluid(Materials.GrowthMediumRaw.getFluid(1));
    public static final Fluid GrowthMediumSterilized = fluid(Materials.GrowthMediumSterilized.getFluid(1));
    public static final Fluid BioMediumRaw = fluid(Materials.BioMediumRaw.getFluid(1));
    public static final Fluid BioMediumSterilized = fluid(Materials.BioMediumSterilized.getFluid(1));
    public static final Fluid EnrichedBacterialSludge = fluid(Materials.EnrichedBacterialSludge.getFluid(1));
    public static final Fluid FermentedBacterialSludge = fluid(Materials.FermentedBacterialSludge.getFluid(1));
    public static final Fluid HydrogenSulfideGas = fluid(Materials.HydricSulfide.getGas(1));
    public static final Fluid LiquidCrystalKevlar = fluid(Materials.LiquidCrystalKevlar.getFluid(1));
    public static final Fluid PolyurethaneResin = fluid(Materials.PolyurethaneResin.getFluid(1));
    public static final Fluid Methanol = fluid(Materials.Methanol.getFluid(1));
    public static final Fluid EthyleneOxideGas = fluid(Materials.EthyleneOxide.getGas(1));
    public static final Fluid EthyleneGlycol = fluid(Materials.Ethyleneglycol.getFluid(1));
    public static final Fluid SiliconeOil = fluid(Materials.SiliconOil.getFluid(1));
    public static final Fluid Dimethyldichlorosilane = fluid(Materials.Dimethyldichlorosilane.getFluid(1));
    public static final Fluid MethylamineGas = fluid(Materials.Methylamine.getGas(1));
    public static final Fluid GammaButyrolactone = fluid(Materials.GammaButyrolactone.getFluid(1));
    public static final Fluid AcetyleneGas = fluid(Materials.Acetylene.getGas(1));
    public static final Fluid Butyraldehyde = fluid(Materials.Butyraldehyde.getFluid(1));
    public static final Fluid Nitroaniline = fluid(Materials.IVNitroaniline.getFluid(1));
    public static final Fluid NitrationMixture = fluid(Materials.NitrationMixture.getFluid(1));
    public static final Fluid NMethylpyrrolidone = fluid(Materials.NMethylIIPyrrolidone.getFluid(1));
    public static final Fluid SulfurTrioxideGas = fluid(Materials.SulfurTrioxide.getGas(1));
    public static final Fluid SulfurDichloride = fluid(Materials.SulfurDichloride.getFluid(1));
    public static final Fluid ThionylChloride = fluid(Materials.ThionylChloride.getFluid(1));
    public static final Fluid DimethylTerephthalate = fluid(Materials.DimethylTerephthalate.getFluid(1));
    public static final Fluid TerephthalicAcid = fluid(Materials.TerephthalicAcid.getFluid(1));
    public static final Fluid Paraxylene = fluid(Materials.IVDimethylbenzene.getFluid(1));
    public static final Fluid NaphthenicAcid = fluid(Materials.NaphthenicAcid.getFluid(1));
    public static final Fluid DiphenylmethaneDiisocyanateMixture = fluid(
        Materials.DiphenylmethaneDiisocyanateMixture.getFluid(1));
    public static final Fluid DiaminodiphenylmethaneMixture = fluid(Materials.DiaminodiphenylmethanMixture.getFluid(1));
    public static final Fluid AcetaldehydeGas = fluid(Materials.Acetaldehyde.getGas(1));
    public static final Fluid NickelTetracarbonyl = fluid(Materials.NickelTetracarbonyl.getFluid(1));
    public static final Fluid IronIIIChloride = fluid(Materials.IronIIIChloride.getFluid(1));
    public static final Fluid SulfurDioxideGas = fluid(Materials.SulfurDioxide.getGas(1));
    public static final Fluid DilutedHydrochloricAcid = fluid(Materials.DilutedHydrochloricAcid.getFluid(1));
    public static final Fluid MeatExtract = FluidRegistry.getFluid("meatextract");
    public static final Fluid UnknownNutrientAgar = FluidRegistry.getFluid("unknownnutrientagar");
    public static final Fluid SeaweedBroth = FluidRegistry.getFluid("seaweedbroth");
    public static final Fluid BacterialSludge = FluidRegistry.getFluid("bacterialsludge");
    public static final Fluid Mutagen = FluidRegistry.getFluid("mutagen");
    public static final Fluid Butanediol = Objects
        .requireNonNull(FluidRegistry.getFluid("1,4-butanediol"), "1,4-butanediol");
    public static final Fluid Phosgene = fluid(BotWerkstoffMaterialPool.Phosgene.getFluidOrGas(1));
    public static final Fluid Butanol = Objects.requireNonNull(GTPPFluids.Butanol, "Butanol");
    public static final Fluid Aniline = Objects.requireNonNull(GTPPFluids.Aniline, "Aniline");
    public static final Fluid Formaldehyde = Objects.requireNonNull(GTPPFluids.Formaldehyde, "Formaldehyde");
    public static final Fluid PropionicAcid = Objects.requireNonNull(GTPPFluids.PropionicAcid, "PropionicAcid");
    public static final Fluid FermentationBase = Objects
        .requireNonNull(GTPPFluids.FermentationBase, "FermentationBase");
    public static final Fluid AceticAnhydride = fluid(MaterialMisc.ACETIC_ANHYDRIDE.getFluidStack(1));

    // Mixture fluids currently used by recipes.
    public static final Fluid BauxiteSlurry = fluid(Materials.BauxiteSlurry.getFluid(1));
    public static final Fluid HeatedBauxiteSlurry = fluid(Materials.HeatedBauxiteSlurry.getFluid(1));
    public static final Fluid IronIISulfateSolution = ItemList.sGreenVitriol;
    public static final Fluid SluiceJuice = fluid(Materials.SluiceJuice.getFluid(1));
    public static final Fluid CrystallineAlloyMolten = fluid(Materials.CrystallineAlloy.getMolten(1));
    public static final Fluid PulsatingIronMolten = fluid(Materials.PulsatingIron.getMolten(1));
    public static final Fluid SaltWater = fluid(Materials.SaltWater.getFluid(1));
    public static final Fluid Lava = fluid(Materials.Lava.getFluid(1));
    public static final Fluid SphaleriteFlotationFroth = fluid(new FluidStack(GTPPFluids.SphaleriteFlotationFroth, 1));
    public static final Fluid ChalcopyriteFlotationFroth = fluid(
        new FluidStack(GTPPFluids.ChalcopyriteFlotationFroth, 1));
    public static final Fluid PineOil = fluid(new FluidStack(GTPPFluids.PineOil, 1));
    public static final Fluid RedMud = fluid(new FluidStack(GTPPFluids.RedMud, 1));
    public static final Fluid HydrofluoricAcid = fluid(Materials.HydrofluoricAcid.getFluid(1));
    public static final Fluid PhthalicAcid = fluid(Materials.PhthalicAcid.getFluid(1));
    public static final Fluid PlatinumConcentrateFluid = fluid(WerkstoffLoader.PTConcentrate.getFluidOrGas(1));
    public static final Fluid PalladiumEnrichedAmmoniaFluid = fluid(WerkstoffLoader.PDAmmonia.getFluidOrGas(1));
    public static final Fluid RutheniumTetroxideSolution = fluid(
        WerkstoffLoader.RutheniumTetroxideSollution.getFluidOrGas(1));
    public static final Fluid HotRutheniumTetroxideSolution = fluid(
        WerkstoffLoader.HotRutheniumTetroxideSollution.getFluidOrGas(1));
    public static final Fluid AcidicOsmiumSolution = fluid(WerkstoffLoader.AcidicOsmiumSolution.getFluidOrGas(1));
    public static final Fluid OsmiumSolution = fluid(WerkstoffLoader.OsmiumSolution.getFluidOrGas(1));
    public static final Fluid AcidicIridiumSolution = fluid(WerkstoffLoader.AcidicIridiumSolution.getFluidOrGas(1));
    public static final Fluid RhodiumSulfateSolution = fluid(WerkstoffLoader.RHSulfateSolution.getFluidOrGas(1));
    public static final Fluid RhodiumSaltSolution = fluid(WerkstoffLoader.RHSaltSolution.getFluidOrGas(1));
    public static final Fluid RhodiumFilterCakeSolution = fluid(WerkstoffLoader.RHFilterCakeSolution.getFluidOrGas(1));
    public static final Fluid AquaRegia = fluid(WerkstoffLoader.AquaRegia.getFluidOrGas(1));
    public static final Fluid MuddyMonaziteSolution = fluid(
        WerkstoffMaterialPool.MuddyRareEarthMonaziteSolution.getFluidOrGas(1));
    public static final Fluid DilutedMonaziteMud = fluid(
        WerkstoffMaterialPool.DilutedRareEarthMonaziteMud.getFluidOrGas(1));
    public static final Fluid DilutedMonaziteSulfate = fluid(
        WerkstoffMaterialPool.DilutedMonaziteSulfate.getFluidOrGas(1));
    public static final Fluid NitratedMonaziteConcentrate = fluid(
        WerkstoffMaterialPool.NitratedRareEarthMonaziteConcentrate.getFluidOrGas(1));
    public static final Fluid NitricLeachedMonaziteMixture = fluid(
        WerkstoffMaterialPool.NitricLeachedMonaziteMixture.getFluidOrGas(1));
    public static final Fluid NitricMonaziteLeachedConcentrate = fluid(
        WerkstoffMaterialPool.NitricMonaziteLeachedConcentrate.getFluidOrGas(1));
    public static final Fluid MuddySamariumRareEarthSolution = fluid(
        WerkstoffMaterialPool.MuddySamariumRareEarthSolution.getFluidOrGas(1));
    public static final Fluid SamariumRareEarthMud = fluid(WerkstoffMaterialPool.SamariumRareEarthMud.getFluidOrGas(1));
    public static final Fluid DilutedSamariumRareEarthSolution = fluid(
        WerkstoffMaterialPool.DilutedSamariumRareEarthSolution.getFluidOrGas(1));
    public static final Fluid MuddyBastnasiteSolution = fluid(
        WerkstoffMaterialPool.MuddyRareEarthBastnasiteSolution.getFluidOrGas(1));
    public static final Fluid SteamCrackedBastnasiteSolution = fluid(
        WerkstoffMaterialPool.SteamCrackedBasnasiteSolution.getFluidOrGas(1));
    public static final Fluid ConditionedBastnasiteMud = fluid(
        WerkstoffMaterialPool.ConditionedBastnasiteMud.getFluidOrGas(1));
    public static final Fluid DilutedBastnasiteMud = fluid(
        WerkstoffMaterialPool.DiltedRareEarthBastnasiteMud.getFluidOrGas(1));
    public static final Fluid FilteredBastnasiteMud = fluid(
        WerkstoffMaterialPool.FilteredBastnasiteMud.getFluidOrGas(1));
    public static final Fluid NitratedBastnasiteRarerEarthOxides = fluid(
        WerkstoffMaterialPool.NitratedBastnasiteRarerEarthOxides.getFluidOrGas(1));
    public static final Fluid SaturatedBastnasiteRarerEarthOxides = fluid(
        WerkstoffMaterialPool.SaturatedBastnasiteRarerEarthOxides.getFluidOrGas(1));
    public static final Fluid DilutedAcetone = fluid(WerkstoffMaterialPool.DilutedAcetone.getFluidOrGas(1));
    public static final Fluid LowQualityNaquadahEmulsion = fluid(
        GGMaterial.lowQualityNaquadahEmulsion.getFluidOrGas(1));
    public static final Fluid LowQualityNaquadahSolution = fluid(
        GGMaterial.lowQualityNaquadahSolution.getFluidOrGas(1));
    public static final Fluid NaquadahAdamantiumSolution = fluid(
        GGMaterial.naquadahAdamantiumSolution.getFluidOrGas(1));
    public static final Fluid NaquadahRichSolution = fluid(GGMaterial.naquadahRichSolution.getFluidOrGas(1));
    public static final Fluid EnrichedNaquadahRichSolution = fluid(
        GGMaterial.enrichedNaquadahRichSolution.getFluidOrGas(1));
    public static final Fluid NaquadriaRichSolution = fluid(GGMaterial.naquadriaRichSolution.getFluidOrGas(1));
    public static final Fluid LowQualityNaquadriaSolution = fluid(
        GGMaterial.lowQualityNaquadriaSolution.getFluidOrGas(1));
    public static final Fluid FluorineRichWasteLiquid = fluid(GGMaterial.fluorineRichWasteLiquid.getFluidOrGas(1));
    public static final Fluid NaquadahWasteLiquid = fluid(GGMaterial.wasteLiquid.getFluidOrGas(1));
    public static final Fluid PrismarineSolution = fluid(Materials.PrismarineSolution.getFluid(1));
    public static final Fluid PrismarineContaminatedHydrogenPeroxide = fluid(
        Materials.PrismarineContaminatedHydrogenPeroxide.getFluid(1));
    public static final Fluid PrismarineRichNitrobenzeneSolution = fluid(
        Materials.PrismarineRichNitrobenzeneSolution.getFluid(1));
    public static final Fluid PrismarineContaminatedNitrobenzeneSolution = fluid(
        Materials.PrismarineContaminatedNitrobenzeSolution.getFluid(1));
    public static final Fluid PrismaticGas = fluid(Materials.PrismaticGas.getFluid(1));
    public static final Fluid PrismaticAcid = fluid(Materials.PrismaticAcid.getFluid(1));
    public static final Fluid PhononCrystalSolution = fluid(Materials.PhononCrystalSolution.getFluid(1));
    public static final Fluid PhononMedium = fluid(Materials.PhononMedium.getFluid(1));
    public static final Fluid EternityMolten = fluid(Materials.Eternity.getMolten(1));

    static {
        // The rocket-fuel source produces the same ore-dictionary reagent; cache the native Werkstoff powder.
        UNIFIED_DUSTS.put(ItemId.create(GregtechItemList.AmmoniumNitrateDust.get(1)), AmmoniumNitrateDust);
    }

    /** Runtime lookup and consumption share the cached fruit and native full-dust identities. */
    public static ItemId inputItemId(ItemStack stack) {
        // Native chemical catalysts match item and metadata even after their wear NBT changes.
        if (MTEChemicalPlant.isCatalyst(stack)) return ItemId.createWithoutNBT(stack);
        ItemId physical = ItemId.create(stack);
        for (ItemStack fruit : FRUIT_INPUTS) {
            if (GTUtility.areStacksEqual(fruit, stack, true)) return Fruit;
        }
        return UNIFIED_DUSTS.getOrDefault(physical, physical);
    }

    /** Source preprocessing uses the same normalization as runtime input lookup. */
    public static ItemId recipeItemId(ItemStack stack) {
        return inputItemId(stack);
    }

    // Optional pack scripts may be absent even when all their ingredients are installed.
    // Keep each fallback local to its line and prefer the registered recipe, including changed costs.
    public static StepRef scriptedStep(OrbitalRecipeCatalog catalog, RecipeMap<?> map, Object input, Object output,
        GTRecipeBuilder template) {
        return catalog.markFixedRecipe(map, input, output, scriptedRecipe(map, output, template));
    }

    public static GTRecipe scriptedRecipe(RecipeMap<?> map, Object output, GTRecipeBuilder template) {
        var fallback = template.build()
            .orElseThrow();
        return map.findRecipeQuery()
            .items(fallback.mInputs)
            .fluids(fallback.mFluidInputs)
            .dontCheckStackSizes(true)
            .findAll()
            .filter(recipe -> recipe.mEnabled && !recipe.mFakeRecipe && recipe.mEUt > 0 && recipe.mDuration > 0)
            .filter(
                recipe -> output instanceof Fluid fluid ? Arrays.stream(recipe.mFluidOutputs)
                    .anyMatch(stack -> stack != null && stack.getFluid() == fluid)
                    : Arrays.stream(recipe.mOutputs)
                        .anyMatch(stack -> stack != null && ((ItemId) output).matches(stack)))
            .findFirst()
            .orElse(fallback);
    }

    private static ItemId modItem(Mods mod, String name, int metadata) {
        if (!mod.isModLoaded()) return null;
        ItemStack stack = GameRegistry.findItemStack(mod.ID, name, 1);
        if (stack == null || stack.getItem() == null) return null;
        stack.setItemDamage(metadata);
        return ItemId.create(stack);
    }

    private static ItemId dust(Materials material) {
        return dust(OrbitalMaterials.nativeDust(material));
    }

    private static ItemId dust(Werkstoff material) {
        return dust(material.get(OrePrefixes.dust));
    }

    private static ItemId dust(ItemStack stack) {
        if (stack == null || stack.getItem() == null) throw new IllegalStateException("missing full dust template");
        ItemId nativeId = ItemId.create(stack);
        // Native recipes may have auto-unified their outputs to another mod's dust.
        ItemId unified = ItemId.create(GTOreDictUnificator.get(false, stack));
        if (!unified.equals(nativeId)) UNIFIED_DUSTS.put(unified, nativeId);
        return nativeId;
    }

    private static Fluid fluid(FluidStack stack) {
        return Objects.requireNonNull(
            Objects.requireNonNull(stack, "missing fluid template")
                .getFluid(),
            "missing fluid");
    }
}
