package com.dungeonmod.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Déclenche / termine la mini-cinématique de défaite du Cyclope côté client. */
public record BossCutscenePayload(
    boolean start,
    int bossEntityId,
    double centerX, double centerY, double centerZ,
    float doorYaw,
    double entranceX, double entranceY, double entranceZ,
    float entranceYaw,
    int durationTicks,
    String caption
) implements CustomPayload {
    public static final CustomPayload.Id<BossCutscenePayload> ID =
        new CustomPayload.Id<>(Identifier.of("dungeonmod", "boss_cutscene"));

    public static BossCutscenePayload start(int bossEntityId, double centerX, double centerY, double centerZ,
                                            float doorYaw, double entranceX, double entranceY, double entranceZ,
                                            float entranceYaw, int durationTicks, String caption) {
        return new BossCutscenePayload(true, bossEntityId, centerX, centerY, centerZ, doorYaw,
            entranceX, entranceY, entranceZ, entranceYaw, durationTicks, caption == null ? "" : caption);
    }

    public static BossCutscenePayload stop() {
        return new BossCutscenePayload(false, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, "");
    }

    public static final PacketCodec<PacketByteBuf, BossCutscenePayload> CODEC = PacketCodec.of(
        (value, buf) -> {
            buf.writeBoolean(value.start);
            if (!value.start) return;
            buf.writeVarInt(value.bossEntityId);
            buf.writeDouble(value.centerX); buf.writeDouble(value.centerY); buf.writeDouble(value.centerZ);
            buf.writeFloat(value.doorYaw);
            buf.writeDouble(value.entranceX); buf.writeDouble(value.entranceY); buf.writeDouble(value.entranceZ);
            buf.writeFloat(value.entranceYaw);
            buf.writeVarInt(value.durationTicks);
            buf.writeString(value.caption);
        },
        buf -> {
            if (!buf.readBoolean()) return stop();
            int bossId = buf.readVarInt();
            double cx = buf.readDouble(), cy = buf.readDouble(), cz = buf.readDouble();
            float doorYaw = buf.readFloat();
            double ex = buf.readDouble(), ey = buf.readDouble(), ez = buf.readDouble();
            float entranceYaw = buf.readFloat();
            int duration = buf.readVarInt();
            String caption = buf.readString();
            return new BossCutscenePayload(true, bossId, cx, cy, cz, doorYaw, ex, ey, ez, entranceYaw, duration, caption);
        }
    );

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() { return ID; }
}
