package com.dungeonmod.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Instantané de la carte du donjon envoyé au client à l'ouverture de la Carte.
 * Les coordonnées sont en cellules de grille relatives à l'origine du donjon.
 */
public record DungeonMapPayload(boolean active,
                                int playerX, int playerZ, int playerLevel,
                                int minX, int minZ, int maxX, int maxZ,
                                List<Room> rooms, List<Well> wells,
                                List<Edge> edges, List<Exit> exits) implements CustomPayload {
    public static final CustomPayload.Id<DungeonMapPayload> ID =
        new CustomPayload.Id<>(Identifier.of("dungeonmod", "dungeon_map"));

    public record Room(int x, int z, int w, int d, int level, String typeKey,
                       boolean discovered, String zone) {}

    public record Well(int id, int x, int z, int w, int d, int level, String typeKey, boolean discovered) {}

    /** Arête réelle du graphe entre deux cellules adjacentes (même étage). */
    public record Edge(int level, int x1, int z1, int x2, int z2) {}

    /** Continuation détectée : cellule connue (x,z) et direction (dx,dz) vers une salle inconnue. */
    public record Exit(int level, int x, int z, int dx, int dz) {}

    public static final PacketCodec<PacketByteBuf, DungeonMapPayload> CODEC = PacketCodec.of(
        (value, buf) -> {
            buf.writeBoolean(value.active());
            buf.writeInt(value.playerX());
            buf.writeInt(value.playerZ());
            buf.writeVarInt(value.playerLevel());
            buf.writeInt(value.minX());
            buf.writeInt(value.minZ());
            buf.writeInt(value.maxX());
            buf.writeInt(value.maxZ());
            buf.writeCollection(value.rooms(), (b, r) -> {
                b.writeVarInt(r.x());
                b.writeVarInt(r.z());
                b.writeVarInt(r.w());
                b.writeVarInt(r.d());
                b.writeVarInt(r.level());
                b.writeString(r.typeKey());
                b.writeBoolean(r.discovered());
                b.writeString(r.zone() != null ? r.zone() : "CAVE");
            });
            buf.writeCollection(value.wells(), (b, w) -> {
                b.writeVarInt(w.id());
                b.writeVarInt(w.x());
                b.writeVarInt(w.z());
                b.writeVarInt(w.w());
                b.writeVarInt(w.d());
                b.writeVarInt(w.level());
                b.writeString(w.typeKey());
                b.writeBoolean(w.discovered());
            });
            buf.writeCollection(value.edges(), (b, e) -> {
                b.writeVarInt(e.level());
                b.writeVarInt(e.x1());
                b.writeVarInt(e.z1());
                b.writeVarInt(e.x2());
                b.writeVarInt(e.z2());
            });
            buf.writeCollection(value.exits(), (b, e) -> {
                b.writeVarInt(e.level());
                b.writeVarInt(e.x());
                b.writeVarInt(e.z());
                b.writeVarInt(e.dx());
                b.writeVarInt(e.dz());
            });
        },
        buf -> {
            boolean active = buf.readBoolean();
            int playerX = buf.readInt();
            int playerZ = buf.readInt();
            int playerLevel = buf.readVarInt();
            int minX = buf.readInt();
            int minZ = buf.readInt();
            int maxX = buf.readInt();
            int maxZ = buf.readInt();
            List<Room> rooms = buf.readCollection(ArrayList::new, b -> new Room(
                b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(),
                b.readString(), b.readBoolean(), b.readString()));
            List<Well> wells = buf.readCollection(ArrayList::new, b -> new Well(
                b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(),
                b.readVarInt(), b.readString(), b.readBoolean()));
            List<Edge> edges = buf.readCollection(ArrayList::new, b -> new Edge(
                b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt()));
            List<Exit> exits = buf.readCollection(ArrayList::new, b -> new Exit(
                b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt()));
            return new DungeonMapPayload(active, playerX, playerZ, playerLevel,
                minX, minZ, maxX, maxZ, List.copyOf(rooms), List.copyOf(wells),
                List.copyOf(edges), List.copyOf(exits));
        }
    );

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() { return ID; }
}
