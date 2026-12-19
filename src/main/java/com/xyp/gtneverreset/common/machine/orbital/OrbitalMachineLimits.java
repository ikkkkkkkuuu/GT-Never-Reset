package com.xyp.gtneverreset.common.machine.orbital;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.machine.basicMachine.Disassembler;
import com.xyp.gtneverreset.common.machine.multiblock.NexusSatelliteFactory;
import com.xyp.gtneverreset.common.machine.multiblock.PlatinumProcessingPlantController;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.common.recipe.gtneverreset.PlatinumProcessingRecipes;

import bartworks.common.tileentities.multis.MTECircuitAssemblyLine;
import bartworks.common.tileentities.multis.mega.MTEMegaChemicalReactorLegacy;
import bartworks.common.tileentities.multis.mega.MTEMegaOilCrackerLegacy;
import goodgenerator.api.recipe.GoodGeneratorRecipeMaps;
import goodgenerator.blocks.tileEntity.MTEComponentAssemblyLine;
import goodgenerator.blocks.tileEntity.MTEPreciseAssembler;
import goodgenerator.loader.Loaders;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.recipe.metadata.CentrifugeRecipeKey;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeConstants;
import gregtech.api.util.GTUtility;
import gregtech.common.misc.GTStructureChannels;
import gregtech.common.tileentities.machines.multi.MTEElectricBlastFurnace;
import gregtech.common.tileentities.machines.multi.MTEExothermicHearth;
import gregtech.common.tileentities.machines.multi.MTEFluidShaper;
import gregtech.common.tileentities.machines.multi.MTEIndustrialCentrifuge;
import gregtech.common.tileentities.machines.multi.MTELargeFluidExtractor;
import gregtech.common.tileentities.machines.multi.MTEMassSolidifier;
import gregtech.common.tileentities.machines.multi.MTEMegaChemicalReactor;
import gregtech.common.tileentities.machines.multi.MTEMegaOilCracker;
import gregtech.common.tileentities.machines.multi.compressor.MTEBlackHoleCompressor;
import gregtech.common.tileentities.machines.multi.compressor.MTEHIPCompressor;
import gregtech.common.tileentities.machines.multi.foundry.MTEExoFoundry;
import gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.processing.MTEIndustrialCentrifugeLegacy;
import gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.processing.MTEIndustrialDehydrator;
import gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.processing.advanced.MTEAdvEBF;
import gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.production.chemplant.MTEChemicalPlant;
import gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.production.mega.MTEMegaAlloyBlastSmelter;
import gtnhlanth.common.tileentity.MTETargetChamber;

/** Translate the limits of the paid structure into per-operation requirements for the wireless rack. */
final class OrbitalMachineLimits {

    private static final String TST = "com.Nxer.TwistSpaceTechnology.common.machine.";

    private OrbitalMachineLimits() {}

    static long voltage(IMetaTileEntity machine, List<ItemStack> materials, int glass) {
        if (machine instanceof MTEMegaChemicalReactor || machine instanceof MTEMegaChemicalReactorLegacy
            || machine instanceof MTEMegaOilCracker
            || machine instanceof MTEMegaOilCrackerLegacy
            || machine instanceof MTEFluidShaper
            || machine instanceof MTEMassSolidifier
            || machine instanceof MTELargeFluidExtractor
            || machine instanceof MTEExothermicHearth) {
            return voltageAt(glass);
        }
        if (machine instanceof MTEPreciseAssembler || machine instanceof MTEChemicalPlant) {
            // The machine casing's meta is the actual voltage index, including ULV = 0.
            int tier = -1;
            for (var part : materials) {
                int meta = part.getItemDamage();
                if (Block.getBlockFromItem(part.getItem()) == GregTechAPI.sBlockCasings1 && meta >= 0 && meta <= 9)
                    tier = tier < 0 ? meta : Math.min(tier, meta);
            }
            return tier >= VoltageIndex.UHV ? Long.MAX_VALUE : voltageAt(tier);
        }
        if (machine instanceof MTEExoFoundry) return GTValues.V[VoltageIndex.UEV];
        // Optional controllers are identified without loading classes from an absent addon.
        return switch (machine.getClass()
            .getName()) {
            case TST + "TST_BallLightning", TST + "GT_TileEntity_PhysicalFormSwitcher", TST + "TST_MegaMacerator", TST
                + "TST_SwelegfyrBlastFurnace", TST + "GT_TileEntity_MoleculeDeconstructor", TST
                    + "GTCM_CrystallineInfinitier" -> glass >= VoltageIndex.UMV ? Long.MAX_VALUE : voltageAt(glass);
            case TST + "TST_IndistinctTentacle" -> {
                long limit = 0;
                for (var part : materials)
                    if (Block.getBlockFromItem(part.getItem()) == Loaders.componentAssemblylineCasing)
                        limit = voltageAt(part.getItemDamage() + 2);
                yield limit;
            }
            case TST + "TST_ManufacturingCenter" -> {
                long limit = 0;
                for (var part : materials)
                    if (part.getItemDamage() >= VoltageIndex.IV && Block.getBlockFromItem(part.getItem())
                        .getClass()
                        .getName()
                        .equals("com.Nxer.TwistSpaceTechnology.common.block.meta.multiuse.BlockMultiUseCore"))
                        limit = voltageAt(part.getItemDamage());
                yield limit;
            }
            default -> OrbitalToolParts.voltage(machine, materials, glass);
        };
    }

