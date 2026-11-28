package com.crazer.cointoneblock.client;

import com.crazer.cointoneblock.ClientOptions;
import com.crazer.cointoneblock.core.GenerationOdds;
import com.crazer.cointoneblock.menu.GeneratorMenu;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.registries.ForgeRegistries;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import static com.crazer.cointoneblock.client.CointFonts.Face.*;
import static com.crazer.cointoneblock.client.CointUi.*;

/** Layout lives on the 1920 x 1080 COINT artboard, fitted with one uniform scale. */
public final class GeneratorScreen extends AbstractContainerScreen<GeneratorMenu> {
    private enum View { CONTENT, OUTPUT, INVENTORY }
    private record Control(Rect rect, boolean enabled, Runnable action) {}
    private static final Rect SEARCH = new Rect(806, 249, 310, 38);
    private static final float GRID_Y = 302, CARD_W = (CONTENT - 48) / 5f, CARD_H = 140, GAP = 12;
    private final UiSearch search = new UiSearch(SEARCH);
    private final UiTooltip tooltip = new UiTooltip();
    private final List<Control> controls = new ArrayList<>();
    private final Map<String, Float> hovers = new HashMap<>();
    private List<UiCatalog.Stage> stages = List.of();
    private View view = View.CONTENT;
    private UiCatalog.Kind kind = UiCatalog.Kind.BLOCK;
    private int catalogVersion = -1, selectedStage = -1, scrollRow;
    private String selectedStageId = "";
    private boolean followCurrent = true, inventoryGesture, searchGesture;
    private float designScale, originX, originY, frameStep;
    private double designMouseX, designMouseY;
    private long previousFrame, changedPage;
    private int accent = CYAN;

