package com.dungeonmod.client;

import com.dungeonmod.DungeonMod;
import net.fabricmc.fabric.api.client.rendering.v1.HudLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.IdentifiedLayer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

import java.util.function.Consumer;

/** Enregistrement centralisé des overlays HUD du mod (API Fabric à jour). */
public final class HudLayers {

    private HudLayers() {}

    /** Ajoute un calque au-dessus de tout le HUD vanilla (après les sous-titres). */
    public static void registerOnTop(String id, Consumer<DrawContext> renderer) {
        HudLayerRegistrationCallback.EVENT.register(drawer -> drawer.attachLayerAfter(
            IdentifiedLayer.SUBTITLES,
            Identifier.of(DungeonMod.MOD_ID, "hud/" + id),
            (context, tickCounter) -> renderer.accept(context)
        ));
    }
}
