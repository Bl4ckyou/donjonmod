package com.dungeonmod.client;

import com.dungeonmod.network.BossCutscenePayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Caméra et fondu au noir de la mini-cinématique de défaite du Cyclope (client). */
public final class CyclopsCutsceneClient {
    private CyclopsCutsceneClient() {}

    public record CameraFrame(Vec3d pos, float yaw, float pitch) {}

    private static final double PLAYER_EYE_HEIGHT = 1.62;
    private static final float BLEND_IN_FRACTION = 0.20f;
    private static final float BLEND_OUT_FRACTION = 0.72f;
    private static final int BAR_FADE_TICKS = 16;

    private static boolean active = false;
    private static int elapsed = 0;
    private static int duration = 1;
    private static int bossEntityId = -1;
    private static Vec3d center = Vec3d.ZERO;
    private static float doorYaw = 0.0f;
    private static Vec3d entrance = Vec3d.ZERO;
    private static float entranceYaw = 0.0f;
    private static String caption = "";
    private static Vec3d startPos = null;
    private static float startYaw = 0.0f;
    private static float startPitch = 0.0f;

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!active) return;
            elapsed++;
            if (elapsed > duration + 100) active = false;
        });
        HudRenderCallback.EVENT.register((context, tickDelta) -> renderOverlay(context));
    }

    public static void start(BossCutscenePayload payload) {
        active = true;
        elapsed = 0;
        duration = Math.max(1, payload.durationTicks());
        bossEntityId = payload.bossEntityId();
        center = new Vec3d(payload.centerX(), payload.centerY(), payload.centerZ());
        doorYaw = payload.doorYaw();
        entrance = new Vec3d(payload.entranceX(), payload.entranceY(), payload.entranceZ());
        entranceYaw = payload.entranceYaw();
        caption = payload.caption() == null ? "" : payload.caption();
        SubtitleOverlay.stop();

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null) {
            startPos = client.player.getEyePos();
            startYaw = client.player.getYaw();
            startPitch = client.player.getPitch();
        } else {
            startPos = null;
            startYaw = 0.0f;
            startPitch = 0.0f;
        }
        if (client.currentScreen != null) client.setScreen(null);
    }

    public static void stop() {
        active = false;
    }

    public static boolean isActive() {
        return active;
    }

    /** Position/orientation caméra à appliquer pour ce frame (null hors cinématique). */
    public static CameraFrame sampleCamera(float tickDelta) {
        if (!active) return null;

        MinecraftClient client = MinecraftClient.getInstance();
        float elapsedF = elapsed + tickDelta;
        float p = MathHelper.clamp(elapsedF / (float) duration, 0.0f, 1.0f);

        double rad = Math.toRadians(doorYaw);
        double dirX = -Math.sin(rad);
        double dirZ = Math.cos(rad);
        double sideX = -dirZ;
        double sideZ = dirX;

        Entity boss = client.world != null ? client.world.getEntityById(bossEntityId) : null;
        Vec3d bossPos = boss != null ? boss.getLerpedPos(tickDelta) : center;
        Vec3d focus = bossPos.add(0.0, 1.9, 0.0);

        Vec3d entranceEye = new Vec3d(entrance.x, entrance.y + PLAYER_EYE_HEIGHT, entrance.z);

        // --- Caméra de visite : orbite lente autour de la salle ---
        float tourP = MathHelper.clamp((p - BLEND_IN_FRACTION) / (BLEND_OUT_FRACTION - BLEND_IN_FRACTION), 0.0f, 1.0f);
        float tourEased = tourP * tourP * (3.0f - 2.0f * tourP);
        double angle = Math.toRadians(190.0 - 160.0 * tourEased);
        double radius = 3.40;
        double along = Math.cos(angle) * radius;
        double lateral = Math.sin(angle) * radius;
        double tourHeight = center.y + 3.2 + 0.5 * Math.sin(Math.PI * tourEased);
        Vec3d tourPos = new Vec3d(
            center.x + dirX * along + sideX * lateral,
            tourHeight,
            center.z + dirZ * along + sideZ * lateral);
        float[] tourLook = lookAt(tourPos, focus);

        CameraFrame frame;
        if (p < BLEND_IN_FRACTION) {
            // Sortie douce du point de vue du joueur, en montant vers le cadre de visite.
            float blendT = p / BLEND_IN_FRACTION;
            float blend = blendT * blendT * (3.0f - 2.0f * blendT);
            Vec3d start = startPos != null ? startPos : entranceEye;
            Vec3d pos = lerp(start, tourPos, blend);
            float yaw = (startPos != null ? startYaw : entranceYaw)
                + MathHelper.wrapDegrees(tourLook[0] - (startPos != null ? startYaw : entranceYaw)) * blend;
            float pitch = MathHelper.lerp(blend, startPos != null ? startPitch : 0.0f, tourLook[1]);
            frame = new CameraFrame(pos, yaw, pitch);
        } else if (p >= BLEND_OUT_FRACTION) {
            // Descente vers le point d'apparition du joueur, dans son axe de regard.
            float blendT = MathHelper.clamp((p - BLEND_OUT_FRACTION) / (1.0f - BLEND_OUT_FRACTION), 0.0f, 1.0f);
            float blend = blendT * blendT * (3.0f - 2.0f * blendT);
            Vec3d pos = lerp(tourPos, entranceEye, blend);
            float yaw = tourLook[0] + MathHelper.wrapDegrees(entranceYaw - tourLook[0]) * blend;
            float pitch = MathHelper.lerp(blend, tourLook[1], 0.0f);
            frame = new CameraFrame(pos, yaw, pitch);
        } else {
            // Tour de salle autour du Cyclope.
            frame = new CameraFrame(tourPos, tourLook[0], tourLook[1]);
        }

        // À la toute fin, on atterrit exactement sur la caméra du joueur téléporté.
        if (p >= 0.999f) {
            frame = new CameraFrame(entranceEye, MathHelper.wrapDegrees(entranceYaw), 0.0f);
        }
        return frame;
    }

    private static Vec3d lerp(Vec3d a, Vec3d b, float t) {
        return new Vec3d(
            MathHelper.lerp(t, a.x, b.x),
            MathHelper.lerp(t, a.y, b.y),
            MathHelper.lerp(t, a.z, b.z));
    }

    private static float[] lookAt(Vec3d from, Vec3d to) {
        double dx = to.x - from.x;
        double dy = to.y - from.y;
        double dz = to.z - from.z;
        float horizontal = (float) Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0f;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        return new float[]{yaw, pitch};
    }

    private static void renderOverlay(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        int width = client.getWindow().getScaledWidth();
        int height = client.getWindow().getScaledHeight();

        if (!active) return;
        float bars = MathHelper.clamp(Math.min(elapsed / (float) BAR_FADE_TICKS,
            (duration - elapsed) / (float) BAR_FADE_TICKS), 0.0f, 1.0f);
        if (bars <= 0.001f) return;

        bars = bars * bars * (3.0f - 2.0f * bars);
        int barHeight = (int) (height * 0.11f * bars);
        context.fill(0, 0, width, barHeight, 0xFF000000);
        context.fill(0, height - barHeight, width, height, 0xFF000000);

        if (!caption.isEmpty()) {
            int start = captionStart();
            int end = captionEnd();
            if (elapsed >= start && elapsed <= end) {
                float a = Math.min(MathHelper.clamp((elapsed - start) / 8.0f, 0.0f, 1.0f),
                    MathHelper.clamp((end - elapsed) / 8.0f, 0.0f, 1.0f));
                int alpha = (int) (a * 235.0f) << 24;
                int y = height - Math.max(barHeight, height / 10) - 26;
                context.drawCenteredTextWithShadow(client.textRenderer,
                    net.minecraft.text.Text.literal(caption).formatted(net.minecraft.util.Formatting.ITALIC),
                    width / 2, y, alpha | 0xE6E6E6);
            }
        }
    }

    private static int captionStart() {
        return Math.max(8, duration / 8);
    }

    private static int captionEnd() {
        return Math.max(captionStart() + 10, duration - duration / 4);
    }
}
