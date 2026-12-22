package com.dungeonmod.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Demande de voyage vers un puits découvert depuis la Carte du donjon. */
public record MapTeleportPayload(int wellId) implements CustomPayload {
    public static final CustomPayload.Id<MapTeleportPayload> ID =
        new CustomPayload.Id<>(Identifier.of("dungeonmod", "map_teleport"));

    public static final PacketCodec<PacketByteBuf, MapTeleportPayload> CODEC = PacketCodec.of(
        (value, buf) -> buf.writeVarInt(value.wellId()),
        buf -> new MapTeleportPayload(buf.readVarInt())
    );

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() { return ID; }
}
