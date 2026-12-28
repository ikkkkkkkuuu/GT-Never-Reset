package com.xyp.gtneverreset.client.wireless;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.TextureStitchEvent;

import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import com.xyp.gtneverreset.common.packet.NetWorkHandler;
import com.xyp.gtneverreset.common.packet.WirelessMonitorRequestPacket;
import com.xyp.gtneverreset.common.packet.WirelessMonitorSnapshotPacket;
import com.xyp.gtneverreset.common.wireless.WirelessEnergyHistory;
import com.xyp.gtneverreset.config.WirelessMonitorConfig;
import com.xyp.gtneverreset.loader.ConfigLoader;
import com.xyp.gtnrlib.client.text.TextEffectRegistry;
import com.xyp.gtnrlib.text.TextEffectFormat;
import com.xyp.gtnrlib.text.TextEffectStyle;
import com.xyp.gtnrlib.text.TextEffects;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.InputEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.GTValues;

@SideOnly(Side.CLIENT)
public final class WirelessMonitorHud extends Gui {

    public static final WirelessMonitorHud INSTANCE = new WirelessMonitorHud();
    // #tr key.gtneverreset.wireless_monitor.toggle
    // # Toggle Wireless Network HUD
    // # zh_CN 开关无线电网 HUD
    public static final KeyBinding TOGGLE = new KeyBinding(
        "key.gtneverreset.wireless_monitor.toggle",
        Keyboard.KEY_P,
        "key.categories.gtneverreset");
    // #tr key.gtneverreset.wireless_monitor.configure
    // # Configure Wireless Network HUD
    // # zh_CN 设置无线电网 HUD
    public static final KeyBinding CONFIGURE = new KeyBinding(
        "key.gtneverreset.wireless_monitor.configure",
        Keyboard.KEY_NONE,
        "key.categories.gtneverreset");
    // #tr key.gtneverreset.wireless_monitor.move
    // # Move Wireless Network HUD
    // # zh_CN 调整无线电网 HUD 位置
    public static final KeyBinding MOVE = new KeyBinding(
        "key.gtneverreset.wireless_monitor.move",
        Keyboard.KEY_HOME,
        "key.categories.gtneverreset");
    private final WirelessEnergyHistory history = new WirelessEnergyHistory();
    private NetHandlerPlayClient connection;
    private long requestId;
    private long pendingRequest = -1;
    private int ticksUntilRequest;
    private int ticksSinceSnapshot;
    private boolean wasEnabled;
    private String cachedEffect;
    private String cachedPalette;
    private float cachedSpeed;
    private boolean cachedCustomPalette;
    private TextEffectStyle cachedStyle;
    private String effectFormatting;
    private Labels labels;
    private String[] text;
    private int[] widths;
    private int widest;
    private List<WirelessEnergyHistory.Sample> graphSamples;
    private float[] graph = new float[0];

    private WirelessMonitorHud() {}

