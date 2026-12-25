package com.dungeonmod.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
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
 * Gobelin lanceur de pierres : gabarit fin et voûté, peau vert-bleu, capuche
 * et besace de cailloux (modèle Blockbench dédié). Il reste à distance,
 * joue l'animation de lancer puis relâche le projectile au bon moment.
 */
public class StoneThrowerGoblinEntity extends ZombieEntity implements GeoEntity {

    /** Gobelin lanceur : 4 PV, 0,5 cœur par pierre (multiplicateur d'ancre appliqué au spawn). */
    public static final double BASE_MAX_HEALTH = 4.0;
    public static final double BASE_ATTACK_DAMAGE = 1.0;

    public static final EntityType<StoneThrowerGoblinEntity> THROWER_TYPE = Registry.register(
        Registries.ENTITY_TYPE,
        Identifier.of("dungeonmod", "stone_thrower_goblin"),
        EntityType.Builder.<StoneThrowerGoblinEntity>create(StoneThrowerGoblinEntity::new, SpawnGroup.MONSTER)
            .dimensions(0.55f, 1.5f)
            .maxTrackingRange(32)
            .trackingTickInterval(2)
            .build(RegistryKey.of(Registries.ENTITY_TYPE.getKey(), Identifier.of("dungeonmod", "stone_thrower_goblin")))
    );

    private static final int THROW_ANIM_TICKS = 17;   // 0.85 s (animation Blockbench)
    private static final int THROW_RELEASE_TICKS = 10; // 0.54 s dans l'animation
    private static final int PLATFORM_RADIUS = 4;
    private static final TrackedData<Integer> THROW_ANIM =
        DataTracker.registerData(StoneThrowerGoblinEntity.class, TrackedDataHandlerRegistry.INTEGER);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private BlockPos platformPos;
    private int throwCooldown = 0;
    private int throwAnimTicks = 0;
    private boolean throwReleased = true;
    private LivingEntity throwTarget;

    /** Detection unifiee : le gobelin est-il sur sa plateforme ? */
    public boolean isOnPlatform() {
        if (platformPos == null) return false;
        double hDistSq = Math.pow(this.getX() - platformPos.getX(), 2) + Math.pow(this.getZ() - platformPos.getZ(), 2);
        return hDistSq <= 9.0 && this.getY() >= platformPos.getY() - 1.0 && this.isOnGround();
    }

    public StoneThrowerGoblinEntity(EntityType<? extends StoneThrowerGoblinEntity> entityType, World world) {
        super(entityType, world);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(THROW_ANIM, 0);
    }

    @Override
    protected void initGoals() {
        // Lancer de pierre : actif partout (sol comme plateforme), priorite max.
        // Jamais de melee : le lanceur n'attaque qu'a distance.
        this.goalSelector.add(1, new ThrowStoneGoal(this));
        // Comportement de deplacement "gobelin normal" au sol : errer,
        // uniquement quand le gobelin n'est pas sur sa plateforme.
        this.goalSelector.add(4, new GroundOnlyGoal(new net.minecraft.entity.ai.goal.WanderAroundGoal(this, 0.8)));
        this.goalSelector.add(3, new PlatformWanderGoal(this, () -> this.platformPos, 0.6, PLATFORM_RADIUS));
        this.goalSelector.add(6, new LookAtEntityGoal(this, PlayerEntity.class, 8.0f));
        this.goalSelector.add(7, new LookAroundGoal(this));
        this.targetSelector.add(1, new ActiveTargetGoal<>(this, PlayerEntity.class, true));
        this.targetSelector.add(2, new RevengeGoal(this));
    }

    /** Active le goal interne uniquement quand le gobelin est au sol (hors plateforme). */
    private class GroundOnlyGoal extends Goal {
        private final Goal delegate;

        GroundOnlyGoal(Goal delegate) {
            this.delegate = delegate;
            this.setControls(delegate.getControls());
        }

        @Override
        public boolean canStart() {
            return !StoneThrowerGoblinEntity.this.isOnPlatform() && delegate.canStart();
        }

        @Override
        public boolean shouldContinue() {
            return !StoneThrowerGoblinEntity.this.isOnPlatform() && delegate.shouldContinue();
        }

        @Override
        public void start() { delegate.start(); }

        @Override
        public void stop() { delegate.stop(); }

        @Override
        public void tick() { delegate.tick(); }
    }

    public void setPlatformPos(BlockPos pos) {
        this.platformPos = pos;
    }

    @Override
    public void setTarget(LivingEntity target) {
        if (target instanceof PlayerEntity p && com.dungeonmod.gameplay.GoblinCrown.isWornBy(p)) target = null;
        super.setTarget(target);
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        if (platformPos != null) {
            nbt.putInt("platformX", platformPos.getX());
            nbt.putInt("platformY", platformPos.getY());
            nbt.putInt("platformZ", platformPos.getZ());
        }
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("platformX")) {
            platformPos = new BlockPos(nbt.getInt("platformX"), nbt.getInt("platformY"), nbt.getInt("platformZ"));
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient()) return;

