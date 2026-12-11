package com.xyp.gtneverreset.utils.enums;

/** AE2 19.2.17 lock order and icons, adapted without changing the five user-visible modes. */
public enum PackagedCraftingLock {

    // #tr gtnr.gui.packaged.lock.none
    // # Dispatch Lock: {\\GRAY}Off{\\RESET} (continuous dispatch)
    // # zh_CN 阻挡/锁定模式：{\\GRAY}关闭{\\RESET}（空闲即连续派单）
    None("gtnr.gui.packaged.lock.none", 160),
    // #tr gtnr.gui.packaged.lock.pulse
    // # Dispatch Lock: {\\GOLD}Redstone Pulse{\\RESET} (wait for a pulse before next batch)
    // # zh_CN 阻挡/锁定模式：{\\GOLD}红石脉冲{\\RESET}（派单后锁定，收到红石脉冲才发下一单）
    Pulse("gtnr.gui.packaged.lock.pulse", 32),
    // #tr gtnr.gui.packaged.lock.high
    // # Dispatch Lock: {\\GOLD}Redstone High{\\RESET} (pause while powered)
    // # zh_CN 阻挡/锁定模式：{\\GOLD}有红石信号时锁定{\\RESET}（收到红石信号就暂停派单）
    High("gtnr.gui.packaged.lock.high", 80),
    // #tr gtnr.gui.packaged.lock.low
    // # Dispatch Lock: {\\GOLD}Redstone Low{\\RESET} (pause without signal)
    // # zh_CN 阻挡/锁定模式：{\\GOLD}无红石信号时锁定{\\RESET}（没有红石信号就暂停派单）
    Low("gtnr.gui.packaged.lock.low", 64),
    // #tr gtnr.gui.packaged.lock.result
    // # Dispatch Lock: {\\GOLD}Until Output Returned{\\RESET} (wait for output to enter ME)
    // # zh_CN 阻挡/锁定模式：{\\GOLD}等待成品返回{\\RESET}（派单后锁定，等成品回到 ME 网络才发下一单）
    Result("gtnr.gui.packaged.lock.result", 112);

    public final String key;
    public final int iconX;

    PackagedCraftingLock(String key, int iconX) {
        this.key = key;
        this.iconX = iconX;
    }

    public static PackagedCraftingLock read(int value) {
        return values()[Math.floorMod(value, values().length)];
    }
}