    @SubscribeEvent
    public void onKeyInput(InputEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.currentScreen != null) return;
        while (TOGGLE.isPressed()) setEnabled(!WirelessMonitorConfig.enabled);
        if (CONFIGURE.isPressed()) mc.displayGuiScreen(new WirelessMonitorSettingsGui());
        if (MOVE.isPressed()) mc.displayGuiScreen(new WirelessMonitorPositionGui());
    }

    public void setEnabled(boolean enabled) {
        WirelessMonitorConfig.enabled = enabled;
        wasEnabled = enabled;
        reset();
        ConfigLoader.saveClient();
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        NetHandlerPlayClient current = mc.getNetHandler();
        boolean enabled = WirelessMonitorConfig.enabled;
        if (connection != current || mc.thePlayer == null || mc.theWorld == null || wasEnabled != enabled) {
            reset();
            connection = current;
            wasEnabled = enabled;
        }
        if (!enabled || mc.thePlayer == null || mc.theWorld == null || mc.isGamePaused()) return;
        int interval = Math.max(20, Math.min(200, WirelessMonitorConfig.refreshTicks));
        if (++ticksSinceSnapshot > Math.max(300, interval * 3)) history.clear();
        ticksUntilRequest = Math.min(ticksUntilRequest, interval);
        if (ticksUntilRequest-- > 0) return;
        ticksUntilRequest = interval - 1;
        pendingRequest = ++requestId;
        NetWorkHandler.sendToServer(new WirelessMonitorRequestPacket(pendingRequest));
    }

    public void receive(WirelessMonitorSnapshotPacket message, NetHandlerPlayClient source) {
        if (!WirelessMonitorConfig.enabled || source != connection || pendingRequest != message.requestId) return;
        pendingRequest = -1;
        ticksSinceSnapshot = 0;
        history.add(message.owner, message.tick, message.energy);
    }

    private void reset() {
        history.clear();
        labels = null;
        graphSamples = null;
        pendingRequest = -1;
        ticksUntilRequest = 0;
        ticksSinceSnapshot = 0;
    }

    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.type != RenderGameOverlayEvent.ElementType.ALL || !WirelessMonitorConfig.enabled
            || mc.thePlayer == null
            || mc.theWorld == null
            || mc.gameSettings.hideGUI
            || mc.gameSettings.showDebugInfo
            || mc.currentScreen instanceof WirelessMonitorPositionGui
            || mc.currentScreen instanceof WirelessMonitorSettingsGui) return;
        draw(layout(event.resolution.getScaledWidth(), event.resolution.getScaledHeight()));
    }

    @SubscribeEvent
    public void resourceReload(TextureStitchEvent.Post event) {
        labels = null;
        cachedStyle = null;
    }

    Layout layout(int screenWidth, int screenHeight) {
        Minecraft mc = Minecraft.getMinecraft();
        var next = new Labels(
            history.samples(),
            mc.fontRenderer,
            mc.fontRenderer.getUnicodeFlag(),
            mc.getLanguageManager()
                .getCurrentLanguage()
                .getLanguageCode(),
            formatting(),
            WirelessMonitorConfig.scientific,
            WirelessMonitorConfig.showRealtime,
            WirelessMonitorConfig.showAverage,
            WirelessMonitorConfig.showEnergy,
            WirelessMonitorConfig.showTier,
            WirelessMonitorConfig.style);
        if (!next.equals(labels)) {
            text = lines();
            widths = new int[text.length];
            widest = 0;
            for (int i = 0; i < text.length; i++) {
                widths[i] = mc.fontRenderer.getStringWidth(text[i]);
                widest = Math.max(widest, widths[i]);
            }
            labels = next;
        }
        int width = WirelessMonitorConfig.style == 0 ? widest + 4 : WirelessMonitorConfig.width;
        int height = Math.max(12, text.length * 12) + (WirelessMonitorConfig.style == 2 ? 46 : 0);
        float scale = Math.max(
            0.05F,
            Math.min(WirelessMonitorConfig.scale, Math.min((screenWidth - 8F) / width, (screenHeight - 8F) / height)));
        int x = Math
            .max(4, Math.min(4 + WirelessMonitorConfig.xOffset, screenWidth - (int) Math.ceil(width * scale) - 4));
        int y = Math.max(
            4,
            Math.min(
                screenHeight - 42 - (int) Math.ceil(height * scale) - WirelessMonitorConfig.yOffset,
                screenHeight - (int) Math.ceil(height * scale) - 4));
        return new Layout(text, widths, x, y, width, height, scale);
    }

    void draw(Layout layout) {
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(layout.x, layout.y, 0);
            GL11.glScalef(layout.scale, layout.scale, 1);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            int style = WirelessMonitorConfig.style;
            if (style != 0) {
                drawRect(-2, -2, layout.contentWidth - 2, layout.contentHeight - 2, 0xC018202C);
                drawRect(-2, -2, 0, layout.contentHeight - 2, 0xFF55DDEE);
            }
            for (int i = 0; i < layout.lines.length; i++) {
                String line = layout.lines[i];
                if (style == 0) drawRect(-2, i * 12 - 2, layout.widths[i] + 2, i * 12 + 10, 0x80000000);
                float lineScale = style == 0 ? 1
                    : Math.min(1, (layout.contentWidth - 8F) / Math.max(1, layout.widths[i]));
                GL11.glPushMatrix();
                try {
                    GL11.glTranslatef(style == 0 ? 0 : 3, i * 12, 0);
                    GL11.glScalef(lineScale, lineScale, 1);
                    drawLine(line, 0, 0);
                } finally {
                    GL11.glPopMatrix();
                }
            }
            if (style == 2) drawGraph(3, Math.max(12, layout.lines.length * 12) + 2, layout.contentWidth - 10, 36);
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    void drawLine(String line, int x, int y) {
        var font = Minecraft.getMinecraft().fontRenderer;
        if (!WirelessMonitorConfig.animatedColors) {
            font.drawStringWithShadow(line, x, y, 0xFFFFFF);
            return;
        }
        String plain = EnumChatFormatting.getTextWithoutFormattingCodes(line);
        int end = WirelessMonitorConfig.animateValues ? plain.length()
            : Math.max(plain.indexOf(':'), plain.indexOf('：')) + 1;
        if (end <= 0) end = plain.length();
        String animated = formatting() + plain.substring(0, end);
        font.drawStringWithShadow(TextEffects.apply(animated, effectStyle()), x, y, 0xFFFFFF);
        if (end < plain.length()) {
            int split = Math.max(line.indexOf(':'), line.indexOf('：')) + 1;
            font.drawStringWithShadow(
                formatting() + line.substring(split),
                x + font.getStringWidth(animated),
                y,
                0xFFFFFF);
        }
    }

    private TextEffectStyle effectStyle() {
        if (cachedStyle == null || !WirelessMonitorConfig.effect.equals(cachedEffect)
            || !WirelessMonitorConfig.palette.equals(cachedPalette)
            || cachedSpeed != WirelessMonitorConfig.speed
            || cachedCustomPalette != WirelessMonitorConfig.customPalette) {
            List<Integer> colors = new ArrayList<>();
            if (WirelessMonitorConfig.customPalette) {
                try {
                    for (String color : WirelessMonitorConfig.palette.split(",")) {
                        if (colors.size() == 8 || !color.matches("#[0-9a-fA-F]{6}"))
                            throw new IllegalArgumentException();
                        colors.add(Integer.parseInt(color.substring(1), 16));
                    }
                } catch (IllegalArgumentException exception) {
                    colors = List.of(0x33CCFF, 0xFFAA33, 0xDD77FF);
                }
            }
            TextEffectStyle selected = parseEffect(WirelessMonitorConfig.effect);
            effectFormatting = selected == null ? "§l"
                : WirelessMonitorConfig.effect.substring(WirelessMonitorConfig.effect.indexOf('}') + 1)
                    .replace('&', '§');
            if (selected == null) selected = TextEffects.BURNISHED_AURIC.withShake(1);
            cachedStyle = selected.withSpeed(
                selected.speed() * (Float.isFinite(WirelessMonitorConfig.speed)
                    ? Math.max(0, Math.min(10, WirelessMonitorConfig.speed))
                    : 1));
            if (WirelessMonitorConfig.customPalette) cachedStyle = cachedStyle.withColors(
                colors.stream()
                    .mapToInt(Integer::intValue)
                    .toArray());
            cachedEffect = WirelessMonitorConfig.effect;
            cachedPalette = WirelessMonitorConfig.palette;
            cachedSpeed = WirelessMonitorConfig.speed;
            cachedCustomPalette = WirelessMonitorConfig.customPalette;
        }
        return cachedStyle;
    }

    private void drawGraph(int x, int y, int width, int height) {
        var samples = history.samples();
        drawRect(x, y, x + width, y + height, 0x60000000);
        if (samples != graphSamples) {
            graph = graphPoints(samples);
            graphSamples = samples;
        }
        if (samples.size() < 2) return;
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glLineWidth(1F);
        GL11.glColor4f(0.3F, 0.85F, 1F, 1F);
        GL11.glBegin(GL11.GL_LINE_STRIP);
        for (int i = 0; i < graph.length; i += 2)
            GL11.glVertex2f(x + (width - 1F) * graph[i], y + height - 1 - graph[i + 1] * (height - 2));
        GL11.glEnd();
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(1, 1, 1, 1);
    }

    private static float[] graphPoints(List<WirelessEnergyHistory.Sample> samples) {
        if (samples.size() < 2) return new float[0];
        float[] points = new float[2 * samples.size()];
        BigInteger min = samples.get(0).energy;
        BigInteger max = min;
        for (var sample : samples) {
            min = min.min(sample.energy);
            max = max.max(sample.energy);
        }
        BigDecimal range = new BigDecimal(max.subtract(min));
        long lastTick = samples.get(samples.size() - 1).tick;
        long startTick = Math.max(samples.get(0).tick, lastTick - 6000);
        int i = 0;
        for (var sample : samples) {
            points[i++] = (float) (sample.tick - startTick) / Math.max(1, lastTick - startTick);
            // Normalize exact differences before converting to pixels, even for balances above double range.
            points[i++] = range.signum() == 0 ? 0.5F
                : new BigDecimal(sample.energy.subtract(min)).divide(range, 8, RoundingMode.HALF_UP)
                    .floatValue();
        }
        return points;
    }

    static TextEffectStyle parseEffect(String value) {
        if (value == null || value.length() > 256 || !value.matches("[&§]\\{[^{}]+}([&§][lmonk])*")) return null;
        TextEffectStyle style = TextEffectFormat.readInline(value.substring(2, value.indexOf('}')));
        if (style == null || TextEffectRegistry.get(style.rendererId()) == null
            || !style.typewriter()
                .equals(TextEffectStyle.Typewriter.NONE)
            || !style.roll()
                .equals(TextEffectStyle.Roll.NONE))
            return null;
        return style;
    }

    private String formatting() {
        if (WirelessMonitorConfig.animatedColors) effectStyle();
        String prefix = WirelessMonitorConfig.animatedColors ? effectFormatting : "";
        return prefix + (WirelessMonitorConfig.bold ? "§l" : "") + (WirelessMonitorConfig.italic ? "§o" : "");
    }

    private String[] lines() {
        // #tr gtnr.hud.gtneverreset.wireless.realtime
        // # Instant:
        // # zh_CN 瞬时：
        String realtime = StatCollector.translateToLocal("gtnr.hud.gtneverreset.wireless.realtime");
        // #tr gtnr.hud.gtneverreset.wireless.average
        // # Average (5m):
        // # zh_CN 平均（5分钟）：
        String average = StatCollector.translateToLocal("gtnr.hud.gtneverreset.wireless.average");
        // #tr gtnr.hud.gtneverreset.wireless.energy
        // # Wireless network:
        // # zh_CN 无线电网：
        String energy = StatCollector.translateToLocal("gtnr.hud.gtneverreset.wireless.energy");
        // #tr gtnr.hud.gtneverreset.wireless.syncing
        // # Synchronizing...
        // # zh_CN 同步中…
        String syncing = EnumChatFormatting.GRAY
            + StatCollector.translateToLocal("gtnr.hud.gtneverreset.wireless.syncing");
        // #tr gtnr.hud.gtneverreset.wireless.measuring
        // # Measuring...
        // # zh_CN 采样中…
        String measuring = EnumChatFormatting.GRAY
            + StatCollector.translateToLocal("gtnr.hud.gtneverreset.wireless.measuring");
        List<String> result = new ArrayList<>();
        if (WirelessMonitorConfig.showRealtime) result.add(
            EnumChatFormatting.AQUA + realtime
                + " "
                + (history.realtime() == null ? measuring
                    : Format
                        .rate(history.realtime(), WirelessMonitorConfig.scientific, WirelessMonitorConfig.showTier)));
        if (WirelessMonitorConfig.showAverage) result.add(
            EnumChatFormatting.AQUA + average
                + " "
                + (history.average() == null ? measuring
                    : Format
                        .rate(history.average(), WirelessMonitorConfig.scientific, WirelessMonitorConfig.showTier)));
        if (WirelessMonitorConfig.showEnergy) result.add(
            EnumChatFormatting.AQUA + energy
                + " "
                + (history.energy() == null ? syncing
                    : EnumChatFormatting.WHITE
                        + Format.number(new BigDecimal(history.energy()), WirelessMonitorConfig.scientific, false)
                        + EnumChatFormatting.AQUA
                        + " EU"));
        if (result.isEmpty() && WirelessMonitorConfig.style != 2) result.add(EnumChatFormatting.AQUA + energy);
        return result.stream()
            .map(line -> line.replaceAll("(§[0-9a-fr])", "$1" + formatting()))
            .toArray(String[]::new);
    }

    private record Labels(List<WirelessEnergyHistory.Sample> samples, FontRenderer font, boolean unicode,
        String language, String format, boolean scientific, boolean realtime, boolean average, boolean energy,
        boolean tier, int style) {}

    static final class Layout {

        final String[] lines;
        final int[] widths;
        final int x, y, width, height, contentWidth, contentHeight;
        final float scale;

        private Layout(String[] lines, int[] widths, int x, int y, int width, int height, float scale) {
            this.lines = lines;
            this.widths = widths;
            this.x = x;
            this.y = y;
            this.contentWidth = width;
            this.contentHeight = height;
            this.width = (int) Math.ceil(width * scale);
            this.height = (int) Math.ceil(height * scale);
            this.scale = scale;
        }

        boolean contains(int mouseX, int mouseY) {
            return mouseX >= x - 2 * scale && mouseX <= x + width && mouseY >= y - 2 * scale && mouseY <= y + height;
        }
    }

    private static final class Format {

        public static String number(BigDecimal value, boolean scientific, boolean fractional) {
            BigDecimal absolute = value.abs();
            if ((scientific && absolute.compareTo(BigDecimal.valueOf(1000)) >= 0)
                || absolute.precision() - absolute.scale() > 18) {
                BigDecimal rounded = absolute.round(new MathContext(3, RoundingMode.HALF_UP));
                int exponent = rounded.precision() - rounded.scale() - 1;
                return rounded.movePointLeft(exponent)
                    .stripTrailingZeros()
                    .toPlainString() + "×10^"
                    + exponent;
            }
            if (fractional && absolute.signum() > 0 && absolute.compareTo(new BigDecimal("0.01")) < 0) return "<0.01";
            DecimalFormat format = new DecimalFormat(
                fractional ? "#,##0.00" : "#,##0",
                DecimalFormatSymbols.getInstance(Locale.US));
            format.setRoundingMode(RoundingMode.HALF_UP);
            return format.format(absolute);
        }

        public static String rate(BigDecimal value, boolean scientific, boolean showTier) {
            EnumChatFormatting color = value.signum() > 0 ? EnumChatFormatting.GREEN
                : value.signum() < 0 ? EnumChatFormatting.RED : EnumChatFormatting.GRAY;
            String sign = value.signum() > 0 ? "+" : value.signum() < 0 ? "-" : "";
            if (!showTier) return color + sign + number(value, scientific, true) + EnumChatFormatting.AQUA + " EU/t";
            BigDecimal absolute = value.abs();
            int tier = 0;
            // GregTech's final voltage entry is an error sentinel, not a displayable tier.
            while (tier + 2 < GTValues.V.length && absolute.compareTo(BigDecimal.valueOf(GTValues.V[tier + 1])) >= 0) {
                tier++;
            }
            BigDecimal amps = absolute.divide(BigDecimal.valueOf(GTValues.V[tier]), 6, RoundingMode.HALF_UP);
            DecimalFormat ampFormat = new DecimalFormat("0.0", DecimalFormatSymbols.getInstance(Locale.US));
            String amperage = amps.precision() - amps.scale() > 6 ? number(amps, true, true) : ampFormat.format(amps);
            return color + sign
                + number(value, scientific, true)
                + EnumChatFormatting.AQUA
                + " EU/t ("
                + GTValues.TIER_COLORS[tier]
                + amperage
                + "A "
                + GTValues.VN[tier]
                + EnumChatFormatting.AQUA
                + ")";
        }
    }
}
