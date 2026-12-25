package com.dungeonmod.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayerEntity.class)
public class DoubleJumpMixin {

    @Unique
    private boolean canDoubleJump = false;
    @Unique
    private boolean lastJumpPressed = false;

    @Inject(method = "tickMovement", at = @At("HEAD"))
    private void onTickMovement(CallbackInfo ci) {
        ClientPlayerEntity player = (ClientPlayerEntity) (Object) this;

        boolean jumpPressed = MinecraftClient.getInstance().options.jumpKey.isPressed();
        boolean onGround = player.isOnGround() || player.isClimbing();

        if (onGround) {
            canDoubleJump = true;
        } else if (jumpPressed && !lastJumpPressed && canDoubleJump && hasApollonBoots(player) && !player.getAbilities().flying) {
            canDoubleJump = false;

            // Le serveur valide et applique le saut (anti-triche, multi fiable).
            net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
                new com.dungeonmod.network.DoubleJumpPayload());
        }

        lastJumpPressed = jumpPressed;
    }

    @Unique
    private boolean hasApollonBoots(ClientPlayerEntity player) {
        var boots = player.getInventory().getArmorStack(0);
        // Compat : nouvel id/composant + ancien nom "Apollon"
        return com.dungeonmod.util.CustomItemName.is(boots, "bottes_apollon")
            || com.dungeonmod.util.CustomItemName.isNamed(boots, Items.GOLDEN_BOOTS, "Bottes d'Apollon");
    }
}
