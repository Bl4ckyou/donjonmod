package com.dungeonmod.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.projectile.thrown.SnowballEntity;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public class StoneEntity extends SnowballEntity {

    public static final EntityType<StoneEntity> STONE_TYPE = Registry.register(
        Registries.ENTITY_TYPE,
        Identifier.of("dungeonmod", "stone"),
        EntityType.Builder.<StoneEntity>create(StoneEntity::new, SpawnGroup.MISC)
            .dimensions(0.25f, 0.25f)
            .maxTrackingRange(64)
            .trackingTickInterval(1)
            .build(RegistryKey.of(Registries.ENTITY_TYPE.getKey(), Identifier.of("dungeonmod", "stone")))
    );

    public static final EntityType<StoneEntity> CYCLOPS_STONE_TYPE = Registry.register(
        Registries.ENTITY_TYPE,
        Identifier.of("dungeonmod", "cyclops_stone"),
        EntityType.Builder.<StoneEntity>create(CyclopsStoneEntity::new, SpawnGroup.MISC)
            .dimensions(0.45f, 0.45f)
            .maxTrackingRange(64)
            .trackingTickInterval(1)
            .build(RegistryKey.of(Registries.ENTITY_TYPE.getKey(), Identifier.of("dungeonmod", "cyclops_stone")))
    );

    public static final RegistryKey<Item> STONE_ITEM_KEY = RegistryKey.of(
        Registries.ITEM.getKey(), Identifier.of("dungeonmod", "stone_projectile"));
    public static final Item STONE_ITEM = Registry.register(
        Registries.ITEM, STONE_ITEM_KEY,
        new Item(new Item.Settings().registryKey(STONE_ITEM_KEY))
    );

    public static final RegistryKey<Item> CYCLOPS_STONE_ITEM_KEY = RegistryKey.of(
        Registries.ITEM.getKey(), Identifier.of("dungeonmod", "cyclops_stone"));
    public static final Item CYCLOPS_STONE_ITEM = Registry.register(
        Registries.ITEM, CYCLOPS_STONE_ITEM_KEY,
        new Item(new Item.Settings().registryKey(CYCLOPS_STONE_ITEM_KEY))
    );

    private LivingEntity cachedOwner;

    public StoneEntity(EntityType<? extends StoneEntity> entityType, World world) {
        super(entityType, world);
    }

    @Override
    protected Item getDefaultItem() {
        return STONE_ITEM;
    }

    public void setOwner(LivingEntity owner) {
        this.cachedOwner = owner;
        super.setOwner(owner);
    }

    @Override
    public Entity getOwner() {
        return cachedOwner != null ? cachedOwner : super.getOwner();
    }

    public static class CyclopsStoneEntity extends StoneEntity {
        public CyclopsStoneEntity(EntityType<? extends StoneEntity> entityType, World world) {
            super(entityType, world);
        }
        @Override
        protected Item getDefaultItem() {
            return CYCLOPS_STONE_ITEM;
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!getWorld().isClient && this instanceof CyclopsStoneEntity && age % 2 == 0
            && getWorld() instanceof ServerWorld sw) {
            sw.spawnParticles(net.minecraft.particle.ParticleTypes.CLOUD, getX(), getY(), getZ(),
                1, 0.06, 0.06, 0.06, 0.01);
        }
    }

    @Override
    protected void onEntityHit(EntityHitResult hit) {
        if (!(this.getWorld() instanceof ServerWorld sw)) return;
        if (!(hit.getEntity() instanceof LivingEntity target)) return;
        if (!(this.getOwner() instanceof LivingEntity owner) || target == owner) return;
        boolean boulder = this instanceof CyclopsStoneEntity;
        // Pierre de lanceur gobelin : 0,5 cœur (ou dégâts de l'attaquant si buffé) ;
        // rocher du Cyclope : 3,5 cœurs (maximum de sa plage 1,5–3,5 cœurs).
        float damage = boulder ? CyclopsCombat.STONE_DAMAGE : 1.0f;
        if (!boulder) {
            var atk = owner.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.ATTACK_DAMAGE);
            if (atk != null) damage = (float) atk.getValue();
        }
        target.damage(sw, this.getDamageSources().mobProjectile(this, owner), damage);
        if (boulder && target.isAlive()) {
            Vec3d dir = target.getPos().subtract(this.getPos());
            double len = Math.hypot(dir.x, dir.z);
            if (len > 0.01) {
                target.setVelocity(target.getVelocity().add(dir.x / len * 0.9, 0.45, dir.z / len * 0.9));
                target.velocityModified = true;
            }
            target.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(
                net.minecraft.entity.effect.StatusEffects.SLOWNESS, 30, 0, false, true, true));
            sw.spawnParticles(net.minecraft.particle.ParticleTypes.CRIT, target.getX(), target.getY() + 1.2, target.getZ(),
                26, 0.6, 0.7, 0.6, 0.15);
            sw.playSound(null, target.getX(), target.getY(), target.getZ(),
                net.minecraft.sound.SoundEvents.ENTITY_GENERIC_EXPLODE, net.minecraft.sound.SoundCategory.HOSTILE, 1.1f, 0.7f);
        }
    }

    @Override
    protected void onCollision(HitResult hitResult) {
        if (this.getWorld() instanceof ServerWorld sw) {
            Vec3d p = hitResult.getPos();
            sw.playSound(null, p.x, p.y, p.z,
                net.minecraft.sound.SoundEvents.BLOCK_STONE_BREAK,
                net.minecraft.sound.SoundCategory.HOSTILE, 1.5f, 1.0f);
            sw.spawnParticles(net.minecraft.particle.ParticleTypes.CLOUD, p.x, p.y, p.z, 14, 0.3, 0.3, 0.3, 0.04);
            sw.spawnParticles(net.minecraft.particle.ParticleTypes.POOF, p.x, p.y, p.z, 10, 0.25, 0.25, 0.25, 0.03);
        }
        super.onCollision(hitResult);
    }
}
