package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.StatCollector;

import org.jetbrains.annotations.NotNull;

import com.cleanroommc.modularui.api.UpOrDown;
import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.layout.IViewportStack;
import com.cleanroommc.modularui.drawable.DynamicDrawable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.ItemDrawable;
import com.cleanroommc.modularui.drawable.Rectangle;
import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.screen.ModularContainer;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.GenericListSyncHandler;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.InteractionSyncHandler;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.ScrollWidget;
import com.cleanroommc.modularui.widget.scroll.VerticalScrollData;
import com.cleanroommc.modularui.widgets.PageButton;
import com.cleanroommc.modularui.widgets.PagedWidget;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.cleanroommc.modularui.widgets.slot.ItemSlot;
import com.cleanroommc.modularui.widgets.slot.ModularSlot;
import com.gtnewhorizon.cropsnh.init.CropsNHUITextures;
import com.gtnewhorizon.cropsnh.items.ItemGenericSeed;
import com.gtnewhorizon.cropsnh.tileentity.multi.MTEIndustrialFarm;
import com.xyp.gtneverreset.common.machine.multiblock.MixedIndustrialFarmController;
import com.xyp.gtneverreset.common.machine.multiblock.crop.MixedFarmInventory.Entry;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import gregtech.api.modularui2.GTGuiTextures;
import gregtech.api.modularui2.GTGuiThemes;
import gregtech.common.modularui2.widget.SlotLikeButtonWidget;

public final class MixedIndustrialFarmGui extends RightTabbedMachineGui<MixedIndustrialFarmController> {

    private static final int FARM_WIDTH = 280;
    private static final int BODY_HEIGHT = 224;
    private static final int SLOT_SIZE = 18;
    private static final int COLUMNS = 12;
    private static final int VISIBLE_ROWS = 3;
    private static final int VISIBLE_CROPS = COLUMNS * VISIBLE_ROWS;
    private static final int ROW_HEIGHT = 2 * SLOT_SIZE + 6;
    private static final int GRID_TOP = 18;
    private static final int GAP_TOP = GRID_TOP + VISIBLE_ROWS * ROW_HEIGHT - SLOT_SIZE;
    private static final IDrawable LOCKED = new Rectangle().color(0x80000000);
    private GenericListSyncHandler<Entry> rows;
    private IntSyncValue count;
    private BooleanSyncValue unlocked;
    private int firstRow;
    private int requestedRow;
    private int revision;

    public MixedIndustrialFarmGui(MixedIndustrialFarmController farm) {
        super(farm, FARM_WIDTH, BODY_HEIGHT, "farm", 2, false);
        withMachineModeIcons(
            GTGuiTextures.OVERLAY_BUTTON_ALLOW_INPUT,
            GTGuiTextures.OVERLAY_BUTTON_CYCLIC,
            GTGuiTextures.OVERLAY_BUTTON_ALLOW_OUTPUT);
    }

    @Override
    public ModularPanel build(PosGuiData data, PanelSyncManager sync, UISettings settings) {
        settings.customContainer(FarmContainer::new);
        ModularPanel panel = super.build(data, sync, settings);
        settings.useTheme(GTGuiThemes.STANDARD.getId());
        return panel;
    }

    @Override
    protected void registerSyncValues(PanelSyncManager sync) {
        super.registerSyncValues(sync);
        sync.registerSlotGroup("farmModules", 2);
        sync.syncValue(
            "farmModulesEnabled",
            new IntSyncValue(
                () -> multiblock.environmentalEnhancementUnitCount,
                value -> multiblock.environmentalEnhancementUnitCount = value));
        sync.syncValue(
            "farmCapacity",
            new IntSyncValue(() -> multiblock.seedCapacity, value -> multiblock.seedCapacity = value));
        unlocked = new BooleanSyncValue(this::canEdit);
        sync.syncValue("farmUnlocked", unlocked);
        count = new IntSyncValue(
            () -> multiblock.getFarmInventory()
                .entries()
                .size());
        sync.syncValue("farmCount", count);
        rows = new GenericListSyncHandler<>(
            this::visibleRows,
            null,
            buffer -> new Entry(readRecipeOutputItem(buffer), readRecipeOutputItem(buffer)),
            (buffer, entry) -> {
                writeRecipeOutputItem(buffer, entry.seed());
                writeRecipeOutputItem(buffer, entry.subSoil());
            },
            MixedIndustrialFarmGui::sameEntry,
            entry -> new Entry(
                entry.seed()
                    .copy(),
                ItemStack.copyItemStack(entry.subSoil())));
        rows.setChangeListener(() -> { if (!sync.isClient()) revision++; });
        sync.syncValue("farmRows", rows);
        sync.syncValue("farmFirstRow", new IntSyncValue(() -> firstRow, value -> firstRow = value));
        sync.registerSyncedAction("farmScroll", false, true, buffer -> {
            if (buffer.readableBytes() != Integer.BYTES || !isViewingFarm(sync)) return;
            firstRow = Math.max(
                0,
                Math.min(
                    buffer.readInt(),
                    lastRow(
                        multiblock.getFarmInventory()
                            .entries()
                            .size())));
        });
        sync.syncValue("farmRevision", new IntSyncValue(() -> revision, value -> revision = value));
        sync.registerSyncedAction("farmSeedClick", false, true, buffer -> clickSeed(sync, buffer));
    }

