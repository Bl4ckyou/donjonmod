package com.dungeonmod.entity;

import com.dungeonmod.ModItems;
import com.dungeonmod.entity.boss.BossCutsceneBase;
import com.dungeonmod.entity.boss.BossRoom;
import com.dungeonmod.network.BossCutscenePayload;
import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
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
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.TeleportTarget;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Cinématiques serveur du Minotaure : arrivée dans la Centrale et défaite avec récompense. */
public final class MinotaurCutscene {
    private MinotaurCutscene() {}

    public static final int INTRO_DURATION = 120;
    public static final int INTRO_GATE_CLOSE_TICK = 56;
    public static final int DEATH_DECOMPOSE_START = 46;
    public static final int DEATH_DECOMPOSE_END = 92;
    public static final int DEATH_CHEST_TICK = 92;
    public static final int DEATH_GATE_OPEN_TICK = 154;
    public static final int DEATH_DURATION = 185;

    private static final Impl IMPL = new Impl();

    public static boolean isActiveFor(MinotaurEntity m) { return IMPL.isActiveFor(m); }
    public static void startIntro(MinotaurEntity m) { IMPL.startIntro(m); }
    public static void startDeath(MinotaurEntity m) { IMPL.startDeath(m); }
    public static void tick(MinecraftServer server) { IMPL.tick(server); }
    public static boolean isPlayerActive(ServerPlayerEntity player) { return IMPL.isPlayerActive(player); }
    public static void removePlayer(UUID playerId) { IMPL.removePlayer(playerId); }
    public static void clear() { IMPL.clear(); }

