package com.kuilunfuzhe.monvhua.features.gravity;

import com.kuilunfuzhe.monvhua.entity.ModEntities;
import com.mojang.serialization.Codec;
import org.joml.Vector3f;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

public class GravityBlockEntity extends Entity {
    private static final EntityDataAccessor<Integer> BLOCK_STATE_ID = SynchedEntityData.defineId(GravityBlockEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> GRAVITY_Y = SynchedEntityData.defineId(GravityBlockEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Vector3f> RENDER_GROUP_CENTER = SynchedEntityData.defineId(GravityBlockEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Float> RENDER_GROUP_RADIUS = SynchedEntityData.defineId(GravityBlockEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> RENDER_GROUP_OWNER_ID = SynchedEntityData.defineId(GravityBlockEntity.class, EntityDataSerializers.INT);
    private static final int MAX_AGE = 600;
    private static final double SETTLE_SPEED = 0.08D;

    public float renderPitch;
    public float prevRenderPitch;
    public float renderYaw;
    public float prevRenderYaw;
    public float renderRoll;
    public float prevRenderRoll;
    private float pitchVelocity;
    private float yawVelocity;
    private float rollVelocity;
    private int age;
    private int maxAgeTicks = MAX_AGE;
    private double riseOriginY;
    private double maxRiseDistance;
    private boolean temporary;
    private boolean placeOrDropOnSettle = true;
    private UUID ownerUuid;
    private Vec3 extractStart;
    private Vec3 extractTarget;
    private int extractDelay;
    private int extractAge;
    private int extractTicks;
    private boolean linearExtraction;

    public GravityBlockEntity(EntityType<? extends GravityBlockEntity> type, Level world) {
        super(type, world);
        this.setNoGravity(true);
        randomizeSpin(0.25F, 1.15F);
    }

    public GravityBlockEntity(Level world, double x, double y, double z, BlockState state, Vec3 velocity, double gravity) {
        this(ModEntities.GRAVITY_BLOCK, world);
        this.setPos(x, y, z);
        this.riseOriginY = y;
        this.setBlockState(state);
        this.setDeltaMovement(velocity);
        this.setGravityAmount(gravity);
        randomizeSpin(4.0F, 14.0F);
    }

    private void randomizeSpin(float minDegreesPerTick, float maxDegreesPerTick) {
        float range = Math.max(0.0F, maxDegreesPerTick - minDegreesPerTick);
        this.pitchVelocity = signedSpin(minDegreesPerTick, range);
        this.yawVelocity = signedSpin(minDegreesPerTick, range);
        this.rollVelocity = signedSpin(minDegreesPerTick, range);
    }

    private float signedSpin(float minDegreesPerTick, float range) {
        float speed = minDegreesPerTick + this.level().random.nextFloat() * range;
        return this.level().random.nextBoolean() ? speed : -speed;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(BLOCK_STATE_ID, Block.getId(Blocks.STONE.defaultBlockState()));
        builder.define(GRAVITY_Y, (float) -GravityMagic.WORLD_GRAVITY);
        builder.define(RENDER_GROUP_CENTER, new Vector3f());
        builder.define(RENDER_GROUP_RADIUS, 0.0F);
        builder.define(RENDER_GROUP_OWNER_ID, -1);
    }

    public BlockState getBlockState() {
        BlockState state = Block.stateById(this.entityData.get(BLOCK_STATE_ID));
        return state == null ? Blocks.STONE.defaultBlockState() : state;
    }

    public void setBlockState(BlockState state) {
        this.entityData.set(BLOCK_STATE_ID, Block.getId(state));
    }

    public double getGravityAmount() {
        return Math.abs(this.entityData.get(GRAVITY_Y));
    }

    public void setGravityAmount(double gravity) {
        setGravityY(-gravity);
    }

    public double getGravityY() {
        return this.entityData.get(GRAVITY_Y);
    }

    public void setGravityY(double gravityY) {
        double sign = gravityY < 0.0D ? -1.0D : 1.0D;
        double amount = Math.clamp(Math.abs(gravityY), 0.0D, 0.30D);
        this.entityData.set(GRAVITY_Y, (float) (sign * amount));
    }

    public void setRiseLimit(double maxRiseDistance) {
        this.riseOriginY = this.getY();
        this.maxRiseDistance = Math.max(0.0D, maxRiseDistance);
    }

    public void setTemporary(int maxAgeTicks) {
        this.temporary = true;
        this.placeOrDropOnSettle = false;
        this.maxAgeTicks = Math.max(1, maxAgeTicks);
    }

    public boolean isTemporary() {
        return temporary;
    }

    public void setPlaceOrDropOnSettle(boolean placeOrDropOnSettle) {
        this.placeOrDropOnSettle = placeOrDropOnSettle;
    }

    public void setOwnerUuid(UUID ownerUuid) {
        this.ownerUuid = ownerUuid;
    }

    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    public void setRenderGroup(Vec3 center, double radius) {
        if (center == null || radius <= 0.0D) {
            clearRenderGroup();
            return;
        }
        this.entityData.set(RENDER_GROUP_CENTER, new Vector3f((float) center.x, (float) center.y, (float) center.z));
        this.entityData.set(RENDER_GROUP_RADIUS, (float) Math.min(radius, 1024.0D));
    }

    public void setRenderGroupOwnerId(int ownerId) {
        this.entityData.set(RENDER_GROUP_OWNER_ID, ownerId);
    }

    public void clearRenderGroup() {
        this.entityData.set(RENDER_GROUP_CENTER, new Vector3f());
        this.entityData.set(RENDER_GROUP_RADIUS, 0.0F);
        this.entityData.set(RENDER_GROUP_OWNER_ID, -1);
    }

    public boolean hasRenderGroup() {
        return this.entityData.get(RENDER_GROUP_RADIUS) > 0.0F;
    }

    public Vec3 getRenderGroupCenter() {
        Vector3f center = this.entityData.get(RENDER_GROUP_CENTER);
        return new Vec3(center.x(), center.y(), center.z());
    }

    public double getRenderGroupRadius() {
        return this.entityData.get(RENDER_GROUP_RADIUS);
    }

    public int getRenderGroupOwnerId() {
        return this.entityData.get(RENDER_GROUP_OWNER_ID);
    }

    public void setExtractionTarget(Vec3 target, int ticks) {
        setExtractionTarget(target, 0, ticks);
    }

    public void setExtractionTarget(Vec3 target, int delayTicks, int ticks) {
        this.extractStart = this.position();
        this.extractTarget = target;
        this.extractDelay = Math.max(0, delayTicks);
        this.extractTicks = Math.max(1, ticks);
        this.extractAge = 0;
        this.linearExtraction = false;
    }

    public void setLinearExtractionTarget(Vec3 target, int ticks) {
        setLinearExtractionTarget(target, 0, ticks);
    }

    public void setLinearExtractionTarget(Vec3 target, int delayTicks, int ticks) {
        setExtractionTarget(target, delayTicks, ticks);
        this.linearExtraction = true;
    }

    public boolean isExtracting() {
        return extractTarget != null && extractAge < extractDelay + extractTicks;
    }

    public void setMaxAgeTicks(int maxAgeTicks) {
        this.maxAgeTicks = Math.max(1, maxAgeTicks);
    }

    public void setSlowFreeSpin(float pitchVelocity, float yawVelocity, float rollVelocity) {
        this.pitchVelocity = pitchVelocity;
        this.yawVelocity = yawVelocity;
        this.rollVelocity = rollVelocity;
    }

    @Override
    public void tick() {
        super.tick();
        this.tickCount++;

        this.prevRenderPitch = this.renderPitch;
        this.prevRenderYaw = this.renderYaw;
        this.prevRenderRoll = this.renderRoll;
        this.renderPitch += this.pitchVelocity;
        this.renderYaw += this.yawVelocity;
        this.renderRoll += this.rollVelocity;

        if (isExtracting()) {
            tickExtraction();
            return;
        }

        Vec3 velocity = this.getDeltaMovement().add(0.0D, getGravityY(), 0.0D);
        this.setDeltaMovement(velocity);
        this.move(MoverType.SELF, velocity);

        velocity = this.getDeltaMovement();
        if (this.horizontalCollision) {
            velocity = new Vec3(-velocity.x * 0.45D, velocity.y, -velocity.z * 0.45D);
            this.rollVelocity *= -0.65F;
        }
        if (this.verticalCollision) {
            velocity = new Vec3(velocity.x * 0.82D, -velocity.y * 0.38D, velocity.z * 0.82D);
            this.pitchVelocity *= 0.55F;
            this.rollVelocity *= 0.55F;
        }

        velocity = velocity.scale(0.985D);
        if (this.onGround()) {
            velocity = new Vec3(velocity.x * 0.72D, velocity.y, velocity.z * 0.72D);
        }
        this.setDeltaMovement(velocity);

        if (!this.level().isClientSide && this.maxRiseDistance > 0.0D && getGravityY() > 0.0D && this.getY() >= this.riseOriginY + this.maxRiseDistance) {
            settleOrDrop();
            return;
        }

        if (!this.level().isClientSide && (this.tickCount > this.maxAgeTicks || ((this.onGround() || this.verticalCollision) && velocity.length() < SETTLE_SPEED))) {
            settleOrDrop();
        }
    }

    private void tickExtraction() {
        this.extractAge++;
        if (this.extractAge <= this.extractDelay) {
            this.setDeltaMovement(Vec3.ZERO);
            return;
        }

        Vec3 start = this.extractStart == null ? this.position() : this.extractStart;
        int flyAge = this.extractAge - this.extractDelay;
        double t = Math.clamp(flyAge / (double) this.extractTicks, 0.0D, 1.0D);
        double eased = 1.0D - Math.pow(1.0D - t, 3.0D);
        Vec3 current = this.position();
        Vec3 next = linearExtraction
                ? linearInterpolate(start, extractTarget, eased)
                : quadraticBezier(start, extractionBezierControl(start, extractTarget), extractTarget, eased);
        Vec3 delta = next.subtract(current);
        this.setDeltaMovement(delta);
        this.move(MoverType.SELF, delta);
        if (flyAge >= this.extractTicks || this.position().distanceToSqr(extractTarget) < 0.04D) {
            this.setPos(extractTarget.x, extractTarget.y, extractTarget.z);
            this.setDeltaMovement(Vec3.ZERO);
            this.extractStart = null;
            this.extractTarget = null;
            this.extractDelay = 0;
            this.linearExtraction = false;
        }
    }

    private static Vec3 extractionBezierControl(Vec3 start, Vec3 target) {
        double dx = target.x - start.x;
        double dz = target.z - start.z;
        double horizontalDistance = Math.sqrt(dx * dx + dz * dz);
        double heightOffset = 0.4D * horizontalDistance;
        double tangentOffset = 0.3D * heightOffset;
        Vec3 tangent = horizontalDistance < 1.0E-4D
                ? Vec3.ZERO
                : new Vec3(-dz / horizontalDistance, 0.0D, dx / horizontalDistance);
        return start.add(target).scale(0.5D)
                .add(0.0D, heightOffset, 0.0D)
                .add(tangent.scale(tangentOffset));
    }

    private static Vec3 quadraticBezier(Vec3 p0, Vec3 p1, Vec3 p2, double t) {
        double inv = 1.0D - t;
        return p0.scale(inv * inv)
                .add(p1.scale(2.0D * inv * t))
                .add(p2.scale(t * t));
    }

    private static Vec3 linearInterpolate(Vec3 start, Vec3 target, double t) {
        return start.scale(1.0D - t).add(target.scale(t));
    }

    private void settleOrDrop() {
        if (!(this.level() instanceof ServerLevel world)) {
            this.discard();
            return;
        }

        if (!placeOrDropOnSettle) {
            this.discard();
            return;
        }

        BlockPos pos = this.blockPosition();
        BlockState state = getBlockState();
        if (world.getBlockState(pos).canBeReplaced()) {
            world.setBlock(pos, state, Block.UPDATE_ALL);
        } else {
            Block.dropResources(state, world, pos);
        }
        this.discard();
    }

    @Override
    public boolean hurtServer(ServerLevel world, DamageSource source, float amount) {
        if (!temporary) {
            Block.dropResources(getBlockState(), world, this.blockPosition());
        }
        this.discard();
        return true;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput view) {
        this.entityData.set(BLOCK_STATE_ID, view.read("BlockStateId", Codec.INT).orElse(Block.getId(Blocks.STONE.defaultBlockState())));
        double gravityY = view.read("GravityY", Codec.DOUBLE).orElse(-view.read("Gravity", Codec.DOUBLE).orElse(GravityMagic.WORLD_GRAVITY));
        this.setGravityY(gravityY);
        this.tickCount = view.read("Age", Codec.INT).orElse(0);
        this.maxAgeTicks = view.read("MaxAgeTicks", Codec.INT).orElse(MAX_AGE);
        this.riseOriginY = view.read("RiseOriginY", Codec.DOUBLE).orElse(this.getY());
        this.maxRiseDistance = view.read("MaxRiseDistance", Codec.DOUBLE).orElse(0.0D);
        this.temporary = view.read("Temporary", Codec.BOOL).orElse(false);
        this.placeOrDropOnSettle = view.read("PlaceOrDropOnSettle", Codec.BOOL).orElse(true);
        double groupRadius = view.read("RenderGroupRadius", Codec.DOUBLE).orElse(0.0D);
        if (groupRadius > 0.0D) {
            setRenderGroup(new Vec3(
                    view.read("RenderGroupX", Codec.DOUBLE).orElse(0.0D),
                    view.read("RenderGroupY", Codec.DOUBLE).orElse(0.0D),
                    view.read("RenderGroupZ", Codec.DOUBLE).orElse(0.0D)
            ), groupRadius);
        } else {
            clearRenderGroup();
        }
        Optional<String> owner = view.read("OwnerUuid", Codec.STRING);
        owner.ifPresent(value -> {
            try {
                this.ownerUuid = UUID.fromString(value);
            } catch (IllegalArgumentException ignored) {
                this.ownerUuid = null;
            }
        });
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput view) {
        view.store("BlockStateId", Codec.INT, this.entityData.get(BLOCK_STATE_ID));
        view.store("GravityY", Codec.DOUBLE, getGravityY());
        view.store("Age", Codec.INT, this.tickCount);
        view.store("MaxAgeTicks", Codec.INT, this.maxAgeTicks);
        view.store("RiseOriginY", Codec.DOUBLE, this.riseOriginY);
        view.store("MaxRiseDistance", Codec.DOUBLE, this.maxRiseDistance);
        view.store("Temporary", Codec.BOOL, this.temporary);
        view.store("PlaceOrDropOnSettle", Codec.BOOL, this.placeOrDropOnSettle);
        if (hasRenderGroup()) {
            Vec3 center = getRenderGroupCenter();
            view.store("RenderGroupX", Codec.DOUBLE, center.x);
            view.store("RenderGroupY", Codec.DOUBLE, center.y);
            view.store("RenderGroupZ", Codec.DOUBLE, center.z);
            view.store("RenderGroupRadius", Codec.DOUBLE, getRenderGroupRadius());
        }
        if (ownerUuid != null) {
            view.store("OwnerUuid", Codec.STRING, ownerUuid.toString());
        }
    }
}
