package com.kuilunfuzhe.monvhua.client.imitate;

import com.kuilunfuzhe.monvhua.network.imitate.AreaImitateSelectPacket;
import net.minecraft.world.phys.Vec3;

public class AreaImitateClientManager {

    private static boolean hasAreaImitate = false;
    private static Vec3 areaCenter = null;
    private static double areaRadius = 5.0;

    public static void setAreaImitate(Vec3 center, double radius) {
        hasAreaImitate = true;
        areaCenter = center;
        areaRadius = radius;
    }

    public static void clearAreaImitate() {
        hasAreaImitate = false;
        areaCenter = null;
        areaRadius = 5.0;
    }

    public static boolean hasAreaImitate() {
        return hasAreaImitate;
    }

    public static Vec3 getAreaCenter() {
        return areaCenter;
    }

    public static double getAreaRadius() {
        return areaRadius;
    }
}