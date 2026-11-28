package com.crazer.cointoneblock.client;

import com.crazer.cointoneblock.ClientOptions;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** COINT tokens and design-space primitives, shared by every view and tooltip. */
public final class CointUi {
    public static final int PANEL = 0xFF030D1D, PANEL_TOP = 0xFF21428F, EDGE = 0xFF13264E;
    public static final int CARD_TOP = 0xFF0A1A33, CARD_BOTTOM = 0xFF061020, INNER = 0xFF04101F;
    public static final int IDLE = 0xFF041332, IDLE_EDGE = 0xFF06183B, TRACK = 0xFF14254A;
    public static final int PRIMARY_TOP = 0xFF175CFF, PRIMARY_BOTTOM = 0xFF0847A1;
    public static final int WHITE = 0xFFFFFFFF, TEXT = 0xFFEAF0FF, MUTED = 0xFF8FA4C8, DIM = 0xFFA9BEE2;
    public static final int CYAN = 0xFF62D7FF, MINT = 0xFF54E0B0, BLUE = 0xFF7A9BFF, BAR = 0xFF4169F5;
    public static final int GREEN = 0xFF2FE18A, SEPARATOR = 0xFF1A315A, CONTROL_EDGE = 0xFF2F6BD8;
    public static final int CLOSE_FILL = 0xFF12233F;
    public static final int TOOLTIP_TOP = 0xF0101E34, TOOLTIP_BOTTOM = 0xF00A1526;
    public static final int WIDTH = 1146, HEIGHT = 660, PAD = 30, CONTENT = WIDTH - PAD * 2;
    private static final int CORNER_STEPS = 10;

    public record Rect(float x, float y, float w, float h) {
        public boolean contains(double px, double py) { return px >= x && py >= y && px < x + w && py < y + h; }
    }

    public static int alpha(int color, int alpha) { return color & 0xFFFFFF | Mth.clamp(alpha, 0, 255) << 24; }

    public static int mix(int a, int b, float f) {
        f = Mth.clamp(f, 0, 1);
        return (int) Mth.lerp(f, a >>> 24, b >>> 24) << 24
                | (int) Mth.lerp(f, a >> 16 & 255, b >> 16 & 255) << 16
                | (int) Mth.lerp(f, a >> 8 & 255, b >> 8 & 255) << 8
                | (int) Mth.lerp(f, a & 255, b & 255);
    }

    public static void card(GuiGraphics g, float x, float y, float w, float h) {
        surface(g, x, y, w, h, 14, EDGE, EDGE, CARD_TOP, CARD_BOTTOM, 1);
    }

    public static void surface(GuiGraphics g, float x, float y, float w, float h, float r,
                               int borderTop, int borderBottom, int top, int bottom, float line) {
        rounded(g, x, y, w, h, r, borderTop, borderBottom);
        rounded(g, x + line, y + line, w - line * 2, h - line * 2, Math.max(0, r - line), top, bottom);
    }

