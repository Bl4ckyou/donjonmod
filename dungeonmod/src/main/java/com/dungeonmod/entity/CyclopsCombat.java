package com.dungeonmod.entity;

import com.dungeonmod.entity.boss.BossPhase;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;

/**
 * État et logique de combat du Cyclope (combos, charge, œil caché, projectiles,
 * effets de zone). Extrait d'{@link OgreEntity} pour garder l'entité lisible.
 */
final class CyclopsCombat {

    private static final CyclopsAttack[] COMBO_TC = {CyclopsAttack.LANCER, CyclopsAttack.CHARGE, CyclopsAttack.CLAP};
    private static final CyclopsAttack[] COMBO_TH = {CyclopsAttack.LANCER, CyclopsAttack.CHARGE, CyclopsAttack.HEADBUTT};
    private static final CyclopsAttack[] COMBO_CH = {CyclopsAttack.CHARGE, CyclopsAttack.HEADBUTT};

    /** Dégâts du Cyclope : plage 1,5 à 3,5 cœurs (3 à 7 PV). */
    static final float CLAP_DAMAGE = 3.0f;      // 1,5 cœur
    static final float CHARGE_DAMAGE = 5.0f;    // 2,5 cœurs
    static final float HEADBUTT_DAMAGE = 7.0f;  // 3,5 cœurs
    static final float STONE_DAMAGE = 7.0f;     // 3,5 cœurs

    /** Échelle de lenteur du Cyclope (1,25× plus lent : timings en ticks multipliés d'autant). */
    private static final double SLOW = OgreEntity.SPEED_SCALE;
    private static final long COOLDOWN_HIDDEN_EYE = S(200);

    /** Convertit une durée en ticks « de base » vers les ticks réels du Cyclope ralenti. */
    static int S(int baseTicks) {
        return (int) Math.round(baseTicks * SLOW);
    }

    private final OgreEntity ogre;

    /** Dernier déclenchement de l'œil caché (âge de l'entité) ; -cooldown pour autoriser dès le début. */
    private long lastHiddenEyeTime = -COOLDOWN_HIDDEN_EYE;
    private boolean stoneThrown = false;
    private CyclopsAttack[] currentCombo = null;
    private int comboStep = 0;
    private int comboTimer = 0;
    private float chargeYaw = 0f;
    private boolean chargeHitApplied = false;
    private LivingEntity attackTarget = null;
    private boolean eyeHitBoosted = false;

    CyclopsCombat(OgreEntity ogre) {
        this.ogre = ogre;
    }

    boolean isBusy() {
        return ogre.getAttackState() != 0 || comboTimer > 0 || currentCombo != null;
    }

    void reset() {
        currentCombo = null;
        comboStep = 0;
        comboTimer = 0;
        attackTarget = null;
        stoneThrown = false;
        chargeHitApplied = false;
        ogre.setAttackState(0);
        ogre.setAnimTimer(0);
    }

    // ===================== API pour OgreEntity / AI =====================

    /** @return true si l'IA peut démarrer une nouvelle attaque (pas de combo/attaque en cours). */
    boolean canStartAttack() {
        if (ogre.getAttackState() != 0) return false;
        if (comboTimer > 0 || currentCombo != null) return false;
        if (ogre.throwTestMode) return false;
        return ogre.age >= ogre.getNextAttackTime();
    }

    void startAttack(LivingEntity target) {
        attackTarget = target;
        startCombo(selectCombo(ogre.squaredDistanceTo(target)));
    }

    CyclopsAttack[] pickCombo(LivingEntity target, double distSq) {
        return selectCombo(distSq);
    }

    private CyclopsAttack[] selectCombo(double distSq) {
        if (distSq > 25.0 && distSq <= 144.0) {
            return ogre.getRandom().nextBoolean() ? COMBO_TC : COMBO_TH;
        }
        if (distSq > 9.0 && distSq <= 25.0) {
            return COMBO_CH;
        }
        return ogre.getRandom().nextBoolean() ? COMBO_TC : COMBO_TH;
    }

    private void startCombo(CyclopsAttack[] combo) {
        currentCombo = combo;
        comboStep = 0;
        comboTimer = 0;
        startComboStep();
    }

