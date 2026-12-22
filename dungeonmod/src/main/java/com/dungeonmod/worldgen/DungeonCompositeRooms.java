package com.dungeonmod.worldgen;

import com.dungeonmod.worldgen.DungeonGenerator.Point;

import java.util.*;

/**
 * Outils generiques pour placer des structures composees multi-cellules.
 */
final class DungeonCompositeRooms {
    private DungeonCompositeRooms() {}

    static final Spec TAVERN = Spec.builder()
            .name("TAVERN")
            .entry(0, 0)
            .exit(0, 2)
            .label(0, 0, RoomType.TAVERN_1)
            .label(1, 0, RoomType.TAVERN_2)
            .label(1, 1, RoomType.TAVERN_3)
            .label(0, 1, RoomType.TAVERN_4)
            .node(0, 2)
            .edge(0, 0, 1, 0)
            .edge(1, 0, 1, 1)
            .edge(1, 1, 0, 1)
            .edge(0, 1, 0, 2)
            .build();

    static final Spec CAMP = Spec.builder()
            .name("CAMP")
            .entry(0, 0)
            .exit(2, -1)
            .label(0, 0, RoomType.CAMP_1)
            .label(1, 0, RoomType.CAMP_2)
            .label(1, -1, RoomType.CAMP_3)
            .label(0, -1, RoomType.CAMP_4)
            .node(2, -1)
            .edge(0, 0, 1, 0)
            .edge(1, 0, 1, -1)
            .edge(1, -1, 0, -1)
            .edge(1, -1, 2, -1)
            .build();

    /**
     * Camp central (P2) : les 4 NBT forment un carre 2x2 dont le centre est une
     * place vide (les coins ouverts de chaque salle se font face au milieu).
     * L'assemblage naturel est CC1 en haut-gauche, CC2 en haut-droite, CC3 en
     * bas-droite et CC4 en bas-gauche ; on le tourne ici pour que l'entree de
     * P2 arrive par la porte de CC3 (cote ouest local). Les deux autres portes
     * exterieures, CC4 au nord et CC2 au sud, servent de sorties vers la suite
     * de P2. CC1 n'a pas de porte exterieure : c'est le coin interieur.
     * Chaine : CC3 -> CC4, CC3 -> CC2 -> CC1 (le 4e cote reste ouvert au centre).
     */
    static final Spec CAMP_CENTRAL = Spec.builder()
            .name("CAMP_CENTRAL")
            .entry(0, 0)
            .label(0, 0, RoomType.CAMP_CENTRAL_3)
            .label(1, 0, RoomType.CAMP_CENTRAL_4)
            .label(0, 1, RoomType.CAMP_CENTRAL_2)
            .label(1, 1, RoomType.CAMP_CENTRAL_1)
            .exit(1, -1)         // sortie depuis CC4 (vers Campement/P3)
            .exit(0, 2)          // sortie depuis CC2 (vers Intendant)
            .edge(0, 0, 1, 0)    // 3 -> 4
            .edge(0, 0, 0, 1)    // 3 -> 2
            .edge(0, 1, 1, 1)    // 2 -> 1
            .edge(1, 0, 1, -1)   // 4 -> sortie 0
            .edge(0, 1, 0, 2)    // 2 -> sortie 1
            .build();

    /** Branche intendant : Int1 -> Int2 (virage) -> Int3 (cul-de-sac). */
    static final Spec INTENDANT = Spec.builder()
            .name("INTENDANT")
            .entry(0, 0)
            .label(0, 0, RoomType.INTENDANT_1)
            .label(1, 0, RoomType.INTENDANT_2)
            .label(1, 1, RoomType.INTENDANT_3)
            .edge(0, 0, 1, 0)
            .edge(1, 0, 1, 1)
            .exit(1, 1)
            .build();

    static final Spec PRISON_CENTRAL = Spec.builder()
            .name("PRISON_CENTRAL")
            .entry(0, 0)
            .exit(0, 1)
            .label(0, 0, RoomType.PRISON_C1)
            .label(1, 0, RoomType.PRISON_C2)
            .label(1, 1, RoomType.PRISON_C3)
            .label(0, 1, RoomType.PRISON_C4)
            .edge(0, 0, 1, 0)
            .edge(1, 0, 1, 1)
            .edge(1, 1, 0, 1)
            .build();

