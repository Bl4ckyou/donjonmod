package com.dungeonmod.item;

import com.dungeonmod.util.CustomItemName;

import net.minecraft.item.Items;
import net.minecraft.item.ItemStack;

public class EpeeHelper {

    public static boolean isEpee(ItemStack stack) {
        return CustomItemName.isNamed(stack, Items.STONE_SWORD, "Epée");
    }
}
