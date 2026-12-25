package com.dungeonmod.entity;

import com.dungeonmod.entity.boss.BossAnimation;
import com.dungeonmod.entity.boss.BossEntity;
import com.dungeonmod.entity.boss.BossGate;
import com.dungeonmod.entity.boss.BossPhase;
import com.dungeonmod.entity.boss.BossRoom;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

import java.util.ArrayList;
import java.util.List;

/**
 * Boss de l'Intendant : l'Araignée géante qui hante la salle au piano.
 *
 * <p>Elle se tient d'abord tapie au plafond, invisible, pendant que le piano
 * joue sa valse (les notes se précisent quand le joueur approche). Quand il
 * arrive au piano, la porte en fer se referme et la cinématique d'intro la
 * fait descendre au fil, courir dans la pièce puis regagner le plafond.
 * Pendant le combat elle alterne plafond (à l'envers) et sol, crache des
 * toiles, bondit, mord et pond des mini-araignées ; à 50 % de vie elle entre
 * en fureur (phase 2).</p>
 */
public class AraigneeEntity extends BossEntity {

    public static final EntityType<AraigneeEntity> TYPE = Registry.register(
        Registries.ENTITY_TYPE, Identifier.of("dungeonmod", "araignee"),
        EntityType.Builder.<AraigneeEntity>create(AraigneeEntity::new, net.minecraft.entity.SpawnGroup.MONSTER)
            .dimensions(2.2f, 1.3f).maxTrackingRange(10).trackingTickInterval(1)
            .build(RegistryKey.of(Registries.ENTITY_TYPE.getKey(), Identifier.of("dungeonmod", "araignee")))
    );

    public static final double MAX_HEALTH = 200.0;
    public static final int MODE_CEILING = 0;
    public static final int MODE_THREAD = 1;
    public static final int MODE_GROUND = 2;
    /** Distance horizontale au piano qui déclenche la cinématique. */
    public static final double TRIGGER_DISTANCE = 2.7;
    /** Distance à partir de laquelle le piano commence à être audible. */
    public static final double PIANO_HEAR_DISTANCE = 14.0;
    /** Rayon d'activation des mini-araignées liées au boss. */
    public static final double MINION_LINK_RADIUS = 30.0;

