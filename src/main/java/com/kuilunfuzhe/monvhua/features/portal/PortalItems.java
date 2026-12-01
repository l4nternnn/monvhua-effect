package com.kuilunfuzhe.monvhua.features.portal;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public final class PortalItems {
    public static final Block PORTAL_BLOCK;
    public static final BlockItem PORTAL_ITEM;
    public static final Block FRAME_BLOCK;
    public static final BlockItem FRAME_ITEM;

    static {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "light_portal");
        ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id);
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id);
        ResourceLocation frameId = ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "light_portal_frame");
        ResourceKey<Block> frameBlockKey = ResourceKey.create(Registries.BLOCK, frameId);
        ResourceKey<Item> frameItemKey = ResourceKey.create(Registries.ITEM, frameId);

        PORTAL_BLOCK = new PortalBlock(BlockBehaviour.Properties.of()
                .setId(blockKey)
                .mapColor(MapColor.COLOR_CYAN)
                .strength(1.5F, 6.0F)
                .lightLevel(state -> 9)
                .noOcclusion()
                .pushReaction(PushReaction.DESTROY));
        PORTAL_ITEM = new BlockItem(PORTAL_BLOCK, new Item.Properties()
                .setId(itemKey)
                .stacksTo(16));
        FRAME_BLOCK = new PortalFrameBlock(BlockBehaviour.Properties.of()
                .setId(frameBlockKey)
                .mapColor(MapColor.COLOR_CYAN)
                .strength(3.0F, 9.0F)
                .requiresCorrectToolForDrops()
                .lightLevel(state -> 3)
                .pushReaction(PushReaction.BLOCK));
        FRAME_ITEM = new BlockItem(FRAME_BLOCK, new Item.Properties()
                .setId(frameItemKey)
                .stacksTo(64));
    }

    private PortalItems() {
    }

    public static void initialize() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "light_portal");
        ResourceLocation frameId = ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "light_portal_frame");
        Registry.register(BuiltInRegistries.BLOCK, id, PORTAL_BLOCK);
        Registry.register(BuiltInRegistries.ITEM, id, PORTAL_ITEM);
        Registry.register(BuiltInRegistries.BLOCK, frameId, FRAME_BLOCK);
        Registry.register(BuiltInRegistries.ITEM, frameId, FRAME_ITEM);
        PortalBlockEntities.initialize();
        PortalManager.initialize();

        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> entries.accept(FRAME_ITEM));
    }
}
