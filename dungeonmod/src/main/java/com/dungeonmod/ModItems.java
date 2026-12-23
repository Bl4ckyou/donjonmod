package com.dungeonmod;

import com.dungeonmod.item.CustomItem;
import com.dungeonmod.item.ItemRegistrar;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.Collection;
import java.util.List;

/** Point d'entrée public des items custom (les définitions sont dans le package {@code item}). */
public final class ModItems {
    private ModItems() {}

    public static CustomItem get(String id) {
        return ItemRegistrar.get(id);
    }

    public static boolean matches(String id, ItemStack stack) {
        return ItemRegistrar.matches(id, stack);
    }

    public static Collection<String> getIds() {
        return ItemRegistrar.getIds();
    }

    public static List<CustomItem> getAll() {
        return ItemRegistrar.getAll();
    }

    public static void addToCreativeTabs() {
        // Force l'initialisation du registre (et des items) avant les onglets créatifs.
        Collection<CustomItem> items = ItemRegistrar.getAll();
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries -> {
            // "sac" fait déjà partie de ItemRegistrar : ne pas l'ajouter une 2e fois.
            for (CustomItem item : items) entries.add(item.createStack());
        });
    }
}
