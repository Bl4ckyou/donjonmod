package com.dungeonmod.item;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;


final class ArmorItems extends ItemRegistrar {

    static void registerArmures() {
        registerModeled("casque_chasseur", "§9Casque du chasseur", Items.CHAINMAIL_HELMET,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                    new AttrBuilder()
                        .armor("casque_chasseur_armor", 10.0, AttributeModifierSlot.HEAD)
                        .build());
                stack.set(DataComponentTypes.EQUIPPABLE,
                    EquippableComponent.builder(EquipmentSlot.HEAD)
                        .model(net.minecraft.item.equipment.EquipmentAssetKeys.CHAINMAIL)
                        .equipSound(SoundEvents.ITEM_ARMOR_EQUIP_CHAIN)
                        .swappable(true)
                        .build());
            },
            "§7Un casque léger.", "§7Portée : voir les PV des monstres à 5 blocs.", "§7Protection: 10%, Attaque: +65%");
        registerAttackBonus("casque_chasseur", 0.65f);
        register("plastron_chasseur", "§9Plastron du chasseur", Items.CHAINMAIL_CHESTPLATE,
            stack -> stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                new AttrBuilder().armor("plastron_chasseur_armor", 23.0, AttributeModifierSlot.CHEST).build()),
            "§7Un plastron de chasseur.", "§7Tue un ennemi récupère 0,5 coeur.", "§7Protection: 23%, Attaque: +125%");
        registerAttackBonus("plastron_chasseur", 1.25f);
        register("crane_squelette", "§9Crâne de squelette", Items.SKELETON_SKULL,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                    new AttrBuilder()
                        .armor("crane_squelette_armor", 6.0, AttributeModifierSlot.HEAD)
                        .build());
                stack.set(DataComponentTypes.EQUIPPABLE,
                    EquippableComponent.builder(EquipmentSlot.HEAD)
                        .equipSound(SoundEvents.ITEM_ARMOR_EQUIP_CHAIN)
                        .swappable(true)
                        .build());
            },
            "§7Un crâne qui protège des regards.", "§7Protection: 6%, Attaque: +45%");
        registerAttackBonus("crane_squelette", 0.45f);
        registerModeled("casque_lourd", "§9Casque lourd", Items.IRON_HELMET,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                    new AttrBuilder()
                        .armor("casque_lourd_armor", 17.0, AttributeModifierSlot.HEAD)
                        .speedMult("casque_lourd_speed", -0.1, AttributeModifierSlot.HEAD)
                        .jumpMult("casque_lourd_jump", -0.1, AttributeModifierSlot.HEAD)
                        .build());
                stack.set(DataComponentTypes.EQUIPPABLE,
                    EquippableComponent.builder(EquipmentSlot.HEAD)
                        .model(net.minecraft.item.equipment.EquipmentAssetKeys.IRON)
                        .equipSound(SoundEvents.ITEM_ARMOR_EQUIP_IRON)
                        .swappable(true)
                        .cameraOverlay(Identifier.of("dungeonmod", "misc/helmet_overlay"))
                        .build());
            },
            "§7Un casque lourd en fer.", "§7Protège beaucoup mais réduit la vision.", "§7Protection: 17%, Attaque: +75%");
        registerAttackBonus("casque_lourd", 0.75f);
        register("casque_mineur", "§9Casque du mineur", Items.LEATHER_HELMET,
            stack -> stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                new AttrBuilder()
                    .armor("casque_mineur_armor", 6.0, AttributeModifierSlot.HEAD)
                    .build()),
            "§7Un casque qui éclaire les environs.", "§7Protection: 6%, Attaque: +25%");
        registerAttackBonus("casque_mineur", 0.25f);
        registerModeled("plastron_lourd", "§9Plastron lourd", Items.IRON_CHESTPLATE,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, new AttrBuilder()
                    .armor("plastron_lourd_armor", 12.0, AttributeModifierSlot.CHEST)
                    .speedMult("plastron_lourd_speed", -0.3, AttributeModifierSlot.CHEST)
                    .jumpMult("plastron_lourd_jump", -0.3, AttributeModifierSlot.CHEST).build());
                stack.set(DataComponentTypes.EQUIPPABLE, EquippableComponent.builder(EquipmentSlot.CHEST)
                    .model(net.minecraft.item.equipment.EquipmentAssetKeys.IRON)
                    .equipSound(SoundEvents.ITEM_ARMOR_EQUIP_IRON).swappable(true).build());
            },
            "§7Un plastron en fer très résistant.", "§7Ralentit le porteur mais augmente l'endurance.", "§7Protection: +12");
        registerModeled("jambiere_lourde", "§9Jambière lourde", Items.IRON_LEGGINGS,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, new AttrBuilder()
                    .armor("jambiere_lourde_armor", 23.0, AttributeModifierSlot.LEGS)
                    .speedMult("jambiere_lourde_speed", -0.2, AttributeModifierSlot.LEGS)
                    .jumpMult("jambiere_lourde_jump", -0.2, AttributeModifierSlot.LEGS).build());
                stack.set(DataComponentTypes.EQUIPPABLE, EquippableComponent.builder(EquipmentSlot.LEGS)
                    .model(net.minecraft.item.equipment.EquipmentAssetKeys.IRON)
                    .equipSound(SoundEvents.ITEM_ARMOR_EQUIP_IRON).swappable(true).build());
            },
            "§7Des jambières en fer renforcées.", "§7Protection: 23%, Attaque: +95%");
        registerAttackBonus("jambiere_lourde", 0.95f);
        registerModeled("bottes_lourdes", "§9Bottes lourdes", Items.IRON_BOOTS,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, new AttrBuilder()
                    .armor("bottes_lourdes_armor", 14.0, AttributeModifierSlot.FEET)
                    .knockback("bottes_lourdes_kb", 1.0, AttributeModifierSlot.FEET).build());
                stack.set(DataComponentTypes.EQUIPPABLE, EquippableComponent.builder(EquipmentSlot.FEET)
                    .model(net.minecraft.item.equipment.EquipmentAssetKeys.IRON)
                    .equipSound(SoundEvents.ITEM_ARMOR_EQUIP_IRON).swappable(true).build());
            },
            "§7Des bottes en fer renforcées.", "§7Annule le recul.", "§7Protection: 14%, Attaque: +70%");
        registerAttackBonus("bottes_lourdes", 0.70f);
        register("plastron_heros", "§ePlastron du héros", Items.GOLDEN_CHESTPLATE,
            stack -> stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                new AttrBuilder().armor("plastron_heros_armor", 8.0, AttributeModifierSlot.CHEST).build()),
            "§7Un plastron légendaire.", "§7Reflette les dégâts reçus à l'attaquant.", "§7Protection: +8");
        register("plastron_glouton", "§6Plastron du glouton", Items.LEATHER_CHESTPLATE,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                    new AttrBuilder().armor("plastron_glouton_armor", 15.0, AttributeModifierSlot.CHEST).build());
                stack.set(DataComponentTypes.EQUIPPABLE, EquippableComponent.builder(EquipmentSlot.CHEST)
                    .model(net.minecraft.item.equipment.EquipmentAssetKeys.LEATHER)
                    .equipSound(SoundEvents.ITEM_ARMOR_EQUIP_LEATHER).swappable(true).build());
                stack.remove(DataComponentTypes.DYED_COLOR);
            },
            "§7Un plastron de glouton.",
            "§7Manger / boire : instantané.",
            "§7Soins des aliments ×2.",
            "§7Durée potions / bières ×2.",
            "§7Protection: 15%, Attaque: +40%");
        registerAttackBonus("plastron_glouton", 0.40f);
        registerModeled("cape_du_voyageur", "§6Cape du voyageur", Items.LEATHER_CHESTPLATE,
            stack -> {
                stack.set(DataComponentTypes.EQUIPPABLE,
                    EquippableComponent.builder(EquipmentSlot.CHEST)
                        .model(RegistryKey.of(net.minecraft.item.equipment.EquipmentAssetKeys.REGISTRY_KEY, Identifier.of("dungeonmod", "cape_du_voyageur")))
                        .equipSound(SoundEvents.ITEM_ARMOR_EQUIP_LEATHER)
                        .swappable(true)
                        .build());
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                    new AttrBuilder()
                        .armor("cape_voyageur_armor", 18.0, AttributeModifierSlot.CHEST)
                        .fallDamageMult("cape_voyageur_fall", -1.0, AttributeModifierSlot.CHEST)
                        .build());
                stack.remove(DataComponentTypes.DYED_COLOR);
            },
            "§7Une cape légère permettant de planer.",
            "§7Annule les dégâts de chute.",
            "§7En l'air : SHIFT pour plonger rapidement au sol.",
            "§7En l'air : maintient ESPACE pour descendre très lentement",
            "§7(léger mal de mer).",
            "§7Protection: 18%, Attaque: +70%");
        registerAttackBonus("cape_du_voyageur", 0.70f);
        register("jambiere_voyageur", "§9Jambière du voyageur", Items.LEATHER_LEGGINGS,
            stack -> stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                new AttrBuilder().armor("jambiere_voyageur_armor", 13.0, AttributeModifierSlot.LEGS).build()),
            "§7Des jambières légères.", "§7Accélèrent quand la vie est basse.",
            "§7À 20% de vie ou moins : +50% de force.",
            "§7Protection: 13%, Attaque: +65%");
        registerAttackBonus("jambiere_voyageur", 0.65f);
        register("jambiere_chasseur", "§9Jambière du chasseur", Items.CHAINMAIL_LEGGINGS,
            stack -> stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                new AttrBuilder().armor("jambiere_chasseur_armor", 17.0, AttributeModifierSlot.LEGS).build()),
            "§7Des jambières de chasseur.", "§7S'accroupir permet", "§7de se cacher des monstres.", "§7Protection: 17%, Attaque: +80%");
        registerAttackBonus("jambiere_chasseur", 0.80f);
        register("bottes_sept_lieues", "§9Bottes de sept lieues", Items.LEATHER_BOOTS,
            stack -> stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                new AttrBuilder()
                    .armor("bottes_armor", 7.0, AttributeModifierSlot.FEET)
                    .speedMult("bottes_speed", 1.0, AttributeModifierSlot.FEET)
                    .build()),
            "§7Des bottes légendaires.", "§7Permet de courir très vite.", "§7Protection: 7%, Attaque: +30%");
        registerAttackBonus("bottes_sept_lieues", 0.30f);
        // Bottes de Mercure (ex-Apollon) : double saut + stats
        register("bottes_apollon", "§6Bottes de Mercure", Items.GOLDEN_BOOTS,
            stack -> stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                new AttrBuilder()
                    .armor("bottes_apollon_armor", 9.0, AttributeModifierSlot.FEET)
                    .fallDamageMult("bottes_apollon_fall", -1.0, AttributeModifierSlot.FEET)
                    .build()),
            "§7Des bottes légères.", "§7Permettent d'effectuer un double saut.", "§7Annule les dégâts de chute.", "§7Protection: 9%, Attaque: +40%");
        registerAttackBonus("bottes_apollon", 0.40f);
        // Couronne gobeline : récompense du Roi Gobelin (Trône gobelin)
        registerModeled("couronne_gobeline", "§6Couronne gobeline", Items.GOLDEN_HELMET,
            stack -> {
                stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                    new AttrBuilder().armor("couronne_gobeline_armor", 8.0, AttributeModifierSlot.HEAD).build());
                stack.set(DataComponentTypes.EQUIPPABLE, EquippableComponent.builder(EquipmentSlot.HEAD)
                    .model(net.minecraft.item.equipment.EquipmentAssetKeys.GOLD)
                    .equipSound(SoundEvents.ITEM_ARMOR_EQUIP_GOLD)
                    .swappable(true)
                    .build());
            },
            "§7La couronne en or du Roi Gobelin.",
            "§7Les gobelins vous reconnaissent et ne vous attaquent plus.",
            "§7Les ennemis vaincus ont 25% de chance de lâcher un denier.",
            "§7Protection: 8%");
    }

    private static void registerAttackBonus(String id, float bonus) {
        BeerStrengthData.registerArmorAttackBonus(id, bonus);
    }
}
