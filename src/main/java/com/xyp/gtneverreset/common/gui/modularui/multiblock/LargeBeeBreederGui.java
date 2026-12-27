package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import org.jetbrains.annotations.NotNull;

import com.cleanroommc.modularui.animation.Animator;
import com.cleanroommc.modularui.api.UpOrDown;
import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.layout.IViewport;
import com.cleanroommc.modularui.api.layout.IViewportStack;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.ColorType;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.ItemDrawable;
import com.cleanroommc.modularui.drawable.Stencil;
import com.cleanroommc.modularui.drawable.UITexture;
import com.cleanroommc.modularui.integration.recipeviewer.RecipeViewerGhostIngredientSlot;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetTheme;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.utils.Interpolation;
import com.cleanroommc.modularui.value.DoubleValue;
import com.cleanroommc.modularui.value.ObjectValue;
import com.cleanroommc.modularui.value.StringValue;
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.GenericListSyncHandler;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.InteractionSyncHandler;
import com.cleanroommc.modularui.value.sync.LongSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.StringSyncValue;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.ScrollWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widget.scroll.HorizontalScrollData;
import com.cleanroommc.modularui.widget.scroll.VerticalScrollData;
import com.cleanroommc.modularui.widget.sizer.Area;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.ItemDisplayWidget;
import com.cleanroommc.modularui.widgets.ListWidget;
import com.cleanroommc.modularui.widgets.PageButton;
import com.cleanroommc.modularui.widgets.PagedWidget;
import com.cleanroommc.modularui.widgets.ProgressWidget;
import com.cleanroommc.modularui.widgets.TextWidget;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.xyp.gtneverreset.common.machine.multiblock.LargeBeeBreeder;
import com.xyp.gtneverreset.common.machine.multiblock.bee.BeeBreedingHelper;
import com.xyp.gtneverreset.common.machine.multiblock.bee.BeeBreedingHelper.FoundationRequirement;
import com.xyp.gtneverreset.common.machine.multiblock.bee.BeeBreedingPlanner;
import com.xyp.gtneverreset.config.BeeBreederConfig;

import codechicken.nei.PositionedStack;
import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import forestry.api.apiculture.EnumBeeType;
import gregtech.api.enums.GTValues;
import gregtech.api.modularui2.GTGuiTextures;
import gregtech.api.modularui2.GTWidgetThemes;
import gregtech.common.modularui2.widget.SlotLikeButtonWidget;

public final class LargeBeeBreederGui extends RightTabbedMachineGui<LargeBeeBreeder> {

    private static final int PAGE_WIDTH = BODY_WIDTH;
    private static final int PAGE_HEIGHT = 114;
    private static final int PAGE_BODY_HEIGHT = PAGE_HEIGHT + 82;
    private static final int SPECIES_COLUMNS = 10;
    private static final int SPECIES_ROWS = 3;
    private static final int SPECIES_PER_PAGE = SPECIES_COLUMNS * SPECIES_ROWS;
    private static final int ROUTE_HEIGHT = PAGE_BODY_HEIGHT - 18;
    private static final int ROUTE_WIDTH = ROUTE_VIEWPORT_WIDTH - 4;
    private static final float MIN_ROUTE_ZOOM = 0.25F;
    private static final float MAX_ROUTE_ZOOM = 2F;
    private static final UITexture ARROW_EMPTY = GTGuiTextures.PROGRESSBAR_ARROW_STANDARD.getSubArea(0, 0, 1, 0.5F);
    private static final UITexture ARROW_FULL = GTGuiTextures.PROGRESSBAR_ARROW_STANDARD.getSubArea(0, 0.5F, 1, 1);
    private static final UITexture ARROW_COMPLETE = ARROW_FULL.withColorOverride(0xFF55DD55);
    private static final UITexture ROUTE_ARROW_EMPTY = new RouteArrowTexture(false, 0);
    private static final UITexture ROUTE_ARROW_FULL = new RouteArrowTexture(true, 0);
    private static final UITexture ROUTE_ARROW_COMPLETE = new RouteArrowTexture(true, 0xFF55DD55);

    private String targetDraft;
    private int cachedRevision = Integer.MIN_VALUE;
    private List<String> serverArchive = Collections.emptyList();
    private List<String> serverReachable = Collections.emptyList();
    private List<NBTTagCompound> serverSteps = Collections.emptyList();
    private String serverRouteTarget = "";
    private final Map<String, BeeBreedingHelper.BreedingStep> serverRoute = new LinkedHashMap<>();
    private List<String> archive = Collections.emptyList();
    private Set<String> archivedSpecies = Collections.emptySet();
    private List<String> reachable = Collections.emptyList();
    private List<NBTTagCompound> steps = Collections.emptyList();
    private Set<String> activeSpecies = Collections.emptySet();
    private List<NBTTagCompound> activeSteps = Collections.emptyList();
    private final Map<String, ItemStack> beeIcons = new HashMap<>();
    private final Map<String, ItemStack> princessIcons = new HashMap<>();
    private final Map<String, FoundationDisplay> foundationDisplays = new HashMap<>();
    private List<NBTTagCompound> missingFoundations = Collections.emptyList();
    private final SpeciesListView archiveView = new SpeciesListView(() -> archive);
    private final SpeciesListView reachableView = new SpeciesListView(() -> reachable);
    private StringSyncValue draft;
    private StringSyncValue target;
    private BooleanSyncValue valid;
    private IntSyncValue femaleCount;
    private IntSyncValue pending;
    private IntSyncValue parallel;
    private IntSyncValue bonus;
    private IntSyncValue voltageTier;
    private LongSyncValue energy;
    private StringSyncValue missing;
    private IntSyncValue progressTime;
    private IntSyncValue maxProgressTime;
    private BooleanSyncValue machineActive;
    private BooleanSyncValue seedOutput;
    private BooleanSyncValue seedPreparation;
    private IntSyncValue seedType;
    private StringSyncValue seedSpecies;
    private BreedingRouteWidget routeWidget;

    public LargeBeeBreederGui(LargeBeeBreeder multiblock) {
        super(multiblock, PAGE_BODY_HEIGHT, "breeder", 3, true);
        targetDraft = multiblock.getTargetBeeSpecies();
        withMachineModeIcons(
            GTGuiTextures.OVERLAY_BUTTON_MACHINEMODE_DEFAULT,
            GTGuiTextures.OVERLAY_BUTTON_MACHINEMODE_LPF_FLUID,
            GTGuiTextures.OVERLAY_BUTTON_MACHINEMODE_LPF_METAL);
    }

