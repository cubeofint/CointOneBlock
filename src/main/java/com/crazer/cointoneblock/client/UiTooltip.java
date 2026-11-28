package com.crazer.cointoneblock.client;

import com.crazer.cointoneblock.ClientOptions;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.FormattedCharSequence;
import java.util.ArrayList;
import java.util.List;
import static com.crazer.cointoneblock.client.CointFonts.Face.META;
import static com.crazer.cointoneblock.client.CointUi.*;

/** One surface for resource cards, controls, world output and inventory tooltips. */
final class UiTooltip {
    private String activeKey = "", requestedKey = "";
    private List<Component> lines = List.of();
    private long entered;
    void begin() { requestedKey = ""; lines = List.of(); }
    void offer(String key, List<Component> lines) { requestedKey = key; this.lines = lines; }

    void draw(GuiGraphics g, double mx, double my, int accent, long now, float left, float top, float right, float bottom) {
        if (!activeKey.equals(requestedKey)) { activeKey = requestedKey; entered = now; }
        if (activeKey.isEmpty() || now - entered < 200) return;
        List<FormattedCharSequence> text = new ArrayList<>();
        var font = CointFonts.font(META);
        float scale = CointFonts.metadataScale(16.5f);
        int lineWidth = Math.max(1, (int) (470 / scale) - font.width("…"));
        for (Component line : lines) {
            var wrapped = font.split(line, lineWidth);
            for (int i = 0; i < Math.min(2, wrapped.size()) && text.size() < 12; i++) {
                var value = wrapped.get(i);
                if (i == 1 && wrapped.size() > 2) value = FormattedCharSequence.composite(value, Component.literal("…").getVisualOrderText());
                text.add(value);
            }
            if (text.size() >= 12) break;
        }
        if (text.isEmpty()) return;
        float w = 70;
        for (var line : text) w = Math.max(w, font.width(line) * scale + 30);
        float h = 20 + text.size() * 24;
        float x = Mth.clamp((float) mx + 18, left + 8, Math.max(left + 8, right - w - 8));
        float y = (float) my + 22;
        if (y + h > bottom - 8) y = Math.max(top + 8, (float) my - h - 14);
        float p = ClientOptions.MOTION_FX.get() ? Mth.clamp((now - entered - 200) / 180f, 0, 1) : 1;
        g.pose().pushPose();
        g.pose().translate(x, y, 500);
        float zoom = .98f + .02f * (1 - (1 - p) * (1 - p));
        g.pose().scale(zoom, zoom, 1);
        surface(g, 0, 0, w, h, 10, alpha(CONTROL_EDGE, (int) (240 * p)), alpha(CONTROL_EDGE, (int) (240 * p)),
                alpha(TOOLTIP_TOP, (int) (240 * p)), alpha(TOOLTIP_BOTTOM, (int) (240 * p)), 1);
        rounded(g, 0, 10, 3.4f, h - 20, 1.7f, alpha(accent, (int) (255 * p)), alpha(accent, (int) (255 * p)));
        for (int i = 0; i < text.size(); i++) {
            if (ClientOptions.MOTION_FX.get() && now - entered - 200 < i * 35L) continue;
            CointFonts.metadataLine(g, text.get(i), 13, 10 + i * 24, 16.5f, i == 0 ? WHITE : TEXT);
        }
        g.pose().popPose();
    }
}
