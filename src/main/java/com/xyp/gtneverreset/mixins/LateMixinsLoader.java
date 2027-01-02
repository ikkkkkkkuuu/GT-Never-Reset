package com.xyp.gtneverreset.mixins;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import com.gtnewhorizon.gtnhmixins.ILateMixinLoader;
import com.gtnewhorizon.gtnhmixins.LateMixin;
import com.xyp.gtneverreset.asm.PatternRecipeCallTransformer;
import com.xyp.gtneverreset.compat.ae2thing.AE2ThingCompat;
import com.xyp.gtnrlib.mod.ModList;

import cpw.mods.fml.relauncher.FMLLaunchHandler;

@LateMixin
public final class LateMixinsLoader implements ILateMixinLoader {

    @Override
    public String getMixinConfig() {
        return "mixins.gtneverreset.late.json";
    }

    @Override
    public List<String> getMixins(Set<String> loadedMods) {
        List<String> mixins = new ArrayList<>();
        if (loadedMods.contains(ModList.Botania.ID)) {
            mixins.add("botania.UniversalWandGaiaAccess");
            mixins.add("botania.PetalApothecaryAccessor");
        }
        if (cpw.mods.fml.relauncher.FMLLaunchHandler.side()
            .isClient() && loadedMods.contains("duradisplay")) mixins.add("client.UniversalWandChargeOverlayMixin");
        if (loadedMods.contains(ModList.ModIds.ENDER_IO)) {
            mixins.add("enderio.UniversalWandLongDistanceTravelMixin");
            mixins.add("enderio.UniversalWandTeleportStaffMixin");
        }
        if (loadedMods.contains("Avaritia")) {
            mixins.add("avaritia.InfinityChestFlightMixin");
        }
        if (loadedMods.contains(ModList.ModIds.SPICE_OF_LIFE)) {
            mixins.add("spiceoflife.MixinFoodModifier");
        }
        if (loadedMods.contains(ModList.ModIds.CROPSNH)) {
            mixins.add("cropsnh.MixinIndustrialFarmPower");
            mixins.add("cropsnh.MixinMutationLoader");
            mixins.add("cropsnh.MixinMutationRegistry");
            mixins.add("cropsnh.MixinSeedStats");
            mixins.add("cropsnh.MixinSubSoilRequirement");
            mixins.add("cropsnh.MixinTileEntityCropSticks");
            if (loadedMods.contains(ModList.ModIds.THAUMCRAFT)) {
                mixins.add("thaumcraft.PrismaticFruitAspectsMixin");
            }
        }
        if (loadedMods.contains(ModList.ModIds.BLOOD_MAGIC)) {
            mixins.add("bloodmagic.MixinPackagedBloodAltar");
            mixins.add("bloodmagic.MixinPackagedBloodAlchemy");
            mixins.add("bloodmagic.BloodMeteorImpactMixin");
            mixins.add("bloodmagic.BloodMeteorPlacementMixin");
        }
        if (loadedMods.contains(ModList.ModIds.THAUMCRAFT) && loadedMods.contains(ModList.Botania.ID)) {
            mixins.add("thaumcraft.SunwellArcaneWorkbenchMixin");
        }
        if (loadedMods.contains(ModList.ModIds.THAUMCRAFT)
            && loadedMods.contains(ModList.ModIds.APPLIED_ENERGISTICS_2)) {
            mixins.add("thaumcraft.MixinPackagedEssentiaHandler");
            mixins.add("thaumcraft.MixinPackagedInfusionSource");
            mixins.add("thaumcraft.MixinPackagedInfusionPedestal");
            mixins.add("thaumcraft.MixinPackagedCrucible");
            if (loadedMods.contains(ModList.ModIds.THAUMIC_ENERGISTICS)
                && loadedMods.contains(ModList.ModIds.GREGTECH)) {
                mixins.add("thaumcraft.VaultScanPrerequisitesMixin");
                mixins.add("thaumcraft.VaultScanRecipesMixin");
                mixins.add("thaumicenergistics.CellMicroscopeScanTargetAccessor");
                mixins.add("thaumicenergistics.CellMicroscopeVaultMixin");
            }
        }
        if (loadedMods.contains(ModList.ModIds.GREGTECH)) {
            if (FMLLaunchHandler.side()
                .isClient() && loadedMods.contains("blockrenderer6343")) {
                mixins.add("blockrenderer.HeatingCoilScanMixin");
                mixins.add("blockrenderer.PlatinumGatePreviewSliderMixin");
            }
            PatternRecipeCallTransformer.register();
            mixins.add("gregtech.ProjectorItemMachinesMixin");
            mixins.add("gregtech.ProjectorFormationPauseMixin");
            mixins.add("gregtech.UniversalWandAssemblyAccelerationMixin");
            mixins.add("gregtech.UniversalWandBasicAccelerationEnergyMixin");
            mixins.add("gregtech.UniversalWandMultiAccelerationEnergyMixin");
            mixins.add("gregtech.UniversalWandResearchAccelerationMixin");
            mixins.add("gregtech.BrickedBlastFurnaceAutomationMixin");
            mixins.add("gregtech.CleanroomRequirementMixin");
            mixins.add("gregtech.OverloadedMachineConfigurationMixin");
            mixins.add("gregtech.BasicMachineMoldGuiMixin");
            if (FMLLaunchHandler.side()
                .isClient()) {
                mixins.add("gregtech.ModifySomeConfigs");
            }
            mixins.add("gregtech.ToolCraftingDurabilityMixin");
            mixins.add("gregtech.WirelessPowerReceiverMixin");
            mixins.add("gregtech.wireless.WirelessComputationConnectorMixin");
            mixins.add("gregtech.wireless.WirelessComputationInputMixin");
            mixins.add("gregtech.wireless.WirelessComputationModuleAccessor");
            mixins.add("gregtech.wireless.WirelessComputationOutputMixin");
            mixins.add("gregtech.wireless.WirelessComputationRemovalMixin");
            mixins.add("gregtech.wireless.WirelessComputationUsageAccessor");
            if (loadedMods.contains(ModList.ModIds.MATTER_MANIPULATOR)) {
                mixins.add("matterManipulator.MixinPendingBlockWirelessPower");
                mixins.add("matterManipulator.MixinPendingBuildWirelessPower");
                if (LateMixinsLoader.class.getResource(
                    "/com/recursive_pineapple/matter_manipulator/common/building/fsm/FSMBuild.class") != null) {
                    mixins.add("matterManipulator.MixinFSMBuildWirelessPower");
                }
                mixins.add("matterManipulator.MixinPendingMoveWirelessPower");
                mixins.add("matterManipulator.MixinPendingMoveLifeGeneratorCell");
            }
            mixins.add("gregtech.AssemblyLineDataAccessMixin");
            mixins.addAll(
                Arrays.asList(
                    "gregtech.RecipeSpeedMixin",
                    "gregtech.SteamFurnaceSpeedMixin",
                    "gregtech.ScannerSpeedMixin",
                    "gregtech.AssemblyLineSpeedMixin",
                    "gregtech.NanochipModuleSpeedMixin",
                    "gregtech.PurificationPlantSpeedMixin",
                    "gregtech.ExtremeEntityCrusherSpeedMixin",
                    "gregtech.ThermalBoilerSpeedMixin",
                    "gregtech.FurnaceBackendMixin",
                    "gregtech.BasicMachineOutputMixin"));
            mixins.add("gregtech.OverclockCalculatorAccessorMixin");
            mixins.add("gregtech.AutoStructureTooltipMixin");
            mixins.add("gregtech.MultiblockRecipeOutputDisplayMixin");
            mixins.add("gregtech.MachineStorageHarvestMixin");
            mixins.add("gregtech.MEInputHatchElementMixin");
            mixins.add("gregtech.MEInputAssemblyMultiblockMixin");
            mixins.add("gregtech.MEInputCatalystsMixin");
            mixins.add("gregtech.PatternRecipeProcessingMixin");
            if (LateMixinsLoader.class.getResource("/gregtech/api/util/LongFluidStack.class") == null) {
                mixins.add("gregtech.StockingHatchRecipeMixin");
                mixins.add("gregtech.StockingHatchRecipeLockMixin");
            }
            mixins.add("gregtech.PatternInputFallbackMixin");
            mixins.add("gregtech.RecipeLookupMixin");
            mixins.add("gregtech.RecipeMapLookupAccessor");
            mixins.add("gregtech.MultiblockProcessingAccessor");
            mixins.add("gregtech.CraftingMonitorHatchAccessor");
            mixins.add("gregtech.CircuitAssemblyLinePatternModeMixin");
            mixins.add("gregtech.PatternMEOutputMultiblockMixin");
            mixins.add("gregtech.PatternMEFluidVoidProtectionMixin");
            mixins.add("gregtech.PatternNetworkInputMixin");
            mixins.add("gregtech.PatternAssemblyControllerNameMixin");
            mixins.add("gregtech.wireless.MixinWirelessControllerVersion");
            mixins.add("gregtech.wireless.MixinWirelessHatchOwner");
        }
        if (loadedMods.contains(ModList.ModIds.STRUCTURE_LIB)) {
            mixins.add("structurelib.ProjectorFluidSimulationMixin");
            mixins.add("structurelib.ProjectorTraversalMixin");
            mixins.add("structurelib.TooltipLazyStructureElementMixin");
        }
        if (loadedMods.contains(ModList.ModIds.APPLIED_ENERGISTICS_2)) {
            AE2ThingCompat.detectFluidSubstitution(loadedMods);
            if (!AE2ThingCompat.ownsFluidSubstitution()) {
                mixins.add("appliedenergistics2.fluid.FluidPatternMixin");
                mixins.add("appliedenergistics2.fluid.FluidPatternEncodingMixin");
                mixins.add("appliedenergistics2.fluid.FluidPatternLoadMixin");
                mixins.add("appliedenergistics2.fluid.FluidPatternContainerMixin");
                mixins.add("appliedenergistics2.fluid.PartFluidSettingsMixin");
                mixins.add("appliedenergistics2.fluid.WirelessFluidSettingsMixin");
                mixins.add("appliedenergistics2.fluid.FluidCraftingContextMixin");
                mixins.add("appliedenergistics2.fluid.FluidCraftingTaskMixin");
                mixins.add("appliedenergistics2.fluid.FluidInterfaceDispatchMixin");
                mixins.add("appliedenergistics2.fluid.FluidMolecularAssemblerMixin");
                if (loadedMods.contains(ModList.ModIds.GREGTECH)) {
                    mixins.add("gregtech.FluidLargeMolecularAssemblerMixin");
                }
                if (FMLLaunchHandler.side()
                    .isClient()) {
                    mixins.add("appliedenergistics2.fluid.FluidPatternGuiMixin");
                    mixins.add("appliedenergistics2.fluid.FluidPatternSlotMixin");
                    mixins.add("appliedenergistics2.fluid.FluidPatternTooltipMixin");
                }
            }
            if (loadedMods.contains(ModList.NeoEcoAEExtension.ID) && loadedMods.contains(ModList.GTNotLeisure.ID)
                && loadedMods.contains(ModList.ModIds.GREGTECH)
                && LateMixinsLoader.class.getResource(
                    "/cn/dancingsnow/neoecoae/platform/ae2/crafting/ECONativeBatchDispatch.class") != null) {
                mixins.add("neoecoae.NeoEcoAssemblerSizeMixin");
            }
            if (loadedMods.contains(ModList.NeoEcoAEExtension.ID) && loadedMods.contains(ModList.ModIds.GREGTECH)
                && LateMixinsLoader.class.getResource(
                    "/cn/dancingsnow/neoecoae/compat/gtnr/upload/CrossRecipePatternUpload.class") != null) {
                mixins.add("neoecoae.NeoEcoPatternContextMixin");
                mixins.add("neoecoae.NeoEcoInterfaceTargetMixin");
                mixins.add("neoecoae.NeoEcoTargetSelectorMixin");
                mixins.add("neoecoae.NeoEcoUploadSessionMixin");
                mixins.add("neoecoae.NeoEcoMirrorMixin");
            }
            if (loadedMods.contains(ModList.ModIds.GREGTECH) && loadedMods.contains("modularui2")) {
                mixins.add("modularui2.CraftingMonitorGuiReachMixin");
            }
            if (loadedMods.contains("structurecompat")) {
                mixins.add("structurecompat.WirelessTerminalRangeMixin");
            }
            if (!loadedMods.contains(ModList.ModIds.AE2_CONVENIENCE_FEATURES)) {
                mixins.add("appliedenergistics2.CraftingCompletionMixin");
                if (loadedMods.contains(ModList.NeoEcoAEExtension.ID)) {
                    mixins.add("neoecoae.NeoEcoCraftingCompletionMixin");
                }
            }
            if (loadedMods.contains(ModList.ModIds.MATTER_MANIPULATOR)) {
                mixins.addAll(
                    Arrays.asList(
                        "matterManipulator.MixinPendingBlockWireless",
                        "matterManipulator.MixinPendingBuildWireless",
                        "matterManipulator.MixinPendingMoveWireless"));
            }
            mixins.addAll(
                Arrays.asList(
                    "appliedenergistics2.wireless.AccessorTileController",
                    "appliedenergistics2.wireless.MixinWirelessGridNode",
                    "appliedenergistics2.wireless.MixinWirelessInterfaceName",
                    "appliedenergistics2.wireless.MixinWirelessPartPlacement",
                    "appliedenergistics2.wireless.MixinWirelessPathGridCache",
                    "appliedenergistics2.wireless.MixinWirelessPathingCalculation",
                    "appliedenergistics2.wireless.MixinWirelessVisualiserTool",
                    "appliedenergistics2.DualityInterfaceMixin",
                    "appliedenergistics2.MixinCraftingCPUClusterFollow",
                    "appliedenergistics2.ItemEncodedPatternMixin",
                    "appliedenergistics2.ExtractItemTaskMixin",
                    "appliedenergistics2.FuzzyItemListMixin",
                    "appliedenergistics2.StockIOCellSaveMixin",
                    "appliedenergistics2.WirelessCraftingPreviewMixin",
                    "appliedenergistics2.PatternMultiplierHelperMixin",
                    "appliedenergistics2.MatrixWildcardPatternOptimizationMixin"));
            mixins.addAll(
                Arrays.asList(
                    "appliedenergistics2.quantum.AccessorOptimizePattern",
                    "appliedenergistics2.quantum.AccessorPacketCraftingTreeData",
                    "appliedenergistics2.quantum.MixinContainerCraftConfirm",
                    "appliedenergistics2.quantum.MixinContainerOptimizePatterns",
                    "appliedenergistics2.quantum.MixinCraftingCPUClusterQuantumJob",
                    "appliedenergistics2.quantum.MixinCraftingCPUStatus"));
            if (loadedMods.contains(ModList.ModIds.GREGTECH)) {
                mixins.addAll(
                    Arrays.asList(
                        "appliedenergistics2.compact.MixinCraftingGridCache",
                        "appliedenergistics2.compact.MixinCraftingCPUCluster",
                        "appliedenergistics2.compact.MixinInventoryCrafting",
                        "appliedenergistics2.compact.AccessorTaskProgress",
                        "appliedenergistics2.compact.AccessorSessionCraftCount",
                        "appliedenergistics2.compact.AccessorCraftingItemList",
                        "appliedenergistics2.compact.CompactCraftingEnergyMixin",
                        "appliedenergistics2.compact.MatrixCraftingContextMixin",
                        "appliedenergistics2.compact.MatrixCraftingResolverMixin",
                        "appliedenergistics2.compact.MatrixInterfaceTerminalVisibilityMixin",
                        "appliedenergistics2.compact.MatrixPatternPersistenceMixin"));
                mixins.add("appliedenergistics2.LargeInterfaceTerminalRowsMixin");
                mixins.add("gregtech.MEOutputAssemblyMultiblockMixin");
                mixins.add("gregtech.MEOutputAssemblyHatchElementMixin");
                if (loadedMods.contains(ModList.GTPlusPlus.ID)) {
                    mixins.add("gregtech.MEOutputAssemblyGTPPMixin");
                }
                mixins.add("gregtech.BasicMachineStockIOMixin");
                mixins.add("gregtech.BufferedRecipeQueryMixin");
                mixins.add("gregtech.BasicGeneratorStockIOMixin");
                mixins.add("appliedenergistics2.MTEHatchCraftingInputMEMixin");
                mixins.add("gregtech.PatternAssemblyDispatchMixin");
            }
        }
        if (!FMLLaunchHandler.side()
            .isClient() || !loadedMods.contains(ModList.ModIds.APPLIED_ENERGISTICS_2)) {
            return mixins;
        }
        if (!loadedMods.contains(ModList.ModIds.AE2_CONVENIENCE_FEATURES)) {
            mixins.add("appliedenergistics2.CraftingCompletionItemRepoMixin");
            mixins.add("appliedenergistics2.CraftingCompletionTerminalMixin");
        }
        mixins.addAll(
            Arrays.asList(
                "appliedenergistics2.wireless.MixinWirelessVisualiserRender",
                "appliedenergistics2.TerminalInventorySortMixin",
                "appliedenergistics2.TerminalSearchCacheMixin",
                "appliedenergistics2.CraftingMonitorGuiMixin",
                "appliedenergistics2.AccessorAEBaseGui",
                "appliedenergistics2.AccessorGuiScrollbar",
                "appliedenergistics2.AccessorGuiMEMonitorable",
                "appliedenergistics2.AccessorGuiPatternTerm",
                "appliedenergistics2.AccessorContainerMEMonitorable",
                "appliedenergistics2.WirelessCraftingSlotSyncMixin",
                "appliedenergistics2.MixinGuiCraftingTerm",
                "appliedenergistics2.InterfaceEntryViewportAccessor",
                "appliedenergistics2.InterfaceTerminalViewportMixin",
                "appliedenergistics2.InterfaceEntryRowFilterMixin",
                "appliedenergistics2.InterfaceSectionRowFilterMixin",
                "appliedenergistics2.InterfaceTerminalRowFilterMixin",
                "appliedenergistics2.QuickEncodingPatternButtonMixin",
                "appliedenergistics2.QuickEncodingStorageSearchMixin",
                "appliedenergistics2.QuickEncodingTerminalSlotMixin",
                "appliedenergistics2.QuickTerminalButtonTextureMixin",
                "appliedenergistics2.QuickTerminalTabButtonTextureMixin",
                "appliedenergistics2.QuickTerminalTypeButtonTextureMixin"));
        mixins.addAll(
            Arrays.asList(
                "appliedenergistics2.quantum.MixinGuiCraftAmount",
                "appliedenergistics2.quantum.MixinGuiCraftConfirm",
                "appliedenergistics2.quantum.MixinGuiCraftingTree"));
        mixins.add("appliedenergistics2.LargeInterfaceTerminalEntryMixin");
        if (loadedMods.contains(ModList.AE2Thing.ID)) {
            mixins.add("ae2thing.KeybindLoaderMixin");
        }
        if (loadedMods.contains("wtct")) {
            mixins.add("wtct.KeybindLoaderMixin");
            mixins.add("wtct.BlockPickerKeyHandlerMixin");
        }
        if (loadedMods.contains(ModList.ModIds.NOT_ENOUGH_ITEMS)) {
            mixins.add("nei.TerminalPanelWidgetMixin");
            mixins.add("nei.TerminalBookmarkPanelMixin");
            mixins.add("nei.TerminalBookmarkSlotMixin");
            mixins.add("nei.TerminalRecipeIngredientMixin");
        }
        return mixins;
    }
}
