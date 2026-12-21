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

    private static final int FADE_IN_TICKS = 6;
    private static final int FADE_OUT_TICKS = 10;
    private static final int FADE_BACK_TICKS = 12;

    private static boolean active = false;
    private static int elapsed = 0;
    private static int duration = 1;
    private static int bossEntityId = -1;
    private static Vec3d center = Vec3d.ZERO;
    private static float doorYaw = 0.0f;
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

        float t = MathHelper.clamp((elapsed + tickDelta) / (float) duration, 0.0f, 1.0f);
        float eased = t * t * (3.0f - 2.0f * t);

        double rad = Math.toRadians(doorYaw);
        double dirX = -Math.sin(rad);
        double dirZ = Math.cos(rad);
        double sideX = -dirZ;
        double sideZ = dirX;

        // Arc de caméra : départ derrière le boss, arrivée côté porte, léger push-in.
        double angle = Math.toRadians(150.0 - 105.0 * eased);
        double radius = 4.3 - 0.6 * eased;
        double along = Math.cos(angle) * radius;
        double side = Math.sin(angle) * radius;
        Vec3d camPos = new Vec3d(
            center.x + dirX * along + sideX * side,
            center.y + 2.4 + 0.8 * eased,
            center.z + dirZ * along + sideZ * side);

        Vec3d focus = center.add(0.0, 1.8, 0.0);
        MinecraftClient client = MinecraftClient.getInstance();
        Entity boss = client.world != null ? client.world.getEntityById(bossEntityId) : null;
        if (boss != null) {
            focus = boss.getLerpedPos(tickDelta).add(0.0, 1.8, 0.0);
        }

        double dx = focus.x - camPos.x;
        double dy = focus.y - camPos.y;
        double dz = focus.z - camPos.z;
        float horizontal = (float) Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0f;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        return new CameraFrame(camPos, yaw, pitch);
    }

    private static void renderOverlay(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        int width = client.getWindow().getScaledWidth();
        int height = client.getWindow().getScaledHeight();

        float black = 0.0f;
        float bars = 0.0f;
        if (active) {
            float fadeIn = MathHelper.clamp(elapsed / (float) FADE_IN_TICKS, 0.0f, 1.0f);
            float fadeOut = MathHelper.clamp((elapsed - (duration - FADE_OUT_TICKS)) / (float) FADE_OUT_TICKS, 0.0f, 1.0f);
            black = Math.max(1.0f - fadeIn, fadeOut);
            bars = MathHelper.clamp(Math.min(elapsed / (float) FADE_IN_TICKS,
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
