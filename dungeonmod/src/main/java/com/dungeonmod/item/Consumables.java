package com.dungeonmod.item;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import java.util.List;
import java.util.Optional;

final class Consumables extends ItemRegistrar {

    static void registerConsommables() {
        register("fiole", "§aFiole", Items.GLASS_BOTTLE, "§7Une fiole banale.", "§7Peut contenir de l'eau.");
        registerModeled("fiole_benite", "§9Fiole d'eau bénite", Items.POTION,
            stack -> {
                stack.remove(DataComponentTypes.POTION_CONTENTS);
            },
            "§7Une eau bénite.", "§7Régénère 0,5 coeur/s pendant 8s.");
        register("pomme_rouge", "§aPomme rouge", Items.APPLE, "§7Une pomme rouge.", "§7Restaure un demi-coeur.");
        register("patate_douce", "§aPatate douce", Items.POISONOUS_POTATO, "§7Une patate douce.", "§7Restaure un coeur mais donne la nausée.");
        register("steack_cru", "§aSteack cru", Items.BEEF, "§7Un steack cru.", "§7Restaure trois coeurs.");
        registerModeled("chair_gobelin_crue", "§cChair de gobelin crue", Items.BEEF,
            stack -> {
                // nutrition 0 : le soin PV est géré par DungeonConsumableMixin (×2 glouton)
                stack.set(DataComponentTypes.FOOD, new net.minecraft.component.type.FoodComponent.Builder().nutrition(0).saturationModifier(0).alwaysEdible().build());
            },
            "§7Une chair de gobelin crue.", "§7Restaure 2 coeurs.");
        registerModeled("chair_gobelin_cuite", "§aChair de gobelin cuite", Items.COOKED_BEEF,
            stack -> {
                stack.set(DataComponentTypes.FOOD, new net.minecraft.component.type.FoodComponent.Builder().nutrition(0).saturationModifier(0).alwaysEdible().build());
            },
            "§7Une chair de gobelin cuite.", "§7Restaure 5 coeurs.");

        // La chope est enregistrée en premier pour servir de remainder aux bières.
        registerModeled("chope_biere", "§7Chope de bière", Items.GLASS_BOTTLE,
            "§7Une bière déjà bue.");
        ItemStack chope = get("chope_biere").createStack();

        registerModeledAs("biere_brune", "§9Bière périmée", Items.POTION, "biere_perimee",
            stack -> {
                stack.set(DataComponentTypes.POTION_CONTENTS, new PotionContentsComponent(Optional.empty(), Optional.of(0xE49A3A), List.of(), Optional.empty()));
                stack.set(DataComponentTypes.USE_REMAINDER, new net.minecraft.component.type.UseRemainderComponent(chope.copy()));
            },
            "§7Une bière périmée.", "§7Nausée + Force 50% (20s).");
        registerModeledAs("biere_viking", "§9Bière de Viking", Items.HONEY_BOTTLE, "biere_blonde",
            stack -> stack.set(DataComponentTypes.USE_REMAINDER, new net.minecraft.component.type.UseRemainderComponent(chope.copy())),
            "§7Une bière de Viking.", "§7Force 150% pendant 30s.");
    }
}
