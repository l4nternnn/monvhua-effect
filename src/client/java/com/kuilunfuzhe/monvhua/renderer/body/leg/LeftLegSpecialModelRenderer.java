package com.kuilunfuzhe.monvhua.renderer.body.leg;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import com.kuilunfuzhe.monvhua.model.ModModelLayers;
import com.kuilunfuzhe.monvhua.model.leg.LeftLegModel;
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
 * 左腿特殊模型渲染器，用于在物品展示/掉落物上下文中渲染自定义左腿模型。
 * 渲染时先关闭pants层绘制腿部本体，再尝试体素渲染pants层，失败时回退到标准pants渲染。
 */
public class LeftLegSpecialModelRenderer extends BodyPartSpecialModelRenderer {
    private final LeftLegModel model;

    public LeftLegSpecialModelRenderer(EntityModelSet entityModels) {
        super(entityModels);
        this.model = new LeftLegModel(entityModels.bakeLayer(ModModelLayers.LEFT_LEG));
    }

    /**
     * 渲染左腿模型：先隐藏pants层绘制腿部本体，再尝试通过体素渲染器绘制pants层，
     * 若体素渲染失败则回退到标准的pants层渲染。
     */
    @Override
    protected void renderModel(PoseStack matrices, MultiBufferSource vertexConsumers,
                               RenderType renderLayer, int light, int overlay, Data data) {
        ModelPart leg = model.root().getChild(PartNames.HEAD);
        ModelPart pants = leg.getChild("left_pants");
        // 先隐藏pants，绘制不含外层的腿部本体
        pants.visible = false;
        model.render(matrices, vertexConsumers.getBuffer(renderLayer), light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        // 恢复pants可见性，后续用于体素渲染或标准外层渲染
        pants.visible = true;

        matrices.pushPose();
        model.root().translateAndRotate(matrices);
        leg.translateAndRotate(matrices);
        matrices.pushPose();
        pants.translateAndRotate(matrices);
        boolean renderedVoxelLayer = SkinOuterLayerVoxelRenderer.renderLeftPants(matrices, vertexConsumers.getBuffer(renderLayer),
                data.texture(), light, overlay);
        matrices.popPose();
        if (!renderedVoxelLayer) {
            pants.render(matrices, vertexConsumers.getBuffer(renderLayer), light, overlay);
        }
        matrices.popPose();
    }

    /**
     * 收集模型顶点，用于物品展示上下文中计算包围盒。
     */
    @Override
    public void getExtents(Set<Vector3f> vertices) {
        PoseStack matrixStack = new PoseStack();
        // 将模型原点平移到方块中心，使渲染位置与物品展示一致
        matrixStack.translate(0.5F, 1.0F, 0.5F);
        // 镜像翻转以匹配物品展示时的坐标系
        matrixStack.scale(-1.0F, -1.0F, 1.0F);
        this.model.root().getExtentsForGui(matrixStack, vertices);
    }

    public static class Unbaked extends BodyPartSpecialModelRenderer.Unbaked {
        public static final MapCodec<com.kuilunfuzhe.monvhua.renderer.body.leg.LeftLegSpecialModelRenderer.Unbaked> CODEC = MapCodec.unit(com.kuilunfuzhe.monvhua.renderer.body.leg.LeftLegSpecialModelRenderer.Unbaked::new);

        @Override
        public MapCodec<com.kuilunfuzhe.monvhua.renderer.body.leg.LeftLegSpecialModelRenderer.Unbaked> type() {
            return CODEC;
        }

        @Override
        public BodyPartSpecialModelRenderer bake(EntityModelSet entityModels) {
            return new LeftLegSpecialModelRenderer(entityModels);
        }
    }
}
