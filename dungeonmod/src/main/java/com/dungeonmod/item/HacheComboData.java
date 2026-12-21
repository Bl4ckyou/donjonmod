package com.dungeonmod.item;

import com.dungeonmod.util.CustomItemName;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** État du combo de la Hache en fer, nettoyé à la déconnexion et à l'arrêt du serveur. */
public final class HacheComboData {

    private static final float[] DAMAGES = {2.0f, 3.0f, 5.0f, 11.0f};
    private static final Map<UUID, UUID> currentTargets = new HashMap<>();
    private static final Map<UUID, Integer> combos = new HashMap<>();
    private static boolean processing = false;

    private HacheComboData() {}

    public record Hit(float damage, int comboIndex) {}

    public static boolean isProcessing() { return processing; }
    public static void setProcessing(boolean value) { processing = value; }

    public static boolean isHache(PlayerEntity player) {
        return CustomItemName.isNamed(player.getMainHandStack(), Items.IRON_AXE, "Hache en fer");
    }

    public static Hit nextHit(PlayerEntity player, Entity target) {
        UUID p = player.getUuid();
        UUID t = target.getUuid();
        UUID previousTarget = currentTargets.get(p);
        int combo = combos.getOrDefault(p, 0);
        if (previousTarget == null || !previousTarget.equals(t)) combo = 0;
        int index = Math.min(combo, 3);
        currentTargets.put(p, t);
        combos.put(p, Math.min(combo + 1, 3));
        return new Hit(DAMAGES[index], index);
    }

    public static void clearPlayer(UUID uuid) {
        currentTargets.remove(uuid);
        combos.remove(uuid);
    }

    public static void clearAll() {
        currentTargets.clear();
        combos.clear();
        processing = false;
    }
}
