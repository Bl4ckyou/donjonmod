package com.dungeonmod.item;

import com.dungeonmod.util.CustomItemName;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.SnowballEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import java.util.*;

public class BaguetteData {
    public static void applyIceDot(net.minecraft.entity.Entity target, long durationMs) {
        com.dungeonmod.gameplay.EntityEffects.setIceDot(target, System.currentTimeMillis() + durationMs);
    }

    public static boolean hasActiveDarkDot(net.minecraft.entity.Entity target) {
        Long until = com.dungeonmod.gameplay.EntityEffects.getDarkUntil(target);
        return until != null && until > System.currentTimeMillis();
    }

    public static void applyDarkDot(net.minecraft.entity.Entity target, long durationMs) {
        com.dungeonmod.gameplay.EntityEffects.setDarkDot(target, System.currentTimeMillis() + durationMs);
    }

    public static void setDarkLink(PlayerEntity player, UUID target, long durationMs) {
        com.dungeonmod.gameplay.PlayerModState.of(player).darkLink =
            new java.util.AbstractMap.SimpleEntry<>(target, System.currentTimeMillis() + durationMs);
    }

    public static java.util.AbstractMap.SimpleEntry<UUID, Long> getDarkLink(PlayerEntity player) {
        return com.dungeonmod.gameplay.PlayerModState.of(player).darkLink;
    }

    public static void clearDarkLink(PlayerEntity player) {
        com.dungeonmod.gameplay.PlayerModState.of(player).darkLink = null;
    }

    public static void resetCooldown(PlayerEntity player) {
        com.dungeonmod.gameplay.PlayerModState.of(player).baguetteCooldown = System.currentTimeMillis();
    }

    public static boolean isOnCooldown(PlayerEntity player) {
        long last = com.dungeonmod.gameplay.PlayerModState.of(player).baguetteCooldown;
        return last != 0L && System.currentTimeMillis() - last < 1000;
    }

    public static boolean isBaguette(ItemStack stack) {
        return CustomItemName.is(stack, "baguette_feu")
            || CustomItemName.is(stack, "baguette_glace")
            || CustomItemName.is(stack, "baguette_sombre")
            || CustomItemName.isNamed(stack, Items.STICK, "Baguette");
    }

    public static String getWandType(ItemStack stack) {
        if (CustomItemName.is(stack, "baguette_glace")) return "glace";
        if (CustomItemName.is(stack, "baguette_sombre")) return "sombre";
        if (CustomItemName.is(stack, "baguette_feu")) return "feu";
        // Fallback ancien format par nom
        String name = CustomItemName.nameOf(stack);
        if (name.contains("glace")) return "glace";
        if (name.contains("sombre")) return "sombre";
        return "feu";
    }

    public static void setWandType(ItemStack stack, String type) {
        String name = type.equals("glace") ? "Baguette de glace" : type.equals("sombre") ? "Baguette sombre" : "Baguette de feu";
        // Met à jour l'identifiant logique : sinon getWandType() relit l'ancien id
        // (ex. baguette_feu) et la baguette transformée retirait toujours du feu.
        String normType = type.equals("glace") || type.equals("sombre") ? type : "feu";
        stack.set(CustomItemComponents.CUSTOM_ITEM_ID, Identifier.of("dungeonmod", "baguette_" + normType));
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(name));
        // Le contenu du tooltip est fourni par ItemTooltips (deux pages) ; plus de lore coloré stocké.
        stack.remove(DataComponentTypes.LORE);
    }

    public static void setWandModel(ItemStack stack, String type) {
        String model = type.equals("glace") ? "baguette_glace" : type.equals("sombre") ? "baguette_sombre" : "baguette_feu";
        stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", model));
    }

    public static boolean hasRune(ItemStack stack, String type) {
        var comp = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (comp == null) return false;
        String runes = comp.copyNbt().getString("runes");
        if (runes.isEmpty()) return false;
        for (String token : runes.split(",")) {
            if (token.equals(type)) return true;
        }
        return false;
    }

    /** Applique une rune ; retourne false (sans consommer) si elle est déjà présente. */
    public static boolean appliquerRune(ItemStack wand, String runeType, PlayerEntity player) {
        if (hasRune(wand, runeType)) {
            player.sendMessage(Text.literal("§eCette rune est déjà appliquée."), true);
            return false;
        }
        var comp = wand.get(DataComponentTypes.CUSTOM_DATA);
        net.minecraft.nbt.NbtCompound nbt = comp != null ? comp.copyNbt() : new net.minecraft.nbt.NbtCompound();
        String runes = nbt.getString("runes");
        runes = runes.isEmpty() ? runeType : runes + "," + runeType;
        nbt.putString("runes", runes);
        wand.set(DataComponentTypes.CUSTOM_DATA, net.minecraft.component.type.NbtComponent.of(nbt));
        // Transformation immédiate dans la forme correspondant à la rune
        String targetType = runeType.equals("dark") ? "sombre" : runeType.equals("ice") ? "glace" : "feu";
        setWandType(wand, targetType);
        setWandModel(wand, targetType);
        player.sendMessage(Text.literal("§aRune appliquée !"), true);
        return true;
    }

    public static String getRuneType(ItemStack stack) {
        if (CustomItemName.is(stack, "rune_sombre")) return "dark";
        if (CustomItemName.is(stack, "rune_glace")) return "ice";
        String name = CustomItemName.nameOf(stack);
        if (name.contains("Rune sombre")) return "dark";
        if (name.contains("Rune de glace")) return "ice";
        return null;
    }

    // Appelé depuis le SERVEUR (multiplayer) pour tirer sur entité
    public static void tryWandAttackServer(PlayerEntity player) {
        long now = System.currentTimeMillis();
        if (isOnCooldown(player)) return;

        ItemStack stack = player.getMainHandStack();
        if (!isBaguette(stack)) return;
        if (!(player.getWorld() instanceof ServerWorld sw)) return;

        String type = getWandType(stack);
        var snowball = new SnowballEntity(sw, player, createProjectileStack(type));
        snowball.setVelocity(player, player.getPitch(), player.getYaw(), 0.0f, 2.0f, 0.0f);
        if (type.equals("feu")) {
            snowball.setOnFireFor(100.0F);
            snowball.setFireTicks(2000);
        }
        sw.spawnEntity(snowball);
        com.dungeonmod.gameplay.PlayerModState.of(player).baguetteCooldown = now;
    }

    private static ItemStack createProjectileStack(String type) {
        ItemStack proj;
        if (type.equals("feu")) proj = new ItemStack(Items.FIRE_CHARGE);
        else if (type.equals("sombre")) {
            proj = new ItemStack(Items.ENDER_PEARL);
            proj.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "black_ender_pearl"));
        }
        else proj = new ItemStack(Items.SNOWBALL);
        String name = type.equals("glace") ? "Boule de glace" : type.equals("sombre") ? "Boule sombre" : "Boule de feu";
        proj.set(DataComponentTypes.CUSTOM_NAME, Text.literal(name));
        proj.set(CustomItemComponents.PROJECTILE_KIND, type);
        return proj;
    }
}
