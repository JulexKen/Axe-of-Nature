package com.axeofnature.whirlwind;

import com.axeofnature.network.NetworkHandler;
import com.axeofnature.network.WhirlwindSyncPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import org.joml.Vector3f;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

public class WhirlwindManager {

    // ── Константы ─────────────────────────────────────────────────────────────
    private static final int    DURATION_TICKS          = 120;   // 6 секунд
    private static final int    CHARGE_PER_SECOND       = 17;    // → ~102% за 6с

    /** Скорость вращения полукольца (градусов/тик) */
    private static final double RING_SPEED_DEG_PER_TICK = 3.0;

    /** Пассивный урон: каждые N тиков (~350мс) */
    private static final int    PASSIVE_INTERVAL_TICKS  = 7;
    private static final float  PASSIVE_DAMAGE_MIN      = 0.3f;
    private static final float  PASSIVE_DAMAGE_MAX      = 1.2f;

    /** Длительность фазы стягивания */
    private static final int    PULL_DURATION_TICKS     = 20;    // 1 секунда

    /** Урон финального удара: base + bonus от заряда */
    private static final float  FINISH_DAMAGE_BASE      = 6f;
    private static final float  FINISH_DAMAGE_BONUS     = 6f;    // при 100% заряда +6 → итого до 12

    /** Урон каждые N тиков во время стягивания */
    private static final int    PULL_DAMAGE_INTERVAL_TICKS = 10;
    private static final float  PULL_DAMAGE_PER_HIT        = 1.5f;

    // ── Хранилище ─────────────────────────────────────────────────────────────
    private static final ConcurrentHashMap<Player, WhirlwindData> DATA = new ConcurrentHashMap<>();

    // ── Публичный API ─────────────────────────────────────────────────────────

    public static WhirlwindData get(Player player) {
        return DATA.computeIfAbsent(player, p -> new WhirlwindData());
    }

    public static boolean isActive(Player player) { return get(player).isActive(); }
    public static int     getCharge(Player player) { return get(player).getCharge(); }
    public static void    remove(Player player)    { DATA.remove(player); }

    // ── Активация / деактивация ───────────────────────────────────────────────

