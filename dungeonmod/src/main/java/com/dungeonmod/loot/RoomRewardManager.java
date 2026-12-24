package com.dungeonmod.loot;

import com.dungeonmod.DungeonMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import com.dungeonmod.block.RewardChests;
import com.dungeonmod.entity.boss.BossCutsceneBase;
import com.dungeonmod.entity.boss.BossRoom;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Coffre de recompense de salle : quand tous les monstres d'une salle M sont
 * tues, un coffre apparait sur un bloc d'air au-dessus du sol.
 * L'état est porté par une data attachment sur le monde du donjon.
 */
public final class RoomRewardManager {
    private RoomRewardManager() {}

    private static final class State {
        final Map<BlockPos, Set<UUID>> roomMobs = new HashMap<>();
        final Map<UUID, BlockPos> mobPos = new HashMap<>();
        final Map<UUID, Integer> missingTicks = new HashMap<>();
        final Map<BlockPos, String> roomLootKeys = new HashMap<>();
        final Map<BlockPos, int[]> roomSizes = new HashMap<>();
        final Map<BlockPos, double[]> chestCenters = new HashMap<>();
        final Set<BlockPos> rewardedRooms = new HashSet<>();
        final Set<BlockPos> minibossRooms = new HashSet<>();

        void clear() {
            roomMobs.clear();
            mobPos.clear();
            missingTicks.clear();
            roomLootKeys.clear();
            roomSizes.clear();
            chestCenters.clear();
            rewardedRooms.clear();
            minibossRooms.clear();
        }
    }

    private static final AttachmentType<State> STATE = AttachmentRegistry.createDefaulted(
        Identifier.of(DungeonMod.MOD_ID, "room_rewards"), State::new);

    private static State state(ServerWorld world) {
        return ((AttachmentTarget) (Object) world).getAttachedOrCreate(STATE);
    }

    private static final int ROOM_SIZE = 10;
    private static final int MISSING_DEAD_TICKS = 30;
    private static final int CHECK_INTERVAL = 8;

    public static void clear(ServerWorld world) {
        state(world).clear();
    }

    public static void registerRoom(ServerWorld world, BlockPos roomCorner, String lootKey) {
        registerRoom(world, roomCorner, lootKey, ROOM_SIZE, ROOM_SIZE);
    }

    /** Enregistre une salle de recompense de dimensions explicites (grandes salles). */
    public static void registerRoom(ServerWorld world, BlockPos roomCorner, String lootKey, int width, int depth) {
        registerRoom(world, roomCorner, lootKey, width, depth, false);
    }

    /** Enregistre une salle de recompense ; {@code miniboss} choisit le coffre haut de gamme. */
    public static void registerRoom(ServerWorld world, BlockPos roomCorner, String lootKey, int width, int depth,
                                    boolean miniboss) {
        State st = state(world);
        st.roomLootKeys.put(roomCorner, lootKey);
        st.roomSizes.put(roomCorner, new int[]{Math.max(1, width), Math.max(1, depth)});
        if (miniboss) st.minibossRooms.add(roomCorner);
    }

    /** Force le coffre de cette salle à apparaître au plus près d'un centre donné. */
    public static void registerChestCenter(ServerWorld world, BlockPos roomCorner, double x, double y, double z) {
        state(world).chestCenters.put(roomCorner, new double[]{x, y, z});
    }

    public static boolean isRewarded(ServerWorld world, BlockPos roomCorner) {
        return state(world).rewardedRooms.contains(roomCorner);
    }

    public static void registerMob(ServerWorld world, BlockPos roomCorner, UUID mobUuid, BlockPos mobPos) {
        State state = state(world);
        state.roomMobs.computeIfAbsent(roomCorner, k -> new HashSet<>()).add(mobUuid);
        state.mobPos.put(mobUuid, mobPos);
    }

