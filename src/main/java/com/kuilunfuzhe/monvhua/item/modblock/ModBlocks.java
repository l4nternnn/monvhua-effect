package com.kuilunfuzhe.monvhua.item.modblock;

import com.kuilunfuzhe.monvhua.features.block.body.arm.LeftArmBlock;
import com.kuilunfuzhe.monvhua.features.block.body.arm.RightArmBlock;
import com.kuilunfuzhe.monvhua.features.block.body.leg.LeftLegBlock;
import com.kuilunfuzhe.monvhua.features.block.body.head.HeadBlock;
import com.kuilunfuzhe.monvhua.features.block.body.leg.RightLegBlock;
import com.kuilunfuzhe.monvhua.features.block.body.torso.TorsoBlock;
import com.kuilunfuzhe.monvhua.features.block.body_skeletal.SkeletalHeadBlock;
import com.kuilunfuzhe.monvhua.features.block.body_skeletal.SkeletalLeftArmBlock;
import com.kuilunfuzhe.monvhua.features.block.body_skeletal.SkeletalLeftLegBlock;
import com.kuilunfuzhe.monvhua.features.block.body_skeletal.SkeletalRightArmBlock;
import com.kuilunfuzhe.monvhua.features.block.body_skeletal.SkeletalRightLegBlock;
import com.kuilunfuzhe.monvhua.features.block.body_skeletal.SkeletalTorsoBlock;
import com.kuilunfuzhe.monvhua.features.paint.drawingboard.DrawingBoardBlock;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * 身体部件方块注册类
 * 注册魔法少女的 6 个身体部件方块（躯干、左右臂、左右腿、头部），使用统一的 register 辅助方法简化重复代码
 */
public class ModBlocks {
    // 定义 5 个方块实例
    public static final Block TORSO = register("torso",
            TorsoBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F, 1.0F).noOcclusion()
    );

    public static final Block LEFT_ARM = register("left_arm",
            LeftArmBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F, 1.0F).pushReaction(PushReaction.DESTROY));

    public static final Block RIGHT_ARM = register("right_arm",
            RightArmBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F, 1.0F).pushReaction(PushReaction.DESTROY));

    public static final Block LEFT_LEG = register("left_leg",
            LeftLegBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F, 1.0F).pushReaction(PushReaction.DESTROY));

    public static final Block RIGHT_LEG = register("right_leg",
            RightLegBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F, 1.0F).pushReaction(PushReaction.DESTROY));

    public static final Block HEAD = register("head",
            HeadBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F, 1.0F).pushReaction(PushReaction.DESTROY));

    public static final Block SKELETAL_TORSO = register("skeletal_torso",
            SkeletalTorsoBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F, 1.0F).noOcclusion().pushReaction(PushReaction.DESTROY));

    public static final Block SKELETAL_HEAD = register("skeletal_head",
            SkeletalHeadBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F, 1.0F).noOcclusion().pushReaction(PushReaction.DESTROY));

    public static final Block SKELETAL_LEFT_ARM = register("skeletal_left_arm",
            SkeletalLeftArmBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F, 1.0F).noOcclusion().pushReaction(PushReaction.DESTROY));

    public static final Block SKELETAL_RIGHT_ARM = register("skeletal_right_arm",
            SkeletalRightArmBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F, 1.0F).noOcclusion().pushReaction(PushReaction.DESTROY));

    public static final Block SKELETAL_LEFT_LEG = register("skeletal_left_leg",
            SkeletalLeftLegBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F, 1.0F).noOcclusion().pushReaction(PushReaction.DESTROY));

    public static final Block SKELETAL_RIGHT_LEG = register("skeletal_right_leg",
            SkeletalRightLegBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F, 1.0F).noOcclusion().pushReaction(PushReaction.DESTROY));

    public static final Block DRAWING_BOARD = register("drawing_board",
            DrawingBoardBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 3.0F).noOcclusion().pushReaction(PushReaction.DESTROY));

    // 通用注册方法（模仿原版 Blocks 中的 register）
    private static Block register(String path, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties settings) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("monvhua", path)); // 使用你的模组 ID
        Block block = factory.apply(settings.setId(key));
        return Registry.register(BuiltInRegistries.BLOCK, key, block);
    }

    // 供模组主类调用，触发 static 初始化
    public static void initialize() {
        // static 字段会在类加载时自动初始化，此空方法仅用于确保类被加载
    }
}
