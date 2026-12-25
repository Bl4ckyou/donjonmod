package com.dungeonmod.screen;

import com.dungeonmod.network.SellPayload;
import com.dungeonmod.shop.SellTradeRegistry;
import com.dungeonmod.shop.SellTradeRegistry.SellOffer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.util.List;

import static com.dungeonmod.screen.ShopTextures.*;

/** Onglet « Troc » du marchand : offres prédéfinies, offre personnalisée et sélection de récompense. */
final class ShopSellTab {

    private static final int ROW_HEIGHT = 22;
    private static final int MAX_VISIBLE_REWARD_ROWS = 7;

    private final ShopScreen screen;
    private final ShopScreenHandler handler;

    private List<SellOffer> premadeOffers = List.of();
    private SellOffer customOffer = null;
    private SellOffer selectedSellReward = null;
    private int selectedOfferRow = -1;
    private boolean showingRewards = false;
    private int rewardScrollOffset = 0;

    ShopSellTab(ShopScreen screen, ShopScreenHandler handler) {
        this.screen = screen;
        this.handler = handler;
    }

    // ===================== État =====================

    void configure(String npcId) {
        premadeOffers = SellTradeRegistry.getOffers(npcId);
    }

    boolean hasPremadeOffers() {
        return !premadeOffers.isEmpty();
    }

    boolean isShowingRewards() {
        return showingRewards;
    }

    void onFirstTick() {
        if (!premadeOffers.isEmpty()) {
            selectedOfferRow = -1;
            switchToOffer(0);
        }
    }

    void tick() {
        if (customOffer == null || selectedOfferRow < premadeOffers.size()) return;
        ItemStack deposit = handler.getSlot(0).getStack();
        if (deposit.isEmpty()) { customOffer = null; return; }
        ItemStack reward = selectedSellReward != null ? selectedSellReward.rewardItem().copy() : ItemStack.EMPTY;
        customOffer = new SellOffer(List.of(deposit.copy()), 1, reward, 1);
    }

    private boolean isPremadeSelected() {
        return selectedOfferRow >= 0 && selectedOfferRow < premadeOffers.size();
    }

    private boolean hasItemInInventory(ItemStack target) {
        PlayerEntity player = screen.player();
        if (player == null) return false;
        for (int i = 0; i < player.getInventory().size(); i++) {
            ItemStack s = player.getInventory().getStack(i);
            if (!s.isEmpty() && ItemStack.areItemsAndComponentsEqual(s, target)) return true;
        }
        return false;
    }

    private boolean isPremadeItemAvailable(SellOffer offer) {
        return screen.player() != null && !offer.requiredItems().isEmpty()
            && hasItemInInventory(offer.requiredItems().get(0));
    }

    private boolean isPremadeInputAvailable() {
        if (!isPremadeSelected()) return false;
        var reqs = premadeOffers.get(selectedOfferRow).requiredItems();
        return screen.player() != null && !reqs.isEmpty() && hasItemInInventory(reqs.get(0));
    }

    private boolean canSell() {
        if (selectedSellReward == null) return false;
        if (isPremadeSelected()) return isPremadeInputAvailable();
        ItemStack deposit = handler.getSlot(0).getStack();
        return !deposit.isEmpty() && SellTradeRegistry.isItemAccepted(handler.npcId, deposit);
    }

    private void switchToOffer(int newIdx) {
        if (newIdx == selectedOfferRow) return;
        selectedOfferRow = newIdx;
        selectedSellReward = null;
        handler.lockDeposit = isPremadeSelected();
        if (isPremadeSelected()) {
            selectedSellReward = premadeOffers.get(newIdx);
        }
    }

    private ItemStack selectedDepositStack() {
        if (isPremadeSelected()) {
            var reqs = premadeOffers.get(selectedOfferRow).requiredItems();
            return reqs.isEmpty() ? ItemStack.EMPTY : reqs.get(0);
        }
        return handler.getSlot(0).getStack();
    }

