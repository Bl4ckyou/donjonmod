package com.dungeonmod.entity;

import com.dungeonmod.entity.boss.BossGate;
import com.dungeonmod.entity.boss.BossRoom;
import com.dungeonmod.worldgen.GoblinThroneEncounter;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import software.bernie.geckolib.animation.RawAnimation;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Roi Gobelin : véritable boss du Trône gobelin (grande salle Trône 1 + 2).
 * <ul>
 *   <li>Assis sur son trône en attente ; dès que le groupe entre dans la salle 1,
 *       cinématique : il se lève, appelle sa première garde (5 gobelins + 1 Grand
 *       Gobelin) et la porte d'entrée se referme (palissade de chêne noir).</li>
 *   <li>À 50 % de vie, il entre en fureur et appelle une seconde garde
 *       (5 gobelins + 2 Grands Gobelins) via l'animation <code>summon</code>.</li>
 *   <li>Il ne meurt qu'une fois tous ses serviteurs abattus : cinématique de
 *       défaite, coffre contenant la Couronne gobeline, ouverture de la porte.</li>
 * </ul>
 */
public class GoblinKingEntity extends GoblinMinibossEntity {

    /** Gabarit du Roi Gobelin : 4 blocs de haut (échelle modèle 64 / 57). */
    public static final float KING_WIDTH = 2.4f;
    public static final float KING_HEIGHT = 4.0f;
    public static final float KING_EYE_HEIGHT = 3.3f;
    public static final double MAX_HEALTH = 450.0;
    /** Attaques du Roi : 2 à 5 cœurs (4 à 10 PV). */
    public static final float SMASH_DAMAGE = 7.5f;  // 3,75 cœurs
    public static final float SLAM_DAMAGE = 10.0f;  // 5 cœurs
    public static final float STOMP_DAMAGE = 5.0f;  // 2,5 cœurs

    public static final EntityType<GoblinKingEntity> TYPE = Registry.register(
        Registries.ENTITY_TYPE, Identifier.of("dungeonmod", "goblin_king"),
        EntityType.Builder.<GoblinKingEntity>create(GoblinKingEntity::new, SpawnGroup.MONSTER)
            .dimensions(KING_WIDTH, KING_HEIGHT).maxTrackingRange(14).trackingTickInterval(1)
            .eyeHeight(KING_EYE_HEIGHT)
            .build(RegistryKey.of(Registries.ENTITY_TYPE.getKey(), Identifier.of("dungeonmod", "goblin_king")))
    );

    public static final int STATE_THRONE = 0;
    public static final int STATE_INTRO = 1;
    public static final int STATE_FIGHT = 2;
    public static final int STATE_DEAD = 3;

