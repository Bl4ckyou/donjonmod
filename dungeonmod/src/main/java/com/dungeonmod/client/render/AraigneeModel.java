package com.dungeonmod.client.render;

import com.dungeonmod.entity.AraigneeEntity;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;

public class AraigneeModel extends GeoModel<AraigneeEntity> {
    @Override
    public Identifier getModelResource(AraigneeEntity object, GeoRenderer<AraigneeEntity> renderer) {
        return Identifier.of("dungeonmod", "geo/araignee.geo.json");
    }

    @Override
    public Identifier getTextureResource(AraigneeEntity object, GeoRenderer<AraigneeEntity> renderer) {
        return Identifier.of("dungeonmod", "textures/entity/araignee.png");
    }

    @Override
    public Identifier getAnimationResource(AraigneeEntity object) {
        return Identifier.of("dungeonmod", "animations/araignee.animation.json");
    }
}
