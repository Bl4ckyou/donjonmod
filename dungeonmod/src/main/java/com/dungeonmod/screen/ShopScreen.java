package com.dungeonmod.screen;

import com.dungeonmod.network.BuyPayload;
import com.dungeonmod.network.TradeData;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.List;

import static com.dungeonmod.screen.ShopTextures.*;

public class ShopScreen extends HandledScreen<ShopScreenHandler> {

    private static final int SHRINK_DURATION = 8;
    private static final int MODE_BUTTON_Y = 3;

    private List<TradeData> trades;
    private int selectedTrade = -1;
    private int clickAnimTimer = 0;
    private int rowClickTimer = 0;
    private int buyQuantity = 1;
    private boolean hasQuantitySelector = false;
    private int tradeMode = 0; // 0=BUY, 1=SELL
    private boolean hasBuyMode = true;
    private boolean hasSellMode = false;
    private boolean firstTick = true;

    private int shrinkingIndex = -1;
    private int shrinkTimer = 0;

    private final ShopSellTab sellTab;

    public ShopScreen(ShopScreenHandler handler, PlayerInventory inventory, Text title) {
        super(handler, inventory, title);
        this.backgroundWidth = BG_W;
        this.backgroundHeight = BG_H;
        this.playerInventoryTitleY = -1000;
        this.titleX = 8;
        this.sellTab = new ShopSellTab(this, handler);
    }

    public void setTrades(List<TradeData> trades) {
        this.trades = trades;
    }

    public void setHasQuantitySelector(boolean v) {
        hasQuantitySelector = v;
        if (!v) buyQuantity = 1;
    }

    public void setHasBuyMode(boolean v) { hasBuyMode = v; }

    public void setHasSellMode(boolean v, String npcId) { hasSellMode = v; }

    // ===================== Accès pour ShopSellTab =====================

    PlayerEntity player() {
        return client != null ? client.player : null;
    }

    TextRenderer textRenderer() {
        return this.textRenderer;
    }

    int pressOffset() {
        return clickAnimTimer > 0 ? 1 : 0;
    }

    void triggerPress() {
        clickAnimTimer = 3;
    }

    // ===================== Cycle de vie =====================

    @Override
    protected void init() {
        super.init();
        this.titleX = (BG_W - this.textRenderer.getWidth(this.title)) / 2 + 50;
        if (handler.selectedTrade >= 0 && trades != null && handler.selectedTrade < trades.size()) {
            selectedTrade = handler.selectedTrade;
        }
        if (this.title != null && !this.title.getString().contains("Cyclope")) {
            setHasQuantitySelector(true);
        }
        if (this.handler.npcId != null && !this.handler.npcId.isEmpty()) {
            applyNpcConfig();
        }
    }

    public void applyNpcConfig() {
        setHasBuyMode(this.handler.hasBuyMode);
        setHasSellMode(this.handler.hasSellMode, this.handler.npcId);
        sellTab.configure(this.handler.npcId);
        tradeMode = this.handler.hasSellMode ? 1 : 0;
    }

    @Override
    protected void handledScreenTick() {
        super.handledScreenTick();
        if (clickAnimTimer > 0) clickAnimTimer--;
        if (rowClickTimer > 0) rowClickTimer--;
        if (firstTick) {
            firstTick = false;
            if (tradeMode == 1 && hasSellMode && sellTab.hasPremadeOffers()) {
                sellTab.onFirstTick();
            }
        }
        if (tradeMode == 1 && hasSellMode) {
            sellTab.tick();
        }
        // Auto-update custom offer when deposit/reward changes
        if (shrinkingIndex >= 0) {
            shrinkTimer--;
            if (shrinkTimer <= 0) {
                trades.remove(shrinkingIndex);
                shrinkingIndex = -1;
                if (!trades.isEmpty()) {
                    selectedTrade = (int) (Math.random() * trades.size());
                } else {
                    selectedTrade = -1;
                    if (this.client != null) this.client.setScreen(null);
                }
            }
        }
    }

    private boolean canAffordTrade(int index) {
        if (trades == null || index < 0 || index >= trades.size()) return false;
        TradeData td = trades.get(index);
        PlayerEntity player = player();
        if (player == null) return false;
        int needed = td.input().getCount() * buyQuantity;
        int have = 0;
        for (int i = 0; i < player.getInventory().size(); i++) {
            ItemStack s = player.getInventory().getStack(i);
            if (!s.isEmpty() && ItemStack.areItemsAndComponentsEqual(s, td.input())) {
                have += s.getCount();
                if (have >= needed) return true;
            }
        }
        return false;
    }

