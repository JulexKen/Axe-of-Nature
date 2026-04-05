package com.axeofnature.handler;

import com.axeofnature.AxeOfNature;
import com.axeofnature.init.ItemInit;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = AxeOfNature.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class NatureSlashHandler {

    private static final List<SlashAnimation> ACTIVE_ANIMATIONS = new ArrayList<>();

    // ── Настройки взмаха ─────────────────────────────────────
    private static final double SLASH_RANGE = 3.0;
    private static final int ANIM_STEPS = 6;           // 50% быстрее
    private static final float ARC_HALF_DEG = 55f;
    private static final double OUTER_RADIUS = 3.0;
    private static final double INNER_RADIUS = 1.8;

    private static final DustParticleOptions OUTER_DUST = new DustParticleOptions   (new Vector3f(0.35f, 0.95f, 0.25f), 1.8f);
    private static final DustParticleOptions INNER_DUST = new DustParticleOptions(new Vector3f(0.55f, 1.0f, 0.45f), 1.2f);

    /** Клик по воздуху */
    @SubscribeEvent
    public static void onLeftClickEmpty(PlayerInteractEvent.LeftClickEmpty event) {
        Player player = event.getEntity();
        ItemStack stack = player.getMainHandItem();
        if (stack.is(ItemInit.AXE_OF_NATURE.get()) && !player.level().isClientSide) {
            triggerSlash(player, stack);
        }
    }

    /** Клик по блоку */
    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        Player player = event.getEntity();
        ItemStack stack = player.getMainHandItem();
        if (stack.is(ItemInit.AXE_OF_NATURE.get()) && !player.level().isClientSide) {
            triggerSlash(player, stack);
            // Не отменяем событие — блок продолжает ломаться как обычно
        }
    }

    public static void triggerSlash(Player player, ItemStack stack) {
        if (player.getCooldowns().isOnCooldown(ItemInit.AXE_OF_NATURE.get())) return;

        player.getCooldowns().addCooldown(ItemInit.AXE_OF_NATURE.get(), 15);
        stack.hurtAndBreak(20, player, p -> {});

        // Звуки топора природы
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0f, 1.2f);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AXE_STRIP, SoundSource.PLAYERS, 0.8f, 1.0f);

        boolean leftToRight = player.level().getGameTime() % 2 == 0;
        SlashAnimation anim = new SlashAnimation(player, player.level(), leftToRight, 10.0f);
        ACTIVE_ANIMATIONS.add(anim);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        ACTIVE_ANIMATIONS.removeIf(SlashAnimation::isDone);
        for (SlashAnimation anim : new ArrayList<>(ACTIVE_ANIMATIONS)) {
            anim.tick();
        }
    }

    // ── Анимация взмаха (без изменений) ─────────────────────────────────────
    public static class SlashAnimation {
        private final Player player;
        private final Level level;
        private final boolean leftToRight;
        private final float damage;
        private final Set<UUID> hit = new HashSet<>();
        private int step = 0;

        public SlashAnimation(Player player, Level level, boolean leftToRight, float damage) {
            this.player = player;
            this.level = level;
            this.leftToRight = leftToRight;
            this.damage = damage;
        }

        public void tick() {
            if (player == null || !player.isAlive()) {
                step = ANIM_STEPS;
                return;
            }

            double yawRad = Math.toRadians(player.getYRot() + sweepAngle(step));
            applyMovingHitbox(yawRad);
            spawnTwoSemiOvals(yawRad);

            step++;
        }

        public boolean isDone() {
            return step >= ANIM_STEPS;
        }

        private float sweepAngle(int s) {
            float t = (float) s / (ANIM_STEPS - 1);
            return leftToRight
                    ? -ARC_HALF_DEG + t * 2f * ARC_HALF_DEG
                    : ARC_HALF_DEG - t * 2f * ARC_HALF_DEG;
        }

        private void applyMovingHitbox(double yawRad) {
            double dirX = -Math.sin(yawRad);
            double dirZ = Math.cos(yawRad);
            Vec3 slashDir = new Vec3(dirX, 0, dirZ);

            level.getEntitiesOfClass(LivingEntity.class,
                    player.getBoundingBox().inflate(SLASH_RANGE + 1.0),
                    entity -> {
                        if (entity == player || hit.contains(entity.getUUID())) return false;
                        Vec3 toFlat = new Vec3(entity.getX() - player.getX(), 0, entity.getZ() - player.getZ());
                        double dist = toFlat.length();
                        if (dist < 0.1 || dist > SLASH_RANGE) return false;
                        return toFlat.normalize().dot(slashDir) > 0.55;
                    }).forEach(entity -> {
                entity.hurt(player.damageSources().playerAttack(player), damage);
                hit.add(entity.getUUID());
                Vec3 kb = entity.position().subtract(player.position()).normalize().scale(0.45);
                entity.setDeltaMovement(entity.getDeltaMovement().add(kb.x, 0.18, kb.z));
            });
        }

        private void spawnTwoSemiOvals(double yawRad) {
            double baseX = player.getX();
            double baseY = player.getY() + player.getEyeHeight() - 0.5;
            double baseZ = player.getZ();

            float[] deltas = {-8f, 0f, 8f};

            for (float da : deltas) {
                double spreadYaw = yawRad + Math.toRadians(da);
                double sdx = -Math.sin(spreadYaw);
                double sdz = Math.cos(spreadYaw);

                if (level instanceof ServerLevel server) {
                    server.sendParticles(OUTER_DUST,
                            baseX + sdx * OUTER_RADIUS, baseY, baseZ + sdz * OUTER_RADIUS,
                            4, 0.03, 0.28, 0.03, 0.0);

                    server.sendParticles(INNER_DUST,
                            baseX + sdx * INNER_RADIUS, baseY, baseZ + sdz * INNER_RADIUS,
                            3, 0.03, 0.22, 0.03, 0.0);
                }
            }

            if ((step & 1) == 0 && level instanceof ServerLevel server) {
                double ox = baseX + (-Math.sin(yawRad)) * OUTER_RADIUS;
                double oz = baseZ + Math.cos(yawRad) * OUTER_RADIUS;
                server.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                        ox, baseY + 0.2, oz, 1, 0.06, 0.10, 0.06, 0.02);
            }
        }
    }
}