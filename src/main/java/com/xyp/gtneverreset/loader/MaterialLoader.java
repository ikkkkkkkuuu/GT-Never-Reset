package com.xyp.gtneverreset.loader;

import java.util.List;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.compat.postea.MaterialMigration;

import bartworks.API.WerkstoffAdderRegistry;
import bartworks.system.material.BWMetaGeneratedItems;
import bartworks.system.material.Werkstoff;
import bartworks.system.material.WerkstoffLoader;
import bartworks.util.BWColorUtil;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import gregtech.api.enums.Element;
import gregtech.api.enums.HeatingCoilLevel;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.SubTag;
import gregtech.api.enums.TextureSet;
import gregtech.api.enums.TierEU;
import gregtech.api.util.GTOreDictUnificator;

public final class MaterialLoader implements IContentLoader {

    public static final int NITROBENZENE_NITROGEN_COLOR = 0xAC7731;
    public static final int NITROBENZENE_NITROGEN_BLAST_HEAT = (int) HeatingCoilLevel.LuV.getHeat();
    public static final int ALKYL_PALLADIUM_NITROGEN_COLOR = 0xA99BB8;
    public static final int TITANIUM_LITHIUM_PRASEODYMIUM_COLOR = 0x68A5AD;
    public static final int MAGNESIUM_EUROPIUM_LEAD_COLOR = 0xFFF4DD;
    public static final int MAGNESIUM_ALKYL_NITROGEN_COLOR = 0xA9B779;
    public static final int ALKYL_PALLADIUM_NITROGEN_BLAST_HEAT = (int) HeatingCoilLevel.LuV.getHeat();

    private static Werkstoff nitrobenzeneNitrogen;
    private static Werkstoff alkylPalladiumNitrogen;
    private static Werkstoff titaniumLithiumPraseodymium;
    private static Werkstoff magnesiumEuropiumLead;
    private static Werkstoff magnesiumAlkylNitrogen;

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        // Construct before GT scans the BW registry for frames and sheet metal during init.
        // #tr Material.nitrobenzenenitrogen
        // # Nitrobenzene Nitrogen
        // # zh_CN 硝基苯氮
        nitrobenzeneNitrogen = registerMetal(28_965, "NitrobenzeneNitrogen", NITROBENZENE_NITROGEN_COLOR, 1800, 0);
        nitrobenzeneNitrogen.getGenerationFeatures()
            .removePrefix(OrePrefixes.ingotHot);

        // #tr Material.alkylpalladiumnitrogen
        // # Alkyl Palladium Nitrogen
        // # zh_CN 烷基钯氮
        alkylPalladiumNitrogen = registerMetal(
            28_964,
            "AlkylPalladiumNitrogen",
            ALKYL_PALLADIUM_NITROGEN_COLOR,
            1828,
            TierEU.RECIPE_LuV);

        // #tr Material.titaniumlithiumpraseodymium
        // # Titanium Lithium Praseodymium
        // # zh_CN 钛锂镨
        titaniumLithiumPraseodymium = registerMetal(
            28_963,
            "TitaniumLithiumPraseodymium",
            TITANIUM_LITHIUM_PRASEODYMIUM_COLOR,
            2200,
            TierEU.RECIPE_IV);

        // #tr Material.magnesiumeuropiumlead
        // # Magnesium Europium Lead
        // # zh_CN 镁铕铅
        magnesiumEuropiumLead = registerMetal(
            28_962,
            "MagnesiumEuropiumLead",
            MAGNESIUM_EUROPIUM_LEAD_COLOR,
            2000,
            TierEU.RECIPE_LuV);

        // #tr Material.magnesiumalkylnitrogen
        // # Magnesium Alkyl Nitrogen
        // # zh_CN 镁烷氮
        magnesiumAlkylNitrogen = registerMetal(
            28_961,
            "MagnesiumAlkylNitrogen",
            MAGNESIUM_ALKYL_NITROGEN_COLOR,
            1800,
            TierEU.RECIPE_HV);

