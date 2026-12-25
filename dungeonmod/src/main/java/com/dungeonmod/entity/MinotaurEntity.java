package com.dungeonmod.entity;

import com.dungeonmod.ModItems;
import com.dungeonmod.entity.boss.BossAnimation;
import com.dungeonmod.entity.boss.BossEntity;
import com.dungeonmod.entity.boss.BossPhase;
import com.dungeonmod.entity.boss.BossRoom;
import com.dungeonmod.entity.boss.capability.BossHasCombos;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.PaneBlock;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * Boss Minotaure de la Centrale : 3 blocs de haut, armé d'une hache, enchaîne
 * des combos de GORE (charge cornue), CLEAVE (taille de hache), STOMP (frappe
 * au sol) et BELLOW (rugissement qui déclenche la fureur à 50 % de vie).
 */
public class MinotaurEntity extends BossEntity implements BossHasCombos<MinotaurAttack> {

    public static final EntityType<MinotaurEntity> TYPE = Registry.register(
        Registries.ENTITY_TYPE, Identifier.of("dungeonmod", "minotaure"),
        EntityType.Builder.<MinotaurEntity>create(MinotaurEntity::new, net.minecraft.entity.SpawnGroup.MONSTER)
            .dimensions(1.9f, 3.0f).maxTrackingRange(10).trackingTickInterval(1)
            .build(RegistryKey.of(Registries.ENTITY_TYPE.getKey(), Identifier.of("dungeonmod", "minotaure")))
    );

    public static final double MAX_HEALTH = 300.0;
    public static final double DROP_HEIGHT = 10.0;
    private static final int FALL_TICKS = 16;
    private static final int FALL_DELAY = 8;

    private final MinotaurCombat combat = new MinotaurCombat(this);
    private final List<BlockPos> gateBlocks = new ArrayList<>();
    private final List<BlockPos> roomBars = new ArrayList<>();
    private Vec3d gateCenter = Vec3d.ZERO;
    private boolean enraged = false;
    private boolean speedBoosted = false;
    private double groundY = 0.0;
    private double fallStartY = 0.0;
    private boolean landed = false;

    public MinotaurEntity(EntityType<? extends PathAwareEntity> type, World world) {
        super(type, world);
    }

    public void setRoom(int minX, int maxX, int minZ, int maxZ, float facing) {
        this.room = new BossRoom(minX, maxX, minZ, maxZ, facing);
    }

    @Override
    protected double roomGroundY() { return groundY; }

    @Override
    protected double roomInteriorHeight() { return 16.0; }

    public void setGroundY(double y) {
        this.groundY = y;
        this.fallStartY = y + DROP_HEIGHT;
    }

    public void setGate(List<BlockPos> blocks, double cx, double cy, double cz) {
        gateBlocks.clear();
        if (blocks != null) gateBlocks.addAll(blocks);
        gateCenter = new Vec3d(cx, cy, cz);
    }

    public void setRoomBars(List<BlockPos> bars) {
        roomBars.clear();
        if (bars != null) roomBars.addAll(bars);
    }

    public boolean hasGate() { return !gateBlocks.isEmpty(); }
    public Vec3d getGateCenter() { return gateCenter; }
    public double getGroundY() { return groundY; }
    public List<BlockPos> getGateBlocks() { return gateBlocks; }
    public List<BlockPos> getRoomBars() { return roomBars; }

    private static BlockState connectedBars(ServerWorld world, BlockPos pos) {
        BlockState state = Blocks.IRON_BARS.getDefaultState();
        PaneBlock pane = (PaneBlock) Blocks.IRON_BARS;
        for (Direction dir : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            BlockPos np = pos.offset(dir);
            BlockState ns = world.getBlockState(np);
            boolean connect = pane.connectsTo(ns, ns.isSideSolidFullSquare(world, np, dir.getOpposite()));
            state = switch (dir) {
                case NORTH -> state.with(PaneBlock.NORTH, connect);
                case EAST -> state.with(PaneBlock.EAST, connect);
                case SOUTH -> state.with(PaneBlock.SOUTH, connect);
                default -> state.with(PaneBlock.WEST, connect);
            };
        }
        return state;
    }

