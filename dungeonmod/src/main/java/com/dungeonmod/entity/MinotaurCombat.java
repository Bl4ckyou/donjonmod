package com.dungeonmod.entity;

import com.dungeonmod.entity.boss.BossPhase;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;

/**
 * Logique de combat du Minotaure : combos d'attaques télégraphiées par
 * l'animation (coup de cornes GORE, taille de hache CLEAVE, frappe au sol STOMP)
 * et rugissement BELLOW qui déclenche la phase de fureur à 50 % de vie.
 */
final class MinotaurCombat {

    /** Dégâts du Minotaure : plage 2 à 3,5 cœurs (4 à 7 PV). */
    static final float GORE_DAMAGE = 6.0f;          // 3 cœurs
    static final float CLEAVE_DAMAGE = 7.0f;        // 3,5 cœurs
    static final float STOMP_DAMAGE = 5.0f;         // 2,5 cœurs
    static final float WHIRL_PULSE_DAMAGE = 4.0f;   // 2 cœurs
    static final float WHIRL_FINAL_DAMAGE = 7.0f;   // 3,5 cœurs
    static final float BELLOW_DAMAGE = 4.0f;        // 2 cœurs

    private static final MinotaurAttack[] COMBO_FAR   = {MinotaurAttack.GORE, MinotaurAttack.CLEAVE};
    private static final MinotaurAttack[] COMBO_MID   = {MinotaurAttack.CLEAVE, MinotaurAttack.STOMP};
    private static final MinotaurAttack[] COMBO_CLOSE = {MinotaurAttack.STOMP, MinotaurAttack.CLEAVE};
    private static final MinotaurAttack[] COMBO_RAGE  = {MinotaurAttack.WHIRL, MinotaurAttack.GORE, MinotaurAttack.CLEAVE};
    private static final MinotaurAttack[] COMBO_RAGE_FAR = {MinotaurAttack.GORE, MinotaurAttack.WHIRL};
    private static final MinotaurAttack[] COMBO_RAGE_MID = {MinotaurAttack.WHIRL, MinotaurAttack.CLEAVE};
    private static final MinotaurAttack[] COMBO_BELLOW = {MinotaurAttack.BELLOW};

    private final MinotaurEntity minotaur;
    private MinotaurAttack[] combo;
    private int step;
    private int betweenTimer;
    private LivingEntity target;
    private float goreYaw;
    private boolean goreHit;
    private boolean stompHit;
    private boolean whirlPullDone;
    private int whirlPulseMask;
    private boolean weaponInHand;
    private boolean pendingBellow;

    boolean isBusy() {
        return minotaur.getAttackState() != 0 || combo != null || betweenTimer > 0;
    }

    void reset() {
        combo = null;
        step = 0;
        betweenTimer = 0;
        attackTarget = null;
        pendingBellow = false;
        weaponInHand = false;
        minotaur.setAttackState(0);
        minotaur.setAnimTimerInternal(0);
    }

    MinotaurCombat(MinotaurEntity minotaur) {
        this.minotaur = minotaur;
    }

    boolean canStartAttack() {
        return minotaur.getAttackState() == 0
                && combo == null
                && betweenTimer == 0
                && minotaur.age >= minotaur.getNextAttackTimeInternal();
    }

    boolean canStartBellow() {
        return minotaur.getAttackState() == 0 && combo == null && betweenTimer == 0;
    }

    void startAttack(LivingEntity t) {
        attackTarget = t;
        minotaur.setTarget(t);
        if (!weaponInHand) {
            beginDraw(false);
            return;
        }
        startCombo(selectCombo(minotaur.squaredDistanceTo(t)));
    }

    void startBellow(LivingEntity t) {
        attackTarget = t;
        minotaur.setTarget(t);
        if (!weaponInHand) {
            beginDraw(true);
            return;
        }
        startCombo(COMBO_BELLOW);
    }

    /** Fin de l'intro : la hache est déjà en main, on enchaîne sur la première attaque. */
    void beginCombat(LivingEntity t) {
        if (t != null) {
            weaponInHand = true;
            attackTarget = t;
            minotaur.setTarget(t);
            startCombo(selectCombo(minotaur.squaredDistanceTo(t)));
        } else {
            weaponInHand = false;
        }
    }

