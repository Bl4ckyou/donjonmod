package com.dungeonmod.item;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Définition d'un item custom basé sur un item vanilla + composants. */
public final class CustomItem {
    public final String id;
    public final String displayName;
    public final Item vanillaItem;
    public final String[] lore;
    public final Consumer<ItemStack> modifier;

    public CustomItem(String id, String displayName, Item vanillaItem, Consumer<ItemStack> modifier, String... lore) {
        this.id = id;
        this.displayName = displayName;
        this.vanillaItem = vanillaItem;
        this.modifier = modifier;
        this.lore = lore;
    }

    public ItemStack createStack() {
        ItemStack stack = new ItemStack(vanillaItem);
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(displayName));
        stack.set(DataComponentTypes.MAX_STACK_SIZE, 1);
        stack.set(DataComponentTypes.UNBREAKABLE, new net.minecraft.component.type.UnbreakableComponent(false));
        if (modifier != null) modifier.accept(stack);
        if (lore.length > 0) {
            List<Text> loreList = new ArrayList<>();
            for (String line : lore) loreList.add(Text.literal(line));
            stack.set(DataComponentTypes.LORE, new LoreComponent(loreList));
        }
        return stack;
    }

    /** Vrai si le stack a exactement le même item et les mêmes composants que cet item custom. */
    public boolean matches(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        ItemStack reference = createStack();
        return stack.isOf(reference.getItem()) && ItemStack.areItemsAndComponentsEqual(stack, reference);
    }
}
