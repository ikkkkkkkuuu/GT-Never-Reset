package com.xyp.gtneverreset.client.projector;

import static com.xyp.gtneverreset.client.projector.ProjectorWidgets.BUTTON;
import static com.xyp.gtneverreset.client.projector.ProjectorWidgets.CONTROL;
import static com.xyp.gtneverreset.client.projector.ProjectorWidgets.LINE;
import static com.xyp.gtneverreset.client.projector.ProjectorWidgets.MENU;
import static com.xyp.gtneverreset.client.projector.ProjectorWidgets.SMALL;
import static com.xyp.gtneverreset.client.projector.ProjectorWidgets.column;
import static com.xyp.gtneverreset.client.projector.ProjectorWidgets.text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.LongConsumer;
import java.util.function.Predicate;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;

import org.lwjgl.input.Keyboard;

import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.factory.PlayerInventoryGuiData;
import com.cleanroommc.modularui.factory.inventory.InventoryTypes;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.screen.RichTooltip;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.github.bsideup.jabel.Desugar;
import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.gui.ProjectorMaterialSync;
import com.xyp.gtneverreset.common.item.items.MultiblockProjector;
import com.xyp.gtneverreset.common.packet.NetWorkHandler;
import com.xyp.gtneverreset.common.packet.ProjectorBuildActionPacket;
import com.xyp.gtneverreset.common.packet.ProjectorBuildActionPacket.Action;
import com.xyp.gtneverreset.common.projector.ProjectorBatch;
import com.xyp.gtneverreset.common.projector.ProjectorMachines;
import com.xyp.gtneverreset.common.projector.ProjectorOrientation;
import com.xyp.gtneverreset.common.projector.ProjectorPlan;
import com.xyp.gtneverreset.common.projector.ProjectorSimulation;
import com.xyp.gtneverreset.common.projector.ProjectorStructure;
import com.xyp.gtneverreset.common.projector.ProjectorStructure.Choice;
import com.xyp.gtneverreset.compat.bloodmagic.BloodRitualAdapter;
import com.xyp.gtneverreset.config.ClientConfig;
import com.xyp.gtneverreset.config.ConfigRegistry;
import com.xyp.gtneverreset.config.ProjectorConfig;
import com.xyp.gtneverreset.config.ScreenThemeConfig;
import com.xyp.gtnrlib.animation.StructureDeploymentStyle;
import com.xyp.gtnrlib.gui.theme.AE2Theme;
import com.xyp.gtnrlib.gui.theme.AE2Theme.Icon;
import com.xyp.gtnrlib.gui.theme.AE2Theme.Variant;
import com.xyp.gtnrlib.gui.theme.ae2.AE2Draw;
import com.xyp.gtnrlib.gui.theme.ae2.AE2Panels;
import com.xyp.gtnrlib.gui.theme.ae2.AE2SettingIcon;
import com.xyp.gtnrlib.gui.theme.ae2.IconSource;
import com.xyp.gtnrlib.gui.widget.AE2Button;
import com.xyp.gtnrlib.gui.widget.FadingNotice;
import com.xyp.gtnrlib.gui.widget.IconButton;
import com.xyp.gtnrlib.gui.widget.IconRowList;
import com.xyp.gtnrlib.gui.widget.ListRow;
import com.xyp.gtnrlib.gui.widget.NumberEntryWidget;
import com.xyp.gtnrlib.gui.widget.PageTabs;
import com.xyp.gtnrlib.gui.widget.VerticalButtonBar;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;

@SideOnly(Side.CLIENT)
public class ProjectorGui extends ModularPanel {

    public static final String LANG = "gtneverreset.projector.gui.", POSE = "gtneverreset.projector.pose.";
    public static final int MACHINES = 0, PARAMETERS = 1, HATCHES = 2, MATERIALS = 3, GENERATION = 4, BATCH = 5,
        ENGINEERING = 6;
    private static final String NAME = "multiblock_projector";
    private static final int WIDTH = MultiblockProjector.GUI_WIDTH, HEIGHT = MultiblockProjector.GUI_HEIGHT;
    private static final int BODY_LEFT = VerticalButtonBar.WIDTH - VerticalButtonBar.OVERLAP,
        BODY_RIGHT = AE2Theme.PAGE_TAB_SIZE - AE2Theme.PAGE_TAB_INSET, PAD = 8, TOP = 6, TABS_TOP = 22,
        STATUS_INSET = 5, REFRESH_TICKS = 20, NOTICE_MILLIS = 3000, PLAIN_MUTED = 0xFF808080, PLAIN_WELL = 0xFF1C1C22;
    private static final int CONTENT_WIDTH = WIDTH - BODY_LEFT - BODY_RIGHT - 2 * PAD,
        CONTENT_HEIGHT = HEIGHT - TOP - PAD, BODY_HEIGHT = CONTENT_HEIGHT - LINE - 4;
    public static final int RIGHT_WIDTH = 176, PAGE_HEIGHT = BODY_HEIGHT - LINE - BUTTON - 8;
    private static final int PREVIEW_WIDTH = CONTENT_WIDTH - RIGHT_WIDTH - 6;
    // #tr gtneverreset.projector.gui.tab_parameters
    // # Settings
    // # zh_CN 参数
    // #tr gtneverreset.projector.gui.tab_hatches
    // # Hatches
    // # zh_CN 仓室
    // #tr gtneverreset.projector.gui.tab_materials
    // # Materials
    // # zh_CN 材料
    // #tr gtneverreset.projector.gui.tab_machines
    // # Machine
    // # zh_CN 机器
    // #tr gtneverreset.projector.gui.tab_generation
    // # Generation
    // # zh_CN 生成
    // #tr gtneverreset.projector.gui.tab_batch
    // # Batch generation
    // # zh_CN 批量生成
    private static final String[] TAB_NAMES = { "tab_machines", "tab_parameters", "tab_hatches", "tab_materials",
        "tab_generation", "tab_batch",
        // #tr gtneverreset.projector.gui.engineering
        // # Engineering
        // # zh_CN 工程规划
        "engineering" };
    private static final IconSource[] TAB_ICONS = { Icon.BLOCK, Icon.GEAR, Icon.PROCESSOR, Icon.FILE,
        AE2SettingIcon.CRAFT_HAMMER, Icon.COPY, Icon.MOVE_TO };
    private static int lastAxis = 1;
    private static int lastPage = -1, lastLayerMachine, lastLayer = ProjectorPreviewWidget.ALL_LAYERS;

    public final ProjectorPlan working;
    public final ProjectorHatchPage hatches;
    public Variant variant;
    public int muted;
    public final int wellWidth;
    public boolean configChanged;
    private final int location;
    private final ProjectorPlan stored;
    private String themeId = ScreenThemeConfig.projector.themeId;
    private int goodColor, badColor;
    private boolean themeChanged;
    private final ProjectorBatchPreview.Cache previewCache = new ProjectorBatchPreview.Cache();
    private final ProjectorPreviewWidget preview;
    private final ProjectorEngineeringTab engineering;
    private final ProjectorMachineTab machines;
    private final ProjectorMaterialTab materialTab;
    private final List<NumberEntryWidget> batchInputs = new ArrayList<>();
    private ProjectorStructure shown;
    private static final long CONFIRM_MILLIS = 3_000;
    private Confirmation confirmation;
    private int page, ticks;
    private final FadingNotice notice = new FadingNotice().duration(NOTICE_MILLIS);
    private boolean displayChosen;
    private final LongLinkedOpenHashSet selectedPositions = new LongLinkedOpenHashSet();
    private ProjectorStructure selectionShape;
    private int[] selectionCells = new int[0];

