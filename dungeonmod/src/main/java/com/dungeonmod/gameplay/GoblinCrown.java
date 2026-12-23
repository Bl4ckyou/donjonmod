package com.dungeonmod.gameplay;

import com.dungeonmod.ModItems;
import com.dungeonmod.entity.GoblinMinibossEntity;
import com.dungeonmod.entity.MinotaurEntity;
import com.dungeonmod.entity.OgreEntity;
import com.dungeonmod.util.CustomItemName;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

/**
 * Couronne gobeline : casque en or lâché par le Roi Gobelin.
 * <ul>
 *   <li>les gobelins (normaux, lanceurs, Grands Gobelins) ne ciblent plus le porteur ;</li>
 *   <li>les ennemis vaincus par le porteur ont {@link #DENIER_DROP_CHANCE} de chance
 *       de lâcher un denier.</li>
 * </ul>
 */
public final class GoblinCrown {
    private GoblinCrown() {}

    public static final String ITEM_ID = "couronne_gobeline";
    public static final double DENIER_DROP_CHANCE = 0.25;

    public static boolean isWornBy(PlayerEntity player) {
        return CustomItemName.wears(player, 3, ITEM_ID);
    }

    public static boolean canDropDenier(LivingEntity entity) {
        return entity instanceof HostileEntity
            || entity instanceof GoblinMinibossEntity
            || entity instanceof MinotaurEntity
            || entity instanceof OgreEntity;
    }

    /** Appelé à la mort d'un ennemi : chance de denier si le tueur porte la couronne. */
    public static void tryDropDenier(ServerWorld world, LivingEntity dead, DamageSource source) {
        if (world == null || dead == null || source == null) return;
        PlayerEntity killer = null;
        if (source.getAttacker() instanceof PlayerEntity p) killer = p;
        else if (source.getSource() instanceof PlayerEntity p) killer = p;
        if (killer == null || !isWornBy(killer) || !canDropDenier(dead)) return;
        if (world.random.nextDouble() >= DENIER_DROP_CHANCE) return;
        var denier = ModItems.get("denier");
        if (denier == null) return;
        ItemStack stack = denier.createStack();
        Vec3d pos = dead.getPos();
        ItemEntity item = new ItemEntity(world, pos.x, pos.y + 0.5, pos.z, stack);
        item.setVelocity((world.random.nextDouble() - 0.5) * 0.25, 0.22, (world.random.nextDouble() - 0.5) * 0.25);
        world.spawnEntity(item);
    }
}
