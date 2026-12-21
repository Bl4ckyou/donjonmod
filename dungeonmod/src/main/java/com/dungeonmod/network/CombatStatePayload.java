package com.dungeonmod.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Synchronise l'état de combat réel du joueur (menace/aggro) vers le client (musique). */
public record CombatStatePayload(boolean inCombat) implements CustomPayload {
    public static final CustomPayload.Id<CombatStatePayload> ID =
        new CustomPayload.Id<>(Identifier.of("dungeonmod", "combat_state"));

    public static final PacketCodec<PacketByteBuf, CombatStatePayload> CODEC = PacketCodec.of(
        (value, buf) -> buf.writeBoolean(value.inCombat),
        buf -> new CombatStatePayload(buf.readBoolean())
    );

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() { return ID; }
}