    public ProjectorGui(PlayerInventoryGuiData data, ProjectorMaterialSync materialStock) {
        super(NAME);
        materialTab = new ProjectorMaterialTab(this, materialStock);
        size(WIDTH, HEIGHT);
        background(AE2Panels.panelBackground(this, BODY_LEFT, BODY_RIGHT)).disableThemeBackground(true)
            .disableHoverThemeBackground(true);
        variant = AE2Theme.variant(themeId);
        muted = variant == null ? PLAIN_MUTED : variant.colors.muted();
        goodColor = variant == null ? IconRowList.GOOD : variant.colors.good();
        badColor = variant == null ? IconRowList.BAD : variant.colors.bad();
        wellWidth = variant == null ? RIGHT_WIDTH : RIGHT_WIDTH - IconRowList.AE2_SCROLL_COLUMN;
        EntityPlayer player = data.getPlayer();
        int index = data.getSlotIndex();
        location = data.getInventoryType() == InventoryTypes.BAUBLES ? -index - 1
            : index == player.inventory.currentItem ? 0 : index + 1;
        stored = ProjectorPlan.read(data.getUsedItemStack());
        working = stored.copy();
        ProjectorClient.HISTORY.observe(location, working);
        machines = new ProjectorMachineTab(this);
        machines.refreshCarried(player);
        if (!working.hasMachine() && machines.firstCarried() > 0) selectMachine(machines.firstCarried());
        page = !working.hasMachine() ? MACHINES : lastPage >= 0 ? lastPage : PARAMETERS;
        int[] spot = ProjectorClient.takeSpot(working.machine);
        if (spot != null) {
            selectedPositions.add(ProjectorPlan.pack(spot[0], spot[1], spot[2]));
            page = HATCHES;
        }
        if (page == BATCH || page == GENERATION && !ProjectorClient.controlsPinned(location))
            working.batchProjection = page == BATCH;
        preview = new ProjectorPreviewWidget(this::previewStructure)
            .selection(this::selectedCells, cell -> select(cell, GuiScreen.isCtrlKeyDown()))
            .markers(() -> ClientConfig.projectorHatchOutlines, working)
            .facing(() -> working.hasMachine() ? working.facing : null);
        engineering = new ProjectorEngineeringTab(this, preview);
        preview.engineering(engineering, lastAxis);
        if (working.machine == lastLayerMachine) preview.restoreLayer(lastLayer);
        hatches = new ProjectorHatchPage(this::previewStructure, working, this::selectedCells, this::select);
        child(
            column().pos(BODY_LEFT + PAD, TOP)
                .size(CONTENT_WIDTH, CONTENT_HEIGHT)
                .childPadding(4)
                .child(titleRow())
                .child(
                    Flow.row()
                        .size(CONTENT_WIDTH, BODY_HEIGHT)
                        .childPadding(6)
                        .child(previewColumn())
                        .child(sideColumn())));
        buildTabs();
        child(toolbar());
    }

    @Override
    public float getScale() {
        float scale = ClientConfig.projectorScale / 100f;
        if (isValid()) {
            var screen = getScreen().getScreenArea();
            if (screen.width > 0 && screen.height > 0)
                scale = Math.min(scale, Math.min(screen.width / (float) WIDTH, screen.height / (float) HEIGHT));
        }
        return super.getScale() * scale;
    }

    void changeTheme() {
        themeChanged = true;
        var available = com.xyp.gtnrlib.gui.theme.ScreenTheme.values();
        ScreenThemeConfig.projector = available[(ScreenThemeConfig.projector.ordinal() + 1) % available.length];
    }

    private void styleMenus() {
        int channelMenus = ProjectorParameterTab.CHANNEL_MENUS;
        String[] menus = new String[channelMenus + 8];
        for (int i = 0; i < channelMenus; i++) menus[i] = MENU + "channel_" + i;
        // #tr gtneverreset.projector.gui.hatch_tier
        // # Hatch tier
        // # zh_CN 仓室等级
        menus[channelMenus] = MENU + "hatch_tier";
        menus[channelMenus + 1] = MENU + "kind";
        menus[channelMenus + 2] = MENU + "variant";
        // #tr gtneverreset.projector.gui.casing
        // # Casing (no hatch)
        // # zh_CN 外壳（不放仓）
        menus[channelMenus + 3] = MENU + "casing";
        // #tr gtneverreset.projector.gui.block
        // # Block
        // # zh_CN 方块
        menus[channelMenus + 4] = MENU + "block";
        menus[channelMenus + 5] = MENU + "infusion_pedestals";
        menus[channelMenus + 6] = MENU + "infusion_candles";
        menus[channelMenus + 7] = MENU + "alveary_roof";
        AE2Theme.useMenuTheme(themeId, GTNeverReset.MODID, NAME, menus);
    }

    public ModularScreen screen() {
        styleMenus();
        return new ModularScreen(GTNeverReset.MODID, this) {

            @Override
            public void onClose() {
                super.onClose();
                closed();
            }
        }.useTheme(themeId);
    }

    public IDrawable well() {
        return AE2Panels.well(wellWidth, PLAIN_WELL);
    }

    public ListRow controlRow(String key, Widget<?> control) {
        return new ListRow(() -> StatCollector.translateToLocal(key)).width(wellWidth)
            .control(control, CONTROL, SMALL);
    }

    public ListRow header(String key) {
        return ListRow.header(() -> StatCollector.translateToLocal(key))
            .width(wellWidth);
    }

    private IWidget titleRow() {
        return Flow.row()
            .size(CONTENT_WIDTH, LINE)
            .childPadding(8)
            // #tr gtneverreset.projector.pose.title
            // # Projector pose
            // # zh_CN 投影姿态
            // #tr gtneverreset.projector.gui.title
            // # Wrist-Mounted Holographic Terminal
            // # zh_CN 腕臂式全息投影终端
            .child(text(StatCollector.translateToLocal(LANG + "title")))
            .child(
                IKey.dynamic(this::summaryLine)
                    .asWidget()
                    .color(muted)
                    .alignment(Alignment.CenterLeft)
                    .expanded()
                    .height(LINE));
    }

