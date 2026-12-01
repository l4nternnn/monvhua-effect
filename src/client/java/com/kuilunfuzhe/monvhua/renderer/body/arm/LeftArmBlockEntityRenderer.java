package com.kuilunfuzhe.monvhua.renderer.body.arm;

import com.kuilunfuzhe.monvhua.model.ModModelLayers;
import com.kuilunfuzhe.monvhua.model.arm.LeftArmModel;
import com.kuilunfuzhe.monvhua.model.arm.LeftArmSlimModel;
import com.kuilunfuzhe.monvhua.features.block.body.arm.LeftArmBlock;
import com.kuilunfuzhe.monvhua.features.block.body.arm.LeftArmBlockEntity;
import com.kuilunfuzhe.monvhua.renderer.body.SkinOuterLayerVoxelRenderer;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.SkullModelBase;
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
 * 左臂方块实体渲染器。
 * 负责在方块世界中渲染玩家左臂模型，支持普通和细手臂（Slim）两种皮肤模型，
 * 根据方块的朝向自动旋转模型，并从玩家Profile或UUID获取皮肤纹理。
 */
public class LeftArmBlockEntityRenderer implements BlockEntityRenderer<LeftArmBlockEntity> {
    /** 普通左臂模型 */
    private final LeftArmModel model;
    /** 细手臂（Slim）皮肤左臂模型 */
    private final LeftArmSlimModel slimModel;

    /**
     * 从模型层注册表中获取左臂模型部件并初始化渲染器。
     */
    public LeftArmBlockEntityRenderer(BlockEntityRendererProvider.Context ctx) {
        this.model = new LeftArmModel(ctx.bakeLayer(ModModelLayers.LEFT_ARM));
        this.slimModel = new LeftArmSlimModel(ctx.bakeLayer(ModModelLayers.LEFT_ARM_SLIM));
    }

    /**
     * 渲染左臂方块实体。
     * 渲染流程：放置变换矩阵 → 获取皮肤纹理 → 选择模型 → 先渲染内层（手臂主体）→ 再渲染外层（袖子/体素）
     *
     * @param entity 左臂方块实体，包含皮肤类型、所有者信息等
     * @param tickDelta 帧插值时间，用于平滑动画
     * @param matrices 矩阵栈，用于累积变换
     * @param vertexConsumers 顶点消费者提供器，用于获取渲染缓冲
     * @param light 光照值（天空光+方块光打包）
     * @param overlay 覆盖纹理UV坐标
     * @param cameraPos 相机位置，用于计算相对偏移
     */
    @Override
    public void render(LeftArmBlockEntity entity, float tickDelta, PoseStack matrices,
                       MultiBufferSource vertexConsumers, int light, int overlay, Vec3 cameraPos) {
        Direction direction = entity.getBlockState().getValue(LeftArmBlock.FACING);
        float yaw = getYawFromDirection(direction);

        matrices.pushPose();
        // 将模型原点偏移至方块左前侧（X=0.4偏左，Z=0.6偏前），使左臂居中显示
        matrices.translate(0.4F, 0.0F, 0.6F);
        // 根据方块朝向旋转模型，使正面始终朝向预设方向
        matrices.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        // Y轴和Z轴翻转：修正Minecraft坐标系差异，使模型正面朝外（-Y倒置，-Z镜像）
        matrices.scale(1.00F, -1.0F, -1.0F);
        // 微调归零（预留调整空间）
        matrices.translate(0.0F, 0.0F, 0.0F);

        // 获取皮肤纹理：优先使用本地皮肤，否则通过三级回退策略获取
        String localSkin = entity.getLocalSkin();
        ResourceLocation texture;
        if (localSkin != null) {
            texture = ResourceLocation.fromNamespaceAndPath("monvhua", "textures/local_skin/" + localSkin + ".png");
        } else {
            texture = getSkinTexture(entity.getOwner(), entity.getPlayerUuid());
        }

        // 根据皮肤类型选择对应模型：slim用细手臂模型，否则用普通模型
        boolean slim = "slim".equals(entity.getSkinType());
        SkullModelBase activeModel = slim ? slimModel : model;
        activeModel.setupAnim(0, yaw, 0);

        // 获取左臂模型部件及其外层（袖子）
        ModelPart arm = activeModel.root().getChild(PartNames.LEFT_ARM);
        ModelPart sleeve = arm.getChild("left_sleeve");
        // 先隐藏袖子，仅渲染手臂内层主体
        sleeve.visible = false;

        RenderType renderLayer = RenderType.entityCutoutNoCull(texture);
        activeModel.renderToBuffer(matrices, vertexConsumers.getBuffer(renderLayer), light, OverlayTexture.NO_OVERLAY);

        // 显示袖子，渲染外层：优先使用体素渲染器，回退到标准模型渲染
        sleeve.visible = true;
        matrices.pushPose();
        activeModel.root().translateAndRotate(matrices);
        arm.translateAndRotate(matrices);
        matrices.pushPose();
        sleeve.translateAndRotate(matrices);
        boolean renderedVoxelLayer = SkinOuterLayerVoxelRenderer.renderLeftSleeve(matrices, vertexConsumers.getBuffer(renderLayer),
                texture, light, OverlayTexture.NO_OVERLAY, slim);
        matrices.popPose();
        if (!renderedVoxelLayer) {
            // 体素渲染器未处理时，使用标准模型渲染袖子
            sleeve.render(matrices, vertexConsumers.getBuffer(renderLayer), light, OverlayTexture.NO_OVERLAY);
        }
        matrices.popPose();

        matrices.popPose();
    }

    /**
     * 获取皮肤纹理的三级回退策略：
     * 1. 优先从方块实体的ProfileComponent获取皮肤纹理（正版/离线玩家的完整Profile）
     * 2. 回退到通过UUID构建临时GameProfile查询Mojang API获取离线皮肤
     * 3. 最终回退到默认纹理 "textures/block/torso.png"
     */
    private ResourceLocation getSkinTexture(@Nullable ResolvableProfile owner, @Nullable UUID playerUuid) {
        // 第一级：尝试从完整Profile获取纹理（含正版皮肤和披风数据）
        if (owner != null && owner.gameProfile() != null) {
            GameProfile profile = owner.gameProfile();
            if (!profile.getProperties().get("textures").isEmpty()) {
                return Minecraft.getInstance()
                        .getSkinManager()
                        .getInsecureSkin(profile)
                        .texture();
            }
        }
        // 第二级：以UUID构建临时Profile，尝试从SkinProvider缓存/Api查询皮肤
        if (playerUuid != null) {
            GameProfile fallbackProfile = new GameProfile(playerUuid, "");
            return Minecraft.getInstance()
                    .getSkinManager()
                    .getInsecureSkin(fallbackProfile)
                    .texture();
        }
        // 第三级：返回mod自带的默认纹理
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
