package com.dungeonmod.entity.boss;

import com.dungeonmod.block.RewardChestBlockEntity;
import com.dungeonmod.block.RewardChests;
import com.dungeonmod.network.BossCutscenePayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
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

    // Chute cinématique des coffres de boss (BlockDisplay -> vrai coffre à l'atterrissage)
    public static final int CHEST_FALL_HEIGHT = 8;
    public static final int CHEST_FALL_TICKS = 26;
    private UUID chestDisplayId;
    private Block pendingChestBlock;
    private ItemStack pendingChestReward;
    private Direction pendingChestFacing = Direction.NORTH;
    private int chestFallTicks;
    private float chestSoundVolume = 1f, chestSoundPitch = 1f;
    private int chestCloudCount, chestPoofCount;
    /** Hauteur de chute du coffre (adaptée aux salles basses). */
    protected int chestFallHeight = CHEST_FALL_HEIGHT;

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
        removeChestDisplay();
        mode = null;
        elapsed = 0;
        boss = null;
        world = null;
        players.clear();
        gateBlocks.clear();
        gateCenter = Vec3d.ZERO;
        chestPos = null;
        gateClosed = gateOpened = chestSpawned = false;
        pendingChestBlock = null;
        pendingChestReward = null;
        chestFallTicks = 0;
        dropChestFromSky = false;
        chestFallHeight = CHEST_FALL_HEIGHT;
    }

    private void removeChestDisplay() {
        if (world == null || chestDisplayId == null) {
            chestDisplayId = null;
            return;
        }
        Entity display = world.getEntity(chestDisplayId);
        if (display != null) display.discard();
        chestDisplayId = null;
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

    /** Vrai si ce joueur participe à la cinématique en cours (donc protégé des dégâts). */
    public boolean isPlayerActive(ServerPlayerEntity player) {
        return mode != null && player != null && players.contains(player);
    }

    /** Avance la timeline et immobilise les joueurs (les déconnectés sont retirés). */
    protected void prepareTick() {
        elapsed++;
        players.removeIf(ServerPlayerEntity::isRemoved);
        lockPlayers(players);
        tickFallingChest();
    }

    /** Envoie la caméra de cinématique à tous les joueurs rassemblés. */
    protected void sendCutscene(int scene, Vec3d center, float facingYaw, Vec3d entrance, int durationTicks) {
        sendCutscene(scene, center, facingYaw, entrance, durationTicks, -1);
    }

    /** Variante avec les timings du coffre de boss qui tombe du ciel. */
    protected void sendCutscene(int scene, Vec3d center, float facingYaw, Vec3d entrance,
                                int durationTicks, int chestStartTick) {
        if (boss == null) return;
        double cx = chestPos != null ? chestPos.getX() + 0.5 : center.x;
        double cy = chestPos != null ? chestPos.getY() + 0.5 : center.y;
        double cz = chestPos != null ? chestPos.getZ() + 0.5 : center.z;
        int fall = chestStartTick >= 0 && dropChestFromSky ? CHEST_FALL_TICKS : 0;
        for (ServerPlayerEntity p : players) {
            ServerPlayNetworking.send(p, BossCutscenePayload.start(
                scene, boss.getId(), center.x, center.y, center.z, facingYaw,
                entrance.x, entrance.y, entrance.z, facingYaw + 180.0f,
                durationTicks, "", cx, cy, cz, chestStartTick, fall, chestFallHeight));
        }
    }

    /** Indique si le coffre de cette cinématique tombera du ciel (renseigné par la sous-classe). */
    protected boolean dropChestFromSky = false;

    protected Direction chestFacingTowardPlayers() {
        if (players.isEmpty()) return Direction.NORTH;
        ServerPlayerEntity nearest = null;
        double best = Double.MAX_VALUE;
        for (ServerPlayerEntity p : players) {
            if (p.isRemoved()) continue;
            double d = p.squaredDistanceTo(chestPos.getX() + 0.5, chestPos.getY() + 0.5, chestPos.getZ() + 0.5);
            if (d < best) { best = d; nearest = p; }
        }
        if (nearest == null) return Direction.NORTH;
        double dx = nearest.getX() - (chestPos.getX() + 0.5);
        double dz = nearest.getZ() - (chestPos.getZ() + 0.5);
        if (Math.abs(dx) > Math.abs(dz)) return dx > 0 ? Direction.EAST : Direction.WEST;
        return dz > 0 ? Direction.SOUTH : Direction.NORTH;
    }

    /**
     * Fait apparaître le coffre de récompense. Avec {@code dropFromSky}, une
     * BlockDisplay (modèle statique du coffre) tombe du plafond puis laisse
     * place au vrai coffre GeckoLib ouvrable à l'atterrissage.
     */
    protected void spawnRewardChest(Block chestBlock, ItemStack reward, float soundVolume, float soundPitch,
                                    int cloudCount, int poofCount, boolean dropFromSky) {
        chestSpawned = true;
        if (chestPos == null || world == null) return;
        Direction facing = chestFacingTowardPlayers();
        this.chestSoundVolume = soundVolume;
        this.chestSoundPitch = soundPitch;
        this.chestCloudCount = cloudCount;
        this.chestPoofCount = poofCount;
        if (!dropFromSky) {
            placeRewardChest(chestBlock, reward, facing);
            return;
        }
        pendingChestBlock = chestBlock;
        pendingChestReward = reward;
        pendingChestFacing = facing;
        chestFallTicks = 0;
        DisplayEntity.BlockDisplayEntity display = new DisplayEntity.BlockDisplayEntity(EntityType.BLOCK_DISPLAY, world);
        display.setBlockState(RewardChests.state(chestBlock, facing, true));
        display.setInvulnerable(true);
        display.setNoGravity(true);
        display.refreshPositionAndAngles(chestPos.getX() + 0.5, chestPos.getY() + 0.5 + chestFallHeight,
            chestPos.getZ() + 0.5, 0f, 0f);
        world.spawnEntity(display);
        chestDisplayId = display.getUuid();
    }

    private void tickFallingChest() {
        if (pendingChestBlock == null || chestPos == null || world == null) return;
        chestFallTicks++;
        double t = MathHelperClamp(chestFallTicks / (double) CHEST_FALL_TICKS);
        double y = chestPos.getY() + 0.5 + chestFallHeight * (1.0 - t * t);
        if (chestDisplayId != null) {
            Entity display = world.getEntity(chestDisplayId);
            if (display != null) {
                display.refreshPositionAndAngles(chestPos.getX() + 0.5, y, chestPos.getZ() + 0.5, 0f, 0f);
                display.setVelocity(Vec3d.ZERO);
                display.velocityModified = true;
            }
        }
        if (chestFallTicks >= CHEST_FALL_TICKS) completeFallingChest();
    }

    private static double MathHelperClamp(double t) {
        return t < 0.0 ? 0.0 : Math.min(1.0, t);
    }

    private void completeFallingChest() {
        if (pendingChestBlock == null || world == null || chestPos == null) return;
        Block block = pendingChestBlock;
        ItemStack reward = pendingChestReward;
        Direction facing = pendingChestFacing;
        removeChestDisplay();
        pendingChestBlock = null;
        pendingChestReward = null;
        placeRewardChest(block, reward, facing);
        if (world != null && chestPos != null) {
            world.playSound(null, chestPos.getX() + 0.5, chestPos.getY(), chestPos.getZ() + 0.5,
                SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.BLOCKS, 0.85f, 0.72f);
            world.spawnParticles(ParticleTypes.CLOUD,
                chestPos.getX() + 0.5, chestPos.getY() + 0.2, chestPos.getZ() + 0.5,
                10, 0.9, 0.15, 0.9, 0.04);
        }
    }

    private void placeRewardChest(Block block, ItemStack reward, Direction facing) {
        if (chestPos == null || world == null) return;
        world.setBlockState(chestPos, RewardChests.state(block, facing, false), 3);
        if (world.getBlockEntity(chestPos) instanceof RewardChestBlockEntity chest) {
            chest.clear();
            chest.setStack(13, reward);
            chest.markDirty();
        }
        world.playSound(null, chestPos.getX() + 0.5, chestPos.getY() + 0.4, chestPos.getZ() + 0.5,
            SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.BLOCKS, chestSoundVolume, chestSoundPitch);
        world.spawnParticles(ParticleTypes.CLOUD,
            chestPos.getX() + 0.5, chestPos.getY() + 0.6, chestPos.getZ() + 0.5,
            chestCloudCount, 0.9, 0.5, 0.9, 0.03);
        world.spawnParticles(ParticleTypes.POOF,
            chestPos.getX() + 0.5, chestPos.getY() + 0.5, chestPos.getZ() + 0.5,
            chestPoofCount, 0.7, 0.4, 0.7, 0.02);
    }

    protected void finish() {
        if (pendingChestBlock != null) completeFallingChest();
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
