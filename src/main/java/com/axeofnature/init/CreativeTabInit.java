package com.axeofnature.init;

import com.axeofnature.AxeOfNature;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = AxeOfNature.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class CreativeTabInit {

    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, AxeOfNature.MOD_ID);

    public static final RegistryObject<CreativeModeTab> AXE_OF_NATURE_TAB =
            CREATIVE_MODE_TABS.register("axeofnature_tab", () ->
                    CreativeModeTab.builder()
                            .withTabsBefore(CreativeModeTabs.COMBAT)
                            .title(Component.translatable("itemGroup.axeofnature"))
                            .icon(() -> ItemInit.AXE_OF_NATURE.get().getDefaultInstance())
                            .displayItems((parameters, output) -> {
                                output.accept(ItemInit.AXE_OF_NATURE.get());
                            })
                            .build()
            );

    /** Also inject the axe into the vanilla COMBAT tab */
    @SubscribeEvent
    public static void buildContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(ItemInit.AXE_OF_NATURE);
        }
    }
}
