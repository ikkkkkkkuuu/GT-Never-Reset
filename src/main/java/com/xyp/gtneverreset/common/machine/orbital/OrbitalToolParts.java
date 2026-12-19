package com.xyp.gtneverreset.common.machine.orbital;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import com.gtnewhorizon.structurelib.structure.IChannelDefinition;
import com.xyp.gtneverreset.api.machine.MultiblockTooltipSource.TooltipStats;

import gregtech.api.GregTechAPI;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.util.GTUtility;
import gregtech.api.util.GlassTier;
import gregtech.common.tileentities.machines.multi.MTEIndustrialCuttingMachine;
import gregtech.common.tileentities.machines.multi.MTEIndustrialElectromagneticSeparator;
import gregtech.common.tileentities.machines.multi.MTEIndustrialLaserEngraver;
import tectech.thing.metaTileEntity.hatch.MTEHatchDynamoTunnel;

/** Paid, replaceable machine parts which are not selectable through the structure's own channels. */
final class OrbitalToolParts {

    private static final String BLADE = "sawblade";
    private static final String MAGNET = "electromagnet";
    private static final String SOURCE = "laser_source";
    private static final String POWER = "laser_power";
    private static final List<Tool> BLADES = List.of(
        new Tool(ItemList.T1Sawblade, GTValues.V[VoltageIndex.LuV], 2, 2.5, 0.9),
        new Tool(ItemList.T2Sawblade, GTValues.V[VoltageIndex.UV], 3, 3, 0.8),
        new Tool(ItemList.T3Sawblade, GTValues.V[VoltageIndex.UEV], 4, 3.5, 0.7),
        new Tool(ItemList.T4Sawblade, Long.MAX_VALUE, 6, 4.5, 0.6));
    private static final List<Tool> MAGNETS = List.of(
        new Tool(ItemList.Electromagnet_Iron, Long.MAX_VALUE, 8, 1.1, 0.8),
        new Tool(ItemList.Electromagnet_Steel, Long.MAX_VALUE, 24, 1.25, 0.75),
        new Tool(ItemList.Electromagnet_Neodymium, Long.MAX_VALUE, 48, 1.5, 0.7),
        new Tool(ItemList.Electromagnet_Samarium, Long.MAX_VALUE, 96, 2, 0.6),
        new Tool(ItemList.Electromagnet_Tengam, Long.MAX_VALUE, 256, 2.5, 0.5));

    private OrbitalToolParts() {}

    static boolean supports(IMetaTileEntity prototype, String key) {
        if (prototype instanceof MTEIndustrialCuttingMachine) return BLADE.equals(key);
        if (prototype instanceof MTEIndustrialElectromagneticSeparator) return MAGNET.equals(key);
        return prototype instanceof MTEIndustrialLaserEngraver && (SOURCE.equals(key) || POWER.equals(key));
    }

    static int settingLimit(IMetaTileEntity prototype) {
        if (prototype instanceof MTEIndustrialCuttingMachine) return BLADES.size();
        if (prototype instanceof MTEIndustrialElectromagneticSeparator) return MAGNETS.size();
        if (prototype instanceof MTEIndustrialLaserEngraver) return Lasers.MAX_SETTING;
        return 1;
    }

    static void configure(IMetaTileEntity prototype, int size, Map<String, Integer> values,
        Map<String, IChannelDefinition> channels, List<ItemStack> materials) {
        if (prototype instanceof MTEIndustrialCuttingMachine) {
            int index = selected(BLADE, size, BLADES.size(), values, channels);
            ItemStack blade = BLADES.get(index)
                .item()
                .get(1);
            if (!MTEIndustrialCuttingMachine.isValidSawblade(blade))
                throw new IllegalStateException("Missing sawblade");
            materials.removeIf(MTEIndustrialCuttingMachine::isValidSawblade);
            materials.add(blade);
        } else if (prototype instanceof MTEIndustrialElectromagneticSeparator) {
            int index = selected(MAGNET, size, MAGNETS.size(), values, channels);
            ItemStack magnet = MAGNETS.get(index)
                .item()
                .get(1);
            if (!MTEIndustrialElectromagneticSeparator.isValidElectromagnet(magnet))
                throw new IllegalStateException("Missing electromagnet");
            if (materials.stream()
                .noneMatch(ItemList.Hatch_Electromagnet::isStackEqual))
                materials.add(ItemList.Hatch_Electromagnet.get(1));
            materials.removeIf(MTEIndustrialElectromagneticSeparator::isValidElectromagnet);
            materials.add(magnet);
        } else if (prototype instanceof MTEIndustrialLaserEngraver) {
            // With no override, follow the projector but do not choose a source above the actual glass.
            int tier = Math.min(size, supportedSources(materials));
            int index = selected(SOURCE, tier, Lasers.BY_TIER.size(), values, channels);
            var sources = Lasers.BY_TIER.get(index);
            int power = selected(POWER, size, sources.size(), values, channels);
            materials.removeIf(stack -> source(stack) != null);
            materials.add(
                sources.get(power)
                    .getStackForm(1));
        }
    }

