package com.dungeonmod.item;

import com.dungeonmod.util.CustomItemName;

import net.minecraft.item.Items;
import net.minecraft.item.ItemStack;

public class TorcheHelper {

    public static boolean isTorche(ItemStack stack) {
        return CustomItemName.isNamed(stack, Items.STICK, "Torche");
    }
}
