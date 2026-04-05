package com.axeofnature.network;

import net.minecraft.world.entity.player.Player;
import java.util.concurrent.ConcurrentHashMap;

public class ClientWhirlwindCache {
    private static final ConcurrentHashMap<Player, Boolean> activeMap = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<Player, Integer> chargeMap = new ConcurrentHashMap<>();

    public static boolean isActive(Player player) {
        return activeMap.getOrDefault(player, false);
    }
    public static int getCharge(Player player) {
        return chargeMap.getOrDefault(player, 0);
    }
    public static void setActive(Player player, boolean active) {
        if (active) activeMap.put(player, true);
        else activeMap.remove(player);
    }
    public static void setCharge(Player player, int charge) {
        chargeMap.put(player, charge);
    }
}