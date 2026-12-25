package com.dungeonmod.entity;

import com.dungeonmod.entity.boss.BossGate;
import net.minecraft.block.Blocks;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Logique de combat de l'Araignée de l'Intendant.
 *
 * <p>Elle alterne entre le <b>plafond</b> (où elle court à l'envers, file le
 * long des murs et crache des toiles) et le <b>sol</b> (morsure, bond, toile).
 * Chaque attaque a une vraie préparation lisible (animations dédiées) et un
 * temps de récupération ; elle garde ses distances pour ne pas marcher dans
 * les joueurs, et ne se téléporte jamais : les changements de niveau passent
 * toujours par un fil de soie visible. À 50 % de vie elle entre en fureur
 * (phase 2 : plus rapide, toiles en éventail, pontes renforcées).</p>
 */
final class AraigneeCombat {

    static final float BITE_DAMAGE = 6.0f;    // 3 cœurs
    static final float POUNCE_DAMAGE = 8.0f;  // 4 cœurs
    static final float WEB_DAMAGE = 4.0f;     // 2 cœurs
    static final float RAGE_DAMAGE = 4.0f;    // 2 cœurs

    // Vitesses calées sur la foulée de l'animation de marche (pas de glissade).
    private static final double GROUND_SPEED = 0.105;
    private static final double GROUND_SPEED_RAGE = 0.125;
    private static final double CEILING_SPEED = 0.115;
    private static final double CEILING_SPEED_RAGE = 0.135;

    private static final int GROUND_BEFORE_UP = 150;
    private static final int GROUND_BEFORE_UP_RAGE = 105;
    private static final int CEILING_BEFORE_DOWN = 150;
    private static final int CEILING_BEFORE_DOWN_RAGE = 105;
    private static final int THREAD_TICKS = 30;

    private static final double STANDOFF = 2.4;

    private static final int MAX_COBWEBS = 5;
    private static final int COBWEB_LIFETIME = 100;

    private enum Action { NONE, BITE, POUNCE, WEB, SPAWN, RAGE, THREAD_UP, THREAD_DOWN }

    private final AraigneeEntity spider;

    private Action action = Action.NONE;
    private int timer = 0;
    private PlayerEntity target;
    private long nextActionAt = 0;
    private long nextModeSwitchAt = 0;
    private long biteReadyAt = 0;
    private long pounceReadyAt = 0;
    private long webReadyAt = 0;
    private long spawnReadyAt = 0;
    private int orbitDir = 1;

    private Vec3d pounceStart = Vec3d.ZERO;
    private Vec3d pounceLand = Vec3d.ZERO;
    private boolean pounceHitDone = false;
    private double threadStartX = 0.0, threadStartZ = 0.0;
    private double threadStartY = 0.0, threadEndY = 0.0, threadX = 0.0, threadZ = 0.0;
    private boolean rageTriggered = false;

    private final List<WebGlob> globs = new ArrayList<>();
    private final List<Cobweb> cobwebs = new ArrayList<>();

    AraigneeCombat(AraigneeEntity spider) {
        this.spider = spider;
    }

    private static final class WebGlob {
        Vec3d pos;
        Vec3d vel;
        int age;
        int maxAge;
        WebGlob(Vec3d pos, Vec3d vel, int maxAge) {
            this.pos = pos;
            this.vel = vel;
            this.maxAge = maxAge;
        }
    }

    private static final class Cobweb {
        final BlockPos pos;
        final long expireAt;
        Cobweb(BlockPos pos, long expireAt) {
            this.pos = pos;
            this.expireAt = expireAt;
        }
    }

    boolean isBusy() {
        return action != Action.NONE;
    }

    // ------------------------------------------------------------------
    // Cycle de vie
    // ------------------------------------------------------------------

    void beginCombat(PlayerEntity player) {
        clearTransient();
        action = Action.NONE;
        timer = 0;
        target = valid(player) ? player : pickTarget();
        long now = spider.age;
        nextActionAt = now + 34;
        biteReadyAt = now + 20;
        pounceReadyAt = now + 45;
        webReadyAt = now + 30;
        spawnReadyAt = now + 90;
        int mode = spider.getMoveMode();
        nextModeSwitchAt = now + (mode == AraigneeEntity.MODE_CEILING
            ? CEILING_BEFORE_DOWN : GROUND_BEFORE_UP);
        orbitDir = spider.getRandom().nextBoolean() ? 1 : -1;
        spider.setTarget(target);
    }

    void reset() {
        clearTransient();
        action = Action.NONE;
        timer = 0;
        target = null;
        pounceHitDone = false;
        rageTriggered = false;
        spider.setTarget(null);
    }

