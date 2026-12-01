package com.kuilunfuzhe.monvhua.renderer.body.special;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ResolvableProfile;

/**
 * 身体部件特殊模型渲染器的抽象基类，用于在物品展示/掉落物上下文中渲染自定义皮肤模型部件（头、躯干、手臂、腿）。
 * 子类只需覆写 {@link #renderModel} 和 {@link #getExtents} 即可实现具体部件的渲染逻辑。
 *
 * <h3>Data获取优先级</h3>
 * {@link #extractArgument} 按以下优先级解析渲染数据：
 * <ol>
 *   <li>先检查NBT中的 {@code local_skin} 字段（内置皮肤）</li>
 *   <li>再通过 {@code PROFILE} 组件获取玩家皮肤纹理</li>
 *   <li>均不存在时回退到分辨率皮肤</li>
 * </ol>
 */
public abstract class BodyPartSpecialModelRenderer implements SpecialModelRenderer<BodyPartSpecialModelRenderer.Data> {
    /**
     * 渲染数据记录：封装渲染层、纹理标识和手臂模型类型。
     * @param layer 渲染层（使用EntityCutoutNoCull避免裁剪）
     * @param texture 皮肤纹理的Identifier
     * @param armModel 手臂模型类型："default"为标准手臂，"slim"为纤细手臂
     */
    public record Data(RenderType layer, ResourceLocation texture, String armModel, @Nullable CompoundTag customData) {
        public Data(RenderType layer, ResourceLocation texture, String armModel) {
            this(layer, texture, armModel, null);
        }

        /** 根据SkinTextures构造默认的Data（armModel默认为"default"） */
        static Data of(PlayerSkin textures) {
            return new Data(RenderType.entityCutoutNoCull(textures.texture()), textures.texture(), "default");
        }
    }

    /** 默认渲染数据，使用当前客户端玩家皮肤构造，作为ItemStack无数据时的回退值 */
    protected final Data defaultData;

    public BodyPartSpecialModelRenderer(EntityModelSet entityModels) {
        var session = Minecraft.getInstance().getUser();
        GameProfile profile = new GameProfile(session.getProfileId(), session.getName());
        PlayerSkin textures = Minecraft.getInstance().getSkinManager().getInsecureSkin(profile);
        this.defaultData = Data.of(textures);
    }

    /**
     * 执行渲染：设置物品展示坐标系（平移→旋转180°→镜像翻转），然后委托给子类的renderModel。
     */
    @Override
    public void render(@Nullable Data data, ItemDisplayContext displayContext, PoseStack matrices,
                       MultiBufferSource vertexConsumers, int light, int overlay, boolean leftHanded) {
        Data actualData = data != null ? data : this.defaultData;
        if(displayContext!=ItemDisplayContext.NONE && actualData.customData()!=null && actualData.customData().contains("corpse_pose")) {
            var fallback=actualData.customData().copy();fallback.remove("corpse_pose");
            actualData=new Data(actualData.layer(),actualData.texture(),actualData.armModel(),fallback);
        }
        RenderType renderLayer = actualData.layer();

        matrices.pushPose();
        // 将原点平移到方块中心（物品展示默认原点在方块中心）
        matrices.translate(0.5F, 0.0F, 0.5F);
        // 绕Y轴旋转180°使模型正面朝向玩家
        matrices.mulPose(Axis.YP.rotationDegrees(180.0F));
        // 镜像翻转（X和Y轴取反）以匹配物品展示时的坐标系
        matrices.scale(-1.0F, -1.0F, 1.0F);
        matrices.translate(0.0F, 0.0F, 0.0F);

        renderModel(matrices, vertexConsumers, renderLayer, light, overlay, actualData);

        matrices.popPose();
    }

    /** 由子类实现的模型渲染方法，在已设置好的坐标系中执行具体部件的绘制 */
    protected abstract void renderModel(PoseStack matrices, MultiBufferSource vertexConsumers,
                                        RenderType renderLayer, int light, int overlay, Data data);

