package com.xyp.gtneverreset.client.projector;

import static com.xyp.gtneverreset.client.projector.ProjectorEngineeringTab.tr;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.StatCollector;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.api.machine.MultiblockTooltipSource.TieredPart;
import com.xyp.gtneverreset.common.projector.ProjectorMachines;
import com.xyp.gtneverreset.common.projector.ProjectorPlan;
import com.xyp.gtnrlib.gui.widget.IconRowList;
import com.xyp.gtnrlib.gui.widget.IconRowList.Row;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.common.misc.GTStructureChannels;

@SideOnly(Side.CLIENT)
final class ProjectorBlueprints {

    private static final int SLOTS = 6;
    private final ProjectorPlan[] designs = new ProjectorPlan[SLOTS];
    private boolean opened;
    private int slot, confirm = -1;
    private long confirmUntil;
    private String status = "";
    private ProjectorSurvey survey;

    void open() {
        if (opened) return;
        opened = true;
        for (int i = 0; i < SLOTS; i++) {
            Path file = file(i);
            if (!Files.isRegularFile(file)) continue;
            try (var stream = Files.newInputStream(file)) {
                NBTTagCompound tag = CompressedStreamTools.readCompressed(stream);
                ProjectorPlan plan = new ProjectorPlan();
                plan.readFromNBT(tag);
                if (!ProjectorMachines.isSupported(plan.machine) || !type(plan).equals(tag.getString("ControllerType")))
                    throw new IOException("Unavailable controller");
                designs[i] = portable(plan);
            } catch (IOException | RuntimeException ex) {
                error(ex);
            }
        }
    }

    List<Row> rows(ProjectorGui gui) {
        if (survey != null) return report(gui, survey);
        List<Row> rows = new ArrayList<>();
        // #tr gtneverreset.projector.gui.local_plans
        // # Local blueprints
        // # zh_CN 本地蓝图
        rows.add(Row.header(tr("local_plans")));
        for (int i = 0; i < SLOTS; i++) {
            int index = i;
            ProjectorPlan design = designs[i];
            ItemStack item = design == null ? null : ProjectorMachines.stackOf(design.machine);
            // #tr gtneverreset.projector.gui.free_slot
            // # Empty slot
            // # zh_CN 空槽
            rows.add(
                Row.item(
                    item,
                    (i + 1) + "  " + (item == null ? tr("free_slot") : item.getDisplayName()),
                    design == null ? "" : "×" + (design.batchProjection ? design.batch.machines() : 1),
                    slot == i,
                    () -> {
                        slot = index;
                        confirm = -1;
                    }));
        }
        // #tr gtneverreset.projector.gui.save_design
        // # Save current design
        // # zh_CN 保存当前设计
        // #tr gtneverreset.projector.gui.overwrite
        // # Confirm overwrite
        // # zh_CN 确认覆盖蓝图
        rows.add(
            Row.item(
                null,
                tr(confirming() ? "overwrite" : "save_design"),
                "→ " + (slot + 1),
                false,
                () -> save(gui.working))
                .withAvailable(gui.working.hasMachine()));
        // #tr gtneverreset.projector.gui.load_design
        // # Load as a new design
        // # zh_CN 载入为新方案
        rows.add(Row.item(null, tr("load_design"), "← " + (slot + 1), false, () -> {
            gui.replaceDesign(designs[slot]);
            status = "";
            confirm = -1;
        })
            .withAvailable(designs[slot] != null));
        // #tr gtneverreset.projector.gui.read_design
        // # Scan targeted controller
        // # zh_CN 扫描准星所指控制器
        rows.add(
            Row.item(null, tr("read_design"), "", false, () -> start(gui))
                .withKey("survey_start"));
        if (!status.isEmpty()) rows.add(Row.header(status));
        return rows;
    }

    private Path file(int i) {
        return Minecraft.getMinecraft().mcDataDir.toPath()
            .resolve("config/GTNeverReset/blueprints/" + (i + 1) + ".dat");
    }

    private boolean confirming() {
        return confirm == slot && Minecraft.getSystemTime() < confirmUntil;
    }

    private static ProjectorPlan portable(ProjectorPlan original) {
        ProjectorPlan result = original.copy();
        result.state = ProjectorPlan.State.IDLE;
        result.dimension = result.x = result.y = result.z = 0;
        return result;
    }

    private String type(ProjectorPlan design) {
        var prototype = ProjectorMachines.prototype(design.machine);
        if (prototype != null) return prototype.getClass()
            .getName();
        var ritual = ProjectorMachines.ritual(design.machine);
        if (ritual != null) return ritual.identifier();
        return ProjectorPlan.blockKey(ProjectorMachines.stackOf(design.machine));
    }

