package com.dungeonmod.item;

import com.dungeonmod.ModItems;
import com.dungeonmod.util.CustomItemName;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Contenu des tooltips d'items du mod, centralisé et séparé du rendu.
 * Page 1 (aperçu) : résumé + stats clés. Page 2 (Maj) : le reste des détails.
 * Les noms sont volontairement sans couleur de rareté ; la DA est appliquée
 * par le renderer client (palette parchemin/or sombre).
 */
public final class ItemTooltips {

    private ItemTooltips() {}

    public record Content(String title, String summary, List<String> stats, List<String> details) {
        public boolean hasDetails() { return !details.isEmpty(); }
    }

    private static final String[] NO_STATS = {};
    private static final String[] HEAVY_FOOTER = {
        "L'absorption perdue n'est pas rechargée en rééquipant la pièce.",
        "Poser l'ancre réinitialise l'absorption des pièces lourdes portées."
    };

    public static Content build(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        String id = resolveId(stack);
        if (id == null) return null;

        String title = displayTitle(stack, id);
        if ("fleche".equals(id)) return fleche(stack, title);
        if (id.startsWith("baguette_")) return baguette(id, title);

        String[] stats = NO_STATS;
        List<String> details = new ArrayList<>();
        String summary = null;

        switch (id) {
            // ---------------- Armes ----------------
            case "tetralame_mort_subite" -> {
                summary = "Une lame maudite qui ne laisse qu'un demi-cœur.";
                stats = arr("Dégâts : 20 cœurs", "Portée : 3,5 blocs", "PV max : 0,5 cœur");
                details = list("Tant qu'elle est tenue : 0,5 cœur maximum et aucun cœur bonus visible.",
                    "Les cœurs mangés pendant qu'elle est tenue augmentent les PV max rendus au rangement.",
                    "La Tétralame n'écrase pas définitivement les PV max sauvegardés.");
            }
            case "baton" -> {
                summary = "Un bâton ordinaire, bon à mêlée comme au lancer.";
                stats = arr("Mêlée / lancer : 1 cœur");
                details = list("Clic droit maintenu 1 s puis relâcher : lancer.");
            }
            case "dague" -> {
                summary = "Une dague légère, redoutable dans le dos.";
                stats = arr("Mêlée : 1,5 cœur", "Dans le dos : 3 cœurs", "Double dague : dégâts subis ×0,5");
                details = list("Clic droit avec une dague dans chaque main : active ou coupe la garde.",
                    "Garde : dégâts subis réduits de 50 % et Slowness II.",
                    "Garde : la cadence d'attaque est plus rapide.",
                    "La réduction s'applique à tous les dégâts, sans direction.");
            }
            case "os" -> {
                summary = "Un os qui frappe fort et étourdit.";
                stats = arr("Mêlée / lancer : 2,5 cœurs", "Étourdit 2 s");
                details = list("Le lancer ralentit fortement la cible pendant 2 s.", "Clic droit maintenu 1 s puis relâcher : lancer.");
            }
            case "hache_fer" -> {
                summary = "Une hache dont les coups s'intensifient sur la même cible.";
                stats = arr("Combo : 1 → 1,5 → 2,5 → 5,5 cœurs");
                details = list("Chaque coup sur la même cible monte d'un palier (max 4).",
                    "Changer de cible réinitialise le combo.", "Le combo ne se réinitialise pas avec le temps.");
            }
            case "faux_fer" -> {
                summary = "Une faux qui fauche tous les ennemis devant vous.";
                stats = arr("Dégâts : 1,5 cœur", "Zone : cône de 3,5 blocs");
                details = list("Clic gauche : frappe tous les ennemis dans un cône frontal.",
                    "Le recul repousse les cibles touchées.");
            }
            case "epee" -> {
                summary = "Une épée en pierre qui peut parer les coups.";
                stats = arr("Dégâts : 2 cœurs", "Parades : 4 coups dos à dos", "Rupture : recul + cooldown 1,5 s");
                details = list("Clic droit maintenu : garde.",
                    "La garde bloque les dégâts et repousse l'attaquant.",
                    "Un coup dans le dos ou un 4e coup en 2 s brise la garde.",
                    "Les dégâts sans attaquant ni projectile traversent la garde.",
                    "Les dégâts environnementaux ne cassent pas la garde.");
            }
            case "lance" -> {
                summary = "Une lance de jet qui inflige 3 cœurs.";
                stats = arr("Lancer : 3 cœurs", "Portée : 4,2 blocs", "Clic droit : lancer");
                details = list("Utilisable au lancer comme à la mêlée.",
                    "Le lancer inflige ses 3 cœurs à l'impact.");
            }
            case "bouclier" -> {
                summary = "Un bouclier de squelette qui encaisse trois coups.";
                stats = arr("Parades : 3 coups", "Vitesse : -65 %", "Vision : fortement masquée");
                details = list("Clic droit maintenu : bloque les dégâts.",
                    "Chaque parade repousse l'attaquant ; la 3e brise le bouclier.",
                    "L'écran est assombri tant que le bouclier est porté.");
            }
            case "arc_heros" -> {
                summary = "Un arc légendaire qui tire les flèches custom.";
                stats = arr("Base : 3 cœurs", "Sang I : 5 cœurs", "Sang II : 7 cœurs + Wither II");
                details = list("Choisit automatiquement la meilleure flèche custom disponible.",
                    "Les flèches Sang traversent les ennemis.",
                    "Les dégâts sont fixes, indépendants de la vitesse de la flèche.",
                    "Refuse de tirer sans flèche custom.");
            }
            case "fouet" -> {
                summary = "Un fouet qui attire, ralentit et étourdit.";
                stats = arr("Mêlée : 0,5 cœur", "Traction : jusqu'à 12 blocs", "Charge : 2 s, portée 3 → 7 blocs");
                details = list("Clic gauche : attire la cible et inflige 0,5 cœur.",
                    "Clic droit maintenu puis relâcher : coup en cône chargé.",
                    "La cible subit une Slowness extrême jusqu'à 2 s.",
                    "À pleine charge, la cible est aussi étourdie 2 s.");
            }
            case "torche" -> {
                summary = "Une torche qui enflamme et éclaire.";
                stats = arr("Brûlure : 0,5 cœur/s pendant 3 s", "Maximum avec bière : 6 s");
                details = list("Clic droit maintenu 1 s puis relâcher : lancer.",
                    "Les bières rallongent la brûlure, dans la limite de 3 s supplémentaires.",
                    "Les bonus d'armure et de vie basse n'allongent pas la brûlure.",
                    "Tant qu'elle est tenue en main, elle éclaire autour de vous.");
            }
            case "boomerang" -> {
                summary = "Un boomerang qui touche à l'aller comme au retour.";
                stats = arr("Dégâts : 1 cœur par touche", "Une touche à l'aller, une au retour", "Portée : 10 blocs");
                details = list("Clic droit : lancer.",
                    "Revient après 0,75 s ou dès qu'il rencontre un obstacle.",
                    "Retombe près de son lanceur au retour (hors créatif).");
            }
            case "sabre" -> {
                summary = "Un sabre léger qui charge un combo dans le vide.";
                stats = arr("Combo : 2 / 4 / 6 cœurs", "Portée : 4 blocs", "Attaque de base : 2 cœurs");
                details = list("Clic gauche dans le vide ou sur un bloc : +1 combo (max 3).",
                    "Frapper une entité ne charge pas le combo.",
                    "Clic droit : dépense le combo sur la cible visée à 4 blocs.",
                    "Le combo n'est consommé que s'il touche ; le recul augmente avec le palier.");
            }
            case "glaive" -> {
                summary = "Un glaive qui accélère tant que vous enchaînez.";
                stats = arr("Dégâts : 3 cœurs", "Portée : 6 blocs", "Cadence : 1 s → 0,8 s → 0,6 s → 0,5 s");
                details = list("Clic gauche : frappe perforante en cône devant vous.",
                    "Chaque coup touché accélère la cadence suivante.",
                    "La cadence retombe après 3 s sans toucher.",
                    "Clic droit maintenu : tourbillon sur 3 blocs, 0,5 cœur/s par ennemi.");
            }
            case "caillou" -> {
                summary = "Un petit caillou à lancer.";
                stats = arr("Dégâts : 0,5 cœur");
                details = list("Clic droit maintenu 1 s puis relâcher : lancer.");
            }

            // ---------------- Armures ----------------
            case "casque_chasseur" -> {
                summary = "Un casque léger qui révèle les monstres proches.";
                stats = arr("Protection : 10 %", "Attaque : +65 %", "Portée : 5 blocs");
                details = list("Affiche le nom, les PV et les dégâts des monstres à 5 blocs.");
            }
            case "plastron_chasseur" -> {
                summary = "Un plastron de chasseur qui récompense les mises à mort.";
                stats = arr("Protection : 23 %", "Attaque : +125 %", "Soin : 0,5 cœur par ennemi tué");
                details = list("Chaque ennemi tué par le porteur rend 0,5 cœur.");
            }
            case "crane_squelette" -> {
                summary = "Un crâne qui dissimule son porteur aux regards.";
                stats = arr("Protection : 6 %", "Attaque : +45 %", "Détection : 5 / 12 blocs");
                details = list("Réduit la portée de détection des monstres ordinaires.",
                    "5 blocs au repos, 12 blocs en poursuite.",
                    "N'affecte ni les boss ni les miniboss.");
            }
            case "casque_lourd" -> {
                summary = "Un casque lourd qui protège au prix de la mobilité.";
                stats = arr("Protection : 17 %", "Attaque : +75 %", "Vitesse : -10 %", "Saut : -10 %", "Absorption lourde : 1 cœur");
                details = list("Réduit la vision (masque sombre sur les côtés).",
                    "Absorption lourde : 2 points de dégâts absorbés.",
                    HEAVY_FOOTER[0], HEAVY_FOOTER[1]);
            }
            case "casque_mineur" -> {
                summary = "Un casque de mineur qui éclaire les environs.";
                stats = arr("Protection : 6 %", "Attaque : +25 %", "Lumière : niveau 14");
                details = list("Pose une source de lumière au-dessus de votre tête.");
            }
            case "plastron_lourd" -> {
                summary = "Un plastron très résistant qui alourdit fortement.";
                stats = arr("Protection : 12 %", "Vitesse : -30 %", "Saut : -30 %", "Absorption lourde : 5 cœurs");
                details = list("Absorption lourde : 10 points de dégâts absorbés.",
                    HEAVY_FOOTER[0], HEAVY_FOOTER[1]);
            }
            case "jambiere_lourde" -> {
                summary = "Des jambières renforcées qui ralentissent le porteur.";
                stats = arr("Protection : 23 %", "Attaque : +95 %", "Vitesse : -20 %", "Saut : -20 %", "Absorption lourde : 3 cœurs");
                details = list("Absorption lourde : 6 points de dégâts absorbés.",
                    HEAVY_FOOTER[0], HEAVY_FOOTER[1]);
            }
            case "bottes_lourdes" -> {
                summary = "Des bottes renforcées qui annulent le recul.";
                stats = arr("Protection : 14 %", "Attaque : +70 %", "Recul : annulé", "Absorption lourde : 1 cœur");
                details = list("Absorption lourde : 2 points de dégâts absorbés.",
                    HEAVY_FOOTER[0], HEAVY_FOOTER[1]);
            }
            case "plastron_heros" -> {
                summary = "Un plastron légendaire qui renvoie les dégâts subis.";
                stats = arr("Protection : 8 %", "Renvoi : 100 % des dégâts subis");
                details = list("Reflète à l'attaquant les dégâts réellement subis.",
                    "Fonctionne seulement si l'attaquant est vivant et devant vous.");
            }
            case "plastron_glouton" -> {
                summary = "Un plastron qui rend les repas du donjon plus efficaces.";
                stats = arr("Protection : 15 %", "Attaque : +40 %", "Consommation : instantanée");
                details = list("Manger et boire les consommables du donjon : instantané.",
                    "Soins des aliments du donjon ×2.",
                    "Durée des bières et de l'eau bénite ×2.");
            }
            case "cape_du_voyageur" -> {
                summary = "Une cape légère qui permet de planer.";
                stats = arr("Protection : 18 %", "Attaque : +70 %", "Dégâts de chute : annulés");
                details = list("En l'air : SHIFT pour plonger rapidement au sol.",
                    "En l'air : maintenir ESPACE pour descendre très lentement.");
            }
            case "jambiere_voyageur" -> {
                summary = "Des jambières légères qui s'éveillent près de la mort.";
                stats = arr("Protection : 13 %", "Attaque : +65 %", "Sous 20 % de vie : vitesse +50 %, force +50 %");
                details = list("Le bonus s'active à 20 % de vie ou moins.",
                    "La force se cumule avec celle de la Dent de loup.");
            }
            case "jambiere_chasseur" -> {
                summary = "Des jambières de chasseur qui permettent de se terrer.";
                stats = arr("Protection : 17 %", "Attaque : +80 %", "Activation : 2 s d'accroupissement");
                details = list("S'accroupir pendant 2 s active la posture.",
                    "Tant qu'elle est active : tous les dégâts sont annulés et vous ne pouvez plus attaquer.",
                    "Les monstres ordinaires perdent leur cible ; les boss et miniboss restent insensibles.",
                    "Se relever impose 2 s avant de pouvoir réactiver la posture.");
            }
            case "bottes_sept_lieues" -> {
                summary = "Des bottes légendaires qui rendent très rapide.";
                stats = arr("Protection : 7 %", "Attaque : +30 %", "Vitesse : +100 %");
            }
            case "bottes_apollon" -> {
                summary = "Des bottes légères qui permettent un double saut.";
                stats = arr("Protection : 9 %", "Attaque : +40 %", "Dégâts de chute : annulés", "Double saut : oui");
                details = list("Appuyez sur ESPACE en l'air pour un double saut.",
                    "Le double saut est validé par le serveur (utilisable en multi).");
            }
            case "couronne_gobeline" -> {
                summary = "La couronne en or du Roi Gobelin.";
                stats = arr("Protection : 8 %", "Gobelins pacifiés : oui", "Denier : 25 % par ennemi vaincu");
                details = list("Les gobelins ordinaires, lanceurs et Grands Gobelins ne vous attaquent plus.",
                    "Le Roi Gobelin reste insensible à la couronne.",
                    "Les ennemis vaincus par le porteur ont 25 % de chance de lâcher un denier.");
            }

            // ---------------- Objets et consommables ----------------
            case "sac" -> {
                summary = "Un sac de quatre emplacements.";
                details = list("Son contenu est conservé à la mort.", "Clic droit : ouvrir le sac.");
            }
            case "bout_tissu" -> {
                summary = "Un lambeau arraché au Cyclope.";
                details = list("À utiliser sur le Cyclope vaincu pour obtenir une récompense.",
                    "Le Cyclope peut donner quatre récompenses au total.");
            }
            case "fiole" -> {
                summary = "Une fiole vide.";
                details = list("Peut être remplie à une source d'eau.",
                    "Devient une fiole d'eau bénite près d'une fontaine.");
            }
            case "fiole_benite" -> {
                summary = "Une eau bénite qui régénère petit à petit.";
                stats = arr("Soin : 0,5 cœur/s pendant 8 s");
                details = list("Chaque fiole active soigne séparément des autres.",
                    "Rend une fiole vide une fois bue.");
            }
            case "pomme_rouge" -> {
                summary = "Une pomme rouge.";
                stats = arr("Soin : 0,5 cœur");
            }
            case "patate_douce" -> {
                summary = "Une patate douce nourrissante mais indigeste.";
                stats = arr("Soin : 1 cœur", "Nausée : 10 s");
            }
            case "steack_cru" -> {
                summary = "Un steack cru consistant.";
                stats = arr("Soin : 3 cœurs");
            }
            case "chair_gobelin_crue" -> {
                summary = "Une chair de gobelin crue.";
                stats = arr("Soin : 2 cœurs");
            }
            case "chair_gobelin_cuite" -> {
                summary = "Une chair de gobelin cuite.";
                stats = arr("Soin : 5 cœurs");
            }
            case "chope_biere" -> {
                summary = "Une chope vide laissée après une bière.";
                details = list("Rendue automatiquement après avoir bu une bière.");
            }
            case "biere_brune" -> {
                summary = "Une bière périmée, forte mais nauséeuse.";
                stats = arr("Force : +50 % pendant 20 s", "Nausée : 20 s");
            }
            case "biere_viking" -> {
                summary = "La bière des Vikings.";
                stats = arr("Force : +150 % pendant 30 s");
            }
            case "coeur" -> {
                summary = "Un cœur mystique qui augmente la vie maximale.";
                stats = arr("PV max : +1 cœur (permanent)");
                details = list("Clic droit : consommer le cœur.", "Le bonus est conservé hors du donjon.");
            }
            case "ancre" -> {
                summary = "Une ancre de puits qui sert aussi de grappin.";
                stats = arr("Grappin : 17 blocs", "Traversée : 0,5 cœur", "Immunité : 0,5 s");
                details = list("Clic droit sur l'eau d'un puits : définit le point de réapparition.",
                    "Clic gauche sur un mur, un plafond ou une entité : tire le joueur vers la cible.",
                    "Traverser une entité infligera 0,5 cœur et vous rend immunisé 0,5 s contre elle.",
                    "Poser l'ancre réinitialise l'absorption des pièces d'armure lourde portées.");
            }
            case "idole_du_bonheur" -> {
                summary = "Une idole qui peut annuler une attaque.";
                stats = arr("Annulation : 25 %", "Recul : rayon de 3 blocs");
                details = list("Fonctionne en main droite ou gauche.",
                    "Quand l'attaque est annulée, l'attaquant, le joueur et les créatures à 3 blocs sont repoussés.",
                    "N'agit pas contre les dégâts sans attaquant vivant.");
            }
            case "totem_immortalite" -> {
                summary = "Un totem qui vous protège de la mort.";
                details = list("Fonctionne comme un totem d'immortalité vanilla.");
            }
            case "syrinx_oublie" -> {
                summary = "Une flûte mystérieuse.";
                details = list("Clic droit : joue des notes aléatoires.");
            }
            case "compas_repare" -> {
                summary = "Un compas réparé.";
                details = list("Pointe vers le centre du puits le plus proche sur le même étage.");
            }
            case "cle" -> {
                summary = "Une clé ancienne.";
                details = list("Ouvre les portes en fer du donjon.");
            }
            case "cle_blanche" -> {
                summary = "Une clé blanche immaculée.";
                details = list("Réservée à la porte pale du jardin.", "N'ouvre pas les portes en fer.");
            }
            case "conseil" -> {
                summary = "Un précieux conseil de Gaspard.";
                details = list("Sert d'icône dans la boutique de Gaspard.");
            }
            case "carte_du_donjon" -> {
                summary = "La carte du donjon.";
                details = list("Clic droit : ouvrir la carte.",
                    "Les puits découverts permettent de voyager.");
            }
            case "rune_sombre", "rune_glace" -> {
                summary = "Une rune à appliquer sur une baguette.";
                details = list("Glissez-la sur une baguette dans l'inventaire.",
                    "Une rune déjà présente n'est pas consommée.",
                    "La baguette prend immédiatement la forme correspondante.");
            }
            case "anneau_sang" -> {
                summary = "Un anneau qui amplifie les dégâts au prix du risque.";
                stats = arr("Dégâts infligés : ×2,5", "Dégâts subis : ×2");
                details = list("Fonctionne en main droite ou gauche.");
            }
            case "dent_de_loup" -> {
                summary = "Une dent qui révèle les forces et les faibles.";
                stats = arr("Force : +50 % sous 20 % de vie", "Surligne les ennemis sous 40 % de vie à 10 blocs");
                details = list("Fonctionne en main droite ou gauche.",
                    "Le bonus de force se cumule avec la Jambière du voyageur.",
                    "Le surlignage est suivi par joueur.");
            }
            case "oeuf_gobelin_1" -> {
                summary = "Un œuf de gobelin.";
                details = list("Clic droit : fait apparaître un gobelin.");
            }
            case "oeuf_gobelin_2", "oeuf_lanceur_gobelin" -> {
                summary = "Un œuf de gobelin lanceur de pierres.";
                details = list("Clic droit : fait apparaître un gobelin lanceur.");
            }
            case "oeuf_ogre" -> {
                summary = "Un œuf de Cyclope.";
                details = list("Clic droit : fait apparaître un Cyclope de test.");
            }
            case "oeuf_zombie" -> {
                summary = "Un œuf de zombie custom.";
                details = list("Clic droit : fait apparaître un zombie custom.");
            }
            default -> {
                // Fallback : ancien lore nettoyé, première ligne = résumé.
                CustomItem item = ModItems.get(id);
                if (item != null && item.lore.length > 0) {
                    List<String> clean = new ArrayList<>();
                    for (String raw : item.lore) {
                        String line = CustomItem.stripFormatting(raw).trim();
                        if (!line.isEmpty()) clean.add(line);
                    }
                    if (!clean.isEmpty()) summary = clean.remove(0);
                    List<String> statLines = new ArrayList<>();
                    List<String> detailLines = new ArrayList<>();
                    for (String line : clean) {
                        if (line.contains("Protection") || line.contains("Attaque") || line.contains("Dégâts")
                            || line.contains("Portée") || line.contains("Soin")) statLines.add(line);
                        else detailLines.add(line);
                    }
                    stats = statLines.toArray(String[]::new);
                    details = detailLines;
                }
            }
        }

        if (summary == null) summary = "Un objet du donjon.";
        return new Content(title, summary, List.of(stats), List.copyOf(details));
    }