    private static final TrackedData<Integer> MOVE_MODE =
        DataTracker.registerData(AraigneeEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Boolean> PHASE_TWO =
        DataTracker.registerData(AraigneeEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<String> SCENE_DATA =
        DataTracker.registerData(AraigneeEntity.class, TrackedDataHandlerRegistry.STRING);

    // Points de la scène de l'aile de l'Intendant (synchronisés au client pour les caméras).
    public static final int SCENE_INT1_CENTER = 0;
    public static final int SCENE_INT2_GATHER = 1;
    public static final int SCENE_INT3_CENTER = 2;
    public static final int SCENE_DOOR = 3;
    /** Passage entre Int1 et Int2. */
    public static final int SCENE_DOORWAY12 = 4;
    /** Passage entre Int2 et Int3 (salle du piano). */
    public static final int SCENE_DOORWAY23 = 5;
    /** Point au sol devant la porte en fer, côté Int1. */
    public static final int SCENE_DOOR_FRONT = 6;
    public static final int SCENE_CAM_PIANO = 7;
    public static final int SCENE_CAM_INT2 = 8;
    public static final int SCENE_CAM_INT1 = 9;
    public static final int SCENE_CAM_DOOR = 10;
    public static final int SCENE_PIANO = 11;
    /** y = hauteur du plafond (x,z inutilisés). */
    public static final int SCENE_CEILING = 12;
    public static final int SCENE_COUNT = 13;

    private final AraigneeCombat combat = new AraigneeCombat(this);
    private final List<BlockPos> doorBlocks = new ArrayList<>();
    private final List<BlockPos> lightBlocks = new ArrayList<>();
    private final Vec3d[] scene = new Vec3d[SCENE_COUNT];
    private String sceneData = "";
    private int welcomeTicks = 0;
    private Vec3d doorCenter = Vec3d.ZERO;
    private BlockPos pianoPos = BlockPos.ORIGIN;
    private Vec3d stageCenter = Vec3d.ZERO;
    private double groundY = 0.0;
    private double ceilingY = 6.0;
    private Vec3d wingCenter = Vec3d.ZERO;
    private double wingHeight = 8.0;
    private int pianoTick = 0;
    private int pianoStep = 0;
    private boolean doorClosed = false;

    public AraigneeEntity(EntityType<? extends PathAwareEntity> type, World world) {
        super(type, world);
        this.setNoGravity(true);
        java.util.Arrays.fill(scene, Vec3d.ZERO);
    }

    // ------------------------------------------------------------------
    // Configuration de la salle (au spawn et après chargement NBT)
    // ------------------------------------------------------------------

    public void configureWing(BossRoom wing, BlockPos pianoPos, Vec3d[] scenePoints,
                              List<BlockPos> doorLowerBlocks, Vec3d doorCenter,
                              double groundY, double ceilingY) {
        this.room = wing;
        if (scenePoints != null) {
            for (int i = 0; i < Math.min(SCENE_COUNT, scenePoints.length); i++) {
                scene[i] = scenePoints[i] != null ? scenePoints[i] : Vec3d.ZERO;
            }
        }
        if (scene[SCENE_INT3_CENTER].equals(Vec3d.ZERO)) {
            scene[SCENE_INT3_CENTER] = new Vec3d(wing.centerX(), groundY, wing.centerZ());
        }
        this.stageCenter = scene[SCENE_INT3_CENTER];
        this.pianoPos = pianoPos;
        this.groundY = groundY;
        this.ceilingY = ceilingY;
        this.doorBlocks.clear();
        if (doorLowerBlocks != null) this.doorBlocks.addAll(doorLowerBlocks);
        this.doorCenter = doorCenter != null ? doorCenter : Vec3d.ZERO;
        if (wing != null && wing.isDefined()) {
            this.wingCenter = new Vec3d(wing.centerX(), groundY, wing.centerZ());
        } else {
            this.wingCenter = stageCenter;
        }
        this.wingHeight = Math.max(4.0, ceilingY - groundY + 2.0);
        rebuildSceneData();
        dataTracker.set(SCENE_DATA, this.sceneData);
    }

    public Vec3d getScenePoint(int index) {
        if (index < 0 || index >= SCENE_COUNT) return Vec3d.ZERO;
        Vec3d v = scene[index];
        return v != null ? v : Vec3d.ZERO;
    }

    public String getSceneData() {
        return dataTracker.get(SCENE_DATA);
    }

    private void rebuildSceneData() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < SCENE_COUNT; i++) {
            Vec3d v = scene[i] != null ? scene[i] : Vec3d.ZERO;
            if (i > 0) sb.append(';');
            sb.append(String.format(java.util.Locale.ROOT, "%.4f,%.4f,%.4f", v.x, v.y, v.z));
        }
        sceneData = sb.toString();
    }

    private void parseSceneData(String data) {
        if (data == null || data.isEmpty()) return;
        String[] parts = data.split(";");
        for (int i = 0; i < Math.min(SCENE_COUNT, parts.length); i++) {
            String[] xyz = parts[i].split(",");
            if (xyz.length != 3) continue;
            try {
                scene[i] = new Vec3d(Double.parseDouble(xyz[0]), Double.parseDouble(xyz[1]),
                    Double.parseDouble(xyz[2]));
            } catch (NumberFormatException ignored) { }
        }
        sceneData = data;
        stageCenter = scene[SCENE_INT3_CENTER];
    }

    public double getGroundY() { return groundY; }
    public double getCeilingY() { return ceilingY; }
    public Vec3d getStageCenter() { return stageCenter; }
    public BlockPos getPianoPos() { return pianoPos; }
    public List<BlockPos> getDoorBlocks() { return doorBlocks; }
    public Vec3d getDoorCenter() { return doorCenter; }
    public boolean hasDoor() { return !doorBlocks.isEmpty(); }
    public Vec3d getPianoCenter() { return new Vec3d(pianoPos.getX() + 0.5, pianoPos.getY() + 0.55, pianoPos.getZ() + 0.5); }
    public Vec3d getInt1Center() { return getScenePoint(SCENE_INT1_CENTER); }
    public Vec3d getInt2Gather() { return getScenePoint(SCENE_INT2_GATHER); }
    public Vec3d getDoorway12() { return getScenePoint(SCENE_DOORWAY12); }
    public Vec3d getDoorway23() { return getScenePoint(SCENE_DOORWAY23); }
    public Vec3d getDoorFront() { return getScenePoint(SCENE_DOOR_FRONT); }
    public Vec3d getCamPiano() { return getScenePoint(SCENE_CAM_PIANO); }
    public Vec3d getCamInt2() { return getScenePoint(SCENE_CAM_INT2); }
    public Vec3d getCamInt1() { return getScenePoint(SCENE_CAM_INT1); }
    public Vec3d getCamDoor() { return getScenePoint(SCENE_CAM_DOOR); }
    public double getWingHeight() { return wingHeight; }
    public Vec3d getWingCenter() { return wingCenter; }

