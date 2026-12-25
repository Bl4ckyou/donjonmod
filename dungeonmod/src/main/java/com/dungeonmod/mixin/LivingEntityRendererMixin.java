package com.dungeonmod.mixin;

import com.dungeonmod.util.CustomItemName;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.entity.EntityAttachmentType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Locale;

@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {

    // Portée d'affichage du casque du chasseur : 5 blocs, comme annoncé dans son lore.
    private static final double DISPLAY_RANGE_SQ = 5.0 * 5.0;

    /**
     * Affiche nom + PV/dégâts au-dessus des monstres proches (détail complet avec
     * le casque du chasseur). On modifie uniquement le render state déjà préparé
     * pour la frame : pas de setCustomName sur l'entité (qui déclenchait des
     * mises à jour de data tracker et des allocations à chaque frame).
     */
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
    private void onUpdateRenderState(LivingEntity entity, LivingEntityRenderState state, float tickDelta, CallbackInfo ci) {
        if (!(entity instanceof Monster)) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.player.squaredDistanceTo(entity) > DISPLAY_RANGE_SQ) return;

        // Hors casque du chasseur, on respecte le comportement vanilla : pas de
        // nom forcé pour tous les monstres (les gobelins ont customNameVisible=false).
        if (!CustomItemName.wears(client.player, 3, "casque_chasseur")) return;

        String displayName = entity.getDisplayName().getString();
        int suffix = displayName.indexOf(" \u00a7c");
        if (suffix >= 0) displayName = displayName.substring(0, suffix);

        float hp = entity.getHealth();
        float dmg = 1;
        if (entity.hasCustomName() && entity.getCustomName().getString().contains("Gobelin")) {
            dmg = 2;
        } else {
            var dmgAttr = entity.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.ATTACK_DAMAGE);
            if (dmgAttr != null) dmg = (float) dmgAttr.getValue();
        }
        state.displayName = Text.literal(displayName
            + " \u00a7c" + Math.round(hp / 2.0f) + "\u2764"
            + " \u00a7e" + String.format(Locale.ROOT, "%.1f", dmg / 2.0f) + "\u2764");
        if (state.nameLabelPos == null) {
            state.nameLabelPos = entity.getAttachments()
                .getPointNullable(EntityAttachmentType.NAME_TAG, 0, entity.getLerpedYaw(tickDelta));
        }
    }
}
