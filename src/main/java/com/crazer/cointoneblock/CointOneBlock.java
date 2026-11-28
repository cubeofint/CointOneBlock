package com.crazer.cointoneblock;

import com.crazer.cointoneblock.data.StageCatalog;
import com.crazer.cointoneblock.network.ModNetwork;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(CointOneBlock.MOD_ID)
public final class CointOneBlock {
    public static final String MOD_ID = "cointoneblock";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CointOneBlock() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, ClientOptions.SPEC);
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModContent.BLOCKS.register(bus);
        ModContent.ITEMS.register(bus);
        ModContent.BLOCK_ENTITIES.register(bus);
        ModContent.MENUS.register(bus);
        bus.addListener(this::creativeTab);
        MinecraftForge.EVENT_BUS.addListener(this::reloadListeners);
        MinecraftForge.EVENT_BUS.addListener(this::commands);
        ModNetwork.register();
    }

    public static ResourceLocation id(String path) { return new ResourceLocation(MOD_ID, path); }

    private void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(ModContent.GENERATOR_ITEM);
            event.accept(ModContent.FLUID_GENERATOR_ITEM);
            event.accept(ModContent.GAS_GENERATOR_ITEM);
        }
    }

    private void reloadListeners(AddReloadListenerEvent event) { event.addListener(new StageCatalog()); }
    private void commands(RegisterCommandsEvent event) { ModCommands.register(event.getDispatcher()); }
}
