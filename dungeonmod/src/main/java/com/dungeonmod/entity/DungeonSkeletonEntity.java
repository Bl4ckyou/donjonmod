package com.dungeonmod.entity;

import com.dungeonmod.entity.boss.BossGate;
import com.dungeonmod.entity.boss.BossRoom;
import com.dungeonmod.network.DisarmPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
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
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.UUID;

/**
 * Six variantes de squelettes du biome donjon P3 (niveau avancé : plus de PV
 * et de dégâts que les gobelins de P1/P2) :
 * <ul>
 *   <li>{@link Variant#MINI} : 1 bloc, 3 PV, tonneau qui explose au contact
 *       (3 cœurs de dégâts dans un petit rayon) ;</li>
 *   <li>{@link Variant#NORMAL} : 2,5 blocs, 10 PV, 1 cœur, épée rouillée ;</li>
 *   <li>{@link Variant#LIEUTENANT} : 2 blocs, 30 PV, 2 cœurs, bouclier frontal
 *       qui pare les attaques ; trois coups de suite le désarment 2 s, ou il
 *       suffit de frapper dans son dos ;</li>
 *   <li>{@link Variant#SPEARMAN} : 2 blocs, 13 PV, 1 cœur, longue lance ;</li>
 *   <li>{@link Variant#ARCHER} : 2,5 blocs, 10 PV, flèches à 1,5 cœur ;</li>
 *   <li>{@link Variant#GENERAL} : 2,5 blocs, 150 PV, miniboss à la bossbar,
 *       trois attaques à 2,5 cœurs.</li>
 * </ul>
 * Tous restent dans leur salle : une laisse autour de leur point de spawn
 * annule la poursuite et les fait rentrer s'ils s'éloignent.
 */
public class DungeonSkeletonEntity extends PathAwareEntity implements GeoEntity {

    public static final float MINI_EXPLOSION_DAMAGE = 6.0f; // 3 cœurs
    public static final float MINI_EXPLOSION_RADIUS = 3.0f;
    public static final int SHIELD_HITS_TO_DISARM = 3;
    public static final int DISARM_TICKS = 40;              // ~2 secondes
    public static final int SHIELD_HIT_WINDOW_TICKS = 60;

    public enum Variant {
        NORMAL("squelette", 0.65f, 2.5f, 10.0, 2.0f, 0.27, 7.0, "§7Squelette", 2.4, 24),
        MINI("squelette_mini", 0.55f, 1.0f, 3.0, 0.0f, 0.34, 7.0, "§7Squelette mineur", 1.9, 10),
        LIEUTENANT("squelette_lieutenant", 0.85f, 2.0f, 30.0, 4.0f, 0.24, 7.0, "§eLieutenant squelette", 2.4, 26),
        SPEARMAN("squelette_lancier", 0.70f, 2.0f, 13.0, 2.0f, 0.24, 7.0, "§6Squelette lancier", 4.8, 30),
        ARCHER("squelette_archer", 0.65f, 2.5f, 10.0, 3.0f, 0.22, 7.0, "§aSquelette archer", 18.0, 44),
        GENERAL("squelette_general", 1.60f, 2.5f, 150.0, 5.0f, 0.23, 7.0, "§cGénéral squelette", 3.8, 28);

        public final String id;
        public final float width;
        public final float height;
        public final double maxHealth;
        public final float attackDamage;
        public final double speed;
        public final double followRange;
        public final String displayName;
        /** Portée de mêlée (ou portée de tir pour l'archer). */
        public final double reach;
        public final int attackCooldown;

        Variant(String id, float width, float height, double maxHealth, float attackDamage,
                double speed, double followRange, String displayName, double reach, int attackCooldown) {
            this.id = id;
            this.width = width;
            this.height = height;
            this.maxHealth = maxHealth;
            this.attackDamage = attackDamage;
            this.speed = speed;
            this.followRange = followRange;
            this.displayName = displayName;
            this.reach = reach;
            this.attackCooldown = attackCooldown;
        }

        public boolean blocksWithShield() { return this == LIEUTENANT; }
        public boolean isMiniboss() { return this == GENERAL; }
    }

    public static final EntityType<DungeonSkeletonEntity> TYPE = register("squelette", Variant.NORMAL);
    public static final EntityType<DungeonSkeletonEntity> MINI_TYPE = register("squelette_mini", Variant.MINI);
    public static final EntityType<DungeonSkeletonEntity> LIEUTENANT_TYPE = register("squelette_lieutenant", Variant.LIEUTENANT);
    public static final EntityType<DungeonSkeletonEntity> SPEARMAN_TYPE = register("squelette_lancier", Variant.SPEARMAN);
    public static final EntityType<DungeonSkeletonEntity> ARCHER_TYPE = register("squelette_archer", Variant.ARCHER);
    public static final EntityType<DungeonSkeletonEntity> GENERAL_TYPE = register("squelette_general", Variant.GENERAL);

