package com.kuilunfuzhe.monvhua.item.gazeguidance;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

/**
 * 凝视诱导物品注册类
 * 负责注册魔法棒（MagicStickItem）物品，并将其添加到"工具"物品栏分组中
 */
public class ModItems {
    /** 魔法棒物品实例（最大堆叠数 1） */
    public static final MagicStickItem MAGIC_STICK;

    // 在 static 块中创建物品设置并实例化魔法棒，确保字段赋值在注册之前完成
    static {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("monvhua", "magic_stick");
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        Item.Properties settings = new Item.Properties()
                .setId(key)
                .stacksTo(1); // 魔法棒只能持有一个
        MAGIC_STICK = new MagicStickItem(settings);
    }

    /**
     * 执行物品注册：将魔法棒注册到物品注册表，并添加到创造模式"工具"分组
     */
    public static void initialize() {
        Registry.register(BuiltInRegistries.ITEM, ResourceLocation.fromNamespaceAndPath("monvhua", "magic_stick"), MAGIC_STICK);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
                .register(entries -> entries.accept(MAGIC_STICK));
    }
}