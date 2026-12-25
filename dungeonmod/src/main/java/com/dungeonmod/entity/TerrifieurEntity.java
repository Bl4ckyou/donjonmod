package com.dungeonmod.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.enums.SlabType;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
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
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import com.dungeonmod.worldgen.DungeonPlacer;
import com.dungeonmod.worldgen.DungeonPlacer.RoomEntry;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * Le Terrifieur : spectre encapuchonné qui hante les couloirs du donjon P3.
 *
 * <p>Ce n'est ni un boss ni un miniboss : pas de nom affiché, pas de barre de
 * vie dédiée, aucun butin ni expérience à la mort. C'est une nuisance
 * surnaturelle qui flotte dans les couloirs : dès qu'elle repère un joueur
 * dans sa vision, elle fonce sur lui, puis s'immobilise pour drainer son âme
 * si le contact visuel est mutuel.</p>
 *
 * <ul>
 *   <li><b>Vision</b> : {@value #VISION_RADIUS} blocs autour d'elle, avec
 *       ligne de vue et face au joueur : il traque alors le joueur à grande
 *       vitesse ({@value #HUNT_SPEED}) sans attendre son regard.</li>
 *   <li><b>Contact visuel</b> : à moins de {@value #DRAIN_RANGE} blocs, le
 *       joueur doit aussi la regarder dans les yeux. S'il s'accroupit, le
 *       Terrifieur ne le voit plus et l'ignore.</li>
 *   <li><b>Vol d'âme</b> : pendant le drain, le spectre s'arrête, ralentit et
 *       aveugle le joueur (Slowness + Darkness), qui perd
 *       {@value #DRAIN_DAMAGE_PER_SECOND} PV par seconde
 *       ({@value #DRAIN_HEARTS_PER_SECOND} cœur/s). Dès que le joueur détourne
 *       les yeux, s'accroupit, sort de portée ou de la vision, l'aspiration
 *       cesse.</li>
 *   <li><b>Invulnérable ? Non</b> : ses {@value #MAX_HEALTH} PV permettent de
 *       l'abattre, mais il ne lâche absolument rien.</li>
 * </ul>
 */
public class TerrifieurEntity extends PathAwareEntity implements GeoEntity {
    public static final double MAX_HEALTH = 300.0;
    public static final double VISION_RADIUS = 5.0;
    /** 0,5 cœur par seconde = 1 PV par seconde. */
    public static final float DRAIN_DAMAGE_PER_SECOND = 1.0f;
    public static final float DRAIN_HEARTS_PER_SECOND = 0.5f;
    public static final int DRAIN_INTERVAL_TICKS = 20;
    public static final double FLY_SPEED = 0.12;
    /** Vitesse de traque très rapide dès qu'il repère le joueur dans sa vision. */
    public static final double HUNT_SPEED = 0.50;
    public static final double HUNT_ACCEL = 0.28;
    public static final double HUNT_STOP_DISTANCE = 1.8;
    /** Distance à laquelle le drain peut s'accrocher (contact visuel mutuel). */
    public static final double DRAIN_RANGE = 3.0;
    public static final int DRAIN_SLOWNESS_AMPLIFIER = 2;
    public static final double HOVER_HEIGHT = 0.45;
    /** Chance d'apparition dans chaque couloir/intersection du donjon P3. */
    public static final double CORRIDOR_SPAWN_CHANCE = 0.05;
    /** Intervalle entre deux raclements de la fourche au sol. */
    public static final int SCRAPE_SOUND_INTERVAL = 12;
    public static final double SCRAPE_AUDIBLE_RADIUS = 20.0;

    /** Angle minimal (produit scalaire) pour que le joueur regarde le spectre. */
    public static final double PLAYER_LOOK_DOT = 0.90;
    /** Le spectre doit lui aussi faire face au joueur (cône large ~±63°). */
    public static final double TERRIFIER_LOOK_DOT = 0.45;

    public static final EntityType<TerrifieurEntity> TYPE = Registry.register(
        Registries.ENTITY_TYPE,
        Identifier.of("dungeonmod", "terrifieur"),
        EntityType.Builder.<TerrifieurEntity>create(TerrifieurEntity::new, SpawnGroup.MONSTER)
            .dimensions(0.8f, 3.5f)
            .eyeHeight(2.8f)
            .maxTrackingRange(32)
            .trackingTickInterval(2)
            .build(RegistryKey.of(Registries.ENTITY_TYPE.getKey(), Identifier.of("dungeonmod", "terrifieur")))
    );

    private static final TrackedData<Integer> ANIM_STATE =
        DataTracker.registerData(TerrifieurEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final int ANIM_IDLE = 0;
    private static final int ANIM_FLY = 1;
    private static final int ANIM_DRAIN = 2;
    private static final int ANIM_DEATH = 3;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private BlockPos homeAnchor;
    private int leashRadius = 8;
    private Vec3d wanderTarget;
    private int wanderCooldown = 20;
    private int wanderTicks = 0;
    private int scanDir = 1;
    /** État de balade inter-salles : 0 repos, 1 vers une porte, 2 vers un point de la salle suivante. */
    private int roamStage = 0;
    private long roamDestKey = 0L;
    private long previousRoomKey = 0L;
    private PlayerEntity gazeTarget;
    private PlayerEntity huntTarget;
    private int drainTicks = 0;
    private int gazeCooldown = 0;
    private int scrapeSoundTicks = 8 + random.nextInt(8);

    public TerrifieurEntity(EntityType<? extends TerrifieurEntity> type, World world) {
        super(type, world);
        this.setNoGravity(true);
        this.experiencePoints = 0;
    }

    public static void registerAttributes() {
        var builder = PathAwareEntity.createMobAttributes()
            .add(EntityAttributes.MAX_HEALTH, MAX_HEALTH)
            .add(EntityAttributes.FOLLOW_RANGE, VISION_RADIUS)
            .add(EntityAttributes.MOVEMENT_SPEED, FLY_SPEED)
            .add(EntityAttributes.ATTACK_DAMAGE, 0.0)
            .add(EntityAttributes.KNOCKBACK_RESISTANCE, 0.6);
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(TYPE, builder);
    }

    /** Prépare le spectre après apparition : ancre de couloir, PV pleins, sans nom. */
    public void prepareSpawn(BlockPos anchor, int leashRadius) {
        this.homeAnchor = anchor;
        this.leashRadius = Math.max(3, leashRadius);
        setPersistent();
        setCustomNameVisible(false);
        setHealth((float) MAX_HEALTH);
        setNoGravity(true);
    }

    public BlockPos getHomeAnchor() { return homeAnchor; }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(ANIM_STATE, ANIM_IDLE);
    }

    @Override
    protected void initGoals() {
        // Déplacement et regard pilotés directement dans mobTick().
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    /**
     * Vol fantomatique : la gravité est ignorée et les dalles/portes se traversent,
     * mais les blocs pleins (murs, plafonds, cloisons) restent de vrais obstacles
     * pour qu'il ne quitte jamais le donjon.
     */
    @Override
    public void travel(Vec3d movementInput) {
        Vec3d v = getVelocity();
        double x = getX(), y = getY(), z = getZ();
        double vx = v.x, vy = v.y, vz = v.z;

        if (vy != 0.0 && canOccupy(x, y + vy, z)) {
            y += vy;
        } else if (vy != 0.0) {
            vy = 0.0;
        }
        if (vx != 0.0 && canOccupy(x + vx, y, z)) {
            x += vx;
        } else if (vx != 0.0) {
            vx = 0.0;
        }
        if (vz != 0.0 && canOccupy(x, y, z + vz)) {
            z += vz;
        } else if (vz != 0.0) {
            vz = 0.0;
        }

        setPosition(x, y, z);
        setVelocity(vx * 0.84, vy * 0.86, vz * 0.84);
        velocityModified = true;
    }

    /** Vérifie que la boîte du spectre ne touche aucun bloc plein (dalles/portes exceptées). */
    private boolean canOccupy(double x, double y, double z) {
        double half = Math.max(0.05, getWidth() / 2.0 - 0.001);
        Box box = new Box(x - half, y + 0.001, z - half, x + half, y + getHeight() - 0.001, z + half);
        int minX = MathHelper.floor(box.minX), maxX = MathHelper.floor(box.maxX);
        int minY = MathHelper.floor(box.minY), maxY = MathHelper.floor(box.maxY);
        int minZ = MathHelper.floor(box.minZ), maxZ = MathHelper.floor(box.maxZ);
        var world = getWorld();
        for (int bx = minX; bx <= maxX; bx++) {
            for (int by = minY; by <= maxY; by++) {
                for (int bz = minZ; bz <= maxZ; bz++) {
                    BlockPos pos = new BlockPos(bx, by, bz);
                    BlockState state = world.getBlockState(pos);
                    if (isFlyingPassageState(state)) continue;
                    if (!state.getCollisionShape(world, pos).isEmpty()) return false;
                }
            }
        }
        return true;
    }

    private double hoverY() {
        return homeAnchor != null ? homeAnchor.getY() + HOVER_HEIGHT : getY();
    }

    @Override
    protected void mobTick(ServerWorld world) {
        super.mobTick(world);
        if (isDead() || getHealth() <= 0.0f) return;
        if (homeAnchor == null) {
            homeAnchor = getBlockPos();
            setPosition(getX(), hoverY(), getZ());
        }
        fallDistance = 0;

        if (gazeCooldown > 0) gazeCooldown--;
        if (gazeTarget != null && !stillGazedByPlayer(gazeTarget)) {
            gazeTarget = null;
            drainTicks = 0;
            gazeCooldown = 30;
        }
        if (gazeTarget == null && gazeCooldown <= 0) {
            gazeTarget = findGazeTarget(world);
            if (gazeTarget != null) {
                drainTicks = 0;
                world.playSound(null, getX(), getEyeY(), getZ(), SoundEvents.ENTITY_VEX_CHARGE,
                    SoundCategory.HOSTILE, 0.85f, 0.55f);
            }
        }

        if (gazeTarget != null) {
            // Pendant le drain, il reste sur place et ne poursuit plus.
            huntTarget = null;
            tickDrain(world, gazeTarget);
        } else {
            if (huntTarget != null && !isHuntValid(huntTarget)) huntTarget = null;
            if (huntTarget == null) huntTarget = findHuntTarget(world);
            if (huntTarget != null) tickHunt(world, huntTarget);
            else tickWander(world);
        }

        // Son signature : la fourche traîne sur la pierre et racle plus fort à mesure
        // que le joueur se rapproche (volume et hauteur montent avec la proximité).
        if (--scrapeSoundTicks <= 0) {
            scrapeSoundTicks = SCRAPE_SOUND_INTERVAL + random.nextInt(4);
            playPitchforkScrape(world);
            spawnScrapeParticles(world);
        }

        int anim = gazeTarget != null ? ANIM_DRAIN
            : (wanderTarget != null || getVelocity().horizontalLengthSquared() > 0.0009 ? ANIM_FLY : ANIM_IDLE);
        if (dataTracker.get(ANIM_STATE) != anim) dataTracker.set(ANIM_STATE, anim);
    }

    // ------------------------------------------------------------------
    // Contact visuel / vol d'âme
    // ------------------------------------------------------------------

    private static boolean isEligible(PlayerEntity p) {
        return p.isAlive() && !p.isSpectator() && !p.isCreative()
            && !p.isSneaking()
            && !com.dungeonmod.gameplay.StealthEffects.isHiddenFromMobs(p);
    }

    private boolean inVision(PlayerEntity p) {
        // Le Crâne de squelette réduit la vision du Terrifieur (monstre ordinaire, non boss).
        double range = com.dungeonmod.gameplay.StealthEffects.hasSkull(p)
            ? com.dungeonmod.gameplay.StealthEffects.SKULL_TERRIFIER_VISION : VISION_RADIUS;
        return squaredDistanceTo(p) <= range * range;
    }

    /** Le joueur regarde-t-il réellement les yeux du spectre ? */
    private boolean playerLooksAtMe(PlayerEntity p) {
        Vec3d target = new Vec3d(getX(), getEyeY() - 0.08, getZ());
        Vec3d dir = target.subtract(p.getEyePos());
        if (dir.lengthSquared() < 1.0e-4) return true;
        return p.getRotationVec(1.0f).normalize().dotProduct(dir.normalize()) >= PLAYER_LOOK_DOT;
    }

    /** Le spectre fait-il face au joueur (cône horizontal large) ? */
    private boolean terrifierFaces(PlayerEntity p) {
        Vec3d to = new Vec3d(p.getX() - getX(), 0.0, p.getZ() - getZ());
        if (to.lengthSquared() < 1.0e-4) return true;
        Vec3d look = getRotationVec(1.0f);
        Vec3d horizontal = new Vec3d(look.x, 0.0, look.z);
        if (horizontal.lengthSquared() < 1.0e-4) return false;
        return horizontal.normalize().dotProduct(to.normalize()) >= TERRIFIER_LOOK_DOT;
    }

    private boolean stillGazedByPlayer(PlayerEntity p) {
        return isEligible(p) && inVision(p) && canSee(p) && playerLooksAtMe(p)
            && squaredDistanceTo(p) <= DRAIN_RANGE * DRAIN_RANGE;
    }

    /** Contact visuel mutuel et assez proche pour accrocher l'âme. */
    private PlayerEntity findGazeTarget(ServerWorld world) {
        PlayerEntity best = null;
        double maxDist = DRAIN_RANGE * DRAIN_RANGE;
        double bestDist = maxDist + 0.001;
        for (ServerPlayerEntity p : world.getPlayers()) {
            if (!isEligible(p) || !inVision(p) || !canSee(p)) continue;
            double d2 = squaredDistanceTo(p);
            if (d2 > maxDist || d2 >= bestDist) continue;
            if (!playerLooksAtMe(p) || !terrifierFaces(p)) continue;
            best = p;
            bestDist = d2;
        }
        return best;
    }

    /** Le spectre repère le joueur dans sa vision (sans exiger que le joueur le regarde). */
    private boolean isHuntValid(PlayerEntity p) {
        return isEligible(p) && inVision(p) && canSee(p) && terrifierFaces(p);
    }

    private PlayerEntity findHuntTarget(ServerWorld world) {
        PlayerEntity best = null;
        double bestDist = VISION_RADIUS * VISION_RADIUS + 0.001;
        for (ServerPlayerEntity p : world.getPlayers()) {
            if (!isHuntValid(p)) continue;
            double d2 = squaredDistanceTo(p);
            if (d2 < bestDist) {
                best = p;
                bestDist = d2;
            }
        }
        return best;
    }

    /** Poursuite très rapide vers le joueur repéré, jusqu'à portée de drain. */
    private void tickHunt(ServerWorld world, PlayerEntity p) {
        if (!isHuntValid(p)) {
            huntTarget = null;
            return;
        }
        double dx = p.getX() - getX();
        double dz = p.getZ() - getZ();
        double dist2 = dx * dx + dz * dz;
        float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        double targetY = p.getY() + HOVER_HEIGHT;
        if (dist2 > HUNT_STOP_DISTANCE * HUNT_STOP_DISTANCE) {
            moveToward(new Vec3d(p.getX(), targetY, p.getZ()), HUNT_SPEED, HUNT_ACCEL, 14.0f);
        } else {
            Vec3d v = getVelocity();
            double wantY = MathHelper.clamp((targetY - getY()) * 0.14, -0.14, 0.14);
            setVelocity(v.x * 0.72, v.y + (wantY - v.y) * 0.30, v.z * 0.72);
            turnToward(targetYaw, 14.0f);
        }
    }

    private void tickDrain(ServerWorld world, PlayerEntity p) {
        double dx = p.getX() - getX();
        double dz = p.getZ() - getZ();
        float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        turnToward(targetYaw, 8.0f);

        // Le drain le fige : plus aucune translation tant que le lien tient.
        setVelocity(Vec3d.ZERO);
        velocityModified = true;
        getNavigation().stop();

        // Le joueur drainé est ralenti et sa vision se voile.
        if (drainTicks % 5 == 0) {
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,
                30, DRAIN_SLOWNESS_AMPLIFIER, false, false, true));
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS,
                50, 0, false, false, true));
        }

        if (world.getTime() % 2 == 0) spawnSoulStream(world, p);
        drainTicks++;
        if (drainTicks >= DRAIN_INTERVAL_TICKS) {
            drainTicks = 0;
            if (p.isAlive()) {
                p.damage(world, world.getDamageSources().magic(), DRAIN_DAMAGE_PER_SECOND);
                world.playSound(null, getX(), getEyeY(), getZ(), SoundEvents.ENTITY_WITHER_AMBIENT,
                    SoundCategory.HOSTILE, 0.30f, 1.65f);
            }
        }
    }

    private void spawnSoulStream(ServerWorld world, PlayerEntity p) {
        Vec3d from = p.getEyePos().add(0.0, 0.08, 0.0);
        Vec3d to = new Vec3d(getX(), getEyeY() - 0.05, getZ());
        for (int i = 1; i <= 4; i++) {
            double f = i / 5.0;
            Vec3d at = from.lerp(to, f);
            world.spawnParticles(ParticleTypes.SOUL, at.x, at.y, at.z, 1,
                0.06, 0.06, 0.06, 0.015);
        }
    }

    // ------------------------------------------------------------------
    // Flottement et errance lente dans les couloirs
    // ------------------------------------------------------------------

    private void tickWander(ServerWorld world) {
        if (wanderCooldown > 0) wanderCooldown--;
        if (wanderTarget == null && wanderCooldown <= 0) {
            startRoamLeg(world);
        }
        if (wanderTarget != null) {
            double dx = wanderTarget.x - getX();
            double dz = wanderTarget.z - getZ();
            wanderTicks++;
            double stop = roamStage == 1 ? 0.40 : 0.36;
            // Il flotte lentement : on laisse le temps de traversée d'une salle (≈1 bloc/s)
            // avant d'abandonner une destination bloquée par un meuble.
            int timeout = 420;
            if (dx * dx + dz * dz < stop * stop) {
                if (roamStage == 1) {
                    // Passé le seuil de la porte : on vise un point libre dans la salle voisine.
                    RoomEntry dest = findRoomByKey(world, roamDestKey);
                    Vec3d inside = dest == null ? null : pickRoomPoint(world, dest);
                    if (inside != null) {
                        wanderTarget = inside;
                        roamStage = 2;
                        wanderTicks = 0;
                        return;
                    }
                }
                finishLeg();
                return;
            }
            if (wanderTicks > timeout) {
                finishLeg();
                return;
            }
            moveToward(wanderTarget, FLY_SPEED, 0.12);
            return;
        }
        // Repos court : il balaie lentement le couloir du regard avant de repartir.
        dampHorizontal(0.82);
        holdHover();
        if (world.getTime() % 90 == 0 && random.nextFloat() < 0.4f) scanDir = -scanDir;
        setFacingYaw(getYaw() + scanDir * 0.65f);
    }

    private void finishLeg() {
        wanderTarget = null;
        roamStage = 0;
        wanderTicks = 0;
        wanderCooldown = 35 + random.nextInt(55);
        scanDir = random.nextBoolean() ? 1 : -1;
        dampHorizontal(0.80);
        holdHover();
    }

    /** Choisit une destination : salle voisine du donjon P3 via une vraie porte, sinon repli local. */
    private void startRoamLeg(ServerWorld world) {
        if (isInDungeonWorld()) {
            RoomEntry current = findContainingDungeonRoom(world);
            if (current != null) {
                List<RoomEntry> neighbors = adjacentDungeonRooms(current);
                if (!neighbors.isEmpty()) {
                    List<RoomEntry> preferred = new ArrayList<>(neighbors.size());
                    long curKey = roomKey(current);
                    for (RoomEntry n : neighbors) {
                        if (roomKey(n) != previousRoomKey) preferred.add(n);
                    }
                    List<RoomEntry> pool = preferred.isEmpty() ? neighbors : preferred;
                    // Mélange partiel : évite de toujours repartir vers la même porte.
                    for (int tries = 0; tries < pool.size(); tries++) {
                        RoomEntry target = pool.get(random.nextInt(pool.size()));
                        Vec3d door = findDoorPoint(world, current, target);
                        if (door == null) continue;
                        previousRoomKey = curKey;
                        roamDestKey = roomKey(target);
                        roamStage = 1;
                        wanderTarget = door;
                        wanderTicks = 0;
                        return;
                    }
                }
                Vec3d inside = pickRoomPoint(world, current);
                if (inside != null) {
                    roamDestKey = roomKey(current);
                    roamStage = 2;
                    wanderTarget = inside;
                    wanderTicks = 0;
                    return;
                }
            }
        }
        // Repli hors donjon (ou couloir sans porte exploitable) : errance locale autour de l'ancre.
        wanderTarget = pickWanderTarget(world);
        roamStage = wanderTarget != null ? 2 : 0;
        wanderTicks = 0;
    }

    private static long roomKey(RoomEntry room) {
        int gx = Math.floorDiv(room.worldX - DungeonPlacer.getLastOriginX(), 10);
        int gz = Math.floorDiv(room.worldZ - DungeonPlacer.getLastOriginZ(), 10);
        return ((long) gx << 32) ^ (gz & 0xffffffffL);
    }

    private boolean isInDungeonWorld() {
        Identifier key = DungeonPlacer.getLastWorldKey();
        return key != null && getWorld() != null
            && getWorld().getRegistryKey().getValue().equals(key);
    }

    /** Zones de chasse autorisées : uniquement les couloirs droits et intersections du donjon P3. */
    private static boolean isRoamableRoom(RoomEntry room) {
        if (room == null || room.typeKey == null || room.level != 0 || !"DUNGEON".equals(room.zone)) {
            return false;
        }
        return switch (room.typeKey) {
            case "CJ1", "CJ2", "CJ3", "IJ2", "IJ3", "IJ4" -> true;
            default -> false;
        };
    }

    private RoomEntry findRoomByKey(ServerWorld world, long key) {
        for (RoomEntry room : DungeonPlacer.lastRooms) {
            if (isRoamableRoom(room) && roomKey(room) == key) return room;
        }
        return null;
    }

    private RoomEntry findContainingDungeonRoom(ServerWorld world) {
        int bx = (int) Math.floor(getX());
        int bz = (int) Math.floor(getZ());
        for (RoomEntry room : DungeonPlacer.lastRooms) {
            if (!isRoamableRoom(room)) continue;
            if (bx >= room.worldX && bx < room.worldX + 10
                    && bz >= room.worldZ && bz < room.worldZ + 10) return room;
        }
        return null;
    }

    private List<RoomEntry> adjacentDungeonRooms(RoomEntry current) {
        List<RoomEntry> out = new ArrayList<>();
        long curKey = roomKey(current);
        int ox = DungeonPlacer.getLastOriginX(), oz = DungeonPlacer.getLastOriginZ();
        int cgx = Math.floorDiv(current.worldX - ox, 10);
        int cgz = Math.floorDiv(current.worldZ - oz, 10);
        for (DungeonPlacer.AdjEdge e : DungeonPlacer.lastAdjEdges) {
            if (e.level() != 0) continue;
            int nx, nz;
            if (e.x1() == cgx && e.z1() == cgz) { nx = e.x2(); nz = e.z2(); }
            else if (e.x2() == cgx && e.z2() == cgz) { nx = e.x1(); nz = e.z1(); }
            else continue;
            int wx = ox + nx * 10, wz = oz + nz * 10;
            for (RoomEntry room : DungeonPlacer.lastRooms) {
                if (!isRoamableRoom(room) || room.worldX != wx || room.worldZ != wz) continue;
                if (roomKey(room) != curKey) out.add(room);
                break;
            }
        }
        return out;
    }

    /**
     * Cherche la porte réelle entre deux salles adjacentes : colonnes traversantes
     * ouvertes sur toute la hauteur du spectre, au centre de la plus large ouverture.
     */
    private Vec3d findDoorPoint(ServerWorld world, RoomEntry a, RoomEntry b) {
        int ox = DungeonPlacer.getLastOriginX(), oz = DungeonPlacer.getLastOriginZ();
        int agx = Math.floorDiv(a.worldX - ox, 10), agz = Math.floorDiv(a.worldZ - oz, 10);
        int bgx = Math.floorDiv(b.worldX - ox, 10), bgz = Math.floorDiv(b.worldZ - oz, 10);
        boolean sameZ = agz == bgz && Math.abs(agx - bgx) == 1;
        boolean sameX = agx == bgx && Math.abs(agz - bgz) == 1;
        if (!sameZ && !sameX) return null;
        int baseY = homeAnchor != null ? homeAnchor.getY() : (int) Math.floor(getY());
        if (sameZ) {
            RoomEntry west = agx < bgx ? a : b;
            int xW = west.worldX + 9;
            int xE = west.worldX + 10;
            int minZ = Math.max(a.worldZ, b.worldZ);
            int maxZ = Math.min(a.worldZ + 9, b.worldZ + 9);
            int[] run = bestOpenRun(world, baseY, minZ, maxZ, 0, xW, xE, a.worldZ);
            if (run == null) return null;
            return new Vec3d(xW + 0.5, hoverY(), minZ + run[0] + run[1] / 2.0);
        } else {
            RoomEntry north = agz < bgz ? a : b;
            int zN = north.worldZ + 9;
            int zS = north.worldZ + 10;
            int minX = Math.max(a.worldX, b.worldX);
            int maxX = Math.min(a.worldX + 9, b.worldX + 9);
            int[] run = bestOpenRun(world, baseY, minX, maxX, 1, zN, zS, a.worldX);
            if (run == null) return null;
            return new Vec3d(minX + run[0] + run[1] / 2.0, hoverY(), zN + 0.5);
        }
    }

    /**
     * Trouve la plus large plage de colonnes où les deux parois mitoyennes sont
     * traversables (3 blocs d'air au-dessus du sol) ; retourne {début, longueur}
     * relatif à {@code minCoord}.
     */
    private int[] bestOpenRun(ServerWorld world, int baseY, int minCoord, int maxCoord,
                              int axis, int fixedA, int fixedB, int roomStart) {
        int len = maxCoord - minCoord + 1;
        if (len <= 0) return null;
        boolean[] open = new boolean[len];
        for (int i = 0; i < len; i++) {
            int c = minCoord + i;
            boolean ok = true;
            for (int dy = 0; dy <= 2 && ok; dy++) {
                int xA = axis == 0 ? fixedA : c;
                int zA = axis == 0 ? c : fixedA;
                int xB = axis == 0 ? fixedB : c;
                int zB = axis == 0 ? c : fixedB;
                if (!isFlyingPassage(world, new BlockPos(xA, baseY + dy, zA))
                        || !isFlyingPassage(world, new BlockPos(xB, baseY + dy, zB))) {
                    ok = false;
                }
            }
            open[i] = ok;
        }
        int bestStart = -1, bestLen = 0;
        double bestCenterDist = Double.MAX_VALUE;
        int i = 0;
        while (i < len) {
            if (!open[i]) { i++; continue; }
            int j = i;
            while (j < len && open[j]) j++;
            int runLen = j - i;
            // Les NBT ont parfois des brèches décoratives dans les coins : la
            // vraie porte est l'ouverture centrée sur le milieu de la paroi.
            double center = roomStart + 5.0;
            double runCenter = minCoord + i + runLen / 2.0;
            double dist = Math.abs(runCenter - center);
            if (bestStart < 0 || dist < bestCenterDist - 1e-6
                    || (Math.abs(dist - bestCenterDist) <= 1e-6 && runLen > bestLen)) {
                bestLen = runLen;
                bestStart = i;
                bestCenterDist = dist;
            }
            i = j;
        }
        return bestStart < 0 ? null : new int[]{bestStart, bestLen};
    }

    private Vec3d pickRoomPoint(ServerWorld world, RoomEntry room) {
        int baseY = homeAnchor != null ? homeAnchor.getY() : room.worldY + 1;
        for (int attempt = 0; attempt < 24; attempt++) {
            int bx = room.worldX + 2 + random.nextInt(6);
            int bz = room.worldZ + 2 + random.nextInt(6);
            BlockPos p = new BlockPos(bx, baseY, bz);
            if (!isOpenColumn(world, p)) continue;
            if (!world.getBlockState(p.down()).isSideSolidFullSquare(world, p.down(), Direction.UP)) continue;
            return new Vec3d(bx + 0.5, hoverYAt(world, p), bz + 0.5);
        }
        // Repli déterministe : n'importe quelle colonne intérieure libre de la salle.
        for (int dx = 1; dx <= 8; dx++) {
            for (int dz = 1; dz <= 8; dz++) {
                BlockPos p = new BlockPos(room.worldX + dx, baseY, room.worldZ + dz);
                if (!isOpenColumn(world, p)) continue;
                if (!world.getBlockState(p.down()).isSideSolidFullSquare(world, p.down(), Direction.UP)) continue;
                return new Vec3d(p.getX() + 0.5, hoverYAt(world, p), p.getZ() + 0.5);
            }
        }
        return null;
    }

    /** Air, dalle simple ou porte : le spectre peut voler au travers ; un mur plein bloque. */
    private static boolean isFlyingPassageState(BlockState state) {
        if (state.isAir()) return true;
        if (state.getBlock() instanceof DoorBlock) return true;
        return state.getBlock() instanceof SlabBlock && state.get(SlabBlock.TYPE) != SlabType.DOUBLE;
    }

    private static boolean isFlyingPassage(ServerWorld world, BlockPos p) {
        return isFlyingPassageState(world.getBlockState(p));
    }

    private boolean isOpenColumn(ServerWorld world, BlockPos p) {
        return isFlyingPassage(world, p)
            && world.getBlockState(p.up()).isAir()
            && world.getBlockState(p.up(2)).isAir();
    }

    private static double hoverYAt(ServerWorld world, BlockPos p) {
        BlockState state = world.getBlockState(p);
        double surface = 0.0;
        if (state.getBlock() instanceof SlabBlock && !state.isAir()) {
            surface = state.get(SlabBlock.TYPE) == SlabType.TOP ? 1.0 : 0.5;
        }
        return p.getY() + surface + HOVER_HEIGHT;
    }

    private Vec3d pickWanderTarget(ServerWorld world) {
        if (homeAnchor == null) return null;
        double radius = Math.min(Math.max(2.0, leashRadius - 2.0), 4.5);
        for (int attempt = 0; attempt < 18; attempt++) {
            double ang = random.nextDouble() * Math.PI * 2.0;
            double dist = 1.4 + random.nextDouble() * radius;
            int bx = (int) Math.floor(homeAnchor.getX() + 0.5 + Math.cos(ang) * dist);
            int bz = (int) Math.floor(homeAnchor.getZ() + 0.5 + Math.sin(ang) * dist);
            BlockPos p = new BlockPos(bx, homeAnchor.getY(), bz);
            if (!isOpenColumn(world, p)) continue;
            if (!world.getBlockState(p.down()).isSideSolidFullSquare(world, p.down(), Direction.UP)) continue;
            return new Vec3d(bx + 0.5, hoverYAt(world, p), bz + 0.5);
        }
        return null;
    }

    private void holdHover() {
        Vec3d v = getVelocity();
        double targetY = hoverY();
        double vy = MathHelper.clamp((targetY - getY()) * 0.10, -0.06, 0.06);
        setVelocity(v.x, v.y + (vy - v.y) * 0.25, v.z);
    }

    private void dampHorizontal(double factor) {
        Vec3d v = getVelocity();
        setVelocity(v.x * factor, v.y, v.z * factor);
    }

    private void moveToward(Vec3d target, double speed, double accel) {
        moveToward(target, speed, accel, 3.5f);
    }

    private void moveToward(Vec3d target, double speed, double accel, float turnRate) {
        Vec3d delta = target.subtract(getPos());
        Vec3d horizontal = new Vec3d(delta.x, 0.0, delta.z);
        double dist = horizontal.length();
        Vec3d v = getVelocity();
        double wantX = 0.0, wantZ = 0.0;
        if (dist > 0.05) {
            wantX = horizontal.x / dist * speed;
            wantZ = horizontal.z / dist * speed;
        }
        double nx = v.x + (wantX - v.x) * accel;
        double nz = v.z + (wantZ - v.z) * accel;
        double targetY = target.y;
        double wantY = MathHelper.clamp((targetY - getY()) * 0.10, -0.20, 0.20);
        double ny = v.y + (wantY - v.y) * 0.25;
        setVelocity(nx, ny, nz);
        if (dist > 0.05) {
            float yaw = (float) (Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0);
            turnToward(yaw, turnRate);
        }
    }

    private void turnToward(float targetYaw, float maxDegrees) {
        float delta = MathHelper.wrapDegrees(targetYaw - getYaw());
        float yaw = getYaw() + MathHelper.clamp(delta, -maxDegrees, maxDegrees);
        setFacingYaw(yaw);
    }

    private void setFacingYaw(float yaw) {
        setYaw(yaw);
        setBodyYaw(yaw);
        setHeadYaw(yaw);
    }

    // ------------------------------------------------------------------
    // Fourche traînée : raclement de pierre et étincelles au sol
    // ------------------------------------------------------------------

    private void playPitchforkScrape(ServerWorld world) {
        double nearestSq = Double.MAX_VALUE;
        for (ServerPlayerEntity p : world.getPlayers()) {
            if (p.isSpectator()) continue;
            nearestSq = Math.min(nearestSq, p.squaredDistanceTo(this));
        }
        if (nearestSq == Double.MAX_VALUE) return;
        double nearest = Math.sqrt(nearestSq);
        if (nearest > SCRAPE_AUDIBLE_RADIUS) return;
        float proximity = (float) MathHelper.clamp(1.0 - nearest / SCRAPE_AUDIBLE_RADIUS, 0.0, 1.0);
        // Plus le joueur est proche, plus le raclement est fort et aigu.
        float volume = 0.95f + proximity * 0.95f;
        float pitch = 0.68f + proximity * 0.20f + random.nextFloat() * 0.07f;
        double groundY = homeAnchor != null ? homeAnchor.getY() + 0.04 : getY() - HOVER_HEIGHT + 0.04;
        world.playSound(null, getX(), groundY, getZ(), SoundEvents.BLOCK_GRINDSTONE_USE,
            SoundCategory.AMBIENT, volume, pitch);
        if (gazeTarget != null) {
            world.playSound(null, getX(), groundY, getZ(), SoundEvents.BLOCK_STONE_HIT,
                SoundCategory.AMBIENT, 0.35f + proximity * 0.35f, 1.35f);
        }
    }

    private void spawnScrapeParticles(ServerWorld world) {
        Vec3d look = getRotationVec(1.0f);
        Vec3d forward = new Vec3d(look.x, 0.0, look.z);
        if (forward.lengthSquared() < 1.0e-4) forward = new Vec3d(0.0, 0.0, 1.0);
        forward = forward.normalize();
        // La fourche est tenue à droite et traîne derrière : point de raclement au sol.
        Vec3d right = new Vec3d(-forward.z, 0.0, forward.x);
        Vec3d tip = getPos().subtract(forward.multiply(0.62)).add(right.multiply(0.30));
        double groundY = homeAnchor != null ? homeAnchor.getY() + 0.03 : getY() - HOVER_HEIGHT + 0.03;
        world.spawnParticles(ParticleTypes.SMOKE, tip.x, groundY, tip.z, 1, 0.04, 0.01, 0.04, 0.008);
        if (random.nextInt(3) == 0) {
            world.spawnParticles(ParticleTypes.CRIT, tip.x, groundY + 0.04, tip.z, 1,
                0.02, 0.01, 0.02, 0.015);
        }
    }

    // ------------------------------------------------------------------
    // Mort : aucun butin, aucune expérience, aucun nom
    // ------------------------------------------------------------------

    /** S'il est frappé, le spectre se tourne vers son agresseur (s'il ne l'était pas déjà). */
    @Override
    public boolean damage(ServerWorld world, DamageSource source, float amount) {
        if (gazeTarget == null && source.getAttacker() instanceof PlayerEntity p && isEligible(p)) {
            Vec3d to = new Vec3d(p.getX() - getX(), 0.0, p.getZ() - getZ());
            if (to.lengthSquared() > 0.01) {
                turnToward((float) (Math.toDegrees(Math.atan2(to.z, to.x)) - 90.0), 360.0f);
            }
        }
        return super.damage(world, source, amount);
    }

    @Override
    public void onDeath(DamageSource source) {
        if (!getWorld().isClient) {
            dataTracker.set(ANIM_STATE, ANIM_DEATH);
            if (getWorld() instanceof ServerWorld sw) {
                sw.spawnParticles(ParticleTypes.SMOKE, getX(), getY() + 1.2, getZ(),
                    24, 0.55, 1.0, 0.55, 0.04);
                sw.spawnParticles(ParticleTypes.SOUL, getX(), getEyeY(), getZ(),
                    12, 0.45, 0.6, 0.45, 0.03);
                sw.playSound(null, getX(), getEyeY(), getZ(), SoundEvents.ENTITY_VEX_DEATH,
                    SoundCategory.HOSTILE, 0.9f, 0.55f);
            }
        }
        super.onDeath(source);
    }

    @Override
    protected void dropLoot(ServerWorld world, DamageSource source, boolean causedByPlayer) {
        // Le Terrifieur ne donne rien du tout : ni butin, ni équipement.
    }

    @Override
    protected int getExperienceToDrop(ServerWorld world) {
        return 0;
    }

    @Override
    public boolean shouldDropExperience() {
        return false;
    }

    @Override
    protected boolean isDisallowedInPeaceful() {
        return true;
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        if (homeAnchor != null) {
            nbt.putInt("HomeX", homeAnchor.getX());
            nbt.putInt("HomeY", homeAnchor.getY());
            nbt.putInt("HomeZ", homeAnchor.getZ());
        }
        nbt.putInt("LeashRadius", leashRadius);
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("HomeX")) {
            homeAnchor = new BlockPos(nbt.getInt("HomeX"), nbt.getInt("HomeY"), nbt.getInt("HomeZ"));
        }
        if (nbt.contains("LeashRadius")) leashRadius = Math.max(3, nbt.getInt("LeashRadius"));
    }

    // ------------------------------------------------------------------
    // Rendu GeckoLib
    // ------------------------------------------------------------------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        final int[] prev = {ANIM_IDLE};
        registrar.add(new AnimationController<>(this, "main", 3, state -> {
            int anim = dataTracker.get(ANIM_STATE);
            if (isDead() || deathTime > 0 || anim == ANIM_DEATH) {
                if (prev[0] != ANIM_DEATH) {
                    prev[0] = ANIM_DEATH;
                    return state.setAndContinue(RawAnimation.begin().thenPlay("death"));
                }
                return PlayState.CONTINUE;
            }
            if (prev[0] == ANIM_DEATH) prev[0] = ANIM_IDLE;
            if (anim != prev[0]) {
                prev[0] = anim;
                String name = switch (anim) {
                    case ANIM_DRAIN -> "drain";
                    case ANIM_FLY -> "fly";
                    default -> "idle";
                };
                return state.setAndContinue(RawAnimation.begin().thenLoop(name));
            }
            if (anim == ANIM_IDLE) return state.setAndContinue(RawAnimation.begin().thenLoop("idle"));
            return PlayState.CONTINUE;
        }).setAnimationSpeed(1.0f));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
