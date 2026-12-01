package com.kuilunfuzhe.monvhua.renderer.body.torso;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import com.kuilunfuzhe.monvhua.model.ModModelLayers;
import com.kuilunfuzhe.monvhua.model.torso.TorsoModel;
import com.kuilunfuzhe.monvhua.renderer.body.SkinOuterLayerVoxelRenderer;
import com.kuilunfuzhe.monvhua.renderer.body.special.BodyPartSpecialModelRenderer;
import org.joml.Vector3f;
import java.util.Set;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartNames;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/**
 * 躯干特殊模型渲染器，用于在物品展示/掉落物上下文中渲染自定义躯干模型。
 * 渲染时先关闭jacket层绘制躯干本体，再尝试体素渲染jacket层，失败时回退到标准jacket渲染。
 */
public class TorsoSpecialModelRenderer extends BodyPartSpecialModelRenderer {
    private final TorsoModel model;

    public TorsoSpecialModelRenderer(EntityModelSet entityModels) {
        super(entityModels);
        this.model = new TorsoModel(entityModels.bakeLayer(ModModelLayers.TORSO));
    }

    /**
     * 渲染躯干模型：先隐藏jacket层绘制躯干本体，再尝试通过体素渲染器绘制jacket层，
     * 若体素渲染失败则回退到标准的jacket层渲染。
     */
    @Override
    protected void renderModel(PoseStack matrices, MultiBufferSource vertexConsumers,
                               RenderType renderLayer, int light, int overlay, Data data) {
        ModelPart torso = model.root().getChild(PartNames.HEAD);
        ModelPart jacket = torso.getChild(PartNames.JACKET);
        // 先隐藏jacket，绘制不含外层的躯干本体
        jacket.visible = false;
        model.render(matrices, vertexConsumers.getBuffer(renderLayer), light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        // 恢复jacket可见性，后续用于体素渲染或标准外层渲染
        jacket.visible = true;

        matrices.pushPose();
        model.root().translateAndRotate(matrices);
        torso.translateAndRotate(matrices);
        matrices.pushPose();
        jacket.translateAndRotate(matrices);
        boolean renderedVoxelLayer = SkinOuterLayerVoxelRenderer.renderJacket(matrices, vertexConsumers.getBuffer(renderLayer),
                data.texture(), light, overlay);
        matrices.popPose();
        if (!renderedVoxelLayer) {
            jacket.render(matrices, vertexConsumers.getBuffer(renderLayer), light, overlay);
        }
        matrices.popPose();
    }

    // 实现 collectVertices 方法
    @Override
    public void getExtents(Set<Vector3f> vertices) {
        PoseStack matrixStack = new PoseStack();
        matrixStack.translate(0.5F, 1.0F, 0.5F);
        matrixStack.scale(-1.0F, -1.0F, 1.0F);
        this.model.root().getExtentsForGui(matrixStack, vertices);
    }

    public static class Unbaked extends BodyPartSpecialModelRenderer.Unbaked {
        public static final MapCodec<com.kuilunfuzhe.monvhua.renderer.body.torso.TorsoSpecialModelRenderer.Unbaked> CODEC = MapCodec.unit(com.kuilunfuzhe.monvhua.renderer.body.torso.TorsoSpecialModelRenderer.Unbaked::new);

        @Override
        public MapCodec<com.kuilunfuzhe.monvhua.renderer.body.torso.TorsoSpecialModelRenderer.Unbaked> type() {
            return CODEC;
        }

        @Override
        public BodyPartSpecialModelRenderer bake(EntityModelSet entityModels) {
            return new TorsoSpecialModelRenderer(entityModels);
        }
    }
}
