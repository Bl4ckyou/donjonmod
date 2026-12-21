package com.dungeonmod.item;

import com.dungeonmod.util.CustomItemName;

import net.minecraft.item.ItemStack;

public class TorcheHelper {

    public static boolean isTorche(ItemStack stack) {
        return CustomItemName.is(stack, "torche");
    }
}
