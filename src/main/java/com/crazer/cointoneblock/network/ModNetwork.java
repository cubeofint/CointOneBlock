package com.crazer.cointoneblock.network;

import com.crazer.cointoneblock.CointOneBlock;
import com.crazer.cointoneblock.client.ClientSnapshots;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNetwork {
    private static final String PROTOCOL = "2";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            CointOneBlock.id("main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    public record Snapshot(int containerId, CompoundTag data) {
        private void encode(FriendlyByteBuf buffer) { buffer.writeVarInt(containerId); buffer.writeNbt(data); }
        private static Snapshot decode(FriendlyByteBuf buffer) {
            int id = buffer.readVarInt();
            CompoundTag data = buffer.readNbt();
            return new Snapshot(id, data == null ? new CompoundTag() : data);
        }
    }

    public record Catalog(int containerId, CompoundTag data) {
        private void encode(FriendlyByteBuf buffer) { buffer.writeVarInt(containerId); buffer.writeNbt(data); }
        private static Catalog decode(FriendlyByteBuf buffer) {
            int id = buffer.readVarInt();
            CompoundTag data = buffer.readNbt();
            return new Catalog(id, data == null ? new CompoundTag() : data);
        }
    }

    public static void register() {
        CHANNEL.messageBuilder(Snapshot.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Snapshot::encode).decoder(Snapshot::decode)
                .consumerMainThread((packet, context) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientSnapshots.accept(packet));
                    context.get().setPacketHandled(true);
                }).add();
        CHANNEL.messageBuilder(Catalog.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Catalog::encode).decoder(Catalog::decode)
                .consumerMainThread((packet, context) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientSnapshots.accept(packet));
                    context.get().setPacketHandled(true);
                }).add();
    }

    public static void sendSnapshot(ServerPlayer player, int id, CompoundTag data) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Snapshot(id, data));
    }

    public static void sendCatalog(ServerPlayer player, int id, CompoundTag data) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Catalog(id, data));
    }

    private ModNetwork() {}
}
