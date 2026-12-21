package com.dungeonmod.mixin;

import com.dungeonmod.DungeonMod;
import com.dungeonmod.util.GoblinSkins;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ZombieEntity.class)
public class ZombieEntityMixin {

    @Inject(method = "getAmbientSound", at = @At("HEAD"), cancellable = true)
    private void cancelAmbientSound(CallbackInfoReturnable<SoundEvent> ci) {
        ci.setReturnValue(null);
    }

    @Inject(method = "getHurtSound", at = @At("HEAD"), cancellable = true)
    private void cancelHurtSound(DamageSource source, CallbackInfoReturnable<SoundEvent> ci) {
        ci.setReturnValue(null);
    }

    @Inject(method = "getDeathSound", at = @At("HEAD"), cancellable = true)
    private void cancelDeathSound(CallbackInfoReturnable<SoundEvent> ci) {
        ci.setReturnValue(null);
    }

    @Inject(method = "playStepSound", at = @At("HEAD"), cancellable = true)
    private void cancelStepSound(CallbackInfo ci) {
        ci.cancel();
    }

    @Inject(method = "initDataTracker", at = @At("TAIL"))
    private void initGoblinSkin(DataTracker.Builder builder, CallbackInfo ci) {
        GoblinSkins.addTrackedData(builder);
    }

    @Inject(method = "writeCustomDataToNbt", at = @At("TAIL"))
    private void writeGoblinSkin(NbtCompound nbt, CallbackInfo ci) {
        Identifier tex = GoblinSkins.getTexture((ZombieEntity)(Object)this);
        if (tex != null) nbt.putString("DungeonModGoblinTexture", tex.toString());
    }

    @Inject(method = "readCustomDataFromNbt", at = @At("TAIL"))
    private void readGoblinSkin(NbtCompound nbt, CallbackInfo ci) {
        ZombieEntity self = (ZombieEntity)(Object)this;
        String tex = nbt.getString("DungeonModGoblinTexture");
        if (tex.isEmpty() && !self.getWorld().isClient) {
            // Anciennes sauvegardes : la texture était dans dungeonmod_last.nbt.
            Identifier saved = DungeonMod.zombieTextures.get(self.getUuid());
            if (saved != null) tex = saved.toString();
        }
        if (!tex.isEmpty()) GoblinSkins.setTexture(self, Identifier.tryParse(tex));
    }
}
