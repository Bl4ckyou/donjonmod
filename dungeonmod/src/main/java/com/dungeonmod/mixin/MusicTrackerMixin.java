package com.dungeonmod.mixin;

import com.dungeonmod.client.MusicController;
import net.minecraft.client.sound.MusicTracker;
import net.minecraft.client.sound.MusicInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Empêche la musique vanilla de se superposer aux playlists du mod. */
@Mixin(MusicTracker.class)
public class MusicTrackerMixin {

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void blockVanillaMusicTick(CallbackInfo ci) {
        if (MusicController.isSuppressingVanilla()) ci.cancel();
    }

    @Inject(method = "play", at = @At("HEAD"), cancellable = true)
    private void blockVanillaMusicPlay(MusicInstance music, CallbackInfo ci) {
        if (MusicController.isSuppressingVanilla()) ci.cancel();
    }
}
