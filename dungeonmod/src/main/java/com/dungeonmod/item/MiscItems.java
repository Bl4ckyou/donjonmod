package com.dungeonmod.item;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;


final class MiscItems extends ItemRegistrar {

    static void registerObjetsDivers() {
        register("totem_immortalite", "§6Totem d'immortalité", Items.TOTEM_OF_UNDYING,
            stack -> stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "totem_immortalite")),
            "§7Vous protège de la mort.");
        register("syrinx_oublie", "§bSyrinx oublié", Items.STICK,
            stack -> stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "syrinx_oublie")),
            "§7Une flûte mystérieuse.", "§7Clic droit : joue des notes aléatoires.");
        register("idole_du_bonheur", "§dIdole du bonheur", Items.ECHO_SHARD,
            stack -> stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "idole_du_bonheur")),
            "§725% de chance d'annuler les dégâts ennemis.", "§7Fonctionne en main droite ou gauche.");
        register("ancre", "§6Ancre", Items.CONDUIT,
            stack -> stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "ancre")),
            "§7Une ancre mystique.", "§7Permet de redéfinir son point de réapparition.", "§7Clic droit : définit le point de spawn sur l'eau des puits.", "§7Clic gauche : grappin vers les murs/plafonds (≤15 blocs).");
        register("coeur", "§cCoeur", Items.HEART_OF_THE_SEA,
            stack -> stack.set(DataComponentTypes.ITEM_MODEL, net.minecraft.util.Identifier.of("dungeonmod", "coeur")),
            "§7Un coeur mystique.", "§7Utilisez pour gagner un coeur max supplémentaire.");
        register("montre", "§6Montre", Items.CLOCK,
            stack -> stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "montre")),
            "§7Une vieille montre arrêtée.");
        register("tablette_de_pierre", "§7Tablette de pierre", Items.PAPER,
            stack -> stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "tablette_de_pierre")),
            "§7Une tablette couverte de runes.");
        register("poussiere_de_pierre", "§7Poussière de pierre", Items.GUNPOWDER,
            stack -> stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "poussiere_de_pierre")),
            "§7Une fine poussière minérale.");
        register("sablier", "§6Sablier", Items.CLOCK,
            stack -> stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "sablier")),
            "§7Un sablier dont le sable ne coule plus.");
        register("compas_casse", "§7Compas cassé", Items.COMPASS,
            stack -> stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "compas_casse")),
            "§7Une aiguille qui tourne sans fin...");
        register("compas_repare", "§aCompas réparé", Items.COMPASS,
            stack -> stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "compas_repare")),
            "§7Un compas réparé.",
            "§7Pointe vers le centre du puits",
            "§7le plus proche sur le même étage.");
        register("anneau_basique", "§7Anneau basique", Items.IRON_NUGGET,
            stack -> stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "anneau_basique")),
            "§7Un simple anneau de fer.");
        register("croix", "§7Croix", Items.STICK,
            stack -> stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "croix")),
            "§7Une croix en bois grossière.");
        register("fragment_de_fer", "§7Fragment de fer", Items.IRON_NUGGET,
            stack -> stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "fragment_de_fer")),
            "§7Un éclat de métal rouillé.");
        register("cle", "§eClé", Items.TRIAL_KEY,
            stack -> stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "key")),
            "§7Une clé mystérieuse.", "§7Permet d'ouvrir les portes en fer.");
        register("cle_blanche", "§fClé blanche", Items.TRIAL_KEY,
            stack -> stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "key_white")),
            "§7Une clé blanche immaculée.", "§7Ouvre la porte pale du jardin.");
        register("denier", "§7Denier", Items.GOLD_NUGGET,
            stack -> stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "denier")),
            "§7Une pièce de monnaie ancienne.");
        register("rune_sombre", "§5Rune sombre", Items.STICK,
            stack -> {
                stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "rune_sombre"));
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.builder().build());
            },
            "§7Une rune sombre.", "§7Glissez-la sur une baguette", "§7dans l'inventaire pour l'appliquer.");
        register("rune_glace", "§bRune de glace", Items.STICK,
            stack -> {
                stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "rune_glace"));
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.builder().build());
            },
            "§7Une rune gelée.", "§7Glissez-la sur une baguette", "§7dans l'inventaire pour l'appliquer.");
        register("anneau_sang", "§cAnneau de sang", Items.STICK,
            stack -> {
                stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "anneau_sang"));
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.builder().build());
            },
            "§7Un anneau ensanglante.", "§7Augmente les degats de 150%.", "§7Mais vous prenez 2x plus de degats.");
        register("dent_de_loup", "§7Dent de loup", Items.STICK,
            stack -> stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "dent_de_loup")),
            "§7Une dent de loup.", "§7Révèle la protection et la force du porteur.", "§7Les ennemis affaiblis (< 40%) sont soulignés.");
        register("conseil", "§aConseil", Items.PAPER,
            stack -> stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "conseil")),
            "§7Un précieux conseil de Gaspard.");
        register("ongle_cyclope", "§7Ongle du Cyclope", Items.BONE,
            stack -> stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "ongle_cyclope")),
            "§7Un ongle tranchant de cyclope.");
        register("caillou", "§8Caillou", Items.SNOWBALL,
            stack -> stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "caillou")),
            "§7Un petit caillou.", "§7Clic droit pour le lancer.");
        register("web", "§7Toile d'araignée", Items.STRING,
            stack -> stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "web")),
            "§7Une toile d'araignée collante.");
        register("leather", "§8Cuir", Items.LEATHER,
            stack -> stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "leather")),
            "§7Un morceau de cuir brut.");
    }

    static void registerOeufs() {
        register("oeuf_zombie", "§eOeuf de zombie", Items.STICK, "§7Un oeuf étrange.", "§7Fait apparaître un zombie custom.");
        register("oeuf_gobelin_1", "§eOeuf de gobelin 1", Items.STICK, "§7Un oeuf de gobelin.", "§7Fait apparaître un gobelin 1.");
        register("oeuf_gobelin_2", "§eOeuf de gobelin 2", Items.STICK, "§7Un oeuf de gobelin.", "§7Fait apparaître un gobelin 2.");
        register("oeuf_lanceur_gobelin", "§eOeuf de lanceur", Items.STICK, "§7Un oeuf de lanceur.", "§7Fait apparaître un gobelin lanceur de pierre.");
        register("oeuf_ogre", "§cOeuf d'ogre", Items.STICK, "§7Un oeuf d'ogre.", "§7Fait apparaître un ogre lanceur de pierres.");
    }
}
