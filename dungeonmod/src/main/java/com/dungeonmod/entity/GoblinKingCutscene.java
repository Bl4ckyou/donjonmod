package com.dungeonmod.entity;

import com.dungeonmod.ModItems;
import com.dungeonmod.entity.boss.BossRoom;
import com.dungeonmod.network.BossCutscenePayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.TeleportTarget;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Cinématiques serveur du Roi Gobelin :
 * <ul>
 *   <li><b>Intro</b> : les joueurs sont rassemblés dans la salle du Trône 1,
 *       la porte se referme (palissade en chêne noir), le roi se lève de son
 *       trône et appelle sa première garde ; retour caméra sur le joueur.</li>
 *   <li><b>Défaite</b> : effondrement du roi, fumée, coffre au centre contenant
 *       la Couronne gobeline, ouverture de la porte, retour caméra.</li>
 * </ul>
 */
public final class GoblinKingCutscene {
    private GoblinKingCutscene() {}

    public static final int INTRO_DURATION = 126;
    public static final int INTRO_GATE_CLOSE_TICK = 18;
    public static final int INTRO_RISE_START_TICK = 26;

    public static final int DEATH_DURATION = 104;
    public static final int DEATH_DISCARD_TICK = 26;
    public static final int DEATH_CHEST_TICK = 44;
    public static final int DEATH_GATE_OPEN_TICK = 74;

    private enum Mode { INTRO, DEATH }

    private static Mode mode;
    private static int elapsed;
    private static GoblinKingEntity boss;
    private static ServerWorld world;
    private static final List<ServerPlayerEntity> players = new ArrayList<>();
    private static final List<BlockPos> gateBlocks = new ArrayList<>();
    private static Vec3d gateCenter = Vec3d.ZERO;
    private static BossRoom hall = new BossRoom(0, 0, 0, 0, 0);
    private static BlockPos chestPos;
    private static boolean gateClosed, gateOpened, chestSpawned, discarded;

    private static final net.minecraft.block.Block GATE_BLOCK = Blocks.DARK_OAK_PLANKS;

    private static void clearRuntime() {
        for (ServerPlayerEntity p : players) {
            if (!p.isRemoved()) ServerPlayNetworking.send(p, BossCutscenePayload.stop());
        }
        mode = null;
        elapsed = 0;
        boss = null;
        world = null;
        players.clear();
        gateBlocks.clear();
        gateCenter = Vec3d.ZERO;
        chestPos = null;
        gateClosed = gateOpened = chestSpawned = discarded = false;
    }

    public static boolean isActiveFor(GoblinKingEntity king) {
        return mode != null && boss == king;
    }

    private static void collectPlayers(ServerWorld sw, GoblinKingEntity king) {
        players.clear();
        double cx = king.getX(), cz = king.getZ();
        for (ServerPlayerEntity p : new ArrayList<>(sw.getPlayers())) {
            if (!p.isRemoved() && !p.isSpectator() && p.squaredDistanceTo(cx, king.getY(), cz) <= 48.0 * 48.0) {
                players.add(p);
            }
        }
    }

    public static void startIntro(GoblinKingEntity king) {
        if (!(king.getWorld() instanceof ServerWorld sw)) return;
        clearRuntime();
        mode = Mode.INTRO;
        boss = king;
        world = sw;
        elapsed = 0;
        hall = king.getThroneHall();
        gateBlocks.clear();
        gateBlocks.addAll(king.getThroneGateBlocks());
        gateCenter = king.getThroneGateCenter();
        collectPlayers(sw, king);
        gatherPlayersInside(sw, king);
        double cx = king.getStandPos().x, cy = king.getStandPos().y, cz = king.getStandPos().z;
        for (ServerPlayerEntity p : players) {
            ServerPlayNetworking.send(p, BossCutscenePayload.start(
                BossCutscenePayload.SCENE_GOBLIN_KING_INTRO, king.getId(),
                cx, cy, cz, king.getThroneYaw(),
                gateCenter.x, gateCenter.y, gateCenter.z, king.getThroneYaw() + 180.0f,
                INTRO_DURATION, ""));
        }
    }

