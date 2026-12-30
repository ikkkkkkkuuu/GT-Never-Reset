package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import static gregtech.api.metatileentity.BaseTileEntity.TOOLTIP_DELAY;

import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import org.jetbrains.annotations.NotNull;

import com.cleanroommc.modularui.api.IPanelHandler;
import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.DynamicDrawable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.GuiTextures;
import com.cleanroommc.modularui.drawable.Rectangle;
import com.cleanroommc.modularui.drawable.UITexture;
import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.screen.ModularContainer;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.RichTooltip;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.GenericListSyncHandler;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.ListWidget;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.cleanroommc.modularui.widgets.slot.ItemSlot;
import com.cleanroommc.modularui.widgets.slot.ModularSlot;
import com.gtnewhorizon.cropsnh.init.CropsNHUITextures;
import com.gtnewhorizon.cropsnh.items.ItemGenericSeed;
import com.gtnewhorizon.cropsnh.tileentity.multi.MTEIndustrialFarm;
import com.xyp.gtneverreset.common.machine.multiblock.MixedIndustrialFarmController;
import com.xyp.gtneverreset.common.machine.multiblock.crop.MixedFarmInventory;

import gregtech.api.enums.Mods;
import gregtech.api.modularui2.GTGuiTextures;
import gregtech.api.modularui2.GTWidgetThemes;
import gregtech.common.modularui2.widget.SlotLikeButtonWidget;

public final class MixedIndustrialFarmGui extends GTNRMultiBlockBaseGui<MixedIndustrialFarmController> {

    private static final int SLOT_SIZE = 18;
    private static final int COLUMNS = 9;
    private static final int PAGE_SIZE = COLUMNS * 4;
    private static final int NAV_HEIGHT = 14;
    private static final String CONFIG_PANEL = "farmConfigPanel";
    private static final UITexture INVENTORY_ICON = UITexture
        .fullImage(Mods.ModIDs.KUBA_TECH, "gui/overlay_button/bee_list");
    private static final IDrawable LOCKED = new Rectangle().color(0x80000000);

    private GenericListSyncHandler<ItemStack> rows;
    private IntSyncValue count;
    private BooleanSyncValue running;
    private BooleanSyncValue modulesUnlocked;
    private boolean showSeeds;
    private int page;
    private int revision;

    public MixedIndustrialFarmGui(MixedIndustrialFarmController farm) {
        super(farm);
    }

    @Override
    public ModularPanel build(PosGuiData data, PanelSyncManager sync, UISettings settings) {
        showSeeds = baseMetaTileEntity.isActive();
        settings.customContainer(FarmContainer::new);
        return super.build(data, sync, settings);
    }

    @Override
    protected void registerSyncValues(PanelSyncManager sync) {
        super.registerSyncValues(sync);
        running = new BooleanSyncValue(this::isGrowing);
        sync.syncValue("farmRunning", running);
        modulesUnlocked = new BooleanSyncValue(() -> !multiblock.isAllowedToWork() && multiblock.mMaxProgresstime == 0);
        sync.syncValue("farmModulesUnlocked", modulesUnlocked);
        sync.syncValue(
            "farmModulesEnabled",
            new IntSyncValue(
                () -> multiblock.environmentalEnhancementUnitCount,
                value -> multiblock.environmentalEnhancementUnitCount = value));
        count = new IntSyncValue(
            () -> multiblock.getFarmInventory()
                .entries()
                .size());
        sync.syncValue("farmCount", count);
        sync.syncValue(
            "farmCapacity",
            new IntSyncValue(() -> multiblock.seedCapacity, capacity -> multiblock.seedCapacity = capacity));
        rows = new GenericListSyncHandler<>(
            this::visibleSeeds,
            null,
            GTNRMultiBlockBaseGui::readRecipeOutputItem,
            GTNRMultiBlockBaseGui::writeRecipeOutputItem,
            ItemStack::areItemStacksEqual,
            ItemStack::copyItemStack);
        rows.setChangeListener(() -> { if (!sync.isClient()) revision++; });
        sync.syncValue("farmRows", rows);
        sync.syncValue("farmPage", new IntSyncValue(() -> page, value -> page = value));
        sync.syncValue("farmRevision", new IntSyncValue(() -> revision, value -> revision = value));
        sync.registerSyncedAction("farmSeedClick", false, true, buffer -> clickSeed(sync, buffer));
        sync.registerSyncedAction("farmTurn", false, true, buffer -> {
            if (!isViewingFarm(sync) || buffer.readableBytes() != 1) return;
            int last = lastPage(
                multiblock.getFarmInventory()
                    .entries()
                    .size());
            page = Math.max(0, Math.min(last, page + (buffer.readBoolean() ? 1 : -1)));
        });
        sync.registerSyncedAction("farmChangeMode", false, true, buffer -> {
            if (!isViewingFarm(sync) || buffer.readableBytes() != 1 || multiblock.mMaxProgresstime > 0) return;
            // CropsNH numbers the modes in the reverse order of the apiary's selector.
            multiblock.setMachineMode(Math.floorMod(multiblock.getMachineMode() + (buffer.readBoolean() ? 1 : -1), 3));
            baseMetaTileEntity.markDirty();
        });
    }

