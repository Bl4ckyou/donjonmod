package com.dungeonmod.util;

import com.dungeonmod.DungeonMod;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.util.Identifier;

/**
 * Enregistrement des gobelins du mod. Les modèles/textures sont désormais
 * portés par les renderers GeckoLib dédiés (GoblinRenderer) : il ne reste ici
 * que le suivi UUID (butin, respawn d'ancre, buffs) et la compatibilité des
 * anciennes sauvegardes de texture.
 */
public final class GoblinSkins {
    private GoblinSkins() {}

    /** Enregistre un gobelin côté serveur dans les Maps persistées. */
    public static void register(ZombieEntity zombie, Identifier texture) {
        DungeonMod.customZombies.add(zombie.getUuid());
        if (texture != null) DungeonMod.zombieTextures.put(zombie.getUuid(), texture);
    }
}