    private void startComboStep() {
        if (currentCombo == null || comboStep >= currentCombo.length) return;
        ogre.setAttackState(currentCombo[comboStep].code());
        ogre.setAnimTimer(1);
        ogre.getNavigation().stop();
    }

    /** Multiplicateur de dégâts consommé au prochain coup (œil touché = ×4). */
    float consumeDamageMultiplier() {
        if (eyeHitBoosted) {
            eyeHitBoosted = false;
            return 4.0f;
        }
        return 1.0f;
    }

    /** Touché à l'œil : interrompt l'attaque en cours sauf fenêtre d'armure, déclenche l'œil caché. */
    void onEyeHit(boolean boosted) {
        if (ogre.getWorld().isClient()) return;
        if (ogre.getPhase() != BossPhase.COMBAT) return;
        long now = ogre.age;
        if (now - lastHiddenEyeTime < COOLDOWN_HIDDEN_EYE) return;
        int attack = ogre.getAttackState();
        int timer = ogre.getAnimTimer();
        if (attack == 2 && timer >= S(17)) return;
        if (attack == 3 && timer >= S(15)) return;
        if (attack == 1 && timer >= S(22)) return;
        if (attack == 5 && timer >= S(10)) return;
        // Le bonus ×4 ne s'applique que si la posture œil caché démarre réellement
        // (pas si le coup tombe dans une fenêtre d'armure).
        if (boosted) eyeHitBoosted = true;
        if (attack != 0) { ogre.setAttackState(0); ogre.setAnimTimer(0); }
        lastHiddenEyeTime = now;
        ogre.setAttackState(4);
        ogre.setAnimTimer(1);
        ogre.getNavigation().stop();
    }

    // ===================== Tick de combat =====================

    void tick() {
        // Combo timer between steps
        if (ogre.getAnimTimer() == 0 && comboTimer > 0) {
            comboTimer--;
            if (comboTimer == 0) startComboStep();
        }

        // Test mode
        if (ogre.throwTestMode) {
            ogre.getNavigation().stop();
            if (ogre.getAttackState() == 0) {
                ogre.setAttackState(1);
                ogre.setAnimTimer(1);
                attackTarget = ogre.getWorld().getClosestPlayer(ogre, 18.0);
            }
        }

        if (ogre.getAnimTimer() == 0 && comboTimer > 0) {
            LivingEntity threat = currentThreat();
            if (threat != null) {
                ogre.getNavigation().stop();
                ogre.faceTowards(threat.getX(), threat.getZ(), 18.0f);
            }
        }

        int timer = ogre.getAnimTimer();
        if (timer <= 0) return;
        ogre.setAnimTimer(timer + 1);
        timer = timer + 1;
        ogre.getNavigation().stop();
        int attack = ogre.getAttackState();
        LivingEntity threat = currentThreat();

        // Suit la cible pendant l'anticipation, puis verrouille l'orientation au moment
        // de l'impact/lancer pour que le boss ne pivote plus pendant sa récupération.
        boolean canTurn = switch (attack) {
            case 1 -> timer <= S(18); // lancer : verrouille au lâcher
            case 2 -> timer <= S(20); // clap : verrouille avant l'impact
            case 3 -> timer <= S(18); // coup de tête : verrouille avant l'impact au sol
            case 4 -> timer <= S(32); // œil caché : suit pendant la garde
            case 5 -> timer < S(10);  // charge : visée pendant la préparation
            default -> false;
        };
        if (attack == 5 && timer == S(10)) {
            // Fige la direction de charge vers la cible au dernier moment,
            // avant de verrouiller le yaw sur chargeYaw.
            chargeYaw = threat != null ? ogre.yawTowards(threat.getX(), threat.getZ()) : ogre.getYaw();
            chargeHitApplied = false;
        }
        if (canTurn && threat != null) {
            ogre.faceTowards(threat.getX(), threat.getZ(), attack == 5 ? 24.0f : 18.0f);
        } else if (attack == 5 && timer >= S(10)) {
            ogre.setOrientation(chargeYaw);
        }
        ogre.setVelocity(0, ogre.getVelocity().y, 0);

        tickAttack(attack, timer, threat);
    }