    public static ItemStack createRewardStack() {
        var custom = ModItems.get("glaive");
        ItemStack stack = custom != null ? custom.createStack() : new ItemStack(Items.IRON_SWORD);
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal("Glaive du Minotaure"));
        return stack;
    }

    private static final class Impl extends BossCutsceneBase<MinotaurEntity> {
        private Vec3d sceneCenter = Vec3d.ZERO;
        private float doorYaw;
        private Vec3d entrance = Vec3d.ZERO;
        private boolean decomposed;
        private final List<BlockPos> savedRoomBars = new ArrayList<>();
        private int savedMinX, savedMaxX, savedMinZ, savedMaxZ, savedMinY, savedMaxY;

        @Override
        protected void resetRuntime() {
            super.resetRuntime();
            sceneCenter = Vec3d.ZERO;
            doorYaw = 0.0f;
            entrance = Vec3d.ZERO;
            decomposed = false;
            savedRoomBars.clear();
        }

        private void collectPlayers(ServerWorld sw, MinotaurEntity m) {
            players.clear();
            for (ServerPlayerEntity p : new ArrayList<>(sw.getPlayers())) {
                if (!p.isRemoved() && !p.isSpectator() && p.squaredDistanceTo(m) <= 40.0 * 40.0) players.add(p);
            }
        }

        void startIntro(MinotaurEntity m) {
            if (!(m.getWorld() instanceof ServerWorld sw)) return;
            begin(sw, m, Mode.INTRO);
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
            sendCutscene(BossCutscenePayload.SCENE_MINOTAUR_INTRO, sceneCenter, doorYaw, entrance, INTRO_DURATION);
        }

        private Vec3d findInsideSpot(ServerWorld sw, Vec3d gate, Vec3d center, double groundY) {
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

        void startDeath(MinotaurEntity m) {
            if (!(m.getWorld() instanceof ServerWorld sw)) return;
            begin(sw, m, Mode.DEATH);
            BossRoom room = m.getRoom();
            sceneCenter = room.isDefined()
                ? new Vec3d(room.centerX(), m.getGroundY(), room.centerZ())
                : new Vec3d(m.getX(), m.getGroundY(), m.getZ());
            doorYaw = room.facingYaw();
            double rad = Math.toRadians(doorYaw);
            entrance = m.hasGate() ? m.getGateCenter()
                : new Vec3d(sceneCenter.x - Math.sin(rad) * 8.0, sceneCenter.y + 1.5, sceneCenter.z + Math.cos(rad) * 8.0);
            gateBlocks.clear();
            gateBlocks.addAll(m.getGateBlocks());
            savedRoomBars.clear();
            savedRoomBars.addAll(m.getRoomBars());
            gateCenter = entrance;
            if (room.isDefined()) {
                savedMinX = room.minX(); savedMaxX = room.maxX();
                savedMinZ = room.minZ(); savedMaxZ = room.maxZ();
            } else {
                savedMinX = (int) Math.floor(sceneCenter.x) - 10; savedMaxX = savedMinX + 20;
                savedMinZ = (int) Math.floor(sceneCenter.z) - 10; savedMaxZ = savedMinZ + 20;
            }
            savedMinY = (int) Math.floor(m.getGroundY()) - 2;
            savedMaxY = savedMinY + 20;
            chestPos = findChestPos(sw, null, sceneCenter.x, sceneCenter.y, sceneCenter.z, false, 4);
            collectPlayers(sw, m);
            dropChestFromSky = true;
            sendCutscene(BossCutscenePayload.SCENE_MINOTAUR_DEATH, sceneCenter, doorYaw, entrance,
                DEATH_DURATION, DEATH_CHEST_TICK);
        }

        void tick(MinecraftServer server) {
            if (mode == null || world == null) return;
            prepareTick();
            if (mode == Mode.INTRO) tickIntro();
            else tickDeath();
        }

        private void tickIntro() {
            if (elapsed == INTRO_GATE_CLOSE_TICK && !gateClosed) {
                gateClosed = true;
                if (boss != null && !boss.isRemoved()) boss.closeGate();
            }
            if (elapsed >= INTRO_DURATION) finish();
        }

        private void tickDeath() {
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
            if (elapsed == DEATH_CHEST_TICK && !chestSpawned) {
                spawnRewardChest(com.dungeonmod.block.RewardChests.COFFRE_MINOTAURE,
                    createRewardStack(), 1.05f, 0.9f, 24, 14, true);
            }
            if (elapsed == DEATH_GATE_OPEN_TICK && !gateOpened) openGate();
            if (elapsed >= DEATH_DURATION) finish();
        }

        private void spawnDecomposition() {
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

        private void openGate() {
            gateOpened = true;
            Set<BlockPos> toOpen = new HashSet<>(gateBlocks);
            toOpen.addAll(savedRoomBars);
            // Filet de sécurité (anciennes sauvegardes / NBT sans roomBars) :
            // scanne tout le volume de la Centrale pour retirer les barreaux de base.
            for (int x = savedMinX; x < savedMaxX; x++) {
                for (int z = savedMinZ; z < savedMaxZ; z++) {
                    for (int y = savedMinY; y <= savedMaxY; y++) {
                        BlockPos pos = new BlockPos(x, y, z);
                        if (world.getBlockState(pos).isOf(Blocks.IRON_BARS)) toOpen.add(pos);
                    }
                }
            }
            if (toOpen.isEmpty()) return;
            for (BlockPos pos : toOpen) {
                if (!world.getBlockState(pos).isOf(Blocks.IRON_BARS)) continue;
                world.setBlockState(pos, Blocks.AIR.getDefaultState(), 3);
                world.spawnParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    2, 0.3, 0.3, 0.3, 0.02);
                world.spawnParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5,
                    1, 0.25, 0.2, 0.25, 0.015);
            }
            world.spawnParticles(ParticleTypes.LARGE_SMOKE, gateCenter.x, gateCenter.y, gateCenter.z,
                22, 1.5, 1.3, 1.1, 0.03);
            world.playSound(null, gateCenter.x, gateCenter.y, gateCenter.z,
                SoundEvents.BLOCK_IRON_DOOR_OPEN, SoundCategory.BLOCKS, 1.8f, 0.65f);
        }
    }
}
