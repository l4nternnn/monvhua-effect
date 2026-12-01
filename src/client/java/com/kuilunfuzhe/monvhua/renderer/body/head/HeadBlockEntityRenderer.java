package com.kuilunfuzhe.monvhua.renderer.body.head;

import com.kuilunfuzhe.monvhua.model.ModModelLayers;
import com.kuilunfuzhe.monvhua.model.head.HeadModel;
import com.kuilunfuzhe.monvhua.features.block.body.head.HeadBlock;
import com.kuilunfuzhe.monvhua.features.block.body.head.HeadBlockEntity;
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
 * 头部方块实体渲染器。
 * 负责在方块世界中渲染玩家头部模型，根据方块朝向自动旋转，
 * 从玩家Profile或UUID获取皮肤纹理，并优先使用体素渲染器渲染帽层。
 */
public class HeadBlockEntityRenderer implements BlockEntityRenderer<HeadBlockEntity> {
    /** 头部模型 */
    private final HeadModel model;

    /**
     * 从模型层注册表中获取头部模型部件并初始化渲染器。
     */
    public HeadBlockEntityRenderer(BlockEntityRendererProvider.Context ctx) {
        this.model = new HeadModel(ctx.bakeLayer(ModModelLayers.HEAD));
    }

    /**
     * 渲染头部方块实体。
     * 渲染流程：放置变换矩阵 → 获取皮肤纹理 → 先渲染内层（头部主体）→ 再渲染外层（帽子/体素）
     *
     * @param entity 头部方块实体
     * @param tickDelta 帧插值时间
     * @param matrices 矩阵栈
     * @param vertexConsumers 顶点消费者提供器
     * @param light 光照值
     * @param overlay 覆盖纹理UV
     * @param cameraPos 相机位置
     */
    @Override
    public void render(HeadBlockEntity entity, float tickDelta, PoseStack matrices,
                       MultiBufferSource vertexConsumers, int light, int overlay, Vec3 cameraPos) {
        Direction direction = entity.getBlockState().getValue(HeadBlock.FACING);
        float yaw = getYawFromDirection(direction);

        matrices.pushPose();
        // 模型原点移至方块中心
        matrices.translate(0.5F, 0.0F, 0.5F);
        // 根据方块朝向旋转模型
        matrices.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        // X轴翻转：头部需要左右镜像；Y轴翻转：上下倒置修正坐标系
        matrices.scale(-1.0F, -1.0F, 1.0F);

        // 获取皮肤纹理：本地皮肤优先，否则三级回退
        String localSkin = entity.getLocalSkin();
        ResourceLocation texture;
        if (localSkin != null) {
            texture = ResourceLocation.fromNamespaceAndPath("monvhua", "textures/local_skin/" + localSkin + ".png");
        } else {
            texture = getSkinTexture(entity.getOwner(), entity.getPlayerUuid());
        }

        model.setupAnim(0, yaw, 0);

        // 获取头部模型部件及其帽层
        ModelPart head = model.root().getChild(PartNames.HEAD);
        ModelPart hat = head.getChild(PartNames.HAT);
        // 先隐藏帽层，仅渲染头部内层主体
        hat.visible = false;

        RenderType renderLayer = RenderType.entityCutoutNoCull(texture);
        model.renderToBuffer(matrices, vertexConsumers.getBuffer(renderLayer), light, OverlayTexture.NO_OVERLAY);

        // 显示帽层，优先使用体素渲染器，回退到标准模型渲染
        hat.visible = true;
        matrices.pushPose();
        model.root().translateAndRotate(matrices);
        head.translateAndRotate(matrices);
        matrices.pushPose();
        hat.translateAndRotate(matrices);
        boolean renderedVoxelLayer = SkinOuterLayerVoxelRenderer.renderHeadHat(matrices, vertexConsumers.getBuffer(renderLayer),
                texture, light, OverlayTexture.NO_OVERLAY);
        matrices.popPose();
        if (!renderedVoxelLayer) {
            hat.render(matrices, vertexConsumers.getBuffer(renderLayer), light, OverlayTexture.NO_OVERLAY);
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
