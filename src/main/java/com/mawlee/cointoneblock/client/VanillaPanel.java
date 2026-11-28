package com.mawlee.cointoneblock.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Container chrome matching CointCore's vanilla panels; Minecraft supplies the texture. */
final class VanillaPanel {
    private static final ResourceLocation TEXTURE = new ResourceLocation("minecraft", "textures/gui/container/generic_54.png");

    static void draw(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.fill(x + 4, y + 4, x + width - 4, y + height - 4, 0xFFC6C6C6);
        graphics.blit(TEXTURE, x, y, 0, 0, 4, 4);
        graphics.blit(TEXTURE, x + width - 4, y, 172, 0, 4, 4);
        graphics.blit(TEXTURE, x, y + height - 4, 0, 218, 4, 4);
        graphics.blit(TEXTURE, x + width - 4, y + height - 4, 172, 218, 4, 4);
        edge(graphics, x + 4, y, 4, 0, 168, 4, width - 8, 4);
        edge(graphics, x + 4, y + height - 4, 4, 218, 168, 4, width - 8, 4);
        edge(graphics, x, y + 4, 0, 3, 4, 1, 4, height - 8);
        edge(graphics, x + width - 4, y + 4, 172, 3, 4, 1, 4, height - 8);
    }

    private static void edge(GuiGraphics graphics, int x, int y, int u, int v, int sourceWidth,
                             int sourceHeight, int width, int height) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale((float) width / sourceWidth, (float) height / sourceHeight, 1);
        graphics.blit(TEXTURE, 0, 0, u, v, sourceWidth, sourceHeight);
        graphics.pose().popPose();
    }

    static void slot(GuiGraphics graphics, int x, int y) { graphics.blit(TEXTURE, x, y, 7, 17, 18, 18); }
    private VanillaPanel() {}
}
