package com.dungeonmod.client;

import net.minecraft.client.gui.DrawContext;

/**
 * Icônes pixel-art du tooltip : hauteur 7 px comme les capitales/chiffres de
 * la police Minecraft (ligne de base alignée au pixel près), largeur adaptée
 * par icône, dessinées en pixels nets dans la palette parchemin/or/sombre.
 * Les marqueurs {@code {NOM}} sont insérés dans les textes par {@link #decorate}.
 */
public enum TooltipIcon {

    // Souris 9×7 symétrique : bouton actif en crème/or vif, reste du corps sombre.
    LMB(
        "..ooooo..",
        ".oHHoddo.",
        "oGGGoBddo",
        "ooooooooo",
        "oBBBBBBdo",
        ".odddddo.",
        "..ooooo.."
    ),
    RMB(
        "..ooooo..",
        ".oddoHHo.",
        "oBddoGGGo",
        "ooooooooo",
        "odBBBBBBo",
        ".odddddo.",
        "..ooooo.."
    ),
    // Touches clavier 3D (bordure or/bronze, flèche Shift et large barre Espace).
    SHIFT(
        ".ooooooo.",
        "oGGGGGGGo",
        "odddHdddo",
        "oddHHHddo",
        "odHHHHHdo",
        "oBBBBBBBo",
        ".ooooooo."
    ),
    SPACE(
        ".ooooooooooooo.",
        "oGGGGGGGGGGGGGo",
        "odddddddddddddo",
        "oddHdddddddHddo",
        "oddHHHHHHHHHddo",
        "oBBBBBBBBBBBBBo",
        ".ooooooooooooo."
    ),
    HEART(
        ".oo...oo.",
        "oRRo.oRRo",
        "orRRRRRRo",
        "oRrRRRRRo",
        ".oRRRRRo.",
        "..oRRRo..",
        "...ooo..."
    ),
    HEAL(
        "..ooooo..",
        "..oHrHo..",
        "oooRrRooo",
        "oHrRRRRro",
        "oRRRRRRRo",
        "oooRRRooo",
        "..ooooo.."
    ),
    SWORD(
        ".......oo",
        "......oHo",
        ".....oHGo",
        ".oo.oHGo.",
        ".oGoHGo..",
        "..oGGo...",
        ".oGoGo..."
    ),
    SHIELD(
        ".ooooooo.",
        "oHHHHHHHo",
        "oHXXXXXHo",
        "oHXBBBXHo",
        "oHXXXXXHo",
        ".oHXXXHo.",
        "...ooo..."
    ),
    // Cœur doré (symbole universel d'absorption Minecraft).
    ABSORB(
        ".oo...oo.",
        "oGGo.oGGo",
        "oHGGGGGGo",
        "oGHGGGGGo",
        ".oGGGGGo.",
        "..oGGGo..",
        "...ooo..."
    ),
    // Double chevron >> cerclé de noir (vitesse).
    SPEED(
        "oo...oo....",
        "oGo..oGo...",
        ".oGo..oGo..",
        "..oHo..oHo.",
        ".oGo..oGo..",
        "oGo..oGo...",
        "oo...oo...."
    ),
    // Double chevron << cerclé de noir (traction / recul).
    PULL(
        "....oo...oo",
        "...oGo..oGo",
        "..oGo..oGo.",
        ".oHo..oHo..",
        "..oGo..oGo.",
        "...oGo..oGo",
        "....oo...oo"
    ),
    // Flèche montante cerclée de noir (saut).
    JUMP(
        "....o....",
        "...oHo...",
        "..oHHHo..",
        ".oHGGGHo.",
        "oHGGGGGHo",
        "..oGGGo..",
        "..ooooo.."
    ),
    // Flèche de distance <---> (portée).
    RANGE(
        "..oo...oo..",
        ".oHGo.oGHo.",
        "oHGoooooGHo",
        "oGGGGGGGGGo",
        "oGGoooooGGo",
        ".oGo...oGo.",
        "..oo...oo.."
    ),
    FLAME(
        "....oo...",
        "...oROo..",
        "..oROORo.",
        ".oROGORo.",
        "oROGGGORo",
        "oROGHGORo",
        "..ooooo.."
    ),
    SNOW(
        "...ooo...",
        "..oHIHo..",
        "oooIiIooo",
        "oIIiHiIIo",
        "oooIiIooo",
        "..oIiIo..",
        "...ooo..."
    ),
    STUN(
        "...ooo...",
        "..oGHGo..",
        "oooGGGooo",
        "oGGHHHGGo",
        "oooGGGooo",
        "..oGGGo..",
        "..oo.oo.."
    );

    public static final int HEIGHT = 7;

