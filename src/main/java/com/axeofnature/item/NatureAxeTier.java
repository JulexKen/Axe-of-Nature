package com.axeofnature.item;

import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.Items;

/**
 * Custom tier for the Axe of Nature.
 * Mining level 4 (same as Netherite), high durability and damage.
 */
public enum NatureAxeTier implements Tier {

    INSTANCE;

    @Override
    public int getUses() {
        return 3561; // More durable than Netherite (2031)
    }

    @Override
    public float getSpeed() {
        return 12.0f; // Very fast mining speed
    }

    @Override
    public float getAttackDamageBonus() {
        return 5.0f; // Base attack bonus (total axe damage = 5 + attackDamageModifier)
    }

    @Override
    public int getLevel() {
        return 4; // Netherite level — can mine everything
    }

    @Override
    public int getEnchantmentValue() {
        return 22; // Good enchantability
    }

    @Override
    public Ingredient getRepairIngredient() {
        return Ingredient.of(Items.EMERALD); // Repaired with Emeralds
    }
}