    private void beginDraw(boolean bellow) {
        pendingBellow = bellow;
        combo = null;
        step = 0;
        betweenTimer = 0;
        minotaur.setAttackState(MinotaurAttack.DRAW.code());
        minotaur.setAnimTimerInternal(1);
        minotaur.getNavigation().stop();
    }

    private LivingEntity attackTarget;

    private MinotaurAttack[] selectCombo(double distSq) {
        if (minotaur.isEnraged()) {
            if (distSq > 36.0) return COMBO_RAGE_FAR;
            if (distSq > 9.0) return COMBO_RAGE_MID;
            return COMBO_RAGE;
        }
        if (distSq > 36.0) return COMBO_FAR;
        if (distSq > 10.0) return COMBO_MID;
        return COMBO_CLOSE;
    }

    private void startCombo(MinotaurAttack[] c) {
        combo = c;
        step = 0;
        betweenTimer = 0;
        startComboStep();
    }

    private void startComboStep() {
        if (combo == null || step >= combo.length) return;
        MinotaurAttack atk = combo[step];
        minotaur.setAttackState(atk.code());
        minotaur.setAnimTimerInternal(1);
        minotaur.getNavigation().stop();
        goreHit = false;
        stompHit = false;
        whirlPullDone = false;
        whirlPulseMask = 0;
    }

    void tick() {
        if (minotaur.getAnimTimerInternal() == 0 && betweenTimer > 0) {
            betweenTimer--;
            if (betweenTimer == 0) startComboStep();
        }
        if (minotaur.getAnimTimerInternal() == 0 && betweenTimer > 0) {
            LivingEntity threat = currentThreat();
            if (threat != null) {
                minotaur.getNavigation().stop();
                minotaur.faceTowards(threat.getX(), threat.getZ(), 12.0f);
            }
        }
        int timer = minotaur.getAnimTimerInternal();
        if (timer <= 0) return;
        minotaur.setAnimTimerInternal(timer + 1);
        timer++;
        minotaur.getNavigation().stop();
        int attack = minotaur.getAttackState();
        LivingEntity threat = currentThreat();

        boolean canTurn = switch (attack) {
            case 1 -> timer <= 9;   // GORE : verrouille au départ de la ruée
            case 2 -> timer <= 15;  // CLEAVE : verrouille au début du coup
            case 3 -> timer <= 11;  // STOMP : verrouille avant l'impact
            case 4 -> timer <= 11;  // BELLOW : verrouille au cri
            case 5 -> timer <= 8;   // WHIRL : verrouille avant la rotation
            case 6 -> timer <= 12;  // DRAW : vise pendant qu'il décroche la hache
            case 7 -> true;         // SHEATH : vise pendant qu'il la range
            default -> false;
        };
        if (canTurn && threat != null) {
            minotaur.faceTowards(threat.getX(), threat.getZ(), attack == 1 ? 22.0f : 14.0f);
        }
        minotaur.setVelocity(0, minotaur.getVelocity().y, 0);
        tickAttack(attack, timer, threat);
    }

