package com.dungeonmod.gameplay;

import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import java.util.*;
import static com.dungeonmod.DungeonMod.*;
import static com.dungeonmod.gameplay.ItemChecks.*;
import static com.dungeonmod.gameplay.ArmorEffects.*;
import static com.dungeonmod.gameplay.CombatTimers.*;

public final class ItemChecks {
    private ItemChecks() {}


    public static boolean canThrow(ServerPlayerEntity player) {
        return !com.dungeonmod.item.EpeeBlockData.get(player).isOnCooldown();
    }

    public static boolean isFlask(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (!stack.isOf(Items.GLASS_BOTTLE) && !stack.isOf(Items.POTION)) return false;
        if (!stack.contains(DataComponentTypes.CUSTOM_NAME)) return false;
        String name = stack.get(DataComponentTypes.CUSTOM_NAME).getString();
        return name.contains("Fiole");
    }

    public static boolean isApple(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (!stack.isOf(Items.APPLE)) return false;
        if (!stack.contains(DataComponentTypes.CUSTOM_NAME)) return false;
        String name = stack.get(DataComponentTypes.CUSTOM_NAME).getString();
        return name.contains("Pomme rouge");
    }

    public static boolean isPotato(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (!stack.isOf(Items.POISONOUS_POTATO)) return false;
        if (!stack.contains(DataComponentTypes.CUSTOM_NAME)) return false;
        String name = stack.get(DataComponentTypes.CUSTOM_NAME).getString();
        return name.contains("Patate douce");
    }

    public static boolean isSteak(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (!stack.isOf(Items.BEEF)) return false;
        if (!stack.contains(DataComponentTypes.CUSTOM_NAME)) return false;
        String name = stack.get(DataComponentTypes.CUSTOM_NAME).getString();
        return name.contains("Steack cru");
    }

    public static boolean isGoblinMeat(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (!stack.isOf(Items.BEEF) && !stack.isOf(Items.COOKED_BEEF)) return false;
        if (!stack.contains(DataComponentTypes.CUSTOM_NAME)) return false;
        String name = stack.get(DataComponentTypes.CUSTOM_NAME).getString();
        return name.contains("Chair de gobelin");
    }

    public static boolean hasGloutonChestplate(PlayerEntity player) {
        if (player == null) return false;
        ItemStack chest = player.getInventory().getArmorStack(2);
        if (chest.isEmpty() || !chest.isOf(Items.LEATHER_CHESTPLATE)) return false;
        if (!chest.contains(DataComponentTypes.CUSTOM_NAME)) return false;
        return chest.get(DataComponentTypes.CUSTOM_NAME).getString().contains("Plastron du glouton");
    }

    public static boolean isCompasRepare(ItemStack stack) {
        if (stack.isEmpty() || !stack.isOf(Items.COMPASS)) return false;
        if (!stack.contains(DataComponentTypes.CUSTOM_NAME)) return false;
        String name = stack.get(DataComponentTypes.CUSTOM_NAME).getString();
        return name.contains("Compas réparé") || name.contains("Boussole réparée");
    }

    public static boolean isBiere(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (!stack.isOf(Items.POTION) && !stack.isOf(Items.HONEY_BOTTLE)) return false;
        if (!stack.contains(DataComponentTypes.CUSTOM_NAME)) return false;
        String name = stack.get(DataComponentTypes.CUSTOM_NAME).getString();
        return name.contains("Bière");
    }

    public static boolean isEgg(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (!stack.isOf(Items.STICK)) return false;
        if (!stack.contains(DataComponentTypes.CUSTOM_NAME)) return false;
        String name = stack.get(DataComponentTypes.CUSTOM_NAME).getString();
        return name.contains("Oeuf");
    }

    public static boolean isBaton(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (!stack.isOf(Items.STICK)) return false;
        if (!stack.contains(DataComponentTypes.CUSTOM_NAME)) return false;
        String name = stack.get(DataComponentTypes.CUSTOM_NAME).getString();
        return name.contains("Bâton");
    }

    public static boolean isCaillou(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (!stack.isOf(Items.SNOWBALL)) return false;
        if (!stack.contains(DataComponentTypes.CUSTOM_NAME)) return false;
        String name = stack.get(DataComponentTypes.CUSTOM_NAME).getString();
        return name.contains("Caillou");
    }

    public static boolean isKey(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (!stack.isOf(Items.TRIAL_KEY)) return false;
        if (!stack.contains(DataComponentTypes.CUSTOM_NAME)) return false;
        String name = stack.get(DataComponentTypes.CUSTOM_NAME).getString();
        return name.contains("Clé");
    }

