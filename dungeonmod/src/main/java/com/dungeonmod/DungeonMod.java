package com.dungeonmod;

import com.dungeonmod.worldgen.DungeonPlacer;
import static com.dungeonmod.gameplay.ItemChecks.*;
import static com.dungeonmod.gameplay.ArmorEffects.*;
import static com.dungeonmod.gameplay.HeavyArmorEffects.*;
import static com.dungeonmod.gameplay.CombatTimers.*;
import com.dungeonmod.item.FlecheComboData;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

public class DungeonMod implements ModInitializer {
    public static final String MOD_ID = "dungeonmod";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static final List<DungeonData> dungeons = new ArrayList<>();
    public static BlockPos lastDepartPos = null;

    public static final String FLASK_NAME = "§aFiole";
    public static final String FLASK_BLESSED_NAME = "§9Fiole d'eau bénite";

    public static final Map<UUID, List<ItemStack>> sacBackup = new HashMap<>();
    public static final Map<java.util.UUID, java.util.UUID> npcShopCache = new java.util.HashMap<>();

    public static final Set<UUID> customZombies = new HashSet<>();
    public static final Map<UUID, Identifier> zombieTextures = new HashMap<>();
    public static final Map<UUID, BlockPos> zombieSpawns = new HashMap<>();
    /** Nombre de buffs d'ancre cumules (+30% attaque/sante des gobelins par ancre). */
    public static int goblinBuffStacks = 0;
    /** Kills globaux de gobelins depuis la derniere ancre (5 requis pour le buff). */
    public static int goblinKillCount = 0;
    /** Positions des gobelins morts a respawn (true = lanceur). */
    public static final Map<BlockPos, Boolean> deadGoblins = new HashMap<>();
    /** Types d'entites sans invulnerabilite post-hit (ajout facile de nouveaux mobs). */
    public static final Set<net.minecraft.entity.EntityType<?>> NO_INVULNERABILITY_TYPES = new HashSet<>();

    /** True si l'entite n'a pas d'invulnerabilite post-hit (gobelins DJ + types listes). */
    public static boolean hasNoHitInvulnerability(net.minecraft.entity.Entity entity) {
        if (entity == null) return false;
        if (entity instanceof net.minecraft.entity.mob.ZombieEntity && customZombies.contains(entity.getUuid())) {
            return true;
        }
        return NO_INVULNERABILITY_TYPES.contains(entity.getType());
    }
    public static final Identifier TEXTURE_GOBELIN_1 = Identifier.of("dungeonmod", "textures/entity/goblin_1.png");
    public static final Identifier TEXTURE_GOBELIN_2 = Identifier.of("dungeonmod", "textures/entity/goblin_2.png");