    // ===================== Rendu =====================

    private static void drawScaledText(DrawContext context, net.minecraft.client.font.TextRenderer textRenderer,
                                       String text, int x, int y, float scale) {
        context.getMatrices().push();
        context.getMatrices().translate(x, y, 0);
        context.getMatrices().scale(scale, scale, 1.0f);
        context.drawText(textRenderer, text, 0, 0, 0x000000, false);
        context.getMatrices().pop();
    }

    void render(DrawContext context, int x, int y, int width, int height, int mouseX, int mouseY) {
        var textRenderer = screen.textRenderer();
        var player = screen.player();

        int rowY = y + 20;

        // Séparateur « offre de [NPC] »
        context.drawTexture(RenderLayer::getGuiTextured, SELL_ENTRE_2, x + 5, rowY, 0, 0, 88, 10, 88, 10);
        String npcName = handler.npcName.isEmpty() ? "PNJ" : handler.npcName;
        drawScaledText(context, textRenderer, "offre de " + npcName, x + 9, rowY + 2, 0.75f);
        rowY += 12;

        // Offres prédéfinies
        for (int i = 0; i < premadeOffers.size(); i++) {
            var offer = premadeOffers.get(i);
            ItemStack in = offer.requiredItems().get(0);
            ItemStack out = offer.rewardItem();
            boolean canOffer = isPremadeItemAvailable(offer);
            context.drawTexture(RenderLayer::getGuiTextured, canOffer ? TRADE_ROW_BG : TRADE_ROW_BG_DISABLED,
                x + 5, rowY, 0f, 0f, 87, ROW_HEIGHT, 87, ROW_HEIGHT);
            if (i == selectedOfferRow) {
                context.drawTexture(RenderLayer::getGuiTextured, TRADE_ROW_BG_SELECTED,
                    x + 5, rowY, 0f, 0f, 87, ROW_HEIGHT, 87, ROW_HEIGHT);
            }
            context.drawItem(in, x + 22, rowY + 3);
            context.drawStackOverlay(textRenderer, in, x + 22, rowY + 3);
            context.drawGuiTexture(RenderLayer::getGuiTextured, canOffer ? TRADE_ARROW : TRADE_ARROW_MISSING,
                x + 40, rowY + 4, ARROW_W, ARROW_H);
            context.drawItem(out, x + 65, rowY + 3);
            context.drawStackOverlay(textRenderer, out, x + 65, rowY + 3);
            rowY += ROW_HEIGHT;
        }

        // Séparateur « offres supplémentaires »
        context.drawTexture(RenderLayer::getGuiTextured, SELL_ENTRE_2, x + 5, rowY + 2, 0f, 0f, 88, 10, 88, 10);
        drawScaledText(context, textRenderer, "offres supplémentaires", x + 9, rowY + 4, 0.75f);
        rowY += 14;

        // Offre personnalisée (ou bouton de création)
        if (customOffer != null) {
            int absIdx = premadeOffers.size();
            ItemStack in = customOffer.requiredItems().isEmpty() ? ItemStack.EMPTY : customOffer.requiredItems().get(0);
            ItemStack out = customOffer.rewardItem();
            context.drawTexture(RenderLayer::getGuiTextured, TRADE_ROW_BG, x + 5, rowY, 0f, 0f, 87, ROW_HEIGHT, 87, ROW_HEIGHT);
            if (absIdx == selectedOfferRow) {
                context.drawTexture(RenderLayer::getGuiTextured, TRADE_ROW_BG_SELECTED, x + 5, rowY, 0f, 0f, 87, ROW_HEIGHT, 87, ROW_HEIGHT);
            }
            context.drawItem(in, x + 12, rowY + 3);
            context.drawStackOverlay(textRenderer, in, x + 12, rowY + 3);
            context.drawGuiTexture(RenderLayer::getGuiTextured, TRADE_ARROW, x + 30, rowY + 4, ARROW_W, ARROW_H);
            context.drawItem(out, x + 55, rowY + 3);
            context.drawStackOverlay(textRenderer, out, x + 55, rowY + 3);
            context.drawTexture(RenderLayer::getGuiTextured, CROIX, x + 71, rowY + 1, 0f, 0f, 20, 20, 20, 20);
        } else {
            int btnOffreY = rowY + 4;
            context.drawTexture(RenderLayer::getGuiTextured, TRADE_SON_OFFRE, x + 5, btnOffreY - 4, 0f, 0f, 87, ROW_HEIGHT, 87, ROW_HEIGHT);
            drawScaledText(context, textRenderer, "créer une offre +", x + 15, btnOffreY, 0.75f);
        }

        // Section de droite : dépôt et récompense
        int sx = x + SELL_SLOT_X, sy = y + SELL_SLOT_Y;
        int rx = x + SELL_REWARD_X;

        context.drawText(textRenderer, "§0mon offre", sx + (SELL_SLOT_SIZE - textRenderer.getWidth("mon offre")) / 2, sy - 10, 0x7C7C7C, false);
        boolean canArrow = true;
        if (isPremadeSelected()) {
            var reqs = premadeOffers.get(selectedOfferRow).requiredItems();
            canArrow = selectedSellReward != null && !reqs.isEmpty() && player != null && hasItemInInventory(reqs.get(0));
        }
        context.drawGuiTexture(RenderLayer::getGuiTextured, canArrow ? TRADE_ARROW : TRADE_ARROW_MISSING, sx + SELL_SLOT_SIZE + 4, sy + 6, ARROW_W, ARROW_H);
        context.drawText(textRenderer, "§0son offre", rx + (SELL_SLOT_SIZE - textRenderer.getWidth("son offre")) / 2, sy - 10, 0x7C7C7C, false);

        context.getMatrices().push();
        context.getMatrices().translate(rx, sy, 0);
        context.getMatrices().scale(1.5f, 1.5f, 1.0f);
        context.drawGuiTexture(RenderLayer::getGuiTextured, SLOT, 0, 0, 18, 18);
        context.getMatrices().pop();
        if (selectedSellReward != null) {
            context.getMatrices().push();
            context.getMatrices().translate(rx + SELL_SLOT_SIZE / 2, sy + SELL_SLOT_SIZE / 2, 0);
            context.getMatrices().scale(1.5f, 1.5f, 1.0f);
            context.drawItemWithoutEntity(selectedSellReward.rewardItem(), -8, -8);
            context.getMatrices().pop();
        }

        int pressOff = screen.pressOffset();
        int bx = x + SELL_BUTTON_X;
        int by = y + SELL_BUTTON_Y;
        context.getMatrices().push();
        context.getMatrices().translate(bx + pressOff, by + pressOff, 0);
        context.getMatrices().scale(1.5f, 1.5f, 1.0f);
        context.drawTexture(RenderLayer::getGuiTextured, canSell() ? BTN_SELL : BTN_SELL_GRAY, 0, 0, 0f, 0f, 20, 11, 20, 11);
        context.getMatrices().pop();
    }