    @Override
    protected void registerSyncValues(PanelSyncManager sync) {
        super.registerSyncValues(sync);
        progressTime = sync.findSyncHandler("progressTime", IntSyncValue.class);
        maxProgressTime = sync.findSyncHandler("maxProgressTime", IntSyncValue.class);
        machineActive = sync.findSyncHandler("machineActive", BooleanSyncValue.class);
        target = new StringSyncValue(multiblock::getTargetBeeSpecies);
        draft = new StringSyncValue(
            () -> targetDraft,
            value -> targetDraft = value.length() > 256 ? value.substring(0, 256) : value).allowC2S();
        valid = new BooleanSyncValue(multiblock::isTargetInputValid);
        femaleCount = new IntSyncValue(multiblock::getAvailableFemaleCount);
        pending = new IntSyncValue(multiblock::getPendingPrincessOutputs);
        parallel = new IntSyncValue(multiblock::getMaxParallelBreedingSteps);
        bonus = new IntSyncValue(multiblock::getMutationChanceBonus);
        voltageTier = new IntSyncValue(multiblock::getBreedingVoltageTier);
        seedOutput = new BooleanSyncValue(multiblock::isSeedOutputCycle);
        seedPreparation = new BooleanSyncValue(multiblock::isSeedPreparation);
        seedType = new IntSyncValue(
            () -> multiblock.getSeedOutputType()
                .ordinal());
        seedSpecies = new StringSyncValue(multiblock::getSeedOutputSpecies);
        energy = new LongSyncValue(
            () -> multiblock.isSeedPreparation() || multiblock.isSeedOutputCycle()
                ? multiblock.getSeedEnergyCostPerTick()
                : multiblock.getEuPerBreedingAttempt());
        missing = new StringSyncValue(() -> multiblock.isAllTasksBlocked() ? multiblock.getMissingDroneSpecies() : "");
        sync.syncValue("beeTarget", target);
        sync.syncValue("beeDraft", draft);
        sync.syncValue("beeValid", valid);
        sync.syncValue("beeFemaleCount", femaleCount);
        sync.syncValue("beePending", pending);
        sync.syncValue("beeParallel", parallel);
        sync.syncValue("beeBonus", bonus);
        sync.syncValue("beeVoltageTier", voltageTier);
        sync.syncValue("beeEnergy", energy);
        sync.syncValue("beeMissing", missing);
        sync.syncValue("beeSeedOutput", seedOutput);
        sync.syncValue("beeSeedPreparation", seedPreparation);
        sync.syncValue("beeSeedType", seedType);
        sync.syncValue("beeSeedSpecies", seedSpecies);
        sync.syncValue("beeApply", new InteractionSyncHandler().setOnMousePressed(mouse -> {
            if (mouse.mouseButton != 0) return;
            if (mouse.isClient()) {
                var species = BeeBreedingHelper.getSpeciesByUID(targetDraft.trim());
                if (species == null) species = BeeBreedingHelper.getSpeciesByName(targetDraft.trim());
                if (species != null) draft.setStringValue(species.getUID());
            } else {
                multiblock.setTargetBeeSpecies(targetDraft);
                if (multiblock.isTargetInputValid()) targetDraft = multiblock.getTargetBeeSpecies();
            }
        }));
        GenericListSyncHandler<String> archiveSync = new GenericListSyncHandler<>(this::archiveSnapshot, value -> {
            archive = value;
            archivedSpecies = new HashSet<>(value);
        }, ByteBufUtils::readUTF8String, ByteBufUtils::writeUTF8String, String::equals, value -> value);
        GenericListSyncHandler<NBTTagCompound> routeSync = new GenericListSyncHandler<>(
            this::routeSnapshot,
            value -> steps = value,
            ByteBufUtils::readTag,
            ByteBufUtils::writeTag,
            NBTTagCompound::equals,
            value -> (NBTTagCompound) value.copy());
        sync.syncValue("beeArchive", archiveSync);
        sync.syncValue(
            "beeReachable",
            new GenericListSyncHandler<>(
                this::reachableSnapshot,
                value -> reachable = value,
                ByteBufUtils::readUTF8String,
                ByteBufUtils::writeUTF8String,
                String::equals,
                value -> value));
        sync.syncValue("beeRoute", routeSync);
        sync.syncValue("beeMissingFoundations", new GenericListSyncHandler<>(() -> {
            List<NBTTagCompound> tags = new ArrayList<>();
            for (FoundationRequirement requirement : multiblock.getMissingFoundations()) tags.add(requirement.toNBT());
            return tags;
        },
            value -> missingFoundations = value,
            ByteBufUtils::readTag,
            ByteBufUtils::writeTag,
            NBTTagCompound::equals,
            value -> (NBTTagCompound) value.copy()));
        sync.syncValue("beeActiveSteps", new GenericListSyncHandler<>(this::activeSnapshot, value -> {
            activeSteps = value;
            activeSpecies = new HashSet<>();
            for (NBTTagCompound step : value) activeSpecies.add(step.getString("result"));
        },
            ByteBufUtils::readTag,
            ByteBufUtils::writeTag,
            NBTTagCompound::equals,
            value -> (NBTTagCompound) value.copy()));
    }

    private List<NBTTagCompound> activeSnapshot() {
        List<NBTTagCompound> snapshot = new ArrayList<>();
        for (BeeBreedingHelper.BreedingStep step : multiblock.getActiveBreedingSteps()) {
            NBTTagCompound tag = new NBTTagCompound();
            writeParentSpecies(tag, step);
            tag.setString("result", step.result);
            tag.setDouble("chance", Math.min(100D, step.chance));
            snapshot.add(tag);
        }
        return snapshot;
    }

    private void writeParentSpecies(NBTTagCompound tag, BeeBreedingHelper.BreedingStep step) {
        String female = multiblock.getFemaleParentSpecies(step);
        tag.setString("femaleParent", female);
        tag.setString("droneParent", female.equals(step.parent1) ? step.parent2 : step.parent1);
    }

    private List<String> archiveSnapshot() {
        refreshSnapshots();
        return serverArchive;
    }

    private List<NBTTagCompound> routeSnapshot() {
        refreshSnapshots();
        return serverSteps;
    }

    private List<String> reachableSnapshot() {
        refreshSnapshots();
        return serverReachable;
    }

    private void refreshSnapshots() {
        if (cachedRevision == multiblock.getBreedingRevision()) return;
        cachedRevision = multiblock.getBreedingRevision();
        List<String> nextArchive = new ArrayList<>(
            multiblock.getDronePool()
                .getAvailableSpecies());
        Collections.sort(nextArchive);
        if (!serverArchive.equals(nextArchive)) {
            serverArchive = nextArchive;
            serverReachable = BeeBreedingPlanner.findReachableSpecies(new HashSet<>(serverArchive));
        }
        String currentTarget = multiblock.getTargetBeeSpecies();
        if (!serverRouteTarget.equals(currentTarget)) {
            serverRouteTarget = currentTarget;
            serverRoute.clear();
        }
        Set<String> remaining = new HashSet<>();
        for (BeeBreedingHelper.BreedingStep step : multiblock.getBreedingSteps()) {
            remaining.add(step.result);
            serverRoute.put(step.result, step);
        }
        // Keep completed steps visible; remove unfinished branches discarded by replanning.
        serverRoute.entrySet()
            .removeIf(
                entry -> !remaining.contains(entry.getKey()) && !multiblock.getDronePool()
                    .hasDrone(entry.getKey()));
        serverSteps = new ArrayList<>();
        for (BeeBreedingHelper.BreedingStep step : serverRoute.values()) {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setString("parent1", step.parent1);
            tag.setString("parent2", step.parent2);
            writeParentSpecies(tag, step);
            tag.setBoolean("parentsAvailable", multiblock.hasBreedingParents(step));
            tag.setString("result", step.result);
            tag.setDouble("chance", Math.min(100.0D, step.chance + multiblock.getMutationChanceBonus()));
            tag.setInteger("requiredVoltageTier", LargeBeeBreeder.getSpeciesVoltageTier(step.result));
            NBTTagList foundations = new NBTTagList();
            if (BeeBreederConfig.requireMutationFoundations) {
                for (FoundationRequirement requirement : step.foundations) {
                    NBTTagCompound foundation = requirement.toNBT();
                    ItemStack present = multiblock.findFoundation(requirement);
                    if (present != null) foundation.setTag("present", present.writeToNBT(new NBTTagCompound()));
                    foundations.appendTag(foundation);
                }
            }
            tag.setTag("foundations", foundations);
            serverSteps.add(tag);
        }
    }