    private static EntityType<DungeonSkeletonEntity> register(String id, Variant variant) {
        return Registry.register(Registries.ENTITY_TYPE, Identifier.of("dungeonmod", id),
            EntityType.Builder.<DungeonSkeletonEntity>create(
                    (type, world) -> new DungeonSkeletonEntity(type, world, variant), SpawnGroup.MONSTER)
                .dimensions(variant.width, variant.height)
                .eyeHeight(variant.height * 0.82f)
                .maxTrackingRange(variant.isMiniboss() ? 24 : 32)
                .trackingTickInterval(2)
                .build(RegistryKey.of(Registries.ENTITY_TYPE.getKey(), Identifier.of("dungeonmod", id))));
    }

    public static void registerAttributes() {
        for (EntityType<DungeonSkeletonEntity> type : new EntityType[]{TYPE, MINI_TYPE, LIEUTENANT_TYPE,
                SPEARMAN_TYPE, ARCHER_TYPE, GENERAL_TYPE}) {
            Variant v = variantOf(type);
            var builder = PathAwareEntity.createMobAttributes()
                .add(EntityAttributes.MAX_HEALTH, v.maxHealth)
                .add(EntityAttributes.ATTACK_DAMAGE, v.attackDamage)
                .add(EntityAttributes.FOLLOW_RANGE, v.followRange)
                .add(EntityAttributes.MOVEMENT_SPEED, v.speed);
            if (v.isMiniboss()) builder.add(EntityAttributes.KNOCKBACK_RESISTANCE, 0.65);
            net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(type, builder);
        }
    }

    private static Variant variantOf(EntityType<DungeonSkeletonEntity> type) {
        if (type == MINI_TYPE) return Variant.MINI;
        if (type == LIEUTENANT_TYPE) return Variant.LIEUTENANT;
        if (type == SPEARMAN_TYPE) return Variant.SPEARMAN;
        if (type == ARCHER_TYPE) return Variant.ARCHER;
        if (type == GENERAL_TYPE) return Variant.GENERAL;
        return Variant.NORMAL;
    }

