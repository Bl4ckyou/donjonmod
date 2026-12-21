package com.dungeonmod.mixin;

import com.dungeonmod.util.CustomItemName;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class VoyageurMixin {

    @Inject(method = "damage", at = @At("TAIL"))
    private void onDamage(ServerWorld world, DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue()) return;
        if (!(((Object) this) instanceof LivingEntity target)) return;
        if (target.isAlive()) return;
        if (!(source.getAttacker() instanceof PlayerEntity player)) return;

        if (!CustomItemName.wears(player, 2, Items.CHAINMAIL_CHESTPLATE, "Plastron du chasseur")) return;

        // 1 HP = 0,5 coeur
        player.heal(1.0f);
    }
}
