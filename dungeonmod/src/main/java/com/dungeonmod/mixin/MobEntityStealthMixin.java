package com.dungeonmod.mixin;

import com.dungeonmod.gameplay.StealthEffects;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Empêche les monstres ordinaires de cibler un joueur caché par la Jambière du chasseur. */
@Mixin(MobEntity.class)
public class MobEntityStealthMixin {

    @Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
    private void dungeonmod$blockHiddenTarget(LivingEntity target, CallbackInfo ci) {
        if (!(target instanceof PlayerEntity player)) return;
        if (!StealthEffects.isHiddenFromMobs(player)) return;
        if (StealthEffects.isBossOrMiniboss((MobEntity) (Object) this)) return;
        ci.cancel();
    }
}
