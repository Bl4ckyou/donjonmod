package com.dungeonmod.gameplay;

import com.dungeonmod.entity.DungeonSkeletonEntity;
import com.dungeonmod.entity.GoblinKingEntity;
import com.dungeonmod.entity.GoblinMinibossEntity;
import com.dungeonmod.entity.boss.BossEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

/**
 * Discrétion des armures : la Jambière du chasseur masque aux monstres
 * ordinaires, le Crâne de squelette réduit leur portée de détection.
 * Les boss et miniboss ignorent volontairement ces deux effets.
 */
public final class StealthEffects {

    /** Vision de base des monstres ordinaires : 7 blocs au repos, 16 en poursuite (-2 blocs). */
    public static final double BASE_IDLE_RANGE = 7.0;
    public static final double BASE_CHASE_RANGE = 16.0;
    public static final double SKULL_IDLE_RANGE = 5.0;
    public static final double SKULL_CHASE_RANGE = 12.0;
    /** Le Crâne réduit aussi la vision du Terrifieur (5 → 3 blocs). */
    public static final double SKULL_TERRIFIER_VISION = 3.0;

    private StealthEffects() {}

    public static boolean isHiddenFromMobs(PlayerEntity player) {
        return player != null && ArmorEffects.isHunterProne(player);
    }

    public static boolean hasSkull(PlayerEntity player) {
        return player != null && ArmorEffects.hasSkull(player);
    }

    /** Boss, miniboss et leurs sous-classes (Roi Gobelin, Général squelette…). */
    public static boolean isBossOrMiniboss(Entity entity) {
        if (entity instanceof BossEntity) return true;
        if (entity instanceof GoblinMinibossEntity || entity instanceof GoblinKingEntity) return true;
        return entity instanceof DungeonSkeletonEntity skeleton && skeleton.getVariant().isMiniboss();
    }

    /** Nettoie les cibles des monstres ordinaires devenues invalides à cause de la discrétion. */
    public static void tick(MinecraftServer server) {
        if (server.getTicks() % 5 != 0) return;
        for (ServerWorld world : server.getWorlds()) {
            for (Entity entity : world.iterateEntities()) {
                if (!(entity instanceof MobEntity mob) || isBossOrMiniboss(mob)) continue;
                LivingEntity target = mob.getTarget();
                if (!(target instanceof ServerPlayerEntity player)) continue;

                boolean hidden = isHiddenFromMobs(player);
                double chaseRange = hasSkull(player) ? SKULL_CHASE_RANGE : BASE_CHASE_RANGE;
                boolean tooFar = mob.squaredDistanceTo(player) > chaseRange * chaseRange;
                if (!hidden && !tooFar) continue;

                mob.setTarget(null);
                if (mob instanceof PathAwareEntity path) path.getNavigation().stop();
            }
        }
    }
}
