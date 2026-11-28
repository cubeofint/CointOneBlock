package com.crazer.cointoneblock.client;

import com.crazer.cointoneblock.CointOneBlock;
import com.crazer.cointoneblock.ModContent;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = CointOneBlock.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) { event.enqueueWork(() -> MenuScreens.register(ModContent.GENERATOR_MENU.get(), GeneratorScreen::new)); }
    private ClientSetup() {}
}