    private boolean isGrowing() {
        return multiblock.getMachineMode() == MTEIndustrialFarm.MODE_FARM && multiblock.mMaxProgresstime > 0;
    }

    private static int lastPage(int size) {
        return Math.max(0, size - 1) / PAGE_SIZE;
    }

    private List<ItemStack> visibleSeeds() {
        var entries = multiblock.getFarmInventory()
            .entries();
        page = Math.min(page, lastPage(entries.size()));
        int first = page * PAGE_SIZE;
        return entries.subList(first, Math.min(entries.size(), first + PAGE_SIZE));
    }

    private static boolean isViewingFarm(PanelSyncManager sync) {
        EntityPlayer player = sync.getPlayer();
        ModularContainer container = sync.getContainer();
        return container != null && player.openContainer == container && container.canInteractWith(player);
    }

    private void clickSeed(PanelSyncManager sync, PacketBuffer buffer) {
        if (buffer.readableBytes() != 3 * Integer.BYTES + 2 || !isViewingFarm(sync) || isGrowing()) return;
        if (buffer.readInt() != revision || buffer.readInt() != page) return;
        int slot = buffer.readInt();
        int button = buffer.readUnsignedByte();
        boolean shift = buffer.readBoolean();
        if (slot < 0 || slot >= PAGE_SIZE || button > 2) return;
        MixedFarmInventory inventory = multiblock.getFarmInventory();
        int index = page * PAGE_SIZE + slot;
        List<ItemStack> visible = rows.getValue();
        List<ItemStack> actual = inventory.entries();
        ItemStack held = sync.getCursorItem();
        if (slot == visible.size() && index == actual.size()) {
            if (held != null && button != 2) insertHeldSeeds(sync, held, button == 1);
            return;
        }
        if (slot >= visible.size() || index >= actual.size()) return;
        ItemStack seed = actual.get(index);
        if (!ItemStack.areItemStacksEqual(seed, visible.get(slot))) return;

        EntityPlayer player = sync.getPlayer();
        if (button == 2) {
            if (player.capabilities.isCreativeMode && held == null) {
                ItemStack picked = seed.copy();
                picked.stackSize = picked.getMaxStackSize();
                sync.setCursorItem(picked);
            }
            return;
        }
        if (shift) {
            ItemStack taken = inventory.extractManual(index, seed.getMaxStackSize(), false);
            if (!player.inventory.addItemStackToInventory(taken) && taken.stackSize > 0)
                player.entityDropItem(taken, 0);
            player.inventory.markDirty();
        } else if (held == null) {
            sync.setCursorItem(inventory.extractManual(index, seed.getMaxStackSize(), false));
        } else {
            if (held.stackSize != 1 || inventory.insertManual(multiblock, held, false) != null) return;
            sync.setCursorItem(inventory.extractManual(index, 1, false));
        }
        baseMetaTileEntity.markDirty();
    }

    private void insertHeldSeeds(PanelSyncManager sync, ItemStack held, boolean single) {
        ItemStack input = held.copy();
        if (single) input.stackSize = 1;
        ItemStack remainder = multiblock.getFarmInventory()
            .insertManual(multiblock, input, false);
        int added = input.stackSize - (remainder == null ? 0 : remainder.stackSize);
        if (added <= 0) return;
        ItemStack left = held.copy();
        left.stackSize -= added;
        sync.setCursorItem(left.stackSize > 0 ? left : null);
        baseMetaTileEntity.markDirty();
    }

    @Override
    protected ListWidget<IWidget, ?> createTerminalTextWidget(PanelSyncManager sync, ModularPanel panel) {
        return super.createTerminalTextWidget(sync, panel).setEnabledIf(w -> !showSeeds);
    }

    @Override
    protected ParentWidget<?> createTerminalParentWidget(ModularPanel panel, PanelSyncManager sync) {
        ParentWidget<?> inventory = new ParentWidget<>()
            .size(getTerminalWidgetWidth() - 4, getTerminalWidgetHeight() - 8)
            .setEnabledIf(w -> showSeeds);
        for (int i = 0; i < PAGE_SIZE; i++) {
            inventory.child(seedSlot(sync, i).pos(i % COLUMNS * SLOT_SIZE, i / COLUMNS * SLOT_SIZE));
        }
        inventory.child(
            Flow.row()
                .bottom(0)
                .widthRel(1f)
                .height(NAV_HEIGHT)
                .mainAxisAlignment(Alignment.MainAxis.CENTER)
                .crossAxisAlignment(Alignment.CrossAxis.CENTER)
                .setEnabledIf(w -> count.getIntValue() > PAGE_SIZE)
                .child(pageButton(sync, false))
                .child(
                    IKey.dynamic(() -> (page + 1) + " / " + (lastPage(count.getIntValue()) + 1))
                        .asWidget()
                        .size(50, NAV_HEIGHT)
                        .textAlign(Alignment.Center))
                .child(pageButton(sync, true)));
        return super.createTerminalParentWidget(panel, sync).child(inventory);
    }

