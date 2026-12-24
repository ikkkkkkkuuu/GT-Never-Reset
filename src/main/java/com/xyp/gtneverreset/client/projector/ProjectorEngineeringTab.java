package com.xyp.gtneverreset.client.projector;

import static com.xyp.gtneverreset.client.projector.ProjectorGui.LANG;
import static com.xyp.gtneverreset.client.projector.ProjectorGui.PAGE_HEIGHT;
import static com.xyp.gtneverreset.client.projector.ProjectorGui.RIGHT_WIDTH;
import static com.xyp.gtneverreset.client.projector.ProjectorWidgets.BUTTON;
import static com.xyp.gtneverreset.client.projector.ProjectorWidgets.column;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.init.Blocks;
import net.minecraft.util.StatCollector;

import org.lwjgl.opengl.GL11;

import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.github.bsideup.jabel.Desugar;
import com.xyp.gtneverreset.common.projector.ProjectorPlan;
import com.xyp.gtneverreset.common.projector.ProjectorStructure;
import com.xyp.gtneverreset.common.projector.ProjectorStructure.Fault;
import com.xyp.gtnrlib.client.fx.world.FxVoxelOutline;
import com.xyp.gtnrlib.gui.widget.AE2Button;
import com.xyp.gtnrlib.gui.widget.IconRowList;
import com.xyp.gtnrlib.gui.widget.IconRowList.Row;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
final class ProjectorEngineeringTab {

    private final ProjectorGui gui;
    private final ProjectorPreviewWidget preview;
    private final ProjectorPlan plan;
    private final ProjectorBlueprints blueprints = new ProjectorBlueprints();
    private final IconRowList list = new IconRowList(this::rows);
    private final List<Issue> issues = new ArrayList<>();
    private ProjectorStructure inspected;
    private int finished = -1, selected = -1, section;
    private int[] undo;
    private boolean truncated;

    ProjectorEngineeringTab(ProjectorGui gui, ProjectorPreviewWidget preview) {
        this.gui = gui;
        this.preview = preview;
        plan = gui.working;
    }

    Widget<?> build() {
        Flow tabs = Flow.row()
            .size(RIGHT_WIDTH, BUTTON)
            .childPadding(2);
        // #tr gtneverreset.projector.gui.diagnosis
        // # Inspect
        // # zh_CN 诊断
        // #tr gtneverreset.projector.gui.site
        // # Site
        // # zh_CN 场地
        // #tr gtneverreset.projector.gui.library
        // # Plans
        // # zh_CN 蓝图
        String[] names = { "diagnosis", "site", "library" };
        for (int i = 0; i < names.length; i++) {
            int tab = i;
            tabs.child(new AE2Button(() -> tr(names[tab]), () -> {
                section = tab;
                list.collapse();
                list.scrollToTop();
                if (tab == 2) blueprints.open();
            }).name("engineering_" + names[tab])
                .available(() -> section != tab)
                .expanded()
                .height(BUTTON));
        }
        return column().size(RIGHT_WIDTH, PAGE_HEIGHT)
            .childPadding(4)
            .child(tabs)
            .child(list.size(RIGHT_WIDTH, PAGE_HEIGHT - BUTTON - 4));
    }

    boolean active() {
        return gui.engineeringActive();
    }

    void update(ProjectorStructure shape) {
        if (!active() || section != 2) blueprints.cancelSurvey();
        if (!active()) return;
        if (section == 2) blueprints.tick();
        int progress = shape instanceof ProjectorBatchPreview batch ? batch.formation.finished : 0;
        if (shape == inspected && finished == progress) return;
        if (shape != inspected) {
            selected = -1;
            undo = null;
        }
        finished = progress;
        inspected = shape;
        issues.clear();
        truncated = false;
        if (shape instanceof ProjectorBatchPreview batch) {
            var checks = batch.formation;
            if (batch.outlineOnly || !batch.compatible) return;
            for (int i = 0; i < checks.origins.length; i++) {
                int[] origin = checks.origins[i];
                int[] local = new int[3];
                batch.baseFacing.getOffsetABC(origin, local);
                int[] front = new int[3];
                var dir = batch.baseFacing.getDirection();
                batch.baseFacing.getOffsetABC(
                    new int[] { origin[0] + dir.offsetX, origin[1] + dir.offsetY, origin[2] + dir.offsetZ },
                    front);
                int index = batch.indexOf(front[0], front[1], front[2]);
                if (index >= 0 && batch.blocks[index] != Blocks.air) {
                    // #tr gtneverreset.projector.gui.front_conflict
                    // # Controller face obstructed
                    // # zh_CN 控制器正面受挡
                    add(i, tr("front_conflict"), front, true);
                }
                inspect(checks.results.get(i), i, local);
            }
        } else if (shape != null) {
            if (!shape.failure.isEmpty()) add(0, shape.failure, new int[3], false);
            inspect(shape.faults, 0, new int[3]);
        }
    }

