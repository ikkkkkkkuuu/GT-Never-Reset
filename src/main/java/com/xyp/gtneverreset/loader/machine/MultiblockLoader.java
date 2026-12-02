package com.xyp.gtneverreset.loader.machine;

import net.minecraft.block.Block;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import com.gtnewhorizon.gtnhlib.util.AnimatedTooltipHandler;
import com.xyp.gtneverreset.common.machine.multiblock.ArcaneStarChartController;
import com.xyp.gtneverreset.common.machine.multiblock.AssemblerMatrix;
import com.xyp.gtneverreset.common.machine.multiblock.CrossRecipeElementReplicatorController;
import com.xyp.gtneverreset.common.machine.multiblock.EyeOfHarmonyController;
import com.xyp.gtneverreset.common.machine.multiblock.GtlQuantumComputerController;
import com.xyp.gtneverreset.common.machine.multiblock.HadronCatalyticRefinery;
import com.xyp.gtneverreset.common.machine.multiblock.HomogenyController;
import com.xyp.gtneverreset.common.machine.multiblock.KerrCompressorModule;
import com.xyp.gtneverreset.common.machine.multiblock.KerrErgosphereEngineController;
import com.xyp.gtneverreset.common.machine.multiblock.KerrExtractorModule;
import com.xyp.gtneverreset.common.machine.multiblock.LargeBeeBreeder;
import com.xyp.gtneverreset.common.machine.multiblock.LargeCropBreeder;
import com.xyp.gtneverreset.common.machine.multiblock.LargeFragmentWorldCollector;
import com.xyp.gtneverreset.common.machine.multiblock.LargeFurnace;
import com.xyp.gtneverreset.common.machine.multiblock.LargeOreProcessor;
import com.xyp.gtneverreset.common.machine.multiblock.LargeSteelKilnController;
import com.xyp.gtneverreset.common.machine.multiblock.LifeGeneratorController;
import com.xyp.gtneverreset.common.machine.multiblock.LightHunterSpaceStation;
import com.xyp.gtneverreset.common.machine.multiblock.MegaElectricBlastFurnace;
import com.xyp.gtneverreset.common.machine.multiblock.NexusSatelliteFactory;
import com.xyp.gtneverreset.common.machine.multiblock.PetrochemicalPlantController;
import com.xyp.gtneverreset.common.machine.multiblock.PlatinumProcessingPlantController;
import com.xyp.gtneverreset.common.machine.multiblock.QuantumComputer;
import com.xyp.gtneverreset.common.machine.multiblock.SingularityDataHub;
import com.xyp.gtneverreset.common.machine.multiblock.UniversalJointFactory;
import com.xyp.gtneverreset.common.machine.multiblock.WoodChemicalPlantController;
import com.xyp.gtneverreset.loader.BeyondTheStarsContentLoader;
import com.xyp.gtneverreset.loader.NuclearFuelContentLoader;
import com.xyp.gtneverreset.loader.NuclearPlantContentLoader;
import com.xyp.gtneverreset.loader.QuasarContentLoader;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;
import com.xyp.gtneverreset.utils.text.AnimatedText;
import com.xyp.gtnrlib.mod.ModList;

import gregtech.api.enums.Textures;
import gregtech.api.metatileentity.implementations.MTEEnhancedMultiBlockBase;
import gregtech.api.render.TextureFactory;
import gregtech.api.util.GTUtility;

public final class MultiblockLoader {

