package com.axeofnature.network;

import com.axeofnature.handler.NatureSlashHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class ClientSlashPacket {
    public ClientSlashPacket() {}

    public static void encode(ClientSlashPacket msg, FriendlyByteBuf buf) {}

    public static ClientSlashPacket decode(FriendlyByteBuf buf) {
        return new ClientSlashPacket();
    }

    public static void handle(ClientSlashPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) {
                NatureSlashHandler.triggerSlash(player, player.getMainHandItem());
            }
        });
        ctx.get().setPacketHandled(true);
    }
}