    private static int selected(String key, int fallback, int maximum, Map<String, Integer> values,
        Map<String, IChannelDefinition> channels) {
        var definition = IChannelDefinition.bounded(key, 1, maximum);
        channels.put(key, definition);
        int value = values.getOrDefault(key, fallback);
        int normalized = definition.normalizeValue(value);
        // A lower voltage source can have fewer amperage options. Record the selected physical part.
        if (values.containsKey(key) && value != normalized) values.put(key, normalized);
        return normalized - 1;
    }

    private static int supportedSources(List<ItemStack> materials) {
        int glass = Integer.MAX_VALUE;
        for (var stack : materials) {
            Integer tier = GlassTier.getGlassBlockTier(Block.getBlockFromItem(stack.getItem()), stack.getItemDamage());
            if (tier != null) glass = Math.min(glass, tier);
        }
        int count = 0;
        for (var sources : Lasers.BY_TIER) {
            if (sources.get(0).mTier > glass) break;
            count++;
        }
        return Math.max(1, count);
    }

    static long voltage(IMetaTileEntity prototype, List<ItemStack> materials, int glassTier) {
        if (prototype instanceof MTEIndustrialCuttingMachine) {
            var blade = tool(materials, BLADES);
            return blade == null ? 0 : blade.voltage();
        }
        if (prototype instanceof MTEIndustrialElectromagneticSeparator) {
            if (materials.stream()
                .noneMatch(ItemList.Hatch_Electromagnet::isStackEqual)) return 0;
            return tool(materials, MAGNETS) == null ? 0 : Long.MAX_VALUE;
        }
        if (prototype instanceof MTEIndustrialLaserEngraver) {
            var source = laser(materials);
            if (source == null || glassTier < source.mTier) return 0;
            int tier = (int) source.getOutputTier();
            return tier >= VoltageIndex.UXV ? Long.MAX_VALUE : GTValues.V[tier + 1];
        }
        return Long.MAX_VALUE;
    }

    static TooltipStats performance(IMetaTileEntity prototype, List<ItemStack> materials, long voltage) {
        boolean cutter = prototype instanceof MTEIndustrialCuttingMachine;
        if (cutter || prototype instanceof MTEIndustrialElectromagneticSeparator) {
            var tool = tool(materials, cutter ? BLADES : MAGNETS);
            if (tool == null || voltage <= 0) return new TooltipStats(0, 1, 1, false);
            int tier = cutter ? GTUtility.getTier(Math.min(voltage, tool.voltage())) : 1;
            return new TooltipStats(tool.parallels() * tier, tool.speed(), tool.energy(), false);
        }
        if (prototype instanceof MTEIndustrialLaserEngraver) {
            var source = laser(materials);
            int parallels = source == null ? 0 : (int) Math.cbrt(source.maxAmperesOut());
            return new TooltipStats(parallels, 3.5, 0.8, false);
        }
        return null;
    }

    private static Tool tool(List<ItemStack> materials, List<Tool> choices) {
        for (var stack : materials) {
            for (var tool : choices) if (tool.item()
                .isStackEqual(stack, false, true)) return tool;
        }
        return null;
    }

    static String rating(String key, List<ItemStack> materials) {
        if (!SOURCE.equals(key) && !POWER.equals(key)) return "";
        var part = laser(materials);
        if (part == null) return "";
        return SOURCE.equals(key) ? GTValues.VN[part.mTier] : part.maxAmperesOut() + " A";
    }

    private static MTEHatchDynamoTunnel laser(List<ItemStack> materials) {
        for (var stack : materials) {
            var source = source(stack);
            if (source != null) return source;
        }
        return null;
    }

    private static MTEHatchDynamoTunnel source(ItemStack stack) {
        if (stack.getItem() != Item.getItemFromBlock(GregTechAPI.sBlockMachines)) return null;
        int id = stack.getItemDamage();
        if (id < 0 || id >= GregTechAPI.METATILEENTITIES.length) return null;
        return GregTechAPI.METATILEENTITIES[id] instanceof MTEHatchDynamoTunnel source ? source : null;
    }

    private record Tool(ItemList item, long voltage, int parallels, double speed, double energy) {}

    /** Build the finite list lazily, after GT has registered its laser sources. */
    private static final class Lasers {

        private static final List<List<MTEHatchDynamoTunnel>> BY_TIER = sources();
        private static final int MAX_SETTING = BY_TIER.stream()
            .mapToInt(List::size)
            .max()
            .orElse(1);

        private static List<List<MTEHatchDynamoTunnel>> sources() {
            var tiers = new TreeMap<Integer, List<MTEHatchDynamoTunnel>>();
            for (var machine : GregTechAPI.METATILEENTITIES) {
                if (machine instanceof MTEHatchDynamoTunnel source && source.maxAmperesOut() > 0) {
                    tiers.computeIfAbsent((int) source.mTier, ignored -> new ArrayList<>())
                        .add(source);
                }
            }
            for (var tier : tiers.values()) tier.sort(Comparator.comparingLong(MTEHatchDynamoTunnel::maxAmperesOut));
            return List.copyOf(tiers.values());
        }
    }
}