    public static void registry() {
        if (BeyondTheStarsContentLoader.isEnabled()) {
            registerBeyondTheStarsMultiblocks();
            QuasarContentLoader.registerMultiblocks();
            NuclearPlantContentLoader.registerMultiblocks();
            NuclearFuelContentLoader.registerMultiblocks();
        }
        register(
            GTNRItemList.LightHunterSpaceStation,
            new LightHunterSpaceStation(
                GTNRMachineID.LightHunterSpaceStation.id,
                "gtneverreset.light_hunter_station",
                StatCollector.translateToLocal("gtnr.machine.light_hunter.name")));
        registerSatellites();
        // #tr gtnr.machine.large_fragment_world_collector.name
        // # Large Fragment World Collector
        // # zh_CN 大型碎片世界采集器
        register(
            GTNRItemList.LargeFragmentWorldCollector,
            new LargeFragmentWorldCollector(
                GTNRMachineID.LargeFragmentWorldCollector.id,
                "gtneverreset.large_fragment_world_collector",
                StatCollector.translateToLocal("gtnr.machine.large_fragment_world_collector.name")));
        // #tr gtnr.machine.arcane_star_chart.name
        // # Arcanic Astrograph
        // # zh_CN 奥术星图
        register(
            GTNRItemList.ArcaneStarChart,
            new ArcaneStarChartController(
                GTNRMachineID.ArcaneStarChart.id,
                "gtneverreset.arcane_star_chart",
                StatCollector.translateToLocal("gtnr.machine.arcane_star_chart.name")));
        // #tr gtnr.machine.large_ore_processor.name
        // # Large Ore Processor
        // # zh_CN 大型矿石处理机
        register(
            GTNRItemList.LargeOreProcessor,
            new LargeOreProcessor(
                GTNRMachineID.LargeOreProcessor.id,
                "gtneverreset.large_ore_processor",
                StatCollector.translateToLocal("gtnr.machine.large_ore_processor.name")));
        // #tr gtnr.machine.large_furnace.name
        // # Large Furnace
        // # zh_CN 大型熔炉
        register(
            GTNRItemList.LargeFurnace,
            new LargeFurnace(
                GTNRMachineID.LargeFurnace.id,
                "gtneverreset.large_furnace",
                StatCollector.translateToLocal("gtnr.machine.large_furnace.name")));
        // #tr gtnr.machine.large_steel_kiln.name
        // # Large Steel Kiln
        // # zh_CN 大型炼钢窑
        register(
            GTNRItemList.LargeSteelKiln,
            new LargeSteelKilnController(
                GTNRMachineID.LargeSteelKiln.id,
                "gtneverreset.large_steel_kiln",
                StatCollector.translateToLocal("gtnr.machine.large_steel_kiln.name")));
        // #tr gtnr.machine.universal_joint_factory.name
        // # Universal Joint Factory
        // # zh_CN 通用联合工厂
        register(
            GTNRItemList.UniversalJointFactory,
            new UniversalJointFactory(
                GTNRMachineID.UniversalJointFactory.id,
                "gtneverreset.universal_joint_factory",
                StatCollector.translateToLocal("gtnr.machine.universal_joint_factory.name")));
        // #tr gtnr.machine.hadron_catalytic_refinery.name
        // # Hadron Catalytic Refinery
        // # zh_CN 强子流态催化精炼塔
        register(
            GTNRItemList.HadronCatalyticRefinery,
            new HadronCatalyticRefinery(
                GTNRMachineID.HadronCatalyticRefinery.id,
                "gtneverreset.hadron_catalytic_refinery",
                StatCollector.translateToLocal("gtnr.machine.hadron_catalytic_refinery.name")));
        // #tr gtnr.machine.petrochemical_plant.name
        // # Petrochemical Plant
        // # zh_CN 石化工厂
        register(
            GTNRItemList.PetrochemicalPlant,
            new PetrochemicalPlantController(
                GTNRMachineID.PetrochemicalPlant.id,
                "gtneverreset.petrochemical_plant",
                StatCollector.translateToLocal("gtnr.machine.petrochemical_plant.name")));
        // #tr gtnr.machine.wood_chemical_plant.name
        // # Wood Chemical Plant
        // # zh_CN 木化工厂
        register(
            GTNRItemList.WoodChemicalPlant,
            new WoodChemicalPlantController(
                GTNRMachineID.WoodChemicalPlant.id,
                "gtneverreset.wood_chemical_plant",
                StatCollector.translateToLocal("gtnr.machine.wood_chemical_plant.name")));
        // #tr gtnr.machine.life_generator.name
        // # Dandelifeon Generator
        // # zh_CN 启命英花发电机
        register(
            GTNRItemList.LifeGenerator,
            new LifeGeneratorController(
                GTNRMachineID.LifeGenerator.id,
                "gtneverreset.life_generator",
                StatCollector.translateToLocal("gtnr.machine.life_generator.name")));
        // #tr gtnr.machine.platinum_processing_plant.name
        // # Platinum Gate
        // # zh_CN 铂德之门
        register(
            GTNRItemList.PlatinumProcessingPlant,
            new PlatinumProcessingPlantController(
                GTNRMachineID.PlatinumProcessingPlant.id,
                "gtneverreset.platinum_processing_plant",
                StatCollector.translateToLocal("gtnr.machine.platinum_processing_plant.name")));
        // #tr gtnr.machine.quantum_computer.name
        // # Quantum Computer
        // # zh_CN 量子计算机
        register(
            GTNRItemList.QuantumComputer,
            new QuantumComputer(
                GTNRMachineID.QuantumComputer.id,
                "gtneverreset.quantum_computer",
                StatCollector.translateToLocal("gtnr.machine.quantum_computer.name")));
        // #tr gtnr.machine.gtl_quantum_computer.name
        // # Quantum Research Computer
        // # zh_CN 量子研究计算机
        register(
            GTNRItemList.GtlQuantumComputer,
            new GtlQuantumComputerController(
                GTNRMachineID.GtlQuantumComputer.id,
                "gtneverreset.gtl_quantum_computer",
                StatCollector.translateToLocal("gtnr.machine.gtl_quantum_computer.name")));
        // #tr gtnr.machine.assembler_matrix.name
        // # Assembler Matrix
        // # zh_CN 装配矩阵
        register(
            GTNRItemList.AssemblerMatrix,
            new AssemblerMatrix(
                GTNRMachineID.AssemblerMatrix.id,
                "gtneverreset.assembler_matrix",
                StatCollector.translateToLocal("gtnr.machine.assembler_matrix.name")));

        // #tr gtnr.machine.singularity_data_hub.name
        // # Vault
        // # zh_CN 保险库
        register(
            GTNRItemList.SingularityDataHub,
            new SingularityDataHub(
                GTNRMachineID.SingularityDataHub.id,
                "gtneverreset.singularity_data_hub",
                StatCollector.translateToLocal("gtnr.machine.singularity_data_hub.name")));
        boolean registerBreeders = !ModList.GTNotLeisure.isModLoaded();
        if (registerBreeders && ModList.CropsNH.isModLoaded()) {
            // #tr gtnr.machine.large_crop_breeder.name
            // # Large Crop Breeder
            // # zh_CN 大型作物杂交机
            register(
                GTNRItemList.LargeCropBreeder,
                new LargeCropBreeder(
                    GTNRMachineID.LargeCropBreeder.id,
                    "gtneverreset.large_crop_breeder",
                    StatCollector.translateToLocal("gtnr.machine.large_crop_breeder.name")));
        }
        if (registerBreeders && ModList.Forestry.isModLoaded()) {
            ItemStack beeCasing = LargeBeeBreeder.getCasingMaterial()
                .get(1);
            GTUtility.addTexturePage((byte) (LargeBeeBreeder.CASING_TEXTURE_ID >> 7));
            Textures.BlockIcons.setCasingTextureForId(
                LargeBeeBreeder.CASING_TEXTURE_ID,
                beeCasing != null && beeCasing.getItem() instanceof ItemBlock
                    ? TextureFactory.of(Block.getBlockFromItem(beeCasing.getItem()), beeCasing.getItemDamage())
                    : Textures.BlockIcons.getCasingTextureForId(10));
            // #tr gtnr.machine.large_bee_breeder.name
            // # Large Bee Breeder
            // # zh_CN 大型蜜蜂杂交机
            register(
                GTNRItemList.LargeBeeBreeder,
                new LargeBeeBreeder(
                    GTNRMachineID.LargeBeeBreeder.id,
                    "gtneverreset.large_bee_breeder",
                    StatCollector.translateToLocal("gtnr.machine.large_bee_breeder.name")));
        }
        // #tr gtnr.machine.mega_electric_blast_furnace.name
        // # Entrodynamically Phase Changer
        // # zh_CN 熵动力学相变发生器
        register(
            GTNRItemList.MegaElectricBlastFurnace,
            new MegaElectricBlastFurnace(
                GTNRMachineID.MegaElectricBlastFurnace.id,
                "gtneverreset.mega_electric_blast_furnace",
                StatCollector.translateToLocal("gtnr.machine.mega_electric_blast_furnace.name")));
        // #tr gtnr.machine.cross_recipe_element_replicator.name
        // # Cross-Recipe Element Replicator
        // # zh_CN 跨配方元素复制机
        register(
            GTNRItemList.CrossRecipeElementReplicator,
            new CrossRecipeElementReplicatorController(
                GTNRMachineID.CrossRecipeElementReplicator.id,
                "gtneverreset.cross_recipe_element_replicator",
                StatCollector.translateToLocal("gtnr.machine.cross_recipe_element_replicator.name")));
    }