    private ButtonWidget<?> pageButton(PanelSyncManager sync, boolean forward) {
        return new ButtonWidget<>().name(forward ? "farm_next" : "farm_prev")
            .size(NAV_HEIGHT)
            .overlay(IKey.str(forward ? ">" : "<"))
            .onMousePressed(button -> {
                sync.callSyncedAction("farmTurn", b -> b.writeBoolean(forward));
                return true;
            });
    }

    private ItemStack seedAt(int index) {
        List<ItemStack> visible = rows.getValue();
        return index < visible.size() ? visible.get(index) : null;
    }

    private SlotLikeButtonWidget seedSlot(PanelSyncManager sync, int index) {
        return new SlotLikeButtonWidget(() -> seedAt(index)) {

            @Override
            public void draw(ModularGuiContext context, WidgetThemeEntry<?> theme) {
                super.draw(context, theme);
                ItemStack stack = seedAt(index);
                GuiDraw.drawStandardSlotAmountText(
                    stack == null ? multiblock.seedCapacity : stack.stackSize,
                    null,
                    getArea());
                if (running.getValue()) GuiDraw.drawRect(0, 0, SLOT_SIZE, SLOT_SIZE, 0x80000000);
            }
        }.size(SLOT_SIZE)
            .name("farm_seed_" + index)
            .setEnabledIf(
                widget -> index <= rows.getValue()
                    .size())
            .tooltipAutoUpdate(true)
            .tooltipBuilder(t -> seedTooltip(t, seedAt(index)))
            .onMousePressed(button -> {
                if (!running.getValue()) {
                    sync.callSyncedAction(
                        "farmSeedClick",
                        buffer -> buffer.writeInt(revision)
                            .writeInt(page)
                            .writeInt(index)
                            .writeByte(button)
                            .writeBoolean(Interactable.hasShiftDown()));
                }
                return true;
            });
    }

    private void seedTooltip(RichTooltip tooltip, ItemStack seed) {
        if (running.getValue()) {
            // #tr gtnr.mixed_farm.locked
            // # Seed slots are locked while the farm is running
            // # zh_CN 种植时种子槽已锁定
            tooltip.addLine(EnumChatFormatting.RED + StatCollector.translateToLocal("gtnr.mixed_farm.locked"));
        } else if (seed == null) {
            // #tr gtnr.mixed_farm.insert
            // # Insert analyzed seeds
            // # zh_CN 放入已分析的种子
            tooltip.addLine(IKey.lang("gtnr.mixed_farm.insert"));
            // #tr gtnr.mixed_farm.per_crop
            // # %d plants per crop, unlimited crop types
            // # zh_CN 每种按 %d 株生产，种类不限
            tooltip.addLine(
                EnumChatFormatting.DARK_PURPLE
                    + StatCollector.translateToLocalFormatted("gtnr.mixed_farm.per_crop", multiblock.seedCapacity));
        } else {
            tooltip.addLine(seed.getDisplayName());
            if (seed.stackSize > 1) {
                // #tr gtnr.mixed_farm.amount
                // # %d identical seeds
                // # zh_CN 共有 %d 粒相同的种子
                tooltip.addLine(
                    EnumChatFormatting.DARK_PURPLE
                        + StatCollector.translateToLocalFormatted("gtnr.mixed_farm.amount", seed.stackSize));
            }
        }
    }

