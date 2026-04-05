package com.axeofnature.item;

import com.axeofnature.handler.NatureSlashHandler;
import com.axeofnature.network.ClientWhirlwindCache;
import com.axeofnature.whirlwind.WhirlwindManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public class NatureAxeItem extends AxeItem {

    public NatureAxeItem() {
        super(NatureAxeTier.INSTANCE, 5.0f, -3.0f,
                new Properties().fireResistant());
    }

    /**
     * Атака по сущности напрямую (клик по моб/игрок).
     *
     * Вихрь активен  → блокируем стандартный урон; захват обрабатывается
     *                   через ForgeEventHandler.onAttackEntity (уже отменяет событие).
     * Вихрь не активен → запускаем взмах-слэш.
     */
    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, Entity entity) {
        // Серверная проверка
        if (WhirlwindManager.isActive(player)) return true;
        // Клиентская проверка (чтобы не было визуального глитча)
        if (player.level().isClientSide && ClientWhirlwindCache.isActive(player)) return true;

        // Обычный взмах
        if (!player.level().isClientSide) {
            NatureSlashHandler.triggerSlash(player, stack);
        }
        return true;
    }

    /** Частицы при разрушении блока */
    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state,
                             BlockPos pos, LivingEntity miner) {
        if (!level.isClientSide
                && level instanceof ServerLevel serverLevel
                && state.getDestroySpeed(level, pos) > 0f) {
            serverLevel.sendParticles(ParticleTypes.COMPOSTER,
                    pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                    6, 0.3, 0.2, 0.3, 0.05);
        }
        return super.mineBlock(stack, level, state, pos, miner);
    }
}