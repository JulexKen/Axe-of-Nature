package com.axeofnature.network;

import com.axeofnature.whirlwind.WhirlwindManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class ClientGrabPacket {

    public ClientGrabPacket() {}

    public static void encode(ClientGrabPacket msg, FriendlyByteBuf buf) {}

    public static ClientGrabPacket decode(FriendlyByteBuf buf) {
        return new ClientGrabPacket();
    }

    public static void handle(ClientGrabPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) {
                WhirlwindManager.onGrabInput(player);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}