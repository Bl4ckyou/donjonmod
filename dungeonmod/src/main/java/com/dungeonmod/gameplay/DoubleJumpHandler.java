package com.dungeonmod.gameplay;

import com.dungeonmod.util.CustomItemName;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;

/** Double saut des Bottes de Mercure, validé côté serveur pour fonctionner aussi en multi. */
public final class DoubleJumpHandler {

    private static final double JUMP_VELOCITY = 0.55;
    private static final double SPRINT_BOOST = 0.2;

    private DoubleJumpHandler() {}

    /** Remet le droit au double saut dès que le joueur touche le sol ou grimpe. */
    public static void tick(ServerPlayerEntity player) {
        if (player.isOnGround() || player.isClimbing()) {
            PlayerModState.of(player).doubleJumpUsed = false;
        }
    }

    public static boolean tryJump(ServerPlayerEntity player) {
        PlayerModState state = PlayerModState.of(player);
        if (player.isOnGround() || player.isClimbing()) {
            state.doubleJumpUsed = false;
            return false;
        }
        if (state.doubleJumpUsed || player.getAbilities().flying) return false;
        if (!CustomItemName.is(player.getInventory().getArmorStack(0), "bottes_apollon")) return false;

        state.doubleJumpUsed = true;
        Vec3d velocity = player.getVelocity();
        player.setVelocity(velocity.x, JUMP_VELOCITY, velocity.z);
        if (player.isSprinting()) {
            float yawRad = player.getYaw() * (float) Math.PI / 180.0f;
            player.addVelocity(-Math.sin(yawRad) * SPRINT_BOOST, 0, Math.cos(yawRad) * SPRINT_BOOST);
        }
        player.velocityModified = true;

        if (player.getWorld() instanceof ServerWorld world) {
            world.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENTITY_WIND_CHARGE_WIND_BURST, SoundCategory.PLAYERS, 1.0f, 1.4f);
            world.spawnParticles(ParticleTypes.CLOUD, player.getX(), player.getY() - 0.2, player.getZ(),
                8, 0.25, 0.05, 0.25, 0.05);
        }
        return true;
    }
}
