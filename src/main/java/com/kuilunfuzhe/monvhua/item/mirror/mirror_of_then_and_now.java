package com.kuilunfuzhe.monvhua.item.mirror;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

/**
 * 古今镜物品的注册入口。
 * 负责创建MirrorOfThenAndNowItem实例，注册到物品注册表，并加入工具栏物品组。
 */
public final class mirror_of_then_and_now {
    /** 物品注册ID字符串 */
    public static final String ITEM_ID = "mirror_of_then_and_now";
    /** 古今镜物品实例，初始化后赋值 */
    public static Item MIRROR_ITEM;

    /**
     * 初始化古今镜物品：创建实例、注册到注册表、添加到工具栏物品组。
     */
    public static void initialize() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("monvhua", ITEM_ID);
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        Item.Properties settings = new Item.Properties()
                .setId(key)
                .stacksTo(1);
        MIRROR_ITEM = new MirrorOfThenAndNowItem(settings);

        Registry.register(BuiltInRegistries.ITEM, id, MIRROR_ITEM);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
                .register(entries -> entries.accept(MIRROR_ITEM));
    }
}
