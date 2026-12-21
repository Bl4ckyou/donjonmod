package com.dungeonmod.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntity.class)
public class WeaponKnockbackMixin {

    @Inject(method = "attack", at = @At("RETURN"))
    private void applyWeaponKnockback(Entity target, CallbackInfo ci) {
        if (target == null) return;
        if (!(target instanceof LivingEntity living)) return;
        PlayerEntity player = (PlayerEntity) (Object) this;
        if (player.getWorld().isClient()) return;
        var stack = player.getMainHandStack();
        if (stack.isEmpty()) return;

        double kb = 0;
        if (com.dungeonmod.util.CustomItemName.is(stack, "dague")) kb = 0.1;
        else if (com.dungeonmod.util.CustomItemName.is(stack, "baton")) kb = 0.2;
        else if (com.dungeonmod.util.CustomItemName.is(stack, "os")) kb = 0.5;
        else if (com.dungeonmod.util.CustomItemName.is(stack, "epee")) kb = 0.2;
        else if (com.dungeonmod.util.CustomItemName.is(stack, "lance")) kb = 0.2;
        else if (com.dungeonmod.util.CustomItemName.is(stack, "sabre")) kb = 0.1;

        if (kb > 0) {
            double dx = player.getX() - living.getX();
            double dz = player.getZ() - living.getZ();
            living.takeKnockback(kb, dx, dz);
        }
    }
}