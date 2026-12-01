package com.kuilunfuzhe.monvhua.features.swing;

import com.kuilunfuzhe.monvhua.entity.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Comparator;
import com.kuilunfuzhe.monvhua.item.swing.SwingAssemblyItems;

public class SwingEntity extends Entity {
    private static final double SEAT_HEIGHT_OFFSET = -0.45;
    private static final float MAX_SWING_ANGLE = Mth.DEG_TO_RAD * 75f;
    private static final float GRAVITY_ACCELERATION = 0.0075f;
    private static final float AIR_DAMPING = 0.992f;
    private static final float INPUT_ACCELERATION = 0.0045f;
    private static final float CLIENT_CORRECTION = 0.2f;
    private static final double COLLISION_EPSILON = 0.015;
    private static final EntityDataAccessor<Float> ANGLE = SynchedEntityData.defineId(SwingEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> VELOCITY = SynchedEntityData.defineId(SwingEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> Z_AXIS = SynchedEntityData.defineId(SwingEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> INPUT_SIGN = SynchedEntityData.defineId(SwingEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> STRUCTURE = SynchedEntityData.defineId(SwingEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<CompoundTag> SEATS = SynchedEntityData.defineId(SwingEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<CompoundTag> MOTION = SynchedEntityData.defineId(SwingEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private SwingStructure structure = new SwingStructure(java.util.List.of());
    private float previousAngle;
    private float renderAngle;
    private float renderPreviousAngle;
    private boolean renderAngleInitialized;
    private final SwingMotionTimeline motionTimeline = new SwingMotionTimeline();
    private final java.util.ArrayDeque<SwingMotionTimeline.Snapshot> interactionHistory = new java.util.ArrayDeque<>();
    private final Map<java.util.UUID, Integer> passengerSeats = new HashMap<>();
    private Entity platformPassenger;
    private SwingStructureSpace collisionPose;
    private java.util.List<AABB> collisionBoxes = java.util.List.of();
    private long collisionBuilds;
    public long collisionBuilds() { return collisionBuilds; }
    public int cachedCollisionBoxCount() { return collisionBoxes.size(); }

    public SwingEntity(EntityType<? extends SwingEntity> type, Level world) { super(type, world); noPhysics = true; }
    public SwingEntity(Level world, Vec3 pivot, SwingStructure structure, boolean zAxis) {
        this(world, pivot, structure, zAxis, 1);
    }
    public SwingEntity(Level world, Vec3 pivot, SwingStructure structure, boolean zAxis, int inputSign) {
        this(ModEntities.SWING, world); setPos(pivot); this.structure = structure; entityData.set(Z_AXIS, zAxis); entityData.set(INPUT_SIGN, inputSign < 0 ? -1 : 1); syncStructure(); refreshStructureBounds();
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(ANGLE, 0f); b.define(VELOCITY, 0f); b.define(Z_AXIS, false); b.define(INPUT_SIGN, 1); b.define(STRUCTURE, new CompoundTag()); b.define(SEATS, new CompoundTag()); b.define(MOTION, new CompoundTag()); }
    private void syncSeats() {
        var n = new CompoundTag();
        passengerSeats.forEach((id, seat) -> n.putInt(id.toString(), seat));
        entityData.set(SEATS, n);
    }
    private void pruneSeats() {
        if (!level().isClientSide() && passengerSeats.entrySet().removeIf(e ->
                getPassengers().stream().noneMatch(p -> p.getUUID().equals(e.getKey())))) syncSeats();
    }
    public SwingStructure structure() { return structure; }
    private void syncStructure() {
        var n = new CompoundTag();
        n.putLongArray("P", structure.packedPositions().stream().mapToLong(Long::longValue).toArray());
        n.putIntArray("S", structure.stateIds().stream().mapToInt(Integer::intValue).toArray());
        entityData.set(STRUCTURE, n);
        SwingSpatialIndex.register(this);
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (data == MOTION && level().isClientSide()) {
            var snapshot = entityData.get(MOTION);
            float a = snapshot.getFloat("Angle").orElse(0f);
            motionTimeline.accept(snapshot.getLong("Tick").orElse(0L), a,
                    snapshot.getFloat("Velocity").orElse(0f), tickCount);
            if (Math.abs(a - renderAngle) > 1f) {
                renderAngle = a;
                renderPreviousAngle = a;
            }
        }
        if (data == SEATS && level().isClientSide()) {
            passengerSeats.clear();
            var n = entityData.get(SEATS);
            for (String id : n.keySet()) {
                try { passengerSeats.put(java.util.UUID.fromString(id), n.getInt(id).orElse(-1)); }
                catch (IllegalArgumentException ignored) { }
            }
        }
        if (data == STRUCTURE) {
            renderAngleInitialized = false;
            motionTimeline.clear();
            interactionHistory.clear();
            var n = entityData.get(STRUCTURE);
            structure = SwingStructure.fromPacked(java.util.Arrays.stream(n.getLongArray("P").orElse(new long[0])).boxed().toList(), java.util.Arrays.stream(n.getIntArray("S").orElse(new int[0])).boxed().toList());
            refreshStructureBounds();
            SwingSpatialIndex.register(this);
            com.kuilunfuzhe.monvhua.MonvhuaMod.LOGGER.info("[SwingDiag] STRUCTURE_RECEIVED side={} uuid={} blocks={} pos={} bounds={}",
                    level().isClientSide() ? "CLIENT" : "SERVER", getUUID(), structure.blocks().size(), position(), getBoundingBox());
        }
        if (data == ANGLE || data == Z_AXIS) refreshStructureBounds();
    }
    public float angle(float tickDelta) {
        if (!level().isClientSide()) return entityData.get(ANGLE);
        if (!renderAngleInitialized) {
            renderAngle = entityData.get(ANGLE);
            renderPreviousAngle = renderAngle;
            renderAngleInitialized = true;
        }
        return Mth.lerp(tickDelta, renderPreviousAngle, renderAngle);
    }
    public boolean zAxis() { return entityData.get(Z_AXIS); }
    public SwingStructureSpace space(float tickDelta) {
        return new SwingStructureSpace(structure, position(), angle(tickDelta), zAxis());
    }
    public boolean ignoresCollision(Entity entity) { return entity.getVehicle() == this || entity == platformPassenger; }
    public java.util.List<VoxelShape> worldCollisionShapes() {
        return worldCollisionShapes(null);
    }
    public java.util.List<VoxelShape> worldCollisionShapes(AABB query) {
        SwingStructureSpace pose = space(1);
        if (!pose.equals(collisionPose)) {
            collisionPose = pose;
            collisionBoxes = pose.collisionBoxes(null);
            collisionBuilds++;
        }
        return collisionBoxes.stream().filter(box -> query == null || box.intersects(query)).map(Shapes::create).toList();
    }
    public Optional<SwingStructureSpace.Hit> raycastStructure(Vec3 start, Vec3 end, float tickDelta) {
        return space(tickDelta).raycast(start, end);
    }
    private Optional<SwingStructureSpace.Hit> interactionHit(Vec3 start, Vec3 end) {
        var current = raycastStructure(start, end, 1);
        if (current.isPresent() || level().isClientSide()) return current;
        // The client displays a buffered server pose. Recheck the same in-range ray against
        // recent authoritative poses; client-supplied positions never authorize a hit.
        var recent = interactionHistory.descendingIterator();
        while (recent.hasNext()) {
            var sample = recent.next();
            if (level().getGameTime() - sample.tick() > 8) continue;
            var hit = new SwingStructureSpace(structure, position(), sample.angle(), zAxis()).raycast(start, end);
            if (hit.isPresent()) return hit;
        }
        return Optional.empty();
    }
    public Optional<Vec3> raycastSeat(Vec3 start, Vec3 end, float tickDelta) {
        return raycastStructure(start, end, tickDelta).filter(hit -> hit.seat() >= 0).map(SwingStructureSpace.Hit::worldPoint);
    }
    @Override public boolean isPickable() { return !isRemoved() && !structure.blocks().isEmpty(); }
    public boolean isSeatPoint(Vec3 worldPoint) {
        Vec3 local = SwingTransform.rotate(worldPoint.subtract(position()), -entityData.get(ANGLE), zAxis());
        return structure.seatShapes().stream().anyMatch(box -> box.contains(local));
    }
    private void refreshStructureBounds() {
        setBoundingBox(calculateStructureBounds());
    }
    public AABB structureBounds() {
        return level().isClientSide() ? space(0).bounds().minmax(space(1).bounds()) : getBoundingBox();
    }
    @Override public void setPos(double x, double y, double z) {
        super.setPos(x, y, z);
        refreshStructureBounds();
    }
    @Override public void refreshDimensions() {
        super.refreshDimensions();
        refreshStructureBounds();
    }
    private AABB calculateStructureBounds() {
        // Entity's constructor calls this before our fields and tracked data exist.
        if (structure == null || structure.blocks().isEmpty()) return new AABB(getX(), getY(), getZ(), getX(), getY(), getZ());
        return space(1).bounds();
    }

    public void addImpulse(float amount) { entityData.set(VELOCITY, Mth.clamp(entityData.get(VELOCITY) + amount, -.12f, .12f)); }
    @Override public void tick() {
        super.tick(); previousAngle = entityData.get(ANGLE);
        pruneSeats();
        if (level().isClientSide()) {
            if (!renderAngleInitialized) {
                renderAngle = previousAngle;
                renderPreviousAngle = previousAngle;
                renderAngleInitialized = true;
            }
            renderPreviousAngle = renderAngle;
            float target = motionTimeline.sample(tickCount, entityData.get(ANGLE));
            float previousTarget = motionTimeline.sample(tickCount - 1, entityData.get(ANGLE));
            float predicted = Mth.clamp(renderAngle + target - previousTarget, -MAX_SWING_ANGLE, MAX_SWING_ANGLE);
            renderAngle = Mth.lerp(CLIENT_CORRECTION, predicted, target);
            carryStandingPlayers(space(0).bounds().minmax(space(1).bounds()), renderPreviousAngle, renderAngle);
        }
        if (!level().isClientSide) {
            AABB previousBounds = getBoundingBox();
            float a = entityData.get(ANGLE), v = entityData.get(VELOCITY);
            float input = 0f;
            for (Entity p : getPassengers()) if (p instanceof ServerPlayer player) {
                input += (player.getLastClientInput().forward() ? 1f : 0f)
                        - (player.getLastClientInput().backward() ? 1f : 0f);
            }
            input = Mth.clamp(input, -1f, 1f);
            // Pendulum recovery. A one-block horizontal displacement is the
            // sustained-input target; alternating input can continue building speed.
            v -= Mth.sin(a) * GRAVITY_ACCELERATION;
            v *= AIR_DAMPING;
            float ropeLength = Math.max(1f, structure.seatBlocks().stream()
                    .mapToInt(b -> -b.localPos().getY()).max().orElse(2));
            float sustained = (float) Math.asin(Math.min(1.0, 1.0 / ropeLength));
            if (input != 0f) {
                float target = input * entityData.get(INPUT_SIGN) * sustained;
                float error = target - a;
                v += Mth.clamp(error * INPUT_ACCELERATION, -INPUT_ACCELERATION, INPUT_ACCELERATION);
            }
            a += v;
            if (a > MAX_SWING_ANGLE || a < -MAX_SWING_ANGLE) {
                a = Mth.clamp(a, -MAX_SWING_ANGLE, MAX_SWING_ANGLE);
                v *= -.25f;
            }
            entityData.set(ANGLE, a); entityData.set(VELOCITY, v);
            var snapshot = new CompoundTag();
            snapshot.putLong("Tick", level().getGameTime());
            snapshot.putFloat("Angle", a);
            snapshot.putFloat("Velocity", v);
            entityData.set(MOTION, snapshot);
            interactionHistory.addLast(new SwingMotionTimeline.Snapshot(level().getGameTime(), a, v));
            while (interactionHistory.size() > 9) interactionHistory.removeFirst();
            refreshStructureBounds();
            var supported = carryStandingPlayers(previousBounds.minmax(getBoundingBox()), previousAngle, a);
            pushIntersectingPlayers(previousBounds.minmax(getBoundingBox()), previousAngle, a, supported);
        }
        refreshStructureBounds();
        SwingSpatialIndex.register(this);
    }
    @Override protected void positionRider(Entity passenger, MoveFunction updater) {
        var slots = structure.seatSlots();
        if (slots.isEmpty()) return;
        int index = passengerSeats.getOrDefault(passenger.getUUID(), -1);
        if (index < 0 || index >= slots.size()) {
            // Passenger and tracked-data packets can arrive separately. Never guess a client seat.
            if (level().isClientSide()) return;
            index = firstFreeSeat();
            if (index < 0) return;
            passengerSeats.put(passenger.getUUID(), index);
            syncSeats();
        }
        AABB bounds = slots.get(index);
        Vec3 seat = space(1).toWorld(new Vec3((bounds.minX + bounds.maxX) / 2, bounds.maxY + SEAT_HEIGHT_OFFSET, (bounds.minZ + bounds.maxZ) / 2));
        updater.accept(passenger, seat.x, seat.y, seat.z);
    }
    @Override public Vec3 getDismountLocationForPassenger(net.minecraft.world.entity.LivingEntity passenger) {
        // Our entity origin is the suspension pivot, several blocks above the seat.
        // Vanilla's origin-based fallback teleports riders there on dismount. Keep
        // the actual rider position instead, including the current swing rotation.
        // This also works after the passenger relationship/seat assignment is removed.
        return passenger.position();
    }
    private int firstFreeSeat() {
        boolean[] used = new boolean[structure.seatSlots().size()];
        for (int i : passengerSeats.values()) if (i >= 0 && i < used.length) used[i] = true;
        for (int i=0; i<used.length; i++) if (!used[i]) return i;
        return -1;
    }
    private boolean mountAtSeat(Player passenger, int seat) {
        if (level().isClientSide() || seat < 0 || seat >= structure.seatSlots().size()) return false;
        pruneSeats();
        if (passenger.isPassenger() || passengerSeats.containsValue(seat)) return false;
        passengerSeats.put(passenger.getUUID(), seat);
        boolean mounted = passenger.startRiding(this);
        if (!mounted) passengerSeats.remove(passenger.getUUID());
        syncSeats();
        return mounted;
    }

    public static boolean trySeatCarried(ServerPlayer observer, ServerPlayer passenger) {
        Vec3 start = observer.getEyePosition();
        Vec3 end = start.add(observer.getViewVector(1.0f).scale(observer.entityInteractionRange()));
        SwingEntity selectedSwing = null;
        int selectedSeat = -1;
        Vec3 selectedHit = null;
        double best = Double.POSITIVE_INFINITY;
        for (SwingEntity swing : SwingSpatialIndex.find(observer.level(), new AABB(start, end).inflate(1.0))) {
            var candidate = swing.interactionHit(start, end);
            if (candidate.isPresent()) {
                Vec3 worldHit = candidate.get().worldPoint();
                double distance = start.distanceToSqr(worldHit);
                if (distance < best) {
                    best = distance;
                    selectedSwing = swing;
                    selectedSeat = candidate.get().seat();
                    selectedHit = worldHit;
                }
            }
        }
        if (selectedSwing == null || selectedHit == null || selectedSeat < 0) return false;
        var obstruction = observer.level().clip(new net.minecraft.world.level.ClipContext(start, selectedHit,
                net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, observer));
        if (obstruction.getType() != net.minecraft.world.phys.HitResult.Type.MISS
                && start.distanceToSqr(obstruction.getLocation()) + 1.0e-6 < best) return false;
        return selectedSwing.mountAtSeat(passenger, selectedSeat);
    }

    private void pushIntersectingPlayers(AABB sweptBounds, float fromAngle, float toAngle, java.util.Set<java.util.UUID> supported) {
        if (!(level() instanceof ServerLevel world) || structure.blocks().isEmpty()) return;
        double radius = Math.max(1.0, -structure.localBounds().minY);
        int steps = Mth.clamp((int) Math.ceil(Math.abs(toAngle - fromAngle) * radius / .35), 1, 12);
        for (Player player : world.getEntitiesOfClass(Player.class, sweptBounds.inflate(.25),
                player -> player.isAlive() && player.getVehicle() != this && !player.isSpectator())) {
            AABB playerBox = player.getBoundingBox();
            // A carried standing player is already at the final pose. Earlier sweep samples
            // must not push them backwards into the old platform position.
            for (int step = supported.contains(player.getUUID()) ? steps : 1; step <= steps; step++) {
                float angle = Mth.lerp(step / (float) steps, fromAngle, toAngle);
                for (AABB shape : new SwingStructureSpace(structure, position(), angle, zAxis()).collisionBoxes(playerBox.inflate(.5))) {
                        if (!shape.intersects(playerBox)) continue;
                        for (Vec3 correction : separations(playerBox, shape)) {
                            AABB moved = playerBox.move(correction);
                            if (!world.noCollision(player, moved.deflate(1.0e-7))) continue;
                            player.setPos(player.position().add(correction));
                            Vec3 velocity = player.getDeltaMovement();
                            player.setDeltaMovement(correction.x == 0 ? velocity.x : 0,
                                    correction.y == 0 ? velocity.y : Math.max(0, velocity.y),
                                    correction.z == 0 ? velocity.z : 0);
                            playerBox = moved;
                            break;
                        }
                }
            }
        }
    }

    private java.util.Set<java.util.UUID> carryStandingPlayers(AABB sweptBounds, float fromAngle, float toAngle) {
        java.util.Set<java.util.UUID> carried = new java.util.HashSet<>();
        if (Math.abs(toAngle - fromAngle) < 1.0e-6) return carried;
        for (Player player : level().getEntitiesOfClass(Player.class, sweptBounds.inflate(.25),
                player -> player.isAlive() && !player.isPassenger() && !player.isSpectator()
                        && (!level().isClientSide() || player.isLocalPlayer()))) {
            if (player.getDeltaMovement().y > .1) continue;
            AABB playerBox = player.getBoundingBox();
            Vec3 feet = new Vec3((playerBox.minX + playerBox.maxX) * .5, playerBox.minY,
                    (playerBox.minZ + playerBox.maxZ) * .5);
            boolean supported = false;
            for (AABB oldShape : new SwingStructureSpace(structure, position(), fromAngle, zAxis()).collisionBoxes(playerBox.inflate(.2))) {
                    if (feet.y < oldShape.maxY - .08 || feet.y > oldShape.maxY + .16) continue;
                    if (playerBox.maxX <= oldShape.minX || playerBox.minX >= oldShape.maxX
                            || playerBox.maxZ <= oldShape.minZ || playerBox.minZ >= oldShape.maxZ) continue;
                    supported = true;
                    break;
            }
            if (!supported) continue;
            Vec3 localFeet = SwingTransform.rotate(feet.subtract(position()), -fromAngle, zAxis());
            Vec3 movedFeet = SwingTransform.localToWorld(localFeet, position(), toAngle, zAxis());
            platformPassenger = player;
            try {
                player.move(MoverType.SHULKER_BOX, movedFeet.subtract(feet));
            } finally {
                platformPassenger = null;
            }
            player.fallDistance = 0;
            carried.add(player.getUUID());
        }
        return carried;
    }

    private static java.util.List<Vec3> separations(AABB entity, AABB obstacle) {
        double west = obstacle.minX - entity.maxX - COLLISION_EPSILON;
        double east = obstacle.maxX - entity.minX + COLLISION_EPSILON;
        double down = obstacle.minY - entity.maxY - COLLISION_EPSILON;
        double up = obstacle.maxY - entity.minY + COLLISION_EPSILON;
        double north = obstacle.minZ - entity.maxZ - COLLISION_EPSILON;
        double south = obstacle.maxZ - entity.minZ + COLLISION_EPSILON;
        java.util.ArrayList<Vec3> candidates = new java.util.ArrayList<>(java.util.List.of(
                new Vec3(west,0,0), new Vec3(east,0,0), new Vec3(0,down,0),
                new Vec3(0,up,0), new Vec3(0,0,north), new Vec3(0,0,south)));
        candidates.sort(Comparator.comparingDouble(Vec3::lengthSqr));
        return candidates;
    }
    @Override public boolean canAddPassenger(Entity passenger) {
        if (!(passenger instanceof Player)) return false;
        Integer assigned = passengerSeats.get(passenger.getUUID());
        return assigned != null && assigned >= 0 && assigned < structure.seatSlots().size()
                || firstFreeSeat() >= 0;
    }
    @Override public InteractionResult interact(Player player, InteractionHand hand) {
        com.kuilunfuzhe.monvhua.MonvhuaMod.LOGGER.info("[SwingDiag] ENTITY_INTERACT side={} uuid={} player={} hand={} blocks={} canHit={} bounds={} seatLocal={}",
                level().isClientSide() ? "CLIENT" : "SERVER", getUUID(), player.getName().getString(), hand, structure.blocks().size(), isPickable(), getBoundingBox(), structure.seatBounds());
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) return InteractionResult.PASS;
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getViewVector(1.0f).scale(player.entityInteractionRange()));
        var selection = interactionHit(start, end);
        if (selection.isEmpty() || selection.get().seat() < 0) return InteractionResult.PASS;
        Vec3 localHit = selection.get().localPoint();
        int seat = selection.get().seat();
        var slots = structure.seatSlots();
        java.util.Optional<Vec3> hit = java.util.Optional.of(selection.get().worldPoint());
        com.kuilunfuzhe.monvhua.MonvhuaMod.LOGGER.info("[SwingDiag] SEAT_RAY uuid={} eye={} end={} hit={} accepted={} angle={}",
                getUUID(), start, end, hit, hit.isPresent(), entityData.get(ANGLE));
        if (hit.isEmpty()) return InteractionResult.PASS;
        if (seat < 0) return InteractionResult.PASS;
        com.kuilunfuzhe.monvhua.MonvhuaMod.LOGGER.info("[SwingDiag] SEAT_SELECTED uuid={} seat={} hitLocal={} slots={}",
                getUUID(), seat, localHit, slots.size());
        pruneSeats();
        if (passengerSeats.containsValue(seat)) {
            com.kuilunfuzhe.monvhua.MonvhuaMod.LOGGER.info("[SwingDiag] SEAT_OCCUPIED uuid={} seat={}", getUUID(), seat);
            return InteractionResult.PASS;
        }
        var obstruction = level().clip(new net.minecraft.world.level.ClipContext(start, hit.get(),
                net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, player));
        if (obstruction.getType() != net.minecraft.world.phys.HitResult.Type.MISS
                && start.distanceToSqr(obstruction.getLocation()) + 1.0e-6 < start.distanceToSqr(hit.get())) return InteractionResult.PASS;
        if (passengerSeats.containsKey(player.getUUID())) return InteractionResult.PASS;
        if (!canAddPassenger(player)) return InteractionResult.PASS;
        if (level().isClientSide()) return InteractionResult.SUCCESS;
        boolean mounted = mountAtSeat(player, seat);
        com.kuilunfuzhe.monvhua.MonvhuaMod.LOGGER.info("[SwingDiag] MOUNT_RESULT uuid={} player={} seat={} mounted={} passengers={}",
                getUUID(), player.getName().getString(), seat, mounted, getPassengers().size());
        return mounted ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }
    @Override protected void readAdditionalSaveData(ValueInput view) {
        entityData.set(ANGLE, view.read("Angle", Codec.FLOAT).orElse(0f));
        entityData.set(VELOCITY, view.read("Velocity", Codec.FLOAT).orElse(0f));
        entityData.set(Z_AXIS, view.read("ZAxis", Codec.BOOL).orElse(false));
        entityData.set(INPUT_SIGN, view.read("InputSign", Codec.INT).orElse(1) < 0 ? -1 : 1);
        var positions = view.read("Positions", Codec.LONG.listOf()).orElse(java.util.List.of());
        var ids = view.read("StateIds", Codec.INT.listOf()).orElse(java.util.List.of());
        structure = SwingStructure.fromPacked(positions, ids);
        syncStructure();
        passengerSeats.clear();
        view.read("SeatAssignments", Codec.unboundedMap(Codec.STRING, Codec.INT)).orElse(Map.of()).forEach((id, seat) -> {
            if (seat >= 0 && seat < structure.seatSlots().size() && !passengerSeats.containsValue(seat)) {
                try { passengerSeats.put(java.util.UUID.fromString(id), seat); }
                catch (IllegalArgumentException ignored) { }
            }
        });
        syncSeats();
    }
    @Override protected void addAdditionalSaveData(ValueOutput view) {
        view.store("Angle", Codec.FLOAT, entityData.get(ANGLE));
        view.store("Velocity", Codec.FLOAT, entityData.get(VELOCITY));
        view.store("ZAxis", Codec.BOOL, entityData.get(Z_AXIS));
        view.store("InputSign", Codec.INT, entityData.get(INPUT_SIGN));
        view.store("Positions", Codec.LONG.listOf(), structure.packedPositions());
        view.store("StateIds", Codec.INT.listOf(), structure.stateIds());
        Map<String, Integer> seats = new HashMap<>();
        passengerSeats.forEach((id, seat) -> seats.put(id.toString(), seat));
        view.store("SeatAssignments", Codec.unboundedMap(Codec.STRING, Codec.INT), seats);
    }
    public void restoreStructure() {
        if (!(level() instanceof ServerLevel world)) return;
        for (SwingBlock block : structure.blocks()) {
            var pos = blockPosition().offset(block.localPos());
            if (world.getBlockState(pos).canBeReplaced()) world.setBlock(pos, block.state(), net.minecraft.world.level.block.Block.UPDATE_ALL);
            else net.minecraft.world.level.block.Block.dropResources(block.state(), world, pos);
        }
        structure = new SwingStructure(java.util.List.of());
    }
    @Override public boolean hurtServer(ServerLevel world, net.minecraft.world.damagesource.DamageSource source, float amount) {
        Entity attacker = source.getEntity();
        if (!(attacker instanceof Player player) || !player.getMainHandItem().is(SwingAssemblyItems.ASSEMBLE_STICK)) return false;
        if (!canPlayerReachStructure(player)) return false;
        ejectPassengers(); restoreStructure(); discard(); return true;
    }
    @Override public InteractionResult interactAt(Player player, Vec3 hitPos, InteractionHand hand) {
        return interact(player, hand);
    }
    public boolean canPlayerReachSeat(Player player) {
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getViewVector(1.0f).scale(player.entityInteractionRange()));
        return raycastSeat(start, end, 1.0f).isPresent();
    }
    public boolean canPlayerReachStructure(Player player) {
        if (player.isSpectator()) return false;
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getViewVector(1).scale(player.entityInteractionRange()));
        var hit = interactionHit(start, end);
        if (hit.isEmpty()) return false;
        var obstruction = level().clip(new net.minecraft.world.level.ClipContext(start, hit.get().worldPoint(),
                net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, player));
        return obstruction.getType() == net.minecraft.world.phys.HitResult.Type.MISS
                || start.distanceToSqr(obstruction.getLocation()) + 1.0e-6 >= start.distanceToSqr(hit.get().worldPoint());
    }
    @Override public void remove(RemovalReason reason) {
        SwingSpatialIndex.unregister(this);
        super.remove(reason);
    }
}
