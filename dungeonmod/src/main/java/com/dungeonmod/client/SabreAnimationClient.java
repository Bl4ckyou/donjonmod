package com.dungeonmod.client;

import com.dungeonmod.DungeonMod;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonConfiguration;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier;
import dev.kosmx.playerAnim.core.util.Ease;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import net.minecraft.server.network.ServerPlayerEntity;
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

    public static void play(ServerPlayerEntity player) {
        ModifierLayer<IAnimation> layer = LAYERS.get(player.getUuid());
        if (layer == null) return;
        var anim = PlayerAnimationRegistry.getAnimation(Identifier.of(DungeonMod.MOD_ID, "animation.sabre.slash"));
        if (anim == null) return;
        layer.replaceAnimationWithFade(
            AbstractFadeModifier.standardFadeIn(2, Ease.LINEAR),
            anim.playAnimation()
                .setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL)
                .setFirstPersonConfiguration(new FirstPersonConfiguration()
                    .setShowRightItem(true).setShowRightArm(true))
        );
    }
}
