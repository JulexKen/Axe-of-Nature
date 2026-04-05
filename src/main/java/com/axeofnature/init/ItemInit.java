package com.axeofnature.init;

import com.axeofnature.AxeOfNature;
import com.axeofnature.item.NatureAxeItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ItemInit {

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, AxeOfNature.MOD_ID);

    public static final RegistryObject<Item> AXE_OF_NATURE =
            ITEMS.register("axe_of_nature", NatureAxeItem::new);
}
