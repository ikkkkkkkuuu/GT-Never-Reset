package com.xyp.gtneverreset.common.machine.orbital;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import com.gtnewhorizon.structurelib.structure.IChannelDefinition;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.api.machine.MultiblockTooltipSource.TooltipStats;
import com.xyp.gtneverreset.common.machine.multiMachineBase.GTNRMultiBlockBase;
import com.xyp.gtneverreset.common.machine.multiblock.OrbitalRingController;
import com.xyp.gtneverreset.common.machine.multiblock.PlatinumProcessingPlantController;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipReader;
import com.xyp.gtneverreset.loader.ItemLoader;

import goodgenerator.api.recipe.GoodGeneratorRecipeMaps;
import goodgenerator.blocks.tileEntity.MTEComponentAssemblyLine;
import goodgenerator.blocks.tileEntity.MTEPreciseAssembler;
import goodgenerator.loader.Loaders;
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
import gregtech.common.misc.GTStructureChannels;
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
    private static final String CHANNELS = "structureChannels";
    private static final String PREVIEW = "displayOnly";
    private static final String COUNT = "machineCount";
    private static final String TOTAL = "total";
    private static final Map<Integer, Integer> PROJECTOR_LIMITS = new ConcurrentHashMap<>();

    private final ItemStack controller;
    private final int size;
    private final Map<String, IChannelDefinition> channels;
    private final List<String> channelNames;
    private final Map<String, Integer> channelValues;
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
        long voltage, HeatingCoilLevel coil, int glassTier, int casingTier, Map<String, IChannelDefinition> channels,
        Map<String, Integer> channelValues) {
        this.controller = controller;
        this.size = size;
        this.channels = channels;
        this.channelNames = channels.keySet()
            .stream()
            .sorted(java.util.Comparator.comparingInt(key -> key.equals("glass") ? 0 : key.equals("coil") ? 1 : 2))
            .toList();
        this.channelValues = Map.copyOf(channelValues);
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
        return inspect(stack, setting, Map.of());
    }

    public static MachinePackage inspect(ItemStack stack, int setting, Map<String, Integer> overrides) {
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
        Map<String, Integer> values = sealed(stack) ? channelValues(stack) : overrides;
        try {
            var maps = workable.getAvailableRecipeMaps()
                .stream()
                .filter(Objects::nonNull)
                .filter(MachinePackage::processingMap)
                .distinct()
                .toList();
            if (maps.isEmpty()) return null;
            if (machine instanceof MTEBasicMachine basic) {
                if (!values.isEmpty()) return null;
                return new MachinePackage(
                    controller,
                    1,
                    List.of(),
                    maps,
                    GTValues.V[basic.mTier],
                    HeatingCoilLevel.None,
                    -1,
                    -1,
                    Map.of(),
                    Map.of());
            }
            if (!(machine instanceof MTEEnhancedMultiBlockBase<?>multiblock)) return null;
            List<ItemStack> materials = new ArrayList<>();
            HeatingCoilLevel coil = HeatingCoilLevel.None;
            int glassTier = -1, casingTier = -1;
            var configured = new LinkedHashMap<>(values);
            var structure = new LinkedHashMap<>(values);
            structure.keySet()
                .removeIf(key -> OrbitalToolParts.supports(machine, key));
            var plan = StructureTooltipReader.constructionPlan(multiblock, size, structure);
            for (ItemStack block : plan.materials()) {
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
            var channels = new LinkedHashMap<>(plan.channels());
            OrbitalToolParts.configure(machine, size, configured, channels, materials);
            long voltage = OrbitalMachineLimits.voltage(machine, materials, glassTier);
            return new MachinePackage(
                controller,
                size,
                materials,
                maps,
                voltage,
                coil,
                glassTier,
                casingTier,
                channels,
                configured);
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
        if (prototype instanceof MTEChemicalPlant)
            return Math.min(channelValue(GTStructureChannels.METAL_MACHINE_CASING.get()), 8) - 1;
        if (prototype instanceof MTEPreciseAssembler) {
            for (var part : materials) {
                Integer tier = MTEPreciseAssembler
                    .getCasingBlockTier(Block.getBlockFromItem(part.getItem()), part.getItemDamage());
                if (tier != null) return tier + 1;
            }
            return -1;
        }
        if (prototype instanceof MTEComponentAssemblyLine) {
            for (var stack : materials)
                if (Block.getBlockFromItem(stack.getItem()) == Loaders.componentAssemblylineCasing)
                    return stack.getItemDamage() + 1;
            return -1;
        }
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
                || prototype instanceof PlatinumProcessingPlantController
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

    boolean matchesImprint(Object required) {
        if (!(required instanceof ItemStack item) || !controller.hasTagCompound()) return false;
        String key = bartworks.common.tileentities.multis.MTECircuitAssemblyLine.IMPRINT_ID_KEY;
        var tag = controller.getTagCompound();
        if (!tag.hasKey(key, 3)) return false;
        var imprint = bartworks.API.enums.CircuitImprint.IMPRINT_LOOKUPS_BY_IDS.get(tag.getInteger(key));
        return imprint != null && gregtech.api.util.GTUtility.areStacksEqual(item, imprint.imprint.get(1));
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
        if (voltage <= 0) return null;
        Performance previous = lastPerformance;
        if (previous != null && previous.voltage() == voltage) return previous.stats();
        TooltipStats stats = null;
        if (!(GregTechAPI.METATILEENTITIES[machineId()] instanceof GTNRMultiBlockBase<?>machine)) {
            stats = OrbitalToolParts.performance(GregTechAPI.METATILEENTITIES[machineId()], materials, voltage);
            if (stats == null) stats = NativeMachinePerformance.read(this, voltage);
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

    public int settingLimit() {
        if (singleBlock()) return 1;
        return PROJECTOR_LIMITS.computeIfAbsent(machineId(), id -> {
            var prototype = (MTEEnhancedMultiBlockBase<?>) GregTechAPI.METATILEENTITIES[id];
            return Math.max(OrbitalToolParts.settingLimit(prototype), StructureTooltipReader.projectorLimit(prototype));
        });
    }

    public List<String> channelNames() {
        return channelNames;
    }

    public Map<String, Integer> channelValues() {
        return channelValues;
    }

    public int channelMinimum(String key) {
        return channels.get(key)
            .getMinimumValue();
    }

    public int channelLimit(String key) {
        int maximum = channels.get(key)
            .getMaximumValue();
        return maximum == Integer.MAX_VALUE ? MAX_SETTING : maximum;
    }

    int channelValue(String key) {
        int value = channelValues.getOrDefault(key, size);
        var definition = channels.get(key);
        return definition == null ? value : definition.normalizeValue(value);
    }

    /** Effective values are read from the paid parts; a projector index is not a GT voltage tier. */
    public String channelRating(String key) {
        int tier = switch (key) {
            case "glass" -> glassTier;
            case "component_casing" -> processingTier;
            case "machine_casing" -> casingTier - 1;
            default -> -1;
        };
        if (tier >= 0 && tier < GTValues.VN.length) return GTValues.VN[tier];
        if ("coil".equals(key) && heat() > 0) return heat() + " K";
        return OrbitalToolParts.rating(key, materials);
    }

    public static Map<String, Integer> channelValues(ItemStack stack) {
        if (!sealed(stack) || !stack.getTagCompound()
            .hasKey(CHANNELS, 10)) return Map.of();
        var data = stack.getTagCompound()
            .getCompoundTag(CHANNELS);
        Map<String, Integer> values = new LinkedHashMap<>();
        for (Object name : data.func_150296_c()) {
            String key = (String) name;
            values.put(key, data.getInteger(key));
        }
        return values;
    }

    public boolean singleBlock() {
        return GregTechAPI.METATILEENTITIES[machineId()] instanceof MTEBasicMachine;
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
            && channelValues.equals(channelValues(stack))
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
        if (!channelValues.isEmpty()) {
            var parameters = new NBTTagCompound();
            channelValues.forEach(parameters::setInteger);
            tag.setTag(CHANNELS, parameters);
        }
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