    @Override
    protected void addPages(PagedWidget<?> content, ModularPanel panel, PanelSyncManager sync) {
        content.addPage(operationPage(panel, sync))
        // @formatter:off
// #tr gtnr.bee_breeder.search
// # Search name or UID; select a species to fill the target
// # zh_CN 搜索名称或 UID；点击蜂种可填入目标
// #tr gtnr.bee_breeder.no_matches
// # No matching archived species
// # zh_CN 没有符合条件的已解锁蜂种
// @formatter:on
            .addPage(speciesPage(archiveView, "gtnr.bee_breeder.search", "gtnr.bee_breeder.no_matches"))
            // @formatter:off
// #tr gtnr.bee_breeder.reachable_hint
// # Search name / UID: reachable but unarchived (all breeding steps)
// # zh_CN 搜索名称 / UID：根据档案可经多步杂交获得、尚未存档的蜂种
// #tr gtnr.bee_breeder.no_reachable_matches
// # No matching unarchived species are reachable from the current archive
// # zh_CN 当前档案没有符合条件的可杂交未存档蜂种
// @formatter:on
            .addPage(
                speciesPage(reachableView, "gtnr.bee_breeder.reachable_hint", "gtnr.bee_breeder.no_reachable_matches"))
            .addPage(routePage());
    }

    @Override
    protected PageButton[] createPageTabs() {
        ItemStack princess = beeIcon("forestry.speciesCommon", EnumBeeType.PRINCESS);
        IDrawable runIcon = princess == null ? GTGuiTextures.OVERLAY_BUTTON_POWER_SWITCH_ON
            : new ItemDrawable(princess);
        return new PageButton[] {
            // #tr gtnr.bee_breeder.run
            // # Operation
            // # zh_CN 运行
            tab(0, runIcon, "gtnr.bee_breeder.run"),
            // #tr gtnr.bee_breeder.archive
            // # Species Archive
            // # zh_CN 物种档案
            tab(1, new ItemDrawable(Items.book), "gtnr.bee_breeder.archive"),
            // #tr gtnr.bee_breeder.reachable
            // # Breedable Bees
            // # zh_CN 可杂交到的蜂种
            tab(2, new ItemDrawable(Items.wheat), "gtnr.bee_breeder.reachable"),
            // #tr gtnr.bee_breeder.route
            // # Breeding Route
            // # zh_CN 杂交路线
            tab(3, new ItemDrawable(Items.map), "gtnr.bee_breeder.route") };
    }

    private ParentWidget<?> operationPage(ModularPanel panel, PanelSyncManager sync) {
        ParentWidget<?> page = new ParentWidget<>().pos(0, 0)
            .size(PAGE_WIDTH, PAGE_HEIGHT);
        page.child(
            new BeeSpeciesDropTextField().value(draft)
                .setMaxLength(256)
                .autoUpdateOnChange(true)
                .pos(0, 0)
                .size(PAGE_WIDTH - 48, 18)
                .tooltipBuilder(

                // @formatter:off
// #tr gtnr.bee_breeder.target_hint
// # Enter a species name / UID, or drop a bee from NEI
// # zh_CN 输入蜂种名称 / UID，或从 NEI 拖入蜜蜂
// @formatter:on
                    t -> t.addLine(IKey.lang("gtnr.bee_breeder.target_hint"))

                    // @formatter:off
// #tr gtnr.bee_breeder.draft_hint
// # Press Apply to confirm. Apply an empty field to clear the target.
// # zh_CN 点击应用确认；留空后应用可清除目标。
// @formatter:on
                        .addLine(IKey.lang("gtnr.bee_breeder.draft_hint"))));
        page.child(
            new ButtonWidget<>().pos(PAGE_WIDTH - 44, 0)
                .size(44, 18)
                .background(GTGuiTextures.BUTTON_STANDARD)
                .hoverBackground(GTGuiTextures.BUTTON_STANDARD_PRESSED)

                // @formatter:off
// #tr gtnr.bee_breeder.apply
// # Apply
// # zh_CN 应用
// @formatter:on
                .overlay(IKey.lang("gtnr.bee_breeder.apply"))
                .syncHandler("beeApply")
                .tooltipAutoUpdate(true)
                .tooltipBuilder(t -> t.addLine(IKey.lang(valid.getBoolValue() ? "gtnr.bee_breeder.draft_hint"

                // @formatter:off
// #tr gtnr.bee_breeder.invalid_target
// # Unknown species. The current target has not changed.
// # zh_CN 未找到该蜂种，当前目标保持不变。
// @formatter:on
                    : "gtnr.bee_breeder.invalid_target"))));
        page.child(
            fittedText(this::previewChance, 0, 22, 114, 0.85F).tooltipAutoUpdate(true)
                .tooltipBuilder(

                // @formatter:off
// #tr gtnr.bee_breeder.current_target
// # Target: %s
// # zh_CN 当前目标：%s
// @formatter:on
                    t -> t.addLine(tr("gtnr.bee_breeder.current_target", speciesOrEmpty(target.getStringValue())))));
        page.child(fittedText(

        // @formatter:off
            // #tr gtnr.bee_breeder.total_progress
            // # Total progress: %s%%
            // # zh_CN 总进度：%s%%
            // @formatter:on
            () -> tr("gtnr.bee_breeder.total_progress", Math.round(routeProgress() * 100)),
            124,
            22,
            PAGE_WIDTH - 124,
            0.85F).tooltipAutoUpdate(true)
                .tooltipBuilder(t -> t.addLine(routeProgressText())

                // @formatter:off
// #tr gtnr.bee_breeder.route_session
// # Completed / planned breeding steps tracked while this GUI is open. Reopening starts from the remaining route.
// # zh_CN 本次打开 GUI 后记录的已完成 / 规划杂交步骤；重新打开时从剩余路线开始统计。
// @formatter:on
                    .addLine(IKey.lang("gtnr.bee_breeder.route_session"))));
        page.child(beeSlot(() -> previewSpecies("femaleParent"), () -> EnumBeeType.PRINCESS, 20, 38));
        page.child(text(() -> "+", 44, 41, 10));
        page.child(beeSlot(() -> previewSpecies("droneParent"), 60, 38));
        page.child(
            breedingArrow(this::previewStep, this::previewProgress, 104, 38).tooltipAutoUpdate(true)
                .tooltipBuilder(t -> {
                    t.addLine(tr(

                // @formatter:off
// #tr gtnr.bee_breeder.attempt_time
// # Current attempt: %.1f / %.1f s
// # zh_CN 本次尝试：%.1f / %.1f 秒
// @formatter:on
                        "gtnr.bee_breeder.attempt_time",
                        progressTime.getIntValue() / 20D,
                        maxProgressTime.getIntValue() / 20D));
                    t.addLine(previewEnergy());
                }));
        page.child(beeSlot(() -> previewSpecies("result"), this::outputBeeType, 156, 38));
        page.child(fittedText(() -> speciesOrEmpty(previewSpecies("result")), 180, 41, 52, 0.75F));
        page.child(fittedText(

        // @formatter:off
            // #tr gtnr.bee_breeder.overview
            // # Female bees %s | Pending %s | Archive %s | Parallel %s
            // # zh_CN 雌蜂 %s | 待输出 %s | 档案 %s | 并行 %s
            // @formatter:on
            () -> tr(
                "gtnr.bee_breeder.overview",
                femaleCount.getIntValue(),
                pending.getIntValue(),
                archive.size(),
                parallel.getIntValue()),
            0,
            58,
            PAGE_WIDTH,
            0.8F).tooltipAutoUpdate(true)
                .tooltipBuilder(
                    t -> t.addLine(routeProgressText())
                        .addLine(previewEnergy())));
        page.child(createTerminalRow(panel, sync).pos(0, 72));
        return page;
    }

    @Override
    protected int getTerminalRowWidth() {
        return PAGE_WIDTH;
    }

    @Override
    protected int getTerminalRowHeight() {
        return 42;
    }

    @Override
    protected int getTerminalWidgetWidth() {
        return PAGE_WIDTH;
    }

    @Override
    protected int getTerminalWidgetHeight() {
        return 42;
    }