    private static final TrackedData<Integer> KING_STATE =
        DataTracker.registerData(GoblinKingEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Boolean> THRONE_SEATED =
        DataTracker.registerData(GoblinKingEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

    private BossRoom throneHall = new BossRoom(0, 0, 0, 0, 0);
    private BossRoom antechamber = new BossRoom(0, 0, 0, 0, 0);
    private Vec3d seatPos = Vec3d.ZERO;
    private Vec3d standPos = Vec3d.ZERO;
    private float throneYaw = 0f;
    private final List<BlockPos> throneGateBlocks = new ArrayList<>();
    private Vec3d throneGateCenter = Vec3d.ZERO;
    private final List<UUID> servants = new ArrayList<>();
    private final List<GoblinThroneEncounter.SummonSpec> pendingSummons = new ArrayList<>();
    private int summonDelay = 0;
    private boolean deathPending = false;
    private boolean throneTriggered = false;

    public GoblinKingEntity(EntityType<? extends PathAwareEntity> type, World world) {
        super(type, world);
    }

    // ---------- Configuration par DungeonSpawns ----------

    public void configureThrone(BossRoom hall, BossRoom ante, Vec3d seat, Vec3d stand, float yaw,
                                List<BlockPos> gateBlocks, Vec3d gateCenter) {
        this.throneHall = hall;
        this.antechamber = ante;
        this.seatPos = seat;
        this.standPos = stand;
        this.throneYaw = yaw;
        this.throneGateBlocks.clear();
        if (gateBlocks != null) this.throneGateBlocks.addAll(gateBlocks);
        this.throneGateCenter = gateCenter == null ? Vec3d.ZERO : gateCenter;
        setRoomAnchor(hall.centerX() + 0.5, stand.y, hall.centerZ() + 0.5);
        setPosition(seat.x, seat.y, seat.z);
        setYaw(yaw);
        setBodyYaw(yaw);
        setHeadYaw(yaw);
        setKingState(STATE_THRONE);
        setSeated(true);
        this.noClip = true;
        setInvulnerable(true);
        setTarget(null);
        introRoarPlayed = true;
    }

    public BossRoom getThroneHall() { return throneHall; }
    public BossRoom getAntechamber() { return antechamber; }
    public Vec3d getSeatPos() { return seatPos; }
    public Vec3d getStandPos() { return standPos; }
    public float getThroneYaw() { return throneYaw; }
    public List<BlockPos> getThroneGateBlocks() { return throneGateBlocks; }
    public Vec3d getThroneGateCenter() { return throneGateCenter; }
    public int getKingState() { return dataTracker.get(KING_STATE); }
    private void setKingState(int state) { dataTracker.set(KING_STATE, state); }
    /** Assis sur le trône tant que l'animation de levée n'a pas commencé. */
    public boolean isSeated() { return dataTracker.get(THRONE_SEATED); }
    private void setSeated(boolean seated) { dataTracker.set(THRONE_SEATED, seated); }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(KING_STATE, STATE_THRONE);
        builder.add(THRONE_SEATED, true);
    }

    // ---------- Hooks de base ----------

    @Override protected Text getBossBarName() { return Text.literal("§cRoi Gobelin"); }
    @Override protected float smashDamage() { return SMASH_DAMAGE; }
    @Override protected float slamDamage() { return SLAM_DAMAGE; }
    @Override protected float stompDamage() { return STOMP_DAMAGE; }
    @Override protected double smashRange() { return 5.0; }
    @Override protected double slamRadius() { return 5.0; }
    @Override protected double stompRadius() { return 3.8; }
    @Override protected double attackReachSq() { return 16.0; }
    @Override protected int smashCooldown() { return 22; }
    @Override protected int slamCooldown() { return 36; }
    @Override protected int stompCooldown() { return 20; }
    @Override protected boolean canEnrage() { return true; }
    @Override protected double chaseSpeed() { return isEnraged() ? 1.28 : 1.05; }
    @Override protected boolean canFight() { return getKingState() == STATE_FIGHT; }
    @Override protected boolean useAutoIntroRoar() { return false; }
    @Override protected boolean useAnchorReturn() { return false; }
    @Override protected double chaseMaxFromAnchor() { return 30.0; }
    @Override protected boolean isPacifiedByCrown(PlayerEntity p) { return false; }

    @Override
    protected RawAnimation idleAnimation() {
        // Reste assis pendant l'attente ET pendant le début de la cinématique,
        // jusqu'à ce que throne_rise démarre : pas de saut debout/assis.
        if (isSeated() || getKingState() == STATE_THRONE) {
            return RawAnimation.begin().thenLoop("throne_sit");
        }
        return super.idleAnimation();
    }

    @Override
    protected void updateBossBar() {
        if (bossBar == null) return;
        bossBar.setPercent(getMaxHealth() > 0 ? getHealth() / getMaxHealth() : 0f);
        int state = getKingState();
        boolean visible = false;
        if (state != STATE_THRONE && throneHall.isDefined()) {
            for (var p : getWorld().getPlayers()) {
                if (p instanceof ServerPlayerEntity sp && !sp.isSpectator()
                        && BossGate.inRoom(sp, throneHall, standPos.y, 6.0)) {
                    visible = true;
                    break;
                }
            }
        }
        bossBar.setVisible(visible);
        bossBar.setStyle(isEnraged() ? net.minecraft.entity.boss.BossBar.Style.NOTCHED_10
            : net.minecraft.entity.boss.BossBar.Style.PROGRESS);
        bossBar.setColor((state == STATE_INTRO || state == STATE_DEAD)
            ? net.minecraft.entity.boss.BossBar.Color.WHITE
            : (isEnraged() ? net.minecraft.entity.boss.BossBar.Color.PURPLE
                : net.minecraft.entity.boss.BossBar.Color.RED));
    }

    // ---------- Cycle boss ----------

    @Override
    public void tick() {
        if (getWorld().isClient()) {
            super.tick();
            return;
        }
        int state = getKingState();
        super.tick();

        if (state == STATE_THRONE) {
            getNavigation().stop();
            setVelocity(Vec3d.ZERO);
            velocityModified = true;
            setTarget(null);
            setPosition(seatPos.x, seatPos.y, seatPos.z);
            faceThroneYaw();
            this.noClip = true;
            if (!throneTriggered && canStartThroneEncounter()) {
                throneTriggered = true;
                setKingState(STATE_INTRO);
                setInvulnerable(true);
                GoblinKingCutscene.startIntro(this);
            }
            return;
        }

        if (state == STATE_INTRO) {
            getNavigation().stop();
            if (getAttackType() == GoblinBruteAttack.THRONE_RISE.code() && attackStartAge >= 0) {
                int elapsed = (int) (age - attackStartAge);
                double t = MathHelper.clamp((elapsed - 12) / 24.0, 0.0, 1.0);
                double ease = t * t * (3.0 - 2.0 * t);
                setPosition(MathHelper.lerp(ease, seatPos.x, standPos.x),
                    MathHelper.lerp(ease, seatPos.y, standPos.y),
                    MathHelper.lerp(ease, seatPos.z, standPos.z));
                setVelocity(Vec3d.ZERO);
                faceThroneYaw();
                if (elapsed >= 38) this.noClip = false;
            } else {
                setVelocity(Vec3d.ZERO);
                if (getAttackType() == 0) {
                    if (isSeated()) {
                        // Avant l'appel : encore assis sur le trône, on ne saute pas debout.
                        setPosition(seatPos.x, seatPos.y, seatPos.z);
                        this.noClip = true;
                    } else {
                        setPosition(standPos.x, standPos.y, standPos.z);
                        this.noClip = false;
                    }
                    faceThroneYaw();
                }
            }
            processPendingSummons();
            return;
        }

        if (state == STATE_FIGHT) {
            processPendingSummons();
            if (deathPending && !hasLivingServants()) {
                startBossDeath();
            }
            return;
        }

        // STATE_DEAD : figé pour la cinématique de défaite
        getNavigation().stop();
        setVelocity(Vec3d.ZERO);
    }

    private void faceThroneYaw() {
        setYaw(throneYaw);
        setBodyYaw(throneYaw);
        setHeadYaw(throneYaw);
    }

    private boolean canStartThroneEncounter() {
        if (!(getWorld() instanceof ServerWorld sw) || !throneHall.isDefined()) return false;
        int count = 0;
        boolean anyInAnte = !antechamber.isDefined();
        for (ServerPlayerEntity p : sw.getPlayers()) {
            if (p.isSpectator()) continue;
            if (!BossGate.inRoom(p, throneHall, standPos.y, 6.0)) return false;
            count++;
            if (BossGate.inRoom(p, antechamber, standPos.y, 6.0)) anyInAnte = true;
        }
        return count > 0 && anyInAnte;
    }

    /** Appelé par la cinématique d'intro : le roi se lève et appelle sa garde. */
    public void startThroneRise() {
        if (getWorld().isClient() || getKingState() != STATE_INTRO) return;
        setSeated(false);
        this.noClip = true;
        startAttack(GoblinBruteAttack.THRONE_RISE, null);
    }

    /** Appelé par la cinématique d'intro à la fin : le combat commence. */
    public void onIntroFinished() {
        if (getWorld().isClient() || getKingState() != STATE_INTRO) return;
        setKingState(STATE_FIGHT);
        setSeated(false);
        setPosition(standPos.x, standPos.y, standPos.z);
        faceThroneYaw();
        this.noClip = false;
        setInvulnerable(false);
        setVelocity(Vec3d.ZERO);
        introRoarPlayed = true;
        unfreezeServants();
    }

    private void unfreezeServants() {
        if (!(getWorld() instanceof ServerWorld sw)) return;
        for (UUID id : servants) {
            var e = sw.getEntity(id);
            if (e instanceof MobEntity mob && mob.isAlive()) {
                mob.setAiDisabled(false);
                mob.setInvulnerable(false);
                mob.setTarget(null);
            }
        }
    }

    // ---------- Dégâts / mort conditionnelle ----------

    @Override
    public boolean damage(ServerWorld world, DamageSource source, float amount) {
        if (getKingState() != STATE_FIGHT || amount <= 0f) return false;
        boolean hasServants = hasLivingServants();
        if (hasServants) {
            // Tant que sa garde vit, le roi ne peut pas mourir : il reste à 1 PV.
            float cap = getHealth() - 1.0f;
            if (cap <= 0.01f) {
                deathPending = true;
                return false;
            }
            if (amount >= cap) {
                deathPending = true;
                super.damage(world, source, cap);
                return true;
            }
            return super.damage(world, source, amount);
        }
        if (getHealth() - amount <= 0.01f) {
            startBossDeath();
            return true;
        }
        return super.damage(world, source, amount);
    }

    @Override
    public void onDeath(DamageSource source) {
        if (getWorld().isClient) return;
        if (getKingState() != STATE_DEAD) {
            if (getHealth() <= 0f) setHealth(0.1f);
            startBossDeath();
        }
    }

    public void startBossDeath() {
        if (getWorld().isClient || getKingState() == STATE_DEAD) return;
        deathPending = false;
        setKingState(STATE_DEAD);
        setDyingFlag(true);
        clearAttack();
        setInvulnerable(true);
        setTarget(null);
        getNavigation().stop();
        setVelocity(Vec3d.ZERO);
        setHealth(0.1f);
        GoblinKingCutscene.startDeath(this);
    }

    // ---------- Invocations ----------

    @Override
    protected void triggerEnrage() {
        if (isEnraged() || getKingState() != STATE_FIGHT) return;
        setEnraged(true);
        startAttack(GoblinBruteAttack.SUMMON, getTarget());
        getWorld().playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_RAVAGER_ROAR, SoundCategory.HOSTILE, 1.6f, 0.65f);
    }

