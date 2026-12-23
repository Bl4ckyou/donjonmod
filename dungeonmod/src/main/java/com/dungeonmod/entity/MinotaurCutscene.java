package com.dungeonmod.entity;

import com.dungeonmod.ModItems;
import com.dungeonmod.entity.boss.BossRoom;
import com.dungeonmod.loot.DungeonLoot;
import com.dungeonmod.network.BossCutscenePayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.TeleportTarget;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Cinématiques serveur du Minotaure : arrivée dans la Centrale et défaite avec récompense. */
public final class MinotaurCutscene {
    private MinotaurCutscene() {}

    public static final int INTRO_DURATION = 120;
    public static final int INTRO_GATE_CLOSE_TICK = 56;
    public static final int DEATH_DECOMPOSE_START = 46;
    public static final int DEATH_DECOMPOSE_END = 92;
    public static final int DEATH_ITEM_SPAWN = 86;
    public static final int DEATH_ITEM_ARRIVE = 140;
    public static final int DEATH_PICKUP_TICK = 146;
    public static final int DEATH_CHEST_TICK = 154;
    public static final int DEATH_GATE_OPEN_TICK = 172;
    public static final int DEATH_DURATION = 200;
    public static final double REWARD_START_HEIGHT = 14.0;

    private enum Mode { INTRO, DEATH }

    private static Mode mode;
    private static int elapsed;
    private static MinotaurEntity boss;
    private static final List<ServerPlayerEntity> players = new ArrayList<>();
    private static Vec3d itemStart = Vec3d.ZERO;
    private static BlockPos chestPos;
    private static boolean gateClosed, decomposed, itemSpawned, pickedUp, chestSpawned, gateOpened;
    private static ServerWorld world;
    private static Vec3d sceneCenter = Vec3d.ZERO;
    private static float doorYaw;
    private static Vec3d entrance = Vec3d.ZERO;
    private static final List<BlockPos> savedGateBlocks = new ArrayList<>();
    private static final List<BlockPos> savedRoomBars = new ArrayList<>();
    private static Vec3d savedGateCenter = Vec3d.ZERO;

    private static void clearRuntime() {
        mode = null;
        elapsed = 0;
        boss = null;
        world = null;
        players.clear();
        itemStart = Vec3d.ZERO;
        sceneCenter = Vec3d.ZERO;
        chestPos = null;
        gateClosed = decomposed = itemSpawned = pickedUp = chestSpawned = gateOpened = false;
        savedGateBlocks.clear();
        savedRoomBars.clear();
        savedGateCenter = Vec3d.ZERO;
    }

    private static void collectPlayers(ServerWorld sw, MinotaurEntity m) {
        players.clear();
        for (ServerPlayerEntity p : new ArrayList<>(sw.getPlayers())) {
            if (!p.isRemoved() && p.squaredDistanceTo(m) <= 40.0 * 40.0) players.add(p);
        }
    }

    public static void startIntro(MinotaurEntity m) {
        if (!(m.getWorld() instanceof ServerWorld sw)) return;
        clearRuntime();
        mode = Mode.INTRO;
        boss = m;
        world = sw;
        elapsed = 0;
        BossRoom room = m.getRoom();
        sceneCenter = room.isDefined()
            ? new Vec3d(room.centerX(), m.getGroundY(), room.centerZ())
            : new Vec3d(m.getX(), m.getGroundY(), m.getZ());
        doorYaw = room.facingYaw();
        double rad = Math.toRadians(doorYaw);
        entrance = m.hasGate() ? m.getGateCenter()
            : new Vec3d(sceneCenter.x - Math.sin(rad) * 8.0, sceneCenter.y + 1.5, sceneCenter.z + Math.cos(rad) * 8.0);
        collectPlayers(sw, m);
        // Avance les joueurs à l'intérieur de la chambre avant la fermeture de
        // la grille : la caméra revient ainsi sur eux enfermés dans la salle.
        Vec3d inside = findInsideSpot(sw, entrance, sceneCenter, m.getGroundY());
        double ix = sceneCenter.x - entrance.x, iz = sceneCenter.z - entrance.z;
        double ilen = Math.hypot(ix, iz);
        if (ilen < 0.01) { ix = 0.0; iz = 1.0; ilen = 1.0; }
        ix /= ilen; iz /= ilen;
        double sx = -iz, sz = ix;
        float insideYaw = (float) (Math.toDegrees(Math.atan2(sceneCenter.z - inside.z, sceneCenter.x - inside.x)) - 90.0);
        for (int i = 0; i < players.size(); i++) {
            ServerPlayerEntity p = players.get(i);
            double off = (i - (players.size() - 1) * 0.5) * 0.75;
            Vec3d spot = inside.add(sx * off, 0.0, sz * off);
            p.teleportTo(new TeleportTarget(sw, spot, Vec3d.ZERO, insideYaw, 0.0f, TeleportTarget.NO_OP));
        }
        for (ServerPlayerEntity p : players) {
            ServerPlayNetworking.send(p, BossCutscenePayload.start(
                BossCutscenePayload.SCENE_MINOTAUR_INTRO, m.getId(),
                sceneCenter.x, sceneCenter.y, sceneCenter.z, doorYaw,
                entrance.x, entrance.y, entrance.z, doorYaw + 180.0f,
                INTRO_DURATION, ""));
        }
    }