        // Register under GTNR's existing item names. Other mods treat a nonempty BW item map as ready for recipes.
        for (OrePrefixes prefix : List.of(OrePrefixes.itemCasing, OrePrefixes.round)) {
            if (WerkstoffLoader.items.containsKey(prefix)) continue;
            BWMetaGeneratedItems item = new BWMetaGeneratedItems(prefix);
            WerkstoffAdderRegistry.addWerkstoffAdder(() -> WerkstoffLoader.items.putIfAbsent(prefix, item));
        }
    }

    @Override
    public void init() {
        configureBridge(nitrobenzeneNitrogen, NITROBENZENE_NITROGEN_BLAST_HEAT, 965);
        configureBridge(alkylPalladiumNitrogen, ALKYL_PALLADIUM_NITROGEN_BLAST_HEAT, 964);
        configureBridge(titaniumLithiumPraseodymium, HeatingCoilLevel.IV.getHeat(), 963);
        configureBridge(magnesiumEuropiumLead, HeatingCoilLevel.LuV.getHeat(), 962);
        configureBridge(magnesiumAlkylNitrogen, HeatingCoilLevel.HV.getHeat(), 961);
    }

    public static Materials nitrobenzeneNitrogen() {
        return nitrobenzeneNitrogen.getBridgeMaterial();
    }

    public static Materials alkylPalladiumNitrogen() {
        return alkylPalladiumNitrogen.getBridgeMaterial();
    }

    public static Materials titaniumLithiumPraseodymium() {
        return titaniumLithiumPraseodymium.getBridgeMaterial();
    }

    public static Materials magnesiumEuropiumLead() {
        return magnesiumEuropiumLead.getBridgeMaterial();
    }

    public static Materials magnesiumAlkylNitrogen() {
        return magnesiumAlkylNitrogen.getBridgeMaterial();
    }

    private static Werkstoff registerMetal(int id, String name, int color, int meltingPoint, long processingTier) {
        // Match the default mass of a component-free GT material without generating tools.
        Werkstoff.Stats stats = new Werkstoff.Stats().setMeltingPoint(meltingPoint)
            .setBlastFurnace(true)
            .setProcessingMaterialTierEU(processingTier)
            .disableAutoGeneratedBlastFurnaceRecipes()
            .disableAutoGeneratedVacuumFreezerRecipes()
            .setMass(Element.Tc.getMass());
        stats.setDurMod(0);
        Werkstoff.GenerationFeatures features = new Werkstoff.GenerationFeatures().onlyDust()
            .addMetalItems()
            .addCraftingMetalWorkingItems()
            .addDoubleAndDensePlates()
            .addMultiPlates()
            .addMolten()
            .addMetalCraftingSolidifierRecipes()
            .addMetaSolidifierRecipes()
            .addPrefix(OrePrefixes.itemCasing)
            .addPrefix(OrePrefixes.round)
            .removePrefix(OrePrefixes.toolHeadHammer)
            .removePrefix(OrePrefixes.toolHeadWrench)
            .removePrefix(OrePrefixes.toolHeadSaw)
            .removePrefix(OrePrefixes.turbineBlade)
            .removePrefix(OrePrefixes.blockCasing)
            .removePrefix(OrePrefixes.blockCasingAdvanced);
        // BW derives the fluid registry name from this exact spelling.
        Werkstoff metal = new Werkstoff(
            BWColorUtil.splitColorToRBGArray(color),
            name,
            stats,
            Werkstoff.Types.MATERIAL,
            features,
            id,
            TextureSet.SET_METALLIC);
        metal.add(SubTag.METAL, SubTag.MULTI_PLATE);
        return metal;
    }

    private static void configureBridge(Werkstoff metal, long blastHeat, int legacyId) {
        // BW creates the unnumbered GT bridge in init and defaults its coil heat to the melting point.
        Materials bridge = metal.getBridgeMaterial();
        bridge.mBlastFurnaceTemp = (short) blastHeat;
        bridge.mAutoGenerateBlastFurnaceRecipes = false;
        bridge.mAutoGenerateVacuumFreezerRecipes = false;
        bridge.add(SubTag.METAL, SubTag.MULTI_PLATE);
        // BW registers its items before the bridge exists, so GT skips these prefix handlers.
        GTOreDictUnificator.registerOre(OrePrefixes.gear, bridge, metal.get(OrePrefixes.gearGt));
        for (OrePrefixes prefix : List
            .of(OrePrefixes.round, OrePrefixes.itemCasing, OrePrefixes.plateQuadruple, OrePrefixes.plateQuintuple)) {
            prefix.processOre(bridge, prefix.getName() + bridge.mName, GTNeverReset.MODID, metal.get(prefix));
        }
        MaterialMigration.register(legacyId, metal);
    }
}
