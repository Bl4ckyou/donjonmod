package com.dungeonmod.client.render;

import com.dungeonmod.entity.MinotaurEntity;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;

public class MinotaurModel extends GeoModel<MinotaurEntity> {
    @Override
    public Identifier getModelResource(MinotaurEntity object, GeoRenderer<MinotaurEntity> renderer) {
        return Identifier.of("dungeonmod", "geo/minotaure.geo.json");
    }

    @Override
    public Identifier getTextureResource(MinotaurEntity object, GeoRenderer<MinotaurEntity> renderer) {
        return Identifier.of("dungeonmod", "textures/entity/minotaure.png");
    }

    @Override
    public Identifier getAnimationResource(MinotaurEntity object) {
        return Identifier.of("dungeonmod", "animations/minotaure.animation.json");
    }
}
