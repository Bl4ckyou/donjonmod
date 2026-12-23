package com.dungeonmod.client.render;

import com.dungeonmod.entity.OgreEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class OgreRenderer extends GeoEntityRenderer<OgreEntity> {
    public OgreRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new OgreModel());
        this.shadowRadius = 1.15f;
        withScale(4.0f / 3.0f);
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
}
