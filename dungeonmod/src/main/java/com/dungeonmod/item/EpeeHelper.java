package com.dungeonmod.item;

import com.dungeonmod.util.CustomItemName;

import net.minecraft.item.ItemStack;

public class EpeeHelper {

    public static boolean isEpee(ItemStack stack) {
        return CustomItemName.is(stack, "epee");
    }
}
