package com.dungeonmod.entity.boss;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.PaneBlock;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.List;

/** Utilitaires partagés pour les grilles de salle de boss et le verrouillage multijoueur. */
public final class BossGate {
    private BossGate() {}

    public static BlockState connectedBars(ServerWorld world, BlockPos pos) {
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

    public static void placeBars(ServerWorld world, List<BlockPos> blocks) {
        for (BlockPos pos : blocks) world.setBlockState(pos, Blocks.IRON_BARS.getDefaultState(), 3);
        for (BlockPos pos : blocks) world.setBlockState(pos, connectedBars(world, pos), 3);
    }

    public static void removeBars(ServerWorld world, List<BlockPos> blocks) {
        for (BlockPos pos : blocks) {
            if (world.getBlockState(pos).isOf(Blocks.IRON_BARS)) {
                world.setBlockState(pos, Blocks.AIR.getDefaultState(), 3);
            }
        }
    }

    public static boolean hasBars(ServerWorld world, List<BlockPos> blocks) {
        for (BlockPos pos : blocks) {
            if (world.getBlockState(pos).isOf(Blocks.IRON_BARS)) return true;
        }
        return false;
    }

    /** Vrai si tous les joueurs non spectateurs du monde sont DANS la salle du boss. */
    public static boolean allInside(ServerWorld world, BossRoom room) {
        if (room == null || !room.isDefined()) return false;
        int count = 0;
        for (ServerPlayerEntity p : world.getPlayers()) {
            if (p.isSpectator()) continue;
            count++;
            if (!room.contains(p.getBlockX(), p.getBlockZ())) return false;
        }
        return count > 0;
    }

    /** Vrai si tous les joueurs du monde (donc du donjon) sont rassemblés autour du point. */
    public static boolean allGathered(ServerWorld world, double x, double y, double z, double radius) {
        int count = 0;
        double r2 = radius * radius;
        for (ServerPlayerEntity p : world.getPlayers()) {
            if (p.isSpectator()) continue;
            count++;
            if (p.squaredDistanceTo(x, y, z) > r2) return false;
        }
        return count > 0;
    }
}
