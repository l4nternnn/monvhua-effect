package com.kuilunfuzhe.monvhua.features.portal;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class PortalBlockEntity extends BlockEntity {
    private BlockPos targetPos;
    private Direction targetFacing = Direction.NORTH;
    private Vec3 targetCenter;
    private BlockPos origin;
    private int width = 1;
    private int height = 1;
    private String groupId = "";
    private long activeAfterTick;
    private boolean active;

    public PortalBlockEntity(BlockPos pos, BlockState state) {
        super(PortalBlockEntities.PORTAL_BLOCK_ENTITY, pos, state);
        origin = pos.immutable();
    }

    public Direction getFacing() {
        return getBlockState().hasProperty(PortalBlock.FACING)
                ? getBlockState().getValue(PortalBlock.FACING)
                : Direction.NORTH;
    }

    public boolean isController() {
        return getBlockState().hasProperty(PortalBlock.CONTROLLER) && getBlockState().getValue(PortalBlock.CONTROLLER);
    }

    public BlockPos getOrigin() {
        return origin == null ? worldPosition : origin;
    }

    public int getPortalWidth() {
        return Math.max(1, width);
    }

    public int getPortalHeight() {
        return Math.max(1, height);
    }

    public String getGroupId() {
        return groupId == null ? "" : groupId;
    }

    public boolean hasTarget() {
        return targetPos != null;
    }

    public boolean isActive() {
        return active && targetPos != null;
    }

    public long getActiveAfterTick() {
        return activeAfterTick;
    }

    @Nullable
    public PortalLinkData getLinkData() {
        return targetPos == null ? null : new PortalLinkData(
                targetPos,
                targetFacing,
                resolvedTargetCenter()
        );
    }

    public Vec3 getPortalCenter() {
        return getFrame().center();
    }

    public PortalFrame getFrame() {
        return PortalFrame.of(getOrigin(), getFacing(), getPortalWidth(), getPortalHeight());
    }

    public void setStructure(BlockPos origin, int width, int height) {
        this.origin = origin.immutable();
        this.width = Math.max(1, Math.min(PortalManager.MAX_PORTAL_SIZE, width));
        this.height = Math.max(1, Math.min(PortalManager.MAX_PORTAL_SIZE, height));
        sync();
    }

    public void setGroupId(String groupId) {
        this.groupId = sanitizeGroup(groupId);
        sync();
    }

    public void setTarget(BlockPos pos, Direction facing, long activeAfterTick) {
        setTarget(pos, facing, Vec3.atCenterOf(pos), activeAfterTick);
    }

    public void setTarget(BlockPos pos, Direction facing, Vec3 center, long activeAfterTick) {
        targetPos = pos.immutable();
        targetFacing = facing == null ? Direction.NORTH : facing;
        targetCenter = center == null ? Vec3.atCenterOf(targetPos) : center;
        this.activeAfterTick = Math.max(0L, activeAfterTick);
        active = level == null || this.activeAfterTick <= level.getGameTime();
        sync();
    }

    public void clearTarget() {
        targetPos = null;
        targetFacing = Direction.NORTH;
        targetCenter = null;
        activeAfterTick = 0L;
        active = false;
        sync();
    }

    public void tickActivation(ServerLevel world) {
        if (targetPos != null && !active && world.getGameTime() >= activeAfterTick) {
            active = true;
            sync();
        }
    }

    public boolean containsSurface(BlockPos checkPos) {
        return getFrame().containsBlock(checkPos);
    }

    private static String sanitizeGroup(String value) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() > 32 ? trimmed.substring(0, 32) : trimmed;
    }

    private void sync() {
        setChanged();
        if (level instanceof ServerLevel serverWorld) {
            serverWorld.getChunkSource().blockChanged(worldPosition);
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    protected void loadAdditional(ValueInput view) {
        super.loadAdditional(view);
        targetPos = readPos(view, "target_pos");
        targetCenter = readVec3d(view, "target_center");
        origin = readPos(view, "origin_pos");
        if (origin == null) {
            origin = worldPosition.immutable();
        }
        int index = view.read("target_facing", Codec.INT).orElse(Direction.NORTH.get3DDataValue());
        targetFacing = Direction.from3DDataValue(index);
        width = Math.max(1, Math.min(PortalManager.MAX_PORTAL_SIZE, view.read("width", Codec.INT).orElse(1)));
        height = Math.max(1, Math.min(PortalManager.MAX_PORTAL_SIZE, view.read("height", Codec.INT).orElse(1)));
        groupId = sanitizeGroup(view.read("group_id", Codec.STRING).orElse(""));
        activeAfterTick = Math.max(0L, view.read("active_after_tick", Codec.LONG).orElse(0L));
        active = view.read("active", Codec.BOOL).orElse(false);
    }

    @Override
    protected void saveAdditional(ValueOutput view) {
        super.saveAdditional(view);
        writePos(view, "target_pos", targetPos);
        writeVec3d(view, "target_center", targetPos == null ? null : resolvedTargetCenter());
        writePos(view, "origin_pos", getOrigin());
        view.store("target_facing", Codec.INT, targetFacing.get3DDataValue());
        view.store("width", Codec.INT, getPortalWidth());
        view.store("height", Codec.INT, getPortalHeight());
        view.store("group_id", Codec.STRING, getGroupId());
        view.store("active_after_tick", Codec.LONG, activeAfterTick);
        view.store("active", Codec.BOOL, active);
    }

    @Nullable
    private static BlockPos readPos(ValueInput view, String key) {
        int[] data = view.read(key, Codec.INT_STREAM.xmap(stream -> stream.toArray(), java.util.Arrays::stream)).orElse(null);
        return data != null && data.length == 3 ? new BlockPos(data[0], data[1], data[2]) : null;
    }

    private static void writePos(ValueOutput view, String key, @Nullable BlockPos value) {
        if (value != null) {
            view.store(key, Codec.INT_STREAM.xmap(stream -> stream.toArray(), java.util.Arrays::stream),
                    new int[]{value.getX(), value.getY(), value.getZ()});
        }
    }

    @Nullable
    private static Vec3 readVec3d(ValueInput view, String key) {
        java.util.List<Double> data = view.read(key, Codec.DOUBLE.listOf()).orElse(null);
        return data != null && data.size() == 3 ? new Vec3(data.get(0), data.get(1), data.get(2)) : null;
    }

    private static void writeVec3d(ValueOutput view, String key, @Nullable Vec3 value) {
        if (value != null) {
            view.store(key, Codec.DOUBLE.listOf(), java.util.List.of(value.x, value.y, value.z));
        }
    }

    private Vec3 resolvedTargetCenter() {
        Vec3 center = targetCenter;
        if (center == null && level != null && targetPos != null) {
            BlockEntity blockEntity = level.getBlockEntity(targetPos);
            if (blockEntity instanceof PortalBlockEntity portal && portal.isController()) {
                center = portal.getPortalCenter();
            }
        }
        return center == null && targetPos != null ? Vec3.atCenterOf(targetPos) : center;
    }
}
