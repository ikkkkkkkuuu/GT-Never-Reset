package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.isAir;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlock;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.onElementPass;
import static com.xyp.gtneverreset.utils.structure.BTSStructures.noOverwrite;
import static gregtech.api.enums.HatchElement.Energy;
import static gregtech.api.enums.HatchElement.InputHatch;
import static gregtech.api.enums.HatchElement.Maintenance;
import static gregtech.api.enums.HatchElement.OutputHatch;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_DISTILLATION_TOWER;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_DISTILLATION_TOWER_ACTIVE;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_DISTILLATION_TOWER_ACTIVE_GLOW;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_DISTILLATION_TOWER_GLOW;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.IStructureElement;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.common.gui.modularui.BTSText;
import com.xyp.gtneverreset.common.gui.modularui.BTSTip;
import com.xyp.gtneverreset.common.machine.multiMachineBase.MTEProductionHallBase;
import com.xyp.gtneverreset.common.recipe.NuclearFuelRecipeMaps;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import gregtech.api.GregTechAPI;
import gregtech.api.casing.Casings;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.interfaces.IHatchElement;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.structure.error.StructureError;
import gregtech.api.structure.error.StructureErrors;
import gregtech.common.tileentities.machines.outputme.MTEHatchOutputME;

public class MTECascadeHall extends MTEProductionHallBase<MTECascadeHall> {

    public static final int MAX_BANKS = 4;
    private static final int HORIZONTAL_OFFSET = 2;
    private static final int VERTICAL_OFFSET = 2;
    private static final int PIECE_DEPTH = 4;
    private static final int MIN_CASINGS = 100;
    private static final int OUTPUT_STREAMS = 2;
    private static final String PIECE_FRONT = "cascadeFront";
    private static final String PIECE_BANK = "cascadeBank";
    private static final String PIECE_BACK = "cascadeBack";

    private static int requestedBanks(ItemStack stackSize) {
        return stackSize == null ? 0 : Math.max(0, Math.min(MAX_BANKS, stackSize.stackSize - 1));
    }

    private static int bankOffset(int banksBeforePiece) {
        return -PIECE_DEPTH * (banksBeforePiece + 1);
    }

    private int stageBanks;

