package com.kuilunfuzhe.monvhua.item.area_tip;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

public final class AreaTipItems {
    public static final String AREA_TIP_STICK_ID = "area_tip_stick";
    public static AreaTipStickItem AREA_TIP_STICK;

    private AreaTipItems() {
    }

    public static void initialize() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("monvhua", AREA_TIP_STICK_ID);
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        AREA_TIP_STICK = new AreaTipStickItem(new Item.Properties()
                .setId(key)
                .stacksTo(1));
        Registry.register(BuiltInRegistries.ITEM, id, AREA_TIP_STICK);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
                .register(entries -> entries.accept(AREA_TIP_STICK));
    }
}
