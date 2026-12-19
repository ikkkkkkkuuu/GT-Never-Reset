package com.xyp.gtneverreset.common.machine.orbital;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.api.machine.MultiblockTooltipSource.TooltipStats;
import com.xyp.gtneverreset.common.machine.multiMachineBase.GTNRMultiBlockBase;
import com.xyp.gtneverreset.common.machine.multiblock.OrbitalRingController;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipReader;
import com.xyp.gtneverreset.loader.ItemLoader;

import goodgenerator.api.recipe.GoodGeneratorRecipeMaps;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.HeatingCoilLevel;
import gregtech.api.interfaces.IHeatingCoil;
import gregtech.api.interfaces.tileentity.RecipeMapWorkable;
import gregtech.api.metatileentity.implementations.MTEBasicMachine;
import gregtech.api.metatileentity.implementations.MTEEnhancedMultiBlockBase;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.recipe.maps.FuelBackend;
import gregtech.api.recipe.maps.LargeBoilerFuelBackend;
import gregtech.api.util.CasingTier;
import gregtech.api.util.GlassTier;
import gregtech.common.tileentities.machines.multi.MTENaquadahFuelRefinery;
import gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.production.MTEQuantumForceTransformer;
import gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.production.chemplant.MTEChemicalPlant;
import kubatech.loaders.BlockLoader;
import kubatech.tileentity.gregtech.multiblock.MTEDEFusionCrafter;
import tectech.recipe.TecTechRecipeMaps;

/** The paid materials travel with the controller. A changed structure can always be unpacked at its original cost. */
public final class MachinePackage {

    public static final int MAX_SETTING = 64;
    private static final String CONTROLLER = "controller";
    private static final String MATERIALS = "materials";
    private static final String AMOUNT = "amount";
    private static final String SETTING = "setting";
    private static final String PREVIEW = "displayOnly";
    private static final String COUNT = "machineCount";
    private static final String TOTAL = "total";

    private final ItemStack controller;
    private final int size;
    private final List<ItemStack> materials;
    private final List<RecipeMap<?>> maps;
    private final long voltage;
    private final HeatingCoilLevel coil;
    private final int glassTier;
    private final int casingTier;
    private final int processingTier;
    private final int totalBlocks;
    private volatile Performance lastPerformance;

    private MachinePackage(ItemStack controller, int size, List<ItemStack> materials, List<RecipeMap<?>> maps,
        long voltage, HeatingCoilLevel coil, int glassTier, int casingTier) {
        this.controller = controller;
        this.size = size;
        this.materials = materials;
        this.maps = maps;
        this.voltage = voltage;
        this.coil = coil;
        this.glassTier = glassTier;
        this.casingTier = casingTier;
        this.processingTier = readProcessingTier();
        this.totalBlocks = materials.stream()
            .mapToInt(item -> item.stackSize)
            .sum();
    }

    /** Resolve one controller without building it in a world. Shared by the packing bench and the NEI catalogue. */
    public static MachinePackage inspect(ItemStack stack, int setting) {
        ItemStack controller = sealed(stack) ? controller(stack) : stack;
        if (controller == null || controller.stackSize < 1
            || controller.stackSize > controller.getMaxStackSize()
            || controller.getItem() != Item.getItemFromBlock(GregTechAPI.sBlockMachines)) return null;
        controller = controller.copy();
        controller.stackSize = 1;
        int id = controller.getItemDamage();
        if (id < 0 || id >= GregTechAPI.METATILEENTITIES.length) return null;
        var machine = GregTechAPI.METATILEENTITIES[id];
        if (!(machine instanceof RecipeMapWorkable workable) || machine instanceof OrbitalRingController) return null;
        int size = sealed(stack) ? size(stack) : setting;
        if (size < 1 || size > MAX_SETTING) return null;
        try {
            var maps = workable.getAvailableRecipeMaps()
                .stream()
                .filter(Objects::nonNull)
                .filter(MachinePackage::processingMap)
                .distinct()
                .toList();
            if (maps.isEmpty()) return null;
            if (machine instanceof MTEBasicMachine basic) {
                return new MachinePackage(
                    controller,
                    1,
                    List.of(),
                    maps,
                    GTValues.V[basic.mTier],
                    HeatingCoilLevel.None,
                    -1,
                    -1);
            }
            if (!(machine instanceof MTEEnhancedMultiBlockBase<?>multiblock)) return null;
            List<ItemStack> materials = new ArrayList<>();
            HeatingCoilLevel coil = HeatingCoilLevel.None;
            int glassTier = -1, casingTier = -1;
            for (ItemStack block : StructureTooltipReader.constructionMaterials(multiblock, size)) {
                Block material = Block.getBlockFromItem(block.getItem());
                if (material instanceof IHeatingCoil heatingCoil) {
                    HeatingCoilLevel level = heatingCoil.getCoilHeat(block);
                    if (level != null && level != HeatingCoilLevel.None
                        && (coil == HeatingCoilLevel.None || level.getHeat() < coil.getHeat())) coil = level;
                }
                glassTier = lowestTier(glassTier, GlassTier.getGlassBlockTier(material, block.getItemDamage()));
                casingTier = lowestTier(casingTier, CasingTier.getCasingBlockTier(material, block.getItemDamage()));
                ItemStack existing = find(materials, block);
                if (existing == null) materials.add(block);
                else existing.stackSize = Math.addExact(existing.stackSize, block.stackSize);
            }
            return new MachinePackage(controller, size, materials, maps, Long.MAX_VALUE, coil, glassTier, casingTier);
        } catch (RuntimeException | LinkageError failure) {
            GTNeverReset.LOG.warn("cannot read orbital machine {} at setting {}: {}", id, size, failure.toString());
            return null;
        }
    }