    private void tickAttack(int attack, int timer, LivingEntity threat) {
        if (attack == 1) { // Lancer de pierre
            if (timer == S(18)) throwStone(threat);
            else if (timer >= S(30)) endAttack();
        } else if (attack == 2) { // Clap
            if (timer == S(22)) clap();
            else if (timer >= S(44)) endAttack();
        } else if (attack == 3) { // Coup de tête au sol
            if (timer == S(23)) headbutt();
            else if (timer >= S(44)) endAttack();
        } else if (attack == 4) { // Œil caché
            if (timer >= S(40)) endAttack();
        } else if (attack == 5) {
            tickCharge(timer);
        }
    }

    private void throwStone(LivingEntity target) {
        if (target == null || !target.isAlive() || stoneThrown) return;
        stoneThrown = true;
        var look = ogre.getRotationVec(1.0f);
        var spawnPos = ogre.getPos().add(look.x * 2.0, 3.0, look.z * 2.0);
        var stone = new StoneEntity.CyclopsStoneEntity(StoneEntity.CYCLOPS_STONE_TYPE, ogre.getWorld());
        stone.setPosition(spawnPos.x, spawnPos.y, spawnPos.z);
        Vec3d targetPos = target.getPos().add(0, target.getHeight() * 0.3, 0);
        double dx = targetPos.x - spawnPos.x, dy = targetPos.y - spawnPos.y, dz = targetPos.z - spawnPos.z;
        double horizDist = Math.sqrt(dx * dx + dz * dz);
        if (horizDist > 0.01) {
            double speed = Math.min(2.2, 1.2 + horizDist * 0.12);
            double time = horizDist / speed;
            double vy = dy / time + 0.5 * 0.03 * time;
            stone.setVelocity(dx / time, vy, dz / time);
        }
        stone.setOwner(ogre);
        ogre.getWorld().spawnEntity(stone);
        if (ogre.getWorld() instanceof ServerWorld sw) {
            sw.playSound(null, ogre.getX(), ogre.getY(), ogre.getZ(), SoundEvents.ENTITY_SNOWBALL_THROW,
                SoundCategory.HOSTILE, 1.3f, 0.75f);
            sw.spawnParticles(ParticleTypes.CLOUD, spawnPos.x, spawnPos.y, spawnPos.z,
                6, 0.15, 0.15, 0.15, 0.02);
        }
    }

    private void clap() {
        if (!(ogre.getWorld() instanceof ServerWorld sw)) return;
        var box = ogre.getBoundingBox().expand(3.0);
        for (var e : ogre.getWorld().getOtherEntities(ogre, box)) {
            if (e instanceof PlayerEntity p && !p.isDead()) {
                knockbackAndDamage(sw, p, CLAP_DAMAGE, 3.0, 0.3);
            }
        }
        sw.playSound(null, ogre.getX(), ogre.getY(), ogre.getZ(), SoundEvents.ENTITY_PLAYER_ATTACK_STRONG,
            SoundCategory.HOSTILE, 1.5f, 0.8f);
        sw.spawnParticles(ParticleTypes.CRIT, ogre.getX(), ogre.getY() + 1.5, ogre.getZ(),
            60, 2.5, 1.5, 2.5, 0.2);
    }

    private void tickCharge(int timer) {
        if (timer >= S(10) && timer <= S(35)) {
            float rad = chargeYaw * (float) Math.PI / 180.0f;
            // Même distance de charge (~4 blocs) mais répartie sur la durée ralentie.
            double speed = 4.0 / (25.0 * SLOW);
            ogre.setVelocity(-Math.sin(rad) * speed, ogre.getVelocity().y, Math.cos(rad) * speed);
            if (!chargeHitApplied && ogre.getWorld() instanceof ServerWorld sw) {
                var box = ogre.getBoundingBox().expand(1.5);
                for (var e : ogre.getWorld().getOtherEntities(ogre, box)) {
                    if (e instanceof PlayerEntity p && !p.isDead() && ogre.squaredDistanceTo(p) <= 16.0) {
                        chargeHitApplied = true;
                        knockbackAndDamage(sw, p, CHARGE_DAMAGE, 4.0, 0.4);
                    }
                }
            }
        } else {
            ogre.setVelocity(0, ogre.getVelocity().y, 0);
        }
        if (timer >= S(35)) endCharge();
    }

