package com.dungeonmod.item;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import java.util.*;

public class EpeeBlockData {

    public int blockedHits;
    public long lastBlockTime;
    public long cooldownEnd;

    public static EpeeBlockData get(PlayerEntity player) {
        return com.dungeonmod.gameplay.PlayerModState.of(player).epeeBlockData;
    }

    public boolean isOnCooldown() {
        return System.currentTimeMillis() < cooldownEnd;
    }

    public void startCooldown() {
        cooldownEnd = System.currentTimeMillis() + 1500;
        blockedHits = 0;
    }

    public boolean checkAndIncrement(PlayerEntity player, Vec3d toAttacker) {
        long now = System.currentTimeMillis();

        // Reset if more than 2s since last block
        if (now - lastBlockTime > 2000) {
            blockedHits = 0;
        }

        lastBlockTime = now;
        blockedHits++;

        // Un coup dans le dos casse la garde mais compte quand même dans le compteur/timer.
        Vec3d lookDir = player.getRotationVec(1.0f).normalize();
        if (toAttacker.dotProduct(lookDir) < 0) {
            return true; // break guard
        }

        // Check if 4 hits blocked
        return blockedHits >= 4;
    }
}
