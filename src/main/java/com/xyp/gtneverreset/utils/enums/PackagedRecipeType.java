package com.xyp.gtneverreset.utils.enums;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.compat.thaumcraft.ArcaneWorkbenchPatterns;

import bartworks.API.recipe.BartWorksRecipeMaps;
import gregtech.api.recipe.RecipeMaps;

/** The recipe source identifies compatible packaged cores, independently of a provider's display name. */
public enum PackagedRecipeType {

    ARCANE_WORKBENCH(null, GTNRItemList.ArcaneWorkbenchCore),
    CRUCIBLE("thaumcraft.alchemy", GTNRItemList.ThaumcraftCrucibleCore),
    INFUSION("thaumcraft.infusion", GTNRItemList.ThaumcraftInfusionCore),
    PETAL_APOTHECARY("botania.petalApothecary", GTNRItemList.PetalApothecaryCore),
    BLOOD_ALTAR("altarrecipes", GTNRItemList.BloodAltarCore),
    BLOOD_ALCHEMY("alchemicalwizardry.alchemy", GTNRItemList.BloodAlchemyCore),
    ASSEMBLY_LINE(null, GTNRItemList.AssemblyLineCore, GTNRItemList.AdvancedAssemblyLineCore),
    CIRCUIT_ASSEMBLY_LINE(null, GTNRItemList.CircuitAssemblyLineCore);

    public static final String KEY = "gtnrPackagedRecipe";
    private final String overlay;
    private final GTNRItemList[] cores;

    PackagedRecipeType(String overlay, GTNRItemList... cores) {
        this.overlay = overlay;
        this.cores = cores;
    }

    public String overlay() {
        return overlay;
    }

    /** Processing overlays without a GT map or a saved workbench layout need an extra tag. */
    public static PackagedRecipeType fromOverlay(String identifier) {
        if (identifier == null || identifier.isEmpty()) return null;
        for (var type : values()) if (identifier.equals(type.overlay)) return type;
        return null;
    }

    public static PackagedRecipeType read(NBTTagCompound tag) {
        return tag == null ? null : fromOverlay(tag.getString(KEY));
    }

    public void write(NBTTagCompound tag) {
        if (overlay != null) tag.setString(KEY, overlay);
    }

    public static PackagedRecipeType fromPattern(ItemStack pattern) {
        if (pattern == null || !pattern.hasTagCompound()) return null;
        var tag = pattern.getTagCompound();
        if (tag.hasKey(ArcaneWorkbenchPatterns.GRID)) return ARCANE_WORKBENCH;
        String map = PatternRecipeMap.name(pattern);
        if (map == null) return read(tag);
        if (map.equals(RecipeMaps.assemblylineVisualRecipes.unlocalizedName)) return ASSEMBLY_LINE;
        if (map.equals(BartWorksRecipeMaps.circuitAssemblyLineRecipes.unlocalizedName)) return CIRCUIT_ASSEMBLY_LINE;
        return null;
    }

    public boolean requiresPackagedProvider() {
        return this != ASSEMBLY_LINE && this != CIRCUIT_ASSEMBLY_LINE;
    }

    public boolean accepts(ItemStack core) {
        if (core == null) return false;
        for (var candidate : cores) {
            if (candidate.hasBeenSet() && core.getItem() == candidate.getItem()) return true;
        }
        return false;
    }

    public GTNRItemList primaryCore() {
        return cores[0];
    }
}