    private void clearTransient() {
        if (spider.getWorld() instanceof ServerWorld sw) {
            for (Cobweb c : cobwebs) {
                if (sw.getBlockState(c.pos).isOf(Blocks.COBWEB)) {
                    sw.setBlockState(c.pos, Blocks.AIR.getDefaultState(), 3);
                }
            }
        }
        cobwebs.clear();
        globs.clear();
    }

    private boolean valid(PlayerEntity p) {
        return p != null && p.isAlive() && !p.isSpectator() && !p.isRemoved();
    }

    private boolean inRoom(PlayerEntity p) {
        if (!spider.getRoom().isDefined()) return true;
        return p instanceof ServerPlayerEntity sp
            && BossGate.inRoom(sp, spider.getRoom(), spider.getGroundY(), spider.getWingHeight() + 2.0);
    }

    private PlayerEntity pickTarget() {
        if (!(spider.getWorld() instanceof ServerWorld sw)) return null;
        PlayerEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (ServerPlayerEntity p : sw.getPlayers()) {
            if (!valid(p) || !inRoom(p)) continue;
            double d = p.squaredDistanceTo(spider);
            if (d < bestD) { bestD = d; best = p; }
        }
        return best;
    }

    // ------------------------------------------------------------------
    // Tick principal
    // ------------------------------------------------------------------

    void tick() {
        if (!(spider.getWorld() instanceof ServerWorld sw)) return;
        long now = spider.age;
        tickGlobs(sw, now);
        tickCobwebs(sw, now);

        if (!valid(target) || !inRoom(target)) target = pickTarget();
        if (target != null) spider.setTarget(target);

        if (action == Action.NONE && !spider.isPhaseTwo()
            && spider.getHealth() <= spider.getMaxHealth() * 0.5f) {
            startRage();
            return;
        }
        if (action != Action.NONE) {
            timer++;
            tickAction(sw, timer, now);
            return;
        }
        if (target == null) {
            spider.stopMoving();
            return;
        }

        int mode = spider.getMoveMode();
        if (mode == AraigneeEntity.MODE_GROUND) {
            if (now >= nextModeSwitchAt) {
                startThread(Action.THREAD_UP);
                return;
            }
            moveOnGround(sw);
        } else if (mode == AraigneeEntity.MODE_CEILING) {
            if (now >= nextModeSwitchAt) {
                startThread(Action.THREAD_DOWN);
                return;
            }
            moveOnCeiling(sw, now);
        } else {
            // Sécurité : ne jamais rester bloquée en mode fil hors action.
            spider.snapToCeiling(spider.getX(), spider.getZ());
        }

        if (now >= nextActionAt) chooseAttack(now);
    }

    private void moveOnGround(ServerWorld sw) {
        double dx = target.getX() - spider.getX();
        double dz = target.getZ() - spider.getZ();
        double dist = Math.hypot(dx, dz);
        double speed = spider.isPhaseTwo() ? GROUND_SPEED_RAGE : GROUND_SPEED;
        if (dist > STANDOFF + 0.25) {
            // Ralentit à l'approche pour s'arrêter naturellement à distance de frappe.
            double factor = MathHelper.clamp((dist - STANDOFF) / 1.2, 0.35, 1.0);
            spider.moveHorizontal(dx, dz, speed * factor);
        } else if (dist < STANDOFF - 0.75) {
            // Recule un peu si le joueur vient coller l'appareil.
            spider.moveHorizontal(-dx, -dz, speed * 0.55);
        } else {
            // Tourne autour de la cible, de biais.
            spider.moveHorizontal(-dz * orbitDir, dx * orbitDir, speed * 0.5);
        }
        spider.faceTowardPoint(target.getX(), target.getZ(), 7.0f);
    }

    private void moveOnCeiling(ServerWorld sw, long now) {
        double angle = now * 0.02 * orbitDir;
        double radius = 2.6;
        double tx = MathHelper.clamp(target.getX() + Math.cos(angle) * radius,
            roomMinX(), roomMaxX());
        double tz = MathHelper.clamp(target.getZ() + Math.sin(angle) * radius,
            roomMinZ(), roomMaxZ());
        double dx = tx - spider.getX(), dz = tz - spider.getZ();
        double speed = spider.isPhaseTwo() ? CEILING_SPEED_RAGE : CEILING_SPEED;
        if (Math.hypot(dx, dz) > 0.3) spider.moveHorizontal(dx, dz, speed);
        else spider.stopMoving();
        spider.faceTowardPoint(target.getX(), target.getZ(), 7.0f);
    }

