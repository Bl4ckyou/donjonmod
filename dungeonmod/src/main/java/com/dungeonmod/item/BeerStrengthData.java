package com.dungeonmod.item;

import com.dungeonmod.DungeonMod;
import com.dungeonmod.util.CustomItemName;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import java.util.*;

public class BeerStrengthData {

    /** Bonus d'attaque des armures custom, indexés directement par id logique d'item. */
    private static final Map<String, Float> ARMOR_ATTACK_BONUSES = new HashMap<>();

    public static void registerArmorAttackBonus(String itemId, float bonus) {
        ARMOR_ATTACK_BONUSES.put(itemId, bonus);
    }

    public static void applyBoost(PlayerEntity player, String typeId, float multiplier, int durationTicks) {
        List<BeerBoost> boosts = com.dungeonmod.gameplay.PlayerModState.of(player).beerBoosts;
        long now = System.currentTimeMillis();
        boosts.removeIf(b -> now >= b.endTime);
        // Chaque biere est une instance independante : elle a son propre timer et
        // ne fusionne pas avec une biere du meme type deja active.
        boosts.add(new BeerBoost(typeId, multiplier, now + durationTicks * 50L));
    }

    public static float getMultiplier(PlayerEntity player) {
        List<BeerBoost> boosts = com.dungeonmod.gameplay.PlayerModState.of(player).beerBoosts;
        long now = System.currentTimeMillis();
        float total = 1.0f;
        boosts.removeIf(b -> now >= b.endTime);
        for (BeerBoost b : boosts) total += (b.multiplier - 1.0f);
        // Bonus d'attaque des armures custom équipées
        for (var slot : net.minecraft.entity.EquipmentSlot.values()) {
            var stack = player.getEquippedStack(slot);
            if (stack.isEmpty()) continue;
            Float bonus = matchBonus(stack);
            if (bonus != null) total += bonus;
        }
        // Bonus conditionnel "sante basse" (<= 20% de la sante max) :
        // Jambiere du voyageur et Dent de loup donnent +50% supplementaires.
        boolean lowHealth = player.getHealth() <= player.getMaxHealth() * 0.2f;
        if (lowHealth) {
            var legs = player.getEquippedStack(net.minecraft.entity.EquipmentSlot.LEGS);
            if (CustomItemName.is(legs, "jambiere_voyageur")) {
                total += 0.5f;
            }
            boolean hasDent = CustomItemName.is(player.getMainHandStack(), "dent_de_loup")
                || CustomItemName.is(player.getOffHandStack(), "dent_de_loup");
            if (hasDent) total += 0.5f;
        }
        return total;
    }

    private static Float matchBonus(ItemStack stack) {
        // Cas rapide : composant custom présent → lookup direct par id.
        var id = CustomItemName.idOf(stack);
        if (id != null) {
            if (!id.getNamespace().equals(DungeonMod.MOD_ID)) return null;
            return ARMOR_ATTACK_BONUSES.get(id.getPath());
        }
        // Compatibilité anciens stacks sans composant.
        for (var entry : ARMOR_ATTACK_BONUSES.entrySet()) {
            if (CustomItemName.is(stack, entry.getKey())) return entry.getValue();
        }
        return null;
    }

    public record BeerBoost(String typeId, float multiplier, long endTime) {}
}
