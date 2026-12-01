package com.kuilunfuzhe.monvhua.features.portal;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

public final class PortalRemoteViewPlanner {
    private PortalRemoteViewPlanner() {
    }

    public static BlockPos viewCenter(Vec3 remoteCameraPosition, Vec3 remoteForward, double leadBlocks) {
        Vec3 forward = safeNormalize(remoteForward);
        if (remoteCameraPosition == null || forward == null) {
            return null;
        }
        double safeLead = Math.max(0.0D, leadBlocks);
        return BlockPos.containing(remoteCameraPosition.add(forward.scale(safeLead)));
    }

    private static Vec3 safeNormalize(Vec3 vector) {
        if (vector == null || !isFinite(vector) || vector.lengthSqr() < 1.0E-10D) {
            return null;
        }
        Vec3 normalized = vector.normalize();
        return isFinite(normalized) ? normalized : null;
    }

    private static boolean isFinite(Vec3 vector) {
        return Double.isFinite(vector.x) && Double.isFinite(vector.y) && Double.isFinite(vector.z);
    }
}
