package com.dungeonmod.mixin;

import com.dungeonmod.worldgen.DungeonWorldManager;
import net.minecraft.network.packet.c2s.play.ClientStatusC2SPacket;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Corrige le respawn après la fin d'une run de donjon : PlayerManager calcule
 * la cible de respawn à partir de l'ANCIEN joueur avant d'appeler COPY_FROM.
 * Comme le point de spawn de l'ancien joueur est dans la dimension donjon
 * (destinée à être supprimée), le respawn se faisait dans un monde en cours de
 * suppression puis était re-téléporté, ce qui pouvait bloquer le bouton
 * « Réapparaître ». On redirige le point de spawn vers le lobby AVANT le calcul.
 */
@Mixin(ServerPlayNetworkHandler.class)
public class PlayerRespawnRedirectMixin {

    @Shadow
    public ServerPlayerEntity player;

    @Inject(method = "onClientStatus", at = @At("HEAD"))
    private void dungeonmod$redirectRunEndRespawnToLobby(ClientStatusC2SPacket packet, CallbackInfo ci) {
        if (packet.getMode() != ClientStatusC2SPacket.Mode.PERFORM_RESPAWN) return;
        ServerPlayerEntity dead = this.player;
        if (dead == null || dead.getHealth() > 0.0f) return;
        MinecraftServer server = dead.getServer();
        if (server == null) return;
        ServerWorld oldWorld = dead.getServerWorld();
        if (oldWorld == null || !DungeonWorldManager.isDungeonWorld(oldWorld)) return;

        // Un coéquipier encore vivant dans le donjon : le mort respawne dans le
        // donjon et le reste de l'équipe continue la run.
        for (ServerPlayerEntity other : oldWorld.getPlayers()) {
            if (other == dead || other.isRemoved()) continue;
            if (other.isAlive() && !other.isDead() && !other.isSpectator()) return;
        }

        // Dernier survivant : respawn direct au lobby de l'overworld.
        ServerWorld overworld = server.getOverworld();
        BlockPos spawn = overworld.getSpawnPos();
        dead.setSpawnPoint(
            RegistryKey.of(RegistryKeys.WORLD, overworld.getRegistryKey().getValue()),
            spawn, overworld.getSpawnAngle(), true, false);
    }
}
