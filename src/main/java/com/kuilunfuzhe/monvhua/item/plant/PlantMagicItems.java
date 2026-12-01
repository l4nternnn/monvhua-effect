package com.kuilunfuzhe.monvhua.item.plant;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

public final class PlantMagicItems {
    public static final String PLANT_WAND_ID = "plant_wand";
    public static PlantMagicItem PLANT_WAND;

    private PlantMagicItems() {
    }

    public static void initialize() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("monvhua", PLANT_WAND_ID);
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        PLANT_WAND = new PlantMagicItem(new Item.Properties()
                .setId(key)
                .stacksTo(1));

        Registry.register(BuiltInRegistries.ITEM, id, PLANT_WAND);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
                .register(entries -> entries.accept(PLANT_WAND));
    }
}