    /**
     * 从ItemStack中解析渲染数据，优先级如下：
     * <ol>
     *   <li>NBT {@code CUSTOM_DATA.local_skin} → 内置皮肤纹理</li>
     *   <li>{@code PROFILE} 组件 → 玩家皮肤纹理（可附带arm_model）</li>
     *   <li>以上都不存在 → 返回null，调用方使用defaultData</li>
     * </ol>
     */
    @Nullable
    @Override
    public Data extractArgument(ItemStack stack) {
        var pose=com.kuilunfuzhe.monvhua.features.forensics.CorpsePoseRecord.read(com.kuilunfuzhe.monvhua.features.forensics.CorpsePoseRecord.data(stack));
        if(pose.isPresent()) {
            var n=com.kuilunfuzhe.monvhua.features.forensics.CorpsePoseRecord.data(stack);
            String shape=pose.get().armModel();
            ResourceLocation texture=ResourceLocation.withDefaultNamespace("textures/entity/player/"+(shape.equals("slim")?"slim/alex.png":"wide/steve.png"));
            if(n.contains("local_skin")) texture=ResourceLocation.fromNamespaceAndPath("monvhua","textures/local_skin/"+n.getStringOr("local_skin","")+".png");
            else if(stack.get(DataComponents.PROFILE)!=null) {
                var profile=stack.get(DataComponents.PROFILE).pollResolve();
                if(profile!=null) {var skin=Minecraft.getInstance().getSkinManager().getInsecureSkin(profile.gameProfile(),null);if(skin!=null)texture=skin.texture();}
            }
            return new Data(RenderType.entityCutoutNoCull(texture),texture,shape,n);
        }
        String armModel = "default";

        // 优先检查NBT中的local_skin字段——内置皮肤路径
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            CompoundTag nbt = customData.copyTag();
            Optional<String> localSkin = nbt.getString("local_skin");
            if (localSkin.isPresent()) {
                armModel = nbt.getString("arm_model").orElse("default");
                ResourceLocation localTexture = ResourceLocation.fromNamespaceAndPath("monvhua", "textures/local_skin/" + localSkin.get() + ".png");
                return new Data(RenderType.entityCutoutNoCull(localTexture), localTexture, armModel, nbt);
            }
        }

        ResolvableProfile profile = stack.get(DataComponents.PROFILE);
        if (profile == null) {
            if(customData!=null && customData.copyTag().contains("arm_model")) {
                var n=customData.copyTag();String shape=n.getStringOr("arm_model","slim");
                ResourceLocation texture=ResourceLocation.withDefaultNamespace("textures/entity/player/"+(shape.equals("slim")?"slim/alex.png":"wide/steve.png"));
                return new Data(RenderType.entityCutoutNoCull(texture),texture,shape,n);
            }
            return null;
        }
        ResolvableProfile resolved = profile.pollResolve();
        if (resolved == null) return null;
        PlayerSkin textures = Minecraft.getInstance().getSkinManager()
                .getInsecureSkin(resolved.gameProfile(), null);
        if (textures == null) return null;
        armModel = textures.model() == PlayerSkin.Model.SLIM ? "slim" : "default";

        if (customData != null) {
            String model = customData.copyTag().getString("arm_model").orElse("");
            if (!model.isEmpty()) {
                armModel = model;
            }
        }

        return new Data(RenderType.entityCutoutNoCull(textures.texture()), textures.texture(), armModel, customData != null ? customData.copyTag() : null);
    }

    @Override
    public abstract void getExtents(Set<Vector3f> vertices);

    /** 未烘焙的渲染器，用于Codec序列化/反序列化和模型烘焙流程 */
    public abstract static class Unbaked implements SpecialModelRenderer.Unbaked {
        @Override
        public abstract SpecialModelRenderer<?> bake(EntityModelSet entityModels);
    }
}
