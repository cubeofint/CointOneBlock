package com.crazer.cointoneblock.client;

import com.crazer.cointoneblock.menu.GeneratorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

public final class GeneratorScreen extends AbstractContainerScreen<GeneratorMenu> {
    private static final int TEXT = 0x404040;
    private Button pauseButton;

    public GeneratorScreen(GeneratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = GeneratorMenu.WIDTH;
        imageHeight = GeneratorMenu.HEIGHT;
        inventoryLabelX = 47;
        inventoryLabelY = 135;
    }

    @Override
    protected void init() {
        super.init();
        pauseButton = addRenderableWidget(Button.builder(Component.translatable("gui.cointoneblock.pause"), button -> {
            if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0);
        }).bounds(leftPos + 202, topPos + 23, 44, 18)
                .tooltip(Tooltip.create(Component.translatable("gui.cointoneblock.manage_hint"))).build());
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        CompoundTag data = menu.snapshot();
        pauseButton.active = data.getBoolean("manage");
        pauseButton.setMessage(Component.translatable(data.getBoolean("paused") ? "gui.cointoneblock.resume" : "gui.cointoneblock.pause"));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        tankTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        VanillaPanel.draw(graphics, leftPos, topPos, imageWidth, imageHeight);
        for (var slot : menu.slots) VanillaPanel.slot(graphics, leftPos + slot.x - 1, topPos + slot.y - 1);
        CompoundTag data = menu.snapshot();
        draw(graphics, title, 9, 7, 238, TEXT);
        draw(graphics, component(data.getString("stage"), "gui.cointoneblock.loading"), 9, 25, 187, TEXT);

        long mined = data.getLong("mined");
        long next = data.contains("next") ? data.getLong("next") : 0;
        long start = data.getLong("start");
        float progress = next < 0 ? 1 : next <= start ? 0 : Mth.clamp((float) (((double) mined - start) / ((double) next - start)), 0, 1);
        graphics.fill(leftPos + 9, topPos + 44, leftPos + 247, topPos + 51, 0xFF555555);
        graphics.fill(leftPos + 10, topPos + 45, leftPos + 10 + (int) (236 * progress), topPos + 50, 0xFF5A9944);
        draw(graphics, next < 0 ? Component.translatable("gui.cointoneblock.complete", mined)
                : Component.translatable("gui.cointoneblock.progress", mined, next), 9, 54, 238, TEXT);

        String status = data.getString("status");
        if (status.isBlank()) status = "starting";
        int statusColor = status.equals("ready") ? 0x2E6D23 : status.equals("paused") ? TEXT : 0x9B441C;
        draw(graphics, Component.translatable("status.cointoneblock." + status), 9, 67, 238, statusColor);

        VanillaPanel.slot(graphics, leftPos + 9, topPos + 79);
        ResourceLocation output = ResourceLocation.tryParse(data.getString("output"));
        var block = output == null ? null : ForgeRegistries.BLOCKS.getValue(output);
        ItemStack stack = block == null ? ItemStack.EMPTY : new ItemStack(block);
        if (!stack.isEmpty()) graphics.renderItem(stack, leftPos + 10, topPos + 80);
        draw(graphics, stack.isEmpty() ? Component.translatable("gui.cointoneblock.waiting") : stack.getHoverName(), 33, 83, 214, TEXT);
        draw(graphics, Component.translatable("gui.cointoneblock.fluids"), 9, 98, 112, TEXT);
        draw(graphics, Component.translatable("gui.cointoneblock.gases"), 135, 98, 112, TEXT);
        renderTanks(graphics, data.getList("fluids", Tag.TAG_COMPOUND), 9, false);
        renderTanks(graphics, data.getList("gases", Tag.TAG_COMPOUND), 135, true);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXT, false);
    }

    private void renderTanks(GuiGraphics graphics, ListTag tanks, int x, boolean gas) {
        for (int index = 0; index < 4; index++) {
            CompoundTag tank = index < tanks.size() ? tanks.getCompound(index) : new CompoundTag();
            int left = leftPos + x + index * 29;
            int top = topPos + 110;
            graphics.fill(left, top, left + 25, top + 21, 0xFF555555);
            graphics.fill(left + 1, top + 1, left + 24, top + 20, 0xFF8B8B8B);
            long amount = tank.getLong("amount");
            long capacity = tank.getLong("capacity");
            int height = capacity <= 0 ? 0 : (int) Math.min(19, amount * 19 / capacity);
            if (amount > 0) height = Math.max(1, height);
            int color = tank.getInt("color") | 0xFF000000;
            if (!gas) {
                ResourceLocation id = ResourceLocation.tryParse(tank.getString("id"));
                if (id != null && ForgeRegistries.FLUIDS.containsKey(id)) {
                    color = IClientFluidTypeExtensions.of(ForgeRegistries.FLUIDS.getValue(id)).getTintColor() | 0xFF000000;
                }
            }
            if (height > 0) graphics.fill(left + 1, top + 20 - height, left + 24, top + 20, color);
        }
    }

    private void tankTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        CompoundTag data = menu.snapshot();
        for (int section = 0; section < 2; section++) {
            ListTag tanks = data.getList(section == 0 ? "fluids" : "gases", Tag.TAG_COMPOUND);
            int sectionX = section == 0 ? 9 : 135;
            for (int index = 0; index < 4; index++) {
                if (!isHovering(sectionX + index * 29, 110, 25, 21, mouseX, mouseY)) continue;
                List<Component> lines = new ArrayList<>();
                if (section == 1 && !data.getBoolean("mekanism")) {
                    lines.add(Component.translatable("gui.cointoneblock.mekanism_hint"));
                } else {
                    CompoundTag tank = index < tanks.size() ? tanks.getCompound(index) : new CompoundTag();
                    lines.add(component(tank.getString("name"), "gui.cointoneblock.empty"));
                    lines.add(Component.translatable("gui.cointoneblock.amount", tank.getLong("amount"),
                            tank.contains("capacity") ? tank.getLong("capacity") : 32_000));
                    lines.add(Component.translatable(section == 0 ? "gui.cointoneblock.fluid_hint" : "gui.cointoneblock.gas_hint"));
                    if (minecraft.options.advancedItemTooltips && tank.contains("id")) lines.add(Component.literal(tank.getString("id")));
                }
                graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
                return;
            }
        }
    }

    private void draw(GuiGraphics graphics, Component text, int x, int y, int maxWidth, int color) {
        String value = text.getString();
        if (font.width(value) > maxWidth) value = font.plainSubstrByWidth(value, maxWidth - font.width("…")) + "…";
        graphics.drawString(font, value, leftPos + x, topPos + y, color, false);
    }

    private static Component component(String json, String fallback) {
        if (json.isBlank()) return Component.translatable(fallback);
        try {
            Component component = Component.Serializer.fromJson(json);
            return component == null ? Component.translatable(fallback) : component;
        } catch (RuntimeException ignored) { return Component.translatable(fallback); }
    }
}
