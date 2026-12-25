package com.dungeonmod.entity;

import com.dungeonmod.ModItems;
import com.dungeonmod.entity.boss.BossCutsceneBase;
import com.dungeonmod.entity.boss.BossGate;
import com.dungeonmod.entity.boss.BossRoom;
import com.dungeonmod.network.BossCutscenePayload;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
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
    public static final int DEATH_CHEST_TICK = 30;
    public static final int DEATH_GATE_OPEN_TICK = 74;

    private static final Impl IMPL = new Impl();

    public static boolean isActiveFor(GoblinKingEntity king) { return IMPL.isActiveFor(king); }
    public static void startIntro(GoblinKingEntity king) { IMPL.startIntro(king); }
    public static void startDeath(GoblinKingEntity king) { IMPL.startDeath(king); }
    public static void tick(MinecraftServer server) { IMPL.tick(server); }
    public static boolean isPlayerActive(ServerPlayerEntity player) { return IMPL.isPlayerActive(player); }
    public static void removePlayer(UUID playerId) { IMPL.removePlayer(playerId); }
    public static void clear() { IMPL.clear(); }

    public static ItemStack createCrownStack() {
        var custom = ModItems.get("couronne_gobeline");
        if (custom != null) return custom.createStack();
        return new ItemStack(Blocks.GOLD_BLOCK.asItem());
    }

    private static final class Impl extends BossCutsceneBase<GoblinKingEntity> {
        private BossRoom hall = new BossRoom(0, 0, 0, 0, 0);
        private boolean discarded;
        private static final net.minecraft.block.Block GATE_BLOCK = Blocks.DARK_OAK_PLANKS;

        @Override
        protected void resetRuntime() {
            super.resetRuntime();
            hall = new BossRoom(0, 0, 0, 0, 0);
            discarded = false;
        }

        private void collectPlayers(ServerWorld sw, GoblinKingEntity king) {
            players.clear();
            double groundY = king.getStandPos().y;
            for (ServerPlayerEntity p : new ArrayList<>(sw.getPlayers())) {
                if (!p.isRemoved() && !p.isSpectator()
                        && BossGate.inRoom(p, king.getThroneHall(), groundY, 6.0)) {
                    players.add(p);
                }
            }
        }

        void startIntro(GoblinKingEntity king) {
            if (!(king.getWorld() instanceof ServerWorld sw)) return;
            begin(sw, king, Mode.INTRO);
            hall = king.getThroneHall();
            gateBlocks.clear();
            gateBlocks.addAll(king.getThroneGateBlocks());
            gateCenter = king.getThroneGateCenter();
            collectPlayers(sw, king);
            gatherPlayersInside(sw, king);
            sendCutscene(BossCutscenePayload.SCENE_GOBLIN_KING_INTRO,
                king.getStandPos(), king.getThroneYaw(), gateCenter, INTRO_DURATION);
        }

        private void gatherPlayersInside(ServerWorld sw, GoblinKingEntity king) {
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
            List<Vec3d> spots = findInsideSpots(sw, gate, dir, stand, stand.y, players.size());
            for (int i = 0; i < players.size(); i++) {
                ServerPlayerEntity p = players.get(i);
                Vec3d spot = spots.get(i % spots.size());
                float yaw = (float) (Math.toDegrees(Math.atan2(stand.z - spot.z, stand.x - spot.x)) - 90.0);
                p.teleportTo(new TeleportTarget(sw, spot, Vec3d.ZERO, yaw, 0.0f, TeleportTarget.NO_OP));
            }
        }

        /**
         * Cherche des places libres (sol solide, deux blocs d'air, pas de tapis ni
         * décoration) côté porte, au plus près de la position d'entrée idéale.
         */
        private List<Vec3d> findInsideSpots(ServerWorld sw, Vec3d gate, Vec3d dir, Vec3d stand,
                                            double groundY, int count) {
            int baseY = (int) Math.floor(groundY);
            Vec3d preferred = gate.add(dir.multiply(4.0));
            List<Vec3d> candidates = new ArrayList<>();
            // Ne jamais borner à 0 : les coordonnées du donjon sont souvent négatives.
            int minX = hall.minX() + 1, maxX = hall.maxX() - 1;
            int minZ = hall.minZ() + 1, maxZ = hall.maxZ() - 1;
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    if (!hall.contains(x, z)) continue;
                    double px = x + 0.5, pz = z + 0.5;
                    double along = (px - gate.x) * dir.x + (pz - gate.z) * dir.z;
                    if (along < 2.0 || along > 10.0) continue;
                    BlockPos floor = new BlockPos(x, baseY - 1, z);
                    var fs = sw.getBlockState(floor);
                    if (fs.isAir() || !fs.isSideSolidFullSquare(sw, floor, net.minecraft.util.math.Direction.UP)) continue;
                    if (!sw.getBlockState(new BlockPos(x, baseY, z)).isAir()) continue;
                    if (!sw.getBlockState(new BlockPos(x, baseY + 1, z)).isAir()) continue;
                    candidates.add(new Vec3d(px, baseY, pz));
                }
            }
            candidates.sort((a, b) -> Double.compare(a.squaredDistanceTo(preferred), b.squaredDistanceTo(preferred)));
            List<Vec3d> chosen = new ArrayList<>();
            for (Vec3d c : candidates) {
                boolean close = false;
                for (Vec3d o : chosen) {
                    if (o.squaredDistanceTo(c) < 0.75 * 0.75) { close = true; break; }
                }
                if (close) continue;
                chosen.add(c);
                if (chosen.size() >= count) break;
            }
            // Filet de sécurité : garde au moins un point valide, même si la salle est très meublée.
            while (chosen.size() < Math.max(1, count)) {
                double off = chosen.isEmpty() ? 0.0 : (chosen.size() % 2 == 0 ? 0.8 : -0.8) * ((chosen.size() + 1) / 2);
                Vec3d fallback = preferred.add(-dir.z * off, 0.0, dir.x * off);
                chosen.add(new Vec3d(MathHelper.clamp(fallback.x, hall.minX() + 1.5, hall.maxX() - 1.5),
                    groundY, MathHelper.clamp(fallback.z, hall.minZ() + 1.5, hall.maxZ() - 1.5)));
            }
            return chosen;
        }

        void startDeath(GoblinKingEntity king) {
            if (!(king.getWorld() instanceof ServerWorld sw)) return;
            begin(sw, king, Mode.DEATH);
            hall = king.getThroneHall();
            gateBlocks.clear();
            gateBlocks.addAll(king.getThroneGateBlocks());
            gateCenter = king.getThroneGateCenter();
            collectPlayers(sw, king);
            chestPos = findChestPos(sw, hall, king.getX(), king.getY(), king.getZ(), true, 5);
            dropChestFromSky = true;
            sendCutscene(BossCutscenePayload.SCENE_GOBLIN_KING_DEATH,
                king.getPos(), king.getThroneYaw(), gateCenter, DEATH_DURATION, DEATH_CHEST_TICK);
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

        private void tickDeath() {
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
            if (!chestSpawned && elapsed >= DEATH_CHEST_TICK) {
                spawnRewardChest(com.dungeonmod.block.RewardChests.COFFRE_ROI_GOBELIN,
                    createCrownStack(), 1.1f, 0.9f, 26, 16, true);
            }
            if (!gateOpened && elapsed >= DEATH_GATE_OPEN_TICK) openGate();
            if (elapsed >= DEATH_DURATION) finish();
        }

        private void closeGate() {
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

        private void openGate() {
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

        @Override
        protected void beforeClear() {
            if (mode != null && world != null && gateClosed && !gateOpened) openGate();
        }
    }
}
