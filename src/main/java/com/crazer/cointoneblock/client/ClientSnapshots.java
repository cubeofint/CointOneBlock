package com.crazer.cointoneblock.client;

import com.crazer.cointoneblock.menu.GeneratorMenu;
import com.crazer.cointoneblock.network.ModNetwork;
import net.minecraft.client.Minecraft;

public final class ClientSnapshots {
    public static void accept(ModNetwork.Snapshot packet) {
        var player = Minecraft.getInstance().player;
        if (player != null && player.containerMenu instanceof GeneratorMenu menu && menu.containerId == packet.containerId()) {
            menu.acceptSnapshot(packet.data());
        }
    }

    public static void accept(ModNetwork.Catalog packet) {
        var player = Minecraft.getInstance().player;
        if (player != null && player.containerMenu instanceof GeneratorMenu menu && menu.containerId == packet.containerId()) {
            menu.acceptCatalog(packet.data());
        }
    }

    private ClientSnapshots() {}
}