    private static void registerSatellites() {
        // #tr gtnr.machine.metal_forming_satellite_mk1.name
        // # Metal Forming Satellite Mk I
        // # zh_CN 金属成型卫星 Mk I
        registerSatellite(
            GTNRItemList.MetalFormingSatelliteMkI,
            GTNRMachineID.MetalFormingSatelliteMkI,
            "gtnr.machine.metal_forming_satellite_mk1.name",
            0,
            0);
        // #tr gtnr.machine.metal_forming_satellite_mk2.name
        // # Metal Forming Satellite Mk II
        // # zh_CN 金属成型卫星 Mk II
        registerSatellite(
            GTNRItemList.MetalFormingSatelliteMkII,
            GTNRMachineID.MetalFormingSatelliteMkII,
            "gtnr.machine.metal_forming_satellite_mk2.name",
            0,
            1);
        // #tr gtnr.machine.metal_forming_satellite_mk3.name
        // # Metal Forming Satellite Mk III
        // # zh_CN 金属成型卫星 Mk III
        registerSatellite(
            GTNRItemList.MetalFormingSatelliteMkIII,
            GTNRMachineID.MetalFormingSatelliteMkIII,
            "gtnr.machine.metal_forming_satellite_mk3.name",
            0,
            2);
        // #tr gtnr.machine.metal_forming_satellite_mk4.name
        // # Metal Forming Satellite Mk IV
        // # zh_CN 金属成型卫星 Mk IV
        registerSatellite(
            GTNRItemList.MetalFormingSatelliteMkIV,
            GTNRMachineID.MetalFormingSatelliteMkIV,
            "gtnr.machine.metal_forming_satellite_mk4.name",
            0,
            3);
        // #tr gtnr.machine.mineral_processing_satellite_mk1.name
        // # Mineral Processing Satellite Mk I
        // # zh_CN 矿物处理卫星 Mk I
        registerSatellite(
            GTNRItemList.MineralProcessingSatelliteMkI,
            GTNRMachineID.MineralProcessingSatelliteMkI,
            "gtnr.machine.mineral_processing_satellite_mk1.name",
            1,
            0);
        // #tr gtnr.machine.mineral_processing_satellite_mk2.name
        // # Mineral Processing Satellite Mk II
        // # zh_CN 矿物处理卫星 Mk II
        registerSatellite(
            GTNRItemList.MineralProcessingSatelliteMkII,
            GTNRMachineID.MineralProcessingSatelliteMkII,
            "gtnr.machine.mineral_processing_satellite_mk2.name",
            1,
            1);
        // #tr gtnr.machine.mineral_processing_satellite_mk3.name
        // # Mineral Processing Satellite Mk III
        // # zh_CN 矿物处理卫星 Mk III
        registerSatellite(
            GTNRItemList.MineralProcessingSatelliteMkIII,
            GTNRMachineID.MineralProcessingSatelliteMkIII,
            "gtnr.machine.mineral_processing_satellite_mk3.name",
            1,
            2);
        // #tr gtnr.machine.mineral_processing_satellite_mk4.name
        // # Mineral Processing Satellite Mk IV
        // # zh_CN 矿物处理卫星 Mk IV
        registerSatellite(
            GTNRItemList.MineralProcessingSatelliteMkIV,
            GTNRMachineID.MineralProcessingSatelliteMkIV,
            "gtnr.machine.mineral_processing_satellite_mk4.name",
            1,
            3);
        // #tr gtnr.machine.fluid_processing_satellite_mk1.name
        // # Fluid Processing Satellite Mk I
        // # zh_CN 流体处理卫星 Mk I
        registerSatellite(
            GTNRItemList.FluidProcessingSatelliteMkI,
            GTNRMachineID.FluidProcessingSatelliteMkI,
            "gtnr.machine.fluid_processing_satellite_mk1.name",
            2,
            0);
        // #tr gtnr.machine.fluid_processing_satellite_mk2.name
        // # Fluid Processing Satellite Mk II
        // # zh_CN 流体处理卫星 Mk II
        registerSatellite(
            GTNRItemList.FluidProcessingSatelliteMkII,
            GTNRMachineID.FluidProcessingSatelliteMkII,
            "gtnr.machine.fluid_processing_satellite_mk2.name",
            2,
            1);
        // #tr gtnr.machine.fluid_processing_satellite_mk3.name
        // # Fluid Processing Satellite Mk III
        // # zh_CN 流体处理卫星 Mk III
        registerSatellite(
            GTNRItemList.FluidProcessingSatelliteMkIII,
            GTNRMachineID.FluidProcessingSatelliteMkIII,
            "gtnr.machine.fluid_processing_satellite_mk3.name",
            2,
            2);
        // #tr gtnr.machine.fluid_processing_satellite_mk4.name
        // # Fluid Processing Satellite Mk IV
        // # zh_CN 流体处理卫星 Mk IV
        registerSatellite(
            GTNRItemList.FluidProcessingSatelliteMkIV,
            GTNRMachineID.FluidProcessingSatelliteMkIV,
            "gtnr.machine.fluid_processing_satellite_mk4.name",
            2,
            3);
        // #tr gtnr.machine.assembly_satellite_mk1.name
        // # Assembly Satellite Mk I
        // # zh_CN 组装卫星 Mk I
        registerSatellite(
            GTNRItemList.AssemblySatelliteMkI,
            GTNRMachineID.AssemblySatelliteMkI,
            "gtnr.machine.assembly_satellite_mk1.name",
            3,
            0);
        // #tr gtnr.machine.assembly_satellite_mk2.name
        // # Assembly Satellite Mk II
        // # zh_CN 组装卫星 Mk II
        registerSatellite(
            GTNRItemList.AssemblySatelliteMkII,
            GTNRMachineID.AssemblySatelliteMkII,
            "gtnr.machine.assembly_satellite_mk2.name",
            3,
            1);
        // #tr gtnr.machine.assembly_satellite_mk3.name
        // # Assembly Satellite Mk III
        // # zh_CN 组装卫星 Mk III
        registerSatellite(
            GTNRItemList.AssemblySatelliteMkIII,
            GTNRMachineID.AssemblySatelliteMkIII,
            "gtnr.machine.assembly_satellite_mk3.name",
            3,
            2);
        // #tr gtnr.machine.assembly_satellite_mk4.name
        // # Assembly Satellite Mk IV
        // # zh_CN 组装卫星 Mk IV
        registerSatellite(
            GTNRItemList.AssemblySatelliteMkIV,
            GTNRMachineID.AssemblySatelliteMkIV,
            "gtnr.machine.assembly_satellite_mk4.name",
            3,
            3);
    }

