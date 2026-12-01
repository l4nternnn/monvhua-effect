package com.kuilunfuzhe.monvhua.features.gravity;

import com.kuilunfuzhe.monvhua.item.gravity.GravityItems;
import com.kuilunfuzhe.monvhua.mixin.gravity.SurfaceGravityEntityAccessor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class SurfaceGravityEngine {
    private static final double SUPPORT_EPSILON = 0.035D;
    private static final double SUPPORT_TARGET_GAP = 0.002D;
    private static final double SUPPORT_CORRECTION_DEADBAND = 0.006D;
    private static final double SUPPORT_PROBE = 0.12D;
    private static final double GRAVITY = 0.08D;
    private static final double MAX_FALL_SPEED = 3.92D;
    private static final double JUMP_SPEED = 0.42D;
    private static final double AIR_AXIS_DRAG = 0.98D;
    private static final double AIR_TANGENT_DRAG = 0.91D;
    private static final double GROUND_DRAG = 0.546D;
    private static final double WALK_ACCELERATION = 0.10D;
    private static final double SPRINT_ACCELERATION = 0.13D;
    private static final double SNEAK_ACCELERATION = 0.03D;
    private static final double AIR_ACCELERATION = 0.02D;
    private static final double STEP_HEIGHT = 0.6D;
    private static final double STEP_DOWN_REACH = STEP_HEIGHT + SUPPORT_PROBE;
    private static final double CLIMB_SPEED = 0.20D;
    private static final int JUMP_DETACH_TICKS = 8;
    private static final int EDGE_TRANSFER_COOLDOWN_TICKS = 6;
    private static final int EDGE_TRANSFER_GRACE_TICKS = 5;
    private static final double EDGE_TRANSFER_REACH = 1.10D;
    private static final double EDGE_TRANSFER_FORWARD_REACH = 1.20D;
    private static final double EDGE_TRANSFER_SAMPLE_STEP = 0.20D;
    private static final double EDGE_TRANSFER_LATERAL_REACH = 0.20D;
    private static final double EDGE_TRANSFER_MIN_MOVEMENT = 1.0E-4D;
    private static final double EDGE_TRANSFER_OUTER_DOT_MIN = 0.20D;
    private static final int EDGE_TRANSFER_PATH_REQUIRED_BLOCKS = 3;
    private static final double EDGE_TRANSFER_PATH_STEP = 1.0D;
    private static final double EDGE_TRANSFER_PATH_CLEARANCE_HEIGHT = 2.0D;
    private static final double EDGE_TRANSFER_PATH_PLANE_TOLERANCE = 0.12D;

    private SurfaceGravityEngine() {
    }

    public static boolean tick(Entity entity, Input input, SurfaceState state) {
        if (entity == null || input == null || state == null || state.downDirection == null) {
            return false;
        }
        if (shouldUseVanilla(entity)) {
            clearEntitySurface(entity);
            return false;
        }

        entity.setNoGravity(true);
        entity.fallDistance = 0.0F;

        if (state.detachTicks > 0) {
            state.detachTicks--;
        }
        if (state.edgeTransferCooldown > 0) {
            state.edgeTransferCooldown--;
        }
        if (state.edgeTransferGraceTicks > 0) {
            state.edgeTransferGraceTicks--;
        }

        Direction downDirection = state.downDirection;
        if (downDirection != Direction.DOWN) {
            state.updateCrouch(input.shift() || entity.hasPose(Pose.CROUCHING), entity.tickCount);
        }
        Vec3 down = SurfaceGravityBasis.directionVector(downDirection);
        Vec3 up = down.scale(-1.0D);
        Vec3 velocity = entity.getDeltaMovement();
        double downSpeed = velocity.dot(down);
        double supportReach = state.attached ? STEP_DOWN_REACH : SUPPORT_PROBE;
        SurfaceSupport support = state.detachTicks <= 0 && downSpeed >= -0.02D
                ? findSupport(entity, downDirection, supportReach)
                : null;
        boolean climbable = isClimbable(entity, downDirection);
        boolean canAutoTransfer = isMainHandHoldingGravityWand(entity);

        if (support != null) {
            state.attached = true;
            state.edgeTransferGraceTicks = canAutoTransfer ? EDGE_TRANSFER_GRACE_TICKS : 0;
            Vec3 acceleration = inputAcceleration(input, downDirection, state.localYaw, groundAcceleration(input));
            Vec3 tangential = SurfaceGravityBasis.reject(velocity, down).add(acceleration);
            if (input.shift()) {
                tangential = tangential.scale(0.35D);
            }
            double correction = support.gap() - SUPPORT_TARGET_GAP;
            double correctionSpeed = supportCorrectionSpeed(correction);
            Vec3 moveVelocity = tangential.add(down.scale(correctionSpeed));

            if (input.jump()) {
                state.detachTicks = JUMP_DETACH_TICKS;
                state.attached = false;
                Vec3 jumpVelocity = tangential.add(up.scale(JUMP_SPEED));
                Vec3 moved = move(entity, jumpVelocity, downDirection);
                velocity = applyDrag(moved, down, AIR_TANGENT_DRAG);
                setSurfaceGrounded(entity, false);
            } else {
                moveAttached(entity, moveVelocity, downDirection);
                snapToSupport(entity, downDirection);
                velocity = applyDrag(tangential, down, GROUND_DRAG);
                setSurfaceGrounded(entity, true);
            }
        } else if (canAutoTransfer && tryEdgeTransfer(entity, input, state, downDirection, velocity)) {
            Direction nextDown = state.downDirection;
            Vec3 nextDownVec = SurfaceGravityBasis.directionVector(nextDown);
            velocity = SurfaceGravityBasis.reject(entity.getDeltaMovement(), nextDownVec).scale(GROUND_DRAG);
            setSurfaceGrounded(entity, true);
        } else if (canAutoTransfer && holdEdgeTransferGrace(entity, input, state, downDirection, velocity)) {
            velocity = entity.getDeltaMovement();
        } else if (climbable && (input.forward() || input.jump())) {
            state.attached = false;
            Vec3 acceleration = inputAcceleration(input, downDirection, state.localYaw, SNEAK_ACCELERATION);
            Vec3 climbVelocity = SurfaceGravityBasis.reject(velocity, down).add(acceleration).add(up.scale(CLIMB_SPEED));
            Vec3 moved = move(entity, climbVelocity, downDirection);
            velocity = applyDrag(moved, down, AIR_TANGENT_DRAG);
            setSurfaceGrounded(entity, false);
        } else {
            state.attached = false;
            Vec3 acceleration = inputAcceleration(input, downDirection, state.localYaw, AIR_ACCELERATION);
            double nextDownSpeed = Math.min(downSpeed + GRAVITY, MAX_FALL_SPEED);
            Vec3 tangential = SurfaceGravityBasis.reject(velocity, down).add(acceleration);
            Vec3 moveVelocity = tangential.add(down.scale(nextDownSpeed));
            Vec3 moved = move(entity, moveVelocity, downDirection);
            velocity = applyDrag(moved, down, AIR_TANGENT_DRAG);
            setSurfaceGrounded(entity, false);
        }

        entity.setDeltaMovement(velocity);
        updateBodyYaw(state);
        return true;
    }

    private static boolean shouldUseVanilla(Entity entity) {
        return entity.isInWater() || entity.isInLava() || entity.isPassenger()
                || entity instanceof Player player && player.getAbilities().flying;
    }

    private static void clearEntitySurface(Entity entity) {
        entity.setNoGravity(false);
        entity.fallDistance = 0.0F;
        if (entity instanceof ServerPlayer player) {
            GravityMagic.clearSurfaceGravity(player);
        } else {
            GravityMagic.clearClientSurfaceGravity(entity);
        }
    }

    private static double groundAcceleration(Input input) {
        if (input.shift()) {
            return SNEAK_ACCELERATION;
        }
        if (input.sprint()) {
            return SPRINT_ACCELERATION;
        }
        return WALK_ACCELERATION;
    }

    private static Vec3 inputAcceleration(Input input, Direction downDirection, float localYaw, double acceleration) {
        return inputMovement(input, downDirection, localYaw).scale(acceleration);
    }

    private static Vec3 inputMovement(Input input, Direction downDirection, float localYaw) {
        double forwardAmount = (input.forward() ? 1.0D : 0.0D) - (input.backward() ? 1.0D : 0.0D);
        double sideAmount = (input.right() ? 1.0D : 0.0D) - (input.left() ? 1.0D : 0.0D);
        if (forwardAmount == 0.0D && sideAmount == 0.0D) {
            return Vec3.ZERO;
        }

        Vec3 forward = SurfaceGravityBasis.movementForward(downDirection, localYaw);
        Vec3 right = SurfaceGravityBasis.movementRight(downDirection, localYaw);
        Vec3 movement = forward.scale(forwardAmount).add(right.scale(sideAmount));
        if (movement.lengthSqr() > 1.0D) {
            movement = movement.normalize();
        }
        return movement;
    }

    private static boolean isMainHandHoldingGravityWand(Entity entity) {
        return entity instanceof Player player
                && player.getMainHandItem().getItem() == GravityItems.GRAVITY_WAND;
    }

    private static Vec3 applyDrag(Vec3 velocity, Vec3 down, double tangentDrag) {
        double axisSpeed = velocity.dot(down) * AIR_AXIS_DRAG;
        Vec3 tangential = SurfaceGravityBasis.reject(velocity, down).scale(tangentDrag);
        return tangential.add(down.scale(axisSpeed));
    }

    private static double supportCorrectionSpeed(double correction) {
        if (Math.abs(correction) <= SUPPORT_CORRECTION_DEADBAND) {
            return 0.0D;
        }
        if (correction > SUPPORT_PROBE) {
            return Math.min(correction, STEP_HEIGHT);
        }
        return Math.clamp(correction * 0.35D, -0.04D, 0.04D);
    }

    private static void moveAttached(Entity entity, Vec3 moveVelocity, Direction downDirection) {
        Vec3 down = SurfaceGravityBasis.directionVector(downDirection);
        double requestedSq = SurfaceGravityBasis.reject(moveVelocity, down).lengthSqr();
        if (requestedSq <= 1.0E-8D) {
            move(entity, moveVelocity, downDirection);
            return;
        }

        double beforeX = entity.getX();
        double beforeY = entity.getY();
        double beforeZ = entity.getZ();
        Vec3 moved = move(entity, moveVelocity, downDirection);

        double normalX = entity.getX();
        double normalY = entity.getY();
        double normalZ = entity.getZ();
        double movedSq = SurfaceGravityBasis.reject(moved, down).lengthSqr();
        if (movedSq >= requestedSq * 0.35D) {
            return;
        }

        SurfaceGravityCollision.setAnchorAndRefreshBox(entity, downDirection, new Vec3(beforeX, beforeY, beforeZ));
        Vec3 up = down.scale(-STEP_HEIGHT);
        Vec3 stepped = move(entity, moveVelocity.add(up), downDirection);
        double steppedSq = SurfaceGravityBasis.reject(stepped, down).lengthSqr();
        SurfaceSupport steppedSupport = findSupport(entity, downDirection, STEP_HEIGHT + SUPPORT_PROBE);
        if (steppedSq < Math.max(movedSq, requestedSq * 0.35D)
                || steppedSupport == null
                || steppedSupport.gap() > STEP_HEIGHT * 0.5D) {
            SurfaceGravityCollision.setAnchorAndRefreshBox(entity, downDirection, new Vec3(normalX, normalY, normalZ));
        }
    }

    private static Vec3 move(Entity entity, Vec3 movement, Direction downDirection) {
        Vec3 before = entity.position();
        entity.move(MoverType.SELF, movement);
        SurfaceGravityCollision.refreshBox(entity, downDirection);
        Vec3 adjusted = entity.position().subtract(before);
        updateCollisionFlags(entity, movement, adjusted, downDirection);
        return adjusted;
    }

    private static boolean tryEdgeTransfer(Entity entity, Input input, SurfaceState state, Direction oldDown, Vec3 velocity) {
        if ((!state.attached && state.edgeTransferGraceTicks <= 0)
                || state.edgeTransferCooldown > 0
                || state.detachTicks > 0
                || input.shift()
                || input.jump()) {
            return false;
        }

        Vec3 movement = inputMovement(input, oldDown, state.localYaw);
        if (movement.lengthSqr() <= EDGE_TRANSFER_MIN_MOVEMENT) {
            movement = SurfaceGravityBasis.reject(velocity, SurfaceGravityBasis.directionVector(oldDown));
        }
        if (movement.lengthSqr() <= EDGE_TRANSFER_MIN_MOVEMENT) {
            return false;
        }

        Vec3 anchor = entity.position();
        List<Vec3> probeAnchors = edgeTransferProbeAnchors(anchor, oldDown, movement);
        Vec3 worldLook = SurfaceGravityBasis.look(oldDown, state.localYaw, state.localPitch);
        for (Direction candidate : edgeTransferCandidates(oldDown, movement)) {
            for (Vec3 probeAnchor : probeAnchors) {
                AABB candidateBox = SurfaceGravityCollision.boxAt(entity, candidate, probeAnchor);
                if (!entity.level().noCollision(entity, candidateBox.deflate(1.0E-7D))) {
                    continue;
                }
                SurfaceSupport support = findSupport(entity, candidate, EDGE_TRANSFER_REACH, candidateBox);
                if (support == null) {
                    continue;
                }
                if (!hasEdgeTransferPath(entity, oldDown, candidate, probeAnchor, support)) {
                    continue;
                }

                SurfaceGravityBasis.LocalView localView = SurfaceGravityBasis.localView(candidate, worldLook);
                state.setLook(localView.yaw(), localView.pitch());
                state.setDownDirection(candidate);
                state.edgeTransferCooldown = EDGE_TRANSFER_COOLDOWN_TICKS;
                state.attached = true;
                SurfaceGravityCollision.setAnchorAndRefreshBox(entity, candidate, probeAnchor);
                snapToSupport(entity, candidate);
                Vec3 nextDown = SurfaceGravityBasis.directionVector(candidate);
                entity.setDeltaMovement(SurfaceGravityBasis.reject(velocity, nextDown));
                return true;
            }
        }
        return false;
    }

    public static boolean tryEdgeTransferFromNormalGravity(Entity entity, Input input, SurfaceState state) {
        if (entity == null || input == null || state == null || state.downDirection != Direction.DOWN || !isMainHandHoldingGravityWand(entity)) {
            return false;
        }
        if (shouldUseVanilla(entity) || findSupport(entity, Direction.DOWN, STEP_DOWN_REACH) == null) {
            return false;
        }

        state.attached = true;
        state.edgeTransferGraceTicks = EDGE_TRANSFER_GRACE_TICKS;
        if (!tryEdgeTransfer(entity, input, state, Direction.DOWN, entity.getDeltaMovement())) {
            return false;
        }

        entity.setNoGravity(true);
        entity.fallDistance = 0.0F;
        setSurfaceGrounded(entity, true);
        return state.downDirection != Direction.DOWN;
    }

    private static List<Vec3> edgeTransferProbeAnchors(Vec3 anchor, Direction oldDown, Vec3 movement) {
        Vec3 direction = movement.lengthSqr() <= EDGE_TRANSFER_MIN_MOVEMENT ? Vec3.ZERO : movement.normalize();
        Vec3 lateral = SurfaceGravityBasis.directionVector(oldDown).cross(direction);
        if (lateral.lengthSqr() > EDGE_TRANSFER_MIN_MOVEMENT) {
            lateral = lateral.normalize();
        }
        ArrayList<Vec3> anchors = new ArrayList<>();
        for (double distance = 0.0D; distance <= EDGE_TRANSFER_FORWARD_REACH + 1.0E-6D; distance += EDGE_TRANSFER_SAMPLE_STEP) {
            Vec3 center = anchor.add(direction.scale(distance));
            anchors.add(center);
            if (lateral.lengthSqr() > EDGE_TRANSFER_MIN_MOVEMENT) {
                anchors.add(center.add(lateral.scale(EDGE_TRANSFER_LATERAL_REACH)));
                anchors.add(center.subtract(lateral.scale(EDGE_TRANSFER_LATERAL_REACH)));
            }
        }
        return anchors;
    }

    private static boolean hasEdgeTransferPath(
            Entity entity,
            Direction oldDown,
            Direction candidateDown,
            Vec3 anchor,
            SurfaceSupport initialSupport
    ) {
        return hasCandidateSurfacePath(entity, oldDown, candidateDown, anchor, initialSupport);
    }

    private static boolean hasCandidateSurfacePath(
            Entity entity,
            Direction oldDown,
            Direction candidateDown,
            Vec3 anchor,
            SurfaceSupport initialSupport
    ) {
        Vec3 path = SurfaceGravityBasis.directionVector(oldDown);
        if (path.lengthSqr() <= EDGE_TRANSFER_MIN_MOVEMENT || initialSupport == null) {
            return false;
        }

        double referenceGap = initialSupport.gap();
        double lastRequiredGap = referenceGap;
        for (int i = 0; i < EDGE_TRANSFER_PATH_REQUIRED_BLOCKS; i++) {
            Vec3 sampleAnchor = anchor.add(path.scale(i * EDGE_TRANSFER_PATH_STEP));
            AABB clearanceBox = edgeTransferClearanceBox(entity, candidateDown, sampleAnchor);
            if (!entity.level().noCollision(entity, clearanceBox.deflate(1.0E-7D))) {
                return false;
            }
            SurfaceSupport support = findSupport(entity, candidateDown, EDGE_TRANSFER_REACH, clearanceBox);
            if (support == null || Math.abs(support.gap() - referenceGap) > EDGE_TRANSFER_PATH_PLANE_TOLERANCE) {
                return false;
            }
            lastRequiredGap = support.gap();
        }

        Vec3 optionalAnchor = anchor.add(path.scale(EDGE_TRANSFER_PATH_REQUIRED_BLOCKS * EDGE_TRANSFER_PATH_STEP));
        SurfaceSupport optionalSupport = findSupport(
                entity,
                candidateDown,
                EDGE_TRANSFER_REACH,
                edgeTransferClearanceBox(entity, candidateDown, optionalAnchor)
        );
        return optionalSupport == null
                || Math.abs(optionalSupport.gap() - lastRequiredGap) <= EDGE_TRANSFER_PATH_PLANE_TOLERANCE;
    }

    private static AABB edgeTransferClearanceBox(Entity entity, Direction downDirection, Vec3 anchor) {
        double halfWidth = entity.getDimensions(entity.getPose()).width() * 0.5D;
        double height = EDGE_TRANSFER_PATH_CLEARANCE_HEIGHT;
        return switch (downDirection) {
            case DOWN -> new AABB(anchor.x - halfWidth, anchor.y, anchor.z - halfWidth,
                    anchor.x + halfWidth, anchor.y + height, anchor.z + halfWidth);
            case UP -> new AABB(anchor.x - halfWidth, anchor.y - height, anchor.z - halfWidth,
                    anchor.x + halfWidth, anchor.y, anchor.z + halfWidth);
            case NORTH -> new AABB(anchor.x - halfWidth, anchor.y - halfWidth, anchor.z,
                    anchor.x + halfWidth, anchor.y + halfWidth, anchor.z + height);
            case SOUTH -> new AABB(anchor.x - halfWidth, anchor.y - halfWidth, anchor.z - height,
                    anchor.x + halfWidth, anchor.y + halfWidth, anchor.z);
            case WEST -> new AABB(anchor.x, anchor.y - halfWidth, anchor.z - halfWidth,
                    anchor.x + height, anchor.y + halfWidth, anchor.z + halfWidth);
            case EAST -> new AABB(anchor.x - height, anchor.y - halfWidth, anchor.z - halfWidth,
                    anchor.x, anchor.y + halfWidth, anchor.z + halfWidth);
        };
    }

    private static boolean holdEdgeTransferGrace(
            Entity entity,
            Input input,
            SurfaceState state,
            Direction downDirection,
            Vec3 velocity
    ) {
        if (state.edgeTransferGraceTicks <= 0 || state.detachTicks > 0 || input.shift() || input.jump()) {
            return false;
        }
        Vec3 down = SurfaceGravityBasis.directionVector(downDirection);
        Vec3 movement = inputMovement(input, downDirection, state.localYaw);
        Vec3 tangentialVelocity = SurfaceGravityBasis.reject(velocity, down);
        if (movement.lengthSqr() <= EDGE_TRANSFER_MIN_MOVEMENT
                && tangentialVelocity.lengthSqr() <= EDGE_TRANSFER_MIN_MOVEMENT) {
            return false;
        }
        Vec3 moveVelocity = tangentialVelocity.add(movement.scale(AIR_ACCELERATION));
        Vec3 moved = move(entity, moveVelocity, downDirection);
        entity.setDeltaMovement(applyDrag(SurfaceGravityBasis.reject(moved, down), down, AIR_TANGENT_DRAG));
        state.attached = false;
        setSurfaceGrounded(entity, false);
        return true;
    }

    private static List<Direction> edgeTransferCandidates(Direction oldDown, Vec3 movement) {
        Vec3 preferred = movement.normalize().scale(-1.0D);
        ArrayList<Direction> candidates = new ArrayList<>(4);
        for (Direction direction : Direction.values()) {
            if (isPerpendicular(oldDown, direction)
                    && SurfaceGravityBasis.directionVector(direction).dot(preferred) >= EDGE_TRANSFER_OUTER_DOT_MIN) {
                candidates.add(direction);
            }
        }
        candidates.sort((a, b) -> Double.compare(
                SurfaceGravityBasis.directionVector(b).dot(preferred),
                SurfaceGravityBasis.directionVector(a).dot(preferred)
        ));
        return candidates;
    }

    private static boolean isPerpendicular(Direction a, Direction b) {
        return a != null && b != null && a.getAxis() != b.getAxis();
    }

    public static BlockPos getSurfaceLandingPos(Entity entity, Direction downDirection, float yOffset) {
        if (entity == null || downDirection == null) {
            return null;
        }
        Vec3 anchor = SurfaceGravityCollision.anchorFromBox(downDirection, entity.getBoundingBox());
        Vec3 down = SurfaceGravityBasis.directionVector(downDirection);
        return BlockPos.containing(anchor.add(down.scale(yOffset)));
    }

    private static void updateCollisionFlags(Entity entity, Vec3 requested, Vec3 adjusted, Direction downDirection) {
        Vec3 down = SurfaceGravityBasis.directionVector(downDirection);
        Vec3 requestedTangent = SurfaceGravityBasis.reject(requested, down);
        Vec3 adjustedTangent = SurfaceGravityBasis.reject(adjusted, down);
        double requestedDown = requested.dot(down);
        double adjustedDown = adjusted.dot(down);
        boolean tangentBlocked = requestedTangent.lengthSqr() > adjustedTangent.lengthSqr() + 1.0E-7D;
        boolean normalBlocked = Math.abs(requestedDown - adjustedDown) > 1.0E-7D;
        boolean hitSurface = normalBlocked && requestedDown > adjustedDown;

        entity.horizontalCollision = tangentBlocked;
        entity.verticalCollision = normalBlocked;
        entity.verticalCollisionBelow = hitSurface;
        ((SurfaceGravityEntityAccessor) entity).monvhua$setOnGround(hitSurface);
    }

    private static void setSurfaceGrounded(Entity entity, boolean grounded) {
        entity.verticalCollisionBelow = grounded;
        entity.verticalCollision = grounded || entity.verticalCollision;
        ((SurfaceGravityEntityAccessor) entity).monvhua$setOnGround(grounded);
    }

    private static void updateBodyYaw(SurfaceState state) {
        // Velocity-based vanilla body tracking turns wall strafing into an
        // unwanted world-up/world-down tilt. Track the local view instead.
        state.updateBodyYaw(state.localYaw);
    }

    private static void snapToSupport(Entity entity, Direction downDirection) {
        SurfaceSupport support = findSupport(entity, downDirection, SUPPORT_PROBE);
        if (support == null) {
            return;
        }
        double correction = support.gap() - SUPPORT_TARGET_GAP;
        if (Math.abs(correction) <= SUPPORT_CORRECTION_DEADBAND) {
            return;
        }
        Vec3 down = SurfaceGravityBasis.directionVector(downDirection);
        entity.setBoundingBox(entity.getBoundingBox().move(down.scale(correction)));
        SurfaceGravityCollision.syncPositionToBox(entity, downDirection);
    }

    public static SurfaceSupport findSupport(Entity entity, Direction downDirection, double reach) {
        return findSupport(entity, downDirection, reach, entity.getBoundingBox());
    }

    private static SurfaceSupport findSupport(Entity entity, Direction downDirection, double reach, AABB box) {
        Vec3 down = SurfaceGravityBasis.directionVector(downDirection);
        AABB probe = box.move(down.scale(reach + SUPPORT_EPSILON));
        AABB swept = box.minmax(probe).inflate(0.01D);
        SurfaceSupport closest = null;
        double closestGap = Double.MAX_VALUE;

        int minX = (int) Math.floor(swept.minX) - 1;
        int minY = (int) Math.floor(swept.minY) - 1;
        int minZ = (int) Math.floor(swept.minZ) - 1;
        int maxX = (int) Math.floor(swept.maxX) + 1;
        int maxY = (int) Math.floor(swept.maxY) + 1;
        int maxZ = (int) Math.floor(swept.maxZ) + 1;

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    BlockState state = entity.level().getBlockState(pos);
                    if (state.isAir()) {
                        continue;
                    }
                    VoxelShape shape = state.getCollisionShape(entity.level(), pos, CollisionContext.of(entity));
                    if (shape.isEmpty()) {
                        continue;
                    }
                    for (AABB localBounds : shape.toAabbs()) {
                        AABB bounds = localBounds.move(pos);
                        Double gap = surfaceGap(box, bounds, downDirection);
                        if (gap == null || gap < -SUPPORT_EPSILON || gap > reach + SUPPORT_EPSILON) {
                            continue;
                        }
                        if (gap < closestGap) {
                            closest = new SurfaceSupport(gap);
                            closestGap = gap;
                        }
                    }
                }
            }
        }
        return closest;
    }

    private static boolean isClimbable(Entity entity, Direction downDirection) {
        AABB box = entity.getBoundingBox().inflate(0.08D);
        int minX = (int) Math.floor(box.minX);
        int minY = (int) Math.floor(box.minY);
        int minZ = (int) Math.floor(box.minZ);
        int maxX = (int) Math.floor(box.maxX);
        int maxY = (int) Math.floor(box.maxY);
        int maxZ = (int) Math.floor(box.maxZ);
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockState state = entity.level().getBlockState(new BlockPos(x, y, z));
                    if (state.is(BlockTags.CLIMBABLE) || state.getBlock() instanceof TrapDoorBlock) {
                        return true;
                    }
                }
            }
        }
        return findSupport(entity, downDirection.getOpposite(), 0.16D) != null;
    }

    private static Double surfaceGap(AABB entityBox, AABB blockBox, Direction downDirection) {
        if (!overlapsOnSurfaceAxes(entityBox, blockBox, downDirection)) {
            return null;
        }
        return switch (downDirection) {
            case DOWN -> entityBox.minY - blockBox.maxY;
            case UP -> blockBox.minY - entityBox.maxY;
            case NORTH -> entityBox.minZ - blockBox.maxZ;
            case SOUTH -> blockBox.minZ - entityBox.maxZ;
            case WEST -> entityBox.minX - blockBox.maxX;
            case EAST -> blockBox.minX - entityBox.maxX;
        };
    }

    private static boolean overlapsOnSurfaceAxes(AABB a, AABB b, Direction downDirection) {
        return switch (downDirection.getAxis()) {
            case X -> rangesOverlap(a.minY, a.maxY, b.minY, b.maxY) && rangesOverlap(a.minZ, a.maxZ, b.minZ, b.maxZ);
            case Y -> rangesOverlap(a.minX, a.maxX, b.minX, b.maxX) && rangesOverlap(a.minZ, a.maxZ, b.minZ, b.maxZ);
            case Z -> rangesOverlap(a.minX, a.maxX, b.minX, b.maxX) && rangesOverlap(a.minY, a.maxY, b.minY, b.maxY);
        };
    }

    private static boolean rangesOverlap(double minA, double maxA, double minB, double maxB) {
        return maxA > minB + 1.0E-4D && maxB > minA + 1.0E-4D;
    }

    public static final class SurfaceState {
        private Direction downDirection;
        private float localYaw;
        private float localPitch;
        private float localBodyYaw;
        private float lastLocalBodyYaw;
        private float crouchProgress;
        private float lastCrouchProgress;
        private int lastCrouchUpdateAge = Integer.MIN_VALUE;
        private int detachTicks;
        private int edgeTransferCooldown;
        private int edgeTransferGraceTicks;
        private boolean attached;

        public SurfaceState(Direction downDirection, float localYaw, float localPitch) {
            this.downDirection = downDirection;
            this.localYaw = localYaw;
            this.localPitch = localPitch;
            this.localBodyYaw = localYaw;
            this.lastLocalBodyYaw = localYaw;
        }

        public Direction downDirection() {
            return downDirection;
        }

        public void setDownDirection(Direction downDirection) {
            Direction next = downDirection == null ? Direction.DOWN : downDirection;
            if (this.downDirection != next) {
                this.downDirection = next;
                resetBodyYaw();
            } else {
                this.downDirection = next;
            }
        }

        public float localYaw() {
            return localYaw;
        }

        public float localPitch() {
            return localPitch;
        }

        public float localBodyYaw() {
            return localBodyYaw;
        }

        public float lastLocalBodyYaw() {
            return lastLocalBodyYaw;
        }

        public void setLook(float localYaw, float localPitch) {
            this.localYaw = localYaw;
            this.localPitch = Math.clamp(localPitch, -89.0F, 89.0F);
        }

        public void updateCrouch(boolean crouching, int age) {
            if (this.lastCrouchUpdateAge == age) {
                return;
            }
            int ticks = this.lastCrouchUpdateAge == Integer.MIN_VALUE
                    ? 1
                    : Math.clamp(age - this.lastCrouchUpdateAge, 1, 4);
            this.lastCrouchUpdateAge = age;
            for (int i = 0; i < ticks; i++) {
                this.lastCrouchProgress = this.crouchProgress;
                float target = crouching ? 1.0F : 0.0F;
                this.crouchProgress += (target - this.crouchProgress) * 0.5F;
                if (Math.abs(target - this.crouchProgress) < 0.01F) {
                    this.crouchProgress = target;
                }
            }
        }

        public float crouchProgress(float tickProgress) {
            return Math.clamp(Mth.lerp(tickProgress, this.lastCrouchProgress, this.crouchProgress), 0.0F, 1.0F);
        }

        private void resetBodyYaw() {
            this.localBodyYaw = this.localYaw;
            this.lastLocalBodyYaw = this.localYaw;
        }

        public void snapBodyYawToLook() {
            resetBodyYaw();
        }

        private void updateBodyYaw(float targetYaw) {
            this.lastLocalBodyYaw = this.localBodyYaw;
            this.localBodyYaw += Mth.wrapDegrees(targetYaw - this.localBodyYaw) * 0.3F;
            float headDelta = Mth.wrapDegrees(this.localYaw - this.localBodyYaw);
            float maxHeadDelta = 50.0F;
            if (Math.abs(headDelta) > maxHeadDelta) {
                this.localBodyYaw += headDelta - Math.signum(headDelta) * maxHeadDelta;
            }
        }
    }

    public record SurfaceSupport(double gap) {
    }
}
