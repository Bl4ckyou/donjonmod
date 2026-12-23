package com.dungeonmod.mixin;

import com.dungeonmod.client.CyclopsCutsceneClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow protected abstract void setPos(Vec3d pos);
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "update", at = @At("TAIL"))
    private void applyCyclopsCutscene(BlockView area, Entity focusedEntity, boolean thirdPerson,
                                      boolean inverseView, float tickDelta, CallbackInfo ci) {
        var frame = CyclopsCutsceneClient.sampleCamera(tickDelta);
        if (frame != null) {
            setPos(frame.pos());
            setRotation(frame.yaw(), frame.pitch());
        }
    }

    @Inject(method = "isThirdPerson", at = @At("HEAD"), cancellable = true)
    private void forceBodyVisibleInCutscene(CallbackInfoReturnable<Boolean> cir) {
        if (CyclopsCutsceneClient.shouldRenderPlayerBody()) {
            cir.setReturnValue(true);
        }
    }
}
