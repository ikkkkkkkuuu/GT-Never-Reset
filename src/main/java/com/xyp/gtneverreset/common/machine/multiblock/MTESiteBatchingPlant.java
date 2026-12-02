package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.isAir;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlock;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofChain;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.onElementPass;
import static com.xyp.gtneverreset.utils.structure.BTSStructures.noOverwrite;
import static gregtech.api.enums.HatchElement.Energy;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.InputHatch;
import static gregtech.api.enums.HatchElement.Maintenance;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_ELECTRIC_BLAST_FURNACE;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_ELECTRIC_BLAST_FURNACE_ACTIVE;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_ELECTRIC_BLAST_FURNACE_ACTIVE_GLOW;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_ELECTRIC_BLAST_FURNACE_GLOW;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTStructureUtility.ofFrame;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.IStructureElement;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.common.gui.modularui.BTSText;
import com.xyp.gtneverreset.common.machine.multiMachineBase.MTEProductionHallBase;
import com.xyp.gtneverreset.common.recipe.NuclearFuelRecipeMaps;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import gregtech.api.GregTechAPI;
import gregtech.api.casing.Casings;
import gregtech.api.enums.HatchElement;
import gregtech.api.enums.Materials;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.structure.error.StructureError;

public class MTESiteBatchingPlant extends MTEProductionHallBase<MTESiteBatchingPlant> {

    private static final int OFFSET_X = 2;
    private static final int OFFSET_Y = 2;
    private static final int OFFSET_Z = 0;
    private static final int MIN_CASINGS = 100;
    private static final int SHELL_TIERS = 3;
    private static final int PARALLELS_PER_SHELL_TIER = 4;
    private static final int REINFORCED_TUNGSTENSTEEL_META = 3;

    private static String shellNameKey(int tier) {
        return switch (tier) {
            case 2 -> casingStack(Casings.CleanStainlessSteelMachineCasing).getUnlocalizedName() + ".name";
            case 3 -> new ItemStack(GregTechAPI.sBlockReinforced, 1, REINFORCED_TUNGSTENSTEEL_META).getUnlocalizedName()
                + ".name";
            default -> casingStack(Casings.SolidSteelMachineCasing).getUnlocalizedName() + ".name";
        };
    }

    private static ItemStack casingStack(Casings casing) {
        return new ItemStack(casing.getBlock(), 1, casing.getBlockMeta());
    }

    private static IStructureDefinition<MTESiteBatchingPlant> structureDefinition;

    private int shellSteel;
    private int shellStainless;
    private int shellTungsten;

