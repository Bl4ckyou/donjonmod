package com.dungeonmod.mixin;

import com.dungeonmod.gameplay.PlayerModState;
import com.dungeonmod.item.BouclierHelper;
import com.dungeonmod.item.EpeeBlockData;
import com.dungeonmod.item.EpeeHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Réduction des dégâts quand l'Épée ou le Bouclier est tenu en garde (clic droit). */
@Mixin(LivingEntity.class)
public class HandBlockDamageMixin {

    @ModifyVariable(method = "damage", at = @At("HEAD"), argsOnly = true)
    private float reduceBlockingDamage(float amount, ServerWorld world, DamageSource source, float originalAmount) {
        if (!(((Object) this) instanceof PlayerEntity player)) return amount;
        if (!player.isUsingItem()) return amount;
        ItemStack stack = player.getActiveItem();
        if (BouclierHelper.isBouclier(stack)) {
            return blockWithShield(player, stack, source, amount);
        }
        if (!EpeeHelper.isEpee(stack)) return amount;

        EpeeBlockData data = EpeeBlockData.get(player);

        Entity attacker = source.getAttacker();
        if (attacker == null) {
            // Dégâts sans attaquant (chute, feu, lave, noyade, vide) : la garde ne les bloque pas.
            if (source.getSource() == null) return amount;
            player.getWorld().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ITEM_SHIELD_BLOCK, SoundCategory.PLAYERS, 1.0f, 1.0f);
            return 0.0f;
        }

        Vec3d toAttacker = attacker.getPos().subtract(player.getPos()).normalize();
        boolean guardBreak = data.checkAndIncrement(player, toAttacker);

        if (guardBreak) {
            player.stopUsingItem();
            data.startCooldown();
            if (player instanceof ServerPlayerEntity sp) {
                net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(sp,
                    new com.dungeonmod.network.EpeeCooldownPayload(1500));
            }
            Vec3d push = player.getPos().subtract(attacker.getPos()).normalize();
            player.addVelocity(push.x * 1.2, 0.4, push.z * 1.2);
            player.velocityModified = true;
            player.getWorld().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ITEM_SHIELD_BREAK, SoundCategory.PLAYERS, 1.5f, 1.5f);
            return 0.0f;
        }

        knockbackAttacker(player, attacker, 0.5);
        player.getWorld().playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.ITEM_SHIELD_BLOCK, SoundCategory.PLAYERS, 1.0f, 1.0f);
        return 0.0f;
    }

    private static float blockWithShield(PlayerEntity player, ItemStack stack, DamageSource source, float amount) {
        Entity attacker = source.getAttacker();
        if (attacker == null && source.getSource() == null) return amount;

        PlayerModState state = PlayerModState.of(player);
        state.bouclierBlockedHits++;
        player.getWorld().playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.ITEM_SHIELD_BLOCK, SoundCategory.PLAYERS, 1.1f, 0.85f);
        if (attacker != null) knockbackAttacker(player, attacker, 0.45);

        if (state.bouclierBlockedHits >= 3) {
            state.bouclierBlockedHits = 0;
            player.stopUsingItem();
            if (BouclierHelper.isBouclier(player.getStackInHand(Hand.MAIN_HAND))) {
                player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
            } else if (BouclierHelper.isBouclier(player.getStackInHand(Hand.OFF_HAND))) {
                player.setStackInHand(Hand.OFF_HAND, ItemStack.EMPTY);
            }
            player.getWorld().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ITEM_SHIELD_BREAK, SoundCategory.PLAYERS, 1.4f, 0.8f);
            if (player.getWorld() instanceof ServerWorld sw) {
                sw.spawnParticles(ParticleTypes.CRIT,
                    player.getX(), player.getY() + 1.0, player.getZ(), 12, 0.35, 0.45, 0.35, 0.08);
            }
        }
        return 0.0f;
    }

    private static void knockbackAttacker(PlayerEntity player, Entity attacker, double strength) {
        if (attacker instanceof LivingEntity livingAttacker) {
            Vec3d kb = new Vec3d(livingAttacker.getX() - player.getX(), 0.0,
                livingAttacker.getZ() - player.getZ()).normalize();
            livingAttacker.addVelocity(kb.x * strength, 0.25, kb.z * strength);
            livingAttacker.velocityModified = true;
        }
    }

    @Inject(method = "takeKnockback", at = @At("HEAD"), cancellable = true)
    private void cancelKnockback(double strength, double x, double z, CallbackInfo ci) {
        if (!(((Object) this) instanceof PlayerEntity player)) return;
        if (!player.isUsingItem()) return;
        ItemStack stack = player.getActiveItem();
        if (EpeeHelper.isEpee(stack) || BouclierHelper.isBouclier(stack)) {
            ci.cancel();
        }
    }
}