    private void save(ProjectorPlan current) {
        Path target = file(slot);
        if (Files.exists(target) && !confirming()) {
            confirm = slot;
            confirmUntil = Minecraft.getSystemTime() + 3000;
            return;
        }
        confirm = -1;
        try {
            ProjectorPlan design = portable(current);
            NBTTagCompound tag = design.writeToNBT();
            tag.setString("ControllerType", type(design));
            Files.createDirectories(target.getParent());
            Path temp = Files.createTempFile(target.getParent(), "blueprint-", ".tmp");
            try {
                try (var out = Files.newOutputStream(temp)) {
                    CompressedStreamTools.writeCompressed(tag, out);
                }
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temp);
            }
            designs[slot] = design;
            // #tr gtneverreset.projector.gui.saved_design
            // # Saved in slot %s
            // # zh_CN 已保存到第 %s 槽
            status = tr("saved_design", slot + 1);
        } catch (IOException | RuntimeException ex) {
            error(ex);
        }
    }

    private void error(Exception ex) {
        GTNeverReset.LOG.warn("could not access local blueprint", ex);
        // #tr gtneverreset.projector.gui.plan_error
        // # Blueprint unavailable
        // # zh_CN 蓝图不可用
        status = tr("plan_error");
    }

    private void start(ProjectorGui gui) {
        Minecraft mc = Minecraft.getMinecraft();
        var hit = ProjectorClient.trace(mc.theWorld, mc.thePlayer);
        confirm = -1;
        status = "";
        survey = null;
        if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            status = tr("scan_failed");
            return;
        }
        survey = new ProjectorSurvey(mc.theWorld, hit.blockX, hit.blockY, hit.blockZ, gui.working);
    }

    void cancelSurvey() {
        survey = null;
    }

    void tick() {
        if (survey == null) return;
        survey.tick(Minecraft.getMinecraft().theWorld);
        switch (survey.status()) {
            case INVALID_CONTROLLER -> {
                // #tr gtneverreset.projector.gui.scan_failed
                // # Aim at a loaded controller
                // # zh_CN 请对准已加载的多方块控制器
                status = tr("scan_failed");
                cancelSurvey();
            }
            case FAILED, TOO_LARGE -> {
                // #tr gtneverreset.projector.gui.scan_invalid
                // # Check machine and size
                // # zh_CN 无法扫描，请检查机型和尺寸
                status = tr("scan_invalid");
                cancelSurvey();
            }
            default -> {}
        }
    }

    private List<Row> report(ProjectorGui gui, ProjectorSurvey result) {
        List<Row> rows = new ArrayList<>();
        ItemStack machine = ProjectorMachines.stackOf(result.machine());
        // #tr gtneverreset.projector.gui.scan_report
        // # Survey · %s
        // # zh_CN 扫描报告 · %s
        rows.add(Row.header(tr("scan_report", machine == null ? "" : ProjectorChannels.name(machine))));
        if (result.status() == ProjectorSurvey.Status.REVIEW) {
            // #tr gtneverreset.projector.gui.scan_counts
            // # %s hatches · %s edits
            // # zh_CN %s 个仓室 · %s 处选配
            // #tr gtneverreset.projector.gui.scan_unread
            // # %s unknown
            // # zh_CN 未识别 %s 格
            // #tr gtneverreset.projector.gui.scan_mixed
            // # Review tiers
            // # zh_CN 等级待确认
            // #tr gtneverreset.projector.gui.scan_complete
            // # Identified
            // # zh_CN 全部识别
            boolean complete = result.unresolved() == 0 && result.ready();
            String summary = result.unresolved() > 0 ? tr("scan_unread", result.unresolved())
                : tr(complete ? "scan_complete" : "scan_mixed");
            rows.add(
                Row.item(null, tr("scan_counts", result.hatches(), result.choices()), summary, false, null)
                    .withDetailColor(complete ? IconRowList.GOOD : IconRowList.BAD));
            if (result.unknown()
                .count() > 0) rows.add(unreadRow(result.unknown()));
            boolean unsupported = false;
            for (var channel : result.channels()) {
                appendChannel(rows, result, channel);
                unsupported |= channel.levels()
                    .isEmpty();
            }
            // #tr gtneverreset.projector.gui.scan_unsupported
            // # No common tier. Check the design.
            // # zh_CN 没有通用等级，请检查结构
            String action = unsupported ? "scan_unsupported" : result.ready() ? "scan_apply" : "scan_choose";
            // #tr gtneverreset.projector.gui.scan_apply
            // # Use as new design
            // # zh_CN 采用扫描结果
            // #tr gtneverreset.projector.gui.scan_choose
            // # Select unresolved tiers above
            // # zh_CN 请点选待确认的等级
            rows.add(
                Row.item(null, tr(action), "", false, () -> apply(gui, result))
                    .withKey("survey_apply")
                    .withAvailable(result.ready()));
            // #tr gtneverreset.projector.gui.scan_repeat
            // # Scan again
            // # zh_CN 重新扫描
            rows.add(
                Row.item(null, tr("scan_repeat"), "", false, () -> start(gui))
                    .withKey("survey_rescan"));
        } else {
            // #tr gtneverreset.projector.gui.scan_progress
            // # Inspecting blocks
            // # zh_CN 正在核对现场方块
            rows.add(
                Row.item(
                    null,
                    tr("scan_progress"),
                    result.total() == 0 ? "…" : result.scanned() + "/" + result.total(),
                    false,
                    null));
        }
        // #tr gtneverreset.projector.gui.scan_cancel
        // # Keep current design
        // # zh_CN 放弃扫描，保留当前方案
        rows.add(
            Row.item(null, tr("scan_cancel"), "", false, this::cancelSurvey)
                .withKey("survey_cancel"));
        return rows;
    }

    private static String channelName(String key) {
        if (GTStructureChannels.HEATING_COIL.get()
            .equals(key)) return StatCollector.translateToLocal(TieredPart.COIL.langKey);
        if (GTStructureChannels.BOROGLASS.get()
            .equals(key)) return StatCollector.translateToLocal(TieredPart.GLASS.langKey);
        if (GTStructureChannels.TIER_MACHINE_CASING.get()
            .equals(key)) return StatCollector.translateToLocal(TieredPart.CASING.langKey);
        return ProjectorChannels.title(key);
    }

    private void appendChannel(List<Row> rows, ProjectorSurvey result, ProjectorSurvey.Channel channel) {
        // #tr gtneverreset.projector.gui.scan_review
        // # Pick a tier
        // # zh_CN 待确认
        String label = channel.selected() == 0 ? tr("scan_review") : "T" + channel.selected();
        // #tr gtneverreset.projector.gui.scan_example
        // # Sample XYZ
        // # zh_CN 示例坐标
        rows.add(Row.item(null, channelName(channel.key()) + " · " + label, tr("scan_example"), false, null));
        if (channel.missing()
            .count() > 0) rows.add(unreadRow(channel.missing()));
        List<Row> alternatives = new ArrayList<>();
        for (var entry : channel.observed()
            .entrySet()) {
            int tier = entry.getKey();
            var sample = entry.getValue();
            rows.add(
                tierRow(result, channel, tier, position(sample), sample.count()).withAvailable(
                    channel.levels()
                        .contains(tier)));
        }
        for (int level : channel.levels()) {
            if (!channel.observed()
                .containsKey(level)) alternatives.add(tierRow(result, channel, level, "", 0));
        }
        if (alternatives.isEmpty()) return;
        // #tr gtneverreset.projector.gui.scan_other
        // # Other supported tiers
        // # zh_CN 其他可用等级
        rows.add(
            Row.dropdown(null, tr("scan_other"), "", false, alternatives)
                .withKey("other_" + channel.key()));
    }

    private Row tierRow(ProjectorSurvey result, ProjectorSurvey.Channel channel, int tier, String coordinate,
        int count) {
        String title = count > 0 ? "T" + tier + "  × " + count : "T" + tier;
        return Row
            .item(
                channel.icon(tier),
                title,
                coordinate,
                tier == channel.selected(),
                () -> { if (survey == result) result.select(channel.key(), tier); })
            .withKey("survey_level_" + channel.key() + "_" + tier);
    }

    private Row unreadRow(ProjectorSurvey.Sample sample) {
        return Row.colored(null, tr("scan_unread", sample.count()), position(sample), IconRowList.BAD);
    }

    private String position(ProjectorSurvey.Sample sample) {
        return sample.x() + ", " + sample.y() + ", " + sample.z();
    }

    private void apply(ProjectorGui gui, ProjectorSurvey result) {
        if (survey != result || !result.ready()) return;
        ProjectorPlan design = result.finish();
        if (design == null) return;
        gui.replaceDesign(design);
        // #tr gtneverreset.projector.gui.scan_done
        // # Applied · check dimensions
        // # zh_CN 已载入，请复核尺寸
        // #tr gtneverreset.projector.gui.scan_partial
        // # Applied · check unknown blocks
        // # zh_CN 已载入，请复核未识别位置
        status = tr(result.unresolved() == 0 ? "scan_done" : "scan_partial");
        cancelSurvey();
    }
}