    /** Redessine le slot de dépôt et son item par-dessus le slot vanilla (27×27 au lieu de 18×18). */
    void renderDepositSlotOverlay(DrawContext context, int x, int y) {
        int sx = x + SELL_SLOT_X, sy = y + SELL_SLOT_Y;
        context.getMatrices().push();
        context.getMatrices().translate(sx, sy, 0);
        context.getMatrices().scale(1.5f, 1.5f, 1.0f);
        context.drawGuiTexture(RenderLayer::getGuiTextured, SLOT, 0, 0, 18, 18);
        context.getMatrices().pop();
        ItemStack depositStack = selectedDepositStack();
        if (!depositStack.isEmpty()) {
            context.getMatrices().push();
            context.getMatrices().translate(sx + SELL_SLOT_SIZE / 2, sy + SELL_SLOT_SIZE / 2, 0);
            context.getMatrices().scale(1.5f, 1.5f, 1.0f);
            context.drawItemWithoutEntity(depositStack, -8, -8);
            context.getMatrices().pop();
        }
    }

    void renderRewardOverlay(DrawContext context, int width, int height, int mouseX, int mouseY) {
        if (!showingRewards) return;
        var textRenderer = screen.textRenderer();
        var offers = premadeOffers;
        int ox = (width - 176) / 2;
        int oy = (height - 176) / 2;
        context.fill(0, 0, width, height, 0xAA000000);
        context.drawTexture(RenderLayer::getGuiTextured, OVERLAY_BG, ox, oy, 0, 0, 176, 176, 176, 176);
        context.drawText(textRenderer, "§0Offre de " + handler.npcName, ox + 8, oy + 5, 0x3C3C3C, false);
        int rowW = 156, rowH = 21;
        int visibleRows = Math.min(offers.size(), MAX_VISIBLE_REWARD_ROWS);
        for (int i = 0; i < visibleRows; i++) {
            int idx = i + rewardScrollOffset;
            if (idx >= offers.size()) break;
            var offer = offers.get(idx);
            int oy2 = oy + 20 + i * rowH;
            context.drawTexture(RenderLayer::getGuiTextured, OVERLAY_ROW, ox + 7, oy2, 0, 0, rowW, rowH, rowW, rowH);
            boolean hovered = mouseX >= ox + 5 && mouseX < ox + 5 + rowW && mouseY >= oy2 && mouseY < oy2 + rowH;
            if (hovered) context.fill(ox + 5, oy2, ox + 5 + rowW, oy2 + rowH, 0x44FFFFFF);
            context.drawItem(offer.rewardItem(), ox + 10, oy2 + 2);
            context.drawStackOverlay(textRenderer, offer.rewardItem(), ox + 10, oy2 + 2);
            String label = offer.rewardCount() + "x " + offer.rewardItem().getName().getString();
            context.drawText(textRenderer, label, ox + 32, oy2 + 4, 0x3C3C3C, false);
        }
        int totalRows = offers.size();
        if (totalRows > MAX_VISIBLE_REWARD_ROWS) {
            int sbX = ox + 168;
            int sbY = oy + 18;
            int sbH = MAX_VISIBLE_REWARD_ROWS * rowH;
            int thumbH = Math.max(12, sbH * MAX_VISIBLE_REWARD_ROWS / totalRows);
            int thumbY = sbY + (sbH - thumbH) * rewardScrollOffset / (totalRows - MAX_VISIBLE_REWARD_ROWS);
            context.fill(sbX, sbY, sbX + 4, sbY + sbH, 0xFF444444);
            context.fill(sbX, thumbY, sbX + 4, thumbY + thumbH, 0xFFAAAAAA);
        }
    }

