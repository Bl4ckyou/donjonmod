package com.dungeonmod.util;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/**
 * Helpers centralisés pour reconnaître les items custom du mod : ce sont des
 * items vanilla renommés, identifiés par leur composant CUSTOM_NAME.
 */
public final class CustomItemName {

    private CustomItemName() {}

    /** Nom custom de l'item (sans les codes couleur), ou chaîne vide s'il n'y en a pas. */
    public static String nameOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        var name = stack.get(DataComponentTypes.CUSTOM_NAME);
        return name == null ? "" : name.getString();
    }

    public static boolean hasName(ItemStack stack, String fragment) {
        return nameOf(stack).contains(fragment);
    }

    /** Vrai si l'item est du type vanilla donné et que son nom custom contient le fragment. */
    public static boolean isNamed(ItemStack stack, Item baseItem, String fragment) {
        return stack != null && !stack.isEmpty() && stack.isOf(baseItem) && hasName(stack, fragment);
    }

    /** Même chose avec plusieurs types vanilla acceptés (ex. fiole en bouteille ou potion). */
    public static boolean isNamedAny(ItemStack stack, String fragment, Item... baseItems) {
        if (stack == null || stack.isEmpty() || !hasName(stack, fragment)) return false;
        for (Item item : baseItems) {
            if (stack.isOf(item)) return true;
        }
        return false;
    }

    /** Vrai si le joueur porte à cet emplacement d'armure (0=pieds … 3=tête) la pièce nommée. */
    public static boolean wears(PlayerEntity player, int armorSlot, Item baseItem, String fragment) {
        return player != null && isNamed(player.getInventory().getArmorStack(armorSlot), baseItem, fragment);
    }
}
