package com.xyp.gtneverreset.loader.machine;

import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import com.gtnewhorizon.gtnhlib.util.AnimatedTooltipHandler;
import com.xyp.gtneverreset.common.machine.hatch.CircuitMEPatternBuffer;
import com.xyp.gtneverreset.common.machine.hatch.CircuitMEPatternMirror;
import com.xyp.gtneverreset.common.machine.hatch.CrossRecipeMEPatternBuffer;
import com.xyp.gtneverreset.common.machine.hatch.CrossRecipeMEPatternMirror;
import com.xyp.gtneverreset.common.machine.hatch.FragmentDimensionHatch;
import com.xyp.gtneverreset.common.machine.hatch.MEDataAccessHatch;
import com.xyp.gtneverreset.common.machine.hatch.MEOutputAssembly;
import com.xyp.gtneverreset.common.machine.hatch.MaxCapacityMEOutputBus;
import com.xyp.gtneverreset.common.machine.hatch.MaxCapacityMEOutputHatch;
import com.xyp.gtneverreset.common.machine.hatch.MobFarmOutputBus;
import com.xyp.gtneverreset.common.machine.hatch.ParameterModuleHatch;
import com.xyp.gtneverreset.common.machine.hatch.SuperAdvancedMEInputBus;
import com.xyp.gtneverreset.common.machine.hatch.SuperAdvancedMEInputHatch;
import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputME;
import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputSlave;
import com.xyp.gtneverreset.common.machine.hatch.SuperRequestableMEInputAssembly;
import com.xyp.gtneverreset.common.machine.hatch.SuperRequestableMEInputBus;
import com.xyp.gtneverreset.common.machine.hatch.SuperRequestableMEInputHatch;
import com.xyp.gtneverreset.common.machine.hatch.VaultPortHatch;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;
import com.xyp.gtneverreset.utils.enums.MachineModuleType;
import com.xyp.gtneverreset.utils.text.AnimatedText;

public final class HatchLoader {

