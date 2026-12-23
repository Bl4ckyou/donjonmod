package com.dungeonmod.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Signal client → serveur : clic gauche avec une baguette (projectile même dans le vide, multi inclus). */
public record WandCastPayload() implements CustomPayload {
    public static final CustomPayload.Id<WandCastPayload> ID =
        new CustomPayload.Id<>(Identifier.of("dungeonmod", "wand_cast"));

    public static final PacketCodec<PacketByteBuf, WandCastPayload> CODEC = PacketCodec.of(
        (value, buf) -> {},
        buf -> new WandCastPayload()
    );

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() { return ID; }
}
