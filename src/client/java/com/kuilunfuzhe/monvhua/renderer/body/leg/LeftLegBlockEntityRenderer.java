package com.kuilunfuzhe.monvhua.renderer.body.leg;

import com.kuilunfuzhe.monvhua.model.ModModelLayers;
import com.kuilunfuzhe.monvhua.model.leg.LeftLegModel;
import com.kuilunfuzhe.monvhua.features.block.body.leg.LeftLegBlock;
import com.kuilunfuzhe.monvhua.features.block.body.leg.LeftLegBlockEntity;
import com.kuilunfuzhe.monvhua.renderer.body.SkinOuterLayerVoxelRenderer;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartNames;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.phys.Vec3;

/**
 * 左腿方块实体渲染器。
 * 负责在方块世界中渲染玩家左腿模型，根据方块朝向自动旋转，
 * 从玩家Profile或UUID获取皮肤纹理，并优先使用体素渲染器渲染裤层。
 */
public class LeftLegBlockEntityRenderer implements BlockEntityRenderer<LeftLegBlockEntity> {
    /** 左腿模型 */
    private final LeftLegModel model;

    /**
     * 从模型层注册表中获取左腿模型部件并初始化渲染器。
     */
    public LeftLegBlockEntityRenderer(BlockEntityRendererProvider.Context ctx) {
        this.model = new LeftLegModel(ctx.bakeLayer(ModModelLayers.LEFT_LEG));
    }

    /**
     * 渲染左腿方块实体。
     * 渲染流程：放置变换矩阵 → 获取皮肤纹理 → 先渲染内层（腿部主体）→ 再渲染外层（裤层/体素）
     *
     * @param entity 左腿方块实体
     * @param tickDelta 帧插值时间
     * @param matrices 矩阵栈
     * @param vertexConsumers 顶点消费者提供器
     * @param light 光照值
     * @param overlay 覆盖纹理UV
     * @param cameraPos 相机位置
     */
    @Override
    public void render(LeftLegBlockEntity entity, float tickDelta, PoseStack matrices,
                       MultiBufferSource vertexConsumers, int light, int overlay, Vec3 cameraPos) {
        Direction direction = entity.getBlockState().getValue(LeftLegBlock.FACING);
        float yaw = getYawFromDirection(direction);

        matrices.pushPose();
        // 模型原点移至方块中心
        matrices.translate(0.5F, 0.0F, 0.5F);
        // 根据方块朝向旋转模型
        matrices.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        // X轴和Y轴翻转：修正坐标系
        matrices.scale(-1.0F, -1.0F, 1.0F);
        // Y轴向上偏移0.375：使腿模型在方块内垂直居中（腿模型高度为12像素，方块16像素，偏移=4/32*3=0.375）
        matrices.translate(0.0F, 0.375F, 0.0F);

        // 获取皮肤纹理：本地皮肤优先，否则三级回退
        String localSkin = entity.getLocalSkin();
        ResourceLocation texture;
        if (localSkin != null) {
            texture = ResourceLocation.fromNamespaceAndPath("monvhua", "textures/local_skin/" + localSkin + ".png");
        } else {
            texture = getSkinTexture(entity.getOwner(), entity.getPlayerUuid());
        }

        model.setupAnim(0, yaw, 0);

        // 模型结构：根节点下的HEAD子节点承载实际的左腿几何体
        ModelPart leg = model.root().getChild(PartNames.HEAD);
        ModelPart pants = leg.getChild("left_pants");
        // 先隐藏裤层，仅渲染腿部内层主体
        pants.visible = false;

        RenderType renderLayer = RenderType.entityCutoutNoCull(texture);
        model.renderToBuffer(matrices, vertexConsumers.getBuffer(renderLayer), light, OverlayTexture.NO_OVERLAY);

        // 显示裤层，优先使用体素渲染器，回退到标准模型渲染
        pants.visible = true;
        matrices.pushPose();
        model.root().translateAndRotate(matrices);
        leg.translateAndRotate(matrices);
        matrices.pushPose();
        pants.translateAndRotate(matrices);
        boolean renderedVoxelLayer = SkinOuterLayerVoxelRenderer.renderLeftPants(matrices, vertexConsumers.getBuffer(renderLayer),
                texture, light, OverlayTexture.NO_OVERLAY);
        matrices.popPose();
        if (!renderedVoxelLayer) {
            pants.render(matrices, vertexConsumers.getBuffer(renderLayer), light, OverlayTexture.NO_OVERLAY);
        }
        matrices.popPose();

        matrices.popPose();
    }

    /**
     * 获取皮肤纹理的三级回退策略：
     * 1. 优先从ProfileComponent获取完整皮肤纹理
     * 2. 回退到通过UUID构建临时GameProfile查询皮肤
     * 3. 最终回退到默认纹理
     */
    private ResourceLocation getSkinTexture(@Nullable ResolvableProfile owner, @Nullable UUID playerUuid) {
        // 第一级：完整Profile纹理获取
        if (owner != null && owner.gameProfile() != null) {
            GameProfile profile = owner.gameProfile();
            if (!profile.getProperties().get("textures").isEmpty()) {
                return Minecraft.getInstance()
                        .getSkinManager()
                        .getInsecureSkin(profile)
                        .texture();
            }
        }
        // 第二级：UUID临时Profile查询
        if (playerUuid != null) {
            GameProfile fallbackProfile = new GameProfile(playerUuid, "");
            return Minecraft.getInstance()
                    .getSkinManager()
                    .getInsecureSkin(fallbackProfile)
                    .texture();
        }
        // 第三级：默认纹理
        return ResourceLocation.fromNamespaceAndPath("monvhua", "textures/block/torso.png");
    }

    /**
     * 将方块朝向（FACING）转换为Y轴旋转角度（yaw）。
     * 映射关系：NORTH=180°, EAST=-90°, SOUTH=0°, WEST=90°
     */
    private float getYawFromDirection(Direction direction) {
        return switch (direction) {
            case NORTH -> 180.0F;
            case EAST -> -90.0F;
            case SOUTH -> 0.0F;
            case WEST -> 90.0F;
            default -> 0.0F;
        };
    }
}
