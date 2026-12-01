package com.kuilunfuzhe.monvhua.features.portal;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class PortalBlockEntities {
    public static final BlockEntityType<PortalBlockEntity> PORTAL_BLOCK_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "light_portal"),
            FabricBlockEntityTypeBuilder.create(PortalBlockEntity::new, PortalItems.PORTAL_BLOCK).build()
    );

    private PortalBlockEntities() {
    }

    public static void initialize() {
    }
}
