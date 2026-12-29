package com.xyp.gtneverreset.client.gui;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.List;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.nbt.NBTException;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.StatCollector;

import com.xyp.gtneverreset.common.me.routing.RoutingItems;

import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;

/** Translates and formats candidate names, captions, reasons and compact row flags. */
final class EntryText {

    private EntryText() {}

    static void localize(PatternRoutingEntry entry) {
        entry.name = resolveName(entry.name, entry.icon);
        entry.providerName = translate(entry.providerName);
        String providerText = EnumChatFormatting.getTextWithoutFormattingCodes(entry.providerName);
        String machineText = EnumChatFormatting.getTextWithoutFormattingCodes(entry.name);
        if (providerText == null || providerText.isBlank() || providerText.equalsIgnoreCase(machineText))
            entry.providerName = "";
        entry.suffix = parseSuffix(entry.suffix);
        if (entry.suffix.isEmpty() && !entry.setupItems.isEmpty()) entry.suffix = setupCaption(entry.setupItems);
        localizeReason(entry);
    }

    private static void localizeReason(PatternRoutingEntry entry) {
        entry.reasonText = "";
        entry.reasonFlag = null;
        String reason = entry.reason == null ? "" : entry.reason;
        try {
            if (reason.startsWith("pr:")) {
                IChatComponent component = IChatComponent.Serializer.func_150699_a(reason.substring(3));
                if (component != null) entry.reasonText = component.getFormattedText();
                if (component instanceof ChatComponentTranslation translation)
                    entry.reasonFlag = shortReason(translation.getKey());
            } else if (reason.startsWith("gt:")) {
                int separator = reason.indexOf('|');
                String id = reason.substring(3, separator < 0 ? reason.length() : separator);
                CheckRecipeResult result = CheckRecipeResultRegistry.getSampleFromRegistry(id)
                    .newInstance();
                if (separator >= 0 && separator + 1 < reason.length())
                    result.readFromNBT(decodeNbt(reason.substring(separator + 1)));
                entry.reasonText = result.getDisplayString();
                entry.reasonFlag = id.contains("heat") ? shortReason("gtnr.terminal.routing.heat")
                    : id.contains("power") || id.contains("voltage") ? shortReason("gtnr.terminal.routing.power")
                        : cannotStartFlag();
            }
        } catch (RuntimeException | IOException | NBTException | LinkageError ignored) {
            // A result identifier from a different GregTech version may be absent on the client.
        }
        if (entry.reasonText.isEmpty() && !reason.isEmpty()) {
            // #tr gtnr.terminal.routing.why.unreadable
            // # The machine won't run it (the server's reason needs a newer GregTech on this client)
            // # zh_CN 机器无法运行此配方（客户端无法读取服务器给出的原因：GregTech 版本不同）
            entry.reasonText = I18n.format("gtnr.terminal.routing.why.unreadable");
            entry.reasonFlag = cannotStartFlag();
        }
        if (entry.reasonText.isEmpty() && entry.has(PatternRoutingEntry.SETUP_CONFLICTS)) {
            if (entry.has(PatternRoutingEntry.NO_FLUIDS)) {
                // #tr gtnr.terminal.routing.why.nofluid
                // # The pattern has fluids, but this provider can't push fluids
                // # zh_CN 样板含有流体，但此接口无法输出流体
                entry.reasonText = I18n.format("gtnr.terminal.routing.why.nofluid");
            } else if (entry.has(PatternRoutingEntry.OTHER_MODE)) {
                // #tr gtnr.terminal.routing.why.othermode.any
                // # The machine is in another mode
                // # zh_CN 机器处于其他模式
                entry.reasonText = I18n.format("gtnr.terminal.routing.why.othermode.any");
            } else {
                // #tr gtnr.terminal.routing.why.othermold
                // # The machine's circuit/mold/lens makes GT start another recipe
                // # zh_CN 机器中的电路/模具/透镜会让 GT 启动另一个配方
                entry.reasonText = I18n.format("gtnr.terminal.routing.why.othermold");
            }
        }
    }

    private static NBTTagCompound decodeNbt(String data) throws IOException, NBTException {
        if (data.startsWith("{")) return (NBTTagCompound) JsonToNBT.func_150315_a(data);
        byte[] bytes = Base64.getDecoder()
            .decode(data);
        try (var input = new DataInputStream(new ByteArrayInputStream(bytes))) {
            return CompressedStreamTools.read(input);
        }
    }

