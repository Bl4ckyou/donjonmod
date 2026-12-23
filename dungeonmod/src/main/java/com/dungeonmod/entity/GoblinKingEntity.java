package com.dungeonmod.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

/**
 * Roi Gobelin, miniboss du Trône gobelin (2e salle). 5 blocs de haut, plus
 * résistant et plus dangereux que le Grand Gobelin ; entre en fureur à 50 %
 * de vie (vitesse et cadence accrues, bossbar violette). Aucune cinématique.
 */
public class GoblinKingEntity extends GoblinMinibossEntity {

    public static final EntityType<GoblinKingEntity> TYPE = Registry.register(
        Registries.ENTITY_TYPE, Identifier.of("dungeonmod", "goblin_king"),
        EntityType.Builder.<GoblinKingEntity>create(GoblinKingEntity::new, SpawnGroup.MONSTER)
            .dimensions(2.4f, 5.0f).maxTrackingRange(14).trackingTickInterval(1)
            .eyeHeight(4.2f)
            .build(RegistryKey.of(Registries.ENTITY_TYPE.getKey(), Identifier.of("dungeonmod", "goblin_king")))
    );

    public GoblinKingEntity(EntityType<? extends PathAwareEntity> type, World world) {
        super(type, world);
    }

    @Override
    protected Text getBossBarName() { return Text.literal("§cRoi Gobelin"); }

    @Override protected float smashDamage() { return 7.5f; }
    @Override protected float slamDamage() { return 10.0f; }
    @Override protected float stompDamage() { return 5.0f; }

    @Override protected double smashRange() { return 5.0; }
    @Override protected double slamRadius() { return 5.0; }
    @Override protected double stompRadius() { return 3.8; }
    @Override protected double attackReachSq() { return 16.0; }

    @Override protected int smashCooldown() { return 22; }
    @Override protected int slamCooldown() { return 36; }
    @Override protected int stompCooldown() { return 20; }

    @Override protected boolean canEnrage() { return true; }
    @Override protected double chaseSpeed() { return isEnraged() ? 1.28 : 1.05; }

    public static void registerAttributes() {
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(TYPE,
            PathAwareEntity.createMobAttributes()
                .add(EntityAttributes.MAX_HEALTH, 260.0)
                .add(EntityAttributes.ATTACK_DAMAGE, 8.0)
                .add(EntityAttributes.FOLLOW_RANGE, 16.0)
                .add(EntityAttributes.MOVEMENT_SPEED, 0.24)
                .add(EntityAttributes.KNOCKBACK_RESISTANCE, 0.75));
    }
}