    private static Vec3d findInsideSpot(ServerWorld sw, Vec3d gate, Vec3d center, double groundY) {
        double ix = center.x - gate.x, iz = center.z - gate.z;
        double len = Math.hypot(ix, iz);
        if (len < 0.01) { ix = 0.0; iz = 1.0; len = 1.0; }
        ix /= len; iz /= len;
        int baseY = (int) Math.floor(groundY);
        for (double d = 2.6; d <= 5.0; d += 0.4) {
            double px = gate.x + ix * d, pz = gate.z + iz * d;
            int bx = (int) Math.floor(px), bz = (int) Math.floor(pz);
            for (int fy = baseY - 1; fy >= baseY - 2; fy--) {
                BlockPos floorBlock = new BlockPos(bx, fy, bz);
                var floorState = sw.getBlockState(floorBlock);
                if (floorState.isAir()) continue;
                double top = fy + floorState.getCollisionShape(sw, floorBlock)
                    .getMax(net.minecraft.util.math.Direction.Axis.Y);
                BlockPos feet = new BlockPos(bx, (int) Math.floor(top + 0.01), bz);
                if (sw.getBlockState(feet).isAir() && sw.getBlockState(feet.up()).isAir()) {
                    return new Vec3d(bx + 0.5, top, bz + 0.5);
                }
            }
        }
        return new Vec3d(gate.x + ix * 3.2, groundY, gate.z + iz * 3.2);
    }
    public static void startDeath(MinotaurEntity m) {
        if (!(m.getWorld() instanceof ServerWorld sw)) return;
        clearRuntime();
        mode = Mode.DEATH;
        boss = m;
        world = sw;
        elapsed = 0;
        BossRoom room = m.getRoom();
        sceneCenter = room.isDefined()
            ? new Vec3d(room.centerX(), m.getGroundY(), room.centerZ())
            : new Vec3d(m.getX(), m.getGroundY(), m.getZ());
        doorYaw = room.facingYaw();
        double rad = Math.toRadians(doorYaw);
        entrance = m.hasGate() ? m.getGateCenter()
            : new Vec3d(sceneCenter.x - Math.sin(rad) * 8.0, sceneCenter.y + 1.5, sceneCenter.z + Math.cos(rad) * 8.0);
        savedGateBlocks.clear();
        savedGateBlocks.addAll(m.getGateBlocks());
        savedGateCenter = entrance;
        itemStart = new Vec3d(sceneCenter.x, sceneCenter.y + 14.0, sceneCenter.z);
        chestPos = findChestPos(sw, sceneCenter);
        collectPlayers(sw, m);
        for (ServerPlayerEntity p : players) {
            ServerPlayNetworking.send(p, BossCutscenePayload.start(
                BossCutscenePayload.SCENE_MINOTAUR_DEATH, m.getId(),
                sceneCenter.x, sceneCenter.y, sceneCenter.z, doorYaw,
                entrance.x, entrance.y, entrance.z, doorYaw + 180.0f,
                DEATH_DURATION, "§cLe gardien de la Centrale est vaincu"));
        }
    }

    private static void lockPlayers() {
        players.removeIf(ServerPlayerEntity::isRemoved);
        for (ServerPlayerEntity p : players) {
            p.setVelocity(Vec3d.ZERO);
            p.velocityModified = true;
            p.fallDistance = 0;
        }
    }

    public static void tick(MinecraftServer server) {
        if (mode == null || world == null) return;
        elapsed++;
        lockPlayers();
        if (mode == Mode.INTRO) tickIntro();
        else tickDeath();
    }

