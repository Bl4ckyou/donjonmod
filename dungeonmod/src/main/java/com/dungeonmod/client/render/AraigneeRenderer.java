package com.dungeonmod.client.render;

import com.dungeonmod.entity.AraigneeEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * Rendu de l'Araignée de l'Intendant. Quand elle marche au plafond, le modèle
 * est retourné à 180° autour de l'axe Z (tangage vertical) : ses pattes
 * s'accrochent au plafond et son corps pend en dessous, à l'envers.
 */
public class AraigneeRenderer extends GeoEntityRenderer<AraigneeEntity> {
    /** Demi-hauteur du modèle en blocs (18 unités / 16 / 2) : pivot du retournement au plafond. */
    private static final float CEILING_PIVOT = 0.5625f;

    public AraigneeRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new AraigneeModel());
        this.shadowRadius = 0.9f;
        // Le modèle mesure 42 unités de large : 0,82 le ramène à ~2,1 blocs,
        // à l'échelle des salles de 10 blocs et des caméras de cinématique.
        withScale(0.82f);
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    protected void applyRotations(AraigneeEntity animatable, MatrixStack poseStack, float ageInTicks,
                                  float rotationYaw, float partialTick, float nativeScale) {
        super.applyRotations(animatable, poseStack, ageInTicks, rotationYaw, partialTick, nativeScale);
        if (animatable.isOnCeiling()) {
            poseStack.translate(0.0f, CEILING_PIVOT, 0.0f);
            poseStack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180.0f));
            poseStack.translate(0.0f, -CEILING_PIVOT, 0.0f);
        }
    }
}
