package com.dungeonmod.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Signal serveur → client : jouer la petite animation de désarmement du joueur. */
public record DisarmPayload() implements CustomPayload {
    public static final CustomPayload.Id<DisarmPayload> ID =
        new CustomPayload.Id<>(Identifier.of("dungeonmod", "skeleton_disarm"));

    public static final PacketCodec<PacketByteBuf, DisarmPayload> CODEC = PacketCodec.of(
        (value, buf) -> {},
        buf -> new DisarmPayload()
    );

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() { return ID; }
}
