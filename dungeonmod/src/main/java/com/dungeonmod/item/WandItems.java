package com.dungeonmod.item;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.Items;


final class WandItems extends ItemRegistrar {

    static void registerBaguettes() {
        // Modificateurs partagés entre les 3 baguettes (comportement identique à l'original).
        var baguetteModifiers = new AttrBuilder()
            .speed("baguette_speed", -3.0)
            .damage("baguette_damage", 0.0)
            .build();

        registerModeled("baguette_feu", "§cBaguette de feu", Items.STICK,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, baguetteModifiers);
            },
            "§7Une baguette enflammee.", "§7Clic gauche : tire une boule de feu (0,5 coeur + brulee 2,5s).", "§7Clic droit : change de forme.");
        registerModeled("baguette_glace", "§bBaguette de glace", Items.STICK,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, baguetteModifiers);
            },
            "§7Une baguette gelee.", "§7Clic gauche : glace l'ennemi (1 coeur + ralentissement).", "§70,5 coeur/s pendant 5s.");
        registerModeled("baguette_sombre", "§5Baguette sombre", Items.STICK,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, baguetteModifiers);
            },
            "§7Une baguette des tenebres.", "§7Clic gauche : drain de vie (2 coeurs + 0,5 coeur/s 5s).", "§7Lien : les degats sur la cible soignent.");
    }
}
