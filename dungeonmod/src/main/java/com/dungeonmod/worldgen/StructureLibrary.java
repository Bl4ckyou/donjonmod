package com.dungeonmod.worldgen;

import com.dungeonmod.loot.DungeonLoot;
import com.dungeonmod.worldgen.DungeonGenerator.Point;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtDouble;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtSizeTracker;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Property;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Charge et conserve les structures NBT, détecte leurs ports et applique
 * placements/rotations. Aucun état de donjon ici : uniquement la bibliothèque
 * statique des plans de salles.
 */
final class StructureLibrary {

    static final int CELL = 10;

    private static final Map<String, BlockState[][][]> CACHE = new HashMap<>();
    private record EntityTemplate(NbtCompound nbt, double x, double y, double z) {}
    private record LoadedStructure(BlockState[][][] blocks, List<EntityTemplate> entities) {}
    private static final Map<String, List<EntityTemplate>> ENTITY_CACHE = new HashMap<>();
    private static final Map<String, int[]> ROOM_PORTS = new HashMap<>();
    private static final Map<String, int[]> ROOM_PURPLE_PORTS = new HashMap<>();
    private static final Map<String, int[]> ROOM_WHITE_PRISON_PORTS = new HashMap<>();

    private static final Identifier LIGHT_BLUE_WOOL = Identifier.of("light_blue_wool");
    private static final Identifier PURPLE_WOOL = Identifier.of("purple_wool");
    private static final Identifier WHITE_WOOL = Identifier.of("white_wool");

    private static final List<String> CJ_TYPES = List.of("CJ1", "CJ2", "CJ3");

    private static int structSizeX = 10, structSizeY = 10, structSizeZ = 10;
    private static boolean loaded = false;

    private StructureLibrary() {}

    // ===================== Accès aux données =====================

    static BlockState[][][] getData(String id) {
        return CACHE.get(id);
    }

    static boolean hasData(String id) {
        return CACHE.containsKey(id);
    }

    static int[] getPorts(String id) {
        return ROOM_PORTS.get(id);
    }

    static int[] getPurplePorts(String id) {
        return ROOM_PURPLE_PORTS.get(id);
    }

    static int[] getWhitePrisonPorts(String id) {
        return ROOM_WHITE_PRISON_PORTS.get(id);
    }

    static int[] getRoomPorts(int type, String[] typeNames) {
        String name = (type >= 0 && type < typeNames.length) ? typeNames[type] : "";
        return ROOM_PORTS.getOrDefault(name, new int[]{3, 1});
    }

    static int getStructSizeX() { return structSizeX; }
    static int getStructSizeY() { return structSizeY; }
    static int getStructSizeZ() { return structSizeZ; }

    static BlockState[][][] getCentraleData() { return CACHE.get("Centrale"); }

    // ===================== Enregistrement dynamique des salles =====================

    private static void registerRoom(String id, String nbtPath) {
        LoadedStructure ls = loadNbt(nbtPath);
        if (ls == null) return;
        BlockState[][][] data = ls.blocks();
        CACHE.put(id, data);
        if (!ls.entities().isEmpty()) ENTITY_CACHE.put(id, ls.entities());
        int[] ports = detectPorts(data);
        if (ports.length > 0) ROOM_PORTS.put(id, ports);

        int[] purple = detectPurplePorts(data);
        if (purple.length > 0) ROOM_PURPLE_PORTS.put(id, purple);

        int[] whitePrison = detectWhitePrisonPorts(data);
        if (whitePrison.length > 0) ROOM_WHITE_PRISON_PORTS.put(id, whitePrison);
    }

    private static void registerVariant(String id, String nbtPath) {
        LoadedStructure ls = loadNbt(nbtPath);
        if (ls == null) return;
        CACHE.put(id, ls.blocks());
        if (!ls.entities().isEmpty()) ENTITY_CACHE.put(id, ls.entities());
    }

