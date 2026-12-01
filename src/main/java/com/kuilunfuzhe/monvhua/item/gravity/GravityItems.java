package com.kuilunfuzhe.monvhua.item.gravity;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

public final class GravityItems {
    public static final String GRAVITY_WAND_ID = "gravity_wand";
    public static final String GRAVITY_DEBUG_STICK_ID = "gravity_debug_stick";
    public static GravityWandItem GRAVITY_WAND;
    public static GravityDebugStickItem GRAVITY_DEBUG_STICK;

    private GravityItems() {
    }

    public static void initialize() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("monvhua", GRAVITY_WAND_ID);
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        GRAVITY_WAND = new GravityWandItem(new Item.Properties()
                .setId(key)
                .stacksTo(1));
        ResourceLocation debugId = ResourceLocation.fromNamespaceAndPath("monvhua", GRAVITY_DEBUG_STICK_ID);
        ResourceKey<Item> debugKey = ResourceKey.create(Registries.ITEM, debugId);
        GRAVITY_DEBUG_STICK = new GravityDebugStickItem(new Item.Properties()
                .setId(debugKey)
                .stacksTo(1));

        Registry.register(BuiltInRegistries.ITEM, id, GRAVITY_WAND);
        Registry.register(BuiltInRegistries.ITEM, debugId, GRAVITY_DEBUG_STICK);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
                .register(entries -> {
                    entries.accept(GRAVITY_WAND);
                    entries.accept(GRAVITY_DEBUG_STICK);
                });
    }
}