    /** @return true si un tooltip a été affiché. */
    boolean renderTooltips(DrawContext context, int mouseX, int mouseY, int x, int y) {
        int rowY = y + 32;
        for (int i = 0; i < premadeOffers.size(); i++) {
            boolean overIn = mouseX >= x + 20 && mouseX < x + 38 && mouseY >= rowY + 2 && mouseY < rowY + 18;
            boolean overOut = mouseX >= x + 63 && mouseX < x + 81 && mouseY >= rowY + 2 && mouseY < rowY + 18;
            if (overIn || overOut) {
                var offer = premadeOffers.get(i);
                ItemStack stack = overIn ? offer.requiredItems().get(0) : offer.rewardItem();
                context.drawItemTooltip(screen.textRenderer(), stack, mouseX, mouseY);
                return true;
            }
            rowY += ROW_HEIGHT;
        }
        rowY += 14;
        if (customOffer != null) {
            boolean overIn = mouseX >= x + 12 && mouseX < x + 30 && mouseY >= rowY + 2 && mouseY < rowY + 18;
            boolean overOut = mouseX >= x + 55 && mouseX < x + 73 && mouseY >= rowY + 2 && mouseY < rowY + 18;
            if (overIn || overOut) {
                ItemStack stack = overIn
                    ? (customOffer.requiredItems().isEmpty() ? ItemStack.EMPTY : customOffer.requiredItems().get(0))
                    : customOffer.rewardItem();
                if (!stack.isEmpty()) context.drawItemTooltip(screen.textRenderer(), stack, mouseX, mouseY);
                return true;
            }
        }

        // Slot de dépôt
        int depX = x + SELL_SLOT_X, depY = y + SELL_SLOT_Y;
        if (mouseX >= depX && mouseX < depX + SELL_SLOT_SIZE && mouseY >= depY && mouseY < depY + SELL_SLOT_SIZE) {
            ItemStack depStack = selectedDepositStack();
            if (!depStack.isEmpty()) context.drawItemTooltip(screen.textRenderer(), depStack, mouseX, mouseY);
            return true;
        }
        // Slot de récompense
        int rewardX = x + SELL_REWARD_X, rewardY = y + SELL_SLOT_Y;
        if (selectedSellReward != null && mouseX >= rewardX && mouseX < rewardX + SELL_SLOT_SIZE
            && mouseY >= rewardY && mouseY < rewardY + SELL_SLOT_SIZE) {
            context.drawItemTooltip(screen.textRenderer(), selectedSellReward.rewardItem(), mouseX, mouseY);
            return true;
        }
        // Bouton de vente
        int btnX = x + SELL_BUTTON_X, btnY = y + SELL_BUTTON_Y;
        if (mouseX >= btnX && mouseX < btnX + 30 && mouseY >= btnY && mouseY < btnY + 16) {
            Text tip;
            if (isPremadeSelected()) {
                ItemStack reqItem = premadeOffers.get(selectedOfferRow).requiredItems().get(0);
                if (!hasItemInInventory(reqItem)) {
                    tip = Text.literal("§cVous ne possédez pas de " + reqItem.getName().getString());
                } else if (selectedSellReward == null) {
                    tip = Text.literal("§cSélectionnez une récompense");
                } else {
                    tip = Text.literal("§aTroc possible");
                }
            } else {
                ItemStack dep = handler.getSlot(0).getStack();
                boolean accepted = !dep.isEmpty() && SellTradeRegistry.isItemAccepted(handler.npcId, dep);
                if (accepted && selectedSellReward != null) {
                    tip = Text.literal("§aTroc possible");
                } else if (!dep.isEmpty() && !accepted) {
                    tip = Text.literal("§cItem non accepté par " + handler.npcName);
                } else if (dep.isEmpty()) {
                    tip = Text.literal("§cDéposez un item accepté");
                } else {
                    tip = Text.literal("§cSélectionnez une récompense");
                }
            }
            context.drawTooltip(screen.textRenderer(), tip, mouseX, mouseY);
            return true;
        }
        return true;
    }