    private boolean isSellPanelActive() {
        return tradeMode == 1 && hasSellMode;
    }

    // ===================== Rendu =====================

    @Override
    protected void drawBackground(DrawContext context, float delta, int mouseX, int mouseY) {
        int x = (this.width - BG_W) / 2;
        int y = (this.height - BG_H) / 2;

        context.drawTexture(RenderLayer::getGuiTextured, BG, x, y, 0, 0, BG_W, BG_H, 512, 256);

        // Boutons de mode (Achat / Troc)
        int mx = x + 4, my = y + MODE_BUTTON_Y;
        drawModeButton(context, mx, my, "§0Achat", 0);
        drawModeButton(context, mx + 45, my, "§0Troc", 1);

        if (isSellPanelActive()) {
            if (!sellTab.isShowingRewards()) {
                sellTab.render(context, x, y, this.width, this.height, mouseX, mouseY);
            }
            return;
        }

        if (trades == null) return;
        for (int i = 0; i < trades.size(); i++) {
            boolean isShrinking = i == shrinkingIndex;
            float rowScale = isShrinking ? (float) shrinkTimer / SHRINK_DURATION : 1.0f;
            if (isShrinking && rowScale <= 0.01f) continue;

            int tyBase = y + 22 + i * 22;
            int rh = (int) (22 * rowScale);
            int ty = tyBase + (22 - rh);
            if (rh <= 0) continue;

            TradeData td = trades.get(i);
            boolean canAfford = canAffordTrade(i);
            Identifier bgTex = canAfford ? TRADE_ROW_BG : TRADE_ROW_BG_DISABLED;

            context.drawTexture(RenderLayer::getGuiTextured, bgTex, x + 5, ty, 0f, 0f, 87, rh, 87, 22);
            if (i == selectedTrade) {
                context.drawTexture(RenderLayer::getGuiTextured, TRADE_ROW_BG_SELECTED, x + 5, ty, 0f, 0f, 87, rh, 87, 22);
            }
            if (rowClickTimer > 0 && i == selectedTrade) {
                context.fill(x + 5, ty, x + 92, ty + rh, 0x88FFFFFF);
            }

            context.drawItem(td.input(), x + 22, ty + 3);
            context.drawStackOverlay(this.textRenderer, td.input(), x + 22, ty + 3);
            context.drawGuiTexture(RenderLayer::getGuiTextured, canAfford ? TRADE_ARROW : TRADE_ARROW_MISSING, x + 40, ty + 4, ARROW_W, ARROW_H);
            context.drawItem(td.output(), x + 65, ty + 3);
            context.drawStackOverlay(this.textRenderer, td.output(), x + 65, ty + 3);
        }

        if (selectedTrade >= 0 && selectedTrade < trades.size()) {
            drawSelectedTrade(context, x, y);
        }
    }

    private void drawSelectedTrade(DrawContext context, int x, int y) {
        int sx = x + 155;
        int sy = y + 12;
        boolean canAfford = canAffordTrade(selectedTrade);

        context.getMatrices().push();
        context.getMatrices().translate(sx, sy, 0);
        context.getMatrices().scale(3.0f, 3.0f, 1.0f);
        context.drawGuiTexture(RenderLayer::getGuiTextured, SLOT, 0, 0, 18, 18);
        context.getMatrices().pop();

        ItemStack output = trades.get(selectedTrade).output();
        context.getMatrices().push();
        context.getMatrices().translate(sx + SLOT_LARGE / 2, sy + SLOT_LARGE / 2, 0);
        context.getMatrices().scale(3.0f, 3.0f, 1.0f);
        context.drawItemWithoutEntity(output, -8, -8);
        context.getMatrices().pop();

        int bx = sx + SLOT_LARGE + 15;
        int by = sy + (SLOT_LARGE - 5) / 2;
        int pressOff = canAfford ? pressOffset() : 0;
        Identifier btnTex = canAfford ? BTN_BUY : BTN_BUY_GRAY;
        context.getMatrices().push();
        context.getMatrices().translate(bx + pressOff, by + pressOff, 0);
        context.getMatrices().scale(1.5f, 1.5f, 1.0f);
        context.drawTexture(RenderLayer::getGuiTextured, btnTex, 0, 0, 0f, 0f, 20, 11, 20, 11);
        context.getMatrices().pop();

        if (hasQuantitySelector) {
            int qy = sy + SLOT_LARGE + 2;
            context.drawTexture(RenderLayer::getGuiTextured, BTN_QTY_MINUS, sx + 2, qy, 0f, 0f, 13, 9, 13, 9);
            context.drawTexture(RenderLayer::getGuiTextured, ICON_COUT, sx + 16, qy, 0f, 0f, 20, 9, 20, 9);
            context.drawText(this.textRenderer, "§0" + buyQuantity, sx + 23, qy + 1, 0x000000, false);
            context.drawTexture(RenderLayer::getGuiTextured, BTN_QTY_PLUS, sx + 37, qy, 0f, 0f, 13, 9, 13, 9);
        }
    }

