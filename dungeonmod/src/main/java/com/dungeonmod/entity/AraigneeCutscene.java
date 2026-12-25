package com.dungeonmod.entity;

import com.dungeonmod.ModItems;
import com.dungeonmod.block.RewardChests;
import com.dungeonmod.entity.boss.BossCutsceneBase;
import com.dungeonmod.entity.boss.BossGate;
import com.dungeonmod.entity.boss.BossRoom;
import com.dungeonmod.gameplay.CombatTimers;
import com.dungeonmod.network.BossCutscenePayload;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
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
 * Cinématiques serveur de l'Araignée de l'Intendant.
 *
 * <p>L'aile de l'Intendant compte trois salles en L (Int1 la porte en fer,
 * Int2 la salle centrale, Int3 le piano). La cinématique d'intro les traverse
 * toutes : la porte en fer claque, l'araignée se déroule au fil dans la salle
 * du piano, elle file au sol autour des joueurs regroupés dans Int2, passe
 * devant la porte close dans Int1, revient dans Int2, remonte au fil au
 * plafond au-dessus des joueurs, puis la caméra glisse dans son point de vue
 * avant de revenir dans les yeux du joueur.</p>
 */
public final class AraigneeCutscene {
    private AraigneeCutscene() {}

    public static final int INTRO_DURATION = 288;
    public static final int INTRO_DOOR_CLOSE_TICK = 8;
    public static final int INTRO_REVEAL_TICK = 18;
    public static final int INTRO_DESCENT_START = 28;
    public static final int INTRO_LAND_TICK = 76;
    public static final int INTRO_TOUR_START = 76;
    /** Coupes de caméra : porte, Int3, Int2, Int1, Int2 (remontée), POV, retour joueur. */
    public static final int SHOT_DOOR_END = 30;
    public static final int SHOT_INT3_END = 98;
    public static final int SHOT_INT2_END = 160;
    public static final int SHOT_INT1_END = 208;
    public static final int SHOT_CLIMB_END = 242;
    /** Durée du fondu (glissement) caméra externe → POV et POV → yeux du joueur. */
    public static final int SHOT_POV_BLEND = 12;
    public static final int SHOT_POV_END = 266;

    public static final int DEATH_DURATION = 150;
    public static final int DEATH_KILL_MINIONS_TICK = 3;
    public static final int DEATH_FALL_START = 4;
    public static final int DEATH_FALL_END = 22;
    public static final int DEATH_DISCARD_TICK = 54;
    public static final int DEATH_CHEST_TICK = 60;
    public static final int DEATH_SHOT_DOOR_TICK = 120;
    public static final int DEATH_DOOR_OPEN_TICK = 124;
    public static final int DEATH_RETURN_START = 142;
    /** Lueur laissée aux joueurs après la défaite (le temps d'ouvrir le coffre). */
    public static final int DEATH_AFTERGLOW_TICKS = 1200;

    private static final Impl IMPL = new Impl();

    public static boolean isActiveFor(AraigneeEntity boss) { return IMPL.isActiveFor(boss); }
    public static void startIntro(AraigneeEntity boss) { IMPL.startIntro(boss); }
    public static void startDeath(AraigneeEntity boss) { IMPL.startDeath(boss); }
    public static void tick(MinecraftServer server) { IMPL.tick(server); }
    public static boolean isPlayerActive(ServerPlayerEntity player) { return IMPL.isPlayerActive(player); }
    public static void removePlayer(UUID playerId) { IMPL.removePlayer(playerId); }
    public static void clear() { IMPL.clear(); }

    public static ItemStack createRewardStack() {
        var ancre = ModItems.get("ancre");
        if (ancre != null) return ancre.createStack();
        return new ItemStack(Items.CONDUIT);
    }

    private static final class Impl extends BossCutsceneBase<AraigneeEntity> {
        private Vec3d int1 = Vec3d.ZERO, int2 = Vec3d.ZERO, int3 = Vec3d.ZERO;
        private Vec3d door = Vec3d.ZERO, dw12 = Vec3d.ZERO, dw23 = Vec3d.ZERO, doorFront = Vec3d.ZERO;
        private Vec3d povAnchor = Vec3d.ZERO;
        private double groundY = 0.0, ceilingY = 6.0, ceilingAnchorY = 4.5;
        private double deathStartX = 0.0, deathStartZ = 0.0, deathStartY = 0.0;
        private boolean minionsKilled = false;
        private boolean discarded = false;
        private final List<BlockPos> savedLights = new ArrayList<>();

