package com.axeofnature.client;

import com.axeofnature.AxeOfNature;
import com.axeofnature.whirlwind.WhirlwindManager;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = AxeOfNature.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class WhirlwindOverlay {

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (!WhirlwindManager.isActive(mc.player)) return;

        int charge = WhirlwindManager.getCharge(mc.player);
        int screenWidth = event.getWindow().getGuiScaledWidth();
        int screenHeight = event.getWindow().getGuiScaledHeight();
        int barWidth = 182;
        int barHeight = 5;
        int x = (screenWidth - barWidth) / 2;
        int y = screenHeight - 30; // над хотбаром

        GuiGraphics gui = event.getGuiGraphics();
        // Фон (тёмный)
        gui.fill(x, y, x + barWidth, y + barHeight, 0xAA000000);
        // Заряд (зелёный)
        int filled = (int)((charge / 100.0) * barWidth);
        gui.fill(x, y, x + filled, y + barHeight, 0xFF44FF44);
        // Текст
        gui.drawString(mc.font, Component.translatable("hud.axeofnature.whirlwind_charge", charge).withStyle(ChatFormatting.GREEN), x + barWidth / 2 - 30, y - 10, 0xFFFFFF);
    }
}