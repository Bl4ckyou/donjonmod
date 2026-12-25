package com.dungeonmod.item;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.Items;


final class WeaponItems extends ItemRegistrar {

    static void registerArmes() {
        // Bâton, os et flèche gardent volontairement l'apparence vanilla de leur item de base.
        registerModeled("tetralame_mort_subite", "§4Tétralame mort subite", Items.NETHERITE_SWORD,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                    new AttrBuilder()
                        .damage("tetralame_damage", 39.0)
                        .range("tetralame_range", 0.5)
                        .build());
            },
            "§4Attention: 0,5 coeur max tant qu'elle est en main.", "§7Inflige 20 coeurs de dégâts.", "§7Portée de 3,5 blocs.");
        registerModeled("baton", "§9Bâton", Items.STICK,
            stack -> stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                new AttrBuilder()
                    .damage("baton_attack", 1.0)
                    .speed("baton_speed", -1.5)
                    .range("baton_range", -0.2)
                    .build()),
            "§7Un bâton ordinaire.", "§7Clic droit pour le lancer.");
        registerModeled("dague", "§9Dague", Items.FLINT,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                    new AttrBuilder()
                        .damage("dague_attack", 2.0)
                        .speed("dague_speed", 0.0)
                        .range("dague_range", -0.5)
                        .build());
            },
            "§7Une dague légère.", "§7Inflige 1.5 coeurs (3 coeurs par derrière).");
        registerModeled("os", "§aOs", Items.BONE,
            stack -> stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                new AttrBuilder()
                    .damage("os_attack", 4.0)
                    .speed("os_speed", -2.75)
                    .build()),
            "§7n'attend qu'à être fracassé sur un ennemi", "§7(clic droit pour fracasser)");
        registerModeled("hache_fer", "§9Hache en fer", Items.IRON_AXE,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                    new AttrBuilder().speed("hache_fer_speed", -2.0).build());
            },
            "§7Une hache en fer.", "§7Les dégâts augmentent si vous frappez", "§7le même ennemi (1→1.5→2.5→5.5 coeurs)");
        registerModeled("faux_fer", "§9Faux de fer", Items.IRON_HOE,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                    new AttrBuilder()
                        .speed("faux_fer_speed", -2.333)
                        .range("faux_fer_range", 0.5)
                        .build());
            },
            "§7Une faux en fer.", "§7Inflige 1.5 coeurs de zone.", "§7Portée: 3.5 blocs.");
        registerModeled("epee", "§9Epée", Items.STONE_SWORD,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                    new AttrBuilder()
                        .damage("epee_attack", 3.0)
                        .speed("epee_speed", -2.0)
                        .range("epee_range", 0.2)
                        .build());
                stack.set(DataComponentTypes.FOOD, new net.minecraft.component.type.FoodComponent.Builder().nutrition(0).saturationModifier(0).alwaysEdible().build());
            },
            "§7Une épée en pierre.", "§7Inflige 2 coeurs.", "§7Clic droit pour bloquer.");
        registerModeled("lance", "§9Lance", Items.TRIDENT,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                    new AttrBuilder()
                        .damage("lance_attack", 2.0)
                        .speed("lance_speed", -2.182)
                        .range("lance_reach", 1.2)
                        .build());
            },
            "§7Une lance en bois.", "§7Inflige 1.5 coeurs.", "§7Portée: 4.2 blocs.", "§7Clic droit pour lancer.");
        registerModeled("fleche", "§9Flèche", Items.ARROW,
            stack -> {
                stack.set(DataComponentTypes.MAX_STACK_SIZE, 1);
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                    new AttrBuilder()
                        .speed("fleche_speed", -1.143)
                        .range("fleche_range", -0.2)
                        .build());
            },
            "§7Une flèche simple.", "§7Utilisable comme poignard ou projectile.");
        registerModeled("bouclier", "§9Bouclier", Items.STONE_SWORD,
            stack -> {
                stack.set(DataComponentTypes.FOOD, new net.minecraft.component.type.FoodComponent.Builder()
                    .nutrition(0).saturationModifier(0).alwaysEdible().build());
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                    new AttrBuilder()
                        .speedMult("bouclier_speed", -0.65,
                            net.minecraft.component.type.AttributeModifierSlot.HAND)
                        .build());
            },
            "§7Un bouclier de squelette en bois et fer.", "§7Clic droit : bloque les coups (3 parades avant rupture).", "§7Très lent et masque la vision.");
        registerModeled("arc_heros", "§eArc du héros", Items.BOW,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                    new AttrBuilder().damage("arc_heros_damage", 0.0).build());
            },
            "§7Un arc légendaire.", "§7Base: 2 coeurs, Sang I: 3.33 coeurs, Sang II: 4.66 coeurs.", "§7Seulement compatible avec les flèches custom.");
        registerModeled("fouet", "§9Fouet", Items.STICK,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                    new AttrBuilder()
                        .speed("fouet_speed", -2.75)
                        .range("fouet_range", 4.0)
                        .build());
            },
            "§7Un fouet en cuir.", "§70.5 cœur en mêlée.", "§7Clic droit: charge + ralentit.");
        registerModeled("torche", "§9Torche", Items.STICK,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                    new AttrBuilder().speed("torche_speed", -2.182).build());
            },
            "§7Une torche qui éclaire.", "§7Enflamme les ennemis (0.5 cœur/s 3s).", "§7Clic droit pour lancer.");
        registerModeled("boomerang", "§aBoomerang", Items.STICK,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                    new AttrBuilder()
                        .damage("boomerang_attack", 1.0)
                        .speed("boomerang_speed", -1.143)
                        .range("boomerang_range", -0.2)
                        .build());
            },
            "§7Un boomerang en bois.", "§7Clic gauche pour lancer (1 cœur).", "§7Revient après 1.5s.");
        registerModeled("sabre", "§9Sabre", Items.IRON_SWORD,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                    new AttrBuilder()
                        .damage("sabre_attack", 3.0)
                        .speed("sabre_speed", -1.14)
                        .range("sabre_range", 0.2)
                        .build());
            },
            "§7Un sabre léger.", "§7Attaquer dans le vide charge", "§7le combo (max 3).", "§7Clic droit : décharge le combo.", "§7Dégâts: 2 coeurs.");
        registerModeled("glaive", "§9Glaive", Items.STICK,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                    new AttrBuilder()
                        .damage("glaive_attack", 5.0)
                        .speed("glaive_speed", -3.0)
                        .build());
            },
            "§7Un glaive tranchant.", "§7Enchaînez les coups pour accelerer.", "§7Clic droit : attaque tournoyante.");
        registerModeled("croc_araignee", "§6Croc de l'Araignée", Items.STICK,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                    new AttrBuilder()
                        .damage("croc_araignee_attack", 6.0)
                        .speed("croc_araignee_speed", -1.9)
                        .range("croc_araignee_range", 0.2)
                        .build());
            },
            "§7Un croc d'araignée, vif et venimeux.", "§7Arraché à l'Araignée de l'Intendant.");
    }
}
