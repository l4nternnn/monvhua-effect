package com.kuilunfuzhe.monvhua.features.block_hole;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import com.kuilunfuzhe.monvhua.item.block_hole.BlockHoleItems;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class BlockHoleBlockEntities {
    public static final BlockEntityType<BlockHoleBlockEntity> BLOCK_HOLE_BLOCK_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "block_hole"),
            FabricBlockEntityTypeBuilder.create(BlockHoleBlockEntity::new, BlockHoleItems.BLOCK_HOLE_BLOCK).build()
    );

    private BlockHoleBlockEntities() {
    }

    public static void initialize() {
    }
}
