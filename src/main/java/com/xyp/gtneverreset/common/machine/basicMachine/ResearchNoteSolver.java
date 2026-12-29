package com.xyp.gtneverreset.common.machine.basicMachine;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.common.util.ForgeDirection;

import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.xyp.gtneverreset.common.gui.modularui.singleblock.ResearchNoteSolverGui;

import gregtech.api.enums.Textures.BlockIcons;
import gregtech.api.enums.TierEU;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEBasicMachine;
import gregtech.api.render.TextureFactory;
import gregtech.api.util.GTUtility;
import thaumcraft.api.research.ResearchCategories;
import thaumcraft.api.research.ResearchCategoryList;
import thaumcraft.api.research.ResearchItem;
import thaumcraft.common.config.ConfigItems;

@IMetaTileEntity.SkipGenerateName
@IMetaTileEntity.SkipGenerateDescription
public final class ResearchNoteSolver extends MTEBasicMachine {

    private static final int COMPLETED_NOTE_META = 64;
    private static final int SECONDS_PER_LEVEL = 30;
    public static final int TICKS_PER_LEVEL = SECONDS_PER_LEVEL * 20;

    public ResearchNoteSolver(int id) {
        super(
            id,
            "gtneverreset.research_note_solver.tier.2",
            "",
            VoltageIndex.MV,
            1,
            new String[0],
            1,
            1,
            null,
            null,
            overlay(
                BlockIcons.OVERLAY_FRONT_RESEARCH_COMPLETER_ACTIVE,
                BlockIcons.OVERLAY_FRONT_RESEARCH_COMPLETER_ACTIVE_GLOW),
            overlay(BlockIcons.OVERLAY_FRONT_RESEARCH_COMPLETER, BlockIcons.OVERLAY_FRONT_RESEARCH_COMPLETER_GLOW));
    }

    private ResearchNoteSolver(ResearchNoteSolver prototype) {
        super(prototype.mName, prototype.mTier, 1, prototype.mDescriptionArray, prototype.mTextures, 1, 1);
    }

    @Override
    public MetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new ResearchNoteSolver(this);
    }

    @Override
    public int checkRecipe(boolean skipOC) {
        ItemStack input = getInputAt(0);
        int level = researchLevel(input);
        if (level == 0) return DID_NOT_FIND_RECIPE;
        if (getOutputAt(0) != null) {
            mOutputBlocked++;
            return FOUND_RECIPE_BUT_DID_NOT_MEET_REQUIREMENTS;
        }

        ItemStack result = GTUtility.copyAmount(1, input);
        result.stackTagCompound.setBoolean("complete", true);
        result.setItemDamage(COMPLETED_NOTE_META);
        mOutputItems[0] = result;
        input.stackSize--;
        mEUt = (int) TierEU.RECIPE_MV;
        mMaxProgresstime = Math.min(level, Integer.MAX_VALUE / TICKS_PER_LEVEL) * TICKS_PER_LEVEL;
        return FOUND_AND_SUCCESSFULLY_USED_RECIPE;
    }

    @Override
    public boolean allowPutStack(IGregTechTileEntity tile, int slot, ForgeDirection side, ItemStack stack) {
        return acceptsNote(stack) && super.allowPutStack(tile, slot, side, stack);
    }

    public static boolean acceptsNote(ItemStack stack) {
        return researchLevel(stack) > 0;
    }

    @Override
    public int getCapacity() {
        return 0;
    }

    @Override
    public String[] getDescription() {
        return new String[] {
            // #tr gtnr.research_note_solver.cost
            // # Solves Thaumcraft research notes using only electricity (%s EU/t)
            // # zh_CN 仅消耗电力解析神秘时代的研究笔记（%s EU/t）
            StatCollector.translateToLocalFormatted("gtnr.research_note_solver.cost", TierEU.RECIPE_MV),
            // #tr gtnr.research_note_solver.duration
            // # Takes %s seconds per research difficulty level
            // # zh_CN 每级研究难度耗时 %s 秒
            StatCollector.translateToLocalFormatted("gtnr.research_note_solver.duration", SECONDS_PER_LEVEL),
            // #tr gtnr.research_note_solver.learn
            // # Right-click the finished note to learn it. Research prerequisites still apply.
            // # zh_CN 取出成品后右键学习，仍需满足前置研究
            StatCollector.translateToLocal("gtnr.research_note_solver.learn") };
    }

    @Override
    protected boolean useMui2() {
        return true;
    }

    @Override
    public ModularPanel buildUI(PosGuiData data, PanelSyncManager syncManager, UISettings settings) {
        return new ResearchNoteSolverGui(this, getUIProperties()).build(data, syncManager, settings);
    }

    private static int researchLevel(ItemStack stack) {
        if (stack == null || stack.stackSize <= 0
            || stack.getItem() != ConfigItems.itemResearchNotes
            || stack.getItemDamage() != 0) return 0;
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null || tag.getBoolean("complete")
            || tag.getTagList("hexgrid", Constants.NBT.TAG_COMPOUND)
                .tagCount() == 0)
            return 0;
        String key = tag.getString("key");
        if (key.isEmpty()) return 0;
        // Each category indexes its research by key. Avoid a full scan for every automated insertion.
        for (ResearchCategoryList category : ResearchCategories.researchCategories.values()) {
            ResearchItem research = category.research.get(key);
            if (research != null) return Math.max(1, research.getComplexity());
        }
        return 0;
    }

    private static ITexture overlay(IIconContainer base, IIconContainer glow) {
        return TextureFactory.of(
            TextureFactory.of(base),
            TextureFactory.builder()
                .addIcon(glow)
                .glow()
                .build());
    }
}
