package com.kuilunfuzhe.monvhua.client.imitate;

import com.kuilunfuzhe.monvhua.features.witchcraft.WitchStage;
import com.kuilunfuzhe.monvhua.gui.imitate.AreaImitateRoleScreen;
import com.kuilunfuzhe.monvhua.item.config.ImitateConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class AreaSelectClientManager {

    private static boolean isSelecting = false;
    private static boolean isMarked = false;
    private static Vec3 markedCenter = null;
    private static int witchScore = 0;
    private static double radius = 5.0;

    public static void initialize() {
    }

    public static void startSelecting(int score) {
        isSelecting = true;
        isMarked = false;
        markedCenter = null;
        witchScore = score;
        ImitateConfig config = ImitateConfig.getInstance();
        if (config != null) {
            int stage = WitchStage.fromScore(score).ordinal() + 1;
            radius = config.getImitateRadius(stage);
        }

        Minecraft client = Minecraft.getInstance();
        if (client != null && client.player != null) {
            client.player.displayClientMessage(Component.literal("§d✦ 按V键标记区域中心位置 §r✦"), true);
            client.player.displayClientMessage(Component.literal("§7范围: " + radius + "格"), false);
        }
    }

    public static void markPosition() {
        if (!isSelecting) {
            return;
        }

        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) {
            return;
        }

        Vec3 eyePos = client.player.getEyePosition();
        Vec3 lookDir = client.player.getViewVector(1.0f);

        double maxDistance = 100.0;
        HitResult hit = client.player.pick(maxDistance, 0.0f, false);

        if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
            Vec3 hitPos = hit.getLocation();
            markedCenter = new Vec3(hitPos.x, hitPos.y + 1, hitPos.z);
        } else {
            Vec3 farPoint = eyePos.add(lookDir.scale(maxDistance));
            markedCenter = farPoint.add(0, -eyePos.y + client.player.getY(), 0);
        }

        isMarked = true;

        client.player.displayClientMessage(Component.literal("§a已标记区域中心: " +
            String.format("%.1f, %.1f, %.1f", markedCenter.x, markedCenter.y, markedCenter.z) +
            " §r范围: " + radius + "格"), true);
        client.player.displayClientMessage(Component.literal("§7右键选择要模仿的角色"), false);
    }

    public static void stopSelecting() {
        isSelecting = false;
        isMarked = false;
        markedCenter = null;
        witchScore = 0;
    }

    public static boolean isSelecting() {
        return isSelecting;
    }

    public static boolean isMarked() {
        return isMarked;
    }

    public static Vec3 getMarkedCenter() {
        return markedCenter;
    }

    public static double getRadius() {
        return radius;
    }

    public static void tick(Minecraft client) {
        if (!isSelecting || client == null || client.player == null || client.level == null) {
            return;
        }
    }

    public static boolean onMouseClicked(int button) {
        if (!isSelecting || !isMarked) {
            return false;
        }

        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) {
            return false;
        }

        if (button == 0) {
            stopSelecting();
            client.player.displayClientMessage(Component.literal("§c已取消区域选择"), true);
            return true;
        }

        if (button == 1) {
            if (client.player != null) {
                client.player.displayClientMessage(Component.literal("§a选择要模仿的角色..."), true);
            }

            isSelecting = false;
            client.setScreen(new AreaImitateRoleScreen(witchScore, markedCenter, radius));
            return true;
        }

        return false;
    }
}