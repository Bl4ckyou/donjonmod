package com.dungeonmod.gameplay;

import com.dungeonmod.worldgen.DungeonPlacer;
import net.minecraft.block.BlockState;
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
import net.minecraft.item.Items;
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
    public static final Map<UUID, Double> tetralameSavedHealth = new HashMap<>();
    public static final Set<UUID> healthSet = new HashSet<>();
    public static final Map<UUID, BlockPos> minerLightPositions = new HashMap<>();
    public static final Set<UUID> voyageurSpeedSet = new HashSet<>();
    public static final Identifier VOYAGEUR_SPEED_ID = Identifier.of("dungeonmod", "voyageur_speed_boost");
    public static final Map<UUID, Long> hunterCooldown = new java.util.concurrent.ConcurrentHashMap<>();
    public static final Map<UUID, Boolean> hadHunterLegs = new java.util.concurrent.ConcurrentHashMap<>();
    public static final Map<UUID, BlockPos> torchLightPositions = new HashMap<>();
    public static int azaleaTick = 0;
    public static final java.util.Set<java.util.UUID> capeJumpHeld = java.util.concurrent.ConcurrentHashMap.newKeySet();
    public static final double CAPE_DIVE_SPEED = -3.5;
    public static final double CAPE_HOVER_SPEED = -0.05;

    public static void clearPlayer(UUID uuid) {
        capeJumpHeld.remove(uuid);
        HeavyArmorEffects.clearPlayer(uuid);
        hunterCooldown.remove(uuid);
        hadHunterLegs.remove(uuid);
        healthSet.remove(uuid);
        minerLightPositions.remove(uuid);
        torchLightPositions.remove(uuid);
        voyageurSpeedSet.remove(uuid);
        tetralameSavedHealth.remove(uuid);
    }

    public static void clearAll() {
        tetralameSavedHealth.clear();
        healthSet.clear();
        minerLightPositions.clear();
        voyageurSpeedSet.clear();
        hunterCooldown.clear();
        hadHunterLegs.clear();
        torchLightPositions.clear();
        HeavyArmorEffects.clearAll();
        capeJumpHeld.clear();
        azaleaTick = 0;
    }

    public static Set<UUID> getHealthSet() { return healthSet; }

    public static void handleCompasRepare(ServerPlayerEntity player) {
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
        double px = player.getX();
        double pz = player.getZ();
        for (BlockPos p : puits) {
            boolean puitTop = p.getY() >= originY + 5;
            if (puitTop != playerTop) continue;
            // Distance au centre réel de la salle (pas au coin de la structure)
            double cx = p.getX() + half + 0.5;
            double cz = p.getZ() + half + 0.5;
            double d = (cx - px) * (cx - px) + (cz - pz) * (cz - pz);
            if (d < bestDist) {
                bestDist = d;
                bestCorner = p;
            }
        }
        if (bestCorner == null) {
            // Fallback : puit le plus proche tous étages
            for (BlockPos p : puits) {
                double cx = p.getX() + half + 0.5;
                double cz = p.getZ() + half + 0.5;
                double d = (cx - px) * (cx - px) + (cz - pz) * (cz - pz);
                if (d < bestDist) {
                    bestDist = d;
                    bestCorner = p;
                }
            }
        }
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
        boolean hasDent = isDentDeLoup(player.getMainHandStack())
            || isDentDeLoup(player.getOffHandStack());

        ServerWorld world = player.getServerWorld();
        var scoreboard = world.getScoreboard();

        Team redTeam = scoreboard.getTeam("red_glowing");
        if (redTeam == null) {
            redTeam = scoreboard.addTeam("red_glowing");
            redTeam.setColor(net.minecraft.util.Formatting.RED);
        }

        double radius = 10.0;
        Box box = player.getBoundingBox().expand(radius);

        for (var entity : world.getOtherEntities(player, box)) {
            if (!(entity instanceof LivingEntity living)) continue;
            if (living instanceof PlayerEntity) continue;
            String uuidStr = living.getUuidAsString();

            if (hasDent && living.getHealth() / living.getMaxHealth() <= 0.4f
                && player.squaredDistanceTo(living) <= radius * radius) {
                living.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(
                    net.minecraft.entity.effect.StatusEffects.GLOWING, 10, 0, true, false, false));
                if (scoreboard.getScoreHolderTeam(uuidStr) != redTeam) {
                    scoreboard.addScoreHolderToTeam(uuidStr, redTeam);
                }
            } else {
                if (living.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.GLOWING)) {
                    living.removeStatusEffect(net.minecraft.entity.effect.StatusEffects.GLOWING);
                }
                if (scoreboard.getScoreHolderTeam(uuidStr) == redTeam) {
                    scoreboard.removeScoreHolderFromTeam(uuidStr, redTeam);
                }
            }
        }

        // Nettoyage : retirer de l'équipe les entités mortes/disparues
        for (String member : java.util.List.copyOf(redTeam.getPlayerList())) {
            try {
                java.util.UUID uuid = java.util.UUID.fromString(member);
                Entity memberEntity = world.getEntity(uuid);
                if (memberEntity == null || !memberEntity.isAlive()
                    || (memberEntity instanceof LivingEntity l && !l.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.GLOWING))) {
                    scoreboard.removeScoreHolderFromTeam(member, redTeam);
                }
            } catch (IllegalArgumentException ignored) {}
        }
    }

    public static boolean hasTetralame(ServerPlayerEntity player) {
        return isTetralame(player.getMainHandStack()) || isTetralame(player.getOffHandStack());
    }

    public static boolean isTetralame(ItemStack stack) {
        return !stack.isEmpty() && stack.isOf(net.minecraft.item.Items.NETHERITE_SWORD)
            && stack.contains(net.minecraft.component.DataComponentTypes.CUSTOM_NAME)
            && stack.get(net.minecraft.component.DataComponentTypes.CUSTOM_NAME).getString().contains("Tétralame mort subite");
    }

    public static void handleTetralame(ServerPlayerEntity player) {
        UUID u = player.getUuid();
        var attr = player.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.MAX_HEALTH);
        if (attr == null) return;

        if (hasTetralame(player)) {
            if (attr.getBaseValue() > 1.0) {
                tetralameSavedHealth.put(u, attr.getBaseValue());
                attr.setBaseValue(1.0);
            }
            if (player.getHealth() > 1.0f) {
                player.setHealth(1.0f);
            }
        } else {
            Double saved = tetralameSavedHealth.remove(u);
            if (saved != null) {
                double prevMax = saved;
                float prevHealth = player.getHealth();
                attr.setBaseValue(prevMax);
                player.setHealth((float)(prevHealth > prevMax ? prevMax : Math.max(0.5f, prevHealth)));
            }
        }
    }

    private static boolean isHunterLeggings(ItemStack stack) {
        return !stack.isEmpty() && stack.isOf(Items.CHAINMAIL_LEGGINGS)
            && stack.contains(DataComponentTypes.CUSTOM_NAME)
            && stack.get(DataComponentTypes.CUSTOM_NAME).getString().contains("Jambière du chasseur");
    }

    public static void showHunterCooldown(ServerPlayerEntity player) {
        UUID uuid = player.getUuid();
        boolean hasLegs = isHunterLeggings(player.getInventory().getArmorStack(1));

        // Detect equip → set cooldown
        if (hasLegs && !Boolean.TRUE.equals(hadHunterLegs.get(uuid))) {
            hunterCooldown.put(uuid, System.currentTimeMillis());
        }
        hadHunterLegs.put(uuid, hasLegs);

        if (!hasLegs) {
            hunterCooldown.remove(uuid);
            return;
        }

        Long start = hunterCooldown.get(uuid);
        if (start != null) {
            long remaining = 2000 - (System.currentTimeMillis() - start);
            if (remaining > 0) {
                return;
            }
            hunterCooldown.remove(uuid);
        }

    }

    public static boolean isHunterProne(PlayerEntity player) {
        if (!isHunterLeggings(player.getInventory().getArmorStack(1))) return false;
        if (!player.isSneaking()) return false;

        Long start = hunterCooldown.get(player.getUuid());
        if (start != null && System.currentTimeMillis() - start < 2000) return false;
        return true;
    }

    public static boolean hasSkull(ServerPlayerEntity player) {
        ItemStack helmet = player.getInventory().getArmorStack(3);
        if (helmet.isEmpty() || !helmet.isOf(Items.SKELETON_SKULL)) return false;
        if (!helmet.contains(DataComponentTypes.CUSTOM_NAME)) return false;
        return helmet.get(DataComponentTypes.CUSTOM_NAME).getString().contains("Crâne de squelette");
    }

    public static boolean hasMinerHelmet(ServerPlayerEntity player) {
        ItemStack helmet = player.getInventory().getArmorStack(3);
        if (helmet.isEmpty() || !helmet.isOf(Items.LEATHER_HELMET)) return false;
        if (!helmet.contains(DataComponentTypes.CUSTOM_NAME)) return false;
        return helmet.get(DataComponentTypes.CUSTOM_NAME).getString().contains("Casque du mineur");
    }

    public static void handleMinerHelmet(ServerPlayerEntity player) {
        updatePlayerLight(player, minerLightPositions, hasMinerHelmet(player));
    }

    public static void handleTorchLight(ServerPlayerEntity player) {
        boolean hasTorch = com.dungeonmod.item.TorcheHelper.isTorche(player.getMainHandStack())
            || com.dungeonmod.item.TorcheHelper.isTorche(player.getOffHandStack());
        updatePlayerLight(player, torchLightPositions, hasTorch);
    }

    /** Pose/retire une source de lumière au-dessus de la tête du joueur selon l'équipement actif. */
    private static void updatePlayerLight(ServerPlayerEntity player, Map<UUID, BlockPos> lightPositions, boolean active) {
        UUID uuid = player.getUuid();
        BlockPos prevPos = lightPositions.get(uuid);
        ServerWorld world = player.getServerWorld();
        if (!active) {
            if (prevPos != null) {
                if (world.getBlockState(prevPos).isOf(Blocks.LIGHT)) {
                    world.setBlockState(prevPos, Blocks.AIR.getDefaultState(), 3);
                }
                lightPositions.remove(uuid);
            }
            return;
        }
        BlockPos lightPos = player.getBlockPos().up();
        if (lightPos.equals(prevPos)) return;
        if (prevPos != null && world.getBlockState(prevPos).isOf(Blocks.LIGHT)) {
            world.setBlockState(prevPos, Blocks.AIR.getDefaultState(), 3);
        }
        if (world.getBlockState(lightPos).isAir()) {
            world.setBlockState(lightPos, Blocks.LIGHT.getDefaultState().with(LightBlock.LEVEL_15, 14), 3);
        }
        lightPositions.put(uuid, lightPos);
    }

    public static void preventAzaleaGrowth(ServerPlayerEntity player) {
        if (++azaleaTick % 100 != 0) return; // tous les ~5 secondes
        BlockPos center = player.getBlockPos();
        ServerWorld world = player.getServerWorld();
        int r = 8;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dy = -3; dy <= 5; dy++) {
                    BlockPos p = center.add(dx, dy, dz);
                    BlockState bs = world.getBlockState(p);
                    if (bs.isOf(Blocks.AZALEA) || bs.isOf(Blocks.FLOWERING_AZALEA)) {
                        world.setBlockState(p, bs, 3);
                    }
                }
            }
        }
    }

    public static void handleVoyageurCape(ServerPlayerEntity player) {
        var chest = player.getInventory().getArmorStack(2);
        if (chest.isEmpty() || !chest.isOf(Items.LEATHER_CHESTPLATE)) return;
        if (!chest.contains(DataComponentTypes.CUSTOM_NAME)) return;
        if (!chest.get(DataComponentTypes.CUSTOM_NAME).getString().contains("Cape du voyageur")) return;

        player.addStatusEffect(new StatusEffectInstance(
            StatusEffects.SLOW_FALLING, 15, 0, true, false, false));

        // Contrôles aériens (inactifs au sol et en vol plané élytra)
        if (player.isOnGround() || player.isGliding()) return;

        double vx = player.getVelocity().x;
        double vy = player.getVelocity().y;
        double vz = player.getVelocity().z;

        if (player.isSneaking()) {
            // SHIFT en l'air : plongée rapide vers le sol
            player.setVelocity(vx, CAPE_DIVE_SPEED, vz);
            player.velocityModified = true;
        } else if (capeJumpHeld.contains(player.getUuid())) {
            // ESPACE maintenu : descente ultra lente
            if (vy < CAPE_HOVER_SPEED) {
                player.setVelocity(vx, CAPE_HOVER_SPEED, vz);
                player.velocityModified = true;
            }
        }
    }

    public static boolean hasVoyageurLeggings(ServerPlayerEntity player) {
        var legs = player.getInventory().getArmorStack(1);
        if (legs.isEmpty() || !legs.isOf(Items.LEATHER_LEGGINGS)) return false;
        if (!legs.contains(DataComponentTypes.CUSTOM_NAME)) return false;
        return legs.get(DataComponentTypes.CUSTOM_NAME).getString().contains("Jambière du voyageur");
    }

    public static void handleVoyageurLeggings(ServerPlayerEntity player) {
        UUID uuid = player.getUuid();
        // Seuil : 20% de la sante max (ex. 20 PV → 4, 30 PV → 6)
        boolean lowHealth = player.getHealth() <= player.getMaxHealth() * 0.2f;
        boolean hasLegs = hasVoyageurLeggings(player);
        var attr = player.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);

        if (hasLegs && lowHealth) {
            if (voyageurSpeedSet.add(uuid) && attr != null) {
                attr.addPersistentModifier(new EntityAttributeModifier(VOYAGEUR_SPEED_ID, 0.5, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        } else if (voyageurSpeedSet.remove(uuid) && attr != null) {
            attr.removeModifier(VOYAGEUR_SPEED_ID);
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
        UUID uuid = player.getUuid();
        if (inDungeon) {
            player.getHungerManager().setFoodLevel(17);
            player.getHungerManager().setSaturationLevel(5.0f);
            if (healthSet.add(uuid)) {
                var attr = player.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.MAX_HEALTH);
                if (attr != null) {
                    double ratio = player.getHealth() / attr.getBaseValue();
                    attr.setBaseValue(10.0);
                    player.setHealth((float)(ratio * 10.0));
                }
            }
            BlockPos spawnTarget = lastAnchorSpawn.getOrDefault(uuid, lastDepartPos);
            if (spawnTarget != null) {
                player.setSpawnPoint(net.minecraft.registry.RegistryKey.of(
                    net.minecraft.registry.RegistryKeys.WORLD,
                    player.getWorld().getRegistryKey().getValue()),
                    spawnTarget, 0.0f, true, false);
            }
        } else if (healthSet.remove(uuid)) {
            var attr = player.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.MAX_HEALTH);
            if (attr != null) {
                double ratio = player.getHealth() / attr.getBaseValue();
                attr.setBaseValue(20.0);
                player.setHealth((float)(ratio * 20.0));
            }
        }
    }
}
