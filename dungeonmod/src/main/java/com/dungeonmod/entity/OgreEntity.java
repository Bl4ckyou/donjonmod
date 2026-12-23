package com.dungeonmod.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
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
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import com.dungeonmod.entity.boss.BossAnimation;
import com.dungeonmod.entity.boss.BossEntity;
import com.dungeonmod.entity.boss.BossPhase;
import com.dungeonmod.entity.boss.BossGate;
import com.dungeonmod.entity.boss.capability.BossBecomesNpc;
import com.dungeonmod.entity.boss.capability.BossHasCombos;
import com.dungeonmod.entity.boss.capability.BossHasDeathSequence;
import com.dungeonmod.entity.boss.capability.BossHasWeakPoint;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

public class OgreEntity extends BossEntity
    implements NpcShopProvider, GeoEntity,
               BossHasWeakPoint, BossHasCombos<CyclopsAttack>,
               BossHasDeathSequence, BossBecomesNpc {

    public static final EntityType<OgreEntity> TYPE = Registry.register(
        Registries.ENTITY_TYPE, Identifier.of("dungeonmod", "ogre"),
        EntityType.Builder.<OgreEntity>create(OgreEntity::new, net.minecraft.entity.SpawnGroup.MONSTER)
            .dimensions(2.2f, 4.0f).maxTrackingRange(10).trackingTickInterval(1)
            .build(RegistryKey.of(Registries.ENTITY_TYPE.getKey(), Identifier.of("dungeonmod", "ogre")))
    );

    private static final TrackedData<Integer> DEATH_ANIM =
        DataTracker.registerData(OgreEntity.class, TrackedDataHandlerRegistry.INTEGER);

    // ---------- État ----------
    public boolean throwTestMode = false;
    private final CyclopsCombat combat = new CyclopsCombat(this);
    private final java.util.List<BlockPos> gateBlocks = new java.util.ArrayList<>();
    private net.minecraft.util.math.Vec3d gateCenter = net.minecraft.util.math.Vec3d.ZERO;
    // Champs room conservés publics pour compat (DungeonPlacer, etc.)
    public int roomMinX, roomMaxX, roomMinZ, roomMaxZ;
    public float roomFacing = 0f;
    public int deathStage = 0;
    public int clothsGiven = 0;
    public boolean hasTalked = false;
    public int dialogueTicks = 0;
    private double deathFromX, deathFromZ;
    private float deathTurnFromYaw = 0f;

    private final java.util.Set<String> givenItems = new java.util.HashSet<>();
    public final java.util.Set<Integer> usedTradeIndices = new java.util.HashSet<>();
    private final java.util.Set<java.util.UUID> welcomedPlayers = new java.util.HashSet<>();
    public final CyclopsTradeManager tradeManager = new CyclopsTradeManager(this);

    public OgreEntity(EntityType<? extends PathAwareEntity> type, World world) {
        super(type, world);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(DEATH_ANIM, 0);
    }

    public int getDeathAnim() { return dataTracker.get(DEATH_ANIM); }
    public void setDeathAnim(int v) { dataTracker.set(DEATH_ANIM, v); }

    public void setGate(java.util.List<BlockPos> blocks, double cx, double cy, double cz) {
        gateBlocks.clear();
        if (blocks != null) gateBlocks.addAll(blocks);
        gateCenter = new net.minecraft.util.math.Vec3d(cx, cy, cz);
    }

    public boolean hasGate() { return !gateBlocks.isEmpty(); }
    public net.minecraft.util.math.Vec3d getGateCenter() { return gateCenter; }
    public java.util.List<BlockPos> getGateBlocks() { return gateBlocks; }

    public void closeGate() {
        if (!(getWorld() instanceof ServerWorld sw) || gateBlocks.isEmpty()) return;
        BossGate.placeBars(sw, gateBlocks);
        for (BlockPos pos : gateBlocks) {
            sw.spawnParticles(net.minecraft.particle.ParticleTypes.CLOUD,
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3, 0.35, 0.35, 0.35, 0.02);
            sw.spawnParticles(net.minecraft.particle.ParticleTypes.POOF,
                pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, 2, 0.3, 0.2, 0.3, 0.015);
        }
        sw.spawnParticles(net.minecraft.particle.ParticleTypes.LARGE_SMOKE,
            gateCenter.x, gateCenter.y, gateCenter.z, 20, 1.4, 1.0, 1.0, 0.03);
        sw.playSound(null, gateCenter.x, gateCenter.y, gateCenter.z,
            SoundEvents.BLOCK_IRON_DOOR_CLOSE, SoundCategory.HOSTILE, 1.6f, 0.65f);
    }

    public void openGateOnly() {
        if (!(getWorld() instanceof ServerWorld sw) || gateBlocks.isEmpty()) return;
        BossGate.removeBars(sw, gateBlocks);
        for (BlockPos pos : gateBlocks) {
            sw.spawnParticles(net.minecraft.particle.ParticleTypes.CLOUD,
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0.02);
        }
        sw.spawnParticles(net.minecraft.particle.ParticleTypes.LARGE_SMOKE,
            gateCenter.x, gateCenter.y, gateCenter.z, 18, 1.3, 1.0, 1.0, 0.03);
        sw.playSound(null, gateCenter.x, gateCenter.y, gateCenter.z,
            SoundEvents.BLOCK_IRON_DOOR_OPEN, SoundCategory.BLOCKS, 1.5f, 0.7f);
    }

    private void tickPartyGate() {
        if (gateBlocks.isEmpty() || !(getWorld() instanceof ServerWorld sw)) return;
        boolean all = BossGate.allGathered(sw, gateCenter.x, gateCenter.y, gateCenter.z, 11.0);
        boolean closed = BossGate.hasBars(sw, gateBlocks);
        if (!all && !closed) closeGate();
        else if (all && closed) openGateOnly();
    }

    @Override
    protected void tickIdle() {
        super.tickIdle();
        tickPartyGate();
    }

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient() || !(getWorld() instanceof ServerWorld sw)) return;
        if (deadPermanent || getPhase() != BossPhase.IDLE) return;
        if (!gateBlocks.isEmpty() && !BossGate.allGathered(
            sw, gateCenter.x, gateCenter.y, gateCenter.z, 11.0)) return;
        for (ServerPlayerEntity sp : sw.getPlayers()) {
            if (sp.isSpectator()) continue;
            boolean near = squaredDistanceTo(sp) <= 9.0 * 9.0
                || (room.isDefined() && room.contains(sp.getBlockX(), sp.getBlockZ()));
            if (!near) continue;
            setPhase(BossPhase.WELCOME);
            animTimer = 1;
            setInvulnerable(true);
            if (!hasPlayedWelcome) {
                hasPlayedWelcome = true;
                sp.playSoundToPlayer(SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.HOSTILE, 1.0f, 1.0f);
                com.dungeonmod.entity.boss.CyclopsCutscene.startIntro(this);
                closeGate();
            }
            break;
        }
    }

    // ---------- Accès package-privé pour CyclopsCombat ----------

    int getAnimTimer() { return animTimer; }
    void setAnimTimer(int value) { animTimer = value; }
    long getNextAttackTime() { return nextAttackTime; }
    void setNextAttackTime(long value) { nextAttackTime = value; }
    int postAttackDelay() { return postAttackCooldownTicks(); }

    void setOrientation(float yaw) {
        setYaw(yaw); setBodyYaw(yaw); setHeadYaw(yaw);
        prevYaw = yaw; prevBodyYaw = yaw; prevHeadYaw = yaw;
    }

    float yawTowards(double tx, double tz) {
        return MathHelper.wrapDegrees((float) (Math.atan2(tz - getZ(), tx - getX()) * 180.0 / Math.PI) - 90.0f);
    }

    /** Rotation progressive (corps + tête) vers un point, en degrés par tick max. */
    void faceTowards(double tx, double tz, float maxStepDeg) {
        double dx = tx - getX(), dz = tz - getZ();
        if (dx * dx + dz * dz < 0.0001) return;
        float targetYaw = yawTowards(tx, tz);
        float current = getYaw();
        float next = current + MathHelper.clamp(MathHelper.wrapDegrees(targetYaw - current), -maxStepDeg, maxStepDeg);
        setOrientation(next);
    }

    // ---------- Hooks BossEntity ----------

    @Override protected Text getBossBarName()         { return Text.literal("§eCyclope"); }
    @Override protected SoundEvent getWelcomeSound()   { return SoundEvents.ENTITY_WITHER_SPAWN; }
    @Override protected Text getWelcomeMessage()       { return Text.empty(); }
    @Override protected BossAnimation getIdleAnimation() { return CyclopsAttack.IDLE; }
    @Override protected BossAnimation getWalkAnimation() { return CyclopsAttack.WALK; }
    @Override protected int welcomeDurationTicks()       { return com.dungeonmod.entity.boss.CyclopsCutscene.INTRO_TICKS; }
    @Override protected int postAttackCooldownTicks()    { return 20 + random.nextInt(41); }

    @Override
    protected RawAnimation phaseAnimation(int phase) {
        return switch (phase) {
            case BossPhase.WELCOME -> CyclopsAttack.WELCOME.toRaw();
            case BossPhase.DEAD    -> CyclopsAttack.DEAD.toRaw();
            default -> null;
        };
    }

    @Override
    protected RawAnimation attackAnimation(int attackState) {
        CyclopsAttack atk = CyclopsAttack.fromCode(attackState);
        return atk == null ? null : atk.toRaw();
    }

    // ---------- Bossbar custom : style notched pendant l'œil caché ----------

    @Override
    protected void updateBossBar() {
        boolean playerVisible = false;
        for (var p : getWorld().getPlayers()) {
            if (p instanceof ServerPlayerEntity sp) {
                double dist = distanceTo(sp);
                if (!room.isDefined() && dist <= 12.0) {
                    int bx = (int) Math.floor(getX()), bz = (int) Math.floor(getZ());
                    setRoom(bx - 5, bx + 5, bz - 5, bz + 5, getYaw());
                }
                boolean inRoom = room.isDefined() && room.contains(sp.getBlockX(), sp.getBlockZ());
                if (inRoom && !deadPermanent && getPhase() < BossPhase.DEAD) {
                    if (getPhase() == BossPhase.IDLE) {
                        setPhase(BossPhase.WELCOME);
                        animTimer = 1;
                        setInvulnerable(true);
                        if (!hasPlayedWelcome) {
                            hasPlayedWelcome = true;
                            sp.playSoundToPlayer(SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.HOSTILE, 1.0f, 1.0f);
                            com.dungeonmod.entity.boss.CyclopsCutscene.startIntro(this);
                            closeGate();
                        }
                    }
                    if (dist <= 14.0) playerVisible = true;
                }
            }
        }
        if (bossBar == null) return;
        bossBar.setPercent(getHealth() / getMaxHealth());
        boolean invuln = getPhase() == BossPhase.WELCOME || getPhase() == BossPhase.DEAD || deadPermanent;
        bossBar.setColor(invuln ? BossBar.Color.WHITE : BossBar.Color.YELLOW);
        bossBar.setStyle(getAttackState() == 4 ? BossBar.Style.NOTCHED_6 : BossBar.Style.PROGRESS);
        bossBar.setVisible(playerVisible);
    }

    // ---------- Mort scénarisée (BossHasDeathSequence) ----------

    @Override
    public void tickDeathSequence() {
        double targetX = room.centerX();
        double targetZ = room.centerZ();
        float targetDoorYaw = room.facingYaw();
        animTimer++;

        if (deathStage == 0) {
            deathFromX = getX();
            deathFromZ = getZ();
            deathStage = 1;
            animTimer = 0;
            setDeathAnim(1);
            getNavigation().stop();
            setVelocity(0, getVelocity().y, 0);
        }
        if (deathStage == 1) {
            // Marche scriptée jusqu'au centre de la salle en WALK_TICKS ticks exactement.
            double t = Math.min(1.0, animTimer / (double) com.dungeonmod.entity.boss.CyclopsCutscene.WALK_TICKS);
            double eased = t * t * (3.0 - 2.0 * t);
            double nx = MathHelper.lerp(eased, deathFromX, targetX);
            double nz = MathHelper.lerp(eased, deathFromZ, targetZ);
            float moveYaw = yawTowards(targetX, targetZ);
            setOrientation(moveYaw);
            setPosition(nx, getY(), nz);
            setVelocity(0, 0, 0);
            if (t >= 1.0) {
                setPosition(targetX, getY(), targetZ);
                deathTurnFromYaw = moveYaw;
                deathStage = 2;
                setDeathAnim(2);
                animTimer = 0;
                if (getWorld() instanceof ServerWorld sw) {
                    // Petit impact sourd + poussière quand le Cyclope s'assoit au centre.
                    sw.playSound(null, targetX, getY(), targetZ, SoundEvents.BLOCK_ANVIL_LAND,
                        SoundCategory.HOSTILE, 0.7f, 0.45f);
                    sw.spawnParticles(ParticleTypes.CLOUD, targetX, getY() + 0.3, targetZ,
                        14, 1.2, 0.15, 1.2, 0.03);
                }
            }
        }
        if (deathStage == 2) {
            // Assis au centre, puis tourne la tête vers la porte.
            setPosition(targetX, getY(), targetZ);
            setVelocity(0, 0, 0);
            float turn = Math.min(1.0f, animTimer / 24.0f);
            float eased = turn * turn * (3.0f - 2.0f * turn);
            float yaw = MathHelper.wrapDegrees(
                deathTurnFromYaw + MathHelper.wrapDegrees(targetDoorYaw - deathTurnFromYaw) * eased);
            setOrientation(yaw);
            if (animTimer >= com.dungeonmod.entity.boss.CyclopsCutscene.SIT_TICKS) {
                setOrientation(targetDoorYaw);
                deathStage = 3;
                setDeathAnim(3);
                deadPermanent = true;
            }
        }
        if (deathStage == 3) {
            setPosition(targetX, getY(), targetZ);
            setVelocity(0, 0, 0);
            setOrientation(targetDoorYaw);
            setInvulnerable(true);
            setHealth(0.01f);
        }
    }

    @Override
    public boolean isPushable() {
        return getPhase() != BossPhase.DEAD && !deadPermanent && super.isPushable();
    }

    @Override
    public void pushAwayFrom(net.minecraft.entity.Entity entity) {
        if (getPhase() != BossPhase.DEAD && !deadPermanent) super.pushAwayFrom(entity);
    }

    @Override
    public boolean isDeathSequenceDone() { return deathStage == 3 && deadPermanent; }

    @Override
    protected void tickDeath() {
        // Décrément du cooldown de dialogue (était un bug : dialogueTicks n'était
        // jamais décrémenté, d'où l'impression de "cooldown infini" sur le PNJ).
        if (dialogueTicks > 0) dialogueTicks--;

        if (deathStage < 3) {
            tickDeathSequence();
        } else {
            getNavigation().stop();
            setVelocity(0, getVelocity().y, 0);
            setInvulnerable(true); setHealth(0.01f);
            if (!gateBlocks.isEmpty() && getWorld() instanceof ServerWorld sw && BossGate.hasBars(sw, gateBlocks)) {
                openGateOnly();
            }
        }
    }

    // ---------- Combat ----------

    @Override
    protected void tickCombat() {
        LivingEntity t = getTarget();
        if (t == null || !t.isAlive() || t.isSpectator()) {
            var p = getWorld().getClosestPlayer(this, 20.0);
            if (p != null && p.isAlive() && !p.isSpectator()) setTarget(p);
        }
        combat.tick();
    }

    // ---------- BossHasCombos ----------

    @Override
    public CyclopsAttack[] pickCombo(LivingEntity target, double distSq) {
        return combat.pickCombo(target, distSq);
    }

    /** Implémentation non utilisée : la combo est gérée dans tickCombat via CyclopsCombat. */
    @Override
    public void tickCombos() { /* géré par tickCombat */ }

    // ---------- BossHasWeakPoint (œil) ----------

    public void onEyeHit(boolean boosted) {
        combat.onEyeHit(boosted);
    }

    @Override
    public boolean onWeakPointHit(PlayerEntity attacker) {
        onEyeHit(true);
        return getAttackState() == 4;
    }

    // ---------- BossBecomesNpc (post-mortem dialogue/shop) ----------

    @Override
    public void startDialogue(PlayerEntity player) {
        tradeManager.startDialogue(player);
    }

    @Override
    public ActionResult openTradeShop(PlayerEntity player) {
        return tradeManager.openTradeShop(player);
    }

    // ---------- Hooks de dégâts ----------

    @Override
    protected float damageMultiplier(DamageSource source, float amount) {
        return combat.consumeDamageMultiplier();
    }

    @Override
    protected float damageReduction(DamageSource source, float amount) {
        if (getAttackState() == 4) return 0.5f;
        return 1.0f;
    }

    @Override
    protected void onFatalHit(DamageSource source) {
        // Démarre la séquence de mort scénarisée.
        this.deathStage = 0;
        this.animTimer = 0;
        this.setDeathAnim(1);
        this.combat.reset();
        if (getWorld() instanceof ServerWorld sw) {
            sw.playSound(null, getX(), getY(), getZ(),
                SoundEvent.of(Identifier.of("dungeonmod", "entity.cyclops.growl1")),
                SoundCategory.HOSTILE, 1.2f, 0.65f);
        }
        com.dungeonmod.entity.boss.CyclopsCutscene.start(this);
        // Vider les mains (le bloc de pierre du lancer ne doit pas rester
        // affiché pendant l'anim de mort).
        setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
        setStackInHand(Hand.OFF_HAND, ItemStack.EMPTY);
    }

    /**
     * Cooldown anti-spam pour le clic-to-talk. Le compteur est décrémenté
     * dans {@code tickDeath()} (voir la branche {@code dialogueTicks > 0}).
     * Aligné sur {@code BaseNpcEntity.dialogueCooldown}.
     */
    @Override
    protected int getPostMortemCooldown() { return dialogueTicks; }

    /**
     * Clic gauche sur le boss mort = dialogue (comme BaseNpcEntity).
     * Appelé par {@code BossEntity.damage()} qui a déjà vérifié le cooldown
     * anti-spam via {@code isPostMortemOnCooldown()}.
     */
    @Override
    public void onPostMortemHit(PlayerEntity attacker) {
        startDialogue(attacker);
    }

    // ---------- AI Goals ----------

    @Override
    protected void initGoals() {
        goalSelector.add(0, new AttackGoal());
        goalSelector.add(1, new ChaseGoal());
        goalSelector.add(2, new net.minecraft.entity.ai.goal.LookAroundGoal(this) {
            @Override public boolean canStart() { return getPhase() == BossPhase.COMBAT && super.canStart(); }
        });
        goalSelector.add(3, new net.minecraft.entity.ai.goal.LookAtEntityGoal(this, PlayerEntity.class, 12.0f) {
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
            return target != null && squaredDistanceTo(target) > 20.25;
        }

        @Override
        public boolean shouldContinue() {
            if (getPhase() != BossPhase.COMBAT || combat.isBusy()) return false;
            if (target == null || !target.isAlive() || target.isSpectator()) return false;
            return squaredDistanceTo(target) > 20.25 && squaredDistanceTo(target) <= 20.0 * 20.0;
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
            if (t != null && t.isAlive() && !t.isSpectator() && squaredDistanceTo(t) <= 20.0 * 20.0) return t;
            var p = getWorld().getClosestPlayer(OgreEntity.this, 20.0);
            if (p != null && p.isAlive() && !p.isSpectator()) {
                setTarget(p);
                return p;
            }
            return null;
        }
    }

    @Override
    public ActionResult interactMob(PlayerEntity player, Hand hand) {
        // Clic droit : on ne fait rien de spécial. Le dialogue passe par damage() (clic gauche).
        return ActionResult.PASS;
    }

    // ---------- API publique (compat BoutTissuItem, TradeManager, etc.) ----------

    public void processBuyRequest(ServerPlayerEntity player, int originalIndex) {
        tradeManager.processBuyRequest(player, originalIndex);
    }
    public void sendSubtitles(PlayerEntity player, java.util.List<String> lines) {
        tradeManager.sendSubtitles(player, lines, true);
    }
    public void openShop(ServerPlayerEntity player) { openTradeShop(player); }
    public void processBuy(ServerPlayerEntity player, int tradeIndex, int quantity) {
        for (int i = 0; i < quantity; i++) processBuyRequest(player, tradeIndex);
    }

    public boolean hasItemGiven(String id) { return givenItems.contains(id); }
    public void markItemGiven(String id) { givenItems.add(id); }

    public String getRandomUngivenReward() {
        String[] allRewards = {"os", "pomme_rouge", "bottes_sept_lieues", "ongle_cyclope"};
        java.util.List<String> available = new java.util.ArrayList<>();
        for (String r : allRewards) { if (!givenItems.contains(r)) available.add(r); }
        if (available.isEmpty()) return null;
        return available.get(random.nextInt(available.size()));
    }

    public ItemStack createReward(String id) {
        var custom = com.dungeonmod.ModItems.get(id);
        if (custom != null) return custom.createStack();
        var key = Identifier.of("dungeonmod", id);
        var item = Registries.ITEM.get(key);
        if (item == net.minecraft.item.Items.AIR) return ItemStack.EMPTY;
        return new ItemStack(item);
    }

    // ---------- GeckoLib controller (override : walk plus stable) ----------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        final int[] prevAttack = {0};
        final int[] prevPhase = {-1};
        final int[] prevDeathAnim = {-1};
        registrar.add(new AnimationController<>(this, "main", 2, state -> {
            int phase = getPhase();
            int attack = getAttackState();

            if (phase == BossPhase.DEAD) {
                int da = getDeathAnim();
                if (da <= 1) {
                    if (prevPhase[0] != BossPhase.DEAD || prevDeathAnim[0] != 1) {
                        prevPhase[0] = BossPhase.DEAD; prevAttack[0] = 0; prevDeathAnim[0] = 1;
                        return state.setAndContinue(CyclopsAttack.WALK.toRaw());
                    }
                    return PlayState.CONTINUE;
                }
                if (prevPhase[0] != BossPhase.DEAD || prevDeathAnim[0] != 2) {
                    prevPhase[0] = BossPhase.DEAD; prevAttack[0] = 0; prevDeathAnim[0] = 2;
                    return state.setAndContinue(RawAnimation.begin().thenPlayAndHold(CyclopsAttack.DEAD.getName()));
                }
                return PlayState.CONTINUE;
            }
            prevDeathAnim[0] = -1;
            if (phase == BossPhase.IDLE) {
                if (prevPhase[0] != BossPhase.IDLE) {
                    prevPhase[0] = BossPhase.IDLE; prevAttack[0] = 0;
                    return state.setAndContinue(CyclopsAttack.IDLE.toRaw());
                }
                return PlayState.CONTINUE;
            }
            if (phase == BossPhase.WELCOME) {
                if (prevPhase[0] != BossPhase.WELCOME) {
                    prevPhase[0] = BossPhase.WELCOME; prevAttack[0] = 0;
                    return state.setAndContinue(RawAnimation.begin().thenPlayAndHold(CyclopsAttack.WELCOME.getName()));
                }
                return PlayState.CONTINUE;
            }

            // COMBAT
            if (attack != 0 && attack != prevAttack[0]) {
                prevAttack[0] = attack; prevPhase[0] = BossPhase.COMBAT;
                CyclopsAttack atk = CyclopsAttack.fromCode(attack);
                return state.setAndContinue(atk == null ? CyclopsAttack.IDLE.toRaw() : atk.toRaw());
            }
            if (attack == 0) {
                prevAttack[0] = 0; prevPhase[0] = BossPhase.COMBAT;
                boolean moving = this.getVelocity().horizontalLengthSquared() > 0.0001 || state.isMoving();
                return state.setAndContinue(moving ? CyclopsAttack.WALK.toRaw() : CyclopsAttack.IDLE.toRaw());
            }
            return PlayState.CONTINUE;
        }).setAnimationSpeed(1.0f));
    }

    // ---------- NBT : étend la version de la base ----------

    @Override
    public void writeCustomDataToNbt(net.minecraft.nbt.NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putBoolean("throwTestMode", throwTestMode);
        nbt.putInt("deathStage", deathStage);
        if (!gateBlocks.isEmpty()) {
            long[] packedGate = new long[gateBlocks.size()];
            for (int i = 0; i < gateBlocks.size(); i++) packedGate[i] = gateBlocks.get(i).asLong();
            nbt.putLongArray("gateBlocks", packedGate);
            nbt.putDouble("gateX", gateCenter.x);
            nbt.putDouble("gateY", gateCenter.y);
            nbt.putDouble("gateZ", gateCenter.z);
        }
        nbt.putInt("clothsGiven", clothsGiven);
        nbt.putBoolean("hasTalked", hasTalked);
        var givenList = new net.minecraft.nbt.NbtList();
        for (String id : givenItems) { givenList.add(net.minecraft.nbt.NbtString.of(id)); }
        nbt.put("givenItems", givenList);
        var usedList = new net.minecraft.nbt.NbtList();
        for (int idx : usedTradeIndices) { usedList.add(net.minecraft.nbt.NbtInt.of(idx)); }
        nbt.put("usedTradeIndices", usedList);
    }

    @Override
    public void readCustomDataFromNbt(net.minecraft.nbt.NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("throwTestMode")) throwTestMode = nbt.getBoolean("throwTestMode");
        if (nbt.contains("deathStage")) deathStage = nbt.getInt("deathStage");
        else if (nbt.contains("returnStage")) deathStage = nbt.getInt("returnStage"); // compatibilité
        gateBlocks.clear();
        if (nbt.contains("gateBlocks")) {
            for (long packed : nbt.getLongArray("gateBlocks")) gateBlocks.add(BlockPos.fromLong(packed));
            gateCenter = new net.minecraft.util.math.Vec3d(nbt.getDouble("gateX"), nbt.getDouble("gateY"), nbt.getDouble("gateZ"));
        }
        if (nbt.contains("clothsGiven")) clothsGiven = nbt.getInt("clothsGiven");
        if (nbt.contains("hasTalked")) hasTalked = nbt.getBoolean("hasTalked");
        if (nbt.contains("givenItems")) {
            givenItems.clear();
            for (var t : nbt.getList("givenItems", net.minecraft.nbt.NbtElement.STRING_TYPE)) givenItems.add(t.asString());
        }
        if (nbt.contains("usedTradeIndices")) {
            usedTradeIndices.clear();
            for (var t : nbt.getList("usedTradeIndices", net.minecraft.nbt.NbtElement.INT_TYPE)) usedTradeIndices.add(((net.minecraft.nbt.NbtInt)t).intValue());
        }
        if (room != null) {
            roomMinX = room.minX(); roomMaxX = room.maxX();
            roomMinZ = room.minZ(); roomMaxZ = room.maxZ();
            roomFacing = room.facingYaw();
        }
        if (deathStage == 1) {
            deathFromX = getX();
            deathFromZ = getZ();
        }
        if (getPhase() == BossPhase.DEAD) {
            setDeathAnim(deathStage >= 2 ? 2 : 1);
        }
    }

    // ---------- Synchro room (public pour DungeonPlacer / spawn helpers) ----------

    public void setRoom(int minX, int maxX, int minZ, int maxZ, float facing) {
        this.roomMinX = minX; this.roomMaxX = maxX;
        this.roomMinZ = minZ; this.roomMaxZ = maxZ;
        this.roomFacing = facing;
        this.room = new com.dungeonmod.entity.boss.BossRoom(minX, maxX, minZ, maxZ, facing);
    }

    // ---------- AttackGoal : utilise pickCombo de BossHasCombos ----------

    class AttackGoal extends Goal {
        @Override
        public boolean canStart() {
            if (getPhase() != BossPhase.COMBAT) return false;
            if (!combat.canStartAttack()) return false;
            LivingEntity t = OgreEntity.this.getTarget();
            if (t == null || !t.isAlive()) {
                t = getWorld().getClosestPlayer(OgreEntity.this, 16.0);
                if (t != null) setTarget(t);
            }
            return t != null && t.isAlive() && !t.isSpectator() && squaredDistanceTo(t) <= 256.0;
        }

        @Override
        public void start() {
            LivingEntity t = getTarget();
            if (t != null) combat.startAttack(t);
        }

        @Override public boolean shouldContinue() { return false; }
    }

    public static void registerAttributes() {
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(TYPE,
            PathAwareEntity.createMobAttributes()
                .add(EntityAttributes.MAX_HEALTH, 400.0)  // 200 coeurs
                .add(EntityAttributes.ATTACK_DAMAGE, 4.0)
                .add(EntityAttributes.FOLLOW_RANGE, 20.0)
                .add(EntityAttributes.MOVEMENT_SPEED, 0.25));
    }
}