    // ===================== Interactions =====================

    boolean mouseScrolled(double verticalAmount) {
        if (showingRewards) {
            int maxOffset = Math.max(0, premadeOffers.size() - MAX_VISIBLE_REWARD_ROWS);
            if (verticalAmount > 0) rewardScrollOffset = Math.max(0, rewardScrollOffset - 1);
            else if (verticalAmount < 0) rewardScrollOffset = Math.min(maxOffset, rewardScrollOffset + 1);
            return true;
        }
        return true; // le panneau de troc consomme le scroll
    }

    /**
     * Gère les clics de l'onglet troc (overlay de récompenses puis panneau).
     * @return true si le clic a été consommé.
     */
    boolean mouseClicked(double mouseX, double mouseY, int button, int width, int height) {
        if (showingRewards) {
            int ox = (width - 176) / 2;
            int oy = (height - 176) / 2;
            var offers = premadeOffers;
            int rowW = 156, rowH = 21;
            int visibleRows = Math.min(offers.size(), MAX_VISIBLE_REWARD_ROWS);
            for (int i = 0; i < visibleRows; i++) {
                int idx = i + rewardScrollOffset;
                if (idx >= offers.size()) break;
                int oy2 = oy + 20 + i * rowH;
                if (mouseX >= ox + 7 && mouseX < ox + 7 + rowW && mouseY >= oy2 && mouseY < oy2 + rowH) {
                    selectedSellReward = offers.get(idx);
                    showingRewards = false;
                    return true;
                }
            }
            showingRewards = false;
            return true;
        }
        if (button != 0) return false;

        int x = (width - BG_W) / 2;
        int y = (height - BG_H) / 2;
        int rowY = y + 32;

        for (int i = 0; i < premadeOffers.size(); i++) {
            if (mouseX >= x + 5 && mouseX < x + 92 && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT) {
                switchToOffer(i);
                return true;
            }
            rowY += ROW_HEIGHT;
        }
        rowY += 14;

        if (customOffer != null) {
            int absIdx = premadeOffers.size();
            if (mouseX >= x + 71 && mouseX < x + 91 && mouseY >= rowY + 1 && mouseY < rowY + 21) {
                // Le serveur rend l'item du slot de dépôt (ne pas le dupliquer côté client).
                handler.getSlot(0).setStack(ItemStack.EMPTY);
                ClientPlayNetworking.send(new SellPayload(handler.syncId, -2));
                customOffer = null;
                if (selectedOfferRow == absIdx) switchToOffer(0);
                return true;
            }
            if (mouseX >= x + 5 && mouseX < x + 92 && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT) {
                switchToOffer(absIdx);
                return true;
            }
        } else {
            int btnOffreY = rowY + 4;
            if (mouseX >= x + 5 && mouseX < x + 92 && mouseY >= btnOffreY && mouseY < btnOffreY + ROW_HEIGHT) {
                customOffer = new SellOffer(List.of(), 1, ItemStack.EMPTY, 1);
                switchToOffer(premadeOffers.size());
                return true;
            }
        }

        // Slot de récompense : ouvre l'overlay (uniquement pour l'offre personnalisée)
        int sx = x + SELL_SLOT_X, sy = y + SELL_SLOT_Y;
        int rewardX = x + SELL_REWARD_X;
        if (mouseX >= rewardX && mouseX < rewardX + SELL_SLOT_SIZE && mouseY >= sy && mouseY < sy + SELL_SLOT_SIZE) {
            if (!isPremadeSelected()) showingRewards = true;
            return true;
        }

        // Bouton de vente
        if (canSell()
            && mouseX >= x + SELL_BUTTON_X && mouseX < x + SELL_BUTTON_X + 30
            && mouseY >= y + SELL_BUTTON_Y && mouseY < y + SELL_BUTTON_Y + 16) {
            screen.triggerPress();
            if (isPremadeSelected()) {
                ClientPlayNetworking.send(new SellPayload(handler.syncId, selectedOfferRow));
                // Déverrouille le slot de dépôt pour le troc sur mesure (sinon
                // lockDeposit restait true après une offre prédéfinie).
                selectedOfferRow = -1;
                handler.lockDeposit = false;
            } else {
                ClientPlayNetworking.send(new SellPayload(handler.syncId, -1));
                handler.getSlot(0).setStack(ItemStack.EMPTY);
                customOffer = null;
            }
            selectedSellReward = null;
            return true;
        }

        // Seul le slot de dépôt est verrouillé par lockDeposit ; les clics d'inventaire restent autorisés.
        return false;
    }
}
