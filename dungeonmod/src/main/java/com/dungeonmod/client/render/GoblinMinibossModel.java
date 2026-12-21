package com.dungeonmod.client.render;
import com.dungeonmod.entity.GoblinMinibossEntity;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;

public class GoblinMinibossModel extends GeoModel<GoblinMinibossEntity> {
    @Override
    public Identifier getModelResource(GoblinMinibossEntity object, GeoRenderer<GoblinMinibossEntity> renderer) {
        return Identifier.of("dungeonmod", "geckolib/models/goblin_miniboss.geo.json");
    }

    @Override
    public Identifier getTextureResource(GoblinMinibossEntity object, GeoRenderer<GoblinMinibossEntity> renderer) {
        return Identifier.of("dungeonmod", "textures/entity/goblin_miniboss.png");
    }

    @Override
    public Identifier getAnimationResource(GoblinMinibossEntity object) {
        return Identifier.of("dungeonmod", "geckolib/animations/goblin_miniboss.animation.json");
    }
}
