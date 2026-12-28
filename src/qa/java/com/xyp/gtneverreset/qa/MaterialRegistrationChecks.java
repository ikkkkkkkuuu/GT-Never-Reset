package com.xyp.gtneverreset.qa;

import static gregtech.api.enums.OrePrefixes.dust;
import static gregtech.api.enums.OrePrefixes.frameGt;
import static gregtech.api.enums.OrePrefixes.ingot;
import static gregtech.api.enums.OrePrefixes.ingotHot;
import static gregtech.api.enums.OrePrefixes.plate;
import static gregtech.api.recipe.RecipeMaps.assemblerRecipes;
import static gregtech.api.recipe.RecipeMaps.blastFurnaceRecipes;
import static gregtech.api.recipe.RecipeMaps.vacuumFreezerRecipes;

import java.util.Arrays;
import java.util.Locale;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.world.World;
import net.minecraftforge.oredict.OreDictionary;

import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import bartworks.system.material.Werkstoff;
import bartworks.system.material.WerkstoffLoader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.items.MetaGeneratedItemX32;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe;

@Mod(
    modid = "gtnrmaterialqa",
    name = "Material Registration QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class MaterialRegistrationChecks {

    private final boolean verify = Boolean.getBoolean("gtnr.qa.verifyMaterialMigration");

    @Mod.EventHandler
    public void checkPreInit(FMLPreInitializationEvent event) {
        require(!WerkstoffLoader.items.containsKey(OrePrefixes.itemCasing), "premature BW itemCasing");
        require(!WerkstoffLoader.items.containsKey(OrePrefixes.round), "premature BW round");
    }

    @Mod.EventHandler
    public void check(FMLServerStartingEvent event) {
        for (OrePrefixes prefix : new OrePrefixes[] { OrePrefixes.itemCasing, OrePrefixes.round }) {
            String id = "gtneverreset:gt.bwMetaGenerated" + prefix.getName();
            require(WerkstoffLoader.ENABLED_ORE_PREFIXES.contains(prefix), "disabled BW prefix " + prefix);
            require(id.equals(Item.itemRegistry.getNameForObject(WerkstoffLoader.items.get(prefix))), id);
        }
        World world = event.getServer().worldServers[0];
        checkMetal(world, 961, "MagnesiumAlkylNitrogen", 480, 3601, GTNRItemList.MagnesiumAlkylNitrogenCasing);
        checkMetal(world, 962, "MagnesiumEuropiumLead", 30720, 6301, GTNRItemList.MagnesiumEuropiumLeadCasing);
        checkMetal(
            world,
            963,
            "TitaniumLithiumPraseodymium",
            7680,
            5401,
            GTNRItemList.TitaniumLithiumPraseodymiumCasing);
        checkMetal(world, 964, "AlkylPalladiumNitrogen", 30720, 6301, GTNRItemList.AlkylPalladiumNitrogenCasing);
        checkMetal(world, 965, "NitrobenzeneNitrogen", 30720, 6301, GTNRItemList.NitrobenzeneNitrogenCasing);
        System.out.println("MATERIAL_QA PASS " + (verify ? "reloaded" : "seeded") + " 303 stacks and 25 blocks");
    }

    private void checkMetal(World world, int oldId, String name, int power, int heat, GTNRItemList casing) {
        Werkstoff metal = Werkstoff.werkstoffVarNameHashMap.get(name);
        require(metal != null && metal.getmID() == 28_000 + oldId, name);
        Materials bridge = metal.getBridgeMaterial();
        require(Werkstoff.werkstoffHashMap.get(metal.getmID()) == metal, "BW slot " + name);
        require(!Werkstoff.werkstoffHashMap.containsKey((short) (24_000 + oldId)), "previous BW slot " + name);
        require(bridge.mMetaItemSubID == -1 && GregTechAPI.sGeneratedMaterials[oldId] == null, "GT slot " + oldId);
        require(
            metal.getMolten(1)
                .getFluid()
                .getName()
                .equals("molten." + name.toLowerCase(Locale.ROOT)),
            name);
        boolean hot = oldId != 965;
        require(metal.hasItemType(ingotHot) == hot, name);
        RecipeMap<?> mixer = oldId >= 964 ? RecipeMaps.mixerNonCellRecipes : RecipeMaps.mixerRecipes;
        ItemStack powder = metal.get(dust, oldId == 963 ? 6 : 4);
        require(
            mixer.getAllRecipes()
                .stream()
                .anyMatch(
                    recipe -> contains(recipe.mOutputs, powder) && recipe.mDuration == 400
                        && recipe.mEUt == (hot ? power : 7680)),
            "mixer " + name);
        if (!hot) {
            require(
                RecipeMaps.alloyBlastSmelterRecipes.getAllRecipes()
                    .stream()
                    .anyMatch(
                        recipe -> Arrays.stream(recipe.mFluidOutputs)
                            .anyMatch(fluid -> fluid != null && fluid.isFluidStackIdentical(metal.getMolten(576)))),
                "alloy blast smelter " + name);
        }
        GTRecipe blast = find(blastFurnaceRecipes, metal.get(dust), metal.get(hot ? ingotHot : ingot));
        require(blast.mDuration == 400 && blast.mEUt == power && blast.mSpecialValue == heat, "blast " + name);
        if (hot) {
            GTRecipe cooling = find(vacuumFreezerRecipes, metal.get(ingotHot), metal.get(ingot));
            require(cooling.mDuration == 400 && cooling.mEUt == power, "cooling " + name);
        }
        GTRecipe assembly = find(assemblerRecipes, metal.get(plate, 6), casing.get(1));
        require(
            contains(assembly.mInputs, metal.get(frameGt)) && assembly.mEUt == (hot ? power : 15),
            "casing " + name);
        find(assemblerRecipes, metal.get(OrePrefixes.stick, 4), metal.get(frameGt));
        find(RecipeMaps.latheRecipes, metal.get(OrePrefixes.nugget), metal.get(OrePrefixes.round));
        find(RecipeMaps.extruderRecipes, metal.get(ingot), metal.get(OrePrefixes.itemCasing, 2));
        find(RecipeMaps.benderRecipes, metal.get(plate, 4), metal.get(OrePrefixes.plateQuadruple));
        find(RecipeMaps.benderRecipes, metal.get(plate, 5), metal.get(OrePrefixes.plateQuintuple));

        int x = 2 * (oldId - 961);
        // Decode the GT prefix layout independently from the migration table.
        int slot = 0;
        for (String suffix : new String[] { "01", "02", "03" }) {
            MetaGeneratedItemX32 item = (MetaGeneratedItemX32) Item.itemRegistry
                .getObject("gregtech:gt.metaitem." + suffix);
            for (int meta = oldId; meta < 32000; meta += 1000) {
                OrePrefixes prefix = item.getOrePrefix(meta);
                if (prefix == null || !metal.hasItemType(prefix)) continue;
                checkStack(world, x, slot++, new ItemStack(item, 3, meta), metal, prefix);
            }
        }
        require(slot == (hot ? 27 : 26), "legacy GT parts " + name + " " + slot);
        checkStack(world, x, slot++, legacy("gt.metaitem.99", oldId), metal, OrePrefixes.cellMolten);
        checkStack(world, x, slot++, legacy("gt.sheetmetal", oldId), metal, OrePrefixes.sheetmetal);
        checkStack(world, x, slot++, legacy("gt.blockframes", oldId), metal, frameGt);
        checkStack(world, x, slot, null, metal, OrePrefixes.block);
    }

    private static ItemStack legacy(String id, int meta) {
        return new ItemStack((Item) Item.itemRegistry.getObject("gregtech:" + id), 3, meta);
    }

    private void checkStack(World world, int x, int slot, ItemStack old, Werkstoff metal, OrePrefixes prefix) {
        String key = prefix.getName() + metal.getVarName();
        ItemStack target = metal.get(prefix, 3);
        require(target.getItemDamage() == metal.getmID(), key);
        // Forge 1.7.10's ore wrapper delegates its iterator but not ArrayList.spliterator().
        boolean registered = false;
        for (ItemStack stack : OreDictionary.getOres(key, false)) {
            if (target.isItemEqual(stack)) registered = true;
        }
        require(registered, "ore " + key);
        if (old != null) checkSavedForm(world, x, 0, slot, old, target, key, prefix);
        ItemStack previousBw = new ItemStack(target.getItem(), 3, metal.getmID() - 4000);
        checkSavedForm(world, x, 6, slot, previousBw, target, key, prefix);
    }

    private void checkSavedForm(World world, int x, int row, int slot, ItemStack old, ItemStack target, String key,
        OrePrefixes prefix) {
        int y = 100 + slot / 27;
        if (!verify && slot % 27 == 0) world.setBlock(x, y, row, Blocks.chest, 0, 2);
        TileEntityChest chest = (TileEntityChest) world.getTileEntity(x, y, row);
        if (verify) {
            ItemStack found = chest.getStackInSlot(slot % 27);
            require(
                found != null && target.isItemEqual(found)
                    && found.stackSize == 3
                    && key.equals(found.getDisplayName()),
                key);
        } else {
            chest.setInventorySlotContents(slot % 27, old.setStackDisplayName(key));
        }
        if (prefix != frameGt && prefix != OrePrefixes.sheetmetal && prefix != OrePrefixes.block) return;
        int z = row + (prefix == frameGt ? 2 : prefix == OrePrefixes.sheetmetal ? 3 : 4);
        if (verify) {
            require(
                world.getBlock(x, y, z) == Block.getBlockFromItem(target.getItem())
                    && world.getBlockMetadata(x, y, z) == target.getItemDamage(),
                "block " + key);
        } else {
            world.setBlock(x, y, z, Block.getBlockFromItem(old.getItem()), old.getItemDamage(), 2);
        }
    }

    private static GTRecipe find(RecipeMap<?> map, ItemStack input, ItemStack output) {
        return map.getAllRecipes()
            .stream()
            .filter(recipe -> contains(recipe.mInputs, input) && contains(recipe.mOutputs, output))
            .findFirst()
            .orElseThrow(() -> new AssertionError(map.unlocalizedName + " " + input + " -> " + output));
    }

    private static boolean contains(ItemStack[] stacks, ItemStack expected) {
        return Arrays.stream(stacks)
            .anyMatch(stack -> stack != null && expected.isItemEqual(stack) && expected.stackSize == stack.stackSize);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
