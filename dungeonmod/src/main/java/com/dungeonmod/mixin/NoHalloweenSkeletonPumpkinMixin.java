package com.dungeonmod.mixin;

import net.minecraft.entity.EntityData;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.AbstractSkeletonEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.time.LocalDate;

/** Empêche les squelettes de recevoir une citrouille d'Halloween le 31 octobre. */
@Mixin(AbstractSkeletonEntity.class)
public class NoHalloweenSkeletonPumpkinMixin {

    @Inject(method = "initialize", at = @At("RETURN"))
    private void dungeonmod$stripHalloweenPumpkin(ServerWorldAccess world, LocalDifficulty difficulty,
                                                  SpawnReason spawnReason, EntityData entityData,
                                                  CallbackInfoReturnable<EntityData> cir) {
        LocalDate date = LocalDate.now();
        if (date.getMonthValue() != 10 || date.getDayOfMonth() != 31) return;
        LivingEntity self = (LivingEntity) (Object) this;
        ItemStack head = self.getEquippedStack(EquipmentSlot.HEAD);
        if (head.isOf(Items.CARVED_PUMPKIN) || head.isOf(Items.JACK_O_LANTERN)) {
            self.equipStack(EquipmentSlot.HEAD, ItemStack.EMPTY);
        }
    }
}
