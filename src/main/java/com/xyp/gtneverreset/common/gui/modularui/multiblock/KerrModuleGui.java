package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import com.xyp.gtneverreset.common.gui.modularui.BTSChecklist;
import com.xyp.gtneverreset.common.gui.modularui.BTSFormat;
import com.xyp.gtneverreset.common.gui.modularui.BTSGuiKit;
import com.xyp.gtneverreset.common.gui.modularui.BTSGuiKit.Badge;
import com.xyp.gtneverreset.common.gui.modularui.BTSRows;
import com.xyp.gtneverreset.common.gui.modularui.BTSText;
import com.xyp.gtneverreset.common.machine.kerr.KerrSlot;
import com.xyp.gtneverreset.common.machine.multiMachineBase.KerrModuleBase;

/**
 * A Kerr module's screen on the controller GUI kit (controller-gui-spec.md §5.3). It is a recipe machine: GT's rows
 * (progress, outputs, EU, the recipe result) and GT's gap-row buttons (void excess, input separation, batch mode, the
 * power panel) stay. The family header says the link: RUNNING / IDLE while linked to a KEE with an open hole, PAUSED
 * while the hole is closed, NOT LINKED otherwise (NOT FORMED first, while the arc itself is not formed); the right
 * chip is the hole's parallel. Under GT's rows a linked module shows the hole bonus (parallel and speed), the KEE's
 * cell and the hole; an unlinked or paused one shows what it runs again on, every link condition met or not. The
 * compressor's DENSITY gate is a note. What the module runs and how the hole sets its bonus are on the <b>i</b> page.
 * Every row is decided on the server ({@link BTSRows}); the link is the module's own server state.
 */
public class KerrModuleGui extends BTSControllerGui<KerrModuleBase<?>> {