    private double roomMinX() {
        return spider.getRoom().isDefined() ? spider.getRoom().minX() + 1.5 : -3.0e7;
    }
    private double roomMaxX() {
        return spider.getRoom().isDefined() ? spider.getRoom().maxX() - 1.5 : 3.0e7;
    }
    private double roomMinZ() {
        return spider.getRoom().isDefined() ? spider.getRoom().minZ() + 1.5 : -3.0e7;
    }
    private double roomMaxZ() {
        return spider.getRoom().isDefined() ? spider.getRoom().maxZ() - 1.5 : 3.0e7;
    }

    private void chooseAttack(long now) {
        if (target == null) return;
        boolean p2 = spider.isPhaseTwo();
        double dx = target.getX() - spider.getX(), dz = target.getZ() - spider.getZ();
        double d = Math.hypot(dx, dz);
        int minions = countMinions();
        int maxMinions = p2 ? 6 : 3;

        if (now >= spawnReadyAt && minions < maxMinions) {
            startAction(Action.SPAWN, target);
            return;
        }
        if (spider.getMoveMode() == AraigneeEntity.MODE_GROUND) {
            if (d <= 2.9 && now >= biteReadyAt) {
                startAction(Action.BITE, target);
            } else if (d >= 2.2 && d <= 8.5 && now >= pounceReadyAt) {
                startAction(Action.POUNCE, target);
            } else if (now >= webReadyAt && d >= 1.8) {
                startAction(Action.WEB, target);
            } else {
                nextActionAt = now + 4;
            }
        } else if (spider.getMoveMode() == AraigneeEntity.MODE_CEILING) {
            if (now >= webReadyAt) {
                startAction(Action.WEB, target);
            } else {
                nextActionAt = now + 6;
            }
        }
    }

    private void startAction(Action a, PlayerEntity t) {
        action = a;
        timer = 0;
        target = t;
        spider.stopMoving();
        pounceHitDone = false;
        int code = attackCode(a);
        if (code > 0) {
            spider.setAttackState(code);
            spider.setAnimTimerInternal(1);
        }
        if (t != null) spider.faceTowardPoint(t.getX(), t.getZ(), 20.0f);
        if (!(spider.getWorld() instanceof ServerWorld sw)) return;
        switch (a) {
            case BITE -> {
                sw.playSound(null, spider.getX(), spider.getY() + 0.5, spider.getZ(),
                    SoundEvents.ENTITY_SPIDER_AMBIENT, SoundCategory.HOSTILE, 1.1f, 1.35f);
            }
            case POUNCE -> {
                pounceStart = spider.getPos();
                double dx = t.getX() - spider.getX(), dz = t.getZ() - spider.getZ();
                double len = Math.hypot(dx, dz);
                if (len < 0.01) { dx = 0; dz = 1; len = 1; }
                // Atterrit à ~1,4 bloc de la cible, jamais dedans.
                double lx = t.getX() + dx / len * 1.4;
                double lz = t.getZ() + dz / len * 1.4;
                pounceLand = safeLanding(sw, lx, lz);
                spider.faceTowardPointImmediate(pounceLand.x, pounceLand.z);
                sw.playSound(null, spider.getX(), spider.getY() + 0.4, spider.getZ(),
                    SoundEvents.ENTITY_SPIDER_AMBIENT, SoundCategory.HOSTILE, 0.9f, 0.75f);
            }
            case WEB -> {
                sw.playSound(null, spider.getX(), spider.getY() + 0.6, spider.getZ(),
                    SoundEvents.ENTITY_SPIDER_AMBIENT, SoundCategory.HOSTILE, 1.0f, 1.2f);
            }
            case SPAWN -> {
                sw.playSound(null, spider.getX(), spider.getY() + 0.4, spider.getZ(),
                    SoundEvents.ENTITY_SPIDER_AMBIENT, SoundCategory.HOSTILE, 1.2f, 0.62f);
            }
            default -> { }
        }
    }

    private int attackCode(Action a) {
        return switch (a) {
            case BITE -> AraigneeAttack.BITE.code();
            case POUNCE -> AraigneeAttack.POUNCE.code();
            case WEB -> AraigneeAttack.WEB.code();
            case SPAWN -> AraigneeAttack.SPAWN.code();
            case RAGE -> AraigneeAttack.RAGE.code();
            default -> 0;
        };
    }

    private int actionDuration(Action a) {
        return switch (a) {
            case BITE -> AraigneeAttack.BITE.durationTicks();
            case POUNCE -> AraigneeAttack.POUNCE.durationTicks();
            case WEB -> AraigneeAttack.WEB.durationTicks();
            case SPAWN -> AraigneeAttack.SPAWN.durationTicks();
            case RAGE -> AraigneeAttack.RAGE.durationTicks();
            case THREAD_UP, THREAD_DOWN -> THREAD_TICKS;
            default -> 1;
        };
    }

