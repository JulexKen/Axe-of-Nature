package com.axeofnature.network;

import com.axeofnature.whirlwind.WhirlwindManager;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

public class WhirlwindSyncPacket {
    private final UUID playerId;
    private final boolean active;
    private final int charge;

    public WhirlwindSyncPacket(UUID playerId, boolean active, int charge) {
        this.playerId = playerId;
        this.active = active;
        this.charge = charge;
    }

    public static void encode(WhirlwindSyncPacket msg, FriendlyByteBuf buf) {
        buf.writeUUID(msg.playerId);
        buf.writeBoolean(msg.active);
        buf.writeInt(msg.charge);
    }

    public static WhirlwindSyncPacket decode(FriendlyByteBuf buf) {
        return new WhirlwindSyncPacket(buf.readUUID(), buf.readBoolean(), buf.readInt());
    }

    public static void handle(WhirlwindSyncPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
                Player player = Minecraft.getInstance().level.getPlayerByUUID(msg.playerId);
                if (player != null) {
                    ClientWhirlwindCache.setActive(player, msg.active);
                    ClientWhirlwindCache.setCharge(player, msg.charge);
                }
            });
        });
        ctx.get().setPacketHandled(true);
    }
}