    @Override
    protected ListWidget<IWidget, ?> createTerminalTextWidget(PanelSyncManager sync, ModularPanel panel) {
        return super.createTerminalTextWidget(sync, panel).paddingRight(64)
            .child(terminalText(this::missingText))
            .child(
                new MissingFoundationsWidget().width(PAGE_WIDTH - 72)
                    .setEnabledIf(widget -> !missingFoundations.isEmpty()));
    }

    @Override
    protected Flow createTerminalRightCornerColumn(ModularPanel panel, PanelSyncManager sync) {
        return Flow.row()
            .coverChildren()
            .rightRel(0, 6, 0)
            .bottomRel(0, 6, 0)
            .childIf(multiblock.supportsShutdownReasonHoverable(), () -> createShutdownReasonHoverableTerminal(sync))
            .childIf(multiblock.supportsMaintenanceIssueHoverable(), () -> createMaintIssueHoverableTerminal(sync))
            .childIf(multiblock.supportsLogo(), () -> makeLogoWidget(sync, panel));
    }

    private ParentWidget<?> speciesPage(SpeciesListView view, String hintKey, String emptyKey) {
        ParentWidget<?> page = new ParentWidget<>().pos(0, 0)
            .size(PAGE_WIDTH, PAGE_HEIGHT);
        page.child(
            new TextFieldWidget().value(view.search)
                .setMaxLength(128)
                .autoUpdateOnChange(true)
                .pos(0, 0)
                .size(PAGE_WIDTH, 18)
                .tooltipBuilder(t -> t.addLine(IKey.lang(hintKey))));
        for (int index = 0; index < SPECIES_PER_PAGE; index++) {
            final int slot = index;
            page.child(
                beeSlot(() -> view.uid(slot), 7 + index % SPECIES_COLUMNS * 22, 24 + index / SPECIES_COLUMNS * 22)
                    .setEnabledIf(
                        widget -> !view.uid(slot)
                            .isEmpty())

                    // @formatter:off
// #tr gtnr.bee_breeder.select_species
// # Click to fill the target, then press Apply to confirm.
// # zh_CN 点击填入目标，再点击应用确认。
// @formatter:on
                    .tooltipBuilder(t -> t.addLine(IKey.lang("gtnr.bee_breeder.select_species")))
                    .onMousePressed(button -> {
                        if (button == 0) {
                            String uid = view.uid(slot);
                            if (!uid.isEmpty()) {
                                draft.setStringValue(uid);
                                pages.setPage(0);
                            }
                        }
                        return true;
                    }));
        }
        page.child(
            IKey.lang(emptyKey)
                .asWidget()
                .pos(6, 38)
                .size(PAGE_WIDTH - 12, 44)
                .color(0xFF202020)
                .shadow(false)
                .setEnabledIf(
                    widget -> view.filtered()
                        .isEmpty()));
        page.child(
            new ButtonWidget<>().pos(0, 96)
                .size(18, 16)
                .background(GTGuiTextures.BUTTON_STANDARD)
                .overlay(IKey.str("<"))
                .onMousePressed(button -> {
                    if (button == 0) view.page = Math.max(0, view.page - 1);
                    return true;
                }));
        page.child(
            new ButtonWidget<>().pos(PAGE_WIDTH - 18, 96)
                .size(18, 16)
                .background(GTGuiTextures.BUTTON_STANDARD)
                .overlay(IKey.str(">"))
                .onMousePressed(button -> {
                    if (button == 0) view.page = Math.min(view.pageCount() - 1, view.page + 1);
                    return true;
                }));
        page.child(text(() -> tr(

        // @formatter:off
            // #tr gtnr.bee_breeder.archive_count
            // # %s species | Page %s/%s
            // # zh_CN %s 个蜂种 | 第 %s/%s 页
            // @formatter:on
            "gtnr.bee_breeder.archive_count",
            view.filtered()
                .size(),
            view.page + 1,
            view.pageCount()), 24, 98, PAGE_WIDTH - 48).alignment(Alignment.CENTER));
        return page;
    }

    private ParentWidget<?> routePage() {
        ParentWidget<?> page = new ParentWidget<>().pos(0, 0)
            .size(PAGE_WIDTH, PAGE_BODY_HEIGHT);
        VerticalScrollData vertical = new VerticalScrollData();
        HorizontalScrollData horizontal = new HorizontalScrollData();
        ScrollWidget<?> viewport = new BreedingRouteViewport(vertical).showScrollShadows(false)
            .name("breeder_route")
            .pos(0, 18)
            .size(ROUTE_VIEWPORT_WIDTH, ROUTE_HEIGHT)
            .background(IDrawable.EMPTY);
        viewport.getScrollArea()
            .setScrollDataX(horizontal);
        routeWidget = new BreedingRouteWidget(viewport, vertical, horizontal);
        viewport.child(routeWidget);
        page.child(progressArrow(this::routeProgress, 0, 0));
        page.child(
            fittedText(this::routeProgressText, 24, 3, PAGE_WIDTH - 48, 0.8F).tooltipAutoUpdate(true)
                .tooltipBuilder(t -> t.addLine(IKey.lang("gtnr.bee_breeder.route_session"))

                // @formatter:off
// #tr gtnr.bee_breeder.route_hint
// # Scroll or drag to pan; Ctrl + scroll to zoom; middle-click to restore 100% and focus the target. Green arrows mark completed mutations; filling arrows show active attempts.
// # zh_CN 滚动或拖动查看亲本谱系，Ctrl + 滚轮缩放，中键恢复 100% 并定位目标蜂种。绿色箭头表示繁育成功，填充中的箭头表示正在繁育。
// @formatter:on
                    .addLine(IKey.lang("gtnr.bee_breeder.route_hint"))));
        page.child(
            new ButtonWidget<>().pos(PAGE_WIDTH - 18, 0)
                .size(18)
                .background(GTGuiTextures.BUTTON_STANDARD)
                .overlay(new ItemDrawable(Items.compass).asIcon())

                // @formatter:off
// #tr gtnr.bee_breeder.focus_target
// # Scroll to the target bee
// # zh_CN 滚动到目标蜂种
// @formatter:on
                .tooltipBuilder(t -> t.addLine(IKey.lang("gtnr.bee_breeder.focus_target")))
                .onMousePressed(button -> {
                    if (button == 0) routeWidget.focusTarget();
                    return true;
                }));
        page.child(viewport);
        page.child(

        // @formatter:off
            // #tr gtnr.bee_breeder.no_steps
            // # No pending route. Select a target; archived targets need no further breeding.
            // # zh_CN 暂无待杂交步骤。请选择目标；已解锁目标无需再次杂交。
            // @formatter:on
            IKey.lang("gtnr.bee_breeder.no_steps")
                .asWidget()
                .pos(12, 34)
                .size(PAGE_WIDTH - 24, 54)
                .color(0xFF202020)
                .shadow(false)
                .setEnabledIf(
                    widget -> target.getStringValue()
                        .isEmpty()));
        return page;
    }

    private double cycleProgress() {
        int duration = maxProgressTime.getIntValue();
        return !machineActive.getBoolValue() || duration <= 0 ? 0D
            : Math.max(0D, Math.min(1D, (double) progressTime.getIntValue() / duration));
    }

    private int completedRouteSteps() {
        int count = 0;
        for (NBTTagCompound step : steps) {
            if (archivedSpecies.contains(step.getString("result"))) count++;
        }
        return count;
    }

    private double routeProgress() {
        if (steps.isEmpty()) return archivedSpecies.contains(target.getStringValue()) ? 1D : 0D;
        double progress = 0D;
        for (NBTTagCompound step : steps) progress += stepProgress(step);
        return progress / steps.size();
    }