    private void inspect(List<Fault> faults, int copy, int[] origin) {
        for (var fault : faults) {
            add(
                copy,
                fault.message(),
                new int[] { origin[0] + fault.a(), origin[1] + fault.b(), origin[2] + fault.c() },
                fault.precise());
        }
        if (faults.size() == ProjectorStructure.MAX_FAULTS) truncated = true;
    }

    private void add(int copy, String message, int[] local, boolean precise) {
        if (issues.size() == ProjectorStructure.MAX_FAULTS) {
            truncated = true;
            return;
        }
        issues.add(new Issue(copy, message, local, precise));
    }

    private List<Row> rows() {
        if (section == 2) return blueprints.rows(gui);
        var rows = new ArrayList<Row>();
        if (inspected == null) {
            rows.add(Row.header(tr("no_machine")));
            return rows;
        }
        if (section == 1) {
            siteRows(rows);
            return rows;
        }
        if (inspected instanceof ProjectorBatchPreview batch) {
            var checks = batch.formation;
            if (batch.outlineOnly)
                rows.add(Row.header(StatCollector.translateToLocal(ProjectorClient.LANG + "batch_outline")));
            else if (!batch.compatible) rows.add(Row.header(tr("batch_no_fit")));
            else if (checks.finished < checks.total)
                rows.add(Row.header(tr("batch_checking", checks.finished, checks.total)));
            else {
                rows.add(Row.header(tr("batch_formed", checks.formed, checks.total)));
                if (checks.unchecked > 0) rows.add(Row.header(tr("batch_unchecked", checks.unchecked)));
            }
        } else {
            // #tr gtneverreset.projector.gui.not_checked
            // # Formation not verified
            // # zh_CN 成型状态未确认
            rows.add(Row.header(tr(!inspected.checked ? "not_checked" : inspected.formed ? "formed" : "not_formed")));
        }
        for (int i = 0; i < issues.size(); i++) {
            int index = i;
            Issue issue = issues.get(i);
            // #tr gtneverreset.projector.gui.controller
            // # Controller
            // # zh_CN 主机
            rows.add(
                Row.item(
                    null,
                    "#" + (issue.copy + 1) + "  " + issue.message,
                    issue.precise ? coordinates(issue) : tr("controller"),
                    selected == i,
                    () -> {
                        selected = index;
                        preview.focus(point(issue));
                        if (plan.isPlaced()) ProjectorClient.markFault(plan, point(issue));
                    })
                    .withDetailColor(IconRowList.BAD));
        }
        if (truncated) {
            // #tr gtneverreset.projector.gui.diagnosis_limit
            // # First %s issues shown
            // # zh_CN 最多展示 %s 条
            rows.add(Row.header(tr("diagnosis_limit", ProjectorStructure.MAX_FAULTS)));
        }
        // #tr gtneverreset.projector.gui.hatch_legend
        // # Hatch colors
        // # zh_CN 仓位颜色
        rows.add(Row.header(tr("hatch_legend")));
        // #tr gtneverreset.projector.gui.hatch_io
        // # §bInput §6Output §dPower
        // # zh_CN §b输入 §6输出 §d能源
        rows.add(Row.item(null, tr("hatch_io"), "", false, null));
        // #tr gtneverreset.projector.gui.hatch_service
        // # §cService / vent §9Mixed / other
        // # zh_CN §c维护与排气 §9混合及其他
        rows.add(Row.item(null, tr("hatch_service"), "", false, null));
        return rows;
    }

    private int[] point(Issue issue) {
        int[] point = new int[3];
        plan.facing.getWorldOffset(issue.local, point);
        return point;
    }

    private String coordinates(Issue issue) {
        int[] p = point(issue);
        return plan.isPlaced() ? (plan.x + p[0]) + "," + (plan.y + p[1]) + "," + (plan.z + p[2])
            : p[0] + "," + p[1] + "," + p[2];
    }

    private boolean locked() {
        return plan.state == ProjectorPlan.State.LOCKED
            && Minecraft.getMinecraft().thePlayer.dimension == plan.dimension;
    }

