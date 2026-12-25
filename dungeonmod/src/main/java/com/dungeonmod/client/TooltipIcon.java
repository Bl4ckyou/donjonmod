package com.dungeonmod.client;

import net.minecraft.client.gui.DrawContext;

/**
 * Icônes pixel-art du tooltip (hauteur 8 px, largeur adaptée par icône),
 * dessinées en pixels nets dans la palette parchemin/or/sombre de la DA.
 * Les marqueurs {@code {NOM}} sont insérés dans les textes par {@link #decorate}.
 */
public enum TooltipIcon {

    // Souris 9×8 symétrique : bouton actif en crème/or vif, reste du corps sombre.
    LMB(
        "..ooooo..",
        ".oHHoddo.",
        "oHGGoBddo",
        "oGGGoBddo",
        "ooooooooo",
        "oBBBBBBdo",
        ".odddddo.",
        "..ooooo.."
    ),
    RMB(
        "..ooooo..",
        ".oddoHHo.",
        "oBddoGGHo",
        "oBddoGGGo",
        "ooooooooo",
        "oBBBBBBdo",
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
        "odddHdddo",
        "oBBBBBBBo",
        ".ooooooo."
    ),
    SPACE(
        ".ooooooooooooo.",
        "oGGGGGGGGGGGGGo",
        "odddddddddddddo",
        "oddHdddddddHddo",
        "oddHHHHHHHHHddo",
        "odddddddddddddo",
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
        "...oRo...",
        "....o...."
    ),
    HEAL(
        "..ooooo..",
        "..oHrHo..",
        "oooRrRooo",
        "oHrRRRRro",
        "oRRRRRRRo",
        "oooRRRooo",
        "..oRRRo..",
        "..ooooo.."
    ),
    SWORD(
        ".......oo",
        "......oHo",
        ".....oHGo",
        ".oo.oHGo.",
        ".oGoHGo..",
        "..oGGo...",
        ".oGoGo...",
        "oo..o...."
    ),
    SHIELD(
        ".ooooooo.",
        "oHHHHHHHo",
        "oHXXXXXHo",
        "oHXBBBXHo",
        "oHXXXXXHo",
        ".oHXXXHo.",
        "..oHHHo..",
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
        "...oGo...",
        "....o...."
    ),
    // Double chevron >> cerclé de noir (vitesse).
    SPEED(
        "oo...oo....",
        "oGo..oGo...",
        ".oGo..oGo..",
        "..oHo..oHo.",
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
        "oooGGGooo",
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
        "..oo...oo..",
        "..........."
    ),
    FLAME(
        "....oo...",
        "...oROo..",
        "..oROORo.",
        ".oROGORo.",
        "oROGGGORo",
        "oROGHGORo",
        ".oROOORo.",
        "..ooooo.."
    ),
    SNOW(
        "...ooo...",
        "..oHIHo..",
        "oooIiIooo",
        "oIIiHiIIo",
        "oooIiIooo",
        "..oIiIo..",
        "...ooo...",
        "........."
    ),
    STUN(
        "...ooo...",
        "..oGHGo..",
        "oooGGGooo",
        "oGGHHHGGo",
        "oooGGGooo",
        "..oGGGo..",
        ".oGo.oGo.",
        ".oo...oo."
    );

    public static final int HEIGHT = 8;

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

    /** Largeur occupée dans la ligne : icône + 1 px d'air. */
    public int advance() {
        return width + 1;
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
        return s;
    }
}
