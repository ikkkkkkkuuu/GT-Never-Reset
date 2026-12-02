package com.xyp.gtneverreset.common.machine.multiblock;

import java.util.List;

import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.BlockSLCasing;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.BlockSLCasing2;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.SLBlocks;
import com.xyp.gtneverreset.common.quasar.burst.BurstStream;
import com.xyp.gtneverreset.utils.structure.BTSShapes;

import gregtech.api.casing.Casings;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.util.MultiblockTooltipBuilder;
import gregtech.api.util.tooltip.MarkdownTooltipLoader;

/**
 * P4: the CONDUIT MIRROR, MTE base+22 = 28122 (quasar-p4.md §3, §7; D-36, Q-6). It turns a stream through 90°: v1 is
 * the
 * drawn corner, and the controller's facing (any of the 24 orientations) chooses the turning plane, so one mirror makes
 * every axis-to-axis turn. Reversible: a stream into either throat leaves by the other (P4-49). Throat 0 is the drawn
 * "in" (the front face), throat 1 the "out" (the side).
 */
public class MTEConduitMirror extends MTEConduitElement<MTEConduitMirror> {

    public static final String PIECE = "conduit_mirror";
    private static final IIconContainer[] OVERLAYS = overlays("OVERLAY_FRONT_CONDUIT_MIRROR");

    private static volatile IStructureDefinition<MTEConduitMirror> STRUCTURE_DEFINITION;

    public MTEConduitMirror(int aID, String aName, String aNameRegional) {
        super(aID, aName, aNameRegional);
    }

    public MTEConduitMirror(String aName) {
        super(aName);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity aTileEntity) {
        return new MTEConduitMirror(mName);
    }

    @Override
    public String piece() {
        return PIECE;
    }

    @Override
    public String elementName() {
        return "Conduit Mirror";
    }

    @Override
    public IStructureDefinition<MTEConduitMirror> getStructureDefinition() {
        IStructureDefinition<MTEConduitMirror> def = STRUCTURE_DEFINITION;
        if (def == null) {
            synchronized (MTEConduitMirror.class) {
                def = STRUCTURE_DEFINITION;
                if (def == null) {
                    final StructureDefinition.Builder<MTEConduitMirror> b = StructureDefinition
                        .<MTEConduitMirror>builder()
                        .addShape(PIECE, BTSShapes.load(PIECE))
                        .addElement('A', casing(Casings.ReinforcedTemporalStructureCasing, x -> ++x.mCasing))
                        .addElement('E', casing(Casings.ReinforcedSpatialStructureCasing, x -> ++x.mCasing))
                        .addElement('C', block(SLBlocks.slCasing2, BlockSLCasing2.JET_COLLIMATOR, x -> ++x.mCasing))
                        .addElement('M', block(SLBlocks.slCasing, BlockSLCasing.MIRROR, x -> ++x.mCasing))
                        .addElement('P', block(SLBlocks.slCasing, BlockSLCasing.CASIMIR, x -> ++x.mCasing));
                    def = commonSockets(b, MTEConduitMirror.class).build();
                    STRUCTURE_DEFINITION = def;
                }
            }
        }
        return def;
    }

    @Override
    protected boolean takesIn(int i) {
        return i == 0 || i == 1;
    }

    @Override
    protected void route(BurstStream s, int in, long now) {
        emit(1 - in, s, now);
    }

    @Override
    protected void extraStatus(List<String> out, long now) {
        out.add("In (front): " + MTEQuasarEngine.buEu(inBu(0)) + ", in (side): " + MTEQuasarEngine.buEu(inBu(1)));
        routeLines(out, new int[] { 1, 0 }, new String[] { "Out (side)", "Out (front)" });
    }

    @Override
    protected MultiblockTooltipBuilder createTooltip() {
        int[] size = BTSShapes.size(PIECE);
        MultiblockTooltipBuilder tt = new MultiblockTooltipBuilder();
        // #tr gtnr.bts.tooltip.mirror.type
        // # Einstein-Rosen Conduit: Mirror
        // # zh_CN 爱因斯坦–罗森导管反射镜
        tt.addMachineType(StatCollector.translateToLocal("gtnr.bts.tooltip.mirror.type"));
        MarkdownTooltipLoader.STANDARD
            .loadStandardPath(new ResourceLocation(GTNeverReset.MODID, getTooltipPath()), getTooltipVars())
            .forEach(tt::addInfo);
        tt.beginStructureBlock(size[0], size[1], size[2], false);
        // #tr gtnr.bts.tooltip.mirror.controller
        // # Front, beside the in-throat
        // # zh_CN 正面入口喉管旁
        tt.addController(StatCollector.translateToLocal("gtnr.bts.tooltip.mirror.controller"));
        // #tr gtnr.bts.tooltip.mirror.mirror
        // # Superradiant Mirror Casing
        // # zh_CN 超辐射反射镜方块
        tt.addCasingInfoExactly(
            StatCollector.translateToLocal("gtnr.bts.tooltip.mirror.mirror"),
            bom(PIECE, 'M'),
            false);
        return commonStructure(tt, PIECE).toolTipFinisher();
    }

    @Override
    public String getTooltipPath() {
        return "conduit-mirror";
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity aBaseMetaTileEntity, ForgeDirection side, ForgeDirection aFacing,
        int colorIndex, boolean aActive, boolean redstoneLevel) {
        return elementTexture(side, aFacing, aActive, OVERLAYS);
    }
}
