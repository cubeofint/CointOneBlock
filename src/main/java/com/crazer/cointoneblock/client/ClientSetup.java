package com.crazer.cointoneblock.client;

import com.crazer.cointoneblock.CointOneBlock;
import com.crazer.cointoneblock.ModContent;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import com.crazer.cointoneblock.block.GasCloudBlockEntity;

@Mod.EventBusSubscriber(modid = CointOneBlock.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) { event.enqueueWork(() -> MenuScreens.register(ModContent.GENERATOR_MENU.get(), GeneratorScreen::new)); }
    @SubscribeEvent
    public static void reload(RegisterClientReloadListenersEvent event) { event.registerReloadListener(CointFonts.INSTANCE); }
    @SubscribeEvent
    public static void colors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tint) -> level != null && pos != null && level.getBlockEntity(pos) instanceof GasCloudBlockEntity cloud
                ? cloud.color() : 0xFFA9BEE2, ModContent.GAS_CLOUD.get());
    }
    private ClientSetup() {}
}