    private IWidget previewColumn() {
        return column().size(PREVIEW_WIDTH, BODY_HEIGHT)
            .childPadding(4)
            .child(
                new ParentWidget<>().size(PREVIEW_WIDTH, BODY_HEIGHT - BUTTON - 4)
                    .child(
                        preview.hoverText(this::hoverLine)
                            .sizeRel(1f))
                    .child(
                        notice.left(4)
                            .right(4)
                            .bottom(4)
                            .height(12))
                    .child(statusIcon()))
            .child(
                Flow.row()
                    .size(PREVIEW_WIDTH, BUTTON)
                    .childPadding(2)
                    .child(new IconButton(() -> Icon.REMOVE, () -> preview.stepLayer(-1)))
                    .child(
                        new AE2Button(preview::sliceLabel, preview::cycleAxis).name("slice_axis")
                            // #tr gtneverreset.projector.gui.slice_hint
                            // # Click to change axis. Shift-click resets. Ctrl with + or - extends the slice.
                            // # zh_CN 点击切换轴，Shift 点击重置，按住 Ctrl 点加减可扩展范围。
                            .addTooltipLine(IKey.lang(LANG + "slice_hint"))
                            .width(72)
                            .height(BUTTON))
                    .child(new IconButton(() -> Icon.ADD, () -> preview.stepLayer(1)))
                    .child(
                        new AE2Button(
                            () -> StatCollector
                                // #tr gtneverreset.projector.display.BOX
                                // # Display: frame only
                                // # zh_CN 显示：只有外框
                                // #tr gtneverreset.projector.display.DIFFERENCE
                                // # Display: frame and missing blocks
                                // # zh_CN 显示：外框和缺的方块
                                // #tr gtneverreset.projector.display.BLOCKS
                                // # Display: all blocks
                                // # zh_CN 显示：全部方块
                                .translateToLocal(ProjectorClient.LANG + "display." + working.display.name()),
                            this::cycleDisplay).expanded()
                                .height(BUTTON)));
    }

    private IWidget sideColumn() {
        ParentWidget<?> pages = new ParentWidget<>().size(RIGHT_WIDTH, PAGE_HEIGHT);
        pages.child(onPage(machines.build(), MACHINES));
        pages.child(onPage(new ProjectorParameterTab(this).build(), PARAMETERS));
        ProjectorHatchTab hatchTab = new ProjectorHatchTab(this);
        pages.child(
            hatchTab.build()
                .setEnabledIf(w -> page == HATCHES && !ProjectorMachines.isAlveary(working.machine)));
        pages.child(
            hatchTab.alveary()
                .setEnabledIf(w -> page == HATCHES && ProjectorMachines.isAlveary(working.machine)));
        pages.child(onPage(materialTab.build(), MATERIALS));
        pages.child(onPage(generationPage(), GENERATION));
        pages.child(onPage(batchPage(), BATCH));
        pages.child(onPage(engineering.build(), ENGINEERING));
        return column().size(RIGHT_WIDTH, BODY_HEIGHT)
            .childPadding(4)
            .child(IKey.dynamic(() -> {
                String warning = page == HATCHES ? hatches.missing() : "";
                if (!warning.isEmpty()) return EnumChatFormatting.RED + ProjectorWidgets.trim(warning, RIGHT_WIDTH);
                return tabName(page);
            })
                .asWidget()
                .tooltipAutoUpdate(true)
                .tooltipBuilder(tooltip -> {
                    if (page == HATCHES && !hatches.missing()
                        .isEmpty()) {
                        for (String detail : hatches.missing()
                            .split(" · ")) tooltip.addLine(detail);
                    }
                })
                .alignment(Alignment.CenterLeft)
                .widthRel(1f)
                .height(LINE))
            .child(pages)
            .child(
                Flow.row()
                    .size(RIGHT_WIDTH, BUTTON)
                    .childPadding(2)
                    .child(
                        new AE2Button(this::projectLabel, this::project).expanded()
                            .height(BUTTON))
                    .child(
                        // #tr gtneverreset.projector.gui.clear
                        // # Clear plan
                        // # zh_CN 清除方案
                        new AE2Button(() -> actionLabel(ConfirmAction.CLEAR, false, "clear"), this::clearPlan)
                            .name("clear_plan")
                            .width(RIGHT_WIDTH * 2 / 5)
                            .height(BUTTON)));
    }

    private String tabName(int index) {
        // #tr gtneverreset.projector.gui.tab_alveary
        // # Components
        // # zh_CN 组件
        return StatCollector.translateToLocal(
            LANG + (index == HATCHES && ProjectorMachines.isAlveary(working.machine) ? "tab_alveary"
                : TAB_NAMES[index]));
    }

    private void buildTabs() {
        PageTabs tabs = new PageTabs(() -> page, index -> {
            if (page == MATERIALS && index != page) preview.focusMaterial(null);
            page = index;
            confirmation = null;
            if (page == HATCHES && ProjectorMachines.isAlveary(working.machine) && !hatches.blockCell())
                hatches.step(1);
            if (page == BATCH || page == GENERATION) {
                if (working.batchProjection != (page == BATCH)) clearSelection();
                working.batchProjection = page == BATCH;
            }
        });
        for (int i = 0; i < TAB_ICONS.length; i++) {
            int index = i;
            tabs.tab(() -> TAB_ICONS[index], () -> tabName(index));
        }
        child(tabs.pos(WIDTH - BODY_RIGHT - AE2Theme.PAGE_TAB_INSET, TABS_TOP));
    }

    private Widget<?> generationPage() {
        // #tr gtneverreset.projector.gui.generate
        // # Generate one machine
        // # zh_CN 生成一台
        return column().sizeRel(1f)
            .childPadding(4)
            .child(deploymentStyleButton())
            .child(
                new AE2Button(() -> StatCollector.translateToLocal(LANG + "generate"), () -> generate(false))
                    .name("generate_structure")
                    .widthRel(1f)
                    .height(BUTTON)
                    .available(() -> canGenerate(false))
                    .tooltipBuilder(this::buildHint))
            .child(constructionActions(false));
    }

    private Widget<?> deploymentStyleButton() {
        // #tr gtneverreset.projector.gui.build_style
        // # Animation: %s
        // # zh_CN 搭建动画：%s
        return new AE2Button(
            () -> StatCollector
                .translateToLocalFormatted(LANG + "build_style", deploymentStyleName(working.buildStyle)),
            () -> working.buildStyle = ProjectorClient.nextBuildStyle(working.buildStyle)).name("deployment_style")
                .widthRel(1f)
                .height(BUTTON);
    }

    static String deploymentStyleName(StructureDeploymentStyle style) {
        return StatCollector.translateToLocal(switch (style) {
            // #tr gtneverreset.projector.gui.build_style_summon
            // # Summoning Circle
            // # zh_CN 法阵降临
            case SUMMON -> LANG + "build_style_summon";
            // #tr gtneverreset.projector.gui.build_style_reveal
            // # White Reveal
            // # zh_CN 白光显现
            case REVEAL -> LANG + "build_style_reveal";
            // #tr gtneverreset.projector.gui.build_style_flight
            // # Segmented Flight
            // # zh_CN 分段飞入
            case FLIGHT -> LANG + "build_style_flight";
            // #tr gtneverreset.projector.gui.build_style_none
            // # None
            // # zh_CN 无动画
            case NONE -> LANG + "build_style_none";
            // #tr gtneverreset.projector.gui.build_style_singularity
            // # Singularity Warp
            // # zh_CN 奇点跃迁
            case SINGULARITY -> LANG + "build_style_singularity";
        });
    }

    private void buildHint(RichTooltip tooltip) {
        // #tr gtneverreset.projector.gui.generate_hint
        // # Survival: all materials must be available in your inventory or linked ME storage.
        // # zh_CN 生存模式：背包和已连接的 ME 库存合计备齐材料后才会生成。
        tooltip.addLine(StatCollector.translateToLocal(LANG + "generate_hint"));
        if (ProjectorClient.hasOnlyKeptObstacles(location, working, page == BATCH))
            tooltip.addLine(ProjectorClient.keptObstaclesHint());
    }

