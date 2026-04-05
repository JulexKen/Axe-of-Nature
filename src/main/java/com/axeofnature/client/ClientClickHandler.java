package com.axeofnature.client;

import com.axeofnature.AxeOfNature;
import com.axeofnature.init.ItemInit;
import com.axeofnature.network.ClientGrabPacket;
import com.axeofnature.network.ClientSlashPacket;
import com.axeofnature.network.ClientWhirlwindCache;
import com.axeofnature.network.NetworkHandler;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = AxeOfNature.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class ClientClickHandler {

    @SubscribeEvent
    public static void onLeftClick(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        boolean hasAxe = mc.player.getMainHandItem().getItem() == ItemInit.AXE_OF_NATURE.get();
        if (!hasAxe) return;

        // Отменяем стандартную атаку (чтобы не ломать блоки и не бить мобов)
        event.setCanceled(true);

        if (ClientWhirlwindCache.isActive(mc.player)) {
            // Вихрь активен – отправляем пакет захвата
            NetworkHandler.CHANNEL.sendToServer(new ClientGrabPacket());
        } else {
            // Обычный взмах
            NetworkHandler.CHANNEL.sendToServer(new ClientSlashPacket());
        }
    }
}