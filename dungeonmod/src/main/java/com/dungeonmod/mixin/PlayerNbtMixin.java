package com.dungeonmod.mixin;

import com.dungeonmod.gameplay.PlayerModState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Persistance NBT du joueur : ancre, armure lourde et Tétralame (stockée dans l'attachment joueur). */
@Mixin(PlayerEntity.class)
public class PlayerNbtMixin {

    @Inject(method = "writeCustomDataToNbt", at = @At("TAIL"))
    private void onWriteNbt(NbtCompound nbt, CallbackInfo ci) {
        PlayerEntity player = (PlayerEntity) (Object) this;
        PlayerModState state = PlayerModState.of(player);

        if (state.anchorSpawn != null) {
            NbtCompound anchor = new NbtCompound();
            anchor.putInt("x", state.anchorSpawn.getX());
            anchor.putInt("y", state.anchorSpawn.getY());
            anchor.putInt("z", state.anchorSpawn.getZ());
            nbt.put("dungeonmod_anchor_spawn", anchor);
        }

        if (!state.heavyGiven.isEmpty()) {
            NbtCompound heavy = new NbtCompound();
            for (String p : state.heavyGiven) heavy.putBoolean(p, true);
            nbt.put("dungeonmod_heavy", heavy);
            nbt.putFloat("dungeonmod_heavy_absorption", player.getAbsorptionAmount());
            NbtCompound storedNbt = new NbtCompound();
            for (var e : state.heavyStored.entrySet()) storedNbt.putFloat(e.getKey(), e.getValue());
            nbt.put("dungeonmod_heavy_stored", storedNbt);
        }

        if (state.tetralameSavedHealth != null) {
            nbt.putDouble("dungeonmod_tetralame_health", state.tetralameSavedHealth);
        }
        nbt.putBoolean("dungeonmod_dague_parry", state.dagueParry);

        // Persistance de la Carte du donjon : salles découvertes + clé du run courant.
        if (state.mapRunKey != 0L || !state.mapDiscovered.isEmpty()) {
            nbt.putLong("dungeonmod_map_run_key", state.mapRunKey);
            long[] discovered = new long[state.mapDiscovered.size()];
            int idx = 0;
            for (long key : state.mapDiscovered) discovered[idx++] = key;
            nbt.putLongArray("dungeonmod_map_discovered", discovered);
        }
    }

    @Inject(method = "readCustomDataFromNbt", at = @At("TAIL"))
    private void onReadNbt(NbtCompound nbt, CallbackInfo ci) {
        PlayerEntity player = (PlayerEntity) (Object) this;
        PlayerModState state = PlayerModState.of(player);

        if (nbt.contains("dungeonmod_anchor_spawn")) {
            NbtCompound anchor = nbt.getCompound("dungeonmod_anchor_spawn");
            state.anchorSpawn = new BlockPos(anchor.getInt("x"), anchor.getInt("y"), anchor.getInt("z"));
        }

        if (nbt.contains("dungeonmod_heavy")) {
            NbtCompound heavy = nbt.getCompound("dungeonmod_heavy");
            state.heavyGiven.clear();
            for (String key : heavy.getKeys()) {
                if (heavy.getBoolean(key)) state.heavyGiven.add(key);
            }
            if (nbt.contains("dungeonmod_heavy_stored")) {
                NbtCompound storedNbt = nbt.getCompound("dungeonmod_heavy_stored");
                state.heavyStored.clear();
                for (String key : storedNbt.getKeys()) state.heavyStored.put(key, storedNbt.getFloat(key));
            }
            if (nbt.contains("dungeonmod_heavy_absorption")) {
                player.setAbsorptionAmount(nbt.getFloat("dungeonmod_heavy_absorption"));
            }
        }

        if (nbt.contains("dungeonmod_tetralame_health")) {
            state.tetralameSavedHealth = nbt.getDouble("dungeonmod_tetralame_health");
        }
        if (nbt.contains("dungeonmod_dague_parry")) {
            state.dagueParry = nbt.getBoolean("dungeonmod_dague_parry");
        }
        if (nbt.contains("dungeonmod_map_run_key")) {
            state.mapRunKey = nbt.getLong("dungeonmod_map_run_key");
        }
        if (nbt.contains("dungeonmod_map_discovered")) {
            state.mapDiscovered.clear();
            for (long key : nbt.getLongArray("dungeonmod_map_discovered")) {
                state.mapDiscovered.add(key);
            }
        }
    }
}
