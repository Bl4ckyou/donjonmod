package com.dungeonmod.client;

import com.dungeonmod.gameplay.ItemChecks;
import com.dungeonmod.item.BeerStrengthData;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;

/** HUD Protection/Force affiché quand la Dent de loup est tenue. */
public class DentDeLoupHandler {

    private static boolean visible = false;
    private static String protectionLine = "";
    private static String forceLine = "";

    public static void reset() {
        visible = false;
        protectionLine = "";
        forceLine = "";
    }

    public static void init() {
        // Les valeurs sont recalculées une fois par tick client, pas à chaque frame.
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            PlayerEntity player = client.player;
            if (player == null || !holdsDent(player)) {
                visible = false;
                return;
            }

            // Protection réelle = attribut ARMOR (1 pt = 1 %), cap vanilla levé à 100
            // via ArmorAttributeCapMixin. getArmor() tronque en int — on lit le double.
            double armorPct = player.getAttributeValue(EntityAttributes.ARMOR);

            double strengthPercent = 0;
            var strength = player.getStatusEffect(StatusEffects.STRENGTH);
            if (strength != null) {
                strengthPercent = (strength.getAmplifier() + 1) * 50.0;
            }
            // Bonus des bières + armures (additif, via BeerStrengthData)
            float beerMult = BeerStrengthData.getClientMultiplier(player);
            double beerPercent = (beerMult - 1.0f) * 100.0;
            // Attaque naturelle : 100 % (main nue) + force potion + bonus armure/bière
            double totalPercent = 100.0 + strengthPercent + beerPercent;

            protectionLine = "§7Protection: §a" + Math.round(armorPct) + "%";
            forceLine = "§7Force: §e" + Math.round(totalPercent) + "%";
            visible = true;
        });

        HudLayers.registerOnTop("dent_de_loup", drawContext -> {
            if (!visible) return;
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player == null) return;

            int x = 4;
            int y = client.getWindow().getScaledHeight() - 30;
            drawContext.getMatrices().push();
            drawContext.getMatrices().scale(0.8f, 0.8f, 0.8f);
            drawContext.drawText(client.textRenderer, protectionLine, (int)(x / 0.8f), (int)(y / 0.8f), 0xFFFFFF, true);
            drawContext.drawText(client.textRenderer, forceLine, (int)(x / 0.8f), (int)((y + 10) / 0.8f), 0xFFFFFF, true);
            drawContext.getMatrices().pop();
        });
    }

    private static boolean holdsDent(PlayerEntity player) {
        return ItemChecks.isDentDeLoup(player.getMainHandStack())
            || ItemChecks.isDentDeLoup(player.getOffHandStack());
    }
}
