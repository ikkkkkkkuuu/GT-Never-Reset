package com.xyp.gtneverreset.loader.machine;

import java.util.function.Supplier;

import net.minecraft.block.Block;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import com.gtnewhorizon.gtnhlib.util.AnimatedTooltipHandler;
import com.xyp.gtneverreset.common.block.blocks.BlockMaterialCasings;
import com.xyp.gtneverreset.common.machine.multiblock.ArcaneStarChartController;
import com.xyp.gtneverreset.common.machine.multiblock.AssemblerMatrix;
import com.xyp.gtneverreset.common.machine.multiblock.BloodMeteorHarvester;
import com.xyp.gtneverreset.common.machine.multiblock.CrossRecipeElementReplicatorController;
import com.xyp.gtneverreset.common.machine.multiblock.CrystallineInfinity;
import com.xyp.gtneverreset.common.machine.multiblock.FieldExtruderFactory;
import com.xyp.gtneverreset.common.machine.multiblock.GtlPcbFactoryController;
import com.xyp.gtneverreset.common.machine.multiblock.GtlQuantumComputerController;
import com.xyp.gtneverreset.common.machine.multiblock.HadronCatalyticRefinery;
import com.xyp.gtneverreset.common.machine.multiblock.HolySeparator;
import com.xyp.gtneverreset.common.machine.multiblock.HydrothermalLeachingComplex;
import com.xyp.gtneverreset.common.machine.multiblock.IntegratedAssembler;
import com.xyp.gtneverreset.common.machine.multiblock.LargeBeeBreeder;
import com.xyp.gtneverreset.common.machine.multiblock.LargeCropBreeder;
import com.xyp.gtneverreset.common.machine.multiblock.LargeFragmentWorldCollector;
import com.xyp.gtneverreset.common.machine.multiblock.LargeFurnace;
import com.xyp.gtneverreset.common.machine.multiblock.LargeOreProcessor;
import com.xyp.gtneverreset.common.machine.multiblock.LargeSteelKilnController;
import com.xyp.gtneverreset.common.machine.multiblock.LifeGeneratorController;
import com.xyp.gtneverreset.common.machine.multiblock.LightHunterSpaceStation;
import com.xyp.gtneverreset.common.machine.multiblock.MegaCanner;
import com.xyp.gtneverreset.common.machine.multiblock.MegaDistillery;
import com.xyp.gtneverreset.common.machine.multiblock.MegaElectricBlastFurnace;
import com.xyp.gtneverreset.common.machine.multiblock.MegaGasTurbineController;
import com.xyp.gtneverreset.common.machine.multiblock.MegaPresser;
import com.xyp.gtneverreset.common.machine.multiblock.MegaWiremill;
import com.xyp.gtneverreset.common.machine.multiblock.MicrobialDominator;
import com.xyp.gtneverreset.common.machine.multiblock.MineralLiberationFlotationComplex;
import com.xyp.gtneverreset.common.machine.multiblock.MixedIndustrialFarmController;
import com.xyp.gtneverreset.common.machine.multiblock.NexusSatelliteFactory;
import com.xyp.gtneverreset.common.machine.multiblock.OrbitalRingController;
import com.xyp.gtneverreset.common.machine.multiblock.PetrochemicalPlantController;
import com.xyp.gtneverreset.common.machine.multiblock.PlatinumProcessingPlantController;
import com.xyp.gtneverreset.common.machine.multiblock.PrimitiveMobFarmController;
import com.xyp.gtneverreset.common.machine.multiblock.ProductionLineController;
import com.xyp.gtneverreset.common.machine.multiblock.QuantumComputer;
import com.xyp.gtneverreset.common.machine.multiblock.RoadOfHeaven;
import com.xyp.gtneverreset.common.machine.multiblock.SingularityDataHub;
import com.xyp.gtneverreset.common.machine.multiblock.SunwellController;
import com.xyp.gtneverreset.common.machine.multiblock.SuperBlastSmelter;
import com.xyp.gtneverreset.common.machine.multiblock.SuperconductingElectromagnetism;
import com.xyp.gtneverreset.common.machine.multiblock.ThreeRingCollider;
import com.xyp.gtneverreset.common.machine.multiblock.UniversalJointFactory;
import com.xyp.gtneverreset.common.machine.multiblock.UniversalSteamMachineController;
import com.xyp.gtneverreset.common.machine.multiblock.WoodChemicalPlantController;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;
import com.xyp.gtneverreset.utils.text.AnimatedText;
import com.xyp.gtnrlib.mod.ModList;

