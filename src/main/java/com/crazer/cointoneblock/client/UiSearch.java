package com.crazer.cointoneblock.client;

import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

import static com.crazer.cointoneblock.client.CointFonts.Face.META;
import static com.crazer.cointoneblock.client.CointUi.*;

/** Small single-line field with native clipboard shortcuts and visible selection. */
final class UiSearch {
    final Rect bounds;
    private String value = "";
    private int cursor, anchor, first;
    private boolean focused;
    private static final float SIZE = 15;

    UiSearch(Rect bounds) { this.bounds = bounds; }
    String value() { return value; }
    boolean focused() { return focused; }
    void blur() { focused = false; }
    void clear() { value = ""; cursor = anchor = first = 0; }

    void draw(GuiGraphics g, String hint, int accent, long now) {
        surface(g, bounds.x(), bounds.y(), bounds.w(), bounds.h(), 10,
                focused ? accent : EDGE, focused ? accent : EDGE, INNER, INNER, 1);
        icon(g, "search", bounds.x() + 12, bounds.y() + 10, 18, MUTED);
        float available = bounds.w() - 70;
        while (first < cursor && CointFonts.width(META, value.substring(first, cursor), SIZE) > available) first++;
        if (first > cursor) first = cursor;
        if (CointFonts.width(META, value, SIZE) <= available) first = 0;
        String shown = value.substring(first);
        float x = bounds.x() + 40, y = bounds.y() + 11;
        int lo = Math.max(first, Math.min(cursor, anchor)), hi = Math.max(cursor, anchor);
        if (focused && lo < hi) {
            float a = Math.min(available, CointFonts.width(META, value.substring(first, lo), SIZE));
            float b = Math.min(available, CointFonts.width(META, value.substring(first, hi), SIZE));
            rounded(g, x + a, y - 1, b - a, 20, 2, alpha(accent, 0x66), alpha(accent, 0x66));
        }
        CointFonts.draw(g, META, value.isEmpty() && !focused ? hint : shown, x, y, SIZE,
                value.isEmpty() ? MUTED : TEXT, available);
        if (focused && now % 1000 < 600) {
            float caret = CointFonts.width(META, value.substring(first, cursor), SIZE);
            segment(g, x + caret, y - 1, x + caret, y + 18, 1, WHITE);
        }
        if (!value.isEmpty()) icon(g, "close", bounds.x() + bounds.w() - 27, bounds.y() + 11, 16, MUTED);
    }

    boolean click(double x, double y) {
        focused = bounds.contains(x, y);
        if (!focused) return false;
        if (!value.isEmpty() && x > bounds.x() + bounds.w() - 32) { clear(); return true; }
        cursor = indexAt(x);
        if (!Screen.hasShiftDown()) anchor = cursor;
        return true;
    }

    void drag(double x) { if (focused) cursor = indexAt(x); }

    private int indexAt(double x) {
        float target = (float) x - bounds.x() - 40;
        for (int i = first; i < value.length(); i++) {
            float left = CointFonts.width(META, value.substring(first, i), SIZE);
            float right = CointFonts.width(META, value.substring(first, i + 1), SIZE);
            if (target < (left + right) / 2) return i;
        }
        return value.length();
    }

    boolean character(char ch) {
        if (!focused || !SharedConstants.isAllowedChatCharacter(ch)) return false;
        replace(String.valueOf(ch));
        return true;
    }

    boolean key(int key) {
        if (!focused) return false;
        boolean control = Screen.hasControlDown();
        var clipboard = Minecraft.getInstance().keyboardHandler;
        if (control && key == GLFW.GLFW_KEY_A) { anchor = 0; cursor = value.length(); }
        else if (control && (key == GLFW.GLFW_KEY_C || key == GLFW.GLFW_KEY_X)) {
            clipboard.setClipboard(value.substring(Math.min(anchor, cursor), Math.max(anchor, cursor)));
            if (key == GLFW.GLFW_KEY_X) replace("");
        } else if (control && key == GLFW.GLFW_KEY_V) replace(SharedConstants.filterText(clipboard.getClipboard()));
        else if (key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE) {
            if (cursor == anchor) anchor = control ? word(key == GLFW.GLFW_KEY_BACKSPACE ? -1 : 1)
                    : Math.max(0, Math.min(value.length(), cursor + (key == GLFW.GLFW_KEY_BACKSPACE ? -1 : 1)));
            replace("");
        } else if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_HOME || key == GLFW.GLFW_KEY_END) {
            if (key == GLFW.GLFW_KEY_HOME) cursor = 0;
            else if (key == GLFW.GLFW_KEY_END) cursor = value.length();
            else {
                int direction = key == GLFW.GLFW_KEY_LEFT ? -1 : 1;
                if (!Screen.hasShiftDown() && anchor != cursor) cursor = direction < 0 ? Math.min(anchor, cursor) : Math.max(anchor, cursor);
                else cursor = control ? word(direction) : Math.max(0, Math.min(value.length(), cursor + direction));
            }
            if (!Screen.hasShiftDown()) anchor = cursor;
        } else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_TAB) focused = false;
        // Consume typed shortcuts (E, Q, number keys) so search cannot close or manipulate the inventory.
        return true;
    }

    private int word(int direction) {
        int i = cursor;
        if (direction < 0) {
            while (i > 0 && Character.isWhitespace(value.charAt(i - 1))) i--;
            while (i > 0 && !Character.isWhitespace(value.charAt(i - 1))) i--;
        } else {
            while (i < value.length() && !Character.isWhitespace(value.charAt(i))) i++;
            while (i < value.length() && Character.isWhitespace(value.charAt(i))) i++;
        }
        return i;
    }

    private void replace(String text) {
        int start = Math.min(cursor, anchor), end = Math.max(cursor, anchor);
        int capacity = 128 - (value.length() - (end - start));
        text = text.substring(0, Math.min(text.length(), Math.max(0, capacity)));
        value = value.substring(0, start) + text + value.substring(end);
        cursor = anchor = start + text.length();
        first = Math.min(first, cursor);
    }
}