    private Widget<?> batchPage() {
        int countWidth = 54, gapWidth = 54;
        Flow controls = column().sizeRel(1f)
            .childPadding(4);
        controls.child(
            Flow.row()
                .widthRel(1f)
                .height(LINE)
                .childPadding(4)
                // #tr gtneverreset.projector.gui.batch_axis
                // # Axis
                // # zh_CN 轴
                .child(text(StatCollector.translateToLocal(LANG + "batch_axis")).expanded())
                // #tr gtneverreset.projector.gui.batch_count
                // # Copies
                // # zh_CN 台数
                .child(
                    IKey.lang(LANG + "batch_count")
                        .asWidget()
                        .alignment(Alignment.Center)
                        .size(countWidth, LINE)
                        // #tr gtneverreset.projector.gui.batch_count_hint
                        // # Counts include the origin. Use a negative count for west, down or north.
                        // # zh_CN 台数含原点。输入负数向西、下或北排列。
                        .tooltipBuilder(t -> t.addLine(StatCollector.translateToLocal(LANG + "batch_count_hint"))))
                // #tr gtneverreset.projector.gui.batch_gap
                // # Gap
                // # zh_CN 间隔
                .child(
                    IKey.lang(LANG + "batch_gap")
                        .asWidget()
                        .alignment(Alignment.Center)
                        .size(gapWidth, LINE)
                        // #tr gtneverreset.projector.gui.batch_gap_hint
                        // # Positive gaps leave space. Negative gaps overlap copies of the same orientation.
                        // # zh_CN 正间隔留空，负间隔让同朝向的结构重叠。
                        .tooltipBuilder(t -> t.addLine(StatCollector.translateToLocal(LANG + "batch_gap_hint")))));
        ForgeDirection[] directions = { ForgeDirection.EAST, ForgeDirection.UP, ForgeDirection.SOUTH };
        String[] axes = { "X", "Y", "Z" };
        for (int axis = 0; axis < directions.length; axis++) {
            ForgeDirection direction = directions[axis];
            String name = axes[axis];
            NumberEntryWidget count = batchNumber(
                ProjectorBatch.MAX_COPIES,
                1,
                n -> working.batch.setSignedCopies(direction, (int) n),
                "batch_count_" + direction.ordinal(),
                countWidth).follow(() -> working.batch.signedCopies(direction));
            NumberEntryWidget gap = batchNumber(
                ProjectorBatch.MAX_GAP,
                0,
                n -> working.batch.setGap(direction, (int) n),
                "batch_gap_" + direction.ordinal(),
                gapWidth).follow(() -> working.batch.gap(direction));
            batchInputs.add(count);
            batchInputs.add(gap);
            controls.child(
                Flow.row()
                    .widthRel(1f)
                    .height(SMALL)
                    .childPadding(4)
                    .child(
                        IKey.dynamic(() -> batchAxisLabel(name, direction))
                            .asWidget()
                            .expanded()
                            .tooltipBuilder(t -> {
                                if (working.batch.hasBothDirections(direction)) {
                                    // #tr gtneverreset.projector.gui.batch_legacy_both
                                    // # Editing this legacy count selects one direction.
                                    // # zh_CN 此轴原有双向排列，修改台数后会改为单向排列。
                                    t.addLine(StatCollector.translateToLocal(LANG + "batch_legacy_both"));
                                }
                            }))
                    .child(count)
                    .child(gap));
        }
        // #tr gtneverreset.projector.gui.batch_total
        // # Total: %s / %s (including the origin)
        // # zh_CN 共 %s / %s 台（含原点）
        controls.child(
            IKey.dynamic(
                () -> StatCollector.translateToLocalFormatted(
                    LANG + "batch_total",
                    working.batch.machines(),
                    ProjectorBatch.MAX_COPIES))
                .asWidget()
                .alignment(Alignment.CenterLeft)
                .widthRel(1f)
                .height(LINE));
        controls.child(deploymentStyleButton());
        controls.child(
            new AE2Button(() -> StatCollector.translateToLocal(LANG + "tab_batch"), () -> generate(true))
                .name("generate_batch")
                .widthRel(1f)
                .height(BUTTON)
                .available(() -> working.batch.machines() > 1 && validBatchInputs() && canGenerate(true))
                .tooltipBuilder(this::buildHint));
        controls.child(constructionActions(true));
        controls.child(
            IKey.dynamic(this::batchWarning)
                .asWidget()
                .widthRel(1f)
                .height(LINE)
                .alignment(Alignment.CenterLeft)
                .color(badColor)
                .tooltipBuilder(t -> t.addLine(batchWarning())));
        return controls;
    }

    private String batchAxisLabel(String name, ForgeDirection positive) {
        if (!working.batch.hasBothDirections(positive)) return name;
        return name + " +"
            + working.batch.additional(positive)
            + " / -"
            + working.batch.additional(positive.getOpposite());
    }

    private static NumberEntryWidget batchNumber(int max, int reset, LongConsumer change, String name, int width) {
        return new NumberEntryWidget().bounds(-max, max)
            .resetValue(reset)
            .wheel(true)
            .textAlignment(Alignment.Center)
            .onChange(change)
            .size(width, SMALL)
            .name(name);
    }

    private boolean validBatchInputs() {
        return working.batch.withinLimit() && batchInputs.stream()
            .allMatch(NumberEntryWidget::isInputValid);
    }

    private String batchWarning() {
        if (page != BATCH) return "";
        if (!working.batch.withinLimit()) {
            // #tr gtneverreset.projector.gui.batch_count_limit
            // # Reduce the array to %s copies or fewer.
            // # zh_CN 请将阵列减少至最多 %s 台。
            return StatCollector.translateToLocalFormatted(LANG + "batch_count_limit", ProjectorBatch.MAX_COPIES);
        }
        if (!(previewStructure() instanceof ProjectorBatchPreview array)) return "";
        if (!array.compatible) {
            // #tr gtneverreset.projector.gui.batch_no_fit
            // # A hatch choice is incompatible with the array.
            // # zh_CN 仓室选项与阵列不兼容。
            return StatCollector.translateToLocal(LANG + "batch_no_fit");
        }
        if (array.outlineOnly) return StatCollector.translateToLocal(ProjectorClient.LANG + "batch_outline");
        if (ProjectorClient.hasOnlyKeptObstacles(location, working, true)) return ProjectorClient.keptObstaclesHint();
        // #tr gtneverreset.projector.gui.batch_blocked_controllers
        // # Obstructed controllers: %s
        // # zh_CN 正面受挡的控制器：%s 个
        return array.blockedControllers == 0 ? ""
            : StatCollector.translateToLocalFormatted(LANG + "batch_blocked_controllers", array.blockedControllers);
    }

