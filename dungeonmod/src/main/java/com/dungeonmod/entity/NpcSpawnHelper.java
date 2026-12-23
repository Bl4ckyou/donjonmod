package com.dungeonmod.entity;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.List;

public class NpcSpawnHelper {

    public static void scanRoom(ServerWorld world, int wx, int wy, int wz, int size, int roomType) {
        scanRoom(world, wx, wy, wz, size, size, size, roomType);
    }

    public static void scanRoom(ServerWorld world, int wx, int wy, int wz, int width, int height, int depth, int roomType) {
        List<NpcRegistry.NpcEntry> entries = NpcRegistry.getAll();
        if (entries.isEmpty()) return;

        for (int x = wx; x < wx + width; x++) {
            for (int z = wz; z < wz + depth; z++) {
                for (int y = wy; y < wy + height; y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    var state = world.getBlockState(pos);
                    for (var entry : entries) {
                        if (entry.roomType() != roomType || !state.isOf(entry.block())) continue;
                        BlockPos spawnPos = pos.up();
                        if (!world.getBlockState(spawnPos).isAir()) break;
                        if (!world.getEntitiesByClass(
                            BaseNpcEntity.class, new Box(spawnPos).expand(1),
                            e -> e.getType() == entry.type()
                        ).isEmpty()) break;
                        var npc = entry.type().create(world, net.minecraft.entity.SpawnReason.SPAWNER);
                        if (npc != null) {
                            npc.setPos(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5);
                            world.spawnEntity(npc);
                        }
                        break;
                    }
                }
            }
        }
        // Les plans de taverne n'ont qu'un seul marqueur (blanc, dans T3) : sans ce
        // filet, Gaspard/Elias ne spaunaient jamais et Mira seulement en T3.
        if (roomType >= 12 && roomType <= 15) {
            spawnMissingTavernNpcs(world, wx, wy, wz, width, height, depth);
        }
    }

    private static void spawnMissingTavernNpcs(ServerWorld world, int wx, int wy, int wz,
                                               int width, int height, int depth) {
        Box roomBox = new Box(wx, wy, wz, wx + width, wy + height, wz + depth);
        List<BaseNpcEntity> present = world.getEntitiesByClass(BaseNpcEntity.class, roomBox, e -> true);
        List<net.minecraft.entity.EntityType<? extends BaseNpcEntity>> missing = new java.util.ArrayList<>();
        for (var type : NpcRegistry.tavernNpcTypes()) {
            boolean found = present.stream().anyMatch(e -> e.getType() == type);
            if (!found) missing.add(type);
        }
        if (missing.isEmpty()) return;

        List<BlockPos> spots = new java.util.ArrayList<>();
        for (int x = wx + 2; x < wx + width - 2; x++) {
            for (int z = wz + 2; z < wz + depth - 2; z++) {
                for (int y = wy + 1; y < wy + Math.min(height - 2, 4); y++) {
                    BlockPos feet = new BlockPos(x, y, z);
                    if (!world.getBlockState(feet).isAir() || !world.getBlockState(feet.up()).isAir()) continue;
                    if (world.getBlockState(feet.down()).isAir()) continue;
                    if (!world.getBlockState(feet.down()).isSolidBlock(world, feet.down())) continue;
                    boolean occupied = !world.getEntitiesByClass(BaseNpcEntity.class,
                        new Box(feet).expand(1.5), e -> true).isEmpty();
                    if (!occupied) spots.add(feet);
                }
            }
        }
        double cx = wx + width / 2.0, cz = wz + depth / 2.0;
        spots.sort(java.util.Comparator.comparingInt(BlockPos::getY)
            .thenComparingDouble(p -> (p.getX() + 0.5 - cx) * (p.getX() + 0.5 - cx)
                + (p.getZ() + 0.5 - cz) * (p.getZ() + 0.5 - cz)));
        List<BlockPos> chosen = new java.util.ArrayList<>();
        for (var type : missing) {
            BlockPos best = null;
            for (BlockPos spot : spots) {
                if (chosen.contains(spot)) continue;
                boolean tooClose = false;
                for (BlockPos c : chosen) {
                    if (c.getSquaredDistance(spot) < 4.0) { tooClose = true; break; }
                }
                if (!tooClose) { best = spot; break; }
            }
            if (best == null) break;
            chosen.add(best);
            var npc = type.create(world, net.minecraft.entity.SpawnReason.SPAWNER);
            if (npc != null) {
                npc.setPos(best.getX() + 0.5, best.getY(), best.getZ() + 0.5);
                world.spawnEntity(npc);
            }
        }
    }
}
