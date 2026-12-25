package com.dungeonmod.item;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.UnbreakableComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.function.Consumer;

/** Définition d'un item custom basé sur un item vanilla + composants. */
public final class CustomItem {
    public final String id;
    public final Identifier itemId;
    public final String displayName;
    /** Nom affiché sans code couleur : les items du mod n'ont pas de couleur de rareté. */
    public final String plainDisplayName;
    public final Item vanillaItem;
    public final String[] lore;
    public final Consumer<ItemStack> modifier;

    /** Modèle préconstruit : copié pour chaque stack, évite de reconstruire les composants. */
    private final ItemStack template;

    public CustomItem(String id, String displayName, Item vanillaItem, Consumer<ItemStack> modifier, String... lore) {
        this.id = id;
        this.itemId = Identifier.of("dungeonmod", id);
        this.displayName = displayName;
        this.plainDisplayName = stripFormatting(displayName);
        this.vanillaItem = vanillaItem;
        this.modifier = modifier;
        this.lore = lore;
        this.template = buildTemplate();
    }

    private ItemStack buildTemplate() {
        ItemStack stack = new ItemStack(vanillaItem);
        stack.set(CustomItemComponents.CUSTOM_ITEM_ID, itemId);
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(plainDisplayName));
        stack.set(DataComponentTypes.MAX_STACK_SIZE, 1);
        stack.set(DataComponentTypes.UNBREAKABLE, new UnbreakableComponent(false));
        if (modifier != null) modifier.accept(stack);
        // Le lore affiché est construit à la volée par ItemTooltips (deux pages DA) ;
        // on ne stocke plus de lignes colorées obsolètes dans le composant LORE.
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
        if (name == null) return false;
        String raw = name.getString();
        return raw.equals(displayName) || stripFormatting(raw).equals(plainDisplayName);
    }

    /** Retire les codes de formatage §x d'un nom (compatibilité anciens stacks et couleurs retirées). */
    public static String stripFormatting(String text) {
        if (text == null || text.isEmpty()) return "";
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\u00a7' && i + 1 < text.length()) { i++; continue; }
            out.append(c);
        }
        return out.toString();
    }
}