    static void loadAll() {
        if (loaded) return;
        try {
            // Couloirs & Intersections Grottes
            registerRoom("C1", "/test_structures/couloir_grotte_1.nbt");
            registerRoom("C2", "/test_structures/couloir_grotte_2.nbt");
            registerRoom("C3", "/test_structures/couloir_grotte_3.nbt");
            registerRoom("I2", "/test_structures/intersection_grotte_2.nbt");
            registerRoom("I3", "/test_structures/intersection_grotte_3.nbt");
            registerRoom("I4", "/test_structures/intersection_grotte_4.nbt");
            registerRoom("cul", "/test_structures/cul_de_sac_grotte_1.nbt");
            registerRoom("porte", "/test_structures/couloir_porte_grotte_1.nbt");

            // Salles spéciales Grottes
            registerRoom("D", "/test_structures/salle_depart.nbt");
            registerRoom("Prison", "/test_structures/salle_prison.nbt");
            registerRoom("Loot1", "/test_structures/salle_loot_1.nbt");
            registerRoom("GardeManger", "/test_structures/salle_garde_manger.nbt");
            registerRoom("M1", "/test_structures/salle_monstre_1.nbt");
            registerRoom("M2", "/test_structures/salle_monstre_2.nbt");
            registerRoom("M5", "/test_structures/salle_monstre_5.nbt");
            registerRoom("fontaine", "/test_structures/fontaine.nbt");
            registerRoom("puit", "/test_structures/couloir_puit.nbt");

            // Taverne
            registerRoom("T1", "/test_structures/taverne_coin_1.nbt");
            registerRoom("T2", "/test_structures/taverne_coin_2.nbt");
            registerRoom("T3", "/test_structures/taverne_coin_3.nbt");
            registerRoom("T4", "/test_structures/taverne_coin_4.nbt");

            // Donjon P3
            registerRoom("CJ1", "/test_structures/couloir_donjon_1.nbt");
            registerRoom("CJ2", "/test_structures/couloir_donjon_2.nbt");
            registerRoom("CJ3", "/test_structures/couloir_donjon_3.nbt");
            registerRoom("IJ2", "/test_structures/intersection_donjon_2.nbt");
            registerRoom("IJ3", "/test_structures/intersection_donjon_3.nbt");
            registerRoom("IJ4", "/test_structures/intersection_donjon_4.nbt");
            registerRoom("MJ1", "/test_structures/salle_mob_donjon_1.nbt");
            registerRoom("MJ2", "/test_structures/salle_mob_donjon_2.nbt");
            registerRoom("MJ3", "/test_structures/salle_mob_donjon_3.nbt");
            registerRoom("MJ4", "/test_structures/salle_mob_donjon_4.nbt");
            registerRoom("MJ5", "/test_structures/salle_mob_donjon_5.nbt");
            registerRoom("Lootdj1", "/test_structures/salle_loot_donjon_1.nbt");
            registerRoom("Lootdj2", "/test_structures/salle_loot_donjon_2.nbt");
            registerRoom("Lootdj3", "/test_structures/salle_loot_donjon_3.nbt");

            // Campement
            registerRoom("Ca1", "/test_structures/campement_1.nbt");
            registerRoom("Ca2", "/test_structures/campement_2.nbt");
            registerRoom("Ca3", "/test_structures/campement_3_ferme.nbt");
            registerVariant("Ca3Open", "/test_structures/campement_3_ouvert.nbt");
            registerRoom("Ca4", "/test_structures/campement_4.nbt");
            registerRoom("CC1", "/test_structures/camp_central_1.nbt");
            registerRoom("CC2", "/test_structures/camp_central_2.nbt");
            registerRoom("CC3", "/test_structures/camp_central_3.nbt");
            registerRoom("CC4", "/test_structures/camp_central_4.nbt");
            registerRoom("Int1", "/test_structures/salle_intendant_1.nbt");
            registerRoom("Int2", "/test_structures/salle_intendant_2.nbt");
            registerRoom("Int3", "/test_structures/salle_intendant_3.nbt");
            registerRoom("Arbre", "/test_structures/salle_arbre.nbt");
            registerRoom("Orc", "/test_structures/salle_orc.nbt");
            // Porte caverne (et non donjon) pour la salle Orc en P1 et le Temple en P4.
            registerRoom("PorteDonjon", "/test_structures/couloir_porte_grotte_1.nbt");
            registerRoom("Temple", "/test_structures/temple_ferme.nbt");
            registerVariant("TempleOpen", "/test_structures/temple_ouvert.nbt");
            registerRoom("TroneG1", "/test_structures/salle_trone_gobelin_1.nbt");
            registerRoom("TroneG2", "/test_structures/salle_trone_gobelin_2.nbt");
            registerRoom("Fin1", "/test_structures/salle_fin.nbt");
            registerRoom("Fin2", "/test_structures/salle_fin2.nbt");

            // Donjon Salles Hautes
            registerRoom("Bib1", "/test_structures/bibliotheque_1.nbt");
            registerRoom("Bib2", "/test_structures/bibliotheque_2_ferme.nbt");
            registerVariant("Bib2Open", "/test_structures/bibliotheque_2_ouverte.nbt");
            registerRoom("Shop", "/test_structures/salle_shop.nbt");
            registerRoom("porte2", "/test_structures/couloir_porte_grotte_1.nbt");
            registerRoom("porte3", "/test_structures/cul_de_sac_donjon_1.nbt");
            registerRoom("culDJ", "/test_structures/cul_de_sac_donjon_1.nbt");
            registerRoom("M3", "/test_structures/salle_monstre_3.nbt");
            registerRoom("M4", "/test_structures/salle_monstre_4.nbt");
            registerRoom("Ogre", "/test_structures/salle_ogre.nbt");
            registerRoom("PuitDJ", "/test_structures/couloir_puit_donjon_1.nbt");
            registerRoom("Jardin", "/test_structures/salle_jardin.nbt");
            registerRoom("Statue", "/test_structures/salle_statue.nbt");
            registerRoom("Centrale", "/test_structures/salle_centrale.nbt");
            // Entree basse reelle du NBT : face nord de la cellule (1,0) du carre 2x2.
            ROOM_PORTS.put("Centrale", new int[]{3});

            registerRoom("MarchandNoir", "/test_structures/salle_marchand_noir.nbt");
            registerRoom("Chapelle1", "/test_structures/salle_chapelle_1.nbt");
            registerRoom("Chapelle2", "/test_structures/salle_chapelle_2_ouverte.nbt");
            registerRoom("Crypte1", "/test_structures/salle_crypte_1.nbt");
            registerRoom("Crypte2", "/test_structures/salle_crypte_2.nbt");

            // Bloc Prison
            registerRoom("PrisonC1", "/test_structures/salle_prison_centrale_1.nbt");
            registerRoom("PrisonC2", "/test_structures/salle_prison_centrale_2.nbt");
            registerRoom("PrisonC3", "/test_structures/salle_prison_centrale_3.nbt");
            registerRoom("PrisonC4", "/test_structures/salle_prison_centrale_4.nbt");

            // Village Gobelin
            registerRoom("PorteGob", "/test_structures/porte_gobelin_ferme.nbt");
            registerVariant("PorteGobOpen", "/test_structures/porte_gobelin_ouverte.nbt");
            registerRoom("CG1", "/test_structures/couloir_gobelin_1.nbt");
            registerRoom("GI2", "/test_structures/intersection_gobelin_2.nbt");
            registerRoom("GI3", "/test_structures/intersection_gobelin_3.nbt");
            registerRoom("GI4", "/test_structures/intersection_gobelin_4.nbt");
            registerRoom("PuitG", "/test_structures/salle_gobelin_puit.nbt");
            registerRoom("MarchG", "/test_structures/salle_gobelin_marchand.nbt");
            registerRoom("ArmG", "/test_structures/armurerie_gobelin.nbt");
            registerRoom("CDG", "/test_structures/cul_de_sac_gobelin_1.nbt");
            registerRoom("MG1", "/test_structures/maison_gobelin_1.nbt");
            registerRoom("MG2", "/test_structures/maison_gobelin_2.nbt");
            registerRoom("MG3", "/test_structures/maison_gobelin_3.nbt");
            registerRoom("TresorG", "/test_structures/tresor_gobelin.nbt");

            loaded = true;
            System.out.println("[DungeonPlacer] Chargement de " + CACHE.size() + " structures réussi !");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ===================== Ports =====================

    static int[] getWorldPorts(String typeKey, int rot) {
        int[] local = ROOM_PORTS.getOrDefault(typeKey, new int[]{3, 1});
        int[] world = new int[local.length];
        for (int i = 0; i < local.length; i++) world[i] = (local[i] + rot) % 4;
        return world;
    }

    private static int[] portsArray(boolean north, boolean south, boolean east, boolean west) {
        List<Integer> ports = new ArrayList<>(4);
        if (north) ports.add(3);
        if (south) ports.add(1);
        if (east) ports.add(0);
        if (west) ports.add(2);
        return ports.stream().mapToInt(Integer::intValue).toArray();
    }

    private static int[] detectPorts(BlockState[][][] data) {
        if (data == null) return new int[0];
        int sx = data.length, sy = data[0].length, sz = data[0][0].length;
        boolean n = false, s = false, e = false, w = false;
        for (int y = 0; y < Math.min(sy, 10); y++) {
            int tn = 0, ts = 0, te = 0, tw = 0;
            for (int i = 0; i < sx; i++) { tn = isWoolPort(data[i][y][0]) ? tn + 1 : 0; if (tn >= 5) n = true; }
            for (int i = 0; i < sx; i++) { ts = isWoolPort(data[i][y][sz - 1]) ? ts + 1 : 0; if (ts >= 5) s = true; }
            for (int z = 0; z < sz; z++) { tw = isWoolPort(data[0][y][z]) ? tw + 1 : 0; if (tw >= 5) w = true; }
            for (int z = 0; z < sz; z++) { te = isWoolPort(data[sx - 1][y][z]) ? te + 1 : 0; if (te >= 5) e = true; }
        }
        return portsArray(n, s, e, w);
    }

    private static int[] detectPurplePorts(BlockState[][][] data) {
        if (data == null) return new int[0];
        int sx = data.length, sy = data[0].length, sz = data[0][0].length;
        boolean n = false, s = false, e = false, w = false;
        for (int y = 0; y < Math.min(sy, 12); y++) {
            for (int i = 0; i < sx; i++) { if (isWool(data[i][y][0], PURPLE_WOOL)) n = true; }
            for (int i = 0; i < sx; i++) { if (isWool(data[i][y][sz - 1], PURPLE_WOOL)) s = true; }
            for (int z = 0; z < sz; z++) { if (isWool(data[0][y][z], PURPLE_WOOL)) w = true; }
            for (int z = 0; z < sz; z++) { if (isWool(data[sx - 1][y][z], PURPLE_WOOL)) e = true; }
        }
        return portsArray(n, s, e, w);
    }

    private static int[] detectWhitePrisonPorts(BlockState[][][] data) {
        if (data == null) return new int[0];
        int sx = data.length, sy = data[0].length, sz = data[0][0].length;
        boolean n = false, s = false, e = false, w = false;
        for (int y = 0; y < Math.min(sy, 12); y++) {
            int tn = 0, ts = 0, te = 0, tw = 0;
            for (int i = 0; i < sx; i++) { if (isWool(data[i][y][0], WHITE_WOOL)) tn++; }
            for (int i = 0; i < sx; i++) { if (isWool(data[i][y][sz - 1], WHITE_WOOL)) ts++; }
            for (int z = 0; z < sz; z++) { if (isWool(data[0][y][z], WHITE_WOOL)) tw++; }
            for (int z = 0; z < sz; z++) { if (isWool(data[sx - 1][y][z], WHITE_WOOL)) te++; }
            if (tn == 2) n = true;
            if (ts == 2) s = true;
            if (tw == 2) w = true;
            if (te == 2) e = true;
        }
        return portsArray(n, s, e, w);
    }

    private static boolean isWoolPort(BlockState state) {
        if (state == null || state.isAir()) return false;
        Identifier id = Registries.BLOCK.getId(state.getBlock());
        return LIGHT_BLUE_WOOL.equals(id) || PURPLE_WOOL.equals(id);
    }

    private static boolean isWool(BlockState state, Identifier woolId) {
        return state != null && !state.isAir() && woolId.equals(Registries.BLOCK.getId(state.getBlock()));
    }

    static Map<Point, String> detectCentraleExits(BlockState[][][] data, int hubX, int hubZ, int level, Random rng) {
        Map<Point, String> exits = new HashMap<>();
        if (data == null) return exits;
        int sx = data.length, sy = data[0].length, sz = data[0][0].length;
        RoomType.Size3D hubSize = RoomType.CENTRALE.size;
        for (int y = 0; y < sy; y++) {
            for (int x = 0; x < sx; x++) {
                for (int z = 0; z < sz; z++) {
                    if (!isWool(data[x][y][z], PURPLE_WOOL)) continue;
                    int ex, ez;
                    if (x == 0) { ex = hubX - 1; ez = hubZ + (z / CELL); }
                    else if (x == sx - 1) { ex = hubX + hubSize.x(); ez = hubZ + (z / CELL); }
                    else if (z == 0) { ex = hubX + (x / CELL); ez = hubZ - 1; }
                    else if (z == sz - 1) { ex = hubX + (x / CELL); ez = hubZ + hubSize.z(); }
                    else continue;
                    exits.putIfAbsent(new Point(ex, ez, level), CJ_TYPES.get(rng.nextInt(3)));
                }
            }
        }
        return exits;
    }

    // ===================== Chargement NBT =====================

    private static LoadedStructure loadNbt(String path) {
        try {
            URL url = StructureLibrary.class.getResource(path);
            if (url == null) return null;
            try (InputStream is = url.openStream()) {
                NbtCompound nbt = NbtIo.readCompressed(is, NbtSizeTracker.ofUnlimitedBytes());

                int sx, sy, sz;
                int[] sizeArr = nbt.getIntArray("size");
                if (sizeArr.length == 0) {
                    NbtList sl = nbt.getList("size", 3);
                    sx = sl.getInt(0); sy = sl.getInt(1); sz = sl.getInt(2);
                } else {
                    sx = sizeArr[0]; sy = sizeArr[1]; sz = sizeArr[2];
                }

                NbtList palList = nbt.getList("palette", 10);
                List<BlockState> palette = new ArrayList<>();
                for (int i = 0; i < palList.size(); i++) palette.add(parseBlockState(palList.getCompound(i)));

                BlockState[][][] data = new BlockState[sx][sy][sz];
                NbtList bl = nbt.getList("blocks", 10);
                for (int i = 0; i < bl.size(); i++) {
                    NbtCompound ent = bl.getCompound(i);
                    int[] pos = ent.getIntArray("pos");
                    NbtList posList = pos.length > 0 ? null : ent.getList("pos", 3);
                    int x = pos.length > 0 ? pos[0] : posList.getInt(0);
                    int y = pos.length > 0 ? pos[1] : posList.getInt(1);
                    int z = pos.length > 0 ? pos[2] : posList.getInt(2);
                    if (x >= 0 && x < sx && y >= 0 && y < sy && z >= 0 && z < sz) {
                        data[x][y][z] = palette.get(ent.getInt("state"));
                    }
                }
                List<EntityTemplate> entities = new ArrayList<>();
                NbtList el = nbt.getList("entities", 10);
                for (int i = 0; i < el.size(); i++) {
                    NbtCompound ent = el.getCompound(i);
                    if (!ent.contains("nbt")) continue;
                    NbtCompound entityNbt = ent.getCompound("nbt").copy();
                    double ex = 0, ey = 0, ez = 0;
                    NbtList posList = ent.getList("pos", 6);
                    if (posList.isEmpty()) posList = ent.getList("pos", 5);
                    if (posList.isEmpty()) posList = ent.getList("pos", 3);
                    if (posList.size() >= 3) {
                        ex = posList.getDouble(0); ey = posList.getDouble(1); ez = posList.getDouble(2);
                    } else if (ent.contains("blockPos")) {
                        int[] bp = ent.getIntArray("blockPos");
                        if (bp.length >= 3) { ex = bp[0]; ey = bp[1]; ez = bp[2]; }
                    }
                    entities.add(new EntityTemplate(entityNbt, ex, ey, ez));
                }
                if (structSizeX == 0) { structSizeX = sx; structSizeY = sy; structSizeZ = sz; }
                return new LoadedStructure(data, entities);
            }
        } catch (Exception e) {
            System.err.println("[DungeonPlacer] Erreur chargement " + path + ": " + e.getMessage());
            return null;
        }
    }

    // ===================== Placement & rotation =====================

    static void placeRoom(ServerWorld world, int ox, int oy, int oz, BlockState[][][] data, int rotation, String roomType) {
        if (data == null) return;
        int sx = data.length, sy = data[0].length, sz = data[0][0].length;

        // Passe 1 : tout sauf les barres de fer / chaînes (mise à jour complète des voisins)
        for (int x = 0; x < sx; x++) for (int y = 0; y < sy; y++) for (int z = 0; z < sz; z++) {
            BlockState state = data[x][y][z];
            if (state == null || state.isAir() || isIronBars(state)) continue;
            int rx = rotateX(x, z, rotation, sx, sz), rz = rotateZ(x, z, rotation, sx, sz);
            world.setBlockState(new BlockPos(ox + rx, oy + y, oz + rz), rotateBlockState(state, rotation), 18);
        }
        // Passe 2 : barres de fer / chaînes (sans propagation de mise à jour)
        for (int x = 0; x < sx; x++) for (int y = 0; y < sy; y++) for (int z = 0; z < sz; z++) {
            BlockState state = data[x][y][z];
            if (state == null || state.isAir() || !isIronBars(state)) continue;
            int rx = rotateX(x, z, rotation, sx, sz), rz = rotateZ(x, z, rotation, sx, sz);
            world.setBlockState(new BlockPos(ox + rx, oy + y, oz + rz), rotateBlockState(state, rotation), 3);
        }

        Random rand = new Random();
        for (int x = 0; x < sx; x++) for (int y = 0; y < sy; y++) for (int z = 0; z < sz; z++) {
            BlockState state = data[x][y][z];
            if (state == null) continue;
            if (state.isOf(Blocks.BARREL)) {
                int rx = rotateX(x, z, rotation, sx, sz), rz = rotateZ(x, z, rotation, sx, sz);
                DungeonLoot.fillBarrel(world, new BlockPos(ox + rx, oy + y, oz + rz), rand);
            } else if (state.isOf(Blocks.CHEST) || state.isOf(Blocks.TRAPPED_CHEST)) {
                int rx = rotateX(x, z, rotation, sx, sz), rz = rotateZ(x, z, rotation, sx, sz);
                DungeonLoot.fillChest(world, new BlockPos(ox + rx, oy + y, oz + rz), rand, roomType, oy);
            }
        }
        spawnStructureEntities(world, ox, oy, oz, sx, sz, rotation, ENTITY_CACHE.get(roomType));
    }

    /** Spawn les entites sauvegardees dans le NBT (mannequins/armor stands, etc.). */
    private static void spawnStructureEntities(ServerWorld world, int ox, int oy, int oz,
                                               int sx, int sz, int rotation, List<EntityTemplate> templates) {
        if (templates == null || templates.isEmpty()) return;
        int rot = Math.floorMod(rotation, 4);
        for (EntityTemplate t : templates) {
            double rx, rz;
            switch (rot) {
                case 1 -> { rx = sz - t.z(); rz = t.x(); }
                case 2 -> { rx = sx - t.x(); rz = sz - t.z(); }
                case 3 -> { rx = t.z(); rz = sx - t.x(); }
                default -> { rx = t.x(); rz = t.z(); }
            }
            double wx = ox + rx, wy = oy + t.y(), wz = oz + rz;
            NbtCompound nbt = t.nbt().copy();
            nbt.remove("UUID");
            nbt.remove("Motion");
            NbtList pos = new NbtList();
            pos.add(NbtDouble.of(wx)); pos.add(NbtDouble.of(wy)); pos.add(NbtDouble.of(wz));
            nbt.put("Pos", pos);
            Entity entity = EntityType.getEntityFromNbt(nbt, world, SpawnReason.STRUCTURE).orElse(null);
            if (entity == null) continue;
            float yaw = entity.getYaw() + rot * 90.0f;
            entity.refreshPositionAndAngles(wx, wy, wz, yaw, entity.getPitch());
            world.spawnEntityAndPassengers(entity);
        }
    }

    /** Remplace integralement une salle par un autre plan NBT (air compris), sans spawn d'entites. */
    static void replaceRoom(ServerWorld world, int ox, int oy, int oz, BlockState[][][] data, int rotation) {
        if (data == null) return;
        int sx = data.length, sy = data[0].length, sz = data[0][0].length;
        for (int x = 0; x < sx; x++) for (int y = 0; y < sy; y++) for (int z = 0; z < sz; z++) {
            int rx = rotateX(x, z, rotation, sx, sz), rz = rotateZ(x, z, rotation, sx, sz);
            BlockPos worldPos = new BlockPos(ox + rx, oy + y, oz + rz);
            BlockState target = data[x][y][z];
            if (target == null) target = Blocks.AIR.getDefaultState();
            BlockState rotatedTarget = rotateBlockState(target, rotation);
            if (!world.getBlockState(worldPos).equals(rotatedTarget)) {
                world.setBlockState(worldPos, rotatedTarget, 2);
            }
        }
    }

    private static boolean isIronBars(BlockState state) {
        String id = Registries.BLOCK.getId(state.getBlock()).getPath();
        return id.contains("iron_bars") || id.contains("chain") || id.contains("bars");
    }

    static int rotateX(int x, int z, int r, int sx, int sz) {
        return switch (r) { case 1 -> sz - 1 - z; case 2 -> sx - 1 - x; case 3 -> z; default -> x; };
    }

    static int rotateZ(int x, int z, int r, int sx, int sz) {
        return switch (r) { case 1 -> x; case 2 -> sz - 1 - z; case 3 -> sx - 1 - x; default -> z; };
    }

    static int rotateX(int x, int z, int r) { return rotateX(x, z, r, structSizeX, structSizeZ); }
    static int rotateZ(int x, int z, int r) { return rotateZ(x, z, r, structSizeX, structSizeZ); }

    private static BlockState parseBlockState(NbtCompound entry) {
        Block block = Registries.BLOCK.get(Identifier.of(entry.getString("Name")));
        BlockState state = block.getDefaultState();
        if (entry.contains("Properties")) {
            NbtCompound props = entry.getCompound("Properties");
            for (String key : props.getKeys()) {
                Property<?> prop = state.getBlock().getStateManager().getProperty(key);
                if (prop != null) state = applyProperty(state, prop, props.getString(key));
            }
        }
        return state;
    }

    @SuppressWarnings("unchecked")
    private static <T extends Comparable<T>> BlockState applyProperty(BlockState state, Property<T> prop, String value) {
        return prop.parse(value).map(v -> state.with(prop, v)).orElse(state);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static BlockState rotateBlockState(BlockState state, int rotation) {
        if (rotation == 0) return state;
        Property facingProp = state.getBlock().getStateManager().getProperty("facing");
        if (facingProp != null) state = applyProperty(state, facingProp, rotateFacing(String.valueOf(state.get(facingProp)), rotation));
        Property axisProp = state.getBlock().getStateManager().getProperty("axis");
        if (axisProp != null) state = applyProperty(state, axisProp, rotateAxis(String.valueOf(state.get(axisProp)), rotation));
        Property rotProp = state.getBlock().getStateManager().getProperty("rotation");
        if (rotProp != null && rotProp.getName().equals("rotation")) {
            state = applyProperty(state, rotProp, String.valueOf(((int) state.get(rotProp) + rotation * 4) % 16));
        }
        // Blocs avec propriétés directionnelles (murs, barrières, clôtures…) :
        // on fait tourner les quatre faces plutôt que seulement north.
        String[] dirs = {"north", "east", "south", "west"};
        Property northProp = state.getBlock().getStateManager().getProperty("north");
        if (northProp != null) {
            String[] vals = new String[4];
            for (int i = 0; i < 4; i++) {
                Property p = state.getBlock().getStateManager().getProperty(dirs[i]);
                if (p != null) vals[i] = String.valueOf(state.get(p));
            }
            for (int i = 0; i < 4; i++) {
                Property p = state.getBlock().getStateManager().getProperty(dirs[i]);
                if (p != null && vals[i] != null) state = applyProperty(state, p, vals[(i - rotation + 4) % 4]);
            }
        }
        return state;
    }

    private static String rotateFacing(String facing, int rotation) {
        String[] dirs = {"north", "east", "south", "west"};
        int idx = -1;
        for (int i = 0; i < dirs.length; i++) if (dirs[i].equals(facing)) { idx = i; break; }
        return idx < 0 ? facing : dirs[(idx + rotation) % 4];
    }

    private static String rotateAxis(String axis, int rotation) {
        if (rotation == 0 || rotation == 2) return axis;
        return axis.equals("x") ? "z" : axis.equals("z") ? "x" : axis;
    }
}
