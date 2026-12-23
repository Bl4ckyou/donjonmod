package com.dungeonmod.worldgen;

import java.util.*;

import com.dungeonmod.worldgen.DungeonGenerator.DungeonResult;
import com.dungeonmod.worldgen.DungeonGenerator.Point;

/**
 * HARNAIS DE RÉGRESSION — qualité automatique de l'algo de génération.
 *
 * IMPORTANT — sémantique des seeds :
 *   L'algo ({@link DungeonGenerator#generateDungeon}) rejette en interne les layouts
 *   invalides (retry jusqu'à 100× en mode joueur seed=0, 20× en mode seed fixe).
 *   Seules les seeds qui SORTENT de l'algo (champ {@code DungeonResult.seed} /
 *   {@link DungeonGenerator#getLastSeed()}) sont livrées au joueur.
 *
 *   Tester la plage séquentielle 1..N est donc trompeur : la plupart de ces
 *   valeurs d'entrée sont rejetées ou n'atteignent jamais le joueur. Le mode
 *   par défaut échantillonne donc comme le joueur (seed=0) et valide le
 *   résultat réellement produit.
 *
 * Pour chaque donjon testé :
 *   1. génération non nulle
 *   2. cohérence labels <-> adjacence + couverture de TOUS les nœuds (hors empreintes
 *      multi-cellules), rotations et empreintes 2x2/2x4 sans chevauchement
 *   3. connexité par étage et graphe 3D, orthogonality/symétrie/bornes des arêtes
 *   4. topologie des composites : Taverne, Campement, Camp central (2 branches P3),
 *      Intendant, Prison centrale, Bib1/Bib2->Hub, Orc derrière PorteDonjon caverne,
 *      Chapelle/Crypte, village gobelin/Trône, Temple (porte caverne + virage), Arbre
 *   5. P5 : passage secret sur C1/C2/C3/I2/I3 (transformable en I3/I4), composante
 *      cachée étanche = petit chemin + Fin1->Fin2 adjacentes (empreintes 2x4,
 *      rotation cohérente), sans salle supplementaire
 *   6. garanties de zone strictes : comptes exacts P1/P2/P3/P4, thèmes par étage,
 *      aucun label donjon en P4, aucun label gobelin/P4/P5 en P1-P3
 *   7. espacement monstres/Ogre et culs-de-sac après virage, par étage
 *   8. déterminisme (même seed => même layout) et auto-test du harnais
 *      (11 mutations connues doivent être détectées, sinon échec)
 *
 * Usage : java com.dungeonmod.worldgen.SeedHarness [-n count] [-v] [-range start] [-seed S]
 *   -n     : nombre de donjons joueur à échantillonner (défaut 100)
 *   -v     : affiche chaque seed testée
 *   -range : (opt-in debug) teste aussi la plage séquentielle start .. start+n-1
 *            en entrée de generateDungeon — NE reflète PAS ce que le joueur reçoit
 *   -seed  : teste une seed de sortie précise (répétable, ex. seed dorée)
 * Les seeds dorées (régressions historiques = seeds de SORTIE) sont TOUJOURS testées.
 * Code de sortie : 0 si tout passe, 1 sinon (chainable en CI).
 *
 * NOTE : classe pure — aucune dépendance Minecraft (comme DungeonGenerator/DungeonVisualizer).
 */
public class SeedHarness {

    /**
     * Seeds dorées : seeds de SORTIE (dr.seed / getLastSeed()) ayant produit un bug.
     * Chaque bug identifié devient un cas de régression PERMANENT.
     * Ajouter ici la seed de SORTIE de tout futur bug d'algo découvert
     * (pas une valeur d'entrée arbitraire 1..N).
     */
    private static final long[] GOLDEN_SEEDS = {
        224237267600147L,   // couloir à 3-4 connexions (raccords P2/P3 partagés)
        827324799543570426L,// virage IJ2 à 3 connexions au sud de la Centrale (P4)
        519199442500868570L // Intendant/Centrale : empreinte 2x2 de la Centrale non protégée
    };

    /** Même garde que /donjon generer : relance des batches complets si generateDungeon(0) revient null. */
    private static final int MAX_PLAYER_BATCHES = 100;

    private record PlayerGeneration(DungeonResult result, int batches) {}