    record LocalPoint(int forward, int side) {}

    record LocalEdge(LocalPoint a, LocalPoint b) {}

    static final class Spec {
        private final String name;
        private final LocalPoint entry;
        private final List<LocalPoint> exits;
        private final Map<LocalPoint, RoomType> labels;
        private final Set<LocalPoint> nodes;
        private final List<LocalEdge> edges;

        private Spec(String name, LocalPoint entry, List<LocalPoint> exits, Map<LocalPoint, RoomType> labels,
                     Set<LocalPoint> nodes, List<LocalEdge> edges) {
            this.name = name;
            this.entry = entry;
            this.exits = List.copyOf(exits);
            this.labels = Map.copyOf(labels);
            this.nodes = Set.copyOf(nodes);
            this.edges = List.copyOf(edges);
        }

        static Builder builder() {
            return new Builder();
        }
    }

    static final class Builder {
        private String name = "ANONYMOUS_COMPOSITE";
        private LocalPoint entry;
        private final List<LocalPoint> exits = new ArrayList<>();
        private final Map<LocalPoint, RoomType> labels = new LinkedHashMap<>();
        private final Set<LocalPoint> nodes = new LinkedHashSet<>();
        private final List<LocalEdge> edges = new ArrayList<>();

        Builder name(String name) {
            if (name != null && !name.isBlank()) this.name = name;
            return this;
        }

        Builder entry(int forward, int side) {
            this.entry = point(forward, side);
            node(forward, side);
            return this;
        }

        Builder exit(int forward, int side) {
            LocalPoint p = point(forward, side);
            if (!exits.contains(p)) exits.add(p);
            node(forward, side);
            return this;
        }

        Builder node(int forward, int side) {
            nodes.add(point(forward, side));
            return this;
        }

        Builder label(int forward, int side, RoomType label) {
            LocalPoint p = point(forward, side);
            nodes.add(p);
            labels.put(p, label);
            return this;
        }

        Builder edge(int aForward, int aSide, int bForward, int bSide) {
            LocalPoint a = point(aForward, aSide);
            LocalPoint b = point(bForward, bSide);
            nodes.add(a);
            nodes.add(b);
            edges.add(new LocalEdge(a, b));
            return this;
        }

        Spec build() {
            if (entry == null) throw new IllegalStateException("CompositeRoom sans entry");
            if (exits.isEmpty()) throw new IllegalStateException("CompositeRoom sans exit");
            return new Spec(name, entry, exits, labels, nodes, edges);
        }

        private static LocalPoint point(int forward, int side) {
            return new LocalPoint(forward, side);
        }
    }

    static final class Placement {
        private final Spec spec;
        private final Point anchor;
        private final int dx;
        private final int dy;
        private final Map<LocalPoint, Point> worldCells;

        private Placement(Spec spec, Point anchor, int dx, int dy, Map<LocalPoint, Point> worldCells) {
            this.spec = spec;
            this.anchor = anchor;
            this.dx = dx;
            this.dy = dy;
            this.worldCells = Map.copyOf(worldCells);
        }

        String name() { return spec.name; }

        Point exitPoint() { return worldCells.get(spec.exits.get(0)); }

        Point exitPoint(int index) {
            return worldCells.get(spec.exits.get(Math.floorMod(index, spec.exits.size())));
        }

        List<Point> exitPoints() {
            List<Point> out = new ArrayList<>(spec.exits.size());
            for (LocalPoint p : spec.exits) out.add(worldCells.get(p));
            return out;
        }

        Point point(int forward, int side) {
            return worldCells.get(new LocalPoint(forward, side));
        }

        Point point(LocalPoint localPoint) {
            return worldCells.get(localPoint);
        }

        Map<RoomType, Point> labelPoints() {
            Map<RoomType, Point> out = new LinkedHashMap<>();
            for (var e : spec.labels.entrySet()) {
                out.put(e.getValue(), worldCells.get(e.getKey()));
            }
            return out;
        }

