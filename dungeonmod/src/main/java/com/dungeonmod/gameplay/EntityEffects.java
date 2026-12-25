package com.dungeonmod.gameplay;

import com.dungeonmod.DungeonMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;

/** Effets temporaires portés par une entité (DOT, étourdissement, immunité grappin). */
public final class EntityEffects {

    private EntityEffects() {}

    private static final AttachmentType<Long> ICE_DOT_UNTIL = AttachmentRegistry.create(
        Identifier.of(DungeonMod.MOD_ID, "ice_dot_until"));
    private static final AttachmentType<Long> ICE_LAST_DAMAGE = AttachmentRegistry.create(
        Identifier.of(DungeonMod.MOD_ID, "ice_last_damage"));
    private static final AttachmentType<Long> DARK_DOT_UNTIL = AttachmentRegistry.create(
        Identifier.of(DungeonMod.MOD_ID, "dark_dot_until"));
    private static final AttachmentType<Long> DARK_LAST_DAMAGE = AttachmentRegistry.create(
        Identifier.of(DungeonMod.MOD_ID, "dark_last_damage"));
    private static final AttachmentType<Long> STUNNED = AttachmentRegistry.create(
        Identifier.of(DungeonMod.MOD_ID, "stunned"));
    /** Durée d'étourdissement (2 s), indépendante des autres sources de Slowness. */
    public static final long STUN_DURATION_MS = 2000L;
    private static final AttachmentType<Long> ANCRE_IMMUNE_UNTIL = AttachmentRegistry.create(
        Identifier.of(DungeonMod.MOD_ID, "ancre_immune_until"));

    private static <T> T get(Entity entity, AttachmentType<T> type) {
        return ((AttachmentTarget) (Object) entity).getAttached(type);
    }

    private static <T> void set(Entity entity, AttachmentType<T> type, T value) {
        ((AttachmentTarget) (Object) entity).setAttached(type, value);
    }

    private static <T> void remove(Entity entity, AttachmentType<T> type) {
        ((AttachmentTarget) (Object) entity).removeAttached(type);
    }

    public static Long getIceUntil(Entity e) { return get(e, ICE_DOT_UNTIL); }
    public static Long getIceLastDamage(Entity e) { return get(e, ICE_LAST_DAMAGE); }
    public static void setIceDot(Entity e, long until) { set(e, ICE_DOT_UNTIL, until); }
    public static void setIceLastDamage(Entity e, long t) { set(e, ICE_LAST_DAMAGE, t); }
    public static void clearIceDot(Entity e) { remove(e, ICE_DOT_UNTIL); remove(e, ICE_LAST_DAMAGE); }

    public static Long getDarkUntil(Entity e) { return get(e, DARK_DOT_UNTIL); }
    public static Long getDarkLastDamage(Entity e) { return get(e, DARK_LAST_DAMAGE); }
    public static void setDarkDot(Entity e, long until) { set(e, DARK_DOT_UNTIL, until); }
    public static void setDarkLastDamage(Entity e, long t) { set(e, DARK_LAST_DAMAGE, t); }
    public static void clearDarkDot(Entity e) { remove(e, DARK_DOT_UNTIL); remove(e, DARK_LAST_DAMAGE); }

    public static boolean isStunned(Entity e) {
        Long until = get(e, STUNNED);
        if (until == null) return false;
        if (System.currentTimeMillis() >= until) {
            remove(e, STUNNED);
            return false;
        }
        return true;
    }
    public static void setStunned(Entity e) { set(e, STUNNED, System.currentTimeMillis() + STUN_DURATION_MS); }
    public static void clearStunned(Entity e) { remove(e, STUNNED); }

    public static boolean isImmuneTo(Entity attacker, long nowMs) {
        Long until = get(attacker, ANCRE_IMMUNE_UNTIL);
        if (until == null) return false;
        if (nowMs >= until) {
            remove(attacker, ANCRE_IMMUNE_UNTIL);
            return false;
        }
        return true;
    }
    public static void setAncreImmune(Entity e, long until) { set(e, ANCRE_IMMUNE_UNTIL, until); }
}