    public static void checkRooms(ServerWorld world) {
        State state = state(world);
        if (state.roomMobs.isEmpty()) return;
        if (world.getTime() % CHECK_INTERVAL != 0) return;
        var it = state.roomMobs.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            BlockPos room = e.getKey();
            if (state.rewardedRooms.contains(room)) {
                it.remove();
                state.roomLootKeys.remove(room);
                state.roomSizes.remove(room);
                state.chestCenters.remove(room);
                state.minibossRooms.remove(room);
                continue;
            }
            Set<UUID> mobs = e.getValue();
            mobs.removeIf(uuid -> isDefinitivelyDead(world, state, uuid));
            if (mobs.isEmpty()) {
                if (!world.isChunkLoaded(room.getX() >> 4, room.getZ() >> 4)) continue;
                // Ne retirer la salle que si le coffre a pu être posé (sinon on
                // réessaiera au prochain passage au lieu de perdre la récompense).
                if (spawnRewardChest(world, state, room)) {
                    it.remove();
                    state.roomLootKeys.remove(room);
                    state.roomSizes.remove(room);
                    state.chestCenters.remove(room);
                    state.minibossRooms.remove(room);
                }
            }
        }
    }

    private static boolean isDefinitivelyDead(ServerWorld world, State state, UUID uuid) {
        var ent = world.getEntity(uuid);
        if (ent != null) {
            state.missingTicks.remove(uuid);
            if (!ent.isAlive()) {
                state.mobPos.remove(uuid);
                return true;
            }
            return false;
        }
        BlockPos pos = state.mobPos.get(uuid);
        if (pos == null) {
            state.missingTicks.remove(uuid);
            return true;
        }
        if (!world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) {
            state.missingTicks.remove(uuid);
            return false;
        }
        int ticks = state.missingTicks.merge(uuid, 1, Integer::sum);
        if (ticks >= MISSING_DEAD_TICKS) {
            state.missingTicks.remove(uuid);
            state.mobPos.remove(uuid);
            return true;
        }
        return false;
    }

    private static boolean spawnRewardChest(ServerWorld world, State state, BlockPos roomCorner) {
        int[] sz = state.roomSizes.getOrDefault(roomCorner, new int[]{ROOM_SIZE, ROOM_SIZE});
        BlockPos chestPos = null;
        double[] center = state.chestCenters.get(roomCorner);
        if (center != null) {
            BossRoom bounds = new BossRoom(roomCorner.getX(), roomCorner.getX() + sz[0],
                roomCorner.getZ(), roomCorner.getZ() + sz[1], 0f);
            chestPos = BossCutsceneBase.findChestPos(world, bounds, center[0], center[1], center[2], true, 4);
        }
        if (chestPos == null) chestPos = findChestSpot(world, roomCorner, sz[0], sz[1]);
        if (chestPos == null) {
            System.out.println("[RoomReward] ECHEC findChestSpot dans la salle " + roomCorner);
            return false;
        }
        boolean miniboss = state.minibossRooms.contains(roomCorner);
        var chestBlock = miniboss ? RewardChests.COFFRE_MINIBOSS : RewardChests.COFFRE_MONSTRE;
        net.minecraft.util.math.Direction[] horizontals = {
            net.minecraft.util.math.Direction.NORTH, net.minecraft.util.math.Direction.EAST,
            net.minecraft.util.math.Direction.SOUTH, net.minecraft.util.math.Direction.WEST
        };
        var facing = horizontals[world.random.nextInt(horizontals.length)];
        world.setBlockState(chestPos, RewardChests.state(chestBlock, facing, false), 3);
        String lootKey = state.roomLootKeys.getOrDefault(roomCorner, "M");
        DungeonLoot.fillChest(world, chestPos, new java.util.Random(), lootKey, roomCorner.getY());
        world.playSound(null, chestPos, net.minecraft.sound.SoundEvents.ENTITY_PLAYER_LEVELUP,
            net.minecraft.sound.SoundCategory.BLOCKS, miniboss ? 1.15f : 1.0f, miniboss ? 0.85f : 1.0f);
        world.spawnParticles(net.minecraft.particle.ParticleTypes.POOF,
            chestPos.getX() + 0.5, chestPos.getY() + 0.6, chestPos.getZ() + 0.5,
            miniboss ? 20 : 12, 0.7, 0.45, 0.7, 0.025);
        state.rewardedRooms.add(roomCorner);
        System.out.println("[RoomReward] Coffre place a " + chestPos + " (salle " + roomCorner + ")");
        return true;
    }

    private static BlockPos findChestSpot(ServerWorld world, BlockPos roomCorner, int width, int depth) {
        int baseX = roomCorner.getX();
        int baseY = roomCorner.getY();
        int baseZ = roomCorner.getZ();
        for (int attempt = 0; attempt < 80; attempt++) {
            int rx = baseX + world.random.nextInt(width);
            int rz = baseZ + world.random.nextInt(depth);
            BlockPos p = new BlockPos(rx, baseY + 1, rz);
            if (!world.getBlockState(p).isAir()) continue;
            if (world.getBlockState(p.down()).isAir()) continue;
            if (!world.getBlockState(p.up()).isAir()) continue;
            return p;
        }
        return null;
    }

    public static NbtList writeToNbt(ServerWorld world) {
        NbtList list = new NbtList();
        if (world == null) return list;
        for (BlockPos p : state(world).rewardedRooms) {
            NbtCompound t = new NbtCompound();
            t.putInt("x", p.getX());
            t.putInt("y", p.getY());
            t.putInt("z", p.getZ());
            list.add(t);
        }
        return list;
    }

    public static void readFromNbt(ServerWorld world, NbtList list) {
        if (world == null) return;
        State state = state(world);
        state.rewardedRooms.clear();
        if (list != null) {
            for (int i = 0; i < list.size(); i++) {
                NbtCompound t = list.getCompound(i);
                state.rewardedRooms.add(new BlockPos(t.getInt("x"), t.getInt("y"), t.getInt("z")));
            }
        }
        state.roomMobs.clear();
        state.mobPos.clear();
        state.missingTicks.clear();
        state.roomLootKeys.clear();
        state.roomSizes.clear();
        state.chestCenters.clear();
        state.minibossRooms.clear();
    }
}
