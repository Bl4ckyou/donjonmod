package com.dungeonmod.client.render;

import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.Entity;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** Renderer GeckoLib générique des gobelins (échelle et ombre paramétrables). */
public class GoblinRenderer<T extends Entity & GeoEntity> extends GeoEntityRenderer<T> {
    public GoblinRenderer(EntityRendererFactory.Context ctx, GoblinModel<T> model, float scale, float shadowRadius, boolean glow) {
        super(ctx, model);
        this.shadowRadius = shadowRadius;
        withScale(scale);
        if (glow) addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
}