    private static String shortReason(String key) {
        return switch (key) {
            // #tr gtnr.terminal.routing.flag.arcane_core
            // # needs arcane core
            // # zh_CN 缺少奥术工作台封包核心
            case "gtnr.terminal.routing.arcane_core" -> "gtnr.terminal.routing.flag.arcane_core";
            // #tr gtnr.terminal.routing.flag.no_core
            // # missing core
            // # zh_CN 缺少封包核心
            case "gtnr.terminal.routing.no_core", "gtnr.terminal.routing.required_core" -> "gtnr.terminal.routing.flag.no_core";
            // #tr gtnr.terminal.routing.flag.assembly_core
            // # needs assembly line core
            // # zh_CN 需要装配线封包核心
            case "gtnr.terminal.routing.assembly_core" -> "gtnr.terminal.routing.flag.assembly_core";
            // #tr gtnr.terminal.routing.flag.power
            // # can't power it
            // # zh_CN 功率不足
            case "gtnr.terminal.routing.power" -> "gtnr.terminal.routing.flag.power";
            // #tr gtnr.terminal.routing.flag.heat
            // # too cold
            // # zh_CN 热量不足
            case "gtnr.terminal.routing.heat" -> "gtnr.terminal.routing.flag.heat";
            // #tr gtnr.terminal.routing.flag.research
            // # not researched
            // # zh_CN 未研究
            case "gtnr.terminal.routing.research" -> "gtnr.terminal.routing.flag.research";
            // #tr gtnr.terminal.routing.flag.othermode
            // # other mode
            // # zh_CN 其他模式
            case "gtnr.terminal.routing.othermode" -> "gtnr.terminal.routing.flag.othermode";
            // #tr gtnr.terminal.routing.flag.cleanroom
            // # no cleanroom
            // # zh_CN 无洁净室
            case "gtnr.terminal.routing.cleanroom", "gtnr.terminal.routing.cleanroom.broken", "gtnr.terminal.routing.cleanroom.dirty" -> "gtnr.terminal.routing.flag.cleanroom";
            // #tr gtnr.terminal.routing.flag.lowgravity
            // # not in space
            // # zh_CN 不在太空
            case "gtnr.terminal.routing.lowgravity" -> "gtnr.terminal.routing.flag.lowgravity";
            // #tr gtnr.terminal.routing.flag.compression
            // # multiblock only
            // # zh_CN 仅多方块
            case "gtnr.terminal.routing.compression" -> "gtnr.terminal.routing.flag.compression";
            default -> null;
        };
    }

    private static String cannotStartFlag() {
        // #tr gtnr.terminal.routing.flag.cantrun
        // # won't start
        // # zh_CN 无法启动
        return "gtnr.terminal.routing.flag.cantrun";
    }

    static String displayName(PatternRoutingEntry entry) {
        return entry.suffix == null || entry.suffix.isEmpty() ? entry.name : entry.name + " " + entry.suffix;
    }

    static String resolveName(String raw, ItemStack icon) {
        String translated = translate(raw);
        boolean looksLikeKey = translated.equals(raw) && raw.indexOf(' ') < 0 && raw.indexOf('.') > 0;
        if (looksLikeKey && icon != null) {
            try {
                return icon.getDisplayName();
            } catch (RuntimeException | LinkageError ignored) {}
        }
        return translated;
    }

    static String flagsLine(PatternRoutingEntry entry, boolean tooltip) {
        return flagsLine(entry, tooltip, 0);
    }

    static String flagsLine(PatternRoutingEntry entry, FontRenderer font, int width) {
        for (int compact = 0; compact < 2; compact++) {
            String flags = flagsLine(entry, false, compact);
            if (font.getStringWidth(flags) <= width) return flags;
        }
        return flagsLine(entry, false, 2);
    }

