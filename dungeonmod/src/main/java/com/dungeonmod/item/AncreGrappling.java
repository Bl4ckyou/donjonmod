package com.dungeonmod.item;

import com.dungeonmod.util.CustomItemName;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class AncreGrappling {

    /** Entites traversees : UUID → expiration (millis). Le joueur est
     *  immunise contre leurs attaques pendant 0.5 seconde. */
    private static final Map<UUID, Long> ANCRE_IMMUNIZED_ENTITIES = new ConcurrentHashMap<>();

    /** Le joueur est-il immunise contre les degats de cette entite (grappin) ? */
    public static boolean isImmuneTo(Entity attacker) {
        if (attacker == null) return false;
        Long exp = ANCRE_IMMUNIZED_ENTITIES.get(attacker.getUuid());
        if (exp == null) return false;
        if (System.currentTimeMillis() >= exp) {
            ANCRE_IMMUNIZED_ENTITIES.remove(attacker.getUuid());
            return false;
        }
        return true;
    }

    public static void clearAll() {
        ANCRE_IMMUNIZED_ENTITIES.clear();
    }

    public static boolean isAncre(ItemStack stack) {
        return CustomItemName.is(stack, "ancre");
    }

    public static boolean isAncreGrappling(PlayerEntity player) {
        return isAncre(player.getMainHandStack()) || isAncre(player.getOffHandStack());
    }

    public static boolean onAttackBlock(PlayerEntity player, World world, Hand hand, BlockPos pos) {
        if (world.isClient()) return false;
        ItemStack held = hand == Hand.MAIN_HAND ? player.getMainHandStack() : player.getOffHandStack();
        if (!isAncre(held)) return false;

        double maxDistance = 17.0;
        HitResult hitResult = player.raycast(maxDistance, 0.0f, false);
        if (hitResult.getType() == HitResult.Type.BLOCK) {
            Vec3d hookPos = ((BlockHitResult) hitResult).getPos();
            var state = com.dungeonmod.gameplay.PlayerModState.of(player);
            state.ancreHook = hookPos;
            state.ancreFirstPull = true;
            world.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENTITY_WIND_CHARGE_THROW, SoundCategory.PLAYERS, 1.0f, 1.4f);
            return true;
        }
        return false;
    }

    public static void tickHooks(ServerWorld world) {
        long nowMs = System.currentTimeMillis();
        if (!ANCRE_IMMUNIZED_ENTITIES.isEmpty()) {
            ANCRE_IMMUNIZED_ENTITIES.entrySet().removeIf(e -> nowMs >= e.getValue());
        }
        for (ServerPlayerEntity player : world.getPlayers()) {
            var state = com.dungeonmod.gameplay.PlayerModState.of(player);
            if (state.ancreHook == null) continue;
            if (!player.isAlive() || !isAncreGrappling(player)) {
                state.ancreHook = null;
                state.ancreFirstPull = false;
                continue;
            }
            Vec3d target = state.ancreHook;
            Vec3d playerPos = player.getEyePos();
            Vec3d dir = target.subtract(playerPos);
            double distance = dir.length();

            if (distance < 1.5) {
                state.ancreHook = null;
                state.ancreFirstPull = false;
                continue;
            }

            // Direct velocity toward target, speed based on distance
            double speed = Math.min(distance * 0.6, 3.0);
            if (state.ancreFirstPull) {
                state.ancreFirstPull = false;
                speed = Math.max(speed, 2.0);
            }
            Vec3d newVel = dir.normalize().multiply(speed);
            player.setVelocity(newVel);
            player.velocityModified = true;
            player.fallDistance = 0;

            // Traversee d'entite : 0.5 coeur de degats, le joueur devient immunise
            // contre cette entite pendant 0.5s.
            if (state.ancreAttackCooldown == 0L || nowMs >= state.ancreAttackCooldown) {
                boolean hit = false;
                for (Entity e : world.getOtherEntities(player, player.getBoundingBox().expand(0.8),
                        ent -> ent instanceof LivingEntity living && living.isAlive())) {
                    e.damage(world, player.getDamageSources().playerAttack(player), 1.0f);
                    ANCRE_IMMUNIZED_ENTITIES.put(e.getUuid(), nowMs + 500);
                    hit = true;
                }
                if (hit) {
                    state.ancreAttackCooldown = nowMs + 500;
                }
            }

            Vec3d start = player.getPos().add(0, 1.0, 0);
            double dist = start.distanceTo(target);
            int count = Math.max(1, Math.min((int) (dist * 0.625), 10));
            for (int i = 0; i <= count; i++) {
                Vec3d point = start.lerp(target, (double) i / count);
                world.spawnParticles(ParticleTypes.SMALL_GUST, point.x, point.y, point.z, 1, 0, 0, 0, 0);
            }
        }
    }

    public static void onAttackEntity(PlayerEntity player, Entity target) {
        if (player.getWorld().isClient()) return;
        if (!isAncreGrappling(player)) return;
        if (!(target instanceof LivingEntity)) return;

        Vec3d hitPos = target.getPos().add(0, target.getHeight() * 0.5, 0);
        if (player.squaredDistanceTo(hitPos) > 289.0) return;

        com.dungeonmod.gameplay.PlayerModState.of(player).ancreHook = hitPos;
        player.getWorld().playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.ENTITY_WIND_CHARGE_THROW, SoundCategory.PLAYERS, 1.0f, 1.4f);
    }

    public static boolean onSwing(ServerPlayerEntity player) {
        if (player.getWorld().isClient()) return false;
        if (!isAncreGrappling(player)) return false;

        double maxDistance = 17.0;
        HitResult hitResult = player.raycast(maxDistance, 0.0f, false);

        if (hitResult.getType() == HitResult.Type.BLOCK) {
            Vec3d hookPos = ((BlockHitResult) hitResult).getPos();
            var state = com.dungeonmod.gameplay.PlayerModState.of(player);
            state.ancreHook = hookPos;
            state.ancreFirstPull = true;
            player.getWorld().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENTITY_WIND_CHARGE_THROW, SoundCategory.PLAYERS, 1.0f, 1.4f);
            return true;
        }

        if (hitResult.getType() == HitResult.Type.ENTITY) {
            Entity target = ((net.minecraft.util.hit.EntityHitResult) hitResult).getEntity();
            if (target instanceof LivingEntity) {
                Vec3d hitPos = target.getPos().add(0, target.getHeight() * 0.5, 0);
                if (player.squaredDistanceTo(hitPos) <= 289.0) {
                    var state = com.dungeonmod.gameplay.PlayerModState.of(player);
                    state.ancreHook = hitPos;
                    state.ancreFirstPull = true;
                    player.getWorld().playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.ENTITY_WIND_CHARGE_THROW, SoundCategory.PLAYERS, 1.0f, 1.4f);
                    return true;
                }
            }
        }
        return false;
    }
}