    private List<Entry> visibleRows() {
        List<Entry> all = multiblock.getFarmInventory()
            .entries();
        firstRow = Math.min(firstRow, lastRow(all.size()));
        int first = firstRow * COLUMNS;
        return all.subList(first, Math.min(first + VISIBLE_CROPS, all.size()));
    }

    private static int lastRow(int size) {
        return Math.max(0, (size - 1) / COLUMNS + 1 - VISIBLE_ROWS);
    }

    private static boolean sameEntry(Entry a, Entry b) {
        return ItemStack.areItemStacksEqual(a.seed(), b.seed())
            && ItemStack.areItemStacksEqual(a.subSoil(), b.subSoil());
    }

    private boolean canEdit() {
        return !multiblock.isAllowedToWork() && multiblock.mMaxProgresstime == 0;
    }

    private ItemStack insertSeeds(ItemStack held) {
        if (!canEdit() || held == null || held.stackSize <= 0) return held;
        ItemStack remainder = multiblock.getFarmInventory()
            .insertManual(multiblock, held, false);
        if (remainder != held) baseMetaTileEntity.markDirty();
        return remainder;
    }

    private static boolean isViewingFarm(PanelSyncManager sync) {
        EntityPlayer player = sync.getPlayer();
        ModularContainer container = sync.getContainer();
        return container != null && player.openContainer == container && container.canInteractWith(player);
    }

    private void clickSeed(PanelSyncManager sync, PacketBuffer buffer) {
        if (buffer.readableBytes() != 3 * Integer.BYTES || !isViewingFarm(sync) || !canEdit()) return;
        if (buffer.readInt() != revision || buffer.readInt() != firstRow) return;
        int row = buffer.readInt();
        if (row < 0 || row >= VISIBLE_CROPS) return;
        if (sync.getCursorItem() != null) {
            insertHeldSeeds(sync);
            return;
        }
        if (row >= rows.getValue()
            .size()) return;
        int index = firstRow * COLUMNS + row;
        List<Entry> actual = multiblock.getFarmInventory()
            .entries();
        // Another viewer or an output cycle may have moved a different crop into the clicked row.
        if (index >= actual.size() || !sameEntry(
            actual.get(index),
            rows.getValue()
                .get(row)))
            return;
        ItemStack taken = multiblock.getFarmInventory()
            .extractManual(
                index,
                actual.get(index)
                    .seed()
                    .getMaxStackSize(),
                false);
        if (taken == null) return;
        sync.setCursorItem(taken);
        baseMetaTileEntity.markDirty();
    }

    @Override
    protected PageButton[] createPageTabs() {
        return new PageButton[] {
            // #tr gtnr.mixed_farm.controller
            // # Controller
            // # zh_CN 主机
            tab(0, new ItemDrawable(GTNRItemList.MixedIndustrialFarm.get(1)), "gtnr.mixed_farm.controller"),
            // #tr gtnr.mixed_farm.seeds
            // # Seeds and sub-soil
            // # zh_CN 种子与底土
            tab(1, new ItemDrawable(Items.wheat_seeds), "gtnr.mixed_farm.seeds") };
    }

    @Override
    protected void addPages(PagedWidget<?> content, ModularPanel panel, PanelSyncManager sync) {
        content.addPage(controllerPage(panel, sync))
            .addPage(seedPage(sync));
    }

    private ParentWidget<?> controllerPage(ModularPanel panel, PanelSyncManager sync) {
        return farmPage().child(createTerminalRow(panel, sync).pos(0, GRID_TOP))
            .child(
                createPanelGap(panel, sync).pos(0, GAP_TOP)
                    .size(FARM_WIDTH, SLOT_SIZE));
    }

