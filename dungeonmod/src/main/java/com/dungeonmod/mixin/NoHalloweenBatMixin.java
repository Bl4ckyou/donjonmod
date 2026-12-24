package com.dungeonmod.mixin;

import net.minecraft.entity.passive.BatEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Neutralise le bonus de spawn des chauves-souris autour d'Halloween (20 oct. – 3 nov.). */
@Mixin(BatEntity.class)
public class NoHalloweenBatMixin {
    @Inject(method = "isTodayAroundHalloween", at = @At("HEAD"), cancellable = true)
    private static void dungeonmod$disableHalloweenBats(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }
}