        Set<Point> occupiedCells() {
            return new HashSet<>(worldCells.values());
        }
    }

    /** Vérification silencieuse (sans log) avant un plan() sur un gros composite. */
    static boolean isPlacementFree(Map<Point, Set<Point>> adj, Point anchor, int dx, int dy,
                                   Spec spec, Set<Point> allowedExisting) {
        Set<Point> allowed = allowedExisting == null ? Set.of() : allowedExisting;
        for (LocalPoint local : spec.nodes) {
            Point p = toWorld(anchor, dx, dy, local);
            if (p.isOutOfBounds()) return false;
            if (!allowed.contains(p) && adj.containsKey(p)) return false;
        }
        return true;
    }

    static Placement plan(Map<Point, Set<Point>> adj, Point anchor, int dx, int dy, Spec spec) {
        return plan(adj, anchor, dx, dy, spec, Set.of());
    }

    static Placement plan(Map<Point, Set<Point>> adj, Point anchor, int dx, int dy, Spec spec,
                          Set<Point> allowedExisting) {
        Map<LocalPoint, Point> world = new LinkedHashMap<>();
        Set<Point> unique = new HashSet<>();
        Set<Point> allowed = allowedExisting == null ? Set.of() : allowedExisting;
        for (LocalPoint local : spec.nodes) {
            Point p = toWorld(anchor, dx, dy, local);
            if (p.isOutOfBounds()) {
                DungeonFailureLog.compositeReject(spec.name, "OUT_OF_BOUNDS", anchor,
                        "local=" + local + " world=" + p.key());
                return null;
            }
            if (!allowed.contains(p) && adj.containsKey(p)) {
                DungeonFailureLog.compositeReject(spec.name, "ADJ_OCCUPIED", anchor,
                        "local=" + local + " world=" + p.key());
                return null;
            }
            if (!unique.add(p)) {
                DungeonFailureLog.compositeReject(spec.name, "DUPLICATE_CELL", anchor,
                        "local=" + local + " world=" + p.key());
                return null;
            }
            world.put(local, p);
        }
        // Pre-check colinearite A COUT MAITRISE : aucune copie du graphe ; on teste seulement les
        // aretes du spec contre l'adjacence existante (les composites sont petits).
        for (LocalEdge e : spec.edges) {
            Point a = world.get(e.a()), b = world.get(e.b());
            if (a == null || b == null) continue;
            if (DungeonConstraints.colinearRunAfterEdge(a, b, adj) > DungeonGenerator.MAX_COLINEAR_RUN) {
                // Detail volontairement null : evite une allocation de String a chaque rejet
                // (appele des dizaines de milliers de fois). L'ancre suffit au diagnostic.
                DungeonFailureLog.compositeReject(spec.name, "COLINEAR", anchor, null);
                return null;
            }
        }
        return new Placement(spec, anchor, dx, dy, world);
    }

    static void place(Map<Point, Set<Point>> adj, Point externalEntry, Placement placement) {
        for (Point p : placement.occupiedCells()) {
            adj.putIfAbsent(p, new HashSet<>());
        }
        Point entryPoint = placement.worldCells.get(placement.spec.entry);
        if (externalEntry != null) connect(adj, externalEntry, entryPoint);
        for (LocalEdge edge : placement.spec.edges) {
            connect(adj, placement.worldCells.get(edge.a()), placement.worldCells.get(edge.b()));
        }
    }

    private static void connect(Map<Point, Set<Point>> adj, Point a, Point b) {
        adj.putIfAbsent(a, new HashSet<>());
        adj.putIfAbsent(b, new HashSet<>());
        adj.get(a).add(b);
        adj.get(b).add(a);
    }

    private static Point toWorld(Point anchor, int dx, int dy, LocalPoint local) {
        int sx = -dy;
        int sy = dx;
        return new Point(
                anchor.x() + local.forward() * dx + local.side() * sx,
                anchor.y() + local.forward() * dy + local.side() * sy,
                anchor.level()
        );
    }
}
