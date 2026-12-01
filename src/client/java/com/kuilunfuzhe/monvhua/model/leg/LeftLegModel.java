package com.kuilunfuzhe.monvhua.model.leg;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartNames;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * 左腿模型。
 *
 * <p>继承{@link SkullModelBase}是为了复用头颅方碑的渲染管线——
 * 通过方块实体渲染器将各部分模型分别渲染到不同颜色通道上。</p>
 *
 * <p><b>设计决策：</b>虽然本模型实际代表左腿，但使用{@link PartNames#HEAD}
 * 作为子节点名。这是因为{@link SkullModelBase#setupAnim}通过HEAD常量查找子节点，
 * 因此所有非头部部位（手臂、腿等）也统一使用HEAD作为节点名来复用父类的旋转逻辑。</p>
 */
public class LeftLegModel extends SkullModelBase {
    private final ModelPart left_leg;

    public LeftLegModel(ModelPart root) {
        super(root);
        // 用HEAD常量名查找实际代表左腿的模型部件，以复用父类SkullBlockEntityModel的旋转方法
        this.left_leg = root.getChild(PartNames.HEAD);
    }

    /** @return 左腿的TexturedModelData */
    public static LayerDefinition getTexturedModelData() {
        MeshDefinition modelData = new MeshDefinition();
        PartDefinition root = modelData.getRoot();

        // 子节点名使用HEAD（而非LEFT_LEG），使父类setHeadRotation能通过HEAD查找到此部件并旋转
        // 4x12x4立方体，Y偏移-6使腿部垂直居中于渲染原点
        PartDefinition leftLeg = root.addOrReplaceChild(PartNames.HEAD,
                CubeListBuilder.create().texOffs(16, 48).addBox(-4.0F, -12.0F, -4.0f, 4.0F, 12.0F, 4.0F),
                PartPose.offset(0.5f, -6.0f, 0.0f));

        // 左腿裤子（Dilation=0.25外层）
        PartDefinition pants = leftLeg.addOrReplaceChild("left_pants",
                CubeListBuilder.create().texOffs(0, 32).addBox(-4.0F, -12.0F, -4.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.25F)),
                PartPose.offset(0.0f, -0.0f, 0.0f));


        return LayerDefinition.create(modelData, 64, 64);
    }

    /**
     * 设置左腿旋转角度，将角度值转换为弧度后应用到Yaw/Pitch。
     * @param animationProgress 动画进度（未使用，仅用于覆写父类签名）
     * @param yaw Y轴旋转角度（度）
     * @param pitch X轴旋转角度（度）
     */
    @Override
    public void setupAnim(float animationProgress, float yaw, float pitch) {
        // 角度转弧度：Math.PI / 180.0
        this.left_leg.yRot = yaw * (float)(Math.PI / 180.0);
        this.left_leg.xRot = pitch * (float)(Math.PI / 180.0);
    }

    public void render(PoseStack matrices, VertexConsumer vertices, int light, int overlay, float red, float green, float blue, float alpha) {
        this.left_leg.render(matrices, vertices, light, overlay);
    }
}