    private static void gatherPlayersInside(ServerWorld sw, GoblinKingEntity king) {
        Vec3d stand = king.getStandPos();
        Vec3d gate = gateCenter;
        Vec3d dir = new Vec3d(stand.x - gate.x, 0, stand.z - gate.z);
        double len = dir.horizontalLength();
        if (len < 0.01) {
            double rad = Math.toRadians(king.getThroneYaw());
            dir = new Vec3d(-Math.sin(rad), 0, Math.cos(rad));
            len = 1.0;
        }
        dir = dir.multiply(1.0 / len);
        Vec3d side = new Vec3d(-dir.z, 0, dir.x);
        // Un peu à l'intérieur de la salle 1, face au trône.
        Vec3d base = findInsideSpot(sw, gate, dir, stand, king.getStandPos().y);
        float yaw = (float) (Math.toDegrees(Math.atan2(stand.z - base.z, stand.x - base.x)) - 90.0);
        int n = players.size();
        for (int i = 0; i < n; i++) {
            ServerPlayerEntity p = players.get(i);
            double off = (i - (n - 1) * 0.5) * 0.85;
            Vec3d spot = base.add(side.multiply(off));
            p.teleportTo(new TeleportTarget(sw, spot, Vec3d.ZERO, yaw, 0.0f, TeleportTarget.NO_OP));
        }
    }

    private static Vec3d findInsideSpot(ServerWorld sw, Vec3d gate, Vec3d dir, Vec3d stand, double groundY) {
        int baseY = (int) Math.floor(groundY);
        for (double d = 2.6; d <= 6.5; d += 0.4) {
            double px = gate.x + dir.x * d;
            double pz = gate.z + dir.z * d;
            int bx = (int) Math.floor(px), bz = (int) Math.floor(pz);
            if (hall.isDefined() && !hall.contains(bx, bz)) continue;
            BlockPos floor = new BlockPos(bx, baseY - 1, bz);
            var fs = sw.getBlockState(floor);
            if (fs.isAir() || !fs.isSideSolidFullSquare(sw, floor, net.minecraft.util.math.Direction.UP)) continue;
            if (!sw.getBlockState(new BlockPos(bx, baseY, bz)).isAir()) continue;
            if (!sw.getBlockState(new BlockPos(bx, baseY + 1, bz)).isAir()) continue;
            return new Vec3d(bx + 0.5, baseY, bz + 0.5);
        }
        Vec3d mid = gate.add(dir.multiply(4.0));
        return new Vec3d(mid.x, groundY, mid.z);
    }

    public static void startDeath(GoblinKingEntity king) {
        if (!(king.getWorld() instanceof ServerWorld sw)) return;
        clearRuntime();
        mode = Mode.DEATH;
        boss = king;
        world = sw;
        elapsed = 0;
        hall = king.getThroneHall();
        gateBlocks.clear();
        gateBlocks.addAll(king.getThroneGateBlocks());
        gateCenter = king.getThroneGateCenter();
        collectPlayers(sw, king);
        chestPos = findChestPos(sw, king.getX(), king.getY(), king.getZ());
        for (ServerPlayerEntity p : players) {
            ServerPlayNetworking.send(p, BossCutscenePayload.start(
                BossCutscenePayload.SCENE_GOBLIN_KING_DEATH, king.getId(),
                king.getX(), king.getY(), king.getZ(), king.getThroneYaw(),
                gateCenter.x, gateCenter.y, gateCenter.z, king.getThroneYaw() + 180.0f,
                DEATH_DURATION, ""));
        }
    }

    public static void tick(MinecraftServer server) {
        if (mode == null || world == null) return;
        elapsed++;
        players.removeIf(ServerPlayerEntity::isRemoved);
        for (ServerPlayerEntity p : players) {
            p.setVelocity(Vec3d.ZERO);
            p.velocityModified = true;
            p.fallDistance = 0;
        }
        if (mode == Mode.INTRO) tickIntro();
        else tickDeath();
    }

    private static void tickIntro() {
        if (elapsed == INTRO_GATE_CLOSE_TICK && !gateClosed) {
            gateClosed = true;
            closeGate();
        }
        if (elapsed == INTRO_RISE_START_TICK && boss != null && !boss.isRemoved()) {
            boss.startThroneRise();
        }
        if (elapsed >= INTRO_DURATION) {
            if (boss != null && !boss.isRemoved()) boss.onIntroFinished();
            finish();
        }
    }