    private Widget<?> constructionActions(boolean batch) {
        return Flow.row()
            .widthRel(1f)
            .height(BUTTON)
            .childPadding(3)
            // #tr gtneverreset.projector.gui.cancel_build
            // # Stop
            // # zh_CN 停止
            .child(
                actionButton("cancel_build", Action.CANCEL, batch).name(batch ? "cancel_batch_build" : "cancel_build"))
            // #tr gtneverreset.projector.gui.undo_build
            // # Undo
            // # zh_CN 撤销
            .child(actionButton("undo_build", Action.UNDO, batch).name(batch ? "undo_batch_build" : "undo_build"))
            .child(
                new AE2Button(
                    () -> actionLabel(ConfirmAction.DISMANTLE, batch, "dismantle"),
                    () -> buildAction(Action.DISMANTLE, batch)).name(batch ? "dismantle_batch" : "dismantle")
                        .height(BUTTON)
                        .expanded()
                        .available(() -> canDismantle(batch))
                        // #tr gtneverreset.projector.gui.dismantle_hint
                        // # Lock the projection first. Click twice to dismantle matching structure blocks at that site.
                        // # zh_CN 请先锁定投影。点击两次以拆除该位置符合方案的结构方块。
                        .tooltipBuilder(t -> t.addLine(StatCollector.translateToLocal(LANG + "dismantle_hint"))));
    }

    private AE2Button actionButton(String key, Action action, boolean batch) {
        return new AE2Button(
            () -> action == Action.UNDO ? actionLabel(ConfirmAction.UNDO, batch, key)
                : StatCollector.translateToLocal(LANG + key),
            () -> buildAction(action, batch)).height(BUTTON)
                .expanded()
                .available(() -> action == Action.CANCEL ? canManageConstruction() : canDismantle(false));
    }

    private enum ConfirmAction {
        UNDO,
        DISMANTLE,
        CLEAR
    }

    @Desugar
    private record Confirmation(ConfirmAction action, boolean batch, long until, NBTTagCompound target) {

        boolean active(ConfirmAction action, boolean batch) {
            return this.action == action && this.batch == batch && Minecraft.getSystemTime() < until;
        }
    }

    private boolean canManageConstruction() {
        return Minecraft.getMinecraft().thePlayer.capabilities.allowEdit;
    }

    private boolean canDismantle(boolean batch) {
        return ProjectorConfig.buildEnabled && canManageConstruction()
            && working.isPlaced()
            && working.machine == stored.machine
            && working.dimension == Minecraft.getMinecraft().thePlayer.dimension
            && (!batch || working.batch.machines() > 1 && validBatchInputs());
    }

    private String actionLabel(ConfirmAction action, boolean batch, String label) {
        // #tr gtneverreset.projector.gui.dismantle
        // # Dismantle
        // # zh_CN 拆除
        if (confirmation == null || !confirmation.active(action, batch))
            return StatCollector.translateToLocal(LANG + label);
        return StatCollector.translateToLocal(LANG + switch (action) {
            // #tr gtneverreset.projector.gui.confirm_undo
            // # Confirm undo
            // # zh_CN 确认撤销
            case UNDO -> "confirm_undo";
            // #tr gtneverreset.projector.gui.confirm_dismantle
            // # Confirm dismantle
            // # zh_CN 确认拆除
            case DISMANTLE -> "confirm_dismantle";
            // #tr gtneverreset.projector.gui.confirm_clear
            // # Confirm clear
            // # zh_CN 确认清除
            case CLEAR -> "confirm_clear";
        });
    }

    private boolean confirm(ConfirmAction action, boolean batch, NBTTagCompound target) {
        if (confirmation != null && confirmation.active(action, batch) && confirmation.target.equals(target)) {
            confirmation = null;
            return true;
        }
        confirmation = new Confirmation(action, batch, Minecraft.getSystemTime() + CONFIRM_MILLIS, target);
        return false;
    }

    boolean countedSite() {
        return ProjectorClient.countedSite(location, working);
    }

    boolean canSupply() {
        return countedSite() && working.state == ProjectorPlan.State.LOCKED
            && canGenerate(working.batchProjection)
            && !Minecraft.getMinecraft().thePlayer.capabilities.isCreativeMode;
    }

    void supply() {
        if (!canSupply()) return;
        sendWorking();
        NetWorkHandler.sendToServer(new ProjectorBuildActionPacket(location, Action.SUPPLY, working.batchProjection));
        getScreen().close();
    }

    private void buildAction(Action action, boolean batch) {
        if (action == Action.CANCEL) confirmation = null;
        else {
            boolean dismantle = action == Action.DISMANTLE;
            if (!canDismantle(dismantle && batch)) return;
            ProjectorPlan target = working.copy();
            if (dismantle) target.batchProjection = batch;
            NBTTagCompound tag = target.writeToNBT();
            if (!confirm(dismantle ? ConfirmAction.DISMANTLE : ConfirmAction.UNDO, batch, tag)) return;
            working.readFromNBT(tag);
            sendWorking();
        }
        NetWorkHandler.sendToServer(new ProjectorBuildActionPacket(location, action, batch));
        getScreen().close();
    }

    private boolean canGenerate(boolean batch) {
        if (batch && working.isBatch()
            && previewStructure() instanceof ProjectorBatchPreview array
            && !array.compatible) return false;
        return ProjectorConfig.buildEnabled && Minecraft.getMinecraft().thePlayer.capabilities.allowEdit
            && working.hasMachine()
            && !ProjectorClient.hasOnlyKeptObstacles(location, working, batch)
            && ProjectorStructures.get(simulationSettings(batch)) != null;
    }

    private void generate(boolean batch) {
        ProjectorStructure shape = ProjectorStructures.get(simulationSettings(batch));
        if (shape == null || !shape.failure.isEmpty() || !shape.limit.isEmpty() || shape.isEmpty()) {
            // #tr gtneverreset.projector.gui.cannot_generate
            // # A complete structure preview is required.
            // # zh_CN 请先取得完整的结构预览。
            notice("cannot_generate");
            return;
        }
        working.batchProjection = batch;
        ProjectorPlan target = working.copy();
        if (!ProjectorClient.locateBuild(target, shape, target.machine == stored.machine)) {
            // #tr gtneverreset.projector.gui.generate_target
            // # Aim at a loaded build site or lock the projection first.
            // # zh_CN 请瞄准已加载的放置位置，或先锁定投影。
            notice("generate_target");
            return;
        }
        working.readFromNBT(target.writeToNBT());
        ProjectorClient.requestBuild(location, working, batch);
        stored.readFromNBT(working.writeToNBT());
        getScreen().close();
    }

