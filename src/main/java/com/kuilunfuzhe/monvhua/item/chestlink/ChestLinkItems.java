package com.kuilunfuzhe.monvhua.item.chestlink;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import com.kuilunfuzhe.monvhua.features.chestlink.ChestLinkServer;

public final class ChestLinkItems {
    public static final ChestLinkItem CHEST_LINK;
    static {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("monvhua", "chest_link");
        CHEST_LINK = new ChestLinkItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).stacksTo(1));
    }
    public static void initialize() {
        Registry.register(BuiltInRegistries.ITEM, ResourceLocation.fromNamespaceAndPath("monvhua", "chest_link"), CHEST_LINK);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> entries.accept(CHEST_LINK));
        ChestLinkItem.registerInteraction();
        ChestLinkServer.initialize();
    }
}