    private final String[] pixels;
    private final int width;

    TooltipIcon(String... pixels) {
        this.pixels = pixels;
        this.width = pixels.length > 0 ? pixels[0].length() : 8;
    }

    public int width() {
        return width;
    }

    public int height() {
        return pixels.length;
    }

    /** Largeur occupée dans la ligne : icône + 2 px d'air pour ne pas coller au texte. */
    public int advance() {
        return width + 2;
    }

    public static TooltipIcon fromToken(String token) {
        if (token == null || token.isEmpty()) return null;
        for (TooltipIcon icon : values()) {
            if (icon.name().equals(token)) return icon;
        }
        return null;
    }

    public void draw(DrawContext context, int x, int y) {
        for (int row = 0; row < pixels.length; row++) {
            String line = pixels[row];
            for (int col = 0; col < line.length(); col++) {
                int color = colorOf(line.charAt(col));
                if (color != 0) context.fill(x + col, y + row, x + col + 1, y + row + 1, color);
            }
        }
    }

    private static int colorOf(char c) {
        return switch (c) {
            case 'o' -> 0xFF160F08; // contour sombre
            case 'X' -> 0xFFF0D3A7; // parchemin clair
            case 'H' -> 0xFFFFF0CF; // reflet clair
            case 'G' -> 0xFFC6A462; // or
            case 'B' -> 0xFF8A7048; // bronze éteint
            case 'd' -> 0xFF4A3820; // creux sombre
            case 'R' -> 0xFFB33527; // rouge sombre
            case 'r' -> 0xFFE06A57; // rouge clair
            case 'O' -> 0xFFE88A2C; // orange flamme
            case 'I' -> 0xFFB8DDE2; // glace claire
            case 'i' -> 0xFF6F9FA8; // glace sombre
            default -> 0;
        };
    }

    /**
     * Remplace les touches et "cœur" par leur icône, et ajoute une icône préfixe
     * devant les stats en conservant le libellé pour éviter toute ambiguïté.
     */
    public static String decorate(String text) {
        if (text == null || text.isEmpty() || text.indexOf('{') >= 0) return text;
        String s = text;

        // Touches : remplacées directement par l'icône.
        s = s.replace("Clic gauche : ", "{LMB} ");
        s = s.replace("Clic gauche", "{LMB}");
        s = s.replace("Clic droit : ", "{RMB} ");
        s = s.replace("Clic droit", "{RMB}");
        s = s.replace("maintenir ESPACE", "maintenir {SPACE}");
        s = s.replace("ESPACE", "{SPACE}");
        s = s.replace("SHIFT", "{SHIFT}");

        // Stats : icône en préfixe + on conserve le libellé pour ne rien confondre.
        s = s.replace("Protection : ", "{SHIELD} Protection : ");
        s = s.replace("Absorption : ", "{ABSORB} Absorption : ");
        s = s.replace("Attaque : ", "{SWORD} Attaque : ");
        s = s.replace("Force : ", "{SWORD} Force : ");
        s = s.replace("Dégâts de chute : ", "{JUMP} Dégâts de chute : ");
        s = s.replace("Dégâts subis : ", "{SHIELD} Dégâts subis : ");
        s = s.replace("Dégâts infligés : ", "{SWORD} Dégâts infligés : ");
        s = s.replace("Dégâts : ", "{SWORD} Dégâts : ");
        s = s.replace("Vitesse : ", "{SPEED} Vitesse : ");
        s = s.replace("Double saut : ", "{JUMP} Double saut : ");
        s = s.replace("Saut : ", "{JUMP} Saut : ");
        s = s.replace("Portée : ", "{RANGE} Portée : ");
        s = s.replace("Traction : ", "{PULL} Traction : ");
        s = s.replace("Recul : ", "{PULL} Recul : ");
        s = s.replace("Parades : ", "{SHIELD} Parades : ");
        s = s.replace("Garde : ", "{SHIELD} Garde : ");
        s = s.replace("Soin : ", "{HEAL} Soin : ");
        s = s.replace("PV max : ", "{HEART} PV max : ");
        s = s.replace("Brûlure : ", "{FLAME} Brûlure : ");
        s = s.replace("Gel : ", "{SNOW} Gel : ");
        s = s.replace("Étourdit ", "{STUN} Étourdit ");

        s = s.replace(" cœurs", "{HEART}");
        s = s.replace(" cœur", "{HEART}");
        // Ligne d'absorption : le cœur rouge de valeur serait redondant avec le
        // cœur doré d'absorption ; on garde le même symbole des deux côtés.
        if (text.contains("Absorption : ")) s = s.replace("{HEART}", "{ABSORB}");
        return s;
    }
}