        @Override
        protected void resetRuntime() {
            super.resetRuntime();
            int1 = int2 = int3 = door = dw12 = dw23 = doorFront = Vec3d.ZERO;
            povAnchor = Vec3d.ZERO;
            groundY = 0.0; ceilingY = 6.0; ceilingAnchorY = 4.5;
            deathStartX = deathStartZ = deathStartY = 0.0;
            minionsKilled = false;
            discarded = false;
            savedLights.clear();
        }

        private void collectPlayers(ServerWorld sw, AraigneeEntity boss) {
            players.clear();
            BossRoom wing = boss.getRoom();
            for (ServerPlayerEntity p : new ArrayList<>(sw.getPlayers())) {
                if (p.isRemoved() || p.isSpectator()) continue;
                boolean inside = wing.isDefined()
                    ? BossGate.inRoom(p, wing, boss.getGroundY(), boss.getWingHeight() + 3.0)
                    : p.squaredDistanceTo(boss.getStageCenter()) <= 34.0 * 34.0;
                if (inside) players.add(p);
            }
        }

        private void loadGeometry(AraigneeEntity boss) {
            int1 = boss.getInt1Center();
            int2 = boss.getInt2Gather();
            int3 = boss.getStageCenter();
            door = boss.getDoorCenter();
            dw12 = boss.getDoorway12();
            dw23 = boss.getDoorway23();
            doorFront = boss.getDoorFront();
            groundY = boss.getGroundY();
            ceilingY = boss.getCeilingY();
            ceilingAnchorY = boss.pinnedY(AraigneeEntity.MODE_CEILING);
            // Point de remontée au plafond : au-dessus des joueurs dans un volume
            // dégagé (calculé au spawn), pour que le POV plonge sur le groupe.
            povAnchor = boss.getPovAnchor();
            if (povAnchor == null || povAnchor.equals(Vec3d.ZERO)
                || (Math.abs(povAnchor.x) < 1e-4 && Math.abs(povAnchor.z) < 1e-4)) {
                Vec3d away = new Vec3d(int2.x - dw12.x, 0.0, int2.z - dw12.z);
                if (away.horizontalLength() < 0.1) away = new Vec3d(1, 0, 0);
                else away = away.normalize();
                povAnchor = new Vec3d(int2.x + away.x * 1.2, groundY, int2.z + away.z * 1.2);
            } else {
                povAnchor = new Vec3d(povAnchor.x, groundY, povAnchor.z);
            }
        }

        private ServerPlayerEntity nearestPlayerTo(Vec3d point) {
            ServerPlayerEntity best = null;
            double bestD = Double.MAX_VALUE;
            for (ServerPlayerEntity p : players) {
                if (p.isRemoved()) continue;
                double d = p.squaredDistanceTo(point.x, p.getY(), point.z);
                if (d < bestD) { bestD = d; best = p; }
            }
            return best;
        }

        private ServerPlayerEntity nearestPlayer(AraigneeEntity boss) {
            ServerPlayerEntity best = null;
            double bestD = Double.MAX_VALUE;
            for (ServerPlayerEntity p : players) {
                if (p.isRemoved()) continue;
                double d = p.squaredDistanceTo(boss);
                if (d < bestD) { bestD = d; best = p; }
            }
            return best;
        }

        private void faceNearest(AraigneeEntity boss, float maxStep) {
            ServerPlayerEntity p = nearestPlayer(boss);
            if (p != null) {
                boss.faceTowardPoint(p.getX(), p.getZ(), maxStep);
            } else if (int2 != null) {
                boss.faceTowardPoint(int2.x, int2.z, maxStep);
            }
        }

        private float wingFacing(AraigneeEntity boss) {
            BossRoom wing = boss.getRoom();
            return wing != null && wing.isDefined() ? wing.facingYaw() : 0.0f;
        }