    private IWidget toolbar() {
        return new VerticalButtonBar()
            .add(
                new IconButton(() -> Icon.DOWNLOAD, this::togglePinControls).name("pin_controls")
                    .selected(() -> ProjectorClient.controlsPinned(location))
                    .available(() -> ProjectorClient.controlsPinned(location) || canPinControls())
                    .tooltipAutoUpdate(true)
                    .tooltipBuilder(this::pinControlsTooltip))
            .button(
                () -> ClientConfig.projectorOutlinesThroughBlocks ? Icon.VISIBLE : Icon.INVISIBLE,
                // #tr gtneverreset.projector.gui.outline_through_blocks
                // # See through blocks
                // # zh_CN 透视
                () -> StatCollector.translateToLocal(LANG + "outline_through_blocks"),
                this::toggleSeeThrough)
            .button(
                () -> Icon.MAXIMIZE,
                // #tr gtneverreset.projector.gui.reset_view
                // # Reset view
                // # zh_CN 重置视角
                () -> StatCollector.translateToLocal(LANG + "reset_view"),
                preview::resetCamera)
            // #tr gtneverreset.projector.gui.raise_one
            // # Raise one block
            // # zh_CN 抬高一格
            .button(() -> Icon.ARROW_UP, () -> StatCollector.translateToLocal(LANG + "raise_one"), () -> raise(1))
            // #tr gtneverreset.projector.gui.lower_one
            // # Lower one block
            // # zh_CN 降低一格
            .button(() -> Icon.ARROW_DOWN, () -> StatCollector.translateToLocal(LANG + "lower_one"), () -> raise(-1))
            .toggle(
                () -> AE2SettingIcon.PLACEMENT_BLOCK,
                // #tr gtneverreset.projector.gui.ground_snap
                // # Sit on the ground
                // # zh_CN 贴地放置
                () -> StatCollector.translateToLocal(LANG + "ground_snap"),
                () -> working.groundSnap,
                this::toggleGroundSnap)
            .button(() -> Icon.SHIFT_BACKWARD, this::turnTooltip, this::turnClick)
            .button(
                () -> Icon.REVERSE,
                // #tr gtneverreset.projector.pose.mirror
                // # Mirror left and right
                // # zh_CN 左右镜像
                () -> StatCollector.translateToLocal(POSE + "mirror"),
                () -> turnMachine(valid -> ProjectorOrientation.mirror(working.facing, valid)))
            .button(
                () -> Icon.FLIP_VERTICAL,
                // #tr gtneverreset.projector.pose.flip
                // # Mirror up and down
                // # zh_CN 上下镜像
                () -> StatCollector.translateToLocal(POSE + "flip"),
                () -> turnMachine(valid -> ProjectorOrientation.flipVertical(working.facing, valid)))
            .button(
                this::frontIcon,
                () -> ProjectorClient.frontLabel(working.facing.getDirection()),
                () -> turnMachine(
                    valid -> ProjectorOrientation.withFront(
                        working.facing,
                        ProjectorOrientation.nextFront(working.facing.getDirection()),
                        valid)))
            .button(
                () -> Icon.REFRESH,
                // #tr gtneverreset.projector.pose.rotate
                // # Turn around the front
                // # zh_CN 绕正面旋转
                () -> StatCollector.translateToLocal(POSE + "rotate"),
                () -> turnMachine(valid -> ProjectorOrientation.nextRotation(working.facing, valid)))
            .toggle(
                () -> Icon.MINIMIZE,
                // #tr gtneverreset.projector.gui.center_pivot
                // # Turn around the structure centre
                // # zh_CN 以结构中心旋转
                () -> StatCollector.translateToLocal(LANG + "center_pivot"),
                () -> working.centerPivot,
                () -> working.centerPivot = !working.centerPivot)
            .pos(0, 0);
    }

    private Icon frontIcon() {
        ForgeDirection front = working.facing.getDirection();
        return front == ForgeDirection.UP ? Icon.MOVE_TO_UP
            : front == ForgeDirection.DOWN ? Icon.MOVE_TO_DOWN : Icon.MOVE_TO;
    }

    private void toggleGroundSnap() {
        working.groundSnap = !working.groundSnap;
        if (working.groundSnap) working.verticalOffset = Math.max(0, working.verticalOffset);
    }

    private void turnTooltip(RichTooltip tooltip) {
        // #tr gtneverreset.projector.gui.turn
        // # Turn 90° horizontally
        // # zh_CN 水平旋转 90°
        tooltip.addLine(StatCollector.translateToLocal(LANG + "turn"));
        // #tr gtneverreset.projector.gui.turn_hint
        // # Left click: clockwise · Right click: counterclockwise
        // # zh_CN 左键顺时针，右键逆时针
        tooltip.addLine(EnumChatFormatting.DARK_GRAY + StatCollector.translateToLocal(LANG + "turn_hint"));
    }

    private boolean turnClick(int mouse) {
        if (mouse != 0 && mouse != 1) return false;
        int quarterTurns = mouse == 0 ? 1 : -1;
        turnMachine(valid -> ProjectorOrientation.rotateY(working.facing, quarterTurns, valid));
        return true;
    }

    private Widget<?> onPage(Widget<?> widget, int index) {
        return widget.setEnabledIf(w -> page == index);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (themeId != ScreenThemeConfig.projector.themeId) {
            themeId = ScreenThemeConfig.projector.themeId;
            getScreen().useTheme(themeId);
            themeOverride(themeId);
            styleMenus();
            variant = AE2Theme.variant(themeId);
            muted = variant == null ? PLAIN_MUTED : variant.colors.muted();
            goodColor = variant == null ? IconRowList.GOOD : variant.colors.good();
            badColor = variant == null ? IconRowList.BAD : variant.colors.bad();
        }
        if (++ticks % REFRESH_TICKS == 0) machines.refreshCarried(Minecraft.getMinecraft().thePlayer);
        ProjectorStructure shape = previewStructure();
        if (shape instanceof ProjectorBatchPreview array && array.compatible && !array.outlineOnly)
            array.formation.update(array.template);
        materialTab.update(page == MATERIALS ? shape : null, ticks);
        engineering.update(shape);
        ProjectorClient.HISTORY.observe(location, working);
    }

    @Override
    public boolean onKeyPressed(char character, int key) {
        if (getContext().isFocused() || !ProjectorPlacementHistory.shortcut(key))
            return super.onKeyPressed(character, key);
        if (ProjectorClient.HISTORY.move(location, working, key == Keyboard.KEY_Y)) {
            confirmation = null;
            clearSelection();
            if (page == GENERATION || page == BATCH) page = working.batchProjection ? BATCH : GENERATION;
        }
        return true;
    }

    private void closed() {
        ProjectorClient.HISTORY.dragging(false);
        lastPage = page;
        lastLayerMachine = working.machine;
        lastAxis = preview.axis();
        lastLayer = preview.layer();
        preview.release();
        previewCache.clear();
        if (themeChanged) ConfigRegistry.save(ScreenThemeConfig.class);
        if (configChanged || hatches.configChanged()) ConfigRegistry.save(ClientConfig.class);
        if (working.isPlaced() && working.machine != stored.machine) working.state = ProjectorPlan.State.FOLLOW;
        sendWorking();
    }

    ProjectorPreviewWidget materialPreview() {
        return preview;
    }

    ProjectorStructure previewStructure() {
        return previewCache.get(structure(), working, working.facing);
    }

    ProjectorPlan draftFor(int slot) {
        return slot == location ? working : null;
    }

    public ProjectorStructure structure() {
        if (!working.hasMachine()) return shown = null;
        ProjectorStructure current = ProjectorStructures.get(working.settings());
        if (current != null) shown = current;
        else if (shown != null && shown.settings.machine() != working.machine) shown = null;
        return shown;
    }

    private boolean simulating() {
        return working.hasMachine() && ProjectorStructures.get(simulationSettings(working.batchProjection)) == null;
    }

    ProjectorPlan.Settings simulationSettings(boolean batch) {
        return batch ? working.batchSettings() : working.settings();
    }

    public void selectMachine(int id) {
        if (id == working.machine) return;
        if (working.isPlaced()) working.state = ProjectorPlan.State.FOLLOW;
        working.selectMachine(id);
        machines.remember(id);
        working.facing = ProjectorClient.initialFacing(id);
        clearSelection();
        machines.showMachine();
    }

    public void notice(String key) {
        notice.show(StatCollector.translateToLocal(LANG + key), IconRowList.BAD & 0xFFFFFF);
    }

    private void project() {
        if (applyProjection()) getScreen().close();
    }

