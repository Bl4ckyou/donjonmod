package com.dungeonmod.item;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.Optional;

final class Consumables extends ItemRegistrar {

    static void registerConsommables() {
        register("fiole", "§aFiole", Items.GLASS_BOTTLE, "§7Une fiole banale.", "§7Peut contenir de l'eau.");
        register("fiole_benite", "§9Fiole d'eau bénite", Items.POTION,
            stack -> {
                stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "fiole_benite"));
                stack.remove(DataComponentTypes.POTION_CONTENTS);
            },
            "§7Une eau bénite.", "§7Régénère 0,5 coeur/s pendant 8s.");
        register("pomme_rouge", "§aPomme rouge", Items.APPLE, "§7Une pomme rouge.", "§7Restaure un demi-coeur.");
        register("patate_douce", "§aPatate douce", Items.POISONOUS_POTATO, "§7Une patate douce.", "§7Restaure un coeur mais donne la nausée.");
        register("steack_cru", "§aSteack cru", Items.BEEF, "§7Un steack cru.", "§7Restaure trois coeurs.");
        register("chair_gobelin_crue", "§cChair de gobelin crue", Items.BEEF,
            stack -> {
                stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "chair_gobelin_crue"));
                // nutrition 0 : le soin PV est géré par DungeonConsumableMixin (×2 glouton)
                stack.set(DataComponentTypes.FOOD, new net.minecraft.component.type.FoodComponent.Builder().nutrition(0).saturationModifier(0).alwaysEdible().build());
            },
            "§7Une chair de gobelin crue.", "§7Restaure 2 coeurs.");
        register("chair_gobelin_cuite", "§aChair de gobelin cuite", Items.COOKED_BEEF,
            stack -> {
                stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "chair_gobelin_cuite"));
                stack.set(DataComponentTypes.FOOD, new net.minecraft.component.type.FoodComponent.Builder().nutrition(0).saturationModifier(0).alwaysEdible().build());
            },
            "§7Une chair de gobelin cuite.", "§7Restaure 5 coeurs.");

        // La chope doit exister AVANT d'être référencée par biere_brune / biere_viking.
        ItemStack chopeStack = new ItemStack(Items.GLASS_BOTTLE);
        chopeStack.set(DataComponentTypes.CUSTOM_NAME, net.minecraft.text.Text.literal("§7Chope de bière"));
        chopeStack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "chope_biere"));

        register("biere_brune", "§9Bière périmée", Items.POTION,
            stack -> {
                stack.set(DataComponentTypes.POTION_CONTENTS, new PotionContentsComponent(Optional.empty(), Optional.of(0xE49A3A), List.of(), Optional.empty()));
                stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "biere_perimee"));
                stack.set(DataComponentTypes.USE_REMAINDER, new net.minecraft.component.type.UseRemainderComponent(chopeStack.copy()));
            },
            "§7Une bière périmée.", "§7Nausée + Force 50% (20s).");
        register("biere_viking", "§9Bière de Viking", Items.HONEY_BOTTLE,
            stack -> {
                stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "biere_blonde"));
                stack.set(DataComponentTypes.USE_REMAINDER, new net.minecraft.component.type.UseRemainderComponent(chopeStack.copy()));
            },
            "§7Une bière de Viking.", "§7Force 150% pendant 30s.");
        register("chope_biere", "§7Chope de bière", Items.GLASS_BOTTLE,
            stack -> stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "chope_biere")),
            "§7Une bière déjà bue.");
    }
}
