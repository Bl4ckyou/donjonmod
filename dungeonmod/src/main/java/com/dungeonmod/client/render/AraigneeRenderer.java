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
    /** Demi-hauteur du modèle en unités (le modèle mesure ~18 unités de haut). */
    private static final float CEILING_PIVOT = 9.0f;

    public AraigneeRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new AraigneeModel());
        this.shadowRadius = 1.05f;
        withScale(1.2f);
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
