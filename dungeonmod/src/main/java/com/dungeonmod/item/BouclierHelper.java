package com.dungeonmod.item;

import com.dungeonmod.util.CustomItemName;
import net.minecraft.item.ItemStack;

/** Détection du bouclier de squelette (item custom `bouclier`). */
public final class BouclierHelper {
    private BouclierHelper() {}

    public static boolean isBouclier(ItemStack stack) {
        return CustomItemName.is(stack, "bouclier");
    }
}