        // ------------------------------------------------------------------
        // Regroupement des joueurs au milieu de l'aile (salle Int2)
        // ------------------------------------------------------------------

        private void gatherPlayers(ServerWorld sw, AraigneeEntity boss) {
            if (players.isEmpty()) return;
            int n = players.size();
            int[] spot = new int[n * 2];
            for (int i = 0; i < n; i++) {
                double px, pz;
                if (n == 1) {
                    px = int2.x;
                    pz = int2.z;
                } else {
                    double angle = -Math.PI / 2.0 + i * (2.0 * Math.PI / n);
                    double radius = 0.85;
                    px = int2.x + Math.cos(angle) * radius;
                    pz = int2.z + Math.sin(angle) * radius;
                }
                Vec3d s = safeFloor(sw, px, pz, 1.2);
                if (s == null) s = int2;
                spot[i * 2] = (int) Math.floor(s.x);
                spot[i * 2 + 1] = (int) Math.floor(s.z);
            }
            for (int i = 0; i < n; i++) {
                ServerPlayerEntity p = players.get(i);
                double px = spot[i * 2] + 0.5, pz = spot[i * 2 + 1] + 0.5;
                // Les joueurs font face à l'endroit où l'araignée se tiendra au plafond.
                double dx = povAnchor.x - px, dz = povAnchor.z - pz;
                float yaw = Math.abs(dx) + Math.abs(dz) > 1e-4
                    ? (float) Math.toDegrees(Math.atan2(-dx, dz)) : p.getYaw();
                Vec3d target = new Vec3d(px, groundY + 0.05, pz);
                p.teleportTo(new TeleportTarget(sw, target, Vec3d.ZERO, yaw, -18.0f, TeleportTarget.NO_OP));
            }
        }

