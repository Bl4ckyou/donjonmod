package com.dungeonmod.item;

import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Identifier;


final class SacItems extends ItemRegistrar {

    static void registerSac() {
        var sacId = Identifier.of("dungeonmod", "sac");
        var sacKey = net.minecraft.registry.RegistryKey.of(Registries.ITEM.getKey(), sacId);
        Item sac = Registry.register(Registries.ITEM, sacKey,
            new SacItem(new Item.Settings().registryKey(sacKey).maxCount(1)));
        putItem(new CustomItem("sac", "§6Sac", sac, null));
    }
}
