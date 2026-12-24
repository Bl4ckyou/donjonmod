package com.dungeonmod.item;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.item.Items;


final class MiscItems extends ItemRegistrar {

    static void registerObjetsDivers() {
        registerModeled("totem_immortalite", "§6Totem d'immortalité", Items.TOTEM_OF_UNDYING,
            "§7Vous protège de la mort.");
        registerModeled("syrinx_oublie", "§bSyrinx oublié", Items.STICK,
            "§7Une flûte mystérieuse.", "§7Clic droit : joue des notes aléatoires.");
        registerModeled("idole_du_bonheur", "§dIdole du bonheur", Items.ECHO_SHARD,
            "§725% de chance d'annuler les dégâts ennemis.", "§7Fonctionne en main droite ou gauche.");
        registerModeled("ancre", "§6Ancre", Items.CONDUIT,
            "§7Une ancre mystique.", "§7Permet de redéfinir son point de réapparition.", "§7Clic droit : définit le point de spawn sur l'eau des puits.", "§7Clic gauche : grappin vers les murs/plafonds (≤15 blocs).");
        registerModeled("coeur", "§cCoeur", Items.HEART_OF_THE_SEA,
            "§7Un coeur mystique.", "§7Utilisez pour gagner un coeur max supplémentaire.");
        registerModeled("montre", "§6Montre", Items.CLOCK,
            "§7Une vieille montre arrêtée.");
        registerModeled("tablette_de_pierre", "§7Tablette de pierre", Items.PAPER,
            "§7Une tablette couverte de runes.");
        registerModeled("poussiere_de_pierre", "§7Poussière de pierre", Items.GUNPOWDER,
            "§7Une fine poussière minérale.");
        registerModeled("sablier", "§6Sablier", Items.CLOCK,
            "§7Un sablier dont le sable ne coule plus.");
        registerModeled("compas_casse", "§7Compas cassé", Items.COMPASS,
            "§7Une aiguille qui tourne sans fin...");
        registerModeled("compas_repare", "§aCompas réparé", Items.COMPASS,
            "§7Un compas réparé.",
            "§7Pointe vers le centre du puits",
            "§7le plus proche sur le même étage.");
        registerModeled("anneau_basique", "§7Anneau basique", Items.IRON_NUGGET,
            "§7Un simple anneau de fer.");
        registerModeled("croix", "§7Croix", Items.STICK,
            "§7Une croix en bois grossière.");
        registerModeled("fragment_de_fer", "§7Fragment de fer", Items.IRON_NUGGET,
            "§7Un éclat de métal rouillé.");
        registerModeledAs("cle", "§eClé", Items.TRIAL_KEY, "key",
            "§7Une clé mystérieuse.", "§7Permet d'ouvrir les portes en fer.");
        registerModeledAs("cle_blanche", "§fClé blanche", Items.TRIAL_KEY, "key_white",
            "§7Une clé blanche immaculée.", "§7Ouvre la porte pale du jardin.");
        registerModeled("denier", "§7Denier", Items.GOLD_NUGGET,
            "§7Une pièce de monnaie ancienne.");
        registerModeled("rune_sombre", "§5Rune sombre", Items.STICK,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.builder().build());
            },
            "§7Une rune sombre.", "§7Glissez-la sur une baguette", "§7dans l'inventaire pour l'appliquer.");
        registerModeled("rune_glace", "§bRune de glace", Items.STICK,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.builder().build());
            },
            "§7Une rune gelée.", "§7Glissez-la sur une baguette", "§7dans l'inventaire pour l'appliquer.");
        registerModeled("anneau_sang", "§cAnneau de sang", Items.STICK,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.builder().build());
            },
            "§7Un anneau ensanglante.", "§7Augmente les degats de 150%.", "§7Mais vous prenez 2x plus de degats.");
        registerModeled("dent_de_loup", "§7Dent de loup", Items.STICK,
            "§7Une dent de loup.", "§7Révèle la protection et la force du porteur.",
            "§7À 20% de vie ou moins : +50% de force.",
            "§7Les ennemis affaiblis (< 40%) sont soulignés.");
        registerModeled("conseil", "§aConseil", Items.PAPER,
            "§7Un précieux conseil de Gaspard.");
        registerModeled("carte_du_donjon", "§6Carte du donjon", Items.FILLED_MAP,
            "§7Une carte en parchemin du donjon.",
            "§7Clic droit : l'ouvrir.",
            "§7Les puits découverts permettent de voyager.");
        registerModeled("ongle_cyclope", "§7Ongle du Cyclope", Items.BONE,
            "§7Un ongle tranchant de cyclope.");
        registerModeled("caillou", "§8Caillou", Items.SNOWBALL,
            "§7Un petit caillou.", "§7Clic droit pour le lancer.");
        registerModeled("web", "§7Toile d'araignée", Items.STRING,
            "§7Une toile d'araignée collante.");
        registerModeled("leather", "§8Cuir", Items.LEATHER,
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
