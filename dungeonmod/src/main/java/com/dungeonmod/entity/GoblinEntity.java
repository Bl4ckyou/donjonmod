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
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Gobelin de base (mêlée au corps à corps) : petit gabarit vert mousse avec
 * dague rouillée. Remplace l'ancien zombie custom à skin goblin ; les Raids de
 * gobelins, le respawn d'ancre et le butin restent inchangés (GoblinSkins et
 * DungeonMod.customZombies continuent de suivre l'UUID).
 */
public class GoblinEntity extends ZombieEntity implements GeoEntity {

    /** Gobelin de base : 5 PV, 0,5 cœur par coup (multiplicateur d'ancre appliqué au spawn). */
    public static final double BASE_MAX_HEALTH = 5.0;
    public static final double BASE_ATTACK_DAMAGE = 1.0;

    public static final EntityType<GoblinEntity> TYPE = Registry.register(
        Registries.ENTITY_TYPE, Identifier.of("dungeonmod", "goblin"),
        EntityType.Builder.<GoblinEntity>create(GoblinEntity::new, SpawnGroup.MONSTER)
            .dimensions(0.55f, 1.5f).maxTrackingRange(32).trackingTickInterval(2)
            .build(RegistryKey.of(Registries.ENTITY_TYPE.getKey(), Identifier.of("dungeonmod", "goblin")))
    );

    private static final int ATTACK_ANIM_TICKS = 13;
    private static final TrackedData<Integer> ATTACK_ANIM =
        DataTracker.registerData(GoblinEntity.class, TrackedDataHandlerRegistry.INTEGER);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int attackAnimTicks = 0;
    private LivingEntity pendingHitTarget;
    private int pendingHitTicks = 0;
    private int meleeCooldown = 0;

    public GoblinEntity(EntityType<? extends GoblinEntity> type, World world) {
        super(type, world);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(ATTACK_ANIM, 0);
    }

    private void triggerAttackAnim() {
        if (getWorld().isClient) return;
        dataTracker.set(ATTACK_ANIM, 1);
        attackAnimTicks = ATTACK_ANIM_TICKS;
    }

    @Override
    protected void initCustomGoals() {
        // Remplace le ZombieAttackGoal vanilla : le gobelin télégraphie sa dague
        // (animation 0,65 s), puis inflige les dégâts au tick d'impact (~0,3 s).
        goalSelector.add(2, new GoblinMeleeGoal());
        goalSelector.add(6, new WanderAroundFarGoal(this, 1.0));
        goalSelector.add(8, new LookAtEntityGoal(this, PlayerEntity.class, 8.0f));
        goalSelector.add(8, new LookAroundGoal(this));
        targetSelector.add(1, new RevengeGoal(this));
        targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, true));
    }

    @Override
    public void setTarget(LivingEntity target) {
        if (target instanceof PlayerEntity p && com.dungeonmod.gameplay.GoblinCrown.isWornBy(p)) target = null;
        super.setTarget(target);
    }

    @Override
    public void swingHand(Hand hand) {
        super.swingHand(hand);
        triggerAttackAnim();
    }

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient) return;
        if (getTarget() instanceof PlayerEntity p && com.dungeonmod.gameplay.GoblinCrown.isWornBy(p)) {
            setTarget(null);
        }
        if (meleeCooldown > 0) meleeCooldown--;
        if (pendingHitTicks > 0) {
            pendingHitTicks--;
            if (pendingHitTicks == 0) resolvePendingHit();
        }
        if (attackAnimTicks > 0) {
            attackAnimTicks--;
            if (attackAnimTicks <= 0) {
                attackAnimTicks = 0;
                dataTracker.set(ATTACK_ANIM, 0);
            }
        }
    }

    private void resolvePendingHit() {
        LivingEntity target = pendingHitTarget;
        pendingHitTarget = null;
        if (target == null || !target.isAlive() || getWorld().isClient) return;
        if (squaredDistanceTo(target) > 9.0) return;
        if (target instanceof PlayerEntity p && com.dungeonmod.gameplay.GoblinCrown.isWornBy(p)) return;
        tryAttack((ServerWorld) getWorld(), target);
    }

    private class GoblinMeleeGoal extends Goal {
        private int repath = 0;
        private int windup = 0;
        private int cooldown = 0;
        private LivingEntity target;

        GoblinMeleeGoal() {
            setControls(java.util.EnumSet.of(Goal.Control.MOVE, Goal.Control.LOOK));
        }

        @Override
        public boolean canStart() {
            LivingEntity t = getTarget();
            return t != null && t.isAlive();
        }

        @Override
        public boolean shouldContinue() {
            LivingEntity t = getTarget();
            return t != null && t.isAlive();
        }

        @Override
        public void stop() {
            getNavigation().stop();
            windup = 0;
            pendingHitTarget = null;
            pendingHitTicks = 0;
        }

        @Override
        public void tick() {
            target = getTarget();
            if (target == null || !target.isAlive()) return;
            if (target instanceof PlayerEntity p && com.dungeonmod.gameplay.GoblinCrown.isWornBy(p)) {
                setTarget(null);
                return;
            }
            getLookControl().lookAt(target, 30.0f, 30.0f);

            if (windup > 0) {
                getNavigation().stop();
                windup--;
                if (windup == 0) {
                    meleeCooldown = 20;
                    resolvePendingHit();
                }
                return;
            }
            if (cooldown > 0) cooldown--;
            if (meleeCooldown > 0) {
                getNavigation().stop();
                return;
            }

            double distSq = squaredDistanceTo(target);
            if (distSq > 4.0) {
                if (repath-- <= 0 || !getNavigation().isFollowingPath()) {
                    repath = 8;
                    getNavigation().startMovingTo(target, 1.0);
                }
                return;
            }
            getNavigation().stop();
            if (cooldown > 0) return;
            // Anticipation : la dague se lève puis frappe ; l'impact arrive 6 ticks plus tard.
            windup = 6;
            cooldown = 18;
            pendingHitTarget = target;
            pendingHitTicks = 6;
            swingHand(Hand.MAIN_HAND);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        final int[] prev = {0};
        registrar.add(new AnimationController<>(this, "main", 2, state -> {
            int atk = dataTracker.get(ATTACK_ANIM);
            if (atk != 0) {
                if (prev[0] != atk) {
                    prev[0] = atk;
                    return state.setAndContinue(RawAnimation.begin().thenPlay("attack"));
                }
                return PlayState.CONTINUE;
            }
            prev[0] = 0;
            boolean moving = getVelocity().horizontalLengthSquared() > 0.0001 || state.isMoving();
            return state.setAndContinue(moving
                ? RawAnimation.begin().thenLoop("walk")
                : RawAnimation.begin().thenLoop("idle"));
        }).setAnimationSpeed(1.0f));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