    private static void tickDeath() {
        if (!discarded && elapsed == 6 && boss != null && !boss.isRemoved()) {
            Vec3d p = boss.getPos();
            world.playSound(null, p.x, p.y + 1.5, p.z, SoundEvents.ENTITY_WITHER_DEATH,
                SoundCategory.HOSTILE, 0.9f, 1.35f);
        }
        if (!discarded && elapsed >= DEATH_DISCARD_TICK) {
            discarded = true;
            if (boss != null && !boss.isRemoved()) {
                Vec3d p = boss.getPos();
                world.spawnParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y + 1.5, p.z, 46, 1.8, 1.6, 1.8, 0.04);
                world.spawnParticles(ParticleTypes.POOF, p.x, p.y + 1.2, p.z, 34, 1.5, 1.4, 1.5, 0.03);
                world.spawnParticles(ParticleTypes.CRIT, p.x, p.y + 1.6, p.z, 32, 1.5, 1.4, 1.5, 0.15);
                world.playSound(null, p.x, p.y + 1.2, p.z, SoundEvents.ENTITY_ENDERMAN_TELEPORT,
                    SoundCategory.HOSTILE, 1.5f, 0.55f);
                boss.discard();
            }
        }
        if (!chestSpawned && elapsed >= DEATH_CHEST_TICK) spawnChest();
        if (!gateOpened && elapsed >= DEATH_GATE_OPEN_TICK) openGate();
        if (elapsed >= DEATH_DURATION) finish();
    }

    public static net.minecraft.item.ItemStack createCrownStack() {
        var custom = ModItems.get("couronne_gobeline");
        if (custom != null) return custom.createStack();
        return new net.minecraft.item.ItemStack(Blocks.GOLD_BLOCK.asItem());
    }

    private static void spawnChest() {
        chestSpawned = true;
        if (chestPos == null) chestPos = findChestPos(world, boss != null ? boss.getX() : gateCenter.x,
            boss != null ? boss.getY() : gateCenter.y, boss != null ? boss.getZ() : gateCenter.z);
        if (chestPos == null) return;
        world.setBlockState(chestPos, Blocks.CHEST.getDefaultState(), 3);
        if (world.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
            chest.clear();
            chest.setStack(13, createCrownStack());
            chest.markDirty();
        }
        world.playSound(null, chestPos, SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.BLOCKS, 1.1f, 0.9f);
        world.spawnParticles(ParticleTypes.CLOUD, chestPos.getX() + 0.5, chestPos.getY() + 0.6, chestPos.getZ() + 0.5,
            26, 0.9, 0.5, 0.9, 0.03);
        world.spawnParticles(ParticleTypes.POOF, chestPos.getX() + 0.5, chestPos.getY() + 0.5, chestPos.getZ() + 0.5,
            16, 0.7, 0.4, 0.7, 0.02);
    }

    private static BlockPos findChestPos(ServerWorld sw, double x, double y, double z) {
        int cx = (int) Math.floor(x), cy = (int) Math.floor(y), cz = (int) Math.floor(z);
        for (int r = 0; r <= 5; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    int bx = cx + dx, bz = cz + dz;
                    if (hall.isDefined() && !hall.contains(bx, bz)) continue;
                    BlockPos pos = new BlockPos(bx, cy, bz);
                    if (sw.getBlockState(pos).isAir() && !sw.getBlockState(pos.down()).isAir()
                            && sw.getBlockState(pos.up()).isAir()) {
                        return pos;
                    }
                }
            }
        }
        return null;
    }

    private static void closeGate() {
        if (gateBlocks.isEmpty()) return;
        for (BlockPos pos : gateBlocks) {
            world.setBlockState(pos, GATE_BLOCK.getDefaultState(), 3);
            world.spawnParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                3, 0.3, 0.3, 0.3, 0.02);
        }
        world.spawnParticles(ParticleTypes.LARGE_SMOKE, gateCenter.x, gateCenter.y + 1.2, gateCenter.z,
            20, 1.4, 1.2, 1.4, 0.03);
        world.playSound(null, gateCenter.x, gateCenter.y + 1.0, gateCenter.z,
            SoundEvents.BLOCK_WOODEN_DOOR_CLOSE, SoundCategory.BLOCKS, 1.6f, 0.65f);
        world.playSound(null, gateCenter.x, gateCenter.y + 1.0, gateCenter.z,
            SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.BLOCKS, 0.7f, 0.55f);
    }

    private static void openGate() {
        gateOpened = true;
        for (BlockPos pos : gateBlocks) {
            if (!world.getBlockState(pos).isOf(GATE_BLOCK)) continue;
            world.setBlockState(pos, Blocks.AIR.getDefaultState(), 3);
            world.spawnParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                2, 0.3, 0.3, 0.3, 0.02);
        }
        world.spawnParticles(ParticleTypes.LARGE_SMOKE, gateCenter.x, gateCenter.y + 1.0, gateCenter.z,
            18, 1.3, 1.0, 1.3, 0.03);
        world.playSound(null, gateCenter.x, gateCenter.y + 1.0, gateCenter.z,
            SoundEvents.BLOCK_WOODEN_DOOR_OPEN, SoundCategory.BLOCKS, 1.5f, 0.7f);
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
        if (mode != null && world != null && gateClosed && !gateOpened) {
            openGate();
        }
        clearRuntime();
    }
}