    public int getMoveMode() { return dataTracker.get(MOVE_MODE); }
    public void setMoveMode(int mode) { dataTracker.set(MOVE_MODE, mode); }
    public boolean isOnCeiling() { return getMoveMode() == MODE_CEILING; }

    public boolean isPhaseTwo() { return dataTracker.get(PHASE_TWO); }
    public void setPhaseTwo(boolean value) {
        dataTracker.set(PHASE_TWO, value);
    }

    /** Hauteur (Y d'entité) pour un mode de déplacement donné. */
    public double pinnedY(int mode) {
        return mode == MODE_CEILING ? ceilingY - getHeight() : groundY;
    }

    public void pinToMode() {
        setPosition(getX(), pinnedY(getMoveMode()), getZ());
        setVelocity(Vec3d.ZERO);
        fallDistance = 0;
    }

    public void snapToGround(double x, double z) {
        setMoveMode(MODE_GROUND);
        setPosition(x, groundY, z);
        setVelocity(Vec3d.ZERO);
    }

    public void snapToCeiling(double x, double z) {
        setMoveMode(MODE_CEILING);
        setPosition(x, ceilingY - getHeight(), z);
        setVelocity(Vec3d.ZERO);
    }

    // ------------------------------------------------------------------
    // Déplacement manuel (sol / plafond) et orientation
    // ------------------------------------------------------------------

    /** Avance horizontalement dans le mode courant, bloqué par les murs du donjon. */
    public void moveHorizontal(double dx, double dz, double speed) {
        double len = Math.hypot(dx, dz);
        if (len < 1e-4) {
            stopMoving();
            return;
        }
        double step = Math.min(speed, len);
        dx = dx / len * step;
        dz = dz / len * step;
        double bx = getX(), bz = getZ();
        move(MovementType.SELF, new Vec3d(dx, 0.0, dz));
        // On reste collé au plan de déplacement (sol ou plafond).
        double ny = pinnedY(getMoveMode());
        setPosition(getX(), ny, getZ());
        if (room.isDefined()) {
            double nx = MathHelper.clamp(getX(), room.minX() + 1.2, room.maxX() - 1.2);
            double nz = MathHelper.clamp(getZ(), room.minZ() + 1.2, room.maxZ() - 1.2);
            if (nx != getX() || nz != getZ()) setPosition(nx, ny, nz);
        }
        Vec3d actual = new Vec3d(getX() - bx, 0.0, getZ() - bz);
        // La vélocité non nulle pilote l'animation de marche GeckoLib.
        setVelocity(actual.x * 2.0, 0.0, actual.z * 2.0);
    }

    public void stopMoving() {
        setVelocity(Vec3d.ZERO);
    }

    public float yawToward(double tx, double tz) {
        return MathHelper.wrapDegrees((float) (Math.atan2(tz - getZ(), tx - getX()) * 180.0 / Math.PI) - 90.0f);
    }

    public void setOrientation(float yaw) {
        setYaw(yaw);
        setBodyYaw(yaw);
        setHeadYaw(yaw);
        prevYaw = yaw;
        prevBodyYaw = yaw;
        prevHeadYaw = yaw;
    }

    public void faceTowardPoint(double tx, double tz, float maxStepDeg) {
        double dx = tx - getX(), dz = tz - getZ();
        if (dx * dx + dz * dz < 1e-4) return;
        float target = yawToward(tx, tz);
        float current = getYaw();
        setOrientation(current + MathHelper.clamp(MathHelper.wrapDegrees(target - current), -maxStepDeg, maxStepDeg));
    }

    public void faceTowardPointImmediate(double tx, double tz) {
        if (Math.abs(tx - getX()) + Math.abs(tz - getZ()) < 1e-4) return;
        setOrientation(yawToward(tx, tz));
    }

