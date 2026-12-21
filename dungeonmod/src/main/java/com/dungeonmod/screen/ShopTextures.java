package com.dungeonmod.screen;

import net.minecraft.util.Identifier;

/** Textures et dimensions partagées de l'interface du marchand. */
final class ShopTextures {

    private ShopTextures() {}

    static final Identifier BG = Identifier.ofVanilla("textures/gui/container/villager.png");
    static final Identifier SLOT = Identifier.of("container/slot");
    static final Identifier TRADE_ROW_BG = Identifier.of("dungeonmod", "textures/gui/shop/trade_row.png");
    static final Identifier TRADE_ROW_BG_DISABLED = Identifier.of("dungeonmod", "textures/gui/shop/trade_row_disabled.png");
    static final Identifier TRADE_ROW_BG_SELECTED = Identifier.of("dungeonmod", "textures/gui/shop/trade_row_selected.png");
    static final Identifier BTN_BUY = Identifier.of("dungeonmod", "textures/gui/shop/buy.png");
    static final Identifier BTN_BUY_GRAY = Identifier.of("dungeonmod", "textures/gui/shop/buy_disabled.png");
    static final Identifier MODE_BUY = Identifier.of("dungeonmod", "textures/gui/shop/mode_buy.png");
    static final Identifier MODE_SELL = Identifier.of("dungeonmod", "textures/gui/shop/mode_sell.png");
    static final Identifier MODE_GRAY = Identifier.of("dungeonmod", "textures/gui/shop/mode_off.png");
    static final Identifier MODE_SELECT = Identifier.of("dungeonmod", "textures/gui/shop/mode_selected.png");
    static final Identifier BTN_SELL = Identifier.of("dungeonmod", "textures/gui/shop/sell.png");
    static final Identifier BTN_SELL_GRAY = Identifier.of("dungeonmod", "textures/gui/shop/sell_disabled.png");
    static final Identifier BTN_QTY_MINUS = Identifier.of("dungeonmod", "textures/gui/shop/quantity_minus.png");
    static final Identifier BTN_QTY_PLUS = Identifier.of("dungeonmod", "textures/gui/shop/quantity_plus.png");
    static final Identifier ICON_COUT = Identifier.of("dungeonmod", "textures/gui/shop/cost_icon.png");
    static final Identifier OVERLAY_BG = Identifier.of("dungeonmod", "textures/gui/shop/sell_overlay.png");
    static final Identifier OVERLAY_ROW = Identifier.of("dungeonmod", "textures/gui/shop/item_row_overlay.png");
    static final Identifier SELL_ENTRE_2 = Identifier.of("dungeonmod", "textures/gui/shop/separator.png");
    static final Identifier TRADE_SON_OFFRE = Identifier.of("dungeonmod", "textures/gui/shop/custom_offer.png");
    static final Identifier CROIX = Identifier.of("dungeonmod", "textures/gui/shop/remove_offer.png");
    static final Identifier BTN_ESCAPE = Identifier.of("dungeonmod", "textures/gui/common/close.png");
    static final Identifier TRADE_ARROW = Identifier.ofVanilla("container/villager/trade_arrow");
    static final Identifier TRADE_ARROW_MISSING = Identifier.ofVanilla("container/villager/trade_arrow_out_of_stock");

    static final int BTN_ECHAP_W = 38;
    static final int BTN_ECHAP_H = 11;
    static final int ARROW_W = 22;
    static final int ARROW_H = 15;
    static final int BG_W = 276;
    static final int BG_H = 168;
    static final int SLOT_LARGE = 54;

    // Géométrie commune du panneau d'achat/vente
    static final int SELL_SLOT_SIZE = 27;
    static final int SELL_SLOT_X = 125;
    static final int SELL_SLOT_Y = 41;
    static final int SELL_REWARD_X = SELL_SLOT_X + SELL_SLOT_SIZE + 30;
    static final int SELL_BUTTON_X = SELL_REWARD_X + SELL_SLOT_SIZE + 10;
    static final int SELL_BUTTON_Y = SELL_SLOT_Y + (SELL_SLOT_SIZE - 11) / 2;
}
