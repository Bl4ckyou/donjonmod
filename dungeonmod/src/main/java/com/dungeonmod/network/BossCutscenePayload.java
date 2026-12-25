package com.dungeonmod.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Déclenche / termine une cinématique de boss côté client (Cyclope, Minotaure). */
public record BossCutscenePayload(
    boolean start,
    int scene,
    int bossEntityId,
    double centerX, double centerY, double centerZ,
    float doorYaw,
    double entranceX, double entranceY, double entranceZ,
    float entranceYaw,
    int durationTicks,
    String caption,
    double chestX, double chestY, double chestZ,
    int chestStartTick, int chestFallTicks,
    double chestFallHeight,
    int[] focusIds
) implements CustomPayload {
    public static final int SCENE_CYCLOPS = 0;
    public static final int SCENE_MINOTAUR_INTRO = 1;
    public static final int SCENE_MINOTAUR_DEATH = 2;
    public static final int SCENE_CYCLOPS_INTRO = 3;
    public static final int SCENE_GOBLIN_KING_INTRO = 4;
    public static final int SCENE_GOBLIN_KING_DEATH = 5;
    public static final int SCENE_SKELETON_CAMP = 6;
    public static final int SCENE_CAMP_CENTRAL = 7;
    public static final int SCENE_SPIDER_INTRO = 8;
    public static final int SCENE_SPIDER_DEATH = 9;

    public static final CustomPayload.Id<BossCutscenePayload> ID =
        new CustomPayload.Id<>(Identifier.of("dungeonmod", "boss_cutscene"));

    public static BossCutscenePayload start(int bossEntityId, double centerX, double centerY, double centerZ,
                                            float doorYaw, double entranceX, double entranceY, double entranceZ,
                                            float entranceYaw, int durationTicks, String caption) {
        return start(SCENE_CYCLOPS, bossEntityId, centerX, centerY, centerZ, doorYaw,
            entranceX, entranceY, entranceZ, entranceYaw, durationTicks, caption);
    }

    public static BossCutscenePayload start(int scene, int bossEntityId,
                                            double centerX, double centerY, double centerZ,
                                            float doorYaw, double entranceX, double entranceY, double entranceZ,
                                            float entranceYaw, int durationTicks, String caption) {
        return start(scene, bossEntityId, centerX, centerY, centerZ, doorYaw,
            entranceX, entranceY, entranceZ, entranceYaw, durationTicks, caption,
            0.0, 0.0, 0.0, -1, 0, 8.0);
    }

    /** Variante avec coffre de boss qui tombe du ciel (position du coffre posé + timings). */
    public static BossCutscenePayload start(int scene, int bossEntityId,
                                            double centerX, double centerY, double centerZ,
                                            float doorYaw, double entranceX, double entranceY, double entranceZ,
                                            float entranceYaw, int durationTicks, String caption,
                                            double chestX, double chestY, double chestZ,
                                            int chestStartTick, int chestFallTicks,
                                            double chestFallHeight) {
        return new BossCutscenePayload(true, scene, bossEntityId, centerX, centerY, centerZ, doorYaw,
            entranceX, entranceY, entranceZ, entranceYaw, durationTicks,
            caption == null ? "" : caption, chestX, chestY, chestZ, chestStartTick, chestFallTicks,
            chestFallHeight, new int[0]);
    }

    /** Variante avec une liste d'entités à présenter (cinématique de présentation). */
    public static BossCutscenePayload startWithFocus(int scene, int bossEntityId,
                                                     double centerX, double centerY, double centerZ,
                                                     float doorYaw, double entranceX, double entranceY,
                                                     double entranceZ, float entranceYaw,
                                                     int durationTicks, int[] focusIds) {
        return new BossCutscenePayload(true, scene, bossEntityId, centerX, centerY, centerZ, doorYaw,
            entranceX, entranceY, entranceZ, entranceYaw, durationTicks, "",
            0.0, 0.0, 0.0, -1, 0, 8.0, focusIds == null ? new int[0] : focusIds.clone());
    }

    public static BossCutscenePayload stop() {
        return new BossCutscenePayload(false, SCENE_CYCLOPS, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, "",
            0.0, 0.0, 0.0, -1, 0, 8.0, new int[0]);
    }

    public static final PacketCodec<PacketByteBuf, BossCutscenePayload> CODEC = PacketCodec.of(
        (value, buf) -> {
            buf.writeBoolean(value.start);
            if (!value.start) return;
            buf.writeVarInt(value.scene);
            buf.writeVarInt(value.bossEntityId);
            buf.writeDouble(value.centerX); buf.writeDouble(value.centerY); buf.writeDouble(value.centerZ);
            buf.writeFloat(value.doorYaw);
            buf.writeDouble(value.entranceX); buf.writeDouble(value.entranceY); buf.writeDouble(value.entranceZ);
            buf.writeFloat(value.entranceYaw);
            buf.writeVarInt(value.durationTicks);
            buf.writeString(value.caption);
            buf.writeDouble(value.chestX); buf.writeDouble(value.chestY); buf.writeDouble(value.chestZ);
            buf.writeVarInt(value.chestStartTick);
            buf.writeVarInt(value.chestFallTicks);
            buf.writeDouble(value.chestFallHeight);
            buf.writeVarInt(value.focusIds == null ? 0 : value.focusIds.length);
            if (value.focusIds != null) {
                for (int id : value.focusIds) buf.writeVarInt(id);
            }
        },
        buf -> {
            if (!buf.readBoolean()) return stop();
            int scene = buf.readVarInt();
            int bossId = buf.readVarInt();
            double cx = buf.readDouble(), cy = buf.readDouble(), cz = buf.readDouble();
            float doorYaw = buf.readFloat();
            double ex = buf.readDouble(), ey = buf.readDouble(), ez = buf.readDouble();
            float entranceYaw = buf.readFloat();
            int duration = buf.readVarInt();
            String caption = buf.readString();
            double chx = buf.readDouble(), chy = buf.readDouble(), chz = buf.readDouble();
            int chestStart = buf.readVarInt();
            int chestFall = buf.readVarInt();
            double chestFallHeight = buf.readDouble();
            int focusCount = buf.readVarInt();
            int[] focusIds = new int[Math.max(0, focusCount)];
            for (int i = 0; i < focusIds.length; i++) focusIds[i] = buf.readVarInt();
            return new BossCutscenePayload(true, scene, bossId, cx, cy, cz, doorYaw, ex, ey, ez,
                entranceYaw, duration, caption, chx, chy, chz, chestStart, chestFall, chestFallHeight, focusIds);
        }
    );

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() { return ID; }
}
