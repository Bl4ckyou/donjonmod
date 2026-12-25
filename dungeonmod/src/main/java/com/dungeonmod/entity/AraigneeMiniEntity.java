package com.dungeonmod.entity;

import com.dungeonmod.ModItems;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.pathing.Path;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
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

import java.util.UUID;

/**
 * Mini-araignée de l'Intendant : présentes dans la salle au piano, elles
 * restent tapies (dormantes) jusqu'à ce que le boss les réveille, puis
 * pourchassent les joueurs et peuvent être pondus en plein combat.
 */
public class AraigneeMiniEntity extends PathAwareEntity implements GeoEntity {

    public static final EntityType<AraigneeMiniEntity> TYPE = Registry.register(
        Registries.ENTITY_TYPE, Identifier.of("dungeonmod", "araignee_mini"),
        EntityType.Builder.<AraigneeMiniEntity>create(AraigneeMiniEntity::new, net.minecraft.entity.SpawnGroup.MONSTER)
            .dimensions(1.05f, 0.75f).maxTrackingRange(8).trackingTickInterval(2)
            .build(RegistryKey.of(Registries.ENTITY_TYPE.getKey(), Identifier.of("dungeonmod", "araignee_mini")))
    );

    public static final double MAX_HEALTH = 8.0;
    public static final float ATTACK_DAMAGE = 2.0f; // 1 cœur
    private static final double AGGRO_RANGE = 18.0;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private UUID bossUuid;
    private boolean dormant = true;
    private int attackTicks = 0;
    private int attackCooldown = 0;
    private int aiTick = 0;

    public AraigneeMiniEntity(EntityType<? extends PathAwareEntity> type, World world) {
        super(type, world);
    }

    public void linkBoss(UUID uuid) {
        this.bossUuid = uuid;
    }

    public UUID getBossUuid() { return bossUuid; }

    public void setDormant(boolean value) {
        this.dormant = value;
        if (!value && attackCooldown <= 0) attackCooldown = random.nextInt(10);
    }

    public boolean isDormant() { return dormant; }

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient()) return;
        if (attackTicks > 0) attackTicks--;
        if (attackCooldown > 0) attackCooldown--;
        if (dormant) {
            getNavigation().stop();
            setVelocity(0.0, getVelocity().y, 0.0);
            return;
        }
        aiTick++;
        if (aiTick % 8 == 0 || getTarget() == null || !getTarget().isAlive()) {
            LivingEntity t = getTarget();
            if (t == null || !t.isAlive() || t.isSpectator() || squaredDistanceTo(t) > 30.0 * 30.0) {
                PlayerEntity p = getWorld().getClosestPlayer(this, AGGRO_RANGE);
                if (p != null && p.isAlive() && !p.isSpectator()) {
                    setTarget(p);
                    t = p;
                } else {
                    setTarget(null);
                    t = null;
                }
            }
            if (t != null) {
                Path path = getNavigation().findPathTo(t, 1);
                if (path != null) getNavigation().startMovingAlong(path, 1.25);
            }
        }
        LivingEntity t = getTarget();
        if (t == null || !t.isAlive()) {
            getNavigation().stop();
            return;
        }
        double dx = t.getX() - getX(), dz = t.getZ() - getZ();
        if (dx * dx + dz * dz > 1e-4) {
            float targetYaw = MathHelper.wrapDegrees((float) (Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0f);
            setYaw(getYaw() + MathHelper.clamp(MathHelper.wrapDegrees(targetYaw - getYaw()), -12.0f, 12.0f));
            setBodyYaw(getYaw());
            setHeadYaw(getYaw());
        }
        if (squaredDistanceTo(t) <= 1.65 * 1.65 && attackCooldown <= 0) {
            attackCooldown = 22 + random.nextInt(8);
            attackTicks = 10;
            if (getWorld() instanceof ServerWorld sw) {
                float dmg = (float) getAttributeValue(EntityAttributes.ATTACK_DAMAGE);
                if (dmg <= 0f) dmg = ATTACK_DAMAGE;
                t.damage(sw, getDamageSources().mobAttack(this), dmg);
                sw.playSound(null, getX(), getY(), getZ(),
                    SoundEvents.ENTITY_SPIDER_HURT, SoundCategory.HOSTILE, 0.9f, 1.45f);
            }
        }
    }

    @Override
    public boolean damage(ServerWorld world, DamageSource source, float amount) {
        if (dormant) return false;
        boolean result = super.damage(world, source, amount);
        if (source.getAttacker() instanceof LivingEntity le && le != this && isAlive()) {
            setTarget(le);
        }
        return result;
    }

    @Override
    public void onDeath(DamageSource source) {
        super.onDeath(source);
        if (getWorld() instanceof ServerWorld sw) {
            var web = ModItems.get("web");
            if (web != null && sw.random.nextFloat() < 0.55f) {
                ItemStack stack = web.createStack();
                ItemEntity drop = new ItemEntity(sw, getX(), getY() + 0.35, getZ(), stack);
                drop.setVelocity((sw.random.nextDouble() - 0.5) * 0.18, 0.18,
                    (sw.random.nextDouble() - 0.5) * 0.18);
                sw.spawnEntity(drop);
            }
            sw.spawnParticles(net.minecraft.particle.ParticleTypes.POOF, getX(), getY() + 0.3, getZ(),
                8, 0.35, 0.25, 0.35, 0.02);
        }
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putBoolean("dormant", dormant);
        if (bossUuid != null) nbt.putUuid("bossUuid", bossUuid);
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("dormant")) dormant = nbt.getBoolean("dormant");
        if (nbt.containsUuid("bossUuid")) bossUuid = nbt.getUuid("bossUuid");
    }

    @Override
    public boolean isPushable() {
        return !dormant && super.isPushable();
    }

    @Override
    public void pushAwayFrom(Entity entity) {
        if (!dormant) super.pushAwayFrom(entity);
    }

    // ------------------------------------------------------------------
    // GeckoLib
    // ------------------------------------------------------------------

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    @Override
    public double getTick(Object object) { return this.age; }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        registrar.add(new AnimationController<>(this, "main", 2, state -> {
            if (attackTicks > 0) {
                return state.setAndContinue(RawAnimation.begin().thenPlay("attack"));
            }
            boolean moving = getVelocity().horizontalLengthSquared() > 0.0004 || state.isMoving();
            if (moving) return state.setAndContinue(RawAnimation.begin().thenLoop("walk"));
            return state.setAndContinue(RawAnimation.begin().thenLoop("idle"));
        }).setAnimationSpeed(1.0f));
    }

    public static void registerAttributes() {
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(TYPE,
            PathAwareEntity.createMobAttributes()
                .add(EntityAttributes.MAX_HEALTH, MAX_HEALTH)
                .add(EntityAttributes.ATTACK_DAMAGE, ATTACK_DAMAGE)
                .add(EntityAttributes.FOLLOW_RANGE, AGGRO_RANGE)
                .add(EntityAttributes.MOVEMENT_SPEED, 0.38)
                .add(EntityAttributes.KNOCKBACK_RESISTANCE, 0.2));
    }
}