    @Override
    public void onInitialize() {
        // Blocs/BlockEntity des coffres de récompense (avant gel des registries).
        com.dungeonmod.block.RewardChests.init();
        // Force l'initialisation des classes qui enregistrent des EntityType/Items en static :
        // sinon leur <clinit> s'exécute au premier usage (pendant un tick) alors que les
        // registries sont déjà gelés -> "This registry can't create intrusive holders".
        Object[] deferredRegistryHolders = {
            com.dungeonmod.entity.BoomerangEntity.BOOMERANG_TYPE,
            com.dungeonmod.entity.StoneEntity.STONE_TYPE,
            com.dungeonmod.entity.StoneEntity.CYCLOPS_STONE_TYPE,
            com.dungeonmod.entity.StoneEntity.STONE_ITEM,
            com.dungeonmod.entity.StoneEntity.CYCLOPS_STONE_ITEM,
            com.dungeonmod.entity.GoblinEntity.TYPE,
            com.dungeonmod.entity.GoblinMinibossEntity.TYPE,
            com.dungeonmod.entity.GoblinKingEntity.TYPE,
            com.dungeonmod.entity.StoneThrowerGoblinEntity.THROWER_TYPE,
            com.dungeonmod.entity.DungeonSkeletonEntity.TYPE,
            com.dungeonmod.entity.DungeonSkeletonEntity.MINI_TYPE,
            com.dungeonmod.entity.DungeonSkeletonEntity.LIEUTENANT_TYPE,
            com.dungeonmod.entity.DungeonSkeletonEntity.SPEARMAN_TYPE,
            com.dungeonmod.entity.DungeonSkeletonEntity.ARCHER_TYPE,
            com.dungeonmod.entity.DungeonSkeletonEntity.GENERAL_TYPE,
            com.dungeonmod.entity.TerrifieurEntity.TYPE,
            com.dungeonmod.entity.AraigneeEntity.TYPE,
            com.dungeonmod.entity.AraigneeMiniEntity.TYPE,
        };

        ModItems.addToCreativeTabs();
        com.dungeonmod.screen.ModScreenHandlers.register();
        FabricDefaultAttributeRegistry.register(com.dungeonmod.entity.GoblinEntity.TYPE,
            net.minecraft.entity.mob.ZombieEntity.createZombieAttributes()
                .add(net.minecraft.entity.attribute.EntityAttributes.MAX_HEALTH, com.dungeonmod.entity.GoblinEntity.BASE_MAX_HEALTH)
                .add(net.minecraft.entity.attribute.EntityAttributes.FOLLOW_RANGE, com.dungeonmod.gameplay.StealthEffects.BASE_IDLE_RANGE)
                .add(net.minecraft.entity.attribute.EntityAttributes.ATTACK_DAMAGE, com.dungeonmod.entity.GoblinEntity.BASE_ATTACK_DAMAGE));
        FabricDefaultAttributeRegistry.register(com.dungeonmod.entity.StoneThrowerGoblinEntity.THROWER_TYPE,
            net.minecraft.entity.mob.ZombieEntity.createZombieAttributes()
                .add(net.minecraft.entity.attribute.EntityAttributes.MAX_HEALTH, com.dungeonmod.entity.StoneThrowerGoblinEntity.BASE_MAX_HEALTH)
                .add(net.minecraft.entity.attribute.EntityAttributes.FOLLOW_RANGE, 6.0)
                .add(net.minecraft.entity.attribute.EntityAttributes.ATTACK_DAMAGE, com.dungeonmod.entity.StoneThrowerGoblinEntity.BASE_ATTACK_DAMAGE));
        FabricDefaultAttributeRegistry.register(com.dungeonmod.entity.BarmanEntity.TYPE,
            net.minecraft.entity.mob.ZombieEntity.createZombieAttributes()
                .add(net.minecraft.entity.attribute.EntityAttributes.MAX_HEALTH, Float.MAX_VALUE)
                .add(net.minecraft.entity.attribute.EntityAttributes.MOVEMENT_SPEED, 0.0));
        FabricDefaultAttributeRegistry.register(com.dungeonmod.entity.GaspardEntity.TYPE,
            net.minecraft.entity.mob.ZombieEntity.createZombieAttributes()
                .add(net.minecraft.entity.attribute.EntityAttributes.MAX_HEALTH, Float.MAX_VALUE)
                .add(net.minecraft.entity.attribute.EntityAttributes.MOVEMENT_SPEED, 0.0));
        FabricDefaultAttributeRegistry.register(com.dungeonmod.entity.EliasEntity.TYPE,
            net.minecraft.entity.mob.ZombieEntity.createZombieAttributes()
                .add(net.minecraft.entity.attribute.EntityAttributes.MAX_HEALTH, Float.MAX_VALUE)
                .add(net.minecraft.entity.attribute.EntityAttributes.MOVEMENT_SPEED, 0.0));
        com.dungeonmod.entity.OgreEntity.registerAttributes();
        com.dungeonmod.entity.GoblinMinibossEntity.registerAttributes();
        com.dungeonmod.entity.GoblinKingEntity.registerAttributes();
        com.dungeonmod.entity.MinotaurEntity.registerAttributes();
        com.dungeonmod.entity.DungeonSkeletonEntity.registerAttributes();
        com.dungeonmod.entity.TerrifieurEntity.registerAttributes();
        com.dungeonmod.entity.AraigneeEntity.registerAttributes();
        com.dungeonmod.entity.AraigneeMiniEntity.registerAttributes();
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(
            com.dungeonmod.network.SubtitlePayload.ID, com.dungeonmod.network.SubtitlePayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(
            com.dungeonmod.network.TradesPayload.ID, com.dungeonmod.network.TradesPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(
            com.dungeonmod.network.BossCutscenePayload.ID, com.dungeonmod.network.BossCutscenePayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playC2S().register(
            com.dungeonmod.network.OpenShopPayload.ID, com.dungeonmod.network.OpenShopPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playC2S().register(
            com.dungeonmod.network.BuyPayload.ID, com.dungeonmod.network.BuyPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playC2S().register(
            com.dungeonmod.network.SellPayload.ID, com.dungeonmod.network.SellPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playC2S().register(
            com.dungeonmod.network.JumpStatePayload.ID, com.dungeonmod.network.JumpStatePayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(
            com.dungeonmod.network.BeerStrengthPayload.ID, com.dungeonmod.network.BeerStrengthPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playC2S().register(
            com.dungeonmod.network.SabreSwingPayload.ID, com.dungeonmod.network.SabreSwingPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playC2S().register(
            com.dungeonmod.network.WandCastPayload.ID, com.dungeonmod.network.WandCastPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playC2S().register(
            com.dungeonmod.network.DoubleJumpPayload.ID, com.dungeonmod.network.DoubleJumpPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(
            com.dungeonmod.network.SabreSlashPayload.ID, com.dungeonmod.network.SabreSlashPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(
            com.dungeonmod.network.EpeeCooldownPayload.ID, com.dungeonmod.network.EpeeCooldownPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(
            com.dungeonmod.network.CombatStatePayload.ID, com.dungeonmod.network.CombatStatePayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(
            com.dungeonmod.network.DisarmPayload.ID, com.dungeonmod.network.DisarmPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(
            com.dungeonmod.network.DungeonZonePayload.ID, com.dungeonmod.network.DungeonZonePayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(
            com.dungeonmod.network.DungeonMapPayload.ID, com.dungeonmod.network.DungeonMapPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playC2S().register(
            com.dungeonmod.network.MapTeleportPayload.ID, com.dungeonmod.network.MapTeleportPayload.CODEC);

        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
            com.dungeonmod.network.JumpStatePayload.ID, (payload, context) -> {
                // Mémorise si le joueur maintient la touche espace (cape du voyageur)
                com.dungeonmod.gameplay.PlayerModState.of(context.player()).capeJumpHeld = payload.jumping();
            });

        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
            com.dungeonmod.network.WandCastPayload.ID, (payload, context) -> {
                context.server().execute(() -> com.dungeonmod.item.BaguetteData
                    .tryWandAttackServer(context.player()));
            });
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
            com.dungeonmod.network.DoubleJumpPayload.ID, (payload, context) -> {
                context.server().execute(() -> com.dungeonmod.gameplay.DoubleJumpHandler.tryJump(context.player()));
            });

        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
            com.dungeonmod.network.SabreSwingPayload.ID, (payload, context) -> {
                context.server().execute(() -> {
                    var player = context.player();
                    if (!com.dungeonmod.util.CustomItemName.is(player.getMainHandStack(), "sabre")) return;
                    if (player.getAttackCooldownProgress(0.5f) < 1.0f) return;
                    com.dungeonmod.item.SabreComboData.addCombo(player);
                    player.resetLastAttackedTicks();
                });
            });

        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register(
            (handler, server) -> {
                com.dungeonmod.gameplay.ArmorEffects.clearPlayerLights(handler.player);
                clearPlayerState(handler.player.getUuid());
            });

        ServerLifecycleEvents.SERVER_STOPPED.register(server -> resetSessionState());

        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
            com.dungeonmod.network.MapTeleportPayload.ID, (payload, context) -> {
                context.server().execute(() -> {
                    var player = context.player();
                    boolean hasMap = com.dungeonmod.util.CustomItemName.is(player.getMainHandStack(), "carte_du_donjon")
                        || com.dungeonmod.util.CustomItemName.is(player.getOffHandStack(), "carte_du_donjon");
                    if (!hasMap) return;
                    com.dungeonmod.gameplay.DungeonMapService.teleportToWell(player, payload.wellId());
                });
            });

        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
            com.dungeonmod.network.OpenShopPayload.ID, (payload, context) -> {
                context.server().execute(() -> {
                    var player = context.player();
                    var shop = shopProvider(player);
                    if (shop != null) shop.openShop(player);
                });
            });

        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
            com.dungeonmod.network.BuyPayload.ID, (payload, context) -> {
                context.server().execute(() -> {
                    var player = context.player();
                    if (shopHandler(player, payload.syncId()) == null) return;
                    if (payload.quantity() < 1 || payload.quantity() > 8) return;
                    var shop = shopProvider(player);
                    if (shop != null) shop.processBuy(player, payload.tradeIndex(), payload.quantity());
                });
            });

        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
            com.dungeonmod.network.SellPayload.ID, (payload, context) -> {
                context.server().execute(() -> {
                    var player = context.player();
                    var handler = shopHandler(player, payload.syncId());
                    if (handler == null) return;
                    int tradeIndex = payload.tradeIndex();
                    if (tradeIndex >= 0) {
                        var shop = shopProvider(player);
                        if (shop != null) shop.processSell(player, tradeIndex);
                    } else if (tradeIndex == -2) {
                        // Annulation d'une offre sur mesure : rendre l'item au joueur
                        // côté serveur (avant, seul le client le rendait -> perte).
                        ItemStack deposit = handler.getSlot(0).getStack();
                        if (!deposit.isEmpty()) {
                            handler.getSlot(0).setStack(ItemStack.EMPTY);
                            if (!player.getInventory().insertStack(deposit)) {
                                player.dropItem(deposit, false);
                            }
                        }
                    } else if (tradeIndex == -1) {
                        // Recompense calculee serveur uniquement : le seul troc "sur mesure"
                        // est celui de Gaspard (depot de biere -> conseil).
                        var deposit = handler.getSlot(0).getStack();
                        if (deposit.isEmpty()) return;
                        if (shopProvider(player) instanceof com.dungeonmod.entity.GaspardEntity gaspard) {
                            // Ne jamais détruire un item non accepté (protection serveur).
                            if (!com.dungeonmod.shop.SellTradeRegistry.isItemAccepted("gaspard", deposit)) return;
                            handler.getSlot(0).setStack(ItemStack.EMPTY);
                            gaspard.handleConseilTrade(player, deposit, -1);
                        }
                    }
                });
            });

        com.dungeonmod.entity.NpcRegistry.init();

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            com.dungeonmod.shop.SellTradeRegistry.init();
            DungeonPlacer.loadFromDisk(server);
            Identifier savedWorldKey = DungeonPlacer.getLastWorldKey();
            if (DungeonPlacer.hasGeneratedDungeon() && savedWorldKey != null) {
                ServerWorld world;
                if (com.dungeonmod.worldgen.DungeonWorldManager.DUNGEON_WORLD_ID.equals(savedWorldKey)) {
                    world = com.dungeonmod.worldgen.DungeonWorldManager.reopenDungeonWorld(server, DungeonPlacer.getLastSeed());
                } else {
                    world = server.getWorld(net.minecraft.registry.RegistryKey.of(
                        net.minecraft.registry.RegistryKeys.WORLD, savedWorldKey));
                }
                if (world != null) {
                    addDungeon("LastGen",
                        new BlockPos(DungeonPlacer.getLastOriginX(), DungeonPlacer.getLastOriginY(), DungeonPlacer.getLastOriginZ()),
                        10, 10,
                        savedWorldKey, 0, null);
                }
            }
        });

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            if (DungeonPlacer.hasGeneratedDungeon()) {
                DungeonPlacer.saveToDisk(server);
            }
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            DungeonCommand.register(dispatcher);
        });

        // Nettoyage de l'armure lourde à la mort réelle, et respawn sur l'ancre
        ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {
                if (!alive) {
                UUID u = newPlayer.getUuid();
                var oldState = com.dungeonmod.gameplay.PlayerModState.of(oldPlayer);
                var newState = com.dungeonmod.gameplay.PlayerModState.of(newPlayer);
                // Conserver les PV max mémorisés par la Tétralame à travers la mort/respawn
                // (sinon la base restait bloquée à 1 cœur pour toujours).
                newState.tetralameSavedHealth = oldState.tetralameSavedHealth;
                com.dungeonmod.gameplay.ArmorEffects.clearPlayerLights(oldPlayer);
                com.dungeonmod.gameplay.CombatStateTracker.resetFor(newPlayer);
                ServerWorld oldWorld = oldPlayer.getServerWorld();
                boolean diedInDungeon = oldWorld != null
                    && com.dungeonmod.worldgen.DungeonWorldManager.isDungeonWorld(oldWorld);
                if (diedInDungeon) {
                    // Règle multi : la run continue tant qu'au moins un coéquipier est
                    // encore vivant dans le donjon. En solo, le joueur est forcément
                    // le dernier vivant -> fin de run.
                    // TODO(multi): permettre à un coéquipier de réanimer un joueur
                    // mort (interaction/item) au lieu de le laisser respawner seul
                    // dans le donjon. La run ne se termine que quand tout le monde
                    // est mort.
                    boolean anyTeammateAlive = false;
                    if (oldWorld != null) {
                        for (ServerPlayerEntity p : oldWorld.getPlayers()) {
                            if (p == oldPlayer || p == newPlayer) continue;
                            if (p.isAlive() && !p.isDead() && !p.isSpectator()) {
                                anyTeammateAlive = true;
                                break;
                            }
                        }
                    }
                    final java.util.LinkedHashSet<UUID> dungeonGroup = new java.util.LinkedHashSet<>();
                    if (oldWorld != null) {
                        for (ServerPlayerEntity p : oldWorld.getPlayers()) dungeonGroup.add(p.getUuid());
                    }
                    dungeonGroup.add(newPlayer.getUuid());

                    if (!anyTeammateAlive) {
                        // Tout le monde est mort (ou solo) : respawn technique au lobby
                        // (nécessaire car l'ancienne instance va être supprimée), puis
                        // l'ancien donjon est remplacé et le joueur repart de la salle départ.
                        newState.anchorSpawn = null;
                        final double restoredNormalMax = oldState.dungeonSavedMaxHealth != null
                            ? oldState.dungeonSavedMaxHealth : 20.0;
                        // Rendre temporairement ses PV max normaux avant la régénération.
                        var restoredMax = newPlayer.getAttributeInstance(EntityAttributes.MAX_HEALTH);
                        if (restoredMax != null) {
                            restoredMax.setBaseValue(restoredNormalMax);
                            newPlayer.setHealth((float) Math.min(restoredNormalMax, Math.max(1.0, newPlayer.getHealth())));
                        }
                        newState.dungeonSavedMaxHealth = null;
                        newState.tetralameSavedHealth = null;
                        newState.inDungeon = false;
                        ServerWorld overworld = newPlayer.getServer().getOverworld();
                        BlockPos spawn = overworld.getSpawnPos();
                        float angle = overworld.getSpawnAngle();
                        newPlayer.setSpawnPoint(net.minecraft.registry.RegistryKey.of(
                            net.minecraft.registry.RegistryKeys.WORLD, overworld.getRegistryKey().getValue()),
                            spawn, angle, true, false);
                        newPlayer.getServer().execute(() -> {
                            newPlayer.teleport(overworld, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5,
                                java.util.Set.of(), angle, 0, true);
                            newPlayer.sendMessage(Text.literal(""), true);
                            newPlayer.sendMessage(Text.literal(
                                "§cTout le monde est mort dans le donjon. L'ancien donjon s'effondre..."), false);
                            boolean ok = com.dungeonmod.worldgen.DungeonWorldManager
                                .createFreshDungeonForNextRun(newPlayer.getServer(), 40);
                            if (ok) {
                                ServerWorld newDungeon = com.dungeonmod.worldgen.DungeonWorldManager
                                    .getCurrentDungeonWorld(newPlayer.getServer());
                                if (newDungeon != null) {
                                    com.dungeonmod.worldgen.DungeonWorldManager.enterFreshDungeonStart(
                                        newPlayer, newDungeon, restoredNormalMax);
                                }
                                for (UUID id : dungeonGroup) {
                                    ServerPlayerEntity p = newPlayer.getServer().getPlayerManager().getPlayer(id);
                                    if (p != null && p != newPlayer) {
                                        p.sendMessage(Text.literal(
                                            "§7Un nouveau donjon a été généré. Rassemblez-vous dans la salle départ."), false);
                                    }
                                }
                                newPlayer.sendMessage(Text.literal(
                                    "§7Un nouveau donjon a été généré. Vous repartez de la salle départ."), false);
                            } else {
                                newPlayer.sendMessage(Text.literal(
                                    "§cImpossible de générer un nouveau donjon. Retour au lobby."), false);
                            }
                        });
                    } else {
                        // Un coéquipier est encore en vie : le donjon reste ouvert et
                        // le joueur mort respawn dans le donjon (état préservé).
                        newState.anchorSpawn = oldState.anchorSpawn;
                        newState.dungeonSavedMaxHealth = oldState.dungeonSavedMaxHealth;
                        newState.inDungeon = true;
                        var dungeonMax = newPlayer.getAttributeInstance(EntityAttributes.MAX_HEALTH);
                        if (dungeonMax != null) dungeonMax.setBaseValue(10.0);
                        newPlayer.setHealth(10.0f);
                        newPlayer.getServer().execute(() -> {
                            ServerWorld dungeonWorld = com.dungeonmod.worldgen.DungeonWorldManager
                                .getCurrentDungeonWorld(newPlayer.getServer());
                            if (dungeonWorld == null) {
                                com.dungeonmod.worldgen.DungeonWorldManager.teleportPlayerToLobby(newPlayer);
                                return;
                            }
                            if (!com.dungeonmod.worldgen.DungeonWorldManager.isDungeonWorld(newPlayer.getServerWorld())) {
                                com.dungeonmod.worldgen.DungeonWorldManager.teleportToDeparture(newPlayer, dungeonWorld);
                            }
                            newPlayer.sendMessage(Text.literal(
                                "§cVous êtes mort dans le donjon. Vos coéquipiers continuent l'expédition."), false);
                        });
                    }
                } else {
                    newState.anchorSpawn = oldState.anchorSpawn;
                    // Joueur mort dans le donjon mais respawn après la suppression de
                    // l'instance (autre joueur a déclenché la fin de run) : restaurer ses PV max.
                    if (oldState.dungeonSavedMaxHealth != null) {
                        var attr = newPlayer.getAttributeInstance(EntityAttributes.MAX_HEALTH);
                        if (attr != null) attr.setBaseValue(oldState.dungeonSavedMaxHealth);
                        newState.dungeonSavedMaxHealth = null;
                        newState.inDungeon = false;
                    }
                }
                // Restaurer le Sac dans l'inventaire après la mort
                List<ItemStack> savedSacs = sacBackup.remove(u);
                if (savedSacs != null) {
                    for (ItemStack sac : savedSacs) {
                        newPlayer.getInventory().offerOrDrop(sac);
                    }
                }
                // Forcer le spawn sur l'ancre si elle a été utilisée (hors mort dans le donjon)
                BlockPos myAnchor = diedInDungeon ? null : newState.anchorSpawn;
                if (myAnchor != null) {
                    // Téléporter le joueur au puit après le respawn
                    BlockPos anchorPos = myAnchor;
                    var worldKey = oldPlayer.getWorld().getRegistryKey();
                    newPlayer.getServer().execute(() -> {
                        ServerWorld targetWorld = newPlayer.getServer().getWorld(worldKey);
                        if (targetWorld != null) {
                            newPlayer.teleport(targetWorld,
                                anchorPos.getX(), anchorPos.getY() + 1.0, anchorPos.getZ(),
                                java.util.Set.of(), 0, 0, true);
                            newPlayer.sendMessage(Text.literal(""), true);
                            newPlayer.sendMessage(Text.literal("§6Vous réapparaissez au puits !"), true);
                        }
                    });
                }
            }
        });

        AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
            if (!world.isClient()) {
                if (com.dungeonmod.item.AncreGrappling.onAttackBlock(player, world, hand, pos))
                    return ActionResult.SUCCESS;
            }
            return ActionResult.PASS;
        });

        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            ItemStack stack = player.getStackInHand(hand);
            BlockPos pos = hitResult.getBlockPos();
            BlockState state = world.getBlockState(pos);

            // Porte pale du jardin — vérouillée, seule la clé blanche ouvre
            if (state.isOf(Blocks.PALE_OAK_DOOR) && !player.isCreative() && !player.isSpectator()) {
                if (world.isClient()) {
                    // Client : laisser passer le paquet si on a la clé, sinon bloquer
                    return isWhiteKey(stack) ? ActionResult.PASS : ActionResult.FAIL;
                }
                // Serveur
                if (isWhiteKey(stack)) {
                    if (tryOpenPaleOakDoor((ServerWorld) world, pos)) {
                        if (!player.isCreative()) stack.decrement(1);
                        return ActionResult.SUCCESS;
                    }
                    return ActionResult.FAIL;
                }
                player.sendMessage(Text.literal("§cCette porte est verrouillée."), true);
                return ActionResult.FAIL;
            }

            if (!world.isClient() && world instanceof ServerWorld sw) {
                // Ancre : poser son spawn sur l'eau du puits (clic droit)
                if (com.dungeonmod.item.AncreGrappling.isAncre(stack)
                    && player instanceof ServerPlayerEntity sp) {
                    boolean isWater = isNearWater(world, pos);
                    if (isWater) {
                        boolean inPuit = false;
                        for (BlockPos p : com.dungeonmod.worldgen.DungeonPlacer.lastPuitPositions) {
                            boolean inRange = pos.getX() >= p.getX() && pos.getX() < p.getX() + 10
                                && pos.getZ() >= p.getZ() && pos.getZ() < p.getZ() + 10;
                            if (inRange) {
                                inPuit = true; break;
                            }
                        }
                        if (inPuit) {
                            BlockPos waterPos = findWaterPos(world, pos);
                            BlockPos spawnPos = waterPos.up();
                            sp.setSpawnPoint(net.minecraft.registry.RegistryKey.of(
                                net.minecraft.registry.RegistryKeys.WORLD,
                                world.getRegistryKey().getValue()),
                                spawnPos, 0.0f, true, false);
                            com.dungeonmod.gameplay.PlayerModState.of(sp).anchorSpawn = waterPos;
                            sp.sendMessage(Text.literal("§6Point de réapparition défini sur l'eau du puits !"), true);
                            buffGoblinsOnAnchor(sw);
                            resetHeavyAbsorption(sp);
                            return ActionResult.SUCCESS;
                        }
                    }
                }

                if (isKey(stack)) {
                    if (state.isOf(Blocks.IRON_DOOR)) {
                        BlockPos lower = state.get(net.minecraft.block.DoorBlock.HALF)
                            == net.minecraft.block.enums.DoubleBlockHalf.UPPER ? pos.down() : pos;
                        if (com.dungeonmod.entity.AraigneeEntity.isDoorSealedByBoss(sw, lower)) {
                            player.sendMessage(Text.literal("§cLa porte est scellée par la soie."), true);
                            return ActionResult.FAIL;
                        }
                        if (tryOpenIronDoor(sw, pos)) {
                            if (!player.isCreative()) stack.decrement(1);
                            return ActionResult.SUCCESS;
                        }
                        return ActionResult.FAIL;
                    }
                }
                boolean toggled = DungeonPlacer.toggleBib2(sw, pos);
                if (toggled) {
                    return ActionResult.SUCCESS;
                }
                if (state.isOf(Blocks.CAMPFIRE) && isBaton(stack)) {
                    var torche = ModItems.get("torche");
                    if (torche != null) {
                        player.setStackInHand(hand, torche.createStack());
                    }
                    return ActionResult.SUCCESS;
                }
                if (com.dungeonmod.item.TorcheHelper.isTorche(stack) && isNearWater(world, pos)) {
                    var baton = ModItems.get("baton");
                    if (baton != null) {
                        player.setStackInHand(hand, baton.createStack());
                    }
                    return ActionResult.SUCCESS;
                }
            }
            return ActionResult.PASS;
        });

        UseItemCallback.EVENT.register((player, world, hand) -> {
            ItemStack stack = player.getStackInHand(hand);

            if (isFlask(stack) && !isBlessedFlask(stack)) {
                HitResult hit = player.raycast(5.0, 1.0f, false);
                if (hit.getType() == HitResult.Type.BLOCK && hit instanceof BlockHitResult blockHit) {
                    if (isNearWater(world, blockHit.getBlockPos())) {
                        if (!world.isClient()) {
                            transformFlaskToBlessed(player, hand, stack);
                        }
                        return ActionResult.SUCCESS;
                    }
                }
            }

            // Pomme / patate / steack / chair gobelin / bière / fiole bénite :
            // animations vanilla + effets via DungeonConsumableMixin (plus d'instantané ici).

            if (isEgg(stack)) {
                if (!world.isClient() && player instanceof ServerPlayerEntity sp) {
                    var hit = sp.raycast(10.0, 1.0f, false);
                    double x = hit.getPos().x;
                    double y = hit.getPos().y;
                    if (hit instanceof BlockHitResult bhr && bhr.getSide() != net.minecraft.util.math.Direction.UP) {
                        y += 1.0;
                    }
                    double z = hit.getPos().z;
                    Identifier tex = getTextureForEgg(stack);
                    if (com.dungeonmod.util.CustomItemName.is(stack, "oeuf_ogre")) {
                        var ogre = new com.dungeonmod.entity.OgreEntity(
                            com.dungeonmod.entity.OgreEntity.TYPE, world);
                        ogre.setPosition(x, y, z);
                        ogre.setPersistent();
                        ogre.setCustomName(net.minecraft.text.Text.literal("§eCyclope"));
                        ogre.setCustomNameVisible(false);
                        ogre.throwTestMode = true;
                        world.spawnEntity(ogre);
                    } else if (TEXTURE_GOBELIN_2.equals(tex)) {
                        var goblin = new com.dungeonmod.entity.StoneThrowerGoblinEntity(
                            com.dungeonmod.entity.StoneThrowerGoblinEntity.THROWER_TYPE, world);
                        goblin.setPosition(x, y, z);
                        goblin.setPersistent();
                        com.dungeonmod.util.GoblinSkins.register(goblin, tex);
                        world.spawnEntity(goblin);
                    } else {
                        var goblin = new com.dungeonmod.entity.GoblinEntity(
                            com.dungeonmod.entity.GoblinEntity.TYPE, world);
                        goblin.setPosition(x, y, z);
                        goblin.setPersistent();
                        com.dungeonmod.util.GoblinSkins.register(goblin, TEXTURE_GOBELIN_1);
                        world.spawnEntity(goblin);
                    }
                    if (!sp.isCreative()) stack.decrement(1);
                }
                return ActionResult.SUCCESS;
            }

            if (isHeart(stack)) {
                if (!world.isClient() && player instanceof ServerPlayerEntity sp) {
                    var state = com.dungeonmod.gameplay.PlayerModState.of(sp);
                    boolean tetralame = com.dungeonmod.gameplay.ArmorEffects.hasTetralame(sp);
                    if (state.inDungeon && state.dungeonSavedMaxHealth != null) {
                        // Le bonus de cœur doit survivre à la sortie du donjon.
                        state.dungeonSavedMaxHealth += 2.0;
                    }
                    if (tetralame) {
                        // Tétralame tenue : les PV max restent à 0,5 cœur ; le cœur mangé
                        // augmente seulement le stock de PV max restitué quand on la range.
                        if (state.tetralameSavedHealth == null) {
                            state.tetralameSavedHealth = state.dungeonSavedMaxHealth != null
                                ? state.dungeonSavedMaxHealth : 20.0;
                        }
                        state.tetralameSavedHealth += 2.0;
                    } else {
                        var attr = sp.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.MAX_HEALTH);
                        if (attr != null) {
                            double current = attr.getBaseValue();
                            attr.setBaseValue(current + 2.0);
                        }
                        sp.setHealth(sp.getHealth() + 2.0f);
                    }
                    if (!sp.isCreative()) stack.decrement(1);
                }
                return ActionResult.SUCCESS;
            }

            if (com.dungeonmod.util.CustomItemName.is(stack, "carte_du_donjon")) {
                if (!world.isClient() && player instanceof ServerPlayerEntity sp) {
                    com.dungeonmod.gameplay.DungeonMapService.openMap(sp);
                }
                return ActionResult.SUCCESS;
            }

            if (isBaton(stack)) {
                // Charge au clic droit puis relâcher (ThrownItemChargeMixin)
                return ActionResult.PASS;
            }

            if (isCaillou(stack)) {
                // Charge au clic droit puis relâcher (ThrownItemChargeMixin)
                return ActionResult.PASS;
            }

            if (isOs(stack)) {
                // Charge au clic droit puis relâcher (ThrownItemChargeMixin)
                return ActionResult.PASS;
            }

            if (com.dungeonmod.item.TorcheHelper.isTorche(stack)) {
                // Charge au clic droit puis relâcher (ThrownItemChargeMixin)
                return ActionResult.PASS;
            }

            if (com.dungeonmod.item.BoomerangHelper.isBoomerang(stack)) {
                if (!world.isClient() && player instanceof ServerPlayerEntity sp) {
                    com.dungeonmod.item.BoomerangHelper.throwBoomerang(sp, stack);
                }
                return ActionResult.SUCCESS;
            }

            if (com.dungeonmod.item.FlecheComboData.isFleche(stack)) {
                if (!world.isClient()) {
                    player.setCurrentHand(hand);
                }
                return ActionResult.SUCCESS;
            }

            return ActionResult.PASS;
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            int tick = server.getTicks();
            for (ServerWorld world : server.getWorlds()) {
                for (ServerPlayerEntity player : world.getPlayers()) {
                    handleMinerHelmet(player);
                    handleTorchLight(player);
                    handleHeavyChestplate(player);
                    handleVoyageurLeggings(player);
                    showHunterCooldown(player);
                    handleVoyageurCape(player);
                    checkFlecheTimers(player, System.currentTimeMillis());
                    handleTetralame(player);
                    handleDungeonFood(player);
                    com.dungeonmod.gameplay.DoubleJumpHandler.tick(player);
                    if (tick % 5 == 0) {
                        handleDentDeLoup(player);
                        com.dungeonmod.item.BeerStrengthData.syncPlayer(player);
                    }
                    if (tick % 10 == 0) handleCompasRepare(player);
                }
            }
            // Grappin de l'ancre
            for (ServerWorld world : server.getWorlds()) {
                com.dungeonmod.item.AncreGrappling.tickHooks(world);
            }
            spawnBoneStars(server);
            processHolyWater(server);
            processIceDot(server);
            com.dungeonmod.entity.BoomerangEntity.processPending();
            for (net.minecraft.server.world.ServerWorld sw : server.getWorlds()) {
                com.dungeonmod.loot.RoomRewardManager.checkRooms(sw);
            }
            if (!dungeons.isEmpty()) {


                guideGoblinsHome(server);
            }
            com.dungeonmod.entity.boss.CyclopsCutscene.tick(server);
            com.dungeonmod.entity.MinotaurCutscene.tick(server);
            com.dungeonmod.entity.AraigneeCutscene.tick(server);
            com.dungeonmod.entity.GoblinKingCutscene.tick(server);
            com.dungeonmod.worldgen.SkeletonCampEncounter.tick(server);
            com.dungeonmod.gameplay.CombatStateTracker.tick(server);
            com.dungeonmod.gameplay.DungeonZoneTracker.tick(server);
            com.dungeonmod.gameplay.StealthEffects.tick(server);
        });