    private static final TrackedData<Integer> ANIM_STATE =
        DataTracker.registerData(DungeonSkeletonEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Boolean> DISARMED =
        DataTracker.registerData(DungeonSkeletonEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

    private static final int ANIM_ATTACK = 1;
    private static final int ANIM_THRUST = 2;
    private static final int ANIM_SHOOT = 3;
    private static final int ANIM_PARRY = 4;
    private static final int ANIM_DISARM = 5;
    private static final int ANIM_FUSE = 6;
    private static final int ANIM_SLAM = 8;
    private static final int ANIM_SWEEP = 9;
    private static final int ANIM_DEATH = 10;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final Variant variant;
    private BlockPos homeAnchor;
    private int leashRadius = 14;
    private int animTicks = 0;
    private int attackCooldown = 0;
    private int windupTicks = 0;
    private int windupKind = 0;
    private LivingEntity windupTarget;
    private int fuseTicks = -1;
    private int disarmTicks = 0;
    private int shieldHits = 0;
    private long lastShieldHit = -1000L;
    private UUID shieldPlayer;
    private int slamCooldown = 0;
    private int sweepCooldown = 0;
    private int attackCounter = 0;
    private BossRoom room;
    private ServerBossBar bossBar;
    private int idleWanderCooldown = 0;
    private int wanderTicks = 0;
    private Vec3d wanderTarget;
    /** Archer posté sur une plateforme : reste sur place (mais tire même au sol). */
    private boolean platformArcher = false;

    public DungeonSkeletonEntity(EntityType<? extends PathAwareEntity> type, World world, Variant variant) {
        super(type, world);
        this.variant = variant;
    }

    public Variant getVariant() { return variant; }

    public void setHomeAnchor(BlockPos pos) { this.homeAnchor = pos; }
    public void setLeashRadius(int radius) { this.leashRadius = radius; }
    public BlockPos getHomeAnchor() { return homeAnchor; }
    public void setPlatformArcher(boolean platform) { this.platformArcher = platform; }
    public boolean isPlatformArcher() { return platformArcher; }

    /** Prépare l'entité après apparition (nom, ancre, PV pleins). */
    public void prepareSpawn(BlockPos anchor, int leashRadius) {
        prepareSpawn(anchor, leashRadius, null);
    }

    /** Variante avec les limites de salle (bossbar de miniboss limitée à sa salle). */
    public void prepareSpawn(BlockPos anchor, int leashRadius, BossRoom roomBounds) {
        setHomeAnchor(anchor);
        setLeashRadius(leashRadius);
        this.room = roomBounds;
        setPersistent();
        setCustomName(Text.literal(variant.displayName));
        setCustomNameVisible(false);
        setHealth((float) variant.maxHealth);
    }

    public BossRoom getRoomBounds() { return room; }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(ANIM_STATE, 0);
        builder.add(DISARMED, false);
    }

    @Override
    protected void initGoals() {
        // IA pilotée directement dans mobTick() (navigation + laisse de salle).
    }

    // ------------------------------------------------------------------
    // Bossbar du général
    // ------------------------------------------------------------------
    @Override
    public void onStartedTrackingBy(ServerPlayerEntity player) {
        super.onStartedTrackingBy(player);
        if (!variant.isMiniboss()) return;
        if (bossBar == null) {
            bossBar = new ServerBossBar(Text.literal(variant.displayName), BossBar.Color.RED, BossBar.Style.PROGRESS);
            bossBar.setDarkenSky(false);
            bossBar.setThickenFog(false);
            bossBar.setVisible(false);
        }
        bossBar.addPlayer(player);
    }

    @Override
    public void onStoppedTrackingBy(ServerPlayerEntity player) {
        super.onStoppedTrackingBy(player);
        if (bossBar != null) bossBar.removePlayer(player);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (bossBar != null) bossBar.clearPlayers();
        super.remove(reason);
    }

    private void updateBossBar() {
        if (bossBar == null) return;
        bossBar.setPercent(getMaxHealth() > 0 ? getHealth() / getMaxHealth() : 0f);
        boolean visible = false;
        if (isAlive() && !isDead() && !isRemoved()) {
            BossRoom bounds = room != null && room.isDefined() ? room : fallbackRoom();
            for (PlayerEntity p : getWorld().getPlayers()) {
                if (!(p instanceof ServerPlayerEntity sp) || !sp.isAlive() || sp.isSpectator()) continue;
                // Même logique de salle que les boss/miniboss existants : on
                // n'affiche la barre que pour un joueur réellement dans la salle.
                if (bounds != null && bounds.isDefined()
                        && BossGate.inRoom(sp, bounds, getY(), 9.0)
                        && sp.squaredDistanceTo(this) <= 16.0 * 16.0) {
                    visible = true;
                    break;
                }
            }
        }
        bossBar.setVisible(visible);
        bossBar.setColor(getHealth() < getMaxHealth() * 0.5f ? BossBar.Color.PURPLE : BossBar.Color.RED);
    }

    private BossRoom fallbackRoom() {
        if (homeAnchor == null) return null;
        int r = Math.max(5, Math.min(leashRadius, 10));
        return new BossRoom(homeAnchor.getX() - r, homeAnchor.getX() + r + 1,
            homeAnchor.getZ() - r, homeAnchor.getZ() + r + 1, getYaw());
    }

    // ------------------------------------------------------------------
    // Tick serveur : laisse de salle + IA
    // ------------------------------------------------------------------
    @Override
    public void tick() {
        super.tick();
        // Même quand l'IA est gelée (présentation du campement), les animations
        // temporaires doivent pouvoir se terminer côté serveur.
        if (!getWorld().isClient && isAiDisabled() && animTicks > 0) {
            animTicks--;
            if (animTicks == 0) dataTracker.set(ANIM_STATE, 0);
        }
    }

    @Override
    protected void mobTick(ServerWorld world) {
        super.mobTick(world);
        if (variant.isMiniboss()) updateBossBar();
        if (isAiDisabled()) return;
        if (homeAnchor == null) homeAnchor = getBlockPos();
        if (isDead() || getHealth() <= 0f) return;

        if (animTicks > 0) {
            animTicks--;
            if (animTicks == 0) dataTracker.set(ANIM_STATE, 0);
        }
        if (attackCooldown > 0) attackCooldown--;
        if (slamCooldown > 0) slamCooldown--;
        if (sweepCooldown > 0) sweepCooldown--;
        tickShield(world);
        tickFuse(world);
        tickWindup(world);
        if (isRemoved() || isDead()) return;

        // Choix / validation de la cible
        LivingEntity target = getTarget();
        if (target instanceof PlayerEntity p && (!validTarget(p) || outsideLeash(p)
                || stealthDropsTarget(p))) target = null;
        if (target == null) target = findTarget(world);
        if (target != getTarget()) setTarget(target);
        if (target != null) getLookControl().lookAt(target, 30.0f, 30.0f);

        if (windupTicks > 0 || fuseTicks >= 0) {
            getNavigation().stop();
            return;
        }

        if (variant == Variant.ARCHER) {
            tickArcher(world, target);
        } else if (variant == Variant.MINI) {
            tickMini(world, target);
        } else {
            tickMelee(world, target);
        }
    }

    private boolean validTarget(PlayerEntity p) {
        if (!p.isAlive() || p.isSpectator() || p.isCreative()) return false;
        // Le Général (miniboss) ignore la discrétion ; les autres squelettes y sont sensibles.
        return variant.isMiniboss() || !com.dungeonmod.gameplay.StealthEffects.isHiddenFromMobs(p);
    }

    /** Vision alignée sur les gobelins : 7 blocs au repos, 16 en poursuite (5/12 avec crâne, hors miniboss). */
    private double idleVision(PlayerEntity p) {
        if (!variant.isMiniboss() && com.dungeonmod.gameplay.StealthEffects.hasSkull(p)) {
            return com.dungeonmod.gameplay.StealthEffects.SKULL_IDLE_RANGE;
        }
        return com.dungeonmod.gameplay.StealthEffects.BASE_IDLE_RANGE;
    }

    private double chaseVision(PlayerEntity p) {
        if (!variant.isMiniboss() && com.dungeonmod.gameplay.StealthEffects.hasSkull(p)) {
            return com.dungeonmod.gameplay.StealthEffects.SKULL_CHASE_RANGE;
        }
        return com.dungeonmod.gameplay.StealthEffects.BASE_CHASE_RANGE;
    }

    private boolean stealthDropsTarget(PlayerEntity p) {
        double range = chaseVision(p);
        return squaredDistanceTo(p) > range * range;
    }

    private boolean outsideLeash(PlayerEntity p) {
        if (homeAnchor == null) return false;
        double dx = p.getX() - (homeAnchor.getX() + 0.5);
        double dz = p.getZ() - (homeAnchor.getZ() + 0.5);
        return dx * dx + dz * dz > (leashRadius + 3.0) * (leashRadius + 3.0)
            || Math.abs(p.getY() - homeAnchor.getY()) > 8.0;
    }

    private LivingEntity findTarget(ServerWorld world) {
        if (homeAnchor == null) return null;
        double best = Double.MAX_VALUE;
        PlayerEntity found = null;
        for (PlayerEntity p : world.getPlayers()) {
            if (!validTarget(p) || outsideLeash(p)) continue;
            double range = idleVision(p);
            double d = squaredDistanceTo(p);
            if (d <= range * range && d < best) { best = d; found = p; }
        }
        return found;
    }

    private void tickMelee(ServerWorld world, LivingEntity target) {
        if (target == null) {
            idleRoam(world, true);
            return;
        }
        double d2 = squaredDistanceTo(target);
        double reach = variant.reach;
        if (d2 > reach * reach) {
            moveToward(target, 1.0);
            return;
        }
        getNavigation().stop();
        if (attackCooldown > 0) return;
        if (variant == Variant.GENERAL) {
            attackCounter++;
            if (sweepCooldown <= 0 && attackCounter % 4 == 0 && d2 <= 5.0 * 5.0) {
                startWindup(world, ANIM_SWEEP, 8, target);
                sweepCooldown = 85;
                attackCooldown = 26;
            } else if (slamCooldown <= 0 && d2 <= 4.3 * 4.3 && attackCounter % 3 == 0) {
                startWindup(world, ANIM_SLAM, 11, target);
                slamCooldown = 62;
                attackCooldown = 30;
            } else {
                startWindup(world, ANIM_ATTACK, 9, target);
                attackCooldown = variant.attackCooldown;
            }
        } else if (variant == Variant.SPEARMAN) {
            startWindup(world, ANIM_THRUST, 8, target);
            attackCooldown = variant.attackCooldown;
        } else {
            startWindup(world, ANIM_ATTACK, 7, target);
            attackCooldown = variant.attackCooldown;
        }
    }

    private void tickMini(ServerWorld world, LivingEntity target) {
        if (target == null) {
            idleRoam(world, true);
            return;
        }
        double d2 = squaredDistanceTo(target);
        if (d2 <= variant.reach * variant.reach) {
            getNavigation().stop();
            if (attackCooldown <= 0) {
                fuseTicks = 10;
                attackCooldown = 30;
                startAnim(ANIM_FUSE, 10);
                world.playSound(null, getX(), getY() + 0.5, getZ(),
                    SoundEvents.BLOCK_BARREL_OPEN, SoundCategory.HOSTILE, 0.9f, 1.4f);
            }
        } else {
            moveToward(target, 1.0);
        }
    }

    private void tickArcher(ServerWorld world, LivingEntity target) {
        if (target == null) {
            idleRoam(world, !platformArcher);
            return;
        }
        double d2 = squaredDistanceTo(target);
        boolean inRange = d2 <= variant.reach * variant.reach;
        boolean tooClose = d2 < 2.0 * 2.0;
        boolean los = canSee(target);
        boolean repositioning = false;
        // Un archer au sol (campement, salles sans plateforme) ne reste pas
        // planté : il avance s'il est trop loin ou sans ligne de vue, et recule
        // s'il est collé au joueur. Un archer sur plateforme reste à son poste.
        if (!platformArcher) {
            if (!inRange || !los) {
                moveToward(target, 1.0);
                repositioning = true;
            } else if (tooClose) {
                Vec3d away = new Vec3d(getX() - target.getX(), 0.0, getZ() - target.getZ());
                double len = away.horizontalLength();
                if (len > 0.01) {
                    moveToward(getX() + away.x / len * 3.0, getY(), getZ() + away.z / len * 3.0, 1.0);
                    repositioning = true;
                }
            }
        }
        if (!repositioning) getNavigation().stop();
        if (attackCooldown > 0) return;
        if (!inRange || tooClose || !los) return;
        startWindup(world, ANIM_SHOOT, 14, target);
        attackCooldown = variant.attackCooldown;
    }

    private void goHome() {
        if (variant == Variant.ARCHER || homeAnchor == null) {
            getNavigation().stop();
            return;
        }
        double dx = getX() - (homeAnchor.getX() + 0.5);
        double dz = getZ() - (homeAnchor.getZ() + 0.5);
        if (dx * dx + dz * dz > 4.0) {
            moveToward(homeAnchor.getX() + 0.5, homeAnchor.getY(), homeAnchor.getZ() + 0.5, 1.0);
        } else {
            getNavigation().stop();
        }
    }

    private boolean moveToward(double x, double y, double z, double speed) {
        boolean ok = getNavigation().startMovingTo(x, y, z, speed);
        if (!ok && getNavigation().isIdle()) {
            // Filet de sécurité pour les petites salles : pilotage direct sans
            // chemin (le MoveControl suit la cible même si le pathfinder échoue).
            getMoveControl().moveTo(x, y, z, speed);
        }
        return ok;
    }

    private void moveToward(LivingEntity target, double speed) {
        boolean ok = getNavigation().startMovingTo(target, speed);
        if (!ok && getNavigation().isIdle()) {
            getMoveControl().moveTo(target.getX(), target.getY(), target.getZ(), speed);
        }
    }

    /** Déambulation calme dans la salle quand aucun joueur n'est à portée. */
    private void idleRoam(ServerWorld world, boolean allowMove) {
        if (!allowMove || homeAnchor == null) {
            getNavigation().stop();
            return;
        }
        double ax = homeAnchor.getX() + 0.5;
        double az = homeAnchor.getZ() + 0.5;
        double fromAnchorSq = squaredDistanceTo(ax, homeAnchor.getY(), az);
        if (fromAnchorSq > leashRadius * leashRadius) {
            wanderTarget = null;
            moveToward(ax, homeAnchor.getY(), az, 1.0);
            return;
        }
        if (wanderTarget != null) {
            double dx = wanderTarget.x - getX(), dz = wanderTarget.z - getZ();
            if (dx * dx + dz * dz > 2.25 && wanderTicks < 120) {
                wanderTicks++;
                moveToward(wanderTarget.x, wanderTarget.y, wanderTarget.z, 0.85);
                return;
            }
            wanderTarget = null;
            wanderTicks = 0;
            getNavigation().stop();
        }
        if (idleWanderCooldown > 0) {
            idleWanderCooldown--;
            if (idleWanderCooldown == 0) {
                double radius = Math.min(4.0, Math.max(2.0, leashRadius * 0.35));
                for (int attempt = 0; attempt < 8; attempt++) {
                    double ang = world.random.nextDouble() * Math.PI * 2.0;
                    double dist = 1.5 + world.random.nextDouble() * radius;
                    int bx = (int) Math.floor(ax + Math.cos(ang) * dist);
                    int bz = (int) Math.floor(az + Math.sin(ang) * dist);
                    for (int dy = -1; dy <= 1; dy++) {
                        BlockPos p = new BlockPos(bx, homeAnchor.getY() + dy, bz);
                        if (!world.getBlockState(p).isAir() || !world.getBlockState(p.up()).isAir()) continue;
                        if (!world.getBlockState(p.down()).isSideSolidFullSquare(world, p.down(),
                                net.minecraft.util.math.Direction.UP)) continue;
                        wanderTarget = new Vec3d(bx + 0.5, p.getY(), bz + 0.5);
                        wanderTicks = 0;
                        break;
                    }
                    if (wanderTarget != null) break;
                }
                idleWanderCooldown = 50 + world.random.nextInt(50);
            }
            getNavigation().stop();
        } else {
            getNavigation().stop();
            idleWanderCooldown = 25 + world.random.nextInt(30);
        }
    }

    private void startAnim(int state, int ticks) {
        dataTracker.set(ANIM_STATE, state);
        animTicks = ticks;
    }

    /** Joue l'animation d'attaque de la variante pour la présentation du campement. */
    public void playPresentationAttack() {
        int state = switch (variant) {
            case MINI -> ANIM_FUSE;
            case ARCHER -> ANIM_SHOOT;
            default -> ANIM_ATTACK;
        };
        int ticks = variant == Variant.MINI ? 10 : (variant == Variant.ARCHER ? 16 : 16);
        getNavigation().stop();
        startAnim(state, ticks);
    }

    /** Au cas où l'entité sort d'une présentation sans avoir fini son animation. */
    public void clearPresentationAnim() {
        windupTicks = 0;
        windupTarget = null;
        fuseTicks = -1;
        animTicks = 0;
        dataTracker.set(ANIM_STATE, 0);
    }

    /** Réveille le squelette après la présentation et le rend prêt au combat. */
    public void wakeFromPresentation() {
        clearPresentationAnim();
        setAiDisabled(false);
        setInvulnerable(false);
        attackCooldown = 15;
        wanderTarget = null;
        idleWanderCooldown = 0;
        getNavigation().stop();
    }

    private void startWindup(ServerWorld world, int kind, int ticks, LivingEntity target) {
        windupKind = kind;
        windupTicks = ticks;
        windupTarget = target;
        startAnim(kind, ticks + 2);
        getNavigation().stop();
    }

    private void tickWindup(ServerWorld world) {
        if (windupTicks <= 0) return;
        windupTicks--;
        if (windupTicks > 0) return;
        LivingEntity target = windupTarget;
        windupTarget = null;
        switch (windupKind) {
            case ANIM_ATTACK -> {
                if (target != null && target.isAlive() && squaredDistanceTo(target) <= (variant.reach + 1.0) * (variant.reach + 1.0)) {
                    target.damage(world, getDamageSources().mobAttack(this), variant.attackDamage);
                }
            }
            case ANIM_THRUST -> {
                if (target != null && target.isAlive() && squaredDistanceTo(target) <= (variant.reach + 1.2) * (variant.reach + 1.2)) {
                    target.damage(world, getDamageSources().mobAttack(this), variant.attackDamage);
                    Vec3d push = target.getPos().subtract(getPos()).normalize();
                    target.takeKnockback(0.35, push.x, push.z);
                }
            }
            case ANIM_SHOOT -> shootArrow(world, target);
            case ANIM_SLAM -> {
                world.spawnParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.2, getZ(), 3, 1.8, 0.4, 1.8, 0.02);
                world.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_GENERIC_EXPLODE,
                    SoundCategory.HOSTILE, 1.4f, 0.55f);
                for (PlayerEntity p : world.getPlayers()) {
                    if (!validTarget(p)) continue;
                    if (p.squaredDistanceTo(this) <= 4.5 * 4.5) {
                        p.damage(world, getDamageSources().mobAttack(this), variant.attackDamage);
                        Vec3d push = p.getPos().subtract(getPos()).normalize();
                        p.takeKnockback(0.7, push.x, push.z);
                    }
                }
            }
            case ANIM_SWEEP -> {
                Vec3d look = getRotationVec(1.0f);
                Vec3d flatLook = new Vec3d(look.x, 0.0, look.z);
                if (flatLook.lengthSquared() < 1e-4) flatLook = new Vec3d(0, 0, -1);
                flatLook = flatLook.normalize();
                Vec3d origin = new Vec3d(getX(), getY() + 1.2, getZ());
                world.playSound(null, getX(), getY() + 1.0, getZ(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,
                    SoundCategory.HOSTILE, 1.5f, 0.65f);
                world.spawnParticles(ParticleTypes.SWEEP_ATTACK, getX() + flatLook.x * 3.0,
                    getY() + 1.2, getZ() + flatLook.z * 3.0, 3, 1.4, 0.2, 1.4, 0.02);
                for (PlayerEntity p : world.getPlayers()) {
                    if (!validTarget(p)) continue;
                    Vec3d to = new Vec3d(p.getX() - getX(), 0.0, p.getZ() - getZ());
                    double d = to.length();
                    if (d > 5.0 || d < 0.01) continue;
                    if (flatLook.dotProduct(to.multiply(1.0 / d)) < -0.35) continue;
                    p.damage(world, getDamageSources().mobAttack(this), variant.attackDamage);
                    Vec3d push = to.multiply(1.0 / d);
                    p.takeKnockback(0.85, push.x, push.z);
                }
                world.spawnParticles(ParticleTypes.CLOUD, origin.x, origin.y, origin.z, 8, 1.2, 0.3, 1.2, 0.04);
            }
            default -> {}
        }
    }

