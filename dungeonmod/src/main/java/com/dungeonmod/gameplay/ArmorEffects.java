package com.dungeonmod.gameplay;

import com.dungeonmod.util.CustomItemName;

import com.dungeonmod.worldgen.DungeonPlacer;
import net.minecraft.block.Blocks;
import net.minecraft.block.LightBlock;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.scoreboard.Team;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import java.util.*;
import com.dungeonmod.DungeonMod.DungeonData;
import static com.dungeonmod.DungeonMod.*;
import static com.dungeonmod.gameplay.ItemChecks.*;
import static com.dungeonmod.gameplay.ArmorEffects.*;
import static com.dungeonmod.gameplay.CombatTimers.*;

public final class ArmorEffects {
    private ArmorEffects() {}
    public static final Identifier VOYAGEUR_SPEED_ID = Identifier.of("dungeonmod", "voyageur_speed_boost");
    public static final double CAPE_DIVE_SPEED = -3.5;
    public static final double CAPE_HOVER_SPEED = -0.05;

    public static void handleCompasRepare(ServerPlayerEntity player) {
        // Ne met à jour la boussole que dans la dimension du donjon (sinon elle
        // réécrivait sa cible avec les coordonnées de l'overworld).
        if (!com.dungeonmod.worldgen.DungeonWorldManager.isDungeonWorld(player.getServerWorld())) return;
        var puits = com.dungeonmod.worldgen.DungeonPlacer.lastPuitPositions;
        if (puits == null || puits.isEmpty()) return;

        // Taille réelle des salles placées (10 par défaut)
        final int cell = Math.max(1, com.dungeonmod.worldgen.DungeonPlacer.getStructSizeX());
        // Centre géométrique : coin + cell/2 (ex. 10 → +5 = milieu de la pièce)
        final int half = cell / 2;

        int originY = com.dungeonmod.worldgen.DungeonPlacer.getLastOriginY();
        // Étage bas = autour de originY ; étage haut (P4) = originY + 10
        boolean playerTop = player.getY() >= originY + 5.0;

        BlockPos bestCorner = null;
        double bestDist = Double.MAX_VALUE;
        BlockPos fallbackCorner = null;
        double fallbackDist = Double.MAX_VALUE;
        double px = player.getX();
        double pz = player.getZ();
        for (BlockPos p : puits) {
            // Distance au centre réel de la salle (pas au coin de la structure)
            double cx = p.getX() + half + 0.5;
            double cz = p.getZ() + half + 0.5;
            double d = (cx - px) * (cx - px) + (cz - pz) * (cz - pz);
            if (d < fallbackDist) {
                fallbackDist = d;
                fallbackCorner = p;
            }
            if ((p.getY() >= originY + 5) == playerTop && d < bestDist) {
                bestDist = d;
                bestCorner = p;
            }
        }
        if (bestCorner == null) bestCorner = fallbackCorner;
        if (bestCorner == null) return;

        // Bloc au centre de la salle (milieu X/Z), hauteur sol + 1 pour l'eau du puits
        BlockPos target = new BlockPos(
            bestCorner.getX() + half,
            bestCorner.getY() + 1,
            bestCorner.getZ() + half
        );
        var dim = player.getWorld().getRegistryKey();
        var global = net.minecraft.util.math.GlobalPos.create(dim, target);
        var newTracker = new net.minecraft.component.type.LodestoneTrackerComponent(
            java.util.Optional.of(global), false);

        for (int i = 0; i < player.getInventory().size(); i++) {
            ItemStack stack = player.getInventory().getStack(i);
            if (!isCompasRepare(stack)) continue;
            // Migre l'ancien nom / modèle vers « Compas réparé »
            var cn = stack.get(DataComponentTypes.CUSTOM_NAME);
            if (cn != null && cn.getString().contains("Boussole réparée")) {
                stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal("§aCompas réparé"));
                stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("dungeonmod", "compas_repare"));
            }
            var cur = stack.get(DataComponentTypes.LODESTONE_TRACKER);
            if (cur != null && cur.target().isPresent()) {
                var gp = cur.target().get();
                if (gp.pos().equals(target) && gp.dimension().equals(dim)) continue;
            }
            stack.set(DataComponentTypes.LODESTONE_TRACKER, newTracker);
            player.getInventory().setStack(i, stack);
        }
    }

    public static void handleDentDeLoup(ServerPlayerEntity player) {
        PlayerModState state = PlayerModState.of(player);
        boolean hasDent = isDentDeLoup(player.getMainHandStack())
            || isDentDeLoup(player.getOffHandStack());
        ServerWorld world = player.getServerWorld();
        var scoreboard = world.getScoreboard();
        Team redTeam = scoreboard.getTeam("red_glowing");

        if (!hasDent) {
            // Dent de loup : suivi par joueur, retrait immédiat des surlignages posés par CE joueur
            // (sans toucher aux auras des autres joueurs ni aux GLOWING d'autres sources).
            if (!state.dentGlowTargets.isEmpty()) {
                for (UUID targetId : new HashSet<>(state.dentGlowTargets)) {
                    if (!isDentTargetOwnedByOther(world, player, targetId)) {
                        clearDentGlow(world, scoreboard, redTeam, targetId);
                    }
                }
                state.dentGlowTargets.clear();
            }
            return;
        }

        if (redTeam == null) {
            redTeam = scoreboard.addTeam("red_glowing");
            redTeam.setColor(net.minecraft.util.Formatting.RED);
        }

        final double radius = 10.0;
        final double radiusSq = radius * radius;
        Box box = player.getBoundingBox().expand(radius);
        Set<UUID> stillMarked = new HashSet<>();

        for (var entity : world.getOtherEntities(player, box)) {
            if (!(entity instanceof LivingEntity living) || living instanceof PlayerEntity) continue;
            if (living.getHealth() / living.getMaxHealth() <= 0.4f
                && player.squaredDistanceTo(living) <= radiusSq) {
                UUID id = living.getUuid();
                boolean alreadyOurs = state.dentGlowTargets.contains(id);
                boolean alreadyGlowing = living.hasStatusEffect(StatusEffects.GLOWING);
                if (!alreadyGlowing || alreadyOurs) {
                    if (!alreadyGlowing) {
                        living.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING,
                            15, 0, true, false, false));
                    }
                    String uuidStr = living.getUuidAsString();
                    if (scoreboard.getScoreHolderTeam(uuidStr) != redTeam) {
                        scoreboard.addScoreHolderToTeam(uuidStr, redTeam);
                    }
                    stillMarked.add(id);
                }
            }
        }

        // Entities précédemment marquées par ce joueur qui ne remplissent plus la condition.
        for (UUID oldId : new HashSet<>(state.dentGlowTargets)) {
            if (stillMarked.contains(oldId)) continue;
            if (!isDentTargetOwnedByOther(world, player, oldId)) {
                clearDentGlow(world, scoreboard, redTeam, oldId);
            }
        }
        state.dentGlowTargets.clear();
        state.dentGlowTargets.addAll(stillMarked);
    }

    private static boolean isDentTargetOwnedByOther(ServerWorld world, ServerPlayerEntity player, UUID targetId) {
        for (ServerPlayerEntity other : world.getPlayers()) {
            if (other == player) continue;
            if (PlayerModState.of(other).dentGlowTargets.contains(targetId)) return true;
        }
        return false;
    }

    private static void clearDentGlow(ServerWorld world, net.minecraft.scoreboard.Scoreboard scoreboard,
                                      Team redTeam, UUID targetId) {
        Entity entity = world.getEntity(targetId);
        if (entity instanceof LivingEntity living && living.hasStatusEffect(StatusEffects.GLOWING)) {
            living.removeStatusEffect(StatusEffects.GLOWING);
        }
        if (redTeam != null) {
            String uuidStr = targetId.toString();
            if (scoreboard.getScoreHolderTeam(uuidStr) == redTeam) {
                scoreboard.removeScoreHolderFromTeam(uuidStr, redTeam);
            }
        }
    }

    public static boolean hasTetralame(ServerPlayerEntity player) {
        return isTetralame(player.getMainHandStack()) || isTetralame(player.getOffHandStack());
    }

    public static boolean isTetralame(ItemStack stack) {
        return CustomItemName.is(stack, "tetralame_mort_subite");
    }

    public static void handleTetralame(ServerPlayerEntity player) {
        PlayerModState state = PlayerModState.of(player);
        var attr = player.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.MAX_HEALTH);
        if (attr == null) return;

        if (hasTetralame(player)) {
            // Tétralame : 0,5 cœur max tant qu'elle est tenue ; les PV max normaux sont mémorisés
            // et restitués quand on la range (les cœurs gagnés sont conservés dans ce stock).
            double cur = attr.getBaseValue();
            if (state.tetralameSavedHealth == null) {
                state.tetralameSavedHealth = cur > 1.0 ? cur : 20.0;
            } else if (cur > 1.0) {
                // Gain de PV max (cœur mangé) pendant que la Tétralame est en main :
                // on l'ajoute aux PV mémorisés au lieu de les écraser.
                state.tetralameSavedHealth += (cur - 1.0);
            }
            if (attr.getBaseValue() != 1.0) attr.setBaseValue(1.0);
            if (player.getHealth() > 1.0f) {
                player.setHealth(1.0f);
            }
        } else {
            Double saved = state.tetralameSavedHealth;
            state.tetralameSavedHealth = null;
            if (saved != null) {
                double prevMax = saved;
                float prevHealth = player.getHealth();
                attr.setBaseValue(prevMax);
                player.setHealth((float)(prevHealth > prevMax ? prevMax : Math.max(0.5f, prevHealth)));
            }
        }
    }

    private static boolean isHunterLeggings(ItemStack stack) {
        return CustomItemName.is(stack, "jambiere_chasseur");
    }

    public static void showHunterCooldown(ServerPlayerEntity player) {
        PlayerModState state = PlayerModState.of(player);
        boolean hasLegs = isHunterLeggings(player.getInventory().getArmorStack(1));

        // Detect equip → set cooldown
        if (hasLegs && !state.hadHunterLegs) {
            state.hunterCooldown = System.currentTimeMillis();
        }
        state.hadHunterLegs = hasLegs;

        if (!hasLegs) {
            state.hunterCooldown = 0L;
            return;
        }

        if (state.hunterCooldown != 0L) {
            long remaining = 2000 - (System.currentTimeMillis() - state.hunterCooldown);
            if (remaining > 0) return;
            state.hunterCooldown = 0L;
        }
    }

    public static boolean isHunterProne(PlayerEntity player) {
        if (!isHunterLeggings(player.getInventory().getArmorStack(1))) return false;
        if (!player.isSneaking()) return false;

        PlayerModState state = PlayerModState.of(player);
        return state.hunterCooldown == 0L || System.currentTimeMillis() - state.hunterCooldown >= 2000;
    }

    public static boolean hasSkull(PlayerEntity player) {
        return CustomItemName.wears(player, 3, "crane_squelette");
    }

    public static boolean hasMinerHelmet(PlayerEntity player) {
        return CustomItemName.wears(player, 3, "casque_mineur");
    }

    public static void handleMinerHelmet(ServerPlayerEntity player) {
        PlayerModState state = PlayerModState.of(player);
        Identifier dim = player.getWorld().getRegistryKey().getValue();
        boolean active = hasMinerHelmet(player);
        state.minerLightPos = updatePlayerLight(player, state.minerLightPos, state.minerLightDim, dim, active);
        state.minerLightDim = active ? dim : null;
    }

    public static void handleTorchLight(ServerPlayerEntity player) {
        boolean hasTorch = com.dungeonmod.item.TorcheHelper.isTorche(player.getMainHandStack())
            || com.dungeonmod.item.TorcheHelper.isTorche(player.getOffHandStack());
        PlayerModState state = PlayerModState.of(player);
        Identifier dim = player.getWorld().getRegistryKey().getValue();
        state.torchLightPos = updatePlayerLight(player, state.torchLightPos, state.torchLightDim, dim, hasTorch);
        state.torchLightDim = hasTorch ? dim : null;
    }

    /** Supprime les sources de lumière posées par le joueur (déconnexion, mort, changement de dimension). */
    public static void clearPlayerLights(ServerPlayerEntity player) {
        PlayerModState state = PlayerModState.of(player);
        removeLightIn(player, state.minerLightPos, state.minerLightDim);
        removeLightIn(player, state.torchLightPos, state.torchLightDim);
        state.minerLightPos = null;
        state.minerLightDim = null;
        state.torchLightPos = null;
        state.torchLightDim = null;
    }

    private static ServerWorld worldFor(ServerPlayerEntity player, Identifier dim) {
        if (dim == null) return player.getServerWorld();
        if (dim.equals(player.getWorld().getRegistryKey().getValue())) return player.getServerWorld();
        if (player.getServer() == null) return null;
        return player.getServer().getWorld(net.minecraft.registry.RegistryKey.of(
            net.minecraft.registry.RegistryKeys.WORLD, dim));
    }

    private static void removeLightIn(ServerPlayerEntity player, BlockPos pos, Identifier dim) {
        if (pos == null) return;
        ServerWorld oldWorld = worldFor(player, dim);
        if (oldWorld != null && oldWorld.getBlockState(pos).isOf(Blocks.LIGHT)) {
            oldWorld.setBlockState(pos, Blocks.AIR.getDefaultState(), 3);
        }
    }

    /** Pose/retire une source de lumière au-dessus de la tête du joueur ; retourne la nouvelle position ou null. */
    private static BlockPos updatePlayerLight(ServerPlayerEntity player, BlockPos prevPos,
                                              Identifier prevDim, Identifier curDim, boolean active) {
        ServerWorld world = player.getServerWorld();
        if (!active) {
            removeLightIn(player, prevPos, prevDim);
            return null;
        }
        BlockPos lightPos = player.getBlockPos().up();
        if (lightPos.equals(prevPos) && curDim.equals(prevDim)) return prevPos;
        // Retire l'ancienne lumière dans SON monde (pas dans le monde courant après changement de dimension).
        removeLightIn(player, prevPos, prevDim);
        if (world.getBlockState(lightPos).isAir()) {
            world.setBlockState(lightPos, Blocks.LIGHT.getDefaultState().with(LightBlock.LEVEL_15, 14), 3);
        }
        return lightPos;
    }

    public static void handleVoyageurCape(ServerPlayerEntity player) {
        if (!CustomItemName.wears(player, 2, "cape_du_voyageur")) return;

        var slowFalling = player.getStatusEffect(StatusEffects.SLOW_FALLING);
        if (slowFalling == null || slowFalling.getDuration() <= 5) {
            player.addStatusEffect(new StatusEffectInstance(
                StatusEffects.SLOW_FALLING, 20, 0, true, false, false));
        }

        // Contrôles aériens (inactifs au sol et en vol plané élytra)
        if (player.isOnGround() || player.isGliding()) return;

        double vx = player.getVelocity().x;
        double vy = player.getVelocity().y;
        double vz = player.getVelocity().z;

        if (player.isSneaking()) {
            // SHIFT en l'air : plongée rapide vers le sol
            player.setVelocity(vx, CAPE_DIVE_SPEED, vz);
            player.velocityModified = true;
        } else if (PlayerModState.of(player).capeJumpHeld) {
            // ESPACE maintenu : descente ultra lente
            if (vy < CAPE_HOVER_SPEED) {
                player.setVelocity(vx, CAPE_HOVER_SPEED, vz);
                player.velocityModified = true;
            }
        }
    }

    public static boolean hasVoyageurLeggings(PlayerEntity player) {
        return CustomItemName.wears(player, 1, "jambiere_voyageur");
    }

    public static void handleVoyageurLeggings(ServerPlayerEntity player) {
        PlayerModState state = PlayerModState.of(player);
        // Seuil : 20% de la sante max (ex. 20 PV → 4, 30 PV → 6)
        boolean lowHealth = player.getHealth() <= player.getMaxHealth() * 0.2f;
        boolean hasLegs = hasVoyageurLeggings(player);
        var attr = player.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);

        boolean active = hasLegs && lowHealth;
        if (active) {
            if (attr != null) {
                if (attr.getModifier(VOYAGEUR_SPEED_ID) == null) {
                    attr.addPersistentModifier(new EntityAttributeModifier(VOYAGEUR_SPEED_ID, 0.5,
                        EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                }
                state.voyageurSpeed = true;
            }
        } else if (state.voyageurSpeed || (attr != null && attr.getModifier(VOYAGEUR_SPEED_ID) != null)) {
            state.voyageurSpeed = false;
            if (attr != null) attr.removeModifier(VOYAGEUR_SPEED_ID);
        }
    }

    public static void handleDungeonFood(ServerPlayerEntity player) {
        boolean inDungeon = false;
        for (DungeonData d : dungeons) {
            if (!d.worldKey.equals(player.getWorld().getRegistryKey().getValue())) continue;
            int px = player.getBlockX(), pz = player.getBlockZ();
            int halfGrid = 320;
            if (px >= d.origin.getX() - halfGrid && px < d.origin.getX() + halfGrid
                && pz >= d.origin.getZ() - halfGrid && pz < d.origin.getZ() + halfGrid) {
                inDungeon = true; break;
            }
        }
        PlayerModState state = PlayerModState.of(player);
        if (inDungeon) {
            var hunger = player.getHungerManager();
            // Faim désactivée dans le donjon : faim/saturation maintenues à 20 et barre masquée
            // côté HUD (choix de jeu : seuls les cœurs comptent).
            if (hunger.getFoodLevel() != 20) hunger.setFoodLevel(20);
            if (hunger.getSaturationLevel() != 20.0f) hunger.setSaturationLevel(20.0f);
            if (!state.inDungeon) {
                state.inDungeon = true;
                var attr = player.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.MAX_HEALTH);
                if (attr != null) {
                    // PV max "normaux" : si la Tétralame a déjà réduit la base à 1,
                    // la vraie valeur est dans tetralameSavedHealth.
                    double currentNormal = state.tetralameSavedHealth != null
                        ? state.tetralameSavedHealth : attr.getBaseValue();
                    if (state.dungeonSavedMaxHealth == null) state.dungeonSavedMaxHealth = currentNormal;
                    double oldBase = attr.getBaseValue();
                    double ratio = oldBase > 0.0 ? player.getHealth() / oldBase : 0.5;
                    double target = 10.0;
                    if (hasTetralame(player)) {
                        state.tetralameSavedHealth = target;
                        attr.setBaseValue(1.0);
                        player.setHealth((float) Math.max(0.5, Math.min(1.0, ratio * target)));
                    } else {
                        state.tetralameSavedHealth = null;
                        attr.setBaseValue(target);
                        player.setHealth((float) Math.max(0.5, Math.min(target, ratio * target)));
                    }
                }
            }
            // anchorSpawn pointe sur le bloc d'eau : le point d'apparition est au-dessus.
            BlockPos spawnTarget = state.anchorSpawn != null ? state.anchorSpawn.up() : lastDepartPos;
            if (spawnTarget != null) {
                var wantDim = net.minecraft.registry.RegistryKey.of(
                    net.minecraft.registry.RegistryKeys.WORLD,
                    player.getWorld().getRegistryKey().getValue());
                if (!spawnTarget.equals(player.getSpawnPointPosition())
                    || !wantDim.equals(player.getSpawnPointDimension())) {
                    player.setSpawnPoint(wantDim, spawnTarget, 0.0f, true, false);
                }
            }
        } else if (state.inDungeon) {
            state.inDungeon = false;
            var attr = player.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.MAX_HEALTH);
            if (attr != null) {
                double restored = state.dungeonSavedMaxHealth != null ? state.dungeonSavedMaxHealth : 20.0;
                state.dungeonSavedMaxHealth = null;
                double oldBase = attr.getBaseValue();
                double ratio = oldBase > 0.0 ? player.getHealth() / oldBase : 1.0;
                if (hasTetralame(player)) {
                    state.tetralameSavedHealth = restored;
                    attr.setBaseValue(1.0);
                    player.setHealth(1.0f);
                } else {
                    state.tetralameSavedHealth = null;
                    attr.setBaseValue(restored);
                    player.setHealth((float) Math.max(0.5, Math.min(restored, ratio * restored)));
                }
            }
        }
    }
}
