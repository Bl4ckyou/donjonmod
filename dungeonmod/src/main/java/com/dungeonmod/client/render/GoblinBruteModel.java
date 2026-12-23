package com.dungeonmod.client.render;

import com.dungeonmod.entity.GoblinMinibossEntity;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;

/** Modèle GeckoLib partagé par le Grand Gobelin et le Roi Gobelin. */
public class GoblinBruteModel<T extends GoblinMinibossEntity> extends GeoModel<T> {
    private final Identifier model;
    private final Identifier texture;
    private final Identifier animations;

    public GoblinBruteModel(String modelPath, String texturePath, String animationPath) {
        this.model = Identifier.of("dungeonmod", modelPath);
        this.texture = Identifier.of("dungeonmod", texturePath);
        this.animations = Identifier.of("dungeonmod", animationPath);
    }

    @Override
    public Identifier getModelResource(T object, GeoRenderer<T> renderer) { return model; }

    @Override
    public Identifier getTextureResource(T object, GeoRenderer<T> renderer) { return texture; }

    @Override
    public Identifier getAnimationResource(T object) { return animations; }
}
