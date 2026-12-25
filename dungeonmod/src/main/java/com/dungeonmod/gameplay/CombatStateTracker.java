package com.dungeonmod.gameplay;

import com.dungeonmod.entity.BaseNpcEntity;
import com.dungeonmod.network.CombatStatePayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;

/**
 * Détecte le combat réel côté serveur (mobs qui ciblent le joueur, dégâts
 * subis ou infligés récemment), avec un délai de grâce, puis synchronise
 * l'état au client pour la musique de combat.
 */
public final class CombatStateTracker {
    private CombatStateTracker() {}

    private static final int CHECK_INTERVAL = 5;
    private static final int GRACE_TICKS = 80;        // ~4 s après la fin de la menace
    private static final int RECENT_HIT_TICKS = 60;   // ~3 s
    private static final double AGGRO_RANGE = 32.0;

    public static void tick(MinecraftServer server) {
        if (server.getTicks() % CHECK_INTERVAL != 0) return;
        for (ServerWorld world : server.getWorlds()) {
            for (ServerPlayerEntity player : world.getPlayers()) {
                var state = PlayerModState.of(player);
                boolean threatened = player.isAlive() && detectThreat(player);
                if (threatened) {
                    state.combatTicks = GRACE_TICKS;
                } else if (state.combatTicks > 0) {
                    state.combatTicks = Math.max(0, state.combatTicks - CHECK_INTERVAL);
                }
                boolean inCombat = state.combatTicks > 0;
                if (inCombat != state.syncedInCombat) {
                    state.syncedInCombat = inCombat;
                    ServerPlayNetworking.send(player, new CombatStatePayload(inCombat));
                }
            }
        }
    }

    /** Force l'envoi d'un état hors combat (respawn, changement de session...). */
    public static void resetFor(ServerPlayerEntity player) {
        var state = PlayerModState.of(player);
        if (state.combatTicks != 0 || state.syncedInCombat) {
            state.combatTicks = 0;
        }
        state.syncedInCombat = false;
        ServerPlayNetworking.send(player, new CombatStatePayload(false));
    }

    private static boolean detectThreat(ServerPlayerEntity player) {
        if (player.hurtTime > 0) return true;
        if (player.getAttacker() != null && player.age - player.getLastAttackedTime() < RECENT_HIT_TICKS) {
            return true;
        }
        if (player.getAttacking() != null && player.age - player.getLastAttackTime() < RECENT_HIT_TICKS) {
            return true;
        }

        Box box = player.getBoundingBox().expand(AGGRO_RANGE);
        for (Entity e : player.getServerWorld().getOtherEntities(player, box)) {
            if (!(e instanceof MobEntity mob) || !mob.isAlive()) continue;
            if (mob instanceof BaseNpcEntity) continue;
            // Boss dans sa salle (ex. Minotaure dans la Centrale) : la musique de
            // combat démarre dès l'entrée, avant même le premier coup porté.
            if (mob instanceof com.dungeonmod.entity.boss.BossEntity boss
                    && boss.getPhase() != com.dungeonmod.entity.boss.BossPhase.DEAD
                    && boss.getRoom().isDefined()
                    && boss.getRoom().contains(player.getBlockX(), player.getBlockZ())) {
                // L'Araignée endormie ne déclenche pas la musique de combat :
                // seule la valse du piano accompagne l'approche.
                if (boss instanceof com.dungeonmod.entity.AraigneeEntity
                        && boss.getPhase() == com.dungeonmod.entity.boss.BossPhase.IDLE) {
                    continue;
                }
                return true;
            }
            if (mob.getTarget() == player && mob.squaredDistanceTo(player) <= AGGRO_RANGE * AGGRO_RANGE) {
                return true;
            }
        }
        return false;
    }
}
