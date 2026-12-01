package com.kuilunfuzhe.monvhua.item.commandpanel;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

public final class CommandPanelItems {
    public static final Item COMMAND_PANEL = register("command_panel");
    private CommandPanelItems() {}
    private static Item register(String name) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("monvhua", name);
        Item item = new CommandPanelItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).stacksTo(1));
        return Registry.register(BuiltInRegistries.ITEM, id, item);
    }
    public static void initialize() {
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> entries.accept(COMMAND_PANEL));
    }
}