    void startRage() {
        action = Action.RAGE;
        timer = 0;
        rageTriggered = false;
        spider.stopMoving();
        spider.setAttackState(AraigneeAttack.RAGE.code());
        spider.setAnimTimerInternal(1);
        if (target != null) spider.faceTowardPointImmediate(target.getX(), target.getZ());
    }

    private void startThread(Action a) {
        action = a;
        timer = 0;
        spider.stopMoving();
        spider.setAttackState(0);
        spider.setAnimTimerInternal(0);
        threadStartX = spider.getX();
        threadStartZ = spider.getZ();
        threadStartY = spider.getY();
        if (a == Action.THREAD_DOWN) {
            double tx = target != null ? target.getX() : spider.getX();
            double tz = target != null ? target.getZ() : spider.getZ();
            double dx = spider.getX() - tx, dz = spider.getZ() - tz;
            double len = Math.hypot(dx, dz);
            if (len < 0.01) { dx = 0; dz = 1; len = 1; }
            Vec3d landing = safeLanding((ServerWorld) spider.getWorld(),
                tx + dx / len * 1.8, tz + dz / len * 1.8);
            threadX = landing.x;
            threadZ = landing.z;
            threadEndY = spider.getGroundY();
            spider.setMoveMode(AraigneeEntity.MODE_THREAD);
        } else {
            threadX = spider.getX();
            threadZ = spider.getZ();
            threadEndY = spider.pinnedY(AraigneeEntity.MODE_CEILING);
            spider.setMoveMode(AraigneeEntity.MODE_THREAD);
        }
    }

    private void tickAction(ServerWorld sw, int timer, long now) {
        if (action == null || action == Action.NONE) return;
        switch (action) {
            case BITE -> tickBite(sw, timer);
            case POUNCE -> tickPounce(sw, timer);
            case WEB -> tickWeb(sw, timer);
            case SPAWN -> tickSpawn(sw, timer);
            case RAGE -> tickRage(sw, timer);
            case THREAD_UP, THREAD_DOWN -> tickThread(sw, timer, now);
            default -> { }
        }
        if (action != Action.NONE && timer >= actionDuration(action)) finishAction(now);
    }

    private void finishAction(long now) {
        Action finished = action;
        action = Action.NONE;
        timer = 0;
        spider.setAttackState(0);
        spider.setAnimTimerInternal(0);
        spider.stopMoving();
        boolean p2 = spider.isPhaseTwo();
        switch (finished) {
            case BITE -> {
                biteReadyAt = now + (p2 ? 45 : 65);
                nextActionAt = now + (p2 ? 16 : 24) + spider.getRandom().nextInt(10);
            }
            case POUNCE -> {
                pounceReadyAt = now + (p2 ? 70 : 110);
                nextActionAt = now + (p2 ? 20 : 28) + spider.getRandom().nextInt(12);
            }
            case WEB -> {
                webReadyAt = now + (p2 ? 60 : 95);
                nextActionAt = now + (p2 ? 18 : 26) + spider.getRandom().nextInt(10);
            }
            case SPAWN -> {
                spawnReadyAt = now + (p2 ? 140 : 220);
                nextActionAt = now + 18 + spider.getRandom().nextInt(8);
            }
            case RAGE -> {
                nextActionAt = now + 24;
                webReadyAt = now + 22;
                pounceReadyAt = now + 30;
                spawnReadyAt = now + 50;
            }
            case THREAD_DOWN -> {
                nextModeSwitchAt = now + (p2 ? GROUND_BEFORE_UP_RAGE : GROUND_BEFORE_UP);
                nextActionAt = now + 16;
                biteReadyAt = now + 10;
            }
            case THREAD_UP -> {
                nextModeSwitchAt = now + (p2 ? CEILING_BEFORE_DOWN_RAGE : CEILING_BEFORE_DOWN);
                nextActionAt = now + 12;
                webReadyAt = now + 8;
            }
            default -> { }
        }
    }

    // ------------------------------------------------------------------
    // Actions
    // ------------------------------------------------------------------

