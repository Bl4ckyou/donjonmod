package com.dungeonmod.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.attribute.EntityAttributes;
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
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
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

import java.util.List;

/**
 * Le Terrifieur : spectre encapuchonné qui hante les couloirs du donjon P3.
 *
 * <p>Ce n'est ni un boss ni un miniboss : pas de nom affiché, pas de barre de
 * vie dédiée, aucun butin ni expérience à la mort. C'est une nuisance
 * surnaturelle lente qui flotte dans les couloirs et se nourrit de l'âme des
 * joueurs assez imprudents pour la regarder dans les yeux.</p>
 *
 * <ul>
 *   <li><b>Vision faible</b> : {@value #VISION_RADIUS} blocs autour d'elle,
 *       avec ligne de vue, et uniquement si elle fait face au joueur.</li>
 *   <li><b>Contact visuel</b> : le joueur doit lui aussi la regarder dans les
 *       yeux. S'il s'accroupit, le Terrifieur ne le voit plus et l'ignore
 *       (technique secrète pour traverser les couloirs tranquille).</li>
 *   <li><b>Vol d'âme</b> : tant que les deux regards se croisent, le joueur
 *       perd {@value #DRAIN_DAMAGE_PER_SECOND} PV par seconde
 *       ({@value #DRAIN_HEARTS_PER_SECOND} cœur/s) et le spectre se rapproche
 *       lentement. Dès que le joueur détourne les yeux, s'accroupit ou sort de
 *       la vision, l'aspiration cesse.</li>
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
    public static final double HOVER_HEIGHT = 0.45;
    /** Chance d'apparition dans chaque couloir/intersection du donjon P3. */
    public static final double CORRIDOR_SPAWN_CHANCE = 0.25;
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
            .dimensions(0.8f, 2.45f)
            .eyeHeight(1.95f)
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
    private PlayerEntity gazeTarget;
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

    /** Vol fantomatique : pas de gravité, la vélocité est pilotée par l'IA. */
    @Override
    public void travel(Vec3d movementInput) {
        this.move(net.minecraft.entity.MovementType.SELF, this.getVelocity());
        this.setVelocity(this.getVelocity().multiply(0.84, 0.86, 0.84));
        this.velocityModified = true;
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
        if (gazeTarget != null) {
            if (!stillGazedByPlayer(gazeTarget)) {
                gazeTarget = null;
                drainTicks = 0;
                gazeCooldown = 30;
            }
        } else if (gazeCooldown <= 0) {
            gazeTarget = findGazeTarget(world);
            if (gazeTarget != null) {
                drainTicks = 0;
                world.playSound(null, getX(), getEyeY(), getZ(), SoundEvents.ENTITY_VEX_CHARGE,
                    SoundCategory.HOSTILE, 0.85f, 0.55f);
            }
        }

        if (gazeTarget != null) {
            tickDrain(world, gazeTarget);
        } else {
            tickWander(world);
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
        return p.isAlive() && !p.isSpectator() && !p.isCreative() && !p.isSneaking();
    }

    private boolean inVision(PlayerEntity p) {
        return squaredDistanceTo(p) <= VISION_RADIUS * VISION_RADIUS;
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
        return isEligible(p) && inVision(p) && canSee(p) && playerLooksAtMe(p);
    }

    private PlayerEntity findGazeTarget(ServerWorld world) {
        PlayerEntity best = null;
        double bestDist = VISION_RADIUS * VISION_RADIUS + 0.001;
        List<ServerPlayerEntity> players = world.getPlayers();
        for (ServerPlayerEntity p : players) {
            if (!isEligible(p) || !inVision(p)) continue;
            double d2 = squaredDistanceTo(p);
            if (d2 >= bestDist) continue;
            if (!canSee(p)) continue;
            if (!playerLooksAtMe(p)) continue;
            if (!terrifierFaces(p)) continue;
            best = p;
            bestDist = d2;
        }
        return best;
    }

    private void tickDrain(ServerWorld world, PlayerEntity p) {
        double dx = p.getX() - getX();
        double dz = p.getZ() - getZ();
        double dist2 = dx * dx + dz * dz;
        float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        turnToward(targetYaw, 8.0f);

        if (dist2 > 2.8 * 2.8) {
            moveToward(new Vec3d(p.getX(), hoverY(), p.getZ()), FLY_SPEED * 0.7, 0.08);
        } else {
            dampHorizontal(0.82);
            holdHover();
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
            wanderTarget = pickWanderTarget(world);
            wanderTicks = 0;
            if (wanderTarget == null) wanderCooldown = 30;
        }
        if (wanderTarget != null) {
            double dx = wanderTarget.x - getX();
            double dz = wanderTarget.z - getZ();
            wanderTicks++;
            if (dx * dx + dz * dz < 0.36 || wanderTicks > 180) {
                wanderTarget = null;
                wanderCooldown = 45 + random.nextInt(70);
                scanDir = random.nextBoolean() ? 1 : -1;
                dampHorizontal(0.80);
                holdHover();
                return;
            }
            moveToward(wanderTarget, FLY_SPEED, 0.12);
        } else {
            dampHorizontal(0.82);
            holdHover();
            // Balayage lent du regard : c'est ainsi qu'il croise celui du joueur.
            if (world.getTime() % 90 == 0 && random.nextFloat() < 0.4f) scanDir = -scanDir;
            setFacingYaw(getYaw() + scanDir * 0.65f);
        }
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
            if (!world.getBlockState(p).isAir()) continue;
            if (!world.getBlockState(p.up()).isAir()) continue;
            if (!world.getBlockState(p.up(2)).isAir()) continue;
            if (!world.getBlockState(p.down()).isSideSolidFullSquare(world, p.down(), Direction.UP)) continue;
            return new Vec3d(bx + 0.5, p.getY() + HOVER_HEIGHT, bz + 0.5);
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
        double targetY = hoverY();
        double wantY = MathHelper.clamp((targetY - getY()) * 0.10, -0.06, 0.06);
        double ny = v.y + (wantY - v.y) * 0.25;
        setVelocity(nx, ny, nz);
        if (dist > 0.05) {
            float yaw = (float) (Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0);
            turnToward(yaw, 3.5f);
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
