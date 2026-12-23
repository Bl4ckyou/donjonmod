package com.dungeonmod.mixin;

import com.dungeonmod.client.CyclopsCutsceneClient;
import com.dungeonmod.client.SubtitleOverlay;
import com.dungeonmod.item.BaguetteData;
import com.dungeonmod.util.CustomItemName;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Regroupe les hooks client globaux : coup d'attaque custom et pause bloquée pendant les dialogues. */
@Mixin(MinecraftClient.class)
public class MinecraftClientMixin {

    @Inject(method = "openGameMenu", at = @At("HEAD"), cancellable = true)
    private void cancelPauseDuringDialogue(boolean pause, CallbackInfo ci) {
        if (SubtitleOverlay.isActive() || CyclopsCutsceneClient.isActive()) ci.cancel();
    }

    @Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
    private void onDoAttack(CallbackInfoReturnable<Boolean> cir) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (CyclopsCutsceneClient.isActive() || SubtitleOverlay.isActive()) {
            cir.setReturnValue(false);
            return;
        }
        PlayerEntity player = client.player;
        if (player == null) return;

        boolean aimingEntity = client.crosshairTarget != null
            && client.crosshairTarget.getType() == HitResult.Type.ENTITY;
        // Le cooldown ne bloque que les attaques d'entité, pas le minage des blocs.
        if (aimingEntity && player.getAttackCooldownProgress(0.5f) < 1.0f) {
            cir.setReturnValue(false);
            return;
        }
        // Sabre: coup dans le vide ou sur un bloc → charge combo (pas sur une entité)
        var stack = player.getMainHandStack();
        if (CustomItemName.is(stack, "sabre")) {
            if (client.crosshairTarget == null || client.crosshairTarget.getType() != HitResult.Type.ENTITY) {
                net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.dungeonmod.network.SabreSwingPayload());
            }
        }
        // Baguette: tir dans le vide/clique gauche (paquet C2S, fonctionne aussi en multi)
        if (BaguetteData.isBaguette(stack)) {
            if (BaguetteData.isOnCooldown(player)) {
                cir.setReturnValue(false);
                return;
            }
            BaguetteData.resetCooldown(player);
            net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
                new com.dungeonmod.network.WandCastPayload());
        }
        if (client.crosshairTarget != null && client.crosshairTarget.getType() == HitResult.Type.BLOCK) {
            player.resetLastAttackedTicks();
        }
    }
}