    private void tickBite(ServerWorld sw, int timer) {
        if (timer <= 6 && target != null) spider.faceTowardPoint(target.getX(), target.getZ(), 8.0f);
        if (timer == 7) {
            Vec3d look = spider.getRotationVec(1.0f);
            double lx = look.x, lz = look.z;
            double len = Math.hypot(lx, lz);
            if (len > 0.001) { lx /= len; lz /= len; }
            boolean hit = false;
            for (ServerPlayerEntity p : sw.getPlayers()) {
                if (!valid(p) || !inRoom(p)) continue;
                double dx = p.getX() - spider.getX(), dz = p.getZ() - spider.getZ();
                double d = Math.hypot(dx, dz);
                if (d > 2.9 || Math.abs(p.getY() - spider.getY()) > 2.0) continue;
                double dot = d < 0.01 ? 1.0 : (dx * lx + dz * lz) / d;
                if (dot < 0.15) continue;
                hurt(sw, p, BITE_DAMAGE, 0.55, 0.30);
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 30, 0, false, false, false));
                sw.spawnParticles(ParticleTypes.CRIT, p.getX(), p.getY() + 0.7, p.getZ(),
                    3, 0.18, 0.18, 0.18, 0.04);
                hit = true;
            }
            sw.playSound(null, spider.getX(), spider.getY() + 0.6, spider.getZ(),
                hit ? SoundEvents.ENTITY_SPIDER_HURT : SoundEvents.ENTITY_SPIDER_AMBIENT,
                SoundCategory.HOSTILE, 1.3f, 0.95f);
            Vec3d mouth = spider.getPos().add(look.x * 1.25, 0.55, look.z * 1.25);
            sw.spawnParticles(ParticleTypes.CRIT, mouth.x, mouth.y, mouth.z, 2, 0.2, 0.15, 0.2, 0.02);
        }
    }

    private void tickPounce(ServerWorld sw, int timer) {
        final int windup = 4;
        final int travelEnd = 12;
        if (timer <= windup) {
            if (target != null) spider.faceTowardPoint(target.getX(), target.getZ(), 10.0f);
            spider.stopMoving();
            return;
        }
        if (timer <= travelEnd) {
            float t = (timer - windup) / (float) (travelEnd - windup);
            double e = t * t * (3.0 - 2.0 * t);
            double x = MathHelper.lerp(e, pounceStart.x, pounceLand.x);
            double z = MathHelper.lerp(e, pounceStart.z, pounceLand.z);
            double y = spider.getGroundY() + Math.sin(Math.PI * e) * 1.15;
            double ox = spider.getX(), oz = spider.getZ();
            spider.setMoveMode(AraigneeEntity.MODE_GROUND);
            spider.setPosition(x, y, z);
            spider.setVelocity((x - ox) * 2.5, 0.0, (z - oz) * 2.5);
            spider.faceTowardPoint(pounceLand.x, pounceLand.z, 12.0f);
            return;
        }
        if (timer == travelEnd + 1 && !pounceHitDone) {
            pounceHitDone = true;
            spider.setMoveMode(AraigneeEntity.MODE_GROUND);
            spider.setPosition(pounceLand.x, spider.getGroundY(), pounceLand.z);
            spider.setVelocity(Vec3d.ZERO);
            for (ServerPlayerEntity p : sw.getPlayers()) {
                if (!valid(p) || !inRoom(p)) continue;
                double dx = p.getX() - spider.getX(), dz = p.getZ() - spider.getZ();
                if (Math.hypot(dx, dz) <= 2.1 && Math.abs(p.getY() - spider.getY()) <= 1.8) {
                    hurt(sw, p, POUNCE_DAMAGE, 0.95, 0.45);
                }
            }
            sw.playSound(null, spider.getX(), spider.getY() + 0.2, spider.getZ(),
                SoundEvents.ENTITY_SPIDER_STEP, SoundCategory.HOSTILE, 1.5f, 0.62f);
            sw.playSound(null, spider.getX(), spider.getY() + 0.3, spider.getZ(),
                SoundEvents.ENTITY_SPIDER_HURT, SoundCategory.HOSTILE, 1.1f, 0.8f);
            sw.spawnParticles(ParticleTypes.CRIT, spider.getX(), spider.getY() + 0.15, spider.getZ(),
                4, 0.5, 0.06, 0.5, 0.02);
        }
        if (timer > travelEnd + 1) {
            spider.setMoveMode(AraigneeEntity.MODE_GROUND);
            spider.setPosition(pounceLand.x, spider.getGroundY(), pounceLand.z);
            spider.setVelocity(Vec3d.ZERO);
        }
    }

    private void tickWeb(ServerWorld sw, int timer) {
        if (timer == 7 && target != null) {
            Vec3d forward = spider.getRotationVec(1.0f);
            Vec3d start = new Vec3d(spider.getX() + forward.x * 0.9,
                spider.getY() + (spider.getMoveMode() == AraigneeEntity.MODE_CEILING ? 0.35 : 0.85),
                spider.getZ() + forward.z * 0.9);
            Vec3d aim = new Vec3d(target.getX(), target.getY() + target.getHeight() * 0.55, target.getZ());
            Vec3d dir = aim.subtract(start);
            if (dir.lengthSquared() < 1e-4) dir = new Vec3d(0, 0, -1);
            dir = dir.normalize();
            int count = spider.isPhaseTwo() ? 3 : 1;
            double[] spreads = count == 1 ? new double[]{0.0} : new double[]{-0.24, 0.0, 0.24};
            for (double spread : spreads) {
                Vec3d v = dir.rotateY((float) spread).multiply(0.55);
                globs.add(new WebGlob(start.add(v.multiply(0.3)), v, 34));
            }
            sw.playSound(null, spider.getX(), spider.getY() + 0.7, spider.getZ(),
                SoundEvents.ENTITY_SNOWBALL_THROW, SoundCategory.HOSTILE, 1.2f, 0.72f);
            sw.spawnParticles(ParticleTypes.SNOWFLAKE, start.x, start.y, start.z, 3, 0.12, 0.12, 0.12, 0.01);
        }
    }

    private void tickSpawn(ServerWorld sw, int timer) {
        if (timer == 13) {
            int count = spider.isPhaseTwo() ? 3 : 2;
            spawnMinions(sw, count);
            sw.spawnParticles(ParticleTypes.CRIT, spider.getX(), spider.getY() + 0.5, spider.getZ(),
                6, 0.8, 0.3, 0.8, 0.04);
        }
    }

    private void tickRage(ServerWorld sw, int timer) {
        if (timer == 1 && !rageTriggered) {
            rageTriggered = true;
            spider.setPhaseTwo(true);
            sw.playSound(null, spider.getX(), spider.getY() + 0.6, spider.getZ(),
                SoundEvents.ENTITY_SPIDER_AMBIENT, SoundCategory.HOSTILE, 2.0f, 0.55f);
            sw.playSound(null, spider.getX(), spider.getY() + 0.6, spider.getZ(),
                SoundEvents.ENTITY_RAVAGER_ROAR, SoundCategory.HOSTILE, 1.15f, 1.4f);
        }
        if (timer == 6) {
            for (ServerPlayerEntity p : sw.getPlayers()) {
                if (!valid(p) || !inRoom(p)) continue;
                double dx = p.getX() - spider.getX(), dz = p.getZ() - spider.getZ();
                if (Math.hypot(dx, dz) <= 5.0 && Math.abs(p.getY() - spider.getY()) <= 2.5) {
                    hurt(sw, p, RAGE_DAMAGE, 1.1, 0.35);
                }
            }
            sw.spawnParticles(ParticleTypes.CRIT, spider.getX(), spider.getY() + 0.4, spider.getZ(),
                8, 1.6, 0.3, 1.6, 0.05);
        }
        if (timer == 14) spawnMinions(sw, 2);
    }

    private void tickThread(ServerWorld sw, int timer, long now) {
        boolean down = action == Action.THREAD_DOWN;
        float t = MathHelper.clamp(timer / (float) THREAD_TICKS, 0.0f, 1.0f);
        float e = t * t * (3.0f - 2.0f * t);
        double y = MathHelper.lerp(e, threadStartY, threadEndY);
        double x = threadX, z = threadZ;
        if (down) {
            x = MathHelper.lerp(e, threadStartX, threadX);
            z = MathHelper.lerp(e, threadStartZ, threadZ);
        }
        spider.setMoveMode(AraigneeEntity.MODE_THREAD);
        spider.setPosition(x, y, z);
        spider.setVelocity(Vec3d.ZERO);
        if (target != null) spider.faceTowardPoint(target.getX(), target.getZ(), 8.0f);
        spider.spawnSilkThreadParticles();
        if (timer >= THREAD_TICKS) {
            if (down) {
                spider.setMoveMode(AraigneeEntity.MODE_GROUND);
                spider.setPosition(threadX, spider.getGroundY(), threadZ);
                sw.playSound(null, threadX, spider.getGroundY() + 0.1, threadZ,
                    SoundEvents.ENTITY_SPIDER_STEP, SoundCategory.HOSTILE, 1.5f, 0.65f);
                sw.spawnParticles(ParticleTypes.CRIT, threadX, spider.getGroundY() + 0.12, threadZ,
                    3, 0.5, 0.05, 0.5, 0.02);
            } else {
                spider.snapToCeiling(threadX, threadZ);
                sw.playSound(null, threadX, spider.getCeilingY(), threadZ,
                    SoundEvents.ENTITY_SPIDER_STEP, SoundCategory.HOSTILE, 1.2f, 1.25f);
            }
        }
    }

    /** Cherche un point d'atterrissage libre (pas dans le piano, un meuble ou un mur). */
    private Vec3d safeLanding(ServerWorld sw, double tx, double tz) {
        double cx = MathHelper.clamp(tx, roomMinX(), roomMaxX());
        double cz = MathHelper.clamp(tz, roomMinZ(), roomMaxZ());
        Vec3d center = new Vec3d(spider.getStageCenter().x, spider.getGroundY(), spider.getStageCenter().z);
        double dx = center.x - cx, dz = center.z - cz;
        double len = Math.hypot(dx, dz);
        if (len < 0.01) { dx = 0; dz = 1; len = 1; }
        dx /= len; dz /= len;
        double[] offsets = {0.0, 0.6, 1.2, 1.8, 2.4, 3.0, 3.6};
        for (double off : offsets) {
            double x = MathHelper.clamp(cx + dx * off, roomMinX(), roomMaxX());
            double z = MathHelper.clamp(cz + dz * off, roomMinZ(), roomMaxZ());
            double gy = spider.getGroundY();
            Box box = new Box(x - 0.65, gy + 0.06, z - 0.65, x + 0.65, gy + 0.95, z + 0.65);
            boolean blocked = false;
            for (var ignored : sw.getBlockCollisions(spider, box)) { blocked = true; break; }
            if (blocked) continue;
            BlockPos below = new BlockPos((int) Math.floor(x), (int) Math.floor(gy) - 1, (int) Math.floor(z));
            if (!sw.getBlockState(below).isSideSolidFullSquare(sw, below, Direction.UP)) continue;
            return new Vec3d(x, gy, z);
        }
        return new Vec3d(spider.getX(), spider.getGroundY(), spider.getZ());
    }

    private void spawnMinions(ServerWorld sw, int count) {
        int existing = countMinions();
        int capacity = 8 - existing;
        count = Math.min(count, capacity);
        if (count <= 0) return;
        for (int i = 0; i < count; i++) {
            BlockPos spot = findMiniSpot(sw, i);
            if (spot == null) continue;
            AraigneeMiniEntity mini = new AraigneeMiniEntity(AraigneeMiniEntity.TYPE, sw);
            mini.setPosition(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
            mini.linkBoss(spider.getUuid());
            mini.setDormant(false);
            if (target != null) mini.setTarget(target);
            sw.spawnEntity(mini);
            sw.spawnParticles(ParticleTypes.CRIT, spot.getX() + 0.5, spot.getY() + 0.2, spot.getZ() + 0.5,
                3, 0.25, 0.12, 0.25, 0.02);
        }
    }

    private int countMinions() {
        if (!(spider.getWorld() instanceof ServerWorld sw)) return 0;
        UUID bossId = spider.getUuid();
        return sw.getEntitiesByType(AraigneeMiniEntity.TYPE,
            spider.getBoundingBox().expand(40.0, 8.0, 40.0),
            m -> m.isAlive() && (m.getBossUuid() == null || bossId.equals(m.getBossUuid()))).size();
    }

    private BlockPos findMiniSpot(ServerWorld sw, int index) {
        double gy = spider.getGroundY();
        int feetY = (int) Math.floor(gy);
        for (int attempt = 0; attempt < 12; attempt++) {
            double angle = spider.getRandom().nextDouble() * Math.PI * 2.0 + index * 1.9;
            double radius = 1.6 + spider.getRandom().nextDouble() * 1.4;
            int x = (int) Math.floor(spider.getX() + Math.cos(angle) * radius);
            int z = (int) Math.floor(spider.getZ() + Math.sin(angle) * radius);
            if (spider.getRoom().isDefined()
                && (x < spider.getRoom().minX() + 1 || x >= spider.getRoom().maxX() - 1
                || z < spider.getRoom().minZ() + 1 || z >= spider.getRoom().maxZ() - 1)) continue;
            for (int dy = 0; dy >= -1; dy--) {
                BlockPos feet = new BlockPos(x, feetY + dy, z);
                if (!sw.getBlockState(feet).isAir() || !sw.getBlockState(feet.up()).isAir()) continue;
                if (!sw.getBlockState(feet.down()).isSideSolidFullSquare(sw, feet.down(), Direction.UP)) continue;
                return feet;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------
    // Toiles : projectiles et cobwebs temporaires
    // ------------------------------------------------------------------

    private void tickGlobs(ServerWorld sw, long now) {
        Iterator<WebGlob> it = globs.iterator();
        while (it.hasNext()) {
            WebGlob g = it.next();
            g.age++;
            g.pos = g.pos.add(g.vel);
            sw.spawnParticles(ParticleTypes.SNOWFLAKE, g.pos.x, g.pos.y, g.pos.z,
                1, 0.02, 0.02, 0.02, 0.0);

            ServerPlayerEntity direct = null;
            for (ServerPlayerEntity p : sw.getPlayers()) {
                if (!valid(p)) continue;
                Vec3d center = new Vec3d(p.getX(), p.getY() + p.getHeight() * 0.5, p.getZ());
                if (g.pos.squaredDistanceTo(center) <= 0.72 * 0.72) { direct = p; break; }
            }
            if (direct != null) {
                impactWeb(sw, g.pos, now, direct);
                it.remove();
                continue;
            }
            if (g.age >= g.maxAge) {
                impactWeb(sw, g.pos, now, null);
                it.remove();
                continue;
            }
            BlockPos bp = BlockPos.ofFloored(g.pos);
            if (sw.getBlockState(bp).isSolid()) {
                impactWeb(sw, g.pos, now, null);
                it.remove();
            }
        }
    }

    private void impactWeb(ServerWorld sw, Vec3d at, long now, ServerPlayerEntity direct) {
        sw.playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_SPIDER_AMBIENT,
            SoundCategory.HOSTILE, 0.9f, 1.5f);
        sw.spawnParticles(ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 4, 0.25, 0.18, 0.25, 0.015);
        for (ServerPlayerEntity p : sw.getPlayers()) {
            if (!valid(p) || !inRoom(p)) continue;
            boolean hit = p == direct;
            if (!hit) {
                Vec3d center = new Vec3d(p.getX(), p.getY() + p.getHeight() * 0.5, p.getZ());
                hit = center.squaredDistanceTo(at) <= 1.5 * 1.5;
            }
            if (!hit) continue;
            hurt(sw, p, WEB_DAMAGE, 0.15, 0.08);
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 80, 1, false, false, false));
        }
        placeCobweb(sw, at, now);
    }

    private void placeCobweb(ServerWorld sw, Vec3d at, long now) {
        int startY = (int) Math.floor(at.y);
        int floorY = (int) Math.floor(spider.getGroundY());
        for (int y = Math.min(startY, floorY + 4); y >= floorY - 1; y--) {
            BlockPos pos = new BlockPos((int) Math.floor(at.x), y, (int) Math.floor(at.z));
            if (!sw.getBlockState(pos).isAir()) continue;
            if (!sw.getBlockState(pos.down()).isSideSolidFullSquare(sw, pos.down(), Direction.UP)) continue;
            if (spider.getRoom().isDefined()
                && !spider.getRoom().contains(pos.getX(), pos.getZ())) return;
            for (Cobweb c : cobwebs) if (c.pos.equals(pos)) return;
            while (cobwebs.size() >= MAX_COBWEBS) {
                Cobweb old = cobwebs.remove(0);
                if (sw.getBlockState(old.pos).isOf(Blocks.COBWEB)) {
                    sw.setBlockState(old.pos, Blocks.AIR.getDefaultState(), 3);
                }
            }
            sw.setBlockState(pos, Blocks.COBWEB.getDefaultState(), 3);
            cobwebs.add(new Cobweb(pos.toImmutable(), now + COBWEB_LIFETIME));
            return;
        }
    }

    private void tickCobwebs(ServerWorld sw, long now) {
        Iterator<Cobweb> it = cobwebs.iterator();
        while (it.hasNext()) {
            Cobweb c = it.next();
            if (now < c.expireAt) continue;
            if (sw.getBlockState(c.pos).isOf(Blocks.COBWEB)) {
                sw.setBlockState(c.pos, Blocks.AIR.getDefaultState(), 3);
                sw.spawnParticles(ParticleTypes.CRIT, c.pos.getX() + 0.5, c.pos.getY() + 0.3, c.pos.getZ() + 0.5,
                    2, 0.15, 0.12, 0.15, 0.01);
            }
            it.remove();
        }
    }

    // ------------------------------------------------------------------
    // Dégâts / recul
    // ------------------------------------------------------------------

    private void hurt(ServerWorld sw, PlayerEntity p, float damage, double strength, double vertical) {
        double kx = p.getX() - spider.getX();
        double kz = p.getZ() - spider.getZ();
        double len = Math.hypot(kx, kz);
        if (len > 0.01) {
            p.setVelocity(p.getVelocity().add(kx / len * strength, vertical, kz / len * strength));
            p.velocityModified = true;
        }
        p.damage(sw, spider.getDamageSources().mobAttack(spider), damage);
    }
}