    public static void main(String[] args) {
        int count = 100;
        boolean verbose = false;
        boolean useRange = false;
        long rangeStart = 1;
        List<Long> extraSeeds = new ArrayList<>();

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "-n" -> count = Integer.parseInt(args[++i]);
                case "-v" -> verbose = true;
                case "-range" -> {
                    useRange = true;
                    if (i + 1 < args.length && !args[i + 1].startsWith("-")) {
                        rangeStart = Long.parseLong(args[++i]);
                    }
                }
                case "-s", "-seed" -> extraSeeds.add(Long.parseLong(args[++i]));
                // Mesure REPRODUCTIBLE : seeds joueur fixes (comparaison d'optimisations).
                case "-det", "--det" -> DungeonGenerator.playerSeedSource = new java.util.Random(12345L)::nextLong;
                // Compat ancienne CLI : -s <start> sans -range était "plage séquentielle".
                // On l'ignore volontairement ici (remplacé par l'échantillonnage joueur) ;
                // utiliser -range <start> pour l'ancien comportement debug.
                default -> System.out.println("Argument ignoré : " + args[i]);
            }
        }

        List<String> failures = new ArrayList<>();
        int total = 0;
        int genNull = 0;
        long t0 = System.currentTimeMillis();
        DungeonFailureLog.reset();

        // 1. Seeds dorées (régressions historiques = seeds de SORTIE) — toujours testées
        System.out.println("== Seeds dorées (régressions historiques, seeds de SORTIE) ==");
        for (long seed : GOLDEN_SEEDS) {
            total++;
            List<String> probs = testOutputSeed(seed, verbose);
            if (probs.stream().anyMatch(p -> p.contains("GENERATION NULLE"))) {
                // Une seed doree qui ne genere plus est un ECHEC : soit c'est une vraie
                // regression, soit l'algo a change et la liste GOLDEN_SEEDS doit etre
                // mise a jour apres investigation (jamais ignoree silencieusement).
                failures.add("seed doree " + seed + " : ne genere plus (mettre a jour GOLDEN_SEEDS apres verification)");
            } else {
                failures.addAll(probs);
            }
        }

        // 1b. Seeds explicites (-seed)
        if (!extraSeeds.isEmpty()) {
            System.out.println("== Seeds explicites (-seed) ==");
            for (long seed : extraSeeds) {
                total++;
                List<String> probs = testOutputSeed(seed, verbose);
                failures.addAll(probs);
                for (String p : probs) if (p.contains("GENERATION NULLE")) genNull++;
            }
        }

        // 2. Échantillonnage mode JOUEUR (seed=0) — ce que le joueur reçoit réellement
        System.out.println("== Echantillonnage joueur : " + count + " generation(s) (seed=0, comme /donjon generer) ==");
        int playerOk = 0;
        int playerBatchTotal = 0;
        int playerBatchMax = 0;
        int playerBatchRetries = 0;
        DungeonResult selfTestSample = null;
        for (int i = 0; i < count; i++) {
            total++;
            PlayerGeneration pg = generatePlayerLikeDungeon();
            DungeonResult dr = pg.result();
            playerBatchTotal += pg.batches();
            playerBatchMax = Math.max(playerBatchMax, pg.batches());
            playerBatchRetries += Math.max(0, pg.batches() - 1);
            if (dr == null) {
                genNull++;
                failures.add("joueur #" + (i + 1) + " : GENERATION NULLE (l'algo n'a rien pu livrer au joueur)");
                if (verbose) System.out.println("  joueur #" + (i + 1) + " : GENERATION NULLE");
            } else {
                long outSeed = dr.seed != 0 ? dr.seed : DungeonGenerator.getLastSeed();
                List<String> probs = validateResult(dr, outSeed, "joueur#" + (i + 1) + "/seed " + outSeed);
                failures.addAll(probs);
                if (probs.isEmpty()) playerOk++;
                if (selfTestSample == null && probs.isEmpty()) selfTestSample = dr;
                if (verbose) {
                    if (probs.isEmpty()) {
                        System.out.println("  joueur #" + (i + 1) + " seed " + outSeed
                                + " : OK (batchs=" + pg.batches() + ")");
                    } else {
                        for (String p : probs) System.out.println("  " + p);
                    }
                }
            }
            if ((i + 1) % 25 == 0) {
                long dt = System.currentTimeMillis() - t0;
                double avgBatches = playerBatchTotal / (double) (i + 1);
                System.out.println("  ... " + (i + 1) + "/" + count + " joueur, "
                        + playerOk + " OK, " + failures.size() + " probleme(s), batch moy="
                        + String.format(java.util.Locale.ROOT, "%.2f", avgBatches)
                        + ", batch max=" + playerBatchMax + ", " + dt + " ms");
            }
        }

        // 2b. Déterminisme : même seed de sortie => exactement le même donjon.
        if (selfTestSample != null) {
            total++;
            DungeonResult copy = DungeonGenerator.generateDungeon(selfTestSample.seed);
            if (copy == null) {
                failures.add("determinisme : seed " + selfTestSample.seed + " redevenue nulle");
            } else if (!canonicalDungeon(selfTestSample).equals(canonicalDungeon(copy))) {
                failures.add("determinisme : seed " + selfTestSample.seed + " produit deux layouts differents");
            }
        }
        // 2c. Auto-test du harnais : des mutations connues doivent être détectées.
        if (selfTestSample != null) {
            runSelfTests(selfTestSample, failures);
        }

        if (!DungeonGenerator.PHASE_NANOS.isEmpty()) {
            java.util.List<java.util.Map.Entry<String, Long>> ph = new java.util.ArrayList<>(DungeonGenerator.PHASE_NANOS.entrySet());
            ph.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
            long tot = ph.stream().mapToLong(java.util.Map.Entry::getValue).sum();
            StringBuilder sb = new StringBuilder();
            for (var e : ph) sb.append(e.getKey()).append('=').append(e.getValue() / 1_000_000).append("ms")
                    .append(String.format(java.util.Locale.ROOT, "(%.0f%%) ", 100.0 * e.getValue() / tot));
            System.out.println("[Profil] " + sb + " total=" + (tot / 1_000_000) + "ms");
        }
        if (!CavePhase.TAVERN_LEN_OK.isEmpty() || !CavePhase.M5_STEP_OK.isEmpty()) {
            System.out.println("[Recherches] " + CavePhase.searchReport());
        }
        if (!GreatZonePhase.HUB_REACH.isEmpty()) {
            System.out.println("[Hub P3] par longueur de couloir : " + GreatZonePhase.hubReport());
        }
        if (!UpperFloorPhase.CHAPEL_TRY.isEmpty()) {
            System.out.println("[Chapelle] variantes (pathLen/turnAt/turnDir) : " + UpperFloorPhase.chapelReport());
        }
        if (!AGG_FAILS.isEmpty()) {
            java.util.List<java.util.Map.Entry<String, Integer>> top = new java.util.ArrayList<>(AGG_FAILS.entrySet());
            top.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
            int tot = top.stream().mapToInt(java.util.Map.Entry::getValue).sum();
            StringBuilder sb = new StringBuilder();
            for (var e : top) sb.append(e.getKey()).append('=').append(e.getValue())
                    .append(String.format(java.util.Locale.ROOT, " (%.1f%%)", 100.0 * e.getValue() / tot)).append(", ");
            System.out.println("[Harnais] pertes par tentative (" + tot + ") : " + sb);
        }

        // 3. Plage séquentielle (opt-in debug uniquement — ne reflète PAS le joueur)
        if (useRange) {
            System.out.println("== DEBUG plage entree : " + rangeStart + " .. "
                    + (rangeStart + count - 1) + " (NE sont PAS des seeds joueur) ==");
            for (int i = 0; i < count; i++) {
                long seed = rangeStart + i;
                total++;
                List<String> probs = testInputSeed(seed, verbose);
                failures.addAll(probs);
                for (String p : probs) if (p.contains("GENERATION NULLE")) genNull++;
            }
        }

        System.out.println();
        if (count > 0) {
            double avgBatches = playerBatchTotal / (double) count;
            System.out.println("=== BATCHS JOUEUR (/donjon generer) ===");
            System.out.println("batch moyen=" + String.format(java.util.Locale.ROOT, "%.2f", avgBatches)
                    + ", batch max=" + playerBatchMax
                    + ", retries batch=" + playerBatchRetries
                    + " sur " + count + " echantillon(s)");
        }
        DungeonFailureLog.printSummary("résumé test_algo");

        System.out.println();
        System.out.println("=== RÉSUMÉ ===");
        long dtTotal = System.currentTimeMillis() - t0;
        if (failures.isEmpty()) {
            System.out.println("SUCCESS : " + total + "/" + total + " tests OK"
                    + " (" + playerOk + "/" + count + " echantillons joueur),"
                    + " aucun probleme, en " + dtTotal + " ms.");
            System.exit(0);
        }

        System.out.println("FAILURE : " + failures.size() + " probleme(s) sur " + total + " tests"
                + " (" + genNull + " generations nulles, " + playerOk + "/" + count
                + " echantillons joueur OK), en "
                + dtTotal + " ms :");
        int shown = 0;
        for (String f : failures) {
            System.out.println("  - " + f);
            if (++shown >= 40) {
                System.out.println("  ... et " + (failures.size() - shown) + " autre(s) probleme(s)");
                break;
            }
        }
        System.exit(1);
    }

    /** Agrégat des causes de rejet par tentative, sur tout l'échantillon joueur. */
    private static final java.util.Map<String, Integer> AGG_FAILS = new java.util.LinkedHashMap<>();

    private static PlayerGeneration generatePlayerLikeDungeon() {
        for (int batch = 1; batch <= MAX_PLAYER_BATCHES; batch++) {
            DungeonResult dr = DungeonGenerator.generateDungeon(0);
            DungeonGenerator.FAIL_STAGES.forEach((k, v) -> AGG_FAILS.merge(k, v, Integer::sum));
            if (dr != null) return new PlayerGeneration(dr, batch);
        }
        return new PlayerGeneration(null, MAX_PLAYER_BATCHES);
    }

    /**
     * Teste une seed de SORTIE : on force generateDungeon(seed) et on valide
     * le layout produit (reproductibilité d'un bug joueur).
     */
    private static List<String> testOutputSeed(long seed, boolean verbose) {
        DungeonGenerator.resetFailStages();
        DungeonResult dr = DungeonGenerator.generateDungeon(seed);
        if (dr == null) {
            List<String> problems = new ArrayList<>();
            String stages = DungeonGenerator.FAIL_STAGES.toString();
            problems.add("seed " + seed + " : GENERATION NULLE " + stages);
            if (verbose) System.out.println("  seed " + seed + " : GENERATION NULLE " + stages);
            return problems;
        }
        // La seed réellement utilisée peut être seed+outer (retry interne).
        // On valide le résultat tel quel et on affiche les deux si différentes.
        long outSeed = dr.seed != 0 ? dr.seed : seed;
        String tag = (outSeed == seed) ? ("seed " + seed) : ("seed " + seed + "→" + outSeed);
        List<String> problems = validateResult(dr, outSeed, tag);
        if (verbose) {
            if (problems.isEmpty()) System.out.println("  " + tag + " : OK");
            else for (String p : problems) System.out.println("  " + p);
        }
        return problems;
    }

    /**
     * Ancien comportement : seed d'ENTRÉE séquentielle. Conservé uniquement
     * pour -range (debug). Beaucoup de null / layouts non-joueur sont attendus.
     */
    private static List<String> testInputSeed(long seed, boolean verbose) {
        return testOutputSeed(seed, verbose);
    }

    /** Valide un DungeonResult déjà généré (chemin joueur ou seed forcée). */
    private static List<String> validateResult(DungeonResult dr, long seed, String tag) {
        List<String> problems = new ArrayList<>();

        // 1. Cohérence labels <-> adjacence, PAR COUCHE (extraite du graphe 3D unifié)
        problems.addAll(prefix(tag, DungeonGenerator.validateStructure(dr.labelsAt(0), dr.adjAt(0), "ETAGE 0")));
        if (dr.topLabels != null && dr.p4Adj != null) {
            problems.addAll(prefix(tag, DungeonGenerator.validateStructure(dr.labelsAt(1), dr.adjAt(1), "ETAGE 1")));
        } else {
            problems.add(tag + " : P4 absente (topLabels ou p4Adj null)");
        }

        // 2. Connexité BFS par couche
        checkConnectivity(problems, dr.labelsAt(0), dr.adjAt(0), "ETAGE 0", tag);
        checkConnectivity(problems, dr.labelsAt(1), dr.adjAt(1), "ETAGE 1", tag);
        // 2b. Connexité GLOBALE : les couches sont reliées par l'escalier vertical du hub
        checkConnectivity(problems, dr.unifiedLabels, dr.unifiedAdj, "GRAPHE 3D", tag);
        // 2c. Intégrité structurelle (orthogonalité, symétrie, bornes, labels sans nœud)
        checkGraphIntegrity(problems, dr.labelsAt(0), dr.adjAt(0), "ETAGE 0", tag);
        checkGraphIntegrity(problems, dr.labelsAt(1), dr.adjAt(1), "ETAGE 1", tag);
        checkGraphIntegrity(problems, dr.unifiedLabels, dr.unifiedAdj, "GRAPHE 3D", tag);
        // 2d. Formes imposées des labels spéciaux (ex. une porte doit rester droite)
        checkSpecialShapes(problems, dr.labelsAt(0), dr.adjAt(0), "ETAGE 0", tag);
        checkSpecialShapes(problems, dr.labelsAt(1), dr.adjAt(1), "ETAGE 1", tag);
        // 2e. Empreintes multi-cellules, rotations, couverture label de TOUS les nœuds
        Map<Point, List<Point>> footprints = new LinkedHashMap<>();
        checkRotationsAndFootprints(problems, dr, footprints, tag);
        checkLabelCoverage(problems, dr, footprints, tag);

        // 3. P5 / Fin (mur secret, composante cachée, Fin1->Fin2)
        P5Info p5 = checkP5(problems, dr, footprints, tag);
        Map<Point, RoomType> base0 = new HashMap<>(dr.labelsAt(0));
        Map<Point, RoomType> base1 = new HashMap<>(dr.labelsAt(1));
        if (p5 != null) {
            if (p5.level == 0) base0.keySet().removeAll(p5.cells);
            else base1.keySet().removeAll(p5.cells);
        }

        // 4. Topologie des composites (Camp, Camp central, Intendant, Prison, Taverne,
        //    Chapelle/Crypte, village gobelin, Temple, Arbre, Bib/hub, Orc, portes)
        checkCompositeTopology(problems, dr, tag);

        // 5. Garanties gameplay par zone (P1/P2/P3 sur etage 0, P4 sur etage 1)
        checkGuarantees(problems, dr, base0, base1, tag);

        // 6. Règles d'espacement : monstres entre eux, isolement Ogre,
        //    culs-de-sac génériques jamais après une ligne droite.
        checkSpacingRules(problems, dr.labelsAt(0), dr.adjAt(0), "ETAGE 0", tag, true);
        if (dr.topLabels != null && dr.p4Adj != null) {
            checkSpacingRules(problems, dr.labelsAt(1), dr.adjAt(1), "ETAGE 1", tag, false);
        }

        return problems;
    }

    // ===================== Validateurs avancés =====================

    private static boolean isGenericTheme(RoomType t, DungeonGenerator.Theme theme) {
        return t != null && t.isGeneric() && t.theme == theme;
    }

    private static boolean isCaveGeneric(RoomType t) { return isGenericTheme(t, DungeonGenerator.Theme.P12); }
    private static boolean isDjGeneric(RoomType t) { return isGenericTheme(t, DungeonGenerator.Theme.DJ); }
    private static boolean isGoblinGeneric(RoomType t) { return isGenericTheme(t, DungeonGenerator.Theme.GOBLIN); }

    private static boolean isP4Special(RoomType t) {
        return t == RoomType.MONSTER_1 || t == RoomType.MONSTER_2 || t == RoomType.MONSTER_3
                || t == RoomType.MONSTER_4 || t == RoomType.MONSTER_5
                || t == RoomType.WELL || t == RoomType.LOOT_1 || t == RoomType.BLACK_MARKET
                || t == RoomType.CHAPEL_1 || t == RoomType.CHAPEL_2
                || t == RoomType.CRYPT_1 || t == RoomType.CRYPT_2
                || t == RoomType.TEMPLE || t == RoomType.TREE || t == RoomType.DOOR_DONJON
                || t == RoomType.CENTRALE;
    }

    private static boolean isP4Node(RoomType t) { return isCaveGeneric(t) || isP4Special(t); }

    private static boolean isCaveBiomeNode(RoomType t) {
        if (isCaveGeneric(t)) return true;
        return t == RoomType.MONSTER_1 || t == RoomType.MONSTER_2 || t == RoomType.MONSTER_3
                || t == RoomType.MONSTER_4 || t == RoomType.MONSTER_5
                || t == RoomType.WELL || t == RoomType.PRISON || t == RoomType.LOOT_1
                || t == RoomType.GARDE_MANGER || t == RoomType.FOUNTAIN || t == RoomType.OGRE
                || t == RoomType.DOOR_1 || t == RoomType.DOOR_2 || t == RoomType.START;
    }

    private static boolean isGoblinNode(RoomType t) {
        if (t == null) return false;
        if (t.isGeneric()) return t.theme == DungeonGenerator.Theme.GOBLIN;
        return t.isGoblinHouse() || t == RoomType.GOBLIN_DOOR || t == RoomType.GOBLIN_WELL
                || t == RoomType.GOBLIN_MARCH || t == RoomType.GOBLIN_TREASURE
                || t == RoomType.GOBLIN_ARMORY || t == RoomType.GOBLIN_THRONE_1
                || t == RoomType.GOBLIN_THRONE_2;
    }

    /** Rotations obligatoires, empreintes dans les bornes, sans chevauchement. */
    private static void checkRotationsAndFootprints(List<String> problems, DungeonResult dr,
                                                     Map<Point, List<Point>> out, String tag) {
        Map<Point, RoomType> labels = dr.unifiedLabels;
        if (labels == null) return;
        for (var e : labels.entrySet()) {
            Point p = e.getKey();
            RoomType t = e.getValue();
            if (t == null || t.size.cells() <= 1) continue;
            Integer rotObj = dr.roomRotations != null ? dr.roomRotations.get(p) : null;
            if (t != RoomType.CENTRALE && rotObj == null) {
                problems.add(tag + " : rotation manquante pour " + t.id + " @ " + p.key());
            }
            if (t == RoomType.CENTRALE && p.level() == 0
                    && (rotObj == null || rotObj != 0)) {
                problems.add(tag + " : rotation Centrale @ " + p.key()
                        + " doit etre 0 (entree P3 nord-est + sorties P4), mais est " + rotObj);
            }
            int rot = rotObj == null ? 0 : rotObj;
            if (rot < 0 || rot > 3) {
                problems.add(tag + " : rotation invalide " + rot + " pour " + t.id + " @ " + p.key());
            }
            List<Point> fp = DungeonRoomPlacement.footprint(p, t.size, Math.floorMod(rot, 4));
            if (!fp.contains(p)) {
                problems.add(tag + " : ancre " + t.id + " @ " + p.key() + " hors de son empreinte");
            }
            for (Point c : fp) {
                if (c.isOutOfBounds()) {
                    problems.add(tag + " : empreinte " + t.id + " @ " + p.key() + " hors bornes (" + c.key() + ")");
                    break;
                }
            }
            out.put(p, fp);
        }
        if (dr.roomRotations != null) {
            for (var e : dr.roomRotations.entrySet()) {
                RoomType t = labels.get(e.getKey());
                if (t == null || t.size.cells() <= 1) {
                    problems.add(tag + " : rotation orpheline @ " + e.getKey().key());
                } else if (e.getValue() == null || e.getValue() < 0 || e.getValue() > 3) {
                    problems.add(tag + " : rotation invalide " + e.getValue() + " pour " + t.id + " @ " + e.getKey().key());
                }
            }
        }
        List<Point> anchors = new ArrayList<>(out.keySet());
        for (int i = 0; i < anchors.size(); i++) {
            Set<Point> fi = new HashSet<>(out.get(anchors.get(i)));
            for (int j = i + 1; j < anchors.size(); j++) {
                for (Point c : out.get(anchors.get(j))) {
                    if (fi.contains(c)) {
                        problems.add(tag + " : empreintes qui se chevauchent : "
                                + labels.get(anchors.get(i)).id + " @ " + anchors.get(i).key()
                                + " et " + labels.get(anchors.get(j)).id + " @ " + anchors.get(j).key()
                                + " sur " + c.key());
                        break;
                    }
                }
            }
        }
        for (var ae : out.entrySet()) {
            Set<Point> fp = new HashSet<>(ae.getValue());
            for (var le : labels.entrySet()) {
                if (le.getValue() == null) continue;
                Point lp = le.getKey();
                if (lp.equals(ae.getKey())) continue;
                if (fp.contains(lp)) {
                    problems.add(tag + " : label " + le.getValue().id + " @ " + lp.key()
                            + " a l'interieur de l'empreinte de " + labels.get(ae.getKey()).id
                            + " @ " + ae.getKey().key());
                }
            }
        }
    }

    /** Tout nœud d'adjacence doit avoir un label, sauf les cellules internes d'une grande salle. */
    private static void checkLabelCoverage(List<String> problems, DungeonResult dr,
                                           Map<Point, List<Point>> footprints, String tag) {
        Set<Point> allowed = new HashSet<>();
        for (List<Point> fp : footprints.values()) allowed.addAll(fp);
        checkLayerCoverage(problems, dr.labelsAt(0), dr.adjAt(0), allowed, "ETAGE 0", tag);
        if (dr.topLabels != null && dr.p4Adj != null) {
            checkLayerCoverage(problems, dr.labelsAt(1), dr.adjAt(1), allowed, "ETAGE 1", tag);
        }
        checkLayerCoverage(problems, dr.unifiedLabels, dr.unifiedAdj, allowed, "GRAPHE 3D", tag);
    }

    private static void checkLayerCoverage(List<String> problems, Map<Point, RoomType> labels,
                                           Map<Point, Set<Point>> adj, Set<Point> allowed,
                                           String scope, String tag) {
        if (labels == null || adj == null) return;
        for (var e : labels.entrySet()) {
            if (e.getValue() == null) {
                problems.add(tag + " : " + scope + " label NULL @ " + e.getKey().key());
            }
        }
        for (Point n : adj.keySet()) {
            if (!labels.containsKey(n) || labels.get(n) == null) {
                if (!allowed.contains(n)) {
                    problems.add(tag + " : " + scope + " noeud SANS LABEL @ " + n.key());
                }
            }
        }
    }

    private static Point uniquePoint(Map<Point, RoomType> labels, RoomType type) {
        if (labels == null) return null;
        Point found = null;
        for (var e : labels.entrySet()) {
            if (e.getValue() == type) {
                if (found != null) return null;
                found = e.getKey();
            }
        }
        return found;
    }

    private static boolean hasEdge(Map<Point, Set<Point>> adj, Point a, Point b) {
        return a != null && b != null && adj != null
                && adj.getOrDefault(a, Set.of()).contains(b)
                && adj.getOrDefault(b, Set.of()).contains(a);
    }

    private static List<Point> externalNeighbors(Map<Point, Set<Point>> adj, Point p, Set<Point> group) {
        List<Point> out = new ArrayList<>();
        for (Point nb : adj.getOrDefault(p, Set.of())) if (!group.contains(nb)) out.add(nb);
        return out;
    }

    private static boolean isP3Special(RoomType t) {
        return t == RoomType.SHOP || t == RoomType.BIB_1 || t == RoomType.BIB_2
            || t == RoomType.CENTRALE || t == RoomType.GARDEN || t == RoomType.STATUE
            || t == RoomType.BLACK_MARKET
            || t == RoomType.WELL_DJ || t == RoomType.LOOT_DJ_1 || t == RoomType.LOOT_DJ_2 || t == RoomType.LOOT_DJ_3
            || t == RoomType.MONSTER_DJ_1 || t == RoomType.MONSTER_DJ_2 || t == RoomType.MONSTER_DJ_3
            || t == RoomType.MONSTER_DJ_4 || t == RoomType.MONSTER_DJ_5
            || t.isCampCentral() || t.isIntendant() || t.isPrisonCentral();
    }

    private static boolean isP3Node(RoomType t) {
        if (t == null) return false;
        if (t.isGeneric()) return t.theme == DungeonGenerator.Theme.DJ;
        return isP3Special(t);
    }

    private static void checkCompositeTopology(List<String> problems, DungeonResult dr, String tag) {
        Map<Point, RoomType> l0 = dr.labelsAt(0);
        Map<Point, Set<Point>> a0 = dr.adjAt(0);
        Map<Point, RoomType> l1 = dr.labelsAt(1);
        Map<Point, Set<Point>> a1 = dr.adjAt(1);

        // ---- Taverne : T1-T2-T3-T4, entrée/sortie sur couloirs caverne ----
        Point t1 = uniquePoint(l0, RoomType.TAVERN_1), t2 = uniquePoint(l0, RoomType.TAVERN_2);
        Point t3 = uniquePoint(l0, RoomType.TAVERN_3), t4 = uniquePoint(l0, RoomType.TAVERN_4);
        if (t1 != null && t2 != null && t3 != null && t4 != null) {
            requireEdge(problems, tag, "ETAGE 0", "Taverne", a0, t1, t2);
            requireEdge(problems, tag, "ETAGE 0", "Taverne", a0, t2, t3);
            requireEdge(problems, tag, "ETAGE 0", "Taverne", a0, t3, t4);
            Set<Point> group = Set.of(t1, t2, t3, t4);
            checkDegree(problems, tag, "ETAGE 0", "TAVERN_1", a0, t1, 2);
            checkDegree(problems, tag, "ETAGE 0", "TAVERN_2", a0, t2, 2);
            checkDegree(problems, tag, "ETAGE 0", "TAVERN_3", a0, t3, 2);
            checkDegree(problems, tag, "ETAGE 0", "TAVERN_4", a0, t4, 2);
            for (Point p : new Point[]{t1, t4}) {
                for (Point ext : externalNeighbors(a0, p, group)) {
                    RoomType et = l0.get(ext);
                    if (!isCaveBiomeNode(et)) {
                        problems.add(tag + " : ETAGE 0 Taverne : sortie " + l0.get(p).id
                                + " doit donner sur la caverne P1/P2, pas " + et + " @ " + ext.key());
                    }
                }
            }
        }

        // ---- Bloc Prison centrale : chaîne C1-C2-C3-C4, entrée P3 donjon ----
        Point pc1 = uniquePoint(l0, RoomType.PRISON_C1), pc2 = uniquePoint(l0, RoomType.PRISON_C2);
        Point pc3 = uniquePoint(l0, RoomType.PRISON_C3), pc4 = uniquePoint(l0, RoomType.PRISON_C4);
        if (pc1 != null && pc2 != null && pc3 != null && pc4 != null) {
            checkChain(problems, tag, "ETAGE 0", "PRISON_C", l0, a0,
                    List.of(pc1, pc2, pc3, pc4), Set.of(RoomType.PRISON_C1, RoomType.PRISON_C2,
                            RoomType.PRISON_C3, RoomType.PRISON_C4), true);
        }

        // ---- Intendant : Int1 -> Int2 -> Int3, entrée P3 donjon ----
        Point i1 = uniquePoint(l0, RoomType.INTENDANT_1), i2 = uniquePoint(l0, RoomType.INTENDANT_2);
        Point i3 = uniquePoint(l0, RoomType.INTENDANT_3);
        if (i1 != null && i2 != null && i3 != null) {
            checkChain(problems, tag, "ETAGE 0", "INTENDANT", l0, a0,
                    List.of(i1, i2, i3), Set.of(RoomType.INTENDANT_1, RoomType.INTENDANT_2, RoomType.INTENDANT_3), true);
        }

        // ---- Campement P2 : Ca1-Ca2-Ca3-Ca4, Ca1 côté caverne, Ca3 -> P3 donjon ----
        Point ca1 = uniquePoint(l0, RoomType.CAMP_1), ca2 = uniquePoint(l0, RoomType.CAMP_2);
        Point ca3 = uniquePoint(l0, RoomType.CAMP_3), ca4 = uniquePoint(l0, RoomType.CAMP_4);
        if (ca1 != null && ca2 != null && ca3 != null && ca4 != null) {
            requireEdge(problems, tag, "ETAGE 0", "Campement", a0, ca1, ca2);
            requireEdge(problems, tag, "ETAGE 0", "Campement", a0, ca2, ca3);
            requireEdge(problems, tag, "ETAGE 0", "Campement", a0, ca3, ca4);
            Set<Point> group = Set.of(ca1, ca2, ca3, ca4);
            checkDegree(problems, tag, "ETAGE 0", "CAMP_1", a0, ca1, 2);
            checkDegree(problems, tag, "ETAGE 0", "CAMP_2", a0, ca2, 2);
            checkDegree(problems, tag, "ETAGE 0", "CAMP_3", a0, ca3, 3);
            checkDegree(problems, tag, "ETAGE 0", "CAMP_4", a0, ca4, 1);
            for (Point ext : externalNeighbors(a0, ca1, group)) {
                if (!isCaveGeneric(l0.get(ext))) {
                    problems.add(tag + " : ETAGE 0 Campement : Ca1 doit entrer depuis une caverne P12, pas " + l0.get(ext) + " @ " + ext.key());
                }
            }
            for (Point ext : externalNeighbors(a0, ca3, group)) {
                if (!isP3Node(l0.get(ext))) {
                    problems.add(tag + " : ETAGE 0 Campement : la sortie de Ca3 doit entrer en P3 donjon (DJ), pas " + l0.get(ext) + " @ " + ext.key());
                } else if (a0.getOrDefault(ext, Set.of()).size() < 2) {
                    problems.add(tag + " : ETAGE 0 Campement : sortie Ca3 sans suite P3 @ " + ext.key());
                }
            }
        }

        // ---- Camp central P3 : carrefour, 2 branches qui continuent P3 ----
        Point cc1 = uniquePoint(l0, RoomType.CAMP_CENTRAL_1), cc2 = uniquePoint(l0, RoomType.CAMP_CENTRAL_2);
        Point cc3 = uniquePoint(l0, RoomType.CAMP_CENTRAL_3), cc4 = uniquePoint(l0, RoomType.CAMP_CENTRAL_4);
        if (cc1 != null && cc2 != null && cc3 != null && cc4 != null) {
            requireEdge(problems, tag, "ETAGE 0", "Camp central", a0, cc3, cc4);
            requireEdge(problems, tag, "ETAGE 0", "Camp central", a0, cc3, cc2);
            requireEdge(problems, tag, "ETAGE 0", "Camp central", a0, cc2, cc1);
            Set<Point> group = Set.of(cc1, cc2, cc3, cc4);
            checkDegree(problems, tag, "ETAGE 0", "CAMP_CENTRAL_1", a0, cc1, 1);
            checkDegree(problems, tag, "ETAGE 0", "CAMP_CENTRAL_2", a0, cc2, 3);
            checkDegree(problems, tag, "ETAGE 0", "CAMP_CENTRAL_3", a0, cc3, 3);
            checkDegree(problems, tag, "ETAGE 0", "CAMP_CENTRAL_4", a0, cc4, 2);
            // Aucune arête interdite dans le carré 2x2 (CC1-CC3/CC4, CC2-CC4)
            if (hasEdge(a0, cc1, cc3) || hasEdge(a0, cc1, cc4) || hasEdge(a0, cc2, cc4)) {
                problems.add(tag + " : ETAGE 0 Camp central : arete interdite dans le carre 2x2");
            }
            // CC3 : entrée depuis P3 (DJ), CC2/CC4 : deux branches DJ qui continuent
            for (Point ext : externalNeighbors(a0, cc3, group)) {
                if (!isP3Node(l0.get(ext))) {
                    problems.add(tag + " : ETAGE 0 Camp central : entree CC3 hors P3 (" + l0.get(ext) + " @ " + ext.key() + ")");
                }
            }
            Set<Point> exits = new LinkedHashSet<>();
            for (Point exit : externalNeighbors(a0, cc2, group)) exits.add(exit);
            for (Point exit : externalNeighbors(a0, cc4, group)) exits.add(exit);
            if (exits.size() != 2) {
                problems.add(tag + " : ETAGE 0 Camp central : 2 branches attendues depuis CC2/CC4, trouve " + exits.size());
            }
            for (Point exit : exits) {
                if (!isP3Node(l0.get(exit))) {
                    problems.add(tag + " : ETAGE 0 Camp central : sortie de branche doit etre une cellule donjon P3 @ " + exit.key());
                    continue;
                }
                // La branche doit continuer au moins 2 cellules apres la sortie.
                Point prev = null;
                for (Point p : group) if (hasEdge(a0, p, exit)) { prev = p; break; }
                Point cur = exit;
                int steps = 0;
                while (cur != null && steps < 32) {
                    Point next = null;
                    for (Point nb : a0.getOrDefault(cur, Set.of())) if (!nb.equals(prev)) { next = nb; break; }
                    if (next == null) break;
                    RoomType nt = l0.get(next);
                    if (!isP3Node(nt)) {
                        problems.add(tag + " : ETAGE 0 Camp central : branche sort de P3 (" + nt + " @ " + next.key() + ")");
                        break;
                    }
                    steps++;
                    prev = cur; cur = next;
                    if (a0.getOrDefault(cur, Set.of()).size() != 2) break;
                }
                if (steps < 2) {
                    problems.add(tag + " : ETAGE 0 Camp central : branche trop courte (" + steps + " cellule(s)) depuis " + exit.key());
                }
            }
        }

        // ---- Bib1/Bib2 : Bib1 cote donjon, Bib2 vers le chemin caverne du hub ----
        Point bib1 = uniquePoint(l0, RoomType.BIB_1), bib2 = uniquePoint(l0, RoomType.BIB_2);
        if (bib1 != null && bib2 != null) {
            requireEdge(problems, tag, "ETAGE 0", "Bibliotheque", a0, bib1, bib2);
            checkDegree(problems, tag, "ETAGE 0", "BIB_1", a0, bib1, 2);
            checkDegree(problems, tag, "ETAGE 0", "BIB_2", a0, bib2, 2);
            for (Point ext : externalNeighbors(a0, bib1, Set.of(bib1, bib2))) {
                if (!isP3Node(l0.get(ext))) {
                    problems.add(tag + " : ETAGE 0 Bib1 doit etre attache a P3 donjon, pas " + l0.get(ext) + " @ " + ext.key());
                }
            }
            for (Point ext : externalNeighbors(a0, bib2, Set.of(bib1, bib2))) {
                if (!isCaveGeneric(l0.get(ext))) {
                    problems.add(tag + " : ETAGE 0 Bib2 doit ouvrir sur le chemin caverne P12, pas " + l0.get(ext) + " @ " + ext.key());
                }
            }
            Point hub = uniquePoint(l0, RoomType.CENTRALE);
            if (hub != null) {
                List<Point> hubFp = DungeonRoomPlacement.footprint(hub, RoomType.CENTRALE.size,
                        dr.roomRotations == null ? 0 : dr.roomRotations.getOrDefault(hub, 0));
                Set<Point> hubCells = new HashSet<>(hubFp);
                pathThrough(problems, tag, "ETAGE 0", "Bib2->Hub", l0, a0, bib2, Set.of(bib1),
                        p -> isCaveGeneric(l0.get(p)) || hubCells.contains(p), Set.of(hub));
            }
        }

        // ---- Orc P1 : PorteDonjon (caverne) -> Orc, entree cote caverne P12 ----
        Point orc = uniquePoint(l0, RoomType.ORC);
        Point doorOrc = uniquePoint(l0, RoomType.DOOR_DONJON);
        if (orc != null && doorOrc != null) {
            requireEdge(problems, tag, "ETAGE 0", "Orc", a0, doorOrc, orc);
            checkDegree(problems, tag, "ETAGE 0", "ORC", a0, orc, 1);
            checkDegree(problems, tag, "ETAGE 0", "PorteDonjon (Orc)", a0, doorOrc, 2);
            for (Point other : externalNeighbors(a0, doorOrc, Set.of(doorOrc, orc))) {
                if (!isCaveGeneric(l0.get(other))) {
                    problems.add(tag + " : ETAGE 0 Porte Orc doit etre cote caverne P12, pas " + l0.get(other) + " @ " + other.key());
                }
            }
        }

        // ---- Chapelle/Crypte P4 : Chapelle1->2, couloir caverne, Crypte1->2 ----
        Point ch1 = uniquePoint(l1, RoomType.CHAPEL_1), ch2 = uniquePoint(l1, RoomType.CHAPEL_2);
        Point cr1 = uniquePoint(l1, RoomType.CRYPT_1), cr2 = uniquePoint(l1, RoomType.CRYPT_2);
        if (ch1 != null && ch2 != null && cr1 != null && cr2 != null) {
            requireEdge(problems, tag, "ETAGE 1", "Chapelle/Crypte", a1, ch1, ch2);
            requireEdge(problems, tag, "ETAGE 1", "Chapelle/Crypte", a1, cr1, cr2);
            checkDegree(problems, tag, "ETAGE 1", "CHAPEL_1", a1, ch1, 2);
            checkDegree(problems, tag, "ETAGE 1", "CRYPT_2", a1, cr2, 1);
            for (Point ext : externalNeighbors(a1, ch1, Set.of(ch1, ch2))) {
                if (!isP4Node(l1.get(ext))) {
                    problems.add(tag + " : ETAGE 1 Chapelle doit etre accrochee au biome caverne P4, pas " + l1.get(ext) + " @ " + ext.key());
                }
            }
            // Le chemin doit relier Chapelle2 a Crypte1 (via couloirs caverne uniquement)
            if (ch2 != null && cr1 != null) {
                Set<Point> seen = new HashSet<>();
                Deque<Point> q = new ArrayDeque<>();
                for (Point nb : a1.getOrDefault(ch2, Set.of())) {
                    if (isCaveGeneric(l1.get(nb)) && seen.add(nb)) q.add(nb);
                }
                boolean reached = false;
                while (!q.isEmpty()) {
                    Point p = q.poll();
                    if (p.equals(cr1) || hasEdge(a1, p, cr1)) { reached = true; break; }
                    for (Point nb : a1.getOrDefault(p, Set.of())) {
                        if (isCaveGeneric(l1.get(nb)) && seen.add(nb)) q.add(nb);
                    }
                }
                if (!reached) {
                    problems.add(tag + " : ETAGE 1 Chapelle2 et Crypte1 ne sont pas reliees par un couloir caverne P12");
                }
            }
        }

        // ---- Village gobelin : PorteGob cote caverne -> village gobelin ----
        Point gd = uniquePoint(l1, RoomType.GOBLIN_DOOR);
        Point tr1 = uniquePoint(l1, RoomType.GOBLIN_THRONE_1), tr2 = uniquePoint(l1, RoomType.GOBLIN_THRONE_2);
        if (gd != null) {
            checkDegree(problems, tag, "ETAGE 1", "GOBLIN_DOOR", a1, gd, 2);
            int caveSide = 0, goblinSide = 0;
            for (Point nb : a1.getOrDefault(gd, Set.of())) {
                RoomType nt = l1.get(nb);
                if (isGoblinNode(nt)) goblinSide++;
                else caveSide++;
            }
            if (caveSide != 1 || goblinSide != 1) {
                problems.add(tag + " : ETAGE 1 PorteGob doit separer 1 cote caverne P4 et 1 cote village gobelin (trouve " + caveSide + "/" + goblinSide + ")");
            }
        }
        if (tr1 != null && tr2 != null) {
            requireEdge(problems, tag, "ETAGE 1", "Trone gobelin", a1, tr1, tr2);
            checkDegree(problems, tag, "ETAGE 1", "TRONE_GOBELIN_2", a1, tr2, 1);
            checkDegree(problems, tag, "ETAGE 1", "TRONE_GOBELIN_1", a1, tr1, 2);
            for (Point nb : a1.getOrDefault(tr1, Set.of())) {
                if (nb.equals(tr2)) continue;
                RoomType bt = l1.get(nb);
                if (bt != RoomType.CG1 && bt != RoomType.GI2 && bt != RoomType.GI3) {
                    problems.add(tag + " : ETAGE 1 TroneG1 doit etre precede d'un couloir/intersection gobelin (CG1/GI2/GI3), pas "
                            + bt + " @ " + nb.key());
                }
            }
        }

        // ---- Temple P4 : PorteDonjon caverne -> couloir caverne qui tourne -> Temple ----
        Point temple = uniquePoint(l1, RoomType.TEMPLE);
        Point doorTemple = null;
        for (var e : l1.entrySet()) {
            if (e.getValue() == RoomType.DOOR_DONJON) { doorTemple = e.getKey(); break; }
        }
        if (temple != null && doorTemple != null) {
            checkDegree(problems, tag, "ETAGE 1", "PorteDonjon (Temple)", a1, doorTemple, 2);
            List<Point> fpTemple = DungeonRoomPlacement.footprint(temple, RoomType.TEMPLE.size,
                    dr.roomRotations == null ? 0 : dr.roomRotations.getOrDefault(temple, 0));
            Point corr = null, parent = null;
            for (Point nb : a1.getOrDefault(doorTemple, Set.of())) {
                RoomType nt = l1.get(nb);
                if (!isCaveGeneric(nt)) {
                    problems.add(tag + " : ETAGE 1 Porte du Temple doit donner sur une caverne P12, pas " + nt + " @ " + nb.key());
                    continue;
                }
                boolean touchesFp = false;
                for (Point f : fpTemple) if (hasEdge(a1, nb, f)) { touchesFp = true; break; }
                if (touchesFp) corr = nb; else parent = nb;
            }
            if (corr == null) {
                problems.add(tag + " : ETAGE 1 Temple : aucune caverne P12 entre la PorteDonjon et le Temple");
            } else {
                Set<Point> allowed = new HashSet<>();
                for (var e : l1.entrySet()) if (e.getValue() != null && e.getValue().size.cells() > 1) {
                    allowed.addAll(DungeonRoomPlacement.footprint(e.getKey(), e.getValue().size,
                            dr.roomRotations == null ? 0 : dr.roomRotations.getOrDefault(e.getKey(), 0)));
                }
                if (!isCaveGeneric(l1.get(corr)) || DungeonGenerator.shapeOf(a1.getOrDefault(corr, Set.of())) != DungeonGenerator.Shape.TURN) {
                    problems.add(tag + " : ETAGE 1 Temple : le couloir devant le Temple doit etre un virage caverne P12 @ " + corr.key());
                }
                boolean touchesTemple = false;
                for (Point nb : a1.getOrDefault(corr, Set.of())) {
                    if (!nb.equals(doorTemple) && fpTemple.contains(nb)) touchesTemple = true;
                }
                if (!touchesTemple) {
                    problems.add(tag + " : ETAGE 1 Temple : le couloir caverne n'aboutit pas a l'empreinte du Temple");
                }
                // Le couloir virage ne doit avoir que le couloir parent + l'entree du Temple
                if (a1.getOrDefault(corr, Set.of()).size() != 2) {
                    problems.add(tag + " : ETAGE 1 Temple : couloir d'approche deg=" + a1.getOrDefault(corr, Set.of()).size());
                }
                // Une seule porte d'entree pour le Temple (aucune autre arete vers l'empreinte)
                checkFootprintSingleEntry(problems, tag, "ETAGE 1", "Temple", a1, fpTemple, corr);
            }
        }

        // ---- Arbre P4 : empreinte 2x2, entree unique depuis la caverne P12 ----
        Point tree = uniquePoint(l1, RoomType.TREE);
        if (tree != null) {
            int rot = dr.roomRotations == null ? 0 : dr.roomRotations.getOrDefault(tree, 0);
            List<Point> fpTree = DungeonRoomPlacement.footprint(tree, RoomType.TREE.size, rot);
            Set<Point> fpSet = new HashSet<>(fpTree);
            Point ext = null;
            int extCount = 0;
            for (Point c : fpSet) {
                for (Point nb : a1.getOrDefault(c, Set.of())) {
                    if (!fpSet.contains(nb)) { ext = nb; extCount++; }
                }
            }
            if (extCount != 1 || ext == null || !isCaveGeneric(l1.get(ext))) {
                problems.add(tag + " : ETAGE 1 Arbre doit avoir une seule entree depuis une caverne P12 (trouve "
                        + extCount + " arete(s) externe(s))");
            }
        }
    }

    private static void requireEdge(List<String> problems, String tag, String scope, String group,
                                    Map<Point, Set<Point>> adj, Point a, Point b) {
        if (!hasEdge(adj, a, b)) {
            problems.add(tag + " : " + scope + " " + group + " : arete manquante " + a.key() + " <-> " + b.key());
        }
    }

    private static void checkDegree(List<String> problems, String tag, String scope, String name,
                                    Map<Point, Set<Point>> adj, Point p, int expected) {
        int deg = adj.getOrDefault(p, Set.of()).size();
        if (deg != expected) {
            problems.add(tag + " : " + scope + " " + name + " @ " + p.key()
                    + " doit avoir deg=" + expected + " mais a " + deg);
        }
    }

    private static void checkChain(List<String> problems, String tag, String scope, String name,
                                   Map<Point, RoomType> labels, Map<Point, Set<Point>> adj,
                                   List<Point> chain, Set<RoomType> groupTypes, boolean entryFromDj) {
        if (chain == null || chain.isEmpty()) return;
        for (int i = 0; i + 1 < chain.size(); i++) {
            requireEdge(problems, tag, scope, name, adj, chain.get(i), chain.get(i + 1));
        }
        Set<Point> group = new HashSet<>(chain);
        for (int i = 0; i < chain.size(); i++) {
            int expected = (i == 0 || i == chain.size() - 1) ? (i == 0 ? 2 : 1) : 2;
            // Un maillon final avec sortie externe (ex. T4) est gere ailleurs ; ici
            // les blocs Prison/Intendant se terminent en cul-de-sac.
            checkDegree(problems, tag, scope, name + "#" + (i + 1), adj, chain.get(i), expected);
        }
        for (Point ext : externalNeighbors(adj, chain.get(0), group)) {
            RoomType et = labels.get(ext);
            if (entryFromDj ? !isP3Node(et) : !isCaveGeneric(et)) {
                problems.add(tag + " : " + scope + " " + name + " : entree doit venir du theme attendu, pas "
                        + et + " @ " + ext.key());
            }
        }
    }

    private static void checkFootprintSingleEntry(List<String> problems, String tag, String scope, String name,
                                                   Map<Point, Set<Point>> adj, List<Point> footprint, Point expectedOutside) {
        Set<Point> fp = new HashSet<>(footprint);
        Set<Point> outside = new HashSet<>();
        for (Point c : fp) {
            for (Point nb : adj.getOrDefault(c, Set.of())) if (!fp.contains(nb)) outside.add(nb);
        }
        if (outside.size() != 1 || !outside.contains(expectedOutside)) {
            problems.add(tag + " : " + scope + " " + name + " doit avoir une seule entree externe ("
                    + expectedOutside.key() + "), trouve " + outside.stream().map(Point::key).sorted().toList());
        }
    }

    /** BFS restreint : chemin de start a target via des cellules autorisees (hors excluded). */
    private static boolean pathThrough(List<String> problems, String tag, String scope, String name,
                                       Map<Point, RoomType> labels, Map<Point, Set<Point>> adj,
                                       Point start, Set<Point> excluded, java.util.function.Predicate<Point> allowed,
                                       Set<Point> targets) {
        Set<Point> seen = new HashSet<>();
        Deque<Point> q = new ArrayDeque<>();
        q.add(start); seen.add(start);
        while (!q.isEmpty()) {
            Point p = q.poll();
            if (targets != null && targets.contains(p)) return true;
            for (Point nb : adj.getOrDefault(p, Set.of())) {
                if (excluded != null && excluded.contains(nb)) continue;
                if (allowed != null && !allowed.test(nb) && (targets == null || !targets.contains(nb))) continue;
                if (seen.add(nb)) q.add(nb);
            }
        }
        problems.add(tag + " : " + scope + " " + name + " : aucun chemin valide");
        return false;
    }

    private record P5Info(int level, Point wall, Point s1, Set<Point> cells) {}

    private static P5Info checkP5(List<String> problems, DungeonResult dr,
                                  Map<Point, List<Point>> footprints, String tag) {
        List<DungeonGenerator.FinWallEntry> walls = dr.finWalls;
        if (walls == null || walls.isEmpty()) {
            problems.add(tag + " : P5 absente (aucun passage secret)");
            return null;
        }
        if (walls.size() != 1) {
            problems.add(tag + " : P5 attend exactement 1 passage secret mais en a " + walls.size());
        }
        DungeonGenerator.FinWallEntry w = walls.get(0);
        if (w.dir < 0 || w.dir > 3) {
            problems.add(tag + " : P5 direction de passage invalide : " + w.dir);
            return null;
        }
        Point wall = new Point(w.cellX, w.cellZ, w.level);
        Point s1 = wall.move(DungeonGenerator.DIR_OFFSET[w.dir]);
        Map<Point, Set<Point>> adj = dr.unifiedAdj;
        Map<Point, RoomType> labels = dr.unifiedLabels;
        if (adj == null || labels == null || !adj.containsKey(wall)) {
            problems.add(tag + " : P5 cellule support @ " + wall.key() + " absente du graphe");
            return null;
        }
        if (!adj.getOrDefault(wall, Set.of()).contains(s1) || !adj.getOrDefault(s1, Set.of()).contains(wall)) {
            problems.add(tag + " : P5 cellule support @ " + wall.key() + " non reliee a s1 @ " + s1.key());
        }
        // Type de depart autorise : C1/C2/C3 (couloir), I2 (virage) ou I3 (intersection).
        RoomType preType = w.preType == null ? null : RoomType.byId(w.preType);
        if (preType != RoomType.C1 && preType != RoomType.C2 && preType != RoomType.C3
                && preType != RoomType.I2 && preType != RoomType.I3) {
            problems.add(tag + " : P5 type de depart invalide '" + w.preType + "' @ " + wall.key());
        } else {
            RoomType expectedPost = preType == RoomType.I3 ? RoomType.I4 : RoomType.I3;
            if (labels.get(wall) != expectedPost) {
                problems.add(tag + " : P5 cellule support @ " + wall.key() + " doit devenir " + expectedPost.id
                        + " mais est " + labels.get(wall));
            }
            List<Point> preNbs = new ArrayList<>();
            for (Point nb : adj.getOrDefault(wall, Set.of())) if (!nb.equals(s1)) preNbs.add(nb);
            DungeonGenerator.Shape preShape = DungeonGenerator.shapeOf(new HashSet<>(preNbs));
            if (preType.shape != preShape) {
                problems.add(tag + " : P5 pre-type " + preType.id + " @ " + wall.key()
                        + " ne correspond pas aux voisins hors passage (" + preShape + ")");
            }
            if (adj.getOrDefault(wall, Set.of()).size() != preNbs.size() + 1) {
                problems.add(tag + " : P5 cellule support @ " + wall.key() + " degre incoherent");
            }
        }
        if (s1.level() != wall.level()) {
            problems.add(tag + " : P5 s1 change de niveau");
        }
        Set<Point> comp = new HashSet<>();
        Deque<Point> q = new ArrayDeque<>();
        comp.add(s1); q.add(s1);
        boolean leaked = false;
        while (!q.isEmpty()) {
            Point cur = q.poll();
            for (Point nb : adj.getOrDefault(cur, Set.of())) {
                if (cur.equals(s1) && nb.equals(wall)) continue;
                if (nb.equals(wall)) {
                    if (!leaked) {
                        problems.add(tag + " : P5 fuit vers le reste du donjon via " + wall.key());
                        leaked = true;
                    }
                    continue;
                }
                if (nb.level() != wall.level()) {
                    problems.add(tag + " : P5 contient une cellule hors etage @ " + nb.key());
                    continue;
                }
                if (comp.add(nb)) q.add(nb);
            }
        }
        int fin1Count = 0, fin2Count = 0;
        Point fin1Anchor = null, fin2Anchor = null;
        for (Point p : comp) {
            RoomType t = labels.get(p);
            if (t == null) continue;
            if (t == RoomType.FIN_1) { fin1Count++; fin1Anchor = p; }
            else if (t == RoomType.FIN_2) { fin2Count++; fin2Anchor = p; }
            else if (t.isGeneric()) {
                if (t.theme != DungeonGenerator.Theme.P12) {
                    problems.add(tag + " : P5 label generique hors theme caverne : " + t.id + " @ " + p.key());
                }
            } else {
                problems.add(tag + " : P5 ne doit contenir que le petit chemin + Fin (label inattendu "
                        + t.id + " @ " + p.key() + ")");
            }
        }
        if (fin1Count != 1 || fin2Count != 1) {
            problems.add(tag + " : P5 doit contenir Fin1/Fin2 exactement une fois (trouve " + fin1Count + "/" + fin2Count + ")");
        }
        if (comp.size() < 10 || comp.size() > 32) {
            problems.add(tag + " : P5 doit etre un petit chemin vers Fin (taille " + comp.size()
                    + " cellules, attendu 10..32)");
        }
        if (fin1Anchor != null && fin2Anchor != null && footprints != null) {
            List<Point> fp1 = footprints.get(fin1Anchor), fp2 = footprints.get(fin2Anchor);
            if (fp1 == null || fp2 == null) {
                problems.add(tag + " : P5 empreintes Fin1/Fin2 introuvables");
            } else {
                Set<Point> u = new HashSet<>(fp1);
                u.addAll(fp2);
                if (!comp.containsAll(fp1) || !comp.containsAll(fp2)) {
                    problems.add(tag + " : P5 empreinte Fin deborde de la composante secrete");
                }
                boolean adjacent = false;
                for (Point c : fp1) {
                    for (Point nb : adj.getOrDefault(c, Set.of())) if (fp2.contains(nb)) adjacent = true;
                }
                if (!adjacent) {
                    problems.add(tag + " : P5 Fin1 et Fin2 ne se touchent pas");
                }
                int extCount = 0;
                Point extNode = null;
                for (Point c : u) {
                    for (Point nb : adj.getOrDefault(c, Set.of())) {
                        if (!u.contains(nb)) { extCount++; extNode = nb; }
                    }
                }
                if (extCount != 1 || extNode == null || labels.get(extNode) == null || !isCaveGeneric(labels.get(extNode))) {
                    problems.add(tag + " : P5 Fin doit avoir une seule entree depuis le petit chemin caverne (trouve " + extCount + ")");
                }
                if (dr.roomRotations != null) {
                    Integer r1 = dr.roomRotations.get(fin1Anchor), r2 = dr.roomRotations.get(fin2Anchor);
                    if (r1 == null || r2 == null || !r1.equals(r2)) {
                        problems.add(tag + " : P5 Fin1/Fin2 doivent avoir la meme rotation explicite");
                    }
                }
            }
        }
        return new P5Info(w.level, wall, s1, comp);
    }

    /**
     * Règles d'espacement (cahier des charges) :
     *  - deux salles monstre (M1-M5, MJ1-MJ5) toujours à distance >= MONSTER_MIN_DIST
     *    (au moins 2 salles neutres entre elles) ;
     *  - toute salle monstre à distance >= OGRE_MIN_MONSTER_DIST de l'Ogre (3 salles min) ;
     *  - un cul-de-sac générique (cul/culDJ/CDG) jamais après une ligne droite : son parent
     *    à 2 voisins doit être un VIRAGE, pas un couloir droit (intersection = toujours OK).
     */
    private static void checkSpacingRules(List<String> problems, Map<Point, RoomType> labels,
                                          Map<Point, Set<Point>> adj, String scope, String tag, boolean checkOgre) {
        if (labels == null || labels.isEmpty() || adj == null) return;

        List<Point> monsters = new ArrayList<>();
        Point ogre = null;
        for (var e : labels.entrySet()) {
            if (e.getValue().isMonster()) monsters.add(e.getKey());
            if (e.getValue() == RoomType.OGRE) ogre = e.getKey();
        }
        for (int i = 0; i < monsters.size(); i++) {
            Map<Point, Integer> d = DungeonGenerator.bfsDistances(adj, monsters.get(i));
            for (int j = i + 1; j < monsters.size(); j++) {
                int dd = d.getOrDefault(monsters.get(j), Integer.MAX_VALUE);
                if (dd < DungeonGenerator.MONSTER_MIN_DIST) {
                    problems.add(tag + " : " + scope + " monstres trop proches (dist " + dd
                            + " < " + DungeonGenerator.MONSTER_MIN_DIST + ") : "
                            + labels.get(monsters.get(i)).id + " @(" + monsters.get(i).key() + ") <-> "
                            + labels.get(monsters.get(j)).id + " @(" + monsters.get(j).key() + ")");
                }
            }
            if (checkOgre && ogre != null) {
                int dd = d.getOrDefault(ogre, Integer.MAX_VALUE);
                if (dd < DungeonGenerator.OGRE_MIN_MONSTER_DIST) {
                    problems.add(tag + " : " + scope + " monstre trop proche de l'Ogre (dist " + dd
                            + " < " + DungeonGenerator.OGRE_MIN_MONSTER_DIST + ") : "
                            + labels.get(monsters.get(i)).id + " @(" + monsters.get(i).key() + ")");
                }
            }
        }

        for (var e : labels.entrySet()) {
            if (!DungeonGenerator.isGenericDeadEnd(e.getValue())) continue;
            Set<Point> nb = adj.getOrDefault(e.getKey(), Set.of());
            if (nb.size() != 1) continue;
            Point parent = nb.iterator().next();
            Set<Point> pAdj = adj.getOrDefault(parent, Set.of());
            if (pAdj.size() == 2 && DungeonGenerator.shapeOf(pAdj) == DungeonGenerator.Shape.STRAIGHT) {
                problems.add(tag + " : " + scope + " cul-de-sac après une ligne droite @("
                        + e.getKey().key() + "), parent @(" + parent.key() + ")=" + labels.get(parent).id);
            }
        }
    }

    private static List<String> prefix(String tag, List<String> problems) {
        List<String> out = new ArrayList<>();
        for (String p : problems) out.add(tag + " : " + p);
        return out;
    }

    /**
     * FORMES IMPOSEES des labels speciaux dans le graphe FINAL. `validateStructure`
     * ne verifie que les generiques : ici on couvre les portes (DOOR_*) qui doivent
     * rester sur un axe DROIT (une porte sur un virage = bug de placement).
     */
    private static void checkSpecialShapes(List<String> problems, Map<Point, RoomType> labels,
                                           Map<Point, Set<Point>> adj, String scope, String tag) {
        if (labels == null) return;
        for (var e : labels.entrySet()) {
            RoomType t = e.getValue();
            if (t == null) continue;
            DungeonGenerator.Shape expected = switch (t) {
                case DOOR_1, DOOR_2, DOOR_3, DOOR_DONJON, INTENDANT_1, GOBLIN_THRONE_1,
                     GOBLIN_DOOR, TAVERN_1, CAMP_1, PRISON_C1,
                     CHAPEL_1, CHAPEL_2, CRYPT_1 -> DungeonGenerator.Shape.STRAIGHT;
                case INTENDANT_2, CAMP_CENTRAL_4, TAVERN_2, TAVERN_3, TAVERN_4,
                     CAMP_2, PRISON_C2, PRISON_C3 -> DungeonGenerator.Shape.TURN;
                case INTENDANT_3, CAMP_CENTRAL_1, GOBLIN_THRONE_2, ORC,
                     CAMP_4, PRISON_C4, CRYPT_2 -> DungeonGenerator.Shape.DEAD_END;
                case CAMP_CENTRAL_2, CAMP_CENTRAL_3, CAMP_3 -> DungeonGenerator.Shape.CROSS_3;
                default -> null;
            };
            if (expected == null) continue;
            DungeonGenerator.Shape actual = DungeonGenerator.shapeOf(adj.getOrDefault(e.getKey(), Set.of()));
            if (actual != expected) {
                problems.add(tag + " : " + scope + " " + t.id + " @ " + e.getKey().key()
                        + " doit etre " + expected + " mais est " + actual);
            }
        }
    }

    /**
     * INTEGRITE STRUCTURELLE du graphe. Detecte le type d'erreur qui n'etait pas
     * couvert avant (mauvais placement de hub) :
     *  - arete NON ORTHOGONALE : distance de Manhattan 3D != 1 (donc diagonale, ou saut de couche) ;
     *  - arete NON SYMETRIQUE, arete NULLE ;
     *  - noeud HORS BORNES ;
     *  - label SANS NOEUD dans l'adjacence.
     */
    private static void checkGraphIntegrity(List<String> problems, Map<Point, RoomType> labels,
                                            Map<Point, Set<Point>> adj, String scope, String tag) {
        if (adj == null) return;
        for (var e : adj.entrySet()) {
            Point a = e.getKey();
            if (a.isOutOfBounds()) problems.add(tag + " : " + scope + " noeud HORS BORNES " + a.key());
            for (Point b : e.getValue()) {
                if (b == null) { problems.add(tag + " : " + scope + " arete NULLE depuis " + a.key()); continue; }
                if (!adj.getOrDefault(b, Collections.emptySet()).contains(a)) {
                    problems.add(tag + " : " + scope + " arete NON SYMETRIQUE " + a.key() + " -> " + b.key());
                }
                int dist = Math.abs(a.x() - b.x()) + Math.abs(a.y() - b.y()) + Math.abs(a.level() - b.level());
                if (dist != 1) {
                    problems.add(tag + " : " + scope + " arete NON ORTHOGONALE " + a.key()
                            + " -> " + b.key() + " (dist=" + dist + ")");
                }
            }
        }
        if (labels != null) {
            for (var e : labels.entrySet()) {
                if (!adj.containsKey(e.getKey())) {
                    problems.add(tag + " : " + scope + " label "
                            + (e.getValue() != null ? e.getValue().id : "?") + " SANS NOEUD @ " + e.getKey().key());
                }
            }
        }
    }

    /**
     * BFS depuis un nœud quelconque : tout nœud ÉTIQUETÉ doit être atteignable.
     * Sur l'étage 1, la Centrale est une salle physique 2×2 dont les 4 cellules
     * hub ne sont pas forcément maillées dans p4Adj (chaque sortie s'accroche à
     * une cellule différente). On les traite comme un seul super-nœud pour le BFS,
     * sinon le graphe paraît à tort en plusieurs composantes.
     */
    private static void checkConnectivity(List<String> problems, Map<Point, RoomType> labels,
                                          Map<Point, Set<Point>> adj, String scope, String tag) {
        if (labels == null || labels.isEmpty() || adj == null) return;

        Set<Point> hub = new HashSet<>();
        if ("ETAGE 1".equals(scope)) {
            for (var e : labels.entrySet()) {
                if (e.getValue() == RoomType.CENTRALE) {
                    int hx = e.getKey().x(), hz = e.getKey().y(), lvl = e.getKey().level();
                    for (int dx = 0; dx <= 1; dx++)
                        for (int dz = 0; dz <= 1; dz++)
                            hub.add(new Point(hx + dx, hz + dz, lvl));
                    break;
                }
            }
        }

        Point start = labels.keySet().iterator().next();
        Set<Point> visited = new HashSet<>();
        Deque<Point> stack = new ArrayDeque<>();
        stack.push(start);
        visited.add(start);
        while (!stack.isEmpty()) {
            Point p = stack.pop();
            // Voisins graphiques +, si on est dans le hub 2×2, toutes les cellules hub
            List<Point> expand = new ArrayList<>(adj.getOrDefault(p, Collections.emptySet()));
            if (hub.contains(p)) expand.addAll(hub);
            for (Point nb : expand) {
                if (visited.add(nb)) stack.push(nb);
            }
        }
        List<String> unreachable = new ArrayList<>();
        for (Point p : labels.keySet()) {
            if (!visited.contains(p)) unreachable.add("(" + p.key() + ")=" + labels.get(p));
        }
        if (!unreachable.isEmpty()) {
            problems.add(tag + " : " + scope + " INCONNEXE, " + unreachable.size()
                    + " noeud(s) inatteignable(s) : ["
                    + String.join(", ", unreachable.subList(0, Math.min(4, unreachable.size())))
                    + (unreachable.size() > 4 ? ", ..." : "") + "]");
        }
    }

    /** Invariants gameplay qui DOIVENT tenir quel que soit le layout généré. */
    private static void checkGuarantees(List<String> problems, DungeonResult dr,
                                        Map<Point, RoomType> base0, Map<Point, RoomType> base1, String tag) {
        // ================= ETAGE 0 : P1 + P2 + P3 =================
        Set<RoomType> l0 = new HashSet<>(base0.values());
        Set<RoomType> l1 = new HashSet<>(base1.values());

        expectExactly(problems, tag, "ETAGE 0", base0, RoomType.START, 1);
        expectExactly(problems, tag, "ETAGE 0", base0, RoomType.PRISON, 1);
        expectExactly(problems, tag, "ETAGE 0", base0, RoomType.DOOR_1, 1);
        expectExactly(problems, tag, "ETAGE 0", base0, RoomType.DOOR_2, 1);
        expectExactly(problems, tag, "ETAGE 0", base0, RoomType.OGRE, 1);
        expectExactly(problems, tag, "ETAGE 0", base0, RoomType.FOUNTAIN, 1);
        expectExactly(problems, tag, "ETAGE 0", base0, RoomType.GARDE_MANGER, 1);
        expectAtLeast(problems, tag, "ETAGE 0", base0, RoomType.LOOT_1, 1);
        expectExactly(problems, tag, "ETAGE 0", base0, RoomType.MONSTER_5, 2);
        for (RoomType t : List.of(RoomType.MONSTER_1, RoomType.MONSTER_2, RoomType.MONSTER_3, RoomType.MONSTER_4)) {
            expectAtLeast(problems, tag, "ETAGE 0", base0, t, 1);
        }
        int djMonsters = 0;
        for (RoomType v : base0.values()) if (v != null && v.isMonster() && v.theme == null && (v == RoomType.MONSTER_DJ_1
                || v == RoomType.MONSTER_DJ_2 || v == RoomType.MONSTER_DJ_3
                || v == RoomType.MONSTER_DJ_4 || v == RoomType.MONSTER_DJ_5)) djMonsters++;
        if (djMonsters < 5 || djMonsters > 6) {
            problems.add(tag + " : ETAGE 0 attend 5 a 6 monstres donjon MJ, trouve " + djMonsters);
        }
        for (RoomType t : List.of(RoomType.TAVERN_1, RoomType.TAVERN_2, RoomType.TAVERN_3, RoomType.TAVERN_4,
                RoomType.CAMP_1, RoomType.CAMP_2, RoomType.CAMP_3, RoomType.CAMP_4,
                RoomType.CAMP_CENTRAL_1, RoomType.CAMP_CENTRAL_2, RoomType.CAMP_CENTRAL_3, RoomType.CAMP_CENTRAL_4,
                RoomType.INTENDANT_1, RoomType.INTENDANT_2, RoomType.INTENDANT_3,
                RoomType.PRISON_C1, RoomType.PRISON_C2, RoomType.PRISON_C3, RoomType.PRISON_C4,
                RoomType.BIB_1, RoomType.BIB_2, RoomType.SHOP, RoomType.CENTRALE,
                RoomType.LOOT_DJ_1, RoomType.LOOT_DJ_2, RoomType.LOOT_DJ_3, RoomType.WELL_DJ,
                RoomType.GARDEN, RoomType.STATUE, RoomType.BLACK_MARKET,
                RoomType.ORC, RoomType.DOOR_DONJON)) {
            expectExactly(problems, tag, "ETAGE 0", base0, t, 1);
        }
        for (RoomType forbidden : List.of(RoomType.TEMPLE, RoomType.TREE,
                RoomType.CHAPEL_1, RoomType.CHAPEL_2, RoomType.CRYPT_1, RoomType.CRYPT_2,
                RoomType.GOBLIN_DOOR, RoomType.FIN_1, RoomType.FIN_2)) {
            expectExactly(problems, tag, "ETAGE 0", base0, forbidden, 0);
        }
        for (var e : base0.entrySet()) {
            RoomType t = e.getValue();
            if (t == null) continue;
            if (t.isGeneric() && t.theme == DungeonGenerator.Theme.GOBLIN) {
                problems.add(tag + " : ETAGE 0 contient un generique gobelin " + t.id + " @ " + e.getKey().key());
                break;
            }
            if (t.isGoblinHouse() || t == RoomType.GOBLIN_WELL || t == RoomType.GOBLIN_MARCH
                    || t == RoomType.GOBLIN_TREASURE || t == RoomType.GOBLIN_ARMORY
                    || t == RoomType.GOBLIN_DOOR || t == RoomType.GOBLIN_THRONE_1 || t == RoomType.GOBLIN_THRONE_2) {
                problems.add(tag + " : ETAGE 0 contient une salle gobeline " + t.id + " @ " + e.getKey().key());
                break;
            }
        }

        // ================= ETAGE 1 : P4 (hors composante secrete P5) =================
        if (base1.isEmpty()) {
            problems.add(tag + " : ETAGE 1 vide / P4 absente");
            return;
        }
        expectExactly(problems, tag, "ETAGE 1", base1, RoomType.CENTRALE, 1);
        expectExactly(problems, tag, "ETAGE 1", base1, RoomType.GOBLIN_DOOR, 1);
        expectExactly(problems, tag, "ETAGE 1", base1, RoomType.TREE, 1);
        expectExactly(problems, tag, "ETAGE 1", base1, RoomType.TEMPLE, 1);
        expectExactly(problems, tag, "ETAGE 1", base1, RoomType.DOOR_DONJON, 1);
        expectExactly(problems, tag, "ETAGE 1", base1, RoomType.BLACK_MARKET, 0);
        expectExactly(problems, tag, "ETAGE 1", base1, RoomType.WELL, 1);
        expectExactly(problems, tag, "ETAGE 1", base1, RoomType.LOOT_1, 1);
        expectExactly(problems, tag, "ETAGE 1", base1, RoomType.CHAPEL_1, 1);
        expectExactly(problems, tag, "ETAGE 1", base1, RoomType.CHAPEL_2, 1);
        expectExactly(problems, tag, "ETAGE 1", base1, RoomType.CRYPT_1, 1);
        expectExactly(problems, tag, "ETAGE 1", base1, RoomType.CRYPT_2, 1);
        expectExactly(problems, tag, "ETAGE 1", base1, RoomType.GOBLIN_WELL, 1);
        expectExactly(problems, tag, "ETAGE 1", base1, RoomType.GOBLIN_MARCH, 1);
        expectExactly(problems, tag, "ETAGE 1", base1, RoomType.GOBLIN_TREASURE, 1);
        expectExactly(problems, tag, "ETAGE 1", base1, RoomType.GOBLIN_ARMORY, 1);
        expectExactly(problems, tag, "ETAGE 1", base1, RoomType.GOBLIN_THRONE_1, 1);
        expectExactly(problems, tag, "ETAGE 1", base1, RoomType.GOBLIN_THRONE_2, 1);
        int goblinHouses = 0;
        for (RoomType v : base1.values()) if (v != null && v.isGoblinHouse()) goblinHouses++;
        if (goblinHouses < 3) {
            problems.add(tag + " : ETAGE 1 attend au moins 3 maisons gobelines, trouve " + goblinHouses);
        }
        for (RoomType t : List.of(RoomType.MONSTER_1, RoomType.MONSTER_2, RoomType.MONSTER_3,
                RoomType.MONSTER_4, RoomType.MONSTER_5)) {
            expectAtLeast(problems, tag, "ETAGE 1", base1, t, 1);
        }
        int p4Monsters = 0;
        for (RoomType v : base1.values()) if (v != null && v.isMonster()) p4Monsters++;
        if (p4Monsters < 5) {
            problems.add(tag + " : ETAGE 1 attend au moins 5 salles monstre caverne, trouve " + p4Monsters);
        }
        // Aucun theme donjon (P3) ni salle P1/P2 sur l'etage P4.
        for (var e : base1.entrySet()) {
            RoomType v = e.getValue();
            if (v == null) continue;
            if (v.isGeneric() && v.theme == DungeonGenerator.Theme.DJ) {
                problems.add(tag + " : ETAGE 1 contient un generique donjon " + v.id + " @ " + e.getKey().key());
                break;
            }
        }
        for (RoomType forbidden : List.of(RoomType.DOOR_1, RoomType.DOOR_2, RoomType.START, RoomType.PRISON,
                RoomType.TAVERN_1, RoomType.TAVERN_2, RoomType.TAVERN_3, RoomType.TAVERN_4,
                RoomType.CAMP_1, RoomType.CAMP_2, RoomType.CAMP_3, RoomType.CAMP_4,
                RoomType.CAMP_CENTRAL_1, RoomType.CAMP_CENTRAL_2, RoomType.CAMP_CENTRAL_3, RoomType.CAMP_CENTRAL_4,
                RoomType.INTENDANT_1, RoomType.INTENDANT_2, RoomType.INTENDANT_3,
                RoomType.PRISON_C1, RoomType.PRISON_C2, RoomType.PRISON_C3, RoomType.PRISON_C4,
                RoomType.BIB_1, RoomType.BIB_2, RoomType.SHOP, RoomType.ORC,
                RoomType.LOOT_DJ_1, RoomType.LOOT_DJ_2, RoomType.LOOT_DJ_3, RoomType.WELL_DJ,
                RoomType.MONSTER_DJ_1, RoomType.MONSTER_DJ_2, RoomType.MONSTER_DJ_3,
                RoomType.MONSTER_DJ_4, RoomType.MONSTER_DJ_5,
                RoomType.GARDEN, RoomType.STATUE, RoomType.BLACK_MARKET, RoomType.OGRE, RoomType.FOUNTAIN,
                RoomType.GARDE_MANGER, RoomType.FIN_1, RoomType.FIN_2)) {
            expectExactly(problems, tag, "ETAGE 1", base1, forbidden, 0);
        }
    }

    private static int countType(Map<Point, RoomType> labels, RoomType t) {
        int n = 0;
        for (RoomType v : labels.values()) if (v == t) n++;
        return n;
    }

    private static void expectExactly(List<String> problems, String tag, String scope,
                                      Map<Point, RoomType> labels, RoomType t, int expected) {
        int n = countType(labels, t);
        if (n != expected) {
            problems.add(tag + " : " + scope + " attend " + expected + "x " + t.id + " mais en a " + n);
        }
    }

    private static void expectAtLeast(List<String> problems, String tag, String scope,
                                      Map<Point, RoomType> labels, RoomType t, int expected) {
        int n = countType(labels, t);
        if (n < expected) {
            problems.add(tag + " : " + scope + " attend au moins " + expected + "x " + t.id + " mais en a " + n);
        }
    }

    // ===================== Déterminisme + auto-test (anti-régression du harnais) =====================

    private static String canonicalDungeon(DungeonResult dr) {
        StringBuilder sb = new StringBuilder();
        sb.append("start=").append(dr.startPoint).append(";key=").append(dr.startKey)
                .append(";seed=").append(dr.seed).append('\n');
        appendLabelMap(sb, "labels", dr.labels);
        appendLabelMap(sb, "top", dr.topLabels);
        appendLabelMap(sb, "unifiedLabels", dr.unifiedLabels);
        appendAdjMap(sb, "adj", dr.adj);
        appendAdjMap(sb, "p4Adj", dr.p4Adj);
        appendAdjMap(sb, "unifiedAdj", dr.unifiedAdj);
        List<Point> rotKeys = new ArrayList<>(dr.roomRotations.keySet());
        rotKeys.sort(SeedHarness::comparePoint);
        sb.append("rot:");
        for (Point p : rotKeys) sb.append(p.key()).append('=').append(dr.roomRotations.get(p)).append(',');
        sb.append('\n');
        List<Point> res = new ArrayList<>(dr.reservedCells);
        res.sort(SeedHarness::comparePoint);
        sb.append("reserved:");
        for (Point p : res) sb.append(p.key()).append(',');
        sb.append('\n');
        List<String> walls = new ArrayList<>();
        for (DungeonGenerator.FinWallEntry w : dr.finWalls) {
            walls.add(w.level + ":" + w.cellX + "," + w.cellZ + ":" + w.dir);
        }
        Collections.sort(walls);
        sb.append("walls=").append(walls).append('\n');
        return sb.toString();
    }

    private static int comparePoint(Point a, Point b) {
        int c = Integer.compare(a.x(), b.x());
        if (c != 0) return c;
        c = Integer.compare(a.y(), b.y());
        if (c != 0) return c;
        return Integer.compare(a.level(), b.level());
    }

    private static void appendLabelMap(StringBuilder sb, String name, Map<Point, RoomType> map) {
        if (map == null) { sb.append(name).append("=null\n"); return; }
        List<Point> keys = new ArrayList<>(map.keySet());
        keys.sort(SeedHarness::comparePoint);
        sb.append(name).append(':');
        for (Point p : keys) {
            RoomType t = map.get(p);
            sb.append(p.key()).append('=').append(t == null ? "null" : t.id).append(',');
        }
        sb.append('\n');
    }

    private static void appendAdjMap(StringBuilder sb, String name, Map<Point, Set<Point>> map) {
        if (map == null) { sb.append(name).append("=null\n"); return; }
        List<Point> keys = new ArrayList<>(map.keySet());
        keys.sort(SeedHarness::comparePoint);
        sb.append(name).append(':');
        for (Point p : keys) {
            List<Point> nbs = new ArrayList<>(map.getOrDefault(p, Set.of()));
            nbs.sort(SeedHarness::comparePoint);
            sb.append(p.key()).append("->[");
            for (Point nb : nbs) sb.append(nb.key()).append(',');
            sb.append("] ");
        }
        sb.append('\n');
    }

    private static DungeonResult copyDungeon(DungeonResult src) {
        DungeonResult d = new DungeonResult();
        d.adj = copyAdj(src.adj);
        d.labels = src.labels == null ? null : new HashMap<>(src.labels);
        d.topLabels = src.topLabels == null ? null : new HashMap<>(src.topLabels);
        d.p4Adj = copyAdj(src.p4Adj);
        d.unifiedAdj = copyAdj(src.unifiedAdj);
        d.unifiedLabels = src.unifiedLabels == null ? null : new HashMap<>(src.unifiedLabels);
        d.startPoint = src.startPoint;
        d.startKey = src.startKey;
        d.startX = src.startX; d.startY = src.startY;
        d.seed = src.seed;
        d.roomRotations = new HashMap<>(src.roomRotations);
        d.reservedCells = new HashSet<>(src.reservedCells);
        d.finWalls = new ArrayList<>(src.finWalls);
        return d;
    }

    private static Map<Point, Set<Point>> copyAdj(Map<Point, Set<Point>> src) {
        if (src == null) return null;
        Map<Point, Set<Point>> out = new HashMap<>();
        for (var e : src.entrySet()) out.put(e.getKey(), new HashSet<>(e.getValue()));
        return out;
    }

    private static void mutateSetLabel(DungeonResult dr, Point p, RoomType t) {
        if (dr.unifiedLabels != null) dr.unifiedLabels.put(p, t);
        if (dr.labels != null && dr.labels.containsKey(p)) dr.labels.put(p, t);
        if (dr.topLabels != null && dr.topLabels.containsKey(p)) dr.topLabels.put(p, t);
    }

    private static void mutateRemoveLabel(DungeonResult dr, Point p) {
        if (dr.unifiedLabels != null) dr.unifiedLabels.remove(p);
        if (dr.labels != null) dr.labels.remove(p);
        if (dr.topLabels != null) dr.topLabels.remove(p);
    }

    private static void mutateRemoveEdge(DungeonResult dr, Point a, Point b) {
        for (Map<Point, Set<Point>> m : List.of(dr.adj, dr.p4Adj, dr.unifiedAdj)) {
            if (m == null) continue;
            Set<Point> na = m.get(a), nb = m.get(b);
            if (na != null) na.remove(b);
            if (nb != null) nb.remove(a);
        }
    }

    private static Point findLabel(DungeonResult dr, RoomType type) {
        if (dr.unifiedLabels != null) {
            for (var e : dr.unifiedLabels.entrySet()) if (e.getValue() == type) return e.getKey();
        }
        return null;
    }

    /**
     * Auto-test : applique des mutations connues à un donjon valide et exige
     * que validateResult() echoue avec le message attendu. Si une mutation
     * passe inapercue, le harnais lui-meme est en defaut -> echec.
     */
    private static void runSelfTests(DungeonResult base, List<String> failures) {
        int total = 0, detected = 0;
        // 1) deconnecter un cul-de-sac (Prison P1)
        {
            total++;
            DungeonResult m = copyDungeon(base);
            Point prison = findLabel(m, RoomType.PRISON);
            Point nb = prison == null ? null : m.adj.getOrDefault(prison, Set.of()).stream().findFirst().orElse(null);
            if (prison != null && nb != null) {
                mutateRemoveEdge(m, prison, nb);
                if (expectDetected(m, base.seed, "deconnexion", "INCONNEXE", failures)) detected++;
            } else {
                failures.add("SELF-TEST deconnexion : prison introuvable");
            }
        }
        // 2) Temple absent
        {
            total++;
            DungeonResult m = copyDungeon(base);
            Point temple = findLabel(m, RoomType.TEMPLE);
            if (temple != null) {
                mutateRemoveLabel(m, temple);
                if (expectDetected(m, base.seed, "temple_absent", "Temple", failures)) detected++;
            } else {
                failures.add("SELF-TEST temple_absent : Temple introuvable");
            }
        }
        // 3) theme donjon injecte en P4 (hors composante secrete P5, qui a son propre controle)
        {
            total++;
            DungeonResult m = copyDungeon(base);
            Set<Point> p5Cells = p5HiddenCells(m);
            Point caveGeneric = null;
            if (m.unifiedLabels != null) {
                for (var e : m.unifiedLabels.entrySet()) {
                    if (e.getKey().level() == 1 && isCaveGeneric(e.getValue())
                            && !p5Cells.contains(e.getKey())) { caveGeneric = e.getKey(); break; }
                }
            }
            if (caveGeneric != null) {
                mutateSetLabel(m, caveGeneric, RoomType.CUL_DJ);
                if (expectDetected(m, base.seed, "p4_theme_dj", "generique donjon", failures)) detected++;
            } else {
                failures.add("SELF-TEST p4_theme_dj : couloir caverne P4 introuvable");
            }
        }
        // 4) deux monstres adjacents
        {
            total++;
            DungeonResult m = copyDungeon(base);
            Point monster = null, target = null;
            if (m.unifiedLabels != null) {
                outer:
                for (var e : m.unifiedLabels.entrySet()) {
                    if (e.getKey().level() != 0 || e.getValue() == null || !e.getValue().isMonster()) continue;
                    for (Point nb : m.adj.getOrDefault(e.getKey(), Set.of())) {
                        RoomType nt = m.unifiedLabels.get(nb);
                        if (nt != null && nt.isGeneric()) {
                            monster = e.getKey(); target = nb; break outer;
                        }
                    }
                }
            }
            if (monster != null && target != null) {
                // echange le label du monstre avec la cellule generique voisine d'un autre monstre
                RoomType mt = m.unifiedLabels.get(monster);
                RoomType tt = m.unifiedLabels.get(target);
                // place le monstre sur target (adjacent au monstre d'origine? on veut adjacent a un AUTRE monstre)
                // Ici target est voisin de monster lui-meme : apres echange, monster devient generique et
                // target devient monstre -> il faut un 2e monstre voisin de target. On cherche donc une
                // cellule generique voisine d'un monstre, et on y deplace un AUTRE monstre.
                Point otherMonster = null;
                for (var e : m.unifiedLabels.entrySet()) {
                    if (e.getKey().level() == 0 && e.getValue() != null && e.getValue().isMonster()
                            && !e.getKey().equals(monster)) { otherMonster = e.getKey(); break; }
                }
                if (otherMonster != null) {
                    // target est voisin de monster : on y deplace otherMonster, monster garde son label
                    // -> two monsters adjacent (otherMonster at target next to monster)
                    mutateSetLabel(m, target, m.unifiedLabels.get(otherMonster));
                    mutateSetLabel(m, otherMonster, tt);
                    if (expectDetected(m, base.seed, "monstres_adjacents", "monstres trop proches", failures)) detected++;
                } else {
                    failures.add("SELF-TEST monstres_adjacents : second monstre introuvable");
                }
            } else {
                failures.add("SELF-TEST monstres_adjacents : monstre/cellule generique introuvable");
            }
        }
        // 5) mur secret P5 absent
        {
            total++;
            DungeonResult m = copyDungeon(base);
            m.finWalls.clear();
            if (expectDetected(m, base.seed, "p5_mur_absent", "P5 absente", failures)) detected++;
        }
        // 6) Camp central casse (CC1/CC4 echanges)
        {
            total++;
            DungeonResult m = copyDungeon(base);
            Point cc1 = findLabel(m, RoomType.CAMP_CENTRAL_1);
            Point cc4 = findLabel(m, RoomType.CAMP_CENTRAL_4);
            if (cc1 != null && cc4 != null) {
                mutateSetLabel(m, cc1, RoomType.CAMP_CENTRAL_4);
                mutateSetLabel(m, cc4, RoomType.CAMP_CENTRAL_1);
                if (expectDetected(m, base.seed, "camp_central_casse", "CAMP_CENTRAL", failures)) detected++;
            } else {
                failures.add("SELF-TEST camp_central_casse : Camp central introuvable");
            }
        }
        // 7) chevauchement d'empreintes Temple/Arbre
        {
            total++;
            DungeonResult m = copyDungeon(base);
            Point tree = findLabel(m, RoomType.TREE);
            Point temple = findLabel(m, RoomType.TEMPLE);
            if (tree != null && temple != null) {
                int rotTemple = m.roomRotations.getOrDefault(temple, 0);
                List<Point> fpTemple = DungeonRoomPlacement.footprint(temple, RoomType.TEMPLE.size, rotTemple);
                Point freeInTemple = null;
                for (Point c : fpTemple) {
                    if (!c.equals(temple) && c.level() == 1) { freeInTemple = c; break; }
                }
                if (freeInTemple != null) {
                    Integer treeRot = m.roomRotations.remove(tree);
                    mutateRemoveLabel(m, tree);
                    mutateSetLabel(m, freeInTemple, RoomType.TREE);
                    if (treeRot != null) m.roomRotations.put(freeInTemple, treeRot);
                    if (expectDetected(m, base.seed, "chevauchement_empreintes", "chevauchent", failures)) detected++;
                } else {
                    failures.add("SELF-TEST chevauchement_empreintes : cellule libre du Temple introuvable");
                }
            } else {
                failures.add("SELF-TEST chevauchement_empreintes : Temple/Arbre introuvable");
            }
        }
        // 8) PorteDonjon de l'Orc remplacee par une porte caverne P1 (DOOR_1)
        {
            total++;
            DungeonResult m = copyDungeon(base);
            Point orcDoor = null;
            if (m.unifiedLabels != null) {
                for (var e : m.unifiedLabels.entrySet()) {
                    if (e.getKey().level() == 0 && e.getValue() == RoomType.DOOR_DONJON) { orcDoor = e.getKey(); break; }
                }
            }
            if (orcDoor != null) {
                mutateSetLabel(m, orcDoor, RoomType.DOOR_1);
                if (expectDetected(m, base.seed, "porte_orc_invalide", "PorteDonjon", failures)) detected++;
            } else {
                failures.add("SELF-TEST porte_orc_invalide : PorteDonjon Orc introuvable");
            }
        }
        // 9) Fin2 manquante dans P5
        {
            total++;
            DungeonResult m = copyDungeon(base);
            Point fin2 = findLabel(m, RoomType.FIN_2);
            if (fin2 != null) {
                mutateRemoveLabel(m, fin2);
                if (expectDetected(m, base.seed, "p5_fin2_absente", "Fin1/Fin2", failures)) detected++;
            } else {
                failures.add("SELF-TEST p5_fin2_absente : Fin2 introuvable");
            }
        }
        // 10) Bibliotheque inversee (Bib1/Bib2 echanges) -> Bib1 doit rester cote donjon
        {
            total++;
            DungeonResult m = copyDungeon(base);
            Point bib1 = findLabel(m, RoomType.BIB_1);
            Point bib2 = findLabel(m, RoomType.BIB_2);
            if (bib1 != null && bib2 != null) {
                mutateSetLabel(m, bib1, RoomType.BIB_2);
                mutateSetLabel(m, bib2, RoomType.BIB_1);
                if (expectDetected(m, base.seed, "bib_inversee", "Bib1", failures)) detected++;
            } else {
                failures.add("SELF-TEST bib_inversee : Bib1/Bib2 introuvable");
            }
        }
        // 11) Rotation manquante pour une grande salle
        {
            total++;
            DungeonResult m = copyDungeon(base);
            Point temple = findLabel(m, RoomType.TEMPLE);
            if (temple != null) {
                m.roomRotations.remove(temple);
                if (expectDetected(m, base.seed, "rotation_manquante", "rotation manquante", failures)) detected++;
            } else {
                failures.add("SELF-TEST rotation_manquante : Temple introuvable");
            }
        }
        System.out.println("[Self-test] " + detected + "/" + total + " mutations detectees");
    }


    /** Cellules de la composante secrete P5 (chemin + Fin), pour cibler les mutations hors P5. */
    private static Set<Point> p5HiddenCells(DungeonResult dr) {
        Set<Point> cells = new HashSet<>();
        if (dr.finWalls == null || dr.finWalls.isEmpty() || dr.unifiedAdj == null) return cells;
        var w = dr.finWalls.get(0);
        if (w.dir < 0 || w.dir > 3) return cells;
        Point wall = new Point(w.cellX, w.cellZ, w.level);
        Point s1 = wall.move(DungeonGenerator.DIR_OFFSET[w.dir]);
        Deque<Point> q = new ArrayDeque<>();
        cells.add(s1); q.add(s1);
        while (!q.isEmpty()) {
            Point cur = q.poll();
            for (Point nb : dr.unifiedAdj.getOrDefault(cur, Set.of())) {
                if (cur.equals(s1) && nb.equals(wall)) continue;
                if (nb.equals(wall)) continue;
                if (nb.level() != wall.level()) continue;
                if (cells.add(nb)) q.add(nb);
            }
        }
        return cells;
    }

    private static boolean expectDetected(DungeonResult mutated, long seed, String name,
                                          String expectedToken, List<String> failures) {
        List<String> probs;
        try {
            probs = validateResult(mutated, seed, "self-test[" + name + "]");
        } catch (RuntimeException ex) {
            failures.add("SELF-TEST " + name + " : exception du validateur (" + ex + ")");
            return false;
        }
        boolean ok = probs.stream().anyMatch(p -> p.contains(expectedToken));
        if (!ok) {
            failures.add("SELF-TEST " + name + " : mutation NON detectee (attendu '" + expectedToken
                    + "', problemes=" + probs.size() + " : "
                    + probs.subList(0, Math.min(3, probs.size()))
                    + ")");
        }
        return ok;
    }
}