    private static void registerSatellite(GTNRItemList item, GTNRMachineID machine, String key, int category,
        int grade) {
        register(
            item,
            new NexusSatelliteFactory(
                machine.id,
                "gtneverreset." + machine.name(),
                StatCollector.translateToLocal(key),
                key,
                category,
                grade));
    }

    private static void registerBeyondTheStarsMultiblocks() {
        // #tr gtnr.machine.bts_eye_of_harmony.name
        // # Eye of Harmony
        // # zh_CN 和谐之眼
        GTNRItemList.BeyondEyeOfHarmony.set(
            new EyeOfHarmonyController(
                GTNRMachineID.BeyondEyeOfHarmony.id,
                "gtneverreset.bts_eye_of_harmony",
                StatCollector.translateToLocal("gtnr.machine.bts_eye_of_harmony.name")));
        // #tr gtnr.machine.bts_kerr_engine.name
        // # Kerr Ergosphere Engine
        // # zh_CN 克尔能层引擎
        GTNRItemList.BeyondKerrEngine.set(
            new KerrErgosphereEngineController(
                GTNRMachineID.BeyondKerrEngine.id,
                "gtneverreset.bts_kerr_engine",
                StatCollector.translateToLocal("gtnr.machine.bts_kerr_engine.name")));
        // #tr gtnr.machine.bts_kerr_compressor.name
        // # Kerr Compressor Module
        // # zh_CN 克尔压缩模块
        GTNRItemList.BeyondKerrCompressor.set(
            new KerrCompressorModule(
                GTNRMachineID.BeyondKerrCompressor.id,
                "gtneverreset.bts_kerr_compressor",
                StatCollector.translateToLocal("gtnr.machine.bts_kerr_compressor.name")));
        // #tr gtnr.machine.bts_kerr_extractor.name
        // # Kerr Extractor Module
        // # zh_CN 克尔提取模块
        GTNRItemList.BeyondKerrExtractor.set(
            new KerrExtractorModule(
                GTNRMachineID.BeyondKerrExtractor.id,
                "gtneverreset.bts_kerr_extractor",
                StatCollector.translateToLocal("gtnr.machine.bts_kerr_extractor.name")));
        // #tr gtnr.machine.bts_homogeny.name
        // # The Homogeny
        // # zh_CN 恒星均质机
        GTNRItemList.BeyondHomogeny.set(
            new HomogenyController(
                GTNRMachineID.BeyondHomogeny.id,
                "gtneverreset.bts_homogeny",
                StatCollector.translateToLocal("gtnr.machine.bts_homogeny.name")));
        AnimatedTooltipHandler.addItemTooltip(GTNRItemList.BeyondHomogeny.get(1), AnimatedText.BEYOND_THE_STARS);

        for (GTNRItemList item : new GTNRItemList[] { GTNRItemList.BeyondEyeOfHarmony, GTNRItemList.BeyondKerrEngine,
            GTNRItemList.BeyondKerrCompressor, GTNRItemList.BeyondKerrExtractor }) {
            AnimatedTooltipHandler.addItemTooltip(item.get(1), AnimatedText.BEYOND_THE_STARS);
        }
    }

    private static void register(GTNRItemList item, MTEEnhancedMultiBlockBase<?> machine) {
        item.set(machine);
        AnimatedTooltipHandler.addItemTooltip(item.get(1), AnimatedText.GT_NEVER_RESET);
    }
}