    public static void registry() {
        GTNRItemList.MobFarmOutputBus.set(
            new MobFarmOutputBus(
                GTNRMachineID.MobFarmOutputBus.id,
                "gtneverreset.mob_farm_output_bus",
                StatCollector.translateToLocal(MobFarmOutputBus.NAME_KEY)));
        AnimatedTooltipHandler.addItemTooltip(GTNRItemList.MobFarmOutputBus.get(1), AnimatedText.GT_NEVER_RESET);
        GTNRItemList.FragmentDimensionHatch.set(
            new FragmentDimensionHatch(
                GTNRMachineID.FragmentDimensionHatch.id,
                "gtneverreset.fragment_dimension_hatch",
                StatCollector.translateToLocal(FragmentDimensionHatch.NAME_KEY)));
        AnimatedTooltipHandler.addItemTooltip(GTNRItemList.FragmentDimensionHatch.get(1), AnimatedText.GT_NEVER_RESET);
        GTNRItemList.MEDataAccessHatch.set(
            new MEDataAccessHatch(
                GTNRMachineID.MEDataAccessHatch.id,
                "gtneverreset.me_data_access",
                // #tr gtnr.hatch.me_data_access.name
                // # Data Access Hatch (ME, IV)
                // # zh_CN 数据访问仓 (ME, IV)
                StatCollector.translateToLocal("gtnr.hatch.me_data_access.name")));
        AnimatedTooltipHandler.addItemTooltip(GTNRItemList.MEDataAccessHatch.get(1), AnimatedText.GT_NEVER_RESET);
        GTNRItemList.SuperAdvancedMEInputHatch.set(
            new SuperAdvancedMEInputHatch(
                GTNRMachineID.SuperAdvancedMEInputHatch.id,
                "gtneverreset.super_advanced_me_input_hatch",
                // #tr gtnr.hatch.super_advanced_me_input_hatch.name
                // # Super Advanced Stocking Input Hatch (ME)
                // # zh_CN 超级 ME 输入仓
                StatCollector.translateToLocal("gtnr.hatch.super_advanced_me_input_hatch.name")));
        AnimatedTooltipHandler
            .addItemTooltip(GTNRItemList.SuperAdvancedMEInputHatch.get(1), AnimatedText.GT_NEVER_RESET);
        GTNRItemList.SuperRequestableMEInputHatch.set(
            new SuperRequestableMEInputHatch(
                GTNRMachineID.SuperRequestableMEInputHatch.id,
                "gtneverreset.super_requestable_me_input_hatch",
                // #tr gtnr.hatch.super_requestable_me_input_hatch.name
                // # Super Requestable Input Hatch (ME)
                // # zh_CN ME 超级可请求输入仓
                StatCollector.translateToLocal("gtnr.hatch.super_requestable_me_input_hatch.name")));
        AnimatedTooltipHandler
            .addItemTooltip(GTNRItemList.SuperRequestableMEInputHatch.get(1), AnimatedText.GT_NEVER_RESET);
        GTNRItemList.SuperAdvancedMEInputBus.set(
            new SuperAdvancedMEInputBus(
                GTNRMachineID.SuperAdvancedMEInputBus.id,
                "gtneverreset.super_advanced_me_input_bus",
                // #tr gtnr.hatch.super_advanced_me_input_bus.name
                // # Super Advanced Stocking Input Bus (ME)
                // # zh_CN 超级 ME 输入总线
                StatCollector.translateToLocal("gtnr.hatch.super_advanced_me_input_bus.name")));
        AnimatedTooltipHandler.addItemTooltip(GTNRItemList.SuperAdvancedMEInputBus.get(1), AnimatedText.GT_NEVER_RESET);
        GTNRItemList.SuperRequestableMEInputBus.set(
            new SuperRequestableMEInputBus(
                GTNRMachineID.SuperRequestableMEInputBus.id,
                "gtneverreset.super_requestable_me_input_bus",
                // #tr gtnr.hatch.super_requestable_me_input_bus.name
                // # Super Requestable Input Bus (ME)
                // # zh_CN ME 超级可请求输入总线
                StatCollector.translateToLocal("gtnr.hatch.super_requestable_me_input_bus.name")));
        AnimatedTooltipHandler
            .addItemTooltip(GTNRItemList.SuperRequestableMEInputBus.get(1), AnimatedText.GT_NEVER_RESET);

        GTNRItemList.SuperRequestableMEInputAssembly.set(
            new SuperRequestableMEInputAssembly(
                GTNRMachineID.SuperRequestableMEInputAssembly.id,
                "gtneverreset.super_requestable_me_input_assembly",
                // #tr gtnr.hatch.super_requestable_me_input_assembly.name
                // # Super Requestable Input Assembly (ME)
                // # zh_CN ME 超级可请求输入总成
                StatCollector.translateToLocal("gtnr.hatch.super_requestable_me_input_assembly.name")));
        AnimatedTooltipHandler
            .addItemTooltip(GTNRItemList.SuperRequestableMEInputAssembly.get(1), AnimatedText.GT_NEVER_RESET);

        GTNRItemList.MaxCapacityMEOutputBus.set(
            new MaxCapacityMEOutputBus(
                GTNRMachineID.MaxCapacityMEOutputBus.id,
                "gtneverreset.max_capacity_me_output_bus",
                // #tr gtnr.hatch.max_capacity_me_output_bus.name
                // # Max Capacity ME Output Bus
                // # zh_CN 最大容量 ME 输出总线
                StatCollector.translateToLocal("gtnr.hatch.max_capacity_me_output_bus.name")));
        AnimatedTooltipHandler.addItemTooltip(GTNRItemList.MaxCapacityMEOutputBus.get(1), AnimatedText.GT_NEVER_RESET);

        GTNRItemList.MaxCapacityMEOutputHatch.set(
            new MaxCapacityMEOutputHatch(
                GTNRMachineID.MaxCapacityMEOutputHatch.id,
                "gtneverreset.max_capacity_me_output_hatch",
                // #tr gtnr.hatch.max_capacity_me_output_hatch.name
                // # Max Capacity ME Output Hatch
                // # zh_CN 最大容量 ME 输出仓
                StatCollector.translateToLocal("gtnr.hatch.max_capacity_me_output_hatch.name")));
        AnimatedTooltipHandler
            .addItemTooltip(GTNRItemList.MaxCapacityMEOutputHatch.get(1), AnimatedText.GT_NEVER_RESET);

        GTNRItemList.MEOutputAssembly.set(
            new MEOutputAssembly(
                GTNRMachineID.MEOutputAssembly.id,
                "gtneverreset.me_output_assembly",
                // #tr gtnr.hatch.me_output_assembly.name
                // # ME Output Assembly
                // # zh_CN ME 输出总成
                StatCollector.translateToLocal("gtnr.hatch.me_output_assembly.name")));
        AnimatedTooltipHandler.addItemTooltip(GTNRItemList.MEOutputAssembly.get(1), AnimatedText.GT_NEVER_RESET);

        GTNRItemList.StaticParallelControllerT1.set(
            new ParameterModuleHatch(
                GTNRMachineID.StaticParallelControllerT1.id,
                "StaticParallelControllerT1",
                MachineModuleType.Parallel,
                1,
                false));
        GTNRItemList.StaticParallelControllerT2.set(
            new ParameterModuleHatch(
                GTNRMachineID.StaticParallelControllerT2.id,
                "StaticParallelControllerT2",
                MachineModuleType.Parallel,
                2,
                false));
        GTNRItemList.StaticParallelControllerT3.set(
            new ParameterModuleHatch(
                GTNRMachineID.StaticParallelControllerT3.id,
                "StaticParallelControllerT3",
                MachineModuleType.Parallel,
                3,
                false));
        GTNRItemList.StaticParallelControllerT4.set(
            new ParameterModuleHatch(
                GTNRMachineID.StaticParallelControllerT4.id,
                "StaticParallelControllerT4",
                MachineModuleType.Parallel,
                4,
                false));
        GTNRItemList.StaticParallelControllerT5.set(
            new ParameterModuleHatch(
                GTNRMachineID.StaticParallelControllerT5.id,
                "StaticParallelControllerT5",
                MachineModuleType.Parallel,
                5,
                false));
        GTNRItemList.StaticParallelControllerT6.set(
            new ParameterModuleHatch(
                GTNRMachineID.StaticParallelControllerT6.id,
                "StaticParallelControllerT6",
                MachineModuleType.Parallel,
                6,
                false));
        GTNRItemList.StaticParallelControllerT7.set(
            new ParameterModuleHatch(
                GTNRMachineID.StaticParallelControllerT7.id,
                "StaticParallelControllerT7",
                MachineModuleType.Parallel,
                7,
                false));
        GTNRItemList.StaticParallelControllerT8.set(
            new ParameterModuleHatch(
                GTNRMachineID.StaticParallelControllerT8.id,
                "StaticParallelControllerT8",
                MachineModuleType.Parallel,
                8,
                false));
        GTNRItemList.DynamicParallelControllerT1.set(
            new ParameterModuleHatch(
                GTNRMachineID.DynamicParallelControllerT1.id,
                "DynamicParallelControllerT1",
                MachineModuleType.Parallel,
                1,
                true));
        GTNRItemList.DynamicParallelControllerT2.set(
            new ParameterModuleHatch(
                GTNRMachineID.DynamicParallelControllerT2.id,
                "DynamicParallelControllerT2",
                MachineModuleType.Parallel,
                2,
                true));
        GTNRItemList.DynamicParallelControllerT3.set(
            new ParameterModuleHatch(
                GTNRMachineID.DynamicParallelControllerT3.id,
                "DynamicParallelControllerT3",
                MachineModuleType.Parallel,
                3,
                true));
        GTNRItemList.DynamicParallelControllerT4.set(
            new ParameterModuleHatch(
                GTNRMachineID.DynamicParallelControllerT4.id,
                "DynamicParallelControllerT4",
                MachineModuleType.Parallel,
                4,
                true));
        GTNRItemList.DynamicParallelControllerT5.set(
            new ParameterModuleHatch(
                GTNRMachineID.DynamicParallelControllerT5.id,
                "DynamicParallelControllerT5",
                MachineModuleType.Parallel,
                5,
                true));
        GTNRItemList.DynamicParallelControllerT6.set(
            new ParameterModuleHatch(
                GTNRMachineID.DynamicParallelControllerT6.id,
                "DynamicParallelControllerT6",
                MachineModuleType.Parallel,
                6,
                true));
        GTNRItemList.DynamicParallelControllerT7.set(
            new ParameterModuleHatch(
                GTNRMachineID.DynamicParallelControllerT7.id,
                "DynamicParallelControllerT7",
                MachineModuleType.Parallel,
                7,
                true));
        GTNRItemList.DynamicParallelControllerT8.set(
            new ParameterModuleHatch(
                GTNRMachineID.DynamicParallelControllerT8.id,
                "DynamicParallelControllerT8",
                MachineModuleType.Parallel,
                8,
                true));
        GTNRItemList.StaticSpeedControllerT1.set(
            new ParameterModuleHatch(
                GTNRMachineID.StaticSpeedControllerT1.id,
                "StaticSpeedControllerT1",
                MachineModuleType.Speed,
                1,
                false));
        GTNRItemList.StaticSpeedControllerT2.set(
            new ParameterModuleHatch(
                GTNRMachineID.StaticSpeedControllerT2.id,
                "StaticSpeedControllerT2",
                MachineModuleType.Speed,
                2,
                false));
        GTNRItemList.StaticSpeedControllerT3.set(
            new ParameterModuleHatch(
                GTNRMachineID.StaticSpeedControllerT3.id,
                "StaticSpeedControllerT3",
                MachineModuleType.Speed,
                3,
                false));
        GTNRItemList.StaticSpeedControllerT4.set(
            new ParameterModuleHatch(
                GTNRMachineID.StaticSpeedControllerT4.id,
                "StaticSpeedControllerT4",
                MachineModuleType.Speed,
                4,
                false));
        GTNRItemList.StaticSpeedControllerT5.set(
            new ParameterModuleHatch(
                GTNRMachineID.StaticSpeedControllerT5.id,
                "StaticSpeedControllerT5",
                MachineModuleType.Speed,
                5,
                false));
        GTNRItemList.StaticSpeedControllerT6.set(
            new ParameterModuleHatch(
                GTNRMachineID.StaticSpeedControllerT6.id,
                "StaticSpeedControllerT6",
                MachineModuleType.Speed,
                6,
                false));
        GTNRItemList.StaticSpeedControllerT7.set(
            new ParameterModuleHatch(
                GTNRMachineID.StaticSpeedControllerT7.id,
                "StaticSpeedControllerT7",
                MachineModuleType.Speed,
                7,
                false));
        GTNRItemList.StaticSpeedControllerT8.set(
            new ParameterModuleHatch(
                GTNRMachineID.StaticSpeedControllerT8.id,
                "StaticSpeedControllerT8",
                MachineModuleType.Speed,
                8,
                false));
        GTNRItemList.DynamicSpeedControllerT1.set(
            new ParameterModuleHatch(
                GTNRMachineID.DynamicSpeedControllerT1.id,
                "DynamicSpeedControllerT1",
                MachineModuleType.Speed,
                1,
                true));
        GTNRItemList.DynamicSpeedControllerT2.set(
            new ParameterModuleHatch(
                GTNRMachineID.DynamicSpeedControllerT2.id,
                "DynamicSpeedControllerT2",
                MachineModuleType.Speed,
                2,
                true));
        GTNRItemList.DynamicSpeedControllerT3.set(
            new ParameterModuleHatch(
                GTNRMachineID.DynamicSpeedControllerT3.id,
                "DynamicSpeedControllerT3",
                MachineModuleType.Speed,
                3,
                true));
        GTNRItemList.DynamicSpeedControllerT4.set(
            new ParameterModuleHatch(
                GTNRMachineID.DynamicSpeedControllerT4.id,
                "DynamicSpeedControllerT4",
                MachineModuleType.Speed,
                4,
                true));
        GTNRItemList.DynamicSpeedControllerT5.set(
            new ParameterModuleHatch(
                GTNRMachineID.DynamicSpeedControllerT5.id,
                "DynamicSpeedControllerT5",
                MachineModuleType.Speed,
                5,
                true));
        GTNRItemList.DynamicSpeedControllerT6.set(
            new ParameterModuleHatch(
                GTNRMachineID.DynamicSpeedControllerT6.id,
                "DynamicSpeedControllerT6",
                MachineModuleType.Speed,
                6,
                true));
        GTNRItemList.DynamicSpeedControllerT7.set(
            new ParameterModuleHatch(
                GTNRMachineID.DynamicSpeedControllerT7.id,
                "DynamicSpeedControllerT7",
                MachineModuleType.Speed,
                7,
                true));
        GTNRItemList.DynamicSpeedControllerT8.set(
            new ParameterModuleHatch(
                GTNRMachineID.DynamicSpeedControllerT8.id,
                "DynamicSpeedControllerT8",
                MachineModuleType.Speed,
                8,
                true));
        GTNRItemList.PowerConsumptionControllerT1.set(
            new ParameterModuleHatch(
                GTNRMachineID.PowerConsumptionControllerT1.id,
                "PowerConsumptionControllerT1",
                MachineModuleType.PowerConsumption,
                1,
                false));
        GTNRItemList.PowerConsumptionControllerT2.set(
            new ParameterModuleHatch(
                GTNRMachineID.PowerConsumptionControllerT2.id,
                "PowerConsumptionControllerT2",
                MachineModuleType.PowerConsumption,
                2,
                false));
        GTNRItemList.PowerConsumptionControllerT3.set(
            new ParameterModuleHatch(
                GTNRMachineID.PowerConsumptionControllerT3.id,
                "PowerConsumptionControllerT3",
                MachineModuleType.PowerConsumption,
                3,
                false));
        GTNRItemList.PowerConsumptionControllerT4.set(
            new ParameterModuleHatch(
                GTNRMachineID.PowerConsumptionControllerT4.id,
                "PowerConsumptionControllerT4",
                MachineModuleType.PowerConsumption,
                4,
                false));
        GTNRItemList.PowerConsumptionControllerT5.set(
            new ParameterModuleHatch(
                GTNRMachineID.PowerConsumptionControllerT5.id,
                "PowerConsumptionControllerT5",
                MachineModuleType.PowerConsumption,
                5,
                false));
        GTNRItemList.PowerConsumptionControllerT6.set(
            new ParameterModuleHatch(
                GTNRMachineID.PowerConsumptionControllerT6.id,
                "PowerConsumptionControllerT6",
                MachineModuleType.PowerConsumption,
                6,
                false));
        GTNRItemList.PowerConsumptionControllerT7.set(
            new ParameterModuleHatch(
                GTNRMachineID.PowerConsumptionControllerT7.id,
                "PowerConsumptionControllerT7",
                MachineModuleType.PowerConsumption,
                7,
                false));
        GTNRItemList.PowerConsumptionControllerT8.set(
            new ParameterModuleHatch(
                GTNRMachineID.PowerConsumptionControllerT8.id,
                "PowerConsumptionControllerT8",
                MachineModuleType.PowerConsumption,
                8,
                false));
        GTNRItemList.ThreadControllerT1.set(
            new ParameterModuleHatch(
                GTNRMachineID.ThreadControllerT1.id,
                "ThreadControllerT1",
                MachineModuleType.Thread,
                1,
                false));
        GTNRItemList.ThreadControllerT2.set(
            new ParameterModuleHatch(
                GTNRMachineID.ThreadControllerT2.id,
                "ThreadControllerT2",
                MachineModuleType.Thread,
                2,
                false));
        GTNRItemList.ThreadControllerT3.set(
            new ParameterModuleHatch(
                GTNRMachineID.ThreadControllerT3.id,
                "ThreadControllerT3",
                MachineModuleType.Thread,
                3,
                false));
        GTNRItemList.ThreadControllerT4.set(
            new ParameterModuleHatch(
                GTNRMachineID.ThreadControllerT4.id,
                "ThreadControllerT4",
                MachineModuleType.Thread,
                4,
                false));
        GTNRItemList.ThreadControllerT5.set(
            new ParameterModuleHatch(
                GTNRMachineID.ThreadControllerT5.id,
                "ThreadControllerT5",
                MachineModuleType.Thread,
                5,
                false));
        GTNRItemList.ThreadControllerT6.set(
            new ParameterModuleHatch(
                GTNRMachineID.ThreadControllerT6.id,
                "ThreadControllerT6",
                MachineModuleType.Thread,
                6,
                false));
        GTNRItemList.ThreadControllerT7.set(
            new ParameterModuleHatch(
                GTNRMachineID.ThreadControllerT7.id,
                "ThreadControllerT7",
                MachineModuleType.Thread,
                7,
                false));
        GTNRItemList.ThreadControllerT8.set(
            new ParameterModuleHatch(
                GTNRMachineID.ThreadControllerT8.id,
                "ThreadControllerT8",
                MachineModuleType.Thread,
                8,
                false));
        GTNRItemList.LowSpeedPerfectOverclockController.set(
            new ParameterModuleHatch(
                GTNRMachineID.LowSpeedPerfectOverclockController.id,
                "LowSpeedPerfectOverclockController",
                MachineModuleType.Overclock,
                1,
                false));
        GTNRItemList.PerfectOverclockController.set(
            new ParameterModuleHatch(
                GTNRMachineID.PerfectOverclockController.id,
                "PerfectOverclockController",
                MachineModuleType.Overclock,
                2,
                false));
        GTNRItemList.SingularityPerfectOverclockController.set(
            new ParameterModuleHatch(
                GTNRMachineID.SingularityPerfectOverclockController.id,
                "SingularityPerfectOverclockController",
                MachineModuleType.Overclock,
                3,
                false));

        GTNRItemList.SuperMTEHatchCraftingInputME.set(
            new SuperMTEHatchCraftingInputME(
                GTNRMachineID.SuperCraftingInputME.id,
                "gtneverreset.super_pattern_input",
                // #tr gtnr.hatch.super_pattern.name
                // # Super Pattern Input Assembly (ME)
                // # zh_CN 超级样板输入总成 (ME)
                StatCollector.translateToLocal("gtnr.hatch.super_pattern.name"),
                true));
        AnimatedTooltipHandler
            .addItemTooltip(GTNRItemList.SuperMTEHatchCraftingInputME.get(1), AnimatedText.GT_NEVER_RESET);
        GTNRItemList.CircuitMEPatternBuffer.set(
            new CircuitMEPatternBuffer(
                GTNRMachineID.CircuitMEPatternBuffer.id,
                "gtneverreset.circuit_pattern_buffer",
                // #tr gtnr.hatch.circuit_pattern.name
                // # Circuit Pattern Input Buffer (ME)
                // # zh_CN 电路样板输入总成 (ME)
                StatCollector.translateToLocal("gtnr.hatch.circuit_pattern.name")));
        AnimatedTooltipHandler.addItemTooltip(GTNRItemList.CircuitMEPatternBuffer.get(1), AnimatedText.GT_NEVER_RESET);

        GTNRItemList.CrossRecipeMEPatternBuffer.set(
            new CrossRecipeMEPatternBuffer(
                GTNRMachineID.CrossRecipeMEPatternBuffer.id,
                "gtneverreset.cross_recipe_pattern_buffer",
                // #tr gtnr.hatch.cross_recipe_pattern.name
                // # Super Cross-Recipe Pattern Input Buffer (ME)
                // # zh_CN 超级跨配方类型样板输入总成 (ME)
                StatCollector.translateToLocal("gtnr.hatch.cross_recipe_pattern.name")));
        AnimatedTooltipHandler
            .addItemTooltip(GTNRItemList.CrossRecipeMEPatternBuffer.get(1), AnimatedText.GT_NEVER_RESET);

        GTNRItemList.SuperMTEHatchCraftingInputSlave.set(
            new SuperMTEHatchCraftingInputSlave(
                GTNRMachineID.SuperCraftingInputSlave.id,
                "gtneverreset.super_pattern_mirror",
                // #tr gtnr.hatch.super_mirror.name
                // # Super Pattern Input Mirror (ME)
                // # zh_CN 超级样板输入镜像 (ME)
                StatCollector.translateToLocal("gtnr.hatch.super_mirror.name")));
        AnimatedTooltipHandler
            .addItemTooltip(GTNRItemList.SuperMTEHatchCraftingInputSlave.get(1), AnimatedText.GT_NEVER_RESET);

        GTNRItemList.CircuitMEPatternMirror.set(
            new CircuitMEPatternMirror(
                GTNRMachineID.CircuitMEPatternMirror.id,
                "gtneverreset.circuit_pattern_mirror",
                // #tr gtnr.hatch.circuit_mirror.name
                // # Circuit Pattern Input Mirror (ME)
                // # zh_CN 电路样板输入镜像 (ME)
                StatCollector.translateToLocal("gtnr.hatch.circuit_mirror.name")));
        AnimatedTooltipHandler.addItemTooltip(GTNRItemList.CircuitMEPatternMirror.get(1), AnimatedText.GT_NEVER_RESET);

        GTNRItemList.CrossRecipeMEPatternMirror.set(
            new CrossRecipeMEPatternMirror(
                GTNRMachineID.CrossRecipeMEPatternMirror.id,
                "gtneverreset.cross_recipe_pattern_mirror",
                // #tr gtnr.hatch.cross_recipe_mirror.name
                // # Super Cross-Recipe Pattern Input Mirror (ME)
                // # zh_CN 超级跨配方类型样板输入镜像 (ME)
                StatCollector.translateToLocal("gtnr.hatch.cross_recipe_mirror.name")));
        AnimatedTooltipHandler
            .addItemTooltip(GTNRItemList.CrossRecipeMEPatternMirror.get(1), AnimatedText.GT_NEVER_RESET);

        GTNRItemList.VaultPortHatch.set(
            new VaultPortHatch(
                GTNRMachineID.VaultPortHatch.id,
                "gtneverreset.vault_port",
                // #tr gtnr.hatch.vault_port.name
                // # Vault Port Hatch
                // # zh_CN 保险库接口
                StatCollector.translateToLocal("gtnr.hatch.vault_port.name")));
        ItemStack vaultPort = GTNRItemList.VaultPortHatch.get(1);
        AnimatedTooltipHandler.addItemTooltip(vaultPort, AnimatedText.GT_NEVER_RESET);
        AnimatedTooltipHandler.addItemTooltip(vaultPort, AnimatedText.ORIGINAL_GT_NOT_LEISURE);
    }

}
