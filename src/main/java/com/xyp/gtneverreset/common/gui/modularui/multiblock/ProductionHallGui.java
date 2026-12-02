package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import java.util.Locale;

import com.xyp.gtneverreset.common.gui.modularui.BTSGuiKit;
import com.xyp.gtneverreset.common.gui.modularui.BTSGuiKit.Badge;
import com.xyp.gtneverreset.common.gui.modularui.BTSRows;
import com.xyp.gtneverreset.common.gui.modularui.BTSText;
import com.xyp.gtneverreset.common.machine.multiMachineBase.MTEProductionHallBase;

public class ProductionHallGui extends BTSControllerGui<MTEProductionHallBase<?>> {

    public ProductionHallGui(MTEProductionHallBase<?> multiblock) {
        super(multiblock, true, null);
    }

    @Override
    protected Badge badgeCode() {
        return recipeBadge();
    }

    @Override
    protected String subject() {
        return multiblock.mMachine ? BTSText.lit("x" + Math.max(1, multiblock.getTrueParallel())) : "";
    }

    @Override
    protected String rightChip() {
        return "";
    }

    @Override
    protected int statusPoolSize() {
        return 4;
    }

    @Override
    protected void addStatusRows(BTSRows.Builder rows) {
        if (!multiblock.mMachine) return;
        rows.stat(
            BTSText.lang("gtneverreset.beyond_the_stars.gui.kit.parallel"),
            BTSText.lit(String.format(Locale.ROOT, "§e%,d", Math.max(1, multiblock.getTrueParallel()))),
            // #tr gtneverreset.beyond_the_stars.gui.hall.parallel.tip
            // # Recipes run this many in parallel; the Power Panel's limit applies when its max box is unticked.
            // # zh_CN 同时运行的配方数。取消勾选功率面板的最大值选项后，将使用面板设定的上限。
            BTSText.lang("gtneverreset.beyond_the_stars.gui.hall.parallel.tip"));
        String source = multiblock.parallelSource(multiblock.getParallelDetail());
        if (!source.isEmpty()) {
            rows.note(BTSRows.ICON_NONE, BTSGuiKit.DIM, BTSText.cat(BTSText.lit("("), source, BTSText.lit(")")));
        }
    }

    @Override
    protected void addInfoRows(BTSRows.Builder rows) {
        // @formatter:off
        // #tr gtneverreset.beyond_the_stars.gui.hall.info.parallel
        // # {\\YELLOW}PARALLEL {\\GRAY}The hall runs its recipes in parallel. The line beneath the number shows what sets it, such as shell tier or Cascade Hall stage banks. The Power Panel can cap it lower.
        // # zh_CN {\\YELLOW}并行 {\\GRAY}厂房可同时运行多个配方。数字下方注明并行数的来源，例如外壳等级或离心级联厂的级联段数。功率面板可进一步限制并行数。
        rows.para(BTSText.lang("gtneverreset.beyond_the_stars.gui.hall.info.parallel"), BTSGuiKit.VALUE);
        // #tr gtneverreset.beyond_the_stars.gui.hall.info.run
        // # {\\YELLOW}RUN {\\GRAY}Progress, outputs and the recipe check sit at the top. Void protection, input separation and batch mode are on the buttons below.
        // # zh_CN {\\YELLOW}运行 {\\GRAY}上方显示进度、产出及配方检查结果。下方按钮用于设置防溢出、输入分离和批处理。
        rows.para(BTSText.lang("gtneverreset.beyond_the_stars.gui.hall.info.run"), BTSGuiKit.VALUE);
        // #tr gtneverreset.beyond_the_stars.gui.hall.info.auto
        // # {\\YELLOW}AUTOMATE {\\GRAY}Standard GT buses and hatches, including ME input and output buses and hatches, are supported.
        // # zh_CN {\\YELLOW}自动化 {\\GRAY}支持格雷科技标准总线和仓室，包括 ME 输入与输出总线和仓室。
        rows.para(BTSText.lang("gtneverreset.beyond_the_stars.gui.hall.info.auto"), BTSGuiKit.VALUE);
        // @formatter:on
    }
}
