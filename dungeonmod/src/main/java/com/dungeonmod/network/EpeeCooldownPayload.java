package com.dungeonmod.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Synchronise le cooldown de garde de l'épée vers le client (prédiction d'utilisation). */
public record EpeeCooldownPayload(int durationMs) implements CustomPayload {
    public static final CustomPayload.Id<EpeeCooldownPayload> ID =
        new CustomPayload.Id<>(Identifier.of("dungeonmod", "epee_cooldown"));

    public static final PacketCodec<PacketByteBuf, EpeeCooldownPayload> CODEC = PacketCodec.of(
        (value, buf) -> buf.writeVarInt(value.durationMs),
        buf -> new EpeeCooldownPayload(buf.readVarInt())
    );

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() { return ID; }
}
