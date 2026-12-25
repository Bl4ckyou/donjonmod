package com.dungeonmod.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.WanderAroundGoal;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Miniboss gobelin de base : le <b>Grand Gobelin</b> qui garde les salles M5
 * (P1 et P2). Le Roi Gobelin du Trône gobelin étend cette classe avec des
 * statistiques et une envergure supérieures.
 *
 * Les deux partagent le même kit lisible : SMASH (frapper horizontal),
 * SLAM (écrasement au sol en zone), STOMP (coup de pied avec recul) et ROAR
 * (rugissement d'entrée). Pas de cinématique : uniquement des animations
 * Blockbench et des effets monde.
 */
public class GoblinMinibossEntity extends PathAwareEntity implements GeoEntity {

    /** Grand Gobelin : miniboss des salles M5 (50 PV, attaques entre 1,5 et 2,5 cœurs). */
    public static final double GRAND_GOBELIN_MAX_HEALTH = 50.0;
    public static final float GRAND_SMASH_DAMAGE = 3.0f; // 1,5 cœur
    public static final float GRAND_SLAM_DAMAGE = 5.0f;  // 2,5 cœurs
    public static final float GRAND_STOMP_DAMAGE = 4.0f; // 2 cœurs

    public static final EntityType<GoblinMinibossEntity> TYPE = Registry.register(
        Registries.ENTITY_TYPE, Identifier.of("dungeonmod", "miniboss_goblin"),
        EntityType.Builder.<GoblinMinibossEntity>create(GoblinMinibossEntity::new, SpawnGroup.MONSTER)
            .dimensions(1.5f, 3.0f).maxTrackingRange(12).trackingTickInterval(1)
            .build(RegistryKey.of(Registries.ENTITY_TYPE.getKey(), Identifier.of("dungeonmod", "miniboss_goblin")))
    );

    protected static final TrackedData<Integer> ATTACK_TYPE =
        DataTracker.registerData(GoblinMinibossEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Boolean> DYING =
        DataTracker.registerData(GoblinMinibossEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

    private static final double CHASE_MAX_FROM_ROOM = 15.0;
    private static final double ROOM_RETURN_DIST = 4.0;
    private static final double BOSS_BAR_SHOW_DIST = 10.0;
    private static final double BOSS_BAR_HIDE_DIST = 13.0;
    private static final double IDLE_FOLLOW_RANGE = 3.0;
    private static final double CHASE_FOLLOW_RANGE = 14.0;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    protected ServerBossBar bossBar;
    protected int attackCooldown = 0;
    protected long attackStartAge = -1;
    protected boolean damageApplied = false;
    protected LivingEntity attackTarget;
    protected boolean introRoarPlayed = false;
    protected boolean roarKnockback = false;
    protected boolean enraged = false;
    protected BlockPos roomAnchor = null;
    protected boolean bossBarTriggered = false;
    protected boolean bossBarVisible = false;
    protected int lastAttackCode = 0;
    protected boolean summonedAdd = false;

    public GoblinMinibossEntity(EntityType<? extends PathAwareEntity> type, World world) {
        super(type, world);
    }

    // ---------- Apparence / statistiques (surchargées par le Roi Gobelin) ----------

    protected Text getBossBarName() { return Text.literal("§cGrand Gobelin"); }

    protected float smashDamage() { return GRAND_SMASH_DAMAGE; }
    protected float slamDamage() { return GRAND_SLAM_DAMAGE; }
    protected float stompDamage() { return GRAND_STOMP_DAMAGE; }

    protected double smashRange() { return 4.0; }
    protected double slamRadius() { return 4.2; }
    protected double stompRadius() { return 3.2; }
    protected double attackReachSq() { return 10.5; }

    protected int smashCooldown() { return 24; }
    protected int slamCooldown() { return 40; }
    protected int stompCooldown() { return 22; }

    protected boolean canEnrage() { return false; }
    protected boolean isEnraged() { return enraged; }
    protected void setEnraged(boolean value) { enraged = value; }
    protected double chaseSpeed() { return isEnraged() ? 1.25 : 1.0; }

    /** Autorise l'IA d'attaque (le Roi est inactif sur son trône et pendant l'intro/mort). */
    protected boolean canFight() { return true; }
    protected boolean useAutoIntroRoar() { return !summonedAdd; }
    protected boolean useAnchorReturn() { return !summonedAdd; }
    protected double chaseMaxFromAnchor() { return CHASE_MAX_FROM_ROOM; }
    protected boolean isPacifiedByCrown(PlayerEntity p) {
        return com.dungeonmod.gameplay.GoblinCrown.isWornBy(p);
    }
    protected RawAnimation idleAnimation() { return GoblinBruteAttack.IDLE.raw(); }
    protected RawAnimation walkAnimation() { return GoblinBruteAttack.WALK.raw(); }

    /** Marque le Grand Gobelin comme sbire invoqué par le Roi (pas de bossbar). */
    public void setSummonedAdd(boolean value) {
        summonedAdd = value;
        if (value && bossBar != null) {
            bossBar.setVisible(false);
            bossBar.clearPlayers();
        }
    }

    @Override
    public void setTarget(LivingEntity target) {
        if (target instanceof PlayerEntity p && isPacifiedByCrown(p)) target = null;
        super.setTarget(target);
    }

    // ---------- Cycle de vie ----------

    public void setRoomAnchor(double x, double y, double z) {
        roomAnchor = new BlockPos((int) x, (int) y, (int) z);
    }

    @Override
    public void onStartedTrackingBy(ServerPlayerEntity player) {
        super.onStartedTrackingBy(player);
        if (summonedAdd) return;
        if (bossBar == null) {
            bossBar = new ServerBossBar(getBossBarName(), BossBar.Color.RED, BossBar.Style.PROGRESS);
            bossBar.setDarkenSky(false);
            bossBar.setThickenFog(false);
            bossBar.setVisible(false);
        }
        bossBar.addPlayer(player);
    }

    @Override
    public void onStoppedTrackingBy(ServerPlayerEntity player) {
        super.onStoppedTrackingBy(player);
        if (bossBar != null) bossBar.removePlayer(player);
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (bossBar != null) bossBar.clearPlayers();
        super.remove(reason);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(ATTACK_TYPE, 0);
        builder.add(DYING, false);
    }

    @Override
    public void onDeath(DamageSource source) {
        if (!getWorld().isClient) dataTracker.set(DYING, true);
        super.onDeath(source);
    }

    protected void updateBossBar() {
        if (summonedAdd || bossBar == null) return;
        bossBar.setPercent(getMaxHealth() > 0 ? getHealth() / getMaxHealth() : 0f);
        if (roomAnchor != null) {
            double ax = roomAnchor.getX() + 0.5;
            double az = roomAnchor.getZ() + 0.5;
            for (var p : getWorld().getPlayers()) {
                if (p instanceof ServerPlayerEntity sp
                        && Math.abs(sp.getX() - ax) <= 5.0 && Math.abs(sp.getZ() - az) <= 5.0) {
                    bossBarTriggered = true;
                    break;
                }
            }
        }
        if (bossBarTriggered) {
            double closest = Double.MAX_VALUE;
            for (var p : getWorld().getPlayers()) {
                if (p instanceof ServerPlayerEntity sp) {
                    closest = Math.min(closest, sp.squaredDistanceTo(this));
                }
            }
            if (closest <= BOSS_BAR_SHOW_DIST * BOSS_BAR_SHOW_DIST) {
                bossBarVisible = true;
            } else if (closest >= BOSS_BAR_HIDE_DIST * BOSS_BAR_HIDE_DIST) {
                bossBarVisible = false;
            }
        }
        bossBar.setVisible(bossBarVisible);
        bossBar.setStyle(enraged ? BossBar.Style.NOTCHED_10 : BossBar.Style.PROGRESS);
        bossBar.setColor(enraged ? BossBar.Color.PURPLE : BossBar.Color.RED);
    }

    @Override
    protected void initGoals() {
        goalSelector.add(1, new BruteAttackGoal());
        goalSelector.add(2, new WanderAroundGoal(this, 0.6));
        goalSelector.add(3, new LookAtEntityGoal(this, PlayerEntity.class, 10.0f));
        goalSelector.add(4, new LookAroundGoal(this));
        targetSelector.add(1, new ActiveTargetGoal<>(this, PlayerEntity.class, true));
        targetSelector.add(2, new RevengeGoal(this));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        final int[] prevAttack = {0};
        final boolean[] prevDead = {false};
        registrar.add(new AnimationController<>(this, "main", 2, state -> {
            if (dataTracker.get(DYING) || this.isDead() || this.deathTime > 0) {
                if (!prevDead[0]) {
                    prevDead[0] = true;
                    return state.setAndContinue(RawAnimation.begin().thenPlayAndHold(GoblinBruteAttack.DEATH.anim()));
                }
                return PlayState.CONTINUE;
            }
            prevDead[0] = false;
            int atk = dataTracker.get(ATTACK_TYPE);
            if (atk != 0) {
                if (prevAttack[0] != atk) {
                    prevAttack[0] = atk;
                    GoblinBruteAttack a = GoblinBruteAttack.fromCode(atk);
                    return state.setAndContinue(a == null ? GoblinBruteAttack.IDLE.raw() : a.raw());
                }
                return PlayState.CONTINUE;
            }
            prevAttack[0] = 0;
            boolean moving = getVelocity().horizontalLengthSquared() > 0.0001 || state.isMoving();
            return state.setAndContinue(moving ? walkAnimation() : idleAnimation());
        }).setAnimationSpeed(1.0f));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    public int getAttackType() { return dataTracker.get(ATTACK_TYPE); }

    protected void startAttack(GoblinBruteAttack type, LivingEntity target) {
        dataTracker.set(ATTACK_TYPE, type.code());
        attackStartAge = age;
        attackTarget = target;
        damageApplied = false;
        lastAttackCode = type.code();
        getNavigation().stop();
        if (target != null) faceTowards(target.getX(), target.getZ(), 20f);
        if (type == GoblinBruteAttack.ROAR) {
            // Le rugissement d'entrée est purement visuel ; celui de fureur repousse.
        }
    }

    protected void startRoar(boolean knockback, boolean enragedRoar) {
        roarKnockback = knockback;
        if (enragedRoar) enraged = true;
        startAttack(GoblinBruteAttack.ROAR, attackTarget);
    }

    protected void clearAttack() {
        dataTracker.set(ATTACK_TYPE, 0);
        attackStartAge = -1;
        attackTarget = null;
        damageApplied = false;
    }

    protected void setDyingFlag(boolean value) {
        if (!getWorld().isClient) dataTracker.set(DYING, value);
    }

    protected void triggerEnrage() {
        setEnraged(true);
        startRoar(true, true);
        playSound(SoundEvents.ENTITY_RAVAGER_ROAR, 1.6f, 0.65f);
    }

    protected void faceTowards(double tx, double tz, float maxStepDeg) {
        double dx = tx - getX(), dz = tz - getZ();
        if (dx * dx + dz * dz < 0.0001) return;
        float targetYaw = MathHelper.wrapDegrees((float) (Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0f);
        float next = getYaw() + MathHelper.clamp(MathHelper.wrapDegrees(targetYaw - getYaw()), -maxStepDeg, maxStepDeg);
        setYaw(next);
        setBodyYaw(next);
        setHeadYaw(next);
    }

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient()) return;

        if (attackCooldown > 0) attackCooldown--;

        if (getTarget() instanceof PlayerEntity crownTarget && isPacifiedByCrown(crownTarget)) {
            setTarget(null);
        }

        if (roomAnchor != null) {
            updateBossBar();
            double anchorX = roomAnchor.getX() + 0.5;
            double anchorY = roomAnchor.getY() + 1.0;
            double anchorZ = roomAnchor.getZ() + 0.5;
            LivingEntity target = getTarget();
            double maxFromRoom = chaseMaxFromAnchor();
            if (target != null
                    && target.squaredDistanceTo(anchorX, anchorY, anchorZ) > maxFromRoom * maxFromRoom) {
                setTarget(null);
            }
            if (useAnchorReturn()) {
                var followAttr = getAttributeInstance(EntityAttributes.FOLLOW_RANGE);
                if (getTarget() != null) {
                    if (followAttr != null) followAttr.setBaseValue(CHASE_FOLLOW_RANGE);
                } else {
                    if (followAttr != null) followAttr.setBaseValue(IDLE_FOLLOW_RANGE);
                    if (squaredDistanceTo(anchorX, anchorY, anchorZ) > ROOM_RETURN_DIST * ROOM_RETURN_DIST) {
                        getNavigation().startMovingTo(anchorX, anchorY, anchorZ, 1.0);
                    }
                }
            }
        }

        // Rugissement d'accueil : se déclenche à l'approche d'un joueur, sans cinématique.
        if (useAutoIntroRoar() && !introRoarPlayed && getAttackType() == 0 && bossBarTriggered) {
            introRoarPlayed = true;
            startRoar(false, false);
            playSound(SoundEvents.ENTITY_RAVAGER_ROAR, 1.2f, 0.8f);
        }

        // Fureur à 50 % (le Roi y appelle sa deuxième vague de serviteurs).
        if (canFight() && canEnrage() && !enraged && getAttackType() == 0
                && getHealth() <= getMaxHealth() * 0.5f) {
            triggerEnrage();
        }

        int atkCode = getAttackType();
        if (atkCode != 0 && attackStartAge >= 0) {
            int elapsed = (int) (age - attackStartAge);
            GoblinBruteAttack atk = GoblinBruteAttack.fromCode(atkCode);
            if (atk != null) {
                if (!damageApplied && elapsed < atk.impactTick() && attackTarget != null && attackTarget.isAlive()) {
                    faceTowards(attackTarget.getX(), attackTarget.getZ(), 4f);
                }
                if (!damageApplied && elapsed >= atk.impactTick()) {
                    applyImpact(atk);
                    damageApplied = true;
                    attackCooldown = cooldownFor(atk);
                }
                if (elapsed >= atk.durationTicks()) {
                    dataTracker.set(ATTACK_TYPE, 0);
                    attackStartAge = -1;
                    attackTarget = null;
                }
            }
        }
    }

    private int cooldownFor(GoblinBruteAttack atk) {
        int base = switch (atk) {
            case SMASH -> smashCooldown();
            case SLAM -> slamCooldown();
            case STOMP -> stompCooldown();
            case ROAR -> 24;
            default -> 20;
        };
        if (enraged) base = Math.max(8, (int) Math.round(base * 0.65));
        return base + random.nextInt(8);
    }

    protected void applyImpact(GoblinBruteAttack atk) {
        if (!(getWorld() instanceof ServerWorld sw)) return;
        Vec3d look = getRotationVec(1.0f);
        Vec3d flatLook = new Vec3d(look.x, 0, look.z);
        if (flatLook.lengthSquared() < 1e-4) flatLook = new Vec3d(0, 0, 1);
        else flatLook = flatLook.normalize();
        Vec3d self = getPos();
        switch (atk) {
            case SMASH -> {
                hitPlayersInArc(sw, self, flatLook, smashRange(), 85.0, smashDamage(), 0.65, true);
                sw.playSound(null, self.x, self.y + 1.5, self.z,
                    SoundEvents.ENTITY_IRON_GOLEM_ATTACK, SoundCategory.HOSTILE, 1.4f, 0.8f);
                Vec3d hitPoint = self.add(flatLook.x * 2.4, getHeight() * 0.55, flatLook.z * 2.4);
                sw.spawnParticles(ParticleTypes.SWEEP_ATTACK, hitPoint.x, hitPoint.y, hitPoint.z,
                    5, 0.9, 0.4, 0.9, 0.0);
                sw.spawnParticles(ParticleTypes.CRIT, hitPoint.x, hitPoint.y, hitPoint.z,
                    12, 1.0, 0.5, 1.0, 0.12);
            }
            case SLAM -> {
                Vec3d center = self.add(flatLook.x * 1.4, 0, flatLook.z * 1.4);
                hitPlayersInRadius(sw, center, slamRadius(), slamDamage(), 0.9, true, true);
                sw.playSound(null, center.x, center.y + 0.4, center.z,
                    SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.HOSTILE, 1.5f, 0.6f);
                sw.playSound(null, center.x, center.y + 0.4, center.z,
                    SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.HOSTILE, 1.2f, 0.5f);
                sw.spawnParticles(ParticleTypes.CLOUD, center.x, center.y + 0.2, center.z,
                    38, slamRadius() * 0.75, 0.18, slamRadius() * 0.75, 0.06);
                sw.spawnParticles(ParticleTypes.POOF, center.x, center.y + 0.25, center.z,
                    18, slamRadius() * 0.55, 0.2, slamRadius() * 0.55, 0.04);
            }
            case STOMP -> {
                hitPlayersInRadius(sw, self, stompRadius(), stompDamage(), 1.05, false, false);
                sw.playSound(null, self.x, self.y + 0.3, self.z,
                    SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.HOSTILE, 1.1f, 1.1f);
                sw.playSound(null, self.x, self.y + 0.2, self.z,
                    SoundEvents.ENTITY_IRON_GOLEM_STEP, SoundCategory.HOSTILE, 1.5f, 1.2f);
                sw.spawnParticles(ParticleTypes.CLOUD, self.x, self.y + 0.15, self.z,
                    22, stompRadius() * 0.65, 0.12, stompRadius() * 0.65, 0.04);
            }
            case ROAR -> {
                sw.playSound(null, self.x, self.y + getHeight() * 0.7, self.z,
                    SoundEvents.ENTITY_RAVAGER_ROAR, SoundCategory.HOSTILE, 1.4f, 0.8f);
                if (roarKnockback) {
                    for (ServerPlayerEntity p : sw.getPlayers()) {
                        if (p.isSpectator() || !p.isAlive()) continue;
                        double d2 = p.squaredDistanceTo(self);
                        if (d2 > 36.0) continue;
                        Vec3d push = p.getPos().subtract(self).normalize();
                        p.setVelocity(p.getVelocity().x * 0.35 + push.x * 0.85,
                            0.32 + p.getVelocity().y * 0.2, p.getVelocity().z * 0.35 + push.z * 0.85);
                        p.velocityModified = true;
                    }
                    sw.spawnParticles(ParticleTypes.EXPLOSION, self.x, self.y + getHeight() * 0.5, self.z,
                        6, 1.8, 1.2, 1.8, 0.0);
                    sw.spawnParticles(ParticleTypes.CLOUD, self.x, self.y + 0.4, self.z,
                        26, 2.6, 0.3, 2.6, 0.06);
                }
            }
            default -> { }
        }
    }

    private void hitPlayersInArc(ServerWorld sw, Vec3d origin, Vec3d forward, double range,
                                 double halfAngleDeg, float damage, double knockback, boolean fromSelf) {
        double cosLimit = Math.cos(Math.toRadians(halfAngleDeg));
        for (ServerPlayerEntity p : sw.getPlayers()) {
            if (p.isSpectator() || !p.isAlive()) continue;
            Vec3d to = p.getPos().subtract(origin);
            double dist = to.length();
            if (dist > range + 0.6) continue;
            Vec3d flat = new Vec3d(to.x, 0, to.z);
            if (flat.lengthSquared() > 1e-4) {
                if (flat.normalize().dotProduct(forward) < cosLimit) continue;
            }
            applyHit(p, origin, damage, knockback, fromSelf);
        }
    }

    private void hitPlayersInRadius(ServerWorld sw, Vec3d center, double radius, float damage,
                                    double knockback, boolean slow, boolean fromCenter) {
        for (ServerPlayerEntity p : sw.getPlayers()) {
            if (p.isSpectator() || !p.isAlive()) continue;
            double d2 = p.getPos().squaredDistanceTo(center.x, p.getY(), center.z);
            if (d2 > radius * radius) continue;
            applyHit(p, center, damage, knockback, fromCenter);
            if (slow) {
                p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(
                    net.minecraft.entity.effect.StatusEffects.SLOWNESS, 70, 0, false, true));
            }
        }
    }

    private void applyHit(ServerPlayerEntity p, Vec3d origin, float damage, double knockback, boolean fromOrigin) {
        p.damage((ServerWorld) getWorld(), getDamageSources().mobAttack(this), damage);
        Vec3d dir = fromOrigin ? p.getPos().subtract(origin) : p.getPos().subtract(getPos());
        dir = new Vec3d(dir.x, 0, dir.z);
        if (dir.lengthSquared() < 1e-4) dir = new Vec3d(0, 0, 1);
        dir = dir.normalize();
        p.setVelocity(p.getVelocity().x * 0.25 + dir.x * knockback,
            Math.max(0.22, p.getVelocity().y * 0.4 + 0.18),
            p.getVelocity().z * 0.25 + dir.z * knockback);
        p.velocityModified = true;
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        if (roomAnchor != null) {
            nbt.putInt("RoomAnchorX", roomAnchor.getX());
            nbt.putInt("RoomAnchorY", roomAnchor.getY());
            nbt.putInt("RoomAnchorZ", roomAnchor.getZ());
        }
        nbt.putBoolean("IntroRoarPlayed", introRoarPlayed);
        nbt.putBoolean("Enraged", enraged);
        nbt.putBoolean("SummonedAdd", summonedAdd);
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("RoomAnchorX")) {
            roomAnchor = new BlockPos(nbt.getInt("RoomAnchorX"), nbt.getInt("RoomAnchorY"), nbt.getInt("RoomAnchorZ"));
        }
        if (nbt.contains("IntroRoarPlayed")) introRoarPlayed = nbt.getBoolean("IntroRoarPlayed");
        if (nbt.contains("Enraged")) enraged = nbt.getBoolean("Enraged");
        if (nbt.contains("SummonedAdd")) summonedAdd = nbt.getBoolean("SummonedAdd");
    }

    private class BruteAttackGoal extends Goal {
        BruteAttackGoal() {
            setControls(java.util.EnumSet.of(Goal.Control.MOVE, Goal.Control.LOOK));
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }

        @Override
        public boolean canStart() {
            if (!canFight()) return false;
            LivingEntity target = getTarget();
            return target != null && target.isAlive();
        }

        @Override
        public boolean shouldContinue() {
            if (!canFight()) return false;
            LivingEntity target = getTarget();
            return target != null && target.isAlive();
        }

        @Override
        public void tick() {
            if (!canFight()) { getNavigation().stop(); return; }
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive()) { getNavigation().stop(); return; }
            if (getAttackType() != 0) return;

            double distSq = squaredDistanceTo(target);
            if (distSq > attackReachSq()) {
                getNavigation().startMovingTo(target, chaseSpeed());
                return;
            }
            getNavigation().stop();
            if (attackCooldown > 0) return;

            GoblinBruteAttack choice = chooseAttack(distSq);
            startAttack(choice, target);
        }

        private GoblinBruteAttack chooseAttack(double distSq) {
            boolean enr = enraged;
            int r = random.nextInt(100);
            GoblinBruteAttack atk;
            if (distSq <= 4.0) {
                if (r < (enr ? 32 : 38)) atk = GoblinBruteAttack.STOMP;
                else if (r < (enr ? 72 : 76)) atk = GoblinBruteAttack.SMASH;
                else atk = GoblinBruteAttack.SLAM;
            } else {
                if (r < (enr ? 42 : 50)) atk = GoblinBruteAttack.SMASH;
                else if (r < (enr ? 80 : 82)) atk = GoblinBruteAttack.SLAM;
                else atk = GoblinBruteAttack.STOMP;
            }
            // Évite deux fois la même attaque d'affilée pour un rythme lisible.
            if (atk.code() == lastAttackCode) {
                atk = atk == GoblinBruteAttack.SMASH ? GoblinBruteAttack.SLAM
                    : atk == GoblinBruteAttack.SLAM ? GoblinBruteAttack.STOMP
                    : GoblinBruteAttack.SMASH;
            }
            return atk;
        }
    }

    public static void registerAttributes() {
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(TYPE,
            PathAwareEntity.createMobAttributes()
                .add(EntityAttributes.MAX_HEALTH, GRAND_GOBELIN_MAX_HEALTH)
                .add(EntityAttributes.ATTACK_DAMAGE, 2.0)
                .add(EntityAttributes.FOLLOW_RANGE, 14.0)
                .add(EntityAttributes.MOVEMENT_SPEED, 0.25)
                .add(EntityAttributes.KNOCKBACK_RESISTANCE, 0.55));
    }
}
