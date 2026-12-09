package com.xyp.gtneverreset.common.machine.hatch;

import net.minecraft.util.StatCollector;

import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;

@IMetaTileEntity.SkipGenerateDescription
public class CircuitMEPatternMirror extends SuperMTEHatchCraftingInputSlave {

    public CircuitMEPatternMirror(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private CircuitMEPatternMirror(String name, int tier, String[] description, ITexture[][][] textures) {
        super(name, tier, description, textures);
    }

    @Override
    public MetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new CircuitMEPatternMirror(mName, mTier, mDescriptionArray, mTextures);
    }

    @Override
    protected boolean acceptsMaster(SuperMTEHatchCraftingInputME master) {
        return master instanceof CircuitMEPatternBuffer && !(master instanceof CrossRecipeMEPatternBuffer);
    }

    @Override
    protected String getMasterLinkDescription() {
        // #tr gtnr.tooltip.circuit_mirror.proxy
        // # Proxy for {\\AQUA}Circuit Pattern Input Buffer (ME){\\RESET}; shares patterns, shared supply & ME output
        // # zh_CN {\\AQUA}电路样板输入总成 (ME){\\RESET} 的镜像代理；共享样板、共享供料与ME产物输出
        return StatCollector.translateToLocal("gtnr.tooltip.circuit_mirror.proxy");
    }
}
