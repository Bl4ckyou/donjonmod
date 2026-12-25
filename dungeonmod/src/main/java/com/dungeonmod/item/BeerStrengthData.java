package com.dungeonmod.item;

import com.dungeonmod.DungeonMod;
import net.minecraft.server.network.ServerPlayerEntity;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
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

    private static float clientBeerMultiplier = 1.0f;

    public static void applyBoost(PlayerEntity player, String typeId, float multiplier, int durationTicks) {
        var state = com.dungeonmod.gameplay.PlayerModState.of(player);
        long now = System.currentTimeMillis();
        state.beerBoosts.removeIf(b -> now >= b.endTime);
        // Chaque biere est une instance independante : elle a son propre timer et
        // ne fusionne pas avec une biere du meme type deja active.
        state.beerBoosts.add(new BeerBoost(typeId, multiplier, now + durationTicks * 50L));
        if (player instanceof ServerPlayerEntity sp) syncToClient(sp, true);
    }

    /** Multiplicateur des bières seules (sans armure ni bonus de vie basse). */
    public static float getBeerMultiplier(PlayerEntity player) {
        return beerMultiplier(com.dungeonmod.gameplay.PlayerModState.of(player));
    }

    /** Multiplicateur total côté serveur (bières + équipement + bonus santé basse). */
    public static float getMultiplier(PlayerEntity player) {
        var state = com.dungeonmod.gameplay.PlayerModState.of(player);
        return beerMultiplier(state) + equipmentMultiplier(player);
    }

    /** Multiplicateur affiché côté client : équipement local + bière synchronisée. */
    public static float getClientMultiplier(PlayerEntity clientPlayer) {
        return clientBeerMultiplier + equipmentMultiplier(clientPlayer);
    }

    public static void setClientBeerMultiplier(float multiplier) {
        clientBeerMultiplier = multiplier;
    }

    public static void resetClient() {
        clientBeerMultiplier = 1.0f;
    }

    /** Envoie au client le multiplicateur des bières actives s'il a changé. */
    public static void syncPlayer(ServerPlayerEntity player) {
        syncToClient(player, false);
    }

    private static void syncToClient(ServerPlayerEntity player, boolean force) {
        var state = com.dungeonmod.gameplay.PlayerModState.of(player);
        float value = beerMultiplier(state);
        if (!force && Math.abs(value - state.syncedBeerMultiplier) < 0.0001f) return;
        state.syncedBeerMultiplier = value;
        ServerPlayNetworking.send(player, new com.dungeonmod.network.BeerStrengthPayload(value));
    }

    private static float beerMultiplier(com.dungeonmod.gameplay.PlayerModState state) {
        long now = System.currentTimeMillis();
        state.beerBoosts.removeIf(b -> now >= b.endTime);
        float total = 1.0f;
        for (BeerBoost b : state.beerBoosts) total += (b.multiplier - 1.0f);
        return total;
    }

    private static float equipmentMultiplier(PlayerEntity player) {
        float total = 0f;
        // Bonus d'attaque des armures custom équipées
        for (var slot : net.minecraft.entity.EquipmentSlot.values()) {
            var stack = player.getEquippedStack(slot);
            if (stack.isEmpty()) continue;
            Float bonus = matchBonus(stack);
            if (bonus != null) total += bonus;
        }
        // Bonus conditionnel documenté (description des items) : sous 20 % de vie,
        // la Jambière du voyageur et la Dent de loup tenue donnent +50 % de force.
        boolean lowHealth = player.getHealth() <= player.getMaxHealth() * 0.2f;
        if (lowHealth) {
            var legs = player.getEquippedStack(net.minecraft.entity.EquipmentSlot.LEGS);
            if (CustomItemName.is(legs, "jambiere_voyageur")) total += 0.5f;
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