    public MTECascadeHall(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private MTECascadeHall(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity baseTile) {
        return new MTECascadeHall(mName);
    }

    @Override
    public void checkMachine(IGregTechTileEntity baseTile, ItemStack stack, List<StructureError> errors) {
        mCasing = 0;
        stageBanks = 0;
        if (!checkPiece(PIECE_FRONT, HORIZONTAL_OFFSET, VERTICAL_OFFSET, 0, errors)) return;
        while (stageBanks < MAX_BANKS) {
            int casingBeforeBank = mCasing;
            if (!checkPiece(PIECE_BANK, HORIZONTAL_OFFSET, VERTICAL_OFFSET, bankOffset(stageBanks))) {
                // A partial bank may have incremented the casing count before failing.
                mCasing = casingBeforeBank;
                break;
            }
            stageBanks++;
        }
        if (!checkPiece(PIECE_BACK, HORIZONTAL_OFFSET, VERTICAL_OFFSET, bankOffset(stageBanks), errors)) return;
        collectTooltipStructureRequirements(errors);
        if (!mOutputHatches.isEmpty() && mOutputHatches.size() < OUTPUT_STREAMS
            && mOutputHatches.stream()
                .noneMatch(hatch -> hatch instanceof MTEHatchOutputME)) {
            errors.add(StructureErrors.of(outputRequirement()));
        }
    }

    @Override
    public void collectTooltipStructureRequirements(List<StructureError> errors) {
        checkCasingMin(errors, mCasing, MIN_CASINGS);
        checkHasEnergyHatch(errors);
        checkHasMaintenanceHatch(errors);
        checkHasInputHatch(errors);
        checkHasOutputHatch(errors);
    }

    @Override
    public void construct(ItemStack stackSize, boolean hintsOnly) {
        int banks = requestedBanks(stackSize);
        buildPiece(PIECE_FRONT, stackSize, hintsOnly, HORIZONTAL_OFFSET, VERTICAL_OFFSET, 0);
        for (int bank = 0; bank < banks; bank++) {
            buildPiece(PIECE_BANK, stackSize, hintsOnly, HORIZONTAL_OFFSET, VERTICAL_OFFSET, bankOffset(bank));
        }
        buildPiece(PIECE_BACK, stackSize, hintsOnly, HORIZONTAL_OFFSET, VERTICAL_OFFSET, bankOffset(banks));
    }

    @Override
    public int survivalConstruct(ItemStack stackSize, int elementBudget, ISurvivalBuildEnvironment env) {
        if (mMachine) return -1;
        int banks = requestedBanks(stackSize);
        int built = survivalBuildPiece(
            PIECE_FRONT,
            stackSize,
            HORIZONTAL_OFFSET,
            VERTICAL_OFFSET,
            0,
            elementBudget,
            env,
            false,
            true);
        if (built >= 0) return built;
        for (int bank = 0; bank < banks; bank++) {
            built = survivalBuildPiece(
                PIECE_BANK,
                stackSize,
                HORIZONTAL_OFFSET,
                VERTICAL_OFFSET,
                bankOffset(bank),
                elementBudget,
                env,
                false,
                true);
            if (built >= 0) return built;
        }
        return survivalBuildPiece(
            PIECE_BACK,
            stackSize,
            HORIZONTAL_OFFSET,
            VERTICAL_OFFSET,
            bankOffset(banks),
            elementBudget,
            env,
            false,
            true);
    }

    @Override
    public IStructureDefinition<MTECascadeHall> getStructureDefinition() {
        return Structure.DEFINITION;
    }

    @Override
    public RecipeMap<?> getRecipeMap() {
        return NuclearFuelRecipeMaps.CASCADE;
    }

    @Override
    protected Casings faceCasing() {
        return Casings.TungstensteelTurbineCasing;
    }

    @Override
    protected ITexture[] frontOverlay(boolean active) {
        return active
            ? overlayPair(OVERLAY_FRONT_DISTILLATION_TOWER_ACTIVE, OVERLAY_FRONT_DISTILLATION_TOWER_ACTIVE_GLOW)
            : overlayPair(OVERLAY_FRONT_DISTILLATION_TOWER, OVERLAY_FRONT_DISTILLATION_TOWER_GLOW);
    }

    @Override
    public String[] getInfoData() {
        List<String> info = new ArrayList<>(Arrays.asList(super.getInfoData()));
        // #tr gtneverreset.beyond_the_stars.scanner.cascade.banks
        // # Stage banks: %d/%d · hall depth %d
        // # zh_CN 级联段数：%d/%d · 厂房深度 %d
        info.add(
            StatCollector.translateToLocalFormatted(
                "gtneverreset.beyond_the_stars.scanner.cascade.banks",
                stageBanks,
                MAX_BANKS,
                PIECE_DEPTH * (2 + stageBanks)));
        return info.toArray(new String[0]);
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtneverreset.beyond_the_stars.tooltip.cascade.type
        // # Gas Centrifuge
        // # zh_CN 气体离心机
        return StatCollector.translateToLocal("gtneverreset.beyond_the_stars.tooltip.cascade.type");
    }

    @Override
    public String getTooltipPath() {
        return "cascade-hall";
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        return Map.of(
            "max_parallel",
            parallelAtBanks(MAX_BANKS),
            "low_enrichment_tier",
            BTSTip.tier(VoltageIndex.IV),
            "high_enrichment_tier",
            BTSTip.tier(VoltageIndex.LuV));
    }

    @Override
    public List<String> getTooltipStructureNotes() {
        return List.of(emptyInteriorHint(), StatCollector.translateToLocal(outputRequirement()));
    }

    @Override
    public String parallelSource(int banks) {
        // #tr gtneverreset.beyond_the_stars.gui.hall.cascade.banks
        // # stage banks %s/%s
        // # zh_CN 级联段数 %s/%s
        return BTSText.lang(
            "gtneverreset.beyond_the_stars.gui.hall.cascade.banks",
            Math.max(0, Math.min(MAX_BANKS, banks)),
            MAX_BANKS);
    }

    public int getStageBanks() {
        return stageBanks;
    }

    @Override
    public int getParallelDetail() {
        return stageBanks;
    }

    @Override
    public int getMaxParallelRecipes() {
        return parallelAtBanks(stageBanks);
    }

    private static int parallelAtBanks(int banks) {
        return 1 << banks;
    }

    private static String outputRequirement() {
        // @formatter:off
        // #tr gtneverreset.beyond_the_stars.structure.cascade.outputs
        // # The Cascade Hall needs 2 Output Hatches (one per stream: the cut and the tails) or 1 ME Output Hatch.
        // # zh_CN 离心级联厂需要两个输出仓分别接收浓缩产物和贫化尾料，也可使用一个 ME 输出仓同时接收。
        return "gtneverreset.beyond_the_stars.structure.cascade.outputs";
        // @formatter:on
    }

    private static final class Structure {

        private static final int CASING_TEXTURE = Casings.TungstensteelTurbineCasing.textureId;
        private static final IStructureElement<MTECascadeHall> CASING = noOverwrite(
            onElementPass(x -> ++x.mCasing, Casings.TungstensteelTurbineCasing.asElement()));

        private static final IStructureDefinition<MTECascadeHall> DEFINITION = StructureDefinition
            .<MTECascadeHall>builder()
            .addShape(PIECE_FRONT, MultiblockStructureLoader.load("nuclear_cascade_front"))
            .addShape(PIECE_BANK, MultiblockStructureLoader.load("nuclear_cascade_bank"))
            .addShape(PIECE_BACK, MultiblockStructureLoader.load("nuclear_cascade_back"))
            .addElement('T', CASING)
            .addElement('I', noOverwrite(ofBlock(GregTechAPI.sBlockReinforced, 1)))
            .addElement('R', noOverwrite(Casings.TungstensteelPipeCasing.asElement()))
            .addElement('A', noOverwrite(isAir()))
            .addElement('m', socket(Maintenance, 1))
            .addElement('e', socket(Energy, 2))
            .addElement('i', socket(InputHatch, 3))
            .addElement(
                'u',
                buildHatchAdder(MTECascadeHall.class)
                    .atLeast(
                        Collections
                            .<IHatchElement<? super MTECascadeHall>, Integer>singletonMap(OutputHatch, OUTPUT_STREAMS))
                    .casingIndex(CASING_TEXTURE)
                    .hint(4)
                    .buildAndChain(CASING))
            .build();

        private static IStructureElement<MTECascadeHall> socket(IHatchElement<? super MTECascadeHall> hatch, int hint) {
            return buildHatchAdder(MTECascadeHall.class).atLeast(hatch)
                .casingIndex(CASING_TEXTURE)
                .hint(hint)
                .buildAndChain(CASING);
        }
    }
}
