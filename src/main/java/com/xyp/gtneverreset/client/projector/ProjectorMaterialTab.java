package com.xyp.gtneverreset.client.projector;

import static com.xyp.gtneverreset.client.projector.ProjectorGui.LANG;
import static com.xyp.gtneverreset.client.projector.ProjectorGui.PAGE_HEIGHT;
import static com.xyp.gtneverreset.client.projector.ProjectorGui.RIGHT_WIDTH;
import static com.xyp.gtneverreset.client.projector.ProjectorWidgets.BUTTON;
import static com.xyp.gtneverreset.client.projector.ProjectorWidgets.column;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import org.lwjgl.opengl.GL11;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.github.bsideup.jabel.Desugar;
import com.xyp.gtneverreset.common.gui.ProjectorMaterialSync;
import com.xyp.gtneverreset.common.projector.ProjectorStructure;
import com.xyp.gtneverreset.common.projector.ProjectorStructure.Material;
import com.xyp.gtnrlib.gui.widget.AE2Button;
import com.xyp.gtnrlib.gui.widget.IconRowList;
import com.xyp.gtnrlib.gui.widget.IconRowList.Row;

import appeng.util.item.AEItemStack;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
final class ProjectorMaterialTab {

    private final ProjectorGui gui;
    private final ProjectorMaterialSync materialStock;
    private boolean missingOnly;

    ProjectorMaterialTab(ProjectorGui gui, ProjectorMaterialSync materialStock) {
        this.gui = gui;
        this.materialStock = materialStock;
    }

    void update(ProjectorStructure shape, int tick) {
        materialStock.update(shape == null ? null : shape.materials, tick);
    }

    Widget<?> build() {
        return column().size(RIGHT_WIDTH, PAGE_HEIGHT)
            .childPadding(4)
            .child(new MaterialList().size(RIGHT_WIDTH, PAGE_HEIGHT - 2 * BUTTON - 8))
            .child(
                new AE2Button(
                    () -> StatCollector.translateToLocal(
                        LANG + (missingOnly
                            // #tr gtneverreset.projector.gui.show_materials
                            // # Show all
                            // # zh_CN 显示全部
                            ? "show_materials"
                            // #tr gtneverreset.projector.gui.missing_only
                            // # Show shortages
                            // # zh_CN 只看缺料
                            : "missing_only")),
                    () -> missingOnly = !missingOnly).size(RIGHT_WIDTH, BUTTON)
                        .name("material_filter"))
            .child(
                Flow.row()
                    .size(RIGHT_WIDTH, BUTTON)
                    .childPadding(2)
                    .child(
                        // #tr gtneverreset.projector.gui.craft_missing
                        // # Craft missing materials
                        // # zh_CN 一键合成
                        new AE2Button(
                            // #tr gtneverreset.projector.gui.craft_entire
                            // # Stock full plan
                            // # zh_CN 按完整方案备料
                            () -> StatCollector.translateToLocal(
                                LANG + (GuiScreen.isShiftKeyDown() ? "craft_entire" : "craft_missing")),
                            this::craftMissingMaterials).available(() -> canCraftMaterials(gui.previewStructure()))
                                .name("craft_missing_materials")
                                // #tr gtneverreset.projector.gui.craft_entire_hint
                                // # Hold Shift to include blocks already at the site. Available stock is still counted.
                                // # zh_CN 按住 Shift 将现场已有方块计入需求，仍会扣除可用库存。
                                .addTooltipLine(IKey.lang(LANG + "craft_entire_hint"))
                                .expanded()
                                .height(BUTTON))
                    // #tr gtneverreset.projector.gui.supply_build
                    // # Stock & build
                    // # zh_CN 备齐后建造
                    .child(
                        new AE2Button(() -> StatCollector.translateToLocal(LANG + "supply_build"), gui::supply)
                            .name("supply_build")
                            .available(gui::canSupply)
                            // #tr gtneverreset.projector.gui.supply_hint
                            // # Order missing parts when locked in survival. Wait up to 30 minutes for a CPU. Stop
                            // cancels the order.
                            // # zh_CN 生存模式锁定后下单，备齐自动施工。CPU 忙时最长等待 30 分钟，可点击停止取消订单。
                            .addTooltipLine(IKey.lang(LANG + "supply_hint"))
                            .expanded()
                            .height(BUTTON)));
    }

