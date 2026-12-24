# DonjonCraft

Mod d'aventure pour Minecraft **Fabric 1.21.4** : génération procédurale de donjons en 4 phases, PNJ, économie en deniers, équipement custom et combats de boss.

## Prérequis et lancement

- **JDK 21**
- Le wrapper Gradle est inclus.

```bash
./gradlew runClient      # lance le client de dev (Windows : gradlew.bat runClient)
./gradlew build          # compile le jar dans build/libs
```

Scripts pratiques à la racine de `dungeonmod/` :

| Script | Rôle |
|---|---|
| `run_client.py` | Lance le client avec le pseudo dev `DevDungeon` ; se connecte automatiquement au serveur local s'il écoute déjà (sinon lancement normal) |
| `clean_build.py` | Lance un `clean build` complet |
| `ouvrir_donjon.py [seed]` | Génère `dungeon_viz.html` et valide la structure |
| `voir_structures.py` | Génère `structures_viz.html` : visualiseur interactif des structures NBT avec vraies textures Minecraft, recherche, calques, rotation et mode spectateur 3D (ZQSD/WASD + souris) |
| `run_server.py` | Lance le serveur dédié de test (`online-mode=false`, auto-acceptation EULA, auto-op de `DevDungeon` niveau 4) |
| `test_algo.py [n]` | Harnais de régression de la génération (100 % attendu) |
| `./gradlew test --offline` | Tests unitaires JUnit rapides (logique des boss, items/composants, trocs, intégrité des ressources JSON) |
| `check_nbt.py` | Vérifie les ports violet/blanc de quelques structures |
| `generer_assets_carte.py` | Génère l'icône pixel-art de l'item Carte du donjon (l'interface de la carte en jeu est dessinée en Java) |
| `generer_maquette_carte.py` | Génère `carte_donjon.html`, maquette autonome de la carte (même rendu que le jeu, icônes vanilla extraites du jar client) |
| `generer_sons_ambiance.py` | Génère les bruitages d'ambiance OGG (souffles, pas, cailloux, échos) |

Depuis le terminal intégré de VSCodium, chaque script se relance dans sa propre fenêtre de terminal système (serveur et client ne partagent plus le même processus terminal).

## Commandes de test

Toutes les commandes sont réservées aux opérateurs (niveau 2).

| Commande | Effet |
|---|---|
| `/donjon` ou `/donjon aide` | Affiche l'aide |
| `/donjon generer [salles]` | Génère un donjon (1–40 salles, 40 par défaut), téléporte au départ et remet la vie à 10 |
| `/donjon seed <graine>` | Génère autour du joueur avec une graine précise |
| `/donjon regenerer` | Régénère le donjon courant au même endroit |
| `/donjon aller <salle> [n°]` | Téléporte vers une salle du donjon courant (autocomplétion + choix de l'instance) |
| `/donjon item <id>` | Donne un item custom |
| `/donjon stats` | Affiche dégâts, vitesse, portée et knockback de l'item tenu |
| `/donjon etat` | Affiche vie, nourriture, boost de bière et dernière graine |
| `/donjon vie <points>` | Règle les points de vie (max 10) |
| `/donjon hub` | Place la salle Centrale de test |
| `/donjon lobby` | Téléporte au lobby (spawn de l'overworld) et nettoie l'ancre |

### Tests automatiques

- `./gradlew test --offline` lance les tests JUnit (`fabric-loader-junit`, quelques secondes) : `BossLogicTest` (salles des boss, mapping des attaques, ralentissement ×1,25 du Cyclope), `ItemLogicTest` (tous les items custom dont la Couronne gobeline, matching par composant/ancien nom, transformation des baguettes, offres de troc), `ResourceIntegrityTest` (JSON valides, modèles/textures/sons référencés présents), `StructureNbtTest` (marqueurs PNJ uniques des tavernes), `GoblinAssetsTest` (cohérence modèles/animations/textures des gobelins, timings d'impact et classement P1/P2 des salles M5) et `ChestAssetsTest` (modèles GeckoLib, animations open/close, atlas 128 px, modèles Java et absence de faces coplanaires z-fighting des 4 coffres de récompense) et `SkeletonAssetsTest` (6 modèles/animations/textures 256 px + glowmasks des squelettes, absence de faces coplanaires, portraits HUD, règles de combat).
- `./gradlew runServer --offline` démarre un vrai serveur dédié headless (arrêt propre avec `stop` sur l'entrée standard) ; `./gradlew build --offline` compile le jar et relance les tests.
- `java -cp build/classes/java/main:src/main/resources com.dungeonmod.worldgen.SeedHarness -n 100` valide 100 générations « joueur » (topologie, P5, Temple, etc.).

## Génération des donjons

- `com.dungeonmod.worldgen` contient la logique pure de génération : 4 phases enchaînées (grotte, donjon, grande zone, étage P4), sans cycles.
- **P1** : la **salle Orc** est accrochée dans l'arbre de la grotte P1, derrière une porte caverne (`PorteDonjon` utilise désormais le plan `couloir_porte_grotte_1.nbt`, pas `porte_donjon.nbt`).
- **P2 → P3** : la caverne se termine sur la **Porte 2**, puis le **Campement** (`Ca1..Ca4`) reste en P2 et sert de passage vers P3 en biome caverne (`P12`). Le Campement n'est plus relié au Camp central.
- **P3 / biome donjon** (agrandi) : le **Camp central** (`CC1..CC4`, carré 2×2 à centre vide) y est placé comme carrefour au milieu de l'arbre P3 ; ses deux sorties engendrent deux nouvelles branches donjon qui continuent P3 (couloirs, salles, monstres, loots et culs-de-sac normaux). La branche **Intendant 1 → 2 → 3** y est également placée librement sur un cul-de-sac, comme le **bloc Prison centrale** (`PrisonC1..C4`). On y trouve aussi la Bibliothèque/Bib2, le Hub/Centrale, le **Marchand Noir**, les salles `MJ`, les 3 loots donjon et le Puits donjon ; le chemin Bibliothèque → Hub reste un chemin caverne (`C1/C2/C3`, utilisable par P5). Le Trône gobelin est toujours précédé d'un couloir ou d'une intersection gobeline générique (`CG1`/`GI2`/`GI3`).
- **P4 / biome grotte** : l'étage utilise désormais les salles et couloirs de caverne (`C1/C2/C3/I2/I3/I4/CUL`, monstres `M1..M5`, **`Loot1` / `salle_loot_1.nbt`** — seule salle loot caverne existante dans les NBT, `puit`), plus le **Temple** 2×2×2 (variante fermée par défaut derrière une porte caverne + couloir caverne qui tourne, variante ouverte en cache pour la quête), la **salle Arbre** 2×2×2, la Chapelle/Crypte et le village gobelin avec son **Trône gobelin 1 → 2** correctement orienté (marqueur violet de `TroneG1` respecté aussi en P4).
- **P5 / passage secret vers la Salle Fin** : peut s'accrocher sur un couloir caverne (`C1/C2/C3`), un virage (`I2`) ou une intersection à 3 branches (`I3`), sur les deux étages (P1/P2, chemin Bibliothèque → Hub, chemin Chapelle/Crypte, etc.), mais jamais sur le couloir d'approche du Temple (qui doit rester un virage caverne de degré 2 entre la PorteDonjon et le Temple). Côté graphe, la salle support devient `I3` (depuis `C`/`I2`) ou `I4` (depuis `I3`) ; côté monde, elle est d'abord posée dans sa **variante fermée** d'origine (aucun mur à percer), puis une quête/événement la transforme en **intersection ouverte** (`DungeonPlacer.openFinSecret`, état persisté). Derrière se trouve seulement un **petit chemin** de caverne (2 cellules) qui mène directement à **Fin1 puis Fin2** (deux moitiés 2×1×4 posées bout à bout, marqueurs bleus/violets sur les faces de jonction), avec gobelins et coffre de récompense.
- Les grandes salles multi-cellules (Centrale, Temple, Arbre, Fin1/Fin2) partagent le même placement générique (`DungeonRoomPlacement`) : empreinte tournée, réservation de volume et rotation explicite.
- `StructureLibrary` charge aussi les **entités** des plans NBT (ex. les mannequins/armor stands de la salle de l'Intendant) et les respawn à la pose, avec position et orientation tournées.
- La **Centrale** est une grande salle multi-cellules comme le Temple et l'Arbre : sa rotation passe par la même table explicite `roomRotations` que les autres grandes salles (orientation 0 = entrée P3 au nord-est et sorties P4 alignées), ce qui évite la règle des ports violets prévue pour les salles 1×1. La commande de test `/donjon hub` oriente elle aussi la Centrale selon la direction d'entrée demandée et pose le couloir dans l'axe correspondant.
- `DungeonPlacer` orchestre la génération ; il s'appuie sur `DungeonLayoutMapper` (graphe → salles), `StructureLibrary` (plans `.nbt` de `src/main/resources/test_structures/`), `DungeonSpawns` (entités) et `DungeonPersistence` (sauvegarde disque). Les phases sont séparées dans `CavePhase`, `DungeonPhase`, `GreatZonePhase` et `UpperFloorPhase`.
- Le donjon vit dans une **dimension persistante Fantasy** (`dungeonmod:dungeon`, générateur void) : elle survit aux redémarrages du serveur et est supprimée lors d'une mort réelle dans le donjon ou d'une nouvelle génération (`/donjon generer`, `seed`, `regenerer`). Dans ce dernier cas, les joueurs encore dans l'ancien donjon sont renvoyés au lobby avant suppression. **En multi, la run continue tant qu'un coéquipier est encore vivant** (un joueur mort respawn dans le donjon ; un TODO dans le code prévoit la réanimation par un coéquipier). **Quand tout le monde est mort — ce qui équivaut à une mort en solo — le joueur ressuscite directement au lobby** (redirection du point de spawn avant le calcul de `PlayerManager.respawnPlayer`, pour ne plus tenter de respawn dans la dimension en cours de suppression), **l'ancienne instance est supprimée, un nouveau donjon (nouvelle graine) est généré et les joueurs restent au lobby** (sans être téléportés dans le nouveau donjon).
- `DungeonVisualizer` produit la visualisation HTML interactive (`dungeon_viz.html`, régénérée à chaque génération) : calque par étage, zoom/déplacement, recherche et légende cliquable ; il lit les dimensions et rotations directement depuis `RoomType.size` et `roomRotations` (les grandes salles comme le Temple 2×2 ou Fin1/Fin2 sont dessinées à la taille réelle de leur empreinte, sans cas particulier codé en dur).
- En cas de layout invalide, l'algorithme réessaie avant de livrer un résultat ; `test_algo.py` (harnais `SeedHarness`) vérifie réellement : couverture label de tous les nœuds, rotations et empreintes multi-cellules sans chevauchement, connexité par étage et graphe 3D, topologie des composites (Taverne, Campement, Camp central et ses 2 branches P3, Intendant, Prison centrale, Bib1/Bib2 → Hub, Orc derrière porte caverne, Chapelle/Crypte, village gobelin/Trône, Temple derrière porte caverne + virage, Arbre), P5 (passage transformable sur `C1/C2/C3/I2/I3`, composante cachée étanche = petit chemin + `Fin1 → Fin2`), Trône précédé d'un couloir/intersection gobelin, Marchand Noir en P3, comptes exacts par zone/thème, espacements, déterminisme d'une seed, seeds dorées non ignorables et auto-test du harnais (11 mutations doivent être détectées).

## Gameplay

- **PV max : 10** (5 cœurs), aucune régénération naturelle. Dans le donjon, la **faim est désactivée** (faim/saturation maintenues au max, barre de nourriture masquée) : seuls les cœurs comptent.
- **Armure custom** : dégâts × (1 − armure / 100), 1 point d'armure = 1 % de réduction.
- **Items** : items vanilla configurés par composants, définis dans `item/` (`CustomItem`, `ItemRegistrar`, modules par thème) et identifiés par le composant `dungeonmod:custom_item_id` (fallback par nom pour les anciennes sauvegardes) ; le sac et le bout de tissu sont de vrais items enregistrés. Les définitions de modèles/équipement sont dans `assets/dungeonmod/`.
- **PNJ** : Mira (taverne), Gaspard (troc de bières contre des conseils), Elias (fiole), Cyclope après sa mort. Mira, Gaspard et Elias sont placés sur des **marqueurs en terracotta vitrifiée** des plans de taverne (blanche en T3 pour Mira, gris clair en T1 pour Gaspard, grise en T2 pour Elias) : **un seul exemplaire de chacun par donjon**.
- **Gobelins** (quatre créatures, même DA Blockbench sombre que les boss) :
  - **Gobelin** (1,5 bloc) : petit gobelin vert mousse, grandes oreilles pointues, nez crochu, pagne de cuir et dague rouillée ; combat **au corps à corps** (modèle `geo/goblin.geo.json`, animations `idle`/`walk`/`attack`). Il remplace le zombie à skin gobelin dans les salles M1/M2/M3/M4, le village, Fin et les œufs ; le butin, le compteur de kills et le respawn d'ancre restent identiques. Son attaque est télégraphiée : l'animation et le geste démarrent, puis les dégâts ne tombent qu'à l'impact (~6 ticks / 0,3 s), jamais au début du windup. Dans leur salle monstre ou leur maison, les gobelins (normaux et lanceurs) restent passifs autour de leur point de spawn ; si un joueur est présent ils peuvent le poursuivre hors de la salle mais **au maximum ~1,5–2 salles (18 blocs du spawn)**, puis abandonnent et rentrent dans leur salle ; les lanceurs sans plateforme (village, Trône) suivent la même laisse. Le **royaume gobelin** est peuplé : chaque maison `MG1..MG3` contient 3–4 gobelins, chaque couloir/intersection `CG1`/`GI2`/`GI3`/`GI4`/`CDG` a 30 % de chance d'en abriter 1 ou 2, et `TresorG` en compte quelques-uns en garde (sans modifier ses récompenses).
  - **Gobelin lanceur de pierres** (1,5 bloc) : peau vert-bleu, capuche et écharpe, besace de cailloux dans le dos ; il reste à distance et **lance des pierres** (modèle `geo/goblin_thrower.geo.json`, animations `idle`/`walk`/`throw`, projectile relâché à 0,54 s au cœur de l'animation). Il garde sa plateforme, sa lenteur dessus et son comportement d'origine.
  - **Grand Gobelin** (3 blocs, **50 PV**, dégâts plafonnés à **1 cœur par attaque**) : miniboss des salles **M5** (seul en P1 ; accompagné de **5 gobelins** en P2), brute massive sans couronne ni cape, peau olive sombre, peintures de guerre blanches, épaulière et massue de fer ; attaques lisibles **SMASH** (coup de masse écrasant au sol devant lui), **SLAM** (écrasement à deux mains au centre, zone + ralentissement), **STOMP** (coup de pied avec fort recul) et **ROAR** d'accueil, sans cinématique (modèle `geo/goblin_big.geo.json`, animations `idle`/`walk`/`roar`/`smash`/`slam`/`stomp`/`death`, yeux émissifs `goblin_big_glowmask.png`). C'est l'ancien miniboss de M5, entièrement refait sous Blockbench. Un M5 posé tardivement sur le chemin P1 est désormais reclassé en P1 (il n'y a plus de 5 gobelins indésirables en P1). Les animations des deux miniboss sont construites en cinématique inverse simple (pieds plantés via calcul de hauteur de bassin, orientations de la masse contrôlées par l'os `weapon`).
  - **Roi Gobelin** (4 blocs, 260 PV) : **véritable boss** de la **grande salle du Trône gobelin** (`TroneG1` + `TroneG2`), assis sur un trône construit en chêne noir, laine rouge et or dans `TroneG2` ; couronne d'or à pointes, cape pourpre déchirée à physique secondaire, épaulière à pointes, masse d'armes royale et gemmes émissives (`goblin_king_glowmask.png`). Modèle `geo/goblin_king.geo.json`, animations `idle`/`walk`/`roar`/`smash`/`slam`/`stomp`/`death` plus `throne_sit` (assis animé), `throne_rise` (levée du trône et appel) et `summon` (invocation de la seconde garde) ; clignements d'yeux, oreilles, mâchoire, cape et épaulières animés. À l'entrée du groupe dans `TroneG1`, **cinématique d'introduction** : les joueurs sont rassemblés face au trône, l'ouverture de `TroneG1` se referme avec une palissade en **planches de chêne noir** (pas des barreaux de fer), le roi se lève sans à-coup et invoque sa première garde (**3 gobelins + 2 lanceurs + 1 Grand Gobelin**) ; la caméra passe alors **dans les yeux du Roi** et balaie la salle d'un panoramique pour montrer les serviteurs apparaître devant lui, avant de revenir au joueur. Seule l'allée centrale (x=3..7) est dégagée — tapis rouge royal au centre — pour laisser passer le Roi (hitbox 2,4) : les ruines, murets, lanternes et tonneaux d'origine restent sur les côtés (sans déborder au sol), ce qui conserve l'âme de la salle tout en permettant au boss de poursuivre. Le combat reprend le kit du Grand Gobelin en plus puissant ; **à 50 % de vie**, il entre en fureur (vitesse et cadence accrues, bossbar violette) et appelle une **seconde garde (3 gobelins + 2 lanceurs + 2 Grands Gobelins)** via `summon`. **Il ne meurt qu'une fois tous ses serviteurs abattus** (ses PV sont bloqués à 1 tant qu'il en reste). **Cinématique de défaite** : effondrement, fumée, le **coffre du Roi Gobelin** tombe du ciel, suivi en contre-plongée du plafond jusqu'au sol par la caméra, et se pose en contenant la **Couronne gobeline**, puis ouverture de la palissade. La Couronne gobeline est un casque en or équipable : son porteur **n'est plus ciblé par les gobelins** (normaux, lanceurs et Grands Gobelins ; le Roi y reste insensible) et ses ennemis vaincus ont 25 % de chance de lâcher un **denier**.
- **Boss Cyclope** : refonte complète du modèle/texture façon « géant humain » **de 4 blocs** (26 os, 61 cubes, peau nue peinte de tatouages de clan, pagne de lin déchiré, longue barbe, oreilles pointues et œil unique ambré émissif avec `ogre_glowmask.png`), dans la même DA sombre que le Minotaure. Animations Blockbench poussées avec clignements d'œil : idle, marche, accueil, lancer de rocher (rocher visible en main), clap, **coup de tête fracassant le sol**, **œil caché par les mains/avant-bras croisés et paupières**, charge, et **assise en tailleur méditative** (mains réunies dans le giron) pour la mort. Poursuite mobile, combos contextuels, œil vulnérable recalibré, **cinématique d'entrée** à caméra détachée autour du Cyclope puis retour au joueur (le Cyclope est 1,25× plus lent : animations à 0,8×, timings d'attaque, charge et déplacement ralentis d'autant), **projectile rocher** visible et percutant (8 dégâts + projection + ralentissement), cinématique de défaite retravaillée (il marche au centre, s'assoit en tailleur face à la porte, caméra qui revient sur le joueur) puis marchand. En multijoueur, une grille de salle bloque l'entrée tant que tous les joueurs du donjon ne sont pas rassemblés devant la salle, et la rencontre/cinématique ne démarre que lorsque **tous les joueurs sont réellement à l'intérieur de la salle** (en solo : dès l'entrée dans la salle) ; la cinématique d'accueil regroupe tout le monde à l'intérieur, et la fin place les joueurs devant le Cyclope (sans rendre le corps du joueur local).
- **Boss Minotaure** (Centrale) : 3 blocs de haut, modèle GeckoLib conçu sous Blockbench (cornes, anneau d'or, armure, pagne, **27 os animables** ; cubes anti-z-fighting décalés de ~0,1 unité ; épaulières sur os séparés avec retard/contre-mouvement physique), **hache de guerre modélisée directement dans le modèle** (cubes sur l'os `weapon`, plus d'item rendu en main ; bras droit plié au coude et hache tenue devant lui, avec rotation 3D réelle de l'arme dans toutes les animations : frappes verticales→horizontales balayant devant/derrière et de droite à gauche, hache brandie au rugissement, tourbillon horizontal ; au repos/en marche la hache est sanglée dans le dos (os `weapon_back` + masquage par scale), le bras droit vide est alors relâché le long du corps (plus de pose de maintien), et à l'intro le bras va réellement saisir le manche dans son dos avant que la hache ne passe en main ; en combat il la garde en main pour toutes les attaques, avec animations dédiées **DRAW** (décrochage réelle dans le dos avant de frapper) et **SHEATH** (rangement de la hache dans le dos après le combo avant de reprendre marche/idle)), **yeux rouges émissifs** (texture dédiée `minotaure_glowmask.png` + couche `AutoGlowingGeoLayer`), combos contextuels **GORE** (ruée cornue) → **CLEAVE** (taille de hache) → **STOMP** (frappe au sol), **BELLOW** à 50 % de vie qui déclenche la fureur (vitesse+, combos plus longs et plus rapides, nouvelle attaque **WHIRL** : aspiration puis triple tourbillon de hache avec onde de feu et projection), poursuite mobile du joueur en phase 1, et **cinématique d'arrivée** à l'entrée dans la Centrale : caméra façon Zelda qui se détache du joueur, le Minotaure tombe du plafond et atterrit avec impact + poussière, la grille derrière le joueur se referme avec fumée, puis retour caméra. La chute d'arrivée part du haut du volume d'air de la Centrale (hauteur 10 blocs, sous le plafond) et le boss est invulnérable pendant toute l'intro. Les caméras des cinématiques sont placées sur des points d'air vérifiés dans la salle réelle (centre vrai 10,10 ; vue chute, vue grille et orbite compacte sans traversée de mur) pour les 4 rotations. À l'entrée, les joueurs sont avancés à l'intérieur de la chambre avant la fermeture de la grille (barreaux connectés aux blocs voisins comme à la génération), le corps du joueur reste rendu pendant toute la caméra détachée (il est visible dans la salle, notamment quand la caméra regarde la grille), puis la caméra revient tranquillement dans son corps en vue première personne. À sa mort, **cinématique de défaite** : effondrement, **animation de décomposition** Blockbench jouée sur le boss (qui disparaît ensuite), le **coffre du Minotaure** commence à tomber dès la fin de la décomposition (aucun temps mort), la caméra se place en contre-plongée pour le regarder venir du plafond et le suit jusqu'au sol, puis se pose au centre avec pour **unique objet le Glaive du Minotaure placé au slot central**, puis la grille et **tous les barreaux de base de la Centrale** sont retirés pour continuer. En multijoueur, la grille de la Centrale reste fermée tant que tous les joueurs du donjon ne sont pas rassemblés devant elle, et le combat/cinématique ne démarre que lorsque tous les joueurs sont dans la Centrale (en solo : dès l'entrée) ; puis les cinématiques incluent tout le groupe (corps des joueurs rendus) et les joueurs sont enfermés ensemble. Aucun texte/action bar n'est affiché pendant les animations du Minotaure.
- **Boutiques** : écran custom `ShopScreen` / `ShopScreenHandler` (onglet troc isolé dans `ShopSellTab`), échanges validés côté serveur.
- **Coffres de récompense custom** (4 coffres GeckoLib créés sous Blockbench sur la silhouette d'un coffre Minecraft : corps 14×14, couvercle légèrement débordant, toit à peine galbé, puis quelques fioritures discrètes selon le palier — sangles, coins renforcés, serrure/loquet, emblèmes pixel art et ornements de toit — pour rester proches des blocs vanilla ; textures 128×128 peintes procéduralement, animation d'ouverture/fermeture du couvercle `idle`/`open`/`close` ; les faces coplanaires visibles sont supprimées par un léger décalage de quelques centièmes d'unité pour éviter tout z-fighting) :
  - **Coffre de salle** (`coffre_monstre`) : chêne sombre + fer forgé, sangles, coins et serrure simples, remplace le coffre vanilla quand tous les mobs d'une salle monstre sont morts (M1–M4, Fin) ;
  - **Coffre de miniboss** (`coffre_miniboss`) : noyer + fer sombre + laiton, écusson et crête, utilisé pour les salles **M5** (Grand Gobelin) ;
  - **Coffre du Minotaure** (`coffre_minotaure`) : chêne sombre + bronze + os + cornes + gemme rouge, tombe du ciel en **BlockDisplay** avec accélération puis se pose au sol (impact poussière + bruit) et contient le Glaive ;
  - **Coffre du Roi Gobelin** (`coffre_roi_gobelin`) : chêne royal + or + velours + émeraude + couronne, même chute cinématique et contient la Couronne gobeline.
- **Squelettes du donjon P3** (6 variantes Blockbench/GeckoLib dans la DA sombre du donjon : os anciens fissurés, acier noirci/rouillé, cuir cousu, étoffes ternes mousse/ardoise/ocre/pourpre, bronze terni, lueurs froides d'âme en glowmask sur les orbites et runes ; armes, boucliers, arcs et tonneau réellement tenus en main par des os dédiés, animations d'idle/marche/attaque calées sur les impacts, zéro face coplanaire visible ; zone avancée : PV et dégâts supérieurs aux gobelins de P1/P2, chacun reste dans sa salle grâce à une laisse autour de son point de spawn, aucun errant dans les couloirs) :
  - **Squelette** (`squelette`, 1,5 bloc, 26 PV) : combattant au corps à corps à l'épée rouillée, 5 dégâts (2,5 cœurs) ;
  - **Squelette mineur** (`squelette_mini`, 1 bloc, 12 PV) : porte un tonneau explosif dans les bras ; au contact d'un joueur il s'arrête, amorce (animation `fuse`) puis explose : **8 dégâts (4 cœurs)** dans un rayon de 3 blocs et disparaît ;
  - **Lieutenant squelette** (`squelette_lieutenant`, 1,5 bloc, 42 PV) : armure, casque et grand bouclier frontal. Le bouclier **pare toutes les attaques du joueur venant de face** ; il faut le frapper **3 fois de suite** sur le bouclier (fenêtre ~3 s) pour le **désarmer ~2 s** (40 ticks, animation `disarm` + `disarmed`, bouclier baissé) ou **passer dans son dos** pour toucher directement. Le joueur qui brise le bouclier reçoit une petite animation de désarmement dédiée (`DisarmPayload` + animation joueur) ;
  - **Squelette lancier** (`squelette_lancier`, 2 blocs, 34 PV) : longue lance, **portée de mêlée allongée (~4,8 blocs)** et poussée, 6 dégâts (3 cœurs) ;
  - **Squelette archer** (`squelette_archer`, 1,5 bloc, 24 PV) : capuche, carquois et arc ; posté sur les **points en hauteur des salles de monstre P3** (plateformes/balcons) quand il y en a, il reste sur place et tire des flèches à 4 dégâts (2 cœurs) ;
  - **Général squelette** (`squelette_general`, 2,5 blocs, 130 PV, **bossbar**) : miniboss en armure noire, cape pourpre et casque à crête/plumet (**pas de couronne**, ce n'est pas le Roi) ; coups lourds à 8 dégâts (4 cœurs) et écrasement de zone (`slam`) à 6,5 dégâts (3,25 cœurs) avec recul.
  - **Salles P3** : les salles de monstres `MJ1..MJ5` contiennent un mélange de squelettes (2 normaux, 2 minis, 1 lieutenant ou lancier selon la salle, 1 archer en hauteur) et donnent un coffre de salle à la fin ; le **Camp central** (`CC1..CC4`) réunit **3 généraux** et leur escorte (normaux, lieutenants, lanciers, minis, archers) avec un coffre de miniboss quand tout le camp est nettoyé.
  - **Campement (Ca3, transition P2 → P3)** : première rencontre scénarisée. À l'entrée d'un joueur, une courte cinématique avec **portraits HUD** (lieutenant, squelette mineur, archer) annonce le nouveau danger ; la salle est verrouillée, les squelettes (2 lieutenants, 3 minis, 1 archer) sont figés pendant l'annonce puis libérés. Une fois tous vaincus, le **coffre de miniboss** du campement apparaît (loot dédié + butin générique) et la **grille vers le P3 s'ouvre** (variante ouverte du campement), permettant de poursuivre dans le donjon.
- **Force** : base **100 %** (poings nus) ; seuls les bonus explicites des objets équipés (armures/bonus d'attaque), les bières et les potions s'ajoutent. Sous **20 % de vie**, la **Dent de loup tenue** et la **Jambière du voyageur** ajoutent chacune **+50 % de force** (indiqué dans leurs descriptions). La Dent de loup affiche Protection/Force et surligne les ennemis affaiblis.
- **Événements saisonniers Minecraft neutralisés** : coffres « cadeau de Noël » (24–26 déc.), bonus de spawn des chauves-souris d'Halloween (20 oct.–3 nov.) et citrouilles portées par les zombies/gobelins et squelettes le 31 octobre. Seuls les textes de splash du menu titre restent purement cosmétiques.
- **État joueur** : les effets/cooldowns/combos par joueur sont portés par une data attachment Fabric (`gameplay/PlayerModState`), libérée automatiquement avec le joueur (aucune Map statique par UUID). Les données persistantes (ancre, armure lourde, Tétralame, PV max) restent sérialisées en NBT via les mixins.

## Carte du donjon

L'item **`carte_du_donjon`** (« Carte du donjon », clic droit) ouvre une carte **style Minecraft** :

- **fenêtre parchemin biseautée** façon GUI Minecraft, palette bois/parchemin/or du mod, titre `CARTE DU DONJON`, bouton fermer à relief ;
- **carte en blocs pixel-art nets** : chaque salle découverte est un bloc texturé avec biseau et grain, teinté par famille (bois pour taverne/camp/marché, pierre pour chapelle/statue/fontaine, ardoise pour prison, mousse pour garde-manger, or pour trésor, sombre pour crypte) ; les chemins bruns continus suivent l'**adjacence réelle du graphe** (arêtes `unifiedAdj` du générateur, persistées et envoyées dans le payload uniquement entre salles découvertes), pas le simple contact géométrique : un couloir droit reste un segment, un virage un L, une intersection ouverte un T/I4, et deux salles qui se touchent sans porte ne sont pas reliées ;
- **icônes = vrais items vanilla Minecraft** posés dans des **slots creusés** façon inventaire (boussole pour le Départ, seau d'eau pour les puits, pomme pour le Garde-manger, **Bière de Viking** pour la Taverne, éclat d'écho pour le Marché noir, feu de camp / feu de camp des âmes pour les camps, tonneau pour l'Intendant, balise pour la Centrale, coffre / coffre de l'Ender pour les butins, cloche, bougie, os, pousse d'arbre, barreaux de fer, chaîne, épées, casque en or, crâne de Wither squelette, étoile du Nether…), rendus via `DrawContext.drawItemWithoutEntity` sans aucune texture d'icône custom à copier ; les morceaux d'une même grande salle (Taverne, Campement, Camp central, Intendant, Prison centrale, Chapelle, Crypte, Bibliothèque, Fin, Trône) donnent **un seul emplacement** ; les salles simples ne sont jamais fusionnées entre elles ;
- **zoom proportionnel** : les icônes et leur slot grossissent avec les cases à **échelle entière** (16×16 → 32×32 → 48×48…) pour rester parfaitement nettes ; les salles gardent leurs proportions réelles (1×1 reste 1 case, 2×2 reste 2×2 cases) ;
- **marqueur joueur** : **gros point blanc cerclé de noir avec une barre** indiquant la direction du regard, **orienté selon le yaw réel du joueur** (`player.getYaw()`), qui grossit avec le zoom et passe au-dessus des icônes d'items ;
- **brume pixel sombre** : les salles non découvertes ne sont pas dessinées et ne sont même pas envoyées au client ; **seule la salle où se trouve réellement le joueur est révélée** (pas les voisines, pas de diagonale) ;
- **découvertes persistantes** : les salles découvertes (et donc les puits, chemins et arêtes qui en découlent) ainsi que la clé du donjon courant sont sauvegardés dans le NBT du joueur ; la carte est conservée après déconnexion ou redémarrage du serveur, et se réinitialise automatiquement quand un nouveau donjon est généré ;
- **barre de zoom verticale** sur le bord droit de la carte : curseur horizontal perpendiculaire (en haut = dézoom minimum 4 px/cellule, en bas = zoom maximum 60 px/cellule), valeur courante affichée à côté (`28 px`), **cliquable et glissable** pour zoomer/dézoomer comme avec la molette ;
- **cadrage automatique progressif par étage** : au début d'un étage (peu de salles découvertes) la carte est assez zoomée (jusqu'à 40 px/cellule), puis elle **se dézoome d'elle-même** à mesure que l'exploration s'étend, jusqu'à la limite de 16 px/cellule. Changer d'étage réinitialise le cadrage : un étage à peine découvert redémarre donc à 40 px/cellule même si l'autre étage est très exploré ;
- **zoom / dézoom manuel à la molette** (centré sur le curseur, borné à 4–60 px/cellule) et **déplacement par glisser-déposer** ; cadrage initial sur le joueur puis pan libre ; au dézoom maximum, l'épaisseur des chemins, leurs bordures, les prolongements, les sols et le marqueur joueur **s'adaptent proportionnellement** à la taille des cellules pour éviter tout amas de traits ;
- **zones cartographiques réelles** : les zones suivent les **phases réelles du générateur** (pas le type de salle), sont stockées par salle dans le payload et affichées en fond coloré avec motif + grand nom discret en filigrane. Pour rester lisibles sans masquer la carte, des **cartouches parchemin** (petit encadré brun/parchemin façon carte ancienne, carré couleur de zone + nom, premier plan) sont placés automatiquement dans les espaces libres hors salles, avec anti-chevauchement : **Les Grottes** (vert mousse, P1/P2 y compris la Geôle, la taverne, les camps…), **Le Donjon** (bleu ardoise, P3), **Le Sanctuaire** (violet/or, tout l'étage P4 — le hub Centrale au niveau II est Sanctuaire, au niveau I il reste Donjon), **Le Village Gobelin** (rouille/orange, sous-zone gobeline de P4) et **La Zone de Fin** (cramoisi, chemin secret P5 + Fin1/Fin2) ;
- **indicateur de continuation** : lorsqu'une arête réelle mène d'une cellule découverte vers une zone non découverte, un **petit prolongement de chemin (~1/3 de case)** dépasse dans la case inconnue voisine, avec **le même grain/texture que les chemins** (continuité visuelle) et une **extrémité déchirée/éraflée** (brins irréguliers qui s'effilochent, sans bord net ni cadre), sans révéler la salle. L'absence de prolongement indique qu'un chemin est terminé / entièrement exploré ;
- le **niveau II n'apparaît** (onglet) que lorsqu'une salle de l'étage a réellement été découverte ; un panneau latéral liste les **puits découverts** (cliquables, avec coordonnées), une légende et les onglets d'étage ;
- les **puits découverts** (`puit`, `PuitDJ`, `PuitG`) sont cliquables sur la carte ou dans le panneau latéral et permettent de **voyager** directement dessus (validation côté serveur).

La maquette `carte_donjon.html` (générée par `generer_maquette_carte.py`) reproduit ce rendu dans le navigateur pour itérer visuellement ; elle est autonome et embarquée en base64.
La découverte est stockée sur `PlayerModState` (`mapRunKey`, `mapDiscovered`) et se réinitialise à chaque nouveau donjon ; les données serveur sont envoyées via `DungeonMapPayload` et le voyage via `MapTeleportPayload`.

## Musique et ambiance

Les musiques d'ambiance sont diffusées côté client en OGG Vorbis (44,1 kHz, `stream: true`). Un encadré en haut à droite affiche le titre en cours, les changements de zone sont détectés en ~0,5 s (vérification serveur/client toutes les 0,25 s, 3 confirmations anti-clignotement, boss en 2 confirmations) et utilisent un fondu enchaîné (~1,5 s) sans silence artificiel, et le `MusicTracker` vanilla est bloqué pour éviter toute superposition. Hors combat, un silence aléatoire de 10 à 25 s sépare deux pistes pour laisser respirer les bruitages ; en combat, les pistes s'enchaînent directement. Des bruitages d'ambiance sont joués discrètement autour du joueur toutes les 7 à 18 s environ, sous forme de **petites scènes cohérentes** plutôt que de sons isolés : gouttes d'eau avec écho, souffles de grotte, pas isolés qui se déplacent, cailloux qui roulent, grondements de roche, scènes de taverne ou de village gobelin. Les nouveaux sons (`step_stone_1..4`, `breath_low`, `breath_soft`, `cave_groan_1..2`, `drip_echo`, `pebble_trickle`) sont générés par `generer_sons_ambiance.py` (OGG Vorbis 44,1 kHz).

Le serveur connaît l'emplacement du joueur dans le donjon (toutes les salles, couloirs et grandes salles multi-cellules sont enregistrés dans `dungeonmod_last.nbt` avec leur empreinte tournée ; en cas de boîtes qui se recouvrent, la salle de plus petit volume est retenue) et synchronise sa zone réelle au client (`DungeonZonePayload`). La musique et les bruitages ne dépendent plus de la luminosité : P1/P2 utilisent la playlist exploration, tandis que P3, P4 et le chemin secret P5 utilisent la playlist sombre (`DungeonZone.DEEP_CAVE` pour les grottes profondes).

| Zone réelle du donjon | Salles / phases concernées | Musique | Ambiance sonore |
|---|---|---|---|
| **Lobby / Overworld** | Spawn, village cassé hors donjon | Playlist refuge (ci-dessous) | Forêt, vent, craquements, bois, feu discret |
| **Refuges** | Taverne T1–T4, camps Ca1–Ca4, boutique `Shop`, bibliothèques Bib1/Bib2 | *Light the Bonfire*, *And Then We Rest*, *Magic Tavern* | Feu, vaisselle, pièces, pages, craquements |
| **Grottes P1/P2** | P1/P2 : départ, porte, prison P1, salles M1–M5, loot, garde-manger, fontaine, puits, Cyclope, Orc, couloirs C/I, Campement | Playlist exploration : *The Long Dark*, *Katabasis*, *Hiding in Solitude* | Gouttes d'eau, grotte, gobelins (renforcés à proximité), craquements |
| **Grottes profondes P4 + chemin P5** | Biome grotte P4 (M1–M5, Loot1, Puits, Orc/Temple/Arbre/Chapelle hors zones dédiées) et chemin secret P5 | Playlist sombre | Gouttes d'eau, grotte, gobelins (renforcés à proximité), craquements |
| **Donjon de pierre** | Biome P3 uniquement : couloirs CJ/IJ, salles MJ, loots DJ, Centrale, Statue, Puits DJ, Marchand Noir | Playlist sombre | Craquements, eau, grotte, métal, vent, gobelins au loin |
| **Village gobelin** | Étage P4 : PorteGob, couloirs/intersections CG/GI, PuitsG, MarchG, ArmG, maisons MG1–MG3, TrésorG | Playlist village gobelin : *Dungeons and Dragons*, *Tavern Loop One*, *Phantom's Dance* | Très forte proportion de bruits de gobelins, pièces, métal |
| **Chapelle** | Chapelle1, Chapelle2 (P4) | Playlist sacrée : *Organ Gorgon*, *Desperation*, *Sanctuary*, *The Dead Marshes* | Grotte, craquements, eau, vent |
| **Crypte** | Crypte1, Crypte2 (P4) | Playlist sacrée : *Organ Gorgon*, *Desperation*, *Sanctuary*, *The Dead Marshes* | Gouttes d'eau, grotte, craquements, gobelins rares |
| **Prison** | Prison P1 et PrisonC1–PrisonC4 (P3) | Playlist sombre | Eau, métal (chaînes/verrous), craquements, gobelins rares |
| **Jardin** | Salle Jardin (P3/P4) | Playlist jardin : *Solace*, *Lake of Light*, *Wildflowers* | Forêt, vent, eau, craquements, bois |
| **Combat** | Dès qu'un mob hostile cible le joueur ou qu'il y a des dégâts récents (~4 s de grâce), prioritaire sur la zone | *Goliath*, *Simulacra*, *Heart of Thunder* | Aucun bruitage d'ambiance (musique directe, crossfade actif) |

Playlists musicales :
- **Refuges / Lobby** : *Light the Bonfire* (Vindsvept), *And Then We Rest* (Scott Buckley), *Magic Tavern* (Alexander Nakarada).
- **Exploration** : *The Long Dark* (Scott Buckley), *The Weight of Air – Katabasis I* (Scott Buckley), *Hiding in Solitude* (Vindsvept).
- **Sombre** : *Nightfall* (Scott Buckley), *Into the Depths* (Vindsvept feat. Merrigan), *Vetur Frosti* (Alexander Nakarada).
- **Jardin** : *Solace* (Scott Buckley), *Lake of Light* (Vindsvept), *Wildflowers* (Scott Buckley).
- **Sacré (chapelle/crypte)** : *Organ Gorgon* (Alexander Nakarada), *Desperation* (Scott Buckley), *Sanctuary* (Vindsvept), *The Dead Marshes* (Vindsvept).
- **Village gobelin** : *Dungeons and Dragons* (Alexander Nakarada), *Tavern Loop One* (Alexander Nakarada), *Phantom's Dance* (Vindsvept).
- **Combat** : *Goliath* (Scott Buckley), *Simulacra* (Scott Buckley), *Heart of Thunder* (Vindsvept).


**Crédits (CC BY 4.0)** :
- Musique de **Scott Buckley** — *And Then We Rest*, *The Long Dark*, *The Weight of Air – Katabasis I*, *Nightfall*, *Goliath*, *Simulacra*, *Solace*, *Wildflowers*, *Desperation* — www.scottbuckley.com.au, sous licence CC BY 4.0 (https://creativecommons.org/licenses/by/4.0/).
- Musique de **Vindsvept** — *Light the Bonfire*, *Hiding in Solitude*, *Into the Depths (feat. Merrigan)*, *Heart of Thunder*, *Lake of Light*, *Sanctuary*, *The Dead Marshes*, *Phantom's Dance* — https://vindsvept.se, sous licence CC BY 4.0 (https://creativecommons.org/licenses/by/4.0/). Pour une diffusion publique du jeu, Vindsvept demande de lui communiquer le nom du projet pour la whitelist Content ID (voir https://vindsvept.se/for-video-game-developers/).
- Musique d'**Alexander Nakarada** — *Magic Tavern*, *Vetur Frosti*, *Organ Gorgon*, *Dungeons and Dragons*, *Tavern Loop One* — https://creatorchords.com, sous licence CC BY 4.0 (https://creativecommons.org/licenses/by/4.0/).

Fichiers convertis en OGG Vorbis et intégrés dans `assets/dungeonmod/sounds/music/`.

**Bruitages d'ambiance (CC0)** :
- *Goblins Sound Pack* par **artisticdude** (OpenGameArt, CC0).
- *Fantasy Sound Effects (Tinysized SFX)* par **Vehicle** (OpenGameArt, CC0) : gouttes d'eau, craquements, vaisselle, pièces, pages.
- *50 RPG Sound Effects* par **Kenney** (OpenGameArt / kenney.nl, CC0) : craquements.
- *Ambient Sound Loops* par **SpritePilot** (spritepilot.com, CC0) : extraits de vent, forêt, grotte et feu de camp.
Fichiers convertis en OGG Vorbis dans `assets/dungeonmod/sounds/ambient/`.

## Outils Blockbench

Les modèles et animations GeckoLib du mod sont produits via le **serveur MCP Blockbench** (plugin MCP actif dans Blockbench, écoute HTTP sur `127.0.0.1:3000`). Tout l'outillage réutilisable est versionné dans `dungeonmod/art/blockbench/tools/` :

| Fichier | Rôle |
|---|---|
| `bb_mcp.py` | Client JSON-RPC minimal vers le MCP Blockbench (`risky_eval`, `export_model`, `create_texture`…) ; utilisable en CLI comme en import Python. |
| `bb_pipeline.py` | Pipeline générique : création du projet, miroir X automatique de Blockbench, empaquetage Box-UV, application de la texture, installation des animations (repère éditeur Blockbench, comme les générateurs Cyclope/Minotaure), export `.geo.json` / `.animation.json` / `.bbmodel`. |
| `gen_gobelins.py` | Générateur complet des 4 gobelins (specs, textures, animations, exports) ; sert d'exemple de référence pour un nouveau modèle. |
| `gobelins_models.py` | Squelettes et cubes Blockbench des gobelins (16 unités = 1 bloc). |
| `gobelins_textures.py` | Peinture procédurale des textures 256×256 et glowmasks à partir du layout UV réel. |
| `gobelins_animations.py` | Keyframes des animations (`idle`, `walk`, `attack`/`throw`, `roar`, `smash`, `slam`, `stomp`, `death`, et pour le Roi `throne_sit`, `throne_rise`, `summon`). |
| `coffres_models.py` | Squelettes `base`/`lid` et cubes des 4 coffres de récompense + keyframes `idle`/`open`/`close`. |
| `coffres_textures.py` | Peinture des atlas 128×128 (bois, fer, laiton, bronze, or, os, draps, gemmes, emblèmes). |
| `gen_coffres.py` | Générateur MCP complet des 4 coffres : `.geo.json`, `.animation.json`, textures, `.bbmodel` et modèles Java `display` pour la chute des coffres de boss. |

Commandes (depuis `dungeonmod/`, Blockbench ouvert avec le plugin MCP) :
```bash
python3 art/blockbench/tools/gen_gobelins.py                # régénère les 4 gobelins
python3 art/blockbench/tools/gen_gobelins.py gobelin_king   # un seul modèle (goblin, gobelin_thrower, gobelin_king, gobelin_big)
python3 art/blockbench/tools/gen_coffres.py                 # régénère les 4 coffres de récompense
```
Le générateur réécrit les sources Blockbench dans `art/blockbench/` (`gobelin.bbmodel`, `gobelin_lanceur.bbmodel`, `grand_gobelin.bbmodel`, `roi_gobelin.bbmodel`), les `.geo.json` / `.animation.json` dans `src/main/resources/assets/dungeonmod/` et les textures dans `textures/entity/`. Pour un futur modèle : copier `gen_gobelins.py` + les modules `gobelins_*` comme base, garder le même pipeline et vérifier les hauteurs via l'échelle du renderer (les géométries sont modélisées en unités Blockbench, `16 = 1 bloc`). Les timings d'impact côté Java (`GoblinBruteAttack`) doivent correspondre aux durées d'animations exportées.

## Organisation du dépôt

```
.
├── README.md
├── docs/                              # game design (ODT)
└── dungeonmod/
    ├── art/blockbench/            # sources Blockbench (hors jar) + tools/ (pipeline MCP, générateurs)
    ├── build.gradle · gradle.properties · scripts Python
    └── src/main/
        ├── java/com/dungeonmod/
        │   ├── DungeonMod · ModItems · DungeonCommand · DungeonModClient
        │   ├── worldgen/              # algorithme + placement du donjon (.nbt) et spawns (gobelins, boss)
        │   ├── entity/ + entity/boss/ # mobs, PNJ, boss et leurs capacités
        │   ├── item/                  # items custom, registre + logique armes/armures
        │   ├── gameplay/              # effets par tick + états attachés (PlayerModState, EntityEffects, ArmorEffects, CombatTimers…)
        │   ├── loot/                  # tables de loot et récompenses de salle
        │   ├── shop/                  # offres de vente des PNJ
        │   ├── client/                # HUD, caméra, dialogues, rendu (client/render)
        │   ├── mixin/                 # hooks gameplay, HUD, items, caméra
        │   └── network/ · screen/ · util/ · accessor/
        └── resources/
            ├── assets/dungeonmod/
            │   ├── geo/ · animations/          # modèles/anims GeckoLib
            │   ├── textures/{entity,gui/{shop,dialogue,sac,common},item,block,misc}/
            │   ├── items/ · models/item/          # définitions et modèles d'items 1.21
            │   └── sounds/ · sounds.json · player_animations/ · equipment/
            ├── data/                  # recettes / tags
            └── test_structures/       # salles .nbt du donjon
```
