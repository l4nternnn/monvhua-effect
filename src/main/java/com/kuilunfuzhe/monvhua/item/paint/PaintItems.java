package com.kuilunfuzhe.monvhua.item.paint;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import com.kuilunfuzhe.monvhua.features.paint.PaintBucketBlock;
import com.kuilunfuzhe.monvhua.features.paint.PaintBucketBlockEntities;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public final class PaintItems {
    public static final PaintBrushItem PAINT_BRUSH;
    public static final PaintBrushItem PAINT_SPRAY_CAN;
    public static final PaintEraserItem ERASER;
    public static final PaintPaperItem PAINT_PAPER;
    public static final Block PAINT_BUCKET_BLOCK;
    public static final PaintBucketItem PAINT_BUCKET;

    static {
        ResourceLocation brushId = ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "paint_brush");
        ResourceKey<Item> brushKey = ResourceKey.create(Registries.ITEM, brushId);
        PAINT_BRUSH = new PaintBrushItem(new Item.Properties()
                .setId(brushKey)
                .stacksTo(1));

        ResourceLocation sprayCanId = ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "paint_spray_can");
        ResourceKey<Item> sprayCanKey = ResourceKey.create(Registries.ITEM, sprayCanId);
        PAINT_SPRAY_CAN = new PaintBrushItem(new Item.Properties()
                .setId(sprayCanKey)
                .stacksTo(1));

        ResourceLocation eraserId = ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "eraser");
        ResourceKey<Item> eraserKey = ResourceKey.create(Registries.ITEM, eraserId);
        ERASER = new PaintEraserItem(new Item.Properties()
                .setId(eraserKey)
                .stacksTo(1));

        ResourceLocation paperId = ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "paint_paper");
        ResourceKey<Item> paperKey = ResourceKey.create(Registries.ITEM, paperId);
        PAINT_PAPER = new PaintPaperItem(new Item.Properties()
                .setId(paperKey)
                .stacksTo(64)
                .component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true));

        ResourceLocation bucketId = ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "paint_bucket");
        ResourceKey<Block> bucketBlockKey = ResourceKey.create(Registries.BLOCK, bucketId);
        ResourceKey<Item> bucketKey = ResourceKey.create(Registries.ITEM, bucketId);
        PAINT_BUCKET_BLOCK = new PaintBucketBlock(BlockBehaviour.Properties.of()
                .setId(bucketBlockKey)
                .mapColor(MapColor.METAL)
                .strength(1.5F, 3.0F)
                .noOcclusion()
                .pushReaction(PushReaction.DESTROY));
        PAINT_BUCKET = new PaintBucketItem(PAINT_BUCKET_BLOCK, new Item.Properties()
                .setId(bucketKey)
                .stacksTo(1));
    }

    private PaintItems() {
    }

    public static void initialize() {
        Registry.register(BuiltInRegistries.ITEM, ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "paint_brush"), PAINT_BRUSH);
        Registry.register(BuiltInRegistries.ITEM, ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "paint_spray_can"), PAINT_SPRAY_CAN);
        Registry.register(BuiltInRegistries.ITEM, ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "eraser"), ERASER);
        Registry.register(BuiltInRegistries.ITEM, ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "paint_paper"), PAINT_PAPER);
        Registry.register(BuiltInRegistries.BLOCK, ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "paint_bucket"), PAINT_BUCKET_BLOCK);
        Registry.register(BuiltInRegistries.ITEM, ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "paint_bucket"), PAINT_BUCKET);
        PaintBucketBlockEntities.initialize();
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> {
            entries.accept(PAINT_BRUSH);
            entries.accept(PAINT_SPRAY_CAN);
            entries.accept(ERASER);
            entries.accept(PAINT_PAPER);
            entries.accept(PAINT_BUCKET);
        });
    }
}
