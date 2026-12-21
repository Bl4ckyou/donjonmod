package com.dungeonmod.mixin;

import com.dungeonmod.util.CustomItemName;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;


@Mixin(Entity.class)
public class LivingEntityPoseMixin {

    @Inject(method = "getPose", at = @At("RETURN"), cancellable = true)
    private void forcePronePose(CallbackInfoReturnable<EntityPose> cir) {
        Entity self = (Entity) (Object) this;
        if (!(self instanceof PlayerEntity player)) return;

        if (!CustomItemName.wears(player, 1, "jambiere_chasseur")) return;

        var state = com.dungeonmod.gameplay.PlayerModState.of(player);
        long now = System.currentTimeMillis();

        if (!player.isSneaking()) {
            // Set cooldown ONLY if was actually prone (was camouflaged)
            if (state.wasProne) {
                state.wasProne = false;
                state.hunterCooldown = now;
            }
            return;
        }

        // Check cooldown
        if (state.hunterCooldown != 0L && now - state.hunterCooldown < 2000) {
            state.wasProne = false;
            return;
        }

        state.wasProne = true;
        cir.setReturnValue(EntityPose.SWIMMING);
    }
}
