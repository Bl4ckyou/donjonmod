package com.dungeonmod.item;

import com.dungeonmod.DungeonMod;
import net.minecraft.component.ComponentType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

/** Composants de données custom du mod. */
public final class CustomItemComponents {

    private CustomItemComponents() {}

    /**
     * Identifiant logique de l'item custom (ex. {@code dungeonmod:dague}).
     * Permet de reconnaître un item sans dépendre de son nom affiché, qui peut
     * changer (flèches Sang, renommages, etc.).
     */
    public static final ComponentType<Identifier> CUSTOM_ITEM_ID = Registry.register(
        Registries.DATA_COMPONENT_TYPE,
        Identifier.of(DungeonMod.MOD_ID, "custom_item_id"),
        ComponentType.<Identifier>builder()
            .codec(Identifier.CODEC)
            .packetCodec(Identifier.PACKET_CODEC)
            .cache()
            .build()
    );

    /** Type logique des projectiles de baguette (feu / glace / sombre), sans dépendre du nom affiché. */
    public static final ComponentType<String> PROJECTILE_KIND = Registry.register(
        Registries.DATA_COMPONENT_TYPE,
        Identifier.of(DungeonMod.MOD_ID, "projectile_kind"),
        ComponentType.<String>builder()
            .codec(com.mojang.serialization.Codec.STRING)
            .packetCodec(net.minecraft.network.codec.PacketCodecs.STRING)
            .cache()
            .build()
    );

    /** Force le chargement/enregistrement de la classe. */
    public static void init() {}
}
