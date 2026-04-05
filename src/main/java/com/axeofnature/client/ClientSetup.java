package com.axeofnature.client;

import com.axeofnature.AxeOfNature;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Client-only setup.
 * render_type "minecraft:translucent" in the model JSON handles transparency
 * for 1.20.1 automatically — no extra code needed here.
 */
@Mod.EventBusSubscriber(modid = AxeOfNature.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        // Kept for future client-side extensions.
    }
}