    private ParentWidget<?> farmPage() {
        int labelWidth = FARM_WIDTH / 2 - 2;
        return new ParentWidget<>().size(FARM_WIDTH, GRID_TOP + VISIBLE_ROWS * ROW_HEIGHT)
            // #tr gtnr.mixed_farm.crops
            // # %d crop types
            // # zh_CN 已种植 %d 种作物
            .child(
                IKey.lang("gtnr.mixed_farm.crops", () -> new Object[] { count.getIntValue() })
                    .asWidget()
                    .pos(2, 0)
                    .size(labelWidth, 16)
                    .textAlign(Alignment.CenterLeft)
                    .color(0xFF143D29))
            // #tr gtnr.mixed_farm.per_crop
            // # %d plants per crop
            // # zh_CN 每种按 %d 株生产
            .child(
                IKey.lang("gtnr.mixed_farm.per_crop", () -> new Object[] { multiblock.seedCapacity })
                    .asWidget()
                    .pos(FARM_WIDTH / 2, 0)
                    .size(labelWidth, 16)
                    .textAlign(Alignment.CenterRight)
                    .color(0xFF202840));
    }

    @Override
    protected int getTerminalRowWidth() {
        return FARM_WIDTH;
    }

    @Override
    protected int getTerminalRowHeight() {
        return GAP_TOP - GRID_TOP - 4;
    }

    private ParentWidget<?> seedPage(PanelSyncManager sync) {
        SeedGrid grid = new SeedGrid(sync);
        for (int row = 0; row < VISIBLE_ROWS; row++) {
            int y = row * ROW_HEIGHT + 3;
            // #tr gtnr.mixed_farm.seed_slot
            // # Seeds
            // # zh_CN 种子槽
            grid.child(
                IKey.lang("gtnr.mixed_farm.seed_slot")
                    .asWidget()
                    .pos(0, y)
                    .size(48, SLOT_SIZE)
                    .textAlign(Alignment.Center));
            // #tr gtnr.mixed_farm.soil_slot
            // # Sub-soil
            // # zh_CN 底土槽
            grid.child(
                IKey.lang("gtnr.mixed_farm.soil_slot")
                    .asWidget()
                    .pos(0, y + SLOT_SIZE)
                    .size(48, SLOT_SIZE)
                    .textAlign(Alignment.Center));
            for (int column = 0; column < COLUMNS; column++) {
                int x = 50 + column * SLOT_SIZE;
                int index = row * COLUMNS + column;
                grid.child(
                    cropSlot(sync, index, false).pos(x, y)
                        .onMouseScrolled(grid::onMouseScroll));
                grid.child(
                    cropSlot(sync, index, true).pos(x, y + SLOT_SIZE)
                        .onMouseScrolled(grid::onMouseScroll));
            }
        }
        return farmPage().child(grid);
    }

    private ItemStack displayed(int row, boolean soil) {
        List<Entry> visible = rows.getValue();
        if (row >= visible.size()) return null;
        return soil ? visible.get(row)
            .subSoil()
            : visible.get(row)
                .seed();
    }