    @Override
    protected void applyImpact(GoblinBruteAttack atk) {
        if (!(getWorld() instanceof ServerWorld sw)) return;
        if (atk == GoblinBruteAttack.THRONE_RISE) {
            beginSummonWave(1);
            Vec3d p = getPos();
            sw.spawnParticles(ParticleTypes.CLOUD, p.x, p.y + 0.4, p.z, 40, 2.8, 0.3, 2.8, 0.06);
            sw.spawnParticles(ParticleTypes.EXPLOSION, p.x, p.y + 2.4, p.z, 3, 1.6, 1.0, 1.6, 0.0);
            sw.playSound(null, p.x, p.y + 1.5, p.z, SoundEvents.ENTITY_RAVAGER_ROAR,
                SoundCategory.HOSTILE, 1.8f, 0.75f);
            sw.playSound(null, p.x, p.y + 1.5, p.z, SoundEvents.EVENT_RAID_HORN,
                SoundCategory.HOSTILE, 0.8f, 1.0f);
            return;
        }
        if (atk == GoblinBruteAttack.SUMMON) {
            beginSummonWave(2);
            Vec3d p = getPos();
            sw.spawnParticles(ParticleTypes.CLOUD, p.x, p.y + 0.4, p.z, 30, 2.2, 0.3, 2.2, 0.06);
            sw.spawnParticles(ParticleTypes.FLAME, p.x, p.y + 2.5, p.z, 16, 1.4, 1.0, 1.4, 0.04);
            sw.playSound(null, p.x, p.y + 1.5, p.z, SoundEvents.ENTITY_EVOKER_CAST_SPELL,
                SoundCategory.HOSTILE, 1.4f, 0.8f);
            return;
        }
        super.applyImpact(atk);
    }