    private void drawModeButton(DrawContext context, int mx, int my, String label, int mode) {
        boolean selected = tradeMode == mode;
        boolean available = mode == 0 ? hasBuyMode : hasSellMode;
        Identifier tex = available ? (mode == 0 ? MODE_BUY : MODE_SELL) : MODE_GRAY;
        context.drawTexture(RenderLayer::getGuiTextured, tex, mx, my, 0f, 0f, 45, 14, 45, 14);
        if (selected) {
            context.drawTexture(RenderLayer::getGuiTextured, MODE_SELECT, mx, my, 0f, 0f, 45, 14, 45, 14);
        }
        context.drawText(this.textRenderer, label, mx + 10, my + 3, selected ? 0xFFFFFF : 0x7C7C7C, false);
    }

    @Override
    protected void drawSlot(DrawContext context, Slot slot) {
        if (sellTab.isShowingRewards()) return;
        if (slot.id == 0) return;
        super.drawSlot(context, slot);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context, mouseX, mouseY, delta);
        super.render(context, mouseX, mouseY, delta);

        int x = (this.width - BG_W) / 2;
        int y = (this.height - BG_H) / 2;

        if (isSellPanelActive() && !sellTab.isShowingRewards()) {
            sellTab.renderDepositSlotOverlay(context, x, y);
        }
        if (isSellPanelActive()) {
            sellTab.renderRewardOverlay(context, this.width, this.height, mouseX, mouseY);
        }

        context.drawTexture(RenderLayer::getGuiTextured, BTN_ESCAPE, 4, 4, 0, 0, BTN_ECHAP_W, BTN_ECHAP_H, BTN_ECHAP_W, BTN_ECHAP_H);

