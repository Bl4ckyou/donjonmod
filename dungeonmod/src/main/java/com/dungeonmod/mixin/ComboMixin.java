package com.dungeonmod.mixin;

import com.dungeonmod.item.HacheComboData;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class ComboMixin {

    @Inject(method = "damage", at = @At("HEAD"), cancellable = true)
    private void onDamage(ServerWorld world, DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (HacheComboData.isProcessing()) return;
        if (!(source.getAttacker() instanceof PlayerEntity player)) return;
        if (!HacheComboData.isHache(player)) return;
        if (!((Object) this instanceof LivingEntity living)) return;

        HacheComboData.setProcessing(true);
        HacheComboData.Hit hit = HacheComboData.nextHit(player, living);
        boolean result = living.damage(world, source, hit.damage());
        HacheComboData.setProcessing(false);

        float[] kbValues = {0.1f, 0.2f, 0.2f, 0.5f};
        float kb = kbValues[Math.min(hit.comboIndex(), 3)];
        double dx = player.getX() - living.getX();
        double dz = player.getZ() - living.getZ();
        living.takeKnockback(kb, dx, dz);

        cir.setReturnValue(result);

        // Son d'attaque plus grave selon le combo
        float pitch = 1.0f - hit.comboIndex() * 0.1f;
        world.playSound(null, living.getX(), living.getY(), living.getZ(),
            SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 1.0f, pitch);
    }
}