    private String routeProgressText() {
        if (!target.getStringValue()
            .isEmpty() && archivedSpecies.contains(target.getStringValue())) {

            // @formatter:off
            // #tr gtnr.bee_breeder.unlocked
            // # Unlocked
            // # zh_CN 已解锁
            // @formatter:on
            return tr("gtnr.bee_breeder.unlocked");
        }

        // @formatter:off
        // #tr gtnr.bee_breeder.route_meter
        // # Route %s/%s
        // # zh_CN 路线 %s/%s
        // @formatter:on
        return tr("gtnr.bee_breeder.route_meter", completedRouteSteps(), steps.size());
    }

    private ItemStack beeIcon(String uid) {
        return beeIcon(uid, EnumBeeType.DRONE);
    }

    private ItemStack beeIcon(String uid, EnumBeeType type) {
        if (uid.isEmpty()) return null;
        boolean princess = type == EnumBeeType.PRINCESS;
        Map<String, ItemStack> icons = princess ? princessIcons : beeIcons;
        if (!icons.containsKey(uid))
            icons.put(uid, princess ? BeeBreedingHelper.createPrincess(uid) : BeeBreedingHelper.createDrone(uid));
        return icons.get(uid);
    }

    private String missingText() {
        String uid = missing.getStringValue();
        return uid.isEmpty() ? ""

        // @formatter:off
            // #tr gtnr.bee_breeder.missing
            // # Missing parent: %s
            // # zh_CN 缺少亲本：%s
            // @formatter:on
            : EnumChatFormatting.RED + tr("gtnr.bee_breeder.missing", BeeBreedingHelper.getSpeciesDisplayName(uid));
    }

    private static String speciesOrEmpty(String uid) {

        // @formatter:off
        // #tr gtnr.bee_breeder.unset
        // # Not selected
        // # zh_CN 未选择
        // @formatter:on
        return uid.isEmpty() ? tr("gtnr.bee_breeder.unset") : BeeBreedingHelper.getSpeciesDisplayName(uid);
    }

    private static Widget<?> fittedText(Supplier<String> value, int x, int y, int width, float scale) {
        return new Widget<>().pos(x, y)
            .size(width, 12)
            .overlay((context, left, top, w, h, theme) -> {
                String full = value.get();
                String label = full;
                if (context.getFontRenderer()
                    .getStringWidth(full) * scale > w) {
                    label = context.getFontRenderer()
                        .trimStringToWidth(full, (int) (w / scale) - 6) + "…";
                }
                GuiDraw.drawText(label, left, top + 2, scale, 0xFF202020, false);
            });
    }

    private static TextWidget<?> text(Supplier<String> value, int x, int y, int width) {
        return new TextWidget<>(IKey.dynamic(value)).pos(x, y)
            .size(width, 12)
            .alignment(Alignment.CenterLeft)
            .color(0xFF202020)
            .shadow(false);
    }

    private static TextWidget<?> terminalText(Supplier<String> value) {
        return new TextWidget<>(IKey.dynamic(value)).fullWidth()
            .widgetTheme(GTWidgetThemes.DISPLAY_TEXT_WHITE);
    }

    private static String tr(String key, Object... args) {
        return StatCollector.translateToLocalFormatted(key, args);
    }

    private static ProgressWidget progressArrow(DoubleSupplier progress, int x, int y) {
        return new ProgressWidget().value(new DoubleValue.Dynamic(progress, null))
            .texture(GTGuiTextures.PROGRESSBAR_ARROW_STANDARD, 20)
            .direction(ProgressWidget.Direction.RIGHT)
            .pos(x, y)
            .size(20, 18);
    }

    private ProgressWidget breedingArrow(Supplier<NBTTagCompound> step, DoubleSupplier progress, int x, int y) {
        return progressArrow(progress, x, y).texture(ARROW_EMPTY, ARROW_FULL, 20)
            .onUpdateListener(widget -> {
                NBTTagCompound current = step.get();
                widget.texture(
                    ARROW_EMPTY,
                    current != null && archivedSpecies.contains(current.getString("result")) ? ARROW_COMPLETE
                        : ARROW_FULL,
                    20);
            });
    }

    private NBTTagCompound previewStep() {
        if (isSeedPreview()) return null;
        if (!activeSteps.isEmpty()) return activeSteps.get(0);
        // @formatter:off
        // #tr gtnr.bee_breeder.ready
        // # Ready
        // # zh_CN 可杂交
        // @formatter:on
        for (NBTTagCompound step : steps) if (routeState(step).equals("gtnr.bee_breeder.ready")) return step;
        for (NBTTagCompound step : steps) if (!archivedSpecies.contains(step.getString("result"))) return step;
        for (NBTTagCompound step : steps) if (step.getString("result")
            .equals(target.getStringValue())) return step;
        return null;
    }

    private double previewProgress() {
        NBTTagCompound step = previewStep();
        return step == null ? cycleProgress() : stepProgress(step);
    }

    private String previewSpecies(String key) {
        if (isSeedPreview()) return key.equals("result") ? seedSpecies.getStringValue() : "";
        NBTTagCompound step = previewStep();
        return step != null ? step.getString(key) : key.equals("result") ? target.getStringValue() : "";
    }

    private String previewChance() {

        // @formatter:off
        // #tr gtnr.bee_breeder.invalid_short
        // # Unknown bee species
        // # zh_CN 未找到该蜂种
        // @formatter:on
        if (!valid.getBoolValue()) return EnumChatFormatting.DARK_RED + tr("gtnr.bee_breeder.invalid_short");
        double seedTime = LargeBeeBreeder.SEED_CYCLE_TICKS / 20D;
        if (seedPreparation.getBoolValue())
            // #tr gtnr.bee_breeder.seed_preparation
            // # Parent preparation: %.1f s / bee
            // # zh_CN 补充亲本：%.1f 秒 / 只
            return tr("gtnr.bee_breeder.seed_preparation", seedTime);
        if (seedOutput.getBoolValue())
            // #tr gtnr.bee_breeder.seed_output
            // # Seed output: %.1f s / bee
            // # zh_CN 种蜂输出：%.1f 秒 / 只
            return tr("gtnr.bee_breeder.seed_output", seedTime);
        NBTTagCompound step = previewStep();

        // @formatter:off
        // #tr gtnr.bee_breeder.chance
        // # Mutation chance: %.1f%%
        // # zh_CN 杂交成功率：%.1f%%
        // @formatter:on
        if (step != null) return tr("gtnr.bee_breeder.chance", step.getDouble("chance"));
        return tr(
            archivedSpecies.contains(target.getStringValue()) ? "gtnr.bee_breeder.unlocked" : "gtnr.bee_breeder.unset");
    }

    private String previewEnergy() {
        if (isSeedPreview())
            // #tr gtnr.bee_breeder.seed_energy
            // # Seed cycle: %s EU/t
            // # zh_CN 种蜂周期：%s EU/t
            return tr("gtnr.bee_breeder.seed_energy", energy.getLongValue());
        return tr("gtnr.bee_breeder.energy", energy.getLongValue(), bonus.getIntValue());
    }

    private boolean isSeedPreview() {
        return seedOutput.getBoolValue() || seedPreparation.getBoolValue();
    }

    private EnumBeeType outputBeeType() {
        return isSeedPreview() && seedType.getIntValue() == EnumBeeType.DRONE.ordinal() ? EnumBeeType.DRONE
            : EnumBeeType.PRINCESS;
    }

    private SlotLikeButtonWidget beeSlot(Supplier<String> species, int x, int y) {
        return beeSlot(species, () -> EnumBeeType.DRONE, x, y);
    }

    private SlotLikeButtonWidget beeSlot(Supplier<String> species, Supplier<EnumBeeType> type, int x, int y) {
        return new SlotLikeButtonWidget(() -> beeIcon(species.get(), type.get())).pos(x, y)
            .size(18)
            .tooltipAutoUpdate(true)
            .tooltipBuilder(t -> {
                ItemStack stack = beeIcon(species.get(), type.get());
                if (stack != null) t.addFromItem(stack);
            });
    }

