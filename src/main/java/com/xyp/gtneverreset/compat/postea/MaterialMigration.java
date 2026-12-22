package com.xyp.gtneverreset.compat.postea;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import com.gtnewhorizons.postea.api.ItemStackReplacementManager;
import com.xyp.gtneverreset.GTNeverReset;

import bartworks.system.material.Werkstoff;
import bartworks.system.material.WerkstoffLoader;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.OrePrefixes;

public final class MaterialMigration {

    private MaterialMigration() {}

    public static void register(int oldId, Werkstoff metal) {
        registerPreviousBwId((short) (24_000 + oldId), metal);
        if (GregTechAPI.sGeneratedMaterials[oldId] != null) {
            GTNeverReset.LOG
                .warn("Skipping legacy {} migration because GT material slot {} is in use", metal.getVarName(), oldId);
            return;
        }

        // The old GT meta items encode the prefix in thousands and the material in the last three digits.
        String first = "gregtech:gt.metaitem.01";
        replace(first, oldId, metal, OrePrefixes.dustTiny);
        replace(first, 1_000 + oldId, metal, OrePrefixes.dustSmall);
        replace(first, 2_000 + oldId, metal, OrePrefixes.dust);
        replace(first, 9_000 + oldId, metal, OrePrefixes.nugget);
        replace(first, 11_000 + oldId, metal, OrePrefixes.ingot);
        if (metal.hasItemType(OrePrefixes.ingotHot)) replace(first, 12_000 + oldId, metal, OrePrefixes.ingotHot);
        replace(first, 17_000 + oldId, metal, OrePrefixes.plate);
        replace(first, 18_000 + oldId, metal, OrePrefixes.plateDouble);
        replace(first, 19_000 + oldId, metal, OrePrefixes.plateTriple);
        replace(first, 20_000 + oldId, metal, OrePrefixes.plateQuadruple);
        replace(first, 21_000 + oldId, metal, OrePrefixes.plateQuintuple);
        replace(first, 22_000 + oldId, metal, OrePrefixes.plateDense);
        replace(first, 23_000 + oldId, metal, OrePrefixes.stick);
        replace(first, 25_000 + oldId, metal, OrePrefixes.round);
        replace(first, 26_000 + oldId, metal, OrePrefixes.bolt);
        replace(first, 27_000 + oldId, metal, OrePrefixes.screw);
        replace(first, 28_000 + oldId, metal, OrePrefixes.ring);
        replace(first, 29_000 + oldId, metal, OrePrefixes.foil);

        String second = "gregtech:gt.metaitem.02";
        replace(second, 18_000 + oldId, metal, OrePrefixes.itemCasing);
        replace(second, 19_000 + oldId, metal, OrePrefixes.wireFine);
        replace(second, 20_000 + oldId, metal, OrePrefixes.gearGtSmall);
        replace(second, 21_000 + oldId, metal, OrePrefixes.rotor);
        replace(second, 22_000 + oldId, metal, OrePrefixes.stickLong);
        replace(second, 23_000 + oldId, metal, OrePrefixes.springSmall);
        replace(second, 24_000 + oldId, metal, OrePrefixes.spring);
        replace(second, 31_000 + oldId, metal, OrePrefixes.gearGt);
        replace("gregtech:gt.metaitem.03", 6_000 + oldId, metal, OrePrefixes.plateSuperdense);
        replace("gregtech:gt.metaitem.99", oldId, metal, OrePrefixes.cellMolten);
        replace("gregtech:gt.sheetmetal", oldId, metal, OrePrefixes.sheetmetal);
        replace("gregtech:gt.blockframes", oldId, metal, OrePrefixes.frameGt);
    }

    // The first BW test build used 24961-24965. Never remap an ID now claimed by another addon.
    private static void registerPreviousBwId(short previousId, Werkstoff metal) {
        if (Werkstoff.werkstoffHashMap.containsKey(previousId)) return;
        for (OrePrefixes prefix : WerkstoffLoader.items.keySet()) {
            if (metal.hasItemType(prefix)) replaceBw(previousId, metal.get(prefix));
        }
        replaceBw(previousId, metal.get(OrePrefixes.block));
        replaceBw(previousId, metal.get(OrePrefixes.sheetmetal));
        replaceBw(previousId, metal.get(OrePrefixes.frameGt));
    }

    private static void replaceBw(short previousId, ItemStack target) {
        String name = Item.itemRegistry.getNameForObject(target.getItem());
        ItemStackReplacementManager.addSimpleReplacement(name, previousId, target);
    }

    private static void replace(String registryName, int meta, Werkstoff metal, OrePrefixes prefix) {
        ItemStackReplacementManager.addSimpleReplacement(registryName, meta, metal.get(prefix));
    }
}
