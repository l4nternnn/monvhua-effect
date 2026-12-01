package com.kuilunfuzhe.monvhua.features.hold_hands;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class HoldHandsLinkGeometry {
    public static final Vec3 LEFT_SHOULDER = new Vec3(-0.34D, 1.42D, 0.0D);
    public static final Vec3 RIGHT_SHOULDER = new Vec3(0.34D, 1.42D, 0.0D);
    public static final Vec3 LEFT_PALM = new Vec3(-0.56D, 0.78D, 0.04D);
    public static final Vec3 RIGHT_PALM = new Vec3(0.56D, 0.78D, 0.04D);

    public static final double ARM_REACH = 0.72D;
    public static final double MIN_ARM_YAW = 0.0D;
    public static final double MAX_ARM_YAW = 165.0D;
    public static final double MIN_ARM_PITCH = -90.0D;
    public static final double MAX_ARM_PITCH = 90.0D;
    public static final double NATURAL_MAX_SHOULDER_DISTANCE = 1.26D;

    public static final double DEFAULT_FOLLOW_SIDE_OFFSET = -1.008708D;
    public static final double DEFAULT_FOLLOW_FORWARD_OFFSET = 0.089465946D;
    public static final double LINK_POSITION_STIFFNESS = 1.35D;
    public static final double LINK_MAX_SPEED = 1.65D;
    public static final double LINK_TELEPORT_DISTANCE = 3.0D;
    public static final double MIN_BODY_DISTANCE = 0.82D;
    public static final double WORLD_GRAVITY_ACCELERATION = -0.08D;

    private static final double ENDPOINT_MAX_HORIZONTAL_TRAIL = 0.38D;
    private static final double ENDPOINT_STRETCH_LIFT = 0.24D;
    private static final double ENDPOINT_FLIGHT_LIFT = 0.46D;
    private static final double ENDPOINT_GRAVITY_SCALE = 0.85D;

    private HoldHandsLinkGeometry() {
    }

    public static Vec3 shoulderSocket(HoldHandsSkeletalPose.HandSide side) {
        return side == HoldHandsSkeletalPose.HandSide.LEFT ? LEFT_SHOULDER : RIGHT_SHOULDER;
    }

    public static Vec3 palmSocket(HoldHandsSkeletalPose.HandSide side) {
        return side == HoldHandsSkeletalPose.HandSide.LEFT ? LEFT_PALM : RIGHT_PALM;
    }

    public static Vec3 bodyAnchor(Vec3 feetPos, float bodyYaw, Vec3 local) {
        return feetPos.add(bodyLocalToWorldVector(local, bodyYaw));
    }

    public static Vec3 shoulderWorld(Vec3 feetPos, float bodyYaw, HoldHandsSkeletalPose.HandSide side) {
        return bodyAnchor(feetPos, bodyYaw, shoulderSocket(side));
    }

    public static Vec3 palmWorld(Vec3 feetPos, float bodyYaw, HoldHandsSkeletalPose.HandSide side) {
        return bodyAnchor(feetPos, bodyYaw, palmSocket(side));
    }

    public static Vec3 defaultFollowerOffset(float leaderYaw) {
        return defaultFollowerOffset(leaderYaw, HoldHandsSkeletalPose.ACTIVE_ROLE_HAND);
    }

    public static Vec3 defaultFollowerOffset(float leaderYaw, HoldHandsSkeletalPose.HandSide activeSide) {
        double sideOffset = activeSide == HoldHandsSkeletalPose.HandSide.RIGHT
                ? -DEFAULT_FOLLOW_SIDE_OFFSET : DEFAULT_FOLLOW_SIDE_OFFSET;
        return bodyLocalToWorldVector(new Vec3(sideOffset, 0.0D, DEFAULT_FOLLOW_FORWARD_OFFSET), leaderYaw);
    }

    public static Vec3 defaultEndpoint(Vec3 leaderFeet, float leaderYaw) {
        Vec3 leaderPalm = palmWorld(leaderFeet, leaderYaw, HoldHandsSkeletalPose.ACTIVE_ROLE_HAND);
        Vec3 followerPalm = palmWorld(leaderFeet.add(defaultFollowerOffset(leaderYaw)), leaderYaw,
                HoldHandsSkeletalPose.PASSIVE_ROLE_HAND);
        return leaderPalm.add(followerPalm).scale(0.5D);
    }

    public static Vec3 dynamicEndpoint(Vec3 leaderFeet, Vec3 followerFeet,
                                        Vec3 leaderVelocity, Vec3 followerVelocity,
                                        float leaderYaw, float stretch) {
        return dynamicEndpoint(leaderFeet, followerFeet, leaderVelocity, followerVelocity,
                leaderYaw, leaderYaw, stretch);
    }

    public static Vec3 dynamicEndpoint(Vec3 leaderFeet, Vec3 followerFeet,
                                        Vec3 leaderVelocity, Vec3 followerVelocity,
                                        float leaderYaw, float followerYaw, float stretch) {
        return dynamicEndpoint(leaderFeet, followerFeet, leaderVelocity, followerVelocity,
                leaderYaw, followerYaw, stretch, HoldHandsSkeletalPose.ACTIVE_ROLE_HAND,
                HoldHandsSkeletalPose.PASSIVE_ROLE_HAND);
    }

    public static Vec3 dynamicEndpoint(Vec3 leaderFeet, Vec3 followerFeet,
                                        Vec3 leaderVelocity, Vec3 followerVelocity,
                                        float leaderYaw, float followerYaw, float stretch,
                                        HoldHandsSkeletalPose.HandSide leaderSide,
                                        HoldHandsSkeletalPose.HandSide followerSide) {
        Vec3 base = palmWorld(leaderFeet, leaderYaw, leaderSide)
                .add(palmWorld(followerFeet, followerYaw, followerSide))
                .scale(0.5D);
        Vec3 leaderShoulder = shoulderWorld(leaderFeet, leaderYaw, leaderSide);
        Vec3 followerShoulder = shoulderWorld(followerFeet, followerYaw, followerSide);
        Vec3 midpoint = leaderShoulder.add(followerShoulder).scale(0.5D);

        Vec3 leaderMotion = leaderVelocity == null ? Vec3.ZERO : leaderVelocity;
        Vec3 followerMotion = followerVelocity == null ? Vec3.ZERO : followerVelocity;
        Vec3 averageMotion = leaderMotion.add(followerMotion).scale(0.5D);
        Vec3 relativeMotion = leaderMotion.subtract(followerMotion);

        Vec3 horizontalMotion = new Vec3(averageMotion.x, 0.0D, averageMotion.z);
        double horizontalSpeed = horizontalMotion.length();
        double horizontalLeadWeight = smoothUnit((horizontalSpeed - 0.025D) / 0.22D);
        Vec3 horizontalTrail = horizontalSpeed <= 0.000001D
                ? Vec3.ZERO
                : horizontalMotion.scale(1.0D / horizontalSpeed)
                .scale(ENDPOINT_MAX_HORIZONTAL_TRAIL * horizontalLeadWeight * (0.35D + stretch * 0.45D));

        double speedWeight = smoothUnit((horizontalSpeed - 0.025D) / 0.20D);
        double verticalWeight = smoothUnit((Math.abs(averageMotion.y) - 0.012D) / 0.08D);
        double gravitySag = WORLD_GRAVITY_ACCELERATION * ENDPOINT_GRAVITY_SCALE * (1.0D + stretch * 0.35D);
        double verticalMotion = smoothScalar(averageMotion.y, 0.012D, 0.12D) * 0.90D
                + smoothScalar(relativeMotion.y, 0.012D, 0.12D) * 0.22D;
        double flightLift = verticalWeight * ENDPOINT_FLIGHT_LIFT;
        double stretchLift = stretch * ENDPOINT_STRETCH_LIFT;

        Vec3 dynamicOffset = horizontalTrail.add(0.0D,
                verticalMotion + gravitySag + flightLift + stretchLift, 0.0D);
        double weight = Mth.clamp(0.14D + stretch * 0.54D + speedWeight * 0.04D
                + verticalWeight * 0.42D, 0.0D, 1.0D);
        return base.lerp(midpoint.add(dynamicOffset), weight);
    }

    public static Vec3 hardLinkedEndpoint(Vec3 firstShoulder, double firstReach,
                                            Vec3 secondShoulder, double secondReach,
                                            Vec3 desired) {
        return hardLinkedEndpoint(firstShoulder, firstReach, secondShoulder, secondReach, desired, null);
    }

    public static Vec3 hardLinkedEndpoint(Vec3 firstShoulder, double firstReach,
                                           Vec3 secondShoulder, double secondReach,
                                           Vec3 desired, Vec3 previous) {
        Vec3 between = secondShoulder.subtract(firstShoulder);
        double distance = between.length();
        if (distance <= 0.000001D) {
            return pointOnSphere(previous != null ? previous : desired, firstShoulder, Math.min(firstReach, secondReach));
        }

        Vec3 axis = between.scale(1.0D / distance);
        double maxReach = firstReach + secondReach;
        if (distance >= maxReach) {
            Vec3 firstLimit = firstShoulder.add(axis.scale(firstReach));
            Vec3 secondLimit = secondShoulder.subtract(axis.scale(secondReach));
            return firstLimit.add(secondLimit).scale(0.5D);
        }

        double minReach = Math.abs(firstReach - secondReach);
        if (distance <= minReach) {
            Vec3 firstLimit = pointOnSphere(desired, firstShoulder, firstReach);
            Vec3 secondLimit = pointOnSphere(desired, secondShoulder, secondReach);
            return firstLimit.add(secondLimit).scale(0.5D);
        }

        double along = (firstReach * firstReach - secondReach * secondReach + distance * distance)
                / (2.0D * distance);
        double height = Math.sqrt(Math.max(0.0D, firstReach * firstReach - along * along));
        Vec3 base = firstShoulder.add(axis.scale(along));
        Vec3 preferred = desired.subtract(base);
        Vec3 bend = preferred.subtract(axis.scale(preferred.dot(axis)));
        if (bend.lengthSqr() <= 0.000001D) {
            Vec3 previousBend = previous == null ? Vec3.ZERO : previous.subtract(base);
            bend = previousBend.subtract(axis.scale(previousBend.dot(axis)));
        }
        if (bend.lengthSqr() <= 0.000001D) {
            bend = new Vec3(axis.z, 0.0D, -axis.x);
            if (bend.lengthSqr() <= 0.000001D) {
                bend = new Vec3(1.0D, 0.0D, 0.0D);
            }
        }
        Vec3 bendDir = bend.normalize();
        Vec3 first = base.add(bendDir.scale(height));
        Vec3 second = base.subtract(bendDir.scale(height));
        Vec3 reference = previous != null ? previous : desired;
        return first.distanceToSqr(reference) <= second.distanceToSqr(reference) ? first : second;
    }

    public static Vec3 constrainEndpointForArm(Vec3 target, Vec3 shoulder, float bodyYaw,
                                                HoldHandsSkeletalPose.HandSide side, double reach) {
        Vec3 local = worldVectorToBodyLocal(target.subtract(shoulder), bodyYaw);
        ArmAngles angles = constrainedAngles(local, side);
        double length = Mth.clamp(local.length(), 0.001D, reach);
        return shoulder.add(bodyLocalToWorldVector(vectorFromAngles(angles.yaw(), angles.pitch(), length), bodyYaw));
    }

    public static ArmAngles constrainedAngles(Vec3 localTarget, HoldHandsSkeletalPose.HandSide side) {
        double horizontal = Math.sqrt(localTarget.x * localTarget.x + localTarget.z * localTarget.z);
        double yaw = Math.toDegrees(Math.atan2(localTarget.x, localTarget.z));
        double pitch = Math.toDegrees(Math.atan2(localTarget.y, horizontal));
        double sideSign = side == HoldHandsSkeletalPose.HandSide.LEFT ? -1.0D : 1.0D;
        double sideYaw = Mth.clamp(yaw * sideSign, MIN_ARM_YAW, MAX_ARM_YAW);
        return new ArmAngles(sideYaw * sideSign, Mth.clamp(pitch, MIN_ARM_PITCH, MAX_ARM_PITCH));
    }

    public static Vec3 bodyLocalToWorldVector(Vec3 local, float bodyYaw) {
        double yawRad = Math.toRadians(bodyYaw);
        double rightX = -Math.cos(yawRad);
        double rightZ = -Math.sin(yawRad);
        double forwardX = -Math.sin(yawRad);
        double forwardZ = Math.cos(yawRad);
        return new Vec3(
                local.x * rightX + local.z * forwardX,
                local.y,
                local.x * rightZ + local.z * forwardZ
        );
    }

    public static Vec3 worldVectorToBodyLocal(Vec3 world, float bodyYaw) {
        double yawRad = Math.toRadians(bodyYaw);
        double rightX = -Math.cos(yawRad);
        double rightZ = -Math.sin(yawRad);
        double forwardX = -Math.sin(yawRad);
        double forwardZ = Math.cos(yawRad);
        return new Vec3(
                world.x * rightX + world.z * rightZ,
                world.y,
                world.x * forwardX + world.z * forwardZ
        );
    }

    public static double horizontalDistance(Vec3 first, Vec3 second) {
        double dx = first.x - second.x;
        double dz = first.z - second.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    public static Vec3 clampSpeed(Vec3 velocity, double maxSpeed) {
        double length = velocity.length();
        if (length <= maxSpeed || length <= 0.000001D) {
            return velocity;
        }
        return velocity.scale(maxSpeed / length);
    }

    private static Vec3 clampVector(Vec3 vector, double maxLength) {
        double length = vector.length();
        if (length <= maxLength || length <= 0.000001D) {
            return vector;
        }
        return vector.scale(maxLength / length);
    }

    private static Vec3 smoothVelocity(Vec3 velocity, double deadZone, double fullSpeed) {
        double length = velocity.length();
        if (length <= deadZone || length <= 0.000001D) {
            return Vec3.ZERO;
        }
        double weight = smoothUnit((length - deadZone) / Math.max(0.000001D, fullSpeed - deadZone));
        return velocity.scale(weight);
    }

    private static double smoothScalar(double value, double deadZone, double fullSpeed) {
        double abs = Math.abs(value);
        if (abs <= deadZone) {
            return 0.0D;
        }
        double weight = smoothUnit((abs - deadZone) / Math.max(0.000001D, fullSpeed - deadZone));
        return Math.copySign(abs * weight, value);
    }

    private static double smoothUnit(double value) {
        double t = Mth.clamp(value, 0.0D, 1.0D);
        return t * t * (3.0D - 2.0D * t);
    }

    private static Vec3 pointOnSphere(Vec3 desired, Vec3 center, double radius) {
        Vec3 delta = desired.subtract(center);
        if (delta.lengthSqr() <= 0.000001D) {
            return center.add(0.0D, -radius, 0.0D);
        }
        return center.add(delta.normalize().scale(radius));
    }

    private static Vec3 vectorFromAngles(double yaw, double pitch, double length) {
        double yawRad = Math.toRadians(yaw);
        double pitchRad = Math.toRadians(pitch);
        double flat = Math.cos(pitchRad) * length;
        return new Vec3(
                Math.sin(yawRad) * flat,
                Math.sin(pitchRad) * length,
                Math.cos(yawRad) * flat
        );
    }

    public record ArmAngles(double yaw, double pitch) {
    }
}
