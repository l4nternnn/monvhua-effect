package com.kuilunfuzhe.monvhua.features.swing;

import net.minecraft.world.phys.Vec3;

public final class SwingTransform {
    private SwingTransform() {}

    /** The suspension spacing is the seat width; motion is perpendicular to it. */
    public static Vec3 rotate(Vec3 v, float angle, boolean widthAlongZ) {
        double c = Math.cos(angle), s = Math.sin(angle);
        return widthAlongZ ? new Vec3(v.x * c - v.y * s, v.x * s + v.y * c, v.z)
                : new Vec3(v.x, v.y * c - v.z * s, v.y * s + v.z * c);
    }

    public static Vec3 localToWorld(Vec3 local, Vec3 pivot, float angle, boolean zAxis) {
        return pivot.add(rotate(local, angle, zAxis));
    }
}