    private boolean canPinControls() {
        return working.hasMachine() && ProjectorClient.canPinControls(location)
            && (page != BATCH || validBatchInputs());
    }

    private void pinControlsTooltip(RichTooltip tooltip) {
        if (ProjectorClient.controlsPinned(location)) {
            tooltip.addLine(StatCollector.translateToLocal(ProjectorClient.LANG + "pinned.unpin"));
            return;
        }
        // #tr gtneverreset.projector.gui.pin_controls
        // # Pin to HUD
        // # zh_CN 固定到主界面
        tooltip.addLine(StatCollector.translateToLocal(LANG + "pin_controls"));
        // #tr gtneverreset.projector.gui.pin_controls_hint
        // # Hold Left Alt in-game to adjust the projection.
        // # zh_CN 在游戏主界面按住左 Alt 调整投影。
        tooltip.addLine(StatCollector.translateToLocal(LANG + "pin_controls_hint"));
    }

    private void togglePinControls() {
        if (ProjectorClient.controlsPinned(location)) {
            ProjectorClient.unpinControls();
            return;
        }
        if (!canPinControls()) return;
        working.batchProjection = true;
        if (!applyProjection()) return;
        ProjectorClient.pinControls(location);
        getScreen().close();
    }

    private boolean applyProjection() {
        if (!working.hasMachine()) {
            // #tr gtneverreset.projector.gui.no_machine
            // # Pick a machine first
            // # zh_CN 请先选择机器
            notice("no_machine");
            return false;
        }
        if (!working.isPlaced() || working.machine != stored.machine) {
            if (working.state == ProjectorPlan.State.IDLE || working.machine != stored.machine) {
                ProjectorStructure structure = structure();
                if (!displayChosen)
                    working.display = structure != null && structure.size > ProjectorClient.BLOCK_PREVIEW_LIMIT
                        ? ProjectorPlan.Display.BOX
                        : ProjectorPlan.Display.DIFFERENCE;
            }
            working.state = ProjectorPlan.State.FOLLOW;
        }
        sendWorking();
        return true;
    }

    private void sendWorking() {
        NBTTagCompound tag = working.writeToNBT();
        if (!tag.equals(stored.writeToNBT())) {
            ProjectorClient.send(location, working);
            stored.readFromNBT(tag);
        }
    }

    private void cycleDisplay() {
        ProjectorPlan.Display[] values = ProjectorPlan.Display.values();
        working.display = values[(working.display.ordinal() + 1) % values.length];
        displayChosen = true;
    }

    private void clearPlan() {
        if (!working.hasMachine() || !confirm(ConfirmAction.CLEAR, false, working.writeToNBT())) return;
        working.clear();
        clearSelection();
        machines.showMachine();
        sendWorking();
    }

    private void toggleSeeThrough() {
        ClientConfig.projectorOutlinesThroughBlocks = !ClientConfig.projectorOutlinesThroughBlocks;
        configChanged = true;
    }

    private void raise(int step) {
        if (working.state == ProjectorPlan.State.LOCKED) working.y = Math.max(0, Math.min(255, working.y + step));
        else working.verticalOffset = Math.max(
            working.groundSnap ? 0 : -ProjectorPlan.MAX_OFFSET,
            Math.min(ProjectorPlan.MAX_OFFSET, working.verticalOffset + step));
    }

    private String projectLabel() {
        return StatCollector
            // #tr gtneverreset.projector.gui.project
            // # Project
            // # zh_CN 投影到世界
            // #tr gtneverreset.projector.gui.apply
            // # Apply
            // # zh_CN 应用修改
            .translateToLocal(LANG + (working.isPlaced() && working.machine == stored.machine ? "apply" : "project"));
    }

    private void turnMachine(Function<Predicate<ExtendedFacing>, ExtendedFacing> next) {
        if (working.hasMachine()) turn(next.apply(ProjectorMachines.validFacings(working.machine)));
    }

    private void turn(ExtendedFacing next) {
        if (working.state == ProjectorPlan.State.ANCHORED) {
            // #tr gtneverreset.projector.anchored
            // # An anchored plan cannot be moved or turned
            // # zh_CN 锚定的方案不能移动或旋转
            // #tr gtneverreset.projector.gui.anchored
            // # An anchored plan cannot be moved or turned
            // # zh_CN 锚定的方案不能移动或旋转
            notice("anchored");
        } else if (next == working.facing) {
            // #tr gtneverreset.projector.invalid_facing
            // # This machine cannot face that way
            // # zh_CN 这台机器不允许这个朝向
            // #tr gtneverreset.projector.gui.invalid_facing
            // # This machine cannot face that way
            // # zh_CN 这台机器不允许这个朝向
            notice("invalid_facing");
        } else {
            ProjectorClient.reorient(working, next, structure());
        }
    }

    boolean engineeringActive() {
        return page == ENGINEERING;
    }

    void replaceDesign(ProjectorPlan next) {
        confirmation = null;
        clearSelection();
        working.readFromNBT(next.writeToNBT());
        previewCache.clear();
        shown = null;
        machines.showMachine();
    }

    private void clearSelection() {
        selectedPositions.clear();
        selectionShape = null;
    }

    private int[] selectedCells() {
        ProjectorStructure shape = previewStructure();
        if (shape == null) return it.unimi.dsi.fastutil.ints.IntArrays.EMPTY_ARRAY;
        if (shape != selectionShape) {
            var cells = new it.unimi.dsi.fastutil.ints.IntArrayList(selectedPositions.size());
            boolean group = selectedPositions.size() > 1;
            var positions = selectedPositions.iterator();
            while (positions.hasNext()) {
                long key = positions.nextLong();
                int cell = shape
                    .indexOf(ProjectorPlan.unpackA(key), ProjectorPlan.unpackB(key), ProjectorPlan.unpackC(key));
                if (cell < 0 || group && shape.slotAt(cell) == null) positions.remove();
                else cells.add(cell);
            }
            selectionCells = cells.toIntArray();
            selectionShape = shape;
        }
        return selectionCells;
    }

    private void select(int cell) {
        select(cell, false);
    }

    private void select(int cell, boolean toggle) {
        ProjectorStructure structure = previewStructure();
        if (structure == null || cell < 0 || cell >= structure.size) return;
        long key = ProjectorPlan.pack(structure.a[cell], structure.b[cell], structure.c[cell]);
        if (toggle) {
            if (structure.slotAt(cell) == null) return;
            int[] current = selectedCells();
            if (current.length == 1 && structure.slotAt(current[0]) == null) clearSelection();
            if (!selectedPositions.remove(key)) selectedPositions.add(key);
        } else {
            selectedPositions.clear();
            selectedPositions.add(key);
        }
        selectionShape = null;
        Choice choice = structure.choiceAt(cell);
        if (structure.slotAt(cell) != null || choice != null && choice.channel() == null) page = HATCHES;
        else if (choice != null) page = PARAMETERS;
    }

