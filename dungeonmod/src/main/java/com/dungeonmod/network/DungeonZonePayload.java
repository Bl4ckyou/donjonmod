package com.dungeonmod.network;

import com.dungeonmod.worldgen.DungeonZone;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Synchronise la zone logique du donjon où se trouve le joueur (musique/ambiance). */
public record DungeonZonePayload(DungeonZone zone) implements CustomPayload {
    public static final CustomPayload.Id<DungeonZonePayload> ID =
        new CustomPayload.Id<>(Identifier.of("dungeonmod", "dungeon_zone"));

    public static final PacketCodec<PacketByteBuf, DungeonZonePayload> CODEC = PacketCodec.of(
        (value, buf) -> buf.writeString(value.zone().id()),
        buf -> new DungeonZonePayload(DungeonZone.fromId(buf.readString()))
    );

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() { return ID; }
}
