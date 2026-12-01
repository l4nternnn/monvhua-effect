package com.kuilunfuzhe.monvhua.features.portal.client;

import com.kuilunfuzhe.monvhua.features.portal.PortalBlockEntity;
import com.kuilunfuzhe.monvhua.features.portal.PortalFrame;
import com.kuilunfuzhe.monvhua.features.portal.PortalViewConfig;
import net.minecraft.world.phys.Vec3;

final class PortalSelector {
    private PortalSelector() {
    }

    static boolean isCrosshairInside(PortalBlockEntity portal, Vec3 origin, Vec3 direction) {
        if (portal == null || origin == null || direction == null || direction.lengthSqr() < 1.0E-10D) {
            return false;
        }
        PortalFrame frame = portal.getFrame();
        Vec3 ray = direction.normalize();
        double denominator = ray.dot(frame.normal());
        if (Math.abs(denominator) < 1.0E-6D) {
            return false;
        }
        double distance = frame.center().subtract(origin).dot(frame.normal()) / denominator;
        if (distance < PortalViewConfig.MIN_PROJECTION_DEPTH
                || distance > PortalViewConfig.PORTAL_AIM_RETAIN_DISTANCE) {
            return false;
        }
        Vec3 hit = origin.add(ray.scale(distance));
        return frame.containsProjection(hit, Math.max(
                PortalViewConfig.PORTAL_SURFACE_HORIZONTAL_INSET,
                PortalViewConfig.PORTAL_SURFACE_VERTICAL_INSET
        ));
    }
}