    private void craftMissingMaterials() {
        if (canCraftMaterials(gui.previewStructure())) materialStock.craft(gui.working, GuiScreen.isShiftKeyDown());
    }

    private boolean canCraftMaterials(ProjectorStructure shape) {
        if (shape == null || shape.isEmpty()
            || !shape.settings.equals(gui.simulationSettings(gui.working.batchProjection))
            || !shape.failure.isEmpty()
            || !shape.limit.isEmpty()) return false;
        if (shape instanceof ProjectorBatchPreview array && (array.outlineOnly || !array.compatible)) return false;
        boolean onSite = gui.countedSite() && !GuiScreen.isShiftKeyDown();
        List<Material> materials = shape.materials;
        for (int i = 0; i < materials.size(); i++) {
            if (!materialStock.isCraftable(materials, i)) continue;
            int owned = materialStock.count(materials, i);
            if (owned >= 0 && (long) owned + materialStock.incoming(materials, i) < demand(materials.get(i), onSite))
                return true;
        }
        return false;
    }

    private int demand(Material material, boolean onSite) {
        return onSite ? ProjectorClient.CHECK.needed(material.stack()) : material.count();
    }

    private List<Row> materialRows() {
        List<Row> rows = new ArrayList<>();
        ProjectorStructure structure = gui.previewStructure();
        if (structure == null) return rows;
        if (structure instanceof ProjectorBatchPreview array && array.outlineOnly) {
            rows.add(Row.header(StatCollector.translateToLocal(ProjectorClient.LANG + "batch_outline")));
            return rows;
        }
        int required = structure.materials.stream()
            .mapToInt(Material::count)
            .sum();
        boolean onSite = gui.countedSite();
        if (onSite) {
            // #tr gtneverreset.projector.gui.site_demand
            // # Stock + crafting / to install
            // # zh_CN 库存 + 合成中 / 现场待装
            rows.add(Row.header(StatCollector.translateToLocal(LANG + "site_demand")));
        } else rows.add(
            Row.header(
                StatCollector
                    // #tr gtneverreset.projector.gui.materials_total
                    // # %s kinds · %s blocks (available/required)
                    // # zh_CN %s 种 · %s 格（可用/用量）
                    .translateToLocalFormatted(LANG + "materials_total", structure.materials.size(), required)));
        for (int i = 0; i < structure.materials.size(); i++) {
            Material material = structure.materials.get(i);
            ItemStack stack = material.stack();
            int owned = materialStock.count(structure.materials, i);
            int incoming = materialStock.incoming(structure.materials, i);
            int demand = demand(material, onSite);
            if (missingOnly && owned >= 0 && (long) owned + incoming >= demand) continue;
            rows.add(
                Row.item(
                    stack,
                    stack.getDisplayName(),
                    (owned < 0 ? "…" : Integer.toString(owned)) + (incoming > 0 ? "+" + incoming : "") + "/" + demand,
                    gui.materialPreview()
                        .highlights(stack),
                    () -> gui.materialPreview()
                        .focusMaterial(stack))
                    .withDetailColor(
                        owned < 0 ? gui.muted : (long) owned + incoming >= demand ? IconRowList.GOOD : IconRowList.BAD)
                    .withKey(new MaterialRow(i, materialStock.isCraftable(structure.materials, i))));
        }
        if (missingOnly && rows.size() == 1) {
            // #tr gtneverreset.projector.gui.stocked
            // # No outstanding shortages
            // # zh_CN 无需补料
            rows.add(Row.header(StatCollector.translateToLocal(LANG + "stocked")));
        }
        return rows;
    }

    @Desugar
    private record MaterialRow(int index, boolean craftable) {}

    private final class MaterialList extends IconRowList {

        private MaterialList() {
            super(ProjectorMaterialTab.this::materialRows);
        }

        @Override
        protected void drawItemIcon(ModularGuiContext context, WidgetThemeEntry<?> theme, Row row, int x, int y) {
            super.drawItemIcon(context, theme, row, x, y);
            if (!(row.key() instanceof MaterialRow material) || !material.craftable()) return;
            var overlay = AEItemStack.create(row.icon());
            if (overlay == null) return;
            GL11.glPushMatrix();
            GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
            try {
                overlay.setStackSize(1)
                    .setCraftable(true)
                    .drawOverlayInGui(Minecraft.getMinecraft(), x, y, false, false, true, true);
            } finally {
                GL11.glPopAttrib();
                GL11.glPopMatrix();
            }
        }
    }

}
