package com.dungeonmod.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Synchronise le multiplicateur de force des bières actives vers le client (HUD). */
public record BeerStrengthPayload(float multiplier) implements CustomPayload {
    public static final CustomPayload.Id<BeerStrengthPayload> ID =
        new CustomPayload.Id<>(Identifier.of("dungeonmod", "beer_strength"));

    public static final PacketCodec<PacketByteBuf, BeerStrengthPayload> CODEC = PacketCodec.of(
        (value, buf) -> buf.writeFloat(value.multiplier),
        buf -> new BeerStrengthPayload(buf.readFloat())
    );

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() { return ID; }
}
