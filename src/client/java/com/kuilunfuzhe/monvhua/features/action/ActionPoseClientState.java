package com.kuilunfuzhe.monvhua.features.action;

import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;

public class ActionPoseClientState {
    private static final Map<Integer, Pose> POSES = new ConcurrentHashMap<>();

    public static void apply(int entityId, float[] degrees, int durationTicks) {
        if (degrees == null || degrees.length < 18) return;
        float[] radians = new float[18];
        for (int i = 0; i < 18; i++) {
            radians[i] = (float) Math.toRadians(degrees[i]);
        }
        long now = clientWorldTime();
        POSES.put(entityId, new Pose(radians, now + Math.max(1, durationTicks)));
    }

    public static float[] getRadians(int entityId) {
        Pose pose = POSES.get(entityId);
        if (pose == null) return null;
        if (clientWorldTime() > pose.expiresAtTick) {
            POSES.remove(entityId);
            return null;
        }
        return pose.radians;
    }

    public static void clear() {
        POSES.clear();
    }

    private static long clientWorldTime() {
        Minecraft client = Minecraft.getInstance();
        return client.level == null ? 0L : client.level.getGameTime();
    }

    private record Pose(float[] radians, long expiresAtTick) {
        private Pose {
            radians = Arrays.copyOf(radians, 18);
        }
    }
}
