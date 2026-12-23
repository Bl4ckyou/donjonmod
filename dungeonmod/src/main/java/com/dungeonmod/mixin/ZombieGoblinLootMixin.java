package com.dungeonmod.mixin;

import com.dungeonmod.DungeonMod;
import com.dungeonmod.loot.DungeonLoot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public class ZombieGoblinLootMixin {

    @Inject(method = "onDeath(Lnet/minecraft/entity/damage/DamageSource;)V", at = @At("HEAD"))
    private void onDeathDropGoblinLoot(DamageSource source, CallbackInfo ci) {
        LivingEntity entity = (LivingEntity)(Object)this;
        if (entity.getWorld().isClient()) return;

        // Couronne gobeline : tous les ennemis vaincus par son porteur peuvent lâcher
        // un denier (les gobelins comptent aussi, en plus de leur butin habituel).
        if (entity.getWorld() instanceof net.minecraft.server.world.ServerWorld sw) {
            com.dungeonmod.gameplay.GoblinCrown.tryDropDenier(sw, entity, source);
        }

        if (!(entity instanceof ZombieEntity zombie)) return;
        boolean isCustom = DungeonMod.customZombies.contains(zombie.getUuid());
        if (isCustom) {
            // Compteur global de kills (5 requis pour le buff d'ancre)
            DungeonMod.goblinKillCount++;
            // Track la position de mort pour le respawn (true = lanceur)
            net.minecraft.util.math.BlockPos spawnPos = DungeonMod.zombieSpawns.get(zombie.getUuid());
            if (spawnPos != null) {
                boolean isThrower = zombie instanceof com.dungeonmod.entity.StoneThrowerGoblinEntity;
                DungeonMod.deadGoblins.put(spawnPos, isThrower);
            }

            var items = DungeonLoot.rollMobLoot(new java.util.Random());
            if (items.isEmpty()) return;
            Vec3d pos = zombie.getPos();
            for (ItemStack stack : items) {
                ItemEntity item = new ItemEntity(zombie.getWorld(),
                    pos.x, pos.y + 0.5, pos.z, stack);
                item.setVelocity(
                    (zombie.getWorld().random.nextDouble() - 0.5) * 0.2,
                    0.2,
                    (zombie.getWorld().random.nextDouble() - 0.5) * 0.2);
                zombie.getWorld().spawnEntity(item);
            }
        }
    }
}
