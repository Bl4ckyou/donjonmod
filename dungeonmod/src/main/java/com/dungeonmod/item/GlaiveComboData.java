package com.dungeonmod.item;

import com.dungeonmod.util.CustomItemName;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;

import java.util.*;
import java.util.concurrent.*;

public class GlaiveComboData {
    private static final long RESET_TIME = 3000;

    public static void startSpin(PlayerEntity player) {
        com.dungeonmod.gameplay.PlayerModState.of(player).glaiveSpinHits = new HashSet<>();
    }

    public static Set<Integer> getSpinHitEntities(PlayerEntity player) {
        return com.dungeonmod.gameplay.PlayerModState.of(player).glaiveSpinHits;
    }

    public static void stopSpin(PlayerEntity player) {
        com.dungeonmod.gameplay.PlayerModState.of(player).glaiveSpinHits = null;
    }

    public static boolean isGlaive(ItemStack stack) {
        return CustomItemName.is(stack, "glaive");
    }

    public static boolean isOnCooldown(PlayerEntity player) {
        var state = com.dungeonmod.gameplay.PlayerModState.of(player);
        if (state.glaiveStage == null) return false;
        long elapsed = System.currentTimeMillis() - state.glaiveLastHit;
        if (elapsed > RESET_TIME) {
            state.glaiveStage = null;
            state.glaiveLastHit = 0L;
            return false;
        }
        return elapsed < getCooldownForStage(state.glaiveStage);
    }

    public static void applyNextStage(PlayerEntity player) {
        var state = com.dungeonmod.gameplay.PlayerModState.of(player);
        long now = System.currentTimeMillis();
        int newStage;
        if (state.glaiveStage == null || now - state.glaiveLastHit > RESET_TIME) {
            newStage = 0;
        } else {
            newStage = Math.min(state.glaiveStage + 1, 3);
        }
        state.glaiveStage = newStage;
        state.glaiveLastHit = now;

        // Mettre à jour l'ATTACK_SPEED sur l'item en main
        var stack = player.getMainHandStack();
        if (stack.isEmpty() || !isGlaive(stack)) return;

        float speedMod = getModifierForStage(newStage);
        var builder = AttributeModifiersComponent.builder();
        builder.add(EntityAttributes.ATTACK_DAMAGE,
            new EntityAttributeModifier(Identifier.of("dungeonmod", "glaive_attack"), 5.0, EntityAttributeModifier.Operation.ADD_VALUE),
            net.minecraft.component.type.AttributeModifierSlot.MAINHAND);
        builder.add(EntityAttributes.ATTACK_SPEED,
            new EntityAttributeModifier(Identifier.of("dungeonmod", "glaive_speed"), speedMod, EntityAttributeModifier.Operation.ADD_VALUE),
            net.minecraft.component.type.AttributeModifierSlot.MAINHAND);
        stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, builder.build().withShowInTooltip(false));

        // Sync inventaire au client : dans le PlayerScreenHandler, la barre
        // rapide occupe les slots 36..44 (31 + selectedSlot tombait sur l'inventaire).
        if (player instanceof net.minecraft.server.network.ServerPlayerEntity sp) {
            sp.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.ScreenHandlerSlotUpdateS2CPacket(
                0, sp.playerScreenHandler.getRevision(), 36 + player.getInventory().selectedSlot, stack.copy()));
        }

    }

    public static int getComboStage(PlayerEntity player) {
        Integer stage = com.dungeonmod.gameplay.PlayerModState.of(player).glaiveStage;
        return stage == null ? 0 : stage;
    }

    private static int getCooldownForStage(int stage) {
        switch (stage) {
            case 0: return 1000;
            case 1: return 800;
            case 2: return 600;
            case 3: return 500;
            default: return 500;
        }
    }

    private static float getModifierForStage(int stage) {
        switch (stage) {
            case 0: return -3.0f;   // 1.0 attaque/s = 1s
            case 1: return -2.75f;  // 1.25 attaque/s = 0.8s
            case 2: return -2.33f;  // 1.67 attaque/s = 0.6s
            case 3: return -2.0f;   // 2.0 attaque/s = 0.5s
            default: return -2.0f;
        }
    }
}
