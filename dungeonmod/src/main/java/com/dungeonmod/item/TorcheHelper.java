package com.dungeonmod.item;

import com.dungeonmod.util.CustomItemName;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;

public class TorcheHelper {

    public static boolean isTorche(ItemStack stack) {
        return CustomItemName.is(stack, "torche");
    }

    /**
     * Durée de brûlure de la torche : 3 s de base, prolongée par les bières seules
     * (pas par les bonus d'armure/vie basse), avec au maximum 3 s de bonus.
     */
    public static float fireDurationSeconds(PlayerEntity player) {
        float beerMultiplier = player == null ? 1.0f : BeerStrengthData.getBeerMultiplier(player);
        return burnSeconds(beerMultiplier);
    }

    /** 3 s de base, bonus de bière plafonné à 3 s supplémentaires (6 s max). */
    public static float burnSeconds(float beerMultiplier) {
        return Math.min(6.0f, 3.0f * Math.max(1.0f, beerMultiplier));
    }
}