    private static int lowestTier(int current, Integer tier) {
        if (tier == null) return current;
        return current < 0 ? tier : Math.min(current, tier);
    }

    /** Special casings are not covered by GT's generic casing tier registry. Read the paid parts once. */
    private int readProcessingTier() {
        var prototype = GregTechAPI.METATILEENTITIES[machineId()];
        if (prototype instanceof MTEChemicalPlant) return Math.min(size, 8) - 1;
        if (prototype instanceof MTEDEFusionCrafter) {
            int coreTier = -1;
            boolean reinforced = false;
            for (var stack : materials) {
                Block block = Block.getBlockFromItem(stack.getItem());
                int meta = stack.getItemDamage();
                if (block == BlockLoader.defcCasingBlock && meta >= 8 && meta <= 12)
                    coreTier = lowestTier(coreTier, meta - 7);
                if (block == GregTechAPI.sBlockCasings4 && meta == 8) reinforced = true;
            }
            return coreTier > 3 && !reinforced ? -1 : coreTier;
        }
        var converter = prototype instanceof MTEQuantumForceTransformer
            ? MTEQuantumForceTransformer.craftingTierConverter()
            : maps.contains(GoodGeneratorRecipeMaps.naquadahFuelRefineFactoryRecipes)
                ? MTENaquadahFuelRefinery.fieldCoilTierConverter()
                : null;
        if (converter == null) return -1;
        int tier = -1;
        for (var stack : materials) {
            Block block = Block.getBlockFromItem(stack.getItem());
            tier = lowestTier(tier, converter.convert(block, stack.getItemDamage()));
        }
        return tier;
    }

    static boolean presetOnly(RecipeMap<?> map) {
        // Native activations consume accelerator power; the exotic recipe map holds only NEI previews.
        return map == GoodGeneratorRecipeMaps.neutronActivatorRecipes
            || map == TecTechRecipeMaps.godforgeExoticMatterRecipes;
    }

    private static boolean processingMap(RecipeMap<?> map) {
        if (map.getBackend() instanceof FuelBackend || map.getBackend() instanceof LargeBoilerFuelBackend
            || map == RecipeMaps.liquidFluorineThoriumReactorRecipes
            || map == RecipeMaps.thermalBoilerRecipes
            || RecipeMap.ALL_RECIPE_MAPS.get(map.unlocalizedName) != map) return false;
        // The furnace backend resolves its recipes on demand, so its stored recipe list is empty.
        if (map == RecipeMaps.furnaceRecipes || presetOnly(map)) return true;
        return map.getAllRecipes()
            .stream()
            .anyMatch(
                recipe -> recipe.mEnabled && !recipe.mFakeRecipe
                    && recipe.mEUt > 0
                    && recipe.mDuration > 0
                    && (recipe.mOutputs != null && recipe.mOutputs.length > 0
                        || recipe.mFluidOutputs != null && recipe.mFluidOutputs.length > 0));
    }

    public List<RecipeMap<?>> maps() {
        return maps;
    }

    public long voltage() {
        return voltage;
    }

    public int machineId() {
        return controller.getItemDamage();
    }

    public HeatingCoilLevel coil() {
        return coil;
    }

    public int heat() {
        return (int) coil.getHeat();
    }

    public int glassTier() {
        return glassTier;
    }

    public int casingTier() {
        return casingTier;
    }

    int processingTier() {
        return processingTier;
    }

    /** Structure inputs are immutable and shared by identical stations. Cache only the last supply voltage. */
    public TooltipStats performance(long voltage) {
        if (voltage <= 0) return null;
        voltage = Math.min(this.voltage, voltage);
        Performance previous = lastPerformance;
        if (previous != null && previous.voltage() == voltage) return previous.stats();
        TooltipStats stats = null;
        if (!(GregTechAPI.METATILEENTITIES[machineId()] instanceof GTNRMultiBlockBase<?>machine)) {
            stats = NativeMachinePerformance.read(this, voltage);
        } else {
            try {
                TooltipStats sampled = machine.getPackedPerformance(voltage, coil, glassTier, casingTier);
                if (sampled.parallels() > 0 && Double.isFinite(sampled.speed())
                    && sampled.speed() > 0
                    && Double.isFinite(sampled.energyUsage())
                    && sampled.energyUsage() > 0) stats = sampled;
            } catch (RuntimeException | LinkageError failure) {
                GTNeverReset.LOG.warn("cannot read orbital performance for {}: {}", machineId(), failure.toString());
            }
        }
        lastPerformance = new Performance(voltage, stats);
        return stats;
    }

