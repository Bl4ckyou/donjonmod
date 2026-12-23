package com.dungeonmod.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.ZombieEntity;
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
    public void swingHand(Hand hand) {
        super.swingHand(hand);
        triggerAttackAnim();
    }

    @Override
    public boolean tryAttack(ServerWorld world, Entity target) {
        boolean ok = super.tryAttack(world, target);
        if (ok) triggerAttackAnim();
        return ok;
    }

    @Override
    public void tick() {
        super.tick();
        if (!getWorld().isClient && attackAnimTicks > 0) {
            attackAnimTicks--;
            if (attackAnimTicks <= 0) {
                attackAnimTicks = 0;
                dataTracker.set(ATTACK_ANIM, 0);
            }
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
