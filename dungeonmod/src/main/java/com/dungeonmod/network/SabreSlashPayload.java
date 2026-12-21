package com.dungeonmod.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Signal serveur → client : jouer l'animation de tranche du sabre. */
public record SabreSlashPayload() implements CustomPayload {
    public static final CustomPayload.Id<SabreSlashPayload> ID =
        new CustomPayload.Id<>(Identifier.of("dungeonmod", "sabre_slash"));

    public static final PacketCodec<PacketByteBuf, SabreSlashPayload> CODEC = PacketCodec.of(
        (value, buf) -> {},
        buf -> new SabreSlashPayload()
    );

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() { return ID; }
}