    private void endCharge() {
        resetAttackState();
        chargeHitApplied = false;
        // Stoppe net la glissade : le dernier tick de charge vient de mettre une vitesse.
        ogre.setVelocity(0, ogre.getVelocity().y, 0);
        proceedCombo();
    }

    private void endAttack() {
        resetAttackState();
        ogre.setVelocity(0, ogre.getVelocity().y, 0);
        if (currentCombo != null) {
            proceedCombo();
        } else {
            finishCombo();
        }
    }

    private void resetAttackState() {
        ogre.setAttackState(0);
        ogre.setAnimTimer(0);
        stoneThrown = false;
    }

    private void proceedCombo() {
        comboStep++;
        if (currentCombo != null && comboStep < currentCombo.length) {
            comboTimer = S(8);
        } else {
            currentCombo = null;
            comboStep = 0;
            comboTimer = 0;
            finishCombo();
        }
    }

    private void finishCombo() {
        ogre.setNextAttackTime(ogre.age + ogre.postAttackDelay());
        if (!ogre.throwTestMode) attackTarget = null;
    }

    private void headbutt() {
        if (!(ogre.getWorld() instanceof ServerWorld sw)) return;
        Vec3d look = ogre.getRotationVec(1.0f);
        double ix = ogre.getX() + look.x * 1.4, iz = ogre.getZ() + look.z * 1.4;
        var box = ogre.getBoundingBox().expand(4.8);
        for (var e : ogre.getWorld().getOtherEntities(ogre, box)) {
            if (e instanceof PlayerEntity p && !p.isDead() && ogre.squaredDistanceTo(p) <= 23.0) {
                knockbackAndDamage(sw, p, HEADBUTT_DAMAGE, 2.4, 0.65);
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 35, 0, false, true, true));
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 12, 0, false, true, true));
            }
        }
        sw.playSound(null, ix, ogre.getY() + 0.15, iz, SoundEvents.BLOCK_ANVIL_LAND,
            SoundCategory.HOSTILE, 2.0f, 0.45f);
        sw.playSound(null, ix, ogre.getY() + 0.15, iz, SoundEvents.ENTITY_GENERIC_EXPLODE,
            SoundCategory.HOSTILE, 1.5f, 0.55f);
        sw.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, ix, ogre.getY() + 0.2, iz, 1, 0.2, 0.1, 0.2, 0);
        sw.spawnParticles(ParticleTypes.CLOUD, ix, ogre.getY() + 0.25, iz, 40, 2.4, 0.2, 2.4, 0.05);
        sw.spawnParticles(ParticleTypes.POOF, ix, ogre.getY() + 0.2, iz, 30, 2.0, 0.25, 2.0, 0.04);
        sw.spawnParticles(ParticleTypes.CRIT, ix, ogre.getY() + 0.6, iz, 45, 2.8, 0.6, 2.8, 0.18);
        sw.spawnParticles(ParticleTypes.SMOKE, ix, ogre.getY() + 0.3, iz, 30, 1.8, 0.25, 1.8, 0.03);
    }

    private void knockbackAndDamage(ServerWorld sw, PlayerEntity player, float damage, double strength, double vertical) {
        double kx = player.getX() - ogre.getX();
        double kz = player.getZ() - ogre.getZ();
        if (kx * kx + kz * kz > 0.01) {
            double len = Math.sqrt(kx * kx + kz * kz);
            player.setVelocity(player.getVelocity().add(kx / len * strength, vertical, kz / len * strength));
            player.velocityModified = true;
        }
        player.damage(sw, ogre.getDamageSources().mobAttack(ogre), damage);
    }

    /** Cible vivante actuelle (cible de combo ou joueur le plus proche à portée). */
    private LivingEntity currentThreat() {
        if (attackTarget != null && attackTarget.isAlive()) return attackTarget;
        var p = ogre.getWorld().getClosestPlayer(ogre, 14.0);
        if (p != null && p.isAlive() && !p.isSpectator()) return p;
        return null;
    }
}
