package com.dungeonmod.item;

import net.minecraft.entity.player.PlayerEntity;
import java.util.*;

public class DagueParryData {
    public static boolean isActive(PlayerEntity player) {
        return com.dungeonmod.gameplay.PlayerModState.of(player).dagueParry;
    }

    public static void setActive(PlayerEntity player, boolean active) {
        com.dungeonmod.gameplay.PlayerModState.of(player).dagueParry = active;
    }

    /** Anti-spam du toggle de parade (400 ms). */
    public static boolean canToggle(PlayerEntity player) {
        var state = com.dungeonmod.gameplay.PlayerModState.of(player);
        long now = System.currentTimeMillis();
        if (state.dagueLastToggle != 0L && now - state.dagueLastToggle < 400) return false;
        state.dagueLastToggle = now;
        return true;
    }
}
