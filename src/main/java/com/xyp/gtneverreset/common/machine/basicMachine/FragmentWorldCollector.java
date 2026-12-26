package com.xyp.gtneverreset.common.machine.basicMachine;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;
import net.minecraftforge.fluids.FluidStack;

import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.xyp.gtneverreset.common.gui.modularui.singleblock.FragmentWorldCollectorGui;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.common.recipe.gtneverreset.FragmentWorldCollectionBackend;
import com.xyp.gtneverreset.common.recipe.gtneverreset.FragmentWorldCollectorRecipes;
import com.xyp.gtneverreset.utils.enums.BlockIcons;

import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEBasicMachine;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.render.TextureFactory;
import gregtech.api.util.GTRecipe;

public final class FragmentWorldCollector extends MTEBasicMachine {

    private static final int INPUT_SLOTS = 3;
    private static final int LEGACY_OUTPUT_SLOTS = 12;
    private static final String EXPANDED_SLOTS_TAG = "FragmentCollectorExpandedSlots";

    public FragmentWorldCollector(int id, String name, String localizedName) {
        super(
            id,
            name,
            localizedName,
            0,
            1,
            description(),
            INPUT_SLOTS,
            FragmentWorldCollectorRecipes.MAX_ITEM_OUTPUTS);
    }

    private FragmentWorldCollector(String name, String[] description, ITexture[][][] textures) {
        super(name, 0, 1, description, textures, INPUT_SLOTS, FragmentWorldCollectorRecipes.MAX_ITEM_OUTPUTS);
    }

    @Override
    public MetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new FragmentWorldCollector(mName, mDescriptionArray, mTextures);
    }

    @Override
    public RecipeMap<?> getRecipeMap() {
        return GTNRRecipeMaps.FRAGMENT_WORLD_COLLECTION_RECIPES;
    }

    public void consumeDrillHead(GTRecipe recipe, ItemStack[] inputs) {
        FragmentWorldCollectionBackend.consumeDrillHeads(recipe, inputs, 1, getBaseMetaTileEntity()::getRandomNumber);
    }

    @Override
    public boolean allowSelectCircuit() {
        return true;
    }

    @Override
    public long maxEUStore() {
        // GT discharges below one third capacity and needs more than 800 EU free for one redstone dust.
        return 1_200L;
    }

    @Override
    public int getCapacity() {
        return Integer.MAX_VALUE;
    }

    @Override
    public boolean isFluidInputAllowed(FluidStack fluid) {
        return fluid != null && !FragmentWorldCollectionBackend.isCollectionBoostGas(fluid.getFluid())
            && super.isFluidInputAllowed(fluid);
    }

    @Override
    protected boolean canOutput(FluidStack output) {
        if (output == null) return true;
        FluidStack stored = getDrainableStack();
        return (stored == null || stored.isFluidEqual(output))
            && (long) (stored == null ? 0 : stored.amount) + output.amount <= getCapacity();
    }

    @Override
    protected boolean useMui2() {
        return true;
    }

    @Override
    public ModularPanel buildUI(PosGuiData data, PanelSyncManager syncManager, UISettings settings) {
        return new FragmentWorldCollectorGui(this, getUIProperties()).build(data, syncManager, settings);
    }

    @Override
    public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        tag.setBoolean(EXPANDED_SLOTS_TAG, true);
    }

    @Override
    public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        if (!tag.getBoolean(EXPANDED_SLOTS_TAG)) {
            // GT loads the inventory before this callback. The extra input shifts the output slots by one.
            int oldOutputSlot = getOutputSlot() - 1;
            System.arraycopy(mInventory, oldOutputSlot, mInventory, getOutputSlot(), LEGACY_OUTPUT_SLOTS);
            mInventory[oldOutputSlot] = null;
        }
    }

    @Override
    public ITexture[] getFrontFacingActive(byte color) {
        return overlay(color, BlockIcons.FragmentCollectorFrontActive);
    }

    @Override
    public ITexture[] getFrontFacingInactive(byte color) {
        return overlay(color, BlockIcons.FragmentCollectorFront);
    }

    @Override
    public ITexture[] getSideFacingActive(byte color) {
        return overlay(color, BlockIcons.FragmentCollectorSide);
    }

    @Override
    public ITexture[] getSideFacingInactive(byte color) {
        return getSideFacingActive(color);
    }

    @Override
    public ITexture[] getTopFacingActive(byte color) {
        return overlay(color, BlockIcons.FragmentCollectorTop);
    }

    @Override
    public ITexture[] getTopFacingInactive(byte color) {
        return getTopFacingActive(color);
    }

    @Override
    public ITexture[] getBottomFacingActive(byte color) {
        return overlay(color, BlockIcons.FragmentCollectorBottom);
    }

    @Override
    public ITexture[] getBottomFacingInactive(byte color) {
        return getBottomFacingActive(color);
    }

    @Override
    public ITexture[] getSideFacingPipeActive(byte color) {
        return new ITexture[] { Textures.BlockIcons.MACHINE_CASINGS[mTier][color + 1],
            TextureFactory.of(BlockIcons.FragmentCollectorBack),
            TextureFactory.of(Textures.BlockIcons.OVERLAY_PIPE_OUT) };
    }

    @Override
    public ITexture[] getSideFacingPipeInactive(byte color) {
        return getSideFacingPipeActive(color);
    }

    private static String[] description() {
        return new String[] {
            // #tr gtnr.tooltip.fragment_world_collector.resources
            // # Collects resources selected by a dimension display block and circuit
            // # zh_CN 使用维度展示方块和电路选择采集资源
            StatCollector.translateToLocal("gtnr.tooltip.fragment_world_collector.resources"),
            // #tr gtnr.tooltip.fragment_world_collector.dimension
            // # The dimension block is not consumed; works in any dimension
            // # zh_CN 不消耗维度方块，可在任意维度运行
            StatCollector.translateToLocal("gtnr.tooltip.fragment_world_collector.dimension"),
            // #tr gtnr.tooltip.fragment_world_collector.item_circuits
            // # Programmed circuits 1–%s select weighted ore groups. Circuit 0 selects special recipes
            // # zh_CN 编程电路 1–%s 档选择加权矿石分组，0 档选择特殊配方
            StatCollector.translateToLocalFormatted(
                "gtnr.tooltip.fragment_world_collector.item_circuits",
                FragmentWorldCollectorRecipes.FIRST_FLUID_CIRCUIT - 1),
            // #tr gtnr.tooltip.fragment_world_collector.drill
            // # Circuits %s–24 collect fluids using a drill head that may be consumed
            // # zh_CN 电路 %s–24 档使用钻头采集流体，钻头有概率消耗
            StatCollector.translateToLocalFormatted(
                "gtnr.tooltip.fragment_world_collector.drill",
                FragmentWorldCollectorRecipes.FIRST_FLUID_CIRCUIT),
            // #tr gtnr.tooltip.fragment_world_collector.power
            // # Uses 8 EU/t; processing time follows the selected recipe
            // # zh_CN 耗电 8 EU/t，耗时取决于所选配方
            StatCollector.translateToLocal("gtnr.tooltip.fragment_world_collector.power") };
    }

    private ITexture[] overlay(byte color, IIconContainer icon) {
        return new ITexture[] { Textures.BlockIcons.MACHINE_CASINGS[mTier][color + 1], TextureFactory.of(icon) };
    }
}
