package com.crazer.cointoneblock.client;

import com.crazer.cointoneblock.ClientOptions;
import com.crazer.cointoneblock.CointOneBlock;
import net.minecraft.client.gui.font.AllMissingGlyphProvider;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.gui.font.providers.TrueTypeGlyphProviderDefinition;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.FormattedCharSequence;

import java.io.IOException;
import java.util.EnumMap;
import java.util.List;

/** Private TTF font sets: never changes Minecraft's global font or other mods' screens. */
public final class CointFonts implements ResourceManagerReloadListener {
    public static final CointFonts INSTANCE = new CointFonts();
    public enum Face { TITLE, BODY, META, INVENTORY }
    private final EnumMap<Face, FontSet> sets = new EnumMap<>(Face.class);
    private final EnumMap<Face, Font> fonts = new EnumMap<>(Face.class);
    private static final float BASE_SIZE = 32;

    @Override
    public void onResourceManagerReload(ResourceManager resources) {
        sets.values().forEach(FontSet::close);
        sets.clear();
        fonts.clear();
        load(resources, Face.TITLE, "alumni-semibold.ttf", BASE_SIZE);
        load(resources, Face.BODY, "alumni-medium.ttf", BASE_SIZE);
        load(resources, Face.META, "inter.ttf", BASE_SIZE);
        load(resources, Face.INVENTORY, "inter.ttf", 5.5f);
    }

    private void load(ResourceManager resources, Face face, String path, float size) {
        try {
            // STB sizes by ascender minus descender; COINT sizes use the font's em square.
            // Ratios come from the bundled TTF hhea/head tables, and also apply to item counts.
            float emRatio = path.startsWith("alumni-") ? 1.2f : 2478f / 2048f;
            var provider = new TrueTypeGlyphProviderDefinition(CointOneBlock.id(path), size * emRatio, 2,
                    TrueTypeGlyphProviderDefinition.Shift.NONE, "").unpack().left().orElseThrow().load(resources);
            var set = new FontSet(Minecraft.getInstance().getTextureManager(), CointOneBlock.id("ui/" + face.name().toLowerCase(java.util.Locale.ROOT)));
            set.reload(List.of(provider, new AllMissingGlyphProvider()));
            sets.put(face, set);
            fonts.put(face, new Font(id -> set, false));
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot load CointOneBlock interface font " + path, exception);
        }
    }

    public static Font font(Face face) {
        Font result = INSTANCE.fonts.get(face);
        if (result == null) throw new IllegalStateException("CointOneBlock fonts have not been reloaded");
        return result;
    }

    private static Face selected(Face face) {
        return face != Face.META && face != Face.INVENTORY && ClientOptions.FONT_FAMILY.get().equals("inter") ? Face.META : face;
    }

    private static float scale(Face face, float size) {
        float family = selected(face) == Face.META && face != Face.META ? 0.92f : 1;
        return size / BASE_SIZE * ClientOptions.FONT_SCALE.get().floatValue() * family;
    }

    public static float width(Face face, String value, float size) {
        return font(selected(face)).width(value) * scale(face, size);
    }

    static float metadataScale(float size) { return scale(Face.META, size); }

    static void metadataLine(GuiGraphics graphics, FormattedCharSequence text, float x, float y, float size, int color) {
        float scale = metadataScale(size);
        graphics.pose().pushPose();
        graphics.pose().translate(x, y - (BASE_SIZE * (1984 - 1490) / 2048f - 3) * scale, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font(Face.META), text, 0, 0, color, false);
        graphics.pose().popPose();
    }

    public static String fit(Face face, String value, float size, float maxWidth) {
        if (width(face, value, size) <= maxWidth) return value;
        float scale = scale(face, size);
        Font font = font(selected(face));
        return font.plainSubstrByWidth(value, Math.max(0, (int) (maxWidth / scale) - font.width("…"))) + "…";
    }

    public static void draw(GuiGraphics graphics, Face face, String value, float x, float y, float size, int color, float maxWidth) {
        value = fit(face, value, size, maxWidth);
        float scale = scale(face, size);
        graphics.pose().pushPose();
        // TTF glyphs already include their ascender; BakedGlyph subtracts three units.
        // Align the cap-height top to the design coordinate rather than adding a second baseline.
        float capInset = selected(face) == Face.META ? (1984 - 1490) / 2048f : (900 - 591) / 1000f;
        graphics.pose().translate(x, y - (BASE_SIZE * capInset - 3) * scale, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font(selected(face)), value, 0, 0, color, false);
        graphics.pose().popPose();
    }

    public static void center(GuiGraphics graphics, Face face, String value, float cx, float y, float size, int color, float maxWidth) {
        value = fit(face, value, size, maxWidth);
        draw(graphics, face, value, cx - width(face, value, size) / 2, y, size, color, maxWidth);
    }

    private CointFonts() {}
}
