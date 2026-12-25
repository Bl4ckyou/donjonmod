package com.dungeonmod.worldgen;

import com.dungeonmod.DungeonMod;
import com.dungeonmod.entity.GoblinEntity;
import com.dungeonmod.entity.GoblinMinibossEntity;
import com.dungeonmod.entity.StoneThrowerGoblinEntity;
import com.dungeonmod.entity.boss.BossRoom;
import net.minecraft.block.BlockState;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Vagues de serviteurs du Roi Gobelin : placement sur des sols libres de la
 * grande salle du Trône (Trône 1 + Trône 2), sans écraser le trône ni les joueurs.
 */
public final class GoblinThroneEncounter {
    private GoblinThroneEncounter() {}

    public enum Kind { NORMAL, THROWER, BIG }

    public record SummonSpec(Kind kind, double x, double y, double z) {}

    /** Construit la liste des apparitions d'une vague (1 = intro, 2 = fureur). */
    public static List<SummonSpec> buildWave(ServerWorld world, BossRoom hall, int groundY, int wave,
                                             double kingX, double kingZ) {
        int total = wave == 1 ? 6 : 7;
        List<Kind> kinds = new ArrayList<>();
        for (int i = 0; i < 3; i++) kinds.add(Kind.NORMAL);
        for (int i = 0; i < 2; i++) kinds.add(Kind.THROWER);
        kinds.add(Kind.BIG);
        if (wave >= 2) kinds.add(Kind.BIG);

        List<double[]> spots = findSpots(world, hall, groundY, total, kingX, kingZ);
        if (spots.isEmpty()) spots = fallbackSpots(hall, groundY, total, kingX, kingZ);
        Collections.shuffle(spots, new java.util.Random(world.random.nextLong()));
        List<SummonSpec> out = new ArrayList<>();
        for (int i = 0; i < total; i++) {
            Kind k = kinds.get(i);
            double[] s = spots.get(i % spots.size());
            // décale légèrement si moins de spots que de serviteurs
            double jitterX = (i >= spots.size()) ? ((i % 2 == 0) ? 0.45 : -0.45) : 0.0;
            out.add(new SummonSpec(k, s[0] + jitterX, s[1], s[2]));
        }
        return out;
    }

