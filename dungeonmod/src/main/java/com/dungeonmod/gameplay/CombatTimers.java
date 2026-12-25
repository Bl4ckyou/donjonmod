package com.dungeonmod.gameplay;

import com.dungeonmod.item.FlecheComboData;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import java.util.*;
import com.dungeonmod.DungeonMod.DungeonData;
import static com.dungeonmod.DungeonMod.*;
import static com.dungeonmod.gameplay.ItemChecks.*;
import static com.dungeonmod.gameplay.ArmorEffects.*;
import static com.dungeonmod.gameplay.CombatTimers.*;

public final class CombatTimers {
    private CombatTimers() {}
    private static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<Set<BlockPos>> OPENED_DOORS =
        net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.createDefaulted(
            Identifier.of(com.dungeonmod.DungeonMod.MOD_ID, "opened_doors"), HashSet::new);

    @SuppressWarnings("unchecked")
    private static Set<BlockPos> openedDoors(ServerWorld world) {
        return ((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) (Object) world)
            .getAttachedOrCreate(OPENED_DOORS);
    }

    public static void addHolyWater(PlayerEntity player, long durationMs) {
        PlayerModState state = PlayerModState.of(player);
        state.holyWaterExpirations.add(System.currentTimeMillis() + durationMs);
    }

