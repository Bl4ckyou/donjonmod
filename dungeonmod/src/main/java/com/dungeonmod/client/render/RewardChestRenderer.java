package com.dungeonmod.client.render;

import com.dungeonmod.block.RewardChestBlockEntity;
import com.dungeonmod.block.RewardChests;
import net.minecraft.block.Block;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;

import java.util.HashMap;
import java.util.Map;

/** Rendu GeckoLib des coffres (modèle, texture et animations propres à chacun). */
public class RewardChestRenderer extends GeoBlockRenderer<RewardChestBlockEntity> {
    private final Map<Block, GeoModel<RewardChestBlockEntity>> models = new HashMap<>();

    public RewardChestRenderer() {
        super(new ChestModel("coffre_monstre"));
        models.put(RewardChests.COFFRE_MONSTRE, modelFor("coffre_monstre"));
        models.put(RewardChests.COFFRE_MINIBOSS, modelFor("coffre_miniboss"));
        models.put(RewardChests.COFFRE_MINOTAURE, modelFor("coffre_minotaure"));
        models.put(RewardChests.COFFRE_ROI_GOBELIN, modelFor("coffre_roi_gobelin"));
        models.put(RewardChests.COFFRE_ARAIGNEE, modelFor("coffre_araignee"));
    }

    private static GeoModel<RewardChestBlockEntity> modelFor(String name) {
        return new ChestModel(name);
    }

    @Override
    public GeoModel<RewardChestBlockEntity> getGeoModel() {
        if (animatable == null) return super.getGeoModel();
        return models.getOrDefault(animatable.getCachedState().getBlock(), super.getGeoModel());
    }

    private static final class ChestModel extends GeoModel<RewardChestBlockEntity> {
        private final Identifier geo, texture, animation;

        ChestModel(String name) {
            geo = Identifier.of("dungeonmod", "geo/" + name + ".geo.json");
            texture = Identifier.of("dungeonmod", "textures/block/" + name + ".png");
            animation = Identifier.of("dungeonmod", "animations/" + name + ".animation.json");
        }

        @Override public Identifier getModelResource(RewardChestBlockEntity obj, GeoRenderer<RewardChestBlockEntity> renderer) { return geo; }
        @Override public Identifier getTextureResource(RewardChestBlockEntity obj, GeoRenderer<RewardChestBlockEntity> renderer) { return texture; }
        @Override public Identifier getAnimationResource(RewardChestBlockEntity obj) { return animation; }
    }
}