    /** Compact modes keep the free slot count visible on narrow rows. */
    private static String flagsLine(PatternRoutingEntry entry, boolean tooltip, int compact) {
        String good = (tooltip ? EnumChatFormatting.GREEN : EnumChatFormatting.DARK_GREEN).toString();
        String bad = (tooltip ? EnumChatFormatting.RED : EnumChatFormatting.DARK_RED).toString();
        String warn = (tooltip ? EnumChatFormatting.YELLOW : EnumChatFormatting.GOLD).toString();
        String dim = (tooltip ? EnumChatFormatting.GRAY : EnumChatFormatting.DARK_GRAY).toString();
        boolean words = compact < 2;
        StringBuilder result = new StringBuilder();
        // #tr gtnr.terminal.routing.flag.remembered
        // # your choice
        // # zh_CN 你的选择
        if (entry.has(PatternRoutingEntry.REMEMBERED))
            flag(result, warn, "★", compact == 0 ? "gtnr.terminal.routing.flag.remembered" : null);
        // #tr gtnr.terminal.routing.flag.mold
        // # fits
        // # zh_CN 适用
        if (entry.has(PatternRoutingEntry.SETUP_FITS))
            flag(result, good, "✔", words ? "gtnr.terminal.routing.flag.mold" : null);
        else if (entry.has(PatternRoutingEntry.SETUP_CONFLICTS))
            flag(result, bad, "✘", words ? conflictKey(entry) : null);
        // #tr gtnr.terminal.routing.flag.byname
        // # by name
        // # zh_CN 按名称
        else if (entry.has(PatternRoutingEntry.BY_NAME))
            flag(result, warn, "≈", words ? "gtnr.terminal.routing.flag.byname" : null);
        // #tr gtnr.terminal.routing.flag.machine
        // # fits
        // # zh_CN 适用
        else if (entry.has(PatternRoutingEntry.RECIPE_MATCH))
            flag(result, good, "✔", words ? "gtnr.terminal.routing.flag.machine" : null);
        // #tr gtnr.terminal.routing.flag.same
        // # already has it
        // # zh_CN 已有该样板
        if (entry.has(PatternRoutingEntry.HAS_SAME_OUTPUT))
            flag(result, warn, "≡", words ? "gtnr.terminal.routing.flag.same" : null);
        if (entry.freeSlots == 0) {
            // #tr gtnr.terminal.routing.flag.full
            // # full
            // # zh_CN 已满
            result.append(bad)
                .append(I18n.format("gtnr.terminal.routing.flag.full"));
        } else {
            // #tr gtnr.terminal.routing.flag.free.long
            // # free slots: %s
            // # zh_CN 空闲槽位：%s
            // #tr gtnr.terminal.routing.flag.free
            // # free %s
            // # zh_CN 空闲 %s
            result.append(dim)
                .append(
                    I18n.format(
                        tooltip ? "gtnr.terminal.routing.flag.free.long" : "gtnr.terminal.routing.flag.free",
                        entry.freeSlots));
        }
        return result.toString();
    }

    private static String conflictKey(PatternRoutingEntry entry) {
        if (entry.reasonFlag != null) return entry.reasonFlag;
        // #tr gtnr.terminal.routing.flag.nofluid
        // # doesn't take fluids
        // # zh_CN 不接受流体
        if (entry.has(PatternRoutingEntry.NO_FLUIDS)) return "gtnr.terminal.routing.flag.nofluid";
        if (entry.has(PatternRoutingEntry.OTHER_MODE)) return shortReason("gtnr.terminal.routing.othermode");
        // #tr gtnr.terminal.routing.flag.othermold
        // # doesn't fit
        // # zh_CN 不适用
        return "gtnr.terminal.routing.flag.othermold";
    }

    private static void flag(StringBuilder result, String color, String symbol, String key) {
        result.append(color);
        if (key == null) {
            result.append(symbol)
                .append(' ');
            return;
        }
        if (!symbol.equals("≡")) result.append(symbol)
            .append(' ');
        result.append(I18n.format(key))
            .append("  ");
    }

    private static String setupCaption(List<ItemStack> setupItems) {
        StringBuilder caption = new StringBuilder("{");
        for (ItemStack stack : setupItems) {
            if (caption.length() > 1) caption.append(", ");
            try {
                caption.append(
                    RoutingItems.isProgrammedCircuit(stack) ? "[" + stack.getItemDamage() + "]"
                        : stack.getDisplayName());
            } catch (RuntimeException | LinkageError ignored) {
                caption.append('?');
            }
        }
        return caption.append('}')
            .toString();
    }

    private static String translate(String raw) {
        if (raw == null) return "";
        if (StatCollector.canTranslate(raw)) return StatCollector.translateToLocal(raw);
        if (StatCollector.canTranslate(raw + ".name")) return StatCollector.translateToLocal(raw + ".name");
        return raw;
    }

    private static String parseSuffix(String json) {
        if (json == null || json.isEmpty()) return "";
        try {
            IChatComponent component = IChatComponent.Serializer.func_150699_a(json);
            return component == null ? ""
                : component.getFormattedText()
                    .trim();
        } catch (RuntimeException ignored) {
            return json;
        }
    }
}
