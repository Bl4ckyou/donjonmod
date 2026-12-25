package com.dungeonmod.item;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Registre interne des items custom et fabrique des définitions. */
public abstract class ItemRegistrar {

    private static final Map<String, CustomItem> ITEMS = new LinkedHashMap<>();

    static {
        CustomItemComponents.init();
        Consumables.registerConsommables();
        SacItems.registerSpecials();
        MiscItems.registerObjetsDivers();
        MiscItems.registerOeufs();
        ArmorItems.registerArmures();
        WeaponItems.registerArmes();
        WandItems.registerBaguettes();
    }


    /** Enregistre un item avec sa propre classe Java (sac, bout de tissu) et sa définition custom. */
    @SuppressWarnings("unchecked")
    protected static <T extends Item> T registerCustom(String id, java.util.function.Function<Item.Settings, T> factory) {
        Identifier identifier = Identifier.of("dungeonmod", id);
        RegistryKey<Item> key = RegistryKey.of(Registries.ITEM.getKey(), identifier);
        T item = Registry.register(Registries.ITEM, key, factory.apply(new Item.Settings().registryKey(key).maxCount(1)));
        return item;
    }

    protected static void register(String id, String displayName, Item vanillaItem, String... lore) {
        putItem(new CustomItem(id, displayName, vanillaItem, null, lore));
    }

    protected static void register(String id, String displayName, Item vanillaItem,
                                   Consumer<ItemStack> modifier, String... lore) {
        putItem(new CustomItem(id, displayName, vanillaItem, modifier, lore));
    }

    /** Enregistre un item dont le modèle porte le même id que l'item. */
    protected static void registerModeled(String id, String displayName, Item vanillaItem, String... lore) {
        registerModeled(id, displayName, vanillaItem, null, lore);
    }

    protected static void registerModeled(String id, String displayName, Item vanillaItem,
                                          Consumer<ItemStack> modifier, String... lore) {
        register(id, displayName, vanillaItem, stack -> {
            setModel(stack, id);
            if (modifier != null) modifier.accept(stack);
        }, lore);
    }

    /** Enregistre un item avec un chemin de modèle différent de son id (ex. cle → key). */
    protected static void registerModeledAs(String id, String displayName, Item vanillaItem,
                                            String modelPath, String... lore) {
        registerModeledAs(id, displayName, vanillaItem, modelPath, null, lore);
    }

    protected static void registerModeledAs(String id, String displayName, Item vanillaItem,
                                            String modelPath, Consumer<ItemStack> modifier, String... lore) {
        register(id, displayName, vanillaItem, stack -> {
            setModel(stack, modelPath);
            if (modifier != null) modifier.accept(stack);
        }, lore);
    }

    private static void setModel(ItemStack stack, String modelPath) {
        stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", modelPath));
    }

    protected static void putItem(CustomItem item) {
        if (ITEMS.containsKey(item.id)) {
            throw new IllegalStateException("Item custom dupliqué : " + item.id);
        }
        ITEMS.put(item.id, item);
    }

    public static CustomItem get(String id) {
        return ITEMS.get(id);
    }

    public static boolean matches(String id, ItemStack stack) {
        CustomItem item = ITEMS.get(id);
        return item != null && item.matches(stack);
    }

    public static Collection<String> getIds() {
        return ITEMS.keySet();
    }

    public static List<CustomItem> getAll() {
        return new ArrayList<>(ITEMS.values());
    }

    static class AttrBuilder {
        private final AttributeModifiersComponent.Builder builder = AttributeModifiersComponent.builder();

        AttrBuilder damage(String identifierPath, double value) {
            builder.add(EntityAttributes.ATTACK_DAMAGE,
                new EntityAttributeModifier(Identifier.of("dungeonmod", identifierPath), value, EntityAttributeModifier.Operation.ADD_VALUE),
                AttributeModifierSlot.MAINHAND);
            return this;
        }

        AttrBuilder speed(String identifierPath, double value) {
            builder.add(EntityAttributes.ATTACK_SPEED,
                new EntityAttributeModifier(Identifier.of("dungeonmod", identifierPath), value, EntityAttributeModifier.Operation.ADD_VALUE),
                AttributeModifierSlot.MAINHAND);
            return this;
        }

        AttrBuilder range(String identifierPath, double value) {
            builder.add(EntityAttributes.ENTITY_INTERACTION_RANGE,
                new EntityAttributeModifier(Identifier.of("dungeonmod", identifierPath), value, EntityAttributeModifier.Operation.ADD_VALUE),
                AttributeModifierSlot.MAINHAND);
            return this;
        }

        AttrBuilder armor(String identifierPath, double value, AttributeModifierSlot slot) {
            builder.add(EntityAttributes.ARMOR,
                new EntityAttributeModifier(Identifier.of("dungeonmod", identifierPath), value, EntityAttributeModifier.Operation.ADD_VALUE),
                slot);
            return this;
        }

        AttrBuilder speedMult(String identifierPath, double value, AttributeModifierSlot slot) {
            builder.add(EntityAttributes.MOVEMENT_SPEED,
                new EntityAttributeModifier(Identifier.of("dungeonmod", identifierPath), value, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
                slot);
            return this;
        }

        AttrBuilder jumpMult(String identifierPath, double value, AttributeModifierSlot slot) {
            builder.add(EntityAttributes.JUMP_STRENGTH,
                new EntityAttributeModifier(Identifier.of("dungeonmod", identifierPath), value, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
                slot);
            return this;
        }

        AttrBuilder knockback(String identifierPath, double value, AttributeModifierSlot slot) {
            builder.add(EntityAttributes.KNOCKBACK_RESISTANCE,
                new EntityAttributeModifier(Identifier.of("dungeonmod", identifierPath), value, EntityAttributeModifier.Operation.ADD_VALUE),
                slot);
            return this;
        }

        AttrBuilder fallDamageMult(String identifierPath, double value, AttributeModifierSlot slot) {
            builder.add(EntityAttributes.FALL_DAMAGE_MULTIPLIER,
                new EntityAttributeModifier(Identifier.of("dungeonmod", identifierPath), value, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
                slot);
            return this;
        }

        AttrBuilder attackPercent(String identifierPath, double value, AttributeModifierSlot slot) {
            builder.add(EntityAttributes.ATTACK_DAMAGE,
                new EntityAttributeModifier(Identifier.of("dungeonmod", identifierPath), value, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE),
                slot);
            return this;
        }

        AttributeModifiersComponent build() {
            return builder.build().withShowInTooltip(false);
        }

        /** build() sans withShowInTooltip(false), pour les cas (rares) où l'original ne le posait pas. */
        AttributeModifiersComponent buildVisible() {
            return builder.build();
        }
    }
}