    public static boolean isDentDeLoup(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (!stack.isOf(Items.STICK)) return false;
        if (!stack.contains(DataComponentTypes.CUSTOM_NAME)) return false;
        String name = stack.get(DataComponentTypes.CUSTOM_NAME).getString();
        return name.contains("Dent de loup");
    }

    public static boolean isWhiteKey(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (!stack.isOf(Items.TRIAL_KEY)) return false;
        if (!stack.contains(DataComponentTypes.CUSTOM_NAME)) return false;
        String name = stack.get(DataComponentTypes.CUSTOM_NAME).getString();
        return name.contains("Clé blanche");
    }

    public static boolean isOs(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (!stack.isOf(Items.BONE)) return false;
        if (!stack.contains(DataComponentTypes.CUSTOM_NAME)) return false;
        String name = stack.get(DataComponentTypes.CUSTOM_NAME).getString();
        return name.contains("Os");
    }

    public static boolean isHeart(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (!stack.isOf(Items.HEART_OF_THE_SEA)) return false;
        if (!stack.contains(DataComponentTypes.CUSTOM_NAME)) return false;
        String name = stack.get(DataComponentTypes.CUSTOM_NAME).getString();
        return name.contains("Coeur");
    }

    public static Identifier getTextureForEgg(ItemStack stack) {
        String name = stack.get(DataComponentTypes.CUSTOM_NAME).getString();
        if (name.contains("gobelin 1")) return TEXTURE_GOBELIN_1;
        if (name.contains("gobelin 2")) return TEXTURE_GOBELIN_2;
        if (name.contains("lanceur")) return TEXTURE_GOBELIN_2;
        return null;
    }

    public static boolean isBlessedFlask(ItemStack stack) {
        // Creative/ModItems = POTION ; transform fontaine = GLASS_BOTTLE
        if (stack.isEmpty()) return false;
        if (!stack.isOf(Items.GLASS_BOTTLE) && !stack.isOf(Items.POTION)) return false;
        if (!stack.contains(DataComponentTypes.CUSTOM_NAME)) return false;
        return stack.get(DataComponentTypes.CUSTOM_NAME).getString().contains("Fiole d'eau bénite");
    }

    public static boolean isNearWater(World world, BlockPos pos) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos check = pos.add(dx, dy, dz);
                    if (world.getFluidState(check).isOf(net.minecraft.fluid.Fluids.WATER)) return true;
                    if (world.getBlockState(check).isOf(net.minecraft.block.Blocks.WATER)) return true;
                }
            }
        }
        return false;
    }

    public static BlockPos findWaterPos(World world, BlockPos pos) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos check = pos.add(dx, dy, dz);
                    if (world.getFluidState(check).isOf(net.minecraft.fluid.Fluids.WATER)) return check;
                    if (world.getBlockState(check).isOf(net.minecraft.block.Blocks.WATER)) return check;
                }
            }
        }
        return pos;
    }

    public static LoreComponent flaskLore(String... lines) {
        java.util.List<Text> lore = new java.util.ArrayList<>();
        for (String line : lines) lore.add(Text.literal(line));
        return new LoreComponent(lore);
    }

    public static void transformFlaskToBlessed(PlayerEntity player, Hand hand, ItemStack stack) {
        ItemStack blessed = new ItemStack(Items.GLASS_BOTTLE);
        blessed.set(DataComponentTypes.CUSTOM_NAME, Text.literal(FLASK_BLESSED_NAME));
        blessed.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "fiole_benite"));
        blessed.set(DataComponentTypes.LORE, flaskLore("§7Une eau bénite.", "§7Régénère 0,5 coeur/s pendant 8s."));
        player.setStackInHand(hand, blessed);
    }

    public static void transformFlaskToNormal(PlayerEntity player, Hand hand, ItemStack stack) {
        ItemStack normal = new ItemStack(Items.GLASS_BOTTLE);
        normal.set(DataComponentTypes.CUSTOM_NAME, Text.literal(FLASK_NAME));
        normal.set(DataComponentTypes.LORE, flaskLore("§7Une fiole banale.", "§7Peut contenir de l'eau."));
        player.setStackInHand(hand, normal);
    }

    public static ItemStack createFlask() {
        ItemStack stack = new ItemStack(Items.GLASS_BOTTLE);
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(FLASK_NAME));
        stack.set(DataComponentTypes.LORE, flaskLore("§7Une fiole banale.", "§7Peut contenir de l'eau."));
        return stack;
    }
}
