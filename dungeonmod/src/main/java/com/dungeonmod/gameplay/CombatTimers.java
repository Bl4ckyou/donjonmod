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
import net.minecraft.util.math.BlockPos;
import java.util.*;
import com.dungeonmod.DungeonMod.DungeonData;
import static com.dungeonmod.DungeonMod.*;
import static com.dungeonmod.gameplay.ItemChecks.*;
import static com.dungeonmod.gameplay.ArmorEffects.*;
import static com.dungeonmod.gameplay.CombatTimers.*;

public final class CombatTimers {
    private CombatTimers() {}
    public static final Set<BlockPos> openedDoors = new HashSet<>();
    public static final Set<UUID> stunnedEntities = new HashSet<>();

    public static void clearAll() {
        openedDoors.clear();
        stunnedEntities.clear();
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
        if (openedDoors.contains(pos)) return false;
        if (state.get(DoorBlock.OPEN)) return false;

        // Open this door
        ((DoorBlock) state.getBlock()).setOpen(null, world, state, pos, true);
        openedDoors.add(pos);

        // Check for adjacent iron door (double door)
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                if (Math.abs(dx) + Math.abs(dz) > 1) continue;
                BlockPos adj = pos.add(dx, 0, dz);
                if (world.getBlockState(adj).isOf(Blocks.IRON_DOOR)) {
                    ((DoorBlock) world.getBlockState(adj).getBlock()).setOpen(null, world, world.getBlockState(adj), adj, true);
                    openedDoors.add(adj);
                }
            }
        }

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
        if (target instanceof ServerPlayerEntity sp && isHunterProne(sp)) {
            zombie.setTarget(null);
            target = null;
        }

        boolean skull = target instanceof ServerPlayerEntity sp && hasSkull(sp);
        double idleRange = skull ? 4.0 : 5.0;
        double chaseRange = skull ? 6.0 : 15.0;
        double sx = spawn.getX() + 0.5, sy = spawn.getY(), sz = spawn.getZ() + 0.5;

        if (target == null) {
            setFollowRange(zombie, idleRange);
            returnHomeIfFar(zombie, sx, sy, sz);
            return;
        }

        setFollowRange(zombie, chaseRange);
        if (target.squaredDistanceTo(sx, sy, sz) > chaseRange * chaseRange * 4) {
            zombie.setTarget(null);
            setFollowRange(zombie, idleRange);
            returnHomeIfFar(zombie, sx, sy, sz);
        }
    }

    private static void setFollowRange(net.minecraft.entity.mob.ZombieEntity zombie, double range) {
        var attr = zombie.getAttributeInstance(EntityAttributes.FOLLOW_RANGE);
        if (attr != null && attr.getBaseValue() != range) attr.setBaseValue(range);
    }

    private static void returnHomeIfFar(net.minecraft.entity.mob.ZombieEntity zombie, double x, double y, double z) {
        if (zombie.squaredDistanceTo(x, y, z) <= 25.0) return;
        var nav = zombie.getNavigation();
        if (nav != null && nav.isIdle()) {
            nav.startMovingTo(x, y, z, 1.0);
        }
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
        long now = System.currentTimeMillis();
        processDotMap(com.dungeonmod.item.BaguetteData.iceDot, com.dungeonmod.item.BaguetteData.iceDotLastDamage, server, now,
            net.minecraft.particle.ParticleTypes.SNOWFLAKE);
        processDotMap(com.dungeonmod.item.BaguetteData.darkDot, com.dungeonmod.item.BaguetteData.darkDotLastDamage, server, now,
            net.minecraft.particle.ParticleTypes.HAPPY_VILLAGER);
    }

    public static void processDotMap(java.util.Map<java.util.UUID, Long> dotMap,
                                       java.util.Map<java.util.UUID, Long> lastDmgMap,
                                       net.minecraft.server.MinecraftServer server, long now,
                                       net.minecraft.particle.ParticleEffect particle) {
        var it = dotMap.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            UUID eUuid = entry.getKey();
            long expireAt = entry.getValue();
            if (now >= expireAt) { it.remove(); lastDmgMap.remove(eUuid); continue; }
            Long lastDmg = lastDmgMap.get(eUuid);
            if (lastDmg != null && now - lastDmg < 1000) continue;
            for (ServerWorld world : server.getWorlds()) {
                Entity entity = world.getEntity(eUuid);
                if (entity == null || !entity.isAlive()) { it.remove(); lastDmgMap.remove(eUuid); break; }
                if (entity instanceof net.minecraft.entity.LivingEntity living) {
                    living.damage(world, living.getDamageSources().magic(), 2.0f);
                    lastDmgMap.put(eUuid, now);
                }
                world.spawnParticles(particle, entity.getX(), entity.getY() + entity.getHeight() * 0.8, entity.getZ(), 2, 0.4, 0.3, 0.4, 0.03);
                break;
            }
        }
    }

    public static void spawnBoneStars(net.minecraft.server.MinecraftServer server) {
        long gameTime = server.getOverworld().getTime();
        for (ServerWorld world : server.getWorlds()) {
            var it = stunnedEntities.iterator();
            while (it.hasNext()) {
                UUID uuid = it.next();
                Entity entity = world.getEntity(uuid);
                if (entity == null || !entity.isAlive()) {
                    it.remove();
                    continue;
                }
                if (entity instanceof LivingEntity living && living.hasStatusEffect(StatusEffects.SLOWNESS)) {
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
                } else {
                    it.remove();
                }
            }
        }
    }
}
