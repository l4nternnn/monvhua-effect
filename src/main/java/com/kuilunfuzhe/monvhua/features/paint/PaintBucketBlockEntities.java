package com.kuilunfuzhe.monvhua.features.paint;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import com.kuilunfuzhe.monvhua.item.paint.PaintItems;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class PaintBucketBlockEntities {
    public static final BlockEntityType<PaintBucketBlockEntity> PAINT_BUCKET_BLOCK_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "paint_bucket"),
            FabricBlockEntityTypeBuilder.create(PaintBucketBlockEntity::new, PaintItems.PAINT_BUCKET_BLOCK).build()
    );

    private PaintBucketBlockEntities() {
    }

    public static void initialize() {
    }
}