    public GeneratorScreen(GeneratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = GeneratorMenu.WIDTH;
        imageHeight = GeneratorMenu.HEIGHT;
    }
    @Override protected void init() {
        super.init();
        leftPos = topPos = 0;
        designScale = Math.min(width / 1920f, height / 1080f);
        originX = (width - WIDTH * designScale) / 2;
        originY = (height - HEIGHT * designScale) / 2;
        menu.setInventoryVisible(view == View.INVENTORY);
        changedPage = Util.getMillis();
    }
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        long now = Util.getMillis();
        font = CointFonts.font(INVENTORY);
        frameStep = Math.min(1, Math.max(0, now - previousFrame) / 120f);
        previousFrame = now;
        designMouseX = (mouseX - originX) / designScale;
        designMouseY = (mouseY - originY) / designScale;
        updateCatalog();
        controls.clear(); tooltip.begin();
        g.fill(0, 0, width, height, alpha(PANEL, 0xAA));
        g.pose().pushPose();
        g.pose().translate(originX, originY, 0);
        g.pose().scale(designScale * 3, designScale * 3, 1);
        super.render(g, (int) ((mouseX - originX) / (designScale * 3)), (int) ((mouseY - originY) / (designScale * 3)), partialTick);
        g.pose().scale(1 / 3f, 1 / 3f, 1);
        if (view == View.INVENTORY && menu.getCarried().isEmpty() && hoveredSlot != null && hoveredSlot.hasItem())
            tooltip.offer("slot:" + hoveredSlot.index, getTooltipFromContainerItem(hoveredSlot.getItem()));
        tooltip.draw(g, designMouseX, designMouseY, accent, now, -originX / designScale, -originY / designScale,
                (width - originX) / designScale, (height - originY) / designScale);
        g.flush(); g.pose().popPose();
    }
    @Override protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.pose().pushPose(); g.pose().scale(1 / 3f, 1 / 3f, 1);
        long now = Util.getMillis();
        accent = view == View.CONTENT ? CYAN : view == View.OUTPUT ? MINT : BLUE;
        for (int i = 5; i > 0; i--) rounded(g, -i * 3, -i * 2 + 8, WIDTH + i * 6, HEIGHT + i * 4, 31.5f + i * 3, 0x0D000000, 0x0D000000);
        surface(g, 0, 0, WIDTH, HEIGHT, 31.5f, PANEL_TOP, EDGE, PANEL, PANEL, 1);
        if (ClientOptions.AMBIENT_FX.get()) {
            double time = Math.floor(now / (1000.0 / 30)) * (1000.0 / 30) / 24000 * Math.PI * 2;
            rounded(g, 590 + (float) Math.sin(time) * 28, 12, 230, 120, 60, alpha(accent, 9), alpha(accent, 0));
        }
        header(g);
        if (ClientOptions.PAGE_ANIMATION.get() && ClientOptions.MOTION_FX.get() && now - changedPage < 220) {
            float p = (now - changedPage) / 220f;
            rounded(g, PAD, 151, CONTENT * (1 - (1 - p) * (1 - p)), 1, .5f, alpha(accent, 0x66), alpha(accent, 0x66));
        } else rounded(g, PAD, 151, CONTENT, 1, .5f, SEPARATOR, SEPARATOR);
        switch (view) {
            case CONTENT -> content(g);
            case OUTPUT -> output(g);
            case INVENTORY -> inventory(g);
        }
        g.flush(); g.pose().popPose();
    }
    @Override protected void renderLabels(GuiGraphics g, int x, int y) { }
    @Override protected void renderTooltip(GuiGraphics g, int x, int y) { }
    @Override public int getSlotColor(int index) { return alpha(accent, 0x33); }

    private void updateCatalog() {
        try { kind = UiCatalog.Kind.valueOf(menu.snapshot().getString("mode")); }
        catch (IllegalArgumentException ignored) { kind = UiCatalog.Kind.BLOCK; }
        if (catalogVersion != menu.catalogVersion()) {
            stages = UiCatalog.read(menu.catalog()); catalogVersion = menu.catalogVersion(); selectedStage = -1;
            for (int i = 0; i < stages.size(); i++) if (stages.get(i).id().equals(selectedStageId)) selectedStage = i;
            scrollRow = 0;
        }
        if (followCurrent || selectedStage < 0) {
            String id = menu.snapshot().getString("stage_id");
            for (int i = 0; i < stages.size(); i++) if (stages.get(i).id().equals(id)) {
                if (selectedStage != i) scrollRow = 0;
                selectedStage = i; selectedStageId = id;
            }
        }
        if (selectedStage >= stages.size()) selectedStage = stages.size() - 1;
    }
    private void header(GuiGraphics g) {
        var data = menu.snapshot();
        text(g, META, "COINT", 30, 18, 12, MUTED, 200);
        text(g, TITLE, tr("gui.cointoneblock.title." + kindKey()), 30, 35, 33, WHITE, 460);
        String stage = UiCatalog.component(data.getString("stage"), tr("gui.cointoneblock.loading")).getString();
        text(g, BODY, stage + "  /  " + tr("gui.cointoneblock.counter", number(data.getLong("mined"))), 30, 72, 17, MUTED, 500);
        String status = data.getString("status"); if (status.isBlank()) status = "starting";
        rounded(g, 570, 33, 8, 8, 4, status.equals("ready") ? GREEN : DIM, status.equals("ready") ? GREEN : DIM);
        text(g, BODY, tr("status.cointoneblock." + status), 590, 27, 18, TEXT, 300);
        button(g, "pause", new Rect(914, 26, 148, 40), tr(data.getBoolean("paused") ? "gui.cointoneblock.resume" : "gui.cointoneblock.pause"),
                data.getBoolean("manage"), false, data.getBoolean("paused") ? "play" : "pause", () -> {
                    if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0);
                }, List.of(Component.translatable("gui.cointoneblock.manage_hint")));
        button(g, "close", new Rect(1076, 26, 40, 40), "", true, false, "close", this::onClose, List.of(Component.translatable("gui.cointoneblock.close")));
        String[] labels = {"contents", "output", "inventory"};
        for (int i = 0; i < View.values().length; i++) {
            View next = View.values()[i]; Rect rect = new Rect(30 + i * 192, 91, 180, 50);
            if (view == next) glow(g, rect, accent, 1);
            button(g, "tab:" + i, rect, tr("gui.cointoneblock." + labels[i]), true, view == next, "", () -> selectView(next), List.of());
        }
        long mined = data.getLong("mined"), next = data.contains("next") ? data.getLong("next") : 0, start = data.getLong("start");
        double progress = next < 0 ? 1 : next <= start ? 0 : Mth.clamp(((double) mined - start) / ((double) next - start), 0, 1);
        text(g, META, next < 0 ? tr("gui.cointoneblock.all_stages") : tr("gui.cointoneblock.until_next", number(Math.max(0, next - mined))), 650, 102, 13, MUTED, 375);
        right(g, META, Math.round(progress * 100) + "%", 1116, 101, 15, DIM, 80);
        bar(g, 650, 128, 466, 5, progress, accent);
    }
    private void content(GuiGraphics g) {
        if (selectedStage < 0 || selectedStage >= stages.size()) { empty(g, tr("gui.cointoneblock.loading"), ""); return; }
        var stage = stages.get(selectedStage);
        card(g, 30, 165, CONTENT, 72);
        button(g, "previous-stage", new Rect(46, 181, 40, 40), "", selectedStage > 0, false, "left", () -> selectStage(selectedStage - 1), List.of());
        text(g, TITLE, stage.name().getString(), 102, 178, 25, WHITE, 230);
        text(g, META, tr("gui.cointoneblock.stage_index", selectedStage + 1, stages.size()), 102, 209, 12, MUTED, 230);
        button(g, "next-stage", new Rect(350, 181, 40, 40), "", selectedStage + 1 < stages.size(), false, "right", () -> selectStage(selectedStage + 1), List.of());
        text(g, META, tr("gui.cointoneblock.opens_at", number(stage.start())), 418, 192, 14, DIM, 285);
        boolean current = stage.id().equals(menu.snapshot().getString("stage_id"));
        boolean locked = stage.start() > menu.snapshot().getLong("mined");
        pill(g, tr("gui.cointoneblock." + (current ? "current" : locked ? "preview" : "unlocked")), 720, 187, 170, current ? accent : EDGE);
        button(g, "current-stage", new Rect(916, 181, 184, 40), tr("gui.cointoneblock.to_current"), !current, false, "", () -> {
            followCurrent = true; scrollRow = 0; updateCatalog();
        }, List.of());
        var entries = stage.filter(kind, search.value());
        pill(g, tr("gui.cointoneblock.kind." + kindKey()), 30, 253, 142, EDGE);
        text(g, BODY, tr("gui.cointoneblock.found", entries.size()), 188, 260, 18, MUTED, 205);
        text(g, META, tr("gui.cointoneblock.per_cycle"), 418, 263, 13, DIM, 350);
        search.draw(g, tr("gui.cointoneblock.search"), accent, Util.getMillis());
        if (entries.isEmpty()) empty(g, tr(search.value().isEmpty() ? "gui.cointoneblock.no_resources" : "gui.cointoneblock.no_results"),
                tr(kind == UiCatalog.Kind.GAS && !menu.snapshot().getBoolean("mekanism") ? "gui.cointoneblock.mekanism_hint" : "gui.cointoneblock.search_hint"));
        else {
            int rows = (entries.size() + 4) / 5;
            scrollRow = Mth.clamp(scrollRow, 0, Math.max(0, rows - 2));
            for (int i = 0; i < 10 && scrollRow * 5 + i < entries.size(); i++)
                resourceCard(g, entries.get(scrollRow * 5 + i), PAD + (i % 5) * (CARD_W + GAP), GRID_Y + (i / 5) * (CARD_H + GAP));
            if (rows > 2) {
                float height = CARD_H * 2 + GAP, thumb = height * 2 / rows;
                rounded(g, 1124, GRID_Y, 3, height, 1.5f, TRACK, TRACK);
                rounded(g, 1124, GRID_Y + (height - thumb) * scrollRow / (rows - 2), 3, thumb, 1.5f, DIM, DIM);
            }
            text(g, META, tr("gui.cointoneblock.range", scrollRow * 5 + 1, Math.min(entries.size(), scrollRow * 5 + 10), entries.size()), 876, 617, 12, DIM, 140);
            button(g, "previous-row", new Rect(1038, 608, 32, 32), "", scrollRow > 0, false, "left", () -> scrollRow--, List.of());
            button(g, "next-row", new Rect(1084, 608, 32, 32), "", scrollRow + 2 < rows, false, "right", () -> scrollRow++, List.of());
        }
        text(g, META, tr("gui.cointoneblock.odds_hint"), 30, 617, 12, MUTED, 820);
    }
    private void resourceCard(GuiGraphics g, UiCatalog.Entry entry, float x, float y) {
        Rect rect = new Rect(x, y, CARD_W, CARD_H);
        String key = "resource:" + entry.id() + ":" + entry.amount();
        float hover = hover(key, rect.contains(designMouseX, designMouseY));
        surface(g, x, y, CARD_W, CARD_H, 14, mix(EDGE, accent, hover), mix(EDGE, accent, hover), CARD_TOP, CARD_BOTTOM, 1);
        text(g, META, tr("gui.cointoneblock.chance"), x + 14, y + 12, 11, MUTED, CARD_W - 86);
        String odds = GenerationOdds.percent(entry.weight(), entry.total());
        String value = odds.substring(0, odds.length() - 1);
        float oddsSize = Math.min(36, 36 * (CARD_W - 102) / CointFonts.width(TITLE, value, 36));
        text(g, TITLE, value, x + 14, y + 28, oddsSize, WHITE, CARD_W - 102);
        text(g, META, "%", x + 18 + CointFonts.width(TITLE, value, oddsSize), y + 31, 18, DIM, 24);
        resourceIcon(g, entry.kind(), entry.id(), entry.texture(), entry.color(), entry.icon(), x + CARD_W - 72, y + 15, 54);
        text(g, TITLE, entry.name().getString(), x + 14, y + 83, 20, TEXT, CARD_W - 28);
        text(g, META, entry.kind() == UiCatalog.Kind.BLOCK ? tr("gui.cointoneblock.one_block") : tr("gui.cointoneblock.resource_amount", number(entry.amount())), x + 14, y + 115, 12, DIM, CARD_W - 28);
        if (rect.contains(designMouseX, designMouseY)) tooltip.offer(key, List.of(entry.name(),
                Component.translatable("gui.cointoneblock.exact_chance", GenerationOdds.percent(entry.weight(), entry.total())),
                Component.translatable("gui.cointoneblock.weight", entry.weight(), entry.total()), Component.literal(entry.id())));
    }
    private void output(GuiGraphics g) {
        text(g, TITLE, tr("gui.cointoneblock.world_output"), 30, 173, 28, WHITE, CONTENT);
        text(g, BODY, tr("gui.cointoneblock.world_hint." + kindKey()), 30, 212, 19, MUTED, CONTENT);
        outputCard(g, 30, 259, 528, 332);
        card(g, 578, 259, 538, 332);
        text(g, TITLE, tr("gui.cointoneblock.how_it_works"), 598, 281, 25, WHITE, 498);
        String[] keys = {kindKey(), "replace", "progress"};
        for (int i = 0; i < keys.length; i++) {
            pill(g, String.valueOf(i + 1), 600, 331 + i * 74, 32, EDGE);
            text(g, BODY, tr("gui.cointoneblock.step." + keys[i]), 650, 337 + i * 74, 19, TEXT, 440);
        }
        text(g, META, tr("gui.cointoneblock.independent"), 30, 617, 13, MUTED, CONTENT);
    }
    private void outputCard(GuiGraphics g, float x, float y, float w, float h) {
        card(g, x, y, w, h);
        var data = menu.snapshot();
        String id = data.getString("output");
        CompoundTag resource = data.getCompound("world_resource");
        ItemStack stack = blockStack(id);
        boolean hasResource = kind != UiCatalog.Kind.BLOCK && resource.contains("id");
        boolean present = kind == UiCatalog.Kind.BLOCK ? !stack.isEmpty() : hasResource;
        text(g, META, tr("gui.cointoneblock.above_generator"), x + 20, y + 20, 12, MUTED, w - 40);
        if (present) {
            resourceIcon(g, kind, hasResource ? resource.getString("id") : id, resource.getString("texture"), resource.getInt("color"), stack, x + (w - 96) / 2, y + 66, 96);
            String name = hasResource ? UiCatalog.component(resource.getString("name"), resource.getString("id")).getString() : stack.getHoverName().getString();
            CointFonts.center(g, TITLE, name, x + w / 2, y + 187, 28, WHITE, w - 40);
            String amount = kind == UiCatalog.Kind.FLUID ? tr("gui.cointoneblock." + (resource.getBoolean("source") ? "source" : "flowing"))
                    : hasResource ? tr("gui.cointoneblock.output_amount", number(resource.getLong("amount"))) : tr("gui.cointoneblock.one_block");
            CointFonts.center(g, META, amount, x + w / 2, y + 228, 15, DIM, w - 40);
            if (new Rect(x, y, w, h).contains(designMouseX, designMouseY)) tooltip.offer("output:" + id, List.of(Component.literal(name),
                    Component.translatable("gui.cointoneblock.world_hint." + kindKey()), Component.literal(hasResource ? resource.getString("id") : id)));
        } else {
            icon(g, "grid", x + w / 2 - 20, y + 91, 40, MUTED);
            CointFonts.center(g, TITLE, tr("gui.cointoneblock.waiting"), x + w / 2, y + 188, 25, TEXT, w - 40);
            CointFonts.center(g, BODY, tr("status.cointoneblock." + (data.getString("status").isBlank() ? "starting" : data.getString("status"))), x + w / 2, y + 229, 19, MUTED, w - 40);
        }
        bar(g, x + 20, y + h - 27, w - 40, 5, hasResource && resource.getLong("capacity") > 0 ? (double) resource.getLong("amount") / resource.getLong("capacity") : present ? 1 : 0, accent);
    }
    private void inventory(GuiGraphics g) {
        text(g, TITLE, playerInventoryTitle.getString(), 30, 173, 28, WHITE, CONTENT);
        text(g, BODY, tr("gui.cointoneblock.inventory_hint"), 30, 212, 19, MUTED, CONTENT);
        card(g, 74, 280, 512, 288);
        text(g, META, playerInventoryTitle.getString(), 90, 294, 12, MUTED, 460);
        for (var slot : menu.slots) surface(g, slot.x * 3 - 2, slot.y * 3 - 2, 52, 52, 10, EDGE, EDGE, INNER, INNER, 1);
        outputCard(g, 650, 259, 466, 332);
        text(g, META, tr("gui.cointoneblock.independent"), 30, 617, 13, MUTED, CONTENT);
    }
    private void resourceIcon(GuiGraphics g, UiCatalog.Kind type, String id, String texture, int color, ItemStack stack, float x, float y, float size) {
        if (type == UiCatalog.Kind.BLOCK) {
            if (!stack.isEmpty()) { g.pose().pushPose(); g.pose().translate(x, y, 100); g.pose().scale(size / 16, size / 16, 1); g.renderItem(stack, 0, 0); g.flush(); g.pose().popPose(); }
            return;
        }
        ResourceLocation spriteId = ResourceLocation.tryParse(texture), resourceId = ResourceLocation.tryParse(id);
        int tint = color | 0xFF000000;
        if (type == UiCatalog.Kind.FLUID && resourceId != null && ForgeRegistries.FLUIDS.containsKey(resourceId)) {
            var extension = IClientFluidTypeExtensions.of(ForgeRegistries.FLUIDS.getValue(resourceId));
            spriteId = extension.getStillTexture(); tint = extension.getTintColor() | 0xFF000000;
        }
        rounded(g, x, y, size, size, 10, INNER, INNER);
        if (spriteId != null) {
            var sprite = minecraft.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(spriteId);
            g.blit((int) (x + 5), (int) (y + 5), 100, (int) (size - 10), (int) (size - 10), sprite,
                    (tint >> 16 & 255) / 255f, (tint >> 8 & 255) / 255f, (tint & 255) / 255f, 1);
        } else icon(g, "grid", x + size * .25f, y + size * .25f, size * .5f, DIM);
    }
    private void button(GuiGraphics g, String id, Rect rect, String label, boolean enabled, boolean active, String icon, Runnable action, List<Component> hint) {
        controls.add(new Control(rect, enabled, action));
        boolean over = rect.contains(designMouseX, designMouseY);
        float hover = hover(id, over && enabled);
        int edge = active ? accent : id.equals("close") ? CONTROL_EDGE : mix(IDLE_EDGE, CONTROL_EDGE, hover);
        int idle = id.equals("close") ? CLOSE_FILL : IDLE;
        surface(g, rect.x(), rect.y(), rect.w(), rect.h(), 10, edge, edge, active ? PRIMARY_TOP : idle, active ? PRIMARY_BOTTOM : idle, active ? 1.5f : 1);
        int color = enabled ? WHITE : MUTED;
        if (!icon.isEmpty()) CointUi.icon(g, icon, rect.x() + (label.isEmpty() ? (rect.w() - 20) / 2 : 15), rect.y() + (rect.h() - 20) / 2, 20, color);
        if (!label.isEmpty()) CointFonts.center(g, TITLE, label, rect.x() + rect.w() / 2 + (icon.isEmpty() ? 0 : 10), rect.y() + (rect.h() - 20) / 2, 19, color, rect.w() - (icon.isEmpty() ? 20 : 52));
        if (over && !hint.isEmpty()) tooltip.offer("control:" + id, hint);
    }
    private float hover(String id, boolean over) {
        float next = ClientOptions.MOTION_FX.get() ? Mth.lerp(frameStep, hovers.getOrDefault(id, 0f), over ? 1 : 0) : over ? 1 : 0;
        hovers.put(id, next); return next;
    }
    private void pill(GuiGraphics g, String value, float x, float y, float w, int edge) {
        surface(g, x, y, w, 30, 10, edge, edge, INNER, INNER, 1);
        CointFonts.center(g, TITLE, value, x + w / 2, y + 6, 17, TEXT, w - 16);
    }
    private void empty(GuiGraphics g, String title, String subtitle) {
        CointFonts.center(g, TITLE, title, WIDTH / 2f, 400, 29, TEXT, 900);
        CointFonts.center(g, BODY, subtitle, WIDTH / 2f, 447, 20, MUTED, 900);
    }
    private static void text(GuiGraphics g, CointFonts.Face face, String value, float x, float y, float size, int color, float width) { CointFonts.draw(g, face, value, x, y, size, color, width); }
    private static void right(GuiGraphics g, CointFonts.Face face, String value, float x, float y, float size, int color, float width) {
        value = CointFonts.fit(face, value, size, width); text(g, face, value, x - CointFonts.width(face, value, size), y, size, color, width);
    }
    private static ItemStack blockStack(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id); var block = key == null ? null : ForgeRegistries.BLOCKS.getValue(key);
        return block == null ? ItemStack.EMPTY : new ItemStack(block);
    }
    private String kindKey() { return kind.name().toLowerCase(java.util.Locale.ROOT); }
    private static String number(long value) { return NumberFormat.getIntegerInstance().format(value); }
    private static String tr(String key, Object... args) { return Component.translatable(key, args).getString(); }
    private void selectView(View next) {
        if (view == next) return;
        view = next; menu.setInventoryVisible(next == View.INVENTORY); hoveredSlot = null; search.blur(); changedPage = Util.getMillis();
    }
    private void selectStage(int index) {
        if (index < 0 || index >= stages.size()) return;
        followCurrent = false; selectedStage = index; selectedStageId = stages.get(index).id(); scrollRow = 0; changedPage = Util.getMillis();
    }
    @Override public boolean mouseClicked(double x, double y, int button) {
        double dx = (x - originX) / designScale, dy = (y - originY) / designScale;
        if (button == 0 && menu.getCarried().isEmpty() && !isQuickCrafting) {
            if (view == View.CONTENT) {
                String before = search.value(); searchGesture = search.click(dx, dy);
                if (searchGesture) { if (!before.equals(search.value())) scrollRow = 0; return true; }
            }
            for (Control control : controls) if (control.rect.contains(dx, dy)) {
                if (control.enabled) { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1)); control.action.run(); }
                return true;
            }
        }
        if (view != View.INVENTORY) return false;
        inventoryGesture = true;
        return super.mouseClicked((x - originX) / (designScale * 3), (y - originY) / (designScale * 3), button);
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (searchGesture) { search.drag((x - originX) / designScale); return true; }
        return inventoryGesture && super.mouseDragged((x - originX) / (designScale * 3), (y - originY) / (designScale * 3), button, dx / (designScale * 3), dy / (designScale * 3));
    }
    @Override public boolean mouseReleased(double x, double y, int button) {
        searchGesture = false;
        if (!inventoryGesture) return true;
        inventoryGesture = false;
        return super.mouseReleased((x - originX) / (designScale * 3), (y - originY) / (designScale * 3), button);
    }
    @Override public boolean mouseScrolled(double x, double y, double delta) {
        if (view != View.CONTENT || selectedStage < 0 || !new Rect(30, GRID_Y, CONTENT, CARD_H * 2 + GAP).contains((x - originX) / designScale, (y - originY) / designScale)) return false;
        int rows = (stages.get(selectedStage).filter(kind, search.value()).size() + 4) / 5;
        scrollRow = Mth.clamp(scrollRow - (int) Math.signum(delta), 0, Math.max(0, rows - 2)); return true;
    }
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (view == View.CONTENT && search.focused()) {
            String before = search.value(); boolean result = search.key(key); if (!before.equals(search.value())) scrollRow = 0; return result;
        }
        return super.keyPressed(key, scan, modifiers);
    }
    @Override public boolean charTyped(char ch, int modifiers) {
        if (view == View.CONTENT && search.character(ch)) { scrollRow = 0; return true; }
        return super.charTyped(ch, modifiers);
    }
    @Override public boolean isPauseScreen() { return false; }
}
