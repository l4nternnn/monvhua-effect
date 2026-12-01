package com.kuilunfuzhe.monvhua.model;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.resources.ResourceLocation;

/**
 * 注册本模组使用的所有{@link ModelLayerLocation}，供渲染器通过{@link EntityModelLayerHelper}查找对应的模型定义。
 *
 * <p>注意：COMBINED_BODY和COMBINED_BODY_SLIM共享同一个纹理路径{@code combined_body}，
 * 通过第二个参数{@code "main"}/{@code "slim"}区分体型，而非创建两个独立路径。</p>
 */
public class ModModelLayers {

    /** 全身模型层（默认体型，手臂4像素宽） */
    public static final ModelLayerLocation COMBINED_BODY = new ModelLayerLocation(ResourceLocation.
            fromNamespaceAndPath("monvhua", "combined_body"), "main");

    /** 全身模型层（Slim体型，手臂3像素宽），与COMBINED_BODY共享combined_body路径 */
    public static final ModelLayerLocation COMBINED_BODY_SLIM = new ModelLayerLocation(ResourceLocation.
            fromNamespaceAndPath("monvhua", "combined_body"), "slim");

    /** 躯干模型层 */
    public static final ModelLayerLocation TORSO = new ModelLayerLocation(ResourceLocation.
            fromNamespaceAndPath("monvhua", "torso"), "main");

    /** 左臂模型层（默认体型，4像素宽） */
    public static final ModelLayerLocation LEFT_ARM = new ModelLayerLocation(ResourceLocation.
            fromNamespaceAndPath("monvhua", "left_arm"), "main");

    /** 右臂模型层（默认体型，4像素宽） */
    public static final ModelLayerLocation RIGHT_ARM = new ModelLayerLocation(ResourceLocation.
            fromNamespaceAndPath("monvhua", "right_arm"), "main");

    /** 左腿模型层 */
    public static final ModelLayerLocation LEFT_LEG = new ModelLayerLocation(ResourceLocation.
            fromNamespaceAndPath("monvhua", "left_leg"), "main");

    /** 右腿模型层 */
    public static final ModelLayerLocation RIGHT_LEG = new ModelLayerLocation(ResourceLocation.
            fromNamespaceAndPath("monvhua", "right_leg"), "main");

    /** 左臂模型层（Slim体型，3像素宽），与LEFT_ARM共享left_arm路径 */
    public static final ModelLayerLocation LEFT_ARM_SLIM = new ModelLayerLocation(ResourceLocation.
            fromNamespaceAndPath("monvhua", "left_arm"), "slim");

    /** 右臂模型层（Slim体型，3像素宽），与RIGHT_ARM共享right_arm路径 */
    public static final ModelLayerLocation RIGHT_ARM_SLIM = new ModelLayerLocation(ResourceLocation.
            fromNamespaceAndPath("monvhua", "right_arm"), "slim");

    /** 头部模型层 */
    public static final ModelLayerLocation HEAD = new ModelLayerLocation(ResourceLocation.
            fromNamespaceAndPath("monvhua", "head"), "main");

}