        this.drawMouseoverTooltip(context, mouseX, mouseY);
        renderCustomTooltips(context, mouseX, mouseY, x, y);
    }

    private void renderCustomTooltips(DrawContext context, int mouseX, int mouseY, int x, int y) {
        // Tooltip des boutons de mode désactivés
        if (this.title != null) {
            String name = this.title.getString().replaceAll("§.", "").trim();
            int mx = x + 4, my = y + MODE_BUTTON_Y;
            if (!hasBuyMode && mouseX >= mx && mouseX < mx + 45 && mouseY >= my && mouseY < my + 14) {
                context.drawTooltip(this.textRenderer, Text.literal(name + " ne permet pas l'achat"), mouseX, mouseY);
                return;
            }
            if (!hasSellMode && mouseX >= mx + 45 && mouseX < mx + 90 && mouseY >= my && mouseY < my + 14) {
                context.drawTooltip(this.textRenderer, Text.literal(name + " ne permet pas le troc"), mouseX, mouseY);
                return;
            }
        }

        if (isSellPanelActive()) {
            if (!sellTab.isShowingRewards()) sellTab.renderTooltips(context, mouseX, mouseY, x, y);
            return;
        }

        if (trades == null) return;

        for (int i = 0; i < trades.size(); i++) {
            if (i == shrinkingIndex) continue;
            int ty = y + 22 + i * 22;
            TradeData td = trades.get(i);
            if (mouseX >= x + 20 && mouseX < x + 38 && mouseY >= ty + 2 && mouseY < ty + 18) {
                context.drawItemTooltip(this.textRenderer, td.input(), mouseX, mouseY);
                return;
            }
            if (mouseX >= x + 63 && mouseX < x + 81 && mouseY >= ty + 2 && mouseY < ty + 18) {
                context.drawItemTooltip(this.textRenderer, td.output(), mouseX, mouseY);
                return;
            }
        }

        if (selectedTrade >= 0 && selectedTrade < trades.size()) {
            int sx = x + 155;
            int sy = y + 12;
            if (mouseX >= sx && mouseX < sx + SLOT_LARGE && mouseY >= sy && mouseY < sy + SLOT_LARGE) {
                context.drawItemTooltip(this.textRenderer, trades.get(selectedTrade).output(), mouseX, mouseY);
                return;
            }
            int bx = sx + SLOT_LARGE + 15;
            int by = sy + (SLOT_LARGE - 5) / 2;
            if (mouseX >= bx && mouseX < bx + 30 && mouseY >= by && mouseY < by + 16) {
                if (canAffordTrade(selectedTrade)) {
                    context.drawTooltip(this.textRenderer, Text.literal("§aAcheter"), mouseX, mouseY);
                } else {
                    String needed = trades.get(selectedTrade).input().getName().getString();
                    int total = trades.get(selectedTrade).input().getCount() * buyQuantity;
                    String plural = total >= 2 ? "s" : "";
                    context.drawTooltip(this.textRenderer, Text.literal("§cIl vous faut : " + total + " " + needed + plural), mouseX, mouseY);
                }
            }
        }
    }

    // ===================== Interactions =====================

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (isSellPanelActive()) {
            return sellTab.mouseScrolled(verticalAmount);
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int x = (this.width - BG_W) / 2;
        int y = (this.height - BG_H) / 2;

        // Overlay de sélection de récompense (prioritaire sur tout le reste)
        if (isSellPanelActive() && sellTab.isShowingRewards()) {
            return sellTab.mouseClicked(mouseX, mouseY, button, this.width, this.height);
        }

        if (button == 0) {
            int mx = x + 4, my = y + MODE_BUTTON_Y;
            if (mouseX >= mx && mouseX < mx + 45 && mouseY >= my && mouseY < my + 14) {
                if (hasBuyMode) tradeMode = 0;
                return true;
            }
            if (mouseX >= mx + 45 && mouseX < mx + 90 && mouseY >= my && mouseY < my + 14) {
                if (hasSellMode) tradeMode = 1;
                return true;
            }
        }

        if (mouseX >= 4 && mouseX < 4 + BTN_ECHAP_W && mouseY >= 4 && mouseY < 4 + BTN_ECHAP_H) {
            this.close();
            return true;
        }

        if (isSellPanelActive()) {
            if (sellTab.mouseClicked(mouseX, mouseY, button, this.width, this.height)) return true;
            return super.mouseClicked(mouseX, mouseY, button);
        }

        if (button == 0 && trades != null) {
            if (handleBuyClick(mouseX, mouseY, x, y)) return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean handleBuyClick(double mouseX, double mouseY, int x, int y) {
        for (int i = 0; i < trades.size(); i++) {
            int ty = y + 22 + i * 22;
            if (mouseX >= x + 5 && mouseX < x + 92 && mouseY >= ty && mouseY < ty + 22) {
                selectedTrade = i;
                handler.selectedTrade = i;
                rowClickTimer = 3;
                return true;
            }
        }

        if (selectedTrade >= 0) {
            if (mouseX >= x + 140 && mouseX < x + 260 && mouseY >= y + 5 && mouseY < y + 90) {
                int sx = x + 155;
                int sy = y + 12;
                if (hasQuantitySelector) {
                    int qy = sy + SLOT_LARGE + 2;
                    if (mouseX >= sx + 2 && mouseX < sx + 15 && mouseY >= qy && mouseY < qy + 9) {
                        if (buyQuantity > 1) buyQuantity--;
                        return true;
                    }
                    if (mouseX >= sx + 37 && mouseX < sx + 50 && mouseY >= qy && mouseY < qy + 9) {
                        if (buyQuantity < 8) buyQuantity++;
                        return true;
                    }
                }
                triggerPress();
                if (canAffordTrade(selectedTrade)) {
                    int origIdx = trades.get(selectedTrade).originalIndex();
                    ClientPlayNetworking.send(new BuyPayload(handler.syncId, origIdx, buyQuantity));
                    shrinkingIndex = selectedTrade;
                    shrinkTimer = SHRINK_DURATION;
                }
                return true;
            }
        }
        return false;
    }
}