    private static Content fleche(ItemStack stack, String title) {
        int level = FlecheComboData.isSangActive(stack) ? FlecheComboData.getSangLevel(stack) : 0;
        if (level == 2) {
            return new Content(title,
                "Une flèche devenue mortelle, réservée à l'Arc du héros.",
                List.of("Arc du héros : 7 cœurs", "Effet : Wither II pendant 3 s", "Mêlée : 1 cœur"),
                List.of("Les flèches Sang II traversent les ennemis.",
                    "Un coup de mêlée applique aussi Wither II.",
                    "Dure 5 s ; la visée met le timer en pause."));
        }
        if (level == 1) {
            return new Content(title,
                "Une flèche chargée de sang, réservée à l'Arc du héros.",
                List.of("Arc du héros : 5 cœurs", "Mêlée : 1 cœur"),
                List.of("Un coup de mêlée fatal la fait passer en Sang II.",
                    "Dure 10 s ; la visée met le timer en pause."));
        }
        return new Content(title,
            "Une flèche custom pour l'Arc du héros.",
            List.of("Arc du héros : 3 cœurs", "Mêlée : 0,5 cœur"),
            List.of("3 coups de mêlée en moins de 2 s : la flèche passe en Sang I (10 s).",
                "Sang I : 5 cœurs à l'arc ; un coup fatal en mêlée la passe en Sang II (5 s).",
                "Sang II : 7 cœurs à l'arc et Wither II pendant 3 s.",
                "Tirées par un arc vanilla, elles gardent ses dégâts variables.",
                "Utilisable aussi au corps à corps."));
    }