    public static void activate(Player player) {
        WhirlwindData d = get(player);
        if (d.isActive()) return;

        d.setActive(true);
        d.setCharge(0);
        d.setRemainingTicks(DURATION_TICKS);
        d.setLastChargeTick(player.tickCount);
        d.setGrabPhase(0);
        d.setGrabbedTarget(null);
        d.setRingRotationDeg(0);

        applySlowdown(player, true);
        player.sendSystemMessage(Component.translatable("message.axeofnature.whirlwind_activated").withStyle(ChatFormatting.GREEN));

        if (!player.level().isClientSide) {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1f, 1.2f);
            sync(player);
        }
    }

    public static void deactivate(Player player) {
        WhirlwindData d = get(player);
        if (!d.isActive()) return;

        d.setActive(false);
        d.setCharge(0);
        d.setRemainingTicks(0);
        d.setGrabPhase(0);
        d.setGrabbedTarget(null);

        applySlowdown(player, false);
        player.sendSystemMessage(Component.translatable("message.axeofnature.whirlwind_deactivated").withStyle(ChatFormatting.RED));

        if (!player.level().isClientSide) {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1f, 1.2f);
            sync(player);
        }
    }

    // ── Главный тик ──────────────────────────────────────────────────────────

    public static void tick(Player player) {
        WhirlwindData d = get(player);
        if (!d.isActive()) return;

        // 1. Таймер (пропускаем убывание во время захвата — не прерываем анимацию)
        if (d.getGrabPhase() == 0) {
            int rem = d.getRemainingTicks() - 1;
            if (rem <= 0) { deactivate(player); return; }
            d.setRemainingTicks(rem);
        }

        // 2. Заряд
        if (player.tickCount - d.getLastChargeTick() >= 20) {
            int newCharge = Math.min(100, d.getCharge() + CHARGE_PER_SECOND);
            d.setCharge(newCharge);
            d.setLastChargeTick(player.tickCount);
            sync(player);
        }

        // 3. Замедление игрока
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 5, 1, false, false, true));

        // 4. Пассивный урон (только вне фазы захвата)
        if (d.getGrabPhase() == 0) {
            tickPassiveDamage(player, d);
        }

        // 5. Фаза захвата
        if (d.getGrabPhase() == 1) {
            tickPull(player, d);
        }

        // 6. Частицы (зелёные, с движением)
        tickParticles(player, d);
    }

    // ── Захват: инициация ─────────────────────────────────────────────────────

    public static void onGrabInput(Player player) {
        WhirlwindData d = get(player);
        if (!d.isActive()) return;
        if (d.getGrabPhase() != 0) return; // уже идёт захват

        LivingEntity target = findNearestTarget(player, 5.0);

        if (target != null) {
            // Успешный захват — начинаем стягивание
            target.setAbsorptionAmount(0f);
            d.setGrabbedTarget(target);
            d.setGrabPhase(1);
            d.setGrabStartTick(player.tickCount);

            // Анимация вертикального взмаха и звук
            player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            spawnVerticalSlash(player, target);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.2f, 1.0f);

        } else {
            // Промах — горизонтальный взмах и деактивация
            spawnMissSlash(player);
            player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.PLAYER_ATTACK_WEAK, SoundSource.PLAYERS, 1f, 0.9f);
            deactivate(player);
        }
    }

    // ── Стягивание (фаза 1) ───────────────────────────────────────────────────

    private static void tickPull(Player player, WhirlwindData d) {
        LivingEntity target = d.getGrabbedTarget();

        if (target == null || !target.isAlive() || target.distanceTo(player) > 8.0) {
            d.setGrabPhase(0);
            d.setGrabbedTarget(null);
            deactivate(player);
            return;
        }

        int elapsed = player.tickCount - d.getGrabStartTick();

        // Периодический урон во время стягивания
        if (player.tickCount % PULL_DAMAGE_INTERVAL_TICKS == 0) {
            target.hurt(player.damageSources().playerAttack(player), PULL_DAMAGE_PER_HIT);
        }

        // Полное обездвиживание цели
        target.setDeltaMovement(0, target.getDeltaMovement().y, 0);
        target.hurtMarked = true;
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 5, 255, false, false));
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 5, 255, false, false));

        // Притягивание к игроку
        Vec3 toPlayer = player.position().subtract(target.position());
        double dist = toPlayer.length();
        if (dist > 0.5) {
            Vec3 pull = toPlayer.normalize().scale(Math.min(0.4, dist * 0.16));
            target.setDeltaMovement(target.getDeltaMovement().add(pull.x, 0.08, pull.z));
        }

        if (elapsed >= PULL_DURATION_TICKS) {
            finishGrab(player, target, d);
        }
    }

    // ── Финальный удар + подброс ──────────────────────────────────────────────

    private static void finishGrab(Player player, LivingEntity target, WhirlwindData d) {
        int charge = d.getCharge();
        float damage = FINISH_DAMAGE_BASE + FINISH_DAMAGE_BONUS * (charge / 100f);
        target.hurt(player.damageSources().playerAttack(player), damage);
        target.setDeltaMovement(target.getDeltaMovement().add(0, 0.85, 0));
        target.hurtMarked = true;

        // Зелёные частицы
        if (player.level() instanceof ServerLevel level) {
            level.sendParticles(new DustParticleOptions(new Vector3f(0.2f, 1.0f, 0.2f), 1.8f),
                    target.getX(), target.getY() + 1.0, target.getZ(),
                    12, 0.3, 0.4, 0.3, 0);
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.6f, 0.7f);

        d.setGrabPhase(0);
        d.setGrabbedTarget(null);
        deactivate(player);
    }

    // ── Анимация вертикального полуовала (зелёный, движение) ──────────────────

    private static void spawnVerticalSlash(Player player, LivingEntity target) {
        if (!(player.level() instanceof ServerLevel level)) return;

        Vec3 start = player.getEyePosition().add(player.getLookAngle().x * 0.8, 0.2, player.getLookAngle().z * 0.8);
        Vec3 dir = target.position().subtract(player.position()).normalize();
        double radius = 1.4;
        int steps = 14;
        DustParticleOptions greenDust = new DustParticleOptions(new Vector3f(0.2f, 1.0f, 0.2f), 1.6f);

        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            double angle = Math.PI * t;
            double yOff = Math.sin(angle) * 1.3;
            double xOff = Math.cos(angle) * radius;
            Vec3 pos = start.add(dir.x * xOff, yOff, dir.z * xOff);
            level.sendParticles(greenDust, pos.x, pos.y, pos.z, 2, 0.08, 0.08, 0.08, 0);
        }
    }

    // ── Горизонтальный взмах при промахе (зелёный, движение) ──────────────────

    private static void spawnMissSlash(Player player) {
        if (!(player.level() instanceof ServerLevel level)) return;

        double yawRad = Math.toRadians(player.getYRot());
        double baseX = player.getX();
        double baseY = player.getY() + player.getEyeHeight() * 0.6;
        double baseZ = player.getZ();
        float arcHalf = 70f;
        DustParticleOptions greenDust = new DustParticleOptions(new Vector3f(0.2f, 1.0f, 0.2f), 1.6f);

        for (int i = 0; i <= 14; i++) {
            float angle = -arcHalf + i * (arcHalf * 2f / 14f);
            double rad = yawRad + Math.toRadians(angle);
            double x = baseX + (-Math.sin(rad)) * 2.8;
            double z = baseZ + Math.cos(rad) * 2.8;
            level.sendParticles(greenDust, x, baseY, z, 2, 0.05, 0.20, 0.05, 0);
        }
        // Центральная вспышка
        level.sendParticles(greenDust,
                baseX + (-Math.sin(yawRad)) * 2.0, baseY, baseZ + Math.cos(yawRad) * 2.0,
                3, 0.1, 0.1, 0.1, 0);
    }

    // ── Пассивный урон (зелёные частицы) ─────────────────────────────────────

    private static void tickPassiveDamage(Player player, WhirlwindData d) {
        if (player.tickCount - d.getLastPassiveDamageTick() < PASSIVE_INTERVAL_TICKS) return;
        d.setLastPassiveDamageTick(player.tickCount);

        float dmg = PASSIVE_DAMAGE_MIN + (PASSIVE_DAMAGE_MAX - PASSIVE_DAMAGE_MIN) * (d.getCharge() / 100f);
        if (!(player.level() instanceof ServerLevel level)) return;

        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(3.0), e -> e != player && e.isAlive());

        for (LivingEntity t : targets) {
            t.hurt(player.damageSources().playerAttack(player), dmg);
            level.sendParticles(new DustParticleOptions(new Vector3f(0.2f, 1.0f, 0.2f), 1.2f),
                    t.getX(), t.getY() + 1.0, t.getZ(), 2, 0.15, 0.15, 0.15, 0);
        }
    }

    // ── Частицы вращающегося полукольца (зелёные, с движением) ───────────────

    private static void tickParticles(Player player, WhirlwindData d) {
        if (!(player.level() instanceof ServerLevel level)) return;

        int charge = d.getCharge();
        double rot = (d.getRingRotationDeg() + RING_SPEED_DEG_PER_TICK) % 360;
        d.setRingRotationDeg(rot);

        int count = 12 + (int) (charge / 100.0 * 12);
        float size = 0.9f + (charge / 100.0f) * 0.8f;
        // Зелёный цвет от ярко-зелёного до изумрудного
        float r = 0.1f + charge * 0.001f;
        float g = 0.8f + charge * 0.002f;
        float b = 0.1f;
        DustParticleOptions outer = new DustParticleOptions(new Vector3f(r, Math.min(1f, g), b), size);
        DustParticleOptions inner = new DustParticleOptions(new Vector3f(r + 0.1f, Math.min(1f, g + 0.1f), b + 0.05f), size * 0.7f);

        double radius = 2.5;
        double yOffset = 0.8;

        for (int i = 0; i < count; i++) {
            double sectorAngle = i * 180.0 / (count - 1);
            double angle = Math.toRadians(rot + sectorAngle);
            double x = player.getX() + Math.cos(angle) * radius;
            double z = player.getZ() + Math.sin(angle) * radius;
            double y = player.getY() + yOffset;

            // Внешние частицы с движением
            level.sendParticles(outer, x, y, z, 1, 0.03, 0.05, 0.03, 0.02);
            if (i % 2 == 0) {
                level.sendParticles(inner,
                        player.getX() + Math.cos(angle) * (radius - 0.55),
                        y + 0.35,
                        player.getZ() + Math.sin(angle) * (radius - 0.55),
                        1, 0.02, 0.04, 0.02, 0.02);
            }
        }

        // Эффект при высоком заряде
        if (charge > 60 && player.tickCount % 3 == 0) {
            double angle = Math.toRadians(rot);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    player.getX() + Math.cos(angle) * radius,
                    player.getY() + yOffset + 0.1,
                    player.getZ() + Math.sin(angle) * radius,
                    1, 0.05, 0.05, 0.05, 0);
        }
    }

    // ── Вспомогательные ──────────────────────────────────────────────────────

    private static LivingEntity findNearestTarget(Player player, double radius) {
        return player.level()
                .getEntitiesOfClass(LivingEntity.class,
                        player.getBoundingBox().inflate(radius),
                        e -> e != player && e.isAlive() && player.hasLineOfSight(e))
                .stream()
                .min((a, b) -> Double.compare(a.distanceTo(player), b.distanceTo(player)))
                .orElse(null);
    }

    private static void applySlowdown(Player player, boolean on) {
        if (on) {
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, DURATION_TICKS, 1, false, false));
        } else {
            player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        }
    }

    private static void sync(Player player) {
        WhirlwindData d = get(player);
        NetworkHandler.CHANNEL.send(
                PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new WhirlwindSyncPacket(player.getUUID(), d.isActive(), d.getCharge()));
    }
}