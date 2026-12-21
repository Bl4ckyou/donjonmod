package com.dungeonmod.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Signal client → serveur : une attaque de sabre dans le vide a été effectuée. */
public record SabreSwingPayload() implements CustomPayload {
    public static final CustomPayload.Id<SabreSwingPayload> ID =
        new CustomPayload.Id<>(Identifier.of("dungeonmod", "sabre_swing"));

    public static final PacketCodec<PacketByteBuf, SabreSwingPayload> CODEC = PacketCodec.of(
        (value, buf) -> {},
        buf -> new SabreSwingPayload()
    );

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() { return ID; }
}