import cpw.mods.fml.common.Optional;
import gregtech.api.enums.Textures;
import gregtech.api.metatileentity.implementations.MTEEnhancedMultiBlockBase;
import gregtech.api.render.TextureFactory;
import gregtech.api.util.GTUtility;

public final class MultiblockLoader {

    public static void registry() {
        register(
            GTNRItemList.LightHunterSpaceStation,
            new LightHunterSpaceStation(
                GTNRMachineID.LightHunterSpaceStation.id,
                "gtneverreset.light_hunter_station",
                StatCollector.translateToLocal("gtnr.machine.light_hunter.name")));
        registerSatellites();
        if (ModList.GTNHIntergalactic.isModLoaded() && ModList.GalacticraftCore.isModLoaded()) {
            // #tr gtnr.machine.road_of_heaven.name
            // # Road of Heaven
            // # zh_CN 通天之路
            register(
                GTNRItemList.RoadOfHeaven,
                new RoadOfHeaven(
                    GTNRMachineID.RoadOfHeaven.id,
                    "gtneverreset.road_of_heaven",
                    StatCollector.translateToLocal("gtnr.machine.road_of_heaven.name")));
        }
        register(
            GTNRItemList.PrimitiveMobFarm,
            new PrimitiveMobFarmController(
                GTNRMachineID.PrimitiveMobFarm.id,
                "gtneverreset.primitive_mob_farm",
                StatCollector.translateToLocal(PrimitiveMobFarmController.NAME_KEY)));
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
        register(
            GTNRItemList.UniversalSteamMachine,
            new UniversalSteamMachineController(
                GTNRMachineID.UniversalSteamMachine.id,
                "gtneverreset.universal_steam_machine",
                StatCollector.translateToLocal(UniversalSteamMachineController.NAME_KEY)));
        // #tr gtnr.machine.universal_joint_factory.name
        // # Universal Joint Factory
        // # zh_CN 通用联合工厂
        register(
            GTNRItemList.UniversalJointFactory,
            new UniversalJointFactory(
                GTNRMachineID.UniversalJointFactory.id,
                "gtneverreset.universal_joint_factory",
                StatCollector.translateToLocal("gtnr.machine.universal_joint_factory.name")));
        // #tr gtnr.machine.production_line.name
        // # Integrated Production Matrix
        // # zh_CN 集成产线矩阵
        register(
            GTNRItemList.ProductionLine,
            new ProductionLineController(
                GTNRMachineID.ProductionLine.id,
                "gtneverreset.production_line",
                StatCollector.translateToLocal("gtnr.machine.production_line.name")));
        // #tr gtnr.machine.integrated_assembler.name
        // # Integrated Assembler
        // # zh_CN 综合组装车间
        register(
            GTNRItemList.IntegratedAssembler,
            new IntegratedAssembler(
                GTNRMachineID.IntegratedAssembler.id,
                "gtneverreset.integrated_assembler",
                StatCollector.translateToLocal("gtnr.machine.integrated_assembler.name")));
        // #tr gtnr.machine.gtl_pcb_factory.name
        // # Large PCB Factory
        // # zh_CN 大型 PCB 工厂
        register(
            GTNRItemList.GtlPcbFactory,
            new GtlPcbFactoryController(
                GTNRMachineID.GtlPcbFactory.id,
                "gtneverreset.gtl_pcb_factory",
                StatCollector.translateToLocal("gtnr.machine.gtl_pcb_factory.name")));
        // #tr gtnr.machine.hadron_catalytic_refinery.name
        // # Hadron Catalytic Refinery
        // # zh_CN 强子流态催化精炼塔
        register(
            GTNRItemList.HadronCatalyticRefinery,
            new HadronCatalyticRefinery(
                GTNRMachineID.HadronCatalyticRefinery.id,
                "gtneverreset.hadron_catalytic_refinery",
                StatCollector.translateToLocal("gtnr.machine.hadron_catalytic_refinery.name")));
        // #tr gtnr.machine.mega_canner.name
        // # Mega Canner
        // # zh_CN 特大装罐机
        register(
            GTNRItemList.MegaCanner,
            new MegaCanner(
                GTNRMachineID.MegaCanner.id,
                "gtneverreset.mega_canner",
                StatCollector.translateToLocal("gtnr.machine.mega_canner.name")));
        // #tr gtnr.machine.three_ring_collider.name
        // # Three-Ring Large Hadron Collider
        // # zh_CN 三环大型强子对撞机
        register(
            GTNRItemList.ThreeRingCollider,
            new ThreeRingCollider(
                GTNRMachineID.ThreeRingCollider.id,
                "gtneverreset.three_ring_collider",
                StatCollector.translateToLocal("gtnr.machine.three_ring_collider.name")));
        // #tr gtnr.machine.hydrothermal_leaching_complex.name
        // # Hydrothermal Leaching Complex
        // # zh_CN 热压浸解联合体
        register(
            GTNRItemList.HydrothermalLeachingComplex,
            new HydrothermalLeachingComplex(
                GTNRMachineID.HydrothermalLeachingComplex.id,
                "gtneverreset.hydrothermal_leaching_complex",
                StatCollector.translateToLocal("gtnr.machine.hydrothermal_leaching_complex.name")));
        GTUtility.addTexturePage((byte) (MineralLiberationFlotationComplex.CASING_TEXTURE_ID >> 7));
        Textures.BlockIcons.setCasingTextureForId(
            MineralLiberationFlotationComplex.CASING_TEXTURE_ID,
            BlockMaterialCasings.Variant.PIKYONIUM.createCasingTexture());
        // #tr gtnr.machine.mineral_liberation_flotation_complex.name
        // # Mineral Liberation and Flotation Complex
        // # zh_CN 澄渊研浮联合机
        register(
            GTNRItemList.MineralLiberationFlotationComplex,
            new MineralLiberationFlotationComplex(
                GTNRMachineID.MineralLiberationFlotationComplex.id,
                "gtneverreset.mineral_liberation_flotation_complex",
                StatCollector.translateToLocal("gtnr.machine.mineral_liberation_flotation_complex.name")));
        // #tr gtnr.machine.holy_separator.name
        // # Holy Separator
        // # zh_CN 神圣分离者
        register(
            GTNRItemList.HolySeparator,
            new HolySeparator(
                GTNRMachineID.HolySeparator.id,
                "gtneverreset.holy_separator",
                StatCollector.translateToLocal("gtnr.machine.holy_separator.name")));
        // #tr gtnr.machine.microbial_dominator.name
        // # Microbial Dominator
        // # zh_CN 微生物支配者
        register(
            GTNRItemList.MicrobialDominator,
            new MicrobialDominator(
                GTNRMachineID.MicrobialDominator.id,
                "gtneverreset.microbial_dominator",
                StatCollector.translateToLocal("gtnr.machine.microbial_dominator.name")));
        // #tr gtnr.machine.field_extruder_factory.name
        // # Field Extruder Factory
        // # zh_CN 力场压模工厂
        register(
            GTNRItemList.FieldExtruderFactory,
            new FieldExtruderFactory(
                GTNRMachineID.FieldExtruderFactory.id,
                "gtneverreset.field_extruder_factory",
                StatCollector.translateToLocal("gtnr.machine.field_extruder_factory.name")));
        Textures.BlockIcons.setCasingTextureForId(
            SuperconductingElectromagnetism.CASING_TEXTURE_ID,
            BlockMaterialCasings.Variant.LAFIUM.createCasingTexture());
        // #tr gtnr.machine.superconducting_electromagnetism.name
        // # Superconducting Electromagnetism Factory
        // # zh_CN 超导电磁工厂
        register(
            GTNRItemList.SuperconductingElectromagnetism,
            new SuperconductingElectromagnetism(
                GTNRMachineID.SuperconductingElectromagnetism.id,
                "gtneverreset.superconducting_electromagnetism",
                StatCollector.translateToLocal("gtnr.machine.superconducting_electromagnetism.name")));
        Textures.BlockIcons.setCasingTextureForId(
            CrystallineInfinity.CASING_TEXTURE_ID,
            BlockMaterialCasings.Variant.EXTREME_STRENGTH_TRITANIUM.createCasingTexture());
        // #tr gtnr.machine.crystalline_infinity.name
        // # Crystalline Infinity
        // # zh_CN 无限晶胞
        register(
            GTNRItemList.CrystallineInfinity,
            new CrystallineInfinity(
                GTNRMachineID.CrystallineInfinity.id,
                "gtneverreset.crystalline_infinity",
                StatCollector.translateToLocal("gtnr.machine.crystalline_infinity.name")));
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
        // #tr gtnr.machine.mega_gas_turbine.name
        // # Mega Gas Turbine
        // # zh_CN 特大燃气涡轮
        register(
            GTNRItemList.MegaGasTurbine,
            new MegaGasTurbineController(
                GTNRMachineID.MegaGasTurbine.id,
                "gtneverreset.mega_gas_turbine",
                StatCollector.translateToLocal("gtnr.machine.mega_gas_turbine.name")));
        if (SunwellController.isAvailable()) {
            GTUtility.addTexturePage((byte) (SunwellController.CASING_TEXTURE_ID >> 7));
            Textures.BlockIcons
                .setCasingTextureForId(SunwellController.CASING_TEXTURE_ID, SunwellController.createCasingTexture());
            // #tr gtnr.machine.sunwell.name
            // # Sunwell
            // # zh_CN 太阳之井
            register(
                GTNRItemList.Sunwell,
                new SunwellController(
                    GTNRMachineID.Sunwell.id,
                    "gtneverreset.sunwell",
                    StatCollector.translateToLocal("gtnr.machine.sunwell.name")));
        }
        if (ModList.BloodMagic.isModLoaded()) {
            // #tr gtnr.machine.blood_meteor_harvester.name
            // # Blood Meteor Harvester
            // # zh_CN 血魔法坠星采掘机
            register(
                GTNRItemList.BloodMeteorHarvester,
                new BloodMeteorHarvester(
                    GTNRMachineID.BloodMeteorHarvester.id,
                    "gtneverreset.blood_meteor_harvester",
                    StatCollector.translateToLocal("gtnr.machine.blood_meteor_harvester.name")));
        }
        // #tr gtnr.machine.orbital_ring.name
        // # Orbital Ring Array
        // # zh_CN 星环阵列
        register(
            GTNRItemList.OrbitalRing,
            new OrbitalRingController(
                GTNRMachineID.OrbitalRing.id,
                "gtneverreset.orbital_ring",
                StatCollector.translateToLocal("gtnr.machine.orbital_ring.name")));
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
                StatCollector.translateToLocal("gtnr.machine.quantum_computer.name")),
            AnimatedText.ORIGINAL_GT_NOT_LEISURE);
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
                StatCollector.translateToLocal("gtnr.machine.assembler_matrix.name")),
            AnimatedText.ORIGINAL_GT_NOT_LEISURE);

        // #tr gtnr.machine.singularity_data_hub.name
        // # Vault
        // # zh_CN 保险库
        register(
            GTNRItemList.SingularityDataHub,
            new SingularityDataHub(
                GTNRMachineID.SingularityDataHub.id,
                "gtneverreset.singularity_data_hub",
                StatCollector.translateToLocal("gtnr.machine.singularity_data_hub.name")),
            AnimatedText.ORIGINAL_GT_NOT_LEISURE);
        if (ModList.CropsNH.isModLoaded()) registerMixedIndustrialFarm();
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
                    StatCollector.translateToLocal("gtnr.machine.large_crop_breeder.name")),
                AnimatedText.ORIGINAL_GT_NOT_LEISURE);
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
                    StatCollector.translateToLocal("gtnr.machine.large_bee_breeder.name")),
                AnimatedText.ORIGINAL_GT_NOT_LEISURE);
        }
        // #tr gtnr.machine.super_blast_smelter.name
        // # Super Blast Smelter
        // # zh_CN 超级冶炼炉
        register(
            GTNRItemList.SuperBlastSmelter,
            new SuperBlastSmelter(
                GTNRMachineID.SuperBlastSmelter.id,
                "gtneverreset.super_blast_smelter",
                StatCollector.translateToLocal("gtnr.machine.super_blast_smelter.name")));
        // #tr gtnr.machine.mega_distillery.name
        // # Mega Distillery
        // # zh_CN 超级蒸馏塔
        register(
            GTNRItemList.MegaDistillery,
            new MegaDistillery(
                GTNRMachineID.MegaDistillery.id,
                "gtneverreset.mega_distillery",
                StatCollector.translateToLocal("gtnr.machine.mega_distillery.name")));
        // #tr gtnr.machine.mega_presser.name
        // # Mega Presser
        // # zh_CN 特大机床
        register(
            GTNRItemList.MegaPresser,
            new MegaPresser(
                GTNRMachineID.MegaPresser.id,
                "gtneverreset.mega_presser",
                StatCollector.translateToLocal("gtnr.machine.mega_presser.name")));
        // #tr gtnr.machine.mega_wiremill.name
        // # Mega Wiremill
        // # zh_CN 特大线材轧机
        register(
            GTNRItemList.MegaWiremill,
            new MegaWiremill(
                GTNRMachineID.MegaWiremill.id,
                "gtneverreset.mega_wiremill",
                StatCollector.translateToLocal("gtnr.machine.mega_wiremill.name")));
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
                StatCollector.translateToLocal("gtnr.machine.cross_recipe_element_replicator.name")),
            // #tr gtnr.tooltip.element_replicator_structure_credit
            // # Original structure from GT Not Leisure: 犰狳重工 GT-Odyssey
            // # zh_CN 原结构来自 GT Not Leisure：犰狳重工 GT-Odyssey
            AnimatedTooltipHandler.translatedText("gtnr.tooltip.element_replicator_structure_credit"));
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

    @Optional.Method(modid = ModList.ModIds.CROPSNH)
    private static void registerMixedIndustrialFarm() {
        register(
            GTNRItemList.MixedIndustrialFarm,
            new MixedIndustrialFarmController(GTNRMachineID.MixedIndustrialFarm.id));
    }

    private static void register(GTNRItemList item, MTEEnhancedMultiBlockBase<?> machine) {
        item.set(machine);
        AnimatedTooltipHandler.addItemTooltip(item.get(1), AnimatedText.GT_NEVER_RESET);
    }

    private static void register(GTNRItemList item, MTEEnhancedMultiBlockBase<?> machine,
        Supplier<String> originalCredit) {
        register(item, machine);
        AnimatedTooltipHandler.addItemTooltip(item.get(1), originalCredit);
    }
}