    public void closeGate() {
        if (!(getWorld() instanceof ServerWorld sw) || gateBlocks.isEmpty()) return;
        // Passe 1 : poser toutes les barres, passe 2 : recalculer les connexions
        // pour qu'elles s'accrochent aux blocs voisins comme en génération.
        for (BlockPos pos : gateBlocks) sw.setBlockState(pos, Blocks.IRON_BARS.getDefaultState(), 3);
        for (BlockPos pos : gateBlocks) {
            sw.setBlockState(pos, connectedBars(sw, pos), 3);
            sw.spawnParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                3, 0.35, 0.35, 0.35, 0.02);
            sw.spawnParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5,
                2, 0.3, 0.2, 0.3, 0.015);
        }
        sw.spawnParticles(ParticleTypes.LARGE_SMOKE, gateCenter.x, gateCenter.y, gateCenter.z,
            26, 1.6, 1.3, 1.1, 0.03);
        sw.playSound(null, gateCenter.x, gateCenter.y, gateCenter.z,
            SoundEvents.BLOCK_IRON_DOOR_CLOSE, SoundCategory.HOSTILE, 1.8f, 0.6f);
        sw.playSound(null, gateCenter.x, gateCenter.y, gateCenter.z,
            SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.HOSTILE, 1.0f, 0.45f);
    }

    public void openGate() {
        if (!(getWorld() instanceof ServerWorld sw) || gateBlocks.isEmpty()) return;
        com.dungeonmod.entity.boss.BossGate.removeBars(sw, gateBlocks);
        for (BlockPos pos : gateBlocks) {
            sw.spawnParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                2, 0.3, 0.3, 0.3, 0.02);
            sw.spawnParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5,
                1, 0.25, 0.2, 0.25, 0.015);
        }
        sw.spawnParticles(ParticleTypes.LARGE_SMOKE, gateCenter.x, gateCenter.y, gateCenter.z,
            22, 1.5, 1.3, 1.1, 0.03);
        sw.playSound(null, gateCenter.x, gateCenter.y, gateCenter.z,
            SoundEvents.BLOCK_IRON_DOOR_OPEN, SoundCategory.BLOCKS, 1.8f, 0.65f);
    }

    public static ItemStack createAxeStack() {
        var custom = ModItems.get("hache_fer");
        return custom != null ? custom.createStack() : new ItemStack(Items.IRON_AXE);
    }

    @Override
    public void setPhase(int v) {
        if (v == BossPhase.WELCOME && getPhase() == BossPhase.IDLE) {
            fallStartY = getY();
            if (groundY <= 0.0) groundY = getY();
            landed = false;
        }
        super.setPhase(v);
    }

    @Override
    public void tick() {
        super.tick();
    }

    @Override
    protected void tickIdle() {
        super.tickIdle();
        setInvisible(true);
        fallDistance = 0;
        setPosition(getX(), groundY + DROP_HEIGHT, getZ());
        tickPartyGate();
    }

    private void tickPartyGate() {
        if (gateBlocks.isEmpty() || !(getWorld() instanceof ServerWorld sw)) return;
        boolean all = com.dungeonmod.entity.boss.BossGate.allGathered(
            sw, gateCenter.x, gateCenter.y, gateCenter.z, 14.0);
        boolean closed = com.dungeonmod.entity.boss.BossGate.hasBars(sw, gateBlocks);
        if (!all && !closed) closeGate();
        else if (all && closed) openGate();
    }

    @Override
    protected void onWelcomeStarted(ServerPlayerEntity trigger) {
        setInvisible(false);
        setPosition(getX(), groundY + DROP_HEIGHT, getZ());
        fallStartY = getY();
        landed = false;
        MinotaurCutscene.startIntro(this);
    }

    @Override
    protected int welcomeDurationTicks() { return MinotaurCutscene.INTRO_DURATION; }

    @Override
    protected void tickWelcome() {
        animTimer++;
        getNavigation().stop();
        setVelocity(0, getVelocity().y, 0);
        fallDistance = 0;
        if (!landed) {
            int fallTime = animTimer - FALL_DELAY;
            if (fallTime <= 0) {
                setPosition(getX(), fallStartY, getZ());
            } else {
                int t = Math.min(fallTime, FALL_TICKS);
                double k = t / (double) FALL_TICKS;
                double eased = k * k;
                double y = MathHelper.lerp(eased, fallStartY, groundY);
                setPosition(getX(), y, getZ());
                if (fallTime >= FALL_TICKS) {
                    landed = true;
                    setPosition(getX(), groundY, getZ());
                    if (getWorld() instanceof ServerWorld sw) {
                        sw.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_GENERIC_EXPLODE,
                            SoundCategory.HOSTILE, 1.8f, 0.55f);
                        sw.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_IRON_GOLEM_ATTACK,
                            SoundCategory.HOSTILE, 2.0f, 0.5f);
                        sw.spawnParticles(ParticleTypes.CLOUD, getX(), getY() + 0.25, getZ(),
                            55, 3.4, 0.2, 3.4, 0.05);
                        sw.spawnParticles(ParticleTypes.POOF, getX(), getY() + 0.3, getZ(),
                            16, 2.2, 0.25, 2.2, 0.03);
                        sw.spawnParticles(ParticleTypes.CRIT, getX(), getY() + 1.2, getZ(),
                            24, 2.8, 0.8, 2.8, 0.18);
                    }
                }
            }
        } else {
            setPosition(getX(), groundY, getZ());
        }
        if (animTimer >= welcomeDurationTicks()) {
            setPosition(getX(), groundY, getZ());
            setPhase(BossPhase.COMBAT);
            animTimer = 0;
            setInvulnerable(false);
            nextAttackTime = age;
            var p = getWorld().getClosestPlayer(this, 24.0);
            combat.beginCombat(p);
        }
    }

    public boolean isEnraged() { return enraged; }

    public void setEnraged(boolean value) {
        if (enraged == value) return;
        enraged = value;
        if (bossBar != null) {
            bossBar.setStyle(enraged ? BossBar.Style.NOTCHED_6 : BossBar.Style.PROGRESS);
            bossBar.setColor(enraged ? BossBar.Color.RED : BossBar.Color.YELLOW);
        }
        if (enraged && !speedBoosted) {
            speedBoosted = true;
            var speed = getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
            if (speed != null) speed.setBaseValue(0.32);
        }
    }

    // ---------- Accès package-privé pour MinotaurCombat ----------

    int getAnimTimerInternal() { return animTimer; }
    void setAnimTimerInternal(int value) { animTimer = value; }
    long getNextAttackTimeInternal() { return nextAttackTime; }
    void setNextAttackTimeInternal(long value) { nextAttackTime = value; }
    int postAttackDelayInternal() { return postAttackCooldownTicks(); }

    float yawTowards(double tx, double tz) {
        return MathHelper.wrapDegrees((float) (Math.atan2(tz - getZ(), tx - getX()) * 180.0 / Math.PI) - 90.0f);
    }

    void setOrientation(float yaw) {
        setYaw(yaw); setBodyYaw(yaw); setHeadYaw(yaw);
        prevYaw = yaw; prevBodyYaw = yaw; prevHeadYaw = yaw;
    }

    void faceTowards(double tx, double tz, float maxStepDeg) {
        double dx = tx - getX(), dz = tz - getZ();
        if (dx * dx + dz * dz < 0.0001) return;
        float target = yawTowards(tx, tz);
        float current = getYaw();
        setOrientation(current + MathHelper.clamp(MathHelper.wrapDegrees(target - current), -maxStepDeg, maxStepDeg));
    }

    // ---------- Hooks BossEntity ----------

    @Override protected Text getBossBarName() { return Text.literal("§cMinotaure"); }
    @Override protected SoundEvent getWelcomeSound() { return SoundEvents.ENTITY_RAVAGER_ROAR; }
    @Override protected Text getWelcomeMessage() { return Text.empty(); }
    @Override protected BossAnimation getIdleAnimation() { return MinotaurAttack.IDLE; }
    @Override protected BossAnimation getWalkAnimation() { return MinotaurAttack.WALK; }
    @Override protected int postAttackCooldownTicks() {
        return enraged ? 14 + random.nextInt(16) : 28 + random.nextInt(28);
    }

    @Override
    protected RawAnimation phaseAnimation(int phase) {
        return switch (phase) {
            case BossPhase.WELCOME -> MinotaurAttack.WELCOME.toRaw();
            case BossPhase.DEAD -> MinotaurAttack.DEAD.toRaw();
            default -> null;
        };
    }

    @Override
    protected RawAnimation attackAnimation(int attackState) {
        MinotaurAttack atk = MinotaurAttack.fromCode(attackState);
        return atk == null ? null : atk.toRaw();
    }

    @Override
    protected void updateBossBar() {
        super.updateBossBar();
        if (bossBar != null && enraged) {
            bossBar.setColor(BossBar.Color.RED);
            bossBar.setStyle(BossBar.Style.NOTCHED_6);
        }
    }

    @Override
    protected void tickCombat() {
        if (!enraged && !deadPermanent && getHealth() <= getMaxHealth() * 0.5f && combat.canStartBellow()) {
            var p = getWorld().getClosestPlayer(this, 24.0);
            if (p != null) combat.startBellow(p);
        }
        combat.tick();
    }

    @Override
    protected void onFatalHit(DamageSource source) {
        combat.reset();
        getNavigation().stop();
        setVelocity(0, getVelocity().y, 0);
        MinotaurCutscene.startDeath(this);
    }

    @Override
    protected void tickDeath() {
        getNavigation().stop();
        setVelocity(0, getVelocity().y, 0);
        setInvulnerable(true);
        if (groundY > 0.0 && !getWorld().isClient) {
            setPosition(getX(), groundY, getZ());
        }
        // Filet après rechargement serveur : la cinématique statique est perdue,
        // on la relance pour que le coffre et l'ouverture de la grille arrivent.
        if (!getWorld().isClient && !MinotaurCutscene.isActiveFor(this)) {
            MinotaurCutscene.startDeath(this);
        }
    }

    @Override
    public boolean damage(ServerWorld world, DamageSource source, float amount) {
        boolean result = super.damage(world, source, amount);
        if (!deadPermanent && getPhase() != BossPhase.DEAD && source.getAttacker() instanceof LivingEntity le && le != this) {
            setTarget(le);
        }
        return result;
    }

    @Override
    public MinotaurAttack[] pickCombo(LivingEntity target, double distSq) {
        return new MinotaurAttack[]{MinotaurAttack.GORE, MinotaurAttack.CLEAVE};
    }

    @Override
    public void tickCombos() { }

    @Override
    public boolean isPushable() {
        return getPhase() != BossPhase.DEAD && !deadPermanent && super.isPushable();
    }

    @Override
    public void pushAwayFrom(net.minecraft.entity.Entity entity) {
        if (getPhase() != BossPhase.DEAD && !deadPermanent) super.pushAwayFrom(entity);
    }

    // ---------- IA ----------

    @Override
    protected void initGoals() {
        goalSelector.add(0, new AttackGoal());
        goalSelector.add(1, new ChaseGoal());
        goalSelector.add(2, new net.minecraft.entity.ai.goal.LookAroundGoal(this) {
            @Override public boolean canStart() { return getPhase() == BossPhase.COMBAT && super.canStart(); }
        });
        goalSelector.add(3, new net.minecraft.entity.ai.goal.LookAtEntityGoal(this, PlayerEntity.class, 14.0f) {
            @Override public boolean canStart() { return getPhase() == BossPhase.COMBAT && super.canStart(); }
        });
    }

    class ChaseGoal extends Goal {
        private LivingEntity target;
        private int repath;

        @Override
        public boolean canStart() {
            if (getPhase() != BossPhase.COMBAT || combat.isBusy()) return false;
            target = pickChaseTarget();
            return target != null;
        }

        @Override
        public boolean shouldContinue() {
            if (getPhase() != BossPhase.COMBAT || combat.isBusy()) return false;
            if (target == null || !target.isAlive() || target.isSpectator()) return false;
            return squaredDistanceTo(target) > 20.25 && squaredDistanceTo(target) <= 26.0 * 26.0;
        }

        @Override
        public void start() {
            repath = 0;
            if (target != null) setTarget(target);
        }

        @Override
        public void stop() {
            target = null;
            getNavigation().stop();
        }

        @Override
        public void tick() {
            if (target == null) return;
            faceTowards(target.getX(), target.getZ(), 10.0f);
            if (repath-- <= 0 || !getNavigation().isFollowingPath()) {
                repath = 8;
                getNavigation().startMovingTo(target, 1.05);
            }
        }

        private LivingEntity pickChaseTarget() {
            LivingEntity t = getTarget();
            if (t != null && t.isAlive() && !t.isSpectator() && squaredDistanceTo(t) <= 26.0 * 26.0) return t;
            var p = getWorld().getClosestPlayer(MinotaurEntity.this, 26.0);
            if (p != null && p.isAlive() && !p.isSpectator()) {
                setTarget(p);
                return p;
            }
            return null;
        }
    }

    class AttackGoal extends Goal {
        @Override
        public boolean canStart() {
            if (getPhase() != BossPhase.COMBAT) return false;
            if (!combat.canStartAttack()) return false;
            LivingEntity t = getTarget();
            if (t == null || !t.isAlive()) {
                t = getWorld().getClosestPlayer(MinotaurEntity.this, 20.0);
                if (t != null) setTarget(t);
            }
            return t != null && t.isAlive() && !t.isSpectator() && squaredDistanceTo(t) <= 484.0;
        }

        @Override
        public void start() {
            LivingEntity t = getTarget();
            if (t != null) combat.startAttack(t);
        }

        @Override public boolean shouldContinue() { return false; }
    }

    // ---------- NBT ----------

    @Override
    public void writeCustomDataToNbt(net.minecraft.nbt.NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putBoolean("enraged", enraged);
        nbt.putDouble("groundY", groundY);
        if (!roomBars.isEmpty()) {
            long[] packedBars = new long[roomBars.size()];
            for (int i = 0; i < roomBars.size(); i++) packedBars[i] = roomBars.get(i).asLong();
            nbt.putLongArray("roomBars", packedBars);
        }
        if (!gateBlocks.isEmpty()) {
            long[] packed = new long[gateBlocks.size()];
            for (int i = 0; i < gateBlocks.size(); i++) packed[i] = gateBlocks.get(i).asLong();
            nbt.putLongArray("gateBlocks", packed);
            nbt.putDouble("gateX", gateCenter.x);
            nbt.putDouble("gateY", gateCenter.y);
            nbt.putDouble("gateZ", gateCenter.z);
        }
    }

    @Override
    public void readCustomDataFromNbt(net.minecraft.nbt.NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("groundY")) groundY = nbt.getDouble("groundY");
        else groundY = getY();
        fallStartY = getY();
        gateBlocks.clear();
        roomBars.clear();
        if (nbt.contains("roomBars")) {
            for (long packed : nbt.getLongArray("roomBars")) roomBars.add(BlockPos.fromLong(packed));
        }
        if (nbt.contains("gateBlocks")) {
            for (long packed : nbt.getLongArray("gateBlocks")) gateBlocks.add(BlockPos.fromLong(packed));
            gateCenter = new Vec3d(nbt.getDouble("gateX"), nbt.getDouble("gateY"), nbt.getDouble("gateZ"));
        }
        boolean was = enraged;
        enraged = nbt.contains("enraged") && nbt.getBoolean("enraged");
        if (enraged && !was) {
            enraged = false;
            setEnraged(true);
        }
    }

    // ---------- GeckoLib ----------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        final int[] prevAttack = {0};
        final int[] prevPhase = {-1};
        registrar.add(new AnimationController<>(this, "main", 2, state -> {
            int phase = getPhase();
            int attack = getAttackState();

            if (phase == BossPhase.DEAD) {
                if (attack == MinotaurAttack.DECOMPOSE.code()) {
                    if (prevAttack[0] != attack) {
                        prevAttack[0] = attack; prevPhase[0] = BossPhase.DEAD;
                        return state.setAndContinue(RawAnimation.begin().thenPlayAndHold(MinotaurAttack.DECOMPOSE.getName()));
                    }
                    return PlayState.CONTINUE;
                }
                if (prevPhase[0] != BossPhase.DEAD) {
                    prevPhase[0] = BossPhase.DEAD; prevAttack[0] = 0;
                    return state.setAndContinue(RawAnimation.begin().thenPlayAndHold(MinotaurAttack.DEAD.getName()));
                }
                return PlayState.CONTINUE;
            }
            if (phase == BossPhase.IDLE && prevPhase[0] != BossPhase.IDLE) {
                prevPhase[0] = BossPhase.IDLE; prevAttack[0] = 0;
                return state.setAndContinue(MinotaurAttack.IDLE.toRaw());
            }
            if (phase == BossPhase.IDLE) return PlayState.CONTINUE;
            if (phase == BossPhase.WELCOME && prevPhase[0] != BossPhase.WELCOME) {
                prevPhase[0] = BossPhase.WELCOME; prevAttack[0] = 0;
                return state.setAndContinue(RawAnimation.begin().thenPlayAndHold(MinotaurAttack.WELCOME.getName()));
            }
            if (phase == BossPhase.WELCOME) return PlayState.CONTINUE;

            if (attack != 0 && attack != prevAttack[0]) {
                prevAttack[0] = attack; prevPhase[0] = BossPhase.COMBAT;
                MinotaurAttack atk = MinotaurAttack.fromCode(attack);
                return state.setAndContinue(atk == null ? MinotaurAttack.WALK.toRaw() : atk.toRaw());
            }
            if (attack == 0) {
                prevAttack[0] = 0; prevPhase[0] = BossPhase.COMBAT;
                boolean moving = this.getVelocity().horizontalLengthSquared() > 0.0001 || state.isMoving();
                if (moving) return state.setAndContinue(MinotaurAttack.WALK.toRaw());
                return state.setAndContinue(MinotaurAttack.IDLE.toRaw());
            }
            return PlayState.CONTINUE;
        }).setAnimationSpeed(1.0f));
    }

    public static void registerAttributes() {
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(TYPE,
            PathAwareEntity.createMobAttributes()
                .add(EntityAttributes.MAX_HEALTH, MAX_HEALTH)
                .add(EntityAttributes.ATTACK_DAMAGE, 7.0)
                .add(EntityAttributes.FOLLOW_RANGE, 24.0)
                .add(EntityAttributes.MOVEMENT_SPEED, 0.27)
                .add(EntityAttributes.KNOCKBACK_RESISTANCE, 0.65)
                .add(EntityAttributes.ARMOR, 4.0));
    }
}