    private void tickAttack(int attack, int timer, LivingEntity threat) {
        if (attack == 1) { // GORE
            if (timer == 10) {
                goreYaw = threat != null ? minotaur.yawTowards(threat.getX(), threat.getZ()) : minotaur.getYaw();
                goreHit = false;
            }
            if (timer >= 10 && timer <= 19) {
                minotaur.setOrientation(goreYaw);
                float rad = goreYaw * (float) Math.PI / 180.0f;
                double speed = 0.40;
                minotaur.setVelocity(-Math.sin(rad) * speed, minotaur.getVelocity().y, Math.cos(rad) * speed);
                if (!goreHit && minotaur.getWorld() instanceof ServerWorld sw) {
                    var box = minotaur.getBoundingBox().expand(1.5, 0.6, 1.5);
                    for (var e : minotaur.getWorld().getOtherEntities(minotaur, box)) {
                        if (e instanceof PlayerEntity p && !p.isDead() && minotaur.squaredDistanceTo(p) <= 12.0) {
                            goreHit = true;
                            knockbackAndDamage(sw, p, GORE_DAMAGE, 1.0, 0.38);
                        }
                    }
                }
                if (timer == 11 && minotaur.getWorld() instanceof ServerWorld sw) {
                    sw.playSound(null, minotaur.getX(), minotaur.getY(), minotaur.getZ(),
                        SoundEvents.ENTITY_RAVAGER_ATTACK, SoundCategory.HOSTILE, 1.5f, 0.8f);
                }
            }
            if (timer >= MinotaurAttack.GORE.durationTicks()) endAttack();
        } else if (attack == 2) { // CLEAVE
            if (timer == 17) cleave();
            if (timer >= MinotaurAttack.CLEAVE.durationTicks()) endAttack();
        } else if (attack == 3) { // STOMP
            if (timer == 13) stomp();
            if (timer >= MinotaurAttack.STOMP.durationTicks()) endAttack();
        } else if (attack == 4) { // BELLOW
            if (timer == 12) bellow();
            if (timer >= MinotaurAttack.BELLOW.durationTicks()) endAttack();
        } else if (attack == 5) { // WHIRL (fureur)
            tickWhirl(timer);
            if (timer >= MinotaurAttack.WHIRL.durationTicks()) endAttack();
        } else if (attack == 6) { // DRAW : décroche la hache du dos
            if (timer >= MinotaurAttack.DRAW.durationTicks()) finishDraw();
        } else if (attack == 7) { // SHEATH : remet la hache dans le dos
            if (timer >= MinotaurAttack.SHEATH.durationTicks()) finishSheath();
        }
    }

    private void finishDraw() {
        weaponInHand = true;
        boolean bell = pendingBellow;
        pendingBellow = false;
        minotaur.setAttackState(0);
        minotaur.setAnimTimerInternal(0);
        minotaur.setVelocity(0, minotaur.getVelocity().y, 0);
        LivingEntity threat = currentThreat();
        if (threat == null) return;
        attackTarget = threat;
        if (bell) startCombo(COMBO_BELLOW);
        else startCombo(selectCombo(minotaur.squaredDistanceTo(threat)));
    }

    private void finishSheath() {
        weaponInHand = false;
        combo = null;
        step = 0;
        betweenTimer = 0;
        attackTarget = null;
        minotaur.setAttackState(0);
        minotaur.setAnimTimerInternal(0);
        minotaur.setVelocity(0, minotaur.getVelocity().y, 0);
    }

