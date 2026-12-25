package com.dungeonmod.mixin;

import com.dungeonmod.util.CustomItemName;
import com.dungeonmod.item.FlecheComboData;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.SnowballEntity;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SnowballEntity.class)
public class SnowballDamageMixin {

    @Inject(method = "onEntityHit", at = @At("HEAD"))
    private void onHit(EntityHitResult entityHitResult, CallbackInfo ci) {
        SnowballEntity snowball = (SnowballEntity) (Object) this;
        var stack = snowball.getStack();
        if (!stack.isOf(Items.STICK) && !stack.isOf(Items.BONE) && !stack.isOf(Items.ARROW) && !stack.isOf(Items.FLINT) && !stack.isOf(Items.FIRE_CHARGE) && !stack.isOf(Items.SNOWBALL) && !stack.isOf(Items.ENDER_PEARL)) return;
        String projectileKind = stack.get(com.dungeonmod.item.CustomItemComponents.PROJECTILE_KIND);
        if (projectileKind == null && !stack.contains(net.minecraft.component.DataComponentTypes.CUSTOM_NAME)) return;
        String name = stack.contains(net.minecraft.component.DataComponentTypes.CUSTOM_NAME)
            ? stack.get(net.minecraft.component.DataComponentTypes.CUSTOM_NAME).getString() : "";

        if (!(snowball.getWorld() instanceof ServerWorld sw)) return;
        Entity owner = snowball.getOwner();
        if (owner == null) return;
        if (!(entityHitResult.getEntity() instanceof LivingEntity target)) return;

        if (CustomItemName.is(stack, "baton")) {
            target.damage(sw, owner.getDamageSources().thrown(snowball, owner), 2.0f);
        } else if (CustomItemName.is(stack, "os")) {
            target.damage(sw, owner.getDamageSources().thrown(snowball, owner), 5.0f);
            target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 6, false, true, true));
            com.dungeonmod.gameplay.EntityEffects.setStunned(target);
        } else if (CustomItemName.is(stack, "torche")) {
            target.setOnFireFor(com.dungeonmod.item.TorcheHelper.fireDurationSeconds(
                owner instanceof PlayerEntity p ? p : null));
        } else if (CustomItemName.is(stack, "dague")) {
            float dmg = snowball.hasNoGravity() ? 10.0f : 5.0f;
            target.damage(sw, owner.getDamageSources().thrown(snowball, owner), dmg);
        } else if (FlecheComboData.isFleche(stack)) {
            int level = FlecheComboData.getSangLevel(stack);
            float dmg = switch (level) {
                case 2 -> 1.0f;
                case 1 -> 1.0f;
                default -> 1.0f;
            };
            target.damage(sw, owner.getDamageSources().thrown(snowball, owner), dmg);
            if (level == 2 && !target.hasStatusEffect(StatusEffects.WITHER)) {
                target.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, 60, 1, false, false, true));
            }
            var vel = snowball.getVelocity();
            target.takeKnockback(0.1, -vel.x, -vel.z);
        } else if (CustomItemName.is(stack, "caillou")) {
            target.damage(sw, owner.getDamageSources().thrown(snowball, owner), 1.0f);
        } else if ("feu".equals(projectileKind) || (projectileKind == null && name.contains("Boule de feu"))) {
            if (owner instanceof PlayerEntity p) {
                if (!target.isOnFire()) {
                    target.damage(sw, owner.getDamageSources().playerAttack(p), 1.0f);
                    target.setOnFireFor(2.5f);
                }
            }
        } else if ("glace".equals(projectileKind) || (projectileKind == null && name.contains("Boule de glace"))) {
            if (owner instanceof PlayerEntity p) {
                if (!target.hasStatusEffect(StatusEffects.SLOWNESS)) {
                    target.damage(sw, owner.getDamageSources().playerAttack(p), 2.0f);
                    target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100, 0, false, false, false));
                    // DOT personnalisé (sans particules Wither)
                    com.dungeonmod.item.BaguetteData.applyIceDot(target, 5000);
                }
            }
        } else if ("sombre".equals(projectileKind) || (projectileKind == null && name.contains("Boule sombre"))) {
            if (owner instanceof PlayerEntity p) {
                target.damage(sw, owner.getDamageSources().playerAttack(p), 4.0f);
                // DOT 1 cœur/s pendant 5s (non cumulable)
                if (!com.dungeonmod.item.BaguetteData.hasActiveDarkDot(target)) {
                    com.dungeonmod.item.BaguetteData.applyDarkDot(target, 5000);
                }
                // Lien sombre : 5s, les dégâts sur CET ennemi soignent
                com.dungeonmod.item.BaguetteData.setDarkLink(p, target.getUuid(), 5000);
            }
        }
    }
}
