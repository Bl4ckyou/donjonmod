package com.dungeonmod.item;

import net.minecraft.server.network.ServerPlayerEntity;
import java.util.*;

public class CraftingHelper {

    public static boolean wasJustCrafted(ServerPlayerEntity player) {
        long t = com.dungeonmod.gameplay.PlayerModState.of(player).justCraftedAt;
        return t != 0L && System.currentTimeMillis() - t <= 1000;
    }

    public static void markCrafted(ServerPlayerEntity player) {
        com.dungeonmod.gameplay.PlayerModState.of(player).justCraftedAt = System.currentTimeMillis();
    }
}