    private static long voltageAt(int tier) {
        return tier < 0 ? 0 : GTValues.V[Math.min(tier, GTValues.V.length - 1)];
    }

    static boolean accepts(MachinePackage machine, RecipeMap<?> map, GTRecipe recipe, long power, int furnaceHeat) {
        var controller = GregTechAPI.METATILEENTITIES[machine.machineId()];
        int glass = machine.glassTier();
        int requiredGlass = recipe.getMetadataOrDefault(GTRecipeConstants.GLASS, 0);
        if (requiredGlass > 0 && glass < requiredGlass) return false;
        if (controller instanceof MTEComponentAssemblyLine
            && (glass < VoltageIndex.UV || machine.processingTier() < recipe.mSpecialValue)) return false;
        if (controller instanceof MTETargetChamber && glass < VoltageIndex.LuV) return false;
        if (controller instanceof MTEPreciseAssembler && glass < VoltageIndex.EV) return false;
        if (controller instanceof MTECircuitAssemblyLine) {
            if (glass < VoltageIndex.EV) return false;
            if (map == bartworks.API.recipe.BartWorksRecipeMaps.circuitAssemblyLineRecipes
                && !machine.matchesImprint(recipe.mSpecialItems)) return false;
            if (map == RecipeMaps.circuitAssemblerRecipes
                && (machine.channelValue(GTStructureChannels.STRUCTURE_LENGTH.get()) < 5 || recipe.mEUt > power / 4))
                return false;
        }
        if (map == GoodGeneratorRecipeMaps.preciseAssemblerRecipes) {
            int tier = controller instanceof NexusSatelliteFactory ? 4 : machine.processingTier();
            if (tier
                < recipe.getMetadataOrDefault(GTRecipeConstants.PRECISE_ASSEMBLER_CASING_TIER, recipe.mSpecialValue))
                return false;
        } else if (recipe.getMetadataOrDefault(GTRecipeConstants.PRECISE_ASSEMBLER_CASING_TIER, 0) > 0) return false;
        if (controller instanceof Disassembler disassembler && disassembler.mTier < recipe.mSpecialValue) return false;
        int compression = recipe.getMetadataOrDefault(GTRecipeConstants.COMPRESSION_TIER, 0);
        if (compression > 0 && !(controller instanceof MTEBlackHoleCompressor)
            && !(controller instanceof MTEHIPCompressor && compression <= 1)) return false;
        if ((controller instanceof MTEIndustrialCentrifuge || controller instanceof MTEIndustrialCentrifugeLegacy)
            && recipe.getMetadataOrDefault(CentrifugeRecipeKey.INSTANCE, false)) return false;
        if (controller instanceof MTEMegaAlloyBlastSmelter) return glass >= GTUtility.getTier(recipe.mEUt);

        int required = recipe.getMetadataOrDefault(GTRecipeConstants.COIL_HEAT, 0);
        if (map == RecipeMaps.blastFurnaceRecipes || map == RecipeMaps.vacuumFurnaceRecipes
            || map == RecipeMaps.plasmaForgeRecipes
            || map == gtnhlanth.api.recipe.LanthanidesRecipeMaps.digesterRecipes
            || controller instanceof MTEIndustrialDehydrator
            || controller instanceof MTEAdvEBF) required = Math.max(required, recipe.mSpecialValue);
        int available = furnaceHeat;
        if (controller instanceof MTEElectricBlastFurnace || controller instanceof MTEExothermicHearth
            || controller instanceof PlatinumProcessingPlantController) {
            int tier = controller instanceof MTEExothermicHearth ? GTUtility.getTierExtended(power)
                : GTUtility.getTier(power);
            available += MTEElectricBlastFurnace.HEAT_PER_VOLTAGE_TIER
                * (tier - MTEElectricBlastFurnace.BASE_TIER_FOR_HEAT_INCREASE);
        }
        if (required > 0 && available < required) return false;
        if (map == GTNRRecipeMaps.PLATINUM_PROCESSING) {
            int station = recipe.getMetadataOrDefault(PlatinumProcessingRecipes.STATION, -1);
            if (station < 0 || station >= PlatinumProcessingRecipes.STATION_COUNT
                || recipe.getMetadataOrDefault(PlatinumProcessingRecipes.RING_REQUIREMENT, 1)
                    > machine.channelValue(PlatinumProcessingPlantController.RING_COUNT_CHANNEL)
                || recipe.getMetadataOrDefault(PlatinumProcessingRecipes.DIGESTER_HEAT, 0) > machine.heat())
                return false;
        }
        return true;
    }
}
