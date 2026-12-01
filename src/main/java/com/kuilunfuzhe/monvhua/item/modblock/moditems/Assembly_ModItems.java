package com.kuilunfuzhe.monvhua.item.modblock.moditems;

import com.kuilunfuzhe.monvhua.item.modblock.ModBlocks;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

/**
 * 身体部件方块物品注册类
 * 为 ModBlocks 中定义的 6 个身体部件方块创建对应的 BlockItem，并注册到物品注册表和"建筑方块"创造模式分组
 */
public class Assembly_ModItems {
    public static final BlockItem TORSO_ITEM;
    public static final BlockItem LEFT_ARM_ITEM;
    public static final BlockItem RIGHT_ARM_ITEM;
    public static final BlockItem LEFT_LEG_ITEM;
    public static final BlockItem RIGHT_LEG_ITEM;
    public static final BlockItem HEAD_ITEM;
    public static final BlockItem SKELETAL_TORSO_ITEM;
    public static final BlockItem SKELETAL_HEAD_ITEM;
    public static final BlockItem SKELETAL_LEFT_ARM_ITEM;
    public static final BlockItem SKELETAL_RIGHT_ARM_ITEM;
    public static final BlockItem SKELETAL_LEFT_LEG_ITEM;
    public static final BlockItem SKELETAL_RIGHT_LEG_ITEM;
    public static final BlockItem DRAWING_BOARD_ITEM;

    // 静态初始化块：在类加载时创建所有身体部件 BlockItem，确保字段定义在注册之前
    static {
        TORSO_ITEM = createBlockItem("torso", ModBlocks.TORSO);
        LEFT_ARM_ITEM = createBlockItem("left_arm", ModBlocks.LEFT_ARM);
        RIGHT_ARM_ITEM = createBlockItem("right_arm", ModBlocks.RIGHT_ARM);
        LEFT_LEG_ITEM = createBlockItem("left_leg", ModBlocks.LEFT_LEG);
        RIGHT_LEG_ITEM = createBlockItem("right_leg", ModBlocks.RIGHT_LEG);
        HEAD_ITEM = createBlockItem("head", ModBlocks.HEAD);
        SKELETAL_TORSO_ITEM = createBlockItem("skeletal_torso", ModBlocks.SKELETAL_TORSO);
        SKELETAL_HEAD_ITEM = createBlockItem("skeletal_head", ModBlocks.SKELETAL_HEAD);
        SKELETAL_LEFT_ARM_ITEM = createBlockItem("skeletal_left_arm", ModBlocks.SKELETAL_LEFT_ARM);
        SKELETAL_RIGHT_ARM_ITEM = createBlockItem("skeletal_right_arm", ModBlocks.SKELETAL_RIGHT_ARM);
        SKELETAL_LEFT_LEG_ITEM = createBlockItem("skeletal_left_leg", ModBlocks.SKELETAL_LEFT_LEG);
        SKELETAL_RIGHT_LEG_ITEM = createBlockItem("skeletal_right_leg", ModBlocks.SKELETAL_RIGHT_LEG);
        DRAWING_BOARD_ITEM = createBlockItem("drawing_board", ModBlocks.DRAWING_BOARD);
    }

    /**
     * 创建方块对应的物品形式（BlockItem）
     * @param path  物品注册 ID 路径
     * @param block 关联的方块实例
     * @return 配置好注册键和最大堆叠数（64）的 BlockItem
     */
    private static BlockItem createBlockItem(String path, net.minecraft.world.level.block.Block block) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("monvhua", path);
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        Item.Properties settings = new Item.Properties()
                .setId(key)
                .stacksTo(64); // 身体部件方块的物品形式可堆叠 64 个
        return new BlockItem(block, settings);
    }


    /**
     * 执行初始化：将所有 BlockItem 注册到注册表，并添加到创造模式"建筑方块"分组
     */
    public static void initialize() {

        // 注册所有 BlockItem
        register(TORSO_ITEM, "torso");
        register(LEFT_ARM_ITEM, "left_arm");
        register(RIGHT_ARM_ITEM, "right_arm");
        register(LEFT_LEG_ITEM, "left_leg");
        register(RIGHT_LEG_ITEM, "right_leg");
        register(HEAD_ITEM, "head");
        register(SKELETAL_TORSO_ITEM, "skeletal_torso");
        register(SKELETAL_HEAD_ITEM, "skeletal_head");
        register(SKELETAL_LEFT_ARM_ITEM, "skeletal_left_arm");
        register(SKELETAL_RIGHT_ARM_ITEM, "skeletal_right_arm");
        register(SKELETAL_LEFT_LEG_ITEM, "skeletal_left_leg");
        register(SKELETAL_RIGHT_LEG_ITEM, "skeletal_right_leg");
        register(DRAWING_BOARD_ITEM, "drawing_board");


        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.BUILDING_BLOCKS)
                .register(entries -> {
                    entries.accept(TORSO_ITEM);
                    entries.accept(LEFT_ARM_ITEM);
                    entries.accept(RIGHT_ARM_ITEM);
                    entries.accept(LEFT_LEG_ITEM);
                    entries.accept(RIGHT_LEG_ITEM);
                    entries.accept(HEAD_ITEM);
                    entries.accept(SKELETAL_TORSO_ITEM);
                    entries.accept(SKELETAL_HEAD_ITEM);
                    entries.accept(SKELETAL_LEFT_ARM_ITEM);
                    entries.accept(SKELETAL_RIGHT_ARM_ITEM);
                    entries.accept(SKELETAL_LEFT_LEG_ITEM);
                    entries.accept(SKELETAL_RIGHT_LEG_ITEM);
                    entries.accept(DRAWING_BOARD_ITEM);
                });
    }

    private static void register(BlockItem item, String path) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("monvhua", path);
        Registry.register(BuiltInRegistries.ITEM, id, item);
    }
}

