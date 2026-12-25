package com.dungeonmod.mixin;

import com.dungeonmod.item.FlecheComboData;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.util.hit.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PersistentProjectileEntity.class)
public class FlecheMixin {

    @Inject(method = "onEntityHit", at = @At("HEAD"))
    private void onEntityHit(EntityHitResult hitResult, CallbackInfo ci) {
        if (!(((Object) this) instanceof ArrowEntity arrow)) return;

        var arrowStack = arrow.getItemStack();
        if (!FlecheComboData.isFleche(arrowStack)) return;

        // Les dégâts de l'Arc du héros sont fixés par ArcHerosHitMixin ; ici on ne
        // touche plus aux dégâts (le bug écrasait les tirs faibles à 1 PV) et on
        // applique Wither II à toute flèche Sang II, quel que soit l'arc.
        int level = FlecheComboData.getSangLevel(arrowStack);
        if (level == 2 && hitResult.getEntity() instanceof LivingEntity living
                && !living.hasStatusEffect(StatusEffects.WITHER)) {
            living.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, 60, 1, false, false, true));
        }
    }
}