        private Vec3d safeFloor(ServerWorld sw, double prefX, double prefZ, double maxRadius) {
            int gy = (int) Math.floor(groundY);
            int cx = (int) Math.floor(prefX), cz = (int) Math.floor(prefZ);
            int r = (int) Math.ceil(maxRadius) + 1;
            Vec3d best = null;
            double bestD = Double.MAX_VALUE;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    int x = cx + dx, z = cz + dz;
                    double px = x + 0.5, pz = z + 0.5;
                    double d = Math.hypot(px - prefX, pz - prefZ);
                    if (d > maxRadius + 0.6 || d >= bestD) continue;
                    BlockPos feet = new BlockPos(x, gy, z);
                    if (!sw.getBlockState(feet).getCollisionShape(sw, feet).isEmpty()) continue;
                    BlockPos head = feet.up();
                    if (!sw.getBlockState(head).getCollisionShape(sw, head).isEmpty()) continue;
                    BlockPos below = feet.down();
                    if (!sw.getBlockState(below).isSideSolidFullSquare(sw, below, net.minecraft.util.math.Direction.UP)) continue;
                    best = new Vec3d(px, groundY, pz);
                    bestD = d;
                }
            }
            return best;
        }

        // ------------------------------------------------------------------
        // Intro
        // ------------------------------------------------------------------

        void startIntro(AraigneeEntity boss) {
            if (!(boss.getWorld() instanceof ServerWorld sw)) return;
            begin(sw, boss, Mode.INTRO);
            loadGeometry(boss);
            gateBlocks.clear();
            gateBlocks.addAll(boss.getDoorBlocks());
            gateCenter = boss.getDoorCenter();
            collectPlayers(sw, boss);
            gatherPlayers(sw, boss);
            boss.setAttackState(0);
            boss.setInvisible(true);
            boss.setMoveMode(AraigneeEntity.MODE_THREAD);
            boss.setPosition(int3.x, ceilingAnchorY, int3.z);
            boss.setVelocity(Vec3d.ZERO);
            boss.faceTowardPointImmediate(int2.x, int2.z);
            boss.placeCombatLights();
            sendCutscene(BossCutscenePayload.SCENE_SPIDER_INTRO, int3, wingFacing(boss),
                gateCenter, INTRO_DURATION);
        }

        void tick(MinecraftServer server) {
            if (mode == null || world == null) return;
            prepareTick();
            if (elapsed % 10 == 0) {
                for (ServerPlayerEntity p : players) AraigneeEntity.applySceneLight(p);
            }
            if (mode == Mode.INTRO) tickIntro();
            else tickDeath();
        }

        private void tickIntro() {
            if (boss == null || boss.isRemoved()) return;
            int e = elapsed;

            if (e == INTRO_DOOR_CLOSE_TICK && !gateClosed) {
                gateClosed = true;
                boss.closeDoor();
            }
            if (e == INTRO_REVEAL_TICK) {
                boss.setInvisible(false);
                boss.setMoveMode(AraigneeEntity.MODE_THREAD);
                boss.setPosition(int3.x, ceilingAnchorY, int3.z);
                boss.setVelocity(Vec3d.ZERO);
                world.playSound(null, int3.x, ceilingAnchorY, int3.z,
                    SoundEvents.ENTITY_SPIDER_AMBIENT, SoundCategory.HOSTILE, 1.5f, 0.5f);
                world.spawnParticles(ParticleTypes.CRIT, int3.x, ceilingAnchorY + 0.4, int3.z,
                    6, 0.4, 0.2, 0.4, 0.03);
            }
            if (e >= INTRO_REVEAL_TICK && e < INTRO_DESCENT_START) {
                boss.setMoveMode(AraigneeEntity.MODE_THREAD);
                boss.setPosition(int3.x, ceilingAnchorY, int3.z);
                boss.setVelocity(Vec3d.ZERO);
                faceNearest(boss, 8.0f);
            }
            // Descente au fil dans la salle du piano.
            if (e >= INTRO_DESCENT_START && e <= INTRO_LAND_TICK) {
                double t = (e - INTRO_DESCENT_START) / (double) (INTRO_LAND_TICK - INTRO_DESCENT_START);
                double eased = t * t * (3.0 - 2.0 * t);
                double y = MathHelper.lerp(eased, ceilingAnchorY, groundY);
                boss.setMoveMode(AraigneeEntity.MODE_THREAD);
                boss.setPosition(int3.x, y, int3.z);
                boss.setVelocity(Vec3d.ZERO);
                faceNearest(boss, 8.0f);
                if (e == INTRO_LAND_TICK) {
                    boss.setMoveMode(AraigneeEntity.MODE_GROUND);
                    boss.setPosition(int3.x, groundY, int3.z);
                    world.playSound(null, int3.x, groundY + 0.2, int3.z,
                        SoundEvents.ENTITY_SPIDER_STEP, SoundCategory.HOSTILE, 1.6f, 0.55f);
                    world.spawnParticles(ParticleTypes.CRIT, int3.x, groundY + 0.2, int3.z,
                        6, 0.8, 0.08, 0.8, 0.03);
                }
            }
            if (e > INTRO_LAND_TICK && e < INTRO_TOUR_START) {
                boss.setMoveMode(AraigneeEntity.MODE_GROUND);
                boss.setPosition(int3.x, groundY, int3.z);
                boss.setVelocity(Vec3d.ZERO);
                faceNearest(boss, 10.0f);
            }
            if (e >= INTRO_TOUR_START && e <= SHOT_INT2_END) tickTourInt2(e);
            else if (e > SHOT_INT2_END && e <= SHOT_INT1_END) tickTourInt1(e);
            else if (e > SHOT_INT1_END && e <= SHOT_CLIMB_END) tickClimbInt2(e);
            else if (e > SHOT_CLIMB_END) tickPov(e);

            if (e >= INTRO_DURATION) {
                boss.setVelocity(Vec3d.ZERO);
                finish();
            }
        }

        private Vec3d circle(Vec3d c, double radius, double angle) {
            return new Vec3d(c.x + Math.cos(angle) * radius, groundY, c.z + Math.sin(angle) * radius);
        }

        /** 76–160 : Int3 → passage → un tour autour des joueurs dans Int2 → passage vers Int1. */
        private void tickTourInt2(int e) {
            double radius = 2.25;
            double a0 = Math.atan2(dw23.z - int2.z, dw23.x - int2.x);
            Vec3d orbitStart = circle(int2, radius, a0);
            Vec3d pos;
            boolean arc = false;
            double angle = 0.0;
            if (e <= 96) {
                double t = smooth((e - INTRO_TOUR_START) / 20.0);
                pos = lerp(int3, dw23, t);
            } else if (e <= 102) {
                double t = smooth((e - 96) / 6.0);
                pos = lerp(dw23, orbitStart, t);
            } else if (e <= 142) {
                double t = (e - 102) / 40.0;
                angle = a0 + t * Math.PI * 2.0;
                pos = circle(int2, radius, angle);
                arc = true;
            } else {
                double t = smooth((e - 142) / 18.0);
                pos = lerp(orbitStart, dw12, t);
            }
            placeGround(boss, pos, arc ? angle + Math.PI / 2.0 : Double.NaN);
        }

        /** 160–208 : Int1, passage devant la porte close, retour vers Int2. */
        private void tickTourInt1(int e) {
            Vec3d pos;
            if (e <= 174) {
                double t = smooth((e - 160) / 14.0);
                pos = lerp(dw12, int1, t);
            } else if (e <= 184) {
                double t = smooth((e - 174) / 10.0);
                pos = lerp(int1, doorFront, t);
                // léger contour pour éviter de traverser les meubles au centre de Int1
                double dx = doorFront.x - int1.x, dz = doorFront.z - int1.z;
                double len = Math.hypot(dx, dz);
                if (len > 0.1) {
                    double bulge = 0.3 * Math.sin(Math.PI * t);
                    pos = pos.add(-dz / len * bulge, 0.0, dx / len * bulge);
                }
            } else if (e <= 190) {
                pos = doorFront;
            } else {
                double t = smooth((e - 190) / 18.0);
                pos = lerp(doorFront, dw12, t);
            }
            boolean atDoor = e >= 182 && e <= 192;
            placeGround(boss, pos, Double.NaN);
            if (atDoor) {
                if (e == 185) {
                    world.playSound(null, door.x, door.y + 0.5, door.z,
                        SoundEvents.ENTITY_SPIDER_AMBIENT, SoundCategory.HOSTILE, 1.2f, 1.25f);
                    world.playSound(null, door.x, door.y + 0.5, door.z,
                        SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.HOSTILE, 0.65f, 1.35f);
                }
                boss.faceTowardPointImmediate(door.x, door.z);
            }
        }

        /** 208–242 : retour vers Int2, remontée au fil au plafond au-dessus des joueurs. */
        private void tickClimbInt2(int e) {
            if (e <= 224) {
                double t = smooth((e - 208) / 16.0);
                Vec3d p = lerp(dw12, povAnchor, t);
                placeGround(boss, p, Double.NaN);
                boss.faceTowardPointImmediate(int2.x, int2.z);
            } else if (e <= SHOT_CLIMB_END) {
                double t = smooth((e - 224) / (double) (SHOT_CLIMB_END - 224));
                double y = MathHelper.lerp(t, groundY, ceilingAnchorY);
                if (e == 225) {
                    world.playSound(null, povAnchor.x, groundY + 1.0, povAnchor.z,
                        SoundEvents.ENTITY_SPIDER_STEP, SoundCategory.HOSTILE, 1.2f, 1.4f);
                }
                boss.setMoveMode(AraigneeEntity.MODE_THREAD);
                boss.setPosition(povAnchor.x, y, povAnchor.z);
                boss.setVelocity(Vec3d.ZERO);
                boss.faceTowardPointImmediate(int2.x, int2.z);
            } else {
                boss.setMoveMode(AraigneeEntity.MODE_CEILING);
                boss.setPosition(povAnchor.x, ceilingAnchorY, povAnchor.z);
                boss.setVelocity(Vec3d.ZERO);
                boss.faceTowardPointImmediate(int2.x, int2.z);
            }
        }

        /** 242–288 : elle rampe lentement au plafond au-dessus des joueurs (POV puis retour caméra). */
        private void tickPov(int e) {
            double t = MathHelper.clamp((e - SHOT_CLIMB_END) / (double) (INTRO_DURATION - SHOT_CLIMB_END), 0.0, 1.0);
            double creep = 0.45 * smooth(Math.min(1.0, t * 2.0));
            Vec3d toCenter = new Vec3d(int2.x - povAnchor.x, 0.0, int2.z - povAnchor.z);
            if (toCenter.horizontalLength() < 0.01) toCenter = new Vec3d(1, 0, 0);
            else toCenter = toCenter.normalize();
            double nx = povAnchor.x + toCenter.x * creep;
            double nz = povAnchor.z + toCenter.z * creep;
            double ox = boss.getX(), oz = boss.getZ();
            boss.setMoveMode(AraigneeEntity.MODE_CEILING);
            boss.setPosition(nx, ceilingAnchorY, nz);
            boss.setVelocity((nx - ox) * 2.0, 0.0, (nz - oz) * 2.0);
            boss.faceTowardPointImmediate(int2.x, int2.z);
        }

        private void placeGround(AraigneeEntity b, Vec3d pos, double forcedAngle) {
            double ox = b.getX(), oz = b.getZ();
            b.setMoveMode(AraigneeEntity.MODE_GROUND);
            b.setPosition(pos.x, groundY, pos.z);
            b.setVelocity((pos.x - ox) * 3.5, 0.0, (pos.z - oz) * 3.5);
            if (!Double.isNaN(forcedAngle)) {
                float yaw = (float) Math.toDegrees(forcedAngle) - 90.0f;
                b.setOrientation(MathHelper.wrapDegrees(yaw));
            } else if (Math.hypot(pos.x - ox, pos.z - oz) > 0.04) {
                b.faceTowardPoint(pos.x + (pos.x - ox), pos.z + (pos.z - oz), 30.0f);
            } else {
                faceNearest(b, 10.0f);
            }
        }

        private static Vec3d lerp(Vec3d a, Vec3d b, double t) {
            return new Vec3d(MathHelper.lerp(t, a.x, b.x), MathHelper.lerp(t, a.y, b.y),
                MathHelper.lerp(t, a.z, b.z));
        }

        private static double smooth(double t) {
            t = MathHelper.clamp(t, 0.0, 1.0);
            return t * t * (3.0 - 2.0 * t);
        }

        @Override
        protected void finish() {
            if (mode == Mode.INTRO && boss != null && !boss.isRemoved()) {
                boss.onIntroFinished();
            } else if (mode == Mode.DEATH && world != null) {
                AraigneeEntity.clearCombatLights(world, savedLights);
                savedLights.clear();
                for (ServerPlayerEntity p : players) {
                    if (!p.isRemoved()) AraigneeEntity.applySceneLight(p, DEATH_AFTERGLOW_TICKS);
                }
            }
            super.finish();
        }

        // ------------------------------------------------------------------
        // Défaite
        // ------------------------------------------------------------------

        void startDeath(AraigneeEntity boss) {
            if (!(boss.getWorld() instanceof ServerWorld sw)) return;
            begin(sw, boss, Mode.DEATH);
            loadGeometry(boss);
            gateBlocks.clear();
            gateBlocks.addAll(boss.getDoorBlocks());
            gateCenter = boss.getDoorCenter();
            deathStartX = boss.getX();
            deathStartZ = boss.getZ();
            deathStartY = boss.getY();
            collectPlayers(sw, boss);
            savedLights.clear();
            savedLights.addAll(boss.getCombatLightBlocks());
            BossRoom wing = boss.getRoom();
            chestPos = findChestPos(sw, wing, deathStartX, groundY, deathStartZ, true, 5);
            if (chestPos == null) chestPos = findChestPos(sw, wing, deathStartX, groundY, deathStartZ, false, 6);
            if (chestPos == null) chestPos = findChestPos(sw, wing, int3.x, groundY, int3.z, false, 6);
            dropChestFromSky = true;
            // La salle est basse : le coffre tombe depuis le plafond, pas depuis au-dessus du toit.
            chestFallHeight = Math.max(1, Math.min(CHEST_FALL_HEIGHT,
                (int) Math.floor(ceilingY - (groundY + 0.5))));
            sendCutscene(BossCutscenePayload.SCENE_SPIDER_DEATH, int3, wingFacing(boss),
                gateCenter, DEATH_DURATION, DEATH_CHEST_TICK);
        }

        private void tickDeath() {
            int e = elapsed;
            if (e == DEATH_KILL_MINIONS_TICK && !minionsKilled) {
                minionsKilled = true;
                if (boss != null && !boss.isRemoved()) boss.dismissMinions();
            }
            if (boss != null && !boss.isRemoved()) {
                if (e >= DEATH_FALL_START && e <= DEATH_FALL_END) {
                    double t = smooth((e - DEATH_FALL_START) / (double) (DEATH_FALL_END - DEATH_FALL_START));
                    double y = MathHelper.lerp(t, deathStartY, groundY);
                    boss.setMoveMode(AraigneeEntity.MODE_GROUND);
                    boss.setPosition(deathStartX, y, deathStartZ);
                    boss.setVelocity(Vec3d.ZERO);
                    if (e == DEATH_FALL_END) {
                        boss.setPosition(deathStartX, groundY, deathStartZ);
                        world.playSound(null, deathStartX, groundY + 0.2, deathStartZ,
                            SoundEvents.ENTITY_SPIDER_DEATH, SoundCategory.HOSTILE, 1.6f, 0.7f);
                        world.spawnParticles(ParticleTypes.CRIT, deathStartX, groundY + 0.2, deathStartZ,
                            8, 0.9, 0.1, 0.9, 0.03);
                    }
                } else if (e > DEATH_FALL_END) {
                    boss.setPosition(deathStartX, groundY, deathStartZ);
                }
                if (e == 26) {
                    world.playSound(null, deathStartX, groundY + 1.0, deathStartZ,
                        SoundEvents.ENTITY_SPIDER_DEATH, SoundCategory.HOSTILE, 1.4f, 0.55f);
                }
                if (e >= 26 && e < DEATH_DISCARD_TICK) {
                    int count = 1 + (int) ((e - 26) / (double) (DEATH_DISCARD_TICK - 26) * 2.0);
                    for (int i = 0; i < count; i++) {
                        double ox = (world.random.nextDouble() - 0.5) * 1.6;
                        double oz = (world.random.nextDouble() - 0.5) * 1.6;
                        double oy = world.random.nextDouble() * 1.1;
                        world.spawnParticles(i % 2 == 0 ? ParticleTypes.SMOKE : ParticleTypes.CRIT,
                            deathStartX + ox, groundY + 0.3 + oy, deathStartZ + oz, 1, 0.1, 0.14, 0.1, 0.015);
                    }
                }
                if (e == DEATH_DISCARD_TICK && !discarded) {
                    discarded = true;
                    world.spawnParticles(ParticleTypes.SMOKE, deathStartX, groundY + 0.9, deathStartZ,
                        12, 1.2, 0.7, 1.2, 0.03);
                    world.spawnParticles(ParticleTypes.CRIT, deathStartX, groundY + 1.1, deathStartZ,
                        12, 1.0, 0.6, 1.0, 0.10);
                    world.playSound(null, deathStartX, groundY + 1.0, deathStartZ,
                        SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.HOSTILE, 1.5f, 0.55f);
                    boss.discard();
                }
            }
            if (e == DEATH_CHEST_TICK && !chestSpawned) {
                spawnRewardChest(RewardChests.COFFRE_ARAIGNEE, createRewardStack(),
                    1.05f, 0.9f, 8, 3, true);
            }
            if (e == DEATH_DOOR_OPEN_TICK && !gateOpened) {
                gateOpened = true;
                openGate();
            }
            if (e >= DEATH_DURATION) finish();
        }

        private void openGate() {
            if (gateBlocks.isEmpty() || world == null) return;
            for (BlockPos pos : gateBlocks) {
                if (!CombatTimers.openIronDoor(world, pos)) continue;
                world.spawnParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                    3, 0.3, 0.45, 0.3, 0.02);
            }
            world.playSound(null, gateCenter.x, gateCenter.y, gateCenter.z,
                SoundEvents.BLOCK_IRON_DOOR_OPEN, SoundCategory.BLOCKS, 1.8f, 0.65f);
        }
    }
}
