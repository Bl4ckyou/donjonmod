package com.dungeonmod.entity.boss;

import com.dungeonmod.network.BossCutscenePayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Base commune des cinématiques serveur de boss à deux temps (intro + défaite).
 * <p>Centralise l'état runtime (joueurs verrouillés, porte, coffre), l'envoi des
 * paquets client, la recherche de coffre et la remise à zéro. Les cinématiques
 * concrètes ne décrivent que leur mise en scène et leurs timings.
 */
public abstract class BossCutsceneBase<T extends Entity> {

    protected enum Mode { INTRO, DEATH }

    protected Mode mode;
    protected int elapsed;
    protected T boss;
    protected ServerWorld world;
    protected final List<ServerPlayerEntity> players = new ArrayList<>();
    protected final List<BlockPos> gateBlocks = new ArrayList<>();
    protected Vec3d gateCenter = Vec3d.ZERO;
    protected BlockPos chestPos;
    protected boolean gateClosed, gateOpened, chestSpawned;

    // ---------- Utilitaires partagés (Cyclope, Minotaure, Roi Gobelin) ----------

    public static void stopAll(Collection<ServerPlayerEntity> players) {
        for (ServerPlayerEntity p : players) {
            if (!p.isRemoved()) ServerPlayNetworking.send(p, BossCutscenePayload.stop());
        }
    }

    public static void lockPlayers(Collection<ServerPlayerEntity> players) {
        for (ServerPlayerEntity p : players) {
            if (p.isRemoved()) continue;
            p.setVelocity(Vec3d.ZERO);
            p.velocityModified = true;
            p.fallDistance = 0;
        }
    }

    /**
     * Cherche un bloc d'air au-dessus d'un sol solide autour de (x, y, z).
     * {@code bounds} peut être nul ; {@code requireHeadroom} exige un bloc d'air au-dessus.
     */
    public static BlockPos findChestPos(ServerWorld sw, BossRoom bounds, double x, double y, double z,
                                        boolean requireHeadroom, int maxRadius) {
        int cx = (int) Math.floor(x), cy = (int) Math.floor(y), cz = (int) Math.floor(z);
        for (int r = 0; r <= maxRadius; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    int bx = cx + dx, bz = cz + dz;
                    if (bounds != null && bounds.isDefined() && !bounds.contains(bx, bz)) continue;
                    BlockPos pos = new BlockPos(bx, cy, bz);
                    if (!sw.getBlockState(pos).isAir() || sw.getBlockState(pos.down()).isAir()) continue;
                    if (requireHeadroom && !sw.getBlockState(pos.up()).isAir()) continue;
                    return pos;
                }
            }
        }
        return null;
    }

    // ---------- Cycle de vie commun ----------

    /** Envoie stop aux joueurs, vide l'état et libère les références au monde. */
    protected void resetRuntime() {
        stopAll(players);
        mode = null;
        elapsed = 0;
        boss = null;
        world = null;
        players.clear();
        gateBlocks.clear();
        gateCenter = Vec3d.ZERO;
        chestPos = null;
        gateClosed = gateOpened = chestSpawned = false;
    }

    protected void begin(ServerWorld sw, T boss, Mode mode) {
        resetRuntime();
        this.mode = mode;
        this.boss = boss;
        this.world = sw;
        this.elapsed = 0;
    }

    public boolean isActiveFor(T other) {
        return mode != null && boss == other;
    }

    /** Avance la timeline et immobilise les joueurs (les déconnectés sont retirés). */
    protected void prepareTick() {
        elapsed++;
        players.removeIf(ServerPlayerEntity::isRemoved);
        lockPlayers(players);
    }

    /** Envoie la caméra de cinématique à tous les joueurs rassemblés. */
    protected void sendCutscene(int scene, Vec3d center, float facingYaw, Vec3d entrance, int durationTicks) {
        if (boss == null) return;
        for (ServerPlayerEntity p : players) {
            ServerPlayNetworking.send(p, BossCutscenePayload.start(
                scene, boss.getId(), center.x, center.y, center.z, facingYaw,
                entrance.x, entrance.y, entrance.z, facingYaw + 180.0f,
                durationTicks, ""));
        }
    }

    protected void spawnRewardChest(ItemStack reward, float soundVolume, float soundPitch,
                                    int cloudCount, int poofCount) {
        chestSpawned = true;
        if (chestPos == null || world == null) return;
        world.setBlockState(chestPos, Blocks.CHEST.getDefaultState(), 3);
        if (world.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
            chest.clear();
            chest.setStack(13, reward);
            chest.markDirty();
        }
        world.playSound(null, chestPos, SoundEvents.ENTITY_PLAYER_LEVELUP,
            SoundCategory.BLOCKS, soundVolume, soundPitch);
        world.spawnParticles(ParticleTypes.CLOUD,
            chestPos.getX() + 0.5, chestPos.getY() + 0.6, chestPos.getZ() + 0.5,
            cloudCount, 0.9, 0.5, 0.9, 0.03);
        world.spawnParticles(ParticleTypes.POOF,
            chestPos.getX() + 0.5, chestPos.getY() + 0.5, chestPos.getZ() + 0.5,
            poofCount, 0.7, 0.4, 0.7, 0.02);
    }

    protected void finish() {
        resetRuntime();
    }

    public void removePlayer(UUID playerId) {
        players.removeIf(p -> p.getUuid().equals(playerId));
    }

    /** Crochet avant nettoyage (ex. le Roi rouvre sa palissade si besoin). */
    protected void beforeClear() {}

    public void clear() {
        beforeClear();
        resetRuntime();
    }
}
