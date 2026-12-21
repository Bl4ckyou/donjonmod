package com.dungeonmod.item;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.UnbreakableComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Définition d'un item custom basé sur un item vanilla + composants. */
public final class CustomItem {
    public final String id;
    public final Identifier itemId;
    public final String displayName;
    public final Item vanillaItem;
    public final String[] lore;
    public final Consumer<ItemStack> modifier;

    /** Modèle préconstruit : copié pour chaque stack, évite de reconstruire les composants. */
    private final ItemStack template;

    public CustomItem(String id, String displayName, Item vanillaItem, Consumer<ItemStack> modifier, String... lore) {
        this.id = id;
        this.itemId = Identifier.of("dungeonmod", id);
        this.displayName = displayName;
        this.vanillaItem = vanillaItem;
        this.modifier = modifier;
        this.lore = lore;
        this.template = buildTemplate();
    }

    private ItemStack buildTemplate() {
        ItemStack stack = new ItemStack(vanillaItem);
        stack.set(CustomItemComponents.CUSTOM_ITEM_ID, itemId);
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(displayName));
        stack.set(DataComponentTypes.MAX_STACK_SIZE, 1);
        stack.set(DataComponentTypes.UNBREAKABLE, new UnbreakableComponent(false));
        if (modifier != null) modifier.accept(stack);
        if (lore.length > 0) {
            List<Text> loreList = new ArrayList<>(lore.length);
            for (String line : lore) loreList.add(Text.literal(line));
            stack.set(DataComponentTypes.LORE, new LoreComponent(loreList));
        }
        return stack;
    }

    public ItemStack createStack() {
        return template.copy();
    }

    /** Vrai si le stack a exactement le même item et les mêmes composants que cet item custom. */
    public boolean matches(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        Identifier storedId = stack.get(CustomItemComponents.CUSTOM_ITEM_ID);
        if (storedId != null) return storedId.equals(itemId);
        // Compatibilité avec les stacks des anciennes sauvegardes (sans composant) :
        // même item vanilla + même nom custom.
        if (!stack.isOf(vanillaItem)) return false;
        var name = stack.get(DataComponentTypes.CUSTOM_NAME);
        return name != null && name.getString().equals(displayName);
    }
}