    /** Longueur du fil de soie à afficher entre le plafond et le corps du boss. */
    public void spawnSilkThreadParticles() {
        if (!(getWorld() instanceof ServerWorld sw)) return;
        double top = ceilingY;
        double bottom = getY() + getHeight() * 0.55;
        if (top - bottom < 0.1) return;
        // Un fin chapelet de lucioles argentées plutôt qu'un faisceau épais.
        double span = top - bottom;
        int steps = Math.max(2, (int) Math.ceil(span / 0.45));
        double phase = (age * 0.17) % 1.0;
        double frac = Math.abs((phase * 2.0) % 2.0 - 1.0);
        double y = bottom + span * frac;
        sw.spawnParticles(ParticleTypes.END_ROD, getX(), y, getZ(), 1, 0.015, 0.02, 0.015, 0.0);
        if (age % 2 == 0) {
            double y2 = bottom + span * ((frac + 0.37) % 1.0);
            sw.spawnParticles(ParticleTypes.CRIT, getX(), y2, getZ(), 1, 0.02, 0.02, 0.02, 0.0);
        }
        if (age % 5 == 0 && steps > 0) {
            double y3 = bottom + span * sw.random.nextDouble();
            sw.spawnParticles(ParticleTypes.CLOUD, getX(), y3, getZ(), 1, 0.01, 0.01, 0.01, 0.0);
        }
    }

    // ------------------------------------------------------------------
    // Lumière de scène : la salle de l'Intendant s'illumine pendant la
    // cinématique, le combat et la défaite (blocs de lumière invisibles).
    // ------------------------------------------------------------------

    /** Durée (ticks) de la luminosité de scène ; rafraîchie tant que dure la rencontre. */
    public static final int SCENE_LIGHT_TICKS = 70;

