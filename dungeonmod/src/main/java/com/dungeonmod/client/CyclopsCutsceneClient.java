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

    private static final int BLEND_TICKS = 20;
    private static final int FADE_OUT_TICKS = 12;
    private static final int FADE_BACK_TICKS = 14;

    private static boolean active = false;
    private static int elapsed = 0;
    private static int duration = 1;
    private static int bossEntityId = -1;
    private static Vec3d center = Vec3d.ZERO;
    private static float doorYaw = 0.0f;
    private static Vec3d startPos = null;
    private static float startYaw = 0.0f;
    private static float startPitch = 0.0f;
    private static int fadeBackTicks = 0;

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (fadeBackTicks > 0) fadeBackTicks--;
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
        fadeBackTicks = 0;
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
        if (!active) return;
        active = false;
        fadeBackTicks = FADE_BACK_TICKS;
    }

    public static boolean isActive() {
        return active;
    }

    /** Position/orientation caméra à appliquer pour ce frame (null hors cinématique). */
    public static CameraFrame sampleCamera(float tickDelta) {
        if (!active) return null;

        float elapsedF = elapsed + tickDelta;
        float t = MathHelper.clamp(elapsedF / (float) duration, 0.0f, 1.0f);
        float eased = t * t * (3.0f - 2.0f * t);

        double rad = Math.toRadians(doorYaw);
        double dirX = -Math.sin(rad);   // centre -> porte
        double dirZ = Math.cos(rad);
        double sideX = -dirZ;           // perpendiculaire
        double sideZ = dirX;

        // Cadre cinématique : orbite lente de 3/4 arrière vers 3/4 face côté porte,
        // avec léger push-in et descente douce pour cadrer le Cyclope assis.
        double angle = Math.toRadians(130.0 - 84.0 * eased);
        double radius = 3.70 - 0.45 * eased;
        double along = Math.cos(angle) * radius;
        double lateral = Math.sin(angle) * radius;
        double height = center.y + 3.25 - 0.35 * eased + 0.04 * Math.sin(eased * Math.PI);
        Vec3d cinePos = new Vec3d(
            center.x + dirX * along + sideX * lateral,
            height,
            center.z + dirZ * along + sideZ * lateral);

        double focusHeight = 1.90 - 0.35 * eased;
        Vec3d focus = center.add(0.0, focusHeight, 0.0);
        MinecraftClient client = MinecraftClient.getInstance();
        Entity boss = client.world != null ? client.world.getEntityById(bossEntityId) : null;
        if (boss != null) {
            focus = boss.getLerpedPos(tickDelta).add(0.0, focusHeight, 0.0);
        }

        double dx = focus.x - cinePos.x;
        double dy = focus.y - cinePos.y;
        double dz = focus.z - cinePos.z;
        float horiz = (float) Math.sqrt(dx * dx + dz * dz);
        float cineYaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0f;
        float cinePitch = (float) -Math.toDegrees(Math.atan2(dy, horiz));

        if (startPos == null) {
            return new CameraFrame(cinePos, cineYaw, cinePitch);
        }

        // Départ depuis le point de vue du joueur, fondu fluide vers le cadre cinéma.
        float blendT = MathHelper.clamp(elapsedF / (float) BLEND_TICKS, 0.0f, 1.0f);
        float blend = blendT * blendT * (3.0f - 2.0f * blendT);
        Vec3d pos = new Vec3d(
            MathHelper.lerp(blend, startPos.x, cinePos.x),
            MathHelper.lerp(blend, startPos.y, cinePos.y),
            MathHelper.lerp(blend, startPos.z, cinePos.z));
        float yaw = startYaw + MathHelper.wrapDegrees(cineYaw - startYaw) * blend;
        float pitch = MathHelper.lerp(blend, startPitch, cinePitch);
        return new CameraFrame(pos, yaw, pitch);
    }

    private static void renderOverlay(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        int width = client.getWindow().getScaledWidth();
        int height = client.getWindow().getScaledHeight();

        float black = 0.0f;
        float bars = 0.0f;
        if (active) {
            black = MathHelper.clamp((elapsed - (duration - FADE_OUT_TICKS)) / (float) FADE_OUT_TICKS, 0.0f, 1.0f);
            bars = MathHelper.clamp(Math.min(elapsed / (float) BLEND_TICKS,
                (duration - elapsed) / (float) FADE_OUT_TICKS), 0.0f, 1.0f);
        } else if (fadeBackTicks > 0) {
            black = fadeBackTicks / (float) FADE_BACK_TICKS;
            bars = black;
        }
        if (black <= 0.001f && bars <= 0.001f) return;

        if (bars > 0.001f) {
            bars = bars * bars * (3.0f - 2.0f * bars);
            int barHeight = (int) (height * 0.11f * bars);
            context.fill(0, 0, width, barHeight, 0xFF000000);
            context.fill(0, height - barHeight, width, height, 0xFF000000);
        }
        if (black > 0.001f) {
            int alpha = (int) (MathHelper.clamp(black, 0.0f, 1.0f) * 255.0f) << 24;
            context.fill(0, 0, width, height, alpha);
        }
    }
}
