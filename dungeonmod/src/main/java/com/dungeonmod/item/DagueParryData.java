package com.dungeonmod.item;

import net.minecraft.entity.player.PlayerEntity;
import java.util.*;

public class DagueParryData {
    private static final Set<UUID> activeParry = new HashSet<>();
    private static final Map<UUID, Long> lastToggle = new HashMap<>();

    public static boolean isActive(PlayerEntity player) {
        return activeParry.contains(player.getUuid());
    }

    public static void setActive(PlayerEntity player, boolean active) {
        if (active) activeParry.add(player.getUuid());
        else activeParry.remove(player.getUuid());
    }

    /** Anti-spam du toggle de parade (400 ms). */
    public static boolean canToggle(PlayerEntity player) {
        long now = System.currentTimeMillis();
        Long last = lastToggle.get(player.getUuid());
        if (last != null && now - last < 400) return false;
        lastToggle.put(player.getUuid(), now);
        return true;
    }

    public static void clearPlayer(UUID uuid) {
        activeParry.remove(uuid);
        lastToggle.remove(uuid);
    }

    public static void clearAll() {
        activeParry.clear();
        lastToggle.clear();
    }
}
