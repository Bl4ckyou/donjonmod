package com.dungeonmod.entity;

import com.dungeonmod.entity.boss.BossGate;
import com.dungeonmod.entity.boss.BossPhase;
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
 * <p>Identité de boss : elle alterne entre le <b>plafond</b> (où elle court
 * à l'envers au-dessus des joueurs et crache des toiles qui collent au sol) et
 * le <b>sol</b> (morsure, bond, toile). Elle pond des mini-araignées et, à
 * 50 % de vie, entre en fureur (phase 2 : plus rapide, toiles en éventail,
 * pontes renforcées).</p>
 */
final class AraigneeCombat {

    static final float BITE_DAMAGE = 6.0f;    // 3 cœurs
    static final float POUNCE_DAMAGE = 8.0f;  // 4 cœurs
    static final float WEB_DAMAGE = 4.0f;     // 2 cœurs
    static final float RAGE_DAMAGE = 4.0f;    // 2 cœurs

    private static final double GROUND_SPEED = 0.20;
    private static final double GROUND_SPEED_RAGE = 0.27;
    private static final double CEILING_SPEED = 0.28;
    private static final double CEILING_SPEED_RAGE = 0.38;

    private static final int GROUND_BEFORE_UP = 118;
    private static final int GROUND_BEFORE_UP_RAGE = 82;
    private static final int CEILING_BEFORE_DOWN = 118;
    private static final int CEILING_BEFORE_DOWN_RAGE = 74;
    private static final int THREAD_TICKS = 28;

    private static final int MAX_COBWEBS = 6;
    private static final int COBWEB_LIFETIME = 100;

    private enum Action { NONE, BITE, POUNCE, WEB, SPAWN, RAGE, THREAD_UP, THREAD_DOWN }

    private final AraigneeEntity spider;

    private Action action = Action.NONE;
    private int timer = 0;
    private PlayerEntity target;
    private long nextActionAt = 0;
    private long nextModeSwitchAt = 0;
    private long webReadyAt = 0;
    private long spawnReadyAt = 0;
    private int orbitDir = 1;

    private Vec3d pounceStart = Vec3d.ZERO;
    private Vec3d pounceLand = Vec3d.ZERO;
    private double threadStartY = 0.0;
    private double threadEndY = 0.0;
    private double threadX = 0.0;
    private double threadZ = 0.0;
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
        nextActionAt = now + 16;
        webReadyAt = now + 25;
        spawnReadyAt = now + 70;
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
        rageTriggered = false;
    }

    private boolean valid(PlayerEntity p) {
        return p != null && p.isAlive() && !p.isSpectator() && !p.isRemoved();
    }

    private PlayerEntity pickTarget() {
        if (!(spider.getWorld() instanceof ServerWorld sw)) return null;
        PlayerEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (ServerPlayerEntity p : sw.getPlayers()) {
            if (!valid(p)) continue;
            if (spider.getRoom().isDefined()
                && !BossGate.inRoom(p, spider.getRoom(), spider.getGroundY(), spider.getWingHeight() + 2.0)) continue;
            double d = p.squaredDistanceTo(spider);
            if (d < bestD) { bestD = d; best = p; }
        }
        if (best == null) {
            var p = sw.getClosestPlayer(spider, 26.0);
            if (p instanceof PlayerEntity pe && valid(pe)) best = pe;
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

        if (!valid(target)) target = pickTarget();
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
        }

        if (now >= nextActionAt) chooseAttack(now);
    }

    private void moveOnGround(ServerWorld sw) {
        double dx = target.getX() - spider.getX();
        double dz = target.getZ() - spider.getZ();
        double dist = Math.hypot(dx, dz);
        double speed = spider.isPhaseTwo() ? GROUND_SPEED_RAGE : GROUND_SPEED;
        if (dist > 2.6) {
            spider.moveHorizontal(dx, dz, speed);
        } else {
            // Tourne autour de la cible pour rester imprévisible.
            spider.moveHorizontal(-dz * orbitDir, dx * orbitDir, speed * 0.85);
        }
        spider.faceTowardPoint(target.getX(), target.getZ(), 15.0f);
    }

    private void moveOnCeiling(ServerWorld sw, long now) {
        double angle = now * 0.075 * orbitDir;
        double cx = target.getX() + Math.cos(angle) * 2.6;
        double cz = target.getZ() + Math.sin(angle) * 2.6;
        if (spider.getRoom().isDefined()) {
            cx = MathHelper.clamp(cx, spider.getRoom().minX() + 1.6, spider.getRoom().maxX() - 1.6);
            cz = MathHelper.clamp(cz, spider.getRoom().minZ() + 1.6, spider.getRoom().maxZ() - 1.6);
        }
        double dx = cx - spider.getX(), dz = cz - spider.getZ();
        double speed = spider.isPhaseTwo() ? CEILING_SPEED_RAGE : CEILING_SPEED;
        if (Math.hypot(dx, dz) > 0.35) spider.moveHorizontal(dx, dz, speed);
        else spider.stopMoving();
        spider.faceTowardPoint(target.getX(), target.getZ(), 18.0f);
    }

    private void chooseAttack(long now) {
        if (target == null) return;
        boolean p2 = spider.isPhaseTwo();
        double d = Math.hypot(target.getX() - spider.getX(), target.getZ() - spider.getZ());
        int minions = countMinions();
        if (now >= spawnReadyAt && minions < (p2 ? 6 : 3) && (p2 || spider.getRandom().nextFloat() < 0.55f)) {
            startAction(Action.SPAWN, target);
            return;
        }
        if (spider.getMoveMode() == AraigneeEntity.MODE_GROUND) {
            if (d <= 3.8) startAction(Action.BITE, target);
            else if (d <= 9.5) startAction(Action.POUNCE, target);
            else if (now >= webReadyAt) startAction(Action.WEB, target);
            else startAction(Action.POUNCE, target);
        } else {
            if (now >= webReadyAt) startAction(Action.WEB, target);
            else if (now >= spawnReadyAt) startAction(Action.SPAWN, target);
            else startAction(Action.WEB, target);
        }
    }

    private void startAction(Action a, PlayerEntity t) {
        action = a;
        timer = 0;
        target = t;
        spider.stopMoving();
        int code = attackCode(a);
        if (code > 0) {
            spider.setAttackState(code);
            spider.setAnimTimerInternal(1);
        }
        switch (a) {
            case POUNCE -> {
                pounceStart = spider.getPos();
                Vec3d dest = safeLanding((ServerWorld) spider.getWorld(), t.getX(), t.getZ());
                pounceLand = dest;
                spider.faceTowardPointImmediate(dest.x, dest.z);
            }
            case WEB -> {
                if (target != null) spider.faceTowardPointImmediate(target.getX(), target.getZ());
                if (spider.getWorld() instanceof ServerWorld sw) {
                    sw.playSound(null, spider.getX(), spider.getY(), spider.getZ(),
                        SoundEvents.ENTITY_SPIDER_AMBIENT, SoundCategory.HOSTILE, 1.3f, 1.35f);
                }
            }
            case SPAWN -> {
                if (spider.getWorld() instanceof ServerWorld sw) {
                    sw.playSound(null, spider.getX(), spider.getY(), spider.getZ(),
                        SoundEvents.ENTITY_SPIDER_AMBIENT, SoundCategory.HOSTILE, 1.4f, 0.7f);
                }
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
        spider.stopMoving();
        spider.setAttackState(AraigneeAttack.RAGE.code());
        spider.setAnimTimerInternal(1);
        if (target != null) spider.faceTowardPointImmediate(target.getX(), target.getZ());
    }

    private void startThread(Action a) {
        action = a;
        timer = 0;
        rageTriggered = false;
        spider.stopMoving();
        spider.setAttackState(0);
        spider.setAnimTimerInternal(0);
        threadStartY = spider.getY();
        if (a == Action.THREAD_DOWN) {
            // On vise le dessus de la cible, borné dans l'aile.
            double tx = spider.getX(), tz = spider.getZ();
            if (target != null) {
                tx = target.getX();
                tz = target.getZ();
            }
            if (spider.getRoom().isDefined()) {
                tx = MathHelper.clamp(tx, spider.getRoom().minX() + 1.5, spider.getRoom().maxX() - 1.5);
                tz = MathHelper.clamp(tz, spider.getRoom().minZ() + 1.5, spider.getRoom().maxZ() - 1.5);
            }
            threadX = tx;
            threadZ = tz;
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
            case WEB -> {
                webReadyAt = now + (p2 ? 46 : 72);
                nextActionAt = now + (p2 ? 14 : 24) + spider.getRandom().nextInt(10);
            }
            case SPAWN -> {
                spawnReadyAt = now + (p2 ? 110 : 175);
                nextActionAt = now + 16 + spider.getRandom().nextInt(10);
            }
            case RAGE -> {
                nextActionAt = now + 10;
                webReadyAt = now + 20;
                spawnReadyAt = now + 45;
            }
            case POUNCE, BITE -> {
                webReadyAt = Math.max(webReadyAt, now + 12);
                nextActionAt = now + 16 + spider.getRandom().nextInt(14);
            }
            default -> { }
        }
    }

    // ------------------------------------------------------------------
    // Actions
    // ------------------------------------------------------------------

    private void tickBite(ServerWorld sw, int timer) {
        if (timer <= 7 && target != null) spider.faceTowardPoint(target.getX(), target.getZ(), 12.0f);
        if (timer == 9) {
            Vec3d look = spider.getRotationVec(1.0f);
            double lx = look.x, lz = look.z;
            double len = Math.hypot(lx, lz);
            if (len > 0.001) { lx /= len; lz /= len; }
            for (var e : sw.getOtherEntities(spider, spider.getBoundingBox().expand(3.6, 1.8, 3.6))) {
                if (!(e instanceof PlayerEntity p) || !valid(p)) continue;
                double dx = p.getX() - spider.getX(), dz = p.getZ() - spider.getZ();
                double d = Math.hypot(dx, dz);
                if (d > 3.9) continue;
                double dot = d < 0.01 ? 1.0 : (dx * lx + dz * lz) / d;
                if (dot < -0.15) continue;
                hurt(sw, p, BITE_DAMAGE, 0.75, 0.35);
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 30, 0, false, true, true));
                sw.spawnParticles(ParticleTypes.CRIT, p.getX(), p.getY() + 1.0, p.getZ(), 8, 0.3, 0.3, 0.3, 0.12);
            }
            sw.playSound(null, spider.getX(), spider.getY(), spider.getZ(),
                SoundEvents.ENTITY_SPIDER_HURT, SoundCategory.HOSTILE, 1.5f, 0.9f);
            Vec3d mouth = spider.getPos().add(look.x * 1.4, 0.9, look.z * 1.4);
            sw.spawnParticles(ParticleTypes.SWEEP_ATTACK, mouth.x, mouth.y, mouth.z, 3, 0.6, 0.3, 0.6, 0.02);
        }
    }

    private void tickPounce(ServerWorld sw, int timer) {
        int travel = 10;
        if (timer >= 1 && timer <= travel) {
            float t = timer / (float) travel;
            double e = t * t * (3.0 - 2.0 * t);
            double x = MathHelper.lerp(e, pounceStart.x, pounceLand.x);
            double z = MathHelper.lerp(e, pounceStart.z, pounceLand.z);
            double y = spider.getGroundY() + Math.sin(Math.PI * e) * 1.9;
            double ox = spider.getX(), oz = spider.getZ();
            spider.setMoveMode(AraigneeEntity.MODE_GROUND);
            spider.setPosition(x, y, z);
            spider.setVelocity((x - ox) * 2.5, 0.0, (z - oz) * 2.5);
            spider.faceTowardPoint(pounceLand.x, pounceLand.z, 18.0f);
            sw.spawnParticles(ParticleTypes.CLOUD, x, y + 0.2, z, 2, 0.25, 0.1, 0.25, 0.01);
        }
        if (timer == travel + 1) {
            spider.setPosition(pounceLand.x, spider.getGroundY(), pounceLand.z);
            spider.setVelocity(Vec3d.ZERO);
            for (var e : sw.getOtherEntities(spider, spider.getBoundingBox().expand(3.2, 1.8, 3.2))) {
                if (!(e instanceof PlayerEntity p) || !valid(p)) continue;
                if (spider.squaredDistanceTo(p) <= 3.4 * 3.4) {
                    hurt(sw, p, POUNCE_DAMAGE, 1.15, 0.55);
                }
            }
            sw.playSound(null, spider.getX(), spider.getY(), spider.getZ(),
                SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.HOSTILE, 1.0f, 0.75f);
            sw.playSound(null, spider.getX(), spider.getY(), spider.getZ(),
                SoundEvents.ENTITY_SPIDER_HURT, SoundCategory.HOSTILE, 1.5f, 0.75f);
            sw.spawnParticles(ParticleTypes.CLOUD, spider.getX(), spider.getY() + 0.25, spider.getZ(),
                8, 1.2, 0.12, 1.2, 0.025);
            sw.spawnParticles(ParticleTypes.POOF, spider.getX(), spider.getY() + 0.3, spider.getZ(),
                4, 0.9, 0.15, 0.9, 0.02);
        }
        if (timer > travel + 1) {
            spider.setPosition(spider.getX(), spider.getGroundY(), spider.getZ());
        }
    }

    private void tickWeb(ServerWorld sw, int timer) {
        if (timer == 8 && target != null) {
            Vec3d start = new Vec3d(spider.getX(), spider.getY() + 0.9, spider.getZ());
            Vec3d aim = new Vec3d(target.getX(), target.getY() + target.getHeight() * 0.55, target.getZ());
            Vec3d dir = aim.subtract(start);
            if (dir.lengthSquared() < 1e-4) dir = new Vec3d(0, 0, -1);
            dir = dir.normalize();
            int count = spider.isPhaseTwo() ? 3 : 1;
            double[] spreads = count == 1 ? new double[]{0.0} : new double[]{-0.26, 0.0, 0.26};
            for (double spread : spreads) {
                Vec3d v = dir.rotateY((float) spread).multiply(0.62);
                globs.add(new WebGlob(start.add(v.multiply(0.3)), v, 55));
            }
            sw.playSound(null, spider.getX(), spider.getY(), spider.getZ(),
                SoundEvents.ENTITY_SNOWBALL_THROW, SoundCategory.HOSTILE, 1.4f, 0.7f);
            sw.spawnParticles(ParticleTypes.POOF, start.x + dir.x * 0.8, start.y, start.z + dir.z * 0.8,
                8, 0.2, 0.2, 0.2, 0.02);
        }
    }

    private void tickSpawn(ServerWorld sw, int timer) {
        if (timer == 12) {
            int count = spider.isPhaseTwo() ? 3 : 2;
            spawnMinions(sw, count);
            sw.spawnParticles(ParticleTypes.POOF, spider.getX(), spider.getY() + 0.8, spider.getZ(),
                22, 1.4, 0.6, 1.4, 0.03);
            sw.spawnParticles(ParticleTypes.CRIT, spider.getX(), spider.getY() + 0.8, spider.getZ(),
                16, 1.1, 0.5, 1.1, 0.10);
        }
    }

    private void tickRage(ServerWorld sw, int timer) {
        if (timer == 1 && !rageTriggered) {
            rageTriggered = true;
            spider.setPhaseTwo(true);
            sw.playSound(null, spider.getX(), spider.getY(), spider.getZ(),
                SoundEvents.ENTITY_SPIDER_AMBIENT, SoundCategory.HOSTILE, 2.0f, 0.6f);
            sw.playSound(null, spider.getX(), spider.getY(), spider.getZ(),
                SoundEvents.ENTITY_RAVAGER_ROAR, SoundCategory.HOSTILE, 1.3f, 1.35f);
        }
        if (timer == 7) {
            for (var e : sw.getOtherEntities(spider, spider.getBoundingBox().expand(7.0, 3.0, 7.0))) {
                if (!(e instanceof PlayerEntity p) || !valid(p)) continue;
                if (spider.squaredDistanceTo(p) <= 7.0 * 7.0) {
                    hurt(sw, p, RAGE_DAMAGE, 1.4, 0.45);
                }
            }
            sw.spawnParticles(ParticleTypes.CLOUD, spider.getX(), spider.getY() + 0.8, spider.getZ(),
                34, 3.0, 0.7, 3.0, 0.04);
            sw.spawnParticles(ParticleTypes.CRIT, spider.getX(), spider.getY() + 1.0, spider.getZ(),
                24, 2.2, 0.8, 2.2, 0.14);
        }
        if (timer == 14) {
            spawnMinions(sw, 2);
        }
    }

    private void tickThread(ServerWorld sw, int timer, long now) {
        boolean down = action == Action.THREAD_DOWN;
        float t = MathHelper.clamp(timer / (float) THREAD_TICKS, 0.0f, 1.0f);
        float e = down ? t * t : 1.0f - (1.0f - t) * (1.0f - t);
        double y = down
            ? MathHelper.lerp(e, threadStartY, threadEndY)
            : MathHelper.lerp(e, threadStartY, threadEndY);
        // Glisse légèrement vers la cible pendant la descente.
        if (down) {
            double k = Math.min(1.0, timer / (double) THREAD_TICKS);
            double x = MathHelper.lerp(k, spider.getX(), threadX);
            double z = MathHelper.lerp(k, spider.getZ(), threadZ);
            spider.setPosition(x, y, z);
        } else {
            spider.setPosition(threadX, y, threadZ);
        }
        spider.setVelocity(0.0, 0.0, 0.0);
        if (target != null) spider.faceTowardPoint(target.getX(), target.getZ(), 14.0f);
        spider.spawnSilkThreadParticles();
        if (timer >= THREAD_TICKS) {
            long nextSwitch;
            if (down) {
                spider.setMoveMode(AraigneeEntity.MODE_GROUND);
                spider.setPosition(threadX, spider.getGroundY(), threadZ);
                nextSwitch = now + (spider.isPhaseTwo() ? GROUND_BEFORE_UP_RAGE : GROUND_BEFORE_UP);
                sw.playSound(null, threadX, spider.getGroundY(), threadZ,
                    SoundEvents.ENTITY_SPIDER_STEP, SoundCategory.HOSTILE, 1.6f, 0.7f);
                sw.spawnParticles(ParticleTypes.CLOUD, threadX, spider.getGroundY() + 0.15, threadZ,
                    7, 1.2, 0.1, 1.2, 0.025);
                sw.spawnParticles(ParticleTypes.POOF, threadX, spider.getGroundY() + 0.25, threadZ,
                    3, 0.8, 0.12, 0.8, 0.02);
            } else {
                spider.snapToCeiling(threadX, threadZ);
                nextSwitch = now + (spider.isPhaseTwo() ? CEILING_BEFORE_DOWN_RAGE : CEILING_BEFORE_DOWN);
                sw.playSound(null, threadX, spider.getCeilingY(), threadZ,
                    SoundEvents.ENTITY_SPIDER_STEP, SoundCategory.HOSTILE, 1.3f, 1.3f);
            }
            nextModeSwitchAt = nextSwitch;
            nextActionAt = now + (down ? 7 : 10);
        }
    }

    /** Cherche un point d'atterrissage libre (pas dans le piano, un meuble ou un mur). */
    private Vec3d safeLanding(ServerWorld sw, double tx, double tz) {
        Vec3d center = new Vec3d(spider.getStageCenter().x, spider.getGroundY(), spider.getStageCenter().z);
        double dx = center.x - tx, dz = center.z - tz;
        double len = Math.hypot(dx, dz);
        if (len < 0.01) { dx = 0; dz = 1; len = 1; }
        dx /= len; dz /= len;
        double[] offsets = {0.0, 0.8, 1.6, 2.4, 3.2, 4.0};
        for (double off : offsets) {
            double x = tx + dx * off;
            double z = tz + dz * off;
            if (spider.getRoom().isDefined()) {
                x = MathHelper.clamp(x, spider.getRoom().minX() + 1.6, spider.getRoom().maxX() - 1.6);
                z = MathHelper.clamp(z, spider.getRoom().minZ() + 1.6, spider.getRoom().maxZ() - 1.6);
            }
            double gy = spider.getGroundY();
            var box = new net.minecraft.util.math.Box(x - 0.95, gy + 0.08, z - 0.95,
                x + 0.95, gy + 1.2, z + 0.95);
            boolean blocked = false;
            for (var ignored : sw.getBlockCollisions(spider, box)) { blocked = true; break; }
            if (blocked) continue;
            // sol solide sous les pattes ?
            BlockPos below = new BlockPos((int) Math.floor(x), (int) Math.floor(gy) - 1, (int) Math.floor(z));
            if (!sw.getBlockState(below).isSideSolidFullSquare(sw, below, Direction.UP)) continue;
            return new Vec3d(x, gy, z);
        }
        return new Vec3d(spider.getX(), spider.getGroundY(), spider.getZ());
    }

    private void spawnMinions(ServerWorld sw, int count) {
        int existing = countMinions();
        int room = 8 - existing;
        count = Math.min(count, room);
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
            sw.spawnParticles(ParticleTypes.POOF, spot.getX() + 0.5, spot.getY() + 0.25, spot.getZ() + 0.5,
                10, 0.35, 0.2, 0.35, 0.02);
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
        for (int attempt = 0; attempt < 10; attempt++) {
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
            sw.spawnParticles(ParticleTypes.CLOUD, g.pos.x, g.pos.y, g.pos.z, 1, 0.02, 0.02, 0.02, 0.0);
            if (g.age >= g.maxAge) {
                impactWeb(sw, g.pos, now);
                it.remove();
                continue;
            }
            boolean hitPlayer = false;
            for (ServerPlayerEntity p : sw.getPlayers()) {
                if (!valid(p)) continue;
                Vec3d center = new Vec3d(p.getX(), p.getY() + p.getHeight() * 0.5, p.getZ());
                if (g.pos.squaredDistanceTo(center) <= 0.9 * 0.9) {
                    impactWeb(sw, g.pos, now);
                    hitPlayer = true;
                    break;
                }
            }
            if (hitPlayer) { it.remove(); continue; }
            BlockPos bp = BlockPos.ofFloored(g.pos);
            if (sw.getBlockState(bp).isSolid()) {
                impactWeb(sw, g.pos, now);
                it.remove();
            }
        }
    }

    private void impactWeb(ServerWorld sw, Vec3d at, long now) {
        sw.playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_SPIDER_AMBIENT,
            SoundCategory.HOSTILE, 1.0f, 1.5f);
        sw.spawnParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 7, 0.35, 0.25, 0.35, 0.05);
        sw.spawnParticles(ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 6, 0.35, 0.25, 0.35, 0.02);
        for (var e : sw.getOtherEntities(spider, spider.getBoundingBox().expand(8.0, 4.0, 8.0))) {
            if (!(e instanceof PlayerEntity p) || !valid(p)) continue;
            if (p.squaredDistanceTo(at.x, p.getY() + 0.5, at.z) <= 2.4 * 2.4 + 0.5) {
                hurt(sw, p, WEB_DAMAGE, 0.15, 0.1);
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 90, 2, false, true, true));
            }
        }
        placeCobweb(sw, at, now);
    }

    private void placeCobweb(ServerWorld sw, Vec3d at, long now) {
        int startY = (int) Math.floor(at.y);
        int floorY = (int) Math.floor(spider.getGroundY());
        for (int y = Math.max(startY, floorY + 2); y >= floorY - 1; y--) {
            BlockPos pos = new BlockPos((int) Math.floor(at.x), y, (int) Math.floor(at.z));
            if (!sw.getBlockState(pos).isAir()) continue;
            if (!sw.getBlockState(pos.down()).isSideSolidFullSquare(sw, pos.down(), Direction.UP)) continue;
            if (spider.getRoom().isDefined()
                && !spider.getRoom().contains(pos.getX(), pos.getZ())) return;
            // Une seule toile par colonne et pas sur le piano/les meubles.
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
                sw.spawnParticles(ParticleTypes.POOF, c.pos.getX() + 0.5, c.pos.getY() + 0.3, c.pos.getZ() + 0.5,
                    4, 0.25, 0.2, 0.25, 0.015);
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
