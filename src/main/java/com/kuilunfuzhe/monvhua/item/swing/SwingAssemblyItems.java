package com.kuilunfuzhe.monvhua.item.swing;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

public final class SwingAssemblyItems {
    public static final String ID = "assemble_stick";
    public static Item ASSEMBLE_STICK;
    private SwingAssemblyItems() {}
    public static void initialize() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("monvhua", ID);
        ASSEMBLE_STICK = Registry.register(BuiltInRegistries.ITEM, id,
                new Item(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).stacksTo(1)));
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> entries.accept(ASSEMBLE_STICK));
    }
}
