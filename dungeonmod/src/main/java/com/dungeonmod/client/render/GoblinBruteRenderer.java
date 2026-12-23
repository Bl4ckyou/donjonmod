package com.dungeonmod.client.render;

import com.dungeonmod.entity.GoblinMinibossEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** Renderer GeckoLib partagé par les deux miniboss gobelins. */
public class GoblinBruteRenderer<T extends GoblinMinibossEntity> extends GeoEntityRenderer<T> {
    public GoblinBruteRenderer(EntityRendererFactory.Context ctx, GoblinBruteModel<T> model, float scale, float shadowRadius) {
        super(ctx, model);
        this.shadowRadius = shadowRadius;
        withScale(scale);
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
}
