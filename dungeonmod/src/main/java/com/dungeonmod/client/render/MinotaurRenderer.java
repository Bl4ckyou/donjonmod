package com.dungeonmod.client.render;

import com.dungeonmod.entity.MinotaurEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class MinotaurRenderer extends GeoEntityRenderer<MinotaurEntity> {
    public MinotaurRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new MinotaurModel());
        this.shadowRadius = 1.25f;
    }
}
