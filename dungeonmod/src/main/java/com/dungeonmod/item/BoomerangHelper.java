package com.dungeonmod.item;

import com.dungeonmod.util.CustomItemName;

import com.dungeonmod.entity.BoomerangEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

public class BoomerangHelper {

    public static boolean isBoomerang(ItemStack stack) {
        return CustomItemName.is(stack, "boomerang");
    }

    public static void throwBoomerang(ServerPlayerEntity player, ItemStack stack) {
        var world = (ServerWorld) player.getWorld();
        var boomerang = new BoomerangEntity(world, player, stack.copyWithCount(1));
        // Trajectoire horizontale : on ignore le pitch (viser le sol/ciel ne doit
        // pas enterrer le boomerang).
        Vec3d look = player.getRotationVec(1.0f);
        Vec3d flat = new Vec3d(look.x, 0, look.z);
        if (flat.lengthSquared() < 1e-6) flat = new Vec3d(0, 0, 1);
        Vec3d vel = flat.normalize().multiply(0.5);
        boomerang.setVelocity(vel);
        world.spawnEntity(boomerang);

        if (!player.isCreative()) {
            stack.decrement(1);
        }
    }
}