        // Register cyclops sounds
        net.minecraft.registry.Registry.register(net.minecraft.registry.Registries.SOUND_EVENT,
            Identifier.of("dungeonmod", "entity.cyclops.growl1"),
            net.minecraft.sound.SoundEvent.of(Identifier.of("dungeonmod", "entity.cyclops.growl1")));
        net.minecraft.registry.Registry.register(net.minecraft.registry.Registries.SOUND_EVENT,
            Identifier.of("dungeonmod", "entity.cyclops.growl2"),
            net.minecraft.sound.SoundEvent.of(Identifier.of("dungeonmod", "entity.cyclops.growl2")));

        LOGGER.info("Dungeon Mod loaded!");
    }

    /** Handler de boutique actif pour ce joueur, uniquement s'il correspond au syncId envoye. */
    private static com.dungeonmod.screen.ShopScreenHandler shopHandler(ServerPlayerEntity player, int syncId) {
        if (!(player.currentScreenHandler instanceof com.dungeonmod.screen.ShopScreenHandler shop)) return null;
        return shop.syncId == syncId ? shop : null;
    }

    /** PNJ marchand associe au joueur (cache du dialogue), a portee raisonnable. */
    private static com.dungeonmod.entity.NpcShopProvider shopProvider(ServerPlayerEntity player) {
        UUID target = npcShopCache.get(player.getUuid());
        if (target == null || !(player.getWorld() instanceof ServerWorld world)) return null;
        Entity entity = world.getEntity(target);
        if (!(entity instanceof com.dungeonmod.entity.NpcShopProvider shop)) return null;
        if (entity.squaredDistanceTo(player) > 32.0 * 32.0) return null;
        return shop;
    }

    private static void clearPlayerState(UUID uuid) {
        com.dungeonmod.entity.boss.CyclopsCutscene.removePlayer(uuid);
        com.dungeonmod.entity.MinotaurCutscene.removePlayer(uuid);
        com.dungeonmod.entity.AraigneeCutscene.removePlayer(uuid);
        com.dungeonmod.entity.GoblinKingCutscene.removePlayer(uuid);
        npcShopCache.remove(uuid);
        // Pas de restauration du sac après une déconnexion : le backup en attente est abandonné.
        sacBackup.remove(uuid);
    }

    /** Purge l'état runtime lié au donjon actif (entités, récompenses, timers, DOT). */
    public static void clearDungeonRuntimeState() {
        customZombies.clear();
        zombieTextures.clear();
        zombieSpawns.clear();
        deadGoblins.clear();
        com.dungeonmod.item.FlecheComboData.clear();
        com.dungeonmod.entity.boss.CyclopsCutscene.clear();
        com.dungeonmod.entity.MinotaurCutscene.clear();
        com.dungeonmod.entity.AraigneeCutscene.clear();
        com.dungeonmod.entity.GoblinKingCutscene.clear();
        com.dungeonmod.worldgen.SkeletonCampEncounter.clear();
        lastDepartPos = null;
    }

    /** Purge tout l'etat statique de session quand le serveur s'arrete (solo/multi, changement de monde). */
    private static void resetSessionState() {
        dungeons.clear();
        lastDepartPos = null;
        sacBackup.clear();
        npcShopCache.clear();
        customZombies.clear();
        zombieTextures.clear();
        zombieSpawns.clear();
        deadGoblins.clear();
        goblinBuffStacks = 0;
        goblinKillCount = 0;
        com.dungeonmod.item.FlecheComboData.clear();
        com.dungeonmod.entity.boss.CyclopsCutscene.clear();
        com.dungeonmod.entity.MinotaurCutscene.clear();
        com.dungeonmod.entity.AraigneeCutscene.clear();
        com.dungeonmod.entity.GoblinKingCutscene.clear();
        com.dungeonmod.worldgen.SkeletonCampEncounter.clear();
        DungeonPlacer.clearActiveDungeonState();
    }

    /**
     * A chaque ancre posee : si 5 gobelins ont ete tues depuis la derniere ancre,
     * applique +30% attaque/sante sur les gobelins vivants et respawn les gobelins
     * morts (normaux + lanceurs). Sinon, rien de plus que le spawn point.
     */
    public static void buffGoblinsOnAnchor(ServerWorld world) {
        if (goblinKillCount < 5) {
            return;
        }
        goblinKillCount = 0;
        goblinBuffStacks++;
        LOGGER.info("[Ancre] Buff gobelins cumule: stacks={}", goblinBuffStacks);
        for (var ent : world.iterateEntities()) {
            if (!(ent instanceof net.minecraft.entity.mob.ZombieEntity zombie)
                    || !customZombies.contains(zombie.getUuid())) continue;
            var hp = zombie.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.MAX_HEALTH);
            if (hp != null) {
                hp.setBaseValue(hp.getBaseValue() * 1.2);
                zombie.setHealth(Math.min(zombie.getHealth() * 1.2f, (float)hp.getValue()));
            }
            var dmg = zombie.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.ATTACK_DAMAGE);
            if (dmg != null) dmg.setBaseValue(dmg.getBaseValue() * 1.2);
        }
        // Respawn des gobelins morts (normaux + lanceurs) dans leur salle d'origine
        int respawned = 0;
        for (var e : deadGoblins.entrySet()) {
            net.minecraft.util.math.BlockPos sp = e.getKey();
            boolean isThrower = e.getValue();
            double x = sp.getX() + 0.5, y = sp.getY() + 0.5, zc = sp.getZ() + 0.5;
            if (isThrower) {
                var g = new com.dungeonmod.entity.StoneThrowerGoblinEntity(
                    com.dungeonmod.entity.StoneThrowerGoblinEntity.THROWER_TYPE, world);
                g.setPosition(x, y, zc);
                g.setPersistent();
                g.setCustomName(net.minecraft.text.Text.literal("§aGobelin"));
                g.setCustomNameVisible(false);
                var hpA = g.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.MAX_HEALTH);
                if (hpA != null) { hpA.setBaseValue(14.0 * goblinBuffMultiplier()); g.setHealth((float)(14.0 * goblinBuffMultiplier())); }
                g.setPlatformPos(sp);
                com.dungeonmod.util.GoblinSkins.register(g, TEXTURE_GOBELIN_2);
                zombieSpawns.put(g.getUuid(), sp);
                world.spawnEntity(g);
            } else {
                var zmb = new com.dungeonmod.entity.GoblinEntity(
                    com.dungeonmod.entity.GoblinEntity.TYPE, world);
                zmb.setPosition(x, y, zc);
                zmb.setPersistent();
                zmb.setCustomName(net.minecraft.text.Text.literal("§aGobelin"));
                zmb.setCustomNameVisible(false);
                var hpA = zmb.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.MAX_HEALTH);
                if (hpA != null) { hpA.setBaseValue(10.0 * goblinBuffMultiplier()); zmb.setHealth((float)(10.0 * goblinBuffMultiplier())); }
                var dmgA = zmb.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.ATTACK_DAMAGE);
                if (dmgA != null) dmgA.setBaseValue(2.0 * goblinBuffMultiplier());
                var spdA = zmb.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.MOVEMENT_SPEED);
                if (spdA != null) spdA.setBaseValue(spdA.getBaseValue() * 1.4);
                com.dungeonmod.util.GoblinSkins.register(zmb, TEXTURE_GOBELIN_1);
                zombieSpawns.put(zmb.getUuid(), sp);
                world.spawnEntity(zmb);
            }
            respawned++;
        }
        deadGoblins.clear();
        LOGGER.info("[Ancre] {} gobelin(s) respawne(s)", respawned);
    }

    /** Multiplicateur de buff cumule pour les nouveaux gobelins (1.2^stacks). */
    public static double goblinBuffMultiplier() {
        return Math.pow(1.2, goblinBuffStacks);
    }

    public static void addDungeon(String name, BlockPos origin, int gridW, int gridH, Identifier worldKey, int entryRotation, List<BlockPos> extraPositions) {
        dungeons.add(new DungeonData(name, origin, gridW, gridH, worldKey, entryRotation, extraPositions));
    }

    public static void removeDungeonsInWorld(Identifier worldKey) {
        if (worldKey == null) return;
        dungeons.removeIf(d -> worldKey.equals(d.worldKey));
    }

    public static void removeDungeon(String name) {
        dungeons.removeIf(d -> d.name.equals(name));
    }

    public static DungeonData getDungeon(String name) {
        for (DungeonData d : dungeons) {
            if (d.name.equals(name)) return d;
        }
        return null;
    }

    public static class DungeonData {
        public String name;
        public BlockPos origin;
        public int gridW, gridH;
        public Identifier worldKey;
        public int entryRotation;
        public List<BlockPos> extraPositions;

        public DungeonData(String name, BlockPos origin, int gridW, int gridH, Identifier worldKey, int entryRotation, List<BlockPos> extraPositions) {
            this.name = name;
            this.origin = origin;
            this.gridW = gridW;
            this.gridH = gridH;
            this.worldKey = worldKey;
            this.entryRotation = entryRotation;
            this.extraPositions = extraPositions != null ? extraPositions : new ArrayList<>();
        }
    }
}
