package com.dungeonmod.item;

import com.dungeonmod.util.CustomItemName;

import net.minecraft.item.Items;
import net.minecraft.item.ItemStack;

public class LanceHelper {

    public static boolean isLance(ItemStack stack) {
        return CustomItemName.isNamed(stack, Items.TRIDENT, "Lance");
    }
}
