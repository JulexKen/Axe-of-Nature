package com.axeofnature.handler;

import com.axeofnature.AxeOfNature;
import com.axeofnature.init.ItemInit;
import com.axeofnature.whirlwind.WhirlwindManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = AxeOfNature.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class ForgeEventHandler {

    // ── ПКМ: активация / деактивация вихря ───────────────────────────────────
    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (player.getItemInHand(event.getHand()).getItem() != ItemInit.AXE_OF_NATURE.get()) return;

        event.setCanceled(true);
        if (player.level().isClientSide) return;

        if (WhirlwindManager.isActive(player)) {
            WhirlwindManager.deactivate(player);
        } else {
            WhirlwindManager.activate(player);
        }
    }

    // ── ЛКМ по сущности ───────────────────────────────────────────────────────
    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        Player player = event.getEntity();
        ItemStack stack = player.getMainHandItem();
        if (stack.getItem() != ItemInit.AXE_OF_NATURE.get()) return;

        if (!WhirlwindManager.isActive(player)) {
            return; // обычный взмах обрабатывается в NatureAxeItem
        }

        // Вихрь активен – отменяем стандартную атаку
        event.setCanceled(true);
        if (player.level().isClientSide) return;

        // PvP: оба с вихрем
        if (event.getTarget() instanceof Player target && WhirlwindManager.isActive(target)) {
            resolvePvpClash(player, target);
            return;
        }

        // Сам захват теперь инициируется через ClientGrabPacket,
        // здесь ничего не вызываем, чтобы избежать двойного вызова.
    }
    // ── ЛКМ по воздуху (нет цели под прицелом) ───────────────────────────────
    @SubscribeEvent
    public static void onLeftClickEmpty(PlayerInteractEvent.LeftClickEmpty event) {
        Player player = event.getEntity();
        if (player.getMainHandItem().getItem() != ItemInit.AXE_OF_NATURE.get()) return;
        if (!WhirlwindManager.isActive(player)) return;

        // Вихрь активен — захват (найдёт цель сам; если нет — промах)
        if (!player.level().isClientSide) {
            WhirlwindManager.onGrabInput(player);
        }
    }
    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof Player player) {
            if (WhirlwindManager.isActive(player)) {
                WhirlwindManager.deactivate(player);
            }
            WhirlwindManager.remove(player);
        }
    }
    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getPlayer() != null && WhirlwindManager.isActive(event.getPlayer())) {
            event.setCanceled(true);
        }
    }
    // ── ЛКМ по блоку ─────────────────────────────────────────────────────────
    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        Player player = event.getEntity();
        if (player.getMainHandItem().getItem() != ItemInit.AXE_OF_NATURE.get()) return;
        if (WhirlwindManager.isActive(player)) {
            event.setCanceled(true);          // полностью блокируем разрушение блока
            if (!player.level().isClientSide) {
                WhirlwindManager.onGrabInput(player);
            }
        }
    }

    // ── Блокировка взаимодействий с миром во время вихря ─────────────────────
    @SubscribeEvent
    public static void onRightClickEmpty(PlayerInteractEvent.RightClickEmpty event) {
        Player player = event.getEntity();
        if (player.getMainHandItem().getItem() != ItemInit.AXE_OF_NATURE.get()) return;

        // Это событие НЕЛЬЗЯ отменять через setCanceled, поэтому просто выходим
        // Если нужно заблокировать взаимодействие – лучше использовать другие методы,
        // но здесь достаточно просто ничего не делать.
        // Однако если вы хотите предотвратить использование предмета в воздухе,
        // можно установить Cooldown или что-то ещё, но отмена не поддерживается.
    }


    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (WhirlwindManager.isActive(event.getEntity())) event.setCanceled(true);
    }

    // ── Сопротивление урону + отражение снарядов ─────────────────────────────
    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        LivingEntity entity = event.getEntity();
        if (!(entity instanceof Player player)) return;
        if (!WhirlwindManager.isActive(player)) return;

        int charge = WhirlwindManager.getCharge(player);

        // Снижение урона: 0%→0, 100%→80%
        float reduction = (charge / 100f) * 0.8f;
        event.setAmount(event.getAmount() * (1f - reduction));

        // Отражение снарядов
        DamageSource src = event.getSource();
        if (src.getDirectEntity() instanceof Projectile
                && player.getRandom().nextFloat() < (charge / 100f)) {
            event.setCanceled(true);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1f, 1.5f);
            if (player.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.CRIT,
                        src.getDirectEntity().getX(),
                        src.getDirectEntity().getY(),
                        src.getDirectEntity().getZ(),
                        8, 0.2, 0.2, 0.2, 0.1);
            }
        }
    }

    // ── Серверный тик ─────────────────────────────────────────────────────────
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (event.player.level().isClientSide) return;
        WhirlwindManager.tick(event.player);
    }

    // ── PvP: столкновение двух вихрей ─────────────────────────────────────────
    private static void resolvePvpClash(Player attacker, Player target) {
        int ca = WhirlwindManager.getCharge(attacker);
        int ct = WhirlwindManager.getCharge(target);

        if (ca > ct) {
            WhirlwindManager.deactivate(target);
            target.sendSystemMessage(Component.translatable("message.axeofnature.whirlwind_broken").withStyle(ChatFormatting.RED));

            // Атаке разрешаем пройти — убираем cancel, пусть ваниль нанесёт удар
        } else if (ct > ca) {
            attacker.sendSystemMessage(Component.translatable("message.axeofnature.whirlwind_enemy_stronger").withStyle(ChatFormatting.RED));

        } else {
            WhirlwindManager.deactivate(attacker);
            WhirlwindManager.deactivate(target);
            attacker.sendSystemMessage(Component.translatable("message.axeofnature.whirlwinds_dispersed").withStyle(ChatFormatting.GOLD));

            target.sendSystemMessage(Component.translatable("message.axeofnature.whirlwinds_dispersed").withStyle(ChatFormatting.GOLD));

        }
    }
}