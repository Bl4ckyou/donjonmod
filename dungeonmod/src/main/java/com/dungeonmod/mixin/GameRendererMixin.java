package com.dungeonmod.mixin;

import com.dungeonmod.client.CyclopsCutsceneClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
    private void hideHandDuringCutscene(Camera camera, float tickDelta, Matrix4f matrix, CallbackInfo ci) {
        if (CyclopsCutsceneClient.isActive()) ci.cancel();
    }
}