    private void shootArrow(ServerWorld world, LivingEntity target) {
        if (target == null || !target.isAlive()) return;
        ArrowEntity arrow = new ArrowEntity(world, this, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
        Vec3d from = new Vec3d(getX(), getEyeY() - 0.15, getZ());
        Vec3d to = target.getPos().add(0, target.getStandingEyeHeight() * 0.6, 0);
        Vec3d dir = to.subtract(from);
        double dist = dir.length();
        if (dist < 0.01) return;
        dir = dir.multiply(1.0 / dist);
        arrow.setPosition(from.x, from.y, from.z);
        arrow.setVelocity(dir.x * 1.65, dir.y * 1.65 + dist * 0.045, dir.z * 1.65);
        // Vanilla multiplie les dégâts de la flèche par sa vitesse : on compense
        // pour que l'archer inflige exactement ses dégâts (1,5 cœur = 3 PV).
        double speed = arrow.getVelocity().length();
        arrow.setDamage(speed > 1.0e-4 ? variant.attackDamage / speed : variant.attackDamage);
        world.spawnEntity(arrow);
        world.playSound(null, getX(), getY() + 1.0, getZ(), SoundEvents.ENTITY_ARROW_SHOOT,
            SoundCategory.HOSTILE, 0.9f, 1.0f);
    }

    private void tickFuse(ServerWorld world) {
        if (fuseTicks < 0) return;
        fuseTicks--;
        if (fuseTicks > 0) return;
        fuseTicks = -1;
        explode(world);
    }

    private void explode(ServerWorld world) {
        Vec3d c = new Vec3d(getX(), getY() + 0.5, getZ());
        world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        world.spawnParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 16, 1.2, 0.8, 1.2, 0.04);
        world.playSound(null, c.x, c.y, c.z, SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.HOSTILE, 1.3f, 0.9f);
        for (PlayerEntity p : world.getPlayers()) {
            if (!p.isAlive() || p.isSpectator()) continue;
            if (p.squaredDistanceTo(this) <= MINI_EXPLOSION_RADIUS * MINI_EXPLOSION_RADIUS) {
                p.damage(world, getDamageSources().explosion(this, this), MINI_EXPLOSION_DAMAGE);
            }
        }
        dropSkeletonLoot(world);
        discard();
    }