    private String summaryLine() {
        if (!working.hasMachine()) return "";
        String name = ProjectorMachines.stackOf(working.machine)
            .getDisplayName();
        ProjectorStructure displayed = previewStructure();
        String state;
        if (displayed == null || simulating()) {
            ProjectorSimulation running = ProjectorStructures.running(simulationSettings(working.batchProjection));
            if (running == null) running = ProjectorStructures.running(working.settings());
            // #tr gtneverreset.projector.gui.simulating
            // # Working out the structure: round %s
            // # zh_CN 正在推算结构：第 %s 轮
            state = StatCollector.translateToLocalFormatted(LANG + "simulating", running == null ? 0 : running.rounds);
        } else {
            int[] bounds = displayed.worldBounds(working.facing);
            int width = bounds[3] - bounds[0] + 1, height = bounds[4] - bounds[1] + 1,
                depth = bounds[5] - bounds[2] + 1;
            if (displayed instanceof ProjectorBatchPreview array && array.outlineOnly) {
                // #tr gtneverreset.projector.gui.array_outline
                // # Array outline · %s×%s×%s
                // # zh_CN 阵列外框 · %s×%s×%s
                state = StatCollector.translateToLocalFormatted(LANG + "array_outline", width, height, depth);
            } else {
                // #tr gtneverreset.projector.gui.summary
                // # %s blocks · %s×%s×%s
                // # zh_CN %s 格 · %s×%s×%s
                state = StatCollector.translateToLocalFormatted(LANG + "summary", displayed.size, width, height, depth);
            }
        }
        return StatCollector.translateToLocalFormatted(ProjectorClient.LANG + "joined", name, state);
    }

    private Widget<?> statusIcon() {
        IDrawable look = (context, x, y, width, height, theme) -> {
            ProjectorStructure structure = finishedStructure();
            if (structure instanceof ProjectorBatchPreview array && !hasProblem(structure)) {
                var status = array.formation;
                boolean unknown = array.outlineOnly
                    || array.compatible && (status.finished < status.total || status.unchecked > 0);
                boolean formed = array.compatible && status.formed == status.total;
                Icon icon = unknown ? Icon.MORE : formed ? Icon.CHECKMARK : Icon.EXCLAMATION;
                AE2Draw.drawTintedIcon(icon, x, y, unknown ? muted : formed ? goodColor : badColor);
                return;
            }
            if (structure == null || !hasProblem(structure) && !structure.checked) return;
            boolean good = !hasProblem(structure) && structure.formed;
            AE2Draw.drawTintedIcon(good ? Icon.CHECKMARK : Icon.EXCLAMATION, x, y, good ? goodColor : badColor);
        };
        return new Widget<>().size(AE2Theme.ICON_SIZE, AE2Theme.ICON_SIZE)
            .top(STATUS_INSET)
            .right(STATUS_INSET)
            // Sibling backgrounds are all drawn before the preview, which would paint over this one.
            .overlay(look)
            .disableThemeBackground(true)
            .disableHoverThemeBackground(true)
            .tooltipAutoUpdate(true)
            .tooltipBuilder(this::statusTooltip);
    }

    private ProjectorStructure finishedStructure() {
        return simulating() ? null : previewStructure();
    }

    private static boolean hasProblem(ProjectorStructure structure) {
        return !structure.failure.isEmpty() || !structure.limit.isEmpty();
    }

    private void statusTooltip(RichTooltip tooltip) {
        ProjectorStructure structure = finishedStructure();
        if (structure == null) return;
        if (!structure.failure.isEmpty()) tooltip.addLine(
            EnumChatFormatting.RED + StatCollector
                // #tr gtneverreset.projector.gui.failure
                // # Simulation failed: %s
                // # zh_CN 模拟失败：%s
                .translateToLocalFormatted(LANG + "failure", StatCollector.translateToLocal(structure.failure)));
        else if (!structure.limit.isEmpty())
            // #tr gtneverreset.projector.gui.limit.height
            // # Taller than the world (y 0–255), only part is shown
            // # zh_CN 结构高过世界（y 0–255），只显示一部分
            // #tr gtneverreset.projector.gui.limit.size
            // # Preview limit reached. Only part of the structure is shown
            // # zh_CN 超出预览上限，只显示一部分
            // #tr gtneverreset.projector.gui.limit.rounds
            // # The structure took too many building rounds, only part is shown
            // # zh_CN 推算轮数超过上限，只显示一部分
            tooltip.addLine(EnumChatFormatting.RED + StatCollector.translateToLocal(LANG + "limit." + structure.limit));
        else if (structure instanceof ProjectorBatchPreview array) batchStatusTooltip(tooltip, array);
        else if (!structure.checked) return;
        else if (structure.formed)
            // #tr gtneverreset.projector.gui.formed
            // # Forms with these settings
            // # zh_CN 按当前设置可以成型
            tooltip.addLine(EnumChatFormatting.GREEN + StatCollector.translateToLocal(LANG + "formed"));
        else {
            // #tr gtneverreset.projector.gui.not_formed
            // # Does not form yet:
            // # zh_CN 还不能成型：
            tooltip.addLine(EnumChatFormatting.RED + StatCollector.translateToLocal(LANG + "not_formed"));
            for (String error : structure.errors) tooltip.addLine(EnumChatFormatting.GRAY + error);
        }
    }

    private void batchStatusTooltip(RichTooltip tooltip, ProjectorBatchPreview array) {
        if (array.outlineOnly) {
            tooltip.addLine(StatCollector.translateToLocal(ProjectorClient.LANG + "batch_outline"));
            return;
        }
        if (!array.compatible) {
            tooltip.addLine(EnumChatFormatting.RED + StatCollector.translateToLocal(LANG + "batch_no_fit"));
            return;
        }
        var status = array.formation;
        if (status.finished < status.total) {
            // #tr gtneverreset.projector.gui.batch_checking
            // # Checking controllers: %s/%s
            // # zh_CN 正在检查控制器：%s/%s 台
            tooltip.addLine(
                StatCollector.translateToLocalFormatted(LANG + "batch_checking", status.finished, status.total));
            return;
        }
        // #tr gtneverreset.projector.gui.batch_formed
        // # Controllers that can form: %s/%s
        // # zh_CN 可成型：%s/%s 台
        tooltip.addLine(
            (status.formed == status.total ? EnumChatFormatting.GREEN : EnumChatFormatting.YELLOW)
                + StatCollector.translateToLocalFormatted(LANG + "batch_formed", status.formed, status.total));
        status.errors.forEach((error, count) -> {
            // #tr gtneverreset.projector.gui.batch_error_count
            // # %s (%s/%s controllers)
            // # zh_CN %s（%s/%s 台）
            tooltip.addLine(
                EnumChatFormatting.GRAY
                    + StatCollector.translateToLocalFormatted(LANG + "batch_error_count", error, count, status.total));
        });
        if (status.unchecked > 0) {
            // #tr gtneverreset.projector.gui.batch_unchecked
            // # Could not check %s controllers
            // # zh_CN 有 %s 台未能完成结构检查
            tooltip.addLine(StatCollector.translateToLocalFormatted(LANG + "batch_unchecked", status.unchecked));
        }
    }

    private String hoverLine() {
        ProjectorStructure structure = previewStructure();
        int cell = preview.hovered();
        if (structure == null || cell < 0 || cell >= structure.size) return "";
        if (ProjectorMachines.ritual(working.machine) != null && structure.blocks[cell] == BloodRitualAdapter.stone())
            return BloodRitualAdapter.stoneName(structure.metas[cell]);
        return structure.items[cell] == null ? structure.blocks[cell].getLocalizedName()
            : structure.items[cell].getDisplayName();
    }

}