    private void beginSummonWave(int wave) {
        if (!(getWorld() instanceof ServerWorld sw)) return;
        int groundY = (int) Math.floor(standPos.y);
        pendingSummons.addAll(GoblinThroneEncounter.buildWave(sw, throneHall, groundY, wave, getX(), getZ()));
        summonDelay = 0;
    }

    private void processPendingSummons() {
        if (pendingSummons.isEmpty()) return;
        if (summonDelay > 0) { summonDelay--; return; }
        if (!(getWorld() instanceof ServerWorld sw)) return;
        GoblinThroneEncounter.SummonSpec spec = pendingSummons.remove(0);
        int groundY = (int) Math.floor(standPos.y);
        boolean frozen = getKingState() == STATE_INTRO;
        UUID id = GoblinThroneEncounter.spawn(sw, spec, throneHall, groundY, frozen);
        if (frozen) {
            var spawned = sw.getEntity(id);
            if (spawned instanceof MobEntity mob) {
                mob.setAiDisabled(true);
                mob.setInvulnerable(true);
            }
        }
        servants.add(id);
        sw.spawnParticles(ParticleTypes.POOF, spec.x(), spec.y() + 0.4, spec.z(), 16, 0.5, 0.4, 0.5, 0.02);
        sw.spawnParticles(ParticleTypes.LARGE_SMOKE, spec.x(), spec.y() + 0.5, spec.z(), 10, 0.4, 0.5, 0.4, 0.02);
        sw.spawnParticles(ParticleTypes.CRIT, spec.x(), spec.y() + 1.0, spec.z(), 10, 0.5, 0.7, 0.5, 0.12);
        sw.playSound(null, spec.x(), spec.y() + 0.5, spec.z(), SoundEvents.ENTITY_ENDERMAN_TELEPORT,
            SoundCategory.HOSTILE, 0.8f, 1.35f);
        summonDelay = 2;
    }