    private void siteRows(List<Row> rows) {
        if (!locked()) {
            // #tr gtneverreset.projector.gui.site_lock
            // # Lock the projection here first
            // # zh_CN 请先在当前维度锁定投影
            rows.add(Row.header(tr("site_lock")));
            return;
        }
        int[] b = inspected.worldBounds(plan.facing);
        int left = plan.x + b[0], right = plan.x + b[3], near = plan.z + b[2], far = plan.z + b[5];
        // #tr gtneverreset.projector.gui.chunk_footprint
        // # Footprint · %s × %s chunks
        // # zh_CN 占地 · %s × %s 区块
        rows.add(Row.header(tr("chunk_footprint", spans(left, right), spans(near, far))));
        rows.add(Row.item(null, "X", left + " … " + right, false, null));
        rows.add(Row.item(null, "Z", near + " … " + far, false, null));
        // #tr gtneverreset.projector.gui.place_compact
        // # Fewest chunks
        // # zh_CN 最少占区
        // #tr gtneverreset.projector.gui.place_edge
        // # Align corner
        // # zh_CN 西北角对齐
        // #tr gtneverreset.projector.gui.place_center
        // # Center footprint
        // # zh_CN 区域居中
        String[] options = { "place_compact", "place_edge", "place_center" };
        for (int i = 0; i < options.length; i++) {
            int dx = shift(left, right, i), dz = shift(near, far, i);
            rows.add(Row.item(null, tr(options[i]), "Δ " + dx + ", " + dz, false, () -> {
                if (!locked()) return;
                undo = new int[] { plan.x, plan.z, plan.dimension, plan.machine };
                plan.x += dx;
                plan.z += dz;
            })
                .withAvailable(dx != 0 || dz != 0));
        }
        // #tr gtneverreset.projector.gui.site_undo
        // # Undo alignment
        // # zh_CN 撤回本次对齐
        rows.add(Row.item(null, tr("site_undo"), "", false, () -> {
            if (undo == null || !locked()) return;
            plan.x = undo[0];
            plan.z = undo[1];
            undo = null;
        })
            .withAvailable(undo != null && undo[2] == plan.dimension && undo[3] == plan.machine));
    }

    private static int spans(int min, int max) {
        return (max >> 4) - (min >> 4) + 1;
    }

    static int shift(int min, int max, int option) {
        int slack = 15 - ((max - min) & 15);
        int offset = min & 15;
        if (option == 0) {
            if (offset <= slack) return 0;
            return offset - slack <= 16 - offset ? slack - offset : 16 - offset;
        }
        int target = option == 1 ? 0 : slack / 2;
        return ((target - offset + 8) & 15) - 8;
    }

    void draw(ProjectorStructure shape, int axis, IntPredicate included) {
        if (inspected != shape) return;
        if (section == 1 && locked()) drawGrid(shape.worldBounds(plan.facing));
        if (section != 0 || issues.isEmpty()) return;
        Tessellator t = Tessellator.instance;
        t.startDrawing(GL11.GL_LINES);
        for (int i = 0; i < issues.size(); i++) {
            Issue issue = issues.get(i);
            int[] p = point(issue);
            if (!included.test(p[axis])) continue;
            t.setColorRGBA_I(i == selected ? 0xFFE75F : issue.precise ? 0xFF5544 : 0xFF963F, 255);
            FxVoxelOutline.box(t, p[0] - .05, p[1] - .05, p[2] - .05, p[0] + 1.05, p[1] + 1.05, p[2] + 1.05);
        }
        t.draw();
    }

    private void drawGrid(int[] b) {
        double bottom = b[1] - .02;
        int x = ((plan.x + b[0]) & ~15) - plan.x, z = ((plan.z + b[2]) & ~15) - plan.z;
        int endX = (((plan.x + b[3]) & ~15) + 16) - plan.x, endZ = (((plan.z + b[5]) & ~15) + 16) - plan.z;
        Tessellator t = Tessellator.instance;
        t.startDrawing(GL11.GL_LINES);
        t.setColorRGBA_I(0x54C9FE, 255);
        for (int i = x; i <= endX; i += 16) {
            t.addVertex(i, bottom, z);
            t.addVertex(i, bottom, endZ);
        }
        for (int i = z; i <= endZ; i += 16) {
            t.addVertex(x, bottom, i);
            t.addVertex(endX, bottom, i);
        }
        t.draw();
    }

    static String tr(String key, Object... args) {
        return StatCollector.translateToLocalFormatted(LANG + key, args);
    }

    @Desugar
    private record Issue(int copy, String message, int[] local, boolean precise) {}
}
