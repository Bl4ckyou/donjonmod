package com.dungeonmod.item;

import net.minecraft.item.Item;

/**
 * Items à classe Java dédiée (sac à inventaire, bout de tissu du Cyclope).
 * Enregistrés ici avec les autres items custom pour que tout le registre
 * reste au même endroit.
 */
final class SacItems extends ItemRegistrar {

    static void registerSpecials() {
        Item sac = registerCustom("sac", SacItem::new);
        Item tissu = registerCustom("bout_tissu", BoutTissuItem::new);
        putItem(new CustomItem("sac", "Sac", sac, null));
        putItem(new CustomItem("bout_tissu", "Bout de tissu", tissu, null));
    }
}
