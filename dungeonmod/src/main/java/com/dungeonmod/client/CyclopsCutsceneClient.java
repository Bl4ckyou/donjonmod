package com.dungeonmod.client;

import com.dungeonmod.entity.boss.BossCutsceneBase;
import com.dungeonmod.network.BossCutscenePayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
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
    private static final float BLEND_IN_FRACTION = 0.16f;
    private static final float BLEND_OUT_FRACTION = 0.76f;
    private static final int BAR_FADE_TICKS = 16;

    private static boolean active = false;
    private static int scene = BossCutscenePayload.SCENE_CYCLOPS;
    private static int elapsed = 0;
    private static int duration = 1;
    private static int bossEntityId = -1;
    private static Vec3d center = Vec3d.ZERO;
    private static float doorYaw = 0.0f;
    private static Vec3d entrance = Vec3d.ZERO;
    private static float entranceYaw = 0.0f;
    private static String caption = "";
    private static Vec3d startPos = null;
    private static boolean renderPlayerBody = false;
    private static float startYaw = 0.0f;
    private static float startPitch = 0.0f;
    private static Vec3d chestBase = null;
    private static int chestStartTick = -1;
    private static int chestFallTicks = 0;
    private static int[] focusIds = new int[0];
    private static Vec3d[] SPIDER_GEOM = null;
    private static double chestFallHeight = BossCutsceneBase.CHEST_FALL_HEIGHT;

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!active) return;
            elapsed++;
            if (elapsed > duration + 100) active = false;
        });
        HudLayers.registerOnTop("cyclops_cutscene", CyclopsCutsceneClient::renderOverlay);
    }

    public static void start(BossCutscenePayload payload) {
        active = true;
        scene = payload.scene();
        elapsed = 0;
        duration = Math.max(1, payload.durationTicks());
        bossEntityId = payload.bossEntityId();
        center = new Vec3d(payload.centerX(), payload.centerY(), payload.centerZ());
        doorYaw = payload.doorYaw();
        entrance = new Vec3d(payload.entranceX(), payload.entranceY(), payload.entranceZ());
        entranceYaw = payload.entranceYaw();
        caption = payload.caption() == null ? "" : payload.caption();
        chestStartTick = payload.chestStartTick();
        chestFallTicks = payload.chestFallTicks();
        chestBase = (chestStartTick >= 0 && chestFallTicks > 0)
            ? new Vec3d(payload.chestX(), payload.chestY(), payload.chestZ()) : null;
        focusIds = payload.focusIds() == null ? new int[0] : payload.focusIds().clone();
        chestFallHeight = payload.chestFallHeight() > 0.0 ? payload.chestFallHeight()
            : BossCutsceneBase.CHEST_FALL_HEIGHT;
        SPIDER_GEOM = null;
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
        renderPlayerBody = false;
        SPIDER_GEOM = null;
    }

    public static boolean isActive() {
        return active;
    }

    /** Vrai pendant une cinématique de l'Araignée de l'Intendant. */
    public static boolean isSpiderScene() {
        return active && (scene == BossCutscenePayload.SCENE_SPIDER_INTRO
            || scene == BossCutscenePayload.SCENE_SPIDER_DEATH);
    }

    /** Vrai quand la caméra détachée doit rendre le corps du joueur (vue externe). */
    public static boolean shouldRenderPlayerBody() {
        return active && renderPlayerBody;
    }

    /** Position/orientation caméra à appliquer pour ce frame (null hors cinématique). */
    public static CameraFrame sampleCamera(float tickDelta) {
        if (!active) { renderPlayerBody = false; return null; }
        CameraFrame frame = switch (scene) {
            case BossCutscenePayload.SCENE_MINOTAUR_INTRO -> sampleMinotaurIntro(tickDelta);
            case BossCutscenePayload.SCENE_MINOTAUR_DEATH -> sampleMinotaurDeath(tickDelta);
            case BossCutscenePayload.SCENE_CYCLOPS_INTRO -> sampleCyclopsIntro(tickDelta);
            case BossCutscenePayload.SCENE_GOBLIN_KING_INTRO -> sampleGoblinKingIntro(tickDelta);
            case BossCutscenePayload.SCENE_GOBLIN_KING_DEATH -> sampleGoblinKingDeath(tickDelta);
            case BossCutscenePayload.SCENE_SKELETON_CAMP -> sampleSkeletonCamp(tickDelta);
            case BossCutscenePayload.SCENE_CAMP_CENTRAL -> sampleCampCentralTour(tickDelta);
            case BossCutscenePayload.SCENE_SPIDER_INTRO -> sampleSpiderIntro(tickDelta);
            case BossCutscenePayload.SCENE_SPIDER_DEATH -> sampleSpiderDeath(tickDelta);
            default -> sampleCyclopsCamera(tickDelta);
        };
        MinecraftClient client = MinecraftClient.getInstance();
        renderPlayerBody = frame != null && client.player != null
            && (scene == BossCutscenePayload.SCENE_MINOTAUR_INTRO || scene == BossCutscenePayload.SCENE_MINOTAUR_DEATH
                || scene == BossCutscenePayload.SCENE_CYCLOPS_INTRO
                || scene == BossCutscenePayload.SCENE_GOBLIN_KING_INTRO
                || scene == BossCutscenePayload.SCENE_GOBLIN_KING_DEATH
                || scene == BossCutscenePayload.SCENE_SKELETON_CAMP
                || scene == BossCutscenePayload.SCENE_CAMP_CENTRAL)
            && frame.pos().squaredDistanceTo(client.player.getEyePos()) > 0.8 * 0.8;
        return frame;
    }

    private static float smooth(float t) {
        float c = MathHelper.clamp(t, 0.0f, 1.0f);
        return c * c * (3.0f - 2.0f * c);
    }

    private static float[] blendLook(float[] from, float[] to, float t) {
        return new float[]{
            from[0] + MathHelper.wrapDegrees(to[0] - from[0]) * t,
            MathHelper.lerp(t, from[1], to[1])
        };
    }

    private static CameraFrame blendFrame(Vec3d posFrom, float[] lookFrom, Vec3d posTo, float[] lookTo, float t) {
        float e = smooth(t);
        float[] look = blendLook(lookFrom, lookTo, e);
        return new CameraFrame(lerp(posFrom, posTo, e), look[0], look[1]);
    }

    private static Vec3d playerStartPos() {
        return startPos != null ? startPos : new Vec3d(entrance.x, center.y + PLAYER_EYE_HEIGHT, entrance.z);
    }

    private static CameraFrame sampleCyclopsIntro(float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        float p = MathHelper.clamp((elapsed + tickDelta) / (float) duration, 0.0f, 1.0f);
        Vec3d dir = new Vec3d(entrance.x - center.x, 0.0, entrance.z - center.z);
        double len = dir.horizontalLength();
        if (len < 0.01) {
            double rad = Math.toRadians(doorYaw);
            dir = new Vec3d(-Math.sin(rad), 0.0, Math.cos(rad));
            len = 1.0;
        }
        dir = dir.multiply(1.0 / len);
        Vec3d side = new Vec3d(-dir.z, 0.0, dir.x);
        Vec3d start = playerStartPos();
        float[] startLook = new float[]{startYaw, startPitch};
        Entity boss = client.world != null ? client.world.getEntityById(bossEntityId) : null;
        Vec3d bossPos = boss != null ? boss.getLerpedPos(tickDelta) : center;
        Vec3d focus = bossPos.add(0.0, 2.0, 0.0);

        float tourP = MathHelper.clamp((p - 0.18f) / 0.58f, 0.0f, 1.0f);
        float tourEased = tourP * tourP * (3.0f - 2.0f * tourP);
        double angle = Math.toRadians(35.0 + 95.0 * tourEased);
        double radius = 2.35;
        Vec3d tourPos = new Vec3d(
            center.x + dir.x * Math.cos(angle) * radius + side.x * Math.sin(angle) * radius,
            center.y + 2.75 + 0.25 * Math.sin(Math.PI * tourEased),
            center.z + dir.z * Math.cos(angle) * radius + side.z * Math.sin(angle) * radius);
        float[] tourLook = lookAt(tourPos, focus);
        Vec3d orbitStart = new Vec3d(
            center.x + dir.x * Math.cos(Math.toRadians(35.0)) * radius + side.x * Math.sin(Math.toRadians(35.0)) * radius,
            center.y + 2.75,
            center.z + dir.z * Math.cos(Math.toRadians(35.0)) * radius + side.z * Math.sin(Math.toRadians(35.0)) * radius);
        float[] orbitStartLook = lookAt(orbitStart, focus);

        if (p < 0.18f) return blendFrame(start, startLook, orbitStart, orbitStartLook, p / 0.18f);
        if (p < 0.76f) return new CameraFrame(tourPos, tourLook[0], tourLook[1]);
        if (p < 0.985f) return blendFrame(tourPos, tourLook, start, startLook, (p - 0.76f) / 0.225f);
        return new CameraFrame(start, startYaw, startPitch);
    }

    private static CameraFrame sampleCyclopsCamera(float tickDelta) {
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

        // --- Caméra de visite : orbite compacte dans la salle du Cyclope (10x10) ---
        float tourP = MathHelper.clamp((p - BLEND_IN_FRACTION) / (BLEND_OUT_FRACTION - BLEND_IN_FRACTION), 0.0f, 1.0f);
        float tourEased = tourP * tourP * (3.0f - 2.0f * tourP);
        double angle = Math.toRadians(205.0 - 150.0 * tourEased);
        double radius = 2.6;
        double along = Math.cos(angle) * radius;
        double lateral = Math.sin(angle) * radius;
        double tourHeight = center.y + 3.0 + 0.35 * Math.sin(Math.PI * tourEased);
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

    private static Vec3d horizontalDir(Vec3d from, Vec3d to, float fallbackYaw) {
        Vec3d dir = new Vec3d(to.x - from.x, 0.0, to.z - from.z);
        double len = dir.horizontalLength();
        if (len < 0.01) {
            double rad = Math.toRadians(fallbackYaw);
            dir = new Vec3d(-Math.sin(rad), 0.0, Math.cos(rad));
            len = 1.0;
        }
        return dir.multiply(1.0 / len);
    }

    private static final int CAMP_INTRO_TICKS = 12;
    private static final int CAMP_GATE_TICKS = 26;
    private static final int CAMP_OUTRO_TICKS = 10;
    private static final int CAMP_TRANSITION_TICKS = 4;

    private static CameraFrame campShotCamera(int index, float tickDelta, float u) {
        MinecraftClient client = MinecraftClient.getInstance();
        Vec3d pos;
        float yaw;
        double height;
        Entity e = (client.world != null && index >= 0 && index < focusIds.length)
            ? client.world.getEntityById(focusIds[index]) : null;
        if (e != null) {
            pos = e.getLerpedPos(tickDelta);
            yaw = e.getYaw();
            height = Math.max(0.8, e.getHeight());
        } else {
            double base = Math.toRadians(doorYaw + 180.0);
            pos = new Vec3d(center.x + Math.cos(base) * 1.5, center.y, center.z + Math.sin(base) * 1.5);
            yaw = doorYaw + 180.0f;
            height = 1.5;
        }
        double rad = Math.toRadians(yaw);
        Vec3d forward = new Vec3d(-Math.sin(rad), 0.0, Math.cos(rad));
        Vec3d side = new Vec3d(-forward.z, 0.0, forward.x);
        double sign = (index % 2 == 0) ? 1.0 : -1.0;
        double dist = 2.25 + height * 0.72;
        double lateral = sign * dist * (0.32 - 0.18 * u);
        double advance = dist * (0.82 + 0.08 * u);
        double camY = pos.y + height * 0.62 + 0.72;
        Vec3d camPos = new Vec3d(
            pos.x + forward.x * advance + side.x * lateral,
            camY,
            pos.z + forward.z * advance + side.z * lateral);
        Vec3d focus = new Vec3d(pos.x, pos.y + height * 0.55, pos.z);
        float[] look = lookAt(camPos, focus);
        return new CameraFrame(camPos, look[0], look[1]);
    }

    /**
     * Plan sur l'entrée du Campement, depuis l'intérieur de Ca1 : la caméra
     * recule légèrement pendant que la grille se referme derrière le joueur.
     */
    private static CameraFrame campGateCamera(float tickDelta, float u) {
        Vec3d gate = new Vec3d(entrance.x, entrance.y, entrance.z);
        Vec3d inward = new Vec3d(center.x - gate.x, 0.0, center.z - gate.z);
        if (inward.horizontalLength() < 0.05) {
            double rad = Math.toRadians(doorYaw + 180.0);
            inward = new Vec3d(-Math.sin(rad), 0.0, Math.cos(rad));
        }
        inward = inward.normalize();
        Vec3d side = new Vec3d(-inward.z, 0.0, inward.x);
        double dist = 3.5 - 0.55 * u;
        Vec3d camPos = new Vec3d(
            gate.x + inward.x * dist + side.x * 0.75,
            gate.y + 0.55 + 0.12 * u,
            gate.z + inward.z * dist + side.z * 0.75);
        Vec3d focus = new Vec3d(gate.x, gate.y - 0.1, gate.z);
        float[] look = lookAt(camPos, focus);
        return new CameraFrame(camPos, look[0], look[1]);
    }

    /** Campement : plan sur la grille qui se referme, puis un plan par monstre. */
    private static CameraFrame sampleSkeletonCamp(float tickDelta) {
        float tick = elapsed + tickDelta;
        Vec3d start = playerStartPos();
        float[] startLook = new float[]{startYaw, startPitch};
        int n = Math.max(1, focusIds.length);
        int intro = CAMP_INTRO_TICKS;
        int gateStart = intro;
        int shotsStart = intro + CAMP_GATE_TICKS;
        int outro = CAMP_OUTRO_TICKS;
        int shotTicks = 24;
        int shotsEnd = shotsStart + n * shotTicks;

        if (tick < gateStart) {
            CameraFrame gate = campGateCamera(0.0f, 0.0f);
            return blendFrame(start, startLook, gate.pos(), new float[]{gate.yaw(), gate.pitch()},
                tick / (float) gateStart);
        }
        if (tick < shotsStart) {
            float u = MathHelper.clamp((tick - gateStart) / (float) CAMP_GATE_TICKS, 0.0f, 1.0f);
            return campGateCamera(tickDelta, u);
        }
        if (tick < shotsEnd) {
            float local = tick - shotsStart;
            int index = MathHelper.clamp((int) (local / shotTicks), 0, n - 1);
            float localInShot = local - index * shotTicks;
            float u = MathHelper.clamp(localInShot / shotTicks, 0.0f, 1.0f);
            CameraFrame cur = campShotCamera(index, tickDelta, u);
            if (index == 0 && localInShot < CAMP_TRANSITION_TICKS) {
                CameraFrame gate = campGateCamera(tickDelta, 1.0f);
                return blendFrame(gate.pos(), new float[]{gate.yaw(), gate.pitch()},
                    cur.pos(), new float[]{cur.yaw(), cur.pitch()},
                    localInShot / (float) CAMP_TRANSITION_TICKS);
            }
            if (index > 0 && localInShot < CAMP_TRANSITION_TICKS) {
                CameraFrame prev = campShotCamera(index - 1, tickDelta, 1.0f);
                return blendFrame(prev.pos(), new float[]{prev.yaw(), prev.pitch()},
                    cur.pos(), new float[]{cur.yaw(), cur.pitch()},
                    localInShot / (float) CAMP_TRANSITION_TICKS);
            }
            return cur;
        }
        CameraFrame last = campShotCamera(n - 1, tickDelta, 1.0f);
        float t = MathHelper.clamp((tick - shotsEnd) / (float) outro, 0.0f, 1.0f);
        if (tick >= duration) return new CameraFrame(start, startYaw, startPitch);
        return blendFrame(last.pos(), new float[]{last.yaw(), last.pitch()}, start, startLook, t);
    }

    /** Petit tour aérien du Camp central (une seule fois, sans verrouiller le joueur). */
    private static CameraFrame sampleCampCentralTour(float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        float p = MathHelper.clamp((elapsed + tickDelta) / (float) duration, 0.0f, 1.0f);
        float tour = smooth(MathHelper.clamp((p - 0.10f) / 0.78f, 0.0f, 1.0f));
        double angle = Math.toRadians(-35.0 + 295.0 * tour);
        double radius = 7.2;
        double height = center.y + 3.6 + 0.45 * Math.sin(Math.PI * tour);
        Vec3d camPos = new Vec3d(
            center.x + Math.cos(angle) * radius,
            height,
            center.z + Math.sin(angle) * radius);
        float[] look = lookAt(camPos, new Vec3d(center.x, center.y + 0.35, center.z));
        Vec3d playerEye = client.player != null ? client.player.getEyePos() : playerStartPos();
        float liveYaw = client.player != null ? client.player.getYaw() : startYaw;
        float livePitch = client.player != null ? client.player.getPitch() : startPitch;
        Vec3d start = playerStartPos();
        float[] startLook = new float[]{startYaw, startPitch};
        if (p < 0.10f) {
            float t = p / 0.10f;
            float e = smooth(t);
            Vec3d from = start != null ? start : playerEye;
            return new CameraFrame(
                lerp(from, camPos, e),
                from == start ? startYaw + MathHelper.wrapDegrees(look[0] - startYaw) * e
                    : liveYaw + MathHelper.wrapDegrees(look[0] - liveYaw) * e,
                MathHelper.lerp(e, startPitch, look[1]));
        }
        if (p > 0.90f) {
            float t = (p - 0.90f) / 0.10f;
            float e = smooth(t);
            return new CameraFrame(
                lerp(camPos, playerEye, e),
                look[0] + MathHelper.wrapDegrees(liveYaw - look[0]) * e,
                MathHelper.lerp(e, look[1], livePitch));
        }
        return new CameraFrame(camPos, look[0], look[1]);
    }

    private static CameraFrame sampleGoblinKingIntro(float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        float p = MathHelper.clamp((elapsed + tickDelta) / (float) duration, 0.0f, 1.0f);
        Vec3d dir = horizontalDir(center, entrance, doorYaw);
        Vec3d side = new Vec3d(-dir.z, 0.0, dir.x);
        Vec3d start = playerStartPos();
        float[] startLook = new float[]{startYaw, startPitch};

        Entity boss = client.world != null ? client.world.getEntityById(bossEntityId) : null;
        Vec3d bossPos = boss != null ? boss.getLerpedPos(tickDelta) : center;
        Vec3d kingFocus = new Vec3d(bossPos.x, center.y + 2.0, bossPos.z);

        // 0.10–0.52 : orbite devant le trône pendant qu'il se lève.
        float orbitP = smooth(MathHelper.clamp((p - 0.10f) / 0.42f, 0.0f, 1.0f));
        double orbitAngle = Math.toRadians(-18.0 + 30.0 * orbitP);
        double orbitDist = 4.15;
        Vec3d orbitPos = new Vec3d(
            center.x + dir.x * Math.cos(orbitAngle) * orbitDist
                + side.x * Math.sin(orbitAngle) * orbitDist * 0.55,
            center.y + 3.55 + 0.25 * orbitP,
            center.z + dir.z * Math.cos(orbitAngle) * orbitDist
                + side.z * Math.sin(orbitAngle) * orbitDist * 0.55);
        float[] orbitLook = lookAt(orbitPos, kingFocus);

        // 0.585–0.84 : caméra depuis les yeux du Roi, panoramique sur la salle
        // pendant que les serviteurs apparaissent devant lui.
        Vec3d povPos = new Vec3d(
            bossPos.x + dir.x * 1.15,
            bossPos.y + 3.05,
            bossPos.z + dir.z * 1.15);
        float revealP = smooth(MathHelper.clamp((p - 0.585f) / 0.255f, 0.0f, 1.0f));
        double pan = Math.toRadians(-28.0 + 56.0 * revealP);
        Vec3d panDir = new Vec3d(
            dir.x * Math.cos(pan) + side.x * Math.sin(pan),
            0.0,
            dir.z * Math.cos(pan) + side.z * Math.sin(pan));
        Vec3d povTarget = povPos.add(panDir.multiply(7.0)).add(0.0, -1.55, 0.0);
        float[] povLook = lookAt(povPos, povTarget);

        double startPan = Math.toRadians(-28.0);
        Vec3d startPanDir = new Vec3d(
            dir.x * Math.cos(startPan) + side.x * Math.sin(startPan),
            0.0,
            dir.z * Math.cos(startPan) + side.z * Math.sin(startPan));
        Vec3d povStartTarget = povPos.add(startPanDir.multiply(7.0)).add(0.0, -1.55, 0.0);
        float[] povStartLook = lookAt(povPos, povStartTarget);

        if (p < 0.10f) return blendFrame(start, startLook, orbitPos, orbitLook, p / 0.10f);
        if (p < 0.52f) return new CameraFrame(orbitPos, orbitLook[0], orbitLook[1]);
        if (p < 0.585f) {
            return blendFrame(orbitPos, orbitLook, povPos, povStartLook, (p - 0.52f) / 0.065f);
        }
        if (p < 0.84f) return new CameraFrame(povPos, povLook[0], povLook[1]);
        if (p < 0.985f) {
            return blendFrame(povPos, povLook, start, startLook, (p - 0.84f) / 0.145f);
        }
        return new CameraFrame(start, startYaw, startPitch);
    }

    /** Centre du coffre de boss à l'instant donné (chute verticale t² identique au serveur). */
    private static Vec3d chestCenterAt(float tick) {
        Vec3d base = chestBase != null ? chestBase : new Vec3d(center.x, center.y + 0.5, center.z);
        if (chestStartTick < 0 || chestFallTicks <= 0) return base;
        double t = MathHelper.clamp((tick - chestStartTick) / (double) chestFallTicks, 0.0, 1.0);
        return new Vec3d(base.x, base.y + chestFallHeight * (1.0 - t * t), base.z);
    }

    private static CameraFrame sampleGoblinKingDeath(float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        float tick = elapsed + tickDelta;
        float p = MathHelper.clamp(tick / (float) duration, 0.0f, 1.0f);
        Vec3d dir = horizontalDir(center, entrance, doorYaw);
        Vec3d side = new Vec3d(-dir.z, 0.0, dir.x);
        Vec3d start = playerStartPos();
        float[] startLook = new float[]{startYaw, startPitch};

        Entity boss = client.world != null ? client.world.getEntityById(bossEntityId) : null;
        Vec3d bossPos = boss != null ? boss.getLerpedPos(tickDelta) : center;

        // 0.14–0.22 : orbite serrée pendant l'effondrement du Roi.
        float orbitP = smooth(MathHelper.clamp((p - 0.14f) / 0.08f, 0.0f, 1.0f));
        double angle = Math.toRadians(-20.0 + 42.0 * orbitP);
        double dist = 4.25;
        Vec3d orbitPos = new Vec3d(
            center.x + dir.x * Math.cos(angle) * dist + side.x * Math.sin(angle) * dist * 0.6,
            center.y + 3.55 - 0.35 * orbitP,
            center.z + dir.z * Math.cos(angle) * dist + side.z * Math.sin(angle) * dist * 0.6);
        Vec3d collapseFocus = new Vec3d(bossPos.x, center.y + 2.6 - 1.5 * orbitP, bossPos.z);
        float[] orbitLook = lookAt(orbitPos, collapseFocus);

        // Caméra basse qui lève les yeux vers le coffre et le suit jusqu'au sol.
        Vec3d watchPos = new Vec3d(
            center.x + dir.x * 3.35 + side.x * 0.95,
            center.y + 1.65,
            center.z + dir.z * 3.35 + side.z * 0.95);
        float[] skyLook = lookAt(watchPos, chestCenterAt(tick));
        float[] orbitEndLook = lookAt(orbitPos, new Vec3d(center.x, center.y + 1.5, center.z));
        float[] chestStartLook = lookAt(watchPos,
            new Vec3d(chestBaseOrCenter().x, chestBaseOrCenter().y + BossCutsceneBase.CHEST_FALL_HEIGHT, chestBaseOrCenter().z));

        if (p < 0.14f) return blendFrame(start, startLook, orbitPos, orbitLook, p / 0.14f);
        if (p < 0.22f) return new CameraFrame(orbitPos, orbitLook[0], orbitLook[1]);
        if (p < 0.29f) {
            return blendFrame(orbitPos, orbitEndLook, watchPos, chestStartLook, (p - 0.22f) / 0.07f);
        }
        if (p < 0.74f) return new CameraFrame(watchPos, skyLook[0], skyLook[1]);
        if (p < 0.985f) return blendFrame(watchPos, skyLook, start, startLook, (p - 0.74f) / 0.245f);
        return new CameraFrame(start, startYaw, startPitch);
    }

    private static Vec3d chestBaseOrCenter() {
        return chestBase != null ? chestBase : new Vec3d(center.x, center.y + 0.5, center.z);
    }

    private static CameraFrame sampleMinotaurIntro(float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        float p = MathHelper.clamp((elapsed + tickDelta) / (float) duration, 0.0f, 1.0f);
        Vec3d dir = new Vec3d(entrance.x - center.x, 0.0, entrance.z - center.z);
        double len = dir.horizontalLength();
        if (len < 0.01) {
            double rad = Math.toRadians(doorYaw);
            dir = new Vec3d(-Math.sin(rad), 0.0, Math.cos(rad));
            len = 1.0;
        }
        dir = dir.multiply(1.0 / len);
        Vec3d side = new Vec3d(-dir.z, 0.0, dir.x);
        Vec3d start = playerStartPos();
        float[] startLook = new float[]{startYaw, startPitch};

        Entity boss = client.world != null ? client.world.getEntityById(bossEntityId) : null;
        Vec3d bossPos = boss != null ? boss.getLerpedPos(tickDelta) : center.add(0.0, 8.0, 0.0);

        // Points vérifiés dans le volume d'air réel de la Centrale (centre vrai 10,10).
        Vec3d camA = new Vec3d(
            center.x + dir.x * 2.0 + side.x * -1.5,
            center.y + 3.2,
            center.z + dir.z * 2.0 + side.z * -1.5);
        Vec3d camB = new Vec3d(
            center.x + dir.x * -2.0 + side.x * -1.0,
            center.y + 3.2,
            center.z + dir.z * -2.0 + side.z * -1.0);
        float[] lookA = lookAt(camA, bossPos.add(0.0, 1.8, 0.0));
        float[] lookB = lookAt(camB, entrance.add(0.0, 0.3, 0.0));

        if (p < 0.16f) return blendFrame(start, startLook, camA, lookA, p / 0.16f);
        if (p < 0.34f) {
            float t = smooth((p - 0.16f) / 0.18f);
            Vec3d pushed = new Vec3d(
                center.x + dir.x * MathHelper.lerp(t, 2.0f, 1.35f) + side.x * -1.5,
                center.y + 3.2 + 0.2 * Math.sin(Math.PI * t),
                center.z + dir.z * MathHelper.lerp(t, 2.0f, 1.35f) + side.z * -1.5);
            float[] lookPush = lookAt(pushed, bossPos.add(0.0, 1.8, 0.0));
            return new CameraFrame(pushed, lookPush[0], lookPush[1]);
        }
        if (p < 0.44f) return blendFrame(camA, lookA, camB, lookB, (p - 0.34f) / 0.10f);
        if (p < 0.68f) return new CameraFrame(camB, lookB[0], lookB[1]);
        if (p < 0.985f) return blendFrame(camB, lookB, start, startLook, (p - 0.68f) / 0.305f);
        return new CameraFrame(start, startYaw, startPitch);
    }

    private static CameraFrame sampleMinotaurDeath(float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        float tick = elapsed + tickDelta;
        float p = MathHelper.clamp(tick / (float) duration, 0.0f, 1.0f);
        Vec3d dir = new Vec3d(entrance.x - center.x, 0.0, entrance.z - center.z);
        double len = dir.horizontalLength();
        if (len < 0.01) {
            double rad = Math.toRadians(doorYaw);
            dir = new Vec3d(-Math.sin(rad), 0.0, Math.cos(rad));
            len = 1.0;
        }
        dir = dir.multiply(1.0 / len);
        Vec3d side = new Vec3d(-dir.z, 0.0, dir.x);
        Vec3d start = playerStartPos();
        float[] startLook = new float[]{startYaw, startPitch};

        Entity boss = client.world != null ? client.world.getEntityById(bossEntityId) : null;
        Vec3d focus = boss != null ? boss.getLerpedPos(tickDelta).add(0.0, 1.1, 0.0)
            : new Vec3d(center.x, center.y + 1.1, center.z);
        // 0–0.44 : orbite compacte pendant l'effondrement / décomposition.
        float orbitP = MathHelper.clamp(p / 0.44f, 0.0f, 1.0f);
        float orbitAngle = (float) Math.toRadians(-35.0 + 95.0 * orbitP);
        Vec3d orbitPos = new Vec3d(
            center.x + Math.cos(orbitAngle) * 2.7 * dir.x + Math.sin(orbitAngle) * 2.7 * side.x,
            center.y + 3.2,
            center.z + Math.cos(orbitAngle) * 2.7 * dir.z + Math.sin(orbitAngle) * 2.7 * side.z);
        float[] orbitLook = lookAt(orbitPos, focus);
        float[] orbitEndLook = lookAt(orbitPos, new Vec3d(center.x, center.y + 1.1, center.z));

        // Caméra basse dédiée à la chute : elle vise le point d'apparition puis
        // suit le coffre centimètre par centimètre jusqu'à l'atterrissage.
        Vec3d watchPos = new Vec3d(
            center.x + dir.x * -1.5 + side.x * 2.2,
            center.y + 1.65,
            center.z + dir.z * -1.5 + side.z * 2.2);
        float[] skyLook = lookAt(watchPos, chestCenterAt(tick));
        Vec3d baseChest = chestBaseOrCenter();
        float[] chestStartLook = lookAt(watchPos,
            new Vec3d(baseChest.x, baseChest.y + BossCutsceneBase.CHEST_FALL_HEIGHT, baseChest.z));

        Vec3d gatePos = new Vec3d(
            center.x + dir.x * -2.0 + side.x * -1.0,
            center.y + 3.2,
            center.z + dir.z * -2.0 + side.z * -1.0);
        Vec3d gateFocus = new Vec3d(
            center.x + dir.x * (len * 0.45), center.y + 1.6,
            center.z + dir.z * (len * 0.45));
        float[] gateLook = lookAt(gatePos, gateFocus);

        if (p < 0.44f) return new CameraFrame(orbitPos, orbitLook[0], orbitLook[1]);
        if (p < 0.50f) {
            return blendFrame(orbitPos, orbitEndLook, watchPos, chestStartLook, (p - 0.44f) / 0.06f);
        }
        if (p < 0.76f) return new CameraFrame(watchPos, skyLook[0], skyLook[1]);
        if (p < 0.84f) return blendFrame(watchPos, skyLook, gatePos, gateLook, (p - 0.76f) / 0.08f);
        if (p < 0.92f) return new CameraFrame(gatePos, gateLook[0], gateLook[1]);
        if (p < 0.985f) return blendFrame(gatePos, gateLook, start, startLook, (p - 0.92f) / 0.065f);
        return new CameraFrame(start, startYaw, startPitch);
    }

    // ------------------------------------------------------------------
    // Araignée de l'Intendant : descente au fil, vue depuis le plafond,
    // ronde rapide et défaite avec coffre tombant du ciel.
    // ------------------------------------------------------------------

    private static Vec3d spiderBossPos(float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        Entity boss = client.world != null ? client.world.getEntityById(bossEntityId) : null;
        if (boss != null) return boss.getLerpedPos(tickDelta);
        return new Vec3d(center.x, center.y + 4.2, center.z);
    }

    /** Axe de la salle du piano (du fond vers le piano). */
    private static Vec3d spiderRoomDir() {
        double rad = Math.toRadians(doorYaw);
        Vec3d d = new Vec3d(-Math.sin(rad), 0.0, Math.cos(rad));
        if (d.horizontalLength() < 0.01) return horizontalDir(entrance, center, doorYaw);
        return d.normalize();
    }

    /** Géométrie sûre de l'aile de l'Intendant, synchronisée par le boss. */
    private static Vec3d[] spiderGeom() {
        if (SPIDER_GEOM != null) return SPIDER_GEOM;
        int n = com.dungeonmod.entity.AraigneeEntity.SCENE_COUNT;
        Vec3d[] g = new Vec3d[n];
        Vec3d dir = spiderRoomDir();
        Vec3d side = new Vec3d(-dir.z, 0.0, dir.x);
        Vec3d fallback = new Vec3d(center.x - dir.x * 2.6 + side.x * 0.5, center.y + 0.95,
            center.z - dir.z * 2.6 + side.z * 0.5);
        for (int i = 0; i < n; i++) g[i] = center;
        g[com.dungeonmod.entity.AraigneeEntity.SCENE_INT1_CENTER] = center;
        g[com.dungeonmod.entity.AraigneeEntity.SCENE_INT2_GATHER] = center;
        g[com.dungeonmod.entity.AraigneeEntity.SCENE_INT3_CENTER] = center;
        g[com.dungeonmod.entity.AraigneeEntity.SCENE_DOOR] = entrance;
        g[com.dungeonmod.entity.AraigneeEntity.SCENE_DOORWAY12] = center;
        g[com.dungeonmod.entity.AraigneeEntity.SCENE_DOORWAY23] = center;
        g[com.dungeonmod.entity.AraigneeEntity.SCENE_DOOR_FRONT] = center;
        g[com.dungeonmod.entity.AraigneeEntity.SCENE_CAM_PIANO] = fallback;
        g[com.dungeonmod.entity.AraigneeEntity.SCENE_CAM_INT2] = fallback;
        g[com.dungeonmod.entity.AraigneeEntity.SCENE_CAM_INT1] = fallback;
        g[com.dungeonmod.entity.AraigneeEntity.SCENE_CAM_DOOR] = fallback;
        g[com.dungeonmod.entity.AraigneeEntity.SCENE_PIANO] =
            center.add(dir.multiply(2.6)).add(0.0, 1.35, 0.0);
        g[com.dungeonmod.entity.AraigneeEntity.SCENE_CEILING] = new Vec3d(0.0, center.y + 5.5, 0.0);
        MinecraftClient client = MinecraftClient.getInstance();
        Entity e = client.world != null ? client.world.getEntityById(bossEntityId) : null;
        if (e instanceof com.dungeonmod.entity.AraigneeEntity a) {
            parseGeometry(g, a.getSceneData());
        }
        SPIDER_GEOM = g;
        return g;
    }

    private static void parseGeometry(Vec3d[] g, String data) {
        if (data == null || data.isEmpty()) return;
        String[] parts = data.split(";");
        for (int i = 0; i < Math.min(g.length, parts.length); i++) {
            String[] xyz = parts[i].split(",");
            if (xyz.length != 3) continue;
            try {
                g[i] = new Vec3d(Double.parseDouble(xyz[0]), Double.parseDouble(xyz[1]),
                    Double.parseDouble(xyz[2]));
            } catch (NumberFormatException ignored) { }
        }
    }

    private static CameraFrame frameAt(Vec3d pos, Vec3d target) {
        float[] look = lookAt(pos, target);
        return new CameraFrame(pos, look[0], look[1]);
    }

    private static CameraFrame spiderPovFrame(float tick, float tickDelta, Vec3d[] g) {
        Vec3d bossPos = spiderBossPos(tickDelta);
        Vec3d gather = g[com.dungeonmod.entity.AraigneeEntity.SCENE_INT2_GATHER];
        // Caméra placée devant la tête de l'araignée (pas au-dessus de son corps) :
        // on regarde vers les joueurs, son modèle reste derrière la caméra.
        MinecraftClient client = MinecraftClient.getInstance();
        Entity b = client.world != null ? client.world.getEntityById(bossEntityId) : null;
        Vec3d forward;
        if (b != null) {
            double yaw = Math.toRadians(b.getYaw());
            forward = new Vec3d(-Math.sin(yaw), 0.0, Math.cos(yaw));
            if (forward.horizontalLength() < 0.1) forward = horizontalDir(bossPos, gather, 0f);
        } else {
            forward = horizontalDir(bossPos, gather, 0f);
        }
        Vec3d pos = bossPos.add(forward.multiply(1.35)).add(0.0, 0.55, 0.0);
        Vec3d axis = g[com.dungeonmod.entity.AraigneeEntity.SCENE_DOORWAY12].subtract(gather);
        axis = new Vec3d(axis.x, 0.0, axis.z);
        if (axis.horizontalLength() < 0.1) {
            Vec3d d = spiderRoomDir();
            axis = new Vec3d(-d.z, 0.0, d.x);
        } else {
            axis = axis.normalize();
        }
        // Cible : les joueurs regroupés (moyenne), avec un lent panoramique.
        Vec3d avg = Vec3d.ZERO;
        int count = 0;
        if (client.world != null) {
            for (var p : client.world.getPlayers()) {
                if (p.squaredDistanceTo(gather) > 18.0 * 18.0) continue;
                avg = avg.add(p.getLerpedPos(tickDelta));
                count++;
            }
        }
        Vec3d focus = count > 0 ? avg.multiply(1.0 / count) : gather;
        float t = MathHelper.clamp((tick - 224.0f) / 24.0f, 0.0f, 1.0f);
        double sweep = -0.35 + 0.7 * smooth(t);
        Vec3d target = new Vec3d(focus.x + axis.x * sweep, focus.y + 0.75, focus.z + axis.z * sweep);
        return frameAt(pos, target);
    }

    private static CameraFrame sampleSpiderIntro(float tickDelta) {
        float tick = elapsed + tickDelta;
        Vec3d[] g = spiderGeom();
        Vec3d int2 = g[com.dungeonmod.entity.AraigneeEntity.SCENE_INT2_GATHER];
        Vec3d int3 = g[com.dungeonmod.entity.AraigneeEntity.SCENE_INT3_CENTER];
        Vec3d door = g[com.dungeonmod.entity.AraigneeEntity.SCENE_DOOR];
        Vec3d dw12 = g[com.dungeonmod.entity.AraigneeEntity.SCENE_DOORWAY12];
        Vec3d dw23 = g[com.dungeonmod.entity.AraigneeEntity.SCENE_DOORWAY23];
        Vec3d camPiano = g[com.dungeonmod.entity.AraigneeEntity.SCENE_CAM_PIANO];
        Vec3d camInt2 = g[com.dungeonmod.entity.AraigneeEntity.SCENE_CAM_INT2];
        Vec3d camInt1 = g[com.dungeonmod.entity.AraigneeEntity.SCENE_CAM_INT1];
        Vec3d camDoor = g[com.dungeonmod.entity.AraigneeEntity.SCENE_CAM_DOOR];
        double ceilingY = g[com.dungeonmod.entity.AraigneeEntity.SCENE_CEILING].y;
        Vec3d start = playerStartPos();
        float[] startLook = new float[]{startYaw, startPitch};
        Vec3d bossPos = spiderBossPos(tickDelta);
        Vec3d bossFocus = bossPos.add(0.0, 0.65, 0.0);

        // Plan 1 (0–28) : la porte en fer claque. Tremblement bref, puis silence.
        if (tick < 28.0f) {
            float t = smooth(MathHelper.clamp(tick / 28.0f, 0.0f, 1.0f));
            Vec3d pos = lerp(camDoor, door, 0.07f * t);
            Vec3d target = door.add(0.0, 0.15, 0.0);
            if (tick >= 8.0f && tick < 22.0f) {
                float decay = 1.0f - MathHelper.clamp((tick - 8.0f) / 14.0f, 0.0f, 1.0f);
                float sh = 0.045f * decay;
                pos = pos.add(MathHelper.sin(tick * 3.1f) * sh, MathHelper.cos(tick * 4.3f) * sh * 0.7,
                    MathHelper.sin(tick * 5.7f) * sh * 0.6);
                Vec3d shake = new Vec3d(MathHelper.sin(tick * 4.1f) * sh, MathHelper.cos(tick * 3.3f) * sh, 0.0);
                target = target.add(shake);
            }
            return frameAt(pos, target);
        }
        // Plan 2 (28–96) : dans la salle du piano, elle se déroule au fil.
        if (tick < 96.0f) {
            float t = MathHelper.clamp((tick - 28.0f) / 68.0f, 0.0f, 1.0f);
            Vec3d pos = lerp(camPiano, int3, smooth(t) * 0.12f);
            pos = new Vec3d(pos.x, camPiano.y + 0.08 * t, pos.z);
            Vec3d focus = tick < 18.0f
                ? new Vec3d(int3.x, ceilingY - 0.7, int3.z)
                : bossFocus;
            return frameAt(pos, focus);
        }
        // Plan 3 (96–150) : coupe sur Int2 ; elle surgit, tourne autour des joueurs.
        if (tick < 150.0f) {
            Vec3d pos = camInt2;
            Vec3d target = tick < 112.0f ? dw23.add(0.0, 0.55, 0.0) : bossFocus;
            return frameAt(pos, target);
        }
        // Plan 4 (150–196) : coupe sur Int1 ; elle passe devant la porte close.
        if (tick < 196.0f) {
            Vec3d pos = camInt1;
            Vec3d target = bossFocus;
            if (tick < 156.0f) target = dw12.add(0.0, 0.55, 0.0);
            return frameAt(pos, target);
        }
        // Plan 5 (196–224) : retour dans Int2, elle remonte au fil au plafond.
        if (tick < 224.0f) {
            Vec3d pos = camInt2;
            Vec3d target = bossFocus;
            if (tick < 202.0f) target = dw12.add(0.0, 0.55, 0.0);
            return frameAt(pos, target);
        }
        // Plan 6 (224–248) : point de vue de l'araignée au plafond.
        if (tick < 248.0f) {
            return spiderPovFrame(tick, tickDelta, g);
        }
        // Plan 7 (248–268) : retour dans les yeux du joueur.
        if (tick < 268.0f) {
            CameraFrame end = spiderPovFrame(248.0f, tickDelta, g);
            float t = smooth((tick - 248.0f) / 20.0f);
            return blendFrame(end.pos(), new float[]{end.yaw(), end.pitch()}, start, startLook, t);
        }
        return new CameraFrame(start, startYaw, startPitch);
    }

    private static CameraFrame sampleSpiderDeath(float tickDelta) {
        float tick = elapsed + tickDelta;
        Vec3d[] g = spiderGeom();
        Vec3d door = g[com.dungeonmod.entity.AraigneeEntity.SCENE_DOOR];
        Vec3d camDoor = g[com.dungeonmod.entity.AraigneeEntity.SCENE_CAM_DOOR];
        Vec3d start = playerStartPos();
        float[] startLook = new float[]{startYaw, startPitch};
        Vec3d chestBase = chestBaseOrCenter();
        Vec3d bossPos = spiderBossPos(tickDelta);
        MinecraftClient client = MinecraftClient.getInstance();
        Entity bossEntity = client.world != null ? client.world.getEntityById(bossEntityId) : null;
        Vec3d bossFocus = bossEntity != null ? bossPos.add(0.0, 0.55, 0.0)
            : new Vec3d(chestBase.x, chestBase.y + 0.5, chestBase.z);

        // Ancre de caméra sûre la plus proche du lieu de la défaite.
        int bestIdx = com.dungeonmod.entity.AraigneeEntity.SCENE_CAM_INT2;
        double bestD = Double.MAX_VALUE;
        int[] candidates = {com.dungeonmod.entity.AraigneeEntity.SCENE_CAM_INT2,
            com.dungeonmod.entity.AraigneeEntity.SCENE_CAM_INT1,
            com.dungeonmod.entity.AraigneeEntity.SCENE_CAM_PIANO};
        for (int idx : candidates) {
            Vec3d a = g[idx];
            double d = a.squaredDistanceTo(chestBase.x, a.y, chestBase.z);
            if (d < bestD) { bestD = d; bestIdx = idx; }
        }
        Vec3d anchor = g[bestIdx];

        // 0–120 : effondrement puis chute du coffre, cadrés depuis l'ancre de la salle.
        if (tick < 120.0f) {
            float push = smooth(MathHelper.clamp(tick / 110.0f, 0.0f, 1.0f)) * 0.16f;
            Vec3d pos = lerp(anchor, new Vec3d(chestBase.x, anchor.y, chestBase.z), push);
            Vec3d target;
            if (tick < 48.0f) {
                target = bossFocus;
            } else {
                Vec3d dissolve = new Vec3d(chestBase.x, chestBase.y + 0.45, chestBase.z);
                float t = smooth(MathHelper.clamp((tick - 48.0f) / 16.0f, 0.0f, 1.0f));
                target = lerp(dissolve, chestCenterAt(tick), t);
            }
            return frameAt(pos, target);
        }
        // 120–142 : coupe sur la porte en fer qui se rouvre.
        if (tick < 142.0f) {
            return frameAt(camDoor, door.add(0.0, 0.25, 0.0));
        }
        // 142–150 : retour direct dans les yeux du joueur (coupe franche, sans traverser les murs).
        return new CameraFrame(start, startYaw, startPitch);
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
        if (!active) return;
        MinecraftClient client = MinecraftClient.getInstance();
        int width = client.getWindow().getScaledWidth();
        int height = client.getWindow().getScaledHeight();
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