    // @formatter:off
    // #tr GT5U.gui.text.recipe_result.gtneverreset.beyond_the_stars.kerr.module.holeclosed
    // # Hole closed: paused until the Kerr Ergosphere Engine's hole opens
    // #tr GT5U.gui.text.recipe_result.gtneverreset.beyond_the_stars.kerr.module.keenotformed
    // # The Kerr Ergosphere Engine is not formed
    // #tr GT5U.gui.text.recipe_result.gtneverreset.beyond_the_stars.kerr.module.keenotloaded
    // # The Kerr Ergosphere Engine's chunk is not loaded
    // #tr GT5U.gui.text.recipe_result.gtneverreset.beyond_the_stars.kerr.module.wrongfacing
    // # The KEE there faces another way: this is not one of its arcs
    // #tr GT5U.gui.text.recipe_result.gtneverreset.beyond_the_stars.kerr.module.nokee
    // # No Kerr Ergosphere Engine at this arc's slot
    // #tr GT5U.gui.text.recipe_result.gtneverreset.beyond_the_stars.kerr.module.density
    // # Kerr Densification needs Kerr T2 and a hole of at least 128 SM
    // #tr GT5U.gui.text.recipe_result.gtneverreset.beyond_the_stars.kerr.module.density256
    // # This Kerr Densification recipe needs a hole of at least 256 SM
    // #tr GT5U.gui.text.recipe_result.gtneverreset.beyond_the_stars.kerr.module.quasarlink
    // # Superdense refining needs a quasar link on the KEE at sigma 1 or more (a GRB Receptor Port in a utility socket)
    // #tr gtneverreset.beyond_the_stars.gui.module.linked
    // # Linked
    // # zh_CN 已连接
    // #tr gtneverreset.beyond_the_stars.gui.module.holeclosed
    // # Hole closed
    // #tr gtneverreset.beyond_the_stars.gui.module.notlinked
    // # Not linked
    // # zh_CN 未连接
    // #tr gtneverreset.beyond_the_stars.gui.module.notformed
    // # Not formed: its hologram builds the arc at KEE marker %s
    // #tr gtneverreset.beyond_the_stars.gui.module.notformed.tip
    // # Use the Hologram Projector on this controller; the structure check shows what is missing.
    // #tr gtneverreset.beyond_the_stars.gui.module.bonus
    // # Hole bonus
    // # zh_CN 模块加成
    // #tr gtneverreset.beyond_the_stars.gui.module.bonus.tip
    // # Fixed when a recipe starts: parallel 8 x voltage tier x floor(sqrt(M)), speed x(3200/M)/50, from 1 to 4.
    // #tr gtneverreset.beyond_the_stars.gui.module.speed
    // # Speed
    // # zh_CN 速度
    // #tr gtneverreset.beyond_the_stars.gui.module.kee
    // # KEE
    // # zh_CN 克尔能层引擎
    // #tr gtneverreset.beyond_the_stars.gui.module.kee.tip
    // # The Kerr Ergosphere Engine controller this arc belongs to.
    // #tr gtneverreset.beyond_the_stars.gui.module.hole
    // # Hole
    // # zh_CN 黑洞
    // #tr gtneverreset.beyond_the_stars.gui.module.sec
    // # Runs again when
    // #tr gtneverreset.beyond_the_stars.gui.module.chk.found
    // # KEE found
    // #tr gtneverreset.beyond_the_stars.gui.module.chk.found.none
    // # none here
    // #tr gtneverreset.beyond_the_stars.gui.module.chk.found.facing
    // # faces away
    // #tr gtneverreset.beyond_the_stars.gui.module.chk.found.tip
    // # Kerr Ergosphere Engine controller at %s
    // #tr gtneverreset.beyond_the_stars.gui.module.chk.loaded
    // # KEE formed and loaded
    // #tr gtneverreset.beyond_the_stars.gui.module.chk.notloaded
    // # not loaded
    // #tr gtneverreset.beyond_the_stars.gui.module.chk.open
    // # Hole open
    // #tr gtneverreset.beyond_the_stars.gui.module.chk.open.tip
    // # A Black Hole Seed in one of the KEE's bolt buses, then Open in its Hole control panel.
    // #tr gtneverreset.beyond_the_stars.gui.module.paused
    // # Paused until the KEE hole opens
    // #tr gtneverreset.beyond_the_stars.gui.module.kept
    // # The recipe in progress is kept
    // #tr gtneverreset.beyond_the_stars.gui.module.info.maps.compressor
    // # §eRUNS §7GT's Compressor and Neutronium Compressor recipes (the Black Hole Compressor's) and Kerr Densification (Kerr T2 and a hole of at least 128 SM). No modes: the inputs pick the recipe.
    // #tr gtneverreset.beyond_the_stars.gui.module.info.maps.extractor
    // # §eRUNS §7GT's Extractor recipes (items only).
    // #tr gtneverreset.beyond_the_stars.gui.module.info.link
    // # §eLINK §7Runs only while linked to a formed Kerr Ergosphere Engine with an OPEN hole. When the hole closes it pauses and keeps its recipe; it resumes when the hole reopens.
    // #tr gtneverreset.beyond_the_stars.gui.module.info.bonus
    // # §eBONUS §7The hole sets the bonus, fixed when a recipe starts: parallel 8 x voltage tier (this module's energy) x floor(sqrt(M)), speed x(3200/M)/50, from 1 to 4. A bigger hole gives more parallels, a smaller one more speed. The module costs the hole nothing.
    // #tr gtneverreset.beyond_the_stars.gui.module.info.place
    // # §ePLACE §7This controller goes where the KEE's hologram shows marker %s, facing out of the cage. Its own hologram builds the arc.
    // @formatter:on
    private static final String M = "gtneverreset.beyond_the_stars.gui.module.";

    public KerrModuleGui(KerrModuleBase<?> multiblock) {
        super(multiblock, true, null);
    }

    // =============================================================================== the header

    /** §5.3 badge table (NOT FORMED first, as every family machine). */
    @Override
    protected Badge badgeCode() {
        if (!multiblock.mMachine) return Badge.NOT_FORMED;
        switch (multiblock.getLink()) {
            case LINKED:
                return multiblock.getBaseMetaTileEntity()
                    .isActive() ? Badge.RUNNING : Badge.IDLE;
            case HOLE_CLOSED:
                return Badge.PAUSED;
            default:
                return Badge.NOT_LINKED;
        }
    }

    @Override
    protected String subject() {
        switch (multiblock.getLink()) {
            case LINKED:
                return BTSText.lang(M + "linked");
            case HOLE_CLOSED:
                return BTSText.lang(M + "holeclosed");
            default:
                return BTSText.lang(M + "notlinked");
        }
    }

    @Override
    protected String rightChip() {
        return multiblock.getLink() == KerrModuleBase.Link.LINKED ? BTSText.lit("x" + multiblock.bonusParallel()) : "";
    }

    // ============================================================================= status rows

    @Override
    protected int statusPoolSize() {
        return 12;
    }

    @Override
    protected void addStatusRows(BTSRows.Builder rows) {
        final KerrModuleBase.Link link = multiblock.getLink();
        if (!multiblock.mMachine) {
            rows.note(
                BTSRows.ICON_BAD,
                BTSGuiKit.BAD,
                BTSText.lang(M + "notformed", multiblock.slot().hintDots),
                BTSText.lang(M + "notformed.tip"));
        }
        if (link == KerrModuleBase.Link.LINKED) {
            linkedRows(rows);
        } else {
            pausedRows(rows, link);
        }
        gateRow(rows);
    }

