package com.dungeonmod.mixin;

import com.dungeonmod.client.CyclopsCutsceneClient;
import com.dungeonmod.client.SubtitleOverlay;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Regroupe les ajustements du HUD vanilla : barre de vie centrée, armure cachée, HUD masqué pendant les dialogues. */
@Mixin(InGameHud.class)
public class InGameHudMixin {

    private static boolean shouldHideHud() {
        return SubtitleOverlay.isActive() || CyclopsCutsceneClient.isActive();
    }

    @ModifyVariable(method = "renderHealthBar", at = @At("HEAD"), index = 3)
    private int centerHealthBarX(int x) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return x;
        float maxHealth = client.player.getMaxHealth();
        int halfHearts = Math.min((int) (maxHealth / 2.0f), 10);
        int shift = 91 - halfHearts * 4;
        return x + shift;
    }

    @Redirect(method = "renderStatusBars", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;getArmor()I"))
    private int hideArmorBar(ClientPlayerEntity player) {
        return 0;
    }

    @Inject(method = "renderHotbar", at = @At("HEAD"), cancellable = true)
    private void hideHotbar(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (shouldHideHud()) ci.cancel();
    }

    @Inject(method = "renderStatusBars", at = @At("HEAD"), cancellable = true)
    private void hideStatusBars(DrawContext context, CallbackInfo ci) {
        if (shouldHideHud()) ci.cancel();
    }

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void hideCrosshair(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (shouldHideHud()) ci.cancel();
    }

    @Inject(method = "renderExperienceBar", at = @At("HEAD"), cancellable = true)
    private void hideExperienceBar(DrawContext context, int x, CallbackInfo ci) {
        if (shouldHideHud()) ci.cancel();
    }
}
