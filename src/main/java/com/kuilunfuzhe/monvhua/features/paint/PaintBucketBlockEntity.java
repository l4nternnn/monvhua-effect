package com.kuilunfuzhe.monvhua.features.paint;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import com.kuilunfuzhe.monvhua.item.config.PaintConfig;

public class PaintBucketBlockEntity extends BlockEntity {
    private int color = 0xFFFFFF;
    private boolean filled;
    private long brushLoadDay = Long.MIN_VALUE;
    private int brushLoadsToday;

    public PaintBucketBlockEntity(BlockPos pos, BlockState state) {
        super(PaintBucketBlockEntities.PAINT_BUCKET_BLOCK_ENTITY, pos, state);
    }

    public int getColor() {
        return color & 0xFFFFFF;
    }

    public boolean isFilled() {
        return filled;
    }

    public void fill(int color) {
        this.color = color & 0xFFFFFF;
        this.filled = true;
        sync();
    }

    public void empty() {
        if (!filled) {
            return;
        }
        this.filled = false;
        sync();
    }

    public void refillBrushLoads() {
        refreshBrushLoadDay();
        brushLoadsToday = 0;
        sync();
    }

    public boolean canLoadBrush() {
        if (!filled) {
            return false;
        }
        refreshBrushLoadDay();
        return brushLoadsToday < PaintConfig.getInstance().bucketBrushLoads;
    }

    public boolean takeBrushLoad() {
        if (!canLoadBrush()) {
            return false;
        }
        brushLoadsToday++;
        sync();
        return true;
    }

    public int remainingBrushLoadsToday() {
        refreshBrushLoadDay();
        return Math.max(0, PaintConfig.getInstance().bucketBrushLoads - brushLoadsToday);
    }

    public BrushLoadState brushLoadState() {
        refreshBrushLoadDay();
        return new BrushLoadState(brushLoadDay, brushLoadsToday);
    }

    public void applyBrushLoadState(BrushLoadState state) {
        if (state == null) {
            refreshBrushLoadDay();
            return;
        }
        brushLoadDay = state.day();
        brushLoadsToday = Mth.clamp(state.loadsToday(), 0, PaintConfig.getInstance().bucketBrushLoads);
        refreshBrushLoadDay();
        sync();
    }

    public static void tick(Level world, BlockPos pos, BlockState state, PaintBucketBlockEntity bucket) {
        if (!world.isClientSide()) {
            bucket.refreshBrushLoadDay();
        }
    }

    private boolean refreshBrushLoadDay() {
        if (level == null) {
            return false;
        }
        long day = level.getDayTime() / 24000L;
        if (day != brushLoadDay) {
            brushLoadDay = day;
            brushLoadsToday = 0;
            sync();
            return true;
        }
        return false;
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
        color = view.read("color", Codec.INT).orElse(0xFFFFFF) & 0xFFFFFF;
        filled = view.getBooleanOr("filled", false);
        brushLoadDay = view.read("brush_load_day", Codec.LONG).orElse(Long.MIN_VALUE);
        brushLoadsToday = view.read("brush_loads_today", Codec.INT).orElse(0);
    }

    @Override
    protected void saveAdditional(ValueOutput view) {
        super.saveAdditional(view);
        view.store("color", Codec.INT, color & 0xFFFFFF);
        view.putBoolean("filled", filled);
        view.store("brush_load_day", Codec.LONG, brushLoadDay);
        view.store("brush_loads_today", Codec.INT, brushLoadsToday);
    }

    public record BrushLoadState(long day, int loadsToday) {
    }
}