    private void linkedRows(BTSRows.Builder rows) {
        rows.section(BTSText.lang(M + "bonus"), "");
        rows.stat2(
            BTSText.lang("gtneverreset.beyond_the_stars.gui.kit.parallel"),
            BTSText.lit("§b" + multiblock.bonusParallel()),
            BTSText.lang(M + "speed"),
            BTSText.lit("§bx" + BTSFormat.f2(multiblock.bonusSpeed())),
            BTSText.lang(M + "bonus.tip"));
        rows.stat(BTSText.lang(M + "kee"), BTSText.lit(multiblock.keePosText()), BTSText.lang(M + "kee.tip"));
        rows.stat(
            BTSText.lang(M + "hole"),
            BTSText.cat(
                BTSText.lit("§a"),
                BTSText.lang("gtneverreset.beyond_the_stars.gui.badge.open"),
                BTSText.lit(" " + BTSFormat.fmt1(multiblock.linkedMass()) + " SM")));
    }

    /** §5.3 otherwise: the link conditions, each met or not, read from the module's last link check. */
    private void pausedRows(BTSRows.Builder rows, KerrModuleBase.Link link) {
        rows.section(BTSText.lang(M + "sec"), "");
        final String why = BTSText
            .lang("GT5U.gui.text.recipe_result.gtneverreset.beyond_the_stars.kerr.module." + link.key);
        final String pos = multiblock.keePosText();
        final boolean found = link != KerrModuleBase.Link.NO_KEE && link != KerrModuleBase.Link.WRONG_FACING;
        final BTSChecklist c = new BTSChecklist();
        c.add(
            found,
            BTSText.lang(M + "chk.found"),
            found ? BTSText.lit(pos)
                : BTSText
                    .lang(link == KerrModuleBase.Link.WRONG_FACING ? M + "chk.found.facing" : M + "chk.found.none"),
            -1,
            found ? BTSText.lang(M + "chk.found.tip", pos) : why);
        final boolean ready = link == KerrModuleBase.Link.HOLE_CLOSED;
        c.add(
            ready,
            BTSText.lang(M + "chk.loaded"),
            ready ? ""
                : link == KerrModuleBase.Link.KEE_NOT_FORMED
                    ? BTSText.lang("gtneverreset.beyond_the_stars.gui.badge.notformed")
                    : link == KerrModuleBase.Link.KEE_NOT_LOADED ? BTSText.lang(M + "chk.notloaded") : BTSText.lit("-"),
            -1,
            ready ? "" : why);
        c.add(
            false,
            BTSText.lang(M + "chk.open"),
            ready ? BTSText.cat(BTSText.lit("§c"), BTSText.lang("gtneverreset.beyond_the_stars.gui.badge.closed"))
                : BTSText.lit("-"),
            -1,
            BTSText.lang(M + "chk.open.tip"));
        rows.checks(c);
        rows.note(BTSRows.ICON_NONE, BTSGuiKit.DIM, BTSText.lang(M + "paused"));
        if (multiblock.mMaxProgresstime > 0) rows.note(BTSRows.ICON_NONE, BTSGuiKit.DIM, BTSText.lang(M + "kept"));
    }

    /** The compressor's DENSITY gate (the scanner's line): aqua while open, amber while shut. */
    private void gateRow(BTSRows.Builder rows) {
        final String gate = multiblock.gateLine();
        if (gate.isEmpty()) return;
        rows.note(
            BTSRows.ICON_NONE,
            multiblock.recipeGateOpen() ? BTSGuiKit.AQUA : BTSGuiKit.WARN,
            BTSText.lit(gate.replaceAll("§.", "")),
            BTSText.lang("GT5U.gui.text.recipe_result.gtneverreset.beyond_the_stars.kerr.module.density"));
    }

    // ================================================================================= Info page

    /** What the module runs (the maps line, §5.3), the link, the bonus, where it stands. */
    @Override
    protected void addInfoRows(BTSRows.Builder rows) {
        final KerrSlot slot = multiblock.slot();
        rows.para(BTSText.lang(M + "info.maps." + slot.key), BTSGuiKit.VALUE);
        rows.para(BTSText.lang(M + "info.link"), BTSGuiKit.VALUE);
        rows.para(BTSText.lang(M + "info.bonus"), BTSGuiKit.VALUE);
        rows.para(BTSText.lang(M + "info.place", slot.hintDots), BTSGuiKit.VALUE);
    }

    @Override
    protected boolean shouldDisplayRecipeLock() {
        return false;
    }
}
