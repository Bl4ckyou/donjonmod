package com.dungeonmod.util;

import com.dungeonmod.DungeonMod;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.util.Identifier;

/**
 * Texture custom des gobelins (zombies vanilla réutilisés) synchronisée via
 * un TrackedData du ZombieEntity : le client multi-joueur la reçoit avec
 * l'entité, sans dépendre des Maps statiques du serveur.
 */
public final class GoblinSkins {
    private GoblinSkins() {}

    private static final TrackedData<String> TEXTURE =
        DataTracker.registerData(ZombieEntity.class, TrackedDataHandlerRegistry.STRING);

    /** Force l'enregistrement du TrackedData avant toute création de zombie. */
    public static void init() {}

    public static final Identifier DEFAULT_TEXTURE =
        Identifier.of(DungeonMod.MOD_ID, "textures/entity/zombie_custom.png");

    /** À appeler depuis initDataTracker (builder.add) pour déclarer le champ synchronisé. */
    public static void addTrackedData(DataTracker.Builder builder) {
        builder.add(TEXTURE, "");
    }

    public static void setTexture(ZombieEntity zombie, Identifier texture) {
        Identifier tex = texture != null ? texture : DEFAULT_TEXTURE;
        zombie.getDataTracker().set(TEXTURE, tex.toString());
    }

    public static Identifier getTexture(ZombieEntity zombie) {
        String id = zombie.getDataTracker().get(TEXTURE);
        if (id == null || id.isEmpty()) return null;
        return Identifier.tryParse(id);
    }

    /** Enregistre un gobelin côté serveur (Maps persistées) et synchronise sa texture. */
    public static void register(ZombieEntity zombie, Identifier texture) {
        Identifier tex = texture != null ? texture : DEFAULT_TEXTURE;
        DungeonMod.customZombies.add(zombie.getUuid());
        DungeonMod.zombieTextures.put(zombie.getUuid(), tex);
        setTexture(zombie, tex);
    }
}