    private SlotLikeButtonWidget cropSlot(PanelSyncManager sync, int row, boolean soil) {
        return new SlotLikeButtonWidget(() -> displayed(row, soil)) {

            @Override
            public void draw(ModularGuiContext context, WidgetThemeEntry<?> theme) {
                super.draw(context, theme);
                ItemStack stack = displayed(row, soil);
                if (stack == null || stack.stackSize <= 1) return;
                String amount = Integer.toString(stack.stackSize);
                float scale = amount.length() > 3 ? 0.6F : 0.8F;
                float width = context.getFontRenderer()
                    .getStringWidth(amount) * scale;
                GuiDraw.drawText(amount, SLOT_SIZE - 1 - width, SLOT_SIZE - 1 - 8 * scale, scale, 0xFFFFFFFF, true);
            }
        }.size(SLOT_SIZE)
            .name((soil ? "farm_soil_" : "farm_seed_") + row)
            .backgroundOverlay(
                new DynamicDrawable(
                    () -> displayed(row, soil) != null ? IDrawable.EMPTY
                        : soil ? GTGuiTextures.OVERLAY_SLOT_BLOCK_STANDARD
                            : CropsNHUITextures.OVERLAY_SLOT_SEED_STANDARD))
            .tooltipAutoUpdate(true)
            .tooltipBuilder(t -> {
                ItemStack stack = displayed(row, soil);
                if (stack == null) {
                    t.addLine(IKey.lang(soil ? "gtnr.mixed_farm.soil_slot" : "gtnr.mixed_farm.seed_slot"));
                    return;
                }
                t.addFromItem(stack);
                if (displayed(row, true) != null) {
                    // #tr gtnr.mixed_farm.return_pair
                    // # Use output mode to retrieve paired crops.
                    // # zh_CN 已配对的种子和底土请用输出模式取回
                    t.addLine(IKey.lang("gtnr.mixed_farm.return_pair"));
                } else {
                    // #tr gtnr.mixed_farm.take
                    // # Stop the farm and left-click with an empty cursor to take one stack.
                    // # zh_CN 停机后空手左键取出一组。
                    t.addLine(IKey.lang("gtnr.mixed_farm.take"));
                }
            })
            .onMousePressed(button -> {
                if (button == 0 && !soil && requestedRow == firstRow) {
                    sync.callSyncedAction(
                        "farmSeedClick",
                        buffer -> buffer.writeInt(revision)
                            .writeInt(firstRow)
                            .writeInt(row));
                }
                return true;
            });
    }

    private void insertHeldSeeds(PanelSyncManager sync) {
        ItemStack held = sync.getCursorItem();
        ItemStack remainder = insertSeeds(held);
        if (remainder != held) sync.setCursorItem(remainder);
    }

    @Override
    protected Flow createLeftPanelGapRow(ModularPanel parent, PanelSyncManager sync) {
        return super.createLeftPanelGapRow(parent, sync)
            // #tr gtnr.mixed_farm.plant
            // # Planting
            // # zh_CN 种子 / 底土
            .child(
                IKey.lang("gtnr.mixed_farm.plant")
                    .asWidget()
                    .size(50, 18)
                    .textAlign(Alignment.Center))
            .child(
                new SlotLikeButtonWidget(() -> null).size(18)
                    .name("farm_insert")
                    .backgroundOverlay(CropsNHUITextures.OVERLAY_SLOT_SEED_STANDARD)
                    .overlay(new DynamicDrawable(() -> unlocked.getValue() ? IDrawable.EMPTY : LOCKED))
                    // #tr gtnr.mixed_farm.insert
                    // # Stop the farm to insert analyzed seeds here or shift-click them in your inventory.
                    // # zh_CN 停机后手持已分析的种子点击此处，或在背包中按住 Shift 点击种子。
                    .tooltip(
                        t -> t.addLine(IKey.lang("gtnr.mixed_farm.insert"))
                            .addLine(IKey.lang("gtnr.mixed_farm.soil_hint")))
                    .syncHandler(new InteractionSyncHandler().setOnMousePressed(mouse -> {
                        if (mouse.isClient() || mouse.mouseButton != 0 || !isViewingFarm(sync)) return;
                        insertHeldSeeds(sync);
                    })))
            .child(subSoilSlot())
            // #tr gtnr.mixed_farm.environment
            // # Environment
            // # zh_CN 环境模块
            .child(
                IKey.lang("gtnr.mixed_farm.environment")
                    .asWidget()
                    .size(53, 18)
                    .textAlign(Alignment.Center))
            .child(moduleSlot(0))
            .child(moduleSlot(1));
    }

    private ItemSlot subSoilSlot() {
        // Only unpaired blocks go in this slot. Planted sub-soil leaves with its seed via output mode.
        ModularSlot input = new ModularSlot(multiblock.ifStackHandler, MTEIndustrialFarm.SLOT_SUB_SOIL) {

            @Override
            public boolean isItemValid(ItemStack stack) {
                return canEdit() && stack != null && stack.getItem() instanceof ItemBlock;
            }

            @Override
            public int getSlotStackLimit() {
                return 64;
            }

            @Override
            public int getItemStackLimit(ItemStack stack) {
                return Math.min(getSlotStackLimit(), stack.getMaxStackSize());
            }

            @Override
            public boolean canTakeStack(EntityPlayer player) {
                return canEdit();
            }

            @Override
            public ItemStack decrStackSize(int amount) {
                ItemStack stack = getStack();
                if (!canEdit() || stack == null || amount <= 0) return null;
                ItemStack taken = stack.splitStack(Math.min(amount, stack.stackSize));
                putStack(stack.stackSize == 0 ? null : stack);
                return taken;
            }
        };
        return new ItemSlot().name("farm_subsoil")
            .slot(input.singletonSlotGroup())
            .backgroundOverlay(GTGuiTextures.OVERLAY_SLOT_BLOCK_STANDARD)
            .overlay(new DynamicDrawable(() -> unlocked.getValue() ? IDrawable.EMPTY : LOCKED))
            // #tr gtnr.mixed_farm.soil_hint
            // # Place matching sub-soil here before planting. Each seed uses one block.
            // # zh_CN 需要底土的作物，请先在底土槽放入对应方块，每粒种子配一个。
            .tooltip(
                t -> t.addLine(IKey.lang("gtnr.mixed_farm.soil_slot"))
                    .addLine(IKey.lang("gtnr.mixed_farm.soil_hint")));
    }

