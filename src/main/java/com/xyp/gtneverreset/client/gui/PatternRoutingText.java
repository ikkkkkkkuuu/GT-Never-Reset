package com.xyp.gtneverreset.client.gui;

import net.minecraft.client.resources.I18n;

final class PatternRoutingText {

    private PatternRoutingText() {}

    static String translate(String key, Object... args) {
        return switch (key) {
            // #tr gtnr.terminal.routing.panel.button.extract
            // # Extract
            // # zh_CN 取出
            case "patternrouter.button.extract" -> I18n.format("gtnr.terminal.routing.panel.button.extract", args);
            // #tr gtnr.terminal.routing.panel.button.replace
            // # Replace
            // # zh_CN 替换
            case "patternrouter.button.replace" -> I18n.format("gtnr.terminal.routing.panel.button.replace", args);
            // #tr gtnr.terminal.routing.panel.button.undo
            // # Undo
            // # zh_CN 撤销
            case "patternrouter.button.undo" -> I18n.format("gtnr.terminal.routing.panel.button.undo", args);
            // #tr gtnr.terminal.routing.panel.replace.ask
            // # Replace the pattern in %1$s, slot %2$s? The old pattern will go to your inventory.
            // # zh_CN 替换 %1$s 第 %2$s 格的样板？旧样板将放入背包。
            case "patternrouter.replace.ask" -> I18n.format("gtnr.terminal.routing.panel.replace.ask", args);
            // #tr gtnr.terminal.routing.panel.tip.replace
            // # Replace the pattern in slot %s and keep the old one.
            // # zh_CN 在第 %s 格原位替换，旧样板放入背包。
            case "patternrouter.tip.replace" -> I18n.format("gtnr.terminal.routing.panel.tip.replace", args);
            // #tr gtnr.terminal.routing.panel.tip.undo
            // # Undo the last upload within 30 seconds and take back the new pattern.
            // # zh_CN 30 秒内撤销上次上传，新样板退回背包。
            case "patternrouter.tip.undo" -> I18n.format("gtnr.terminal.routing.panel.tip.undo", args);
            // #tr gtnr.terminal.routing.panel.tip.undo_old
            // # Keep the replaced pattern in its inventory slot. Other removals and capacity cards are unchanged.
            // # zh_CN 请保留旧样板在背包原位。其他已取出的样板及扩容卡不受影响。
            case "patternrouter.tip.undo_old" -> I18n.format("gtnr.terminal.routing.panel.tip.undo_old", args);
            // #tr gtnr.terminal.routing.panel.result.replaced
            // # Replaced the pattern in %s. The old pattern is in your inventory.
            // # zh_CN 已替换 %s 的样板，旧样板已放入背包。
            case "patternrouter.result.replaced" -> I18n.format("gtnr.terminal.routing.panel.result.replaced", args);
            // #tr gtnr.terminal.routing.panel.result.undone
            // # Upload undone. Pattern returned to inventory.
            // # zh_CN 已撤销上传，样板已退回背包。
            case "patternrouter.result.undone" -> I18n.format("gtnr.terminal.routing.panel.result.undone", args);
            // #tr gtnr.terminal.routing.panel.result.undo_failed
            // # Unable to undo. The slot, network or permissions changed, or the undo expired.
            // # zh_CN 撤销失败，槽位、网络或权限已变化，或已超过撤销时限。
            case "patternrouter.result.undo_failed" -> I18n
                .format("gtnr.terminal.routing.panel.result.undo_failed", args);
            // #tr gtnr.terminal.routing.panel.conflict.more
            // # %1$s–%2$s/%3$s (scroll)
            // # zh_CN %1$s–%2$s/%3$s（滚轮翻页）
            case "patternrouter.conflict.more" -> I18n.format("gtnr.terminal.routing.panel.conflict.more", args);
            // #tr gtnr.terminal.routing.panel.conflict.title
            // # ⚠ A pattern for this result already exists: %s
            // # zh_CN ⚠ 已存在该产物的样板：%s
            case "patternrouter.conflict.title" -> I18n.format("gtnr.terminal.routing.panel.conflict.title", args);
            // #tr gtnr.terminal.routing.panel.conflict.title.short
            // # ⚠ Already exists: %s
            // # zh_CN ⚠ 已存在：%s
            case "patternrouter.conflict.title.short" -> I18n
                .format("gtnr.terminal.routing.panel.conflict.title.short", args);
            // #tr gtnr.terminal.routing.panel.conflict.duplicate
            // # Duplicate pattern
            // # zh_CN 重复样板
            case "patternrouter.conflict.duplicate" -> I18n
                .format("gtnr.terminal.routing.panel.conflict.duplicate", args);
            // #tr gtnr.terminal.routing.panel.conflict.alternative
            // # Different recipe, same output
            // # zh_CN 同产物的其他配方
            case "patternrouter.conflict.alternative" -> I18n
                .format("gtnr.terminal.routing.panel.conflict.alternative", args);
            // #tr gtnr.terminal.routing.panel.dupes.ask
            // # Move the %s listed duplicate patterns to your inventory after uploading?
            // # zh_CN 上传后取回列表中的%s个重复样板？
            case "patternrouter.dupes.ask" -> I18n.format("gtnr.terminal.routing.panel.dupes.ask", args);
            // #tr gtnr.terminal.routing.panel.dupes.hint
            // # No: keep the patterns. Esc: cancel.
            // # zh_CN 否：保留样板。Esc：取消。
            case "patternrouter.dupes.hint" -> I18n.format("gtnr.terminal.routing.panel.dupes.hint", args);
            // #tr gtnr.terminal.routing.panel.dupes.no
            // # No
            // # zh_CN 否
            case "patternrouter.dupes.no" -> I18n.format("gtnr.terminal.routing.panel.dupes.no", args);
            // #tr gtnr.terminal.routing.panel.dupes.yes
            // # Yes
            // # zh_CN 是
            case "patternrouter.dupes.yes" -> I18n.format("gtnr.terminal.routing.panel.dupes.yes", args);
            // #tr gtnr.terminal.routing.panel.note.allfull
            // # Every fitting interface is full: press ■ in the title to see them.
            // # zh_CN 所有适用的接口都已满：点击标题中的 ■ 以显示。
            case "patternrouter.note.allfull" -> I18n.format("gtnr.terminal.routing.panel.note.allfull", args);
            // #tr gtnr.terminal.routing.panel.note.empty
            // # No matching interfaces.
            // # zh_CN 没有适用的接口。
            case "patternrouter.note.empty" -> I18n.format("gtnr.terminal.routing.panel.note.empty", args);
            // #tr gtnr.terminal.routing.panel.note.nomatch
            // # No interface matches the search.
            // # zh_CN 没有符合搜索的接口。
            case "patternrouter.note.nomatch" -> I18n.format("gtnr.terminal.routing.panel.note.nomatch", args);
            // #tr gtnr.terminal.routing.panel.note.nopattern
            // # Encode a pattern and matching machines will show up here.
            // # zh_CN 编码一个样板后，这里会显示适用的机器。
            case "patternrouter.note.nopattern" -> I18n.format("gtnr.terminal.routing.panel.note.nopattern", args);
            // #tr gtnr.terminal.routing.panel.note.noreply
            // # No server reply. Pattern routing may be disabled or the mod version may not match.
            // # zh_CN 服务器没有响应。服务端可能未启用样板路由功能，或模组版本不匹配。
            case "patternrouter.note.noreply" -> I18n.format("gtnr.terminal.routing.panel.note.noreply", args);
            // #tr gtnr.terminal.routing.panel.note.unformed
            // # No network machine can run this recipe. Check the structure of unattached hatches.
            // # zh_CN 网络中没有能执行此配方的机器。部分仓室不属于已成型的多方块结构，请检查结构。
            case "patternrouter.note.unformed" -> I18n.format("gtnr.terminal.routing.panel.note.unformed", args);
            // #tr gtnr.terminal.routing.panel.note.waiting
            // # Looking for machines…
            // # zh_CN 正在查找机器…
            case "patternrouter.note.waiting" -> I18n.format("gtnr.terminal.routing.panel.note.waiting", args);
            // #tr gtnr.terminal.routing.panel.result.extracted
            // # Old pattern moved to inventory: %s
            // # zh_CN 旧样板已放入背包：%s
            case "patternrouter.result.extracted" -> I18n.format("gtnr.terminal.routing.panel.result.extracted", args);
            // #tr gtnr.terminal.routing.panel.result.gone
            // # List is outdated, refreshing
            // # zh_CN 列表已过期，正在刷新
            case "patternrouter.result.gone" -> I18n.format("gtnr.terminal.routing.panel.result.gone", args);
            // #tr gtnr.terminal.routing.panel.result.invfull
            // # Could not fully retrieve the pattern. Check the slot and your inventory space.
            // # zh_CN 未能完整取回样板，请检查接口槽位和背包空间。
            case "patternrouter.result.invfull" -> I18n.format("gtnr.terminal.routing.panel.result.invfull", args);
            // #tr gtnr.terminal.routing.panel.result.ok
            // # Uploaded: %s
            // # zh_CN 已上传：%s
            case "patternrouter.result.ok" -> I18n.format("gtnr.terminal.routing.panel.result.ok", args);
            // #tr gtnr.terminal.routing.panel.result.partial
            // # Uploaded to %s. Some duplicates could not be extracted.
            // # zh_CN 已上传到 %s，部分重复样板未能取回。
            case "patternrouter.result.partial" -> I18n.format("gtnr.terminal.routing.panel.result.partial", args);
            // #tr gtnr.terminal.routing.panel.search.hint
            // # Search…
            // # zh_CN 搜索…
            case "patternrouter.search.hint" -> I18n.format("gtnr.terminal.routing.panel.search.hint", args);
            // #tr gtnr.terminal.routing.panel.status.busy
            // # Waiting for the last action to finish…
            // # zh_CN 正在等待上一次操作完成…
            case "patternrouter.status.busy" -> I18n.format("gtnr.terminal.routing.panel.status.busy", args);
            // #tr gtnr.terminal.routing.panel.status.extracting
            // # Extracting…
            // # zh_CN 正在取出…
            case "patternrouter.status.extracting" -> I18n
                .format("gtnr.terminal.routing.panel.status.extracting", args);
            // #tr gtnr.terminal.routing.panel.status.uploading
            // # Uploading…
            // # zh_CN 正在上传…
            case "patternrouter.status.uploading" -> I18n.format("gtnr.terminal.routing.panel.status.uploading", args);
            // #tr gtnr.terminal.routing.panel.tip.click
            // # Click to put the pattern here
            // # zh_CN 点击将样板放到这里
            case "patternrouter.tip.click" -> I18n.format("gtnr.terminal.routing.panel.tip.click", args);
            // #tr gtnr.terminal.routing.panel.tip.extract
            // # Take the old pattern out of this machine into your inventory
            // # zh_CN 将旧样板从这台机器取到你的背包
            case "patternrouter.tip.extract" -> I18n.format("gtnr.terminal.routing.panel.tip.extract", args);
            // #tr gtnr.terminal.routing.panel.tip.hidefull.off
            // # Hide full interfaces (all capacity cards in)
            // # zh_CN 隐藏已满的接口（扩容卡已装满）
            case "patternrouter.tip.hidefull.off" -> I18n.format("gtnr.terminal.routing.panel.tip.hidefull.off", args);
            // #tr gtnr.terminal.routing.panel.tip.hidefull.on
            // # Show full interfaces again
            // # zh_CN 重新显示已满的接口
            case "patternrouter.tip.hidefull.on" -> I18n.format("gtnr.terminal.routing.panel.tip.hidefull.on", args);
            // #tr gtnr.terminal.routing.panel.tip.highlight
            // # Shift+click: highlight in the world
            // # zh_CN Shift+点击：在世界中高亮显示
            case "patternrouter.tip.highlight" -> I18n.format("gtnr.terminal.routing.panel.tip.highlight", args);
            // #tr gtnr.terminal.routing.panel.tip.highlight.conflict
            // # Click: highlight where the old pattern is
            // # zh_CN 点击：高亮显示旧样板所在位置
            case "patternrouter.tip.highlight.conflict" -> I18n
                .format("gtnr.terminal.routing.panel.tip.highlight.conflict", args);
            // #tr gtnr.terminal.routing.panel.tip.side.left
            // # Snap the panel to the left (or drag it by the title)
            // # zh_CN 将面板贴靠到左侧（或拖动标题移动）
            case "patternrouter.tip.side.left" -> I18n.format("gtnr.terminal.routing.panel.tip.side.left", args);
            // #tr gtnr.terminal.routing.panel.tip.side.right
            // # Snap the panel to the right (or drag it by the title)
            // # zh_CN 将面板贴靠到右侧（或拖动标题移动）
            case "patternrouter.tip.side.right" -> I18n.format("gtnr.terminal.routing.panel.tip.side.right", args);
            // #tr gtnr.terminal.routing.panel.title
            // # Upload pattern to
            // # zh_CN 上传样板到
            case "patternrouter.title" -> I18n.format("gtnr.terminal.routing.panel.title", args);
            // #tr gtnr.terminal.routing.panel.title.short
            // # Upload to
            // # zh_CN 上传到
            case "patternrouter.title.short" -> I18n.format("gtnr.terminal.routing.panel.title.short", args);
            default -> I18n.format(key, args);
        };
    }
}