    public MTESiteBatchingPlant(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    public MTESiteBatchingPlant(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new MTESiteBatchingPlant(mName);
    }

    @Override
    public void checkMachine(IGregTechTileEntity tile, ItemStack stack, List<StructureError> errors) {
        mCasing = 0;
        shellSteel = 0;
        shellStainless = 0;
        shellTungsten = 0;
        casingTier = 1;
        if (!checkPiece(mName, OFFSET_X, OFFSET_Y, OFFSET_Z, errors)) return;
        casingTier = shellSteel > 0 ? 1 : shellStainless > 0 ? 2 : shellTungsten > 0 ? 3 : 1;
        collectTooltipStructureRequirements(errors);
    }

    @Override
    public void collectTooltipStructureRequirements(List<StructureError> errors) {
        checkCasingMin(errors, mCasing, MIN_CASINGS);
        checkHasEnergyHatch(errors);
        checkHasMaintenanceHatch(errors);
        checkHasInputBus(errors);
        checkHasInputHatch(errors);
        checkHasOutputBus(errors);
    }

    @Override
    public void construct(ItemStack stack, boolean hintsOnly) {
        buildPiece(mName, stack, hintsOnly, OFFSET_X, OFFSET_Y, OFFSET_Z);
    }

    @Override
    public int survivalConstruct(ItemStack stack, int budget, ISurvivalBuildEnvironment env) {
        return mMachine ? -1 : survivalBuildPiece(mName, stack, OFFSET_X, OFFSET_Y, OFFSET_Z, budget, env, false, true);
    }

    @Override
    public IStructureDefinition<MTESiteBatchingPlant> getStructureDefinition() {
        if (structureDefinition == null) {
            structureDefinition = StructureDefinition.<MTESiteBatchingPlant>builder()
                .addShape(mName, MultiblockStructureLoader.load("site_batching_plant"))
                .addElement('S', noOverwrite(shell()))
                .addElement('G', noOverwrite(ofFrame(Materials.Steel)))
                .addElement('P', noOverwrite(Casings.SteelPipeCasing.asElement()))
                .addElement('A', noOverwrite(isAir()))
                .addElement('m', socket(Maintenance, 1))
                .addElement('e', socket(Energy, 2))
                .addElement('b', socket(InputBus, 3))
                .addElement('i', socket(InputHatch, 4))
                .addElement('o', socket(OutputBus, 5))
                .build();
        }
        return structureDefinition;
    }

    /** Build and hint the entry-tier shell by default. Upgrades can replace it in place. */
    private static IStructureElement<MTESiteBatchingPlant> shell() {
        return ofChain(onElementPass(machine -> {
            machine.mCasing++;
            machine.shellSteel++;
        }, Casings.SolidSteelMachineCasing.asElement()), onElementPass(machine -> {
            machine.mCasing++;
            machine.shellStainless++;
        }, Casings.CleanStainlessSteelMachineCasing.asElement()), onElementPass(machine -> {
            machine.mCasing++;
            machine.shellTungsten++;
        }, ofBlock(GregTechAPI.sBlockReinforced, REINFORCED_TUNGSTENSTEEL_META)));
    }

    private static IStructureElement<MTESiteBatchingPlant> socket(HatchElement element, int hint) {
        return buildHatchAdder(MTESiteBatchingPlant.class).atLeast(element)
            .casingIndex(Casings.SolidSteelMachineCasing.textureId)
            .hint(hint)
            .buildAndChain(noOverwrite(shell()));
    }

    @Override
    public RecipeMap<?> getRecipeMap() {
        return NuclearFuelRecipeMaps.BATCHING;
    }

    @Override
    public int getMaxParallelRecipes() {
        return PARALLELS_PER_SHELL_TIER * Math.max(1, casingTier);
    }

    @Override
    protected Casings faceCasing() {
        return Casings.SolidSteelMachineCasing;
    }

    @Override
    protected ITexture[] frontOverlay(boolean active) {
        return active
            ? overlayPair(OVERLAY_FRONT_ELECTRIC_BLAST_FURNACE_ACTIVE, OVERLAY_FRONT_ELECTRIC_BLAST_FURNACE_ACTIVE_GLOW)
            : overlayPair(OVERLAY_FRONT_ELECTRIC_BLAST_FURNACE, OVERLAY_FRONT_ELECTRIC_BLAST_FURNACE_GLOW);
    }

    @Override
    public String parallelSource(int tier) {
        int currentTier = Math.max(1, Math.min(SHELL_TIERS, tier));
        // #tr gtneverreset.beyond_the_stars.site_batching.shell_status
        // # shell: %s, tier %s/%s
        // # zh_CN 外壳：%s，等级 %s/%s
        return BTSText.lang(
            "gtneverreset.beyond_the_stars.site_batching.shell_status",
            BTSText.key(shellNameKey(currentTier)),
            currentTier,
            SHELL_TIERS);
    }

    @Override
    public String[] getInfoData() {
        List<String> info = new ArrayList<>(Arrays.asList(super.getInfoData()));
        int tier = Math.max(1, Math.min(SHELL_TIERS, casingTier));
        // #tr gtneverreset.beyond_the_stars.site_batching.shell_info
        // # Shell: %s (tier %s/%s). The weakest block sets the tier.
        // # zh_CN 外壳：%s（等级 %s/%s）。等级由最弱的外壳方块决定。
        info.add(
            StatCollector.translateToLocalFormatted(
                "gtneverreset.beyond_the_stars.site_batching.shell_info",
                StatCollector.translateToLocal(shellNameKey(tier)),
                tier,
                SHELL_TIERS));
        return info.toArray(String[]::new);
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtneverreset.beyond_the_stars.site_batching.type
        // # Bulk Casing Assembler
        // # zh_CN 批量外壳装配机
        return StatCollector.translateToLocal("gtneverreset.beyond_the_stars.site_batching.type");
    }

    @Override
    public String getTooltipPath() {
        return "site-batching-plant";
    }

    @Override
    public List<TieredPart> getTooltipTieredParts() {
        return List.of(TieredPart.CASING);
    }

    @Override
    public TierRange getTooltipTierRange(TieredPart part) {
        return part == TieredPart.CASING ? new TierRange(1, SHELL_TIERS) : super.getTooltipTierRange(part);
    }

    @Override
    public TooltipStats getTooltipStatsAtTier(TieredPart part, int tier) {
        return part == TieredPart.CASING
            ? new TooltipStats(PARALLELS_PER_SHELL_TIER * tier, Double.NaN, Double.NaN, false)
            : null;
    }

    @Override
    public List<String> getTooltipStructureNotes() {
        // #tr gtneverreset.beyond_the_stars.site_batching.interior
        // # Keep all pipes and cables outside the hollow interior.
        // # zh_CN 管道和线缆必须布置在空腔外。
        return List.of(StatCollector.translateToLocal("gtneverreset.beyond_the_stars.site_batching.interior"));
    }
}
