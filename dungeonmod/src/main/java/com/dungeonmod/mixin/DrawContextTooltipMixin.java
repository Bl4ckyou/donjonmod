package com.dungeonmod.mixin;

import com.dungeonmod.client.ItemTooltipRenderer;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.tooltip.TooltipData;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Optional;

/** Détourne uniquement les tooltips d'items custom vers le panneau fixe DA. */
@Mixin(DrawContext.class)
public class DrawContextTooltipMixin {

    @Inject(method = "drawTooltip(Lnet/minecraft/client/font/TextRenderer;Ljava/util/List;Ljava/util/Optional;IILnet/minecraft/util/Identifier;)V",
        at = @At("HEAD"), cancellable = true)
    private void dungeonmod$drawCustomItemTooltip(TextRenderer textRenderer, List<Text> lines,
                                                  Optional<TooltipData> data, int x, int y,
                                                  Identifier texture, CallbackInfo ci) {
        if (!ItemTooltipRenderer.isDungeonTooltip(lines)) return;
        ItemTooltipRenderer.render((DrawContext) (Object) this, textRenderer, lines, x, y);
        ci.cancel();
    }
}
