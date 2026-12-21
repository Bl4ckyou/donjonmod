package com.dungeonmod.item;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.UnbreakableComponent;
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
    /** Nom sans codes couleur, pour les comparaisons/registres par nom. */
    public final String plainName;
    public final Item vanillaItem;
    public final String[] lore;
    public final Consumer<ItemStack> modifier;

    /** Modèle préconstruit : copié pour chaque stack, évite de reconstruire les composants. */
    private final ItemStack template;

    public CustomItem(String id, String displayName, Item vanillaItem, Consumer<ItemStack> modifier, String... lore) {
        this.id = id;
        this.displayName = displayName;
        this.plainName = displayName.replaceAll("§.", "");
        this.vanillaItem = vanillaItem;
        this.modifier = modifier;
        this.lore = lore;
        this.template = buildTemplate();
    }

    private ItemStack buildTemplate() {
        ItemStack stack = new ItemStack(vanillaItem);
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
        return stack != null && !stack.isEmpty()
            && stack.isOf(template.getItem())
            && ItemStack.areItemsAndComponentsEqual(stack, template);
    }
}
