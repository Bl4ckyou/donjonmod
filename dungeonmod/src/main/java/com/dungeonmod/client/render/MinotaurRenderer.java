package com.dungeonmod.client.render;

import com.dungeonmod.entity.MinotaurEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import org.joml.Quaternionf;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.BlockAndItemGeoLayer;

public class MinotaurRenderer extends GeoEntityRenderer<MinotaurEntity> {
    public MinotaurRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new MinotaurModel());
        this.shadowRadius = 1.25f;
        addRenderLayer(new BlockAndItemGeoLayer<>(this, (bone, animatable) -> {
            if ("weapon".equals(bone.getName())) {
                return animatable.getMainHandStack();
            }
            return ItemStack.EMPTY;
        }, (bone, animatable) -> null) {
            @Override
            protected void renderStackForBone(MatrixStack poseStack, GeoBone bone, ItemStack stack,
                                              MinotaurEntity animatable,
                                              net.minecraft.client.render.VertexConsumerProvider bufferSource,
                                              float partialTick, int packedLight, int packedOverlay) {
                if ("weapon".equals(bone.getName()) && !stack.isEmpty()) {
                    poseStack.push();
                    poseStack.translate(0.0, -0.05, 0.0);
                    poseStack.multiply(new Quaternionf().rotationZ((float) Math.toRadians(-8.0)));
                    poseStack.scale(1.35f, 1.35f, 1.35f);
                    super.renderStackForBone(poseStack, bone, stack, animatable, bufferSource,
                            partialTick, packedLight, packedOverlay);
                    poseStack.pop();
                } else {
                    super.renderStackForBone(poseStack, bone, stack, animatable, bufferSource,
                            partialTick, packedLight, packedOverlay);
                }
            }
        });
    }
}