    /** Triangle fans with a one-design-unit transparent fringe, independent of GUI scale. */
    public static void rounded(GuiGraphics g, float x, float y, float w, float h, float r, int top, int bottom) {
        if (w <= 0 || h <= 0) return;
        r = Math.min(r, Math.min(w, h) / 2);
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Matrix4f matrix = g.pose().last().pose();
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
        vertex(buffer, matrix, x + w / 2, y + h / 2, mix(top, bottom, .5f));
        for (int i = 0; i <= (CORNER_STEPS + 1) * 4; i++) {
            float[] p = corner(x, y, w, h, r, i);
            vertex(buffer, matrix, p[0], p[1], mix(top, bottom, (p[1] - y) / h));
        }
        Tesselator.getInstance().end();
        buffer.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i <= (CORNER_STEPS + 1) * 4; i++) {
            float[] inside = corner(x, y, w, h, r, i);
            float[] outside = corner(x - .65f, y - .65f, w + 1.3f, h + 1.3f, r + .65f, i);
            int color = mix(top, bottom, (inside[1] - y) / h);
            vertex(buffer, matrix, inside[0], inside[1], color);
            vertex(buffer, matrix, outside[0], outside[1], alpha(color, 0));
        }
        Tesselator.getInstance().end();
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
    }

    private static float[] corner(float x, float y, float w, float h, float r, int i) {
        int corner = (i / (CORNER_STEPS + 1)) % 4;
        double angle = Math.toRadians(-90 + corner * 90 + (i % (CORNER_STEPS + 1)) * 90.0 / CORNER_STEPS);
        float cx = corner == 0 || corner == 1 ? x + w - r : x + r;
        float cy = corner == 0 || corner == 3 ? y + r : y + h - r;
        return new float[]{cx + (float) Math.cos(angle) * r, cy + (float) Math.sin(angle) * r};
    }

    private static void vertex(BufferBuilder buffer, Matrix4f matrix, float x, float y, int color) {
        buffer.vertex(matrix, x, y, 0).color(color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24).endVertex();
    }

    public static void bar(GuiGraphics g, float x, float y, float w, float h, double value, int accent) {
        rounded(g, x, y, w, h, h / 2, TRACK, TRACK);
        float fill = (float) (w * Mth.clamp(value, 0, 1));
        if (fill > 0) rounded(g, x, y, Math.max(h, fill), h, h / 2, accent, mix(accent, BAR, .45f));
    }

    public static void glow(GuiGraphics g, Rect r, int accent, float strength) {
        if (!ClientOptions.MOTION_FX.get()) return;
        for (int i = 5; i > 0; i--) rounded(g, r.x - i * 1.7f, r.y - i * 1.7f, r.w + i * 3.4f,
                r.h + i * 3.4f, 10 + i * 1.7f, alpha(accent, (int) (5 * strength)), alpha(accent, (int) (3 * strength)));
    }

    public static void icon(GuiGraphics g, String kind, float x, float y, float size, int color) {
        // Neutral vector marks, not bitmap font symbols.
        float c = size / 2, line = 1.6f;
        if (kind.equals("close")) {
            segment(g, x + size * .25f, y + size * .25f, x + size * .75f, y + size * .75f, line, color);
            segment(g, x + size * .75f, y + size * .25f, x + size * .25f, y + size * .75f, line, color);
        } else if (kind.equals("left") || kind.equals("right")) {
            float direction = kind.equals("left") ? -1 : 1;
            segment(g, x + c - direction * 3, y + 4, x + c + direction * 3, y + c, line, color);
            segment(g, x + c + direction * 3, y + c, x + c - direction * 3, y + size - 4, line, color);
        } else if (kind.equals("search")) {
            float radius = size * .3f, center = 2 + radius;
            for (int i = 0; i < 20; i++) {
                double a = i * Math.PI / 10, b = (i + 1) * Math.PI / 10;
                segment(g, x + center + (float) Math.cos(a) * radius, y + center + (float) Math.sin(a) * radius,
                        x + center + (float) Math.cos(b) * radius, y + center + (float) Math.sin(b) * radius, line, color);
            }
            segment(g, x + size * .62f, y + size * .62f, x + size - 2, y + size - 2, line, color);
        } else if (kind.equals("pause")) {
            rounded(g, x + 4, y + 3, 4, size - 6, 1, color, color);
            rounded(g, x + size - 8, y + 3, 4, size - 6, 1, color, color);
        } else if (kind.equals("play")) {
            segment(g, x + 5, y + 3, x + size - 4, y + c, line, color);
            segment(g, x + size - 4, y + c, x + 5, y + size - 3, line, color);
            segment(g, x + 5, y + size - 3, x + 5, y + 3, line, color);
        } else {
            for (int row = 0; row < 2; row++) for (int col = 0; col < 2; col++)
                rounded(g, x + col * (c + 1), y + row * (c + 1), c - 2, c - 2, 2, color, color);
        }
    }

    public static void segment(GuiGraphics g, float x1, float y1, float x2, float y2, float width, int color) {
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        float dx = x2 - x1, dy = y2 - y1, length = (float) Math.hypot(dx, dy);
        if (length == 0) return;
        dx *= width / length / 2;
        dy *= width / length / 2;
        var buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        var matrix = g.pose().last().pose();
        vertex(buffer, matrix, x1 - dy, y1 + dx, color);
        vertex(buffer, matrix, x2 - dy, y2 + dx, color);
        vertex(buffer, matrix, x2 + dy, y2 - dx, color);
        vertex(buffer, matrix, x1 + dy, y1 - dx, color);
        Tesselator.getInstance().end();
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
    }

    private CointUi() {}
}
