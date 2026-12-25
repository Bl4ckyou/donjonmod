package com.dungeonmod.client;

import com.dungeonmod.item.ItemTooltips;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Style;
import net.minecraft.text.Text;

/** Remplace le lore vanilla des items du mod par les deux pages du tooltip DA. */
public final class ItemTooltipHandler {

    private ItemTooltipHandler() {}

    public static void init() {
        ItemTooltipCallback.EVENT.register((stack, context, tooltipType, lines) -> {
            ItemTooltips.Content content = ItemTooltips.build(stack);
            if (content == null) return;

            boolean detailed = Screen.hasShiftDown();
            lines.clear();
            lines.add(styled(content.title(), ItemTooltipRenderer.TITLE_COLOR, true));
            lines.add(styled(content.summary(), ItemTooltipRenderer.SUMMARY_COLOR, false));

            if (!content.stats().isEmpty()) {
                lines.add(Text.empty());
                for (String stat : content.stats()) {
                    lines.add(styled("• " + stat, ItemTooltipRenderer.STATS_COLOR, false));
                }
            }
            if (detailed && content.hasDetails()) {
                lines.add(Text.empty());
                lines.add(styled("DÉTAILS", ItemTooltipRenderer.LABEL_COLOR, true));
                for (String detail : content.details()) {
                    lines.add(styled(detail, ItemTooltipRenderer.DETAIL_COLOR, false));
                }
            }
            if (content.hasDetails()) {
                lines.add(Text.empty());
                lines.add(styled(detailed ? "Maj : revenir à l'aperçu" : "Maj : afficher les détails",
                    ItemTooltipRenderer.FOOTER_COLOR, false));
            }
        });
    }

    private static Text styled(String value, int rgb, boolean bold) {
        return Text.literal(value).setStyle(Style.EMPTY.withColor(rgb).withBold(bold));
    }
}
