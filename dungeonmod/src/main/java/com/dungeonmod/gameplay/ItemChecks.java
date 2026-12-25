package com.dungeonmod.gameplay;

import com.dungeonmod.util.CustomItemName;

import net.minecraft.block.Blocks;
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
        return CustomItemName.is(stack, "fiole") || CustomItemName.is(stack, "fiole_benite")
            || CustomItemName.isNamedAny(stack, "Fiole", Items.GLASS_BOTTLE, Items.POTION);
    }

    public static boolean isApple(ItemStack stack) {
        return CustomItemName.is(stack, "pomme_rouge");
    }

    public static boolean isPotato(ItemStack stack) {
        return CustomItemName.is(stack, "patate_douce");
    }

    public static boolean isSteak(ItemStack stack) {
        return CustomItemName.is(stack, "steack_cru");
    }

    public static boolean isGoblinMeat(ItemStack stack) {
        return CustomItemName.is(stack, "chair_gobelin_crue")
            || CustomItemName.is(stack, "chair_gobelin_cuite")
            || CustomItemName.isNamedAny(stack, "Chair de gobelin", Items.BEEF, Items.COOKED_BEEF);
    }

    public static boolean hasGloutonChestplate(PlayerEntity player) {
        return CustomItemName.wears(player, 2, "plastron_glouton");
    }

    public static boolean isCompasRepare(ItemStack stack) {
        return CustomItemName.is(stack, "compas_repare")
            || CustomItemName.isNamed(stack, Items.COMPASS, "Boussole réparée");
    }

    public static boolean isBiere(ItemStack stack) {
        return CustomItemName.is(stack, "biere_brune") || CustomItemName.is(stack, "biere_viking")
            || CustomItemName.isNamedAny(stack, "Bière", Items.POTION, Items.HONEY_BOTTLE);
    }

    public static boolean isEgg(ItemStack stack) {
        return CustomItemName.is(stack, "oeuf_zombie")
            || CustomItemName.is(stack, "oeuf_gobelin_1")
            || CustomItemName.is(stack, "oeuf_gobelin_2")
            || CustomItemName.is(stack, "oeuf_lanceur_gobelin")
            || CustomItemName.is(stack, "oeuf_ogre")
            || CustomItemName.isNamed(stack, Items.STICK, "Oeuf");
    }

    public static boolean isBaton(ItemStack stack) {
        return CustomItemName.is(stack, "baton") || CustomItemName.isNamed(stack, Items.STICK, "Bâton");
    }

    public static boolean isCaillou(ItemStack stack) {
        return CustomItemName.is(stack, "caillou");
    }

    public static boolean isKey(ItemStack stack) {
        // La clé blanche est volontairement réservée à la porte pale du jardin, pas aux portes en fer.
        if (isWhiteKey(stack)) return false;
        return CustomItemName.is(stack, "cle")
            || CustomItemName.isNamed(stack, Items.TRIAL_KEY, "Clé");
    }

    public static boolean isDentDeLoup(ItemStack stack) {
        return CustomItemName.is(stack, "dent_de_loup");
    }

    public static boolean isWhiteKey(ItemStack stack) {
        return CustomItemName.is(stack, "cle_blanche") || CustomItemName.isNamed(stack, Items.TRIAL_KEY, "Clé blanche");
    }

    public static boolean isOs(ItemStack stack) {
        return CustomItemName.is(stack, "os");
    }

    public static boolean isHeart(ItemStack stack) {
        return CustomItemName.is(stack, "coeur");
    }

    public static Identifier getTextureForEgg(ItemStack stack) {
        Identifier id = CustomItemName.idOf(stack);
        if (id != null) {
            return switch (id.getPath()) {
                case "oeuf_gobelin_1" -> TEXTURE_GOBELIN_1;
                case "oeuf_gobelin_2", "oeuf_lanceur_gobelin" -> TEXTURE_GOBELIN_2;
                default -> null;
            };
        }
        // Anciens stacks sans composant : fallback par nom.
        String name = CustomItemName.nameOf(stack);
        if (name.contains("gobelin 1")) return TEXTURE_GOBELIN_1;
        if (name.contains("gobelin 2") || name.contains("lanceur")) return TEXTURE_GOBELIN_2;
        return null;
    }

    public static boolean isBlessedFlask(ItemStack stack) {
        // Creative/ModItems = POTION ; transform fontaine = GLASS_BOTTLE
        return CustomItemName.is(stack, "fiole_benite")
            || CustomItemName.isNamedAny(stack, "Fiole d'eau bénite", Items.GLASS_BOTTLE, Items.POTION);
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
        player.setStackInHand(hand, com.dungeonmod.ModItems.get("fiole_benite").createStack());
    }

    public static void transformFlaskToNormal(PlayerEntity player, Hand hand, ItemStack stack) {
        player.setStackInHand(hand, createFlask());
    }

    public static ItemStack createFlask() {
        return com.dungeonmod.ModItems.get("fiole").createStack();
    }
}