    private ItemSlot moduleSlot(int index) {
        return new ItemSlot()
            .slot(
                new ModularSlot(multiblock.ifStackHandler, MTEIndustrialFarm.SLOT_ENV_CARD_START + index)
                    .slotGroup("farmModules"))
            .backgroundOverlay(CropsNHUITextures.OVERLAY_SLOT_ENVIRONMENTAL_MODULE_STANDARD)
            .overlay(
                new DynamicDrawable(
                    () -> unlocked.getValue() && multiblock.environmentalEnhancementUnitCount > index ? IDrawable.EMPTY
                        : LOCKED))
            .tooltipDynamic(t -> {
                t.addLine(StatCollector.translateToLocal("cropsnh_tooltip.industrialFarm.environmentalModule"));
                t.addLine(
                    StatCollector.translateToLocal(
                        multiblock.environmentalEnhancementUnitCount > index
                            ? "cropsnh_tooltip.industrialFarm.environmentalModule.enabled"
                            : "cropsnh_tooltip.industrialFarm.environmentalModule.disabled"));
            });
    }

    @Override
    protected boolean shouldDisplayInputSeparation() {
        return false;
    }

    @Override
    protected boolean shouldDisplayBatchMode() {
        return false;
    }

    @Override
    protected boolean shouldDisplayRecipeLock() {
        return false;
    }

    private final class SeedGrid extends ScrollWidget<SeedGrid> {

        private final PanelSyncManager sync;

        private SeedGrid(PanelSyncManager sync) {
            super(new VerticalScrollData(false, 8));
            this.sync = sync;
            name("farm_scroll").pos(0, GRID_TOP)
                .size(FARM_WIDTH, VISIBLE_ROWS * ROW_HEIGHT)
                .showScrollShadows(false);
        }

        @Override
        public void transformChildren(IViewportStack stack) {
            // The same slot widgets display each server-confirmed row. Only the scrollbar moves in pixels.
        }

        @Override
        public void onUpdate() {
            if (sync.isClient()) {
                VerticalScrollData scroll = getScrollArea().getScrollY();
                int last = lastRow(count.getIntValue());
                scroll.setScrollSize((last + VISIBLE_ROWS) * ROW_HEIGHT);
                scroll.clamp(getScrollArea());
                requestRow(Math.round((float) getScrollY() / ROW_HEIGHT));
            }
            super.onUpdate();
        }

        @Override
        public boolean onMouseScroll(UpOrDown direction, int amount) {
            requestRow(requestedRow - direction.modifier);
            getScrollArea().getScrollY()
                .scrollTo(getScrollArea(), requestedRow * ROW_HEIGHT);
            return true;
        }

        private void requestRow(int row) {
            int next = Math.max(0, Math.min(row, lastRow(count.getIntValue())));
            if (next == requestedRow) return;
            requestedRow = next;
            sync.callSyncedAction("farmScroll", buffer -> buffer.writeInt(next));
        }
    }

    private final class FarmContainer extends ModularContainer {

        @Override
        public ItemStack transferStackInSlot(@NotNull EntityPlayer player, int index) {
            ModularSlot slot = getModularSlot(index);
            ItemStack stack = slot.getStack();
            if (!ModularSlot.isPlayerSlot(slot) || stack == null || !(stack.getItem() instanceof ItemGenericSeed)) {
                return super.transferStackInSlot(player, index);
            }
            if (!isClient() && player.openContainer == this && canInteractWith(player) && slot.canTakeStack(player)) {
                ItemStack remainder = insertSeeds(stack);
                if (remainder != stack) slot.putStack(remainder);
            }
            return null;
        }
    }
}
