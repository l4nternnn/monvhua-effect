package com.kuilunfuzhe.monvhua.features.paint.drawingboard;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import com.kuilunfuzhe.monvhua.item.modblock.ModBlocks;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class DrawingBoardBlockEntities {
    public static final BlockEntityType<DrawingBoardBlockEntity> DRAWING_BOARD_BLOCK_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "drawing_board"),
            FabricBlockEntityTypeBuilder.create(DrawingBoardBlockEntity::new, ModBlocks.DRAWING_BOARD).build()
    );

    private DrawingBoardBlockEntities() {
    }

    public static void initialize() {
    }
}