    public static boolean tryOpenIronDoor(ServerWorld world, BlockPos pos) {
        var state = world.getBlockState(pos);
        if (!state.isOf(Blocks.IRON_DOOR)) return false;

        // Get the lower part of the door
        if (state.get(DoorBlock.HALF) == net.minecraft.block.enums.DoubleBlockHalf.UPPER) {
            pos = pos.down();
            state = world.getBlockState(pos);
        }

        if (!state.isOf(Blocks.IRON_DOOR)) return false;
        // Porte scellée par l'Araignée de l'Intendant pendant son combat.
        if (com.dungeonmod.entity.AraigneeEntity.isDoorSealedByBoss(world, pos)) return false;
        Set<BlockPos> opened = openedDoors(world);
        if (opened.contains(pos)) return false;
        if (state.get(DoorBlock.OPEN)) return false;

        // Open this door
        ((DoorBlock) state.getBlock()).setOpen(null, world, state, pos, true);
        opened.add(pos);

        // Check for adjacent iron door (double door)
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                if (Math.abs(dx) + Math.abs(dz) > 1) continue;
                BlockPos adj = pos.add(dx, 0, dz);
                BlockState adjState = world.getBlockState(adj);
                if (adjState.isOf(Blocks.IRON_DOOR)
                        && adjState.get(DoorBlock.HALF) == DoubleBlockHalf.LOWER
                        && !adjState.get(DoorBlock.OPEN)
                        && adjState.get(DoorBlock.FACING) == state.get(DoorBlock.FACING)) {
                    ((DoorBlock) adjState.getBlock()).setOpen(null, world, adjState, adj, true);
                    opened.add(adj);
                }
            }
        }

        return true;
    }

    /**
     * Referme une porte en fer (et uniquement la moitié basse demandée : la
     * moitié haute suit automatiquement via DoorBlock#setOpen).
     */
    public static boolean closeIronDoor(ServerWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        if (!state.isOf(Blocks.IRON_DOOR)) return false;
        if (state.get(DoorBlock.HALF) == DoubleBlockHalf.UPPER) {
            pos = pos.down();
            state = world.getBlockState(pos);
        }
        if (!state.isOf(Blocks.IRON_DOOR)) return false;
        openedDoors(world).remove(pos.toImmutable());
        if (!state.get(DoorBlock.OPEN)) return false;
        ((DoorBlock) state.getBlock()).setOpen(null, world, state, pos, false);
        return true;
    }

    /** Rouvre une porte en fer verrouillée/scellée (fin de combat de boss). */
    public static boolean openIronDoor(ServerWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        if (!state.isOf(Blocks.IRON_DOOR)) return false;
        if (state.get(DoorBlock.HALF) == DoubleBlockHalf.UPPER) {
            pos = pos.down();
            state = world.getBlockState(pos);
        }
        if (!state.isOf(Blocks.IRON_DOOR)) return false;
        openedDoors(world).remove(pos.toImmutable());
        if (state.get(DoorBlock.OPEN)) return false;
        ((DoorBlock) state.getBlock()).setOpen(null, world, state, pos, true);
        return true;
    }

    public static boolean tryOpenPaleOakDoor(ServerWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        if (!state.isOf(Blocks.PALE_OAK_DOOR)) return false;

        if (state.get(DoorBlock.HALF) == DoubleBlockHalf.UPPER) {
            pos = pos.down();
            state = world.getBlockState(pos);
        }

        if (!state.isOf(Blocks.PALE_OAK_DOOR)) return false;
        if (state.get(DoorBlock.OPEN)) return false;

        ((DoorBlock) state.getBlock()).setOpen(null, world, state, pos, true);

        // Double porte adjacente
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                if (Math.abs(dx) + Math.abs(dz) > 1) continue;
                BlockPos adj = pos.add(dx, 0, dz);
                BlockState adjState = world.getBlockState(adj);
                if (adjState.isOf(Blocks.PALE_OAK_DOOR) && !adjState.get(DoorBlock.OPEN)) {
                    ((DoorBlock) adjState.getBlock()).setOpen(null, world, adjState, adj, true);
                }
            }
        }

        return true;
    }

    /** Rayon autour du point de spawn où le gobelin reste passif dans sa salle. */
    private static final double GOBLIN_HOME_RADIUS = 2.5;
    /** Rayon maximal (1,5 à 2 salles de 10 blocs) quand un joueur le fait sortir. */
    private static final double GOBLIN_ROOM_LEASH = 18.0;

    public static void guideGoblinsHome(net.minecraft.server.MinecraftServer server) {
        if (server.getTicks() % 5 != 0) return;
        for (ServerWorld world : server.getWorlds()) {
            for (Map.Entry<UUID, BlockPos> entry : zombieSpawns.entrySet()) {
                Entity entity = world.getEntity(entry.getKey());
                if (entity instanceof net.minecraft.entity.mob.ZombieEntity zombie) {
                    guideGoblin(zombie, entry.getValue());
                }
            }
        }
    }

    private static void guideGoblin(net.minecraft.entity.mob.ZombieEntity zombie, BlockPos spawn) {
        Entity target = zombie.getTarget();
        if (target instanceof ServerPlayerEntity sp && StealthEffects.isHiddenFromMobs(sp)) {
            zombie.setTarget(null);
            target = null;
        }
        if (target instanceof PlayerEntity p && GoblinCrown.isWornBy(p)) {
            zombie.setTarget(null);
            target = null;
        }
        if (target instanceof ServerPlayerEntity sp && StealthEffects.hasSkull(sp)
                && zombie.squaredDistanceTo(sp) > StealthEffects.SKULL_CHASE_RANGE * StealthEffects.SKULL_CHASE_RANGE) {
            zombie.setTarget(null);
            target = null;
        }

        boolean skull = target instanceof ServerPlayerEntity sp && StealthEffects.hasSkull(sp);
        // Sans cible, on regarde si un porteur du crâne rôde autour de la salle pour
        // appliquer la petite portée d'approche (5 blocs) dès l'acquisition.
        boolean skullNearby = skull || (!zombie.getWorld().getPlayers().isEmpty()
            && zombie.getWorld().getPlayers().stream().anyMatch(p -> StealthEffects.hasSkull(p)
                && Math.abs(p.getY() - spawn.getY()) <= 8.0
                && Math.hypot(p.getX() - spawn.getX(), p.getZ() - spawn.getZ()) <= GOBLIN_ROOM_LEASH));
        double idleRange = skullNearby ? StealthEffects.SKULL_IDLE_RANGE : StealthEffects.BASE_IDLE_RANGE;
        double chaseRange = skull ? StealthEffects.SKULL_CHASE_RANGE : StealthEffects.BASE_CHASE_RANGE;
        double sx = spawn.getX() + 0.5, sy = spawn.getY(), sz = spawn.getZ() + 0.5;
        double homeDist = Math.hypot(zombie.getX() - sx, zombie.getZ() - sz);
        boolean thrower = zombie instanceof com.dungeonmod.entity.StoneThrowerGoblinEntity;
        // Un lanceur sur sa plateforme reste sur place (PlatformWanderGoal) ; un
        // lanceur du village sans plateforme suit la même laisse qu'un gobelin normal.
        boolean platformThrower = thrower
            && ((com.dungeonmod.entity.StoneThrowerGoblinEntity) zombie).isOnPlatform();

        // Un gobelin ne poursuit jamais au-delà de ~2 salles autour de sa salle,
        // et abandonne si le joueur s'éloigne trop ou change d'étage.
        if (target != null) {
            boolean valid = target instanceof ServerPlayerEntity sp
                && sp.isAlive() && !sp.isSpectator()
                && Math.abs(sp.getY() - sy) <= 8.0
                && Math.hypot(sp.getX() - sx, sp.getZ() - sz) <= GOBLIN_ROOM_LEASH
                && homeDist <= GOBLIN_ROOM_LEASH;
            if (!valid) {
                zombie.setTarget(null);
                target = null;
            }
        }

        if (target != null) {
            setFollowRange(zombie, chaseRange);
            return;
        }

        // Sans cible : mode passif, on reste dans sa salle. Le lanceur garde sa
        // plateforme (PlatformWanderGoal) ; un gobelin trop loin revient au bercail
        // avec une portée de détection nulle pour ne pas ré-accrocher en chemin.
        if (platformThrower) {
            setFollowRange(zombie, idleRange);
            return;
        }
        if (homeDist > GOBLIN_HOME_RADIUS) {
            setFollowRange(zombie, 0.0);
            var nav = zombie.getNavigation();
            if (nav != null) {
                nav.startMovingTo(sx, sy, sz, 1.0);
            }
        } else {
            setFollowRange(zombie, idleRange);
        }
    }

    private static void setFollowRange(net.minecraft.entity.mob.ZombieEntity zombie, double range) {
        var attr = zombie.getAttributeInstance(EntityAttributes.FOLLOW_RANGE);
        if (attr != null && attr.getBaseValue() != range) attr.setBaseValue(range);
    }

    public static boolean isInDungeon(BlockPos pos, DungeonData d, ServerWorld world) {
        if (!d.worldKey.equals(world.getRegistryKey().getValue())) return false;
        return pos.getX() >= d.origin.getX() && pos.getX() < d.origin.getX() + d.gridW * 10 + 10
            && pos.getZ() >= d.origin.getZ() && pos.getZ() < d.origin.getZ() + d.gridH * 10 + 10
            && pos.getY() >= d.origin.getY() && pos.getY() < d.origin.getY() + 20;
    }

    public static void checkFlecheTimers(ServerPlayerEntity player, long now) {
        PlayerModState state = PlayerModState.of(player);
        boolean isUsingFleche = player.isUsingItem() && FlecheComboData.isFleche(player.getActiveItem());
        var activeStack = player.getActiveItem();

        // Pause ou reprise du timer Sang
        if (isUsingFleche) {
            if (state.flechePauseMs == null) state.flechePauseMs = now;
        } else if (state.flechePauseMs != null) {
            long pausedMs = now - state.flechePauseMs;
            state.flechePauseMs = null;
            for (int i = 0; i < player.getInventory().size(); i++) {
                var stack = player.getInventory().getStack(i);
                if (FlecheComboData.isFleche(stack)) {
                    FlecheComboData.extendEndTime(stack, pausedMs);
                }
            }
        }

        // Vérifier expiration (sauf pour la flèche active)
        for (int i = 0; i < player.getInventory().size(); i++) {
            var stack = player.getInventory().getStack(i);
            if (!FlecheComboData.isFleche(stack)) continue;
            if (isUsingFleche && stack == activeStack) continue;
            FlecheComboData.checkExpired(stack);
        }
    }

    public static void processHolyWater(net.minecraft.server.MinecraftServer server) {
        long now = System.currentTimeMillis();
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            PlayerModState state = PlayerModState.of(player);
            if (state.holyWaterExpirations.isEmpty()) continue;
            if (!player.isAlive()) {
                state.holyWaterExpirations.clear();
                state.holyWaterLastHeal = 0L;
                continue;
            }
            state.holyWaterExpirations.removeIf(exp -> now >= exp);
            if (state.holyWaterExpirations.isEmpty()) {
                state.holyWaterLastHeal = 0L;
                continue;
            }
            if (state.holyWaterLastHeal != 0L && now - state.holyWaterLastHeal < 1000) continue;
            // Chaque fiole active soigne 0.5 coeur (1 HP) par seconde
            player.heal(state.holyWaterExpirations.size() * 1.0f);
            state.holyWaterLastHeal = now;
        }
    }

    public static void processIceDot(net.minecraft.server.MinecraftServer server) {
        if (server.getTicks() % 5 != 0) return;
        long now = System.currentTimeMillis();
        for (ServerWorld world : server.getWorlds()) {
            for (net.minecraft.entity.Entity entity : world.iterateEntities()) {
                if (!(entity instanceof LivingEntity living) || !living.isAlive()) continue;
                processDot(world, living, now,
                    com.dungeonmod.gameplay.EntityEffects.getIceUntil(living),
                    com.dungeonmod.gameplay.EntityEffects.getIceLastDamage(living),
                    com.dungeonmod.gameplay.EntityEffects::setIceLastDamage,
                    com.dungeonmod.gameplay.EntityEffects::clearIceDot,
                    net.minecraft.particle.ParticleTypes.SNOWFLAKE);
                processDot(world, living, now,
                    com.dungeonmod.gameplay.EntityEffects.getDarkUntil(living),
                    com.dungeonmod.gameplay.EntityEffects.getDarkLastDamage(living),
                    com.dungeonmod.gameplay.EntityEffects::setDarkLastDamage,
                    com.dungeonmod.gameplay.EntityEffects::clearDarkDot,
                    net.minecraft.particle.ParticleTypes.HAPPY_VILLAGER);
            }
        }
    }

    private static void processDot(ServerWorld world, LivingEntity living, long now,
                                   Long expireAt, Long lastDmg,
                                   java.util.function.BiConsumer<LivingEntity, Long> setLast,
                                   java.util.function.Consumer<LivingEntity> clear,
                                   net.minecraft.particle.ParticleEffect particle) {
        if (expireAt == null) return;
        if (now >= expireAt) { clear.accept(living); return; }
        if (lastDmg != null && now - lastDmg < 1000) return;
        // DOT glace/sombre : 0,5 cœur par seconde (1 PV/s), valeur voulue.
        living.damage(world, living.getDamageSources().magic(), 1.0f);
        setLast.accept(living, now);
        world.spawnParticles(particle, living.getX(), living.getY() + living.getHeight() * 0.8, living.getZ(),
            2, 0.4, 0.3, 0.4, 0.03);
    }

    public static void spawnBoneStars(net.minecraft.server.MinecraftServer server) {
        if (server.getTicks() % 2 != 0) return;
        long gameTime = server.getOverworld().getTime();
        for (ServerWorld world : server.getWorlds()) {
            for (net.minecraft.entity.Entity entity : world.iterateEntities()) {
                if (!(entity instanceof LivingEntity living)) continue;
                if (!living.isAlive()) continue;
                // L'étourdissement a sa propre durée (2 s), même si une autre Slowness est active.
                if (!com.dungeonmod.gameplay.EntityEffects.isStunned(living)) continue;
                var pos = entity.getPos();
                double y = pos.y + entity.getHeight() + 0.5;
                for (int i = 0; i < 4; i++) {
                    double angle = (gameTime * 0.3 + i * Math.PI / 2) % (Math.PI * 2);
                    double radius = 0.5;
                    double px = pos.x + Math.cos(angle) * radius;
                    double pz = pos.z + Math.sin(angle) * radius;
                    double py = y + Math.sin(gameTime * 0.2 + i) * 0.15;
                    world.spawnParticles(net.minecraft.particle.ParticleTypes.FIREWORK, px, py, pz, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
        }
    }
}
