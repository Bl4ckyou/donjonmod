package com.dungeonmod.item;

import com.dungeonmod.util.CustomItemName;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.UUID;

/** État du combo de la Hache en fer, nettoyé à la déconnexion et à l'arrêt du serveur. */
public final class HacheComboData {

    private static final float[] DAMAGES = {2.0f, 3.0f, 5.0f, 11.0f};
    private static boolean processing = false;

    private HacheComboData() {}

    public record Hit(float damage, int comboIndex) {}

    public static boolean isProcessing() { return processing; }
    public static void setProcessing(boolean value) { processing = value; }

    public static boolean isHache(PlayerEntity player) {
        return CustomItemName.is(player.getMainHandStack(), "hache_fer");
    }

    public static Hit nextHit(PlayerEntity player, Entity target) {
        var state = com.dungeonmod.gameplay.PlayerModState.of(player);
        UUID t = target.getUuid();
        int combo = (state.hacheTarget != null && state.hacheTarget.equals(t)) ? state.hacheCombo : 0;
        int index = Math.min(combo, 3);
        state.hacheTarget = t;
        state.hacheCombo = Math.min(combo + 1, 3);
        return new Hit(DAMAGES[index], index);
    }
}