    /** Éclaire la salle de l'Intendant pour un joueur (vision nocturne discrète, sans icône). */
    public static void applySceneLight(ServerPlayerEntity player) {
        if (player == null || player.isRemoved() || !player.isAlive()) return;
        player.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(
            net.minecraft.entity.effect.StatusEffects.NIGHT_VISION,
            SCENE_LIGHT_TICKS, 0, true, false, false));
    }

    /** Rafraîchit la lumière de scène pour tous les joueurs présents dans l'aile. */
    public void refreshSceneLight() {
        if (!(getWorld() instanceof ServerWorld sw)) return;
        for (ServerPlayerEntity p : sw.getPlayers()) {
            if (p.isSpectator()) continue;
            if (room.isDefined() && BossGate.inRoom(p, room, groundY, wingHeight + 2.0)) {
                applySceneLight(p);
            }
        }
    }

    public void placeCombatLights() {
        // Nettoyage d'éventuels anciens blocs de lumière sauvegardés.
        if (!lightBlocks.isEmpty()) removeCombatLights();
        refreshSceneLight();
    }

    public void removeCombatLights() {
        if (getWorld() instanceof ServerWorld sw) clearCombatLights(sw, lightBlocks);
        lightBlocks.clear();
    }

    public java.util.List<BlockPos> getCombatLightBlocks() {
        return new ArrayList<>(lightBlocks);
    }

    public static void clearCombatLights(ServerWorld world, List<BlockPos> positions) {
        if (world == null || positions == null) return;
        for (BlockPos pos : positions) {
            if (world.getBlockState(pos).isOf(net.minecraft.block.Blocks.LIGHT)) {
                world.setBlockState(pos, net.minecraft.block.Blocks.AIR.getDefaultState(), 3);
            }
        }
    }

    public boolean hasCombatLights() { return !lightBlocks.isEmpty(); }

    // ------------------------------------------------------------------
    // Porte en fer de l'Intendant
    // ------------------------------------------------------------------

    public void closeDoor() {
        if (doorClosed || doorBlocks.isEmpty()) return;
        doorClosed = true;
        if (getWorld() instanceof ServerWorld sw) {
            for (BlockPos pos : doorBlocks) {
                if (!com.dungeonmod.gameplay.CombatTimers.closeIronDoor(sw, pos)) continue;
                sw.spawnParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                    4, 0.35, 0.5, 0.35, 0.02);
                sw.spawnParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                    2, 0.25, 0.3, 0.25, 0.015);
            }
            sw.playSound(null, doorCenter.x, doorCenter.y, doorCenter.z,
                SoundEvents.BLOCK_IRON_DOOR_CLOSE, SoundCategory.HOSTILE, 2.0f, 0.55f);
            sw.playSound(null, doorCenter.x, doorCenter.y, doorCenter.z,
                SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.HOSTILE, 1.1f, 0.45f);
        }
    }

    public void openDoor() {
        if (doorBlocks.isEmpty()) return;
        doorClosed = false;
        if (getWorld() instanceof ServerWorld sw) {
            for (BlockPos pos : doorBlocks) {
                if (!com.dungeonmod.gameplay.CombatTimers.openIronDoor(sw, pos)) continue;
                sw.spawnParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                    3, 0.3, 0.45, 0.3, 0.02);
            }
            sw.playSound(null, doorCenter.x, doorCenter.y, doorCenter.z,
                SoundEvents.BLOCK_IRON_DOOR_OPEN, SoundCategory.BLOCKS, 1.8f, 0.65f);
        }
    }

    public boolean hasDoorBlock(BlockPos pos) {
        for (BlockPos p : doorBlocks) {
            if (p.equals(pos)) return true;
        }
        return false;
    }

    /** Vrai si un boss Araignée vivant scelle encore cette porte. */
    public static boolean isDoorSealedByBoss(ServerWorld world, BlockPos lowerPos) {
        if (world == null || lowerPos == null) return false;
        Box box = new Box(lowerPos).expand(48.0);
        for (AraigneeEntity e : world.getEntitiesByType(TYPE, box, b -> true)) {
            if (e.deadPermanent || e.getPhase() == BossPhase.DEAD) continue;
            if (e.hasDoorBlock(lowerPos.toImmutable())) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------
    // Mini-araignées liées
    // ------------------------------------------------------------------

    public void activateMinions() {
        if (!(getWorld() instanceof ServerWorld sw)) return;
        for (AraigneeMiniEntity mini : sw.getEntitiesByType(AraigneeMiniEntity.TYPE,
                getBoundingBox().expand(MINION_LINK_RADIUS, 6.0, MINION_LINK_RADIUS), e -> true)) {
            mini.linkBoss(getUuid());
            mini.setDormant(false);
        }
    }

    public void dismissMinions() {
        if (!(getWorld() instanceof ServerWorld sw)) return;
        for (AraigneeMiniEntity mini : sw.getEntitiesByType(AraigneeMiniEntity.TYPE,
                getBoundingBox().expand(MINION_LINK_RADIUS, 6.0, MINION_LINK_RADIUS),
                m -> m.getBossUuid() == null || getUuid().equals(m.getBossUuid()))) {
            Vec3d p = mini.getPos();
            sw.spawnParticles(ParticleTypes.POOF, p.x, p.y + 0.3, p.z, 10, 0.35, 0.25, 0.35, 0.025);
            sw.spawnParticles(ParticleTypes.SMOKE, p.x, p.y + 0.3, p.z, 6, 0.3, 0.2, 0.3, 0.02);
            mini.discard();
        }
    }

    // ------------------------------------------------------------------
    // Hooks BossEntity
    // ------------------------------------------------------------------

    @Override
    protected Text getBossBarName() { return Text.literal("§cAraignée de l'Intendant"); }
    @Override protected SoundEvent getWelcomeSound() { return SoundEvents.ENTITY_SPIDER_AMBIENT; }
    @Override protected Text getWelcomeMessage() { return Text.empty(); }
    @Override protected BossAnimation getIdleAnimation() { return AraigneeAttack.IDLE; }
    @Override protected BossAnimation getWalkAnimation() { return AraigneeAttack.WALK; }
    @Override protected int welcomeDurationTicks() { return AraigneeCutscene.INTRO_DURATION; }
    @Override protected int postAttackCooldownTicks() { return 22 + random.nextInt(16); }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(MOVE_MODE, MODE_CEILING);
        builder.add(PHASE_TWO, false);
        builder.add(SCENE_DATA, "");
    }

    @Override
    public void tick() {
        setNoGravity(true);
        fallDistance = 0;
        super.tick();
    }

    private static boolean isEnvironmental(DamageSource source) {
        if (source == null) return false;
        if (source.isIn(net.minecraft.registry.tag.DamageTypeTags.IS_FALL)
            || source.isIn(net.minecraft.registry.tag.DamageTypeTags.IS_FIRE)
            || source.isIn(net.minecraft.registry.tag.DamageTypeTags.IS_FREEZING)
            || source.isIn(net.minecraft.registry.tag.DamageTypeTags.IS_DROWNING)) return true;
        String n = source.getName();
        return "inWall".equals(n) || "cramming".equals(n) || "inFire".equals(n) || "onFire".equals(n);
    }

    @Override
    public boolean damage(ServerWorld world, DamageSource source, float amount) {
        if (getPhase() == BossPhase.IDLE || getPhase() == BossPhase.WELCOME) return false;
        // L'araignée ne doit jamais mourir asphyxiée dans un meuble ou brûlée par le décor.
        if (isEnvironmental(source)) return false;
        boolean result = super.damage(world, source, amount);
        if (!deadPermanent && getPhase() != BossPhase.DEAD
            && source.getAttacker() instanceof LivingEntity le && le != this) {
            setTarget(le);
        }
        return result;
    }

    /**
     * Bossbar + déclenchement de la cinématique quand un joueur s'approche du
     * piano (et non dès l'entrée dans l'aile, pour laisser la valse monter).
     */
    @Override
    protected void updateBossBar() {
        if (bossBar == null) return;
        bossBar.setPercent(getMaxHealth() > 0 ? getHealth() / getMaxHealth() : 0f);
        boolean visible = false;
        if (getWorld() instanceof ServerWorld sw) {
            Vec3d piano = getPianoCenter();
            double trigger = TRIGGER_DISTANCE;
            for (ServerPlayerEntity sp : sw.getPlayers()) {
                if (sp.isSpectator()) continue;
                if (!room.isDefined() || !BossGate.inRoom(sp, room, groundY, wingHeight + 2.0)) continue;
                if (getPhase() == BossPhase.COMBAT || getPhase() == BossPhase.WELCOME) visible = true;
                if (getPhase() == BossPhase.IDLE && !deadPermanent) {
                    double dx = sp.getX() - piano.x, dz = sp.getZ() - piano.z;
                    double d = Math.sqrt(dx * dx + dz * dz);
                    // La salle est petite : seule la distance horizontale au piano compte
                    // (un joueur en vol créatif ou sur un meuble doit déclencher aussi).
                    if (d <= trigger && Math.abs(sp.getY() - groundY) <= 6.0) {
                        beginWelcome(sp);
                        break;
                    }
                }
            }
        }
        boolean invuln = getPhase() == BossPhase.WELCOME || getPhase() == BossPhase.DEAD
            || deadPermanent || getPhase() == BossPhase.IDLE;
        bossBar.setColor(invuln ? BossBar.Color.WHITE
            : (isPhaseTwo() ? BossBar.Color.RED : BossBar.Color.YELLOW));
        if (isPhaseTwo()) bossBar.setStyle(BossBar.Style.NOTCHED_6);
        else bossBar.setStyle(BossBar.Style.PROGRESS);
        bossBar.setVisible(visible && !deadPermanent && getPhase() != BossPhase.DEAD);
    }

    private void beginWelcome(ServerPlayerEntity trigger) {
        setInvisible(false);
        setPhase(BossPhase.WELCOME);
        animTimer = 1;
        welcomeTicks = 0;
        setInvulnerable(true);
        hasPlayedWelcome = true;
        setAttackState(0);
        setMoveMode(MODE_THREAD);
        setPosition(stageCenter.x, ceilingY - getHeight(), stageCenter.z);
        setVelocity(Vec3d.ZERO);
        faceTowardPointImmediate(trigger.getX(), trigger.getZ());
        placeCombatLights();
        onWelcomeStarted(trigger);
    }

    @Override
    protected void onWelcomeStarted(ServerPlayerEntity trigger) {
        AraigneeCutscene.startIntro(this);
    }

    @Override
    protected void tickIdle() {
        setInvisible(true);
        setInvulnerable(true);
        setMoveMode(MODE_CEILING);
        setPosition(stageCenter.x, ceilingY - getHeight(), stageCenter.z);
        setVelocity(Vec3d.ZERO);
        setYaw(getYaw());
        prevX = getX();
        prevY = getY();
        prevZ = getZ();
        tickPianoApproach();
    }

    private void tickPianoApproach() {
        if (!(getWorld() instanceof ServerWorld sw)) return;
        Vec3d piano = getPianoCenter();
        ServerPlayerEntity nearest = null;
        double best = Double.MAX_VALUE;
        for (ServerPlayerEntity sp : sw.getPlayers()) {
            if (sp.isSpectator() || !sp.isAlive()) continue;
            if (room.isDefined() && !BossGate.inRoom(sp, room, groundY, wingHeight + 2.0)) continue;
            double d = sp.squaredDistanceTo(piano.x, sp.getY(), piano.z);
            if (d < best) { best = d; nearest = sp; }
        }
        if (nearest == null) {
            pianoStep = 0;
            pianoTick = 0;
            return;
        }
        double d = Math.sqrt(best);
        if (d > PIANO_HEAR_DISTANCE) {
            pianoStep = 0;
            pianoTick = 0;
            return;
        }
        float clarity = (float) MathHelper.clamp(
            (PIANO_HEAR_DISTANCE - d) / (PIANO_HEAR_DISTANCE - TRIGGER_DISTANCE), 0.0, 1.0);
        pianoTick++;
        if (pianoTick >= AraigneePiano.EIGHTH_TICKS) {
            pianoTick = 0;
            AraigneePiano.playStep(sw, piano, pianoStep, clarity);
            pianoStep = (pianoStep + 1) % AraigneePiano.TOTAL_STEPS;
        }
    }

    @Override
    protected void tickWelcome() {
        getNavigation().stop();
        setVelocity(Vec3d.ZERO);
        fallDistance = 0;
        animTimer++;
        welcomeTicks++;
        if (welcomeTicks % 10 == 0) refreshSceneLight();
        if (welcomeTicks >= welcomeDurationTicks()) {
            setPhase(BossPhase.COMBAT);
            animTimer = 0;
            welcomeTicks = 0;
            setAttackState(0);
            setInvulnerable(false);
            placeCombatLights();
            nextAttackTime = age + 8;
            combat.beginCombat(getWorld().getClosestPlayer(this, 30.0));
        }
    }

    /** Appelé par la fin de la cinématique d'intro : l'araignée reste au plafond. */
    public void onIntroFinished() {
        setInvisible(false);
        setInvulnerable(false);
        placeCombatLights();
        if (getMoveMode() == MODE_CEILING) {
            setPosition(getX(), pinnedY(MODE_CEILING), getZ());
            setVelocity(Vec3d.ZERO);
        } else {
            snapToCeiling(stageCenter.x, stageCenter.z);
        }
        activateMinions();
    }

    @Override
    protected void tickCombat() {
        if (age % 10 == 0) refreshSceneLight();
        if (!isPhaseTwo() && getHealth() <= getMaxHealth() * 0.5f && !combat.isBusy()) {
            combat.startRage();
        }
        combat.tick();
    }

    @Override
    protected void onFatalHit(DamageSource source) {
        combat.reset();
        getNavigation().stop();
        setVelocity(Vec3d.ZERO);
        setAttackState(0);
        AraigneeCutscene.startDeath(this);
    }

    @Override
    protected void tickDeath() {
        getNavigation().stop();
        setVelocity(Vec3d.ZERO);
        setInvulnerable(true);
        fallDistance = 0;
        if (age % 10 == 0) refreshSceneLight();
        if (!getWorld().isClient && !AraigneeCutscene.isActiveFor(this)) {
            AraigneeCutscene.startDeath(this);
        }
    }

    // ------------------------------------------------------------------
    // Accesseurs pour AraigneeCombat
    // ------------------------------------------------------------------

    int getAnimTimerInternal() { return animTimer; }
    void setAnimTimerInternal(int value) { animTimer = value; }
    long getNextAttackTimeInternal() { return nextAttackTime; }
    void setNextAttackTimeInternal(long value) { nextAttackTime = value; }
    AraigneeCombat getCombatInternal() { return combat; }

    // ------------------------------------------------------------------
    // GeckoLib
    // ------------------------------------------------------------------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        final int[] prevAttack = {0};
        final int[] prevPhase = {-1};
        registrar.add(new AnimationController<>(this, "main", 2, state -> {
            int phase = getPhase();
            int attack = getAttackState();

            if (phase == BossPhase.DEAD) {
                if (prevPhase[0] != BossPhase.DEAD) {
                    prevPhase[0] = BossPhase.DEAD;
                    prevAttack[0] = 0;
                    return state.setAndContinue(RawAnimation.begin().thenPlayAndHold(AraigneeAttack.DEATH.getName()));
                }
                return PlayState.CONTINUE;
            }
            if (phase == BossPhase.IDLE) {
                if (prevPhase[0] != BossPhase.IDLE) {
                    prevPhase[0] = BossPhase.IDLE;
                    prevAttack[0] = 0;
                }
                return state.setAndContinue(AraigneeAttack.IDLE.toRaw());
            }
            if (phase == BossPhase.WELCOME) {
                if (prevPhase[0] != BossPhase.WELCOME) {
                    prevPhase[0] = BossPhase.WELCOME;
                    prevAttack[0] = 0;
                    return state.setAndContinue(AraigneeAttack.DESCEND.toRaw());
                }
                if (attack != 0) {
                    if (attack != prevAttack[0]) {
                        prevAttack[0] = attack;
                        AraigneeAttack atk = AraigneeAttack.fromCode(attack);
                        if (atk != null) return state.setAndContinue(atk.toRaw());
                    }
                    return PlayState.CONTINUE;
                }
                prevAttack[0] = 0;
                if (getMoveMode() == MODE_THREAD) {
                    return state.setAndContinue(AraigneeAttack.DESCEND.toRaw());
                }
                boolean moving = getVelocity().horizontalLengthSquared() > 0.0002 || state.isMoving();
                if (moving) return state.setAndContinue(AraigneeAttack.WALK.toRaw());
                return state.setAndContinue(AraigneeAttack.IDLE.toRaw());
            }
            prevPhase[0] = BossPhase.COMBAT;
            if (attack != 0) {
                if (attack != prevAttack[0]) {
                    prevAttack[0] = attack;
                    AraigneeAttack atk = AraigneeAttack.fromCode(attack);
                    if (atk != null) return state.setAndContinue(atk.toRaw());
                }
                return PlayState.CONTINUE;
            }
            prevAttack[0] = 0;
            if (getMoveMode() == MODE_THREAD) {
                return state.setAndContinue(AraigneeAttack.DESCEND.toRaw());
            }
            if (isInvisible()) return PlayState.STOP;
            boolean moving = getVelocity().horizontalLengthSquared() > 0.0004 || state.isMoving();
            if (moving) return state.setAndContinue(AraigneeAttack.WALK.toRaw());
            return state.setAndContinue(AraigneeAttack.IDLE.toRaw());
        }).setAnimationSpeed(1.0f));
    }

    // ------------------------------------------------------------------
    // NBT
    // ------------------------------------------------------------------

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putDouble("groundY", groundY);
        nbt.putDouble("ceilingY", ceilingY);
        nbt.putDouble("stageX", stageCenter.x);
        nbt.putDouble("stageZ", stageCenter.z);
        nbt.putLong("pianoPos", pianoPos.asLong());
        nbt.putInt("moveMode", getMoveMode());
        nbt.putBoolean("phaseTwo", isPhaseTwo());
        nbt.putBoolean("doorClosed", doorClosed);
        rebuildSceneData();
        nbt.putString("sceneData", sceneData);
        if (!doorBlocks.isEmpty()) {
            long[] packed = new long[doorBlocks.size()];
            for (int i = 0; i < doorBlocks.size(); i++) packed[i] = doorBlocks.get(i).asLong();
            nbt.putLongArray("doorBlocks", packed);
            nbt.putDouble("doorX", doorCenter.x);
            nbt.putDouble("doorY", doorCenter.y);
            nbt.putDouble("doorZ", doorCenter.z);
        }
        if (!lightBlocks.isEmpty()) {
            long[] packed = new long[lightBlocks.size()];
            for (int i = 0; i < lightBlocks.size(); i++) packed[i] = lightBlocks.get(i).asLong();
            nbt.putLongArray("lightBlocks", packed);
        }
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("groundY")) groundY = nbt.getDouble("groundY");
        if (nbt.contains("ceilingY")) ceilingY = nbt.getDouble("ceilingY");
        if (nbt.contains("stageX")) stageCenter = new Vec3d(nbt.getDouble("stageX"), groundY, nbt.getDouble("stageZ"));
        if (nbt.contains("pianoPos")) pianoPos = BlockPos.fromLong(nbt.getLong("pianoPos"));
        if (nbt.contains("moveMode")) setMoveMode(nbt.getInt("moveMode"));
        if (nbt.contains("phaseTwo")) setPhaseTwo(nbt.getBoolean("phaseTwo"));
        doorClosed = nbt.contains("doorClosed") && nbt.getBoolean("doorClosed");
        doorBlocks.clear();
        if (nbt.contains("doorBlocks")) {
            for (long v : nbt.getLongArray("doorBlocks")) doorBlocks.add(BlockPos.fromLong(v));
            doorCenter = new Vec3d(nbt.getDouble("doorX"), nbt.getDouble("doorY"), nbt.getDouble("doorZ"));
        }
        lightBlocks.clear();
        if (nbt.contains("lightBlocks")) {
            for (long v : nbt.getLongArray("lightBlocks")) lightBlocks.add(BlockPos.fromLong(v));
        }
        if (nbt.contains("sceneData")) {
            parseSceneData(nbt.getString("sceneData"));
            dataTracker.set(SCENE_DATA, sceneData);
        }
        wingHeight = Math.max(4.0, ceilingY - groundY + 2.0);
    }

    @Override
    public boolean isPushable() { return false; }

    @Override
    public void pushAwayFrom(net.minecraft.entity.Entity entity) { }

    public static void registerAttributes() {
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(TYPE,
            PathAwareEntity.createMobAttributes()
                .add(EntityAttributes.MAX_HEALTH, MAX_HEALTH)
                .add(EntityAttributes.ATTACK_DAMAGE, 6.0)
                .add(EntityAttributes.FOLLOW_RANGE, 24.0)
                .add(EntityAttributes.MOVEMENT_SPEED, 0.30)
                .add(EntityAttributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(EntityAttributes.ARMOR, 2.0));
    }
}