    private String routeState(NBTTagCompound step) {
        String result = step.getString("result");
        if (archivedSpecies.contains(result)) return "gtnr.bee_breeder.unlocked";
        // @formatter:off
        // #tr gtnr.bee_breeder.low_voltage
        // # Insufficient voltage
        // # zh_CN 当前电压不足
        // @formatter:on
        if (voltageTier.getIntValue() < step.getInteger("requiredVoltageTier")) return "gtnr.bee_breeder.low_voltage";
        // @formatter:off
        // #tr gtnr.bee_breeder.active
        // # Breeding
        // # zh_CN 正在杂交
        // @formatter:on
        if (machineActive.getBoolValue() && activeSpecies.contains(result)) return "gtnr.bee_breeder.active";
        if (step.getBoolean("parentsAvailable")) return "gtnr.bee_breeder.ready";
        // @formatter:off
        // #tr gtnr.bee_breeder.waiting
        // # Waiting for parents
        // # zh_CN 等待亲本
        // @formatter:on
        return "gtnr.bee_breeder.waiting";
    }

    private double stepProgress(NBTTagCompound step) {
        return switch (routeState(step)) {
            case "gtnr.bee_breeder.unlocked" -> 1D;
            case "gtnr.bee_breeder.active" -> cycleProgress();
            default -> 0D;
        };
    }

    private NBTTagCompound currentStep(NBTTagCompound step) {
        for (NBTTagCompound active : activeSteps) {
            if (active.getString("result")
                .equals(step.getString("result"))) return active;
        }
        return step;
    }

    private void addRouteLink(BreedingRouteWidget canvas, RouteLink link) {
        canvas.child(
            progressArrow(() -> stepProgress(link.result.step), link.x, link.y).size(link.length, 18)
                .texture(ROUTE_ARROW_EMPTY, ROUTE_ARROW_FULL, link.length)
                .transform((widget, stack) -> {
                    stack.rotateZ(link.angle);
                    stack.translate(0, -9);
                })
                .onUpdateListener(
                    widget -> widget.texture(
                        ROUTE_ARROW_EMPTY,
                        archivedSpecies.contains(link.result.uid) ? ROUTE_ARROW_COMPLETE : ROUTE_ARROW_FULL,
                        link.length))
                .tooltipAutoUpdate(true)
                .tooltipBuilder(
                    t -> t.addLine(IKey.lang(routeState(link.result.step)))
                        .addLine(tr("gtnr.bee_breeder.chance", currentStep(link.result.step).getDouble("chance")))));
    }

    private FoundationDisplay foundationDisplay(NBTTagCompound tag) {
        FoundationRequirement requirement = FoundationRequirement.fromNBT(tag);
        return foundationDisplays.computeIfAbsent(requirement.key(), key -> new FoundationDisplay(requirement));
    }

    private ItemDisplayWidget foundationIcon(FoundationDisplay display) {
        return new ItemDisplayWidget().item(new ObjectValue.Dynamic<>(ItemStack.class, display, value -> {}))
            .size(14)
            .disableThemeBackground(true)
            .disableHoverThemeBackground(true)
            .tooltipAutoUpdate(true)
            .tooltipBuilder(t -> {
                ItemStack stack = display.get();
                if (stack != null) t.addFromItem(stack);
            });
    }

    private String foundationTooltipLine(NBTTagCompound tag) {
        ItemStack present = tag.hasKey("present") ? ItemStack.loadItemStackFromNBT(tag.getCompoundTag("present"))
            : null;
        String name = present == null ? foundationDisplay(tag).name() : present.getDisplayName();

        // @formatter:off
        // #tr gtnr.bee_breeder.required_foundation
        // # Required foundation: %s
        // # zh_CN 所需基石：%s
        // @formatter:on
        return tr("gtnr.bee_breeder.required_foundation", name)
            + (present == null ? "" : " " + EnumChatFormatting.GREEN + "✔" + EnumChatFormatting.RESET);
    }

    private final class MissingFoundationsWidget extends ParentWidget<MissingFoundationsWidget> {

        private List<NBTTagCompound> previous;

        @Override
        public void onUpdate() {
            super.onUpdate();
            if (previous == missingFoundations) return;
            previous = missingFoundations;
            removeAll();
            int y = 0;
            for (NBTTagCompound tag : missingFoundations) {
                FoundationDisplay display = foundationDisplay(tag);
                child(foundationIcon(display).pos(0, y));
                child(
                    fittedText(() -> EnumChatFormatting.AQUA + display.name(), 18, y + 3, PAGE_WIDTH - 90, 0.75F)
                        .tooltipAutoUpdate(true)
                        .tooltipBuilder(t -> {
                            ItemStack stack = display.get();
                            if (stack != null) t.addFromItem(stack);
                        }));
                y += 16;
            }
            height(y);
            scheduleResize();
        }
    }

    private static final class FoundationDisplay implements Supplier<ItemStack> {

        private final FoundationRequirement requirement;
        private ItemStack[] alternatives;

        private FoundationDisplay(FoundationRequirement requirement) {
            this.requirement = requirement;
        }

        @Override
        public ItemStack get() {
            if (alternatives == null) {
                List<ItemStack> candidates = requirement.getAlternatives();
                if (candidates.isEmpty()) return null;
                alternatives = new PositionedStack(candidates, 0, 0).items;
            }
            return alternatives.length == 0 ? null
                : alternatives[(int) (System.currentTimeMillis() / 1000 % alternatives.length)];
        }

        private String name() {
            ItemStack stack = get();

            // @formatter:off
            // #tr gtnr.bee_breeder.foundation_unavailable
            // # No registered foundation item
            // # zh_CN 没有已注册的基石物品
            // @formatter:on
            return stack == null ? tr("gtnr.bee_breeder.foundation_unavailable") : stack.getDisplayName();
        }
    }

