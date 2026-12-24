package com.dungeonmod.client;

import com.dungeonmod.DungeonMod;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonConfiguration;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier;
import dev.kosmx.playerAnim.core.util.Ease;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Animation de sabre côté client uniquement (player-animation-lib est client-only). */
public final class SabreAnimationClient {
    private SabreAnimationClient() {}

    private static final Map<UUID, ModifierLayer<IAnimation>> LAYERS = new HashMap<>();

    public static void registerLayer(UUID playerId, ModifierLayer<IAnimation> layer) {
        LAYERS.put(playerId, layer);
    }

    public static void clear() {
        LAYERS.clear();
    }

    public static void play(UUID playerId) {
        playAnimation(playerId, Identifier.of(DungeonMod.MOD_ID, "animation.sabre.slash"));
    }

    /** Petite animation de désarmement quand le joueur brise le bouclier d'un lieutenant. */
    public static void playDisarm(UUID playerId) {
        playAnimation(playerId, Identifier.of(DungeonMod.MOD_ID, "animation.squelette.disarm"));
    }

    private static void playAnimation(UUID playerId, Identifier animationId) {
        ModifierLayer<IAnimation> layer = LAYERS.get(playerId);
        if (layer == null) return;
        var anim = PlayerAnimationRegistry.getAnimation(animationId);
        if (anim == null) return;
        layer.replaceAnimationWithFade(
            AbstractFadeModifier.standardFadeIn(2, Ease.LINEAR),
            anim.playAnimation()
                .setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL)
                .setFirstPersonConfiguration(new FirstPersonConfiguration()
                    .setShowRightItem(true).setShowRightArm(true)
                    .setShowLeftItem(true).setShowLeftArm(true))
        );
    }
}
