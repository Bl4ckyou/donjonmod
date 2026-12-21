package com.dungeonmod.gameplay;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Armure lourde : absorption par pièce, stock de dégâts et restauration à l'équipement. */
public final class HeavyArmorEffects {

    private record Piece(String key, String name, int slot, Item baseItem, float capacity) {}

    private static final List<Piece> PIECES = List.of(
        new Piece("helmet", "Casque lourd", 3, Items.IRON_HELMET, 2.0f),
        new Piece("chestplate", "Plastron lourd", 2, Items.IRON_CHESTPLATE, 10.0f),
        new Piece("leggings", "Jambière lourde", 1, Items.IRON_LEGGINGS, 6.0f),
        new Piece("boots", "Bottes lourdes", 0, Items.IRON_BOOTS, 2.0f)
    );

    public static final Map<UUID, Set<String>> heavyPieceGiven = new HashMap<>();
    public static final Map<UUID, Map<String, Float>> heavyPieceStored = new HashMap<>();
    public static final Map<UUID, Float> pendingDamage = new HashMap<>();

    private HeavyArmorEffects() {}

    public static void clearPlayer(UUID uuid) {
        heavyPieceGiven.remove(uuid);
        heavyPieceStored.remove(uuid);
        pendingDamage.remove(uuid);
    }

    public static void clearAll() {
        heavyPieceGiven.clear();
        heavyPieceStored.clear();
        pendingDamage.clear();
    }

    public static boolean isHeavyPiece(ItemStack stack, Item baseItem, String name) {
        if (stack.isEmpty() || !stack.isOf(baseItem)) return false;
        if (!stack.contains(DataComponentTypes.CUSTOM_NAME)) return false;
        return stack.get(DataComponentTypes.CUSTOM_NAME).getString().contains(name);
    }

    public static Set<String> getHeavyClaimed(UUID uuid) {
        return heavyPieceGiven.get(uuid);
    }

    public static Set<String> getOrCreateHeavyClaimed(UUID uuid) {
        return heavyPieceGiven.computeIfAbsent(uuid, k -> new HashSet<>());
    }

    public static Map<String, Float> getHeavyStored(UUID uuid) {
        return heavyPieceStored.get(uuid);
    }

    public static Map<String, Float> getOrCreateHeavyStored(UUID uuid) {
        return heavyPieceStored.computeIfAbsent(uuid, k -> new HashMap<>());
    }

    /** Réinitialise l'absorption au montant total des pièces lourdes équipées. */
    public static void resetHeavyAbsorption(ServerPlayerEntity player) {
        UUID uuid = player.getUuid();
        clearPlayer(uuid);

        Set<String> given = new HashSet<>();
        Map<String, Float> stored = new HashMap<>();
        float total = 0f;
        for (Piece piece : PIECES) {
            if (isHeavyPiece(player.getInventory().getArmorStack(piece.slot), piece.baseItem, piece.name)) {
                given.add(piece.key);
                given.add("prev_" + piece.key);
                stored.put(piece.key, piece.capacity);
                total += piece.capacity;
            }
        }
        if (!given.isEmpty()) {
            heavyPieceGiven.put(uuid, given);
            heavyPieceStored.put(uuid, stored);
            stored.put("_last_abs", total);
            player.setAbsorptionAmount(total);
        }
    }

    public static void handleHeavyChestplate(ServerPlayerEntity player) {
        UUID uuid = player.getUuid();

        // S'assurer que MAX_ABSORPTION est assez grand pour ne pas clamper setAbsorptionAmount
        var maxAbsAttr = player.getAttributeInstance(EntityAttributes.MAX_ABSORPTION);
        if (maxAbsAttr != null && maxAbsAttr.getBaseValue() < 100.0) {
            maxAbsAttr.setBaseValue(100.0);
        }

        // Détection mort réelle (health = 0) → on ne fait rien mais on NE RESET PAS
        if (player.getHealth() <= 0.0f) return;

        // Nettoyage uniquement si joueur n'est plus dans le monde (spectateur/déconnecté)
        if (player.isSpectator()) {
            clearPlayer(uuid);
            return;
        }

        Set<String> given = heavyPieceGiven.computeIfAbsent(uuid, k -> new HashSet<>());
        Map<String, Float> stored = heavyPieceStored.computeIfAbsent(uuid, k -> new HashMap<>());

        // Mettre à jour pendingDamage (dégâts pris depuis la dernière modif d'équipement)
        float newAbs = player.getAbsorptionAmount();
        Float lastAbs = stored.get("_last_abs");
        if (lastAbs != null && lastAbs > newAbs) {
            pendingDamage.merge(uuid, lastAbs - newAbs, Float::sum);
        }
        stored.put("_last_abs", newAbs);

        boolean[] has = new boolean[PIECES.size()];
        boolean[] prev = new boolean[PIECES.size()];
        for (int i = 0; i < PIECES.size(); i++) {
            Piece piece = PIECES.get(i);
            has[i] = isHeavyPiece(player.getInventory().getArmorStack(piece.slot), piece.baseItem, piece.name);
            prev[i] = given.contains("prev_" + piece.key);
            if (has[i]) given.add("prev_" + piece.key);
            else given.remove("prev_" + piece.key);
        }

        // Pièces enlevées → paient les dégâts en attente
        for (int i = 0; i < PIECES.size(); i++) {
            if (!prev[i] || has[i]) continue;
            Piece piece = PIECES.get(i);
            float pd = pendingDamage.getOrDefault(uuid, 0f);
            float s = stored.getOrDefault(piece.key, piece.capacity);
            float pay = Math.min(s, pd);
            pendingDamage.put(uuid, pd - pay);
            stored.put(piece.key, s - pay);
            float sub = s - pay;
            if (sub > 0) {
                player.setAbsorptionAmount(Math.max(0, player.getAbsorptionAmount() - sub));
                stored.put("_last_abs", player.getAbsorptionAmount());
            }
        }

        // Pièces remises → restaurent leur stock (sans réinitialiser la valeur)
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