    private void dropSkeletonLoot(ServerWorld world) {
        var items = com.dungeonmod.loot.DungeonLoot.rollSkeletonLoot(variant, new java.util.Random(world.random.nextLong()));
        com.dungeonmod.loot.DungeonLoot.dropItems(world, getPos(), items);
    }

    private void tickShield(ServerWorld world) {
        if (!variant.blocksWithShield()) return;
        if (disarmTicks > 0) {
            disarmTicks--;
            if (disarmTicks == 0) {
                dataTracker.set(DISARMED, false);
                shieldHits = 0;
                world.playSound(null, getX(), getY() + 1.0, getZ(), SoundEvents.ITEM_ARMOR_EQUIP_IRON,
                    SoundCategory.HOSTILE, 0.9f, 1.25f);
            }
        } else if (dataTracker.get(DISARMED)) {
            dataTracker.set(DISARMED, false);
        }
    }

    private boolean isFrontal(PlayerEntity player) {
        Vec3d look = getRotationVec(1.0f);
        Vec3d flatLook = new Vec3d(look.x, 0.0, look.z);
        if (flatLook.lengthSquared() < 1e-4) return true;
        flatLook = flatLook.normalize();
        Vec3d toAttacker = new Vec3d(player.getX() - getX(), 0.0, player.getZ() - getZ());
        if (toAttacker.lengthSquared() < 1e-4) return true;
        return flatLook.dotProduct(toAttacker.normalize()) > 0.15;
    }

