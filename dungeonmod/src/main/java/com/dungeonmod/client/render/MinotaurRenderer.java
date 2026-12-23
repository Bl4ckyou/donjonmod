package com.dungeonmod.client.render;

import com.dungeonmod.entity.MinotaurEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class MinotaurRenderer extends GeoEntityRenderer<MinotaurEntity> {
    public MinotaurRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new MinotaurModel());
        this.shadowRadius = 1.25f;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
}
