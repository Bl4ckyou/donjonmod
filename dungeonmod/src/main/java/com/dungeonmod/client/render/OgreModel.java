package com.dungeonmod.client.render;
import com.dungeonmod.entity.OgreEntity;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;

public class OgreModel extends GeoModel<OgreEntity> {
    @Override
    public Identifier getModelResource(OgreEntity object, GeoRenderer<OgreEntity> renderer) {
        return Identifier.of("dungeonmod", "geckolib/models/ogre.geo.json");
    }

    @Override
    public Identifier getTextureResource(OgreEntity object, GeoRenderer<OgreEntity> renderer) {
        return Identifier.of("dungeonmod", "textures/entity/ogre.png");
    }

    @Override
    public Identifier getAnimationResource(OgreEntity object) {
        return Identifier.of("dungeonmod", "geckolib/animations/ogre.animation.json");
    }
}
