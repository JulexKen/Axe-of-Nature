package com.axeofnature.network;

import com.axeofnature.AxeOfNature;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public class NetworkHandler {
    private static final String PROTOCOL_VERSION = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(AxeOfNature.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    public static void register() {
        int id = 0;
        // 0: клиент → сервер: запрос взмаха
        CHANNEL.registerMessage(id++, ClientSlashPacket.class,
                ClientSlashPacket::encode, ClientSlashPacket::decode, ClientSlashPacket::handle);
        // 1: сервер → клиент: синхронизация вихря
        CHANNEL.registerMessage(id++, WhirlwindSyncPacket.class,
                WhirlwindSyncPacket::encode, WhirlwindSyncPacket::decode, WhirlwindSyncPacket::handle);
        // Новый пакет захвата
        CHANNEL.registerMessage(id++, ClientGrabPacket.class,
                ClientGrabPacket::encode, ClientGrabPacket::decode, ClientGrabPacket::handle);
    }
}