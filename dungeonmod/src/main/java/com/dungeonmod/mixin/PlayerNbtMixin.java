package com.dungeonmod.mixin;

import com.dungeonmod.DungeonMod;
import com.dungeonmod.gameplay.ArmorEffects;
import com.dungeonmod.gameplay.HeavyArmorEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/** Regroupe la persistance NBT spécifique au joueur : ancre, armure lourde et Tétralame. */
@Mixin(PlayerEntity.class)
public class PlayerNbtMixin {

    @Inject(method = "writeCustomDataToNbt", at = @At("TAIL"))
    private void onWriteNbt(NbtCompound nbt, CallbackInfo ci) {
        PlayerEntity player = (PlayerEntity) (Object) this;
        UUID uuid = player.getUuid();

        BlockPos anchorPos = DungeonMod.lastAnchorSpawn.get(uuid);
        if (anchorPos != null) {
            NbtCompound anchor = new NbtCompound();
            anchor.putInt("x", anchorPos.getX());
            anchor.putInt("y", anchorPos.getY());
            anchor.putInt("z", anchorPos.getZ());
            nbt.put("dungeonmod_anchor_spawn", anchor);
        }

        var pieces = HeavyArmorEffects.getHeavyClaimed(uuid);
        if (pieces != null && !pieces.isEmpty()) {
            NbtCompound heavy = new NbtCompound();
            for (String p : pieces) heavy.putBoolean(p, true);
            nbt.put("dungeonmod_heavy", heavy);
            nbt.putFloat("dungeonmod_heavy_absorption", player.getAbsorptionAmount());
            NbtCompound storedNbt = new NbtCompound();
            var stored = HeavyArmorEffects.getHeavyStored(uuid);
            if (stored != null) {
                for (var e : stored.entrySet()) storedNbt.putFloat(e.getKey(), e.getValue());
            }
            nbt.put("dungeonmod_heavy_stored", storedNbt);
        }

        Double saved = ArmorEffects.tetralameSavedHealth.get(uuid);
        if (saved != null) {
            nbt.putDouble("dungeonmod_tetralame_health", saved);
        }
    }

    @Inject(method = "readCustomDataFromNbt", at = @At("TAIL"))
    private void onReadNbt(NbtCompound nbt, CallbackInfo ci) {
        PlayerEntity player = (PlayerEntity) (Object) this;
        UUID uuid = player.getUuid();

        if (nbt.contains("dungeonmod_anchor_spawn")) {
            NbtCompound anchor = nbt.getCompound("dungeonmod_anchor_spawn");
            BlockPos pos = new BlockPos(anchor.getInt("x"), anchor.getInt("y"), anchor.getInt("z"));
            DungeonMod.lastAnchorSpawn.put(uuid, pos);
        }

        if (nbt.contains("dungeonmod_heavy")) {
            NbtCompound heavy = nbt.getCompound("dungeonmod_heavy");
            var pieces = HeavyArmorEffects.getOrCreateHeavyClaimed(uuid);
            for (String key : heavy.getKeys()) {
                if (heavy.getBoolean(key)) pieces.add(key);
            }
            if (nbt.contains("dungeonmod_heavy_stored")) {
                NbtCompound storedNbt = nbt.getCompound("dungeonmod_heavy_stored");
                var stored = HeavyArmorEffects.getOrCreateHeavyStored(uuid);
                for (String key : storedNbt.getKeys()) stored.put(key, storedNbt.getFloat(key));
            }
            if (nbt.contains("dungeonmod_heavy_absorption")) {
                player.setAbsorptionAmount(nbt.getFloat("dungeonmod_heavy_absorption"));
            }
        }

        if (nbt.contains("dungeonmod_tetralame_health")) {
            ArmorEffects.tetralameSavedHealth.put(uuid, nbt.getDouble("dungeonmod_tetralame_health"));
        }
    }
}