    @Override
    protected Flow createRightPanelGapRow(ModularPanel parent, PanelSyncManager sync) {
        IPanelHandler config = sync
            .syncedPanel(CONFIG_PANEL, true, (local, handler) -> configuration(parent, local, sync));
        return super.createRightPanelGapRow(parent, sync).child(
            new ButtonWidget<>().name("farm_toggle")
                .size(SLOT_SIZE)
                .overlay(new DynamicDrawable(() -> showSeeds ? GTGuiTextures.OVERLAY_BUTTON_WHITELIST : INVENTORY_ICON))
                .onMousePressed(button -> {
                    showSeeds = !showSeeds;
                    return true;
                })
                // #tr gtnr.mixed_farm.show_inventory
                // # Show seed inventory
                // # zh_CN 显示种子库存
                .tooltipBuilder(
                    t -> t.addLine(
                        IKey.dynamic(
                            () -> StatCollector.translateToLocal(
                                showSeeds ? "kubatech.gui.text.mia.show_machine_status"
                                    : "gtnr.mixed_farm.show_inventory"))))
                .tooltipShowUpTimer(TOOLTIP_DELAY))
            .child(
                new ButtonWidget<>().name("farm_config")
                    .size(SLOT_SIZE)
                    .overlay(GuiTextures.GEAR)
                    .onMousePressed(button -> {
                        if (config.isPanelOpen()) config.closePanel();
                        else config.openPanel();
                        return true;
                    })
                    .tooltipBuilder(t -> t.addLine(IKey.lang("kubatech.gui.text.configuration")))
                    .tooltipShowUpTimer(TOOLTIP_DELAY));
    }

    @Override
    protected Flow createButtonColumn(ModularPanel panel, PanelSyncManager sync) {
        return Flow.column()
            .width(SLOT_SIZE)
            .leftRel(1, -2, 1)
            .mainAxisAlignment(Alignment.MainAxis.END)
            .reverseLayout(true)
            .child(createPowerSwitchButton())
            .child(createStructureUpdateButton(sync));
    }

    private ModularPanel configuration(ModularPanel parent, PanelSyncManager local, PanelSyncManager sync) {
        local.registerSlotGroup("farmModules", 2);
        return new ModularPanel(CONFIG_PANEL).relative(parent)
            .leftRel(1)
            .topRel(0)
            .size(90, 70)
            .widgetTheme(GTWidgetThemes.BACKGROUND_POPUP)
            .child(
                IKey.str(
                    EnumChatFormatting.UNDERLINE + StatCollector.translateToLocal("kubatech.gui.text.configuration"))
                    .asWidget()
                    .pos(4, 4)
                    .size(82, 10)
                    .textAlign(Alignment.Center))
            .child(
                IKey.lang("kubatech.gui.text.mia.primary_mode")
                    .asWidget()
                    .pos(4, 15)
                    .size(82, 9))
            .child(
                new ButtonWidget<>().name("farm_mode")
                    .pos(4, 26)
                    .size(65, 12)
                    .overlay(
                        new DynamicDrawable(
                            () -> IKey.str(multiblock.getMachineModeName())
                                .alignment(Alignment.Center)
                                .color(multiblock.mMaxProgresstime > 0 ? 0xFFA0A0A0 : 0xFFFFFFFF)))
                    .onMousePressed(button -> {
                        if (button == 0 || button == 1)
                            sync.callSyncedAction("farmChangeMode", b -> b.writeBoolean(button == 1));
                        return true;
                    })
                    .tooltipBuilder(t -> {
                        t.setAutoUpdate(true);
                        t.addLine(multiblock.getMachineModeName());
                        if (multiblock.mMaxProgresstime > 0)
                            t.addLine(IKey.lang("GT5U.gui.text.cannot_change_when_running"));
                    }))
            // #tr gtnr.mixed_farm.environment
            // # Environment
            // # zh_CN 环境模块
            .child(
                IKey.lang("gtnr.mixed_farm.environment")
                    .asWidget()
                    .pos(4, 40)
                    .size(82, 9))
            .child(moduleSlot(0).pos(4, 50))
            .child(moduleSlot(1).pos(22, 50));
    }

    private ItemSlot moduleSlot(int index) {
        return new ItemSlot()
            .slot(
                new ModularSlot(multiblock.ifStackHandler, MTEIndustrialFarm.SLOT_ENV_CARD_START + index)
                    .slotGroup("farmModules"))
            .backgroundOverlay(CropsNHUITextures.OVERLAY_SLOT_ENVIRONMENTAL_MODULE_STANDARD)
            .overlay(
                new DynamicDrawable(
                    () -> modulesUnlocked.getValue() && multiblock.environmentalEnhancementUnitCount > index
                        ? IDrawable.EMPTY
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

    private final class FarmContainer extends ModularContainer {

        @Override
        public ItemStack transferStackInSlot(@NotNull EntityPlayer player, int index) {
            ModularSlot slot = getModularSlot(index);
            ItemStack stack = slot.getStack();
            if (!ModularSlot.isPlayerSlot(slot) || stack == null || !(stack.getItem() instanceof ItemGenericSeed)) {
                return super.transferStackInSlot(player, index);
            }
            if (!isClient() && player.openContainer == this
                && canInteractWith(player)
                && slot.canTakeStack(player)
                && !isGrowing()) {
                ItemStack remainder = multiblock.getFarmInventory()
                    .insertManual(multiblock, stack, false);
                if (remainder != stack) {
                    slot.putStack(remainder);
                    baseMetaTileEntity.markDirty();
                }
            }
            return null;
        }
    }
}
