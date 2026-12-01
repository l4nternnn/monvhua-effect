package com.kuilunfuzhe.monvhua.item.block_hole;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import com.kuilunfuzhe.monvhua.features.block_hole.BlockHoleBlock;
import com.kuilunfuzhe.monvhua.features.block_hole.BlockHoleBlockEntities;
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

public final class BlockHoleItems {
    public static final Block BLOCK_HOLE_BLOCK;
    public static final BlockItem BLOCK_HOLE_ITEM;

    static {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "block_hole");
        ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id);
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id);

        BLOCK_HOLE_BLOCK = new BlockHoleBlock(BlockBehaviour.Properties.of()
                .setId(blockKey)
                .mapColor(MapColor.COLOR_BLACK)
                .strength(2.0F, 6.0F)
                .lightLevel(state -> 6)
                .noOcclusion()
                .pushReaction(PushReaction.DESTROY));
        BLOCK_HOLE_ITEM = new BlockItem(BLOCK_HOLE_BLOCK, new Item.Properties()
                .setId(itemKey)
                .stacksTo(64));
    }

    private BlockHoleItems() {
    }

    public static void initialize() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "block_hole");
        Registry.register(BuiltInRegistries.BLOCK, id, BLOCK_HOLE_BLOCK);
        Registry.register(BuiltInRegistries.ITEM, id, BLOCK_HOLE_ITEM);
        BlockHoleBlockEntities.initialize();

        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.BUILDING_BLOCKS).register(entries -> entries.accept(BLOCK_HOLE_ITEM));
    }
}