    /** Bouclier du lieutenant : pare les coups frontaux, désarmé après 3 coups ou par le dos. */
    @Override
    public boolean damage(ServerWorld world, DamageSource source, float amount) {
        if (variant.blocksWithShield() && amount > 0.0f && disarmTicks <= 0
                && source.getAttacker() instanceof PlayerEntity player && isFrontal(player)) {
            long now = world.getTime();
            if (now - lastShieldHit > SHIELD_HIT_WINDOW_TICKS
                    || (shieldPlayer != null && !shieldPlayer.equals(player.getUuid()))) {
                shieldHits = 0;
            }
            lastShieldHit = now;
            shieldPlayer = player.getUuid();
            shieldHits++;
            startAnim(ANIM_PARRY, 6);
            world.playSound(null, getX(), getY() + 1.0, getZ(), SoundEvents.ITEM_SHIELD_BLOCK,
                SoundCategory.HOSTILE, 1.0f, 1.1f);
            world.spawnParticles(ParticleTypes.CRIT, getX() + (player.getX() - getX()) * 0.4,
                getY() + 1.0, getZ() + (player.getZ() - getZ()) * 0.4, 8, 0.35, 0.35, 0.35, 0.08);
            if (shieldHits >= SHIELD_HITS_TO_DISARM) {
                shieldHits = 0;
                disarmTicks = DISARM_TICKS;
                dataTracker.set(DISARMED, true);
                startAnim(ANIM_DISARM, 14);
                world.playSound(null, getX(), getY() + 1.0, getZ(), SoundEvents.ITEM_SHIELD_BREAK,
                    SoundCategory.HOSTILE, 1.3f, 0.9f);
                world.spawnParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.0, getZ(),
                    10, 0.5, 0.6, 0.5, 0.03);
                if (player instanceof ServerPlayerEntity sp) {
                    ServerPlayNetworking.send(sp, new DisarmPayload());
                }
            }
            return false;
        }
        return super.damage(world, source, amount);
    }

    @Override
    public void onDeath(DamageSource source) {
        if (!getWorld().isClient) {
            if (getWorld() instanceof ServerWorld sw) dropSkeletonLoot(sw);
            dataTracker.set(ANIM_STATE, ANIM_DEATH);
            animTicks = 20;
        }
        super.onDeath(source);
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
        nbt.putString("SkeletonVariant", variant.id);
        if (platformArcher) nbt.putBoolean("PlatformArcher", true);
        if (room != null) {
            nbt.putInt("BossRoomMinX", room.minX());
            nbt.putInt("BossRoomMaxX", room.maxX());
            nbt.putInt("BossRoomMinZ", room.minZ());
            nbt.putInt("BossRoomMaxZ", room.maxZ());
            nbt.putFloat("BossRoomYaw", room.facingYaw());
        }
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("HomeX")) {
            homeAnchor = new BlockPos(nbt.getInt("HomeX"), nbt.getInt("HomeY"), nbt.getInt("HomeZ"));
        }
        if (nbt.contains("LeashRadius")) leashRadius = nbt.getInt("LeashRadius");
        if (nbt.contains("PlatformArcher")) platformArcher = nbt.getBoolean("PlatformArcher");
        if (nbt.contains("BossRoomMinX")) {
            room = new BossRoom(nbt.getInt("BossRoomMinX"), nbt.getInt("BossRoomMaxX"),
                nbt.getInt("BossRoomMinZ"), nbt.getInt("BossRoomMaxZ"), nbt.getFloat("BossRoomYaw"));
        }
    }

    private String animationName(int state) {
        return switch (state) {
            case ANIM_ATTACK -> variant == Variant.GENERAL ? "smash" : "attack";
            case ANIM_THRUST -> "thrust";
            case ANIM_SHOOT -> "shoot";
            case ANIM_PARRY -> "parry";
            case ANIM_DISARM -> "disarm";
            case ANIM_FUSE -> "fuse";
            case ANIM_SLAM -> "slam";
            case ANIM_SWEEP -> "sweep";
            case ANIM_DEATH -> "death";
            default -> null;
        };
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        final int[] prev = {0};
        registrar.add(new AnimationController<>(this, "main", 2, state -> {
            if (isDead() || deathTime > 0 || dataTracker.get(ANIM_STATE) == ANIM_DEATH) {
                if (prev[0] != ANIM_DEATH) {
                    prev[0] = ANIM_DEATH;
                    return state.setAndContinue(RawAnimation.begin().thenPlay("death"));
                }
                return PlayState.CONTINUE;
            }
            int anim = dataTracker.get(ANIM_STATE);
            if (anim != 0) {
                String name = animationName(anim);
                if (name == null) return PlayState.STOP;
                if (prev[0] != anim) {
                    prev[0] = anim;
                    return state.setAndContinue(RawAnimation.begin().thenPlay(name));
                }
                return PlayState.CONTINUE;
            }
            prev[0] = 0;
            if (variant.blocksWithShield() && dataTracker.get(DISARMED)) {
                return state.setAndContinue(RawAnimation.begin().thenLoop("disarmed"));
            }
            boolean moving = getVelocity().horizontalLengthSquared() > 0.0004 || state.isMoving();
            return state.setAndContinue(moving
                ? RawAnimation.begin().thenLoop("walk")
                : RawAnimation.begin().thenLoop("idle"));
        }).setAnimationSpeed(1.0f));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