    public int setting() {
        return size;
    }

    public boolean singleBlock() {
        return voltage != Long.MAX_VALUE;
    }

    public static boolean module(ItemStack stack) {
        return stack != null && stack.getItem() == ItemLoader.sealedMachine;
    }

    public static boolean sealed(ItemStack stack) {
        return module(stack) && stack.hasTagCompound()
            && stack.getTagCompound()
                .hasKey(CONTROLLER, 10);
    }

    public static boolean displayOnly(ItemStack stack) {
        return sealed(stack) && stack.getTagCompound()
            .getBoolean(PREVIEW);
    }

    public static int quantity(ItemStack stack) {
        if (!sealed(stack)) return 0;
        var tag = stack.getTagCompound();
        int count = tag.hasKey(COUNT) ? tag.getInteger(COUNT) : 1;
        return count >= 1 && count <= 64 ? count : 0;
    }

    public static ItemStack controller(ItemStack stack) {
        if (!sealed(stack) || !stack.hasTagCompound()) return null;
        ItemStack item = ItemStack.loadItemStackFromNBT(
            stack.getTagCompound()
                .getCompoundTag(CONTROLLER));
        return item != null && item.getItem() == Item.getItemFromBlock(GregTechAPI.sBlockMachines) ? item : null;
    }

    public static int size(ItemStack stack) {
        return stack.hasTagCompound() ? stack.getTagCompound()
            .getInteger(SETTING) : 0;
    }

    public static int total(ItemStack stack) {
        return stack.hasTagCompound() ? stack.getTagCompound()
            .getInteger(TOTAL) : 0;
    }

    public static int paidCount(ItemStack stack) {
        return contents(stack).stream()
            .mapToInt(item -> item.stackSize)
            .sum();
    }

    public boolean complete(ItemStack stack) {
        return sealed(stack) && !displayOnly(stack)
            && stack.stackSize == 1
            && quantity(stack) > 0
            && quantity(stack) <= controller.getMaxStackSize()
            && size(stack) == size
            && ItemStack.areItemStacksEqual(controller, controller(stack))
            && missing(stack).isEmpty();
    }

    public List<ItemStack> missing(ItemStack stack) {
        var paid = contents(stack);
        List<ItemStack> result = new ArrayList<>();
        for (ItemStack material : materials) {
            ItemStack present = find(paid, material);
            int count = material.stackSize - (present == null ? 0 : present.stackSize);
            if (count > 0) {
                ItemStack required = material.copy();
                required.stackSize = count;
                result.add(required);
            }
        }
        return result;
    }

    /** Store the actual per-machine bill, so unloading still works after a structure definition changes. */
    ItemStack pack(int count) {
        ItemStack result = moduleStack(count);
        saveContents(result, materials);
        return result;
    }

    /** A recipe icon carries no paid materials and cannot be installed or redeemed. */
    public ItemStack preview(int count) {
        ItemStack result = moduleStack(count);
        result.getTagCompound()
            .setBoolean(PREVIEW, true);
        return result;
    }

    private ItemStack moduleStack(int count) {
        ItemStack result = new ItemStack(ItemLoader.sealedMachine);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setTag(CONTROLLER, controller.writeToNBT(new NBTTagCompound()));
        tag.setInteger(SETTING, size);
        tag.setInteger(TOTAL, totalBlocks);
        tag.setInteger(COUNT, count);
        result.setTagCompound(tag);
        return result;
    }

    private static ItemStack find(List<ItemStack> stacks, ItemStack type) {
        for (ItemStack stack : stacks) if (sameType(stack, type)) return stack;
        return null;
    }

    static boolean sameType(ItemStack left, ItemStack right) {
        return left.isItemEqual(right) && ItemStack.areItemStackTagsEqual(left, right);
    }

    public static List<ItemStack> contents(ItemStack stack) {
        List<ItemStack> items = new ArrayList<>();
        if (!sealed(stack) || !stack.hasTagCompound()) return items;
        NBTTagList list = stack.getTagCompound()
            .getTagList(MATERIALS, 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound tag = list.getCompoundTagAt(i);
            ItemStack item = ItemStack.loadItemStackFromNBT(tag);
            if (item == null || tag.getInteger(AMOUNT) <= 0) continue;
            item.stackSize = tag.getInteger(AMOUNT);
            items.add(item);
        }
        return items;
    }

    private static void saveContents(ItemStack result, List<ItemStack> paid) {
        NBTTagList list = new NBTTagList();
        for (ItemStack item : paid) {
            NBTTagCompound tag = item.writeToNBT(new NBTTagCompound());
            tag.setInteger(AMOUNT, item.stackSize);
            list.appendTag(tag);
        }
        result.getTagCompound()
            .setTag(MATERIALS, list);
    }

    private record Performance(long voltage, TooltipStats stats) {}
}