    private static Content baguette(String id, String title) {
        if ("baguette_sombre".equals(id)) {
            return new Content(title,
                "Une baguette des ténèbres qui draine la vie.",
                List.of("Impact : 2 cœurs", "Drain : 0,5 cœur/s pendant 5 s", "Lien : 0,5 cœur par attaque de mêlée"),
                List.of("Clic gauche : tire une boule sombre.",
                    "Le drain ne se cumule pas sur une cible déjà marquée.",
                    "Pendant 5 s, vos attaques de mêlée sur la cible liée vous rendent 0,5 cœur.",
                    "Clic droit : change de forme."));
        }
        if ("baguette_glace".equals(id)) {
            return new Content(title,
                "Une baguette gelée qui ralentit et gèle.",
                List.of("Impact : 1 cœur", "Gel : 0,5 cœur/s pendant 5 s", "Slowness : 5 s"),
                List.of("Clic gauche : tire une boule de glace.",
                    "Si la cible est déjà ralentie, la boule ne fait rien.",
                    "Clic droit : change de forme."));
        }
        return new Content(title,
            "Une baguette enflammée qui brûle ses cibles.",
            List.of("Impact : 0,5 cœur", "Brûlure : 2,5 s"),
            List.of("Clic gauche : tire une boule de feu.",
                "Si la cible brûle déjà, la boule ne relance rien.",
                "Clic droit : change de forme."));
    }

    private static String resolveId(ItemStack stack) {
        var id = CustomItemName.idOf(stack);
        if (id != null) {
            return "dungeonmod".equals(id.getNamespace()) ? id.getPath() : null;
        }
        // Anciens stacks sans composant : on retrouve l'item par son nom.
        for (CustomItem item : ModItems.getAll()) {
            if (item.matches(stack)) return item.id;
        }
        return null;
    }

    private static String displayTitle(ItemStack stack, String id) {
        String name = CustomItem.stripFormatting(CustomItemName.nameOf(stack)).trim();
        if (!name.isEmpty()) return name;
        CustomItem item = ModItems.get(id);
        return item != null ? item.plainDisplayName : id;
    }

    private static String[] arr(String... values) { return values; }
    private static List<String> list(String... values) { return new ArrayList<>(List.of(values)); }
}
