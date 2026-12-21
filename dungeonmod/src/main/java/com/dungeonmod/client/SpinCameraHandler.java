package com.dungeonmod.client;

import com.dungeonmod.item.GlaiveComboData;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonConfiguration;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier;
import dev.kosmx.playerAnim.core.util.Ease;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.Identifier;

public class SpinCameraHandler {
    private static ModifierLayer<IAnimation> spinLayer;
    private static boolean registered = false;
    private static boolean animationStarted = false;

    public static void reset() {
        spinLayer = null;
        registered = false;
        animationStarted = false;
    }

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ClientPlayerEntity player = client.player;
            if (player == null) return;

            if (!registered) {
                var animStack = PlayerAnimationAccess.getPlayerAnimLayer(player);
                spinLayer = new ModifierLayer<>();
                animStack.addAnimLayer(2000, spinLayer);
                registered = true;
            }

            var stack = player.getMainHandStack();
            boolean hasGlaive = GlaiveComboData.isGlaive(stack);
            boolean rightClickHeld = client.options.useKey.isPressed();

            if (hasGlaive && rightClickHeld) {
                float speed = 18.0f;
                float newYaw = player.getYaw() + speed;
                player.prevYaw = player.getYaw();
                player.setYaw(newYaw);
                player.setBodyYaw(newYaw);
                player.prevBodyYaw = newYaw;
                player.setHeadYaw(newYaw);
                player.prevHeadYaw = newYaw;

                if (spinLayer != null && !animationStarted) {
                    var anim = PlayerAnimationRegistry.getAnimation(Identifier.of("dungeonmod", "animation.glaive.spin"));
                    if (anim != null) {
                        IAnimation playable = anim.playAnimation()
                            .setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL)
                            .setFirstPersonConfiguration(new FirstPersonConfiguration()
                                .setShowRightItem(true)
                                .setShowRightArm(true)
                                .setShowLeftItem(true)
                                .setShowLeftArm(true));
                        spinLayer.replaceAnimationWithFade(
                            AbstractFadeModifier.standardFadeIn(2, Ease.LINEAR),
                            playable
                        );
                        animationStarted = true;
                    }
                }
            } else {
                if (spinLayer != null && animationStarted) {
                    spinLayer.setAnimation(null);
                    animationStarted = false;
                }
            }
        });
    }
}
