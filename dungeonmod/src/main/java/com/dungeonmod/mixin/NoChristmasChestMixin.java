package com.dungeonmod.mixin;

import net.minecraft.client.render.block.entity.ChestBlockEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Désactive la texture « cadeau de Noël » que Minecraft applique tout seul
 * aux coffres du 24 au 26 décembre : le mod garde ses propres coffres cohérents
 * toute l'année.
 */
@Mixin(ChestBlockEntityRenderer.class)
public class NoChristmasChestMixin {

    @Inject(method = "isAroundChristmas", at = @At("HEAD"), cancellable = true)
    private static void dungeonmod$disableChristmasChest(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }
}
