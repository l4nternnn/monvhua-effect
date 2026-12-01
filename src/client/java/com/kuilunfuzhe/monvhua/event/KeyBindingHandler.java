package com.kuilunfuzhe.monvhua.event;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

/**
 * 按键绑定处理器，负责注册本模组的自定义快捷键。
 * U键打开配置面板，V键执行标记/交互操作。
 */
public class KeyBindingHandler {
    /** U键 - 打开模组配置面板（仅创造模式可用） */
    public static KeyMapping configKey;
    /** V键 - 标记/交互按键，根据手持物品执行不同操作 */
    public static KeyMapping markKey;
    public static KeyMapping bodyPoseEditorKey;
    public static KeyMapping bodyPoseWorldPreviewKey;
    public static KeyMapping actionEditorKey;
    /** 牵手触发键，默认鼠标中键；实际操作仍要求同时按住潜行键。 */
    public static KeyMapping holdHandsKey;
    public static KeyMapping commandPanelPreviousKey;
    public static KeyMapping commandPanelNextKey;

    /**
     * 注册按键绑定到Minecraft键位系统。
     * 两个按键均归入"monvhua"按键分类，可在原版 controls 界面中重新绑定。
     */
    public static void register() {
        configKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.monvhua.config", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_U, "category.monvhua"));
        markKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.monvhua.mark", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "category.monvhua"));
        bodyPoseEditorKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.monvhua.body_pose_editor", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "category.monvhua"));
        bodyPoseWorldPreviewKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.monvhua.body_pose_world_preview", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_P, "category.monvhua"));
        actionEditorKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.monvhua.action_editor", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, "category.monvhua"));
        holdHandsKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.monvhua.hold_hands", InputConstants.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_MIDDLE, "category.monvhua"));
        commandPanelPreviousKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.monvhua.command_panel_previous", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT, "category.monvhua"));
        commandPanelNextKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.monvhua.command_panel_next", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT, "category.monvhua"));
    }
}
