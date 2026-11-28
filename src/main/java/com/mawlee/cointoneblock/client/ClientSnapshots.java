package com.mawlee.cointoneblock.client;

import com.mawlee.cointoneblock.menu.GeneratorMenu;
import com.mawlee.cointoneblock.network.ModNetwork;
import net.minecraft.client.Minecraft;

public final class ClientSnapshots {
    public static void accept(ModNetwork.Snapshot packet) {
        var player = Minecraft.getInstance().player;
        if (player != null && player.containerMenu instanceof GeneratorMenu menu && menu.containerId == packet.containerId()) {
            menu.acceptSnapshot(packet.data());
        }
    }

    private ClientSnapshots() {}
}