        if (getTarget() instanceof PlayerEntity p && com.dungeonmod.gameplay.GoblinCrown.isWornBy(p)) {
            setTarget(null);
        }

        if (throwAnimTicks > 0) {
            throwAnimTicks--;
            if (!throwReleased && throwAnimTicks <= THROW_ANIM_TICKS - THROW_RELEASE_TICKS) {
                releaseStone();
                throwReleased = true;
            }
            if (throwAnimTicks == 0) {
                dataTracker.set(THROW_ANIM, 0);
                throwTarget = null;
            }
        }
    }

    @Override
    public void tickMovement() {
        super.tickMovement();
        if (throwCooldown > 0) throwCooldown--;

        if (this.getTarget() != null && this.getTarget().isAlive()) {
            this.getLookControl().lookAt(this.getTarget(), 30.0f, 30.0f);
        }

        if (platformPos == null) {
            return;
        }

        boolean onPlatform = this.isOnPlatform();

        // Effet de lourdeur : tant que le gobelin est sur sa plateforme, il est
        // ralenti (difficile a pousser). S'il est au sol, il bouge normalement.
        if (onPlatform) {
            if (!this.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.SLOWNESS)) {
                this.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(
                    net.minecraft.entity.effect.StatusEffects.SLOWNESS, 60, 2, false, false));
            }
        } else if (this.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.SLOWNESS)) {
            this.removeStatusEffect(net.minecraft.entity.effect.StatusEffects.SLOWNESS);
        }

        // Détection de bord de plateforme : demi-tour (cooldown 20 ticks)
        if (onPlatform && this.age % 20 == 0 && this.getNavigation().isFollowingPath() && PlatformWanderGoal.isNearEdge(this)) {
            Vec3d back = new Vec3d(platformPos.getX() - this.getX(), 0, platformPos.getZ() - this.getZ()).normalize();
            this.setVelocity(this.getVelocity().add(back.x * 0.3, 0.1, back.z * 0.3));
            this.velocityModified = true;
        }
    }

    public boolean canThrow() {
        LivingEntity target = this.getTarget();
        return throwCooldown <= 0 && throwAnimTicks == 0 && target != null && target.isAlive()
            && this.squaredDistanceTo(target) < 400.0
            && this.canSee(target);
    }

    /** Démarre l'animation de lancer ; le projectile part à THROW_RELEASE_TICKS. */
    public void startThrow(LivingEntity target) {
        if (target == null) return;
        throwTarget = target;
        throwReleased = false;
        throwAnimTicks = THROW_ANIM_TICKS;
        throwCooldown = 45;
        dataTracker.set(THROW_ANIM, 1);
        getNavigation().stop();
        getLookControl().lookAt(target, 40.0f, 40.0f);
    }

    private void releaseStone() {
        LivingEntity target = throwTarget;
        if (target == null || !target.isAlive()) return;
        if (target instanceof PlayerEntity p && com.dungeonmod.gameplay.GoblinCrown.isWornBy(p)) return;
        Vec3d dir = target.getPos().add(0, target.getStandingEyeHeight() * 0.5, 0)
            .subtract(this.getPos().add(0, this.getStandingEyeHeight(), 0)).normalize();
        StoneEntity stone = new StoneEntity(StoneEntity.STONE_TYPE, this.getWorld());
        stone.setOwner(this);
        Vec3d look = this.getRotationVec(1.0f);
        Vec3d armPos = this.getPos().add(look.x * 0.35, this.getStandingEyeHeight() * 0.8, look.z * 0.35);
        stone.setPosition(armPos.x, armPos.y, armPos.z);
        stone.setVelocity(dir.x, dir.y + 0.1, dir.z);
        this.getWorld().spawnEntity(stone);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        final int[] prevThrow = {0};
        registrar.add(new AnimationController<>(this, "main", 2, state -> {
            if (this.isDead() || this.deathTime > 0) return PlayState.STOP;
            int throwing = dataTracker.get(THROW_ANIM);
            if (throwing != 0) {
                if (prevThrow[0] != throwing) {
                    prevThrow[0] = throwing;
                    return state.setAndContinue(RawAnimation.begin().thenPlay("throw"));
                }
                return PlayState.CONTINUE;
            }
            prevThrow[0] = 0;
            boolean moving = getVelocity().horizontalLengthSquared() > 0.0001 || state.isMoving();
            return state.setAndContinue(moving
                ? RawAnimation.begin().thenLoop("walk")
                : RawAnimation.begin().thenLoop("idle"));
        }).setAnimationSpeed(1.0f));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    static class ThrowStoneGoal extends Goal {
        private final StoneThrowerGoblinEntity goblin;

        ThrowStoneGoal(StoneThrowerGoblinEntity goblin) {
            this.goblin = goblin;
        }

        @Override
        public boolean canStart() {
            return goblin.canThrow();
        }

        @Override
        public void start() {
            goblin.startThrow(goblin.getTarget());
        }

        @Override
        public boolean shouldContinue() {
            return false;
        }
    }
}
