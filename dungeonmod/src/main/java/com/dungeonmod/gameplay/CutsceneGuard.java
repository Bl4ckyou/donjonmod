package com.dungeonmod.gameplay;

import com.dungeonmod.entity.GoblinKingCutscene;
import com.dungeonmod.entity.MinotaurCutscene;
import com.dungeonmod.entity.boss.CyclopsCutscene;
import com.dungeonmod.worldgen.SkeletonCampEncounter;
import net.minecraft.server.network.ServerPlayerEntity;

/** Protège les joueurs de tout dégât pendant n'importe quelle cinématique du mod. */
public final class CutsceneGuard {
    private CutsceneGuard() {}

    public static boolean isProtected(ServerPlayerEntity player) {
        if (player == null) return false;
        return CyclopsCutscene.isPlayerActive(player)
            || MinotaurCutscene.isPlayerActive(player)
            || com.dungeonmod.entity.AraigneeCutscene.isPlayerActive(player)
            || GoblinKingCutscene.isPlayerActive(player)
            || SkeletonCampEncounter.isPlayerInCutscene(player);
    }
}