    private void tickWhirl(int timer) {
        if (!(minotaur.getWorld() instanceof ServerWorld sw)) return;
        if (timer == 12 && !whirlPullDone) {
            whirlPullDone = true;
            sw.playSound(null, minotaur.getX(), minotaur.getY(), minotaur.getZ(),
                SoundEvents.ENTITY_RAVAGER_ROAR, SoundCategory.HOSTILE, 1.4f, 1.15f);
            sw.spawnParticles(ParticleTypes.SWEEP_ATTACK, minotaur.getX(), minotaur.getY() + 1.2, minotaur.getZ(),
                8, 3.2, 0.5, 3.2, 0.02);
            for (var e : minotaur.getWorld().getOtherEntities(minotaur, minotaur.getBoundingBox().expand(6.5, 2.5, 6.5))) {
                if (e instanceof PlayerEntity p && !p.isDead() && minotaur.squaredDistanceTo(p) <= 42.0) {
                    double dx = minotaur.getX() - p.getX(), dz = minotaur.getZ() - p.getZ();
                    double len = Math.sqrt(dx * dx + dz * dz);
                    if (len > 0.01) {
                        p.setVelocity(p.getVelocity().add(dx / len * 0.55, 0.12, dz / len * 0.55));
                        p.velocityModified = true;
                    }
                }
            }
        }
        int pulse = switch (timer) {
            case 18 -> 0;
            case 24 -> 1;
            case 30 -> 2;
            default -> -1;
        };
        if (pulse >= 0 && (whirlPulseMask & (1 << pulse)) == 0) {
            whirlPulseMask |= 1 << pulse;
            boolean finalPulse = pulse == 2;
            double radius = finalPulse ? 6.2 : 5.2;
            for (var e : minotaur.getWorld().getOtherEntities(minotaur, minotaur.getBoundingBox().expand(radius + 0.5, 2.2, radius + 0.5))) {
                if (e instanceof PlayerEntity p && !p.isDead() && minotaur.squaredDistanceTo(p) <= radius * radius) {
                    knockbackAndDamage(sw, p, finalPulse ? WHIRL_FINAL_DAMAGE : WHIRL_PULSE_DAMAGE,
                        finalPulse ? 1.45 : 0.55, finalPulse ? 0.5 : 0.18);
                    if (finalPulse) {
                        p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(
                            net.minecraft.entity.effect.StatusEffects.SLOWNESS, 50, 0, false, true, true));
                    }
                }
            }
            double y = minotaur.getY() + 1.0 + pulse * 0.35;
            for (int i = 0; i < 4; i++) {
                double a = i * Math.PI / 2.0 + pulse * 0.8;
                sw.spawnParticles(ParticleTypes.SWEEP_ATTACK, minotaur.getX() + Math.cos(a) * 4.6, y,
                    minotaur.getZ() + Math.sin(a) * 4.6, 2, 0.6, 0.25, 0.6, 0.02);
            }
            sw.spawnParticles(ParticleTypes.FLAME, minotaur.getX(), minotaur.getY() + 0.4, minotaur.getZ(),
                finalPulse ? 42 : 24, radius * 0.65, 0.25, radius * 0.65, 0.03);
            sw.spawnParticles(ParticleTypes.CRIT, minotaur.getX(), minotaur.getY() + 1.4, minotaur.getZ(),
                finalPulse ? 36 : 20, radius * 0.55, 0.6, radius * 0.55, 0.16);
            sw.playSound(null, minotaur.getX(), minotaur.getY(), minotaur.getZ(),
                SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.HOSTILE, 1.8f, finalPulse ? 0.45f : 0.65f);
            if (finalPulse) {
                sw.playSound(null, minotaur.getX(), minotaur.getY(), minotaur.getZ(),
                    SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.HOSTILE, 1.2f, 0.7f);
            }
        }
    }

    private void cleave() {
        if (!(minotaur.getWorld() instanceof ServerWorld sw)) return;
        Vec3d look = minotaur.getRotationVec(1.0f);
        double lx = look.x, lz = look.z;
        double len = Math.hypot(lx, lz);
        if (len > 0.001) { lx /= len; lz /= len; }
        for (var e : minotaur.getWorld().getOtherEntities(minotaur, minotaur.getBoundingBox().expand(4.8, 1.5, 4.8))) {
            if (!(e instanceof PlayerEntity p) || p.isDead()) continue;
            double dx = p.getX() - minotaur.getX(), dz = p.getZ() - minotaur.getZ();
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > 5.0) continue;
            double dot = d < 0.01 ? 1.0 : (dx * lx + dz * lz) / d;
            if (dot < -0.25) continue;
            knockbackAndDamage(sw, p, CLEAVE_DAMAGE, 1.1, 0.35);
            p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(
                net.minecraft.entity.effect.StatusEffects.SLOWNESS, 40, 0, false, true, true));
        }
        sw.playSound(null, minotaur.getX(), minotaur.getY(), minotaur.getZ(),
            SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.HOSTILE, 1.8f, 0.6f);
        sw.playSound(null, minotaur.getX(), minotaur.getY(), minotaur.getZ(),
            SoundEvents.ENTITY_RAVAGER_ATTACK, SoundCategory.HOSTILE, 1.4f, 0.7f);
        double cx = minotaur.getX() + lx * 2.8, cz = minotaur.getZ() + lz * 2.8;
        sw.spawnParticles(ParticleTypes.SWEEP_ATTACK, cx, minotaur.getY() + 1.4, cz, 4, 1.2, 0.4, 1.2, 0.02);
        sw.spawnParticles(ParticleTypes.CRIT, cx, minotaur.getY() + 1.5, cz, 30, 1.5, 0.8, 1.5, 0.18);
    }

    private void stomp() {
        if (stompHit || !(minotaur.getWorld() instanceof ServerWorld sw)) return;
        stompHit = true;
        for (var e : minotaur.getWorld().getOtherEntities(minotaur, minotaur.getBoundingBox().expand(5.0, 2.0, 5.0))) {
            if (e instanceof PlayerEntity p && !p.isDead() && minotaur.squaredDistanceTo(p) <= 28.0) {
                knockbackAndDamage(sw, p, STOMP_DAMAGE, 1.2, 0.55);
            }
        }
        sw.playSound(null, minotaur.getX(), minotaur.getY(), minotaur.getZ(),
            SoundEvents.ENTITY_IRON_GOLEM_ATTACK, SoundCategory.HOSTILE, 2.0f, 0.55f);
        sw.playSound(null, minotaur.getX(), minotaur.getY(), minotaur.getZ(),
            SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.HOSTILE, 1.2f, 0.6f);
        sw.spawnParticles(ParticleTypes.CLOUD, minotaur.getX(), minotaur.getY() + 0.2, minotaur.getZ(),
            55, 3.4, 0.15, 3.4, 0.04);
        sw.spawnParticles(ParticleTypes.POOF, minotaur.getX(), minotaur.getY() + 0.3, minotaur.getZ(),
            18, 2.4, 0.2, 2.4, 0.02);
    }

    private void bellow() {
        if (!(minotaur.getWorld() instanceof ServerWorld sw)) return;
        minotaur.setEnraged(true);
        for (var e : minotaur.getWorld().getOtherEntities(minotaur, minotaur.getBoundingBox().expand(9.0, 3.0, 9.0))) {
            if (e instanceof PlayerEntity p && !p.isDead() && minotaur.squaredDistanceTo(p) <= 81.0) {
                knockbackAndDamage(sw, p, BELLOW_DAMAGE, 1.7, 0.45);
            }
        }
        sw.playSound(null, minotaur.getX(), minotaur.getY(), minotaur.getZ(),
            SoundEvents.ENTITY_RAVAGER_ROAR, SoundCategory.HOSTILE, 2.0f, 0.75f);
        sw.spawnParticles(ParticleTypes.ANGRY_VILLAGER, minotaur.getX(), minotaur.getY() + 2.4, minotaur.getZ(),
            24, 1.4, 1.2, 1.4, 0.05);
    }

    private void endAttack() {
        minotaur.setVelocity(0, minotaur.getVelocity().y, 0);
        step++;
        if (combo != null && step < combo.length) {
            // Garde l'état d'attaque courant (sans timer) pour que le contrôleur
            // conserve la dernière pose armée pendant la courte pause du combo.
            minotaur.setAnimTimerInternal(0);
            betweenTimer = 8;
        } else {
            combo = null;
            step = 0;
            betweenTimer = 0;
            int delay = Math.max(2, minotaur.postAttackDelayInternal() - MinotaurAttack.DRAW.durationTicks());
            minotaur.setNextAttackTimeInternal(minotaur.age + delay);
            attackTarget = null;
            if (weaponInHand) {
                minotaur.setAttackState(MinotaurAttack.SHEATH.code());
                minotaur.setAnimTimerInternal(1);
                minotaur.getNavigation().stop();
            } else {
                minotaur.setAttackState(0);
                minotaur.setAnimTimerInternal(0);
            }
        }
    }

    private void knockbackAndDamage(ServerWorld sw, PlayerEntity player, float damage, double strength, double vertical) {
        double kx = player.getX() - minotaur.getX();
        double kz = player.getZ() - minotaur.getZ();
        if (kx * kx + kz * kz > 0.01) {
            double len = Math.sqrt(kx * kx + kz * kz);
            player.setVelocity(player.getVelocity().add(kx / len * strength, vertical, kz / len * strength));
            player.velocityModified = true;
        }
        player.damage(sw, minotaur.getDamageSources().mobAttack(minotaur), damage);
    }

    private LivingEntity currentThreat() {
        if (attackTarget != null && attackTarget.isAlive()) return attackTarget;
        var p = minotaur.getWorld().getClosestPlayer(minotaur, 22.0);
        if (p != null && p.isAlive() && !p.isSpectator()) return p;
        return null;
    }
}