    private boolean hasLivingServants() {
        if (!pendingSummons.isEmpty()) return true;
        if (!(getWorld() instanceof ServerWorld sw)) return !servants.isEmpty();
        boolean any = false;
        Iterator<UUID> it = servants.iterator();
        while (it.hasNext()) {
            var e = sw.getEntity(it.next());
            if (e instanceof LivingEntity le && le.isAlive()) {
                any = true;
            } else {
                it.remove();
            }
        }
        return any;
    }

    // ---------- NBT ----------

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putInt("KingState", getKingState());
        nbt.putBoolean("ThroneSeated", isSeated());
        nbt.putBoolean("DeathPending", deathPending);
        nbt.putInt("HallMinX", throneHall.minX()); nbt.putInt("HallMaxX", throneHall.maxX());
        nbt.putInt("HallMinZ", throneHall.minZ()); nbt.putInt("HallMaxZ", throneHall.maxZ());
        nbt.putInt("AnteMinX", antechamber.minX()); nbt.putInt("AnteMaxX", antechamber.maxX());
        nbt.putInt("AnteMinZ", antechamber.minZ()); nbt.putInt("AnteMaxZ", antechamber.maxZ());
        nbt.putDouble("SeatX", seatPos.x); nbt.putDouble("SeatY", seatPos.y); nbt.putDouble("SeatZ", seatPos.z);
        nbt.putDouble("StandX", standPos.x); nbt.putDouble("StandY", standPos.y); nbt.putDouble("StandZ", standPos.z);
        nbt.putFloat("ThroneYaw", throneYaw);
        nbt.putDouble("GateX", throneGateCenter.x);
        nbt.putDouble("GateY", throneGateCenter.y);
        nbt.putDouble("GateZ", throneGateCenter.z);
        long[] gate = new long[throneGateBlocks.size()];
        for (int i = 0; i < gate.length; i++) gate[i] = throneGateBlocks.get(i).asLong();
        nbt.putLongArray("GateBlocks", gate);
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("KingState")) setKingState(nbt.getInt("KingState"));
        int loadedState = getKingState();
        setSeated(nbt.contains("ThroneSeated")
            ? nbt.getBoolean("ThroneSeated")
            : loadedState == STATE_THRONE);
        if (nbt.contains("DeathPending")) deathPending = nbt.getBoolean("DeathPending");
        if (nbt.contains("HallMinX")) {
            throneHall = new BossRoom(nbt.getInt("HallMinX"), nbt.getInt("HallMaxX"),
                nbt.getInt("HallMinZ"), nbt.getInt("HallMaxZ"), throneYaw);
        }
        if (nbt.contains("AnteMinX")) {
            antechamber = new BossRoom(nbt.getInt("AnteMinX"), nbt.getInt("AnteMaxX"),
                nbt.getInt("AnteMinZ"), nbt.getInt("AnteMaxZ"), throneYaw);
        }
        if (nbt.contains("SeatX")) {
            seatPos = new Vec3d(nbt.getDouble("SeatX"), nbt.getDouble("SeatY"), nbt.getDouble("SeatZ"));
            standPos = new Vec3d(nbt.getDouble("StandX"), nbt.getDouble("StandY"), nbt.getDouble("StandZ"));
        }
        if (nbt.contains("ThroneYaw")) throneYaw = nbt.getFloat("ThroneYaw");
        if (nbt.contains("GateX")) {
            throneGateCenter = new Vec3d(nbt.getDouble("GateX"), nbt.getDouble("GateY"), nbt.getDouble("GateZ"));
        }
        throneGateBlocks.clear();
        for (long packed : nbt.getLongArray("GateBlocks")) throneGateBlocks.add(BlockPos.fromLong(packed));
        int st = getKingState();
        this.noClip = (st == STATE_THRONE || st == STATE_INTRO);
        if (st != STATE_THRONE) introRoarPlayed = true;
    }

    public static void registerAttributes() {
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(TYPE,
            PathAwareEntity.createMobAttributes()
                .add(EntityAttributes.MAX_HEALTH, MAX_HEALTH)
                .add(EntityAttributes.ATTACK_DAMAGE, 8.0)
                .add(EntityAttributes.FOLLOW_RANGE, 22.0)
                .add(EntityAttributes.MOVEMENT_SPEED, 0.25)
                .add(EntityAttributes.KNOCKBACK_RESISTANCE, 0.75));
    }
}
