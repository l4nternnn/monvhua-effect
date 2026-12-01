package com.kuilunfuzhe.monvhua.entity;

import com.kuilunfuzhe.monvhua.features.gravity.GravityBlockEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import com.kuilunfuzhe.monvhua.features.swing.SwingEntity;

/**
 * 实体类型注册中心。
 * 负责构建和注册模组自定义实体类型（如测试假人），并注册对应的默认属性（生命值、移速等）。
 */
public class ModEntities {

    // 1. 先用 EntityType.Builder 构建 EntityType 对象
    public static final EntityType<TestMannequinEntity> TEST_MANNEQUIN =
            EntityType.Builder.of(TestMannequinEntity::new, MobCategory.MISC)
                    .sized(0.6f,1.8f)   // 设置为玩家大小的碰撞箱
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("monvhua", "test_mannequin"))) ; // 不需要传 Identifier，build() 会生成一个临时 ID，后面再注册

    // 2. 显式注册到注册表（这是标准做法）
    public static final EntityType<GravityBlockEntity> GRAVITY_BLOCK =
            EntityType.Builder.<GravityBlockEntity>of(GravityBlockEntity::new, MobCategory.MISC)
                    .sized(0.98f, 0.98f)
                    .clientTrackingRange(96)
                    .updateInterval(1)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("monvhua", "gravity_block")));
    public static final EntityType<SwingEntity> SWING = EntityType.Builder.<SwingEntity>of(SwingEntity::new, MobCategory.MISC)
            .sized(0.1f, 0.1f).clientTrackingRange(96).updateInterval(1)
            .build(ResourceKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("monvhua", "swing")));

    public static void register() {
        Registry.register(BuiltInRegistries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath("monvhua", "test_mannequin"),
                TEST_MANNEQUIN
        );
        Registry.register(BuiltInRegistries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath("monvhua", "gravity_block"),
                GRAVITY_BLOCK
        );
        Registry.register(BuiltInRegistries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("monvhua", "swing"), SWING);

        // 3. 关键：注册实体属性（生命值、移动速度等）
        FabricDefaultAttributeRegistry.register(TEST_MANNEQUIN, TestMannequinEntity.createMobAttributes());
    }

    // 你可以保留 initialize() 来调用 register()
    public static void initialize() {
        register();
    }
}
