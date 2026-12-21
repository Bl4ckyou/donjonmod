package com.dungeonmod.util;

import com.dungeonmod.DungeonMod;
import com.dungeonmod.ModItems;
import com.dungeonmod.item.CustomItem;
import com.dungeonmod.item.CustomItemComponents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;

/**
 * Helpers centralisés pour reconnaître les items custom du mod.
 * On utilise d'abord le composant {@code dungeonmod:custom_item_id}, avec un
 * fallback par nom pour les stacks créés avant l'introduction du composant.
 */
public final class CustomItemName {

    private CustomItemName() {}

    /** Nom custom de l'item, ou chaîne vide s'il n'y en a pas. */
    public static String nameOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        var name = stack.get(DataComponentTypes.CUSTOM_NAME);
        return name == null ? "" : name.getString();
    }

    public static Identifier idOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        return stack.get(CustomItemComponents.CUSTOM_ITEM_ID);
    }

    /** Vrai si le stack correspond à l'item custom d'id donné (composant, ou fallback ancien format). */
    public static boolean is(ItemStack stack, String id) {
        if (stack == null || stack.isEmpty()) return false;
        Identifier stored = idOf(stack);
        if (stored != null) {
            return stored.getNamespace().equals(DungeonMod.MOD_ID) && stored.getPath().equals(id);
        }
        CustomItem item = ModItems.get(id);
        return item != null && item.matches(stack);
    }

    /** Vrai si le joueur porte à cet emplacement d'armure l'item custom d'id donné. */
    public static boolean wears(PlayerEntity player, int armorSlot, String id) {
        return player != null && is(player.getInventory().getArmorStack(armorSlot), id);
    }

    // ---- Helpers historiques (fallback nom/type, notamment stacks transformés) ----

    public static boolean hasName(ItemStack stack, String fragment) {
        return nameOf(stack).contains(fragment);
    }

    public static boolean isNamed(ItemStack stack, Item baseItem, String fragment) {
        return stack != null && !stack.isEmpty() && stack.isOf(baseItem) && hasName(stack, fragment);
    }

    public static boolean isNamedAny(ItemStack stack, String fragment, Item... baseItems) {
        if (stack == null || stack.isEmpty() || !hasName(stack, fragment)) return false;
        for (Item item : baseItems) {
            if (stack.isOf(item)) return true;
        }
        return false;
    }

    public static boolean wears(PlayerEntity player, int armorSlot, Item baseItem, String fragment) {
        return player != null && isNamed(player.getInventory().getArmorStack(armorSlot), baseItem, fragment);
    }
}
