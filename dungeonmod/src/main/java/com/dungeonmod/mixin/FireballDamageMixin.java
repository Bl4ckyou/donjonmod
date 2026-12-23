package com.dungeonmod.mixin;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.SmallFireballEntity;
import net.minecraft.util.hit.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SmallFireballEntity.class)
public class FireballDamageMixin {

    @Inject(method = "onEntityHit", at = @At("HEAD"), cancellable = true)
    private void onFireballHit(EntityHitResult result, CallbackInfo ci) {
        if (!(result.getEntity() instanceof LivingEntity target)) return;
        var fireball = (SmallFireballEntity) (Object) this;
        // Toujours annuler l'impact vanilla : même si la cible brûle déjà, la boule
        // de feu du joueur doit infliger 0,5 cœur (et pas les 5 dégâts vanilla).
        if (fireball.getWorld() instanceof net.minecraft.server.world.ServerWorld sw) {
            target.damage(sw, fireball.getDamageSources().fireball(fireball, fireball.getOwner()), 1.0f);
            if (!target.isOnFire()) target.setOnFireFor(2.5f);
        }
        ci.cancel();
    }
}