    private static void tickIntro() {
        if (elapsed == INTRO_GATE_CLOSE_TICK && !gateClosed) {
            gateClosed = true;
            if (boss != null && !boss.isRemoved()) boss.closeGate();
        }
        if (elapsed >= INTRO_DURATION) finish();
    }
    private static void tickDeath() {
        if (elapsed == DEATH_DECOMPOSE_START) {
            if (boss != null && !boss.isRemoved()) {
                boss.setAttackState(MinotaurAttack.DECOMPOSE.code());
            }
            world.playSound(null, sceneCenter.x, sceneCenter.y + 1.0, sceneCenter.z,
                SoundEvents.ENTITY_GENERIC_EXTINGUISH_FIRE, SoundCategory.HOSTILE, 1.6f, 0.55f);
        }
        if (elapsed >= DEATH_DECOMPOSE_START && elapsed < DEATH_DECOMPOSE_END) {
            spawnDecomposition();
        }
        if (elapsed == DEATH_DECOMPOSE_END && !decomposed) {
            decomposed = true;
            if (boss != null && !boss.isRemoved()) {
                Vec3d p = boss.getPos();
                world.spawnParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y + 1.0, p.z, 40, 1.8, 1.0, 1.8, 0.04);
                world.spawnParticles(ParticleTypes.POOF, p.x, p.y + 0.8, p.z, 30, 1.6, 0.9, 1.6, 0.03);
                world.spawnParticles(ParticleTypes.CRIT, p.x, p.y + 1.2, p.z, 30, 1.5, 1.0, 1.5, 0.16);
                world.playSound(null, p.x, p.y + 1.0, p.z,
                    SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.HOSTILE, 1.5f, 0.6f);
                boss.discard();
            }
        }
        if (elapsed == DEATH_ITEM_SPAWN && !itemSpawned) startRewardDrop();
        if (elapsed >= DEATH_ITEM_SPAWN && elapsed < DEATH_PICKUP_TICK) {
            float t = MathHelper.clamp((elapsed - DEATH_ITEM_SPAWN) / (float) (DEATH_ITEM_ARRIVE - DEATH_ITEM_SPAWN), 0.0f, 1.0f);
            float e = t * t * (3.0f - 2.0f * t);
            Vec3d target = rewardTarget();
            Vec3d pos = new Vec3d(
                MathHelper.lerp(e, itemStart.x, target.x),
                MathHelper.lerp(e, itemStart.y, target.y),
                MathHelper.lerp(e, itemStart.z, target.z));
            if (elapsed % 2 == 0) {
                world.spawnParticles(ParticleTypes.ENCHANT, pos.x, pos.y + 0.2, pos.z, 3, 0.25, 0.25, 0.25, 0.02);
            }
        }
        if (elapsed == DEATH_PICKUP_TICK && !pickedUp) pickUpReward();
        if (elapsed == DEATH_CHEST_TICK && !chestSpawned) spawnChest();
        if (elapsed == DEATH_GATE_OPEN_TICK && !gateOpened) openGate();
        if (elapsed >= DEATH_DURATION) finish();
    }
    private static void spawnDecomposition() {
        if (boss == null || boss.isRemoved()) return;
        Vec3d p = boss.getPos();
        double progress = (elapsed - DEATH_DECOMPOSE_START) / (double) (DEATH_DECOMPOSE_END - DEATH_DECOMPOSE_START);
        int count = 3 + (int) (progress * 5.0);
        for (int i = 0; i < count; i++) {
            double ox = (world.random.nextDouble() - 0.5) * 2.4;
            double oz = (world.random.nextDouble() - 0.5) * 2.4;
            double oy = world.random.nextDouble() * (2.6 - progress * 1.2);
            world.spawnParticles(i % 3 == 0 ? ParticleTypes.SMOKE : (i % 3 == 1 ? ParticleTypes.POOF : ParticleTypes.FLAME),
                p.x + ox, p.y + oy, p.z + oz, 1, 0.15, 0.2, 0.15, 0.02);
        }
        if (elapsed % 6 == 0) {
            world.spawnParticles(ParticleTypes.CRIT, p.x, p.y + 1.0, p.z, 6, 1.1, 0.8, 1.1, 0.12);
        }
    }

    public static ItemStack createRewardStack() {
        var custom = ModItems.get("glaive");
        ItemStack stack = custom != null ? custom.createStack() : new ItemStack(Items.IRON_SWORD);
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal("§9Glaive du Minotaure"));
        return stack;
    }

    private static void startRewardDrop() {
        itemSpawned = true;
        world.playSound(null, itemStart.x, itemStart.y, itemStart.z,
            SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.BLOCKS, 1.2f, 1.4f);
        world.spawnParticles(ParticleTypes.ENCHANT, itemStart.x, itemStart.y, itemStart.z,
            16, 0.4, 0.3, 0.4, 0.05);
    }

    private static ServerPlayerEntity primaryPlayer() {
        ServerPlayerEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (ServerPlayerEntity p : players) {
            if (p.isRemoved() || p.isDead()) continue;
            double d = p.squaredDistanceTo(sceneCenter.x, sceneCenter.y, sceneCenter.z);
            if (d < bestDist) { bestDist = d; best = p; }
        }
        return best;
    }

    private static Vec3d rewardTarget() {
        ServerPlayerEntity p = primaryPlayer();
        if (p != null) return new Vec3d(p.getX(), p.getY() + 1.0, p.getZ());
        return new Vec3d(sceneCenter.x, sceneCenter.y + 1.2, sceneCenter.z);
    }
    private static void pickUpReward() {
        pickedUp = true;
        ServerPlayerEntity p = primaryPlayer();
        if (p == null) return;
        ItemStack stack = createRewardStack();
        boolean added = p.getInventory().insertStack(stack);
        if (!added && !stack.isEmpty()) {
            ItemEntity drop = new ItemEntity(world, p.getX(), p.getY() + 0.5, p.getZ(), stack);
            drop.setPickupDelay(0);
            world.spawnEntity(drop);
        }
        p.sendMessage(Text.literal("§6Vous récupérez le §9Glaive du Minotaure§6 !"), false);
        p.playSoundToPlayer(SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 1.0f, 1.2f);
        world.spawnParticles(ParticleTypes.ENCHANT, p.getX(), p.getY() + 1.2, p.getZ(), 30, 0.8, 0.8, 0.8, 0.25);
        world.spawnParticles(ParticleTypes.CRIT, p.getX(), p.getY() + 1.0, p.getZ(), 18, 0.7, 0.7, 0.7, 0.15);
    }

    private static void spawnChest() {
        chestSpawned = true;
        if (chestPos == null) chestPos = findChestPos(world, sceneCenter);
        if (chestPos == null) return;
        world.setBlockState(chestPos, Blocks.CHEST.getDefaultState(), 3);
        DungeonLoot.fillChest(world, chestPos, new java.util.Random(), "Centrale", (int) Math.floor(sceneCenter.y));
        world.playSound(null, chestPos, SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.BLOCKS, 1.0f, 1.0f);
        world.spawnParticles(ParticleTypes.CLOUD, chestPos.getX() + 0.5, chestPos.getY() + 0.6, chestPos.getZ() + 0.5,
            24, 0.9, 0.5, 0.9, 0.03);
        world.spawnParticles(ParticleTypes.POOF, chestPos.getX() + 0.5, chestPos.getY() + 0.5, chestPos.getZ() + 0.5,
            14, 0.7, 0.4, 0.7, 0.02);
    }

    private static void openGate() {
        gateOpened = true;
        java.util.Set<BlockPos> toOpen = new java.util.HashSet<>(savedGateBlocks);
        toOpen.addAll(savedRoomBars);
        if (toOpen.isEmpty()) return;
        for (BlockPos pos : toOpen) {
            if (!world.getBlockState(pos).isOf(Blocks.IRON_BARS)) continue;
            world.setBlockState(pos, Blocks.AIR.getDefaultState(), 3);
            world.spawnParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                2, 0.3, 0.3, 0.3, 0.02);
            world.spawnParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5,
                1, 0.25, 0.2, 0.25, 0.015);
        }
        world.spawnParticles(ParticleTypes.LARGE_SMOKE, savedGateCenter.x, savedGateCenter.y, savedGateCenter.z,
            22, 1.5, 1.3, 1.1, 0.03);
        world.playSound(null, savedGateCenter.x, savedGateCenter.y, savedGateCenter.z,
            SoundEvents.BLOCK_IRON_DOOR_OPEN, SoundCategory.BLOCKS, 1.8f, 0.65f);
    }

    private static BlockPos findChestPos(ServerWorld sw, Vec3d center) {
        int cx = (int) Math.floor(center.x);
        int cy = (int) Math.floor(center.y);
        int cz = (int) Math.floor(center.z);
        for (int r = 0; r <= 4; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    BlockPos pos = new BlockPos(cx + dx, cy, cz + dz);
                    if (sw.getBlockState(pos).isAir() && !sw.getBlockState(pos.down()).isAir()) return pos;
                }
            }
        }
        return null;
    }

    private static void finish() {
        for (ServerPlayerEntity p : players) {
            if (!p.isRemoved()) ServerPlayNetworking.send(p, BossCutscenePayload.stop());
        }
        clearRuntime();
    }

    public static void removePlayer(UUID playerId) {
        players.removeIf(p -> p.getUuid().equals(playerId));
    }

    public static void clear() {
        clearRuntime();
    }
}
