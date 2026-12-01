package com.kuilunfuzhe.monvhua.features.portal;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

public final class PortalViewTransform {
    private PortalViewTransform() {
    }

    public static View compute(Vec3 eye, PortalFrame source, PortalFrame target, double minimumDepth) {
        if (source == null) {
            return null;
        }
        return compute(
                eye,
                source.normal().scale(-1.0D),
                source.heightAxis(),
                source,
                target,
                minimumDepth,
                PortalViewConfig.REMOTE_VIEW_CENTER_LEAD_BLOCKS
        );
    }

    public static View compute(Vec3 eye, Vec3 cameraForward, Vec3 cameraUp,
                               PortalFrame source, PortalFrame target,
                               double minimumDepth, double leadBlocks) {
        if (eye == null || source == null || target == null) {
            return null;
        }

        Vec3 position = PortalTransform.mapPointForView(eye, source, target, minimumDepth);
        Vec3 forward = safeNormalize(PortalTransform.mapVector(cameraForward, source, target));
        Vec3 mappedUp = safeNormalize(PortalTransform.mapVector(cameraUp, source, target));
        if (forward == null) {
            return null;
        }

        Aperture aperture = apertureFor(target);
        Vec3 centerRay = safeNormalize(aperture.center().subtract(position));
        if (centerRay == null) {
            centerRay = forward;
        }
        Vec3 up = safeUp(forward, mappedUp, target.heightAxis());
        BlockPos remoteViewCenter = PortalRemoteViewPlanner.viewCenter(position, centerRay, leadBlocks);
        if (remoteViewCenter == null) {
            return null;
        }
        PortalClipPlane clipPlane = new PortalClipPlane(target.center(), target.normal());
        return new View(position, forward, up, centerRay, aperture, remoteViewCenter, clipPlane);
    }

    private static Vec3 safeUp(Vec3 forward, Vec3 requestedUp, Vec3 fallbackUp) {
        Vec3 up = requestedUp;
        if (up == null || Math.abs(forward.dot(up)) > 0.999D) {
            up = safeNormalize(fallbackUp);
        }
        if (up == null || Math.abs(forward.dot(up)) > 0.999D) {
            up = Math.abs(forward.y) < 0.999D ? new Vec3(0.0D, 1.0D, 0.0D) : new Vec3(1.0D, 0.0D, 0.0D);
        }
        Vec3 right = safeNormalize(forward.cross(up));
        if (right == null) {
            return new Vec3(0.0D, 1.0D, 0.0D);
        }
        Vec3 orthogonalUp = safeNormalize(right.cross(forward));
        if (orthogonalUp == null) {
            return new Vec3(0.0D, 1.0D, 0.0D);
        }
        return orthogonalUp;
    }

    public static Aperture apertureFor(PortalFrame frame) {
        if (frame == null) {
            return null;
        }
        double halfWidth = Math.max(
                0.01D,
                frame.width() * 0.5D - PortalViewConfig.PORTAL_SURFACE_HORIZONTAL_INSET
        );
        double halfHeight = Math.max(
                0.01D,
                frame.height() * 0.5D - PortalViewConfig.PORTAL_SURFACE_VERTICAL_INSET
        );
        Vec3 center = frame.center();
        Vec3 horizontal = frame.widthAxis();
        Vec3 vertical = frame.heightAxis();
        return new Aperture(
                center,
                center.subtract(horizontal.scale(halfWidth)).subtract(vertical.scale(halfHeight)),
                center.add(horizontal.scale(halfWidth)).subtract(vertical.scale(halfHeight)),
                center.add(horizontal.scale(halfWidth)).add(vertical.scale(halfHeight)),
                center.subtract(horizontal.scale(halfWidth)).add(vertical.scale(halfHeight))
        );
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

    public record View(Vec3 position, Vec3 forward, Vec3 up,
                       Vec3 centerRay, Aperture aperture,
                       BlockPos remoteViewCenter, PortalClipPlane clipPlane) {
        public BlockPos remoteViewCenter(double leadBlocks) {
            if (remoteViewCenter != null && Math.abs(leadBlocks - PortalViewConfig.REMOTE_VIEW_CENTER_LEAD_BLOCKS) < 1.0E-6D) {
                return remoteViewCenter;
            }
            return PortalRemoteViewPlanner.viewCenter(position, centerRay, leadBlocks);
        }
    }

    public record Aperture(Vec3 center, Vec3 bottomLeft, Vec3 bottomRight, Vec3 topRight, Vec3 topLeft) {
    }
}
