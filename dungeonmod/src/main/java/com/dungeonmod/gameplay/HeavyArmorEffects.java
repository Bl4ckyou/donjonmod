package com.dungeonmod.gameplay;

import com.dungeonmod.util.CustomItemName;

import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Armure lourde : absorption par pièce, stock de dégâts et restauration à l'équipement. */
public final class HeavyArmorEffects {

    private record Piece(String key, String itemId, int slot, float capacity) {}

    private static final List<Piece> PIECES = List.of(
        new Piece("helmet", "casque_lourd", 3, 2.0f),
        new Piece("chestplate", "plastron_lourd", 2, 10.0f),
        new Piece("leggings", "jambiere_lourde", 1, 6.0f),
        new Piece("boots", "bottes_lourdes", 0, 2.0f)
    );

    private HeavyArmorEffects() {}

    public static boolean isHeavyPiece(ItemStack stack, String itemId) {
        return CustomItemName.is(stack, itemId);
    }


    /**
     * Réinitialise l'absorption au montant total des pièces lourdes équipées.
     * Poser l'ancre réinitialise volontairement l'absorption des pièces lourdes portées.
     */
    public static void resetHeavyAbsorption(ServerPlayerEntity player) {
        PlayerModState state = PlayerModState.of(player);
        state.heavyGiven.clear();
        state.heavyStored.clear();
        state.heavyPendingDamage = 0f;

        float total = 0f;
        for (Piece piece : PIECES) {
            if (isHeavyPiece(player.getInventory().getArmorStack(piece.slot), piece.itemId)) {
                state.heavyGiven.add(piece.key);
                state.heavyGiven.add("prev_" + piece.key);
                state.heavyStored.put(piece.key, piece.capacity);
                total += piece.capacity;
            }
        }
        if (!state.heavyGiven.isEmpty()) {
            state.heavyStored.put("_last_abs", total);
            player.setAbsorptionAmount(total);
        }
    }

    public static void handleHeavyChestplate(ServerPlayerEntity player) {
        PlayerModState state = PlayerModState.of(player);

        // S'assurer que MAX_ABSORPTION est assez grand pour ne pas clamper setAbsorptionAmount
        var maxAbsAttr = player.getAttributeInstance(EntityAttributes.MAX_ABSORPTION);
        if (maxAbsAttr != null && maxAbsAttr.getBaseValue() < 100.0) {
            maxAbsAttr.setBaseValue(100.0);
        }

        // Détection mort réelle (health = 0) → on ne fait rien mais on NE RESET PAS
        if (player.getHealth() <= 0.0f) return;

        // Nettoyage uniquement si joueur n'est plus dans le monde (spectateur/déconnecté)
        if (player.isSpectator()) {
            state.heavyGiven.clear();
            state.heavyStored.clear();
            state.heavyPendingDamage = 0f;
            return;
        }

        Set<String> given = state.heavyGiven;
        Map<String, Float> stored = state.heavyStored;

        // Mettre à jour pendingDamage (dégâts pris depuis la dernière modif d'équipement)
        float newAbs = player.getAbsorptionAmount();
        Float lastAbs = stored.get("_last_abs");
        if (lastAbs != null && lastAbs > newAbs) {
            state.heavyPendingDamage += lastAbs - newAbs;
        }
        stored.put("_last_abs", newAbs);

        boolean[] has = new boolean[PIECES.size()];
        boolean[] prev = new boolean[PIECES.size()];
        for (int i = 0; i < PIECES.size(); i++) {
            Piece piece = PIECES.get(i);
            has[i] = isHeavyPiece(player.getInventory().getArmorStack(piece.slot), piece.itemId);
            prev[i] = given.contains("prev_" + piece.key);
            if (has[i]) given.add("prev_" + piece.key);
            else given.remove("prev_" + piece.key);
        }

        // Pièces enlevées → paient les dégâts en attente
        for (int i = 0; i < PIECES.size(); i++) {
            if (!prev[i] || has[i]) continue;
            Piece piece = PIECES.get(i);
            float pd = state.heavyPendingDamage;
            float s = stored.getOrDefault(piece.key, piece.capacity);
            float pay = Math.min(s, pd);
            state.heavyPendingDamage = pd - pay;
            stored.put(piece.key, s - pay);
            float sub = s - pay;
            if (sub > 0) {
                player.setAbsorptionAmount(Math.max(0, player.getAbsorptionAmount() - sub));
                stored.put("_last_abs", player.getAbsorptionAmount());
            }
        }

        // Pièces remises → restaurent leur stock restant (sans recréer l'absorption perdue :
        // retirer/rééquiper une pièce lourde ne recharge pas son absorption, c'est voulu).
        for (int i = 0; i < PIECES.size(); i++) {
            if (!(has[i] && !prev[i]) || !given.contains(PIECES.get(i).key)) continue;
            Piece piece = PIECES.get(i);
            float s = stored.getOrDefault(piece.key, 0f);
            if (s > 0) {
                player.setAbsorptionAmount(player.getAbsorptionAmount() + s);
                stored.put("_last_abs", player.getAbsorptionAmount());
            }
        }

        // Pièces nouvellement équipées (jamais réclamées cette vie)
        float added = 0f;
        for (int i = 0; i < PIECES.size(); i++) {
            if (!has[i]) continue;
            Piece piece = PIECES.get(i);
            if (given.add(piece.key)) {
                added += piece.capacity;
                stored.put(piece.key, piece.capacity);
            }
        }
        if (added > 0f) {
            player.setAbsorptionAmount(player.getAbsorptionAmount() + added);
            stored.put("_last_abs", player.getAbsorptionAmount());
        }
    }
}