    private final class BreedingRouteWidget extends ParentWidget<BreedingRouteWidget>
        implements IViewport, Interactable {

        private final ScrollWidget<?> viewport;
        private final VerticalScrollData vertical;
        private final HorizontalScrollData horizontal;
        private List<NBTTagCompound> lastSteps;
        private String lastTarget = "";
        private RouteLayout layout = new RouteLayout(Collections.emptyList(), "");
        private final Animator zoomAnimation = new Animator().duration(160)
            .curve(Interpolation.QUAD_OUT)
            .onUpdate(this::applyZoom);
        private float zoom = 1F;
        private float targetZoom = 1F;
        private float zoomAnchorX;
        private float zoomAnchorY;
        private float zoomContentX;
        private float zoomContentY;
        private int dragX;
        private int dragY;
        private int startScrollX;
        private int startScrollY;

        private BreedingRouteWidget(ScrollWidget<?> viewport, VerticalScrollData vertical,
            HorizontalScrollData horizontal) {
            this.viewport = viewport;
            this.vertical = vertical;
            this.horizontal = horizontal;
            pos(0, 0).size(ROUTE_WIDTH, ROUTE_HEIGHT - 4);
        }

        @Override
        public void onUpdate() {
            super.onUpdate();
            String currentTarget = target.getStringValue();
            if (lastSteps == steps && lastTarget.equals(currentTarget)) return;
            boolean targetChanged = !lastTarget.equals(currentTarget) || lastSteps == null
                || (lastSteps.isEmpty() && !steps.isEmpty());
            lastSteps = steps;
            lastTarget = currentTarget;
            if (targetChanged) stopZoom();
            layout = new RouteLayout(steps, currentTarget);
            removeAll();
            for (RouteLink link : layout.links) addRouteLink(this, link);
            for (RouteNode node : layout.nodes.values()) {
                int requiredTier = node.step == null ? LargeBeeBreeder.getSpeciesVoltageTier(node.uid)
                    : node.step.getInteger("requiredVoltageTier");
                child(beeSlot(() -> node.uid, node.x, node.y).tooltipBuilder(t -> {

                    // @formatter:off
                    // #tr gtnr.bee_breeder.required_voltage
                    // # Required voltage: %s
                    // # zh_CN 需要电压：%s
                    // @formatter:on
                    t.addLine(tr("gtnr.bee_breeder.required_voltage", GTValues.VN[requiredTier]));
                    if (voltageTier.getIntValue() < requiredTier) {

                        t.addLine(EnumChatFormatting.RED + tr("gtnr.bee_breeder.low_voltage"));
                    }
                    if (node.step == null) return;
                    String state = routeState(node.step);
                    if (!state.equals("gtnr.bee_breeder.low_voltage")) t.addLine(IKey.lang(state));
                    t.addLine(tr("gtnr.bee_breeder.chance", currentStep(node.step).getDouble("chance")));
                    NBTTagList foundations = node.step.getTagList("foundations", 10);
                    for (int i = 0; i < foundations.tagCount(); i++) {
                        t.addLine(foundationTooltipLine(foundations.getCompoundTagAt(i)));
                    }
                }));
                if (node.step == null) continue;
                NBTTagList foundations = node.step.getTagList("foundations", 10);
                for (int i = 0; i < foundations.tagCount(); i++) {
                    child(
                        foundationIcon(foundationDisplay(foundations.getCompoundTagAt(i)))
                            .pos(node.x + 2, node.y + 20 + i * 16));
                }
            }
            updateCanvasSize();
            if (targetChanged) focusTarget();
            else {
                vertical.clamp(viewport.getScrollArea());
                horizontal.clamp(viewport.getScrollArea());
            }
        }

        private void focusTarget() {
            stopZoom();
            RouteNode node = layout.nodes.get(target.getStringValue());
            vertical.scrollTo(viewport.getScrollArea(), node == null ? 0 : Math.round((node.y - 10) * zoom));
            horizontal.scrollTo(
                viewport.getScrollArea(),
                node == null ? 0
                    : Math.round(contentOffsetX() + (node.x + 9) * zoom)
                        - horizontal.getFullVisibleSize(viewport.getScrollArea()) / 2);
        }

        private void resetView() {
            stopZoom();
            zoom = targetZoom = 1F;
            updateCanvasSize();
            focusTarget();
        }

        @Override
        public void transformChildren(IViewportStack stack) {
            stack.translate(contentOffsetX(), 0);
            stack.scale(zoom, zoom);
        }

        private float contentOffsetX() {
            return Math.max(0F, (ROUTE_WIDTH - layout.width * zoom) / 2F);
        }

        private void setZoom(float value, float anchorX, float anchorY) {
            float nextZoom = Math.max(MIN_ROUTE_ZOOM, Math.min(MAX_ROUTE_ZOOM, value));
            if (nextZoom == targetZoom) return;
            zoomAnimation.stop(true);
            zoomAnchorX = anchorX;
            zoomAnchorY = anchorY;
            zoomContentX = (horizontal.getScroll() + anchorX - contentOffsetX()) / zoom;
            zoomContentY = (vertical.getScroll() + anchorY) / zoom;
            targetZoom = nextZoom;
            zoomAnimation.bounds(zoom, targetZoom)
                .animate();
        }

        private void applyZoom(double value) {
            zoom = (float) value;
            updateCanvasSize();
            horizontal
                .scrollTo(viewport.getScrollArea(), Math.round(contentOffsetX() + zoomContentX * zoom - zoomAnchorX));
            vertical.scrollTo(viewport.getScrollArea(), Math.round(zoomContentY * zoom - zoomAnchorY));
        }

        private void updateCanvasSize() {
            int width = Math.max(ROUTE_WIDTH, (int) Math.ceil(layout.width * zoom));
            int height = Math.max(ROUTE_HEIGHT - 4, (int) Math.ceil(layout.height * zoom));
            size(width, height);
            getArea().setSize(width, height);
            horizontal.setScrollSize(width);
            vertical.setScrollSize(height);
            viewport.scheduleResize();
            scheduleResize();
        }

        private void stopZoom() {
            zoomAnimation.stop(true);
            targetZoom = zoom;
        }

        @Override
        public void dispose() {
            stopZoom();
            super.dispose();
        }

        @Override
        public @NotNull Result onMousePressed(int button) {
            if (button != 0) return Result.IGNORE;
            stopZoom();
            dragX = getContext().getAbsMouseX();
            dragY = getContext().getAbsMouseY();
            startScrollX = horizontal.getScroll();
            startScrollY = vertical.getScroll();
            return Result.SUCCESS;
        }

        @Override
        public void onMouseDrag(int button, long timeSinceClick) {
            if (button == 0) {
                vertical.scrollTo(viewport.getScrollArea(), startScrollY + dragY - getContext().getAbsMouseY());
                horizontal.scrollTo(viewport.getScrollArea(), startScrollX + dragX - getContext().getAbsMouseX());
            }
        }
    }

    private final class BreedingRouteViewport extends ScrollWidget<BreedingRouteViewport> {

        private final Area contentClip = new Area();

        private BreedingRouteViewport(VerticalScrollData vertical) {
            super(vertical);
        }

        @Override
        public @NotNull Result onMousePressed(int button) {
            if (button == 2) {
                routeWidget.resetView();
                return Result.SUCCESS;
            }
            if (button == 0) routeWidget.stopZoom();
            return super.onMousePressed(button);
        }

        @Override
        public boolean onMouseScroll(UpOrDown direction, int amount) {
            if (Interactable.hasControlDown()) {
                routeWidget.setZoom(
                    routeWidget.targetZoom * (float) Math.pow(1.2D, direction.modifier),
                    getContext().getMouseX(),
                    getContext().getMouseY());
                return true;
            }
            routeWidget.stopZoom();
            var area = getScrollArea();
            var scroll = area.getScrollX()
                .isScrollBarActive(area)
                && (Interactable.hasShiftDown() || !area.getScrollY()
                    .isScrollBarActive(area)) ? area.getScrollX() : area.getScrollY();
            if (!scroll.isScrollBarActive(area)) return false;
            int previous = scroll.getScroll();
            scroll.scrollBy(area, -direction.modifier * scroll.getScrollSpeed());
            return previous != scroll.getScroll() || scroll.isCancelScrollEdge();
        }

        @Override
        @SideOnly(Side.CLIENT)
        public void preDraw(ModularGuiContext context, boolean transformed) {
            if (!transformed) {
                var area = getScrollArea();
                contentClip.setSize(
                    area.getScrollX()
                        .getFullVisibleSize(area),
                    area.getScrollY()
                        .getFullVisibleSize(area));
                Stencil.applyAtZero(contentClip, context);
            }
        }
    }

    private static final class RouteLayout {

        private final Map<String, RouteNode> nodes = new LinkedHashMap<>();
        private final List<RouteLink> links = new ArrayList<>();
        private final int width;
        private final int height;

