package com.dungeonmod.mixin;

import com.dungeonmod.DungeonMod;
import com.dungeonmod.gameplay.PlayerModState;
import com.dungeonmod.item.SacItem;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

/** Regroupe la persistance PV max / état donjon et la sauvegarde du Sac à la mort. */
@Mixin(ServerPlayerEntity.class)
public class ServerPlayerDataMixin {

    @Inject(method = "writeCustomDataToNbt", at = @At("TAIL"))
    private void onWriteNbt(NbtCompound nbt, CallbackInfo ci) {
        ServerPlayerEntity player = (ServerPlayerEntity) (Object) this;
        var attr = player.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (attr != null) {
            nbt.putDouble("dungeonmod_max_health", attr.getBaseValue());
        }
        PlayerModState state = PlayerModState.of(player);
        nbt.putBoolean("dungeonmod_in_dungeon", state.inDungeon);
        if (state.dungeonSavedMaxHealth != null) {
            nbt.putDouble("dungeonmod_saved_max_health", state.dungeonSavedMaxHealth);
        }
    }

    @Inject(method = "readCustomDataFromNbt", at = @At("TAIL"))
    private void onReadNbt(NbtCompound nbt, CallbackInfo ci) {
        if (!nbt.contains("dungeonmod_max_health") && !nbt.contains("dungeonmod_in_dungeon")) return;
        ServerPlayerEntity player = (ServerPlayerEntity) (Object) this;
        var attr = player.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (attr != null && nbt.contains("dungeonmod_max_health")) {
            attr.setBaseValue(nbt.getDouble("dungeonmod_max_health"));
        }
        PlayerModState state = PlayerModState.of(player);
        if (nbt.getBoolean("dungeonmod_in_dungeon")) state.inDungeon = true;
        if (nbt.contains("dungeonmod_saved_max_health")) {
            state.dungeonSavedMaxHealth = nbt.getDouble("dungeonmod_saved_max_health");
        }
    }

    @Inject(method = "onDeath", at = @At("HEAD"))
    private void onDeathSaveSac(DamageSource source, CallbackInfo ci) {
        ServerPlayerEntity player = (ServerPlayerEntity) (Object) this;
        List<ItemStack> sacs = new ArrayList<>();
        var inv = player.getInventory();
        for (int i = 0; i < inv.main.size(); i++) {
            ItemStack stack = inv.main.get(i);
            if (stack.getItem() instanceof SacItem) {
                sacs.add(stack.copy());
                inv.main.set(i, ItemStack.EMPTY);
            }
        }
        // Le sac peut aussi être en main secondaire (hors inv.main).
        for (int i = 0; i < inv.offHand.size(); i++) {
            ItemStack stack = inv.offHand.get(i);
            if (stack.getItem() instanceof SacItem) {
                sacs.add(stack.copy());
                inv.offHand.set(i, ItemStack.EMPTY);
            }
        }
        if (!sacs.isEmpty()) {
            DungeonMod.LOGGER.debug("[Sac] {} sac(s) sauvegardé(s) avant le drop", sacs.size());
            DungeonMod.sacBackup.put(player.getUuid(), sacs);
        }
    }
}
