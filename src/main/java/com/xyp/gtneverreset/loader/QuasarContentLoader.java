package com.xyp.gtneverreset.loader;

import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import com.gtnewhorizon.gtnhlib.util.AnimatedTooltipHandler;
import com.xyp.gtneverreset.client.render.quasar.QuasarHoleRenderer;
import com.xyp.gtneverreset.common.block.blocks.BlockQuasarHole;
import com.xyp.gtneverreset.common.machine.hatch.MTEHatchBurstControl;
import com.xyp.gtneverreset.common.machine.hatch.MTEHatchGRBReceptor;
import com.xyp.gtneverreset.common.machine.multiblock.MTEBurstThermaliserCrown;
import com.xyp.gtneverreset.common.machine.multiblock.MTEConduitJunction;
import com.xyp.gtneverreset.common.machine.multiblock.MTEConduitMirror;
import com.xyp.gtneverreset.common.machine.multiblock.MTEQuasarEngine;
import com.xyp.gtneverreset.common.machine.multiblock.MTEWormholeMouth;
import com.xyp.gtneverreset.common.recipe.QuasarRecipeMaps;
import com.xyp.gtneverreset.common.recipe.gregtech.AssemblerRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.AssemblyLineRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.CondensateAssemblerRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.CondensateGeneratorRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.LargeChemicalReactorRecipes;
import com.xyp.gtneverreset.common.recipe.gregtech.VacuumFreezerRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.QuasarDensityRecipes;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;
import com.xyp.gtneverreset.utils.text.AnimatedText;

import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;

public final class QuasarContentLoader implements IContentLoader {

    public static ItemStack quasarEngine;
    public static ItemStack wormholeMouth;
    public static ItemStack conduitMirror;
    public static ItemStack conduitJunction;
    public static ItemStack burstThermaliserCrown;
    public static ItemStack grbReceptorPort;
    public static ItemStack burstControlHatch;

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        if (BeyondTheStarsContentLoader.isEnabled()) BlockQuasarHole.register();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void clientInit() {
        if (BeyondTheStarsContentLoader.isEnabled()) QuasarHoleRenderer.register();
    }

    @Override
    public void postInit() {
        if (!BeyondTheStarsContentLoader.isEnabled()) return;

        LargeChemicalReactorRecipes.registerBeyondTheStarsRecipes();
        VacuumFreezerRecipes.registerBeyondTheStarsRecipes();
        CondensateGeneratorRecipes.registerQuasarRecipes();
        CondensateAssemblerRecipes.registerQuasarRecipes();
        AssemblyLineRecipes.registerQuasarRecipes();
        AssemblerRecipes.registerQuasarRecipes();
        QuasarDensityRecipes.register();
        QuasarRecipeMaps.register();
    }

    public static void registerHatches() {
        if (!BeyondTheStarsContentLoader.isEnabled()) return;

        grbReceptorPort = register(
            GTNRItemList.GRBReceptorPort,
            new MTEHatchGRBReceptor(
                GTNRMachineID.GRBReceptorPort.id,
                "hatch.gtneverreset.grbreceptor",
                StatCollector.translateToLocal(grbReceptorName())));
        burstControlHatch = register(
            GTNRItemList.BurstControlHatch,
            new MTEHatchBurstControl(
                GTNRMachineID.BurstControlHatch.id,
                "hatch.gtneverreset.burstcontrol",
                StatCollector.translateToLocal(burstControlName())));
    }

    public static void registerMultiblocks() {
        if (!BeyondTheStarsContentLoader.isEnabled()) return;

        // #tr gt.blockmachines.multimachine.gtneverreset.quasarengine.name
        // # Quasar Engine
        // # zh_CN 类星体发动机
        String quasarName = StatCollector
            .translateToLocal("gt.blockmachines.multimachine.gtneverreset.quasarengine.name");
        quasarEngine = register(
            GTNRItemList.QuasarEngine,
            new MTEQuasarEngine(GTNRMachineID.QuasarEngine.id, "multimachine.gtneverreset.quasarengine", quasarName));

        // #tr gt.blockmachines.multimachine.gtneverreset.wormholemouth.name
        // # Wormhole Mouth
        // # zh_CN 虫洞口
        String mouthName = StatCollector
            .translateToLocal("gt.blockmachines.multimachine.gtneverreset.wormholemouth.name");
        wormholeMouth = register(
            GTNRItemList.WormholeMouth,
            new MTEWormholeMouth(GTNRMachineID.WormholeMouth.id, "multimachine.gtneverreset.wormholemouth", mouthName));

        // #tr gt.blockmachines.multimachine.gtneverreset.conduitmirror.name
        // # Conduit Mirror
        // # zh_CN 导管反射镜
        String mirrorName = StatCollector
            .translateToLocal("gt.blockmachines.multimachine.gtneverreset.conduitmirror.name");
        conduitMirror = register(
            GTNRItemList.ConduitMirror,
            new MTEConduitMirror(
                GTNRMachineID.ConduitMirror.id,
                "multimachine.gtneverreset.conduitmirror",
                mirrorName));

        // #tr gt.blockmachines.multimachine.gtneverreset.conduitjunction.name
        // # Conduit Junction
        // # zh_CN 导管分流器
        String junctionName = StatCollector
            .translateToLocal("gt.blockmachines.multimachine.gtneverreset.conduitjunction.name");
        conduitJunction = register(
            GTNRItemList.ConduitJunction,
            new MTEConduitJunction(
                GTNRMachineID.ConduitJunction.id,
                "multimachine.gtneverreset.conduitjunction",
                junctionName));

        // #tr gt.blockmachines.multimachine.gtneverreset.burstcrown.name
        // # Burst Thermaliser Crown
        // # zh_CN 伽马暴热化冠
        String crownName = StatCollector.translateToLocal("gt.blockmachines.multimachine.gtneverreset.burstcrown.name");
        burstThermaliserCrown = register(
            GTNRItemList.BurstThermaliserCrown,
            new MTEBurstThermaliserCrown(
                GTNRMachineID.BurstThermaliserCrown.id,
                "multimachine.gtneverreset.burstcrown",
                crownName));
    }

    private static ItemStack register(GTNRItemList item, IMetaTileEntity machine) {
        item.set(machine);
        ItemStack stack = item.get(1);
        AnimatedTooltipHandler.addItemTooltip(stack, AnimatedText.BEYOND_THE_STARS);
        return stack;
    }

    private static String grbReceptorName() {
        // #tr gt.blockmachines.hatch.gtneverreset.grbreceptor.name
        // # GRB Receptor Port
        // # zh_CN 伽马暴接收仓
        return "gt.blockmachines.hatch.gtneverreset.grbreceptor.name";
    }

    private static String burstControlName() {
        // #tr gt.blockmachines.hatch.gtneverreset.burstcontrol.name
        // # Burst Control Hatch
        // # zh_CN 伽马暴控制仓
        return "gt.blockmachines.hatch.gtneverreset.burstcontrol.name";
    }
}
