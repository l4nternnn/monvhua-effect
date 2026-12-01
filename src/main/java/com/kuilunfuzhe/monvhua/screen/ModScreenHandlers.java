package com.kuilunfuzhe.monvhua.screen;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;

/**
 * 模组ScreenHandler类型注册中心，负责注册所有自定义ScreenHandlerType到游戏注册表。
 */
public class ModScreenHandlers {
    /** 方块部件ScreenHandler类型，客户端构造器引用为{@code BodyPartScreenHandler::new} */
    public static final MenuType<BodyPartScreenHandler> BODY_PART_SCREEN_HANDLER =
            new MenuType<>(BodyPartScreenHandler::new, FeatureFlags.VANILLA_SET);

    /**
     * 注册所有模组ScreenHandler类型到游戏注册表。在模组初始化时调用。
     */
    public static void initialize() {
        Registry.register(BuiltInRegistries.MENU,
                ResourceLocation.fromNamespaceAndPath("monvhua", "body_part"),
                BODY_PART_SCREEN_HANDLER);
    }
}