    private static List<double[]> findSpots(ServerWorld world, BossRoom hall, int groundY,
                                            int need, double kingX, double kingZ) {
        // Priorité aux places proches du trône (les serviteurs apparaissent autour
        // du roi, visibles dans la caméra d'intro) ; le reste de la salle en secours.
        List<double[]> near = new ArrayList<>();
        List<double[]> far = new ArrayList<>();
        // Les coordonnées du donjon peuvent être négatives : ne jamais borner à 0.
        int minX = hall.minX() + 1, maxX = hall.maxX() - 1;
        int minZ = hall.minZ() + 1, maxZ = hall.maxZ() - 1;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                double dxK = (x + 0.5) - kingX, dzK = (z + 0.5) - kingZ;
                double kingDistSq = dxK * dxK + dzK * dzK;
                if (kingDistSq < 3.0 * 3.0) continue;
                BlockPos floor = new BlockPos(x, groundY - 1, z);
                BlockState below = world.getBlockState(floor);
                if (below.isAir() || !below.isSideSolidFullSquare(world, floor, net.minecraft.util.math.Direction.UP)) continue;
                if (!world.getBlockState(new BlockPos(x, groundY, z)).isAir()) continue;
                if (!world.getBlockState(new BlockPos(x, groundY + 1, z)).isAir()) continue;
                if (!world.getBlockState(new BlockPos(x, groundY + 2, z)).isAir()) continue;
                double d2p = Double.MAX_VALUE;
                for (var p : world.getPlayers()) {
                    double dx = p.getX() - (x + 0.5), dz = p.getZ() - (z + 0.5);
                    d2p = Math.min(d2p, dx * dx + dz * dz);
                }
                if (d2p < 2.0 * 2.0) continue;
                (kingDistSq <= 9.5 * 9.5 ? near : far).add(new double[]{x + 0.5, groundY, z + 0.5});
            }
        }
        List<double[]> chosen = new ArrayList<>();
        while ((!near.isEmpty() || !far.isEmpty()) && chosen.size() < need) {
            List<double[]> pool = !near.isEmpty() ? near : far;
            double[] c = pool.remove(world.random.nextInt(pool.size()));
            boolean tooClose = false;
            for (double[] o : chosen) {
                double dx = o[0] - c[0], dz = o[2] - c[2];
                if (dx * dx + dz * dz < 1.6 * 1.6) { tooClose = true; break; }
            }
            if (tooClose) continue;
            chosen.add(c);
        }
        // Filet de sécurité : complète autour du centre de la salle si la salle est très décorée,
        // sur des colonnes réellement libres (sol solide + 3 blocs d'air).
        while (chosen.size() < need) {
            double[] best = null;
            double bestScore = -1.0;
            for (int x = hall.minX() + 1; x <= hall.maxX() - 1; x++) {
                for (int z = hall.minZ() + 1; z <= hall.maxZ() - 1; z++) {
                    double px = x + 0.5, pz = z + 0.5;
                    double dxK = px - kingX, dzK = pz - kingZ;
                    if (dxK * dxK + dzK * dzK < 2.4 * 2.4) continue;
                    BlockPos floor = new BlockPos(x, groundY - 1, z);
                    BlockState below = world.getBlockState(floor);
                    if (below.isAir() || !below.isSideSolidFullSquare(world, floor, net.minecraft.util.math.Direction.UP)) continue;
                    if (!world.getBlockState(new BlockPos(x, groundY, z)).isAir()) continue;
                    if (!world.getBlockState(new BlockPos(x, groundY + 1, z)).isAir()) continue;
                    if (!world.getBlockState(new BlockPos(x, groundY + 2, z)).isAir()) continue;
                    double d2p = Double.MAX_VALUE;
                    for (var p : world.getPlayers()) {
                        double dx = p.getX() - px, dz = p.getZ() - pz;
                        d2p = Math.min(d2p, dx * dx + dz * dz);
                    }
                    if (d2p < 1.8 * 1.8) continue;
                    double minD = Double.MAX_VALUE;
                    for (double[] o : chosen) {
                        double dx = o[0] - px, dz = o[2] - pz;
                        minD = Math.min(minD, dx * dx + dz * dz);
                    }
                    if (minD <= bestScore) continue;
                    bestScore = minD;
                    best = new double[]{px, groundY, pz};
                }
            }
            if (best == null) break;
            chosen.add(best);
        }
        return chosen;
    }

    /** Dernier recours si aucune colonne libre n'est trouvée : anneau autour du roi, borné à la salle. */
    private static List<double[]> fallbackSpots(BossRoom hall, int groundY, int need,
                                                double kingX, double kingZ) {
        List<double[]> out = new ArrayList<>();
        int minBx = hall.minX() + 2, maxBx = hall.maxX() - 2;
        int minBz = hall.minZ() + 2, maxBz = hall.maxZ() - 2;
        double cx = (minBx + maxBx) * 0.5, cz = (minBz + maxBz) * 0.5;
        double baseR = Math.min(4.0, Math.max(2.5, Math.min(maxBx - minBx, maxBz - minBz) * 0.28));
        for (int i = 0; i < need; i++) {
            double ang = i * (Math.PI * 2.0 / Math.max(1, need)) + 0.35;
            double r = baseR + (i % 2 == 0 ? 0.0 : 0.85);
            double x = Math.floor(MathHelper.clamp(kingX + Math.cos(ang) * r, minBx + 0.5, maxBx + 0.5)) + 0.5;
            double z = Math.floor(MathHelper.clamp(kingZ + Math.sin(ang) * r, minBz + 0.5, maxBz + 0.5)) + 0.5;
            if (Math.abs(x - kingX) < 1.8 && Math.abs(z - kingZ) < 1.8) {
                x = MathHelper.clamp(cx + Math.cos(ang) * baseR, minBx + 0.5, maxBx + 0.5);
                z = MathHelper.clamp(cz + Math.sin(ang) * baseR, minBz + 0.5, maxBz + 0.5);
            }
            out.add(new double[]{x, groundY, z});
        }
        return out;
    }

    /** Fait apparaître un serviteur ; retourne son UUID. */
    public static UUID spawn(ServerWorld world, SummonSpec spec, BossRoom hall, int groundY, boolean frozen) {
        double y = spec.y();
        double buff = DungeonMod.goblinBuffMultiplier();
        if (spec.kind() == Kind.NORMAL) {
            var g = new GoblinEntity(GoblinEntity.TYPE, world);
            g.setPosition(spec.x(), y, spec.z());
            g.setPersistent();
            g.setCustomName(Text.literal("§aGobelin"));
            g.setCustomNameVisible(false);
            var follow = g.getAttributeInstance(EntityAttributes.FOLLOW_RANGE);
            if (follow != null) follow.setBaseValue(8.0);
            var hp = g.getAttributeInstance(EntityAttributes.MAX_HEALTH);
            double baseHealth = GoblinEntity.BASE_MAX_HEALTH;
            double baseDamage = GoblinEntity.BASE_ATTACK_DAMAGE;
            if (hp != null) { hp.setBaseValue(baseHealth * buff); g.setHealth((float) (baseHealth * buff)); }
            var dmg = g.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
            if (dmg != null) dmg.setBaseValue(baseDamage * buff);
            var spd = g.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
            if (spd != null) spd.setBaseValue(spd.getBaseValue() * 1.4);
            com.dungeonmod.util.GoblinSkins.register(g, DungeonMod.TEXTURE_GOBELIN_1);
            if (frozen) { g.setAiDisabled(true); g.setInvulnerable(true); }
            world.spawnEntity(g);
            return g.getUuid();
        }
        if (spec.kind() == Kind.THROWER) {
            var g = new StoneThrowerGoblinEntity(StoneThrowerGoblinEntity.THROWER_TYPE, world);
            g.setPosition(spec.x(), y, spec.z());
            g.setPersistent();
            g.setCustomName(Text.literal("§aGobelin"));
            g.setCustomNameVisible(false);
            var follow = g.getAttributeInstance(EntityAttributes.FOLLOW_RANGE);
            if (follow != null) follow.setBaseValue(10.0);
            var hp = g.getAttributeInstance(EntityAttributes.MAX_HEALTH);
            double baseHealth = StoneThrowerGoblinEntity.BASE_MAX_HEALTH;
            double baseDamage = StoneThrowerGoblinEntity.BASE_ATTACK_DAMAGE;
            if (hp != null) { hp.setBaseValue(baseHealth * buff); g.setHealth((float) (baseHealth * buff)); }
            var dmg = g.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
            if (dmg != null) dmg.setBaseValue(baseDamage * buff);
            com.dungeonmod.util.GoblinSkins.register(g, DungeonMod.TEXTURE_GOBELIN_2);
            if (frozen) { g.setAiDisabled(true); g.setInvulnerable(true); }
            world.spawnEntity(g);
            return g.getUuid();
        }
        var big = new GoblinMinibossEntity(GoblinMinibossEntity.TYPE, world);
        big.setPosition(spec.x(), y, spec.z());
        big.setPersistent();
        big.setCustomName(Text.literal("§cGrand Gobelin"));
        big.setCustomNameVisible(false);
        big.setSummonedAdd(true);
        big.setRoomAnchor(hall.centerX() + 0.5, groundY, hall.centerZ() + 0.5);
        var hp = big.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (hp != null) { hp.setBaseValue(GoblinMinibossEntity.GRAND_GOBELIN_MAX_HEALTH); }
        big.setHealth((float) GoblinMinibossEntity.GRAND_GOBELIN_MAX_HEALTH);
        if (frozen) { big.setAiDisabled(true); big.setInvulnerable(true); }
        world.spawnEntity(big);
        return big.getUuid();
    }
}
