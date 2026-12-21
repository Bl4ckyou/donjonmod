package com.dungeonmod.mixin;

import com.dungeonmod.gameplay.ArmorEffects;
import com.dungeonmod.util.CustomItemName;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Garde-fous communs d'attaque : chasseur à plat et cooldown (assoupli en double dague). */
@Mixin(PlayerEntity.class)
public class PlayerAttackMixin {

    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void onAttack(Entity target, CallbackInfo ci) {
        PlayerEntity player = (PlayerEntity) (Object) this;
        if (ArmorEffects.isHunterProne(player)) {
            ci.cancel();
            return;
        }
        float minProgress = isDualDague(player) ? 0.68f : 1.0f;
        if (player.getAttackCooldownProgress(0.5f) < minProgress) {
            ci.cancel();
        }
    }

    private static boolean isDualDague(PlayerEntity player) {
        ItemStack main = player.getMainHandStack();
        ItemStack off = player.getOffHandStack();
        return CustomItemName.isNamed(main, Items.FLINT, "Dague")
            && CustomItemName.isNamed(off, Items.FLINT, "Dague");
    }
}
