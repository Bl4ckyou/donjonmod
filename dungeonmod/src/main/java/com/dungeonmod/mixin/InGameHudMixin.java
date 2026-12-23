package com.dungeonmod.mixin;

import com.dungeonmod.client.CyclopsCutsceneClient;
import com.dungeonmod.client.SubtitleOverlay;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderTickCounter;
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

    /**
     * Masque complètement la barre d'armure vanilla. En 1.21.4, renderStatusBars
     * délègue le dessin à la méthode statique renderArmor : l'ancien @Redirect sur
     * ClientPlayerEntity.getArmor() dans renderStatusBars ne ciblait plus rien et
     * la barre réapparaissait (notamment après les combats de boss).
     */
    @Inject(method = "renderArmor", at = @At("HEAD"), cancellable = true)
    private static void hideArmorBar(DrawContext context, net.minecraft.entity.player.PlayerEntity player,
                                     int x, int y, int width, int height, CallbackInfo ci) {
        ci.cancel();
    }

    @Inject(method = "renderHotbar", at = @At("HEAD"), cancellable = true)
    private void hideHotbar(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (shouldHideHud()) ci.cancel();
    }

    @Inject(method = "renderStatusBars", at = @At("HEAD"), cancellable = true)
    private void hideStatusBars(DrawContext context, CallbackInfo ci) {
        if (shouldHideHud()) ci.cancel();
    }

    /** Dans le donjon la faim est désactivée : on masque complètement la barre de nourriture. */
    @Inject(method = "renderFood", at = @At("HEAD"), cancellable = true)
    private void hideDungeonFoodBar(DrawContext context, net.minecraft.entity.player.PlayerEntity player,
                                    int top, int right, CallbackInfo ci) {
        if (player == null || player.getWorld() == null) return;
        var id = player.getWorld().getRegistryKey().getValue();
        if (id.getNamespace().equals(com.dungeonmod.DungeonMod.MOD_ID) && id.getPath().startsWith("dungeon")) {
            ci.cancel();
        }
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