        private RouteLayout(List<NBTTagCompound> steps, String target) {
            Map<String, NBTTagCompound> byResult = new HashMap<>();
            for (NBTTagCompound step : steps) byResult.put(step.getString("result"), step);
            RouteNode root = new RouteNode(target);
            ArrayDeque<RouteNode> pending = new ArrayDeque<>();
            if (!target.isEmpty()) {
                nodes.put(target, root);
                pending.add(root);
            }
            Set<String> expanded = new HashSet<>();
            while (!pending.isEmpty()) {
                RouteNode result = pending.remove();
                result.step = byResult.get(result.uid);
                if (result.step == null || !expanded.add(result.uid)) continue;
                for (String key : new String[] { "parent1", "parent2" }) {
                    String uid = result.step.getString(key);
                    if (uid.isEmpty() || uid.equals(result.uid)) continue;
                    if (result.parents.stream()
                        .anyMatch(parent -> parent.uid.equals(uid))) continue;
                    RouteNode parent = new RouteNode(uid);
                    parent.depth = result.depth + 1;
                    result.parents.add(parent);
                    nodes.put("#parent:" + nodes.size(), parent);
                    pending.add(parent);
                }
            }
            int leaves = 0;
            for (RouteNode node : nodes.values()) if (node.parents.isEmpty()) leaves++;
            width = Math.max(ROUTE_WIDTH, leaves * 40 + 24);
            int nextLeaf = (width - leaves * 40) / 2 + 20;
            if (!target.isEmpty()) pending.push(root);
            while (!pending.isEmpty()) {
                RouteNode node = pending.pop();
                if (node.parents.isEmpty()) {
                    node.x = nextLeaf - 9;
                    nextLeaf += 40;
                } else {
                    for (int i = node.parents.size() - 1; i >= 0; i--) pending.push(node.parents.get(i));
                }
            }
            List<RouteNode> ordered = new ArrayList<>(nodes.values());
            Map<Integer, Integer> rowHeights = new HashMap<>();
            for (RouteNode node : ordered) rowHeights.merge(node.depth, node.height() + 46, Math::max);
            Map<Integer, Integer> rowPositions = new HashMap<>();
            int rowY = 10;
            for (int depth = 0; depth < rowHeights.size(); depth++) {
                rowPositions.put(depth, rowY);
                rowY += rowHeights.get(depth);
            }
            int bottom = 0;
            for (int i = ordered.size() - 1; i >= 0; i--) {
                RouteNode node = ordered.get(i);
                if (!node.parents.isEmpty()) {
                    int sum = 0;
                    for (RouteNode parent : node.parents) sum += parent.x;
                    node.x = sum / node.parents.size();
                }
                node.y = rowPositions.get(node.depth);
                bottom = Math.max(bottom, node.y + node.height() + 10);
            }
            for (RouteNode node : nodes.values()) {
                for (int i = 0; i < node.parents.size(); i++) links.add(new RouteLink(node.parents.get(i), node, i));
            }
            height = Math.max(ROUTE_HEIGHT - 4, bottom);
        }
    }

    private static final class RouteNode {

        private final String uid;
        private final List<RouteNode> parents = new ArrayList<>(2);
        private NBTTagCompound step;
        private int depth;
        private int x;
        private int y;

        private RouteNode(String uid) {
            this.uid = uid;
        }

        private int height() {
            return 18 + (step == null ? 0
                : step.getTagList("foundations", 10)
                    .tagCount() * 16);
        }
    }

    private static final class RouteLink {

        private final RouteNode result;
        private final int x;
        private final int y;
        private final int length;
        private final float angle;

        private RouteLink(RouteNode parent, RouteNode result, int input) {
            this.result = result;
            double toX = result.x + (result.parents.size() == 1 ? 9 : input == 0 ? -2 : 20);
            double toY = result.y + result.height() + 2;
            double dx = toX - parent.x - 9, dy = toY - parent.y - 9;
            double inset = Math.min(11D / Math.abs(dx), 11D / Math.abs(dy));
            x = (int) Math.round(parent.x + 9 + dx * inset);
            y = (int) Math.round(parent.y + 9 + dy * inset);
            length = (int) Math.round(Math.hypot(toX - x, toY - y));
            angle = (float) Math.atan2(toY - y, toX - x);
        }
    }

    private static final class RouteArrowTexture extends UITexture {

        private RouteArrowTexture(boolean full, int color) {
            super(
                GTGuiTextures.PROGRESSBAR_ARROW_STANDARD.getLocation(),
                0,
                full ? 0.5F : 0,
                1,
                full ? 1 : 0.5F,
                ColorType.DEFAULT,
                false,
                color);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public void draw(float x, float y, float width, float height) {
            drawArrow(x, y, width, height, 0, width, 0, 1);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public void drawSubArea(float x, float y, float width, float height, float uStart, float vStart, float uEnd,
            float vEnd, WidgetTheme theme) {
            if (uEnd <= uStart) return;
            applyColor(ColorType.DEFAULT.getColor(theme));
            float fullWidth = width / (uEnd - uStart);
            drawArrow(x, y, fullWidth, height, uStart * fullWidth, uEnd * fullWidth, vStart, vEnd);
        }

        @SideOnly(Side.CLIENT)
        private void drawArrow(float x, float y, float width, float height, float from, float to, float vStart,
            float vEnd) {
            // Preserve the cap and arrowhead; only the straight shaft grows with the connection.
            drawSlice(x, y, height, from, to, 0, 1, 0, 0.05F, vStart, vEnd);
            drawSlice(x, y, height, from, to, 1, width - 10, 0.05F, 0.5F, vStart, vEnd);
            drawSlice(x, y, height, from, to, width - 10, width, 0.5F, 1, vStart, vEnd);
        }

        @SideOnly(Side.CLIENT)
        private void drawSlice(float x, float y, float height, float from, float to, float start, float end,
            float sourceStart, float sourceEnd, float vStart, float vEnd) {
            float left = Math.max(from, start), right = Math.min(to, end);
            if (right <= left || end <= start) return;
            float first = sourceStart + (sourceEnd - sourceStart) * (left - start) / (end - start);
            float last = sourceStart + (sourceEnd - sourceStart) * (right - start) / (end - start);
            GuiDraw.drawTexture(
                location,
                x + left - from,
                y,
                x + right - from,
                y + height,
                lerpU(first),
                lerpV(vStart),
                lerpU(last),
                lerpV(vEnd),
                nonOpaque);
        }
    }

    private static final class SpeciesListView {

        private final Supplier<List<String>> source;
        private final StringValue search = new StringValue("");
        private List<String> lastSource;
        private List<String> filtered = Collections.emptyList();
        private String lastSearch;
        private int page;

        private SpeciesListView(Supplier<List<String>> source) {
            this.source = source;
        }

        private List<String> filtered() {
            List<String> values = source.get();
            String query = search.getStringValue()
                .trim()
                .toLowerCase(Locale.ROOT);
            if (lastSource != values || !query.equals(lastSearch)) {
                lastSource = values;
                lastSearch = query;
                page = 0;
                filtered = new ArrayList<>();
                for (String uid : values) {
                    if (uid.toLowerCase(Locale.ROOT)
                        .contains(query)
                        || BeeBreedingHelper.getSpeciesDisplayName(uid)
                            .toLowerCase(Locale.ROOT)
                            .contains(query)) {
                        filtered.add(uid);
                    }
                }
                filtered.sort(
                    Comparator.comparing(BeeBreedingHelper::getSpeciesDisplayName)
                        .thenComparing(uid -> uid));
            }
            return filtered;
        }

        private int pageCount() {
            return Math.max(1, (filtered().size() + SPECIES_PER_PAGE - 1) / SPECIES_PER_PAGE);
        }

        private String uid(int row) {
            List<String> values = filtered();
            int index = page * SPECIES_PER_PAGE + row;
            return index < values.size() ? values.get(index) : "";
        }
    }

    private static final class BeeSpeciesDropTextField extends TextFieldWidget
        implements RecipeViewerGhostIngredientSlot<ItemStack> {

        @Override
        public boolean handleDragAndDrop(@NotNull ItemStack stack, int button) {
            if (button != 0 || !BeeBreedingHelper.isBee(stack)) return false;
            String uid = BeeBreedingHelper.getBeeUID(stack);
            if (uid == null || uid.isEmpty()) return false;
            setText(uid);
            onTextChanged();
            return true;
        }
    }
}
